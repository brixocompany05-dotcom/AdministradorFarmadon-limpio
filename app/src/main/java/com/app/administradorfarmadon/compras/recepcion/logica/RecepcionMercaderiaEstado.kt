package com.app.administradorfarmadon.compras.recepcion.logica

import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.LoteExistenteVista
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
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
    val indiceLotes: Map<String, List<LoteExistenteVista>> = emptyMap(),
    private val facturaExistente: FacturaCompra? = null,
    saldoAFavorDisponible: Double = 0.0,
    metodosPagoConfigurados: List<InstanciaPago> = emptyList(),
    val facturasExistentes: List<FacturaCompra> = emptyList(),
    catalogoProductos: List<PharmProduct> = emptyList()
) {
    val saldoAFavorDisponible: Double = saldoAFavorDisponible.coerceAtLeast(0.0)
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    companion object {
        /** S/C (con o sin sufijo) significa "llegó sin papel", jamás un comprobante. */
        fun esSinComprobante(numero: String): Boolean {
            val n = numero.trim().uppercase()
            return n == "S/C" || n.startsWith("S/C")
        }
    }

    private val ultimaRecepcionConFactura = pedido.recepciones.asReversed()
        // S/C NO es papel: una entrega sin comprobante no encadena ni bloquea la siguiente.
        // Así la factura que llega después se escribe libre en la próxima recepción.
        .firstOrNull { it.numeroFactura.isNotBlank() && !esSinComprobante(it.numeroFactura) }
    private val fechaVencimientoExistente =
        facturaExistente?.fechaVencimientoPago?.takeIf { it.isNotBlank() }
            ?: ultimaRecepcionConFactura?.fechaVencimientoPago?.takeIf { it.isNotBlank() }

    val facturaContinua: Boolean get() = facturaExistente != null || ultimaRecepcionConFactura != null

    /** Total del papel que continúa (fijo, jamás se reescribe ni se duplica). */
    val montoPapelFijo: Double?
        get() =
            facturaExistente?.montoTotal?.takeIf { it > 0 }
                ?: ultimaRecepcionConFactura?.montoFactura?.takeIf { it > 0 }
    val fechaVencimientoPagoVisible: String?
        get() = fechaVencimientoPagoManual ?: fechaVencimientoExistente

    val facturaDuplicadaDeOtroPedido: FacturaCompra?
        get() {
            val num = numeroFactura.trim().uppercase()
            if (num.isBlank() || num == "S/C" || num.startsWith("S/C")) return null
            if (facturaExistente != null && facturaExistente.numeroFactura.trim()
                    .equals(num, ignoreCase = true)
            ) {
                return null
            }
            val provId = pedido.proveedorId.trim()
            val provNombre = pedido.proveedorNombre.trim().uppercase()

            return facturasExistentes.firstOrNull { fac ->
                val facNum = fac.numeroFactura.trim().uppercase()
                val matchNum = facNum == num ||
                        facNum.replace("/", "-").replace(" ", "_") == num.replace("/", "-")
                    .replace(" ", "_")
                if (!matchNum) return@firstOrNull false

                val provCoincide = (provId.isNotBlank() && fac.proveedorId.trim() == provId) ||
                        (fac.proveedorNombre.trim().uppercase() == provNombre)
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

    var condicionPago by mutableStateOf(
        facturaExistente?.condicionPago ?: ultimaRecepcionConFactura?.condicionPago ?: "Contado"
    )
        private set
    var diasCredito by mutableStateOf<Int?>(null)
        private set

    // El total manual nace vacío: si la factura continúa, el papel ya tiene su total fijo
    // y pre-llenarlo envenenaría el acta con el monto viejo aunque las filas de hoy sumen
    // otro. Sin pre-llenado, el total de esta entrega nace de sus propias filas.
    var montoFacturaManual by mutableStateOf("")
        private set
    var montoPagadoManual by mutableStateOf("0.00")
        private set
    var usarSaldoAFavor by mutableStateOf(false)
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
            val itemsConDatos = items.any { fila ->
                fila.esAdicional ||
                fila.cantidadRecibir.isNotBlank() ||
                fila.loteNumero.isNotBlank() ||
                fila.vencimiento.isNotBlank() ||
                fila.bonificacionGratis.isNotBlank() ||
                fila.costoModificado
            }
            return numModificado || emisionModificada || totalManualDigitado || pagosDigitados ||
                condicionPagoModificada || saldoAFavorDigitado || fechaVencimientoDigitada || itemsConDatos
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
        it.id to it.presentaciones.map { p ->
            com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                nombre = p.nombre,
                cantidad = p.unidades,
                unidadMedida = p.nombre
            )
        }
    }

    val items = mutableStateListOf<ItemEdicionFila>().apply {
        addAll(pedido.items.map { item ->
            ItemEdicionFila(
                productoId = item.productoId,
                productoNombre = item.productoNombre,
                presentacion = item.presentacion,
                cantidadPedida = item.cantidad,
                cantidadPrevia = item.cantidadRecibida,
                saldoPendiente = item.saldoPendiente,
                precioCompraInicial = item.precioCompra,
                presentacionesProducto = indicePresentaciones[item.productoId].orEmpty()
            )
        })
    }

    fun agregarProductoAdicional(prod: PharmProduct) {
        if (items.any { it.productoId == prod.id }) return
        items.add(
            ItemEdicionFila(
                productoId = prod.id,
                productoNombre = prod.name,
                presentacion = prod.empaque.ifBlank { "Und" },
                cantidadPedida = 0,
                cantidadPrevia = 0,
                saldoPendiente = 0,
                precioCompraInicial = prod.purchasePrice,
                esAdicional = true,
                unidadBaseNombre = prod.contentUnit,
                presentacionesProducto = indicePresentaciones[prod.id].orEmpty()
            )
        )
    }

    fun removerProductoAdicional(productoId: String) {
        items.removeAll { it.productoId == productoId && it.esAdicional }
    }

    // Al abrir con pago al contado, el monto a pagar se auto-completa (total menos
    // saldo a favor): el usuario no escribe de más ni de menos por descuido.
    init {
        if (condicionPago == "Contado") sincronizarPagoContado()
    }

    fun onFacturaChanged(valor: String) {
        numeroFactura = valor.uppercase()
        if (esSinComprobanteActual) {
            // S/C no lleva pago: el contado se fuerza a 0 al entrar (los lotes no se tocan).
            montoPagadoManual = "0.00"
        } else if (condicionPago == "Contado") {
            sincronizarPagoContado()
        }
        errorGeneral = null
    }

    fun onCondicionPagoChanged(condicion: String) {
        condicionPago = condicion
        if (condicion == "Contado") {
            sincronizarPagoContado()
        } else if (condicion == "Crédito") {
            montoPagadoManual = "0.00"
            editorPagos.limpiar()
            fechaVencimientoPagoManual = null
            diasCredito = null
        }
        errorGeneral = null
    }

    fun onDiasCreditoChanged(dias: Int) {
        diasCredito = dias
        fechaVencimientoPagoManual = null
    }

    fun onFechaVencimientoPagoManualChanged(fecha: String) {
        fechaVencimientoPagoManual = fecha
        diasCredito = null
        errorGeneral = null
    }

    fun onMontoFacturaChanged(valor: String) {
        montoFacturaManual = valor
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    fun onMontoPagadoChanged(valor: String) {
        montoPagadoManual = valor
        editorPagos.actualizarMontoMaximo(valor.replace(',', '.').toDoubleOrNull() ?: 0.0)
        errorGeneral = null
    }

    fun onUsarSaldoAFavorChanged(usar: Boolean) {
        usarSaldoAFavor = usar
        if (condicionPago == "Contado") sincronizarPagoContado()
        errorGeneral = null
    }

    fun onErrorMostrado() {
        errorGeneral = null
    }

    fun setError(msg: String) {
        errorGeneral = msg
    }

    /** Al contado se paga todo al recibir: el monto se auto-completa (total menos saldo a favor). */
    fun sincronizarPagoContado() {
        if (condicionPago != "Contado") return
        if (esSinComprobanteActual) {
            // S/C no lleva pago: jamás auto-rellena dinero sin papel.
            montoPagadoManual = "0.00"
            return
        }
        val auto = liquidacionSaldoAFavor.netoAPagar
        if (auto >= 0.0) {
            montoPagadoManual = String.format(Locale.US, "%.2f", auto)
            editorPagos.actualizarMontoMaximo(auto)
        }
    }

    // ── CÁLCULOS EN VIVO ──
    val unidadesCompradas: Int get() = items.sumOf { it.cantidadRecibir.toIntOrNull() ?: 0 }
    val unidadesRegalo: Int get() = items.sumOf { it.bonificacionGratis.toIntOrNull() ?: 0 }
    val unidadesRecibidasAntes: Int get() = items.sumOf { it.cantidadPrevia }
    val unidadesEstaEntrega: Int get() = items.sumOf { it.totalHoy }
    /** C5: lo que cierra el pedido es SOLO lo comprado. El regalo no da por surtida la línea. */
    val unidadesRecibidasDespues: Int
        get() = unidadesRecibidasAntes + items.sumOf { it.cantidadRecibir.toIntOrNull() ?: 0 }
    val unidadesPendientesDespues: Int
        get() = items.sumOf {
            (it.saldoPendiente - (it.cantidadRecibir.toIntOrNull() ?: 0)).coerceAtLeast(0)
        }
    val totalCostoCalculado: Double
        get() = items.sumOf {
            (it.cantidadRecibir.toIntOrNull() ?: 0) * (it.costoUnitario.replace(',', '.')
                .toDoubleOrNull() ?: 0.0)
        }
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
     * C4: diferencia real entre el papel del proveedor y la suma de las filas de esta entrega.
     * 0.0 = cuadra. Solo aplica a papel NUEVO: el papel que continúa ya quedó fijo y las
     * filas de hoy son solo lo que entra, no deben cuadrar contra él.
     */
    val descuadrePapelVsFilas: Double
        get() {
            if (facturaContinua) return 0.0
            if (esSinComprobanteActual) return 0.0
            val papel = montoPapelManual ?: return 0.0
            return papel - totalCostoCalculado
        }

    val hayDescuadrePapel: Boolean
        get() = kotlin.math.abs(descuadrePapelVsFilas) > 0.01

    /** Texto humano del descuadre, con la cifra real. Vacío si cuadra. */
    fun textoDescuadrePapel(simboloMoneda: String): String {
        if (!hayDescuadrePapel) return ""
        val dif = kotlin.math.abs(descuadrePapelVsFilas)
        val monto = String.format(Locale.US, "%.2f", montoPapelManual ?: 0.0)
        val filas = String.format(Locale.US, "%.2f", totalCostoCalculado)
        val delta = String.format(Locale.US, "%.2f", dif)
        return if (descuadrePapelVsFilas > 0) {
            "El papel del proveedor dice $simboloMoneda $monto y las filas suman $simboloMoneda $filas. Sobran $simboloMoneda $delta en el papel."
        } else {
            "Las filas suman $simboloMoneda $filas y el papel del proveedor dice $simboloMoneda $monto. Faltan $simboloMoneda $delta en el papel."
        }
    }

    /**
     * C4: constancia real en el acta. Si la persona confirmó un descuadre, queda escrito
     * con las cifras exactas para que mañana se pueda auditar sin adivinar.
     */
    fun notasActaDescuadre(simboloMoneda: String): String {
        if (!hayDescuadrePapel) return ""
        return textoDescuadrePapel(simboloMoneda) + " El usuario confirmó el descuadre al asentar."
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
    val montoPagadoAntes: Double
        get() = facturaExistente?.totalAbonadoReal
            ?: pedido.recepciones.filter {
                it.numeroFactura.trim().equals(numeroFactura.trim(), ignoreCase = true)
            }.sumOf { it.montoPagado }
    val saldoFacturaAntesDePago: Double
        get() = ((facturaExistente?.montoTotal ?: 0.0) - (facturaExistente?.totalAbonadoReal
            ?: 0.0)).coerceAtLeast(0.0)

    /** Deuda viva de ESTA factura antes de pagar hoy: factura nueva = total; factura continuada = saldo pendiente. */
    val deudaVivaAntesDePago: Double
        get() = if (facturaExistente != null) saldoFacturaAntesDePago else totalFacturaFinal
    val esContado: Boolean
        get() = condicionPago == "Contado"

    /** ¿El número actual es "sin comprobante"? (S/C nunca es papel formal). */
    val esSinComprobanteActual: Boolean
        get() = esSinComprobante(numeroFactura)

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

    val hayFaltantes: Boolean get() = items.any { it.tieneFaltante }
    val algoPorRecibir: Boolean get() = items.any { it.totalHoy > 0 }
    val productosConSobrante: Int get() = items.count { it.esSobrante }
    val itemsConSobrante: List<String>
        get() = items
            .filter { !it.esAdicional && (it.cantidadRecibir.toIntOrNull() ?: 0) > it.saldoPendiente }
            .map { it.productoNombre }
    val lotesRepetidosNuevos: List<String>
        get() = items.mapNotNull {
            it.loteNumero.trim().uppercase()
                .takeIf { s -> s.isNotBlank() && !indiceLotes.containsKey(s) }
        }
            .groupingBy { it }.eachCount().filterValues { it > 1 }.keys.toList()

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
        get() = items.filter { it.totalHoy > 0 && it.loteNumero.trim().isBlank() }
            .map { it.productoNombre }

    val itemsVtoInvalido: List<String>
        get() = items.filter { fila ->
            if (fila.totalHoy <= 0) return@filter false
            val vto = FechaVencimientoHelper.normalizar(fila.vencimiento.trim())
                ?: fila.vencimiento.trim()
            val diasVto = if (vto.isBlank()) null else FechaVencimientoHelper.diasHastaVencer(vto)
            diasVto == null || diasVto <= 0
        }.map { it.productoNombre }

    val itemsSinCosto: List<String>
        get() = items.filter { fila ->
            val cant = fila.cantidadRecibir.toIntOrNull() ?: 0
            val costUn = fila.costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0
            cant > 0 && costUn <= 0.0
        }.map { it.productoNombre }

    /** Pago declarado vs detalle por método: deben ser EL MISMO número (tolerancia 1 céntimo). */
    val descuadreDetallePago: Boolean
        get() = condicionPago == "Contado" && liquidacionSaldoAFavor.netoAPagar > 0.0 &&
                editorPagos.filas.isNotEmpty() &&
                kotlin.math.abs(editorPagos.sumaPorciones - liquidacionSaldoAFavor.netoAPagar) > 0.01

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
            if (numeroFactura.isBlank()) return false
            if (esFacturaDuplicada) return false
            if (esSinComprobanteActual && hayDineroS_C) return false
            if (totalFacturaFinal <= 0.0) return false
            if (fechaEmisionInvalida) return false
            if (itemsConSobrante.isNotEmpty()) return false
            if (itemsSinLote.isNotEmpty()) return false
            if (itemsVtoInvalido.isNotEmpty()) return false
            if (itemsSinCosto.isNotEmpty()) return false
            if (lotesRepetidosNuevos.isNotEmpty()) return false

            if (condicionPago == "Crédito") {
                return !faltaPlazoCredito
            }

            // Contado sin papel (S/C): el pago va forzado a 0 — ya no hay reparto que exigir
            // (el caso S/C con dinero quedó bloqueado arriba con su mensaje).
            if (esSinComprobanteActual) return true

            // Contado:
            if (liquidacionSaldoAFavor.netoAPagar > 0.0) {
                if (editorPagos.filas.isEmpty()) return false
                if (!editorPagos.cuadra) return false
                val suma = editorPagos.sumaPorciones
                if (kotlin.math.abs(suma - liquidacionSaldoAFavor.netoAPagar) > 0.01) return false
            }
            return true
        }

    val razonesBloqueo: List<String>
        get() = buildList {
            if (!algoPorRecibir) add("Escribe las unidades que están llegando hoy")
            if (soloRegalosSinCompra) add("Incluye al menos una unidad comprada (los regalos acompañan una compra)")
            if (numeroFactura.isBlank()) add("Falta el N° de factura del proveedor")
            if (esSinComprobanteActual && hayDineroS_C) add("S/C no lleva pago: pon número o deja 0")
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

            if (condicionPago == "Crédito") {
                if (faltaPlazoCredito) add("Elige el plazo de crédito (días o fecha de vencimiento)")
            } else if (!esSinComprobanteActual) {
                // Contado con papel: solo ahí existe reparto de pago (S/C va a 0 y sin editor).
                if (liquidacionSaldoAFavor.netoAPagar > 0.0) {
                    if (editorPagos.filas.isEmpty()) {
                        add("Selecciona el método con el que se pagó al contado")
                    } else if (!editorPagos.cuadra) {
                        add("La distribución del pago no cuadra: reparte el monto entre los métodos")
                    } else {
                        val dif = editorPagos.sumaPorciones - liquidacionSaldoAFavor.netoAPagar
                        if (dif > 0.01) {
                            add(
                                "El pago por métodos excede el total a pagar por " + String.format(
                                    Locale.US,
                                    "%.2f",
                                    dif
                                )
                            )
                        } else if (dif < -0.01) {
                            add(
                                "El pago por métodos aún no cubre el total: falta " + String.format(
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

    fun fechaPagoCredito(): String? {
        if (condicionPago != "Crédito") return null
        fechaVencimientoPagoManual?.let { return it }
        fechaVencimientoExistente?.let { return it }
        val plazo = diasCredito ?: return null
        // Hora del servidor: la fecha de vencimiento jamás depende del reloj del celular.
        val cal = Calendar.getInstance().apply {
            timeInMillis = HoraServidor.ahoraMs()
            add(Calendar.DAY_OF_YEAR, plazo)
        }
        return sdf.format(cal.time)
    }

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
        val resultado = mutableListOf<ItemRecepcionEntrega>()
        for (fila in items) {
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
            if (fila.saldoPendiente <= 0 && !fila.esAdicional) {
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
            val cantEstante = kotlin.math.round(unidadesFisicas).toInt().coerceAtLeast(0)
            // Costo por unidad física del lote, diluido con el regalo (si lo hay).
            val costoUnitarioEstante = if (cantEstante > 0) (cant * costUn) / cantEstante else costUn
            val costoTotalReal = cant * costUn

            resultado.add(
                ItemRecepcionEntrega(
                    productoId = fila.productoId,
                    productoNombre = fila.productoNombre,
                    presentacion = fila.presentacion,
                    loteNumero = fila.loteNumero.trim().uppercase(),
                    vencimiento = vto,
                    cantidadComprada = cant,
                    bonificacionGratis = bonif,
                    cantidadTotal = cantEstante,
                    costoUnitarioReal = costoUnitarioEstante,
                    costoTotalReal = costoTotalReal,
                    esAdicional = fila.esAdicional,
                    factorContenido = fila.contenidoPresentacion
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

    /** Fila editable de un producto en la tabla de recepción. */
    class ItemEdicionFila(
        val productoId: String,
        val productoNombre: String,
        val presentacion: String,
        val cantidadPedida: Int,
        val cantidadPrevia: Int,
        val saldoPendiente: Int,
        val precioCompraInicial: Double,
        val esAdicional: Boolean = false,
        val unidadBaseNombre: String = "",
        presentacionesProducto: List<com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto> = emptyList()
    ) {
        var cantidadRecibir by mutableStateOf("")
        var loteNumero by mutableStateOf("")
        var vencimiento by mutableStateOf("")
        var costoUnitario by mutableStateOf(
            if (precioCompraInicial > 0) String.format(
                Locale.US,
                "%.2f",
                precioCompraInicial
            ) else ""
        )
        var bonificacionGratis by mutableStateOf("")

        val costoModificado: Boolean
            get() {
                val costUn = costoUnitario.replace(',', '.').toDoubleOrNull() ?: 0.0
                return (precioCompraInicial > 0.0 && costUn != precioCompraInicial) || (precioCompraInicial == 0.0 && costUn > 0.0)
            }

        /**
         * Unidad física del ESTANTE = la presentación de mayor contenido (la del lote).
         * Es el mismo factor que usa la venta para descontar (stockFisicoParaVender).
         */
        val factorContenido: Double = UnidadVentaHelper.factorContenido(presentacion, presentacionesProducto)

        /**
         * Contenido de ESTA presentación (cápsulas por blíster, por caja…).
         * Solo para el aviso "equivale a N cápsulas". Si la presentación no está
         * en la lista, se asume que es la unidad del lote (factor del inventario).
         */
        val contenidoPresentacion: Double =
            presentacionesProducto
                .firstOrNull { it.nombre.trim().equals(presentacion.trim(), ignoreCase = true) }
                ?.cantidad?.toDouble()
                ?.takeIf { it > 0 }
                ?: factorContenido

        val esCompleta: Boolean get() = saldoPendiente <= 0 && !esAdicional
        val tieneFaltante: Boolean get() = saldoPendiente > 0 && !esAdicional
        val esSobrante: Boolean
            get() = (cantidadPrevia + (cantidadRecibir.toIntOrNull() ?: 0)) > cantidadPedida && !esAdicional
        val totalHoy: Int
            get() = (cantidadRecibir.toIntOrNull() ?: 0) + (bonificacionGratis.toIntOrNull() ?: 0)

        // Inteligencia de lote contra inventario
        fun coincidenciasLote(indice: Map<String, List<LoteExistenteVista>>): List<LoteExistenteVista> {
            val key = loteNumero.trim().uppercase()
            return if (key.isBlank()) emptyList() else indice[key].orEmpty()
        }
    }
}
