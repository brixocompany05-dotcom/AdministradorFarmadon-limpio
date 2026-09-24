package com.app.administradorfarmadon.ventas.devoluciones.reembolso.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet
import com.app.administradorfarmadon.ventas.devoluciones.logica.ResumenRevision

/**
 * Hoja de revisión previa a devolver o cambiar (prevención).
 * Nada se ejecuta aquí: CANCELAR cierra sin tocar nada; el SÍ ejecuta.
 */
@Composable
fun HojaRevisionDevolucion(
    resumen: ResumenRevision?,
    ocupado: Boolean,
    onCancelar: () -> Unit,
    onConfirmar: () -> Unit
) {
    POSSideSheet(
        visible = resumen != null,
        onClose = onCancelar,
        cerrable = !ocupado,
        titulo = resumen?.titulo.orEmpty(),
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                resumen?.lineas?.forEach { linea ->
                    if (linea.valor.isBlank()) return@forEach
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            linea.etiqueta,
                            style = FDType.Caption,
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(0.9f)
                        )
                        Text(
                            linea.valor,
                            style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.weight(1.4f)
                        )
                    }
                }
            }
        },
        acciones = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelar,
                    enabled = !ocupado,
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = FDShapes.Small
                ) {
                    Text("CANCELAR", color = FDColors.TextPrimary, style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                }
                Button(
                    onClick = onConfirmar,
                    enabled = !ocupado,
                    modifier = Modifier.weight(1.3f).height(42.dp),
                    shape = FDShapes.Small,
                    colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                ) {
                    Text(resumen?.textoBotonSi.orEmpty(), style = FDType.Label.copy(fontWeight = FontWeight.Black))
                }
            }
        }
    )
}
