package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.activity.compose.BackHandler
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compras.logica.fechaEsValida
import com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ALTURA_DOCK_VIORA_DP
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.NotaEnLineaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import java.util.Locale

/**
 * Diálogo modal para anexar una factura tardía a una orden ya recibida con
 * mercadería sin comprobante (R25, UDF).
 *
 * Captura el comprobante físico, su importe, la condición y las fechas, y
 * registra la deuda sin mover existencias. Si el total del papel no coincide
 * con lo recibido, exige justificar la causa (F5, R3). Se dibuja como un
 * widget Apple: resumen del pedido, campos editables en línea, condición en
 * segmentado y pie fijo. El teclado nunca tapa "Anexar".
 *
 * @param pedido Orden de compra a la que se anexa la factura.
 * @param simboloMoneda Símbolo monetario activo en la farmacia (F3).
 * @param anexandoFactura Operación asíncrona en curso en el servidor.
 * @param errorAnexarFactura Causa real devuelta si la anexación falló.
 * @param onDismissRequest Solicitud de cierre del modal.
 * @param onConfirmarAnexar Dispara el comando con los datos capturados.
 */
@Composable
fun DialogoAnexarFacturaPedido(
    pedido: PedidoCompra,
    simboloMoneda: String,
    anexandoFactura: Boolean,
    errorAnexarFactura: String?,
    onDismissRequest: () -> Unit,
    onConfirmarAnexar: (
        numeroFactura: String,
        monto: Double,
        condicion: String,
        vencimiento: String,
        emision: String,
        metodoPago: String,
        numeroComprobante: String,
        causaDiferencia: String
    ) -> Unit
) {
    // Incluye las recepciones cuya factura fue anulada: son justamente las que
    // esperan el comprobante correcto y las que permiten precargar el total.
    val sumaFilasSinPapel = remember(pedido) {
        pedido.recepcionesFisicas
            .filter {
                it.numeroFactura.isBlank() ||
                    RecepcionMercaderiaEstado.esSinComprobante(it.numeroFactura) ||
                    it.comprobanteAnulado
            }
            .flatMap { it.items }
            .sumOf { it.costoTotalReal }
    }

    var numero by remember { mutableStateOf("") }
    var montoTxt by remember(pedido.id) {
        mutableStateOf(if (sumaFilasSinPapel > 0.0) String.format(Locale.US, "%.2f", sumaFilasSinPapel) else "")
    }
    var condicion by remember(pedido.id) { mutableStateOf("") }
    var vencimiento by remember { mutableStateOf("") }
    var emision by remember { mutableStateOf("") }
    var mostrarSelectorVencimiento by remember { mutableStateOf(false) }
    var mostrarSelectorEmision by remember { mutableStateOf(false) }
    var metodoPago by remember { mutableStateOf("") }
    var numeroComprobante by remember { mutableStateOf("") }
    var causaDiferencia by remember(pedido.id) { mutableStateOf("") }
    var procesoIniciado by remember { mutableStateOf(false) }

    LaunchedEffect(anexandoFactura) {
        if (anexandoFactura) {
            procesoIniciado = true
        } else if (procesoIniciado) {
            procesoIniciado = false
            if (errorAnexarFactura == null) {
                onDismissRequest()
            }
        }
    }

    val montoNum = montoTxt.replace(',', '.').toDoubleOrNull() ?: 0.0
    val numeroLimpio = numero.trim().uppercase()
    val esCodigoProvisorio = RecepcionMercaderiaEstado.esSinComprobante(numeroLimpio)
    val numeroValido = numeroLimpio.isNotBlank() && !esCodigoProvisorio

    val esFechaValida: (String) -> Boolean = { texto ->
        if (texto.isBlank()) true
        else fechaEsValida(texto.trim())
    }

    val hayDescuadreAnexo = sumaFilasSinPapel > 0.0 && montoNum > 0.0 &&
        kotlin.math.abs(montoNum - sumaFilasSinPapel) > 0.01

    val puedeConfirmar = numeroValido && montoNum > 0.0 && condicion.isNotBlank() &&
        (!hayDescuadreAnexo || CausaDiferenciaPapel.esValida(causaDiferencia)) &&
        esFechaValida(vencimiento.trim()) && esFechaValida(emision.trim()) && !anexandoFactura

    val notaCondicion = when (condicion) {
        "Contado" -> "Con comprobante se registra como pagada; sin comprobante queda pendiente."
        "Crédito" -> "Nace la deuda en Cuentas por Pagar."
        else -> "Elige cómo se paga el papel."
    }

    val notaCausa = when (causaDiferencia) {
        CausaDiferenciaPapel.COSTO_MAL_CAPTURADO ->
            "El stock está bien; corrige el precio con una Nota de Crédito."
        CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS ->
            "El papel y la deuda están bien; concilia con el proveedor."
        else -> ""
    }

    Dialog(
        onDismissRequest = { if (!anexandoFactura) onDismissRequest() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()
        val tecladoAnexo = LocalVioraKeyboardController.current

        fun activarCampoAnexo(id: String) {
            when (id) {
                "anexo_numero" -> tecladoAnexo?.abrirCampo(
                    idCampo = "anexo_numero",
                    etiqueta = "N° de factura o comprobante",
                    valorActual = numero,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "Ej: F001-0001234",
                    longitudMaxima = 30,
                    alCambiarValor = { numero = it.uppercase() },
                    alSiguiente = { activarCampoAnexo("anexo_monto") }
                )
                "anexo_monto" -> tecladoAnexo?.abrirCampo(
                    idCampo = "anexo_monto",
                    etiqueta = "Total del papel ($simboloMoneda)",
                    valorActual = montoTxt,
                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                    placeholder = "0.00",
                    longitudMaxima = 12,
                    alCambiarValor = { montoTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    alListo = { tecladoAnexo?.cerrar() }
                )
                "anexo_metodo" -> tecladoAnexo?.abrirCampo(
                    idCampo = "anexo_metodo",
                    etiqueta = "Método de pago",
                    valorActual = metodoPago,
                    modo = ModoTecladoViora.ALFANUMERICO,
                    placeholder = "Efectivo, Transferencia…",
                    longitudMaxima = 40,
                    alCambiarValor = { metodoPago = it },
                    alSiguiente = { activarCampoAnexo("anexo_comprobante") }
                )
                "anexo_comprobante" -> tecladoAnexo?.abrirCampo(
                    idCampo = "anexo_comprobante",
                    etiqueta = "N° comprobante de pago",
                    valorActual = numeroComprobante,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "N° operación o voucher",
                    longitudMaxima = 35,
                    alCambiarValor = { numeroComprobante = it.uppercase() },
                    alListo = { tecladoAnexo?.cerrar() }
                )
            }
        }

        LaunchedEffect(pedido.id) {
            activarCampoAnexo("anexo_numero")
        }

        val focusManagerAnexo = LocalFocusManager.current
        val tecladoVioraHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
        val tecladoAnexoVisible = tecladoAnexo?.visible == true && tecladoVioraHabilitado

        ContenedorVentanaConTecladoViora {
            BackHandler(enabled = !anexandoFactura && tecladoAnexoVisible) {
                tecladoAnexo?.cerrar()
                focusManagerAnexo.clearFocus(force = true)
            }
            Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                contentAlignment = if (tecladoAnexoVisible) Alignment.TopCenter else Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 620.dp)
                        .fillMaxWidth()
                        .heightIn(max = 740.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 18.dp
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                    // ── Cabecera: identidad del pedido, sin párrafos ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "Anexar factura",
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 20.sp,
                                    letterSpacing = (-0.4).sp
                                )
                            )
                            Surface(
                                color = EstiloApple.acento.copy(alpha = 0.10f),
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(
                                    1.dp,
                                    EstiloApple.acento.copy(alpha = 0.18f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(
                                        horizontal = 9.dp,
                                        vertical = 4.dp
                                    ),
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
                                        text = pedido.numeroOrden.ifBlank { "ORDEN SIN NÚMERO" },
                                        style = EstiloApple.auxiliar.copy(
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
                                text = pedido.proveedorNombre.ifBlank { "Proveedor sin nombre" },
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EstiloApple.textoSecundario
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .toqueApple(enabled = !anexandoFactura) {
                                    onDismissRequest()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = EstiloApple.textoSecundario,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }

                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                        thickness = 0.5.dp
                    )

                    // ── Cuerpo: campos como widgets, sin cajas grises ──
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ResumenAnexoApple(
                            simboloMoneda = simboloMoneda,
                            recibido = sumaFilasSinPapel,
                            totalPapel = montoNum
                        )

                        if (numeroLimpio.isNotBlank() && esCodigoProvisorio) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = "Escribe el número real del comprobante; ese código es provisional.",
                                color = EstiloApple.rojo
                            )
                        }

                        FilaTextoAnexo(
                            idCampo = "anexo_numero",
                            modoTeclado = ModoTecladoViora.CODIGO_DOCUMENTO,
                            icono = Icons.AutoMirrored.Filled.ReceiptLong,
                            etiqueta = "N° factura",
                            valor = numero,
                            placeholder = "Número del comprobante",
                            habilitado = !anexandoFactura,
                            onValorCambio = { numero = it.uppercase() }
                        )

                        FilaMontoAnexo(
                            simboloMoneda = simboloMoneda,
                            valor = montoTxt,
                            habilitado = !anexandoFactura,
                            onValorCambio = {
                                montoTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                            },
                            onUsarRecibido = {
                                if (sumaFilasSinPapel > 0.0) {
                                    montoTxt = String.format(
                                        Locale.US,
                                        "%.2f",
                                        sumaFilasSinPapel
                                    )
                                }
                            }
                        )

                        if (hayDescuadreAnexo) {
                            val diferencia = kotlin.math.abs(montoNum - sumaFilasSinPapel)
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = "Diferencia de $simboloMoneda " +
                                    String.format(Locale.US, "%.2f", diferencia) +
                                    ". Elige la causa para continuar.",
                                color = EstiloApple.ambar
                            )
                            SelectorSegmentadoApple(
                                opciones = listOf(
                                    CausaDiferenciaPapel.COSTO_MAL_CAPTURADO to "Costo mal capturado",
                                    CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS to "Entregó de más"
                                ),
                                seleccionado = causaDiferencia,
                                onSeleccionar = {
                                    if (!anexandoFactura) causaDiferencia = it
                                }
                            )
                            if (notaCausa.isNotBlank()) {
                                Text(
                                    text = notaCausa,
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.sp,
                                        color = EstiloApple.textoSecundario
                                    )
                                )
                            }
                        }

                        if (!errorAnexarFactura.isNullOrBlank()) {
                            NotaEnLineaApple(
                                icono = Icons.Default.Warning,
                                texto = errorAnexarFactura,
                                color = EstiloApple.rojo
                            )
                        }

                        val esCompraSinProveedor = pedido.proveedorId.isBlank() &&
                            com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(pedido.proveedorNombre)
                        if (!esCompraSinProveedor) {
                            Text(
                                text = "CONDICIÓN",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = EstiloApple.textoMuted
                                )
                            )
                            SelectorSegmentadoApple(
                                opciones = listOf(
                                    "Contado" to "Contado",
                                    "Crédito" to "Crédito"
                                ),
                                seleccionado = condicion,
                                onSeleccionar = {
                                    if (!anexandoFactura) condicion = it
                                }
                            )
                        } else {
                            condicion = "Contado"
                        }
                        Text(
                            text = notaCondicion,
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                color = EstiloApple.textoSecundario
                            )
                        )

                        if (condicion == "Contado") {
                            FilaTextoAnexo(
                                idCampo = "anexo_metodo",
                                modoTeclado = ModoTecladoViora.ALFANUMERICO,
                                icono = Icons.Default.Payments,
                                etiqueta = "Método de pago",
                                valor = metodoPago,
                                placeholder = "Opcional",
                                habilitado = !anexandoFactura,
                                onValorCambio = { metodoPago = it }
                            )
                            FilaTextoAnexo(
                                idCampo = "anexo_comprobante",
                                modoTeclado = ModoTecladoViora.CODIGO_DOCUMENTO,
                                icono = Icons.AutoMirrored.Filled.ReceiptLong,
                                etiqueta = "N° comprobante",
                                valor = numeroComprobante,
                                placeholder = "Opcional",
                                habilitado = !anexandoFactura,
                                onValorCambio = { numeroComprobante = it.uppercase() }
                            )
                            if (numeroComprobante.isBlank()) {
                                Text(
                                    text = "Sin N° de comprobante queda pendiente en Cuentas por Pagar.",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        color = EstiloApple.textoMuted
                                    )
                                )
                            }
                        }

                        if (condicion == "Crédito") {
                            FilaFechaAnexo(
                                etiqueta = "Vencimiento",
                                valor = vencimiento,
                                pista = "Elegir fecha de pago",
                                habilitado = !anexandoFactura,
                                onClick = { mostrarSelectorVencimiento = true }
                            )
                            if (!esFechaValida(vencimiento.trim())) {
                                Text(
                                    text = "Fecha no válida",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 10.5.sp,
                                        color = EstiloApple.rojo
                                    )
                                )
                            }
                        }

                        FilaFechaAnexo(
                            etiqueta = "Emisión",
                            valor = emision,
                            pista = "Hoy si se deja vacío",
                            habilitado = !anexandoFactura,
                            onClick = { mostrarSelectorEmision = true }
                        )
                        if (!esFechaValida(emision.trim())) {
                            Text(
                                text = "Fecha no válida",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.5.sp,
                                    color = EstiloApple.rojo
                                )
                            )
                        }

                        if (mostrarSelectorEmision) {
                            DialogoFechaCompletaComprasPadre(
                                fechaActual = emision.ifBlank { null },
                                titulo = "Fecha de emisión del comprobante",
                                soloPasadasOHoy = true,
                                onFechaSeleccionada = { emision = it },
                                onDismissRequest = { mostrarSelectorEmision = false }
                            )
                        }

                        if (mostrarSelectorVencimiento) {
                            DialogoFechaCompletaComprasPadre(
                                fechaActual = vencimiento.ifBlank { null },
                                titulo = "Fecha de vencimiento del pago",
                                soloFuturasOHoy = true,
                                fechaMinima = emision.ifBlank { null },
                                onFechaSeleccionada = { vencimiento = it },
                                onDismissRequest = { mostrarSelectorVencimiento = false }
                            )
                        }
                    }

                    HorizontalDivider(
                        color = EstiloApple.bordeTarjeta.copy(alpha = 0.6f),
                        thickness = 0.5.dp
                    )

                    // ── Pie fijo: una acción principal, sin spinner Material ──
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BotonPastilla(
                            texto = "Cancelar",
                            onClick = onDismissRequest,
                            habilitado = !anexandoFactura,
                            modifier = Modifier.weight(1f)
                        )
                        BotonPastilla(
                            texto = if (anexandoFactura) "Anexando…" else "Anexar factura",
                            onClick = {
                                onConfirmarAnexar(
                                    numeroLimpio,
                                    montoNum,
                                    condicion,
                                    vencimiento.trim(),
                                    emision.trim(),
                                    if (condicion == "Contado") metodoPago.trim() else "",
                                    if (condicion == "Contado") numeroComprobante.trim() else "",
                                    if (hayDescuadreAnexo) causaDiferencia else ""
                                )
                            },
                            principal = true,
                            habilitado = puedeConfirmar,
                            modifier = Modifier.weight(1.6f)
                        )
                    }

                }
            }
            }
        }
        }
    }
}

/** Resumen del pedido: lo recibido contra el total que se está escribiendo. */
@Composable
private fun ResumenAnexoApple(
    simboloMoneda: String,
    recibido: Double,
    totalPapel: Double
) {
    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeSubbloque),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "RECIBIDO",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = EstiloApple.textoMuted
                        )
                    )
                    Text(
                        text = "$simboloMoneda " + String.format(Locale.US, "%.2f", recibido),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = EstiloApple.textoTitulo
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "TOTAL DEL PAPEL",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = EstiloApple.textoMuted
                        )
                    )
                    Text(
                        text = if (totalPapel > 0.0) {
                            "$simboloMoneda " + String.format(Locale.US, "%.2f", totalPapel)
                        } else {
                            "0.00"
                        },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (totalPapel > 0.0) EstiloApple.acento else EstiloApple.textoMuted
                    )
                }
            }
            Text(
                text = "El stock no se mueve: solo se registra el papel.",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.5.sp,
                    color = EstiloApple.textoMuted
                )
            )
        }
    }
}

/** Fila de texto: icono, etiqueta y valor editable en el sitio. */
@Composable
private fun FilaTextoAnexo(
    idCampo: String,
    modoTeclado: ModoTecladoViora,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    etiqueta: String,
    valor: String,
    placeholder: String,
    habilitado: Boolean,
    onValorCambio: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icono,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            modifier = Modifier.weight(1f)
        )
        val estadoTexto = rememberTextoSincronizado(valor, onValorCambio)
        BasicTextFieldAutoAjustable(
            value = estadoTexto.value,
            onValueChange = { estadoTexto.onValueChange(it) },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.End
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            decorationBox = { campo ->
                if (estadoTexto.value.text.isBlank()) {
                    Text(
                        text = placeholder,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            color = EstiloApple.textoMuted,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                campo()
            },
            modifier = Modifier
                .width(190.dp)
                .vioraKeyboard(
                    idCampo = idCampo,
                    etiqueta = etiqueta,
                    valorActual = estadoTexto.value.text,
                    modo = modoTeclado,
                    habilitado = habilitado,
                    placeholder = placeholder,
                    longitudMaxima = 40,
                    alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                )
        )
    }
}

/** Fila del total: cifra grande y píldora "Usar recibido". */
@Composable
private fun FilaMontoAnexo(
    simboloMoneda: String,
    valor: String,
    habilitado: Boolean,
    onValorCambio: (String) -> Unit,
    onUsarRecibido: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = "Total del papel",
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = simboloMoneda,
            style = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.textoMuted
            )
        )
        val estadoMonto = rememberTextoSincronizado(valor, onValorCambio)
        BasicTextFieldAutoAjustable(
            value = estadoMonto.value,
            onValueChange = { estadoMonto.onValueChange(it) },
            enabled = habilitado,
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = EstiloApple.acento,
                textAlign = TextAlign.End,
                fontFeatureSettings = "tnum"
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal,
                imeAction = ImeAction.Done
            ),
            decorationBox = { campo ->
                if (estadoMonto.value.text.isBlank()) {
                    Text(
                        text = "0.00",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoMuted,
                            textAlign = TextAlign.End
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                campo()
            },
            modifier = Modifier
                .width(92.dp)
                .vioraKeyboard(
                    idCampo = "anexo_monto",
                    etiqueta = "Total del papel ($simboloMoneda)",
                    valorActual = estadoMonto.value.text,
                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                    habilitado = habilitado,
                    placeholder = "0.00",
                    longitudMaxima = 12,
                    alCambiarValor = { estadoMonto.onTextoDirecto(it) }
                )
        )
        Surface(
            color = EstiloApple.acento.copy(alpha = 0.10f),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, EstiloApple.acento.copy(alpha = 0.25f)),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .toqueApple(enabled = habilitado, onClick = onUsarRecibido)
        ) {
            Text(
                text = "Usar recibido",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = EstiloApple.acento
                ),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

/** Fila de fecha compacta; el selector real se abre al tocarla. */
@Composable
private fun FilaFechaAnexo(
    etiqueta: String,
    valor: String,
    pista: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 38.dp)
            .clip(RoundedCornerShape(10.dp))
            .toqueApple(enabled = habilitado, onClick = onClick)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.CalendarMonth,
            contentDescription = null,
            tint = EstiloApple.acento,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valor.ifBlank { pista },
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = if (valor.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                color = if (valor.isBlank()) EstiloApple.textoMuted else EstiloApple.textoTitulo
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 220.dp)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(14.dp)
        )
    }
}
