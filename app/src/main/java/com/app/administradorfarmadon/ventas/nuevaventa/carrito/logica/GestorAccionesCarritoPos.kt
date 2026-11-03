package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.ventas.compartido.logica.SonidosPOS
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.AlertaItemProducto
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import com.app.administradorfarmadon.ventas.nuevaventa.logica.OrigenAlertaProducto
import java.util.UUID

/**
 * Gestor orquestador de acciones de mutación del carrito en el POS (R1, R3, R4, R6, R8).
 */
object GestorAccionesCarritoPos {

    fun agregarItemResuelto(
        estado: NuevaVentaUiState,
        producto: MoldeProductos,
        res: ResolvedProductPresentation,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR,
        productosEnCarrito: MutableMap<String, MoldeProductos>
    ): Pair<NuevaVentaUiState, Boolean> {
        if (estado.ventaEnDuda) return estado to false
        val maxDisponible = DisponibilidadStockPos.calcularStockMaximoPresentacion(
            producto = producto,
            presentacionId = res.presentacionId
        )

        val resCarrito = GestorCarritoPos.agregarItem(
            carritoActual = estado.carrito,
            producto = producto,
            res = res,
            cantidadInicial = cantidadInicial,
            maxDisponible = maxDisponible
        )

        return when (resCarrito) {
            is ResultadoCarrito.Error -> {
                val nuevoEstado = estado.copy(
                    alertaItemProducto = AlertaItemProducto(
                        productoId = producto.indice,
                        presentacionId = res.presentacionId,
                        mensaje = resCarrito.mensaje,
                        origen = origen
                    ),
                    error = null
                )
                nuevoEstado to false
            }
            is ResultadoCarrito.Exito -> {
                productosEnCarrito[producto.indice] = producto
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = resCarrito.nuevoCarrito,
                    mapaProductos = productosEnCarrito,
                    productosBuscador = estado.resultadosBusqueda
                )
                val idActual = estado.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }

                if (resCarrito.esIncremento) {
                    SonidosPOS.emitirBeepCantidadIncrementada()
                } else if (resCarrito.nuevoItemAgregado) {
                    SonidosPOS.emitirBeepNuevoItem()
                }

                val alerta = if (resCarrito.esIncremento && resCarrito.mensajeAlerta != null) {
                    AlertaItemProducto(
                        productoId = producto.indice,
                        presentacionId = res.presentacionId,
                        mensaje = resCarrito.mensajeAlerta,
                        origen = OrigenAlertaProducto.CARRITO
                    )
                } else if (estado.alertaItemProducto?.productoId == producto.indice && !resCarrito.esIncremento) {
                    null
                } else {
                    estado.alertaItemProducto
                }

                val nuevasPres = if (producto.presentaciones.isNotEmpty()) {
                    estado.presentacionesPorProducto + (producto.indice to producto.presentaciones)
                } else {
                    estado.presentacionesPorProducto
                }

                val nuevoEstado = ValidadorCobroPos.autoAjustarLineasPago(
                    estado.copy(
                        carrito = resCarrito.nuevoCarrito,
                        mapaDisponibilidad = nuevoMapa,
                        presentacionesPorProducto = nuevasPres,
                        idempotenciaIdActual = idActual,
                        alertaItemProducto = alerta,
                        error = null,
                        ventaExitosa = null,
                        mensajeExito = null,
                        errorImpresion = null,
                        mensajeImpresion = null
                    )
                )
                nuevoEstado to true
            }
        }
    }

    fun cambiarCantidad(
        estado: NuevaVentaUiState,
        productoId: String,
        presentacionId: String,
        delta: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO,
        productosEnCarrito: MutableMap<String, MoldeProductos>
    ): NuevaVentaUiState {
        if (estado.ventaEnDuda) return estado
        val producto = productosEnCarrito[productoId]
            ?: estado.resultadosBusqueda.firstOrNull { it.indice == productoId }
        val maxDisponible = if (producto != null) {
            DisponibilidadStockPos.calcularStockMaximoPresentacion(
                producto = producto,
                presentacionId = presentacionId
            )
        } else Int.MAX_VALUE

        val res = GestorCarritoPos.cambiarCantidad(
            carritoActual = estado.carrito,
            productoId = productoId,
            presentacionId = presentacionId,
            delta = delta,
            maxDisponible = maxDisponible
        )

        return when (res) {
            is ResultadoCarrito.Error -> {
                estado.copy(
                    alertaItemProducto = AlertaItemProducto(
                        productoId = productoId,
                        presentacionId = presentacionId,
                        mensaje = res.mensaje,
                        origen = origen
                    ),
                    error = null
                )
            }
            is ResultadoCarrito.Exito -> {
                if (res.nuevoCarrito.none { it.productoId == productoId }) {
                    productosEnCarrito.remove(productoId)
                }
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = res.nuevoCarrito,
                    mapaProductos = productosEnCarrito,
                    productosBuscador = estado.resultadosBusqueda
                )
                val idActual = estado.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }
                ValidadorCobroPos.autoAjustarLineasPago(
                    estado.copy(
                        carrito = res.nuevoCarrito,
                        mapaDisponibilidad = nuevoMapa,
                        idempotenciaIdActual = idActual,
                        error = null
                    )
                )
            }
        }
    }

    fun setCantidad(
        estado: NuevaVentaUiState,
        productoId: String,
        presentacionId: String,
        cantidadDeseada: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO,
        productosEnCarrito: MutableMap<String, MoldeProductos>
    ): NuevaVentaUiState {
        if (estado.ventaEnDuda) return estado
        val producto = productosEnCarrito[productoId]
            ?: estado.resultadosBusqueda.firstOrNull { it.indice == productoId }
        val maxDisponible = if (producto != null) {
            DisponibilidadStockPos.calcularStockMaximoPresentacion(
                producto = producto,
                presentacionId = presentacionId
            )
        } else Int.MAX_VALUE

        val res = GestorCarritoPos.setCantidad(
            carritoActual = estado.carrito,
            productoId = productoId,
            presentacionId = presentacionId,
            cantidadDeseada = cantidadDeseada,
            maxDisponible = maxDisponible
        )

        return when (res) {
            is ResultadoCarrito.Error -> {
                estado.copy(
                    alertaItemProducto = AlertaItemProducto(
                        productoId = productoId,
                        presentacionId = presentacionId,
                        mensaje = res.mensaje,
                        origen = origen
                    ),
                    error = null
                )
            }
            is ResultadoCarrito.Exito -> {
                if (res.nuevoCarrito.none { it.productoId == productoId }) {
                    productosEnCarrito.remove(productoId)
                }
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = res.nuevoCarrito,
                    mapaProductos = productosEnCarrito,
                    productosBuscador = estado.resultadosBusqueda
                )
                val idActual = estado.idempotenciaIdActual.ifBlank { "v_${UUID.randomUUID()}" }
                ValidadorCobroPos.autoAjustarLineasPago(
                    estado.copy(
                        carrito = res.nuevoCarrito,
                        mapaDisponibilidad = nuevoMapa,
                        idempotenciaIdActual = idActual,
                        error = null
                    )
                )
            }
        }
    }
}
