package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto

/**
 * Identidad de las categorías de la farmacia. Única responsable de decidir si
 * un nombre escrito por una persona es una categoría que YA existe, una que se
 * PARECE a otra o una genuinamente NUEVA.
 *
 * Separación de responsabilidades (R25):
 * - **Aquí** vive la comparación de nombres y la decisión completa: tildes,
 *   mayúsculas, signos, palabras sin peso, plural por palabra y distancia de
 *   tecleo.
 * - **El catálogo de empaques** sigue siendo el dueño de los envases, las
 *   unidades y la llave histórica del documento; esta regla no lo usa para
 *   comparar.
 * - **El repositorio** es el único dueño de los ids y de las llaves al crear.
 * - **El ViewModel** solo mira el resultado y actúa; no orquesta reglas.
 *
 * Es puro: sin Android, sin Firebase y sin reloj. Se prueba sin emulador.
 */
object IdentidadCategoria {

    /**
     * Resultado de comparar un nombre escrito con el diccionario de la farmacia.
     */
    sealed interface Resolucion {
        /** Ya existe y es la misma: se usa su nombre canónico y su id. */
        data class Existente(val categoria: CategoriaProducto) : Resolucion

        /** Se parece a una existente (1-2 letras): la persona decide. */
        data class Parecida(val categoria: CategoriaProducto) : Resolucion

        /** No hay nada parecido: nace una categoría nueva al guardar. */
        data object Nueva : Resolucion
    }

    /**
     * Palabras que no cambian la identidad de una categoría.
     *
     * "Cuidado de la Piel" y "Cuidado Piel" nombran lo mismo: las
     * preposiciones y artículos se ignoran SOLO al comparar. El nombre visible
     * que escribe la persona nunca se toca.
     */
    private val PALABRAS_SIN_PESO = setOf(
        "de", "del", "la", "el", "los", "las", "para", "y", "con", "en", "al", "por"
    )

    /**
     * Clave de comparación de un nombre de categoría.
     *
     * Normaliza tildes, mayúsculas y signos, ignora palabras sin peso y lleva
     * cada palabra a su singular aproximado. Así "Cremas Dentales",
     * "crema dental" y "Crémas Dental" producen la misma clave.
     *
     * No es la llave del documento: sirve solo para comparar nombres.
     *
     * @param nombre Nombre tal como se escribió.
     * @return Clave de comparación (vacía si no queda nada útil).
     */
    fun clave(nombre: String): String {
        val sinTildes = java.text.Normalizer.normalize(nombre.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        val palabras = sinTildes.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() && it !in PALABRAS_SIN_PESO }
            .map(::singularAproximado)
        return palabras.joinToString("-").take(60)
    }

    /**
     * Dice si dos claves de [clave] representan la misma categoría.
     *
     * Además de la igualdad exacta, une las que solo difieren en los
     * separadores ("anti-inflamatorio" y "antiinflamatorio"), que en el
     * mostrador se escriben de las dos formas.
     *
     * @param claveA Primera clave.
     * @param claveB Segunda clave.
     * @return true si representan la misma categoría.
     */
    fun esLaMismaClave(claveA: String, claveB: String): Boolean {
        if (claveA.isBlank() || claveB.isBlank()) return false
        if (claveA == claveB) return true
        return claveA.replace("-", "") == claveB.replace("-", "")
    }

    /**
     * Decide qué hacer con el nombre escrito, en un solo lugar.
     *
     * El orden importa: primero el nombre exacto (manda el canónico), luego la
     * misma clave (plural, tildes, palabras sin peso) y recién al final el
     * parecido. Una categoría que se une sola jamás se pregunta.
     *
     * @param nombre Categoría tal como la escribió la persona.
     * @param diccionario Categorías reales de la farmacia.
     * @return Existente, Parecida o Nueva.
     */
    fun resolver(nombre: String, diccionario: List<CategoriaProducto>): Resolucion {
        val texto = nombre.trim()
        if (texto.isBlank() || diccionario.isEmpty()) return Resolucion.Nueva
        diccionario.firstOrNull { it.nombre.trim().equals(texto, ignoreCase = true) }
            ?.let { return Resolucion.Existente(it) }
        val claveNueva = clave(texto)
        if (claveNueva.isNotBlank()) {
            diccionario.firstOrNull { esLaMismaClave(claveNueva, clave(it.nombre)) }
                ?.let { return Resolucion.Existente(it) }
        }
        val cercana = masCercana(texto, diccionario)
        return if (cercana != null) Resolucion.Parecida(cercana) else Resolucion.Nueva
    }

    /**
     * Categoría existente más cercana al texto (0-2 cambios), o null.
     *
     * Se compara con [IdentidadProductoHelper.distanciaDamerau]: un cruce de
     * dos letras cuenta como un solo error, que es el tecleo más común. Es
     * privada: la decisión completa sale siempre por [resolver], para que
     * ningún llamador tenga que combinar reglas por su cuenta.
     *
     * @param nombre Categoría tal como se escribió.
     * @param diccionario Categorías reales de la farmacia.
     * @return La existente más cercana, o null si no hay ninguna.
     */
    private fun masCercana(nombre: String, diccionario: List<CategoriaProducto>): CategoriaProducto? {
        val texto = nombre.trim()
        val claveNueva = clave(texto)
        if (claveNueva.length < 4) return null
        var mejor: CategoriaProducto? = null
        var mejorDist = Int.MAX_VALUE
        for (cat in diccionario) {
            if (cat.nombre.trim().equals(texto, ignoreCase = true)) continue
            val claveCat = clave(cat.nombre)
            if (claveCat.isBlank()) continue
            if (kotlin.math.abs(claveCat.length - claveNueva.length) > 2) continue
            val d = IdentidadProductoHelper.distanciaDamerau(claveNueva, claveCat)
            if (d in 0..2 && d < mejorDist) {
                mejorDist = d
                mejor = cat
            }
        }
        return mejor
    }

    /**
     * Singular aproximado de UNA palabra, solo para comparar categorías.
     *
     * Cubre el plural español común ("cremas" → "crema", "dentales" →
     * "dental", "jabones" → "jabón") y respeta las palabras que ya terminan en
     * "s" sin ser plural ("dosis", "caries", "virus"). No es un analizador
     * morfológico completo: si la palabra es rara, se deja tal cual y el
     * parecido se pregunta, nunca se une a la fuerza.
     *
     * @param palabra Palabra ya normalizada (minúsculas, sin tildes).
     * @return La palabra o su singular aproximado.
     */
    private fun singularAproximado(palabra: String): String {
        if (palabra.length <= 3) return palabra
        if (palabra.endsWith("sis") || palabra.endsWith("ies") ||
            palabra.endsWith("us") || palabra.endsWith("is")
        ) {
            return palabra
        }
        if (palabra.endsWith("es")) {
            val raiz = palabra.dropLast(2)
            if (raiz.isNotEmpty() && raiz.last() in "lnrdjsz") return raiz
        }
        if (palabra.endsWith("s") && !palabra.endsWith("ss")) {
            val raiz = palabra.dropLast(1)
            if (raiz.isNotEmpty() && raiz.last() in "aeiou") return raiz
        }
        return palabra
    }
}
