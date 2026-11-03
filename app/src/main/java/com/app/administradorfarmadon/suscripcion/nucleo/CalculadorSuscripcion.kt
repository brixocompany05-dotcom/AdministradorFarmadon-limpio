package com.app.administradorfarmadon.suscripcion.nucleo

import com.app.administradorfarmadon.compartido.logica.FechasUtils
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class CalculoEstadoSuscripcion(
    val estado: String,
    val esPrueba: Boolean,
    val esCortesia: Boolean,
    val beneficioValor: Int,
    val ahoraMs: Long,
    val fFinMs: Long,
    val finPruebaMs: Long,
    val diasRestantes: Int
)

/**
 * Lógica pura de cálculo para el ciclo y estado de la suscripción (Clean Architecture R5).
 * Replica fielmente las reglas de contrato y vigencia de BRIXO.
 * 100% JVM puro, desacoplado y testeable.
 */
object CalculadorSuscripcion {
    /**
     * Días de anticipación al vencimiento en los que BRIXO acepta el comprobante de pago.
     * Regla de negocio unificada por BRIXO: UNA sola ventana de 7 días para el pago, el
     * estado "por_vencer" y el aviso al cliente. Antes el pago abría a 5 y el aviso a 7, y eso
     * confundía: el aviso apuraba varios días antes de que se pudiera pagar.
     */
    const val DIAS_VENTANA_PAGO = 7

    /** Días previos al vencimiento en los que se avisa al cliente: la misma ventana única. */
    const val DIAS_VENTANA_AVISO = DIAS_VENTANA_PAGO

    private const val MS_POR_DIA = 24L * 60 * 60 * 1000

    private val TIMEZONE_LIMA = ZonaComercial.horaria()

    /**
     * ¿Está la farmacia dentro de la ventana de aviso preventivo?
     *
     * Se mide el tiempo restante real, no días truncados: así el día final también avisa
     * y un plan con más de 7 días por delante todavía no avisa.
     */
    fun enVentanaAvisoPreventivo(fechaFinMs: Long, ahoraMs: Long): Boolean {
        if (fechaFinMs <= ahoraMs) return false
        return fechaFinMs - ahoraMs <= DIAS_VENTANA_AVISO * MS_POR_DIA
    }

    /**
     * Milisegundos que faltan para entrar a la ventana única de 7 días.
     *
     * Sirve para programar una reevaluación justo al cruzar el umbral cuando la
     * tablet queda abierta sin cambios en Firebase. Si ya está dentro, vencida
     * o sin fecha, no hay nada que esperar y devuelve -1.
     *
     * @param fechaFinMs vencimiento del contrato en milisegundos.
     * @param ahoraMs hora actual del servidor en milisegundos.
     * @return Espera en ms hasta el umbral, o -1 si no corresponde esperar.
     */
    fun msParaInicioVentana(fechaFinMs: Long, ahoraMs: Long): Long {
        if (fechaFinMs <= 0L || fechaFinMs <= ahoraMs) return -1L
        val espera = fechaFinMs - DIAS_VENTANA_AVISO * MS_POR_DIA - ahoraMs
        return if (espera > 0L) espera else -1L
    }

    /**
     * ¿BRIXO acepta el comprobante de pago en este momento?
     *
     * Regla vigente: se cuentan días COMPLETOS restantes y se acepta mientras esa cuenta
     * no pase de [DIAS_VENTANA_PAGO]. Un contrato ya vencido siempre está en ventana.
     */
    fun enVentanaPago(fechaFinMs: Long, ahoraMs: Long): Boolean {
        if (fechaFinMs <= 0L) return false
        val diasCompletosRestantes = (fechaFinMs - ahoraMs) / MS_POR_DIA
        return diasCompletosRestantes <= DIAS_VENTANA_PAGO
    }

    fun calcular(
        fechaInicio: Date?,
        fechaFin: Date?,
        fechaFinOriginal: Date?,
        esPrueba: Boolean,
        diasPruebaContratados: Int,
        periodo: String,
        beneficioTipo: String,
        beneficioValor: Int,
        ahoraMs: Long
    ): CalculoEstadoSuscripcion {
        val inicioMs = fechaInicio?.time ?: 0L
        val finMs = fechaFin?.time ?: 0L
        val finOriginalMs = fechaFinOriginal?.time ?: 0L

        // Sin fechas -> no hay suscripción que evaluar.
        if (inicioMs == 0L || finMs == 0L) {
            return CalculoEstadoSuscripcion("sin_suscripcion", false, false, 0, ahoraMs, 0L, 0L, 0)
        }

        val diasRestantes = if (finMs > ahoraMs) {
            ((finMs - ahoraMs) / MS_POR_DIA).toInt()
        } else 0

        // Aún no inicia: respetamos la etiqueta histórica del documento.
        if (ahoraMs < inicioMs) {
            return CalculoEstadoSuscripcion("activa", false, false, 0, ahoraMs, finMs, 0L, diasRestantes)
        }

        val finPruebaMs = if (diasPruebaContratados > 0 && inicioMs > 0L) {
            inicioMs + (diasPruebaContratados.toLong() * MS_POR_DIA)
        } else 0L

        // 1) PRUEBA: ventana [inicio, inicio + diasPrueba] inclusiva (borde <=, igual que BRIXO).
        if (esPrueba && diasPruebaContratados > 0 && ahoraMs <= finPruebaMs) {
            return CalculoEstadoSuscripcion("prueba", true, false, 0, ahoraMs, finMs, finPruebaMs, diasRestantes)
        }

        // 2) Plan gratuito: activo durante su ventana, vencido después.
        if (periodo.equals("gratis", ignoreCase = true)) {
            val estado = if (ahoraMs <= finMs) "activa" else "vencida"
            return CalculoEstadoSuscripcion(estado, false, false, 0, ahoraMs, finMs, finPruebaMs, diasRestantes)
        }

        // 3) Cortesía otorgada por BRIXO (beneficio DIAS_GRATIS) que es lo que da acceso hoy.
        //    SOLO cuenta si la fechaFin ORIGINAL ya venció.
        val cortesiaVigente = beneficioTipo == "DIAS_GRATIS" && beneficioValor > 0
            && ahoraMs <= finMs
            && (finOriginalMs == 0L || ahoraMs > finOriginalMs)
        if (cortesiaVigente) {
            return CalculoEstadoSuscripcion("cortesia", false, true, beneficioValor, ahoraMs, finMs, finPruebaMs, diasRestantes)
        }

        // 4) Plan pagado vigente (incluye renovaciones que extendieron fechaFin).
        if (ahoraMs <= finMs) {
            val estado = if (diasRestantes <= DIAS_VENTANA_PAGO) "por_vencer" else "activa"
            return CalculoEstadoSuscripcion(estado, false, false, 0, ahoraMs, finMs, finPruebaMs, diasRestantes)
        }

        // 5) Sin acceso.
        return CalculoEstadoSuscripcion("vencida", false, false, 0, ahoraMs, finMs, finPruebaMs, 0)
    }

    fun traducirConcepto(accion: String?): String = when (accion) {
        "RENOVAR_SUSCRIPCION", "RENOVAR" -> "Renovación Mensual de Servicio"
        "ACTUALIZAR_SALDO" -> "Abono / Actualización de Saldo"
        "EXTENDER_SUSCRIPCION", "EXTENDER" -> "Días de Cortesía / Extensión"
        "CAMBIO_PLAN" -> "Actualización de Plan Comercial"
        "APROBAR_SOLICITUD_FARMACIA", "ALTA_INICIAL" -> "Alta Inicial y Activación de Servicio"
        else -> "Registro de Pago y Servicio"
    }

    /**
     * Lector único de fechas del contrato (R25: Padre canónico).
     *
     * Delega en [FechasUtils.parsearFecha] para no mantener dos lectores que
     * puedan contradecirse (la pausa se degradaba a Suspendido cuando el
     * formateo no entendía milisegundos ni "yyyy-MM-dd").
     */
    fun parsearFecha(valor: Any?): Date? = FechasUtils.parsearFecha(valor)

    fun formatearFecha(date: Date?): String {
        if (date == null) return "—"
        val sdf = SimpleDateFormat("dd 'de' MMMM, yyyy", Locale.forLanguageTag("es-PE")).apply {
            timeZone = TIMEZONE_LIMA
        }
        return sdf.format(date)
    }
}
