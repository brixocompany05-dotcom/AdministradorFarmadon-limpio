package com.app.administradorfarmadon.compras.datos.handlers

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.datos.handlers.ClasificadorErrorFirestore
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ReglasSalidaMuestra
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler interno de la entrega de una muestra (R1, R3, R5.1, R14, R25).
 *
 * Una muestra no se vende ni se descarta como merma: sale del estante con su
 * propio movimiento y con el mismo control que un lote comprado:
 * 1. valida destino, cantidad y nombre del profesional (cuando corresponde);
 * 2. descuenta el lote en una transacción atómica y actualiza el stock del
 *    producto con el paquete único (Padre-Hijos);
 * 3. deja asiento en el Kardex como `SALIDA_MUESTRA`, con destino, quién la
 *    entregó y su valor de referencia (informativo, no se cobra);
 * 4. registra el asiento de operación con huella para que un reintento no
 *    duplique la salida.
 */
internal object SalidaMuestraHandler {

    private const val TAG = "SalidaMuestraHandler"

    /**
     * Ejecuta la entrega de una muestra.
     *
     * @param db Firestore.
     * @param cmd Comando validado por la puerta canónica.
     * @param huella Huella SHA-256 del contenido para idempotencia.
     * @return Resultado aplicado, ya aplicado, en conflicto o con error claro.
     */
    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.SalidaMuestra,
        huella: String
    ): ResultadoOperacionFinanciera {
        val loteLimpio = cmd.loteNumero.trim().uppercase()
        if (cmd.productId.isBlank() || loteLimpio.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El producto y el lote son obligatorios."),
                "El producto y el lote son obligatorios."
            )
        }
        val destino = cmd.destino.trim().uppercase()
        val esDescarte = destino == ReglasSalidaMuestra.DESCARTE
        val esResolucion = esDescarte || destino == ReglasSalidaMuestra.DEVOLUCION_PROVEEDOR
        val validacion = ReglasSalidaMuestra.validar(
            destino = destino,
            destinatario = cmd.destinatario,
            cantidad = cmd.cantidad,
            disponible = Double.MAX_VALUE
        )
        if (validacion.isFailure) {
            val err = validacion.exceptionOrNull() ?: IllegalArgumentException("Entrega de muestra inválida.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Entrega de muestra inválida.")
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId)
            .document(cmd.operacionId)
        val productRef = tiendaRef.collection("inventario").document(cmd.productId)
        val movRef = tiendaRef.collection("movimientos").document("idem_${cmd.operacionId}")

        val ahoraMs = HoraServidor.ahoraMs()
        val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))
        val valorTotal = if (esDescarte) 0.0 else {
            ReglasSalidaMuestra.valorReferencial(cmd.cantidad, cmd.valorReferencialUnitario)
        }

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = if (esDescarte) "SALIDA_DESCARTE_MUESTRA" else "SALIDA_MUESTRA",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            datosAdicionales = mapOf(
                "productoId" to cmd.productId,
                "loteNumero" to loteLimpio,
                "cantidad" to cmd.cantidad,
                "destino" to destino,
                "destinatario" to cmd.destinatario.trim(),
                "valorReferencial" to valorTotal
            )
        )

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La muestra ya estaba registrada; no se descontó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto(
                            "Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido."
                        )
                    }
                }

                val productSnap = tx.get(productRef)
                if (!productSnap.exists()) {
                    throw IllegalStateException("El producto '${cmd.productoNombre}' no existe en inventario.")
                }

                @Suppress("UNCHECKED_CAST")
                val lotes = (productSnap.get("lotes") as? Map<*, *>)?.toMutableMap()
                    ?: mutableMapOf<Any?, Any?>()
                val resLote = FechaVencimientoHelper.resolverLote(lotes, loteLimpio)
                    ?: throw IllegalArgumentException("El lote '$loteLimpio' ya no existe en inventario o se agotó en otra terminal.")
                val (key, loteData) = resLote

                if (loteData["noValorizado"] != true) {
                    throw IllegalStateException(
                        "El lote '$loteLimpio' es mercadería con costo: regístralo por Salida, no como muestra."
                    )
                }

                val disponible = ((loteData["cantidad"] as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
                val bloqueada = ((loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0)
                    .coerceAtLeast(0.0)
                val totalUtil = if (esResolucion) disponible + bloqueada else disponible
                if (cmd.cantidad > totalUtil + 0.001) {
                    val detalle = if (esResolucion) {
                        "($disponible disponibles + $bloqueada en cuarentena)"
                    } else {
                        "disponibles"
                    }
                    throw IllegalArgumentException(
                        "Solo hay ${if (esResolucion) "$disponible + $bloqueada" else "$disponible"} en el lote $loteLimpio $detalle."
                    )
                }

                // Una devolución o un descarte resuelven primero las unidades
                // retenidas; una entrega normal usa solo lo disponible.
                var nuevaDisponible: Double
                var nuevaBloqueada: Double
                if (esResolucion) {
                    var resto = cmd.cantidad
                    val descBloq = minOf(bloqueada, resto)
                    nuevaBloqueada = (bloqueada - descBloq).coerceAtLeast(0.0)
                    resto -= descBloq
                    val descDisp = minOf(disponible, resto)
                    nuevaDisponible = (disponible - descDisp).coerceAtLeast(0.0)
                } else {
                    nuevaDisponible = (disponible - cmd.cantidad).coerceAtLeast(0.0)
                    nuevaBloqueada = bloqueada
                }
                val vencimientoLote = (loteData["vencimiento"] as? String).orEmpty()

                // Un lote de muestra vacío desaparece del estante; su historia
                // completa queda en el Kardex de esta operación.
                if (nuevaDisponible < 0.001 && nuevaBloqueada < 0.001) {
                    lotes.remove(key)
                } else {
                    loteData["cantidad"] = nuevaDisponible
                    if (nuevaBloqueada > 0.001) {
                        loteData["cantidadBloqueada"] = nuevaBloqueada
                    } else {
                        loteData.remove("cantidadBloqueada")
                        if (esResolucion) {
                            loteData["estadoSanitario"] = "ACTIVO_DISPONIBLE"
                        }
                    }
                    lotes[key] = loteData
                }

                val updatesProducto = StockLotesContrato.paqueteStock(lotes)
                val principalActual = productSnap.getString("lotePrioritarioId") ?: ""
                val loteIdData = (loteData["loteId"] as? String).orEmpty()
                if (principalActual.isNotBlank() &&
                    (principalActual.equals(key, true) ||
                        principalActual.equals(loteIdData, true) ||
                        principalActual.equals(loteLimpio, true))
                ) {
                    StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                }
                tx.update(productRef, updatesProducto)

                val empaque = (productSnap.getString("empaque")
                    ?: productSnap.getString("unidadVisualInventario") ?: "").trim()
                val stockAnterior = productSnap.getDouble("stockTotal")
                    ?: productSnap.getDouble("stock")
                    ?: 0.0
                val stockResultante = (updatesProducto["stockTotal"] as? Number)?.toDouble()
                    ?: (updatesProducto["stock"] as? Number)?.toDouble()
                    ?: 0.0

                val movimiento = mapOf(
                    "id" to movRef.id,
                    "tipo" to if (esDescarte) "SALIDA_DESCARTE_MUESTRA" else "SALIDA_MUESTRA",
                    "productoId" to cmd.productId,
                    "productoNombre" to cmd.productoNombre,
                    "empaque" to empaque,
                    "empaqueComercial" to empaque,
                    "cantidad" to -cmd.cantidad,
                    "cantidadTotal" to -cmd.cantidad,
                    "cantidadComercial" to -cmd.cantidad,
                    "loteNumero" to loteLimpio,
                    "vencimiento" to vencimientoLote,
                    "referenciaNumero" to if (esDescarte) "DESCARTE" else "MUESTRA",
                    "referenciaId" to cmd.operacionId,
                    "usuarioEmail" to cmd.usuarioEmail,
                    "usuarioNombre" to cmd.usuarioNombre,
                    "usuarioRol" to cmd.usuarioRol,
                    "origen" to "MUESTRA",
                    "motivo" to if (esDescarte) "Descarte de muestra" else "Entrega de muestra",
                    "destino" to destino,
                    "destinatario" to cmd.destinatario.trim(),
                    "notas" to cmd.nota.trim().ifBlank {
                        if (esDescarte) "Muestra descartada · $fechaLegible" else "Muestra entregada · $fechaLegible"
                    },
                    "valorReferencialUnitario" to if (esDescarte) 0.0 else ReglasSalidaMuestra
                        .valorReferencial(1.0, cmd.valorReferencialUnitario),
                    "valorReferencialTotal" to valorTotal,
                    "costoUnitario" to 0.0,
                    "costoTotal" to 0.0,
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to ahoraMs,
                    "stockAnterior" to stockAnterior,
                    "stockResultante" to stockResultante
                )
                tx.set(movRef, movimiento)
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada(
                    if (esDescarte) {
                        "Muestra descartada y registrada en el Kardex del lote $loteLimpio."
                    } else {
                        "Muestra entregada y registrada en el Kardex del lote $loteLimpio."
                    }
                )
            }.await()
        } catch (e: Exception) {
            Log.e(TAG, "Error entregando muestra (${cmd.productoNombre}): ${e.message}", e)
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "No se pudo registrar la entrega de la muestra."
            )
        }
    }
}
