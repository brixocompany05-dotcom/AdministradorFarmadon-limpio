package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.ui.focus.FocusRequester

/**
 * Anclas de la ficha compartida por Crear Producto y Editar Producto:
 * a dónde lleva a la persona cuando falta un dato.
 *
 * Los BringIntoViewRequester viven en los contenedores reales (tarjeta,
 * fila o sección) y el FocusRequester va DIRECTO al editor de texto: así el
 * salto al campo no rompe el teclado ni lo hace parpadear.
 *
 * @param nombre Editor de texto del nombre.
 * @param nombreVista Contenedor del nombre (para el desplazamiento).
 * @param categoria Fila de la categoría.
 * @param farmaceutico Tarjeta con los datos del medicamento.
 * @param presentacion Sección de presentación (envase, contenido y unidad).
 * @param condicionVenta Selector de la condición de venta.
 * @param condicionComercial Selector de la condición comercial.
 * @param codigoBarras Fila del código de barras.
 */
data class FocosCrearProducto(
    val nombre: FocusRequester = FocusRequester(),
    val nombreVista: BringIntoViewRequester = BringIntoViewRequester(),
    val categoria: BringIntoViewRequester = BringIntoViewRequester(),
    val farmaceutico: BringIntoViewRequester = BringIntoViewRequester(),
    val presentacion: BringIntoViewRequester = BringIntoViewRequester(),
    val condicionVenta: BringIntoViewRequester = BringIntoViewRequester(),
    val condicionComercial: BringIntoViewRequester = BringIntoViewRequester(),
    val codigoBarras: BringIntoViewRequester = BringIntoViewRequester()
)
