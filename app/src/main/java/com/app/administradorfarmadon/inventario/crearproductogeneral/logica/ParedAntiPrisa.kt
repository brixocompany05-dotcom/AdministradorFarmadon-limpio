package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Campo de la ficha que la persona debe revisar antes de guardar.
 *
 * Solo hay dos: la condición de venta (con receta o no) y el principio activo.
 * La categoría queda fuera a propósito: un error ahí se arregla renombrando,
 * sin frenar el alta.
 */
enum class CampoParedAntiPrisa {
    CONDICION_VENTA,
    PRINCIPIO_ACTIVO
}

/**
 * Resultado de la regla anti-prisa: si la espera está activa y qué revisar.
 *
 * @param activa true cuando el guardado debe esperar una revisión.
 * @param campo Dato que la persona debe revisar.
 */
data class EstadoParedAntiPrisa(
    val activa: Boolean,
    val campo: CampoParedAntiPrisa
)

/**
 * Dueño único de la regla anti-prisa del guardado (R25).
 *
 * Si la ficha está completa y la ayuda puso la condición de venta o el
 * principio activo, el botón Guardar espera 3 segundos y recuerda qué revisar:
 * son decisiones sanitarias que la persona, no la máquina, debe confirmar.
 * La regla es pura: se prueba sin Compose y sin red.
 */
object ReglaParedAntiPrisa {

    /**
     * Evalúa si la espera anti-prisa aplica a la ficha actual.
     *
     * @param state Estado actual de la ficha.
     * @return Si la espera está activa y qué campo debe revisarse.
     */
    fun evaluar(state: CrearProductoUiState): EstadoParedAntiPrisa {
        val condicionDeIa = state.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_CLASIFICACION)
        val principioDeIa = state.camposRellenadosIa.contains(ReglaAplicacionIa.CAMPO_PRINCIPIO)
        val activa = state.listoParaGuardar && (condicionDeIa || principioDeIa)
        val campo = if (condicionDeIa) {
            CampoParedAntiPrisa.CONDICION_VENTA
        } else {
            CampoParedAntiPrisa.PRINCIPIO_ACTIVO
        }
        return EstadoParedAntiPrisa(activa, campo)
    }
}
