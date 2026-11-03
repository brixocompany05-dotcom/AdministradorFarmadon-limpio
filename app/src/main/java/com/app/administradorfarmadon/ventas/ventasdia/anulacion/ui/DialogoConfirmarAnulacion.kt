package com.app.administradorfarmadon.ventas.ventasdia.anulacion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.compartido.ui.FDMotivoDropdown
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import java.util.Locale

/**
 * Diálogo de confirmación para la anulación atómica de una venta (R3, R14).
 * Modularizado dentro del subdominio de anulación.
 */
@Composable
fun DialogoConfirmarAnulacion(
    venta: Venta,
    simbolo: String,
    esDeTurnoCerrado: Boolean = false,
    procesando: Boolean,
    onDismiss: () -> Unit,
    onConfirmar: (motivo: String) -> Unit
) {
    var motivo by remember { mutableStateOf("") }
    val esValido = CatalogoMotivosCaja.esMotivoAnulacionValido(motivo) && !esDeTurnoCerrado

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = "Anular Venta ${venta.numeroCompleto}",
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (esDeTurnoCerrado) {
                    Surface(
                        color = FDColors.Warning.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, FDColors.Warning),
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Anulación bloqueada (Turno Cerrado)",
                                style = FDType.Body.copy(fontWeight = FontWeight.Black, fontSize = 12.sp),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                "Esta venta pertenece a un turno ya cerrado. Para no descuadrar el balance de la caja actual, no se permite su anulación directa. Registre una DEVOLUCIÓN (Nota de Crédito) en su lugar.",
                                style = FDType.Caption,
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                } else {
                    Surface(
                        color = FDColors.Error.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                        shape = FDShapes.Small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "Esta acción anulará la venta por completo:",
                                style = FDType.Body.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                                color = FDColors.Error
                            )
                            Text("• Todo el stock consumido regresará a los lotes originales.", style = FDType.Caption, color = FDColors.TextPrimary)
                            Text("• Se registrará la salida del dinero ($simbolo ${String.format(Locale.US, "%.2f", venta.total)}) en la caja abierta.", style = FDType.Caption, color = FDColors.TextPrimary)
                            Text("• Se generará el comprobante fiscal de baja correspondiente.", style = FDType.Caption, color = FDColors.TextPrimary)
                        }
                    }
                }

                if (!esDeTurnoCerrado) {
                    Text(
                        "Elige el motivo de la anulación:",
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextSecondary
                    )

                    FDMotivoDropdown(
                        label = "Motivo",
                        motivos = CatalogoMotivosCaja.MOTIVOS_ANULACION,
                        seleccionado = motivo,
                        onSeleccionar = { motivo = it },
                        enabled = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        acciones = {
            if (!esDeTurnoCerrado) {
                Button(
                    onClick = { if (esValido && !procesando) onConfirmar(motivo) },
                    enabled = esValido && !procesando,
                    modifier = Modifier.weight(1.4f),
                    colors = ButtonDefaults.buttonColors(containerColor = FDColors.Error),
                    shape = FDShapes.Small
                ) {
                    if (procesando) {
                        CircularProgressIndicator(color = FDColors.PearlWhite, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Anulando...", style = FDType.Label.copy(fontWeight = FontWeight.Black))
                    } else {
                        Text("Confirmar anulación", style = FDType.Label.copy(fontWeight = FontWeight.Black))
                    }
                }
            }
            OutlinedButton(
                onClick = onDismiss,
                enabled = !procesando,
                modifier = Modifier.weight(1f),
                shape = FDShapes.Small
            ) {
                Text(if (esDeTurnoCerrado) "Entendido" else "Cancelar", style = FDType.Label.copy(fontWeight = FontWeight.Bold))
            }
        }
    )
}
