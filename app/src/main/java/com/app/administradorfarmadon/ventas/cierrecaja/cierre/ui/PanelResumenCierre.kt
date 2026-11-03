package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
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
    modifier: Modifier = Modifier
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    val p = uiState.estadoCaja
    val ventasEfectivoNeto = p.ventasPorMetodo["EFECTIVO"] ?: 0.0
    val ventasEfectivoBruto = round((ventasEfectivoNeto + p.devolucionesEfectivo) * 100.0) / 100.0
    val total = uiState.totalContado
    val diff = total - p.efectivoEsperado
    val scrollState = rememberScrollState()

    val puedeCerrar = !uiState.procesandoAccion && total > 0.0

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        // Encabezado del Paso 2
        Text(
            text = "PASO 2",
            fontFamily = InterPremium,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.14.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Liquidación y cierre",
            fontFamily = InterPremium,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Revisa el resultado antes de cerrar el turno.",
            fontFamily = InterPremium,
            fontSize = 13.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )

        Spacer(Modifier.height(18.dp))

        // Contenido con scroll
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // TABLA RESUMEN FINANCIERO (summary dl)
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                FilaResumenApple(
                    titulo = "Efectivo contado",
                    valor = formatearMoneda(total),
                    resaltado = true
                )
                FilaResumenApple(
                    titulo = "Ventas en efectivo",
                    valor = formatearMoneda(ventasEfectivoBruto)
                )
                FilaResumenApple(
                    titulo = "Fondo de apertura",
                    valor = formatearMoneda(p.fondoInicial)
                )
                FilaResumenApple(
                    titulo = "Ingresos de caja",
                    valor = "+${formatearMoneda(p.ingresos)}",
                    accionTexto = "+ Registrar",
                    onAccionClick = onAbrirIngreso
                )
                FilaResumenApple(
                    titulo = "Egresos de caja",
                    valor = "−${formatearMoneda(p.retiros)}",
                    accionTexto = "− Registrar",
                    onAccionClick = onAbrirRetiro
                )
                if (p.devolucionesEfectivo > 0.0) {
                    FilaResumenApple(
                        titulo = "Devoluciones en efectivo",
                        valor = "−${formatearMoneda(p.devolucionesEfectivo)}"
                    )
                }
                FilaResumenApple(
                    titulo = "Esperado en gaveta",
                    valor = formatearMoneda(p.efectivoEsperado),
                    esTotal = true
                )
            }

            // NOTA DE CÁLCULO
            Text(
                text = "El esperado en gaveta es el fondo de apertura más las ventas en efectivo, más los ingresos y menos los egresos registrados en este turno.",
                fontFamily = InterPremium,
                fontSize = 12.sp,
                color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B),
                lineHeight = 16.sp
            )

            // BLOQUE DE DIFERENCIA (diff-block)
            Surface(
                color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "DIFERENCIA",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.14.sp,
                        color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
                    )

                    val textoDiferencia = when {
                        total == 0.0 -> "—"
                        abs(diff) < 0.01 -> formatearMoneda(0.0)
                        diff < 0 -> "−${formatearMoneda(abs(diff))}"
                        else -> "+${formatearMoneda(diff)}"
                    }

                    val colorDiferencia = when {
                        total == 0.0 -> if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                        abs(diff) < 0.01 -> if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759)
                        diff < 0 -> if (FDColors.isDark) Color(0xFFFF453A) else Color(0xFFFF3B30)
                        else -> if (FDColors.isDark) Color(0xFFFF9F0A) else Color(0xFFFF9500)
                    }

                    val estadoDiferencia = when {
                        total == 0.0 -> "Aún no hay conteo registrado en gaveta"
                        abs(diff) < 0.01 -> "El conteo coincide con lo esperado"
                        diff < 0 -> "Faltan ${formatearMoneda(abs(diff))} respecto a lo esperado"
                        else -> "Sobran ${formatearMoneda(diff)} respecto a lo esperado"
                    }

                    Text(
                        text = textoDiferencia,
                        fontFamily = InterPremium,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.4).sp,
                        color = colorDiferencia
                    )

                    Text(
                        text = estadoDiferencia,
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                    )
                }
            }

            // CAMPO DE OBSERVACIONES
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Observaciones",
                    fontFamily = InterPremium,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )

                OutlinedTextField(
                    value = observacionesTexto,
                    onValueChange = onObservacionesChange,
                    placeholder = {
                        Text(
                            "Ej.: faltó vuelto, se reportó al encargado.",
                            fontFamily = InterPremium,
                            fontSize = 13.5.sp,
                            color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                        )
                    },
                    minLines = 3,
                    maxLines = 4,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        unfocusedContainerColor = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                        focusedBorderColor = Color(0xFF0071E3),
                        unfocusedBorderColor = if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFD2D2D7),
                        focusedTextColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                        unfocusedTextColor = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Opcional. Se guarda en el historial del turno.",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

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
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(16.dp),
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
 * Fila tabular individual del resumen de liquidación estilo Apple
 */
@Composable
private fun FilaResumenApple(
    titulo: String,
    valor: String,
    resaltado: Boolean = false,
    esTotal: Boolean = false,
    accionTexto: String? = null,
    onAccionClick: (() -> Unit)? = null
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = if (esTotal) 10.dp else 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = titulo,
                    fontFamily = InterPremium,
                    fontSize = if (esTotal) 14.sp else 13.5.sp,
                    fontWeight = if (esTotal) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (esTotal) {
                        if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    } else {
                        if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                    }
                )

                if (accionTexto != null && onAccionClick != null) {
                    Text(
                        text = accionTexto,
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFF0071E3),
                        modifier = Modifier
                            .clickable(onClick = onAccionClick)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = valor,
                fontFamily = InterPremium,
                fontSize = if (esTotal) 15.sp else 14.sp,
                fontWeight = if (esTotal || resaltado) FontWeight.SemiBold else FontWeight.Medium,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )
        }

        HorizontalDivider(
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE8E8ED),
            thickness = 0.5.dp
        )
    }
}
