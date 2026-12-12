package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.ArrowDownLeft
import compose.icons.feathericons.ArrowUpRight
import compose.icons.feathericons.Check
import compose.icons.feathericons.X
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Diálogo moderno Apple + Material 3 Expressive para registrar o editar un **Ingreso** (verde)
 * o un **Egreso** (ámbar) en tablet horizontal:
 * - Diseño en 2 columnas sin scroll innecesario (Monto a la izquierda, Motivo a la derecha).
 * - Al editar, el botón principal permanece apagado hasta que exista un cambio real.
 * - Detector inteligente de posibles duplicados en el mismo turno.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogoMovimientoCaja(
    tipoInicial: String = MovimientoCaja.TIPO_INGRESO,
    montoInicial: Double? = null,
    motivoInicial: String = "",
    observacionInicial: String = "",
    movimientoEditandoId: String? = null,
    movimientos: List<MovimientoCaja> = emptyList(),
    totalIngresos: Double = 0.0,
    totalRetiros: Double = 0.0,
    efectivoDisponible: Double? = null,
    simboloMoneda: String = "S/",
    procesando: Boolean = false,
    error: String? = null,
    onDismiss: () -> Unit,
    onConfirmarConObservacion: (monto: Double, motivo: String, observacion: String, tipo: String) -> Unit
) {
    val esEdicion = !movimientoEditandoId.isNullOrBlank()
    val esIngreso = tipoInicial != MovimientoCaja.TIPO_RETIRO
    val tipoFijo = if (esIngreso) MovimientoCaja.TIPO_INGRESO else MovimientoCaja.TIPO_RETIRO
    val motivosDisponibles = remember(esIngreso) {
        if (esIngreso) CatalogoMotivosCaja.MOTIVOS_INGRESO else CatalogoMotivosCaja.MOTIVOS_EGRESO
    }

    var montoTexto by remember(montoInicial, tipoFijo, movimientoEditandoId) {
        mutableStateOf(
            montoInicial?.takeIf { it > 0.0 }?.let {
                String.format(Locale.US, "%.2f", it)
            } ?: ""
        )
    }
    var motivoSeleccionado by remember(tipoFijo, motivoInicial, movimientoEditandoId) {
        mutableStateOf(motivoInicial)
    }
    var motivoPersonalizado by remember(tipoFijo, observacionInicial, movimientoEditandoId) {
        mutableStateOf(observacionInicial)
    }
    var confirmacionDuplicado by remember(tipoFijo, montoTexto, motivoSeleccionado) { mutableStateOf(false) }

    val montoParsed = MontoFormateador.normalizarMontoEstricto(montoTexto)
    val montoValido = montoParsed != null && montoParsed > 0.0
    val excedeDisponible = !esIngreso && efectivoDisponible != null && montoParsed != null && montoParsed > efectivoDisponible + 0.009
    val esOtro = motivoSeleccionado.trim().startsWith("Otro", ignoreCase = true)
    val motivoPersonalizadoOk = !esOtro || motivoPersonalizado.trim().length >= 4

    // En modo edición, solo habilitar guardar si realmente cambió algún campo.
    val huboCambios = !esEdicion || (
        (montoParsed != null && abs(montoParsed - (montoInicial ?: 0.0)) >= 0.01) ||
            motivoSeleccionado.trim() != motivoInicial.trim() ||
            motivoPersonalizado.trim() != observacionInicial.trim()
        )

    // Detector inteligente de posibles duplicados en este mismo turno
    val posibleDuplicado = remember(movimientos, tipoFijo, montoParsed, motivoSeleccionado, movimientoEditandoId) {
        if (montoParsed == null || montoParsed <= 0.0) {
            null
        } else {
            movimientos.firstOrNull { mov ->
                val noEsElMismo = movimientoEditandoId.isNullOrBlank() || mov.id != movimientoEditandoId
                val mismoTipo = mov.tipo == tipoFijo
                val mismoMonto = abs(abs(mov.monto) - montoParsed) < 0.01
                val mismoMotivo = motivoSeleccionado.isNotBlank() &&
                    mov.motivo.trim().equals(motivoSeleccionado.trim(), ignoreCase = true)
                noEsElMismo && mismoTipo && (mismoMonto || (mismoMotivo && abs(abs(mov.monto) - montoParsed) < 1.0))
            }
        }
    }

    val colorTema = if (esIngreso) {
        if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF1F9D4C)
    } else {
        if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFD97706)
    }
    val fondoSuave = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val textoPrincipal = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
    val textoSecundario = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
    val divisorColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED)

    val puedeGuardar = !procesando &&
        montoValido &&
        !excedeDisponible &&
        motivoSeleccionado.isNotBlank() &&
        motivoPersonalizadoOk &&
        (posibleDuplicado == null || confirmacionDuplicado) &&
        huboCambios

    Dialog(
        onDismissRequest = { if (!procesando) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                shadowElevation = 18.dp,
                border = BorderStroke(0.5.dp, divisorColor),
                modifier = Modifier
                    .widthIn(max = 780.dp)
                    .fillMaxWidth(0.94f)
                    .heightIn(max = 680.dp)
                    .padding(16.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Cabecera limpia estilo Apple Sheet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(13.dp))
                                    .background(colorTema.copy(alpha = 0.13f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (esIngreso) FeatherIcons.ArrowDownLeft else FeatherIcons.ArrowUpRight,
                                    contentDescription = null,
                                    tint = colorTema,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = if (esEdicion) {
                                        if (esIngreso) "Editar ingreso" else "Editar egreso"
                                    } else {
                                        if (esIngreso) "Anotar ingreso" else "Anotar egreso"
                                    },
                                    fontFamily = InterPremium,
                                    fontSize = 19.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textoPrincipal
                                )
                                Text(
                                    text = if (esIngreso) "Dinero que entra a la gaveta" else "Dinero que sale de la gaveta",
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    color = textoSecundario
                                )
                            }
                        }

                        Surface(
                            onClick = { if (!procesando) onDismiss() },
                            enabled = !procesando,
                            shape = CircleShape,
                            color = fondoSuave,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    FeatherIcons.X,
                                    contentDescription = "Cerrar",
                                    modifier = Modifier.size(16.dp),
                                    tint = textoPrincipal
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = divisorColor, thickness = 0.5.dp)

                    // Cuerpo horizontal en 2 columnas
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 24.dp, vertical = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(22.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // COLUMNA IZQUIERDA (41%): Monto grande + Atajos táctiles
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colorTema.copy(alpha = if (FDColors.isDark) 0.12f else 0.07f),
                            modifier = Modifier.weight(0.41f)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = if (esIngreso) "MONTO QUE ENTRA" else "MONTO QUE SALE",
                                    fontFamily = InterPremium,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp,
                                    color = colorTema
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White)
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .vioraKeyboard(
                                            idCampo = "mov_monto_$tipoFijo",
                                            etiqueta = if (esIngreso) "Monto de ingreso" else "Monto de egreso",
                                            valorActual = montoTexto,
                                            modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                            placeholder = "0.00",
                                            alCambiarValor = { montoTexto = it }
                                        )
                                ) {
                                    Text(
                                        text = simboloMoneda,
                                        fontFamily = InterPremium,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorTema
                                    )
                                    Text(
                                        text = montoTexto.ifBlank { "0.00" },
                                        fontFamily = InterPremium,
                                        fontSize = 32.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (montoTexto.isBlank()) {
                                            if (FDColors.isDark) Color(0xFF52525B) else Color(0xFFC7C7CC)
                                        } else {
                                            textoPrincipal
                                        },
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }

                                // Píldoras rápidas en grilla 2x2
                                listOf(10, 20, 50, 100).chunked(2).forEach { par ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        par.forEach { rapido ->
                                            val rapidoStr = "$rapido.00"
                                            val sel = montoTexto == rapidoStr || montoTexto == "$rapido"
                                            Surface(
                                                onClick = { montoTexto = rapidoStr },
                                                enabled = !procesando,
                                                shape = CircleShape,
                                                color = if (sel) colorTema else (if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text(
                                                    text = "$simboloMoneda $rapido",
                                                    fontFamily = InterPremium,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (sel) Color.White else textoPrincipal,
                                                    textAlign = TextAlign.Center,
                                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                                    modifier = Modifier.padding(vertical = 10.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (!esIngreso && efectivoDisponible != null) {
                                    Text(
                                        text = "Disponible en gaveta: $simboloMoneda ${String.format(Locale.US, "%.2f", efectivoDisponible)}",
                                        fontFamily = InterPremium,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (excedeDisponible) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (excedeDisponible) Color(0xFFD97706) else textoSecundario,
                                        style = TextStyle(fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                        }

                        // COLUMNA DERECHA (59%): Motivos en píldoras M3E completas (sin cortar texto) + detalle + alerta
                        Column(
                            modifier = Modifier.weight(0.59f),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = if (esIngreso) "¿Por qué entra este dinero?" else "¿En qué se usó este dinero?",
                                fontFamily = InterPremium,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = textoPrincipal
                            )

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                motivosDisponibles.forEach { mot ->
                                    val sel = motivoSeleccionado == mot
                                    Surface(
                                        onClick = { motivoSeleccionado = mot },
                                        enabled = !procesando,
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (sel) colorTema else fondoSuave
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            if (sel) {
                                                Icon(
                                                    FeatherIcons.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                            Text(
                                                text = mot,
                                                fontFamily = InterPremium,
                                                fontSize = 12.sp,
                                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                                color = if (sel) Color.White else textoPrincipal
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(visible = motivoSeleccionado.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = fondoSuave,
                                    border = if (esOtro && !motivoPersonalizadoOk) {
                                        BorderStroke(1.dp, colorTema.copy(alpha = 0.6f))
                                    } else {
                                        null
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { }
                                        .vioraKeyboard(
                                            idCampo = "mov_obs_$tipoFijo",
                                            etiqueta = if (esOtro) "Escribe el motivo" else "Detalle adicional (opcional)",
                                            valorActual = motivoPersonalizado,
                                            modo = ModoTecladoViora.ALFANUMERICO,
                                            placeholder = if (esOtro) "Ej. Compra de bolsas o cambio de billete..." else "Opcional...",
                                            alCambiarValor = { motivoPersonalizado = it }
                                        )
                                ) {
                                    Text(
                                        text = motivoPersonalizado.ifBlank {
                                            if (esOtro) "Toca aquí para escribir el motivo..." else "Agregar detalle (opcional)..."
                                        },
                                        fontFamily = InterPremium,
                                        fontSize = 13.sp,
                                        color = if (motivoPersonalizado.isBlank()) textoSecundario else textoPrincipal,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                    )
                                }
                            }

                            // Detector inteligente de duplicado en este turno
                            if (posibleDuplicado != null) {
                                val fmtHora = remember { SimpleDateFormat("hh:mm a", Locale.getDefault()) }
                                val horaTxt = if (posibleDuplicado.fechaMs > 0L) fmtHora.format(Date(posibleDuplicado.fechaMs)) else ""
                                val etiquetaAccion = if (esIngreso) "ingreso" else "egreso"
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color(0xFFFF9500).copy(alpha = 0.11f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                FeatherIcons.AlertTriangle,
                                                contentDescription = null,
                                                tint = Color(0xFFD97706),
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Ya anotaste un $etiquetaAccion parecido en este turno",
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (FDColors.isDark) Color(0xFFFFB340) else Color(0xFF92400E)
                                            )
                                        }
                                        Text(
                                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", posibleDuplicado.monto)} · ${posibleDuplicado.motivo}" +
                                                if (horaTxt.isNotBlank()) " ($horaTxt)" else "",
                                            fontFamily = InterPremium,
                                            fontSize = 12.sp,
                                            color = if (FDColors.isDark) Color(0xFFFFD68A) else Color(0xFF78350F)
                                        )
                                        Surface(
                                            onClick = { confirmacionDuplicado = !confirmacionDuplicado },
                                            shape = CircleShape,
                                            color = if (confirmacionDuplicado) Color(0xFF34C759) else (if (FDColors.isDark) Color(0xFF2C2C2E) else Color.White)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                            ) {
                                                if (confirmacionDuplicado) {
                                                    Icon(FeatherIcons.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                                }
                                                Text(
                                                    text = if (confirmacionDuplicado) "Confirmado: es otro diferente" else "Sí, es otro diferente",
                                                    fontFamily = InterPremium,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (confirmacionDuplicado) Color.White else Color(0xFF92400E)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Reservado limpio en columna derecha (sin mensajes de error que muevan los chips)
                        }
                    }

                    // Aviso compacto en el pie (sin mover chips ni estirar el diseño superior)
                    if (excedeDisponible && efectivoDisponible != null && montoParsed != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFF9500).copy(alpha = 0.11f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = if (efectivoDisponible <= 0.009) {
                                    "No hay efectivo en gaveta todavía. Si pusiste dinero de tu bolsillo o caja chica, anótalo primero como Ingreso."
                                } else {
                                    "En gaveta solo hay $simboloMoneda ${String.format(Locale.US, "%.2f", efectivoDisponible)}. No puedes retirar más efectivo del que hay."
                                },
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                color = if (FDColors.isDark) Color(0xFFFFB340) else Color(0xFF92400E),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    } else if (!error.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFFF3B30).copy(alpha = 0.10f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp)
                                .padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = error
                                    .removePrefix("Atención requerida: ")
                                    .removeSuffix(" Operación denegada. Revisa los datos e intenta nuevamente."),
                                fontFamily = InterPremium,
                                fontSize = 12.sp,
                                color = Color(0xFFFF3B30),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = divisorColor, thickness = 0.5.dp)

                    // Pie de acción limpio estilo Apple / M3E
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = { if (!procesando) onDismiss() },
                            enabled = !procesando,
                            shape = CircleShape,
                            color = fondoSuave,
                            modifier = Modifier.height(46.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 20.dp)
                            ) {
                                Text(
                                    text = "Cancelar",
                                    fontFamily = InterPremium,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = textoPrincipal
                                )
                            }
                        }

                        Button(
                            onClick = {
                                val monto = MontoFormateador.normalizarMontoEstricto(montoTexto) ?: 0.0
                                onConfirmarConObservacion(monto, motivoSeleccionado, motivoPersonalizado.trim(), tipoFijo)
                            },
                            enabled = puedeGuardar,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colorTema,
                                contentColor = Color.White,
                                disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                                disabledContentColor = textoSecundario
                            ),
                            modifier = Modifier.height(46.dp)
                        ) {
                            if (procesando) {
                                CargaApple(size = 18.dp, strokeWidth = 2.dp, color = Color.White)
                            } else {
                                val montoBtn = montoParsed?.let { " $simboloMoneda ${String.format(Locale.US, "%.2f", it)}" }.orEmpty()
                                val textoBoton = when {
                                    esEdicion && !huboCambios -> "Sin cambios"
                                    !montoValido -> "Ingresa un monto"
                                    excedeDisponible -> "Saldo insuficiente"
                                    motivoSeleccionado.isBlank() -> "Elige un motivo"
                                    !motivoPersonalizadoOk -> "Escribe el motivo"
                                    posibleDuplicado != null && !confirmacionDuplicado -> "Confirma arriba si es otro"
                                    esEdicion -> "Guardar cambios$montoBtn"
                                    esIngreso -> "Guardar ingreso$montoBtn"
                                    else -> "Guardar egreso$montoBtn"
                                }
                                Text(
                                    text = textoBoton,
                                    fontFamily = InterPremium,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    style = TextStyle(fontFeatureSettings = "tnum"),
                                    modifier = Modifier.padding(horizontal = 8.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
