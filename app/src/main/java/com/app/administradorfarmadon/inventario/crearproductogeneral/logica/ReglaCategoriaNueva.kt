package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques

/**
 * Freno anti-basura al crear categoría.
 * Si el texto nuevo está a 1-2 letras de una existente, se frena nombrando
 * la sospechosa. Solo nace basura a propósito (segundo intento).
 */
object ReglaCategoriaNueva {

    /**
     * Existente a 1-2 letras del texto nuevo (en llave, longitud >= 4),
     * o null si es genuinamente nueva. Si se uniría sola al guardar
     * (misma llave o plural), pasa callada: avisar sería ruido.
     */
    fun cercanaA(
        textoNuevo: String,
        diccionario: List<CategoriaProducto>
    ): CategoriaProducto? {
        val candidatas = CatalogoEmpaques.llavesCandidatas(textoNuevo)
        if (candidatas.isEmpty()) return null
        if (diccionario.any { it.id in candidatas }) return null
        val llaveNueva = CatalogoEmpaques.llaveCategoria(textoNuevo)
        if (llaveNueva.length < 4) return null
        var mejor: CategoriaProducto? = null
        var mejorDist = Int.MAX_VALUE
        for (cat in diccionario) {
            val llave = CatalogoEmpaques.llaveCategoria(cat.nombre)
            if (llave.isBlank() || llave == llaveNueva) continue
            if (kotlin.math.abs(llave.length - llaveNueva.length) > 2) continue
            val d = IdentidadProductoHelper.distancia(llaveNueva, llave)
            if (d in 1..2 && d < mejorDist) {
                mejorDist = d
                mejor = cat
            }
        }
        return mejor
    }
}
