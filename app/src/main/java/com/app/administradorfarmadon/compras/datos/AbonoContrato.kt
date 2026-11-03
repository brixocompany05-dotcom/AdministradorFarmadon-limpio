package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle

/**
 * Contrato Padre Canónico de Abonos de Factura de Compra (R25 - SSOT).
 *
 * Centraliza la estructura inmutable y la huella criptográfica de todo abono registrado
 * en una factura comercial de compra. Cualquier inserción, migración o anulación de abono
 * DEBE originarse en este contrato para evitar mapas artesanales desfasados o campos huérfanos.
 *
 * Cumple con R25 (Single Source of Truth), R9 (Atomicidad) y F2 (Reloj del servidor).
 * Código 100% JVM puro desacoplado de Android y Firestore.
 */
object AbonoContrato {

    /** Llaves siempre presentes en el mapa de abono, en orden de persistencia. */
    val LLAVES: List<String> = listOf(
        "id",
        "fechaLegible",
        "fechaMs",
        "monto",
        "metodoPago",
        "numeroOperacion",
        "pagos",
        "usuarioNombre",
        "usuarioEmail",
        "notas",
        "anulado",
        "anuladoPorNombre",
        "anuladoPorEmail",
        "anuladoElLegible",
        "motivoAnulacion",
        "huella"
    )

    /**
     * Llaves opcionales del mapa de abono, en orden de persistencia.
     *
     * Solo se agregan cuando el valor no está en blanco (los lectores las
     * tratan como ausentes con equivalencia a vacío).
     */
    val LLAVES_OPCIONALES: List<String> = listOf(
        "motivo",
        "facturaNumero"
    )

    /**
     * Construye el mapa canónico de un abono para persistencia en Firestore (R25).
     *
     * @param id Identificador único de la operación de abono (UUID / operacionId).
     * @param fechaLegible Fecha en formato legible para la persona (dd/MM/yyyy HH:mm).
     * @param fechaMs Fecha en milisegundos para ordenamiento cronológico.
     * @param monto Monto total abonado en esta operación.
     * @param metodoPago Nombre o identificador del método principal de pago.
     * @param numeroOperacion Número de operación, comprobante bancario o referencia.
     * @param pagos Desglose de pagos mixtos (si aplica).
     * @param usuarioNombre Nombre del operador que registra la acción.
     * @param usuarioEmail Correo electrónico del operador autenticado.
     * @param notas Observaciones o notas adicionales del pago.
     * @param motivo Motivo descriptivo opcional para auditoría de compras.
     * @param facturaNumero Número de la factura afectada.
     * @param anulado Indicador de estado de anulación.
     * @param anuladoPorNombre Nombre de quien anuló el abono (si aplica).
     * @param anuladoPorEmail Correo de quien anuló el abono (si aplica).
     * @param anuladoElLegible Fecha legible de anulación (si aplica).
     * @param motivoAnulacion Motivo formal de la anulación (si aplica).
     * @param huellaFija Huella precalculada o manual (ej. migraciones legadas). Si es null se calcula automáticamente.
     * @return Mapa canónico inmutable con todas las llaves esperadas.
     */
    @Suppress("LongParameterList")
    fun abono(
        id: String,
        fechaLegible: String,
        fechaMs: Long,
        monto: Double,
        metodoPago: String,
        numeroOperacion: String = "",
        pagos: List<PagoDetalle> = emptyList(),
        usuarioNombre: String,
        usuarioEmail: String,
        notas: String = "",
        motivo: String = "",
        facturaNumero: String = "",
        anulado: Boolean = false,
        anuladoPorNombre: String = "",
        anuladoPorEmail: String = "",
        anuladoElLegible: String = "",
        motivoAnulacion: String = "",
        huellaFija: String? = null
    ): Map<String, Any> {
        val huella = huellaFija ?: CalculoFinancieroFactura.generarHuellaAbono(
            monto = monto,
            metodoPago = metodoPago,
            numeroOperacion = numeroOperacion,
            pagos = pagos,
            usuarioEmail = usuarioEmail,
            notas = notas
        )
        val mapa = mutableMapOf<String, Any>(
            "id" to id,
            "fechaLegible" to fechaLegible,
            "fechaMs" to fechaMs,
            "monto" to monto,
            "metodoPago" to metodoPago,
            "numeroOperacion" to numeroOperacion,
            "pagos" to pagos.map { p ->
                mapOf(
                    "metodoPago" to p.metodoPago,
                    "monto" to p.monto,
                    "numeroOperacion" to p.numeroOperacion
                )
            },
            "usuarioNombre" to usuarioNombre,
            "usuarioEmail" to usuarioEmail,
            "notas" to notas,
            "anulado" to anulado,
            "anuladoPorNombre" to anuladoPorNombre,
            "anuladoPorEmail" to anuladoPorEmail,
            "anuladoElLegible" to anuladoElLegible,
            "motivoAnulacion" to motivoAnulacion,
            "huella" to huella
        )
        if (motivo.isNotBlank()) {
            mapa["motivo"] = motivo
        }
        if (facturaNumero.isNotBlank()) {
            mapa["facturaNumero"] = facturaNumero
        }
        return mapa
    }

    /**
     * Clona un mapa canónico de abono marcándolo como anulado de forma conservadora (R25 / R3).
     *
     * El rastro original del abono (id, montos, pagos, huella) se conserva intacto
     * y se añaden los metadatos de auditoría de anulación requeridos.
     *
     * @param abonoMap Mapa original del abono extraído de Firestore.
     * @param usuarioNombre Nombre del operador que anula la factura/abono.
     * @param usuarioEmail Correo del operador autenticado.
     * @param fechaLegible Fecha en formato legible del momento de anulación.
     * @param motivoAnulacion Justificación auditada de la anulación.
     * @return Nuevo mapa de abono marcado como anulado.
     */
    fun anularAbono(
        abonoMap: Map<String, Any>,
        usuarioNombre: String,
        usuarioEmail: String,
        fechaLegible: String,
        motivoAnulacion: String
    ): Map<String, Any> {
        val clon = abonoMap.toMutableMap()
        clon["anulado"] = true
        clon["anuladoPorNombre"] = usuarioNombre
        clon["anuladoPorEmail"] = usuarioEmail
        clon["anuladoElLegible"] = fechaLegible
        clon["motivoAnulacion"] = motivoAnulacion
        return clon
    }
}
