package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.app.administradorfarmadon.compartido.sha256

/**
 * Comando unificado de intención para el registro de farmacia (R5, R25).
 *
 * MANDA LA REGLA R25 (Modelo Padre-Hijos / SSOT):
 * Representa la entrada inmutable generada a partir de los datos validados del asistente.
 * Este comando alimenta directamente a [RegistroExpedienteContrato.ParametrosPadre],
 * desde donde se generan en cascada y sin huérfanos todas las ramas de Firestore
 * (`solicitudes`, `usuarios_farmacia`, `historial_tiempo_solicitudes`).
 */
data class RegistroComando(
    val nombreFarmacia: String,
    val dueno: String,
    val email: String,
    val emailHash: String,
    val ruc: String,
    val telefono: String,
    val direccion: String,
    val latitud: Double?,
    val longitud: Double?,
    val planId: String,
    val planNombre: String,
    val precioMensual: Double,
    val paisIso: String,
    val monedaIso: String,
    val monedaSimbolo: String
) {
    /**
     * Construye los parámetros inmutables del Padre para generar el contrato multirrama (R25).
     *
     * @param authUid Identificador Firebase Auth del usuario recién creado.
     * @param planNombreVigente Nombre vigente del plan verificado en la central.
     * @param precioPlanVigente Precio vigente del plan verificado en la central.
     * @param lineaTiempoPrevia Historial conservado si es un reintento tras rechazo previo.
     */
    fun aParametrosPadre(
        authUid: String,
        planNombreVigente: String,
        precioPlanVigente: Double,
        lineaTiempoPrevia: List<*> = emptyList<Any>()
    ): RegistroExpedienteContrato.ParametrosPadre = RegistroExpedienteContrato.ParametrosPadre(
        comando = this,
        authUid = authUid,
        planNombreVigente = planNombreVigente,
        precioPlanVigente = precioPlanVigente,
        lineaTiempoPrevia = lineaTiempoPrevia
    )

    companion object {
        fun desde(paso1: Paso1UiState, plan: PlanSuscripcion?): RegistroComando {
            val emailLimpio = paso1.email.trim().lowercase()
            return RegistroComando(
                nombreFarmacia = paso1.nombreFarmacia.trim(),
                dueno = paso1.dueno.trim(),
                email = emailLimpio,
                emailHash = emailLimpio.sha256(),
                ruc = paso1.ruc.normalizarDocumento(),
                telefono = paso1.telefono.trim(),
                direccion = paso1.direccion.trim(),
                latitud = paso1.latitud,
                longitud = paso1.longitud,
                planId = plan?.id.orEmpty(),
                planNombre = plan?.nombre.orEmpty(),
                precioMensual = plan?.precioMensual ?: 0.0,
                paisIso = paso1.paisIso,
                monedaIso = paso1.monedaIso,
                monedaSimbolo = paso1.monedaSimbolo
            )
        }
    }
}

