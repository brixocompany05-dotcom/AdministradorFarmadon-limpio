package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.FDMotivoDropdown
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet

/**
 * Diálogo para registrar ingresos o retiros manuales de caja.
 */
@Composable
fun DialogoMovimientoCaja(
    tipo: String,
    simboloMoneda: String,
    procesando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirmarConObservacion: (Double, String, String) -> Unit
) {
    var montoTexto by remember { mutableStateOf("") }
    var motivoTexto by remember { mutableStateOf("") }
    var observacionTexto by remember { mutableStateOf("") }
    val esIngreso = tipo == MovimientoCaja.TIPO_INGRESO
    val titulo = if (esIngreso) "Registrar Ingreso de Efectivo" else "Registrar Retiro de Efectivo"
    val montoParsed = MontoFormateador.normalizarMontoEstricto(montoTexto)
    val montoValido = montoParsed != null
    val pideObservacion = motivoTexto.trim().startsWith("Otro", ignoreCase = true)
    val observacionOk = !pideObservacion || observacionTexto.trim().length >= 4

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = titulo,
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
                    val monto = MontoFormateador.normalizarMontoEstricto(montoTexto) ?: 0.0
                    val obs = observacionTexto.trim()
                    onConfirmarConObservacion(monto, motivoTexto, obs)
                },
                enabled = !procesando && montoValido && motivoTexto.isNotBlank() && observacionOk,
                modifier = Modifier
                    .weight(1.4f)
                    .height(42.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (esIngreso) FDColors.Success else FDColors.Error,
                    contentColor = Color.White
                )
            ) {
                if (procesando) {
                    CircularProgressIndicator(
                        color = Color.White,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        if (esIngreso) "+ GUARDAR INGRESO" else "- GUARDAR RETIRO",
                        style = FDType.Label.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = Color.White
                        )
                    )
                }
            }
        },
        contenido = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                    value = montoTexto,
                    onValueChange = { montoTexto = it },
                    label = "MONTO ($simboloMoneda)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                FDMotivoDropdown(
                    label = "MOTIVO",
                    motivos = CatalogoMotivosCaja.motivosPara(tipo),
                    seleccionado = motivoTexto,
                    onSeleccionar = { motivoTexto = it },
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                if (pideObservacion) {
                    FDTextField(
                        value = observacionTexto,
                        onValueChange = { observacionTexto = it },
                        label = "EXPLICA DE QUÉ SE TRATA",
                        placeholder = "Detalle obligatorio",
                        enabled = !procesando,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    )
}
