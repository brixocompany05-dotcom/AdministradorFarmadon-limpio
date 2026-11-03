package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallSplit
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaUiState
import kotlinx.coroutines.delay
import java.util.Locale

/**
 * Panel de cobro para métodos electrónicos (Yape, Plin, Tarjeta POS, Transferencia bancaria).
 *
 * Principio Apple SaaS (Cero confusión):
 * - Al elegir Yape o Tarjeta, el cobro se marca al 100% AUTOMÁTICAMENTE (sin necesidad de teclear
 *   nada ni presionar ningún botón de confirmación adicional).
 * - Cero teclado en pantalla por defecto para no saturar la vista.
 * - Solo si el cliente desea dividir la cuenta ("¿El cliente pagará solo una parte?"), se despliega
 *   el teclado táctil para asignar la diferencia a Efectivo u otro medio en 1 solo toque.
 */
@Composable
fun PanelPagoDirecto(
    uiState: NuevaVentaUiState,
    simboloMoneda: String,
    tipoId: String,
    nombreMetodo: String,
    icono: ImageVector,
    instancia: InstanciaPago?,
    montoInput: String,
    opcionesRestantes: List<OpcionMetodoPagoUi> = emptyList(),
    onMontoInputChange: (String) -> Unit,
    onActualizarLineas: (List<PagoVenta>) -> Unit,
    onScrollAlFondo: () -> Unit = {}
) {
    // Sincronizar automáticamente que la línea cubra el 100% del total de la venta
    LaunchedEffect(tipoId, instancia?.id, uiState.total) {
        val total = uiState.total
        val yaTieneLineaExacta = uiState.lineasPago.size == 1 &&
            uiState.lineasPago.first().tipoId == tipoId &&
            kotlin.math.abs(uiState.lineasPago.first().monto - total) < 0.009
        if (!yaTieneLineaExacta && uiState.lineasPago.size <= 1) {
            onActualizarLineas(
                listOf(
                    PagoVenta(
                        tipoId = tipoId,
                        instanciaId = instancia?.id ?: "",
                        nombreMetodo = nombreMetodo,
                        monto = total,
                        numeroOperacion = ""
                    )
                )
            )
            onMontoInputChange(String.format(Locale.US, "%.2f", total))
        }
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

    // Modo dividir pago (apagado por defecto para mantener la pantalla 100% limpia)
    var modoDividir by rememberSaveable(tipoId, instancia?.id) {
        mutableStateOf(uiState.lineasPago.size > 1)
    }

    var reemplazarAlEscribir by rememberSaveable(uiState.total, tipoId, instancia?.id) {
        mutableStateOf(montoInput.isNotBlank())
    }

    fun sincronizarMonto(nuevoStr: String) {
        onMontoInputChange(nuevoStr)
        if (nuevoStr.isBlank()) {
            onActualizarLineas(
                listOf(
                    PagoVenta(
                        tipoId = tipoId,
                        instanciaId = instancia?.id ?: "",
                        nombreMetodo = nombreMetodo,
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
                            tipoId = tipoId,
                            instanciaId = instancia?.id ?: "",
                            nombreMetodo = nombreMetodo,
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

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!modoDividir) {
            // ────── VISTA DIRECTA REGULAR (99% de las ventas: Cero teclado, listo para cobrar) ──────
            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = EstiloApple.fondoTarjeta,
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icono,
                                    contentDescription = null,
                                    tint = EstiloApple.textoTitulo,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = nombreMetodo,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.textoTitulo
                                )
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = EstiloApple.verde,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Cobro 100% cubierto · Listo",
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = EstiloApple.verde
                                    )
                                )
                            }
                        }
                    }

                    Text(
                        text = "$simboloMoneda ${String.format(Locale.US, "%.2f", uiState.total)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
            }

            // Datos de la cuenta/titular si existen
            val datosMetodo = instancia?.datos.orEmpty().filterValues { it.isNotBlank() }
            if (datosMetodo.isNotEmpty()) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = datosMetodo.entries.joinToString(" · ") { (k, v) -> "${k.replaceFirstChar { it.uppercase() }}: $v" },
                            style = EstiloApple.cuerpo.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Botón táctil inconfundible para dividir la cuenta
            Surface(
                onClick = {
                    vibrarSuave()
                    modoDividir = true
                    onScrollAlFondo()
                },
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.fondoPista,
                border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.CallSplit,
                        contentDescription = null,
                        tint = EstiloApple.textoTitulo,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Dividir cobro / Pago mixto con otro medio",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
            }

        } else {
            // ────── VISTA DE DIVISIÓN DE CUENTA (Activada bajo demanda con teclado fijo) ──────
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Dividiendo cobro con $nombreMetodo",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = EstiloApple.textoSecundario
                    )
                )
                Surface(
                    onClick = {
                        vibrarSuave()
                        modoDividir = false
                        onActualizarLineas(
                            listOf(
                                PagoVenta(
                                    tipoId = tipoId,
                                    instanciaId = instancia?.id ?: "",
                                    nombreMetodo = nombreMetodo,
                                    monto = uiState.total,
                                    numeroOperacion = ""
                                )
                            )
                        )
                        onMontoInputChange(String.format(Locale.US, "%.2f", uiState.total))
                    },
                    shape = RoundedCornerShape(999.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = EstiloApple.textoSecundario,
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "Cancelar división (100%)",
                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp, color = EstiloApple.textoSecundario)
                        )
                    }
                }
            }

            // 1. Fila Gemela Hero compacta (44dp)
            FilaGemelaHeroCobro(
                uiState = uiState,
                simboloMoneda = simboloMoneda,
                etiquetaMetodo = nombreMetodo,
                montoInput = montoInput,
                esEfectivo = false,
                onLimpiar = {
                    vibrarSuave()
                    onLimpiar()
                }
            )

            // 2. Teclado Numérico Apple FIJO (compacto 30dp)
            TecladoNumericoApple(
                permiteDecimal = true,
                mostrarCabecera = false,
                alturaTecla = 30.dp,
                onTecla = { char ->
                    vibrarSuave()
                    onTecla(char)
                },
                onBorrar = {
                    vibrarSuave()
                    onBorrar()
                },
                onLimpiar = {
                    vibrarSuave()
                    onLimpiar()
                }
            )

        }
    }
}
