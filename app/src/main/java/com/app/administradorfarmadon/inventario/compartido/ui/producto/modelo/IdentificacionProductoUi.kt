package com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo

/**
 * Datos de la sección 01 (identificación) en el lenguaje visual compartido.
 *
 * Es el contrato que usan Crear Producto y Editar Producto. La sección no
 * conoce los estados de cada pantalla: recibe este modelo ya resuelto y avisa
 * lo que la persona toca. La diferencia entre crear y editar vive en el
 * adaptador que arma este objeto, nunca en el layout.
 *
 * @property nombre Nombre comercial escrito en la ficha.
 * @property categoriaNombre Categoría elegida o escrita.
 * @property categoriasDisponibles Nombres del catálogo para el selector.
 * @property esMedicamento Define el texto de apoyo del nombre.
 * @property errorNombre Error visible del nombre, si existe.
 * @property errorCategoria Error visible de la categoría, si existe.
 * @property ayudaIa Acción de ayuda inteligente; null cuando la pantalla no la ofrece.
 * @property mensajeErrorAyudaIa Explicación honesta si la ayuda no pudo completar.
 */
data class IdentificacionProductoUi(
    val nombre: String,
    val categoriaNombre: String,
    val categoriasDisponibles: List<String>,
    val esMedicamento: Boolean,
    val errorNombre: String? = null,
    val errorCategoria: String? = null,
    val ayudaIa: AyudaIaUi? = null,
    val mensajeErrorAyudaIa: String? = null
) {
    /** Texto de apoyo del nombre, según el tipo de producto. */
    val placeholderNombre: String
        get() = if (esMedicamento) {
            "Ej. Panadol Antigripal…"
        } else {
            "Ej. Alcohol, Shampoo, Pañales…"
        }
}

/**
 * Estado visual de la ayuda inteligente del nombre.
 *
 * @property clasificando true mientras la ayuda está pensando.
 * @property puedeEjecutar true cuando el nombre ya tiene suficiente texto.
 */
data class AyudaIaUi(
    val clasificando: Boolean,
    val puedeEjecutar: Boolean
)
