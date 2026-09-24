package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.TipoEstadoFarmadon
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.logica.esAjusteCierre
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.POSBadge
import com.app.administradorfarmadon.ventas.compartido.ui.POSEmptyState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Panel de operaciones y movimientos manuales del turno activo.
 */
@Composable
fun PanelMovimientosTurno(
    uiState: CierreCajaUiState,
    simboloMoneda: String,
    onAbrirIngreso: () -> Unit,
    onAbrirRetiro: () -> Unit,
    onAbrirAjuste: () -> Unit
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Movimientos del Turno",
                    style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    "${uiState.movimientos.size} operaciones de caja registradas",
                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }

            val esTurnoVencido = uiState.estadoCaja.esTurnoVencido
            if (esTurnoVencido) {
                Surface(
                    color = FDColors.WarningSubtle,
                    shape = FDShapes.Small,
                    border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Default.LockClock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = FDColors.Warning
                        )
                        Text(
                            "Turno vencido: no se permiten ingresos ni retiros. Solo puedes declarar un ajuste de cierre marcado y cerrar.",
                            style = FDType.Caption.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = FDColors.Warning
                            )
                        )
                    }
                }
                Button(
                    onClick = onAbrirAjuste,
                    enabled = !uiState.procesandoAccion,
                    shape = FDShapes.Small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FDColors.Warning,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.height(38.dp)
                ) {
                    Icon(
                        Icons.Filled.Rule,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Registrar ajuste de cierre",
                        style = FDType.Label.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onAbrirIngreso,
                            enabled = !uiState.procesandoAccion,
                            shape = FDShapes.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Success,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(
                                Icons.Default.AddCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "+ Registrar Ingreso",
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }

                        Button(
                            onClick = onAbrirRetiro,
                            enabled = !uiState.procesandoAccion,
                            shape = FDShapes.Small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = FDColors.Error,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Icon(
                                Icons.Default.RemoveCircle,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                "- Registrar Retiro",
                                style = FDType.Label.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onAbrirAjuste,
                        enabled = !uiState.procesandoAccion,
                        shape = FDShapes.Small,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.height(38.dp)
                    ) {
                        Icon(
                            Icons.Filled.Rule,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = FDColors.Warning
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            "Registrar ajuste de cierre",
                            style = FDType.Label.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.Warning
                            )
                        )
                    }
                }
            }
        }

        if (uiState.movimientos.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                POSEmptyState(
                    icono = Icons.AutoMirrored.Filled.CompareArrows,
                    titulo = "Sin movimientos registrados",
                    subtitulo = "Las ventas, ingresos y retiros de este turno aparecerán aquí en vivo."
                )
            }
        } else {
            Surface(
                color = FDColors.InputBackground.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "HORA",
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.weight(0.8f)
                    )
                    Text(
                        "TIPO",
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "MOTIVO / REFERENCIA",
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.weight(2f)
                    )
                    Text(
                        "MONTO",
                        style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Black),
                        color = FDColors.TextTertiary,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.End
                    )
                }
            }

            val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(uiState.movimientos) { mov ->
                    val tipoBadge = when (mov.tipo) {
                        MovimientoCaja.TIPO_VENTA -> TipoEstadoFarmadon.NEUTRO
                        MovimientoCaja.TIPO_INGRESO -> TipoEstadoFarmadon.EXITO
                        MovimientoCaja.TIPO_RETIRO -> TipoEstadoFarmadon.PELIGRO
                        MovimientoCaja.TIPO_DEVOLUCION -> TipoEstadoFarmadon.ALERTA
                        MovimientoCaja.TIPO_AJUSTE_CIERRE -> TipoEstadoFarmadon.ALERTA
                        else -> TipoEstadoFarmadon.NEUTRO
                    }
                    val textoBadge = if (mov.esAjusteCierre()) "AJUSTE DE CIERRE" else mov.tipo
                    val textoMotivo = if (mov.esAjusteCierre() && mov.observacion.isNotBlank()) {
                        "${mov.motivo} · ${mov.observacion}"
                    } else {
                        mov.motivo.ifBlank { mov.referenciaNumero.ifBlank { "Operación de caja" } }
                    }

                    val horaTexto = if (mov.fechaMs > 0L) fmtHora.format(Date(mov.fechaMs)) else "--:--"

                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Small,
                        border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                horaTexto,
                                style = FDType.Caption.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(0.8f)
                            )
                            Box(modifier = Modifier.weight(1f)) {
                                POSBadge(texto = textoBadge, tipo = tipoBadge)
                            }
                            Text(
                                textoMotivo,
                                style = FDType.Body.copy(fontSize = 12.5.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(2f)
                            )
                            Text(
                                formatearMoneda(mov.monto),
                                style = FDType.Numeric.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (mov.monto >= 0) FDColors.TextPrimary else FDColors.Error
                                ),
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.End
                            )
                        }
                    }
                }
            }
        }
    }
}
