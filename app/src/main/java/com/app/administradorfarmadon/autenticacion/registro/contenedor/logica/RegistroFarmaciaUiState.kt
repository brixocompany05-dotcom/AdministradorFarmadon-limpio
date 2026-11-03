package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteUi
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos.Paso2UiState

/**
 * Estado Padre Canónico del Registro de Farmacia (R25, SSOT, UDF).
 *
 * MANDA LA REGLA R25 (Modelo Padre-Hijos / Cero Huérfanos):
 * Este objeto inmutable es la única fuente de la verdad (SSOT) que gobierna toda la pantalla del asistente
 * de registro (Paso 1: Datos del Negocio, Paso 2: Planes, Diálogos, Velo de Progreso e Incidentes).
 *
 * Principios UDF y Padre-Hijos cumplidos:
 * 1. Cero estados o banderas locales duplicadas en componentes hijos: la UI únicamente proyecta
 *    este estado y notifica eventos unidireccionales al ViewModel.
 * 2. Las transiciones entre pasos y el progreso de envío actualizan este estado central, garantizando
 *    que ningún componente visual muestre datos inconsistentes o desfasados.
 * 3. En caso de corrección de expediente (`esCorreccion == true`), los campos a corregir y el motivo
 *    se centralizan aquí, alcanzando a todos los pasos en cascada simultánea.
 */
data class RegistroFarmaciaUiState(

    val pasoActual: Int = 1,
    val paso1: Paso1UiState = Paso1UiState(),
    val paso2: Paso2UiState = Paso2UiState(),
    val cargando: Boolean = false,
    val precargandoCorreccion: Boolean = false,
    val exitoso: Boolean = false,
    val incidenteActual: RegistroIncidenteUi? = null,
    val progresoEnvio: Float = 0.0f,
    val mensajeProgreso: String = "",
    val esCorreccion: Boolean = false,
    val uidCorreccion: String? = null,
    val camposACorregir: List<String> = emptyList(),
    val planesRechazados: List<String> = emptyList(),
    val sugerirCambioPlan: Boolean = false,
    val accionSugerida: String? = null,
    val motivoRechazo: String? = null,
    val originalSnapshot: Map<String, Any?> = emptyMap(),
    val versionOriginal: Long = 1L,
    val requestIdCorreccion: String? = null,
)
