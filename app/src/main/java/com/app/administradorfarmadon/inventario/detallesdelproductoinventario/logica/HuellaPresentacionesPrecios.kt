package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * Huella única de la INTENCIÓN de guardar precios y presentaciones (R9/R25).
 *
 * ¿Por qué existe? Un parpadeo de red no puede convertir el reintento de la
 * misma acción en un segundo guardado ni en un falso choque entre compañeros.
 * La huella describe exactamente lo que la persona quiere dejar escrito, así
 * que el reintento del mismo borrador se reconoce como la MISMA operación (y el
 * servidor responde éxito porque ya aterrizó), mientras que cambiar un precio
 * es una intención nueva y se evalúa desde cero.
 *
 * Solo cuenta lo que la persona decide (identidad de la presentación, nombre,
 * empaque, cantidad, unidad, código escrito y precio). Los identificadores y
 * códigos de barras que el sistema genera al guardar quedan FUERA: cambian en
 * cada intento y volverían irreconocible el reintento de la misma acción.
 *
 * Puro JVM, sin Android ni red: la usan la pantalla (logica) y la puerta de
 * escritura (datos) para hablar de la misma operación con la misma huella.
 */
object HuellaPresentacionesPrecios {

    /**
     * Calcula la huella del borrador que se va a guardar.
     *
     * El orden de la lista no altera la huella (se ordena por identidad y
     * contenido): reordenar presentaciones en pantalla no crea una operación
     * distinta ni dispara un falso conflicto.
     *
     * @param productId Producto cuya política comercial se guarda.
     * @param presentaciones Presentaciones tal como las envió la persona.
     * @return Huella SHA-256 estable del contenido de la intención.
     */
    fun calcular(
        productId: String,
        presentaciones: List<PresentacionProducto>,
        presentacionConteoId: String = ""
    ): String {
        val cuerpo = presentaciones
            .map { p ->
                listOf(
                    p.presentacionId.trim(),
                    p.nombre.trim(),
                    p.empaque.trim(),
                    p.cantidad.toString(),
                    p.unidadMedida.trim(),
                    p.codigoBarras.trim(),
                    p.precioventa.toString(),
                    p.presentacionPadreId.trim(),
                    p.esSoloConteo.toString()
                ).joinToString("~")
            }
            .sorted()
            .joinToString("\n")
        return HuellaOperacionCompras.calcular("PRECIOS|$productId|${presentacionConteoId.trim()}|$cuerpo")
    }
}
