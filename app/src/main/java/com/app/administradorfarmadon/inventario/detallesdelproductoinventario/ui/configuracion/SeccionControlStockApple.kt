package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.SugerenciaConfiguracionProducto
import kotlin.math.abs

private val ATAJOS_STOCK_MINIMO = listOf(1.0, 3.0, 5.0, 10.0, 20.0)
private val OPCIONES_DIAS_VENCIMIENTO = listOf(30, 60, 90, 120)

/**
 * Tarjeta 1 (columna izquierda 52%): Alertas de stock y vencimiento.
 *
 * Unifica en una sola tarjeta limpia el ajuste automático, la tira de resumen,
 * el stepper táctil de stock mínimo con popover rápido de atajos y el selector
 * segmentado de aviso antes de vencer (30 / 60 / 90 / 120 días).
 */
@Composable
internal fun SeccionControlStockApple(
    stockMinimo: Double,
    stockTotal: Double,
    producto: MoldeProductos,
    unidad: String,
    diasVencimiento: Int,
    sugerencia: SugerenciaConfiguracionProducto?,
    cargandoSugerencia: Boolean,
    errorSugerencia: String?,
    autoActivo: Boolean,
    onCambiarAuto: (Boolean) -> Unit,
    onAplicarSugerencia: () -> Unit,
    onStockMinimoChange: (Double) -> Unit,
    onAjustarStockMinimo: (Double) -> Unit,
    onDiasVencimientoChange: (Int) -> Unit,
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val unidadSingular = unidad.trim().ifBlank { "Unidad" }.lowercase()
    val unidadPlural = FormatoCantidadInventario.pluralizarUnidad(unidadSingular).lowercase()

    var mostrarPopoverAtajos by remember { mutableStateOf(false) }

    val minimoSugerido = sugerencia?.stockMinimoBase
    val diasSugeridos = sugerencia?.diasAlertaVencimiento
    val hayCambioSugerencia = (minimoSugerido != null && abs(minimoSugerido - stockMinimo) > 0.001) ||
        (diasSugeridos != null && diasSugeridos != diasVencimiento)

    val muestraBaja = sugerencia != null &&
        ((sugerencia.ventasNetas30Dias in 0..2) || sugerencia.muestrasReposicion < 2)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Alertas de stock y vencimiento",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextSecondary
            )

            // ── FILA 1: STOCK MÍNIMO CON STEPPER 44x44 Y POPOVER RÁPIDO ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Equalizer,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stock mínimo",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (stockMinimo > 0.0) "Toca el número para atajos" else "Sin alerta de escasez",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoPista)
                            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val puedeRestar = stockMinimo > 0.0
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .shadow(if (puedeRestar) 1.dp else 0.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    if (puedeRestar) EstiloApple.fondoTarjeta
                                    else EstiloApple.fondoTarjeta.copy(alpha = 0.5f)
                                )
                                .clickable(enabled = puedeRestar) { onAjustarStockMinimo(-1.0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Disminuir stock mínimo",
                                tint = if (puedeRestar) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .height(38.dp)
                                .clip(RoundedCornerShape(50))
                                .clickable { mostrarPopoverAtajos = !mostrarPopoverAtajos }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (stockMinimo <= 0.001) {
                                    "Sin alerta"
                                } else {
                                    formatearStockStepper(stockMinimo, unidadSingular, unidadPlural)
                                },
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .shadow(1.dp, CircleShape)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoTarjeta)
                                .clickable { onAjustarStockMinimo(1.0) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Aumentar stock mínimo",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (mostrarPopoverAtajos) {
                        Popup(
                            alignment = Alignment.TopEnd,
                            offset = IntOffset(0, 120),
                            onDismissRequest = { mostrarPopoverAtajos = false },
                            properties = PopupProperties(
                                focusable = true,
                                dismissOnBackPress = true,
                                dismissOnClickOutside = true
                            )
                        ) {
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = EstiloApple.fondoTarjeta,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                shadowElevation = 12.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(8.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ATAJOS_STOCK_MINIMO.forEach { valor ->
                                        val activo = abs(stockMinimo - valor) < 0.001
                                        Box(
                                            modifier = Modifier
                                                .height(36.dp)
                                                .clip(RoundedCornerShape(if (activo) 12.dp else 50.dp))
                                                .background(
                                                    if (activo) EstiloApple.acento else EstiloApple.fondoPista
                                                )
                                                .border(
                                                    1.dp,
                                                    if (activo) Color.Transparent else EstiloApple.bordeTarjeta,
                                                    RoundedCornerShape(if (activo) 12.dp else 50.dp)
                                                )
                                                .clickable {
                                                    onStockMinimoChange(valor)
                                                    mostrarPopoverAtajos = false
                                                }
                                                .padding(horizontal = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = valor.toInt().toString(),
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = if (activo) Color.White else FDColors.TextPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)

            // ── FILA 3: AVISO ANTES DE VENCER (SEGMENTADO DE 4 OPCIONES) ──
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = null,
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Aviso antes de vencer",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Días previos para alerta de canje",
                            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                SelectorSegmentadoApple(
                    opciones = OPCIONES_DIAS_VENCIMIENTO.map { it to "$it d" },
                    seleccionado = diasVencimiento,
                    onSeleccionar = onDiasVencimientoChange,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun ChipEstadoSutil(
    texto: String,
    colorTexto: Color,
    colorFondo: Color
) {
    Box(
        modifier = Modifier
            .height(24.dp)
            .clip(RoundedCornerShape(50))
            .background(colorFondo)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorTexto,
            maxLines = 1
        )
    }
}

private fun formatearStockStepper(
    valor: Double,
    singular: String,
    plural: String
): String {
    val num = if (valor % 1.0 == 0.0) valor.toInt().toString()
    else String.format(java.util.Locale.US, "%.1f", valor)
    val unidad = if (abs(valor - 1.0) < 0.001) singular else plural
    return "$num $unidad"
}
