package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes.gestion

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto

/**
 * Bloque de Gestión: Prioridad de Dispensación en Mostrador (Caja / POS).
 *
 * Explica la regla de rotación inteligente FEFO (First Expired, First Out) y permite
 * fijar la prioridad manual de venta para lotes abiertos o de rotación urgente,
 * manteniendo una paleta visual limpia y coherente sin saturar con colores disonantes.
 *
 * @param lote Lote actualmente inspeccionado.
 * @param loteEnUso Lote que el sistema está resolviendo como primero en consumo.
 * @param esPrioridadManual Indica si este lote tiene prioridad manual forzada activa.
 * @param totalLotesVendibles Conteo de lotes con stock > 0 para saber si es lote único.
 * @param procesando Indicador de carga asíncrona mientras se actualiza en el servidor.
 * @param onCambiarPrioridad Callback para alternar entre prioridad manual y FEFO automático.
 */
@Composable
internal fun TarjetaGestionPrioridad(
    lote: LoteProducto,
    loteEnUso: LoteProducto?,
    esPrioridadManual: Boolean,
    totalLotesVendibles: Int,
    procesando: Boolean,
    error: String? = null,
    onCambiarPrioridad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tieneStockVendible = lote.cantidad > 0.001
    val tieneSoloCuarentena = lote.cantidadBloqueada > 0.001 && !tieneStockVendible
    val esLoteEnDispensacion = loteEnUso != null && (
        (lote.loteId.isNotBlank() && lote.loteId.equals(loteEnUso.loteId, ignoreCase = true)) ||
        lote.numero.equals(loteEnUso.numero, ignoreCase = true)
    )

    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── Cabecera limpia y neutral ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(FDColors.Surface),
                        contentAlignment = Alignment.Center
                    ) {
                        val iconoCabecera = when {
                            !tieneStockVendible -> if (tieneSoloCuarentena) Icons.Outlined.Lock else Icons.Outlined.Inventory2
                            esPrioridadManual -> Icons.Outlined.Star
                            esLoteEnDispensacion -> Icons.Outlined.CheckCircle
                            else -> Icons.Outlined.Schedule
                        }
                        Icon(
                            imageVector = iconoCabecera,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = if (esPrioridadManual || esLoteEnDispensacion) FDColors.Primary else FDColors.TextSecondary
                        )
                    }
                    Column {
                        Text(
                            text = "PRIORIDAD EN MOSTRADOR",
                            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        val subtitulo = when {
                            !tieneStockVendible -> if (tieneSoloCuarentena) "Retenido en cuarentena" else "Lote agotado"
                            totalLotesVendibles <= 1 -> "Lote único en dispensación"
                            esPrioridadManual -> "Prioridad manual forzada activa"
                            esLoteEnDispensacion -> "Dispensación activa (FEFO natural)"
                            else -> "En cola de rotación"
                        }
                        Text(
                            text = subtitulo,
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                // Badge sobrio de estado
                if (esPrioridadManual || esLoteEnDispensacion) {
                    Surface(
                        color = FDColors.PrimarySubtle,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.3f))
                    ) {
                        Text(
                            text = if (esPrioridadManual) "PRIORITARIO" else "ACTIVO EN CAJA",
                            style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Primary,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }


            // ── Acciones unificadas bajo el estándar de acción de Farmadon ──
            when {
                !tieneStockVendible || totalLotesVendibles <= 1 -> {
                    // Estado informativo sin botones innecesarios
                }

                esPrioridadManual -> {
                    // Acción secundaria para restablecer
                    OutlinedButton(
                        onClick = onCambiarPrioridad,
                        enabled = !procesando,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, FDColors.BorderStrong),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.Transparent,
                            contentColor = FDColors.TextPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .bounceClick()
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = FDColors.TextPrimary
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = FDColors.TextSecondary
                                )
                                Text(
                                    text = "Restablecer a rotación FEFO automática",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                }

                esLoteEnDispensacion -> {
                    // Ya está en consumo natural por FEFO: fila informativa limpia, no un falso botón
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Lote activo en mostrador por rotación natural (FEFO)",
                            style = FDType.Caption.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = FDColors.Success
                        )
                    }
                }

                else -> {
                    // Lote en espera: botón de acción principal con color corporativo unificado
                    Button(
                        onClick = onCambiarPrioridad,
                        enabled = !procesando,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FDColors.Primary,
                            contentColor = FDColors.PrimaryText
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                            .bounceClick()
                    ) {
                        if (procesando) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = FDColors.PrimaryText
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = FDColors.PrimaryText
                                )
                                Text(
                                    text = "Fijar como prioritario en mostrador",
                                    style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.PrimaryText
                                )
                            }
                        }
                    }
                }
            }

            if (error != null) {
                Surface(
                    color = FDColors.ErrorSubtle,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = error,
                        style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.Error),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
