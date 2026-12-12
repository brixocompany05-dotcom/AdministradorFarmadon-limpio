package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.ui.componentes.comun.CampoSelectorFechaPadre
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import java.text.SimpleDateFormat
import java.util.*

/**
 * Diálogo modal limpio estilo Apple 2026 para prorrogar la fecha de vencimiento
 * de una factura a crédito, con scroll interno y despeje automático sobre el teclado Viora.
 */
@Composable
fun DialogoProrrogarVencimiento(
    factura: FacturaCompra,
    estadoFactura: String? = null,
    procesando: Boolean = false,
    errorProrroga: String? = null,
    onDismiss: () -> Unit,
    onConfirmarProrroga: (nuevaFecha: String, motivo: String) -> Unit
) {
    val zona = ZonaComercial.horaria()
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
        timeZone = zona
        isLenient = false
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0

    fun hoyServidor(): Date = Date(HoraServidor.ahoraMs())

    fun hoyCero(): Calendar = Calendar.getInstance(zona).apply {
        time = hoyServidor()
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val esAnulada = estadoFactura.equals("ANULADA", ignoreCase = true) || estadoVisual == EstadoFacturaVisual.ANULADA
    val mensajeSinProrroga = when (estadoVisual) {
        EstadoFacturaVisual.ANULADA -> "Factura anulada, nada que prorrogar"
        EstadoFacturaVisual.CUBIERTA_POR_NC -> "Cubierta por nota de crédito, nada que prorrogar"
        EstadoFacturaVisual.CUBIERTA_POR_CREDITO -> "Cubierta por crédito, nada que prorrogar"
        EstadoFacturaVisual.PAGADA -> "Factura pagada, nada que prorrogar"
        EstadoFacturaVisual.CONTADO_VENCIDO -> "Factura al contado, sin plazo de prórroga"
        EstadoFacturaVisual.SIN_MONTO -> "Factura sin monto, nada que prorrogar"
        EstadoFacturaVisual.SIN_TOTAL_FIJO -> "Comprobante sin total fijo, sin plazo de prórroga"
        EstadoFacturaVisual.ABONO_PARCIAL,
        EstadoFacturaVisual.AJUSTE_PARCIAL,
        EstadoFacturaVisual.PENDIENTE,
        EstadoFacturaVisual.VENCIDA -> null
    }
    val sinProrrogaPosible = mensajeSinProrroga != null
    var fechaTexto by remember(factura.id) { mutableStateOf(factura.fechaVencimientoPago.ifBlank { sdf.format(hoyServidor()) }) }
    var motivoTexto by remember(factura.id) { mutableStateOf("") }
    var errorFecha by remember { mutableStateOf<String?>(null) }
    var mostrarSelectorFecha by remember { mutableStateOf(false) }

    val vencimientoActual: Date? = try {
        factura.fechaVencimientoPago.takeIf { it.isNotBlank() }?.let { sdf.parse(it) }
    } catch (_: Exception) {
        null
    }

    val fechaBaseInvalida = factura.fechaVencimientoPago.isNotBlank() && vencimientoActual == null

    fun sumarDias(dias: Int) {
        if (esAnulada || procesando || sinProrrogaPosible) return
        if (fechaBaseInvalida) {
            errorFecha = "No se puede prorrogar: la fecha actual no es legible (${factura.fechaVencimientoPago})."
            return
        }
        val baseDate = if (factura.fechaVencimientoPago.isNotBlank()) (vencimientoActual ?: hoyServidor()) else hoyServidor()
        val cal = Calendar.getInstance(zona).apply {
            time = baseDate
            add(Calendar.DAY_OF_YEAR, dias)
        }
        fechaTexto = sdf.format(cal.time)
        errorFecha = null
    }

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()
        ContenedorVentanaConTecladoViora(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .despejarTecladoViora()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { if (!procesando) onDismiss() }
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            val tecladoProrroga = LocalVioraKeyboardController.current
            val tecladoVioraActivo = UxPrefs.tecladoVioraEnPantallaFlow.collectAsState().value
            val tecladoVioraVisible = tecladoProrroga?.visible == true && tecladoVioraActivo

            val cerrarTecladoActual = {
                tecladoProrroga?.cerrar()
                keyboardController?.hide()
                focusManager.clearFocus(force = true)
            }

            BackHandler(enabled = true) {
                when {
                    tecladoVioraVisible || isKeyboardVisible -> cerrarTecladoActual()
                    !procesando -> onDismiss()
                }
            }

            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = if (FDColors.isDark) 0.dp else 18.dp,
                modifier = Modifier
                    .widthIn(max = 500.dp)
                    .fillMaxWidth(0.92f)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Cabecera fija
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 22.dp, end = 16.dp, top = 18.dp, bottom = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    (if (esAnulada) EstiloApple.rojo else EstiloApple.acento).copy(alpha = 0.12f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = if (esAnulada) EstiloApple.rojo else EstiloApple.acento,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (esAnulada) "Factura anulada" else "Prorrogar vencimiento",
                                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Factura ${factura.numeroFactura.ifBlank { "S/N" }}",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                color = EstiloApple.textoSecundario,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BotonGuiaDirecta(tutorialId = "compras_facturas_pagar")
                        Surface(
                            shape = CircleShape,
                            color = EstiloApple.fondoPista,
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .toqueApple(enabled = !procesando) {
                                    cerrarTecladoActual()
                                    onDismiss()
                                }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = FeatherIcons.X,
                                    contentDescription = "Cerrar",
                                    tint = EstiloApple.textoSecundario,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f), thickness = 0.5.dp)

                    // Cuerpo con scroll para despejar comodamente el teclado Viora
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (esAnulada) {
                            Surface(
                                color = EstiloApple.rojo.copy(alpha = 0.08f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Esta factura fue anulada en otra sesión.",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = EstiloApple.rojo
                                    )
                                    if (factura.motivoAnulacion.isNotBlank()) {
                                        Text(
                                            text = "Motivo: ${factura.motivoAnulacion}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                            color = EstiloApple.textoSecundario
                                        )
                                    }
                                    Text(
                                        text = "No se puede prorrogar un comprobante anulado.",
                                        style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                                        color = EstiloApple.textoSecundario
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Vencimiento actual:",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = EstiloApple.textoSecundario
                                )
                                Text(
                                    text = factura.fechaVencimientoPago.ifBlank { "Sin fecha fijada" },
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = FDColors.TextPrimary
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "AGREGAR PLAZO RÁPIDO",
                                    style = EstiloApple.tituloColumna
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf(7, 15, 30, 45).forEach { dias ->
                                        Surface(
                                            color = EstiloApple.fondoPista,
                                            shape = CircleShape,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .toqueApple(enabled = !procesando && !sinProrrogaPosible) { sumarDias(dias) }
                                        ) {
                                            Text(
                                                text = "+$dias días",
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = FDColors.TextPrimary,
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            CampoSelectorFechaPadre(
                                valor = fechaTexto,
                                etiqueta = "Nueva fecha de pago",
                                pista = "Toca para elegir en el calendario",
                                habilitado = !procesando && !esAnulada && !sinProrrogaPosible,
                                esError = errorFecha != null,
                                mensajeError = errorFecha,
                                onClick = {
                                    cerrarTecladoActual()
                                    mostrarSelectorFecha = true
                                },
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (mostrarSelectorFecha) {
                                DialogoFechaCompletaComprasPadre(
                                    fechaActual = fechaTexto.ifBlank { null },
                                    titulo = "Nueva fecha de vencimiento",
                                    soloFuturasOHoy = true,
                                    fechaMinima = factura.fechaVencimientoPago.ifBlank { null },
                                    onFechaSeleccionada = {
                                        fechaTexto = it
                                        errorFecha = null
                                    },
                                    onDismissRequest = { mostrarSelectorFecha = false }
                                )
                            }

                            CampoMotivoProrrogaApple(
                                valor = motivoTexto,
                                onValorChange = {
                                    motivoTexto = it
                                    errorFecha = null
                                },
                                habilitado = !procesando && !sinProrrogaPosible,
                                idCampo = "prorroga_motivo_${factura.id}",
                                alListo = cerrarTecladoActual
                            )

                            val errorAMostrar = errorFecha ?: errorProrroga
                            if (errorAMostrar != null) {
                                Text(
                                    text = errorAMostrar,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = EstiloApple.rojo
                                )
                            }

                            if (mensajeSinProrroga != null) {
                                Text(
                                    text = mensajeSinProrroga,
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                    color = EstiloApple.textoSecundario
                                )
                            }
                        }
                    }

                    // Pie fijo limpio
                    HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.55f), thickness = 0.5.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 22.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                cerrarTecladoActual()
                                onDismiss()
                            },
                            enabled = !procesando,
                            shape = CircleShape,
                            color = EstiloApple.fondoPista,
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Cancelar",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }

                        if (!esAnulada) {
                            val textoBoton = when {
                                procesando -> "Guardando…"
                                sinProrrogaPosible -> "No prorrogable"
                                else -> "Aplicar prórroga"
                            }
                            val habilitadoGuardar = !procesando && !sinProrrogaPosible
                            Button(
                                onClick = {
                                    if (!habilitadoGuardar) return@Button
                                    if (fechaBaseInvalida) {
                                        errorFecha = "No se puede prorrogar: la fecha actual no es legible (${factura.fechaVencimientoPago})."
                                        return@Button
                                    }
                                    val fTrim = fechaTexto.trim()
                                    if (fTrim.isBlank()) {
                                        errorFecha = "Elige la nueva fecha de pago antes de guardar."
                                        return@Button
                                    }
                                    if (!fTrim.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))) {
                                        errorFecha = "Fecha no válida. Usa DD/MM/AAAA."
                                        return@Button
                                    }
                                    val mTrim = motivoTexto.trim()
                                    if (mTrim.isBlank()) {
                                        errorFecha = "Indica un motivo breve para la prórroga."
                                        return@Button
                                    }
                                    try {
                                        val parsed = sdf.parse(fTrim)
                                        if (parsed == null) {
                                            errorFecha = "Formato no válido. Usa DD/MM/AAAA."
                                            return@Button
                                        }
                                        val nueva = Calendar.getInstance(zona).apply {
                                            time = parsed
                                            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                        }
                                        val hoy = hoyCero()
                                        val vencCero = vencimientoActual?.let {
                                            Calendar.getInstance(zona).apply {
                                                time = it
                                                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                            }
                                        }
                                        val vencCeroFuturo = vencCero?.takeIf { !it.before(hoy) }
                                        val minimo = vencCeroFuturo ?: hoy
                                        val usaVencimiento = vencCeroFuturo != null
                                        if (!nueva.after(minimo)) {
                                            errorFecha = if (usaVencimiento) {
                                                "La prórroga debe ser posterior al vencimiento actual (${factura.fechaVencimientoPago})."
                                            } else {
                                                "La prórroga debe ser una fecha futura (después de hoy)."
                                            }
                                            return@Button
                                        }
                                        cerrarTecladoActual()
                                        onConfirmarProrroga(sdf.format(parsed), mTrim)
                                    } catch (_: Exception) {
                                        errorFecha = "Fecha no válida."
                                    }
                                },
                                enabled = habilitadoGuardar,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EstiloApple.acento,
                                    contentColor = Color.White,
                                    disabledContainerColor = EstiloApple.fondoPista,
                                    disabledContentColor = EstiloApple.textoMuted
                                ),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(44.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (procesando) {
                                        CargaApple(size = 15.dp, strokeWidth = 2.dp)
                                    }
                                    Text(
                                        text = textoBoton,
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

@Composable
private fun CampoMotivoProrrogaApple(
    valor: String,
    onValorChange: (String) -> Unit,
    habilitado: Boolean,
    idCampo: String,
    alListo: () -> Unit
) {
    val estadoTexto = rememberTextoSincronizado(valor, onValorChange)
    val textoVisible = estadoTexto.value.text
    var enfocado by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .visibleSobreTeclado(78.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Motivo de la prórroga (obligatorio)",
            style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
            color = EstiloApple.textoSecundario
        )
        Surface(
            color = EstiloApple.fondoCampo,
            shape = RoundedCornerShape(EstiloApple.radioCampo),
            border = if (enfocado && habilitado) BorderStroke(1.5.dp, EstiloApple.acento) else null,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (textoVisible.isEmpty()) {
                        Text(
                            text = "Ej. acuerdo de crédito con proveedor",
                            style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    BasicTextFieldAutoAjustable(
                        value = estadoTexto.value,
                        onValueChange = { estadoTexto.onValueChange(it) },
                        enabled = habilitado,
                        singleLine = true,
                        textStyle = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary
                        ),
                        cursorBrush = SolidColor(EstiloApple.acento),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { alListo() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { enfocado = it.isFocused }
                            .vioraKeyboard(
                                idCampo = idCampo,
                                etiqueta = "Motivo de la prórroga",
                                valorActual = textoVisible,
                                modo = ModoTecladoViora.ALFANUMERICO,
                                habilitado = habilitado,
                                placeholder = "Ej. acuerdo de crédito con proveedor",
                                alListo = alListo,
                                cerrarAlListo = true,
                                alCambiarValor = { estadoTexto.onTextoDirecto(it) }
                            )
                    )
                }

                if (habilitado && textoVisible.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.fondoPista)
                            .clickable { estadoTexto.onTextoDirecto("") },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Limpiar motivo",
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }
    }
}
