package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.logica.CalculadoraArqueoPos
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import java.util.Locale

/**
 * Panel interactivo para el conteo físico de gaveta (Paso 1).
 * Implementa fielmente el diseño Apple Human Interface Guidelines:
 * - Tipografía Inter/SF Pro con tracking fino
 * - Tarjetas de denominación en grid de 2 columnas con bordes de 0.5dp
 * - Stepper auténtico en pastilla blanca redondeada (CircleShape)
 * - Agrupación clara entre Billetes y Monedas
 */
@Composable
fun PanelArqueoDenominaciones(
    uiState: CierreCajaUiState,
    simboloMoneda: String = "S/",
    onActualizarDenominacion: (String, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val scrollState = rememberScrollState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        // Encabezado del Paso 1
        Text(
            text = "PASO 1",
            fontFamily = InterPremium,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.14.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Conteo de gaveta",
            fontFamily = InterPremium,
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = (-0.4).sp,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
        )
        Spacer(Modifier.height(3.dp))
        Text(
            text = "Escribe la cantidad de cada billete y moneda. El subtotal y el total se calculan solos.",
            fontFamily = InterPremium,
            fontSize = 13.sp,
            color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73),
            lineHeight = 17.sp
        )

        Spacer(Modifier.height(18.dp))

        // Contenido con scroll vertical suave
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // GRUPO: BILLETES
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "BILLETES",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.12.sp,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF424245)
                )

                CalculadoraArqueoPos.DENOMINACIONES_BILLETES.chunked(2).forEach { fila ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        fila.forEach { denom ->
                            val cant = uiState.conteoDenominaciones[denom] ?: 0
                            TarjetaDenominacionApple(
                                denominacion = denom,
                                cantidad = cant,
                                simboloMoneda = simboloMoneda,
                                esMoneda = false,
                                enabled = !uiState.procesandoAccion,
                                onCantidadChange = { nuevaCant -> onActualizarDenominacion(denom, nuevaCant) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (fila.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // GRUPO: MONEDAS
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "MONEDAS",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.12.sp,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF424245)
                )

                CalculadoraArqueoPos.DENOMINACIONES_MONEDAS.chunked(2).forEach { fila ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        fila.forEach { denom ->
                            val cant = uiState.conteoDenominaciones[denom] ?: 0
                            TarjetaDenominacionApple(
                                denominacion = denom,
                                cantidad = cant,
                                simboloMoneda = simboloMoneda,
                                esMoneda = true,
                                enabled = !uiState.procesandoAccion,
                                onCantidadChange = { nuevaCant -> onActualizarDenominacion(denom, nuevaCant) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (fila.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de denominación estilo Apple:
 * - Fila superior: Valor nominal en SemiBold 18sp y subtotal en 13.5sp
 * - Fila inferior: Stepper pill con botones redondeados "-" y "+" y contador centrado
 */
@Composable
private fun TarjetaDenominacionApple(
    denominacion: String,
    cantidad: Int,
    simboloMoneda: String,
    esMoneda: Boolean,
    enabled: Boolean,
    onCantidadChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val valor = MontoFormateador.normalizarMonto(denominacion) ?: 0.0
    val subtotal = valor * cantidad

    val textoValor = if (esMoneda) {
        if (valor >= 1.0) "$simboloMoneda ${valor.toInt()}" else "$simboloMoneda ${String.format(Locale.US, "%.2f", valor)}"
    } else {
        "$simboloMoneda ${valor.toInt()}"
    }

    val textoSubtotal = String.format(Locale.US, "%s %.2f", simboloMoneda, subtotal)
    val tieneConteo = cantidad > 0

    Surface(
        color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            0.5.dp,
            if (tieneConteo) {
                if (FDColors.isDark) Color(0xFF48484A) else Color(0xFFD2D2D7)
            } else {
                if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)
            }
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Fila de encabezado: Valor + Subtotal
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = textoValor,
                    fontFamily = InterPremium,
                    fontSize = 17.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp,
                    color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                )

                Text(
                    text = textoSubtotal,
                    fontFamily = InterPremium,
                    fontSize = 13.5.sp,
                    fontWeight = if (tieneConteo) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (tieneConteo) {
                        if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    } else {
                        if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B)
                    }
                )
            }

            // Stepper estilo Apple en pastilla
            Surface(
                color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
                shape = CircleShape,
                border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE8E8ED)),
                modifier = Modifier.align(Alignment.Start)
            ) {
                Row(
                    modifier = Modifier.padding(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Botón Menos
                    BotonPasoStepper(
                        icono = Icons.Default.Remove,
                        descripcion = "Quitar uno de $textoValor",
                        habilitado = enabled && cantidad > 0,
                        onClick = { if (enabled && cantidad > 0) onCantidadChange(cantidad - 1) }
                    )

                    // Contador numérico
                    Text(
                        text = "$cantidad",
                        fontFamily = InterPremium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                        modifier = Modifier.width(38.dp)
                    )

                    // Botón Más
                    BotonPasoStepper(
                        icono = Icons.Default.Add,
                        descripcion = "Agregar uno de $textoValor",
                        habilitado = enabled,
                        onClick = { if (enabled) onCantidadChange(cantidad + 1) }
                    )
                }
            }
        }
    }
}

/**
 * Botón circular táctil del Stepper Apple
 */
@Composable
private fun BotonPasoStepper(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    descripcion: String,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(34.dp)
            .clickable(
                enabled = habilitado,
                interactionSource = interactionSource,
                indication = ripple(bounded = true, radius = 17.dp),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icono,
            contentDescription = descripcion,
            tint = if (habilitado) {
                if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            } else {
                if (FDColors.isDark) Color(0xFF48484A) else Color(0xFFD2D2D7)
            },
            modifier = Modifier.size(15.dp)
        )
    }
}

/**
 * Pestaña compacta para selectores segmentados (usado en diálogos de arqueo y ajuste).
 */
@Composable
fun TabMiniArqueo(
    label: String,
    activo: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (activo) Color(0xFF0071E3) else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier.height(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
            Text(
                text = label,
                fontFamily = InterPremium,
                fontSize = 12.sp,
                fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium,
                color = if (activo) Color.White else (if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73))
            )
        }
    }
}

