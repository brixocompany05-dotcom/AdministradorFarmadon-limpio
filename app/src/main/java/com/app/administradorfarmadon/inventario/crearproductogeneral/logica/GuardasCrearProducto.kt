package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Padre único de las guardas propias del guardado de Crear Producto (R25).
 *
 * Aquí viven solo las decisiones atadas al ciclo de guardado de Crear
 * (¿se puede intentar el guardado?, ¿aplicar el éxito?, ¿hay que avisar el
 * guardado en curso?). Las guardas de reglas compartidas (errores de ficha,
 * concentraciones, código de barras y categorías) viven en
 * [GuardasFichaProducto] (compartido), que es la que importa Editar.
 */
object GuardasCrearProducto {

    /**
     * Dice si se puede intentar el guardado según en qué punto está la ficha.
     *
     * Solo se guarda desde el reposo o tras un error visible. Mientras la app
     * está guardando, o cuando ya guardó, el intento se ignora: así un doble
     * toque o un "Guardar" repetido jamás crea el producto dos veces.
     *
     * @param estado Punto actual del ciclo de guardado.
     * @return true si corresponde intentar el guardado.
     */
    fun puedeIntentarGuardado(estado: EstadoGuardadoProducto): Boolean =
        estado == EstadoGuardadoProducto.IDLE || estado == EstadoGuardadoProducto.ERROR

    /**
     * Construye el estado de ficha guardada con éxito.
     *
     * Marca el ciclo como logrado, anota el producto creado y cierra el
     * checklist completo. Además limpia el aviso de categoría parecida: si la
     * persona confirmó crearla y el guardado salió bien, ese aviso ya cumplió
     * y no debe quedar pegado para el siguiente producto.
     *
     * @param base Estado actual de la ficha.
     * @param nuevoId Identificador del producto creado en la nube.
     * @param nombreGuardado Nombre tal como quedó guardado.
     * @param yaExistia true si el borrador ya se había guardado antes.
     * @return Estado en éxito, con advertencia de categoría limpia.
     */
    fun aplicarExitoGuardado(
        base: CrearProductoUiState,
        nuevoId: String,
        nombreGuardado: String,
        yaExistia: Boolean = false
    ): CrearProductoUiState = base.copy(
        estadoGuardado = EstadoGuardadoProducto.EXITO,
        productoGuardadoId = nuevoId,
        productoGuardadoNombre = nombreGuardado,
        productoYaExistia = yaExistia,
        // El checklist se cierra completo: el último paso también ocurrió.
        fasesCompletadas = base.fasesCompletadas + listOfNotNull(base.faseVerificacionActual),
        faseVerificacionActual = null,
        faseFallida = null,
        advertenciaCategoriaPara = null,
        avisoCategoriaParecida = null
    )

    /**
     * Dice si al querer salir hay que avisar que el guardado sigue en curso.
     *
     * Solo durante el guardado: en reposo, éxito o error la salida sigue su
     * camino normal sin avisos de más.
     *
     * @param estado Punto actual del ciclo de guardado.
     * @return true solo mientras se está guardando.
     */
    fun debeAvisarGuardandoEnCurso(estado: EstadoGuardadoProducto): Boolean =
        estado == EstadoGuardadoProducto.GUARDANDO

    /**
     * Aviso breve para quien toca atrás mientras la ficha se está guardando.
     *
     * En lenguaje de persona, sin tecnicismos: pide un momento y promete que
     * la salida sigue sola al terminar.
     *
     * @return Texto listo para mostrar en pantalla.
     */
    fun mensajeGuardandoEnCurso(): String =
        "Guardando un momento… al terminar sales solo."
}
