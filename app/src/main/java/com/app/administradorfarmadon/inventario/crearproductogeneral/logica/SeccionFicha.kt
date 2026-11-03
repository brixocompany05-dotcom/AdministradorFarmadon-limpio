package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Secciones visibles de la ficha de producto nuevo.
 *
 * Es la única dueña de qué campo pendiente pertenece a qué sección: la
 * pantalla solo dibuja el título y el avance que calcula
 * [CrearProductoUiState.pendientesDe], sin repetir la lista en otro sitio (R25).
 *
 * @param titulo Rótulo que ve la persona sobre la tarjeta de la sección.
 */
enum class SeccionFicha(val titulo: String) {
    /** Nombre y categoría del producto. */
    PRODUCTO("Identificación"),

    /** Datos sanitarios y farmacéuticos; solo existe para medicamentos. */
    MEDICAMENTO("Ficha del medicamento"),

    /** Envase, contenido y código de barras. */
    PRESENTACION("Presentación física");

    companion object {
        /**
         * Sección a la que pertenece un campo pendiente.
         *
         * @param campo Etiqueta tal como sale de [CrearProductoUiState.camposPendientes].
         * @return Sección donde la persona encuentra ese campo en la ficha.
         */
        fun deCampo(campo: String): SeccionFicha = when {
            campo == "Nombre" || campo == "Categoría" -> PRODUCTO
            campo == "Principio activo" ||
                campo.startsWith("Concentración") ||
                campo == "Forma farmacéutica" ||
                campo == "Laboratorio" ||
                campo == "Registro sanitario" ||
                campo == "Condición de venta" ||
                campo == "Condición comercial" -> MEDICAMENTO
            else -> PRESENTACION
        }
    }
}
