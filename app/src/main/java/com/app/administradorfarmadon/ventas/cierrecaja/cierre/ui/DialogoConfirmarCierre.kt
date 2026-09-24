package com.app.administradorfarmadon.ventas.cierrecaja.cierre.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import java.util.Locale
import kotlin.math.abs

/**
 * Diálogo de confirmación para liquidar y cerrar el turno de caja.
 */
@Composable
fun DialogoConfirmarCierre(
    simboloMoneda: String,
    esperado: Double,
    contado: Double,
    diferencia: Double,
    esCierreCiego: Boolean = false,
    observaciones: String,
    procesando: Boolean,
    error: String?,
    ventasEnPausa: Int = 0,
    onDismiss: () -> Unit,
    onConfirmar: () -> Unit
) {
    fun formatearMoneda(monto: Double) = String.format(Locale.US, "%s %.2f", simboloMoneda, monto)

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = "Confirmar Cierre de Caja",
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    if (esCierreCiego) "Confirma el conteo físico de gaveta para liquidar el turno a ciegas:"
                    else "Revisa los montos finales antes de cerrar definitivamente el turno de atención:",
                    style = FDType.Body.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )

                if (error != null) {
                    Text(
                        error,
                        style = FDType.Caption.copy(
                            color = FDColors.Error,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Surface(
                    color = FDColors.InputBackground,
                    shape = FDShapes.Small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!esCierreCiego) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Efectivo Esperado:",
                                    style = FDType.Body.copy(fontSize = 12.5.sp),
                                    color = FDColors.TextSecondary
                                )
                                Text(
                                    formatearMoneda(esperado),
                                    style = FDType.Numeric.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "Efectivo Contado:",
                                style = FDType.Body.copy(fontSize = 12.5.sp),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                formatearMoneda(contado),
                                style = FDType.Numeric.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            )
                        }

                        if (!esCierreCiego) {
                            HorizontalDivider(
                                color = FDColors.Border.copy(alpha = 0.5f),
                                thickness = 0.5.dp
                            )

                            val colorDif = if (abs(diferencia) < 0.01) FDColors.Success else FDColors.Error
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "Diferencia:",
                                    style = FDType.Body.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = colorDif
                                )
                                Text(
                                    formatearMoneda(diferencia),
                                    style = FDType.Numeric.copy(
                                        fontWeight = FontWeight.Black,
                                        fontSize = 14.sp,
                                        color = colorDif
                                    )
                                )
                            }
                        } else {
                            Text(
                                "Modalidad Entrega Ciega: la diferencia teórica se revelará en el reporte al cerrar.",
                                style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary)
                            )
                        }
                    }
                }

                if (observaciones.isNotBlank()) {
                    Text(
                        "Nota: \"$observaciones\"",
                        style = FDType.Caption.copy(color = FDColors.TextTertiary)
                    )
                }

                if (ventasEnPausa > 0) {
                    Surface(
                        color = FDColors.Warning.copy(alpha = 0.1f),
                        shape = FDShapes.Small,
                        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            "Tienes $ventasEnPausa venta${if (ventasEnPausa == 1) "" else "s"} en pausa. Resuélvela${if (ventasEnPausa == 1) "" else "s"} en Nueva Venta antes de cerrar.",
                            style = FDType.Caption.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.Warning,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

            }
        },
        acciones = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !procesando,
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp),
                shape = FDShapes.Small
            ) {
                Text(
                    "Revisar",
                    color = FDColors.TextSecondary,
                    style = FDType.Label.copy(fontSize = 12.sp)
                )
            }
            Button(
                onClick = onConfirmar,
                enabled = !procesando && ventasEnPausa == 0,
                modifier = Modifier
                    .weight(1.4f)
                    .height(40.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
            ) {
                if (procesando) {
                    CircularProgressIndicator(
                        color = FDColors.PrimaryText,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "CONFIRMAR CIERRE",
                        style = FDType.Label.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }
        }
    )
}
