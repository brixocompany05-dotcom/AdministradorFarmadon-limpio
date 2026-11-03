package com.app.administradorfarmadon.ventas.nuevaventa.cobro.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                    Text(
                        text = "$simboloMoneda $textoMonto",
                        style = TextStyle(
                            fontFamily = InterPremium,
                            fontSize = 15.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1
                    )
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
 * Dock Fijo de acción inmediata para completar saldo en 1 toque.
 * Ubicado en la barra fija inferior de cobro (fuera del scroll) para garantizar 100% de visibilidad permanente (R18/R22).
 * Paleta sobria Apple: superficies limpias, sin alertas estridentes ni colores chillones.
 */
@Composable
fun DockCompletarSaldoFijo(
    uiState: NuevaVentaUiState,
    opcionesRestantes: List<OpcionMetodoPagoUi>,
    simboloMoneda: String,
    onCompletarConMetodo: (OpcionMetodoPagoUi) -> Unit
) {
    if (opcionesRestantes.isEmpty() || uiState.montoFaltante <= 0.009) return

    val montoFaltante = uiState.montoFaltante
    val faltanteStr = String.format(Locale.US, "%.2f", montoFaltante)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Falta $simboloMoneda $faltanteStr · Completar con:",
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp
                ),
                color = EstiloApple.textoSecundario
            )
            Text(
                text = "1 solo toque",
                style = TextStyle(
                    fontFamily = InterPremium,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.sp
                ),
                color = EstiloApple.textoMuted
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            opcionesRestantes.take(3).forEach { opt ->
                val esEfectivo = opt.tipoId == "EFECTIVO"
                val esYape = opt.nombre.contains("Yape", ignoreCase = true) || opt.nombre.contains("Plin", ignoreCase = true)
                val iconoPrefijo = when {
                    esEfectivo -> "💵"
                    esYape -> "📱"
                    else -> "💳"
                }

                Surface(
                    onClick = { onCompletarConMetodo(opt) },
                    shape = RoundedCornerShape(8.dp),
                    color = EstiloApple.fondoPista,
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "$iconoPrefijo ${opt.nombre.take(9)} $simboloMoneda $faltanteStr",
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
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta de confirmación visual sobria del pago mixto inteligente ya ensamblado.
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

    fun resolverIconoEmoji(tipoId: String?, nombre: String?): String {
        val nom = (nombre ?: "").lowercase()
        val tip = (tipoId ?: "").uppercase()
        return when {
            tip == "EFECTIVO" || nom.contains("efectivo") -> "💵"
            nom.contains("yape") || nom.contains("plin") -> "📱"
            nom.contains("tarjeta") || nom.contains("pos") || tip.contains("TARJETA") -> "💳"
            nom.contains("transferencia") || nom.contains("banco") || tip.contains("TRANSFERENCIA") -> "🏦"
            else -> "💳"
        }
    }

    val icono1 = resolverIconoEmoji(primeraLinea?.tipoId, primeraLinea?.nombreMetodo)
    val icono2 = resolverIconoEmoji(segundaLinea?.tipoId, segundaLinea?.nombreMetodo)

    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = "PAGO MIXTO CONFIGURADO",
                    style = TextStyle(
                        fontFamily = InterPremium,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.4.sp
                    ),
                    color = EstiloApple.textoSecundario
                )
                Text(
                    text = "$icono1 ${primeraLinea?.nombreMetodo ?: "L1"} $simboloMoneda ${String.format(Locale.US, "%.2f", primeraLinea?.monto ?: 0.0)} + $icono2 ${segundaLinea?.nombreMetodo ?: "L2"} $simboloMoneda ${String.format(Locale.US, "%.2f", segundaLinea?.monto ?: 0.0)}",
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
            }
            Spacer(Modifier.width(6.dp))
            Surface(
                onClick = onDeshacer,
                shape = RoundedCornerShape(999.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 0.dp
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}
