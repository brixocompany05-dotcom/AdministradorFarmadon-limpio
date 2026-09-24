package com.app.administradorfarmadon.ventas.cierrecaja.apertura.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet

/**
 * Diálogo modular para el registro de apertura de caja y asignación de fondo inicial.
 */
@Composable
fun DialogoAperturaCaja(
    simboloMoneda: String,
    procesando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirmar: (Double) -> Unit
) {
    var fondoTexto by remember { mutableStateOf("0.00") }
    val fondoParsed = MontoFormateador.normalizarMontoPositivo(fondoTexto)
    val fondoValido = fondoParsed != null

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = "Apertura de Caja",
        subtitulo = "Ingresa el fondo inicial en efectivo con el que se inicia la atención en mostrador.",
        ancho = 560.dp,
        acciones = {
            OutlinedButton(
                onClick = onDismiss,
                enabled = !procesando,
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp),
                shape = FDShapes.Small
            ) {
                Text(
                    "Cancelar",
                    color = FDColors.TextSecondary,
                    style = FDType.Label.copy(fontSize = 12.sp)
                )
            }
            Button(
                onClick = {
                    val fondo = MontoFormateador.normalizarMontoPositivo(fondoTexto) ?: 0.0
                    onConfirmar(fondo)
                },
                enabled = !procesando && fondoValido,
                modifier = Modifier
                    .weight(1.4f)
                    .height(42.dp),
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
                        "ABRIR CAJA",
                        style = FDType.Label.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp
                        )
                    )
                }
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (error != null) {
                    Text(
                        error,
                        style = FDType.Caption.copy(
                            color = FDColors.Error,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                FDTextField(
                    value = fondoTexto,
                    onValueChange = { fondoTexto = it },
                    label = "FONDO INICIAL ($simboloMoneda)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
