package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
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
    val focusObservacion = remember { FocusRequester() }
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current

    POSSideSheet(
        visible = true,
        onClose = { if (!procesando) onDismiss() },
        cerrable = !procesando,
        titulo = "Ajuste de Cierre",
        subtitulo = "Declara dinero que el turno no registró. Quedará marcado como AJUSTE DE CIERRE con tu nombre y la fecha real: no modifica el pasado.",
        ancho = 560.dp,
        acciones = {
            BotonPastilla(
                texto = "Cancelar",
                onClick = onDismiss,
                habilitado = !procesando,
                modifier = Modifier.weight(1f)
            )
            BotonPastilla(
                texto = if (procesando) "Guardando…" else "Guardar ajuste",
                onClick = {
                    val monto = MontoFormateador.normalizarMontoEstricto(montoTexto) ?: 0.0
                    onConfirmar(direccion, monto, motivoSel, observacionTexto.trim())
                },
                colorFondo = EstiloApple.ambar,
                habilitado = listo,
                cargando = procesando,
                modifier = Modifier.weight(1.4f)
            )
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
                        .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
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
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    ),
                    alSiguiente = { runCatching { focusObservacion.requestFocus() } },
                    mostrarLimpiar = true,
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
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    focusRequester = focusObservacion,
                    alListo = {
                        controllerViora?.cerrar()
                        focusManager.clearFocus(force = true)
                    },
                    mostrarLimpiar = true,
                    enabled = !procesando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    )
}
