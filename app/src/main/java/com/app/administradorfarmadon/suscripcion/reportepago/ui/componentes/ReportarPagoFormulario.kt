package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.X
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoUiState

/**
 * Formulario único de pago: monto, cuenta oficial y número de operación.
 *
 * La cuenta se muestra como dato de lectura con sus botones de copiar; no es
 * un botón ni un paso aparte. La única acción principal es enviar la constancia.
 * La nota aparece solo cuando BRIXO observó el comprobante o cuando la persona
 * decide agregarla.
 *
 * @param uiState Estado actual del reporte.
 * @param onRecargarDatos Reintenta cargar cuentas, plan y última constancia.
 * @param onLimpiarError Descarta el error de envío mostrado.
 * @param onBancoSeleccionado Recibe el banco elegido por la persona.
 * @param onNumeroOperacionCambiado Recibe cada cambio del número de operación.
 * @param onNotaAclaratoriaCambiada Recibe cada cambio de la nota.
 * @param modifier Ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoFormulario(
    uiState: ReportarPagoUiState,
    onRecargarDatos: () -> Unit,
    onLimpiarError: () -> Unit,
    onBancoSeleccionado: (String) -> Unit,
    onNumeroOperacionCambiado: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val ultimaSolicitud = uiState.ultimaSolicitud

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Observación previa de BRIXO
        if (uiState.estaObservada) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp)
            ) {
                Text(
                    text = "BRIXO observó tu comprobante",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = ultimaSolicitud?.mensajeBrixo?.ifBlank { null }
                        ?: "Revisa la observación y envía el número correcto.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    lineHeight = 17.sp
                )
            }
        }

        // Error de carga de datos de BRIXO
        val errorCarga = uiState.errorCargaDatos
        if (!errorCarga.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorCarga,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                BotonTexto(
                    texto = "Reintentar",
                    onClick = onRecargarDatos,
                    color = EstiloApple.ambar
                )
            }
        }

        // Error al reportar
        val errorEnvio = uiState.errorMensaje
        if (!errorEnvio.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.rojo.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = errorEnvio,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                BotonTexto(
                    texto = "Entendido",
                    onClick = onLimpiarError,
                    color = EstiloApple.rojo
                )
            }
        }

        Text(
            text = "Paga a esta cuenta",
            style = EstiloApple.tituloGrupo
        )

        if (uiState.canalesPago.metodosActivos.size > 1 && uiState.bancoSeleccionado.isBlank()) {
            Text(
                text = "Toca la cuenta que usaste.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }

        ReportarPagoCuentasBrixo(
            canalesPago = uiState.canalesPago,
            bancoSeleccionado = uiState.bancoSeleccionado,
            onSeleccionarBanco = onBancoSeleccionado
        )

        CampoOperacionApple(
            valor = uiState.numeroOperacion,
            onValorCambiado = onNumeroOperacionCambiado
        )

    }
}

/**
 * Campo real de texto para el número de operación, conectado al teclado
 * propio Viora para capturar códigos numéricos o alfanuméricos de banco/Yape.
 *
 * @param valor Número escrito por la persona.
 * @param onValorCambiado Recibe el texto nuevo, venga del campo o del teclado.
 */
@Composable
private fun CampoOperacionApple(
    valor: String,
    onValorCambiado: (String) -> Unit
) {
    val controllerViora = LocalVioraKeyboardController.current
    val focusManager = LocalFocusManager.current
    val estadoOperacion = rememberTextoSincronizado(valor, onValorCambiado)
    val textoVisible = estadoOperacion.value.text
    val cerrarTeclado = {
        controllerViora?.cerrar()
        focusManager.clearFocus(force = true)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .visibleSobreTeclado(78.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Número de operación",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        BasicTextFieldAutoAjustable(
            value = estadoOperacion.value,
            onValueChange = { nuevo ->
                estadoOperacion.onValueChange(nuevo)
                controllerViora?.actualizarCursor(
                    idCampo = "suscripcion_numero_operacion",
                    posicion = nuevo.selection.end,
                    nuevoTexto = nuevo.text
                )
            },
            singleLine = true,
            textStyle = EstiloApple.cuerpo.copy(
                fontSize = 14.sp,
                color = FDColors.TextPrimary
            ),
            cursorBrush = SolidColor(EstiloApple.acento),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { cerrarTeclado() }),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .vioraKeyboard(
                    idCampo = "suscripcion_numero_operacion",
                    etiqueta = "Número de operación",
                    valorActual = textoVisible,
                    modo = ModoTecladoViora.CODIGO_DOCUMENTO,
                    placeholder = "Ej. 0012345678",
                    longitudMaxima = 40,
                    cerrarAlListo = true,
                    alListo = cerrarTeclado,
                    cursorInicial = estadoOperacion.value.selection.end,
                    alCambiarValor = { estadoOperacion.onTextoDirecto(it) }
                ),
            decorationBox = { innerTextField ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            EstiloApple.fondoCampo,
                            RoundedCornerShape(EstiloApple.radioCampo)
                        )
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (textoVisible.isEmpty()) {
                            Text(
                                text = "Ej. 0012345678",
                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                        innerTextField()
                    }
                    if (textoVisible.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { estadoOperacion.onTextoDirecto("") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Limpiar número de operación",
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        )
        Text(
            text = "Está en el comprobante de tu banco o Yape",
            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
            color = FDColors.TextTertiary
        )
    }
}


