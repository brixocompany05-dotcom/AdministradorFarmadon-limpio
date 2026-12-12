package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.CatalogoMotivosNotaCredito
import com.app.administradorfarmadon.compras.logica.montoSugeridoPorSalida
import com.app.administradorfarmadon.compras.logica.numeroNotaYaRegistrada
import com.app.administradorfarmadon.compras.logica.textoDecimalCorto
import com.app.administradorfarmadon.compras.logica.validarMontoNc
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaResumenApple
import java.util.Locale

/**
 * Diálogo modal Apple Pro para registrar Nota de Crédito / Ajuste Fiscal de Factura de Compra (R1, R3, R19, R23, R25, F3).
 *
 * Reglas de negocio gobernadas:
 * 1. Sheet tipo widget (~560dp): resumen en tarjetas, ítem con cápsula de cantidad,
 *    datos de emisión con iconos, total en una sola pieza y pie fijo fuera del scroll (R31).
 * 2. Modo dual: Ajuste General (monto vacío que se escribe a mano o se llena con "Todo") o Asistente por Producto Faltante/Dañado.
 * 3. En modo por producto, descuenta unidades ya ajustadas previamente en [FacturaCompra.ajustesFactura] para no sobre-acreditar.
 * 4. Pasa los datos completos del producto ([ItemFacturaCompra.productoId], [ItemFacturaCompra.productoNombre], [ItemFacturaCompra.loteNumero], cantidad)
 *    al contrato padre canónico de Firebase (SSOT R25).
 * 5. Correlativo inteligente: sugiere el siguiente consecutivo si existen series previas en la farmacia, pero no inventa números ficticios si no hay serie.
 * 6. Selector de motivo fiscal oficial en una sola fila compacta con popover flotante (cero espacio desperdiciado).
 * 7. Previsualización de liquidación tipo recibo Apple con cálculo honesto de saldo a favor generado en el servidor.
 *
 * @param factura Instancia de [FacturaCompra] objeto del ajuste.
 * @param facturasTodas Lista de facturas vigentes para comprobación de duplicados y series.
 * @param procesando Indicador de transacción en curso.
 * @param estadoFactura Estado del comprobante.
 * @param autorizadoPlata Booleano que indica si el rol posee permiso financiero.
 * @param errorNotaCredito Mensaje de error desacoplado del flujo de ajuste (R19).
 * @param simboloMoneda Símbolo monetario canónico provisto por UDF (Freno F3).
 * @param onDismiss Callback de cierre o cancelación.
 * @param onConfirmarNota Callback con número de documento, monto, motivo y rastro del producto (si aplica).
 */
@Composable
fun DialogoNotaCredito(
    factura: FacturaCompra,
    facturasTodas: List<FacturaCompra> = emptyList(),
    procesando: Boolean = false,
    estadoFactura: String? = null,
    autorizadoPlata: Boolean,
    errorNotaCredito: String? = null,
    simboloMoneda: String,
    onDismiss: () -> Unit,
    onConfirmarNota: (
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        cantidad: Double,
        lineas: List<ComandoOperacionCompras.LineaNotaCredito>
    ) -> Unit
) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisible -> { keyboardController?.hide(); focusManager.clearFocus(force = true) }
            !procesando -> onDismiss()
            else -> {}
        }
    }

    val esAnulada = estadoFactura.equals("ANULADA", ignoreCase = true)
    val totalPapel = factura.totalPapel
    val totalAjustes = factura.totalAjustes
    val maximoAjustable = (totalPapel - totalAjustes).coerceAtLeast(0.0)
    val maximoAjustableRedondeado = Math.round(maximoAjustable * 100.0) / 100.0
    val totalAbonado = factura.totalAbonadoReal
    val sinSaldoAjustable = maximoAjustableRedondeado <= 0.0

    // En una compra, el número de la nota lo asigna el PROVEEDOR. La app no lo
    // inventa ni lo correlaciona: se transcribe el número real de su documento.
    var numeroDocumento by remember(factura.id) { mutableStateOf("") }

    // El monto nace vacío: la nota casi nunca cubre la factura completa, y un total
    // precargado se emite sin querer. "Todo" sigue llenándolo con un solo toque (R18, R22).
    var montoTexto by remember(factura.id) { mutableStateOf("") }

    // Motivo por defecto seguro: un ajuste de dinero, no una devolución total
    // ni una nota por producto que pueda emitirse sin elegir la línea (R3, R18).
    var motivoSeleccionado by remember(factura.id) {
        mutableStateOf("Diferencia de precio facturado")
    }
    var errorMonto by remember(factura.id) { mutableStateOf<String?>(null) }
    var errorDoc by remember(factura.id) { mutableStateOf<String?>(null) }

    // Comprueba si al menos un ítem de la factura tiene unidades disponibles de ajuste (R13, R26)
    val hayItemsConSaldoDisponible = remember(factura.items, factura.ajustesFactura) {
        factura.items.any { item ->
            CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(item, factura.items, factura.ajustesFactura) > 0.001
        }
    }
    val tieneItemsFactura = factura.items.isNotEmpty() && hayItemsConSaldoDisponible
    var modoPorProducto by remember(factura.id) { mutableStateOf(false) }

    // Identificación por llave compuesta (productoId + loteNumero) para evitar colisiones entre lotes (R13, R26)
    val primerItemDisponible = remember(factura.items, factura.ajustesFactura) {
        factura.items.firstOrNull { item ->
            CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(item, factura.items, factura.ajustesFactura) > 0.001
        } ?: factura.items.firstOrNull()
    }

    val primeraClave = primerItemDisponible?.let {
        CalculoFinancieroFactura.claveLineaFactura(it.productoId, it.loteNumero, it.empaque)
    } ?: ""

    var lineaSeleccionadaClave by remember(factura.id) {
        mutableStateOf(primeraClave)
    }

    val itemElegido = remember(lineaSeleccionadaClave, factura.items) {
        factura.items.find {
            CalculoFinancieroFactura.claveLineaFactura(
                it.productoId,
                it.loteNumero,
                it.empaque
            ) == lineaSeleccionadaClave
        } ?: primerItemDisponible ?: factura.items.firstOrNull()
    }

    // Cantidad máxima disponible para la línea actual (restringido a unidades con costo/compradas, R13)
    val cantDisponibleItemActual = remember(itemElegido, factura.items, factura.ajustesFactura) {
        if (itemElegido == null) 0.0
        else CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(itemElegido, factura.items, factura.ajustesFactura)
    }

    // Nota multi-producto: la persona agrega líneas y la nota conserva un solo
    // documento fiscal. Nunca se duplica una línea: si repite producto, lote y
    // presentación, la cantidad se acumula en la misma fila (R25, R31).
    var lineasNc by remember(factura.id) { mutableStateOf<List<LineaNcSeleccion>>(emptyList()) }
    val cantidadEnNotaEmpaque = remember(lineasNc, itemElegido) {
        if (itemElegido == null) {
            0.0
        } else {
            lineasNc.filter {
                it.item.productoId == itemElegido.productoId &&
                    it.item.loteNumero.equals(itemElegido.loteNumero, ignoreCase = true) &&
                    it.item.empaque.equals(itemElegido.empaque, ignoreCase = true)
            }.sumOf { it.cantidadEnEmpaque }
        }
    }
    val disponibleRealActual = (cantDisponibleItemActual - cantidadEnNotaEmpaque).coerceAtLeast(0.0)

    // Solo se ofrecen presentaciones que todavía dan al menos una pieza completa.
    // Si la Caja ya no alcanza (queda 0.9), desaparece y solo se ve Blíster.
    val opcionesPresentacion = remember(itemElegido, disponibleRealActual) {
        itemElegido?.let {
            CalculoFinancieroFactura.presentacionesDisponibles(it, disponibleRealActual)
        } ?: emptyList()
    }
    var presentacionElegida by remember(
        factura.id,
        itemElegido?.productoId,
        itemElegido?.loteNumero,
        itemElegido?.empaque
    ) {
        mutableStateOf(opcionesPresentacion.firstOrNull()?.nombre.orEmpty())
    }
    LaunchedEffect(opcionesPresentacion) {
        if (opcionesPresentacion.isNotEmpty() &&
            opcionesPresentacion.none {
                it.nombre.equals(presentacionElegida, ignoreCase = true)
            }
        ) {
            presentacionElegida = opcionesPresentacion.first().nombre
        }
    }
    val opcionPresentacionElegida = remember(opcionesPresentacion, presentacionElegida) {
        opcionesPresentacion.firstOrNull {
            it.nombre.equals(presentacionElegida, ignoreCase = true)
        }
    }
    val contenidoPresentacionElegida = opcionPresentacionElegida?.contenido ?: 1.0
    val costoPresentacionElegida = remember(itemElegido, contenidoPresentacionElegida) {
        itemElegido?.let {
            CalculoFinancieroFactura.costoUnitarioPresentacion(it, contenidoPresentacionElegida)
        } ?: 0.0
    }
    val pasoCantidad = if (
        CalculoFinancieroFactura.esPresentacionDiscreta(presentacionElegida)
    ) 1.0 else 0.1

    val disponibleParaAgregar = if (itemElegido == null || opcionPresentacionElegida == null) {
        0.0
    } else {
        CalculoFinancieroFactura.cantidadSeleccionable(
            CalculoFinancieroFactura.cantidadDisponibleEnPresentacion(
                item = itemElegido,
                disponibleEmpaque = disponibleRealActual,
                contenidoPresentacion = contenidoPresentacionElegida
            ),
            presentacionElegida
        )
    }
    // La cantidad de la cápsula ES la cantidad de la línea: no hay un botón
    // aparte para "agregar". Subir suma a la nota; bajar resta; Quitar elimina.
    val claveActual = if (itemElegido == null || presentacionElegida.isBlank()) {
        ""
    } else {
        CalculoFinancieroFactura.claveLineaFactura(
            itemElegido.productoId,
            itemElegido.loteNumero,
            itemElegido.empaque
        ) + "_#_" + presentacionElegida.trim().uppercase()
    }
    val lineaActual = remember(lineasNc, claveActual) {
        lineasNc.firstOrNull { it.clave == claveActual }
    }
    val cantidadActual = CalculoFinancieroFactura.cantidadSeleccionable(
        lineaActual?.cantidad ?: 0.0,
        presentacionElegida
    )
    val cantidadMaxima = cantidadActual + disponibleParaAgregar

    val totalLineasNc = remember(lineasNc) { lineasNc.sumOf { it.monto } }

    val actualizarLineasNc: (List<LineaNcSeleccion>) -> Unit = { nuevas ->
        lineasNc = nuevas
        montoTexto = if (nuevas.isEmpty()) {
            ""
        } else {
            String.format(Locale.US, "%.2f", nuevas.sumOf { it.monto })
        }
        errorMonto = null
    }

    // Edita la línea seleccionada en vivo. Cero la elimina de la nota.
    val actualizarCantidadLinea: (Double) -> Unit = { nueva ->
        val item = itemElegido
        if (item == null || presentacionElegida.isBlank()) {
            // Sin producto o presentación no hay línea que editar.
        } else {
            val cantidad = CalculoFinancieroFactura.cantidadSeleccionable(
                nueva.coerceIn(0.0, cantidadMaxima),
                presentacionElegida
            )
            val nuevas = lineasNc.filterNot { it.clave == claveActual }.toMutableList()
            if (cantidad > 0.0) {
                val cantidadEnEmpaque = CalculoFinancieroFactura.cantidadEnEmpaqueFacturado(
                    item = item,
                    cantidad = cantidad,
                    contenidoPresentacion = contenidoPresentacionElegida
                )
                nuevas.add(
                    LineaNcSeleccion(
                        item = item,
                        cantidad = cantidad,
                        monto = montoSugeridoPorSalida(cantidadEnEmpaque, item.costoUnitario),
                        presentacion = presentacionElegida,
                        contenidoPresentacion = contenidoPresentacionElegida,
                        unidadContenido = item.unidadContenido,
                        cantidadEnEmpaque = cantidadEnEmpaque,
                        costoUnitarioPresentacion = costoPresentacionElegida
                    )
                )
            }
            actualizarLineasNc(nuevas)
        }
    }

    // Cálculos de precisión decimal
    val montoNumerico = montoTexto.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 } ?: 0.0
    val montoValido = montoNumerico > 0.0 && montoNumerico <= maximoAjustableRedondeado
    val documentoValido = numeroDocumento.trim().isNotBlank()
    val motivoValido = CatalogoMotivosNotaCredito.esValido(motivoSeleccionado)

    // Un número de nota pertenece al proveedor que la emite: se compara solo con las
    // notas de ese mismo proveedor. Dos proveedores distintos pueden repetir número
    // (cada uno lleva su serie) sin que sea un duplicado (R3, R28).
    val numeroDuplicado = numeroNotaYaRegistrada(
        numeroDocumento = numeroDocumento,
        facturas = facturasTodas.ifEmpty { listOf(factura) },
        facturaObjetivo = factura
    )

    val errorMontoVivo = when {
        montoNumerico > maximoAjustableRedondeado ->
            "El saldo ajustable bajó a $simboloMoneda ${String.format(Locale.US, "%.2f", maximoAjustableRedondeado)} en otra terminal."
        else -> errorMonto
    }

    val motivoCoherente = when {
        CatalogoMotivosNotaCredito.exigeProducto(motivoSeleccionado) ->
            modoPorProducto && lineasNc.isNotEmpty()
        CatalogoMotivosNotaCredito.soloMonto(motivoSeleccionado) -> !modoPorProducto
        CatalogoMotivosNotaCredito.exigeFacturaCompleta(motivoSeleccionado) ->
            !modoPorProducto && CalculoFinancieroFactura.sonMontosEquivalentes(montoNumerico, maximoAjustableRedondeado)
        else -> true
    }

    val puedeConfirmar = autorizadoPlata && !esAnulada && !sinSaldoAjustable &&
        documentoValido && montoValido && motivoValido && motivoCoherente &&
        !procesando && !numeroDuplicado

    // El modo vive en la cabecera, compacto: no ocupa una fila entera del cuerpo.
    val seleccionarModo: (Boolean) -> Unit = { porProducto ->
        modoPorProducto = porProducto
        val motivosValidos = CatalogoMotivosNotaCredito.motivosParaModo(porProducto)
        if (motivosValidos.none { it.equals(motivoSeleccionado, ignoreCase = true) }) {
            motivoSeleccionado = if (porProducto) {
                "Mercadería incompleta (faltó cantidad)"
            } else {
                "Diferencia de precio facturado"
            }
        }
        lineasNc = emptyList()
        montoTexto = ""
        errorMonto = null
    }

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()

        val tecladoNc = LocalVioraKeyboardController.current
        val mostrarTecladoEnDialogo = !esAnulada && !sinSaldoAjustable
        val esMontoManualEditable = !modoPorProducto &&
            !CatalogoMotivosNotaCredito.exigeFacturaCompleta(motivoSeleccionado)

        fun activarCampoNc(id: String) {
            when (id) {
                "nc_monto" -> if (esMontoManualEditable) {
                    tecladoNc?.abrirCampo(
                        idCampo = "nc_monto",
                        etiqueta = "Monto a acreditar ($simboloMoneda)",
                        valorActual = montoTexto,
                        modo = ModoTecladoViora.NUMERICO_DECIMAL,
                        placeholder = "0.00",
                        longitudMaxima = 12,
                        alCambiarValor = { nuevo ->
                            montoTexto = nuevo.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            errorMonto = validarMontoNc(montoTexto, maximoAjustableRedondeado, simboloMoneda)
                        },
                        alSiguiente = { activarCampoNc("nc_numero") }
                    )
                } else {
                    activarCampoNc("nc_numero")
                }
                else -> tecladoNc?.abrirCampo(
                    idCampo = "nc_numero",
                    etiqueta = "N° nota de crédito proveedor",
                    valorActual = numeroDocumento,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "Ej: NC01-00001234",
                    longitudMaxima = 30,
                    alCambiarValor = { nuevo ->
                        numeroDocumento = nuevo.uppercase()
                        errorDoc = null
                    },
                    alListo = { tecladoNc?.cerrar() }
                )
            }
        }

        LaunchedEffect(factura.id, mostrarTecladoEnDialogo, esMontoManualEditable) {
            if (mostrarTecladoEnDialogo) {
                activarCampoNc(if (esMontoManualEditable) "nc_monto" else "nc_numero")
            } else {
                tecladoNc?.cerrar()
            }
        }

        val focusManagerNc = LocalFocusManager.current
        val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
        val tecladoNcVisible = mostrarTecladoEnDialogo && tecladoNc?.visible == true && tecladoVioraHabilitado

        ContenedorVentanaConTecladoViora {
            BackHandler(enabled = !procesando && tecladoNcVisible) {
                tecladoNc?.cerrar()
                focusManagerNc.clearFocus(force = true)
            }
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = if (tecladoNcVisible) Alignment.TopCenter else Alignment.Center
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp,
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth()
                        .heightIn(max = 740.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    // Cabecera Apple Pro
                    NotaCreditoHeaderApple(
                        numeroFactura = factura.numeroFactura,
                        proveedorNombre = factura.proveedorNombre.ifBlank { "PROVEEDOR GENERAL" },
                        procesando = procesando,
                        mostrarModo = tieneItemsFactura,
                        modoPorProducto = modoPorProducto,
                        onSelectModo = seleccionarModo,
                        onDismiss = onDismiss
                    )

                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

                    if (esAnulada) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            NotaCreditoFacturaAnuladaAviso()
                        }
                    } else if (sinSaldoAjustable) {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            NotaCreditoSinSaldoAviso(simboloMoneda, totalPapel, totalAjustes)
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .weight(1f, fill = false)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            // Tres cifras como tarjetas: factura, pagado y límite real
                            // de hoy. Se entiende de un vistazo, sin párrafos.
                            ResumenFacturaNotaCredito(
                                simboloMoneda = simboloMoneda,
                                totalPapel = totalPapel,
                                totalAbonado = totalAbonado,
                                maximoAjustable = maximoAjustableRedondeado
                            )

                            // Subpanel asistido de producto faltante (aparece suavemente si el usuario activa el modo)
                            AnimatedVisibility(
                                visible = modoPorProducto && tieneItemsFactura && itemElegido != null,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                itemElegido?.let { item ->
                                    NotaCreditoAsistenteProducto(
                                        items = factura.items,
                                        itemSeleccionado = item,
                                        lineasNc = lineasNc,
                                        cantidadActual = cantidadActual,
                                        cantidadMaxima = cantidadMaxima,
                                        cantidadDisponibleMax = disponibleParaAgregar,
                                        ajustesFactura = factura.ajustesFactura,
                                        simboloMoneda = simboloMoneda,
                                        presentacionElegida = presentacionElegida,
                                        opcionesPresentacion = opcionesPresentacion,
                                        costoPresentacion = costoPresentacionElegida,
                                        pasoCantidad = pasoCantidad,
                                        onSeleccionarPresentacion = { nombre ->
                                            presentacionElegida = nombre
                                            errorMonto = null
                                        },
                                        onSelectProducto = { nuevoItem ->
                                            lineaSeleccionadaClave = CalculoFinancieroFactura.claveLineaFactura(
                                                nuevoItem.productoId,
                                                nuevoItem.loteNumero,
                                                nuevoItem.empaque
                                            )
                                            errorMonto = null
                                        },
                                        onCambiarCantidad = { delta ->
                                            actualizarCantidadLinea(cantidadActual + delta)
                                            errorMonto = null
                                        }
                                    )
                                }
                            }

                            // Las demás líneas de la nota, sin repetir la que ya se
                            // está editando arriba. Si solo hay una, no se muestra
                            // una lista que diga lo mismo dos veces (R31).
                            if (modoPorProducto) {
                                OtrasLineasNotaCredito(
                                    lineas = lineasNc.filter { it.clave != claveActual },
                                    simboloMoneda = simboloMoneda,
                                    onQuitar = { linea ->
                                        actualizarLineasNc(lineasNc - linea)
                                    }
                                )
                            }

                            // Monto manual solo en ajuste general: en por producto
                            // el total nace de las líneas y no se escribe a mano.
                            if (!modoPorProducto) {
                                MontoGeneralNotaCredito(
                                    montoTexto = montoTexto,
                                    simboloMoneda = simboloMoneda,
                                    errorMonto = errorMontoVivo,
                                    habilitado = !procesando && autorizadoPlata,
                                    esFacturaCompleta = CatalogoMotivosNotaCredito.exigeFacturaCompleta(motivoSeleccionado),
                                    onMontoChange = {
                                        montoTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                        errorMonto = validarMontoNc(montoTexto, maximoAjustableRedondeado, simboloMoneda)
                                    },
                                    onLlenarTotal = {
                                        montoTexto = String.format(Locale.US, "%.2f", maximoAjustableRedondeado)
                                        errorMonto = null
                                    }
                                )
                            }

                            // Datos de emisión en dos filas con icono: número del
                            // proveedor y motivo. Cero párrafos de ayuda (R31).
                            SeccionDatosEmisionNotaCredito(
                                numeroDocumento = numeroDocumento,
                                errorDoc = errorDoc,
                                numeroDuplicado = numeroDuplicado,
                                habilitado = !procesando && autorizadoPlata,
                                onNumeroChange = {
                                    numeroDocumento = it.uppercase()
                                    errorDoc = null
                                },
                                motivoSeleccionado = motivoSeleccionado,
                                opcionesMotivo = CatalogoMotivosNotaCredito.opcionesParaModo(modoPorProducto),
                                onMotivoSeleccionado = { nuevo ->
                                    motivoSeleccionado = nuevo
                                    val debeProducto = CatalogoMotivosNotaCredito.exigeProducto(nuevo)
                                    if (debeProducto && !modoPorProducto) {
                                        modoPorProducto = true
                                        lineasNc = emptyList()
                                        montoTexto = ""
                                    } else if (!debeProducto && modoPorProducto) {
                                        modoPorProducto = false
                                        lineasNc = emptyList()
                                        montoTexto = ""
                                    }
                                    if (CatalogoMotivosNotaCredito.exigeFacturaCompleta(nuevo)) {
                                        montoTexto = String.format(Locale.US, "%.2f", maximoAjustableRedondeado)
                                    }
                                    errorMonto = null
                                }
                            )

                            // Total como widget: una sola pieza con la cifra grande.
                            TotalNotaCreditoWidget(
                                simboloMoneda = simboloMoneda,
                                monto = montoNumerico
                            )

                            // Errores o advertencias de rol
                            if (!autorizadoPlata) {
                                Text(
                                    text = "Esta acción requiere rol de Administración para registrar ajustes contables.",
                                    style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.rojo, fontWeight = FontWeight.Medium)
                                )
                            }
                            if (errorNotaCredito != null) {
                                Text(
                                    text = errorNotaCredito,
                                    style = TextStyle(fontSize = 11.5.sp, color = EstiloApple.rojo, fontWeight = FontWeight.Medium)
                                )
                            }

                        }

                        // Footer de acción Apple Pro
                        HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f), thickness = 0.5.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(EstiloApple.fondoTarjeta)
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                                color = EstiloApple.fondoTarjeta,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .clickable(enabled = !procesando) { onDismiss() }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Cancelar",
                                        style = TextStyle(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EstiloApple.textoSecundario
                                        )
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = if (puedeConfirmar) EstiloApple.acento else EstiloApple.acento.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .weight(1.9f)
                                    .height(44.dp)
                                    .clickable(enabled = puedeConfirmar) {
                                        if (!puedeConfirmar) return@clickable
                                        keyboardController?.hide()
                                        focusManager.clearFocus()

                                        if (modoPorProducto) {
                                            val lineas = lineasNc.map { linea ->
                                                ComandoOperacionCompras.LineaNotaCredito(
                                                    productoId = linea.item.productoId,
                                                    productoNombre = linea.item.productoNombre,
                                                    empaque = linea.item.empaque,
                                                    loteNumero = linea.item.loteNumero,
                                                    cantidad = linea.cantidad,
                                                    costoUnitario = linea.costoUnitarioPresentacion,
                                                    presentacion = linea.presentacion,
                                                    cantidadEnEmpaque = linea.cantidadEnEmpaque,
                                                    contenidoPresentacion = linea.contenidoPresentacion,
                                                    unidadContenido = linea.unidadContenido
                                                )
                                            }
                                            onConfirmarNota(
                                                numeroDocumento.trim().uppercase(),
                                                totalLineasNc,
                                                motivoSeleccionado.trim(),
                                                "",
                                                "",
                                                "",
                                                0.0,
                                                lineas
                                            )
                                        } else {
                                            onConfirmarNota(
                                                numeroDocumento.trim().uppercase(),
                                                montoNumerico,
                                                motivoSeleccionado.trim(),
                                                "",
                                                "",
                                                "",
                                                0.0,
                                                emptyList()
                                            )
                                        }
                                    }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    // Sin indicadores Material: el estado se dice en
                                    // palabras, con la misma tipografía Apple (R31).
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        if (procesando) {
                                            CargaApple(
                                                size = 15.dp,
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                        } else if (puedeConfirmar) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                        Text(
                                            text = if (procesando) "Emitiendo…" else "Emitir Nota",
                                            style = TextStyle(
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White
                                            )
                                        )
                                    }
                                }
                            }
                        }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ChipCampoModalCompras(
    texto: String,
    activo: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (activo) EstiloApple.acento else EstiloApple.fondoTarjeta,
        border = BorderStroke(0.8.dp, if (activo) EstiloApple.acento else EstiloApple.bordeSubbloque),
        modifier = Modifier
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = texto,
            style = TextStyle(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (activo) Color.White else EstiloApple.textoSecundario
            ),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

// =========================================================================
// COMPONENTES AUXILIARES DEDICADOS ESTILO APPLE PRO (R23, F7)
// =========================================================================

/**
 * Cabecera tipo widget: título, badge de la factura, proveedor y cierre.
 * El modo (general / por producto) vive aquí mismo, compacto, para no gastar
 * una fila pesada del cuerpo (R31).
 */
@Composable
private fun NotaCreditoHeaderApple(
    numeroFactura: String,
    proveedorNombre: String,
    procesando: Boolean,
    mostrarModo: Boolean,
    modoPorProducto: Boolean,
    onSelectModo: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = "Nota de Crédito",
                    style = TextStyle(
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = EstiloApple.textoTitulo,
                        letterSpacing = (-0.4).sp
                    )
                )
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.18f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "FACTURA $numeroFactura",
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = EstiloApple.acento,
                                letterSpacing = 0.4.sp
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Text(
                    text = proveedorNombre,
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BotonGuiaDirecta(tutorialId = "compras_facturas_nota_credito")

                IconButton(
                    onClick = { if (!procesando) onDismiss() },
                    enabled = !procesando,
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .border(0.8.dp, EstiloApple.bordeTarjeta, CircleShape)
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = EstiloApple.textoSecundario,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }

        if (mostrarModo) {
            AppleSegmentedModeSwitch(
                modoPorProducto = modoPorProducto,
                onSelectModo = onSelectModo,
                compacto = true
            )
        }
    }
}

/**
 * Tres tarjetas de resumen: valor de la factura, lo ya pagado y el límite
 * real que se puede acreditar hoy. La tarjeta del límite es la única con
 * acento, porque es la cifra que gobierna la nota (R31).
 */
@Composable
private fun ResumenFacturaNotaCredito(
    simboloMoneda: String,
    totalPapel: Double,
    totalAbonado: Double,
    maximoAjustable: Double
) {
    val notasPrevias = (totalPapel - maximoAjustable).coerceAtLeast(0.0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        TarjetaResumenApple(
            etiqueta = "Factura",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        TarjetaResumenApple(
            etiqueta = "Pagado",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalAbonado)}",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
        TarjetaResumenApple(
            etiqueta = "Límite",
            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", maximoAjustable)}",
            detalle = if (notasPrevias > 0.01) {
                "− $simboloMoneda ${String.format(Locale.US, "%.2f", notasPrevias)} en notas"
            } else {
                null
            },
            destacada = true,
            badge = "Max",
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        )
    }
}

/** Control segmentado de estilo Apple para alternar entre Ajuste General o Por Producto */
@Composable
private fun AppleSegmentedModeSwitch(
    modoPorProducto: Boolean,
    onSelectModo: (Boolean) -> Unit,
    compacto: Boolean = false
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(9.dp),
        modifier = if (compacto) {
            Modifier.width(220.dp).height(30.dp)
        } else {
            Modifier.fillMaxWidth().height(34.dp)
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(2.5.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val bgGeneral by animateColorAsState(if (!modoPorProducto) EstiloApple.segmentoActivo else Color.Transparent, label = "bgGen")
            val fgGeneral by animateColorAsState(if (!modoPorProducto) EstiloApple.textoTitulo else EstiloApple.textoSecundario, label = "fgGen")

            val bgProd by animateColorAsState(if (modoPorProducto) EstiloApple.segmentoActivo else Color.Transparent, label = "bgProd")
            val fgProd by animateColorAsState(if (modoPorProducto) EstiloApple.textoTitulo else EstiloApple.textoSecundario, label = "fgProd")

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgGeneral)
                    .clickable { onSelectModo(false) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Ajuste general",
                    style = TextStyle(
                        fontSize = if (compacto) 11.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fgGeneral
                    )
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .background(bgProd)
                    .clickable { onSelectModo(true) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Por producto",
                    style = TextStyle(
                        fontSize = if (compacto) 11.sp else 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = fgProd
                    )
                )
            }
        }
    }
}

/** Subpanel asistido que calcula automáticamente el importe por producto faltante o devuelto */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun NotaCreditoAsistenteProducto(
    items: List<ItemFacturaCompra>,
    itemSeleccionado: ItemFacturaCompra,
    lineasNc: List<LineaNcSeleccion>,
    cantidadActual: Double,
    cantidadMaxima: Double,
    cantidadDisponibleMax: Double,
    ajustesFactura: List<com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura>,
    simboloMoneda: String,
    presentacionElegida: String,
    opcionesPresentacion: List<CalculoFinancieroFactura.PresentacionSeleccionable>,
    costoPresentacion: Double,
    pasoCantidad: Double,
    onSeleccionarPresentacion: (String) -> Unit,
    onSelectProducto: (ItemFacturaCompra) -> Unit,
    onCambiarCantidad: (Double) -> Unit
) {
    var expandirMenuProducto by remember { mutableStateOf(false) }

    // Solo se puede elegir entre productos que todavía tienen una presentación
    // completa. Si la factura tiene un solo producto, no se muestra un selector
    // que finge otra opción.
    val itemsSeleccionables = remember(items, lineasNc, ajustesFactura) {
        items.filter { item ->
            val disp = CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(
                item,
                items,
                ajustesFactura
            )
            val enNota = lineasNc.filter {
                it.item.productoId == item.productoId &&
                    it.item.loteNumero.equals(item.loteNumero, ignoreCase = true) &&
                    it.item.empaque.equals(item.empaque, ignoreCase = true)
            }.sumOf { it.cantidadEnEmpaque }
            val dispReal = (disp - enNota).coerceAtLeast(0.0)
            CalculoFinancieroFactura.presentacionesDisponibles(item, dispReal).isNotEmpty()
        }
    }
    val itemActualDisponible = itemsSeleccionables.any {
        it.productoId == itemSeleccionado.productoId &&
            it.loteNumero.equals(itemSeleccionado.loteNumero, ignoreCase = true) &&
            it.empaque.equals(itemSeleccionado.empaque, ignoreCase = true)
    }
    // Si el producto actual se agotó pero otro de la factura sí tiene saldo,
    // el selector debe dejar cambiar a ese otro. Si solo queda el actual (o
    // ninguno), no se muestra un desplegable que finge una opción.
    val puedeElegirOtro = itemsSeleccionables.size > 1 ||
        (itemsSeleccionables.isNotEmpty() && !itemActualDisponible)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabecera de la tarjeta: icono, producto, lote/stock y monto de la
            // línea. Solo se abre el selector si hay otro producto real al que
            // cambiar; si no, la fila es estática y no finge una opción (R31).
            Box(modifier = Modifier.fillMaxWidth()) {
                Surface(
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = puedeElegirOtro) {
                            expandirMenuProducto = true
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Icono del producto en su cápsula suave.
                        Surface(
                            color = EstiloApple.acento.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }

                        val unidad = unidadBasePresentacion(
                            presentacionElegida.ifBlank { itemSeleccionado.empaque }
                        )
                        val stockTexto = when {
                            cantidadDisponibleMax > 0.0 ->
                                "Quedan ${textoDecimalCorto(cantidadDisponibleMax)} " +
                                    pluralizarUnidad(unidad, cantidadDisponibleMax)
                            cantidadActual > 0.0 -> "Sin más unidades por acreditar"
                            else -> "Sin unidades disponibles"
                        }
                        val loteTexto = if (itemSeleccionado.loteNumero.isNotBlank()) {
                            "Lote ${itemSeleccionado.loteNumero} · $stockTexto"
                        } else {
                            stockTexto
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = itemSeleccionado.productoNombre.ifBlank { "Producto" },
                                style = TextStyle(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EstiloApple.textoTitulo,
                                    letterSpacing = (-0.2).sp
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = loteTexto,
                                style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.textoSecundario),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Monto de la línea, o costo por unidad cuando todavía no
                        // se acreditó nada. La cifra grande es la que se resta.
                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            val lineaVisible = lineasNc.firstOrNull { linea ->
                                linea.item.productoId == itemSeleccionado.productoId &&
                                    linea.item.loteNumero.equals(
                                        itemSeleccionado.loteNumero,
                                        ignoreCase = true
                                    ) &&
                                    linea.item.empaque.equals(
                                        itemSeleccionado.empaque,
                                        ignoreCase = true
                                    ) &&
                                    linea.presentacion.equals(presentacionElegida, ignoreCase = true)
                            }
                            val montoVisible = if (cantidadActual > 0.0) {
                                lineaVisible?.monto ?: 0.0
                            } else {
                                costoPresentacion
                            }
                            Text(
                                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", montoVisible)}",
                                style = TextStyle(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            Text(
                                text = if (cantidadActual > 0.0) {
                                    "${textoDecimalCorto(cantidadActual)} " +
                                        pluralizarUnidad(unidad, cantidadActual)
                                } else {
                                    "c/u"
                                },
                                style = TextStyle(fontSize = 9.5.sp, color = EstiloApple.textoMuted)
                            )
                        }

                        if (puedeElegirOtro) {
                            Icon(
                                Icons.Default.ArrowDropDown,
                                contentDescription = "Cambiar producto",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                DropdownMenu(
                    expanded = expandirMenuProducto && puedeElegirOtro,
                    onDismissRequest = { expandirMenuProducto = false },
                    modifier = Modifier.background(EstiloApple.fondoTarjeta)
                ) {
                    itemsSeleccionables.forEach { item ->
                        val disp = CalculoFinancieroFactura.calcularUnidadesDisponiblesItem(
                            item,
                            items,
                            ajustesFactura
                        )
                        val enNota = lineasNc.filter {
                            it.item.productoId == item.productoId &&
                                it.item.loteNumero.equals(item.loteNumero, ignoreCase = true) &&
                                it.item.empaque.equals(item.empaque, ignoreCase = true)
                        }.sumOf { it.cantidadEnEmpaque }
                        val dispReal = (disp - enNota).coerceAtLeast(0.0)
                        val opcionesItem = CalculoFinancieroFactura.presentacionesDisponibles(
                            item,
                            dispReal
                        )
                        val estaAgotado = opcionesItem.isEmpty()
                        val opcionPrincipal = opcionesItem.firstOrNull()
                        val nombreOpcion = item.productoNombre.ifBlank { "Producto" }
                        val presentacionDisponible = opcionPrincipal?.nombre ?: item.empaque
                        val contextoProducto = buildList {
                            if (presentacionDisponible.isNotBlank()) add(presentacionDisponible)
                            if (item.loteNumero.isNotBlank()) add("Lote ${item.loteNumero}")
                        }.joinToString(" · ")
                        val detalleTexto = if (estaAgotado || opcionPrincipal == null) {
                            "Sin presentación completa por acreditar"
                        } else {
                            val disponiblePresentacion =
                                CalculoFinancieroFactura.cantidadSeleccionable(
                                    CalculoFinancieroFactura.cantidadDisponibleEnPresentacion(
                                        item = item,
                                        disponibleEmpaque = dispReal,
                                        contenidoPresentacion = opcionPrincipal.contenido
                                    ),
                                    opcionPrincipal.nombre
                                )
                            val unidad = pluralizarUnidad(
                                unidadBasePresentacion(opcionPrincipal.nombre),
                                disponiblePresentacion
                            )
                            val costoPresentacion = CalculoFinancieroFactura.costoUnitarioPresentacion(
                                item = item,
                                contenidoPresentacion = opcionPrincipal.contenido
                            )
                            "Quedan ${textoDecimalCorto(disponiblePresentacion)} $unidad · " +
                                "Costo: $simboloMoneda ${String.format(Locale.US, "%.2f", costoPresentacion)}"
                        }

                        DropdownMenuItem(
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = nombreOpcion,
                                        style = TextStyle(
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (estaAgotado) EstiloApple.textoMuted else EstiloApple.textoTitulo
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (contextoProducto.isNotBlank()) {
                                        Text(
                                            text = contextoProducto,
                                            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.textoSecundario),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = detalleTexto,
                                        style = TextStyle(
                                            fontSize = 10.5.sp,
                                            color = if (estaAgotado) EstiloApple.rojo else EstiloApple.textoMuted
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            enabled = !estaAgotado,
                            onClick = {
                                onSelectProducto(item)
                                expandirMenuProducto = false
                            }
                        )
                    }
                }
            }

            // Presentación física que se devuelve. Solo se ofrecen opciones con
            // al menos una unidad completa; si no hay, se dice una vez. Pero si
            // ya existe una línea, la cápsula y Quitar siguen visibles para poder
            // bajar o eliminar lo acreditado (R3, R13, R31).
            if (opcionesPresentacion.isEmpty() && cantidadActual <= 0.0) {
                Text(
                    text = "Sin presentación completa por acreditar",
                    style = TextStyle(fontSize = 11.sp, color = EstiloApple.textoMuted)
                )
            } else {
                if (opcionesPresentacion.size > 1) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        opcionesPresentacion.forEach { opcion ->
                            val activa = opcion.nombre.equals(presentacionElegida, ignoreCase = true)
                            Surface(
                                color = if (activa) {
                                    EstiloApple.acento.copy(alpha = 0.12f)
                                } else {
                                    EstiloApple.fondoPista
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    if (activa) {
                                        EstiloApple.acento.copy(alpha = 0.35f)
                                    } else {
                                        Color.Transparent
                                    }
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSeleccionarPresentacion(opcion.nombre) }
                            ) {
                                Text(
                                    text = "${opcion.nombre} · ${textoDecimalCorto(opcion.contenido)}",
                                    style = TextStyle(
                                        fontSize = 10.5.sp,
                                        fontWeight = if (activa) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (activa) EstiloApple.acento else EstiloApple.textoSecundario
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // La cápsula ES la cantidad de la línea: subir suma a la nota,
                // bajar resta y Quitar la elimina de una vez (R31).
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = EstiloApple.fondoPista,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clickable(enabled = cantidadActual > 0.0) {
                                        onCambiarCantidad(-pasoCantidad)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "−",
                                    style = TextStyle(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (cantidadActual > 0.0) {
                                            EstiloApple.acento
                                        } else {
                                            EstiloApple.textoMuted
                                        }
                                    )
                                )
                            }

                            Text(
                                text = textoDecimalCorto(cantidadActual),
                                style = TextStyle(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo,
                                    textAlign = TextAlign.Center,
                                    fontFeatureSettings = "tnum"
                                ),
                                modifier = Modifier.widthIn(min = 38.dp),
                                textAlign = TextAlign.Center
                            )

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clickable(enabled = cantidadActual < cantidadMaxima) {
                                        onCambiarCantidad(pasoCantidad)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "+",
                                    style = TextStyle(
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (cantidadActual < cantidadMaxima) {
                                            EstiloApple.acento
                                        } else {
                                            EstiloApple.textoMuted
                                        }
                                    )
                                )
                            }
                        }
                    }

                    if (cantidadActual > 0.0) {
                        Text(
                            text = "Quitar",
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.rojo
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onCambiarCantidad(-cantidadActual) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Las demás líneas de la nota, sin repetir la que ya se edita arriba.
 * Si la nota tiene una sola línea, esta lista no existe: no se dice lo mismo
 * dos veces (R31).
 */
@Composable
private fun OtrasLineasNotaCredito(
    lineas: List<LineaNcSeleccion>,
    simboloMoneda: String,
    onQuitar: (LineaNcSeleccion) -> Unit
) {
    if (lineas.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "TAMBIÉN EN ESTA NOTA",
            style = TextStyle(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = EstiloApple.textoMuted
            )
        )
        lineas.forEach { linea ->
            Surface(
                color = EstiloApple.fondoSubbloque,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, EstiloApple.bordeSubbloque),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        val unidadLinea = unidadBasePresentacion(
                            linea.presentacion.ifBlank { linea.item.empaque }
                        )
                        val lote = if (linea.item.loteNumero.isNotBlank()) {
                            " · Lote ${linea.item.loteNumero}"
                        } else {
                            ""
                        }
                        Text(
                            text = "${linea.item.productoNombre} · " +
                                "${textoDecimalCorto(linea.cantidad)} " +
                                pluralizarUnidad(unidadLinea, linea.cantidad) + lote,
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = EstiloApple.textoTitulo
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", linea.monto)}",
                            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.textoSecundario)
                        )
                    }
                    Text(
                        text = "Quitar",
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.rojo
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { onQuitar(linea) }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

/**
 * Monto escrito a mano para el ajuste general. Es un solo widget con su cifra
 * grande y la píldora "Todo"; sin párrafos de ayuda.
 */
@Composable
private fun MontoGeneralNotaCredito(
    montoTexto: String,
    simboloMoneda: String,
    errorMonto: String?,
    habilitado: Boolean,
    esFacturaCompleta: Boolean,
    onMontoChange: (String) -> Unit,
    onLlenarTotal: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Monto a acreditar",
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoTitulo
                    )
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(
                        text = simboloMoneda,
                        style = TextStyle(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoMuted
                        )
                    )
                    val estadoMonto = rememberTextoSincronizado(montoTexto, onMontoChange)
                    BasicTextFieldAutoAjustable(
                        value = estadoMonto.value,
                        onValueChange = { estadoMonto.onValueChange(it) },
                        enabled = habilitado && !esFacturaCompleta,
                        singleLine = true,
                        textStyle = TextStyle(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (errorMonto != null) EstiloApple.rojo else EstiloApple.acento,
                            textAlign = TextAlign.End,
                            fontFeatureSettings = "tnum"
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        decorationBox = { innerTextField ->
                            // La casilla vacía se ve como casilla, no como un monto 0.
                            if (estadoMonto.value.text.isBlank()) {
                                Text(
                                    text = "0.00",
                                    style = TextStyle(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = EstiloApple.textoMuted,
                                        textAlign = TextAlign.End
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            innerTextField()
                        },
                        modifier = Modifier
                            .width(92.dp)
                            .vioraKeyboard(
                                idCampo = "nc_monto",
                                etiqueta = "Monto a acreditar ($simboloMoneda)",
                                valorActual = estadoMonto.value.text,
                                modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                habilitado = habilitado && !esFacturaCompleta,
                                placeholder = "0.00",
                                longitudMaxima = 12,
                                alCambiarValor = { estadoMonto.onTextoDirecto(it) }
                            )
                    )
                    if (!esFacturaCompleta) {
                        Surface(
                            color = EstiloApple.acento.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.25f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(enabled = habilitado, onClick = onLlenarTotal)
                        ) {
                            Text(
                                text = "Todo",
                                style = TextStyle(
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.acento
                                ),
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            if (errorMonto != null) {
                Text(
                    text = errorMonto,
                    style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo)
                )
            }
        }
    }
}

/**
 * Bloque "DATOS DE EMISIÓN" con las dos filas que hacen válida la nota:
 * el número que asigna el proveedor y el motivo fiscal.
 */
@Composable
private fun SeccionDatosEmisionNotaCredito(
    numeroDocumento: String,
    errorDoc: String?,
    numeroDuplicado: Boolean,
    habilitado: Boolean,
    onNumeroChange: (String) -> Unit,
    motivoSeleccionado: String,
    opcionesMotivo: List<CatalogoMotivosNotaCredito.OpcionMotivo>,
    onMotivoSeleccionado: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "DATOS DE EMISIÓN",
            style = TextStyle(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = EstiloApple.textoMuted
            )
        )
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                FilaDocumentoApple(
                    numeroDocumento = numeroDocumento,
                    errorDoc = errorDoc,
                    numeroDuplicado = numeroDuplicado,
                    habilitado = habilitado,
                    onValueChange = onNumeroChange
                )
                HorizontalDivider(
                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                    thickness = 0.5.dp
                )
                FilaMotivoApple(
                    motivoSeleccionado = motivoSeleccionado,
                    opciones = opcionesMotivo,
                    habilitado = habilitado,
                    onMotivoSeleccionado = onMotivoSeleccionado
                )
            }
        }
    }
}

/** Total de la nota como widget: una sola pieza, cifra grande y clara. */
@Composable
private fun TotalNotaCreditoWidget(
    simboloMoneda: String,
    monto: Double
) {
    Surface(
        color = EstiloApple.acento.copy(alpha = 0.08f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AccountBalanceWallet,
                    contentDescription = null,
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Total a acreditar",
                    style = TextStyle(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    )
                )
            }
            Text(
                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", monto)}",
                style = TextStyle(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.acento,
                    fontFeatureSettings = "tnum"
                )
            )
        }
    }
}

/** Fila Inset 1: N° Documento */
@Composable
private fun FilaDocumentoApple(
    numeroDocumento: String,
    errorDoc: String?,
    numeroDuplicado: Boolean,
    habilitado: Boolean,
    onValueChange: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(17.dp)
        )
        Text(
            text = "N° nota proveedor",
            style = TextStyle(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            modifier = Modifier.weight(1f)
        )

        val estadoDoc = rememberTextoSincronizado(numeroDocumento, onValueChange)
        BasicTextFieldAutoAjustable(
            value = estadoDoc.value,
            onValueChange = { estadoDoc.onValueChange(it) },
            enabled = habilitado,
            singleLine = true,
            textStyle = TextStyle(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (errorDoc != null || numeroDuplicado) EstiloApple.rojo else EstiloApple.textoTitulo,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
            decorationBox = { innerTextField ->
                if (estadoDoc.value.text.isBlank()) {
                    Text(
                        text = "Ej: NC01-00001234",
                        style = TextStyle(fontSize = 13.sp, color = EstiloApple.textoMuted, textAlign = TextAlign.End),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                innerTextField()
            },
            modifier = Modifier
                .width(170.dp)
                .vioraKeyboard(
                    idCampo = "nc_numero",
                    etiqueta = "N° nota de crédito proveedor",
                    valorActual = estadoDoc.value.text,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    habilitado = habilitado,
                    placeholder = "Ej: NC01-00001234",
                    longitudMaxima = 30,
                    alCambiarValor = { estadoDoc.onTextoDirecto(it) }
                )
        )
    }

    if (numeroDuplicado) {
        Text(
            text = "Este número ya fue registrado.",
            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo),
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
    } else if (errorDoc != null) {
        Text(
            text = errorDoc,
            style = TextStyle(fontSize = 10.5.sp, color = EstiloApple.rojo),
            modifier = Modifier.padding(start = 14.dp, bottom = 6.dp)
        )
    }
}

/**
 * Fila del motivo fiscal con un selector flotante anclado a ella.
 *
 * El panel de opciones se dibuja encima del formulario (no lo estira) y nace
 * justo debajo de la fila, como un popover de iPadOS. Cada opción es una fila
 * cómoda con título, explicación y marca de selección (R31).
 *
 * @param motivoSeleccionado Texto canónico del motivo activo.
 * @param opciones Opciones válidas para el modo actual.
 * @param habilitado Permite abrir y elegir.
 * @param onMotivoSeleccionado Confirma el motivo elegido.
 */
@Composable
private fun FilaMotivoApple(
    motivoSeleccionado: String,
    opciones: List<CatalogoMotivosNotaCredito.OpcionMotivo>,
    habilitado: Boolean,
    onMotivoSeleccionado: (String) -> Unit
) {
    var expandido by remember { mutableStateOf(false) }
    var alturaFilaPx by remember { mutableStateOf(0) }
    val densidad = LocalDensity.current
    val seleccionada = opciones.firstOrNull {
        it.motivo.equals(motivoSeleccionado, ignoreCase = true)
    }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { coordenadas ->
                    alturaFilaPx = coordenadas.size.height
                }
                .clickable(enabled = habilitado) { expandido = true }
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.LocalOffer,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(17.dp)
            )
            Text(
                text = "Motivo fiscal",
                style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = EstiloApple.textoSecundario),
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = seleccionada?.titulo ?: motivoSeleccionado,
                    style = TextStyle(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.acento),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 240.dp)
                )
                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = "Elegir motivo fiscal",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        if (expandido && habilitado) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, alturaFilaPx + with(densidad) { 6.dp.roundToPx() }),
                onDismissRequest = { expandido = false },
                properties = PopupProperties(focusable = true, dismissOnClickOutside = true)
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp,
                    modifier = Modifier.width(360.dp)
                ) {
                    Column(modifier = Modifier.padding(6.dp)) {
                        opciones.forEachIndexed { indice, opcion ->
                            if (indice > 0) {
                                HorizontalDivider(
                                    color = EstiloApple.bordeTarjeta.copy(alpha = 0.45f),
                                    thickness = 0.5.dp,
                                    modifier = Modifier.padding(horizontal = 10.dp)
                                )
                            }
                            FilaOpcionMotivoFlotante(
                                opcion = opcion,
                                activa = opcion.motivo.equals(motivoSeleccionado, ignoreCase = true),
                                onClick = {
                                    onMotivoSeleccionado(opcion.motivo)
                                    expandido = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Fila cómoda de una opción dentro del popover de motivos. */
@Composable
private fun FilaOpcionMotivoFlotante(
    opcion: CatalogoMotivosNotaCredito.OpcionMotivo,
    activa: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (activa) EstiloApple.acento.copy(alpha = 0.09f) else Color.Transparent,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 50.dp)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = opcion.titulo,
                    style = TextStyle(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activa) EstiloApple.acento else EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (opcion.detalle.isNotBlank()) {
                    Text(
                        text = opcion.detalle,
                        style = TextStyle(fontSize = 11.sp, color = EstiloApple.textoSecundario),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (activa) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Motivo seleccionado",
                    tint = EstiloApple.acento,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Aviso informativo cuando la factura está anulada */
@Composable
private fun NotaCreditoFacturaAnuladaAviso() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.rojo.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EstiloApple.rojo, modifier = Modifier.size(32.dp))
                Text("FACTURA ANULADA", style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Bold, color = EstiloApple.rojo))
                Text(
                    "Una factura anulada carece de saldo pendiente. No es posible asociarle notas de crédito.",
                    style = TextStyle(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Aviso informativo cuando la factura ya no tiene saldo ajustable */
@Composable
private fun NotaCreditoSinSaldoAviso(
    simboloMoneda: String,
    totalPapel: Double,
    totalAjustes: Double
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = EstiloApple.ambar.copy(alpha = 0.08f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, EstiloApple.ambar.copy(alpha = 0.3f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Warning, contentDescription = null, tint = EstiloApple.ambar, modifier = Modifier.size(32.dp))
                Text("FACTURA TOTALMENTE AJUSTADA", style = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo))
                Text(
                    text = "El total de papel ($simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}) ya fue cubierto en su totalidad por notas de crédito previas ($simboloMoneda ${String.format(Locale.US, "%.2f", totalAjustes)}).",
                    style = TextStyle(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Línea seleccionada dentro de una nota multi-producto. */
private data class LineaNcSeleccion(
    val item: ItemFacturaCompra,
    /** Cantidad en la presentación elegida (1 blíster), no en el empaque facturado. */
    val cantidad: Double,
    val monto: Double,
    /** Presentación elegida para mostrar y contar (ej. "Blíster"). */
    val presentacion: String = "",
    /** Contenido de la presentación elegida (10 tabletas). */
    val contenidoPresentacion: Double = 0.0,
    /** Unidad del contenido (Tableta, ml, g...). */
    val unidadContenido: String = "",
    /** Cantidad convertida al empaque facturado (1 blíster = 0.1 caja). */
    val cantidadEnEmpaque: Double = 0.0,
    /** Costo de una pieza de la presentación elegida, solo para mostrar. */
    val costoUnitarioPresentacion: Double = 0.0
) {
    val clave: String
        get() = CalculoFinancieroFactura.claveLineaFactura(
            item.productoId,
            item.loteNumero,
            item.empaque
        ) + "_#_" + presentacion.trim().uppercase()
}

/** Unidad visible de una presentación: “Caja · 10 Tab” → “Caja”. */
private fun unidadBasePresentacion(empaque: String): String =
    empaque.substringBefore("·").trim().ifBlank { "und" }

/** Plural español simple para la unidad visible, sin hardcodear productos. */
private fun pluralizarUnidad(unidad: String, cantidad: Double): String {
    if (cantidad == 1.0) return unidad
    val limpia = unidad.trim()
    if (limpia.endsWith("s", ignoreCase = true)) return limpia
    // "Blíster" es una excepción: no se dice "blisteres".
    if (limpia.equals("blister", ignoreCase = true) ||
        limpia.equals("blíster", ignoreCase = true)
    ) {
        return "Blísters"
    }
    val ultima = limpia.lastOrNull()?.lowercaseChar() ?: return limpia
    return if (ultima in "aeiouáéíóú") "${limpia}s" else "${limpia}es"
}
