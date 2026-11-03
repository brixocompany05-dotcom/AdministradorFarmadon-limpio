package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteAccion
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteUi

/**
 * Incidentes del registro: muestra el aviso y ejecuta la salida que la
 * persona elige. Un aviso informa, no persigue: se descarta con un toque.
 *
 * "Reintentar" repite la acción del paso donde se está (avanzar o enviar, de
 * alta o de corrección) — nunca otra cosa. La pantalla decide cuál es.
 */
class GestorIncidentesRegistro(
    private val leer: () -> RegistroFarmaciaUiState,
    private val actualizar: ((RegistroFarmaciaUiState) -> RegistroFarmaciaUiState) -> Unit,
    private val alReintentar: () -> Unit,
    private val alRecargarSolicitud: (String) -> Unit
) {

    /** Quita el aviso de la pantalla sin ejecutar ninguna acción. */
    fun descartar() {
        actualizar { it.copy(incidenteActual = null) }
    }

    /**
     * Ejecuta la salida que la persona eligió: ir al login, contactar soporte,
     * reintentar, elegir otro plan, corregir o recargar la solicitud.
     *
     * @param accion            salida elegida en el aviso.
     * @param navigateToLogin   lleva a la pantalla de inicio de sesión.
     * @param onSoporteClick    abre el contacto con soporte de BRIXO.
     */
    fun ejecutar(
        accion: RegistroIncidenteAccion,
        navigateToLogin: () -> Unit,
        onSoporteClick: (RegistroIncidenteUi) -> Unit
    ) {
        val incidente = leer().incidenteActual
        descartar()
        when (accion) {
            RegistroIncidenteAccion.ContactarSoporte -> {
                incidente?.let { onSoporteClick(it) }
            }

            RegistroIncidenteAccion.IrALogin -> navigateToLogin()
            RegistroIncidenteAccion.Reintentar -> alReintentar()

            RegistroIncidenteAccion.ElegirOtroPlan -> {
                actualizar { it.copy(pasoActual = 2, paso2 = it.paso2.copy(planSeleccionado = null)) }
            }

            RegistroIncidenteAccion.VolverYCorregir -> actualizar { it.copy(pasoActual = 1) }
            RegistroIncidenteAccion.Descartar -> {}

            RegistroIncidenteAccion.RecargarSolicitud -> {
                val uid = leer().uidCorreccion
                if (uid != null) alRecargarSolicitud(uid)
            }
        }
    }
}
