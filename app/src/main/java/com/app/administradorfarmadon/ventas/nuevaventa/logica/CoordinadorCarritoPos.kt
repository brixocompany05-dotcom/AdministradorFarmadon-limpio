package com.app.administradorfarmadon.ventas.nuevaventa.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.borrador.logica.GestorBorradorPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.DisponibilidadStockPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.GestorAccionesCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.GestorCarritoPos
import com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica.ResultadoCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.GestorDescuentosPos
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ResultadoDescuento
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.ValidadorCobroPos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Dueño de las mutaciones del carrito: agregar, cantidades, presentaciones,
 * eliminar con deshacer, vaciado, descuentos y receta. Cada cambio persiste el
 * borrador y reanuda la frescura (R14: la pantalla muestra el estado nuevo).
 * Con cobro en curso o turno bloqueado no se toca nada.
 */
internal class CoordinadorCarritoPos(
    private val scope: CoroutineScope,
    private val leer: () -> NuevaVentaUiState,
    private val actualizar: ((NuevaVentaUiState) -> NuevaVentaUiState) -> Unit,
    private val frescura: VigilanteFrescuraPos,
    private val alPersistir: () -> Unit,
    private val alCancelarBusqueda: () -> Unit,
    private val alAlertarProducto: (productoId: String, presentacionId: String, mensaje: String, origen: OrigenAlertaProducto) -> Unit
) {
    companion object {
        private const val TAG = "CarritoPos"
    }

    private var jobLimpiarDeshacer: Job? = null
    private var jobLimpiarDeshacerVaciar: Job? = null

    fun agregarAlCarrito(
        producto: MoldeProductos,
        presentacion: PresentacionProducto,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR
    ): Boolean {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return false
        }
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return false
        }
        val res = ResolvedProductPresentation(
            presentacionId = presentacion.presentacionId,
            nombrePresentacion = presentacion.nombre,
            cantidadUnidades = presentacion.cantidad.toInt(),
            precioVenta = presentacion.precioventa
        )
        return agregarItemResuelto(producto, res, cantidadInicial, origen)
    }

    fun agregarItemResuelto(
        producto: MoldeProductos,
        res: ResolvedProductPresentation,
        cantidadInicial: Int = 1,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.BUSCADOR
    ): Boolean {
        if (leer().estaOcupado()) return false
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return false
        }
        leer().motivoBloqueoTurno("agregar productos al carrito")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return false
        }

        val (nuevoEstado, persistir) = GestorAccionesCarritoPos.agregarItemResuelto(
            estado = leer(),
            producto = producto,
            res = res,
            cantidadInicial = cantidadInicial,
            origen = origen,

            productosEnCarrito = frescura.mapaMoldes
        )

        actualizar { nuevoEstado }
        if (persistir) {
            alPersistir()
            frescura.sincronizar()
        }
        return persistir
    }

    fun reemplazarConEquivalente(
        itemOriginal: ItemVenta,
        productoEquivalente: MoldeProductos,
        presentacionEquivalente: PresentacionProducto
    ) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }

        val (nuevoEstado, persistir) = GestorAccionesCarritoPos.reemplazarConEquivalente(
            estado = leer(),
            itemOriginal = itemOriginal,
            productoEquivalente = productoEquivalente,
            presentacionEquivalente = presentacionEquivalente,
            productosEnCarrito = frescura.mapaMoldes
        )
        actualizar { nuevoEstado }
        if (persistir) {
            alPersistir()
            frescura.sincronizar()
        }
    }

    fun cambiarCantidadItem(
        productoId: String,
        presentacionId: String,
        delta: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }

        val itemActual = leer().carrito.firstOrNull { it.productoId == productoId && it.presentacionId == presentacionId }
        if (itemActual != null && itemActual.cantidad + delta <= 0) {
            eliminarItemCarrito(productoId, presentacionId)
            return
        }

        actualizar {
            GestorAccionesCarritoPos.cambiarCantidad(
                estado = leer(),
                productoId = productoId,
                presentacionId = presentacionId,
                delta = delta,
                origen = origen,

                productosEnCarrito = frescura.mapaMoldes
            )
        }
        alPersistir()
        frescura.sincronizar()
    }

    fun setCantidadItem(
        productoId: String,
        presentacionId: String,
        cantidadDeseada: Int,
        origen: OrigenAlertaProducto = OrigenAlertaProducto.CARRITO
    ) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }

        actualizar {
            GestorAccionesCarritoPos.setCantidad(
                estado = leer(),
                productoId = productoId,
                presentacionId = presentacionId,
                cantidadDeseada = cantidadDeseada,
                origen = origen,

                productosEnCarrito = frescura.mapaMoldes
            )
        }
        alPersistir()
        frescura.sincronizar()
    }

    fun eliminarItemCarrito(productoId: String, presentacionId: String) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        val itemEliminado = leer().carrito.find {
            it.productoId == productoId && it.presentacionId == presentacionId
        }
        val carritoActual = leer().carrito.filterNot {
            it.productoId == productoId && it.presentacionId == presentacionId
        }
        if (carritoActual.none { it.productoId == productoId }) {
            frescura.olvidarMolde(productoId)
        }
        val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = carritoActual,
            mapaProductos = frescura.mapaMoldes,
            productosBuscador = leer().resultadosBusqueda,

        )
        val nuevoToken = System.currentTimeMillis()
        actualizar {
            ValidadorCobroPos.autoAjustarLineasPago(
                it.copy(
                    carrito = carritoActual,
                    mapaDisponibilidad = nuevoMapa,
                    itemEliminadoParaDeshacer = itemEliminado,
                    tokenDeshacerItem = nuevoToken
                )
            )
        }
        alPersistir()
        frescura.sincronizar()

        jobLimpiarDeshacer?.cancel()
        jobLimpiarDeshacer = scope.launch {
            delay(5000L)
            actualizar {
                if (it.tokenDeshacerItem == nuevoToken) {
                    it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L)
                } else it
            }
        }
    }

    fun deshacerEliminarItem() {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        jobLimpiarDeshacer?.cancel()
        val itemParaRestaurar = leer().itemEliminadoParaDeshacer ?: return
        val carritoActual = leer().carrito.toMutableList()
        if (carritoActual.none { it.productoId == itemParaRestaurar.productoId && it.presentacionId == itemParaRestaurar.presentacionId }) {
            carritoActual.add(itemParaRestaurar)
            val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                carrito = carritoActual,
                mapaProductos = frescura.mapaMoldes,
                productosBuscador = leer().resultadosBusqueda,

            )
            actualizar {
                ValidadorCobroPos.autoAjustarLineasPago(
                    it.copy(
                        carrito = carritoActual,
                        mapaDisponibilidad = nuevoMapa,
                        itemEliminadoParaDeshacer = null,
                        tokenDeshacerItem = 0L
                    )
                )
            }
            alPersistir()
            frescura.sincronizar()
        } else {
            actualizar { it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L) }
        }
    }

    fun descartarDeshacerItem() {
        jobLimpiarDeshacer?.cancel()
        actualizar { it.copy(itemEliminadoParaDeshacer = null, tokenDeshacerItem = 0L) }
    }

    /** Trae de vuelta la foto del carrito vaciado (R33). Solo si el carrito sigue vacío. */
    fun deshacerVaciarCarrito() {
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        jobLimpiarDeshacerVaciar?.cancel()
        val estado = leer()
        val foto = estado.carritoVaciadoParaDeshacer ?: return
        if (estado.carrito.isNotEmpty()) {
            // Ya hay ítems nuevos: la foto deja de ser la verdad actual.
            actualizar {
                it.copy(
                    carritoVaciadoParaDeshacer = null,
                    descuentoVaciadoParaDeshacer = 0.0,
                    clienteVaciadoParaDeshacer = null,
                    lineasPagoVaciadoParaDeshacer = null,
                    tokenDeshacerVaciar = 0L
                )
            }
            return
        }
        val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
            carrito = foto,
            mapaProductos = frescura.mapaMoldes,
            productosBuscador = estado.resultadosBusqueda,
        )
        actualizar {
            ValidadorCobroPos.autoAjustarLineasPago(
                it.copy(
                    carrito = foto,
                    mapaDisponibilidad = nuevoMapa,
                    descuento = estado.descuentoVaciadoParaDeshacer,
                    cliente = estado.clienteVaciadoParaDeshacer ?: it.cliente,
                    lineasPago = estado.lineasPagoVaciadoParaDeshacer ?: emptyList(),
                    carritoVaciadoParaDeshacer = null,
                    descuentoVaciadoParaDeshacer = 0.0,
                    clienteVaciadoParaDeshacer = null,
                    lineasPagoVaciadoParaDeshacer = null,
                    tokenDeshacerVaciar = 0L
                )
            )
        }
        alPersistir()
        frescura.sincronizar()
    }

    fun descartarDeshacerVaciar() {
        jobLimpiarDeshacerVaciar?.cancel()
        actualizar {
            it.copy(
                carritoVaciadoParaDeshacer = null,
                descuentoVaciadoParaDeshacer = 0.0,
                clienteVaciadoParaDeshacer = null,
                lineasPagoVaciadoParaDeshacer = null,
                tokenDeshacerVaciar = 0L
            )
        }
    }

    /** Solo detiene el temporizador de deshacer, sin tocar el estado (al cobrar o pausar). */
    fun cancelarDeshacer() {
        jobLimpiarDeshacer?.cancel()
        jobLimpiarDeshacerVaciar?.cancel()
    }

    fun cambiarPresentacionItem(
        productoId: String,
        presentacionIdActual: String,
        nuevaPresentacionId: String
    ) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        val producto = frescura.moldeDe(productoId)
            ?: leer().resultadosBusqueda.firstOrNull { it.indice == productoId }
        if (producto == null) {
            actualizar { it.copy(error = "No se encontró la información del producto para cambiar presentación.") }
            return
        }

        val maxDisponible = DisponibilidadStockPos.calcularStockMaximoPresentacion(
            producto = producto,
            presentacionId = nuevaPresentacionId,

        )

        val res = GestorCarritoPos.cambiarPresentacion(
            carritoActual = leer().carrito,
            producto = producto,
            presentacionIdActual = presentacionIdActual,
            nuevaPresentacionId = nuevaPresentacionId,
            maxDisponible = maxDisponible
        )

        when (res) {
            is ResultadoCarrito.Error -> {
                alAlertarProducto(productoId, presentacionIdActual, res.mensaje, OrigenAlertaProducto.CARRITO)
            }
            is ResultadoCarrito.Exito -> {
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = res.nuevoCarrito,
                    mapaProductos = frescura.mapaMoldes,
                    productosBuscador = leer().resultadosBusqueda,

                )
                actualizar { state ->
                    ValidadorCobroPos.autoAjustarLineasPago(
                        state.copy(
                            carrito = res.nuevoCarrito,
                            mapaDisponibilidad = nuevoMapa,
                            error = null,
                            mensajeExito = res.mensajeAlerta
                        )
                    )
                }
                alPersistir()
                frescura.sincronizar()
            }
        }
    }

    fun cambiarLoteItem(
        productoId: String,
        presentacionIdActual: String,
        loteNumero: String
    ) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        val producto = frescura.moldeDe(productoId)
            ?: leer().resultadosBusqueda.firstOrNull { it.indice == productoId }
        if (producto == null) {
            actualizar { it.copy(error = "No se encontró la información del producto para cambiar el lote.") }
            return
        }

        val res = GestorCarritoPos.cambiarLote(
            carritoActual = leer().carrito,
            producto = producto,
            presentacionId = presentacionIdActual,
            loteNumero = loteNumero
        )

        when (res) {
            is ResultadoCarrito.Error -> {
                alAlertarProducto(productoId, presentacionIdActual, res.mensaje, OrigenAlertaProducto.CARRITO)
            }
            is ResultadoCarrito.Exito -> {
                val nuevoMapa = DisponibilidadStockPos.calcularMapaDisponibilidad(
                    carrito = res.nuevoCarrito,
                    mapaProductos = frescura.mapaMoldes,
                    productosBuscador = leer().resultadosBusqueda,
                )
                actualizar { state ->
                    ValidadorCobroPos.autoAjustarLineasPago(
                        state.copy(
                            carrito = res.nuevoCarrito,
                            mapaDisponibilidad = nuevoMapa,
                            error = null,
                            mensajeExito = res.mensajeAlerta
                        )
                    )
                }
                alPersistir()
                frescura.sincronizar()
            }
        }
    }

    fun vaciarCarrito() {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar {
                it.copy(error = "Esta venta está en verificación. Usa 'Consultar' o 'Descartar' antes de vaciar el carrito.")
            }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        if (leer().carrito.isEmpty() && leer().busquedaTexto.isBlank()) {
            return
        }

        // Foto pre-vaciado para deshacer con un toque (R33). Solo si había ítems.
        val fotoCarrito = leer().carrito.toList()
        val fotoDescuento = leer().descuento
        val fotoCliente = leer().cliente
        val fotoLineasPago = leer().lineasPago.toList()
        val nuevoTokenVaciar = System.currentTimeMillis()

        actualizar { it.copy(vaciandoCarrito = true) }
        try {
            alCancelarBusqueda()
            jobLimpiarDeshacer?.cancel()
            frescura.limpiarCache()
            frescura.cancelar()

            actualizar {
                it.limpiarVentaActual().copy(
                    carritoVaciadoParaDeshacer = if (fotoCarrito.isNotEmpty()) fotoCarrito else null,
                    descuentoVaciadoParaDeshacer = fotoDescuento,
                    clienteVaciadoParaDeshacer = fotoCliente,
                    lineasPagoVaciadoParaDeshacer = fotoLineasPago,
                    tokenDeshacerVaciar = nuevoTokenVaciar
                )
            }
            jobLimpiarDeshacerVaciar?.cancel()
            jobLimpiarDeshacerVaciar = scope.launch {
                delay(5000)
                val estado = leer()
                if (estado.carritoVaciadoParaDeshacer != null && estado.tokenDeshacerVaciar == nuevoTokenVaciar) {
                    actualizar {
                        it.copy(
                            carritoVaciadoParaDeshacer = null,
                            descuentoVaciadoParaDeshacer = 0.0,
                            clienteVaciadoParaDeshacer = null,
                            lineasPagoVaciadoParaDeshacer = null
                        )
                    }
                }
            }

            GestorBorradorPos.limpiarBorrador(
                farmaciaId = SessionManager.clienteIdGarantizado,
                sucursalId = SessionManager.sucursalIdEfectiva,
                cajeroId = SessionManager.idCajera
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error vaciando carrito: ${e.message}", e)
            actualizar {
                it.copy(
                    vaciandoCarrito = false,
                    error = e.message ?: "No se pudo vaciar el carrito."
                )
            }
        }
    }

    fun abrirDialogoDescuento() {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        actualizar { it.copy(mostrarDialogoDescuento = true, error = null) }
    }

    fun ajustarDescuentoAlTope() {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        val subtotal = leer().subtotal
        if (subtotal <= 0.0 || leer().descuento <= 0.0) return

        when (val res = GestorDescuentosPos.calcularAjusteAlTope(subtotal, leer().posConfig)) {
            is ResultadoDescuento.Error -> {
                actualizar { it.copy(error = res.mensaje) }
            }
            is ResultadoDescuento.Exito -> {
                actualizar {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                    descuento = res.nuevoDescuento,
                            error = null,
                            mensajeExito = res.mensajeAviso
                        )
                    )
                }
                alPersistir()
            }
        }
    }

    fun aplicarDescuento(monto: Double) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }

        when (val res = GestorDescuentosPos.validarYAplicarDescuento(
            monto = monto,
            subtotal = leer().subtotal,
            posConfig = leer().posConfig
        )) {
            is ResultadoDescuento.Error -> {
                actualizar { it.copy(error = res.mensaje) }
            }
            is ResultadoDescuento.Exito -> {
                actualizar {
                    ValidadorCobroPos.autoAjustarLineasPago(
                        it.copy(
                            descuento = res.nuevoDescuento,
                            mostrarDialogoDescuento = false,
                            error = null,
                            mensajeExito = res.mensajeAviso
                        )
                    )
                }
                alPersistir()
            }
        }
    }

    /**
     * Verifica en bloque todas las recetas pendientes del carrito al confirmar el cobro (R25):
     * con datos completos registra el asiento del Libro Oficial DIGEMID; con null registra
     * verificación a la vista. Es la única puerta de verificación desde el flujo Cobrar.
     */
    fun verificarRecetaVenta(datosReceta: com.app.administradorfarmadon.ventas.compartido.modelo.DatosRecetaMedica?) {
        if (leer().estaOcupado()) return
        if (leer().ventaEnDuda) {
            actualizar { it.copy(error = "Esta venta está en verificación. No se puede modificar el carrito hasta resolverla.") }
            return
        }
        leer().motivoBloqueoTurno("modificar el carrito de venta")?.let { motivo ->
            actualizar { it.copy(error = motivo) }
            return
        }
        val carritoActual = leer().carrito.map { item ->
            if (item.requiereReceta && !item.recetaVerificada) {
                item.copy(recetaVerificada = true, datosReceta = datosReceta)
            } else item
        }
        actualizar { it.copy(carrito = carritoActual, error = null) }
        alPersistir()
    }
}