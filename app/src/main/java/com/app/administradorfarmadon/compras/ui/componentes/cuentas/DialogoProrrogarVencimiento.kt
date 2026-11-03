package com.app.administradorfarmadon.compras.ui.componentes.cuentas

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario
import com.app.administradorfarmadon.compras.logica.EstadoFacturaVisual
import com.app.administradorfarmadon.compras.logica.clasificarEstadoVisualFactura
import com.app.administradorfarmadon.compras.ui.componentes.comun.CampoSelectorFechaPadre
import com.app.administradorfarmadon.compras.ui.componentes.comun.DialogoFechaCompletaComprasPadre
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.text.SimpleDateFormat
import java.util.*

/**
 * Diálogo modal para registrar una prórroga de fecha de vencimiento en una factura a crédito (R19, R23).
 *
 * @param factura Instancia de [FacturaCompra] sujeta a prórroga.
 * @param estadoFactura Estado opcional del comprobante.
 * @param procesando Indicador de guardado asíncrono en curso.
 * @param errorProrroga Mensaje de error desacoplado del flujo de prórroga (R19).
 * @param onDismiss Callback para cancelar o cerrar el diálogo.
 * @param onConfirmarProrroga Callback que emite la nueva fecha (DD/MM/AAAA) y el motivo obligatorio.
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
    val s = recordarMedidaAdaptativa()
    val zona = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()
    val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.US).apply {
        timeZone = zona
        isLenient = false
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0
    BackHandler(enabled = true) {
        when {
            isKeyboardVisible -> { keyboardController?.hide(); focusManager.clearFocus(force = true) }
            procesando -> { /* guardando: no se cierra a medias */ }
            else -> onDismiss()
        }
    }

    fun hoyServidor(): Date = Date(com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs())

    fun hoyCero(): Calendar = Calendar.getInstance(zona).apply {
        time = hoyServidor()
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }

    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val esAnulada = estadoFactura.equals("ANULADA", ignoreCase = true) || estadoVisual == EstadoFacturaVisual.ANULADA
    val mensajeSinProrroga = when (estadoVisual) {
        EstadoFacturaVisual.ANULADA -> "Factura anulada, nada que prorrogar"
        EstadoFacturaVisual.CUBIERTA_POR_NC -> "Cubierta por NC, nada que prorrogar"
        EstadoFacturaVisual.CUBIERTA_POR_CREDITO -> "Cubierta por crédito, nada que prorrogar"
        EstadoFacturaVisual.PAGADA -> "Factura pagada, nada que prorrogar"
        EstadoFacturaVisual.CONTADO_VENCIDO -> "Factura al contado, sin plazo de prórroga"
        EstadoFacturaVisual.SIN_MONTO -> "Factura sin monto, nada que prorrogar"
        EstadoFacturaVisual.ABONO_PARCIAL, EstadoFacturaVisual.PENDIENTE, EstadoFacturaVisual.VENCIDA -> null
    }
    val sinProrrogaPosible = mensajeSinProrroga != null
    var fechaTexto by remember(factura.id) { mutableStateOf(factura.fechaVencimientoPago.ifBlank { sdf.format(hoyServidor()) }) }
    var motivoTexto by remember(factura.id) { mutableStateOf("") }
    var errorFecha by remember { mutableStateOf<String?>(null) }
    var mostrarSelectorFecha by remember { mutableStateOf(false) }

    // Vencimiento vigente (referencia mínima de la prórroga): nunca se acepta una
    // fecha igual o ANTERIOR al vencimiento actual ni anterior a hoy.
    val vencimientoActual: Date? = try {
        factura.fechaVencimientoPago.takeIf { it.isNotBlank() }?.let { sdf.parse(it) }
    } catch (e: Exception) { null }

    val fechaBaseInvalida = factura.fechaVencimientoPago.isNotBlank() && vencimientoActual == null

    fun sumarDias(dias: Int) {
        if (esAnulada || procesando) return
        if (fechaBaseInvalida) {
            errorFecha = "No se puede prorrogar: la fecha de vencimiento actual no se puede leer (${factura.fechaVencimientoPago}). Corrige la fecha en Cuentas; no se inventa una fecha base."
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
        // Regla "Bloquear Teclado": este diálogo tampoco abre el teclado si está activada.
        AplicarBloqueoTecladoVentana()
        Box(
            modifier = Modifier.fillMaxSize()
                .background(FDColors.Background.copy(alpha = 0.6f))
                .windowInsetsPadding(WindowInsets.systemBars).imePadding()
                .padding(s.padCard),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(s.radiusCard),
                border = BorderStroke(s.borderWidth, FDColors.Border),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth(0.92f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(s.padCardLarge),
                    verticalArrangement = Arrangement.spacedBy(s.gapMedium)
                ) {
                    // Header quiet
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(s.xs)
                        ) {
                            Icon(Icons.Default.CalendarMonth, null, tint = if (esAnulada) FDColors.Error else FDColors.Primary, modifier = Modifier.size(s.iconSmall))
                            Column {
                                Text(
                                    text = if (esAnulada) "Factura anulada" else "Prorrogar vencimiento",
                                    style = FDType.Label.copy(fontWeight = FontWeight.Black, fontSize = s.textLabel.value.sp * 0.92f),
                                    color = if (esAnulada) FDColors.Error else FDColors.TextTertiary
                                )
                                Text(
                                    text = "Factura: ${factura.numeroFactura}",
                                    style = FDType.Heading3.copy(fontSize = s.textBody.value.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }

                        IconButton(onClick = { if (!procesando) onDismiss() }, enabled = !procesando) {
                            Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = FDColors.TextTertiary)
                        }
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = s.separatorH)

                    if (esAnulada) {
                        Surface(
                            color = FDColors.Error.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(s.radiusInput),
                            border = BorderStroke(s.borderWidth, FDColors.Error.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(s.padCard),
                                verticalArrangement = Arrangement.spacedBy(s.xs * 0.7f)
                            ) {
                                Text(
                                    "Esta factura fue anulada en otra sesión.",
                                    style = FDType.Body.copy(fontSize = s.textBody.value.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Error
                                )
                                if (factura.motivoAnulacion.isNotBlank()) {
                                    Text(
                                        "Motivo: ${factura.motivoAnulacion}",
                                        style = FDType.BodySmall.copy(fontSize = s.textBody.value.sp * 0.92f),
                                        color = FDColors.TextSecondary
                                    )
                                }
                                Text(
                                    "No se puede prorrogar.",
                                    style = FDType.BodySmall.copy(fontSize = s.textBody.value.sp * 0.92f),
                                    color = FDColors.TextSecondary
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Vencimiento actual: ${factura.fechaVencimientoPago.ifBlank { "Sin fecha fijada" }}",
                            style = FDType.BodySmall.copy(fontSize = s.textBody.value.sp * 0.92f),
                            color = FDColors.TextSecondary
                        )

                        // Botones Rápidos de Días — pills quiet
                        Column(verticalArrangement = Arrangement.spacedBy(s.xs * 0.6f)) {
                            Text("Agregar plazo rápido", style = FDType.Label.copy(fontSize = s.textLabel.value.sp * 0.82f, fontWeight = FontWeight.Bold), color = FDColors.TextTertiary)
                            Row(horizontalArrangement = Arrangement.spacedBy(s.xs)) {
                                listOf(7, 15, 30, 45).forEach { dias ->
                                    Surface(
                                        color = FDColors.TextPrimary.copy(alpha = 0.05f),
                                        shape = RoundedCornerShape(s.radiusChip),
                                        border = BorderStroke(s.borderWidth * 0.5f, FDColors.Border),
                                        modifier = Modifier.clickable { sumarDias(dias) }
                                    ) {
                                        Text(
                                            text = "+$dias días",
                                            style = FDType.Label.copy(fontSize = s.textLabel.value.sp * 0.92f, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary,
                                            modifier = Modifier.padding(horizontal = s.sm, vertical = s.xs * 0.6f)
                                        )
                                    }
                                }
                            }
                        }

                        // Selector Padre de Nueva Fecha
                        CampoSelectorFechaPadre(
                            valor = fechaTexto,
                            etiqueta = "Nueva fecha de pago",
                            pista = "Toca para elegir en el calendario",
                            habilitado = !procesando && !esAnulada && !sinProrrogaPosible,
                            esError = errorFecha != null,
                            mensajeError = errorFecha,
                            onClick = { mostrarSelectorFecha = true },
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

                        // Campo Motivo (obligatorio)
                        OutlinedTextField(
                            value = motivoTexto,
                            onValueChange = {
                                motivoTexto = it
                                errorFecha = null
                            },
                            label = { Text("Motivo de la prórroga (obligatorio)", fontSize = s.textLabel.value.sp * 0.92f) },
                            singleLine = true,
                            enabled = !procesando,
                            shape = RoundedCornerShape(s.radiusInput),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = FDColors.SurfaceElevated,
                                unfocusedContainerColor = FDColors.SurfaceElevated,
                                focusedBorderColor = FDColors.BorderFocus,
                                unfocusedBorderColor = FDColors.Border
                            ),
                            modifier = Modifier.fillMaxWidth().height(s.inputMinH)
                        )

                        val errorAMostrar = errorFecha ?: errorProrroga
                        if (errorAMostrar != null) {
                            Text(
                                text = errorAMostrar,
                                style = FDType.Label.copy(fontSize = s.textLabel.value.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Error
                            )
                        }

                        if (mensajeSinProrroga != null) {
                            Text(
                                text = mensajeSinProrroga.lowercase(),
                                style = FDType.Label.copy(fontSize = s.textLabel.value.sp * 0.92f, fontWeight = FontWeight.Bold),
                                color = FDColors.TextSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FDBotonSecundario(
                                texto = "CANCELAR",
                                onClick = onDismiss,
                                habilitado = !procesando,
                                modifier = Modifier.weight(1f)
                            )
                            val textoBoton = when {
                                procesando -> "GUARDANDO…"
                                mensajeSinProrroga != null -> mensajeSinProrroga.uppercase()
                                else -> "APLICAR PRÓRROGA"
                            }
                            FDBotonPrimario(
                                texto = textoBoton,
                                onClick = {
                                    if (esAnulada || procesando || sinProrrogaPosible) return@FDBotonPrimario
                                    if (fechaBaseInvalida) {
                                        errorFecha = "No se puede prorrogar: la fecha de vencimiento actual no se puede leer (${factura.fechaVencimientoPago}). Corrige la fecha en Cuentas; no se inventa una fecha base."
                                        return@FDBotonPrimario
                                    }
                                    val fTrim = fechaTexto.trim()
                                    if (fTrim.isBlank()) {
                                        errorFecha = "Elige la nueva fecha de pago antes de guardar."
                                        return@FDBotonPrimario
                                    }
                                    if (!fTrim.matches(Regex("\\d{2}/\\d{2}/\\d{4}"))) {
                                        errorFecha = "Fecha no válida. Usa día/mes/año."
                                        return@FDBotonPrimario
                                    }
                                    val mTrim = motivoTexto.trim()
                                    if (mTrim.isBlank()) {
                                        errorFecha = "Indica un motivo breve para la prórroga."
                                        return@FDBotonPrimario
                                    }
                                    try {
                                        val parsed = sdf.parse(fTrim)
                                        if (parsed == null) {
                                            errorFecha = "Formato no válido. Usa DD/MM/AAAA."
                                            return@FDBotonPrimario
                                        }
                                        // Una prórroga es postergar hacia ADELANTE: la nueva fecha
                                        // debe superar el MÁS ALTO entre el vencimiento vigente y hoy
                                        // (un vencimiento viejo no autoriza a guardar en el pasado).
                                        val nueva = Calendar.getInstance(zona).apply { time = parsed; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
                                        val hoy = hoyCero()
                                        val vencCero = vencimientoActual?.let {
                                             Calendar.getInstance(zona).apply { time = it; set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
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
                                            return@FDBotonPrimario
                                        }
                                        keyboardController?.hide(); focusManager.clearFocus()
                                        onConfirmarProrroga(sdf.format(parsed), mTrim)
                                    } catch (e: Exception) {
                                        errorFecha = "Fecha no válida."
                                    }
                                },
                                habilitado = !procesando && !sinProrrogaPosible,
                                cargando = procesando,
                                modifier = Modifier.weight(1.4f)
                            )
                        }
                    }
                }
            }
        }
    }
}
