package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.foundation.background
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
import com.app.administradorfarmadon.ventas.cierrecaja.arqueo.ui.TabMiniArqueo
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.MontoFormateador
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.FDMotivoDropdown
import com.app.administradorfarmadon.ventas.compartido.ui.FDTextField
import com.app.administradorfarmadon.ventas.compartido.ui.POSSideSheet

/**
 * Diálogo para registrar Ajustes de Cierre (incidencias financieras, diferencias de inventario, etc.).
 */
@Composable
fun DialogoAjusteCierre(
    simboloMoneda: String,
    direccion: String,
    onDireccionChange: (String) -> Unit,
    procesando: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onConfirmar: (direccion: String, monto: Double, motivo: String, observacion: String) -> Unit
) {
    var montoTexto by remember { mutableStateOf("") }
    var motivoSel by remember { mutableStateOf("") }
    var observacionTexto by remember { mutableStateOf("") }
    val montoParsed = MontoFormateador.normalizarMontoEstricto(montoTexto)
    val montoValido = montoParsed != null && montoParsed > 0.0
    val esSuma = direccion == MovimientoCaja.AJUSTE_SUMA
    val listo = !procesando && montoValido && motivoSel.isNotBlank() && observacionTexto.trim().length >= 4

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = "Ajuste de Cierre",
        subtitulo = "Declara dinero que el turno no registró. Quedará marcado como AJUSTE DE CIERRE con tu nombre y la fecha real: no modifica el pasado.",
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
                    onConfirmar(direccion, monto, motivoSel, observacionTexto.trim())
                },
                enabled = listo,
                modifier = Modifier
                    .weight(1.4f)
                    .height(42.dp),
                shape = FDShapes.Small,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Warning,
                    contentColor = FDColors.PearlWhite
                )
            ) {
                if (procesando) {
                    CircularProgressIndicator(
                        color = FDColors.PearlWhite,
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        "Guardar ajuste",
                        style = FDType.Label.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = FDColors.PearlWhite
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

                // Selector de Dirección
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FDColors.InputBackground, FDShapes.Small)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TabMiniArqueo(
                        "Suma a caja",
                        esSuma,
                        modifier = Modifier.weight(1f),
                        enabled = !procesando
                    ) { onDireccionChange(MovimientoCaja.AJUSTE_SUMA) }
                    TabMiniArqueo(
                        "Sale de caja",
                        !esSuma,
                        modifier = Modifier.weight(1f),
                        enabled = !procesando
                    ) { onDireccionChange(MovimientoCaja.AJUSTE_RESTA) }
                }

                FDTextField(
                    value = montoTexto,
                    onValueChange = { montoTexto = it },
                    label = "Monto ($simboloMoneda)",
                    placeholder = "0.00",
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                FDMotivoDropdown(
                    label = "Motivo",
                    motivos = CatalogoMotivosCaja.MOTIVOS_AJUSTE,
                    seleccionado = motivoSel,
                    onSeleccionar = { motivoSel = it },
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )

                FDTextField(
                    value = observacionTexto,
                    onValueChange = { observacionTexto = it },
                    label = "Observación (obligatoria)",
                    placeholder = "Qué se corrigió y por qué…",
                    singleLine = false,
                    minLines = 2,
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
