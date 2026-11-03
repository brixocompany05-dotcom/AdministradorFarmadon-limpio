package com.app.administradorfarmadon.suscripcion.reportepago.logica

import com.app.administradorfarmadon.suscripcion.reportepago.modelo.EstadoSolicitudPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SolicitudPago

/**
 * Resultado sellado de la validación de negocio para reportar o subsanar un pago.
 */
sealed interface ValidacionReporteResult {
    data object Valido : ValidacionReporteResult
    data class Invalido(val motivo: String) : ValidacionReporteResult
}

/**
 * Validador puro de lógica de negocio para solicitudes de pago (Domain Logic).
 * Totalmente desacoplado de Compose y de Android Framework, 100% testeable en JVM.
 */
object ValidadorReportePago {

    /**
     * Decide si una constancia puede enviarse a BRIXO.
     *
     * La única prueba válida del pago es el Nº de operación: sin número no se
     * envía, aunque exista un comprobante anterior. Revisa farmacia, banco,
     * monto, nota cuando BRIXO observó, constancia en curso y duplicados.
     *
     * @param clienteId farmacia en sesión.
     * @param bancoSeleccionado banco elegido por la persona.
     * @param numeroOperacion Nº de operación escrito por la persona.
     * @param notaAclaratoria explicación para BRIXO.
     * @param monto monto del plan a reportar.
     * @param bancosDisponibles bancos publicados por BRIXO.
     * @param hayBancosPublicados si BRIXO publicó cuentas.
     * @param errorCanales causa real si las cuentas no cargaron.
     * @param solicitudActual última constancia conocida, si hay.
     * @return Valido o el motivo real del rechazo.
     */
    fun validar(
        clienteId: String,
        bancoSeleccionado: String,
        numeroOperacion: String,
        notaAclaratoria: String,
        monto: Double,
        bancosDisponibles: List<String>,
        hayBancosPublicados: Boolean,
        errorCanales: String?,
        solicitudActual: SolicitudPago?
    ): ValidacionReporteResult {
        if (clienteId.isBlank()) {
            return ValidacionReporteResult.Invalido("No se pudo identificar la farmacia en sesión.")
        }

        if (!hayBancosPublicados) {
            return ValidacionReporteResult.Invalido(
                errorCanales ?: "BRIXO no ha creado cuentas para elegir. Contacta a BRIXO."
            )
        }

        val bancoLimpio = bancoSeleccionado.trim()
        if (bancoLimpio.isBlank() || bancosDisponibles.none { it.equals(bancoLimpio, ignoreCase = true) }) {
            return ValidacionReporteResult.Invalido("Selecciona el banco que usaste.")
        }

        val estaObservada = solicitudActual?.estaObservada == true
        if (estaObservada && notaAclaratoria.trim().isBlank()) {
            return ValidacionReporteResult.Invalido("Ingresa una explicación o nota aclaratoria para BRIXO.")
        }

        if (monto <= 0.0) {
            return ValidacionReporteResult.Invalido("No pudimos determinar el monto de tu plan. Revisa tu conexión a internet.")
        }

        if (numeroOperacion.trim().isBlank()) {
            return ValidacionReporteResult.Invalido("Ingresa el Nº de operación de tu pago.")
        }

        val estadoEnCurso = solicitudActual?.estado?.uppercase() ?: ""
        if (EstadoSolicitudPago.esPendiente(estadoEnCurso)) {
            return ValidacionReporteResult.Invalido("Ya tienes una constancia en revisión por BRIXO. Espera su validación antes de enviar otra.")
        }
        if (EstadoSolicitudPago.esSubsanada(estadoEnCurso)) {
            return ValidacionReporteResult.Invalido("Tu constancia corregida está en revisión. Espera la respuesta antes de enviar otra.")
        }

        // El mismo número de operación de una constancia YA APROBADA no se vuelve a reportar:
        // es el mismo pago bancario. Sin esta revisión, el mismo comprobante podía reportarse
        // otro día y generar un segundo cobro de la plata. (BrixoPanel ya rechaza el duplicado;
        // aquí se avisa del lado de quien envía, antes de que llegue.)
        val opNueva = numeroOperacion.trim().uppercase()
        val opPrevia = solicitudActual?.numeroOperacion?.trim()?.uppercase() ?: ""
        if (opNueva.isNotBlank() && opNueva == opPrevia && EstadoSolicitudPago.esAprobada(estadoEnCurso)) {
            return ValidacionReporteResult.Invalido("Ese número de operación ya fue aprobado en un pago anterior. Si es un pago nuevo, corrige el número; si es el mismo, no hace falta reportarlo otra vez.")
        }

        return ValidacionReporteResult.Valido
    }
}
