package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.DenominacionesEfectivoPos
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Panel de cobro en Efectivo estilo Apple POS (Cero saltos de teclado, paleta armónica y sobria).
 *
 * Sigue la regla Padre-Hijos (R25):
 * 1. [FilaGemelaHeroCobro]: Monto recibido y saldo faltante/vuelto compacto (44dp).
 * 2. [FilaBilletesRapidos]: Exacto y billetes comunes compacto (32dp).
 * 3. El monto se escribe en el campo real del hero con el teclado Viora único de la app.
 * 4. [BannerCompletarMixtoInteligente]: Opciones para completar diferencia ubicadas DEBAJO del teclado.
 */
@Composable
fun PanelPagoEfectivo(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    instancia: InstanciaPago?,
    montoInput: String,
    opcionesDigitales: List<OpcionMetodoPagoUi> = emptyList(),
    onMontoInputChange: (String) -> Unit,
    onActualizarLineas: (List<PagoVenta>) -> Unit,
    onScrollAlFondo: () -> Unit = {}
) {
    var reemplazarAlEscribir by rememberSaveable(uiState.total, instancia?.id) {
        mutableStateOf(montoInput.isNotBlank())
    }

    // Al entrar al panel de efectivo, si no hay monto ingresado se inicializa automáticamente al 100% del total
    LaunchedEffect(instancia?.id, uiState.total) {
        val total = uiState.total
        if (montoInput.isBlank() || uiState.lineasPago.isEmpty()) {
            val formatted = String.format(Locale.US, "%.2f", total)
            onMontoInputChange(formatted)
            onActualizarLineas(
                listOf(
                    PagoVenta(
                        tipoId = "EFECTIVO",
                        instanciaId = instancia?.id ?: "",
                        nombreMetodo = "Efectivo",
                        monto = total,
                        numeroOperacion = ""
                    )
                )
            )
            reemplazarAlEscribir = true
        }
    }

    // Scroll suave inicial
    LaunchedEffect(Unit) {
        delay(90)
        onScrollAlFondo()
    }

    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val vibrarSuave: () -> Unit = remember(haptic, view) {
        {
            try {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } catch (_: Exception) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    fun sincronizarMonto(nuevoStr: String) {
        onMontoInputChange(nuevoStr)
        if (nuevoStr.isBlank()) {
            onActualizarLineas(
                listOf(
                    PagoVenta(
                        tipoId = "EFECTIVO",
                        instanciaId = instancia?.id ?: "",
                        nombreMetodo = "Efectivo",
                        monto = 0.0,
                        numeroOperacion = ""
                    )
                )
            )
        } else {
            val parsed = MontoFormateador.normalizarMontoEstricto(nuevoStr)
            if (parsed != null) {
                onActualizarLineas(
                    listOf(
                        PagoVenta(
                            tipoId = "EFECTIVO",
                            instanciaId = instancia?.id ?: "",
                            nombreMetodo = "Efectivo",
                            monto = parsed,
                            numeroOperacion = ""
                        )
                    )
                )
            }
        }
    }

    fun onTecla(char: String) {
        val actual = if (reemplazarAlEscribir) "" else montoInput.trim()
        reemplazarAlEscribir = false

        val nuevo = when (char) {
            "." -> {
                if (actual.contains('.')) actual
                else if (actual.isEmpty()) "0."
                else "$actual."
            }
            else -> {
                if (actual.contains('.')) {
                    val partes = actual.split('.')
                    if (partes.size > 1 && partes[1].length >= 2) actual
                    else actual + char
                } else {
                    if (actual == "0") char
                    else if (actual.length >= 7) actual
                    else actual + char
                }
            }
        }
        sincronizarMonto(nuevo)
    }

    fun onBorrar() {
        reemplazarAlEscribir = false
        val actual = montoInput.trim()
        if (actual.isNotEmpty()) {
            sincronizarMonto(actual.dropLast(1))
        }
    }

    fun onLimpiar() {
        reemplazarAlEscribir = false
        sincronizarMonto("")
    }

    // El campo real del hero recibe el texto completo (Viora o teclado físico);
    // se traduce a la misma lógica de una tecla por vez que usaba el pad fijo.
    fun aplicarEdicionMonto(nuevo: String) {
        val anterior = montoInput
        if (nuevo == anterior) return
        if (nuevo.length > anterior.length) {
            val c = nuevo.getOrNull(anterior.length)
            if (c != null && (c.isDigit() || c == '.')) onTecla(c.toString())
        } else {
            onBorrar()
        }
    }

    fun onSeleccionarExacto() {
        val total = uiState.total
        reemplazarAlEscribir = true
        sincronizarMonto(String.format(Locale.US, "%.2f", total))
    }

    fun onSeleccionarBillete(valor: Double) {
        reemplazarAlEscribir = true
        sincronizarMonto(String.format(Locale.US, "%.2f", valor))
    }

    val tecladoEnPantallaHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(tecladoEnPantallaHabilitado, uiState.total) {
        if (!tecladoEnPantallaHabilitado) {
            focusRequester.requestFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                focusRequester.requestFocus()
            },
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Fila Gemela Hero: Monto Recibido y Vuelto / Faltante (Compacto 44dp)
        FilaGemelaHeroCobro(
            uiState = uiState,
            simboloMoneda = simboloMoneda,
            etiquetaMetodo = "RECIBIDO",
            montoInput = montoInput,
            esEfectivo = true,
            idCampoMonto = "cobro_efectivo_monto",
            onMontoTextoCambiado = ::aplicarEdicionMonto,
            focusRequesterMonto = focusRequester,
            onLimpiar = {
                vibrarSuave()
                onLimpiar()
            }
        )

        // 2. Fila de Billetes Rápidos (Exacto + Denominaciones, compacto 32dp)
        FilaBilletesRapidos(
            uiState = uiState,
            simboloMoneda = simboloMoneda,
            montoInput = montoInput,
            onSeleccionarExacto = {
                vibrarSuave()
                onSeleccionarExacto()
            },
            onSeleccionarBillete = { b ->
                vibrarSuave()
                onSeleccionarBillete(b)
            }
        )

        if (!tecladoEnPantallaHabilitado) {
            Text(
                text = "Digita el monto con tu teclado físico",
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = EstiloApple.textoSecundario,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
    }
}

/**
 * Fila de Billetes Rápidos con diseño sobrio Apple (32dp de alto).
 */
@Composable
private fun FilaBilletesRapidos(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    montoInput: String,
    onSeleccionarExacto: () -> Unit,
    onSeleccionarBillete: (Double) -> Unit
) {
    val parsedActual = MontoFormateador.normalizarMontoEstricto(montoInput)
    val esMontoExacto = parsedActual != null && kotlin.math.abs(parsedActual - uiState.total) < 0.009 && uiState.lineasPago.size <= 1
    val colorExacto = if (esMontoExacto) (if (FDColors.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)) else EstiloApple.fondoPista

    val billetes = DenominacionesEfectivoPos.paraMoneda(uiState.monedaCodigo)
        .filter { it >= 10 }
        .take(4)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Botón Exacto (paleta sobria segmentada Apple, sin verde invasivo)
        Surface(
            onClick = onSeleccionarExacto,
            color = colorExacto,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier
                .weight(1.1f)
                .height(32.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(13.dp),
                    tint = if (esMontoExacto) EstiloApple.textoTitulo else EstiloApple.textoSecundario
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    text = "Exacto",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        fontWeight = if (esMontoExacto) FontWeight.SemiBold else FontWeight.Medium,
                        letterSpacing = (-0.2).sp
                    ),
                    color = EstiloApple.textoTitulo
                )
            }
        }

        // Chips de Billetes (paleta limpia neutra)
        billetes.forEach { b ->
            val valBillete = b.toDouble()
            val parsedActual = MontoFormateador.normalizarMontoEstricto(montoInput)
            val esSel = parsedActual != null && kotlin.math.abs(parsedActual - valBillete) < 0.009

            Surface(
                onClick = { onSeleccionarBillete(valBillete) },
                color = if (esSel) (if (FDColors.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)) else EstiloApple.fondoPista,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$simboloMoneda $b",
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = if (esSel) FontWeight.SemiBold else FontWeight.Medium,
                            letterSpacing = (-0.2).sp
                        ),
                        color = EstiloApple.textoTitulo
                    )
                }
            }
        }
    }
}
