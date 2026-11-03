package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.PresentacionSugeridaIa

/**
 * Filtro único de presentaciones que ofrece la ayuda.
 *
 * La ayuda solo sugiere desde su conocimiento general y solo cuando el nombre
 * no trae presentación. Este filtro es la segunda capa anti-invento: deja pasar
 * únicamente lo coherente (envase y unidad del catálogo, que combinan entre sí
 * y cantidad mayor a cero), quita repetidas y corta en [MAX_SUGERENCIAS].
 * Función pura, sin Android ni red: se prueba con tests unitarios.
 */
object FiltroSugerenciaPresentacion {

    /** Máximo de opciones que se ofrecen a la persona (una sola dueña, F1). */
    const val MAX_SUGERENCIAS = 3

    /**
     * Deja solo las presentaciones coherentes de la lista candidata.
     *
     * @param candidatas Presentaciones tal como las devolvió la ayuda.
     * @return Lista limpia, sin repetidas y cortada en [MAX_SUGERENCIAS].
     */
    fun filtrar(candidatas: List<PresentacionSugeridaIa>): List<PresentacionSugeridaIa> {
        if (candidatas.isEmpty()) return emptyList()
        val vistas = LinkedHashSet<String>()
        val limpias = mutableListOf<PresentacionSugeridaIa>()
        for (candidata in candidatas) {
            val empaque = CatalogoEmpaques.normalizarEmpaque(candidata.empaque)
            val unidad = CatalogoEmpaques.normalizarUnidad(candidata.unidadMedida)
            val cantidad = candidata.cantidadContenido.trim().replace(',', '.')
            if (empaque.isBlank() || unidad.isBlank()) continue
            if ((cantidad.toDoubleOrNull() ?: 0.0) <= 0.0) continue
            if (!combinan(empaque, unidad)) continue
            val llave = "${empaque.lowercase()}|${cantidad.lowercase()}|${unidad.lowercase()}"
            if (!vistas.add(llave)) continue
            limpias.add(PresentacionSugeridaIa(empaque, cantidad, unidad))
            if (limpias.size >= MAX_SUGERENCIAS) break
        }
        return limpias
    }

    /**
     * Envase y unidad que el formulario puede sostener juntos (misma mirada que los selectores).
     *
     * Se verifica con la MISMA regla que usa el formulario y el guardado
     * ([CatalogoEmpaques.combinaEnvaseYUnidad]): así lo elegido jamás termina
     * a medias (un campo que se vacía solo) y la app nunca ofrece una
     * presentación que después el formulario vaya a rechazar.
     *
     * @param empaque Envase ya normalizado del catálogo.
     * @param unidad Unidad ya normalizada del catálogo.
     * @return true si combinan y la opción puede ofrecerse.
     */
    private fun combinan(empaque: String, unidad: String): Boolean =
        CatalogoEmpaques.combinaEnvaseYUnidad(empaque, unidad)
}
