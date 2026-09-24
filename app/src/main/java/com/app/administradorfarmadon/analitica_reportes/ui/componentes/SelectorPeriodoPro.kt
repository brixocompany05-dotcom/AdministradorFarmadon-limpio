package com.app.administradorfarmadon.analitica_reportes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * Selector de período Ultra-Limpio y Profesional (SaaS Enterprise).
 * Cero ruido visual y cero botones innecesarios:
 * 1. "Últimos 7 días" (Predeterminado)
 * 2. "Seleccionar Mes" (Apertura directa con selección automática al toque)
 */
@Composable
fun SelectorPeriodoPro(
    periodoActivo: PeriodoAnalitica,
    onSeleccionarPeriodo: (PeriodoAnalitica) -> Unit,
    onAbrirDialogoMes: () -> Unit,
    onDismiss: () -> Unit
) {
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
                // ── CABECERA LIMPIA ───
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
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Seleccionar Período",
                            style = FDType.Heading2.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterPremium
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

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 1.dp)

                // ── LAS 2 OPCIONES ÚTILES CON SELECCIÓN AUTOMÁTICA ───
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                    // 1. ÚLTIMOS 7 DÍAS (POR DEFECTO)
                    val es7Dias = periodoActivo == PeriodoAnalitica.ULTIMOS_7_DIAS
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (es7Dias) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Background,
                        border = BorderStroke(
                            1.dp,
                            if (es7Dias) FDColors.Primary else FDColors.Border.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSeleccionarPeriodo(PeriodoAnalitica.ULTIMOS_7_DIAS)
                                onDismiss()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarToday,
                                    contentDescription = null,
                                    tint = if (es7Dias) FDColors.Primary else FDColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Últimos 7 días",
                                        style = FDType.Label.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = if (es7Dias) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = InterPremium
                                        ),
                                        color = if (es7Dias) FDColors.Primary else FDColors.TextPrimary
                                    )
                                    Text(
                                        text = "Predeterminado de análisis",
                                        style = FDType.Caption.copy(fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                            if (es7Dias) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // 2. SELECCIONAR MES
                    val esMes = periodoActivo == PeriodoAnalitica.MES
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (esMes) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Background,
                        border = BorderStroke(
                            1.dp,
                            if (esMes) FDColors.Primary else FDColors.Border.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onAbrirDialogoMes()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = if (esMes) FDColors.Primary else FDColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "Seleccionar Mes",
                                        style = FDType.Label.copy(
                                            fontSize = 13.5.sp,
                                            fontWeight = if (esMes) FontWeight.Bold else FontWeight.Medium,
                                            fontFamily = InterPremium
                                        ),
                                        color = if (esMes) FDColors.Primary else FDColors.TextPrimary
                                    )
                                    Text(
                                        text = "Elegir año y mes específico",
                                        style = FDType.Caption.copy(fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                            if (esMes) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
