package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Handler especializado para CorregirIngresoDirecto (R1, R3, R14).
 * Cumple estrictamente la Decisión 2:
 * Si el lote proviene de una factura formal con comprobante y proveedor real,
 * la anulación directa queda BLOQUEADA para proteger la coherencia de Cuentas por Pagar.
 * Solo los ingresos locales sin comprobante fiscal (S/C o AJUSTE) pueden anularse aquí.
 */
internal object IngresoDirectoHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.CorregirIngresoDirecto,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.productId.isBlank() || cmd.loteNumero.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Producto y lote son obligatorios."),
                "Producto y lote son obligatorios."
            )
        }
        if (cmd.motivo.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de corrección es obligatorio."),
                "El motivo de corrección es obligatorio."
            )
        }

        val tiendaRef = FarmadonPaths.sucursal(db, cmd.farmaciaId, cmd.sucursalId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val productRef = tiendaRef.collection("inventario").document(cmd.productId)
        val movRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

        val ahoraMs = HoraServidor.ahoraMs()

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "CORREGIR_INGRESO_DIRECTO",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            datosAdicionales = mapOf(
                "productoId" to cmd.productId,
                "loteNumero" to cmd.loteNumero.trim().uppercase(),
                "motivo" to cmd.motivo.trim()
            )
        )

        return try {
            db.runTransaction { tx ->
                // 1. Verificación del registro durable de operaciones (R14)
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La corrección de ingreso ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                // 2. Lectura y verificación del producto
                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto no existe en inventario.")

                @Suppress("UNCHECKED_CAST")
                val lotesMap = ((snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()) as MutableMap<Any?, Any?>
                val resLote = FechaVencimientoHelper.resolverLote(lotesMap, cmd.loteNumero)
                    ?: throw IllegalStateException("El lote '${cmd.loteNumero}' ya no existe en inventario.")

                val cleanKey = resLote.first
                @Suppress("UNCHECKED_CAST")
                val loteData = resLote.second as MutableMap<Any?, Any?>

                val facturaNumeroRaw = ProductoParser.leerFacturaLote(loteData)
                val esFormal = ProductoParser.esFacturaFormal(facturaNumeroRaw)

                if (esFormal) {
                    throw IllegalStateException(
                        "Este lote pertenece a una factura. Anule la factura o registre una nota de crédito desde Cuentas."
                    )
                }

                val ventasReg = (loteData["ventasRegistradas"] as? Number)?.toDouble() ?: 0.0
                if (ventasReg > 0.0) {
                    throw IllegalStateException("Este lote ya registra ventas. Realice una salida por error de inventario con motivo.")
                }

                val cantDisp = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloq = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                if (cantBloq > 0.0) {
                    throw IllegalStateException("Este lote tiene unidades bloqueadas. Desbloquee o ajuste antes de anular.")
                }
                val totalLote = cantDisp + cantBloq

                @Suppress("UNCHECKED_CAST")
                val entradasDelLote = (loteData["entradas"] as? List<Map<String, Any>>) ?: emptyList()
                val origenesDistintos = entradasDelLote
                    .mapNotNull { entrada ->
                        val fact = (entrada["factura"] as? String)?.trim().orEmpty()
                        val origen = (entrada["origen"] as? String)?.trim().orEmpty()
                        val tipo = (entrada["tipo"] as? String)?.trim().orEmpty()
                        when {
                            fact.isNotBlank() && !fact.equals("AJUSTE", ignoreCase = true) && !fact.equals("S/C", ignoreCase = true) -> fact.uppercase()
                            origen.isNotBlank() -> origen.uppercase()
                            tipo.isNotBlank() -> tipo.uppercase()
                            fact.isNotBlank() -> fact.uppercase()
                            else -> null
                        }
                    }
                    .distinct()
                if (origenesDistintos.size > 1) {
                    throw IllegalStateException(
                        "El lote '${cmd.loteNumero}' junta mercadería de ${origenesDistintos.size} ingresos distintos (${origenesDistintos.take(3).joinToString(" · ")}). " +
                                "Anularlo borraría también lo que no nació de esta entrada. Corrige la cantidad con Ajuste de salida (error de inventario)."
                    )
                }

                // Eliminar lote de ingreso directo
                lotesMap.remove(cleanKey)

                // R25: el paquete de stock sale del Padre único; si su forma cambia, este camino cambia solo.
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                val lotePrioritarioActual = (snap.getString("lotePrioritarioId") ?: "").trim()
                if (lotePrioritarioActual.isNotBlank() &&
                    (lotePrioritarioActual.equals(cleanKey.toString(), ignoreCase = true) ||
                     lotePrioritarioActual.equals(cmd.loteNumero.trim(), ignoreCase = true))
                ) {
                    StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                }
                tx.update(productRef, updatesProducto)

                // Kardex
                val movData = mapOf(
                    "id" to movRef.id,
                    "tipo" to "AJUSTE_ANULACION_INGRESO",
                    "productoId" to cmd.productId,
                    "productoNombre" to (snap.getString("nombre") ?: ""),
                    "empaque" to (snap.getString("empaque") ?: ""),
                    "cantidadComercial" to -totalLote,
                    "cantidadTotal" to -totalLote,
                    "cantidad" to -totalLote,
                    "loteNumero" to cmd.loteNumero.trim().uppercase(),
                    "referenciaNumero" to facturaNumeroRaw.ifBlank { "INGRESO DIRECTO" },
                    "motivo" to cmd.motivo.trim(),
                    "notas" to "Corrección de ingreso directo · ${cmd.motivo.trim()}",
                    "usuarioEmail" to cmd.usuarioEmail,
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to ahoraMs
                )
                tx.set(movRef, movData)
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Ingreso directo corregido y lote anulado con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al corregir ingreso directo."
            )
        }
    }
}
