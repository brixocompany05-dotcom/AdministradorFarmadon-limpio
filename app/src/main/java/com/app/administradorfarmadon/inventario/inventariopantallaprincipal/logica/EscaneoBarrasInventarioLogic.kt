package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper

/**
 * Reglas puras de la pistola lectora en la pantalla principal de Inventario.
 *
 * Son dos decisiones distintas y cada una tiene su única dueña aquí:
 * 1. ¿El código que disparó la pistola es de UN producto de la sede? Entonces
 *    su ficha se abre sola, sin que la persona tenga que tocar la fila.
 * 2. ¿El texto que quedó en el buscador parece un código de barras que nadie
 *    tiene? Entonces se ofrece crearlo con ese mismo código, ya escrito.
 *
 * No leen Firebase ni Compose: reciben la lista viva y el texto, y devuelven la
 * decisión. Así la pantalla y las pruebas usan exactamente la misma regla.
 */

/**
 * Busca la ficha ÚNICA cuyo código principal o secundario coincide exacto con
 * el código que disparó la pistola.
 *
 * La comparación usa [CodigoBarraHelper.limpiar], la misma normalización que
 * usan el guardado, la impresión y la búsqueda de duplicados: mayúsculas, sin
 * espacios ni signos raros, para que " 7751234 " del lector y "7751234" de la
 * ficha sean el mismo código.
 *
 * Si ninguna ficha lo tiene, o si dos fichas distintas lo comparten, devuelve
 * null y NO se abre nada: adivinar abriría la ficha equivocada. La ambigüedad
 * se resuelve mirando la lista en pantalla, que sigue mostrando la verdad.
 *
 * @param universo Fichas vivas de la sede (foto completa pisada por lo fresco).
 * @param codigoCrudo Código tal como lo entregó la pistola (o el buscador).
 * @return La ficha única que tiene ese código, o null si no hay o no es única.
 */
internal fun productoUnicoPorCodigo(
    universo: List<PharmProduct>,
    codigoCrudo: String
): PharmProduct? {
    val codigo = CodigoBarraHelper.limpiar(codigoCrudo)
    if (codigo.isEmpty()) return null
    return universo
        .asSequence()
        .filter { producto ->
            CodigoBarraHelper.limpiar(producto.code) == codigo ||
                producto.secondaryCodes.any { alias -> CodigoBarraHelper.limpiar(alias) == codigo }
        }
        // Una misma ficha puede repetirse en la fusión foto+páginas: se cuenta
        // como UNA, no como dos candidatas.
        .distinctBy { it.id }
        .singleOrNull()
}

/**
 * Devuelve el código con el que se puede ofrecer crear un producto nuevo, o
 * null si lo que hay en el buscador no es un código de barras.
 *
 * Se exige que parezca un código de verdad, no una búsqueda escrita:
 * - La longitud la decide [CodigoBarraHelper.problemaDeLongitud], la ÚNICA
 *   regla de longitud del proyecto (4 a 20 caracteres legibles para el lector).
 * - Debe ser numérico (EAN/UPC de fábrica) o un código interno "FMD-…" que
 *   genera la propia app.
 *
 * Con eso, pistolear un código que nadie tiene ofrece crearlo, mientras que una
 * búsqueda como "vitamina b12" —que también tiene números— no propone crear un
 * producto con ese texto raro.
 *
 * @param textoCrudo Lo que quedó escrito en el buscador.
 * @return Código limpio listo para la ficha nueva, o null si no aplica.
 */
internal fun codigoEscaneableParaCrear(textoCrudo: String): String? {
    val codigo = CodigoBarraHelper.limpiar(textoCrudo)
    if (codigo.isEmpty()) return null
    if (CodigoBarraHelper.problemaDeLongitud(codigo) != null) return null
    val esNumerico = codigo.all { it.isDigit() }
    val esInterno = codigo.startsWith("FMD-") && codigo.drop(4).any { it.isDigit() }
    if (!esNumerico && !esInterno) return null
    return codigo
}
