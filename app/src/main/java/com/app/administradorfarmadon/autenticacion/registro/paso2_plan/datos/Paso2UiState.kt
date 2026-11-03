package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.datos

import com.app.administradorfarmadon.base_datos.PlanSuscripcion

/**
 * Estado hijo del Paso 2 (Selección de Plan) proyectado desde el Padre [RegistroFarmaciaUiState] (R25).
 * Inmutable. No mantiene copias locales de datos del Paso 1: el resumen en pantalla se lee
 * directamente de los atributos del Padre [RegistroFarmaciaUiState.paso1].
 */
data class Paso2UiState(

    val planSeleccionado: PlanSuscripcion? = null,
    val planesDisponibles: List<PlanSuscripcion> = emptyList(),
    val cargandoPlanes: Boolean = true,
    // Causa REAL del fallo de lectura (red/servidor/permisos). null = la lectura
    // no falló: una lista vacía entonces significa "aún no hay planes publicados".
    val errorPlanes: String? = null,
    val aviso: String? = null
)
