package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico

/**
 * Regla única de la presentación física de Crear Producto: el envase manda y
 * la unidad lo sigue.
 *
 * - El envase NUNCA se filtra ni se cambia por la unidad. Su lista solo
 *   respeta la forma farmacéutica cuando la ficha es un medicamento (R18).
 * - La unidad SÍ se filtra por el envase y por la forma farmacéutica, porque
 *   es su consecuencia directa.
 * - Al cambiar de envase, la unidad que la persona ya tenía se conserva
 *   mientras siga siendo válida; si deja de servir, se limpia para que la
 *   persona elija.
 */
object ReglaSeleccionPresentacion {

    /**
     * Unidades de contenido que el envase y la forma farmacéutica admiten.
     *
     * @param empaque Envase elegido (se normaliza dentro del catálogo).
     * @param esMedicamento Si la ficha lleva datos sanitarios.
     * @param formaFarmaceutica Forma elegida; solo manda en medicamentos.
     * @return Unidades compatibles; nunca vacía si el catálogo tiene opciones.
     */
    fun unidadesCompatibles(
        empaque: String,
        esMedicamento: Boolean,
        formaFarmaceutica: String
    ): List<String> {
        val porEmpaque = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaque)
        return if (esMedicamento) {
            CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(formaFarmaceutica, empaque, porEmpaque)
        } else {
            porEmpaque
        }
    }

    /**
     * Unidad que queda al elegir un envase nuevo.
     *
     * La unidad actual manda si sigue sirviendo: cambiar de envase no borra lo
     * que la persona ya había elegido. Si deja de servir, se limpia y queda
     * vacía para que la persona elija; la app no elige otra por ella ni agrega
     * avisos nuevos a la pantalla. Solo en la primera elección (cuando todavía
     * no había unidad) se usa la sugerencia del selector.
     *
     * @param unidadActual Unidad que la ficha tenía antes del cambio.
     * @param unidadSugerida Unidad que propone el selector para el envase nuevo.
     * @param unidadesCompatibles Unidades que el envase nuevo admite.
     * @return La unidad actual si sirve; vacía si no sirve; la sugerida solo
     *         cuando todavía no había una unidad elegida.
     */
    fun unidadQueQueda(
        unidadActual: String,
        unidadSugerida: String,
        unidadesCompatibles: List<String>
    ): String {
        fun sirve(unidad: String): Boolean {
            val limpia = unidad.trim()
            return limpia.isNotBlank() &&
                unidadesCompatibles.any { it.equals(limpia, ignoreCase = true) }
        }

        return when {
            // Primera elección: no había unidad; se propone una compatible.
            unidadActual.isBlank() && sirve(unidadSugerida) -> unidadSugerida.trim()
            // La unidad que la persona ya tenía manda si sigue sirviendo.
            sirve(unidadActual) -> unidadActual.trim()
            // Si no sirve, se limpia: la persona elige. Nunca se elige por ella.
            else -> ""
        }
    }
}
