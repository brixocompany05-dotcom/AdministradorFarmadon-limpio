package com.app.administradorfarmadon.facturacion.datos

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Resultado de evaluar si un comprobante electrónico en Perú todavía puede anularse
 * mediante **Comunicación de Baja / Resumen Diario (voidBill)** o si, por haber
 * transcurrido más de 7 días calendario desde su emisión en SUNAT, debe emitirse
 * obligatoriamente una **Nota de Crédito Electrónica (tipo 07)**.
 */
data class EvaluacionBajaSunat(
    val bajaPermitida: Boolean,
    val diasTranscurridos: Long,
    val emitidoEnSunat: Boolean,
    val mensajeBloqueo: String? = null
)

/**
 * Regla fiscal única (SSOT) para el plazo legal de anulación directa en SUNAT Perú.
 *
 * Según normativa SUNAT (RS 097-2012/SUNAT y modificatorias), la Comunicación de Baja
 * de facturas o el Resumen Diario de boletas anuladas solo procede hasta el séptimo (7.º)
 * día calendario contado desde el día siguiente de la emisión del comprobante electrónico.
 * Superado ese plazo en zona horaria comercial de Perú, cualquier anulación o devolución
 * total debe emitirse mediante Nota de Crédito Electrónica.
 */
object ReglaBajaSunatPeru {

    /** Límite máximo legal de días calendario para Comunicación de Baja en SUNAT Perú. */
    const val DIAS_LIMITE_COMUNICACION_BAJA: Long = 7L

    /**
     * Calcula los días calendario completos transcurridos entre la fecha de emisión y [ahoraMs]
     * usando la medianoche de [zona] (por defecto `America/Lima`) como corte diario.
     */
    fun diasCalendarioTranscurridos(
        fechaEmisionMs: Long,
        ahoraMs: Long,
        zona: TimeZone = ZonaComercial.horaria()
    ): Long {
        if (fechaEmisionMs <= 0L || ahoraMs <= fechaEmisionMs) return 0L
        val inicioEmision = inicioDeDiaMs(fechaEmisionMs, zona)
        val inicioHoy = inicioDeDiaMs(ahoraMs, zona)
        val diferenciaDias = TimeUnit.MILLISECONDS.toDays(inicioHoy - inicioEmision)
        return diferenciaDias.coerceAtLeast(0L)
    }

    /**
     * Evalúa si el documento [doc] puede anularse mediante Comunicación de Baja al instante [ahoraMs].
     */
    fun evaluarAnulacionBaja(
        doc: FacturacionDocumento,
        ahoraMs: Long,
        zona: TimeZone = ZonaComercial.horaria()
    ): EvaluacionBajaSunat = evaluarAnulacionBaja(
        estadoEnvio = doc.estadoEnvio,
        documentIdProveedor = doc.documentIdProveedor,
        fechaEmisionMs = doc.fechaMs,
        ahoraMs = ahoraMs,
        zona = zona
    )

    /**
     * Evalúa si un comprobante con los metadatos fiscales indicados puede anularse
     * mediante Comunicación de Baja al instante [ahoraMs].
     *
     * Si el comprobante todavía no fue aceptado por APISUNAT/SUNAT (`documentIdProveedor` vacío
     * o `estadoEnvio != ACEPTADO`), la anulación es puramente local y no está sujeta al plazo SUNAT.
     */
    fun evaluarAnulacionBaja(
        estadoEnvio: String,
        documentIdProveedor: String,
        fechaEmisionMs: Long,
        ahoraMs: Long,
        zona: TimeZone = ZonaComercial.horaria()
    ): EvaluacionBajaSunat {
        val emitidoEnSunat = documentIdProveedor.isNotBlank() &&
            estadoEnvio == FacturacionDocumento.ESTADO_ACEPTADO
        val dias = diasCalendarioTranscurridos(fechaEmisionMs, ahoraMs, zona)
        if (!emitidoEnSunat) {
            return EvaluacionBajaSunat(
                bajaPermitida = true,
                diasTranscurridos = dias,
                emitidoEnSunat = false
            )
        }
        if (dias > DIAS_LIMITE_COMUNICACION_BAJA) {
            return EvaluacionBajaSunat(
                bajaPermitida = false,
                diasTranscurridos = dias,
                emitidoEnSunat = true,
                mensajeBloqueo = "Plazo SUNAT vencido (hace $dias días). La Comunicación de Baja " +
                    "solo aplica hasta $DIAS_LIMITE_COMUNICACION_BAJA días calendario; debes emitir " +
                    "una Nota de Crédito Electrónica."
            )
        }
        return EvaluacionBajaSunat(
            bajaPermitida = true,
            diasTranscurridos = dias,
            emitidoEnSunat = true
        )
    }

    private fun inicioDeDiaMs(timestampMs: Long, zona: TimeZone): Long {
        val cal = Calendar.getInstance(zona)
        cal.timeInMillis = timestampMs
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
