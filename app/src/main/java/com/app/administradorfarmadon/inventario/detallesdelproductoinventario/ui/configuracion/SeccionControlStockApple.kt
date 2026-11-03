package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*

private val CHIPS_STOCK = listOf(0.0, 5.0, 10.0, 15.0, 20.0, 50.0)
private val CHIPS_DIAS = listOf(30, 60, 90, 120)

/**
 * Sección 2: Control de Stock y Reabastecimiento (Apple Inset Grouped).
 *
 * Unifica el stock mínimo, la anticipación de vencimiento y la rotación FEFO en
 * un solo bloque con Steppers y Segmented Controls nativos de Apple.
 */
@Composable
internal fun SeccionControlStockApple(
    stockMinimo: Double,
    stockTotal: Double,
    unidad: String,
    diasVencimiento: Int,
    fefoAutomatico: Boolean,
    lotes: Map<String, LoteProducto>,
    onStockMinimoChange: (Double) -> Unit,
    onDiasVencimientoChange: (Int) -> Unit,
    onFefoChange: (Boolean) -> Unit,
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val unidadSingular = unidad.trim().ifBlank { "Unidad" }
    val unidadPlural = when {
        unidadSingular.equals("Unidad", ignoreCase = true) -> "Unidades"
        unidadSingular.endsWith("s", ignoreCase = true) -> unidadSingular
        else -> "${unidadSingular}s"
    }

    var mostrarAtajosStock by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "CONTROL DE STOCK Y REABASTECIMIENTO",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
            color = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── FILA 1: STOCK MÍNIMO CON STEPPER APPLE ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle azul Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.acento.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.BarChart,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Stock mínimo de alerta",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            // Diagnóstico sutil en pastilla
                            val colorDiag = when {
                                stockTotal <= 0 -> EstiloApple.rojo
                                stockMinimo > 0 && stockTotal <= stockMinimo -> EstiloApple.ambar
                                stockMinimo > 0 -> EstiloApple.verde
                                else -> FDColors.TextTertiary
                            }
                            val textoDiag = when {
                                stockTotal <= 0 -> "Agotado"
                                stockMinimo > 0 && stockTotal <= stockMinimo -> "Crítico (${formatearCant(stockTotal)})"
                                stockMinimo > 0 -> "Saludable (${formatearCant(stockTotal)})"
                                else -> "Sin alerta"
                            }
                            Surface(
                                color = colorDiag.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = textoDiag,
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                    color = colorDiag,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = if (stockMinimo > 0) "Avisa cuando las existencias bajen de ${formatearCant(stockMinimo)} $unidadPlural"
                            else "Sin alerta configurada · no avisa escasez",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Stepper táctil Apple
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        StepperApple(
                            valor = stockMinimo,
                            unidad = unidadPlural,
                            onRestar = { onStockMinimoChange((stockMinimo - 1.0).coerceAtLeast(0.0)) },
                            onSumar = { onStockMinimoChange(stockMinimo + 1.0) },
                            onClicTexto = { mostrarAtajosStock = !mostrarAtajosStock }
                        )
                    }
                }

                // Fila expandible con atajos rápidos de stock
                AnimatedVisibility(
                    visible = mostrarAtajosStock,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Atajos rápidos:",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                            color = FDColors.TextTertiary
                        )
                        CHIPS_STOCK.forEach { chip ->
                            val activo = kotlin.math.abs(stockMinimo - chip) < 0.001
                            val etiqueta = if (chip == 0.0) "Sin alerta" else "${chip.toInt()} $unidadPlural"
                            PillSeleccion(
                                etiqueta = etiqueta,
                                conteo = null,
                                seleccionado = activo,
                                onClick = {
                                    onStockMinimoChange(chip)
                                    mostrarAtajosStock = false
                                }
                            )
                        }
                    }
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

                // ── FILA 2: ANTICIPACIÓN DE VENCIMIENTO CON CONTROL SEGMENTADO ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle naranja Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.ambar.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Event,
                            contentDescription = null,
                            tint = EstiloApple.ambar,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Anticipación de vencimiento",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Días de anticipación para tramitar canje con proveedor",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Segmented Control Apple para días
                    val segmentosDias = CHIPS_DIAS.map { dias ->
                        SegmentoApple(
                            clave = dias.toString(),
                            etiqueta = "${dias}d"
                        )
                    }

                    SegmentoAppleControl(
                        segmentos = segmentosDias,
                        seleccionado = diasVencimiento.toString(),
                        onSeleccion = { clave -> clave.toIntOrNull()?.let { onDiasVencimientoChange(it) } },
                        compacta = true,
                        altoMinSegmento = 28.dp
                    )
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

                // ── FILA 3: CONSUMO FEFO AUTOMÁTICO ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle turquesa Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.turquesa.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DateRange,
                            contentDescription = null,
                            tint = EstiloApple.turquesa,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Consumo FEFO automático",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (fefoAutomatico) "Encendido · el lote que vence antes se despacha primero"
                            else "Apagado · consumo por lote manual",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    InterruptorApple(
                        activo = fefoAutomatico,
                        onToggle = { onFefoChange(!fefoAutomatico) }
                    )
                }
            }
        }
    }
}

/**
 * Stepper táctil nativo estilo Apple iOS.
 */
@Composable
private fun StepperApple(
    valor: Double,
    unidad: String,
    onRestar: () -> Unit,
    onSumar: () -> Unit,
    onClicTexto: () -> Unit
) {
    val valorStr = if (valor % 1.0 == 0.0) valor.toInt().toString() else String.format(java.util.Locale.US, "%.1f", valor)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EstiloApple.fondoPista)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = valor > 0.0) { onRestar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "Restar",
                tint = if (valor > 0.0) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.4f),
                modifier = Modifier.size(14.dp)
            )
        }

        Text(
            text = "$valorStr $unidad",
            style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = if (valor > 0.0) FDColors.TextPrimary else FDColors.TextSecondary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier
                .clickable { onClicTexto() }
                .padding(horizontal = 8.dp)
        )

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable { onSumar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Sumar",
                tint = EstiloApple.acento,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

private fun formatearCant(valor: Double): String {
    return if (valor % 1.0 == 0.0) valor.toInt().toString()
    else String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
}
