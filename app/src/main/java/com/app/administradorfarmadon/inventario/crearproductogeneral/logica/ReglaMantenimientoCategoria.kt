package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Puerta única de las decisiones de mantenimiento del diccionario.
 * Pura, sin Android ni red: renombrar y unir se deciden aquí,
 * los repositorios solo ejecutan. Probada para no dejar huecos.
 */
object ReglaMantenimientoCategoria {

    /** Lo que hay que hacer con un renombre, decidido en seco. */
    sealed interface PlanRenombre {
        /** Misma llave: solo cambia el texto mostrado. */
        data class SoloTexto(val canonico: String) : PlanRenombre
        /** Otra llave existente: mover productos y borrar origen (es un merge). */
        data class MoverAExistente(val destino: CategoriaProducto) : PlanRenombre
        /** Otra llave nueva: crear destino, mover, borrar origen. */
        data class CrearYMover(val llaveNueva: String, val canonico: String) : PlanRenombre
        /** No se puede: motivo real para la persona. */
        data class Bloqueado(val motivo: String) : PlanRenombre
    }

    fun planRenombre(
        origen: CategoriaProducto,
        nombreNuevo: String,
        diccionario: List<CategoriaProducto>
    ): PlanRenombre {
        val limpio = CatalogoEmpaques.limpiarCategoria(nombreNuevo)
        if (limpio.isBlank()) return PlanRenombre.Bloqueado("Escribe el nombre nuevo de la categoría.")
        val llaves = CatalogoEmpaques.llavesCandidatas(limpio)
        if (llaves.isEmpty()) return PlanRenombre.Bloqueado("Ese nombre no es una categoría válida.")
        val existente = diccionario.firstOrNull { d ->
            d.id != origen.id && CatalogoEmpaques.llavesCandidatas(d.nombre).any { it in llaves }
        }
        if (existente != null) return PlanRenombre.MoverAExistente(existente)
        val llaveNueva = CatalogoEmpaques.llaveCategoria(limpio)
        if (llaveNueva == origen.id) return PlanRenombre.SoloTexto(limpio)
        return PlanRenombre.CrearYMover(llaveNueva, limpio)
    }

    /** Unir solo vale entre distintas: la origen desaparece dentro del destino. */
    fun validarUnion(origen: CategoriaProducto, destino: CategoriaProducto): String? {
        if (origen.id == destino.id) return "Elige una categoría distinta para unir."
        return null
    }

    /** Coincidencias del diccionario para elegir destino (sin la origen). */
    fun destinosParaUnir(
        origen: CategoriaProducto,
        texto: String,
        diccionario: List<CategoriaProducto>,
        limite: Int = 50
    ): List<CategoriaProducto> {
        val q = CatalogoEmpaques.llaveCategoria(texto)
        return diccionario
            .filter { it.id != origen.id }
            .filter { q.isBlank() || CatalogoEmpaques.llaveCategoria(it.nombre).contains(q) }
            .take(limite)
    }
}
