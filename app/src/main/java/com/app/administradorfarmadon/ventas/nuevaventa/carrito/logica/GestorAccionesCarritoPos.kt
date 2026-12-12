package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.ventas.compartido.logica.SonidosPOS
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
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
                    // Si el panel de equivalentes está abierto, la causa se lee ahí
                    // mismo (donde está la mano) en vez de perderse tras el velo.
                    panelEquivalentes = estado.panelEquivalentes?.copy(error = resCarrito.mensaje),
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

                val presentacionesVendibles = producto.presentaciones.filter { !it.esSoloConteo }
                val nuevasPres = if (presentacionesVendibles.isNotEmpty()) {
                    fusionarPresentaciones(
                        estado.presentacionesPorProducto,
                        mapOf(producto.indice to presentacionesVendibles)
                    )
                } else {
                    estado.presentacionesPorProducto
                }

                val (nuevasFormulas, nuevosIngredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                    formulasActuales = estado.formulasClinicasPorProducto,
                    ingredientesActuales = estado.ingredientesPorProducto,
                    productos = listOf(producto)
                )

                val nuevoEstado = ValidadorCobroPos.autoAjustarLineasPago(
                    estado.copy(
                        carrito = resCarrito.nuevoCarrito,
                        mapaDisponibilidad = nuevoMapa,
                        presentacionesPorProducto = nuevasPres,
                        formulasClinicasPorProducto = nuevasFormulas,
                        ingredientesPorProducto = nuevosIngredientes,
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

    /**
     * Reemplaza un ítem existente del carrito por un equivalente disponible en la misma sede,
     * conservando la cantidad solicitada cuando el stock del sustituto alcanza.
     */
    fun reemplazarConEquivalente(
        estado: NuevaVentaUiState,
        itemOriginal: ItemVenta,
        productoEquivalente: MoldeProductos,
        presentacionEquivalente: PresentacionProducto,
        productosEnCarrito: MutableMap<String, MoldeProductos>
    ): Pair<NuevaVentaUiState, Boolean> {
        if (estado.ventaEnDuda) return estado to false
        if (itemOriginal.productoId == productoEquivalente.indice &&
            itemOriginal.presentacionId == presentacionEquivalente.presentacionId
        ) {
            return estado.copy(panelEquivalentes = null) to false
        }

        val maxDisponible = DisponibilidadStockPos.calcularStockMaximoPresentacion(
            producto = productoEquivalente,
            presentacionId = presentacionEquivalente.presentacionId
        )
        if (maxDisponible <= 0) {
            val panelActual = estado.panelEquivalentes?.copy(
                error = "«${productoEquivalente.nombre}» ya no tiene stock disponible en esta sede."
            )
            return estado.copy(panelEquivalentes = panelActual) to false
        }

        val carritoSinOriginal = estado.carrito.filterNot {
            it.productoId == itemOriginal.productoId && it.presentacionId == itemOriginal.presentacionId
        }
        val cantDeseada = itemOriginal.cantidad.coerceAtLeast(1)
        val cantFinal = if (maxDisponible == Int.MAX_VALUE) cantDeseada else cantDeseada.coerceAtMost(maxDisponible)

        val resPres = ResolvedProductPresentation(
            presentacionId = presentacionEquivalente.presentacionId,
            nombrePresentacion = presentacionEquivalente.nombre,
            cantidadUnidades = presentacionEquivalente.cantidad.toInt(),
            precioVenta = presentacionEquivalente.precioventa
        )

        val resCarrito = GestorCarritoPos.agregarItem(
            carritoActual = carritoSinOriginal,
            producto = productoEquivalente,
            res = resPres,
            cantidadInicial = cantFinal,
            maxDisponible = maxDisponible
        )

        return when (resCarrito) {
            is ResultadoCarrito.Error -> {
                val panelActual = estado.panelEquivalentes?.copy(error = resCarrito.mensaje)
                estado.copy(panelEquivalentes = panelActual) to false
            }
            is ResultadoCarrito.Exito -> {
                if (resCarrito.nuevoCarrito.none { it.productoId == itemOriginal.productoId }) {
                    productosEnCarrito.remove(itemOriginal.productoId)
                }
                productosEnCarrito[productoEquivalente.indice] = productoEquivalente

                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = resCarrito.nuevoCarrito,
                    mapaProductos = productosEnCarrito,
                    productosBuscador = estado.resultadosBusqueda
                )
                val presentacionesVendibles = productoEquivalente.presentaciones.filter { !it.esSoloConteo }
                val nuevasPres = if (presentacionesVendibles.isNotEmpty()) {
                    fusionarPresentaciones(
                        estado.presentacionesPorProducto,
                        mapOf(productoEquivalente.indice to presentacionesVendibles)
                    )
                } else {
                    estado.presentacionesPorProducto
                }
                val (nuevasFormulas, nuevosIngredientes) = DetectorDuplicidadTerapeuticaPos.fusionarMetadataClinica(
                    formulasActuales = estado.formulasClinicasPorProducto,
                    ingredientesActuales = estado.ingredientesPorProducto,
                    productos = listOf(productoEquivalente)
                )

                SonidosPOS.emitirBeepNuevoItem()

                val avisoAjusteCant = if (cantFinal < cantDeseada) {
                    AlertaItemProducto(
                        productoId = productoEquivalente.indice,
                        presentacionId = presentacionEquivalente.presentacionId,
                        mensaje = "Cambiado con máximo disponible ($cantFinal)",
                        origen = OrigenAlertaProducto.CARRITO
                    )
                } else {
                    null
                }

                val nuevoEstado = ValidadorCobroPos.autoAjustarLineasPago(
                    estado.copy(
                        carrito = resCarrito.nuevoCarrito,
                        mapaDisponibilidad = nuevoMapa,
                        presentacionesPorProducto = nuevasPres,
                        formulasClinicasPorProducto = nuevasFormulas,
                        ingredientesPorProducto = nuevosIngredientes,
                        panelEquivalentes = null,
                        alertaItemProducto = avisoAjusteCant,
                        error = null,
                        ventaExitosa = null,
                        mensajeExito = "Cambiado a ${productoEquivalente.nombre}",
                        errorImpresion = null,
                        mensajeImpresion = null
                    )
                )
                nuevoEstado to true
            }
        }
    }
}
