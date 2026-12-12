package com.app.administradorfarmadon.inventario.importarcatalogo.logica

/**
 * Sede hermana que puede prestar su catálogo a la sede actual.
 *
 * @param id Identificador de la sede en Firestore.
 * @param nombre Nombre visible.
 * @param totalProductos Productos totales de esa sede.
 * @param activos Productos activos que se pueden traer.
 */
data class SedeCatalogoResumen(
    val id: String,
    val nombre: String,
    val totalProductos: Int,
    val activos: Int
)

/** Resultado de comparar un producto de origen contra la sede destino. */
enum class EstadoProductoImportacion {
    /** No existe en la sede destino: se puede crear. */
    NUEVO,
    /** Ya existe la misma ficha: no se duplica. */
    YA_EXISTE,
    /** El código o la presentación choca con otro producto distinto. */
    CONFLICTO,
    /** Está pausado en la sede de origen: no se trae por defecto. */
    PAUSADO,
    /** La ficha de origen está incompleta y no puede nacer en destino. */
    INCOMPLETO
}

/**
 * Fila visible de la vista previa.
 *
 * @param origenId Documento del producto en la sede de origen.
 * @param nombre Nombre comercial.
 * @param presentacion Presentación principal legible.
 * @param categoria Categoría de la ficha.
 * @param precioVenta Precio de la presentación principal.
 * @param estado Resultado de la comparación con destino.
 * @param detalle Causa breve cuando hay conflicto o ficha incompleta.
 */
data class ProductoImportacionPreview(
    val origenId: String,
    val nombre: String,
    val presentacion: String,
    val categoria: String,
    val codigo: String,
    val laboratorio: String,
    val precioVenta: Double,
    val estado: EstadoProductoImportacion,
    val detalle: String = ""
)

/**
 * Resumen completo antes de escribir.
 *
 * @param sedeOrigenId Sede que presta el catálogo.
 * @param sedeOrigenNombre Nombre visible de esa sede.
 * @param totalOrigen Productos leídos en origen.
 * @param nuevos Productos que se crearán.
 * @param yaExisten Productos que ya están en destino.
 * @param conflictos Productos con código o identidad en conflicto.
 * @param pausados Productos pausados (no se traen).
 * @param incompletos Fichas de origen sin datos mínimos.
 * @param items Productos NUEVOS que se pueden seleccionar.
 * @param avisos Causas breves de productos que no se pueden traer (conflicto o ficha incompleta).
 * @param vistaParcial true si la lista visible es menor que el total.
 */
data class PreviewImportacion(
    val sedeOrigenId: String,
    val sedeOrigenNombre: String,
    val totalOrigen: Int,
    val nuevos: Int,
    val yaExisten: Int,
    val conflictos: Int,
    val pausados: Int,
    val incompletos: Int,
    val items: List<ProductoImportacionPreview>,
    val avisos: List<String> = emptyList(),
    val vistaParcial: Boolean
)

/**
 * Avance real de la importación.
 *
 * @param hechos Productos procesados.
 * @param total Productos nuevos que se intentarán crear.
 * @param creados Productos creados en destino.
 * @param omitidos Productos que ya existían o no aplicaban.
 * @param fallidos Productos que no se pudieron crear.
 */
data class ProgresoImportacion(
    val hechos: Int,
    val total: Int,
    val creados: Int,
    val omitidos: Int,
    val fallidos: Int
)

/**
 * Resultado final de la importación.
 *
 * @param total Productos nuevos que se intentaron crear.
 * @param creados Productos creados.
 * @param omitidos Productos ya existentes o no aplicables.
 * @param fallidos Productos con error real.
 * @param detallesFallos Causas breves de los errores, para mostrarlas.
 * @param detallesOmitidos Causas breves de los productos que ya no aplicaban.
 * @param detenido true si la persona detuvo la importación entre productos.
 */
data class ResultadoImportacion(
    val total: Int,
    val creados: Int,
    val omitidos: Int,
    val fallidos: Int,
    val detallesFallos: List<String>,
    val detallesOmitidos: List<String> = emptyList(),
    val detenido: Boolean = false
)
