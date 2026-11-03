package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteTipo

/**
 * Resultado lógico del alta de una farmacia nueva: o quedó completo o queda el
 * motivo exacto para mostrar en pantalla (verdad visible, sin inventar éxito).
 */
sealed interface RegistroAltaFarmaciaResultado {

    /** El expediente se guardó por completo y la sesión quedó cerrada. */
    data object Exitoso : RegistroAltaFarmaciaResultado

    /** Falló el envío; el motivo es el aviso que la persona verá. */
    data class Fallo(
        val tipo: RegistroIncidenteTipo,
        val customMensaje: String? = null,
        val codigo: String? = null
    ) : RegistroAltaFarmaciaResultado
}
