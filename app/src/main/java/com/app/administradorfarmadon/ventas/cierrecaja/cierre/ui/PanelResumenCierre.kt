package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.cierrecaja.logica.ReglaArqueoCierre
import compose.icons.FeatherIcons
import compose.icons.feathericons.Edit2
import compose.icons.feathericons.Trash2
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Panel de liquidación y cierre definitivo (Paso 2).
 * Fiel al diseño de Apple Human Interface Guidelines:
 * - Resumen financiero limpio con separadores hairline de 0.5dp
 * - Bloque destacado de Diferencia con estado explicativo
 * - Campo de observaciones ergonómico
 * - Barra inferior con Total Contado y botón azul Apple "Cerrar turno"
 */
@Composable
fun PanelResumenCierre(
    uiState: CierreCajaUiState,
    simboloMoneda: String = "S/",
    observacionesTexto: String,
    onObservacionesChange: (String) -> Unit,
    onConfirmarCierre: () -> Unit,
    onAbrirIngreso: () -> Unit = {},
    onAbrirRetiro: () -> Unit = {},
    onDeclararEgresoFaltante: (Double) -> Unit = {},
    onEditarMovimiento: (com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja) -> Unit = {},
    onEliminarMovimiento: (com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja) -> Unit = {},
    modifier: Modifier = Modifier
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val p = uiState.estadoCaja
    val ventasEfectivoNeto = p.ventasPorMetodo["EFECTIVO"] ?: 0.0
    val ventasEfectivoBruto = round((ventasEfectivoNeto + p.devolucionesEfectivo) * 100.0) / 100.0
    val total = uiState.totalContado
    val diff = total - p.efectivoEsperado
    val esperado = p.efectivoEsperado

    // Cerrar con la gaveta vacía es un conteo válido: el turno puede haber
    // abierto sin fondo y no haber vendido nada. El diálogo de confirmación
    // muestra la diferencia real antes de cerrar, así que cero no se bloquea.
    val puedeCerrar = !uiState.procesandoAccion
    val hayConteo = total > 0.0
    val falta = diff < -ReglaArqueoCierre.UMBRAL_ESPERADO && (hayConteo || esperado > ReglaArqueoCierre.UMBRAL_ESPERADO)
    val sobra = diff > ReglaArqueoCierre.UMBRAL_ESPERADO
    val cuadra = !falta && !sobra && (hayConteo || esperado <= ReglaArqueoCierre.UMBRAL_ESPERADO)
    val colorDiff = when {
        cuadra -> if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
        falta -> if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
        sobra -> if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
        else -> if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        // Encabezado limpio
        Text(
            text = if (cuadra) "Todo listo para cerrar" else "Revisa la diferencia",
            fontFamily = InterPremium,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.4).sp,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )

        Spacer(Modifier.height(14.dp))

        // Tarjeta única limpia: Esperado vs Contado + Estado
        Surface(
            color = if (cuadra) colorDiff.copy(alpha = 0.08f) else if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
            shape = RoundedCornerShape(18.dp),
            border = if (cuadra) BorderStroke(1.dp, colorDiff.copy(alpha = 0.35f)) else null,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ESPERADO",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                        )
                        Text(
                            text = formatearMoneda(esperado),
                            fontFamily = InterPremium,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                    }
                    Surface(shape = CircleShape, color = colorDiff) {
                        Text(
                            text = when {
                                falta -> "Faltan ${formatearMoneda(abs(diff))}"
                                sobra -> "Sobran ${formatearMoneda(diff)}"
                                else -> "✓ Caja cuadrada"
                            },
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "CONTADO",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                        )
                        Text(
                            text = formatearMoneda(total),
                            fontFamily = InterPremium,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Fiado del turno, en su propio renglón económico: lo fiaron hoy es
        // por cobrar (nunca efectivo); lo abonado hoy sí entró a caja.
        if (p.fiadoOtorgado > 0.0 || p.totalAbonosCobrados > 0.0) {
            Surface(
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (p.fiadoOtorgado > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Fiado otorgado hoy (por cobrar)",
                                fontFamily = InterPremium,
                                fontSize = 13.sp,
                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                            )
                            Text(
                                text = formatearMoneda(p.fiadoOtorgado),
                                fontFamily = InterPremium,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                            )
                        }
                        Text(
                            text = "Vendido a crédito: no entró efectivo hoy y no suma al esperado. Se cobra después como abono.",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                        )
                    }
                    if (p.totalAbonosCobrados > 0.0) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Abonos de fiados cobrados hoy",
                                fontFamily = InterPremium,
                                fontSize = 13.sp,
                                color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                            )
                            Text(
                                text = formatearMoneda(p.totalAbonosCobrados),
                                fontFamily = InterPremium,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                            )
                        }
                        Text(
                            text = "Ya entró a caja: el efectivo suma al esperado de arriba; lo digital, a su método. No son ventas nuevas.",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // Botones discretos para anotar ingreso o egreso en cualquier momento
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                onClick = onAbrirIngreso,
                shape = CircleShape,
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                border = BorderStroke(0.6.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "+ Anotar ingreso",
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF248A3D),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
            Surface(
                onClick = {
                    if (falta) onDeclararEgresoFaltante(abs(diff)) else onAbrirRetiro()
                },
                shape = CircleShape,
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                border = BorderStroke(0.6.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)),
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "− Anotar egreso",
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFC25E00),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(vertical = 10.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))

        // Observación corta en una línea
        val estadoObs = rememberTextoSincronizado(observacionesTexto, onObservacionesChange)
        OutlinedCajaTextoAutoAjustable(
            value = estadoObs.value,
            onValueChange = { estadoObs.onValueChange(it) },
            placeholder = "Nota del turno (opcional)",
            textStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = InterPremium,
                fontSize = 13.5.sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            ),
            placeholderStyle = androidx.compose.ui.text.TextStyle(
                fontFamily = InterPremium,
                fontSize = 13.sp
            ),
            placeholderColor = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B),
            cursorColor = Color(0xFF0071E3),
            containerColor = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
            focusedBorderColor = Color(0xFF0071E3),
            unfocusedBorderColor = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7),
            shape = RoundedCornerShape(12.dp),
            minHeight = 46.dp,
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            campoModifier = Modifier.vioraKeyboard(
                idCampo = "cierre_caja_nota_turno",
                etiqueta = "Nota del turno",
                valorActual = estadoObs.value.text,
                modo = ModoTecladoViora.ALFANUMERICO,
                placeholder = "Nota del turno (opcional)",
                alCambiarValor = { estadoObs.onTextoDirecto(it) }
            )
        )

        Spacer(Modifier.height(12.dp))

        // Lista limpia de ingresos y egresos registrados en este turno
        val movsManuales = remember(uiState.movimientos) {
            uiState.movimientos.filter {
                it.tipo == com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja.TIPO_INGRESO ||
                    it.tipo == com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja.TIPO_RETIRO
            }.sortedByDescending { it.fechaMs }
        }
        val fmtHora = remember { java.text.SimpleDateFormat("hh:mm a", Locale.getDefault()) }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (movsManuales.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Sin ingresos ni egresos en este turno",
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF8E8E93)
                    )
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    Text(
                        text = "MOVIMIENTOS DEL TURNO (${movsManuales.size})",
                        fontFamily = InterPremium,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    androidx.compose.foundation.lazy.LazyColumn(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(movsManuales.size, key = { idx -> movsManuales[idx].id.ifBlank { "$idx" } }) { idx ->
                            val mov = movsManuales[idx]
                            val esIng = mov.tipo == com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja.TIPO_INGRESO
                            val esAbonoFiado = mov.metodoNombre == CuentaCorrienteContrato.NOMBRE_VISIBLE
                            val colorMov = if (esIng) {
                                if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF248A3D)
                            } else {
                                if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFD97706)
                            }
                            val horaStr = if (mov.fechaMs > 0L) fmtHora.format(java.util.Date(mov.fechaMs)) else ""

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .background(colorMov.copy(alpha = 0.14f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (esIng) Icons.Default.ArrowDownward else Icons.Default.ArrowUpward,
                                            contentDescription = null,
                                            tint = colorMov,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = mov.motivo.ifBlank { if (esIng) "Ingreso" else "Egreso" },
                                            fontFamily = InterPremium,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                        if (horaStr.isNotBlank()) {
                                            Text(
                                                text = horaStr,
                                                fontFamily = InterPremium,
                                                fontSize = 11.sp,
                                                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                val confirmandoBorrarState = remember(mov.id) { androidx.compose.runtime.mutableStateOf(false) }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${if (esIng) "+" else "−"} ${formatearMoneda(kotlin.math.abs(mov.monto))}",
                                        fontFamily = InterPremium,
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = colorMov,
                                        style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                                    )
                                    Surface(
                                        onClick = { if (!esAbonoFiado) onEditarMovimiento(mov) },
                                        enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                        shape = CircleShape,
                                        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = compose.icons.FeatherIcons.Edit2,
                                                contentDescription = "Editar",
                                                tint = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                    if (confirmandoBorrarState.value) {
                                        Surface(
                                            onClick = {
                                                if (!esAbonoFiado) {
                                                    confirmandoBorrarState.value = false
                                                    onEliminarMovimiento(mov)
                                                }
                                            },
                                            enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                            shape = CircleShape,
                                            color = Color(0xFFFF3B30)
                                        ) {
                                            Text(
                                                text = "Borrar",
                                                fontFamily = InterPremium,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    } else {
                                        Surface(
                                            onClick = { if (!esAbonoFiado) confirmandoBorrarState.value = true },
                                            enabled = !uiState.procesandoAccion && !esAbonoFiado,
                                            shape = CircleShape,
                                            color = Color(0xFFFF3B30).copy(alpha = 0.12f),
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = compose.icons.FeatherIcons.Trash2,
                                                    contentDescription = "Borrar",
                                                    tint = Color(0xFFFF3B30),
                                                    modifier = Modifier.size(13.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (idx < movsManuales.lastIndex) {
                                HorizontalDivider(
                                    color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
                                    thickness = 0.5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        // BARRA INFERIOR DE ACCIÓN (actionbar)
        HorizontalDivider(
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
            thickness = 0.5.dp
        )
        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "TOTAL CONTADO",
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.12.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                )
                Text(
                    text = formatearMoneda(total),
                    fontFamily = InterPremium,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.4).sp,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )
            }

            Button(
                onClick = onConfirmarCierre,
                enabled = puedeCerrar,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0071E3),
                    disabledContainerColor = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                    contentColor = Color.White,
                    disabledContentColor = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                ),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                modifier = Modifier.height(46.dp)
            ) {
                if (uiState.procesandoAccion) {
                    CargaApple(
                        color = Color.White,
                        size = 16.dp,
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Cerrando...",
                        fontFamily = InterPremium,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Cerrar turno",
                        fontFamily = InterPremium,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta visual de movimiento de caja: la dirección se ve en
 * la flecha y el tinte, sin leer el signo.
 *
 * @param esIngreso true entra a caja, false sale de caja.
 * @param valor monto acumulado del turno.
 */
@Composable
private fun TarjetaMovimientoApple(
    esIngreso: Boolean,
    valor: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tinte = if (esIngreso) {
        if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
    } else {
        if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
    }
    val fondo = if (esIngreso) {
        if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9)
    } else {
        if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF9E6)
    }
    Surface(
        onClick = onClick,
        interactionSource = remember { MutableInteractionSource() },
        shape = RoundedCornerShape(18.dp),
        color = fondo,
        modifier = modifier.height(58.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = tinte,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (esIngreso) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = if (esIngreso) "INGRESO" else "EGRESO",
                    fontFamily = InterPremium,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.1.sp,
                    color = tinte
                )
                Text(
                    text = valor,
                    fontFamily = InterPremium,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                    maxLines = 1
                )
            }
        }
    }
}
