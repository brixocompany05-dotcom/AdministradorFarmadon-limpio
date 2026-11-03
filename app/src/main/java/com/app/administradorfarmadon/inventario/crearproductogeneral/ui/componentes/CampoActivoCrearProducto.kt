package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

/**
 * Campo que el teclado táctil del panel derecho está activo.
 *
 * Determina el contexto del panel:
 * - Qué campo recibe lo que la persona teclea.
 * - Qué atajos o sugerencias inteligentes de farmacia se muestran.
 *
 * Hay dos tipos de campo y la diferencia es de fondo, no de gusto:
 *
 * - [aceptaTextoLibre] true: el dato lo escribe la persona con sus palabras
 *   (nombre, concentración, laboratorio, cantidad, código de barras). El panel
 *   es un teclado.
 * - [aceptaTextoLibre] false: el dato sale de un catálogo (principio activo,
 *   forma farmacéutica, categoría). Escribirlo a mano crearía variantes que
 *   nadie puede buscar después. El panel se vuelve un selector de un toque y
 *   el buscador interno del catálogo sigue siendo quien busca y crea.
 *
 * @param titulo Rótulo amigable para la cabecera del teclado.
 * @param esNumerico true si este campo se beneficia prioritariamente de números.
 * @param aceptaTextoLibre true si la persona puede escribir el valor a mano.
 */
enum class CampoActivoCrearProducto(
    val titulo: String,
    val esNumerico: Boolean = false,
    val aceptaTextoLibre: Boolean = true
) {
    /** Nombre del producto en el catálogo: lo escribe la persona. */
    NOMBRE("Nombre en catálogo", aceptaTextoLibre = true),

    /** Principio activo: sale del catálogo global, no de texto libre. */
    PRINCIPIO_ACTIVO("Principio activo", aceptaTextoLibre = false),

    /** Concentración farmacológica: la escribe la persona (la unidad, de lista). */
    CONCENTRACION("Concentración", esNumerico = true, aceptaTextoLibre = true),

    /** Forma farmacéutica: sale del catálogo oficial. */
    FORMA_FARMACEUTICA("Forma farmacéutica", aceptaTextoLibre = false),

    /** Categoría: sale del catálogo (local + global) con aviso de parecido. */
    CATEGORIA("Categoría", aceptaTextoLibre = false),

    /** Laboratorio o fabricante: se elige del catálogo global (o se crea uno desde su buscador); teclear filtra la lista. */
    LABORATORIO("Laboratorio", aceptaTextoLibre = true),

    /** Registro sanitario del medicamento: lo escribe la persona tal como figura en el envase. */
    REGISTRO_SANITARIO("Registro sanitario", aceptaTextoLibre = true),

    /** Código de barras: se escanea o se teclea. */
    CODIGO_BARRAS("Código de barras", esNumerico = true, aceptaTextoLibre = true),

    /** Cantidad de contenido del envase: la escribe la persona. */
    PRESENTACION("Cantidad del envase", esNumerico = true, aceptaTextoLibre = true)
}
