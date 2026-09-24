package com.app.administradorfarmadon.compras.ui.componentes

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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.logica.CatalogoMotivosNotaCredito
import com.app.administradorfarmadon.compras.logica.montoSugeridoPorSalida
import com.app.administradorfarmadon.compras.logica.sugerirSiguienteNumeroDoc
import com.app.administradorfarmadon.compras.logica.textoDecimalCorto
import com.app.administradorfarmadon.compras.logica.validarMontoNc
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDDialogoContenedor
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Diálogo de Nota de Crédito / Ajuste Fiscal de Factura de Compra.
 * Diseño Enterprise Tablet (Horizontal, Cómodo, Directo, Un Solo Botón).
 *
 * Sigue estrictamente:
 * - AGENTS.md (Reglas de Aislamiento R1, Simplicidad R4, Verdad R8, UX Enterprise R5)
 * - Botón Único: Exclusivamente "CONFIRMAR NOTA DE CRÉDITO" (Se elimina el botón de Cancelar)
 * - Cero elementos innecesarios ni sobreingeniería: formulario limpio y directo.
 */
@Composable
fun DialogoNotaCredito(
    factura: FacturaCompra,
    procesando: Boolean = false,
    estadoFactura: String? = null,
    autorizadoPlata: Boolean,
    errorNotaCredito: String? = null,
    onDismiss: () -> Unit,
    onConfirmarNota: (
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        salidaProductoId: String,
        salidaProductoNombre: String,
        salidaLote: String,
        salidaCantidad: Double
    ) -> Unit
) {
    val simboloMoneda = SessionManager.monedaSimbolo.ifBlank { "S/" }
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
    val totalAbonado = factura.totalAbonadoReal

    // Número sugerido por la serie registrada
    val numeroSugerido = remember(factura.id) {
        sugerirSiguienteNumeroDoc(factura.ajustesFactura.map { it.numeroDocumento })
    }
    var numeroDocumento by remember(factura.id) { mutableStateOf(numeroSugerido) }
    var montoTexto by remember(factura.id) { mutableStateOf("") }
    var montoManual by remember(factura.id) { mutableStateOf(false) }

    var motivoSeleccionado by remember(factura.id) { mutableStateOf<String?>(null) }
    var mostrarMenuMotivos by remember(factura.id) { mutableStateOf(false) }
    var errorMonto by remember(factura.id) { mutableStateOf<String?>(null) }
    var errorDoc by remember(factura.id) { mutableStateOf<String?>(null) }

    // Control de Mercadería y Stock
    var sacaMercaderia by remember(factura.id) { mutableStateOf(false) }
    var lineaElegida by remember(factura.id) { mutableStateOf<ItemFacturaCompra?>(null) }
    var mostrarMenuLineas by remember(factura.id) { mutableStateOf(false) }
    var cantSalidaTxt by remember(factura.id) { mutableStateOf("") }

    val coroutineScope = rememberCoroutineScope()
    val bringIntoViewDoc = remember { BringIntoViewRequester() }
    val bringIntoViewMonto = remember { BringIntoViewRequester() }
    val bringIntoViewCant = remember { BringIntoViewRequester() }

    // Cálculos de precisión decimal
    val montoNumerico = montoTexto.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 } ?: 0.0
    val maximoAjustableRedondeado = Math.round(maximoAjustable * 100.0) / 100.0
    val montoValido = montoNumerico > 0.0 && montoNumerico <= maximoAjustableRedondeado
    val documentoValido = numeroDocumento.trim().isNotBlank()
    val motivoValido = CatalogoMotivosNotaCredito.esValido(motivoSeleccionado)
    val cantSalidaNum = cantSalidaTxt.replace(',', '.').toDoubleOrNull() ?: 0.0
    val topeLinea = lineaElegida?.cantidadTotal ?: 0.0

    // Recálculo automático de monto desde la línea seleccionada si no se editó manualmente
    LaunchedEffect(lineaElegida?.productoId, lineaElegida?.loteNumero, cantSalidaTxt, sacaMercaderia, montoManual) {
        if (!sacaMercaderia || montoManual) return@LaunchedEffect
        val linea = lineaElegida ?: return@LaunchedEffect
        val cant = cantSalidaTxt.replace(',', '.').toDoubleOrNull() ?: return@LaunchedEffect
        if (cant <= 0.0 || cant > linea.cantidadTotal + 0.001) return@LaunchedEffect
        val sugerido = montoSugeridoPorSalida(cant, linea.costoUnitario)
        if (sugerido <= 0.0) return@LaunchedEffect
        montoTexto = textoDecimalCorto(sugerido)
        errorMonto = validarMontoNc(montoTexto, maximoAjustableRedondeado, simboloMoneda)
    }

    val salidaValida = !sacaMercaderia ||
            (lineaElegida != null && cantSalidaNum > 0.0 && cantSalidaNum <= topeLinea + 0.001)
    val errorSalida = if (sacaMercaderia && lineaElegida != null && cantSalidaTxt.isNotBlank() && cantSalidaNum > topeLinea + 0.001) {
        "La línea de la factura solo contiene ${topeLinea.toInt()} und."
    } else null

    val numeroDuplicado = numeroDocumento.trim().isNotBlank() &&
            factura.ajustesFactura.any { it.numeroDocumento.trim().equals(numeroDocumento.trim(), ignoreCase = true) }

    val puedeConfirmar = autorizadoPlata && !esAnulada && documentoValido && montoValido && motivoValido && salidaValida && !procesando && !numeroDuplicado

    val totalDespues = (maximoAjustable - montoNumerico).coerceAtLeast(0.0)
    val saldoDespues = (totalDespues - totalAbonado).coerceAtLeast(0.0)
    val quedaraSaldada = saldoDespues <= 0.01

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.70f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, FDColors.Border),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .widthIn(max = 1060.dp)
                    .fillMaxWidth()
                    .heightIn(max = 730.dp)
                    .fillMaxHeight(0.96f)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize()
                ) {
                    // ═════════════════════════════════════════════════════════════
                    // CABECERA EJECUTIVA SOBERANA
                    // ═════════════════════════════════════════════════════════════
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        FDColors.SurfaceElevated,
                                        FDColors.Surface
                                    )
                                )
                            )
                            .padding(horizontal = 22.dp, vertical = 16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (esAnulada) FDColors.Error.copy(alpha = 0.15f)
                                            else FDColors.Primary.copy(alpha = 0.15f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Receipt,
                                        contentDescription = null,
                                        tint = if (esAnulada) FDColors.Error else FDColors.Primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            color = if (esAnulada) FDColors.Error.copy(alpha = 0.12f) else FDColors.Primary.copy(alpha = 0.12f),
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (esAnulada) "FACTURA ANULADA" else "COMPROBANTE DE AJUSTE FISCAL",
                                                style = FDType.Label.copy(
                                                    fontWeight = FontWeight.Black,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 1.1.sp
                                                ),
                                                color = if (esAnulada) FDColors.Error else FDColors.Primary,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }

                                        Text(
                                            text = "·  ${factura.proveedorNombre.ifBlank { "PROVEEDOR GENERAL" }}",
                                            style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextSecondary
                                        )
                                    }

                                    Text(
                                        text = "Nota de Crédito en Factura N° ${factura.numeroFactura}",
                                        style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }

                            // Botón de cierre superior (único control de descarte en pantalla)
                            IconButton(
                                onClick = { if (!procesando) onDismiss() },
                                enabled = !procesando,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(FDColors.SurfaceElevated)
                                    .border(1.dp, FDColors.Border, CircleShape)
                                    .size(36.dp)
                            ) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Cerrar ventana",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 1.dp)

                    // ═════════════════════════════════════════════════════════════
                    // CINTA DE MÉTRICAS RÁPIDAS
                    // ═════════════════════════════════════════════════════════════
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(FDColors.SurfaceElevated.copy(alpha = 0.5f))
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MetricaPillHeader(
                            etiqueta = "Total Papel Original",
                            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}",
                            modifier = Modifier.weight(1f)
                        )
                        MetricaPillHeader(
                            etiqueta = "Notas Anteriores",
                            valor = "− $simboloMoneda ${String.format(Locale.US, "%.2f", totalAjustes)}",
                            colorValor = if (totalAjustes > 0.01) FDColors.Warning else FDColors.TextTertiary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricaPillHeader(
                            etiqueta = "Monto Abonado",
                            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalAbonado)}",
                            colorValor = FDColors.Success,
                            modifier = Modifier.weight(1f)
                        )
                        MetricaPillHeader(
                            etiqueta = "Máximo Ajustable",
                            valor = "$simboloMoneda ${String.format(Locale.US, "%.2f", maximoAjustable)}",
                            colorValor = FDColors.Primary,
                            destacado = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 1.dp)

                    // ═════════════════════════════════════════════════════════════
                    // CUERPO PRINCIPAL DOS COLUMNAS (ENTERPRISE WORKFLOW)
                    // ═════════════════════════════════════════════════════════════
                    if (esAnulada) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                color = FDColors.Error.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                                modifier = Modifier.fillMaxWidth(0.7f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = FDColors.Error, modifier = Modifier.size(40.dp))
                                    Text("ESTA FACTURA FUE ANULADA", style = FDType.Heading3, color = FDColors.Error)
                                    Text(
                                        "Una factura anulada carece de saldo pendiente o papel activo. No es posible asociarle nuevas notas de crédito.",
                                        style = FDType.BodySmall,
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .padding(horizontal = 22.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(20.dp)
                        ) {
                            // ─────────────────────────────────────────────────────
                            // COLUMNA IZQUIERDA (60%): Formulario Interactivo
                            // ─────────────────────────────────────────────────────
                            Column(
                                modifier = Modifier
                                    .weight(0.60f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // PASO 1: DOCUMENTACIÓN
                                SeccionContenedor(
                                    numeroPaso = "1",
                                    titulo = "DOCUMENTO DE NOTA DE CRÉDITO",
                                    subtitulo = "Ingresa la serie y correlativo impreso en el documento del proveedor"
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = numeroDocumento,
                                            onValueChange = {
                                                numeroDocumento = it.uppercase()
                                                errorDoc = null
                                            },
                                            label = { Text("N° Documento Nota de Crédito *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                            placeholder = { Text("Ej: NC01-00001234", fontSize = 13.sp, color = FDColors.TextTertiary) },
                                            textStyle = LocalTextStyle.current.copy(
                                                fontSize = 15.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FDColors.TextPrimary
                                            ),
                                            isError = errorDoc != null || numeroDuplicado,
                                            singleLine = true,
                                            enabled = !procesando && autorizadoPlata,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = FDColors.SurfaceElevated,
                                                unfocusedContainerColor = FDColors.SurfaceElevated,
                                                focusedBorderColor = FDColors.BorderFocus,
                                                unfocusedBorderColor = FDColors.Border,
                                                focusedTextColor = FDColors.TextPrimary,
                                                unfocusedTextColor = FDColors.TextPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 60.dp)
                                                .bringIntoViewRequester(bringIntoViewDoc)
                                                .onFocusChanged { if (it.isFocused) coroutineScope.launch { bringIntoViewDoc.bringIntoView() } }
                                        )

                                        // Automatización: sugerencia rápida si existe serie
                                        if (numeroSugerido.isNotBlank() && numeroDocumento.trim() != numeroSugerido) {
                                            Row(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(FDColors.Primary.copy(alpha = 0.08f))
                                                    .clickable { numeroDocumento = numeroSugerido; errorDoc = null }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(Icons.Default.Refresh, null, tint = FDColors.Primary, modifier = Modifier.size(14.dp))
                                                Text(
                                                    "Usar serie detectada en sistema: $numeroSugerido",
                                                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                                    color = FDColors.Primary
                                                )
                                            }
                                        }

                                        if (errorDoc != null) {
                                            Text(errorDoc ?: "", style = FDType.Caption, color = FDColors.Error)
                                        }
                                        if (numeroDuplicado) {
                                            Text("Este número de nota de crédito ya existe en la factura.", style = FDType.Caption, color = FDColors.Error)
                                        }
                                    }
                                }

                                // PASO 2: MONTO
                                SeccionContenedor(
                                    numeroPaso = "2",
                                    titulo = "MONTO A AJUSTAR",
                                    subtitulo = "Ingresa el valor total a descontar de la factura"
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        OutlinedTextField(
                                            value = montoTexto,
                                            onValueChange = {
                                                montoTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' }
                                                montoManual = true
                                                errorMonto = validarMontoNc(montoTexto, maximoAjustableRedondeado, simboloMoneda)
                                            },
                                            label = { Text("Monto de la Nota ($simboloMoneda) *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                            placeholder = { Text("0.00", fontSize = 14.sp, color = FDColors.TextTertiary) },
                                            textStyle = LocalTextStyle.current.copy(
                                                fontSize = 16.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = FDColors.TextPrimary
                                            ),
                                            isError = errorMonto != null,
                                            singleLine = true,
                                            enabled = !procesando && autorizadoPlata,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                                            shape = RoundedCornerShape(10.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                focusedContainerColor = FDColors.SurfaceElevated,
                                                unfocusedContainerColor = FDColors.SurfaceElevated,
                                                focusedBorderColor = if (errorMonto != null) FDColors.Error else FDColors.BorderFocus,
                                                unfocusedBorderColor = if (errorMonto != null) FDColors.Error else FDColors.Border,
                                                focusedTextColor = FDColors.TextPrimary,
                                                unfocusedTextColor = FDColors.TextPrimary
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 60.dp)
                                                .bringIntoViewRequester(bringIntoViewMonto)
                                                .onFocusChanged { if (it.isFocused) coroutineScope.launch { bringIntoViewMonto.bringIntoView() } }
                                        )

                                        if (errorMonto != null) {
                                            Text(errorMonto ?: "", style = FDType.Caption, color = FDColors.Error)
                                        }

                                        if (montoManual && sacaMercaderia && lineaElegida != null && cantSalidaNum > 0.0) {
                                            TextButton(
                                                onClick = { montoManual = false },
                                                contentPadding = PaddingValues(0.dp),
                                                modifier = Modifier.height(28.dp)
                                            ) {
                                                Text("Recalcular según línea seleccionada", style = FDType.Caption.copy(fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                            }
                                        }
                                    }
                                }

                                // PASO 3: MOTIVO COMERCIAL / FISCAL
                                SeccionContenedor(
                                    numeroPaso = "3",
                                    titulo = "MOTIVO DE LA NOTA DE CRÉDITO",
                                    subtitulo = "Selecciona la causa oficial para registro en bitácora"
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        // Selector en chips para selección inmediata de 1 clic
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            CatalogoMotivosNotaCredito.MOTIVOS.take(4).forEach { opcion ->
                                                val seleccionado = opcion == motivoSeleccionado
                                                OpcionMotivoChip(
                                                    texto = opcion,
                                                    seleccionado = seleccionado,
                                                    onClick = { motivoSeleccionado = opcion },
                                                    enabled = !procesando && autorizadoPlata
                                                )
                                            }
                                        }

                                        // Menú desplegable para otros motivos
                                        Box {
                                            OutlinedTextField(
                                                value = motivoSeleccionado ?: "",
                                                onValueChange = {},
                                                readOnly = true,
                                                label = { Text("Ver todos los motivos del catálogo", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                                placeholder = { Text("Seleccionar otro motivo...", fontSize = 13.sp, color = FDColors.TextTertiary) },
                                                textStyle = LocalTextStyle.current.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = FDColors.TextPrimary
                                                ),
                                                trailingIcon = {
                                                    IconButton(onClick = { mostrarMenuMotivos = true }, enabled = !procesando && autorizadoPlata) {
                                                        Icon(Icons.Default.ArrowDropDown, null, tint = FDColors.Primary)
                                                    }
                                                },
                                                singleLine = true,
                                                enabled = !procesando && autorizadoPlata,
                                                shape = RoundedCornerShape(10.dp),
                                                colors = OutlinedTextFieldDefaults.colors(
                                                    focusedContainerColor = FDColors.SurfaceElevated,
                                                    unfocusedContainerColor = FDColors.SurfaceElevated,
                                                    focusedBorderColor = FDColors.BorderFocus,
                                                    unfocusedBorderColor = FDColors.Border,
                                                    disabledTextColor = FDColors.TextPrimary,
                                                    disabledBorderColor = FDColors.Border,
                                                    disabledContainerColor = FDColors.SurfaceElevated
                                                ),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 56.dp)
                                                    .clickable(enabled = !procesando && autorizadoPlata) { mostrarMenuMotivos = true }
                                            )
                                            DropdownMenu(
                                                expanded = mostrarMenuMotivos,
                                                onDismissRequest = { mostrarMenuMotivos = false },
                                                containerColor = FDColors.SurfaceElevated
                                            ) {
                                                CatalogoMotivosNotaCredito.MOTIVOS.forEach { opcion ->
                                                    DropdownMenuItem(
                                                        text = { Text(opcion, style = FDType.BodySmall) },
                                                        onClick = {
                                                            motivoSeleccionado = opcion
                                                            mostrarMenuMotivos = false
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // PASO 4: CONTROL DE INVENTARIO Y MERCADERÍA
                                SeccionContenedor(
                                    numeroPaso = "4",
                                    titulo = "MOVIMIENTO DE INVENTARIO (OPCIONAL)",
                                    subtitulo = "Especifica si la nota involucra devolución o salida física de productos"
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            TarjetaTipoMovimiento(
                                                titulo = "Solo Ajuste Económico",
                                                descripcion = "Reduce la deuda sin tocar el stock",
                                                seleccionado = !sacaMercaderia,
                                                onClick = { sacaMercaderia = false },
                                                enabled = !procesando && autorizadoPlata,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TarjetaTipoMovimiento(
                                                titulo = "Salida Física de Mercadería",
                                                descripcion = "Descuenta del inventario viva",
                                                seleccionado = sacaMercaderia,
                                                onClick = { sacaMercaderia = true },
                                                enabled = !procesando && autorizadoPlata,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }

                                        if (sacaMercaderia) {
                                            val lineas = factura.items.filter { it.cantidadTotal > 0 }
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(FDColors.SurfaceElevated, RoundedCornerShape(10.dp))
                                                    .padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Text("Línea de producto que sale:", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold))

                                                Box {
                                                    OutlinedTextField(
                                                        value = lineaElegida?.let {
                                                            "${it.productoNombre} · Lote ${it.loteNumero.ifBlank { "S/L" }} (${it.cantidadTotal.toInt()} und)"
                                                        } ?: "",
                                                        onValueChange = {},
                                                        readOnly = true,
                                                        label = { Text("Producto de la factura *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                                        placeholder = { Text("Elegir producto de la factura...", fontSize = 13.sp, color = FDColors.TextTertiary) },
                                                        textStyle = LocalTextStyle.current.copy(
                                                            fontSize = 14.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            color = FDColors.TextPrimary
                                                        ),
                                                        trailingIcon = {
                                                            IconButton(onClick = { mostrarMenuLineas = true }, enabled = !procesando) {
                                                                Icon(Icons.Default.ArrowDropDown, null, tint = FDColors.Primary)
                                                            }
                                                        },
                                                        singleLine = true,
                                                        enabled = !procesando,
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = OutlinedTextFieldDefaults.colors(
                                                            focusedContainerColor = FDColors.SurfaceElevated,
                                                            unfocusedContainerColor = FDColors.SurfaceElevated,
                                                            focusedBorderColor = FDColors.BorderFocus,
                                                            unfocusedBorderColor = FDColors.Border,
                                                            disabledTextColor = FDColors.TextPrimary,
                                                            disabledBorderColor = FDColors.Border,
                                                            disabledContainerColor = FDColors.SurfaceElevated
                                                        ),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .defaultMinSize(minHeight = 56.dp)
                                                            .clickable(enabled = !procesando) { mostrarMenuLineas = true }
                                                    )
                                                    DropdownMenu(
                                                        expanded = mostrarMenuLineas,
                                                        onDismissRequest = { mostrarMenuLineas = false },
                                                        containerColor = FDColors.SurfaceElevated
                                                    ) {
                                                        if (lineas.isEmpty()) {
                                                            DropdownMenuItem(
                                                                text = { Text("No hay ítems registrados en esta factura.", fontSize = 12.sp) },
                                                                onClick = { mostrarMenuLineas = false }
                                                            )
                                                        }
                                                        lineas.forEach { li ->
                                                            DropdownMenuItem(
                                                                text = {
                                                                    Text("${li.productoNombre} · Lote ${li.loteNumero.ifBlank { "S/L" }} · ${li.cantidadTotal.toInt()} und", fontSize = 12.sp)
                                                                },
                                                                onClick = {
                                                                    lineaElegida = li
                                                                    mostrarMenuLineas = false
                                                                }
                                                            )
                                                        }
                                                    }
                                                }

                                                OutlinedTextField(
                                                    value = cantSalidaTxt,
                                                    onValueChange = { cantSalidaTxt = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                                                    label = { Text("Cantidad de unidades que salen *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) },
                                                    placeholder = {
                                                        Text(if (lineaElegida != null) "Máximo ${topeLinea.toInt()} und." else "Primero elige un producto", fontSize = 13.sp, color = FDColors.TextTertiary)
                                                    },
                                                    textStyle = LocalTextStyle.current.copy(
                                                        fontSize = 15.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = FDColors.TextPrimary
                                                    ),
                                                    isError = errorSalida != null,
                                                    singleLine = true,
                                                    enabled = !procesando,
                                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                                                    keyboardActions = KeyboardActions(onDone = { keyboardController?.hide(); focusManager.clearFocus() }),
                                                    shape = RoundedCornerShape(10.dp),
                                                    colors = OutlinedTextFieldDefaults.colors(
                                                        focusedContainerColor = FDColors.SurfaceElevated,
                                                        unfocusedContainerColor = FDColors.SurfaceElevated,
                                                        focusedBorderColor = if (errorSalida != null) FDColors.Error else FDColors.BorderFocus,
                                                        unfocusedBorderColor = if (errorSalida != null) FDColors.Error else FDColors.Border,
                                                        disabledTextColor = FDColors.TextPrimary,
                                                        disabledBorderColor = FDColors.Border,
                                                        disabledContainerColor = FDColors.SurfaceElevated
                                                    ),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .defaultMinSize(minHeight = 60.dp)
                                                        .bringIntoViewRequester(bringIntoViewCant)
                                                        .onFocusChanged { if (it.isFocused) coroutineScope.launch { bringIntoViewCant.bringIntoView() } }
                                                )

                                                if (errorSalida != null) {
                                                    Text(errorSalida, style = FDType.Caption, color = FDColors.Error)
                                                }

                                                if (lineaElegida != null && topeLinea > 0.0 && cantSalidaNum != topeLinea) {
                                                    Row(
                                                        modifier = Modifier
                                                            .clip(RoundedCornerShape(6.dp))
                                                            .background(FDColors.Primary.copy(alpha = 0.08f))
                                                            .clickable { cantSalidaTxt = textoDecimalCorto(topeLinea) }
                                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                                    ) {
                                                        Text("Devolver total de esta línea (${textoDecimalCorto(topeLinea)} und)", style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = FDColors.Primary)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                if (!autorizadoPlata) {
                                    Surface(
                                        color = FDColors.WarningSubtle,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Lock, null, tint = FDColors.Warning, modifier = Modifier.size(18.dp))
                                            Text(
                                                "Esta acción requiere rol de Administración o Dueño para registrar ajustes fiscales en compras.",
                                                style = FDType.Caption,
                                                color = FDColors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }

                            // ─────────────────────────────────────────────────────
                            // COLUMNA DERECHA (40%): Liquidación Financiera en Vivo
                            // ─────────────────────────────────────────────────────
                            Column(
                                modifier = Modifier
                                    .weight(0.40f)
                                    .fillMaxHeight()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                Surface(
                                    color = FDColors.SurfaceElevated,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, FDColors.Border),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("RESUMEN DE LIQUIDACIÓN", style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp), color = FDColors.Primary)
                                            Icon(Icons.Default.Info, contentDescription = null, tint = FDColors.TextTertiary, modifier = Modifier.size(16.dp))
                                        }

                                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                                        FilaDetalleLiquidacion("Total Factura Papel", "$simboloMoneda ${String.format(Locale.US, "%.2f", totalPapel)}")
                                        if (totalAjustes > 0.01) {
                                            FilaDetalleLiquidacion("Notas Previas Aplicadas", "− $simboloMoneda ${String.format(Locale.US, "%.2f", totalAjustes)}", color = FDColors.Warning)
                                        }
                                        FilaDetalleLiquidacion("Esta Nota de Crédito", "− $simboloMoneda ${String.format(Locale.US, "%.2f", montoNumerico)}", color = FDColors.Primary, esDestacado = true)

                                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                                        FilaDetalleLiquidacion("Nuevo Total Ajustado Papel", "$simboloMoneda ${String.format(Locale.US, "%.2f", totalDespues)}", esDestacado = true)
                                        FilaDetalleLiquidacion("Total Ya Abonado", "$simboloMoneda ${String.format(Locale.US, "%.2f", totalAbonado)}", color = FDColors.Success)

                                        HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f))

                                        val colorSaldo = if (quedaraSaldada) FDColors.Success else FDColors.Error
                                        FilaDetalleLiquidacion(
                                            etiqueta = if (quedaraSaldada) "Estado Final" else "Saldo Pendiente Final",
                                            valor = if (quedaraSaldada) "SALDADA (0.00)" else "$simboloMoneda ${String.format(Locale.US, "%.2f", saldoDespues)}",
                                            color = colorSaldo,
                                            esDestacado = true
                                        )
                                    }
                                }

                                if (montoValido && documentoValido) {
                                    Surface(
                                        color = FDColors.Primary.copy(alpha = 0.08f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, FDColors.Primary.copy(alpha = 0.25f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                "EFECTO EN LA BASE DE DATOS",
                                                style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 0.8.sp),
                                                color = FDColors.Primary
                                            )
                                            Text(
                                                text = if (quedaraSaldada) {
                                                    val excesoVista = (totalAbonado - totalDespues).coerceAtLeast(0.0)
                                                    if (excesoVista > 0.01)
                                                        "La factura quedará 100% SALDADA y los $simboloMoneda ${String.format(Locale.US, "%.2f", excesoVista)} pagados en exceso nacerán como SALDO A FAVOR del proveedor."
                                                    else "La factura quedará 100% SALDADA sin saldo pendiente."
                                                } else {
                                                    "La deuda disminuirá. El nuevo saldo pendiente a pagar será $simboloMoneda ${String.format(Locale.US, "%.2f", saldoDespues)}."
                                                } + if (sacaMercaderia && lineaElegida != null && cantSalidaNum > 0.0) {
                                                    " Además saldrán $cantSalidaNum und. del producto '${lineaElegida!!.productoNombre}' del stock."
                                                } else "",
                                                style = FDType.BodySmall.copy(fontSize = 12.sp),
                                                color = FDColors.TextPrimary
                                            )
                                        }
                                    }
                                }

                                errorNotaCredito?.let { err ->
                                    Surface(
                                        color = FDColors.Error.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(14.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(Icons.Default.Warning, null, tint = FDColors.Error, modifier = Modifier.size(18.dp))
                                            Text(text = err, style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold), color = FDColors.Error)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ═════════════════════════════════════════════════════════════
                    // BARRA INFERIOR DE ACCIÓN (ÚNICO BOTÓN CONFIRMAR)
                    // ═════════════════════════════════════════════════════════════
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 1.dp)

                    AnimatedVisibility(
                        visible = !isKeyboardVisible && !esAnulada,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(FDColors.SurfaceElevated)
                                .padding(horizontal = 22.dp, vertical = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FDBotonSecundario(
                                    texto = "CANCELAR",
                                    onClick = { if (!procesando) onDismiss() },
                                    habilitado = !procesando,
                                    modifier = Modifier.weight(1f)
                                )
                                FDBotonPrimario(
                                    texto = if (procesando) "CONFIRMANDO…" else "CONFIRMAR NOTA DE CRÉDITO",
                                    onClick = {
                                        if (esAnulada) return@FDBotonPrimario
                                        if (!documentoValido) {
                                            errorDoc = "Ingresa el número de la nota de crédito."
                                            return@FDBotonPrimario
                                        }
                                        if (numeroDuplicado) {
                                            errorDoc = "El número ingresado ya está en uso."
                                            return@FDBotonPrimario
                                        }
                                        if (!montoValido) {
                                            errorMonto = "Ingresa un monto válido mayor a 0."
                                            return@FDBotonPrimario
                                        }
                                        if (!motivoValido) return@FDBotonPrimario

                                        keyboardController?.hide()
                                        focusManager.clearFocus()

                                        if (sacaMercaderia && (lineaElegida == null || cantSalidaNum <= 0.0 || cantSalidaNum > topeLinea + 0.001)) return@FDBotonPrimario

                                        val li = lineaElegida
                                        onConfirmarNota(
                                            numeroDocumento.trim().uppercase(),
                                            montoNumerico,
                                            motivoSeleccionado?.trim() ?: "",
                                            if (sacaMercaderia) li?.productoId ?: "" else "",
                                            if (sacaMercaderia) li?.productoNombre ?: "" else "",
                                            if (sacaMercaderia) li?.loteNumero ?: "" else "",
                                            if (sacaMercaderia) cantSalidaNum else 0.0
                                        )
                                    },
                                    habilitado = puedeConfirmar,
                                    cargando = procesando,
                                    icono = Icons.Default.CheckCircle,
                                    modifier = Modifier.weight(1.5f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// COMPONENTES AUXILIARES DEL DIÁLOGO ENTERPRISE
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun MetricaPillHeader(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    colorValor: Color = FDColors.TextPrimary,
    destacado: Boolean = false
) {
    Surface(
        color = if (destacado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(0.8.dp, if (destacado) FDColors.Primary.copy(alpha = 0.4f) else FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(etiqueta, style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium), color = FDColors.TextTertiary, maxLines = 1)
            Text(valor, style = FDType.Numeric.copy(fontSize = 14.sp, fontWeight = FontWeight.Bold), color = colorValor, maxLines = 1)
        }
    }
}

@Composable
private fun SeccionContenedor(
    numeroPaso: String,
    titulo: String,
    subtitulo: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(0.8.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(titulo, style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp), color = FDColors.TextPrimary)
                if (subtitulo.isNotBlank()) {
                    Text(subtitulo, style = FDType.Caption.copy(fontSize = 10.5.sp), color = FDColors.TextTertiary)
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 0.5.dp)

            content()
        }
    }
}

@Composable
private fun OpcionMotivoChip(
    texto: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    enabled: Boolean
) {
    val bgColor by animateColorAsState(if (seleccionado) FDColors.Primary.copy(alpha = 0.15f) else FDColors.SurfaceElevated)
    val borderColor by animateColorAsState(if (seleccionado) FDColors.Primary else FDColors.Border)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = texto,
                style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Normal),
                color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary
            )
            if (seleccionado) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = FDColors.Primary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TarjetaTipoMovimiento(
    titulo: String,
    descripcion: String,
    seleccionado: Boolean,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(if (seleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated)
    val borderColor by animateColorAsState(if (seleccionado) FDColors.Primary else FDColors.Border)

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(titulo, style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold), color = if (seleccionado) FDColors.Primary else FDColors.TextPrimary)
                if (seleccionado) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(FDColors.Primary))
                }
            }
            Text(descripcion, style = FDType.Caption.copy(fontSize = 9.5.sp), color = FDColors.TextTertiary)
        }
    }
}

@Composable
private fun FilaDetalleLiquidacion(
    etiqueta: String,
    valor: String,
    color: Color = FDColors.TextPrimary,
    esDestacado: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = etiqueta,
            style = FDType.BodySmall.copy(fontSize = if (esDestacado) 12.5.sp else 11.5.sp, fontWeight = if (esDestacado) FontWeight.Bold else FontWeight.Normal),
            color = if (esDestacado) FDColors.TextPrimary else FDColors.TextTertiary
        )
        Text(
            text = valor,
            style = FDType.Body.copy(fontSize = if (esDestacado) 13.5.sp else 12.sp, fontWeight = FontWeight.Bold),
            color = color
        )
    }
}
