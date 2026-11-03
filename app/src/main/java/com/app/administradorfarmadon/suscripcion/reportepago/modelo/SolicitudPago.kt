package com.app.administradorfarmadon.suscripcion.reportepago.modelo

import com.google.firebase.firestore.DocumentSnapshot

/**
 * Estados canónicos de una solicitud de pago en el ecosistema BRIXO / Farmadon.
 */
object EstadoSolicitudPago {
    const val PENDIENTE = "PENDIENTE"
    const val SUBSANADA = "SUBSANADA"
    const val OBSERVADO = "OBSERVADO"
    const val OBSERVADA = "OBSERVADA"
    const val APROBADO = "APROBADO"
    const val APROBADA = "APROBADA"
    const val RECHAZADO = "RECHAZADO"
    const val RECHAZADA = "RECHAZADA"

    fun esObservada(estado: String): Boolean =
        estado.uppercase() in listOf(OBSERVADO, OBSERVADA, RECHAZADO, RECHAZADA)

    fun esPendiente(estado: String): Boolean =
        estado.uppercase() == PENDIENTE

    fun esSubsanada(estado: String): Boolean =
        estado.uppercase() in listOf(SUBSANADA, "SUBSANADO")

    fun esEnRevision(estado: String): Boolean =
        esPendiente(estado) || esSubsanada(estado)

    fun esAprobada(estado: String): Boolean =
        estado.uppercase() in listOf(APROBADO, APROBADA)
}

/**
 * Modelo de dominio que representa una solicitud de pago reportada por la farmacia.
 */
data class SolicitudPago(
    val id: String = "",
    val clienteId: String = "",
    val nombreFarmacia: String = "",
    val ruc: String = "",
    val planId: String = "",
    val planNombre: String = "",
    val montoReportado: Double = 0.0,
    val banco: String = "",
    val numeroOperacion: String = "",
    val comprobanteUrl: String = "",
    val notaAclaratoriaCliente: String = "",
    val reportadoPorEmail: String = "",
    val reportadoPorNombre: String = "",
    val estado: String = EstadoSolicitudPago.PENDIENTE,
    val mensajeBrixo: String = "",
    val motivoObservacion: String = "",
    val atendidoPorEmail: String = "",
    val fechaReporte: String = "",
    val fechaObservacion: String = "",
    val createdAt: Any? = null,
    val updatedAt: Any? = null,
    val sincronizadoServidor: Boolean = true
) {
    val estaObservada: Boolean get() = EstadoSolicitudPago.esObservada(estado)
    val esPendiente: Boolean get() = EstadoSolicitudPago.esPendiente(estado)
    val esSubsanada: Boolean get() = EstadoSolicitudPago.esSubsanada(estado)
    val esEnRevision: Boolean get() = EstadoSolicitudPago.esEnRevision(estado)
    val esAprobada: Boolean get() = EstadoSolicitudPago.esAprobada(estado)

    companion object {
        fun fromSnapshot(doc: DocumentSnapshot): SolicitudPago? {
            if (!doc.exists()) return null
            val data = doc.data ?: return null

            val rawEstado = (data["estado"] as? String ?: EstadoSolicitudPago.PENDIENTE).uppercase()
            val msgBrixo = (data["mensajeBrixo"] as? String)
                ?: (data["motivoObservacion"] as? String)
                ?: ""

            return SolicitudPago(
                id = doc.id,
                clienteId = data["clienteId"] as? String ?: "",
                nombreFarmacia = data["nombreFarmacia"] as? String ?: "",
                ruc = data["ruc"] as? String ?: "",
                planId = data["planId"] as? String ?: "",
                planNombre = data["planNombre"] as? String ?: "",
                montoReportado = (data["montoReportado"] as? Number)?.toDouble() ?: 0.0,
                banco = data["banco"] as? String ?: "",
                numeroOperacion = data["numeroOperacion"] as? String ?: "",
                comprobanteUrl = data["comprobanteUrl"] as? String ?: "",
                notaAclaratoriaCliente = (data["notaAclaratoriaCliente"] as? String)
                    ?: (data["notaAclaratoria"] as? String)
                    ?: "",
                reportadoPorEmail = data["reportadoPorEmail"] as? String ?: "",
                reportadoPorNombre = data["reportadoPorNombre"] as? String ?: "",
                estado = rawEstado,
                mensajeBrixo = msgBrixo,
                motivoObservacion = msgBrixo,
                atendidoPorEmail = data["atendidoPorEmail"] as? String ?: "",
                fechaReporte = (data["fechaReporte"] as? String) ?: "",
                fechaObservacion = (data["fechaObservacion"] as? String) ?: "",
                createdAt = data["createdAt"],
                updatedAt = data["updatedAt"],
                sincronizadoServidor = !doc.metadata.hasPendingWrites()
            )
        }
    }
}

/**
 * Comando de intención para reportar una nueva solicitud de pago inicial.
 *
 * @param intentoId identidad única y estable de ESTE intento de pago. Se genera una sola vez
 *   cuando la persona toca enviar y viaja con el pago: si hay reintento, doble toque o corte de
 *   red, el sistema reconoce que es el mismo pago y no crea otro. Es la defensa contra duplicados.
 */
data class ReportarPagoComando(
    val clienteId: String,
    val banco: String,
    val numeroOperacion: String,
    val monto: Double,
    val notaAclaratoria: String,
    val intentoId: String = java.util.UUID.randomUUID().toString()
)

/**
 * Comando de intención para subsanar un comprobante observado por BRIXO.
 */
data class SubsanarPagoComando(
    val solicitudId: String,
    val clienteId: String,
    val banco: String,
    val numeroOperacion: String,
    val monto: Double,
    val comprobanteUrlActual: String,
    val notaAclaratoria: String
)
