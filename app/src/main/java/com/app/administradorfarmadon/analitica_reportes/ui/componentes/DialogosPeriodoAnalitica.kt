package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.util.Calendar
import java.util.TimeZone

private val TIMEZONE_LIMA: TimeZone = ZonaComercial.horaria()

private val NOMBRES_MESES = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre"
)

/**
 * Diálogo Enterprise SaaS para seleccionar Año y Mes.
 * Selección automática al tocar el mes: confirma inmediatamente de forma legible.
 */
@Composable
fun DialogoSelectorMes(
    anioInicial: Int,
    mesInicial: Int, // 1..12
    onDismiss: () -> Unit,
    onConfirmar: (anio: Int, mes: Int) -> Unit
) {
    val hoyLima = remember { Calendar.getInstance(TIMEZONE_LIMA) }
    val anioMax = hoyLima.get(Calendar.YEAR)
    val mesMax = hoyLima.get(Calendar.MONTH) + 1

    val anioIni = (if (anioInicial > 0) anioInicial else anioMax).coerceAtMost(anioMax)
    val mesIni = (if (mesInicial in 1..12) mesInicial else mesMax)
        .let { m -> if (anioIni == anioMax && m > mesMax) mesMax else m }

    var anioSeleccionado by remember { mutableIntStateOf(anioIni) }
    var mesSeleccionado by remember { mutableIntStateOf(mesIni) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.width(360.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Cabecera
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Seleccionar Mes",
                            style = FDType.Heading2.copy(
                                fontSize = 16.sp,
                                fontFamily = InterPremium,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Selector de Año
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FDColors.Background, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { anioSeleccionado-- },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Año anterior",
                            tint = FDColors.TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "$anioSeleccionado",
                        style = FDType.Body.copy(
                            fontSize = 15.sp,
                            fontFamily = InterPremium,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextPrimary
                    )
                    IconButton(
                        onClick = {
                            anioSeleccionado++
                            if (anioSeleccionado == anioMax && mesSeleccionado > mesMax) mesSeleccionado = mesMax
                        },
                        enabled = anioSeleccionado < anioMax,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Año siguiente",
                            tint = if (anioSeleccionado < anioMax) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.5f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Grilla de Meses (4 filas x 3 columnas) - Selección inmediata al toque y legibilidad total
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(180.dp)
                ) {
                    itemsIndexed(NOMBRES_MESES) { index, nombre ->
                        val mesNum = index + 1
                        val esSeleccionado = mesNum == mesSeleccionado
                        val esMesFuturo = anioSeleccionado == anioMax && mesNum > mesMax

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (esSeleccionado) FDColors.Primary.copy(alpha = 0.18f) else FDColors.Background,
                            border = BorderStroke(
                                if (esSeleccionado) 1.5.dp else 1.dp,
                                if (esSeleccionado) FDColors.Primary else FDColors.Border
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !esMesFuturo) {
                                    mesSeleccionado = mesNum
                                    onConfirmar(anioSeleccionado, mesNum)
                                    onDismiss()
                                }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 10.dp)
                            ) {
                                Text(
                                    text = nombre.take(3),
                                    style = FDType.Label.copy(
                                        fontSize = 12.sp,
                                        fontFamily = InterPremium,
                                        fontWeight = if (esSeleccionado) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = when {
                                        esMesFuturo -> FDColors.TextTertiary.copy(alpha = 0.45f)
                                        esSeleccionado -> FDColors.Primary
                                        else -> FDColors.TextPrimary
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
