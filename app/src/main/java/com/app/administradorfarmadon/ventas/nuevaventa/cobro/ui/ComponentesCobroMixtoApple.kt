package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import java.util.Locale

/**
 * Fila gemela Hero de estado de cobro universal Apple (Paleta sobria y armónica):
 * - Card Izquierda: Monto asignado al método activo (con botón para limpiar).
 * - Card Derecha: Estado en vivo (Saldo Cubierto o Vuelto en verde sutil, o Falta Cubrir en gris neutro).
 * Diseño compacto (44dp) para evitar cualquier desbordamiento de pantalla.
 */
@Composable
fun FilaGemelaHeroCobro(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    etiquetaMetodo: String,
    montoInput: String,
    esEfectivo: Boolean = false,
    idCampoMonto: String? = null,
    onMontoTextoCambiado: ((String) -> Unit)? = null,
    focusRequesterMonto: FocusRequester? = null,
    onLimpiar: () -> Unit
) {
    val hayVuelto = esEfectivo && uiState.vuelto > 0.0
    val esMixtoCubierto = uiState.lineasPago.size > 1 && uiState.montoFaltante <= 0.009
    val esFaltante = uiState.montoFaltante > 0.009 && !esMixtoCubierto

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Card Izquierda: Monto ingresado (superficie neutra con borde hairline suave)
        Surface(
            color = EstiloApple.fondoPista,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = etiquetaMetodo.uppercase(),
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.4.sp
                        ),
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val textoMonto = if (montoInput.isBlank()) "0.00" else montoInput
                    val estiloMonto = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    if (idCampoMonto != null && onMontoTextoCambiado != null) {
                        BasicTextFieldAutoAjustable(
                            value = montoInput,
                            onValueChange = { nuevo -> onMontoTextoCambiado(nuevo) },
                            singleLine = true,
                            textStyle = estiloMonto.copy(color = EstiloApple.textoTitulo),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (focusRequesterMonto != null) Modifier.focusRequester(focusRequesterMonto) else Modifier)
                                .vioraKeyboard(
                                    idCampo = idCampoMonto,
                                    etiqueta = etiquetaMetodo,
                                    valorActual = montoInput,
                                    modo = ModoTecladoViora.NUMERICO_DECIMAL,
                                    alCambiarValor = onMontoTextoCambiado
                                ),
                            decorationBox = { inner ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "$simboloMoneda ",
                                        style = estiloMonto,
                                        color = EstiloApple.textoTitulo,
                                        maxLines = 1
                                    )
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (montoInput.isBlank()) {
                                            Text(
                                                text = "0.00",
                                                style = estiloMonto,
                                                color = EstiloApple.textoMuted,
                                                maxLines = 1
                                            )
                                        }
                                        inner()
                                    }
                                }
                            }
                        )
                    } else {
                        Text(
                            text = "$simboloMoneda $textoMonto",
                            style = estiloMonto,
                            color = EstiloApple.textoTitulo,
                            maxLines = 1
                        )
                    }
                }

                if (montoInput.isNotBlank()) {
                    IconButton(
                        onClick = onLimpiar,
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Cancel,
                            contentDescription = "Limpiar monto",
                            tint = EstiloApple.textoMuted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Card Derecha: Vuelto / Falta Cubrir / Saldo Cubierto (sobrio, sin saturación de verde)
        val fondoVuelto = when {
            hayVuelto -> EstiloApple.verde.copy(alpha = 0.10f)
            esFaltante -> Color(0xFFFF9F0A).copy(alpha = 0.08f)
            else -> EstiloApple.fondoPista
        }
        val borderVuelto = when {
            hayVuelto -> BorderStroke(0.5.dp, EstiloApple.verde.copy(alpha = 0.35f))
            esFaltante -> BorderStroke(0.5.dp, Color(0xFFFF9F0A).copy(alpha = 0.30f))
            else -> BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
        }

        Surface(
            color = fondoVuelto,
            shape = RoundedCornerShape(10.dp),
            border = borderVuelto,
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = when {
                        esMixtoCubierto -> "SALDO CUBIERTO"
                        hayVuelto -> "VUELTO"
                        esFaltante -> "FALTA CUBRIR"
                        else -> "PAGO EXACTO"
                    },
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = when {
                        hayVuelto -> EstiloApple.verde
                        esFaltante -> Color(0xFFFF9F0A)
                        else -> EstiloApple.textoSecundario
                    }
                )
                Text(
                    text = when {
                        esMixtoCubierto -> "$simboloMoneda 0.00"
                        hayVuelto -> "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.vuelto)}"
                        esFaltante -> "-$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.montoFaltante)}"
                        else -> "$simboloMoneda 0.00"
                    },
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    ),
                    color = when {
                        hayVuelto -> EstiloApple.verde
                        esFaltante -> Color(0xFFFF9F0A)
                        else -> EstiloApple.textoTitulo
                    },
                    maxLines = 1
                )
            }
        }
    }
}

/**
 * Dock fijo de accion inmediata para completar el saldo faltante en 1 toque.
 *
 * Se muestra en la barra fija inferior de cobro (fuera del scroll): la caja y el
 * resto del panel siguen visibles. Cada completador es un tile widget con icono
 * vectorial (sin emojis, R31), nombre completo y monto faltante; 1 toque lo
 * deja cubierto y libera el boton Cobrar (R33).
 *
 * @param uiState Estado de la venta (monto faltante).
 * @param opcionesRestantes Medios disponibles para completar (maximo 4 visibles).
 * @param simboloMoneda Simbolo monetario del negocio.
 * @param onCompletarConMetodo Completa el faltante con el medio elegido.
 */
@Composable
fun DockCompletarSaldoFijo(
    uiState: NuevaVentaUiState,
    opcionesRestantes: List<OpcionMetodoPagoUi>,
    simboloMoneda: String,
    onCompletarConMetodo: (OpcionMetodoPagoUi) -> Unit
) {
    if (opcionesRestantes.isEmpty() || uiState.montoFaltante <= 0.009) return

    val faltanteStr = String.format(Locale.US, "%.2f", uiState.montoFaltante)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Falta $simboloMoneda $faltanteStr · Completar con",
            style = TextStyle(
                fontFamily = InterPremium,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.1).sp
            ),
            color = EstiloApple.textoSecundario,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            opcionesRestantes.take(4).forEach { opt ->
                Surface(
                    onClick = { onCompletarConMetodo(opt) },
                    shape = RoundedCornerShape(14.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(66.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 8.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = opt.icono,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = opt.nombre,
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = EstiloApple.textoTitulo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "$simboloMoneda $faltanteStr",
                            style = TextStyle(
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                letterSpacing = (-0.2).sp
                            ),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta widget del pago mixto ya ensamblado: cada medio es un chip con icono,
 * nombre y monto (sin texto corrido con emojis, R31) unidos por un conector +.
 * El check verde es el unico estado coloreado (R31); Deshacer vuelve al medio
 * original sin preguntar otra vez. Muestra maximo 2 lineas como hoy.
 *
 * @param uiState Estado de la venta (lineas de pago).
 * @param simboloMoneda Simbolo monetario del negocio.
 * @param onDeshacer Quita el segundo medio y deja la venta en un solo medio.
 */
@Composable
fun TarjetaPagoMixtoConfirmado(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    onDeshacer: () -> Unit
) {
    if (uiState.lineasPago.size <= 1) return

    val primeraLinea = uiState.lineasPago.getOrNull(0)
    val segundaLinea = uiState.lineasPago.getOrNull(1)

    fun iconoDe(tipoId: String?): androidx.compose.ui.graphics.vector.ImageVector =
        TIPOS_PAGO_FIJOS.firstOrNull { it.id == tipoId }?.icono ?: Icons.Outlined.Payments

    Surface(
        color = EstiloApple.fondoSubbloque,
        shape = RoundedCornerShape(EstiloApple.radioRecorte),
        border = BorderStroke(0.5.dp, EstiloApple.bordeSubbloque),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "PAGO MIXTO · LISTO",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = EstiloApple.textoSecundario
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ChipMedioMixtoMixto(
                    nombre = primeraLinea?.nombreMetodo ?: "Medio",
                    monto = primeraLinea?.monto ?: 0.0,
                    icono = iconoDe(primeraLinea?.tipoId),
                    simboloMoneda = simboloMoneda,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "+",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = EstiloApple.textoSecundario
                    )
                )
                ChipMedioMixtoMixto(
                    nombre = segundaLinea?.nombreMetodo ?: "Medio",
                    monto = segundaLinea?.monto ?: 0.0,
                    icono = iconoDe(segundaLinea?.tipoId),
                    simboloMoneda = simboloMoneda,
                    modifier = Modifier.weight(1f)
                )
            }

            Surface(
                onClick = onDeshacer,
                shape = RoundedCornerShape(999.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 0.dp,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(
                    text = "✕ Deshacer",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.1).sp
                    ),
                    color = EstiloApple.rojo,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Chip widget de una línea del pago mixto: icono, nombre y monto apilados.
 *
 * @param nombre Nombre del medio.
 * @param monto Monto asignado a este medio.
 * @param icono Icono del medio.
 * @param simboloMoneda Simbolo monetario del negocio.
 */
@Composable
private fun ChipMedioMixtoMixto(
    nombre: String,
    monto: Double,
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = EstiloApple.textoTitulo,
                modifier = Modifier.size(20.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = nombre,
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", monto)}",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    ),
                    color = EstiloApple.textoSecundario,
                    maxLines = 1
                )
            }
        }
    }
}
