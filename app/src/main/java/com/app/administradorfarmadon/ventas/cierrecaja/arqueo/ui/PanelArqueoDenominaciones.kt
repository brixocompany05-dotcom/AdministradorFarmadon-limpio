package com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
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
    var denominacionEditando by remember { mutableStateOf<String?>(null) }

    denominacionEditando?.let { denom ->
        DialogoCantidadArqueo(
            denominacion = denom,
            cantidadActual = uiState.conteoDenominaciones[denom] ?: 0,
            simboloMoneda = simboloMoneda,
            enabled = !uiState.procesandoAccion,
            onConfirmar = { nueva -> onActualizarDenominacion(denom, nueva) },
            onCerrar = { denominacionEditando = null }
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cabecera limpia
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "¿Cuánto efectivo hay en caja?",
                fontFamily = InterPremium,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )
            Text(
                text = "Toca el número para escribir",
                fontFamily = InterPremium,
                fontSize = 12.sp,
                color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF6E6E73)
            )
        }

        // Dos columnas limpias lado a lado (Billetes | Monedas) — CERO scroll en tablet 11"
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // IZQUIERDA: BILLETES
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "BILLETES",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
                CalculadoraArqueoPos.DENOMINACIONES_BILLETES.forEachIndexed { idx, denom ->
                    val cant = uiState.conteoDenominaciones[denom] ?: 0
                    FilaDenominacionLimpia(
                        denominacion = denom,
                        cantidad = cant,
                        simboloMoneda = simboloMoneda,
                        esMoneda = false,
                        enabled = !uiState.procesandoAccion,
                        onCantidadChange = { nuevaCant -> onActualizarDenominacion(denom, nuevaCant) },
                        onEditarCantidad = { denominacionEditando = denom }
                    )
                    if (idx < CalculadoraArqueoPos.DENOMINACIONES_BILLETES.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }

            // Divisor vertical sutil
            Box(
                modifier = Modifier
                    .width(0.8.dp)
                    .fillMaxHeight()
                    .padding(vertical = 8.dp)
                    .background(if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA))
            )

            // DERECHA: MONEDAS
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "MONEDAS",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
                CalculadoraArqueoPos.DENOMINACIONES_MONEDAS.forEachIndexed { idx, denom ->
                    val cant = uiState.conteoDenominaciones[denom] ?: 0
                    FilaDenominacionLimpia(
                        denominacion = denom,
                        cantidad = cant,
                        simboloMoneda = simboloMoneda,
                        esMoneda = true,
                        enabled = !uiState.procesandoAccion,
                        onCantidadChange = { nuevaCant -> onActualizarDenominacion(denom, nuevaCant) },
                        onEditarCantidad = { denominacionEditando = denom }
                    )
                    if (idx < CalculadoraArqueoPos.DENOMINACIONES_MONEDAS.lastIndex) {
                        androidx.compose.material3.HorizontalDivider(
                            thickness = 0.5.dp,
                            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA),
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaDenominacionLimpia(
    denominacion: String,
    cantidad: Int,
    simboloMoneda: String,
    esMoneda: Boolean,
    enabled: Boolean,
    onCantidadChange: (Int) -> Unit,
    onEditarCantidad: () -> Unit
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (tieneConteo) Color(0xFF0071E3).copy(alpha = 0.06f) else Color.Transparent,
                RoundedCornerShape(10.dp)
            )
            .padding(horizontal = 10.dp, vertical = if (esMoneda) 5.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = textoValor,
            fontFamily = InterPremium,
            fontSize = 15.sp,
            fontWeight = if (tieneConteo) FontWeight.Bold else FontWeight.SemiBold,
            color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(68.dp)
        )

        Surface(
            color = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
            shape = CircleShape,
            border = BorderStroke(
                0.5.dp,
                if (tieneConteo) Color(0xFF0071E3).copy(alpha = 0.45f)
                else if (FDColors.isDark) Color(0xFF38383A) else Color(0xFFE5E5EA)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BotonPasoStepper(
                    icono = Icons.Default.Remove,
                    descripcion = "Quitar uno de $textoValor",
                    habilitado = enabled && cantidad > 0,
                    onClick = { if (enabled && cantidad > 0) onCantidadChange(cantidad - 1) }
                )
                Text(
                    text = "$cantidad",
                    fontFamily = InterPremium,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = if (tieneConteo) Color(0xFF0071E3) else if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier
                        .width(34.dp)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onEditarCantidad
                        )
                )
                BotonPasoStepper(
                    icono = Icons.Default.Add,
                    descripcion = "Agregar uno de $textoValor",
                    habilitado = enabled,
                    onClick = { if (enabled) onCantidadChange(cantidad + 1) }
                )
            }
        }

        Text(
            text = textoSubtotal,
            fontFamily = InterPremium,
            fontSize = 13.5.sp,
            fontWeight = if (tieneConteo) FontWeight.Bold else FontWeight.Normal,
            color = if (tieneConteo) Color(0xFF0071E3) else if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B),
            textAlign = TextAlign.End,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
            modifier = Modifier.width(80.dp)
        )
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
    onEditarCantidad: () -> Unit,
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

                    // Contador numérico: tocarlo escribe directo
                    Text(
                        text = "$cantidad",
                        fontFamily = InterPremium,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F),
                        modifier = Modifier
                            .width(38.dp)
                            .clickable(
                                enabled = enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onEditarCantidad
                            )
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
 * Hoja para escribir directo la cantidad de una denominación.
 *
 * Trae el número actual precargado (R33); cancelar no aplica nada y
 * confirmar coloca el valor en un toque.
 *
 * @param denominacion clave del billete o moneda.
 * @param cantidadActual cantidad viva de esa denominación.
 */
@Composable
private fun DialogoCantidadArqueo(
    denominacion: String,
    cantidadActual: Int,
    simboloMoneda: String,
    enabled: Boolean,
    onConfirmar: (Int) -> Unit,
    onCerrar: () -> Unit
) {
    var textoCantidad by remember(denominacion, cantidadActual) {
        mutableStateOf(cantidadActual.toString())
    }
    val valorNominal = MontoFormateador.normalizarMonto(denominacion) ?: 0.0
    val etiqueta = if (valorNominal >= 1.0) "$simboloMoneda ${valorNominal.toInt()}" else "$simboloMoneda $denominacion"
    androidx.compose.ui.window.Dialog(onDismissRequest = onCerrar) {
        ContenedorVentanaConTecladoViora {
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.width(420.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = etiqueta,
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73)
                )
                BasicTextFieldAutoAjustable(
                    value = textoCantidad,
                    onValueChange = { nuevo ->
                        textoCantidad = nuevo.filter { it.isDigit() }.take(6)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
                    ),
                    cursorBrush = SolidColor(EstiloApple.acento),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(200.dp)
                        .vioraKeyboard(
                            idCampo = "arqueo_cantidad_$denominacion",
                            etiqueta = etiqueta,
                            valorActual = textoCantidad,
                            modo = ModoTecladoViora.NUMERICO_ENTERO,
                            alCambiarValor = { textoCantidad = it.filter { c -> c.isDigit() } }
                        )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onCerrar,
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.fondoTarjeta,
                        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Cancelar",
                                fontFamily = InterPremium,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoTitulo
                            )
                        }
                    }
                    Surface(
                        onClick = {
                            if (enabled) onConfirmar(CalculadoraArqueoPos.parsearCantidadArqueo(textoCantidad))
                            onCerrar()
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.acento,
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "Confirmar",
                                fontFamily = InterPremium,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
        }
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

