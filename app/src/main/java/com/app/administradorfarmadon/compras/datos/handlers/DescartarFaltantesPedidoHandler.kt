package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.PedidoContrato
import com.app.administradorfarmadon.compras.datos.aplicarEstadoYUbicar
import com.app.administradorfarmadon.compras.datos.leerPedidoEnTx
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.logica.debeLiberarPuntero
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object DescartarFaltantesPedidoHandler {

    /**
     * Ejecuta el descarte atómico de faltantes de una orden de compra en Firestore.
     * Ajusta las cantidades pedidas a lo recibido, recalcula los totales de la orden
     * (unidades, productos, inversión) mediante [PedidoContrato], y si la orden queda
     * completada en su totalidad ("RECIBIDO"), libera y elimina el puntero [ordenViva] (R25, R9).
     */
    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.DescartarFaltantesPedido,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.pedidoId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del pedido es obligatorio."),
                "El ID del pedido es obligatorio."
            )
        }
        if (cmd.productoIds.isEmpty()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Debe seleccionar al menos un producto para descartar."),
                "Debe seleccionar al menos un producto para descartar."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val refAbierto = FarmadonPaths.pedidosAbiertos(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.pedidoId)
        val refHistorial = FarmadonPaths.pedidosHistorial(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.pedidoId)

        return try {
            val resultado = db.runTransaction { tx ->
                // 1. Verificación atómica de idempotencia y concurrencia dentro de la transacción (R9, R14, F5)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("El descarte ya estaba registrado; no se duplicó.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lecturas canónicas del pedido y puntero de orden viva
                val snap = leerPedidoEnTx(tx, refAbierto, refHistorial)
                    ?: throw IllegalStateException("La orden no existe.")

                val proveedorId = snap.getString("proveedorId")?.trim().orEmpty()
                val proveedorNombre = snap.getString("proveedorNombre")?.trim().orEmpty()
                val punteroRef = FarmadonPaths.ordenViva(db, cmd.farmaciaId, cmd.sucursalId, proveedorId, proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                val estado = snap.getString("estado")?.trim().orEmpty()
                if (estado != "ENVIADO" && estado != "ENTREGA_PARCIAL") {
                    throw IllegalStateException("No se puede descartar faltantes de una orden en estado '$estado'.")
                }
                val editandoPor = snap.getString("recepcionEditandoPor")?.trim().orEmpty()
                val editandoMs = snap.getLong("recepcionEditandoMs") ?: 0L
                if (editandoPor.isNotBlank() && com.app.administradorfarmadon.compras.modelo.esMarcaPresenciaValida(editandoMs, ahoraMs)) {
                    throw IllegalStateException("No se puede descartar faltantes: '$editandoPor' está recibiendo esta orden ahora. Debe finalizar o cerrar la recepción antes de descartar faltantes.")
                }

                @Suppress("UNCHECKED_CAST")
                val itemsRaw = snap.get("items") as? List<Map<String, Any>> ?: emptyList()
                val items = itemsRaw.map { m ->
                    ItemDescartable(
                        productoId = m["productoId"] as? String ?: "",
                        productoNombre = m["productoNombre"] as? String ?: "",
                        presentacion = m["presentacion"] as? String ?: "Und",
                        categoria = m["categoria"] as? String ?: "",
                        codigo = m["codigo"] as? String ?: "",
                        precioCompra = (m["precioCompra"] as? Number)?.toDouble() ?: 0.0,
                        cantidad = (m["cantidad"] as? Number)?.toInt() ?: 0,
                        cantidadRecibida = (m["cantidadRecibida"] as? Number)?.toInt() ?: 0,
                        cantidadRegalada = (m["cantidadRegalada"] as? Number)?.toInt() ?: 0,
                        totalCostoRecibido = (m["totalCostoRecibido"] as? Number)?.toDouble() ?: 0.0
                    )
                }

                val productosDescartar = cmd.productoIds.toSet()
                val itemsValidos = items.map { it.productoId }.toSet()
                val productosInvalidos = productosDescartar - itemsValidos
                if (productosInvalidos.isNotEmpty()) {
                    throw IllegalArgumentException("Los siguientes productos no pertenecen a la orden: ${productosInvalidos.joinToString()}")
                }

                val itemsConFaltantes = items.filter { it.productoId in productosDescartar && it.cantidad > it.cantidadRecibida }
                if (itemsConFaltantes.isEmpty()) {
                    throw IllegalStateException("Los productos seleccionados no tienen faltantes pendientes.")
                }

                val itemsActualizados = items.map { item ->
                    if (item.productoId in productosDescartar && item.cantidad > item.cantidadRecibida) {
                        item.copy(cantidad = item.cantidadRecibida)
                    } else item
                }

                val todosCompletos = itemsActualizados.all { it.cantidadRecibida >= it.cantidad }
                val hayRecibidos = itemsActualizados.any { it.cantidadRecibida > 0 }
                val nuevoEstado = when {
                    todosCompletos && hayRecibidos -> "RECIBIDO"
                    todosCompletos -> "COMPLETADA_AJUSTE"
                    hayRecibidos -> "ENTREGA_PARCIAL"
                    else -> estado
                }

                val totalProductos = itemsActualizados.size
                val totalUnidades = itemsActualizados.sumOf { it.cantidad }
                val totalInversion = run {
                    val suma = itemsActualizados.sumOf { it.subtotal }
                    Math.round(suma * 100.0) / 100.0
                }

                val itemsMap = itemsActualizados.map { item ->
                    PedidoContrato.itemPedido(
                        productoId = item.productoId,
                        productoNombre = item.productoNombre,
                        presentacion = item.presentacion,
                        categoria = item.categoria,
                        codigo = item.codigo,
                        precioCompra = item.precioCompra,
                        cantidad = item.cantidad,
                        cantidadRecibida = item.cantidadRecibida,
                        cantidadRegalada = item.cantidadRegalada,
                        totalCostoRecibido = item.totalCostoRecibido
                    )
                }

                @Suppress("UNCHECKED_CAST")
                val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val nuevaEntrada = PedidoContrato.entradaBitacora(
                    tipo = "DESCARTE_FALTANTE",
                    usuario = cmd.usuarioNombre.ifBlank { "Administración" },
                    fechaLegible = fechaLegible,
                    ahoraMs = ahoraMs,
                    detalle = "Se descartaron faltantes de ${itemsConFaltantes.size} producto(s)."
                )

                val updates = mapOf(
                    "estado" to nuevoEstado,
                    "items" to itemsMap,
                    "totalProductos" to totalProductos,
                    "totalUnidades" to totalUnidades,
                    "totalInversion" to totalInversion,
                    "bitacora" to bitacoraActual + nuevaEntrada,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                )

                aplicarEstadoYUbicar(tx, refAbierto, refHistorial, snap, updates)

                if (punteroSnap.exists()) {
                    val punteroPedidoId = punteroSnap.getString("pedidoId")?.trim().orEmpty()
                    if (debeLiberarPuntero(punteroPedidoId, cmd.pedidoId, nuevoEstado)) {
                        tx.delete(punteroRef)
                    }
                }

                // 3. Asiento journal canónico mediante OperacionComprasContrato (R25, R9)
                val opData = OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "DESCARTAR_FALTANTES",
                    operacionId = cmd.operacionId,
                    farmaciaId = cmd.farmaciaId,
                    sucursalId = cmd.sucursalId,
                    usuarioEmail = cmd.usuarioEmail,
                    usuarioNombre = cmd.usuarioNombre,
                    huella = huella,
                    fechaMs = ahoraMs,
                    fechaLegible = fechaLegible,
                    datosAdicionales = mapOf(
                        "pedidoId" to cmd.pedidoId,
                        "productoIds" to cmd.productoIds
                    )
                )
                tx.set(opRef, opData)

                ResultadoOperacionFinanciera.Aplicada("Faltantes descartados correctamente.")
            }.await()

            resultado
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            val msg = e.message.orEmpty()
            if (msg.contains("distinto contenido", ignoreCase = true) || msg.contains("Conflicto", ignoreCase = true)) {
                ResultadoOperacionFinanciera.Conflicto(msg)
            } else {
                ClasificadorErrorFirestore.clasificar(
                    e = e,
                    mensajeFallbackPermanente = "Error al descartar faltantes.",
                    mensajeFallbackReintentable = "Error de conexión al descartar faltantes."
                )
            }
        }
    }

    private data class ItemDescartable(
        val productoId: String,
        val productoNombre: String,
        val presentacion: String,
        val categoria: String,
        val codigo: String,
        val precioCompra: Double,
        val cantidad: Int,
        val cantidadRecibida: Int,
        val cantidadRegalada: Int,
        val totalCostoRecibido: Double
    ) {
        val subtotal: Double
            get() = totalCostoRecibido + (cantidad - cantidadRecibida).coerceAtLeast(0) * precioCompra
    }
}
