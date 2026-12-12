package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para ProrrogarVencimiento (R1, R3, R14).
 * Actualiza la fecha de vencimiento contable de la factura con registro durable.
 */
internal object ProrrogaVencimientoHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.ProrrogarVencimiento,
        huella: String
    ): ResultadoOperacionFinanciera {
        val fechaLimpia = cmd.nuevaFechaVencimiento.trim()
        if (cmd.facturaId.isBlank() || fechaLimpia.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Elige la nueva fecha de pago antes de guardar."),
                "Elige la nueva fecha de pago antes de guardar."
            )
        }
        if (!fechaLimpia.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Fecha no válida. Usa día/mes/año."),
                "Fecha no válida. Usa día/mes/año."
            )
        }
        val motivoLimpio = cmd.motivo.trim()
        if (motivoLimpio.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de prórroga es obligatorio."),
                "El motivo de prórroga es obligatorio."
            )
        }

        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)

        val zona = ZonaComercial.horaria()
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply { timeZone = zona }
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "PRORROGAR_VENCIMIENTO",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "facturaId" to cmd.facturaId,
                "nuevaFechaVencimiento" to fechaLimpia,
                "motivo" to motivoLimpio
            )
        )

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La prórroga ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snap)
                    ?: throw IllegalStateException("No se pudo leer la factura.")

                if (fact.esAnulada) throw IllegalStateException("No se puede prorrogar: esta factura fue anulada en otra sesión.")
                val estadoVisual = com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura(fact)
                when (estadoVisual) {
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.ANULADA ->
                        throw IllegalStateException("No se puede prorrogar: esta factura fue anulada.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.CUBIERTA_POR_NC ->
                        throw IllegalStateException("No se puede prorrogar: esta factura está cubierta por nota de crédito.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.CUBIERTA_POR_CREDITO ->
                        throw IllegalStateException("No se puede prorrogar: esta factura está cubierta por saldo a favor del proveedor.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.PAGADA ->
                        throw IllegalStateException("No se puede prorrogar: esta factura ya está pagada.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.CONTADO_VENCIDO ->
                        throw IllegalStateException("No se puede prorrogar: esta factura es al contado.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.SIN_MONTO ->
                        throw IllegalStateException("No se puede prorrogar: esta factura no tiene monto de papel registrado.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.SIN_TOTAL_FIJO ->
                        throw IllegalStateException("No se puede prorrogar: el comprobante no tiene total fijo.")
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.ABONO_PARCIAL,
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.AJUSTE_PARCIAL,
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.PENDIENTE,
                    com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual.VENCIDA -> {
                        if (fact.esContado) {
                            throw IllegalStateException("No se puede prorrogar: esta factura es al contado.")
                        }
                    }
                }

                val sdfVto = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
                    timeZone = zona
                    isLenient = false
                }
                val nuevaFecha = try {
                    sdfVto.parse(fechaLimpia)
                } catch (e: Exception) { null }
                    ?: throw IllegalStateException("Fecha no válida. Usa día/mes/año.")

                val hoyCal = Calendar.getInstance(zona).apply {
                    timeInMillis = ahoraMs
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val hoyCeroMs = hoyCal.timeInMillis

                val vtoRaw = fact.fechaVencimientoPago.trim()
                val vencCeroMs: Long? = if (vtoRaw.isNotBlank()) {
                    val parsedVto = try {
                        sdfVto.parse(vtoRaw)
                    } catch (e: Exception) { null }
                        ?: throw IllegalStateException("La fecha de vencimiento actual de la factura ($vtoRaw) es ilegible. Corrígela antes de prorrogar.")

                    Calendar.getInstance(zona).apply {
                        time = parsedVto
                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                    }.timeInMillis
                } else null

                val usaVencimiento = vencCeroMs != null && vencCeroMs >= hoyCeroMs
                val minimoMs = vencCeroMs?.takeIf { usaVencimiento } ?: hoyCeroMs
                if (nuevaFecha.time <= minimoMs) {
                    throw IllegalStateException(
                        if (usaVencimiento) {
                            "La prórroga debe ser posterior al vencimiento actual (${fact.fechaVencimientoPago})."
                        } else {
                            "La prórroga debe ser una fecha futura (después de hoy)."
                        }
                    )
                }

                tx.update(
                    docRef,
                    mapOf(
                        "fechaVencimientoPago" to fechaLimpia,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Vencimiento prorrogado al $fechaLimpia con éxito.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al prorrogar vencimiento."
            )
        }
    }
}
