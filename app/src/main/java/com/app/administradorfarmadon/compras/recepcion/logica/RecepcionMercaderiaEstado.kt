package com.app.administradorfarmadon.compras.recepcion.logica

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.SeleccionPresentacionCarrito
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.app.administradorfarmadon.compras.pagos.logica.EtiquetaMetodoPago
import com.app.administradorfarmadon.compras.pagos.logica.PagosMixtosEditorState
import com.app.administradorfarmadon.compras.saldoafavor.SaldoAFavorCalculo
import com.app.administradorfarmadon.compras.saldoafavor.SaldoAFavorLiquidacion
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Estado y lógica de la recepción física de mercadería.
 * ZERO UI —” solo datos, cálculos y reglas. La pantalla solo dibuja lo que esto dice.
 */
class RecepcionMercaderiaEstado(
    private val pedido: PedidoCompra,
    indiceLotes: Map<String, List<LoteExistenteVista>> = emptyMap(),
    private val facturaExistente: FacturaCompra? = null,
    saldoAFavorDisponible: Double = 0.0,
    metodosPagoConfigurados: List<InstanciaPago> = emptyList(),
    val facturasExistentes: List<FacturaCompra> = emptyList(),
    val catalogoProductos: List<PharmProduct> = emptyList(),
    val sucursalPrefijo: String = ""
) {
    var indiceLotes by mutableStateOf(indiceLotes)
        private set

    fun actualizarIndiceLotes(nuevoIndice: Map<String, List<LoteExistenteVista>>) {
        indiceLotes = nuevoIndice
    }

    val saldoAFavorDisponible: Double = saldoAFavorDisponible.coerceAtLeast(0.0)
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    companion object {
        /** Comprobantes no formales (S/C, SIN-FACT, SC- o SIN-COMPROBANTE) indican mercadería recibida sin papel contable formal. */
        fun esSinComprobante(numero: String): Boolean {
            val n = numero.trim().uppercase()
            return n == "S/C" || n.startsWith("S/C") || n.startsWith("SIN-FACT") || n.startsWith("SC-") || n.startsWith("SIN-COMPROBANTE")
        }
    }

    private val ultimaRecepcionConFactura = pedido.recepciones.asReversed()
        // S/C NO es papel: una entrega sin comprobante no encadena ni bloquea la siguiente.
        // Así la factura que llega después se escribe libre en la próxima recepción.
        .firstOrNull { it.numeroFactura.isNotBlank() && !esSinComprobante(it.numeroFactura) }

    /** Indica si la persona decidió registrar una factura distinta a la de entregas previas. */
    var usarNuevaFacturaEnParcial by mutableStateOf(false)
        private set

    /** Verdadero cuando la orden ya tuvo una factura formal previa y permite elegir otra. */
    val puedeUsarOtraFacturaEnParcial: Boolean
        get() = facturaExistente != null || ultimaRecepcionConFactura != null

    /** Número de la factura formal previa en esta orden, si existe. */
    val numeroFacturaPrevia: String
        get() = (facturaExistente?.numeroFactura ?: ultimaRecepcionConFactura?.numeroFactura)
            .orEmpty().trim().uppercase()

    /** Verdadero si la orden ya tuvo al menos una entrega previa sin comprobante. */
    val tieneEntregasPreviasSinComprobante: Boolean
        get() = pedido.recepciones.any { it.esEntregaFisica && esSinComprobante(it.numeroFactura) }

    private val facturaExistenteActiva: FacturaCompra?
        get() = if (usarNuevaFacturaEnParcial) null else facturaExistente

    private val ultimaRecepcionConFacturaActiva
        get() = if (usarNuevaFacturaEnParcial) null else ultimaRecepcionConFactura

    private val fechaVencimientoExistente: String?
        get() = facturaExistenteActiva?.fechaVencimientoPago?.takeIf { it.isNotBlank() }
            ?: ultimaRecepcionConFacturaActiva?.fechaVencimientoPago?.takeIf { it.isNotBlank() }

    val facturaContinua: Boolean get() = facturaExistenteActiva != null || ultimaRecepcionConFacturaActiva != null

    /** El comprobante no tiene total fijo: el importe se completa con cada entrega. */
    val facturaSinTotalFijo: Boolean get() = facturaExistenteActiva?.esSinTotalFijo == true

    /** Total del papel que continúa (fijo, jamás se reescribe ni se duplica).
     * Solo el total REAL del comprobante (montoTotal > 0). El monto de una
     * entrega previa NO es el papel: si la primera entrada nació sin total,
     * aquí no hay papel (null) y la verdad la lleva lo recibido. */
    val montoPapelFijo: Double?
        get() = facturaExistenteActiva?.montoTotal?.takeIf { it > 0 }
    /**
     * Fecha de vencimiento que la persona ve y que viajará al asentar:
     * fecha exacta elegida, fecha heredada de la factura o el plazo en días ya calculado.
     */
    /** Fecha calculada una sola vez al elegir un plazo: no cambia si el formulario queda abierto. */
    private var fechaVencimientoPorPlazo by mutableStateOf<String?>(null)

    /** Calcula la fecha de vencimiento con el reloj del servidor. */
    private fun calcularFechaPlazo(dias: Int): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = HoraServidor.ahoraMs()
            add(Calendar.DAY_OF_YEAR, dias)
        }
        return sdf.format(cal.time)
    }

    val fechaVencimientoPagoVisible: String?
        get() {
            fechaVencimientoPagoManual?.let { return it }
            fechaVencimientoExistente?.let { return it }
            val plazo = diasCredito ?: return null
            return fechaVencimientoPorPlazo ?: calcularFechaPlazo(plazo)
        }

    /** ¿La fecha viene fijada por la persona o por la factura (no por un plazo de días)? */
    val tieneFechaVencimientoFija: Boolean
        get() = fechaVencimientoPagoManual != null || fechaVencimientoExistente != null

    val facturaDuplicadaDeOtroPedido: FacturaCompra?
        get() {
            val num = numeroFactura.trim().uppercase()
            if (num.isBlank() || num == "S/C" || num.startsWith("S/C")) return null
            if (facturaExistenteActiva != null && facturaExistenteActiva!!.numeroFactura.trim()
                    .equals(num, ignoreCase = true)
            ) {
                return null
            }
            val provId = pedido.proveedorId.trim()

            return facturasExistentes.firstOrNull { fac ->
                val facNum = fac.numeroFactura.trim().uppercase()
                val matchNum = facNum == num ||
                        facNum.replace("/", "-").replace(" ", "_") == num.replace("/", "-")
                    .replace(" ", "_")
                if (!matchNum) return@firstOrNull false

                // El proveedor se compara SOLO por ID. El nombre es historia y
                // no sirve para decidir si dos documentos son del mismo proveedor.
                val provCoincide = provId.isNotBlank() && fac.proveedorId.trim() == provId
                if (!provCoincide) return@firstOrNull false

                fac.pedidoId != pedido.id
            }
        }

    val esFacturaDuplicada: Boolean
        get() = facturaDuplicadaDeOtroPedido != null

    var numeroFactura by mutableStateOf(
        facturaExistente?.numeroFactura?.trim()?.uppercase()
            ?: ultimaRecepcionConFactura?.numeroFactura?.trim()?.uppercase().orEmpty()
    )
        private set
    var fechaEmisionPapel by mutableStateOf(
        facturaExistente?.fechaEmision?.trim()
            ?: ultimaRecepcionConFactura?.fechaEmisionPapel?.trim().orEmpty()
    )
        private set

    val fechaEmisionFinal: String
        get() = fechaEmisionPapel.trim().ifBlank { sdf.format(Date(HoraServidor.ahoraMs())) }

    fun onFechaEmisionPapelChanged(valor: String) {
        fechaEmisionPapel = valor
        errorGeneral = null
    }

    /** Indica si la orden se emitió como compra directa sin proveedor de agenda. */
    val esPedidoSinProveedor: Boolean
        get() = pedido.proveedorId.isBlank() &&
            pedido.proveedorNombre.isNotBlank() &&
            com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(pedido.proveedorNombre)

    var condicionPago by mutableStateOf(
        if (esPedidoSinProveedor) {
            "Contado"
        } else {
            facturaExistente?.condicionPago ?: ultimaRecepcionConFactura?.condicionPago ?: "Contado"
        }
    )
        private set
    var diasCredito by mutableStateOf<Int?>(null)
        private set

    // El total manual nace vacío: si la factura continúa, el papel ya tiene su total fijo
    // y pre-llenarlo envenenaría el acta con el monto viejo aunque las filas de hoy sumen
    // otro. Sin pre-llenado, el total de esta entrega nace de sus propias filas.
    var montoFacturaManual by mutableStateOf("")
        private set
    /** Causa obligatoria del descuadre (dos opciones reales, no texto libre). Vacía = sin elegir. */
    var causaDiferenciaPapel by mutableStateOf("")
        private set
    /** Detalle libre opcional de la diferencia (acompaña a la causa, no la reemplaza). */
    var detalleDiferenciaPapel by mutableStateOf("")
        private set
    var usarSaldoAFavor by mutableStateOf(false)
        private set
    /**
     * Entrega parcial: por defecto se paga SOLO lo que llegó hoy. La persona puede
     * elegir pagar la factura completa si el proveedor se lo exige; nunca se asume.
     */
    var pagoFacturaCompleta by mutableStateOf(false)
        private set
    var fechaVencimientoPagoManual by mutableStateOf<String?>(null)
        private set
    var errorGeneral by mutableStateOf<String?>(null)
        private set

    val hayDatosSinGuardar: Boolean
        get() {
            val numOriginal = (facturaExistente?.numeroFactura ?: ultimaRecepcionConFactura?.numeroFactura).orEmpty().trim().uppercase()
            val numModificado = numeroFactura.trim().uppercase() != numOriginal && numeroFactura.isNotBlank()
            val emisionOriginal = (facturaExistente?.fechaEmision ?: ultimaRecepcionConFactura?.fechaEmisionPapel).orEmpty().trim()
            val emisionModificada = fechaEmisionPapel.trim() != emisionOriginal && fechaEmisionPapel.isNotBlank()
            val totalManualDigitado = montoFacturaManual.isNotBlank()
            val pagosDigitados = editorPagos.filas.isNotEmpty()
            val condicionPagoModificada = condicionPago != (
                facturaExistente?.condicionPago
                    ?: ultimaRecepcionConFactura?.condicionPago
                    ?: "Contado"
                )
            val saldoAFavorDigitado = saldoAFavorAplicado > 0.0
            val fechaVencimientoDigitada = !fechaVencimientoPagoManual.isNullOrBlank()
            val causaDigitada = causaDiferenciaPapel.isNotBlank() || detalleDiferenciaPapel.isNotBlank()
            val itemsConDatos = items.any { fila ->
                fila.esAdicional ||
                fila.cantidadRecibir != fila.cantidadPrecargada ||
                fila.loteNumero.isNotBlank() ||
                fila.vencimiento.isNotBlank() ||
                fila.bonificacionGratis.isNotBlank() ||
                fila.costoModificado
            }
            return numModificado || emisionModificada || totalManualDigitado || pagosDigitados ||
                condicionPagoModificada || saldoAFavorDigitado || fechaVencimientoDigitada || causaDigitada || itemsConDatos
        }

    /** Métodos REALES de esta sucursal para pagar al proveedor (sin POS: el POS
     * cobra a clientes, no paga proveedores). */
    val opcionesMetodoPago: List<InstanciaPago> = metodosPagoConfigurados
        .filter { EtiquetaMetodoPago.esValidaParaProveedor(it) }

    /** Dueño de la distribución del pago (lógica pura, sin UI). */
    val editorPagos = PagosMixtosEditorState(
        opcionesMetodo = if (opcionesMetodoPago.isNotEmpty()) {
            opcionesMetodoPago.map { EtiquetaMetodoPago.deInstancia(it) }
        } else {
            EtiquetaMetodoPago.baseParaProveedores
        },
        pagosIniciales = emptyList(),
        montoMaximo = 0.0,
        autoCompletarTotalUnicoMetodo = true
    )

    private val indicePresentaciones = catalogoProductos.associate {
        it.id to it.presentaciones
            .filter { p -> !p.esSoloConteo }
            .map { p ->
                com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                    presentacionId = p.id,
                    nombre = p.nombre,
                    // El nombre del catálogo puede ser "Caja x 100" o
                    // "Blisterx10": el empaque visible es "Caja" / "Blister". Sin
                    // este dato, la recepción no reconocía que la presentación
                    // facturada era la caja y perdía su contenido.
                    empaque = com.app.administradorfarmadon.compras.logica
                        .CalculoFinancieroFactura.nombrePresentacionVisible(p.nombre),
                    cantidad = p.unidades.toDouble(),
                    unidadMedida = p.unidadMedida
                )
            }
    }

    val items = mutableStateListOf<ItemEdicionFila>().apply {
        addAll(pedido.items.map { filaDesdeItem(it) })
    }

    /**
     * Traduce un producto de la orden en una fila editable nueva.
     * Una sola verdad para la construcción inicial del formulario y para la
     * fusión de órdenes actualizadas en vivo (R25: cero copias del mapeo).
     */
    private fun lotesPreviosEnOrdenPara(productoId: String): List<LotePrevioRecepcion> {
        val pid = productoId.trim()
        if (pid.isBlank()) return emptyList()
        val acum = LinkedHashMap<String, Pair<String, Int>>()
        pedido.recepcionesFisicas.asReversed().forEach { rec ->
            rec.items
                .filter { it.productoId.trim().equals(pid, ignoreCase = true) && it.loteNumero.isNotBlank() }
                .forEach { ri ->
                    val loteNorm = ri.loteNumero.trim().uppercase()
                    val vtoDesdeItem = FechaVencimientoHelper.normalizar(ri.vencimiento.trim()) ?: ri.vencimiento.trim()
                    val vtoDesdeInv = if (vtoDesdeItem.isBlank()) {
                        indiceLotes[loteNorm]?.firstOrNull { it.productoId == pid }?.vencimiento.orEmpty()
                    } else ""
                    val vtoFinal = vtoDesdeItem.ifBlank { vtoDesdeInv }
                    val cant = (ri.cantidadComprada + ri.bonificacionGratis).takeIf { it > 0 }
                        ?: kotlin.math.round(ri.cantidadTotal).toInt().coerceAtLeast(0)
                    val previo = acum[loteNorm]
                    if (previo == null) {
                        acum[loteNorm] = vtoFinal to cant
                    } else {
                        acum[loteNorm] = previo.first.ifBlank { vtoFinal } to (previo.second + cant)
                    }
                }
        }
        return acum.entries.map { (lote, pair) ->
            LotePrevioRecepcion(
                loteNumero = lote,
                vencimiento = pair.first,
                cantidadPrevia = pair.second
            )
        }
    }

    private fun costoPrevioEnOrdenPara(
        productoId: String,
        presentacionId: String,
        presentacionNombre: String
    ): Double? {
        val pid = productoId.trim()
        if (pid.isBlank()) return null
        val presVisBuscada = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
            .nombrePresentacionVisible(presentacionNombre)
        for (rec in pedido.recepcionesFisicas.asReversed()) {
            val match = rec.items.lastOrNull { ri ->
                if (!ri.productoId.trim().equals(pid, ignoreCase = true)) return@lastOrNull false
                val mismaPres = (presentacionId.isNotBlank() && ri.presentacionId == presentacionId) ||
                    com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                        .nombrePresentacionVisible(ri.presentacion)
                        .equals(presVisBuscada, ignoreCase = true)
                mismaPres && ((ri.cantidadComprada > 0 && ri.costoTotalReal > 0.0) || ri.costoUnitarioReal > 0.0)
            } ?: continue
            val costo = if (match.cantidadComprada > 0 && match.costoTotalReal > 0.0) {
                com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                    .redondear2(match.costoTotalReal / match.cantidadComprada)
            } else {
                match.costoUnitarioReal.takeIf { it > 0.0 }
            }
            if (costo != null && costo > 0.0) return costo
        }
        return null
    }

    private fun filaDesdeItem(item: ItemPedidoCompra): ItemEdicionFila {
        val prodCatalogo = catalogoProductos.firstOrNull { it.id == item.productoId }
        val codBarras = prodCatalogo?.secondaryCodes?.firstOrNull()?.ifBlank { prodCatalogo.code } ?: prodCatalogo?.code.orEmpty()
        val presentacionResuelta = if (item.presentacionId.isBlank() && prodCatalogo != null) {
            PresentacionCompraHelper.presentacionSeleccionada(
                producto = prodCatalogo,
                seleccion = SeleccionPresentacionCarrito(
                    presentacionId = "",
                    nombre = item.presentacion,
                    factorContenido = item.factorContenido
                )
            )
        } else {
            null
        }
        val presentacionIdFinal = item.presentacionId.ifBlank { presentacionResuelta?.id.orEmpty() }
        val costoRecordado = prodCatalogo?.let {
            PresentacionCompraHelper.costoRecordado(
                producto = it,
                presentacionId = presentacionIdFinal,
                presentacionNombre = item.presentacion,
                proveedorPreferido = pedido.proveedorId
            )
        }
        val costoPrevioOrden = costoPrevioEnOrdenPara(
            productoId = item.productoId,
            presentacionId = presentacionIdFinal,
            presentacionNombre = item.presentacion
        )
        val costoInicialResuelto = costoRecordado?.costo
            ?: costoPrevioOrden
            ?: item.precioCompra.takeIf { it > 0.0 && item.cantidadRecibida > 0 }
        val fechaCostoResuelta = costoRecordado?.fechaLegible?.takeIf { it.isNotBlank() }
            ?: if (costoPrevioOrden != null || (item.cantidadRecibida > 0 && item.precioCompra > 0.0)) "entrega previa" else ""
        return ItemEdicionFila(
            productoId = item.productoId,
            productoNombre = item.productoNombre,
            presentacion = item.presentacion,
            presentacionId = presentacionIdFinal,
            cantidadPedida = item.cantidad,
            cantidadPrevia = item.cantidadRecibida,
            cantidadPendiente = item.cantidadPendiente,
            precioCompraInicial = item.precioCompra,
            unidadBaseNombre = prodCatalogo?.contentUnit.orEmpty(),
            codigo = item.codigo.ifBlank { prodCatalogo?.code.orEmpty() },
            codigoBarras = codBarras,
            presentacionesProducto = indicePresentaciones[item.productoId].orEmpty(),
            costoInicial = costoInicialResuelto,
            costoRecordadoFecha = fechaCostoResuelta,
            contenidoPedidoInicial = item.factorContenido,
            contenidoProducto = prodCatalogo?.content.orEmpty(),
            lotesPreviosOrden = lotesPreviosEnOrdenPara(item.productoId),
            cantidadPrecargada = item.cantidadPendiente.takeIf { it > 0 }?.toString().orEmpty()
        )
    }

    /**
     * Fusiona una versión nueva de la orden (otro usuario agregó productos o cambió
     * cantidades) dentro de este formulario vivo SIN recrearlo (R10, R22).
     *
     * Regla de negocio: lo digitado por la persona (cantidades, lotes, vencimientos,
     * bonificaciones y su propio costo) NUNCA se sobrescribe. Solo entra la verdad
     * nueva de la orden: filas agregadas por el compañero y saldos/precio vigentes.
     * El costo de la orden solo se actualiza en filas donde la persona aún no
     * había tocado el costo (así no se inventa un "precio cambiado" falso).
     */
    fun fusionarOrdenActualizada(nuevaOrden: PedidoCompra) {
        val idsEnFormulario = items.map { it.productoId }.toSet()
        nuevaOrden.items.forEach { item ->
            if (item.productoId !in idsEnFormulario) items.add(filaDesdeItem(item))
        }
        val itemsOrden = nuevaOrden.items.associateBy { it.productoId }
        items.forEach { fila ->
            if (fila.esAdicional) return@forEach
            val itemOrden = itemsOrden[fila.productoId] ?: return@forEach
            val costoIntacto = !fila.costoModificado
            fila.cantidadPedida = itemOrden.cantidad
            fila.cantidadPrevia = itemOrden.cantidadRecibida
            fila.cantidadPendiente = itemOrden.cantidadPendiente
            fila.precioCompraInicial = itemOrden.precioCompra
            if (costoIntacto && fila.costoUnitario.isBlank()) {
                fila.costoUnitario = if (itemOrden.precioCompra > 0) {
                    String.format(Locale.US, "%.2f", itemOrden.precioCompra)
                } else ""
            }
        }
    }

    fun agregarProductoAdicional(prod: PharmProduct) {
        if (items.any { it.productoId == prod.id }) return
        val codBarras = prod.secondaryCodes.firstOrNull()?.ifBlank { prod.code } ?: prod.code
        val seleccionDefecto = PresentacionCompraHelper.seleccionPorDefecto(prod)
        val costoRecordado = PresentacionCompraHelper.costoRecordado(prod, seleccionDefecto)
        items.add(
            ItemEdicionFila(
                productoId = prod.id,
                productoNombre = prod.name,
                presentacion = PresentacionCompraHelper.nombreVisible(prod, seleccionDefecto),
                presentacionId = seleccionDefecto?.presentacionId.orEmpty(),
                cantidadPedida = 0,
                cantidadPrevia = 0,
                cantidadPendiente = 0,
                precioCompraInicial = PresentacionCompraHelper.costoUnitario(prod, seleccionDefecto),
                esAdicional = true,
                unidadBaseNombre = prod.contentUnit,
                codigo = prod.code,
                codigoBarras = codBarras,
                presentacionesProducto = indicePresentaciones[prod.id].orEmpty(),
                costoInicial = costoRecordado?.costo,
                costoRecordadoFecha = costoRecordado?.fechaLegible.orEmpty(),
                contenidoPedidoInicial = PresentacionCompraHelper.factorSeleccionado(prod, seleccionDefecto),
                contenidoProducto = prod.content
            )
        )
    }

    fun removerProductoAdicional(productoId: String) {
        items.removeAll { it.productoId == productoId && it.esAdicional }
    }

    /**
     * El proveedor trajo una presentación distinta: se aplica sobre la misma
     * fila, sin crear otro pedido, y se conserva la presentación pedida para
     * dejar el cambio visible en el acta y el historial.
     */
    fun cambiarPresentacionRecibida(
        fila: ItemEdicionFila,
        nueva: com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
    ) {
        val producto = catalogoProductos.firstOrNull { it.id == fila.productoId } ?: return
        fila.cambiarPresentacionRecibida(nueva, producto, pedido.proveedorId)
    }

    /** Deshace el cambio de presentación y vuelve a la que se pidió. */
    fun volverPresentacionPedida(fila: ItemEdicionFila) {
        val producto = catalogoProductos.firstOrNull { it.id == fila.productoId } ?: return
        fila.volverPresentacionPedida(producto, pedido.proveedorId)
    }

    fun descartarFaltante(productoId: String) {
        items.find { it.productoId == productoId }?.let { fila ->
            fila.faltanteDescartado = !fila.faltanteDescartado
        }
    }

    /**
     * Resultado de procesar un código escaneado o enviado desde el buscador universal.
     */
    sealed class ResultadoEscaneoRecepcion {
        /** Coincidió con un producto de la recepción (por código de barras, código interno o lote existente de ese producto). */
        data class Exito(val indexFila: Int, val resumenAccion: String) : ResultadoEscaneoRecepcion()
        /** El lote existe en el inventario de la sucursal, pero pertenece a un producto que NO está en esta orden. */
        data class LoteDeOtroProductoFueraDeOrden(
            val loteNumero: String,
            val productoNombre: String,
            val vencimiento: String
        ) : ResultadoEscaneoRecepcion()
        /**
         * CASO A: el código coincidió de forma inequívoca con un producto del pedido.
         * Quedó asignado EXCLUSIVAMENTE a ese ítem y a su lote; los demás ítems
         * del pedido no se tocaron.
         */
        data class CodigoAsignado(
            val indexFila: Int,
            val codigo: String,
            val productoNombre: String,
            val resumenAccion: String
        ) : ResultadoEscaneoRecepcion()
        /**
         * CASO B: el código no coincidió con ningún producto del pedido (o coincidió
         * con más de uno). No se sobrescribe nada: se pregunta a qué producto y a
         * qué lote se asigna.
         */
        data class RequiereElegirProductoParaCodigo(val codigo: String) : ResultadoEscaneoRecepcion()
        /** No quedan productos pendientes en la orden para recibir. */
        data class SinProductosPendientes(val codigo: String) : ResultadoEscaneoRecepcion()
    }

    /**
     * Asigna un número de lote nuevo a una fila específica elegida por la persona,
     * pre-rellenando vencimiento si existiera y sumando 1 unidad si estaba en 0.
     */
    fun asignarLoteDirectoAFila(indexFila: Int, loteBruto: String) {
        val fila = items.getOrNull(indexFila) ?: return
        val loteNorm = loteBruto.trim().uppercase().replace("\n", "").replace("\r", "").replace("\t", "")
        if (loteNorm.isBlank()) return
        fila.loteNumero = loteNorm
        val loteExistente = fila.loteExistenteMismoProducto(indiceLotes)
        if (loteExistente != null && loteExistente.vencimiento.isNotBlank() && fila.vencimiento.isBlank()) {
            fila.vencimiento = loteExistente.vencimiento
        }
        val cantActual = fila.cantidadRecibir.toIntOrNull() ?: 0
        if (cantActual == 0 && (fila.cantidadPendiente > 0 || fila.esAdicional)) {
            fila.cantidadRecibir = "1"
        }
        invalidarDeshacerLlenado()
        if (condicionPago == "Contado") sincronizarPagoContado()
    }

    /**
     * Códigos de barras asignados en esta recepción: cada código queda amarrado a
     * UN ítem y a UN lote (trazabilidad física de lo que realmente llegó al estante).
     *
     * La lista se reemplaza completa en cada asignación: los demás ítems quedan
     * intactos y en el mismo orden (actualización inmutable por id, R25).
     */
    var codigosAsignados by mutableStateOf<List<CodigoBarrasAsignado>>(emptyList())

    /**
     * Asigna el código escaneado a un único ítem y a su lote.
     *
     * No muta, pisa ni reordena ningún otro ítem: solo se reemplaza la entrada del
     * producto indicado dentro de [codigosAsignados] y se refleja el código en esa
     * fila. Devuelve false si el código viene vacío o el producto no está en la orden.
     */
    fun asignarCodigoBarras(productoId: String, loteNumero: String, codigoBruto: String): Boolean {
        val codigo = AsignacionCodigoBarrasRecepcion.normalizar(codigoBruto)
        if (codigo.isBlank()) return false
        val fila = items.firstOrNull { it.productoId == productoId } ?: return false
        val lote = loteNumero.trim().uppercase().ifBlank { fila.loteNumero.trim().uppercase() }
        codigosAsignados = AsignacionCodigoBarrasRecepcion.asignar(
            asignaciones = codigosAsignados,
            productoId = productoId,
            loteNumero = lote,
            codigo = codigo
        )
        fila.codigoBarrasAsignado = codigo
        return true
    }

    /**
     * Asigna el código escaneado a un ítem Y al lote que eligió la persona
     * (CASO B del selector manual).
     *
     * El lote se escribe solo en esa fila; los demás ítems no se tocan.
     */
    fun asignarCodigoBarrasConLote(productoId: String, loteNumero: String, codigoBruto: String): Boolean {
        val fila = items.firstOrNull { it.productoId == productoId } ?: return false
        val lote = loteNumero.trim().uppercase()
        if (lote.isNotBlank() && !fila.loteNumero.trim().equals(lote, ignoreCase = true)) {
            asignarLoteDirectoAFila(items.indexOf(fila), lote)
        }
        return asignarCodigoBarras(productoId, fila.loteNumero, codigoBruto)
    }

    /** Código de barras asignado a un ítem en esta recepción (vacío si no tiene). */
    fun codigoBarrasAsignadoDe(productoId: String): String =
        AsignacionCodigoBarrasRecepcion.codigoDe(codigosAsignados, productoId).orEmpty()

    /**
     * Procesa de forma inteligente cualquier código escaneado con pistola, incluso
     * cuando ningún campo tiene el foco activo:
     * 1. CASO A: si coincide de forma inequívoca con el código de barras o código
     *    interno de un producto de la orden, el código se asigna SOLO a ese ítem
     *    (actualización inmutable por id) y se suma +1 unidad.
     * 2. Si coincide con un N° de lote existente en `indiceLotes` (o ya escrito en una fila) de un producto de esta orden:
     *    detecta automáticamente a qué producto pertenece, le rellena el lote, su vencimiento registrado y suma +1 unidad.
     * 3. Si el lote existe en inventario pero es de un medicamento que NO está en la orden: avisa a qué producto pertenece.
     * 4. Si coincide por nombre con un único producto de la orden: lo enfoca y suma +1 unidad.
     * 5. CASO B: si no coincide con NADA, no se sobrescribe ningún ítem al azar:
     *    se devuelve [ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo] y la
     *    pantalla pregunta a qué producto y a qué lote se asigna.
     */
    fun procesarCodigoEscaneado(codigoBruto: String): ResultadoEscaneoRecepcion? {
        val codigo = codigoBruto.trim()
        if (codigo.isBlank()) return null
        val loteNorm = codigo.uppercase().replace("\n", "").replace("\r", "").replace("\t", "")

        // 1. ¿Es el código de barras (EAN/GTIN) o código interno de un producto de esta recepción?
        val porCodigoProducto = items.withIndex().filter { it.value.esCoincidenciaExactaCodigo(codigo) }
        if (porCodigoProducto.size == 1) {
            // CASO A: coincidencia inequívoca. El código se asigna SOLO a este ítem
            // (actualización inmutable por id): los demás ítems quedan intactos.
            val fila = porCodigoProducto.first().value
            val cantActual = fila.cantidadRecibir.toIntOrNull() ?: 0
            val maxRecibir = if (fila.esAdicional) Int.MAX_VALUE else fila.cantidadPendiente
            if (cantActual < maxRecibir) {
                fila.cantidadRecibir = (cantActual + 1).toString()
                invalidarDeshacerLlenado()
                if (condicionPago == "Contado") sincronizarPagoContado()
            }
            asignarCodigoBarras(fila.productoId, fila.loteNumero, codigo)
            return ResultadoEscaneoRecepcion.CodigoAsignado(
                indexFila = porCodigoProducto.first().index,
                codigo = codigo,
                productoNombre = fila.productoNombre,
                resumenAccion = "${fila.productoNombre} · Cant: ${fila.cantidadRecibir.ifBlank { "0" }} · Código $codigo"
            )
        }
        if (porCodigoProducto.size > 1) {
            // El código pertenece a más de un ítem de la orden: no se adivina, se pregunta (CASO B).
            return ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo(codigo)
        }

        // 2. ¿Es un N° de lote que YA está asignado a una fila de esta misma recepción?
        val porLoteEnOrden = items.withIndex().firstOrNull {
            it.value.loteNumero.trim().equals(loteNorm, ignoreCase = true)
        }
        if (porLoteEnOrden != null) {
            val fila = porLoteEnOrden.value
            val cantActual = fila.cantidadRecibir.toIntOrNull() ?: 0
            val maxRecibir = if (fila.esAdicional) Int.MAX_VALUE else fila.cantidadPendiente
            if (cantActual < maxRecibir) {
                fila.cantidadRecibir = (cantActual + 1).toString()
                invalidarDeshacerLlenado()
                if (condicionPago == "Contado") sincronizarPagoContado()
            }
            return ResultadoEscaneoRecepcion.Exito(
                indexFila = porLoteEnOrden.index,
                resumenAccion = "Lote $loteNorm · ${fila.productoNombre} (+1 und)"
            )
        }

        // 3. ¿Es un N° de lote que existe en el inventario de la sucursal (`indiceLotes`)?
        val lotesEnInventario = indiceLotes[loteNorm].orEmpty()
        if (lotesEnInventario.isNotEmpty()) {
            // Buscamos si alguno de los productos dueños de ese lote está en esta recepción
            val coincidenciaEnOrden = items.withIndex().firstOrNull { itemIdx ->
                lotesEnInventario.any { it.productoId == itemIdx.value.productoId }
            }
            if (coincidenciaEnOrden != null) {
                val fila = coincidenciaEnOrden.value
                val loteInv = lotesEnInventario.first { it.productoId == fila.productoId }
                fila.loteNumero = loteNorm
                if (loteInv.vencimiento.isNotBlank() && fila.vencimiento.isBlank()) {
                    fila.vencimiento = loteInv.vencimiento
                }
                val cantActual = fila.cantidadRecibir.toIntOrNull() ?: 0
                val maxRecibir = if (fila.esAdicional) Int.MAX_VALUE else fila.cantidadPendiente
                if (cantActual == 0 && maxRecibir > 0) {
                    fila.cantidadRecibir = "1"
                } else if (cantActual < maxRecibir) {
                    fila.cantidadRecibir = (cantActual + 1).toString()
                }
                invalidarDeshacerLlenado()
                if (condicionPago == "Contado") sincronizarPagoContado()
                return ResultadoEscaneoRecepcion.Exito(
                    indexFila = coincidenciaEnOrden.index,
                    resumenAccion = "Lote $loteNorm detectado en ${fila.productoNombre}" +
                        if (loteInv.vencimiento.isNotBlank()) " · Vence ${loteInv.vencimiento}" else ""
                )
            } else {
                // El lote sí existe en el inventario de la farmacia, pero su producto NO está en esta orden
                val otro = lotesEnInventario.first()
                return ResultadoEscaneoRecepcion.LoteDeOtroProductoFueraDeOrden(
                    loteNumero = loteNorm,
                    productoNombre = otro.productoNombre,
                    vencimiento = otro.vencimiento
                )
            }
        }

        // 4. ¿Coincide por nombre con un único producto de la orden?
        val coincidenciasNombre = items.withIndex().filter { it.value.coincideConBusqueda(codigo) }
        if (coincidenciasNombre.size == 1) {
            val unico = coincidenciasNombre.first()
            val fila = unico.value
            val cantActual = fila.cantidadRecibir.toIntOrNull() ?: 0
            if (cantActual == 0 && (fila.cantidadPendiente > 0 || fila.esAdicional)) {
                fila.cantidadRecibir = "1"
                invalidarDeshacerLlenado()
                if (condicionPago == "Contado") sincronizarPagoContado()
            }
            return ResultadoEscaneoRecepcion.Exito(
                indexFila = unico.index,
                resumenAccion = fila.productoNombre
            )
        }

        // 5. CASO B: el código no coincide con NADA de la orden (ni con un EAN,
        // ni con un código interno, ni con un lote registrado). No se sobrescribe
        // ningún ítem al azar: se abre el selector para elegir producto y lote.
        val capturables = items.withIndex().filter { !it.value.esCompleta && !it.value.faltanteDescartado }
        if (capturables.isEmpty()) {
            return ResultadoEscaneoRecepcion.SinProductosPendientes(loteNorm)
        }
        return ResultadoEscaneoRecepcion.RequiereElegirProductoParaCodigo(codigo)
    }

    /**
     * Cantidades tal como estaban antes del último "Llenar todo".
     * null = no hay nada que deshacer. Se guarda el texto exacto (incluidos vacíos)
     * para devolver la pantalla a como estaba, sin inventar cantidades.
     */
    private var cantidadesAntesDeLlenar by mutableStateOf<Map<String, String>?>(null)

    /** ¿Se puede deshacer el último "Llenar todo"? */
    val puedeDeshacerLlenado: Boolean
        get() = cantidadesAntesDeLlenar != null

    /**
     * Ahorro de trabajo al usuario: llena en 1 solo toque la cantidad a recibir con
     * lo pendiente de cada fila para pedidos que llegan completos (12-cerebro-diseno).
     *
     * Antes de tocar las filas guarda una foto de lo escrito para que la persona
     * pueda deshacer el llenado (R10, R22).
     */
    fun completarCantidadesPendientes() {
        cantidadesAntesDeLlenar = items.associate { it.productoId to it.cantidadRecibir }
        items.forEach { fila ->
            if (fila.cantidadPendiente > 0) {
                fila.cantidadRecibir = fila.cantidadPendiente.toString()
            }
        }
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    /**
     * Invalida el "Deshacer" cuando la persona edita una cantidad a mano: así el
     * atajo nunca pisa lo que acaba de escribir (R22).
     */
    fun invalidarDeshacerLlenado() {
        cantidadesAntesDeLlenar = null
    }

    /**
     * Deshace el último "Llenar todo": devuelve cada cantidad a como estaba antes,
     * incluidos los campos que estaban vacíos, y re-sincroniza el pago al contado.
     * No toca lotes, vencimientos, costos ni bonificaciones.
     */
    fun deshacerLlenado() {
        val previas = cantidadesAntesDeLlenar ?: return
        previas.forEach { (productoId, cantidad) ->
            items.firstOrNull { it.productoId == productoId }?.cantidadRecibir = cantidad
        }
        cantidadesAntesDeLlenar = null
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    // Al abrir con pago al contado, el monto a pagar se auto-completa (total menos
    // saldo a favor): el usuario no escribe de más ni de menos por descuido.
    init {
        if (condicionPago == "Contado" && !esSinComprobanteActual && numeroFactura.isNotBlank()) sincronizarPagoContado()
    }

    fun onFacturaChanged(valor: String) {
        numeroFactura = valor.uppercase().replace("\n", "").replace("\r", "").replace("\t", "")
        if (esSinComprobante(numeroFactura)) {
            // Solo al elegir explícitamente S/C se apagan los pagos y el saldo a favor.
            editorPagos.limpiar()
            usarSaldoAFavor = false
            condicionPago = "Contado"
            diasCredito = null
            fechaVencimientoPagoManual = null
            fechaVencimientoPorPlazo = null
        } else if (numeroFactura.isBlank()) {
            // Campo vacío temporalmente (ej. activó saldo a favor o está por escribir):
            // conservamos usarSaldoAFavor para evitar que tenga que volver a encenderlo abajo.
            editorPagos.limpiar()
            condicionPago = "Contado"
            diasCredito = null
            fechaVencimientoPagoManual = null
            fechaVencimientoPorPlazo = null
        } else if (condicionPago == "Contado") {
            sincronizarPagoContado()
        }
        errorGeneral = null
    }

    /** Limpia comprobante, monto papel, pagos y saldo a favor cuando la persona elige explícitamente "Sin factura". */
    fun activarModoSinFactura() {
        numeroFactura = ""
        montoFacturaManual = ""
        usarSaldoAFavor = false
        editorPagos.limpiar()
        condicionPago = "Contado"
        diasCredito = null
        fechaVencimientoPagoManual = null
        fechaVencimientoPorPlazo = null
        errorGeneral = null
    }

    fun onCondicionPagoChanged(condicion: String) {
        val efectiva = if (esPedidoSinProveedor && condicion.contains("Crédito", ignoreCase = true)) {
            "Contado"
        } else {
            condicion
        }
        condicionPago = efectiva
        // Al cambiar de condición se limpia el plazo: no se arrastra una fecha de la otra opción.
        diasCredito = null
        fechaVencimientoPagoManual = null
        fechaVencimientoPorPlazo = null
        if (efectiva == "Contado") {
            sincronizarPagoContado()
        } else if (efectiva == "Crédito") {
            editorPagos.limpiar()
        }
        errorGeneral = null
    }

    fun onDiasCreditoChanged(dias: Int) {
        // La fecha de una factura continuada se ajusta desde Cuentas por Pagar, no aquí.
        if (facturaContinua) return
        diasCredito = dias
        fechaVencimientoPagoManual = null
        // Se fija una sola vez al elegir el plazo: estable para mostrar y para la huella.
        fechaVencimientoPorPlazo = calcularFechaPlazo(dias)
    }

    fun onFechaVencimientoPagoManualChanged(fecha: String) {
        if (facturaContinua) return
        fechaVencimientoPagoManual = fecha
        diasCredito = null
        fechaVencimientoPorPlazo = null
        errorGeneral = null
    }

    /**
     * Desvincula temporalmente la entrega actual de la factura previa para registrar
     * un comprobante nuevo (o sin factura) cuando el proveedor parte un pedido en 2+ facturas.
     */
    fun activarOtraFacturaEnParcial() {
        if (!puedeUsarOtraFacturaEnParcial) return
        usarNuevaFacturaEnParcial = true
        numeroFactura = ""
        fechaEmisionPapel = ""
        montoFacturaManual = ""
        condicionPago = "Contado"
        diasCredito = null
        fechaVencimientoPagoManual = null
        fechaVencimientoPorPlazo = null
        usarSaldoAFavor = false
        editorPagos.limpiar()
        errorGeneral = null
    }

    /**
     * Revierte [activarOtraFacturaEnParcial] y vuelve a encadenar la entrega actual
     * con la factura previa de la orden.
     */
    fun volverAFacturaPreviaEnParcial() {
        if (!puedeUsarOtraFacturaEnParcial) return
        usarNuevaFacturaEnParcial = false
        numeroFactura = facturaExistente?.numeroFactura?.trim()?.uppercase()
            ?: ultimaRecepcionConFactura?.numeroFactura?.trim()?.uppercase().orEmpty()
        fechaEmisionPapel = facturaExistente?.fechaEmision?.trim()
            ?: ultimaRecepcionConFactura?.fechaEmisionPapel?.trim().orEmpty()
        montoFacturaManual = ""
        condicionPago = if (esPedidoSinProveedor) {
            "Contado"
        } else {
            facturaExistente?.condicionPago ?: ultimaRecepcionConFactura?.condicionPago ?: "Contado"
        }
        diasCredito = null
        fechaVencimientoPagoManual = null
        fechaVencimientoPorPlazo = null
        usarSaldoAFavor = false
        editorPagos.limpiar()
        if (condicionPago == "Contado" && !esSinComprobanteActual && numeroFactura.isNotBlank()) {
            sincronizarPagoContado()
        }
        errorGeneral = null
    }

    fun onMontoFacturaChanged(valor: String) {
        montoFacturaManual = valor
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    fun onCausaDiferenciaChanged(valor: String) {
        causaDiferenciaPapel = valor
        errorGeneral = null
    }

    fun onDetalleDiferenciaChanged(valor: String) {
        detalleDiferenciaPapel = valor
        errorGeneral = null
    }

    /** ¿El descuadre existe pero aún no tiene causa elegida? (registrar exige causa, no bloquea). */
    val faltaCausaDiferencia: Boolean
        get() = hayDescuadrePapel && causaDiferenciaPapel.isBlank()

    fun onUsarSaldoAFavorChanged(usar: Boolean) {
        usarSaldoAFavor = usar
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    /**
     * Decide si el pago de contado cubre solo lo recibido hoy o la factura completa.
     *
     * @param completa Verdadero para pagar el total del papel; falso para pagar lo recibido.
     */
    fun onPagoFacturaCompletaChanged(completa: Boolean) {
        pagoFacturaCompleta = completa
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    fun onErrorMostrado() {
        errorGeneral = null
    }

    fun setError(msg: String) {
        errorGeneral = msg
    }

    /**
     * Al contado el monto se auto-completa con lo que corresponde pagar hoy:
     * lo recibido en una entrega parcial, o el saldo de la factura si se eligió
     * pagarla completa. Nunca se auto-rellena la factura entera por descuido.
     */
    fun sincronizarPagoContado() {
        if (condicionPago != "Contado") return
        // S/C o sin factura no lleva pago: jamás auto-rellena dinero sin papel formal.
        if (esSinComprobanteActual || numeroFactura.isBlank()) return
        val auto = montoPagoContadoSugerido
        if (auto >= 0.0) editorPagos.actualizarMontoMaximo(auto)
    }

    // ── CÁLCULOS EN VIVO ──
    val unidadesCompradas: Int get() = items.sumOf { it.cantidadRecibir.toIntOrNull() ?: 0 }
    val unidadesRegalo: Int get() = items.sumOf { it.bonificacionGratis.toIntOrNull() ?: 0 }
    val unidadesRecibidasAntes: Int get() = items.sumOf { it.cantidadPrevia }
    val unidadesEstaEntrega: Int get() = items.sumOf { it.totalHoy }
    /**
     * Etiqueta humana de lo que entra hoy en el empaque real: "2 Blíster · 20 Tab".
     * Con varias presentaciones distintas se conserva el conteo de líneas para no
     * sumar peras con manzanas; el detalle vive en cada fila.
     */
    val etiquetaUnidadesEntrega: String
        get() {
            val conCantidad = items.filter { it.totalHoy > 0 }
            if (conCantidad.isEmpty()) return "0 und"
            if (conCantidad.size == 1) {
                val fila = conCantidad.first()
                val nombre = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                    .nombrePresentacionVisible(fila.presentacionRecibida)
                    .ifBlank { "und" }
                val contenido = if (fila.contenidoPresentacion > 1.0) {
                    " · ${com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper.formatearCantidad(fila.totalHoy * fila.contenidoPresentacion)} " +
                        fila.unidadBaseNombre.ifBlank { "und" }
                } else ""
                return "${fila.totalHoy} $nombre$contenido"
            }
            return "$unidadesEstaEntrega und · ${conCantidad.size} productos"
        }
    /** C5: lo que cierra el pedido es SOLO lo comprado. El regalo no da por surtida la línea. */
    val unidadesRecibidasDespues: Int
        get() = unidadesRecibidasAntes + items.sumOf { it.cantidadRecibir.toIntOrNull() ?: 0 }
    val unidadesPendientesDespues: Int
        get() = items.sumOf {
            (it.cantidadPendiente - (it.cantidadRecibir.toIntOrNull() ?: 0)).coerceAtLeast(0)
        }
    val totalCostoCalculado: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.redondear2(
            items.sumOf {
                (it.cantidadRecibir.toIntOrNull() ?: 0) * (it.costoUnitario.replace(',', '.')
                    .toDoubleOrNull() ?: 0.0)
            }
        )
    val totalFacturaFinal: Double
        get() = montoFacturaManual.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
            ?: totalCostoCalculado

    /**
     * C4 (raíz): el monto que la persona escribió en el papel del proveedor, si lo escribió.
     * null = no hay monto manual (el total es la suma de las filas y por tanto cuadra).
     */
    val montoPapelManual: Double?
        get() = montoFacturaManual.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }

    /**
     * Monto grande que resume la recepción: el total del papel si ya se conoce;
     * si no, el costo de lo que entra hoy. Fuente única para el resumen y la barra fija.
     */
    val montoResumenRecepcion: Double
        get() {
            if (esSinComprobanteActual) return totalCostoCalculado
            if (facturaSinTotalFijo) {
                return (facturaExistenteActiva?.montoAcumulado ?: 0.0) + totalCostoCalculado
            }
            montoPapelManual?.let { return it }
            if (facturaContinua) return montoPapelFijo ?: totalCostoCalculado
            return totalCostoCalculado
        }

    /** Hay mercadería del pedido que todavía no llegó. */
    val pagosPendientesMercaderia: Boolean
        get() = unidadesPendientesDespues > 0

    /**
     * Monto que corresponde pagar hoy al contado.
     *
     * En una entrega parcial, por defecto se paga solo el valor de lo que llegó
     * hoy (menos el saldo a favor aplicado): pagar la factura completa es una
     * decisión explícita, nunca un descuido. Si no hay mercadería pendiente, el
     * monto es el saldo real de la factura.
     *
     * @return Importe a pagar hoy con los métodos de caja o banco.
     */
    val montoPagoContadoSugerido: Double
        get() {
            val neto = liquidacionSaldoAFavor.netoAPagar
            if (!pagosPendientesMercaderia || pagoFacturaCompleta) return neto
            val recibidoHoy = (totalCostoCalculado - saldoAFavorAplicado)
                .coerceAtLeast(0.0)
            return minOf(recibidoHoy, neto)
        }

    /** Etiqueta honesta del monto de [montoResumenRecepcion]. */
    val etiquetaResumenRecepcion: String
        get() {
            if (esSinComprobanteActual) return "TOTAL DE LO QUE ENTRA HOY"
            if (facturaSinTotalFijo) return "SIN TOTAL FIJO"
            if (montoPapelManual != null) return "TOTAL DEL PAPEL"
            if (facturaContinua && montoPapelFijo != null) return "TOTAL DEL PAPEL · FIJO"
            return "TOTAL DE LO QUE ENTRA HOY"
        }

    /**
     * Monto que manda la barra fija de asentar: el dinero realmente en juego
     * (lo que hay que pagar al contado o lo que queda a crédito), no el papel completo.
     */
    val montoBarraRecepcion: Double
        get() = when {
            esSinComprobanteActual -> totalCostoCalculado
            condicionPago == "Crédito" -> liquidacionSaldoAFavor.netoAPagar
            else -> montoPagoContadoSugerido
        }

    /** Etiqueta honesta del monto de [montoBarraRecepcion]. */
    val etiquetaBarraRecepcion: String
        get() = when {
            esSinComprobanteActual -> "TOTAL DE LO QUE ENTRA HOY"
            condicionPago == "Crédito" -> "SALDO A CRÉDITO"
            pagosPendientesMercaderia && !pagoFacturaCompleta -> "A PAGAR HOY"
            facturaContinua -> "SALDO A PAGAR"
            else -> "TOTAL A PAGAR"
        }

    /**
     * Tres verdades: el papel lo pone solo la persona leyéndolo. Si hay monto
     * manual de hoy, ese es el papel. Si no, el papel que continúa (fijo).
     * Sin ninguno, el comprobante no tiene total (null) y la deuda crece con
     * lo recibido. S/C jamás es papel.
     */
    val papelTotal: Double?
        get() {
            if (esSinComprobanteActual) return null
            montoPapelManual?.let { return it }
            return montoPapelFijo
        }

    /**
     * Lo ya recibido de ESTA factura antes de hoy. NO es deuda: es respaldo.
     * Mismas tres fuentes que la puerta, en el mismo orden: productos de la
     * factura primero, acumulado como respaldo, entregas previas si no hay factura.
     */
    private val recibidoPrevioFactura: Double
        get() {
            facturaExistenteActiva?.let { fac ->
                VerdadFactura.recibidoPrevio(
                    fac.items.map { it.costoTotal },
                    fac.montoAcumulado
                ).takeIf { it > 0.0 }?.let { return it }
            }
            val num = numeroFactura.trim()
            if (num.isBlank() || esSinComprobante(num)) return 0.0
            return pedido.recepciones
                .filter { it.esEntregaFisica && it.numeroFactura.trim().equals(num, ignoreCase = true) }
                .sumOf { rec -> rec.items.sumOf { it.costoTotalReal } }
                .coerceAtLeast(0.0)
        }

    /** Las tres verdades, calculadas por la fuente única. */
    val verdadFactura: VerdadFactura
        get() = VerdadFactura.calcular(
            papel = papelTotal,
            recibidoPrevio = recibidoPrevioFactura,
            recibidoHoy = totalCostoCalculado
        )

    /** Lo recibido en total con lo de hoy. */
    val recibidoTotalConHoy: Double get() = verdadFactura.recibido

    /**
     * Solo el EXCESO es anómalo. Un pedido incompleto se informa, no se bloquea:
     * la mercadería está entrando bien y el papel está bien.
     */
    val hayDescuadrePapel: Boolean get() = verdadFactura.esAnomalo()

    /** Texto humano del descuadre, con la cifra real. Vacío si cuadra. */
    fun textoDescuadrePapel(simboloMoneda: String): String {
        if (!hayDescuadrePapel) return ""
        val papel = papelTotal ?: 0.0
        val recibido = recibidoTotalConHoy
        val dif = kotlin.math.abs(verdadFactura.diferencia)
        val monto = String.format(Locale.US, "%.2f", papel)
        val rec = String.format(Locale.US, "%.2f", recibido)
        val delta = String.format(Locale.US, "%.2f", dif)
        val detallePrevio = if (recibidoPrevioFactura > 0.01) {
            " (" + String.format(Locale.US, "%.2f", recibidoPrevioFactura) + " antes + " +
                String.format(Locale.US, "%.2f", totalCostoCalculado) + " hoy)"
        } else ""
        return if (verdadFactura.diferencia > 0) {
            "El papel del proveedor dice $simboloMoneda $monto y lo recibido suma $simboloMoneda $rec$detallePrevio. Faltan $simboloMoneda $delta por recibir."
        } else {
            "Lo recibido suma $simboloMoneda $rec$detallePrevio y el papel del proveedor dice $simboloMoneda $monto. Sobran $simboloMoneda $delta."
        }
    }

    /**
     * C4: constancia real en el acta. Si la persona confirmó un descuadre, queda escrito
     * con las cifras exactas y la causa elegida para que mañana se pueda auditar y
     * conciliar sin adivinar.
     */
    fun notasActaDescuadre(simboloMoneda: String): String {
        if (!hayDescuadrePapel) return ""
        val base = textoDescuadrePapel(simboloMoneda)
        val causa = com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel.etiqueta(causaDiferenciaPapel)
        val causaTxt = if (causa.isNotBlank()) " Causa registrada: $causa." else ""
        val detalleTxt = if (detalleDiferenciaPapel.isNotBlank()) " Detalle: ${detalleDiferenciaPapel.trim()}." else ""
        return base + causaTxt + detalleTxt + " El usuario confirmó el descuadre al asentar."
    }
    val montoPagadoFinal: Double
        get() {
            // S/C no lleva pago: el contado se fuerza a 0 en lo que sale hacia el servidor.
            if (esSinComprobanteActual) return 0.0
            if (condicionPago == "Crédito") return 0.0
            return editorPagos.sumaPorciones
        }
    val liquidacionSaldoAFavor: SaldoAFavorLiquidacion
        get() = SaldoAFavorCalculo.liquidacion(
            saldoAFavorDisponible,
            usarSaldoAFavor,
            deudaVivaAntesDePago
        )
    val saldoAFavorAplicado: Double
        get() = liquidacionSaldoAFavor.aplicado

    /**
     * ¿Esta recepción registra dinero real que deba viajar al servidor?
     * Crédito nace pendiente y S/C no lleva pago: en ambos casos se envía vacío.
     */
    val registraPagoAlAsentar: Boolean
        get() = condicionPago != "Crédito" && !esSinComprobanteActual

    /** Monto pagado que realmente se asienta (cero en Crédito y en S/C). */
    val montoPagadoParaAsentar: Double
        get() = if (registraPagoAlAsentar) montoPagadoFinal else 0.0

    /** Método legado del primer pago; vacío cuando no se registra dinero. */
    val metodoPagoParaAsentar: String
        get() = if (registraPagoAlAsentar) (editorPagos.pagos.firstOrNull()?.metodoPago ?: "") else ""

    /** Porciones reales del pago mixto; vacías en Crédito y en S/C. */
    val pagosParaAsentar: List<PagoDetalle>
        get() = if (registraPagoAlAsentar) editorPagos.pagos else emptyList()

    /** Saldo a favor que se descuenta; sin comprobante formal no se aplica. */
    val saldoAFavorParaAsentar: Double
        get() = if (numeroFactura.isBlank() || esSinComprobanteActual) {
            0.0
        } else {
            saldoAFavorAplicado
        }
    val montoPagadoAntes: Double
        get() = facturaExistenteActiva?.totalAbonadoReal
            ?: pedido.recepciones.filter {
                it.numeroFactura.trim().equals(numeroFactura.trim(), ignoreCase = true)
            }.sumOf { it.montoPagado }
    val saldoFacturaAntesDePago: Double
        get() {
            facturaExistenteActiva?.let { return it.saldoPendienteReal }
            // Factura continuada sin el documento vivo (no vino en la lista de facturas):
            // se reconstruye el saldo con la última entrega del mismo comprobante.
            if (!facturaContinua) return 0.0
            val previa = ultimaRecepcionConFacturaActiva ?: return 0.0
            val base = previa.papelMonto.takeIf { it > 0.0 }
                ?: previa.montoFactura.takeIf { it > 0.0 }
                ?: previa.recibidoAcumulado.takeIf { it > 0.0 }
                ?: 0.0
            return (base - montoPagadoAntes).coerceAtLeast(0.0)
        }

    /** Deuda viva de ESTA factura antes de pagar hoy: factura nueva = total; factura continuada = saldo pendiente. */
    val deudaVivaAntesDePago: Double
        get() = when {
            facturaSinTotalFijo -> totalCostoCalculado
            facturaExistenteActiva != null || facturaContinua -> saldoFacturaAntesDePago
            else -> totalFacturaFinal
        }
    val esContado: Boolean
        get() = condicionPago == "Contado"

    /** ¿El número actual es "sin comprobante"? (S/C o campo vacío; misma vara que el servidor). */
    val esSinComprobanteActual: Boolean
        get() = numeroFactura.isBlank() || esSinComprobante(numeroFactura)

    /**
     * ¿Hay dinero que viajaría con un S/C? Misma vara que el servidor
     * (monto pagado, porciones de pago o saldo a favor aplicado).
     * Se lee en crudo (editor), no el final forzado a 0.
     */
    private val hayDineroS_C: Boolean
        get() {
            if (saldoAFavorAplicado > 0.01) return true
            if (condicionPago == "Crédito") return false
            return editorPagos.sumaPorciones > 0.01 || editorPagos.pagos.isNotEmpty()
        }

    /**
     * Regla única de edición de la recepción (R25/R26): no se escribe mientras la
     * recepción se está asentando ni cuando otro compañero tiene tomada la misma orden.
     *
     * Vive aquí para que la matriz y la liquidación no dupliquen ni inviertan la condición.
     *
     * @param procesando Indica si la recepción se está guardando en Firebase.
     * @param presenciaAjena Nombre del compañero que tiene la orden, o null si está libre.
     * @return true cuando todos los controles de captura deben quedar en solo lectura.
     */
    fun edicionBloqueada(procesando: Boolean, presenciaAjena: String?): Boolean =
        procesando || presenciaAjena != null

    val hayFaltantes: Boolean get() = items.any { it.tieneFaltante }
    val algoPorRecibir: Boolean get() = items.any { it.totalHoy > 0 }
    val productosConSobrante: Int get() = items.count { it.esSobrante }
    val itemsConSobrante: List<String>
        get() = items
            .filter { !it.esAdicional && (it.cantidadRecibir.toIntOrNull() ?: 0) > it.cantidadPendiente }
            .map { it.productoNombre }
    val lotesRepetidosNuevos: List<String>
        get() = items.mapNotNull {
            it.loteNumero.trim().uppercase()
                .takeIf { s -> s.isNotBlank() && !indiceLotes.containsKey(s) }
        }
            .groupingBy { it }.eachCount().filterValues { it > 1 }.keys.toList()

    /**
     * Detecta si alguna fila ingresó un lote que ya pertenece a OTRO producto en inventario.
     */
    val conflictosLoteConOtroProducto: List<ConflictoLote>
        get() = items.filter { it.loteNumero.trim().isNotBlank() }.mapNotNull { fila ->
            val otro = fila.conflictoConOtroProducto(indiceLotes) ?: return@mapNotNull null
            ConflictoLote(
                loteNumero = fila.loteNumero.trim().uppercase(),
                productoActualNombre = fila.productoNombre,
                productoDuplicadoNombre = otro.productoNombre,
                esDeInventario = true,
                vencimientoExistente = otro.vencimiento,
                stockExistente = otro.cantidad
            )
        }

    /**
     * Detecta si dos filas distintas en la misma orden tienen el MISMO número de lote para productos diferentes.
     */
    val lotesDuplicadosEntreFilas: List<ConflictoLote>
        get() {
            val activos = items.filter { it.loteNumero.trim().isNotBlank() }
            val resultado = mutableListOf<ConflictoLote>()
            val vistos = mutableMapOf<String, ItemEdicionFila>()
            for (fila in activos) {
                val num = fila.loteNumero.trim().uppercase()
                val anterior = vistos[num]
                if (anterior != null && anterior.productoId != fila.productoId) {
                    resultado.add(
                        ConflictoLote(
                            loteNumero = num,
                            productoActualNombre = fila.productoNombre,
                            productoDuplicadoNombre = anterior.productoNombre,
                            esDeInventario = false
                        )
                    )
                } else {
                    vistos[num] = fila
                }
            }
            return resultado
        }

    /**
     * Detecta si se ingresó un vencimiento diferente para un lote que ya existe en el mismo producto.
     */
    val itemsConDiscordanciaVencimientoLote: List<Pair<ItemEdicionFila, LoteExistenteVista>>
        get() = items.filter { it.loteNumero.trim().isNotBlank() }.mapNotNull { fila ->
            val mismo = fila.loteExistenteMismoProducto(indiceLotes) ?: return@mapNotNull null
            val vtoFila = FechaVencimientoHelper.normalizar(fila.vencimiento.trim()) ?: fila.vencimiento.trim()
            val vtoExistente = FechaVencimientoHelper.normalizar(mismo.vencimiento.trim()) ?: mismo.vencimiento.trim()
            if (vtoFila.isNotBlank() && vtoExistente.isNotBlank() && vtoFila != vtoExistente) {
                Pair(fila, mismo)
            } else null
        }


    /**
     * Primer conflicto activo de lote para mostrar de forma flotante o focalizada.
     */
    val primerConflictoLote: ConflictoLote?
        get() = conflictosLoteConOtroProducto.firstOrNull() ?: lotesDuplicadosEntreFilas.firstOrNull()


    /**
     * ¿Lo que llega hoy es solo regalo? El regalo acompaña una compra YA recibida.
     * Si el pedido no ha recibido nada, un ingreso solo de REG no se permite.
     * Si ya hubo compra recibida, el proveedor puede completar con regalo.
     */
    val soloRegalosSinCompra: Boolean
        get() {
            val yaHuboCompra = items.any { it.cantidadPrevia > 0 }
            if (yaHuboCompra) return false
            val entregas = items.filter { it.totalHoy > 0 }
            return entregas.isNotEmpty() && entregas.none {
                (it.cantidadRecibir.toIntOrNull() ?: 0) > 0
            }
        }

    val itemsSinLote: List<String>
        get() = items.filter { it.leFaltaLote }.map { it.productoNombre }

    val itemsVtoInvalido: List<String>
        get() = items.filter { it.leFaltaVencimiento }.map { it.productoNombre }

    val itemsSinCosto: List<String>
        get() = items.filter { it.leFaltaCosto }.map { it.productoNombre }

    /** Cantidad de productos que ya tienen unidades capturadas para esta entrega. */
    val filasConCantidad: Int
        get() = items.count { it.totalHoy > 0 }

    /**
     * ¿La fila ya no requiere trabajo de la persona?
     *
     * Es verdadera cuando la fila está completa de la orden, cuando su faltante fue
     * descartado o cuando ya se capturó y tiene lote, vencimiento y costo válidos.
     * Una fila con saldo pendiente y sin cantidad capturada NO se considera resuelta:
     * sigue a la vista para que nadie la olvide.
     */
    fun filaResuelta(fila: ItemEdicionFila): Boolean =
        fila.esCompleta || fila.faltanteDescartado ||
            (fila.totalHoy > 0 && !fila.leFaltaLote && !fila.leFaltaVencimiento && !fila.leFaltaCosto)

    /**
     * Primera fila que la persona debe revisar, en este orden:
     * 1) lo ya capturado con datos incompletos (lote, vencimiento o costo);
     * 2) la primera fila con saldo por recibir que aún no tiene cantidad.
     *
     * @return Índice dentro de [items], o -1 cuando no queda nada por revisar.
     */
    val primerIndicePendiente: Int
        get() {
            val conDatosIncompletos = items.indexOfFirst {
                it.totalHoy > 0 && (it.leFaltaLote || it.leFaltaVencimiento || it.leFaltaCosto)
            }
            if (conDatosIncompletos >= 0) return conDatosIncompletos
            return items.indexOfFirst { !it.esCompleta && !it.faltanteDescartado && it.totalHoy == 0 }
        }

    /** Pago declarado vs detalle por método: deben ser EL MISMO número (tolerancia 1 céntimo). */
    val descuadreDetallePago: Boolean
        get() = condicionPago == "Contado" && montoPagoContadoSugerido > 0.0 &&
                editorPagos.filas.isNotEmpty() &&
                kotlin.math.abs(editorPagos.sumaPorciones - montoPagoContadoSugerido) > 0.01

    /** Validación en vivo de la fecha de emisión del comprobante (R3: cero fallos en silencio) */
    val fechaEmisionInvalida: Boolean
        get() {
            val f = fechaEmisionPapel.trim()
            if (f.isBlank()) return false
            return try {
                val sdfVerif = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                    isLenient = false
                    timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
                }
                val date = sdfVerif.parse(f) ?: return true
                val calHoy = Calendar.getInstance(com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()).apply {
                    timeInMillis = HoraServidor.ahoraMs()
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                date.time > calHoy.timeInMillis
            } catch (e: Exception) {
                true
            }
        }

    // ── PREVENCIÓN ACTIVA: el botón se bloquea solo y dice qué falta ──
    val puedeAsentar: Boolean
        get() {
            if (!algoPorRecibir) return false
            if (soloRegalosSinCompra) return false
            if (esFacturaDuplicada) return false
            val esSinPapel = esSinComprobanteActual || numeroFactura.isBlank()
            if (esSinPapel && hayDineroS_C) return false
            if (totalFacturaFinal <= 0.0) return false
            if (fechaEmisionInvalida) return false
            if (itemsConSobrante.isNotEmpty()) return false
            if (itemsSinLote.isNotEmpty()) return false
            if (itemsVtoInvalido.isNotEmpty()) return false
            if (itemsSinCosto.isNotEmpty()) return false
            if (lotesRepetidosNuevos.isNotEmpty()) return false
            if (conflictosLoteConOtroProducto.isNotEmpty()) return false
            if (lotesDuplicadosEntreFilas.isNotEmpty()) return false
            if (itemsConDiscordanciaVencimientoLote.isNotEmpty()) return false


            if (condicionPago == "Crédito") {
                return !faltaPlazoCredito
            }

            // Contado sin papel (S/C o sin factura): el pago va forzado a 0 — ya no hay reparto que exigir
            // (el caso sin comprobante con dinero quedó bloqueado arriba con su mensaje).
            if (esSinPapel) return true

            // Contado: se exige cubrir el monto que corresponde pagar HOY,
            // no la factura completa cuando la mercadería está pendiente.
            if (montoPagoContadoSugerido > 0.0) {
                if (editorPagos.filas.isEmpty()) return false
                if (!editorPagos.cuadra) return false
                val suma = editorPagos.sumaPorciones
                if (kotlin.math.abs(suma - montoPagoContadoSugerido) > 0.01) return false
            }
            return true
        }

    val razonesBloqueo: List<String>
        get() = buildList {
            if (!algoPorRecibir) add("Escribe las unidades que están llegando hoy")
            if (soloRegalosSinCompra) add("Incluye al menos una unidad comprada (los regalos acompañan una compra)")
            val esSinPapel = esSinComprobanteActual || numeroFactura.isBlank()
            if (esSinPapel && hayDineroS_C) {
                if (usarSaldoAFavor && numeroFactura.isBlank()) {
                    add("Ingresa el N° de comprobante arriba para aplicar el saldo a favor")
                } else {
                    add("Sin comprobante no lleva pago: pon número de factura o deja el pago en 0.00")
                }
            }
            if (esFacturaDuplicada) {
                val fac = facturaDuplicadaDeOtroPedido
                val fecha = fac?.fechaEmision?.ifBlank { fac.fechaRegistro }.orEmpty()
                val detalle =
                    if (fac?.pedidoNumeroOrden?.isNotBlank() == true) "en la orden ${fac.pedidoNumeroOrden}" else "en un comprobante previo"
                add("La factura '$numeroFactura' ya fue registrada para este proveedor $detalle${if (fecha.isNotBlank()) " el $fecha" else ""}. Usa un comprobante no registrado.")
            }
            if (fechaEmisionInvalida) add("La fecha de emisión del comprobante debe ser válida (dd/mm/aaaa) y no futura")
            if (totalFacturaFinal <= 0.0) add("Ingresa las cantidades y costos de los productos recibidos para calcular el total")
            if (itemsConSobrante.isNotEmpty()) add(
                "Recibes más de lo pedido en: ${
                    itemsConSobrante.joinToString(
                        ", "
                    )
                }. El máximo es lo que falta del pedido; el exceso solo puede ir en REG."
            )
            if (itemsSinLote.isNotEmpty()) add(
                "Falta escribir el lote físico en: ${
                    itemsSinLote.joinToString(
                        ", "
                    )
                }"
            )
            if (itemsVtoInvalido.isNotEmpty()) add(
                "Fecha de vencimiento inválida o vencida en: ${
                    itemsVtoInvalido.joinToString(
                        ", "
                    )
                }"
            )
            if (itemsSinCosto.isNotEmpty()) add(
                "Falta costo unitario en: ${
                    itemsSinCosto.joinToString(
                        ", "
                    )
                }"
            )
            if (lotesRepetidosNuevos.isNotEmpty()) add("El lote '${lotesRepetidosNuevos.first()}' está repetido en distintos productos nuevos")
            conflictosLoteConOtroProducto.firstOrNull()?.let {
                add("Lote existente N° ${it.loteNumero} pertenece al producto '${it.productoDuplicadoNombre}'. Usa un lote propio para '${it.productoActualNombre}'.")
            }
            lotesDuplicadosEntreFilas.firstOrNull()?.let {
                add("Le estás asignando el lote '${it.loteNumero}' a '${it.productoActualNombre}', pero ya fue asignado a '${it.productoDuplicadoNombre}'. Bórralo de una de las filas para poder asentar.")
            }

            itemsConDiscordanciaVencimientoLote.firstOrNull()?.let { (fila, loteExistente) ->
                add("El lote '${fila.loteNumero}' de '${fila.productoNombre}' ya existe con vencimiento ${loteExistente.vencimiento}. Ajusta la fecha a la del lote registrado.")
            }

            if (condicionPago == "Crédito") {
                if (faltaPlazoCredito) add("Elige el plazo de crédito (días o fecha de vencimiento)")
            } else if (!esSinPapel) {
                // Contado con papel: solo ahí existe reparto de pago (S/C va a 0 y sin editor).
                if (montoPagoContadoSugerido > 0.0) {
                    if (editorPagos.filas.isEmpty()) {
                        add("Selecciona el método con el que se pagó al contado")
                    } else if (!editorPagos.cuadra) {
                        add("La distribución del pago no cuadra: reparte el monto entre los métodos")
                    } else {
                        val dif = editorPagos.sumaPorciones - montoPagoContadoSugerido
                        val concepto = if (pagosPendientesMercaderia && !pagoFacturaCompleta) {
                            "lo que corresponde pagar hoy"
                        } else {
                            "el total a pagar"
                        }
                        if (dif > 0.01) {
                            add(
                                "El pago por métodos excede $concepto por " + String.format(
                                    Locale.US,
                                    "%.2f",
                                    dif
                                )
                            )
                        } else if (dif < -0.01) {
                            add(
                                "El pago por métodos aún no cubre $concepto: falta " + String.format(
                                    Locale.US,
                                    "%.2f",
                                    -dif
                                )
                            )
                        }
                    }
                }
            }
        }

    val faltaPlazoCredito: Boolean
        get() = condicionPago == "Crédito" &&
                (diasCredito ?: 0) <= 0 &&
                fechaVencimientoExistente.isNullOrBlank() &&
                fechaVencimientoPagoManual.isNullOrBlank()

    fun fechaPagoCredito(): String? =
        if (condicionPago == "Crédito") fechaVencimientoPagoVisible else null

    /** Construye la lista final para asentar. Retorna null si alguna regla falla. */
    fun construirItemsAAsentar(): List<ItemRecepcionEntrega>? {
        if (esFacturaDuplicada) {
            setError("La factura '$numeroFactura' ya existe para este proveedor. No se puede duplicar comprobantes.")
            return null
        }
        if (fechaEmisionInvalida) {
            setError("La fecha de emisión del comprobante debe ser válida (dd/mm/aaaa) y no posterior a hoy.")
            return null
        }
        conflictosLoteConOtroProducto.firstOrNull()?.let {
            setError("Lote existente N° ${it.loteNumero} pertenece al producto '${it.productoDuplicadoNombre}'. Corrige el lote de '${it.productoActualNombre}'.")
            return null
        }
        lotesDuplicadosEntreFilas.firstOrNull()?.let {
            setError("Le estás asignando el lote '${it.loteNumero}' a '${it.productoActualNombre}', pero ya fue asignado a '${it.productoDuplicadoNombre}'. Bórralo de una de las filas o ingresa un lote diferente.")
            return null
        }

        itemsConDiscordanciaVencimientoLote.firstOrNull()?.let { (fila, loteExistente) ->
            setError("El lote '${fila.loteNumero}' de '${fila.productoNombre}' ya existe en inventario con vencimiento ${loteExistente.vencimiento}.")
            return null
        }
        val resultado = mutableListOf<ItemRecepcionEntrega>()

        for (fila in items) {
            val cantStr = fila.cantidadRecibir.trim()
            val bonifStr = fila.bonificacionGratis.trim()
            if (cantStr.isNotBlank() && cantStr.replace(',', '.').toDoubleOrNull()?.let { it % 1.0 != 0.0 } == true) {
                setError("La cantidad de '${fila.productoNombre}' debe ser un número entero (no se admiten fracciones: $cantStr).")
                return null
            }
            if (bonifStr.isNotBlank() && bonifStr.replace(',', '.').toDoubleOrNull()?.let { it % 1.0 != 0.0 } == true) {
                setError("El regalo de '${fila.productoNombre}' debe ser un número entero (no se admiten fracciones: $bonifStr).")
                return null
            }
            val cant = fila.cantidadRecibir.toIntOrNull() ?: 0
            val bonif = fila.bonificacionGratis.toIntOrNull() ?: 0
            // A1: un negativo no se traga en silencio.
            if (cant < 0 || bonif < 0) {
                setError("Las cantidades de '${fila.productoNombre}' no pueden ser negativas. Corrige CANT o REG.")
                return null
            }
            val tot = cant + bonif
            if (tot <= 0) continue
            // Línea ya surtida: solo puede entrar REGALO. Si ponen CANT se explica y se frena.
            // El regalo en línea completa SÍ entra al estante (el proveedor puede completar
            // con regalo); no cierra el saldo, pero no se pierde en silencio.
            if (fila.cantidadPendiente <= 0 && !fila.esAdicional) {
                if (cant > 0) {
                    setError("'${fila.productoNombre}' ya está completo. Lo que llegue de más va solo en REG.")
                    return null
                }
            }

            if (fila.loteNumero.trim().isBlank()) {
                setError("Ingresa el lote físico para '${fila.productoNombre}'.")
                return null
            }
            val vto = FechaVencimientoHelper.normalizar(fila.vencimiento.trim())
                ?: fila.vencimiento.trim()
            val diasVto = if (vto.isBlank()) null else FechaVencimientoHelper.diasHastaVencer(vto)
            if (diasVto == null) {
                setError("La fecha de vencimiento para '${fila.productoNombre}' no es válida.")
                return null
            }
            if (diasVto <= 0) {
                setError("La fecha de vencimiento '${fila.vencimiento}' de '${fila.productoNombre}' ya está vencida.")
                return null
            }
            val costUn = fila.costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0
            if (cant > 0 && costUn <= 0.0) {
                setError("Digita el costo unitario real de '${fila.productoNombre}'. Mercadería sin costo no se puede asentar.")
                return null
            }
            // Unidad física del estante (la de la presentación MAYOR = factorContenido).
            // La venta descuenta con stockFisicoParaVender (DIVIDE). Aquí se invierte:
            // lo que entra al lote son unidades FÍSICAS, jamás contenido × factor.
            val factorInventario = fila.factorContenido
            val unidadesFisicas = UnidadVentaHelper.unidadesFisicasParaEstante(
                cantidad = tot.toDouble(),
                contenidoPresentacion = fila.contenidoPresentacion,
                factorContenidoInventario = factorInventario
            )
            // Unidades físicas del estante, incluida la fracción: 2 blísters de
            // una caja ×100 = 0.2 cajas. Redondear a entero perdía la mercadería
            // y dejaba la orden recibida sin stock (R3/R25).
            val cantEstante = unidadesFisicas.coerceAtLeast(0.0)
            // Costo por unidad física del lote, diluido con el regalo (si lo hay).
            val costoUnitarioEstante = if (cantEstante > 0) (cant * costUn) / cantEstante else costUn
            val costoTotalReal = cant * costUn

            // El contenido de TODAS las presentaciones viaja con la recepción y
            // se congela en la línea de factura. Así una nota posterior puede
            // ofrecer "Caja / Blíster / Tableta" sin depender de cómo esté hoy
            // el producto ni de una lista fija de unidades (R13, R25).
            val unidadContenido = fila.unidadBaseNombre.ifBlank { fila.presentacionRecibida }
            val contenidoPresentaciones = fila.presentacionesProducto
                .filter { it.cantidad > 0.0 }
                .mapNotNull { pres ->
                    val nombre = com.app.administradorfarmadon.compras.logica
                        .CalculoFinancieroFactura.nombrePresentacionVisible(
                            pres.empaque.ifBlank { pres.nombre }
                        )
                    if (nombre.isBlank()) return@mapNotNull null
                    val contenido = com.app.administradorfarmadon.inventario.compartido.logica
                        .PerfilUnidades.normalizarA(
                            pres.cantidad.toDouble(),
                            pres.unidadMedida,
                            unidadContenido
                        )
                    if (contenido <= 0.0) null else nombre to contenido
                }
                .toMap()

            resultado.add(
                ItemRecepcionEntrega(
                    productoId = fila.productoId,
                    productoNombre = fila.productoNombre,
                    presentacion = fila.presentacionRecibida,
                    presentacionId = fila.presentacionIdRecibida,
                    presentacionPedida = fila.presentacion,
                    factorPedido = fila.contenidoPedido,
                    presentacionCambiada = fila.presentacionCambiada,
                    cantidadPedidoEquivalente = fila.cantidadPedidoEquivalente,
                    loteNumero = fila.loteNumero.trim().uppercase(),
                    vencimiento = vto,
                    codigoBarras = fila.codigoBarrasAsignado,
                    cantidadComprada = cant,
                    bonificacionGratis = bonif,
                    cantidadTotal = cantEstante,
                    costoUnitarioReal = costoUnitarioEstante,
                    costoTotalReal = costoTotalReal,
                    esAdicional = fila.esAdicional,
                    factorContenido = fila.contenidoPresentacion,
                    unidadContenido = unidadContenido,
                    contenidoPresentaciones = contenidoPresentaciones
                )
            )
        }
        if (resultado.isEmpty()) {
            setError("Debes ingresar al menos 1 producto con cantidad mayor a cero.")
            return null
        }
        // El regalo acompaña una compra YA recibida. Si el pedido no ha recibido nada,
        // un ingreso solo de REG no se permite.
        if (resultado.all { it.cantidadComprada == 0 } && items.none { it.cantidadPrevia > 0 }) {
            setError("Los regalos acompañan una compra: incluye al menos una unidad comprada.")
            return null
        }
        return resultado.toList()
    }

    /** Lote utilizado previamente para este mismo producto en entregas anteriores de esta orden. */
    data class LotePrevioRecepcion(
        val loteNumero: String,
        val vencimiento: String,
        val cantidadPrevia: Int
    )

    /** Fila editable de un producto en la tabla de recepción. */
    class ItemEdicionFila(
        val productoId: String,
        val productoNombre: String,
        val presentacion: String,
        cantidadPedida: Int,
        cantidadPrevia: Int,
        cantidadPendiente: Int,
        precioCompraInicial: Double,
        val presentacionId: String = "",
        val esAdicional: Boolean = false,
        val unidadBaseNombre: String = "",
        val codigo: String = "",
        val codigoBarras: String = "",
        val presentacionesProducto: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto> = emptyList(),
        /** Costo real recordado de la última factura o entrega previa; null = presentación sin historial. */
        val costoInicial: Double? = null,
        /** Fecha legible o referencia de ese último costo real, para mostrarla como guía. */
        val costoRecordadoFecha: String = "",
        /** Contenido de la presentación PEDIDA, congelado al abrir la recepción. */
        val contenidoPedidoInicial: Double = 0.0,
        /** Contenido declarado del producto maestro (p. ej. "750", "100"). */
        val contenidoProducto: String = "",
        /** Lotes ya recibidos para este producto en entregas anteriores de esta orden, del más reciente al más antiguo. */
        val lotesPreviosOrden: List<LotePrevioRecepcion> = emptyList(),
        /**
         * Cantidad con la que nace el contador: lo que falta llegar de lo pedido.
         * Ahorra sumar a mano lo que ya se pidió (R33); la persona solo corrige
         * si llegó distinto. El regalo nunca entra aquí: va en [bonificacionGratis].
         */
        val cantidadPrecargada: String = ""
    ) {
        /**
         * Determina si esta fila coincide con una búsqueda por texto o código de barras.
         */
        fun coincideConBusqueda(termino: String): Boolean {
            val q = termino.trim().lowercase()
            if (q.isBlank()) return true
            return productoNombre.lowercase().contains(q) ||
                productoId.lowercase() == q ||
                (codigo.isNotBlank() && codigo.lowercase().contains(q)) ||
                (codigoBarras.isNotBlank() && codigoBarras.lowercase().contains(q)) ||
                (loteNumero.isNotBlank() && loteNumero.lowercase().contains(q))
        }

        /**
         * Verifica si coincide de forma exacta con un código escaneado con pistola (EAN, GTIN o ID).
         */
        fun esCoincidenciaExactaCodigo(termino: String): Boolean {
            val q = termino.trim()
            if (q.isBlank()) return false
            return productoId.equals(q, ignoreCase = true) ||
                (codigo.isNotBlank() && codigo.equals(q, ignoreCase = true)) ||
                (codigoBarras.isNotBlank() && codigoBarras.equals(q, ignoreCase = true))
        }

        /** Datos vivos de la ORDEN: otro usuario puede actualizarlos mientras la recepción está abierta. */
        var cantidadPedida by mutableStateOf(cantidadPedida)
        var cantidadPrevia by mutableStateOf(cantidadPrevia)
        var cantidadPendiente by mutableStateOf(cantidadPendiente)
        var precioCompraInicial by mutableStateOf(precioCompraInicial)
        /** Datos digitados por la persona: jamás se sobrescriben al fusionar una orden actualizada. */
        var cantidadRecibir by mutableStateOf(cantidadPrecargada)
        var loteNumero by mutableStateOf("")
        var vencimiento by mutableStateOf("")
        /**
         * Código de barras capturado con la pistola y amarrado a ESTE ítem y a su lote.
         * Se escribe solo por [RecepcionMercaderiaEstado.asignarCodigoBarras]; ningún
         * otro ítem lo comparte.
         */
        var codigoBarrasAsignado by mutableStateOf("")
        /**
         * El costo real de la FACTURA del proveedor se escribe aquí.
         *
         * Si esta presentación ya se compró antes con este proveedor, se
         * precarga el ÚLTIMO COSTO REAL (no una deducción). Si es la primera
         * vez, queda vacío y el estimado solo aparece como referencia.
         */
        var costoUnitario by mutableStateOf(
            if (costoInicial != null && costoInicial > 0.0) {
                String.format(Locale.US, "%.2f", costoInicial)
            } else ""
        )
        var bonificacionGratis by mutableStateOf("")
        var faltanteDescartado by mutableStateOf(false)

        /** Empaque que el proveedor trajo realmente; puede diferir del pedido. */
        var presentacionRecibida by mutableStateOf(presentacion)
        var presentacionIdRecibida by mutableStateOf(presentacionId)
        /** Fecha del costo real de la presentación recibida (puede cambiar al cambiar empaque). */
        var fechaCostoRecordada by mutableStateOf(costoRecordadoFecha)

        /** Referencia del pedido para comparar contra la factura; nunca es el valor guardado. */
        val costoReferenciaPlaceholder: String
            get() = if (costoUnitario.isBlank() && precioCompraInicial > 0.0) {
                "≈ " + String.format(Locale.US, "%.2f", precioCompraInicial)
            } else ""

        /**
         * true solo cuando la PERSONA escribió el costo. Un costo precargado
         * desde la última factura no cuenta como "dato sin guardar" ni como
         * edición: es la referencia real que el sistema ya conocía.
         */
        var costoModificado by mutableStateOf(false)

        /**
         * Unidad física del ESTANTE = la presentación de mayor contenido (la del lote).
         * Es el mismo factor que usa la venta para descontar (stockFisicoParaVender),
         * expresado en la MISMA unidad del producto: así una caja de 500 mg entra
         * como UNA caja al estante y no como media.
         */
        val factorContenido: Double =
            UnidadVentaHelper.factorContenido(
                contenidoProducto.ifBlank { presentacionRecibida },
                presentacionesProducto,
                unidadBaseNombre
            )

        /**
         * Contenido de una presentación, en la unidad base del producto.
         * Se busca por id, luego por nombre/empaque. Si no existe, solo se usa
         * el factor mayor cuando la presentación es el empaque base; para una
         * sub-presentación desconocida se devuelve 1.0 (no se inventa).
         */
        fun empaqueVisible(pres: com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto): String =
            com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                .nombrePresentacionVisible(pres.empaque.ifBlank { pres.nombre })

        fun contenidoDe(nombre: String, id: String): Double {
            val nombreVisibleBuscado = com.app.administradorfarmadon.compras.logica
                .CalculoFinancieroFactura.nombrePresentacionVisible(nombre)
            val exacta = presentacionesProducto.firstOrNull {
                id.isNotBlank() && it.presentacionId.isNotBlank() && it.presentacionId == id
            } ?: presentacionesProducto.firstOrNull {
                it.nombre.trim().equals(nombre.trim(), ignoreCase = true) ||
                    empaqueVisible(it).equals(nombreVisibleBuscado, ignoreCase = true)
            }
            val mayor = presentacionesProducto.maxByOrNull { it.cantidad }
            val esBase = mayor == null ||
                presentacionesProducto.size == 1 ||
                empaqueVisible(mayor).equals(nombreVisibleBuscado, ignoreCase = true)
            return exacta
                ?.let { pres ->
                    com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
                        .normalizarA(pres.cantidad.toDouble(), pres.unidadMedida, unidadBaseNombre)
                }
                ?.takeIf { it > 0 }
                ?: factorContenido.takeIf { esBase }
                ?: 1.0
        }

        /** Contenido de la presentación PEDIDA (no cambia si el proveedor trae otra). */
        val contenidoPedido: Double =
            contenidoPedidoInicial.takeIf { it > 0.0 } ?: contenidoDe(presentacion, presentacionId)

        /** Contenido de la presentación RECIBIDA; se recalcula al cambiar de empaque. */
        val contenidoPresentacion: Double
            get() = contenidoDe(presentacionRecibida, presentacionIdRecibida)

        /** true cuando el proveedor trajo una presentación distinta a la pedida. */
        val presentacionCambiada: Boolean
            get() = !presentacionRecibida.trim().equals(presentacion.trim(), ignoreCase = true) ||
                (presentacionIdRecibida.isNotBlank() && presentacionId.isNotBlank() &&
                    presentacionIdRecibida != presentacionId)

        /**
         * Unidades de la presentación PEDIDA que cubre lo recibido.
         *
         * Si llega un empaque más concentrado (caja por blísters), el pedido
         * queda cubierto y se acepta lo que trajo el proveedor. Si llega uno
         * menos concentrado (blísters por caja), solo se abona la fracción
         * completa y el pedido sigue pendiente de lo que falta.
         */
        val cantidadPedidoEquivalente: Int
            get() {
                val cant = cantidadRecibir.toIntOrNull() ?: 0
                if (cant <= 0) return 0
                if (!presentacionCambiada) return cant
                val pedido = contenidoPedido
                val recibido = contenidoPresentacion
                if (pedido <= 0.0 || recibido <= 0.0) return 0
                return if (recibido + 0.0001 >= pedido) {
                    cantidadPendiente
                } else {
                    kotlin.math.floor(cant * recibido / pedido).toInt().coerceAtLeast(0)
                }
            }

        val esCompleta: Boolean get() = cantidadPendiente <= 0 && !esAdicional
        val tieneFaltante: Boolean get() = cantidadPendiente > 0 && !esAdicional
        val esSobrante: Boolean
            get() = !presentacionCambiada &&
                (cantidadPrevia + (cantidadRecibir.toIntOrNull() ?: 0)) > cantidadPedida &&
                !esAdicional
        val totalHoy: Int
            get() = (cantidadRecibir.toIntOrNull() ?: 0) + (bonificacionGratis.toIntOrNull() ?: 0)

        /** Hay unidades por ingresar hoy y todavía no se escribió el lote físico. */
        val leFaltaLote: Boolean
            get() = totalHoy > 0 && loteNumero.trim().isBlank()

        /** Hay unidades por ingresar hoy y el vencimiento está vacío, vencido o mal escrito. */
        val leFaltaVencimiento: Boolean
            get() = totalHoy > 0 && !esVencimientoValido(vencimiento)

        /** Hay unidades compradas por ingresar hoy y el costo unitario quedó en cero. */
        val leFaltaCosto: Boolean
            get() = (cantidadRecibir.toIntOrNull() ?: 0) > 0 &&
                (costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0) <= 0.0

        /**
         * El proveedor trajo una presentación distinta a la pedida.
         *
         * La cantidad y el costo se reinician a propósito: no se puede arrastrar
         * "2 blísters" como "2 cajas". El costo de la nueva presentación se
         * precarga solo si hay un costo REAL recordado; si es la primera vez,
         * queda vacío para que la persona escriba el de la factura.
         */
        fun cambiarPresentacionRecibida(
            nueva: com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto,
            producto: PharmProduct,
            proveedorPreferido: String = ""
        ) {
            if (nueva.presentacionId.isNotBlank() && nueva.presentacionId == presentacionIdRecibida) return
            presentacionRecibida = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
                .nombrePresentacionVisible(nueva.empaque.ifBlank { nueva.nombre })
            presentacionIdRecibida = nueva.presentacionId
            cantidadRecibir = ""
            bonificacionGratis = ""
            costoModificado = false
            faltanteDescartado = false
            val recordado = PresentacionCompraHelper.costoRecordado(
                producto = producto,
                presentacionId = nueva.presentacionId,
                presentacionNombre = nueva.nombre,
                proveedorPreferido = proveedorPreferido
            )
            precioCompraInicial = recordado?.costo
                ?: PresentacionCompraHelper.costoUnitario(producto, nueva.presentacionId, nueva.nombre)
            costoUnitario = if (recordado != null && recordado.costo > 0.0) {
                String.format(Locale.US, "%.2f", recordado.costo)
            } else ""
            fechaCostoRecordada = recordado?.fechaLegible.orEmpty()
        }

        /** Vuelve a la presentación pedida y limpia la cantidad/costo del cambio. */
        fun volverPresentacionPedida(
            producto: PharmProduct,
            proveedorPreferido: String = ""
        ) {
            presentacionRecibida = presentacion
            presentacionIdRecibida = presentacionId
            cantidadRecibir = ""
            bonificacionGratis = ""
            costoModificado = false
            faltanteDescartado = false
            val recordado = PresentacionCompraHelper.costoRecordado(
                producto = producto,
                presentacionId = presentacionId,
                presentacionNombre = presentacion,
                proveedorPreferido = proveedorPreferido
            )
            precioCompraInicial = recordado?.costo
                ?: PresentacionCompraHelper.costoUnitario(producto, presentacionId, presentacion)
            costoUnitario = if (recordado != null && recordado.costo > 0.0) {
                String.format(Locale.US, "%.2f", recordado.costo)
            } else ""
            fechaCostoRecordada = recordado?.fechaLegible.orEmpty()
        }

        // Inteligencia de lote contra inventario
        fun coincidenciasLote(indice: Map<String, List<LoteExistenteVista>>): List<LoteExistenteVista> {
            val key = loteNumero.trim().uppercase()
            return if (key.isBlank()) emptyList() else indice[key].orEmpty()
        }

        // Conflicto: lote pertenece a OTRO producto en inventario
        fun conflictoConOtroProducto(indice: Map<String, List<LoteExistenteVista>>): LoteExistenteVista? {
            val key = loteNumero.trim().uppercase()
            if (key.isBlank()) return null
            return indice[key]?.firstOrNull { it.productoId != productoId }
        }

        // Lote existente de este mismo producto (re-ingreso válido)
        fun loteExistenteMismoProducto(indice: Map<String, List<LoteExistenteVista>>): LoteExistenteVista? {
            val key = loteNumero.trim().uppercase()
            if (key.isBlank()) return null
            return indice[key]?.firstOrNull { it.productoId == productoId }
        }
    }
}

/**
 * Valida el vencimiento con la misma vara que usa la recepción: debe normalizarse
 * a mes/año y quedar en una fecha futura. Regla única para las filas y los avisos.
 */
private fun esVencimientoValido(valor: String): Boolean {
    val vto = FechaVencimientoHelper.normalizar(valor.trim()) ?: valor.trim()
    if (vto.isBlank()) return false
    val dias = FechaVencimientoHelper.diasHastaVencer(vto) ?: return false
    return dias > 0
}

/**
 * Representa un conflicto o duplicación de lote detectado en tiempo real (R1, R3, R18).
 */
data class ConflictoLote(
    val loteNumero: String,
    val productoActualNombre: String,
    val productoDuplicadoNombre: String,
    val esDeInventario: Boolean, // true = ya existe en inventario para otro producto, false = duplicado entre filas
    val vencimientoExistente: String = "",
    val stockExistente: Double = 0.0
) {
    val mensaje: String
        get() = if (esDeInventario) {
            "El lote '$loteNumero' ingresado en '$productoActualNombre' ya existe en inventario y pertenece a '$productoDuplicadoNombre'${if (vencimientoExistente.isNotBlank()) " (vence $vencimientoExistente)" else ""}."
        } else {
            "Le estás asignando el lote '$loteNumero' a '$productoActualNombre', pero ya fue asignado a '$productoDuplicadoNombre'. Bórralo de una de las filas para poder asentar."
        }
}


