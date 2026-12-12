package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.configuracion.sucursales.logica.TipoErrorGuardado
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalExpedienteDetalle
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalPanelFooter
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalPaso1Datos
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalPaso3Pagos
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalPaso3Previsualizacion
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario.SucursalWizardStepper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import org.osmdroid.config.Configuration

/**
 * Expediente de la sede con el aspecto de iOS.
 *
 * Es una tarjeta blanca (negra carbón en modo oscuro) con borde de pelo:
 * arriba el nombre de la sede y la X para cerrarla, en el medio el paso del
 * formulario o la ficha de la sede, y abajo las acciones.
 *
 * Cuando el guardado falla, el aviso dice la causa real (R28) y solo ofrece
 * "guardar de nuevo" cuando tiene sentido: si lo que falló fue la conexión.
 * En los demás casos, lo que wrote sigue en el formulario para corregirlo.
 *
 * @param state Estado canónico del módulo.
 * @param onFieldChanged Aviso de cambio en un campo del formulario.
 * @param onActivaChanged Aviso al activar o desactivar la sede.
 * @param onPagoSeleccionadoChanged Aviso al marcar un medio de pago.
 * @param onOpenMapPicker Aviso al abrir el selector de dirección.
 * @param onSiguientePaso Aviso al avanzar de paso.
 * @param onPasoAnterior Aviso al volver de paso.
 * @param onGuardar Aviso al guardar la sede.
 * @param onSolicitarEliminar Aviso al pedir la eliminación.
 * @param onCerrarPanel Aviso al cerrar el panel.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 * @param onAddressSelected Aviso con la dirección elegida en el mapa.
 */
@Composable
fun SucursalFormularioPanel(
    state: SucursalesUiState,
    onFieldChanged: (String, String) -> Unit,
    onActivaChanged: (Boolean) -> Unit,
    onPagoSeleccionadoChanged: (String, Boolean) -> Unit,
    onOpenMapPicker: () -> Unit,
    onSiguientePaso: () -> Unit,
    onPasoAnterior: () -> Unit,
    onGuardar: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    onCerrarPanel: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    onAddressSelected: (String, Double?, Double?) -> Unit = { _, _, _ -> }
) {
    val scrollState = rememberScrollState()
    val context = LocalContext.current
    val esPrincipal = state.sucursalSeleccionada?.esPrincipal == true
    val tecladoVioraVisible = LocalVioraKeyboardController.current?.visible == true

    LaunchedEffect(Unit) {
        Configuration.getInstance().userAgentValue = context.packageName
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // ── Cabecera ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Expediente de sede",
                        style = EstiloApple.tituloGrupo
                    )
                    Text(
                        text = if (state.esModoCreacion) "Nueva identificación" else state.formNombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista)
                        .clickable { onCerrarPanel() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Cerrar",
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            val scrollableBody = !(state.esModoCreacion && state.pasoActual == 2)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(
                        if (scrollableBody) {
                            Modifier
                                .verticalScroll(scrollState)
                                .padding(bottom = 24.dp)
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // ── Aviso de error con su causa real (R28) ──
                val error = state.errorGuardado
                if (error != null) {
                    AvisoErrorGuardado(
                        mensaje = error.mensaje,
                        esDefecto = error.tipo == TipoErrorGuardado.DEFECTO,
                        permiteReintentar = error.permiteReintentar,
                        onReintentar = onGuardar
                    )
                } else if (state.mensajeError != null) {
                    AvisoErrorGuardado(
                        mensaje = state.mensajeError,
                        esDefecto = false,
                        permiteReintentar = false,
                        onReintentar = onGuardar
                    )
                }

                if (state.esModoCreacion) {
                    SucursalWizardStepper(
                        pasoActual = state.pasoActual,
                        s = s
                    )

                    when (state.pasoActual) {
                        1 -> {
                            SucursalPaso1Datos(
                                state = state,
                                onFieldChanged = onFieldChanged,
                                onSiguientePaso = onSiguientePaso,
                                s = s
                            )
                        }

                        2 -> {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                UbicacionPasoMapaUberStyle(
                                    direccionActual = state.formDireccion,
                                    latitudActual = state.formLatitud,
                                    longitudActual = state.formLongitud,
                                    onUbicacionSeleccionada = { direccion, lat, lng ->
                                        onAddressSelected(direccion, lat, lng)
                                    },
                                    s = s
                                )
                                // Aviso de dirección (duplicada o inválida): sin esto,
                                // el error del mapa quedaba invisible para la persona.
                                state.formErrores["direccion"]?.let { errorDireccion ->
                                    Text(
                                        text = errorDireccion,
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                        color = EstiloApple.rojo
                                    )
                                }
                            }
                        }

                        3 -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                SucursalPaso3Pagos(
                                    formPagosSeleccionados = state.formPagosSeleccionados,
                                    errorPagos = state.formErrores["pagos"],
                                    onPagoSeleccionadoChanged = onPagoSeleccionadoChanged,
                                    s = s,
                                    modifier = Modifier.weight(1.1f)
                                )

                                SucursalPaso3Previsualizacion(
                                    state = state,
                                    s = s,
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                        }
                    }
                } else {
                    SucursalExpedienteDetalle(
                        state = state,
                        esPrincipal = esPrincipal,
                        onFieldChanged = onFieldChanged,
                        onActivaChanged = onActivaChanged,
                        onAddressSelected = onAddressSelected
                    )
                }
            }

            // Ocultar acciones inferiores mientras Viora está abierto para no estrangular la zona de escritura (R32/Skill 23).
            AnimatedVisibility(
                visible = !tecladoVioraVisible,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

                    // ── Acciones ──
                    SucursalPanelFooter(
                        state = state,
                        esPrincipal = esPrincipal,
                        onPasoAnterior = onPasoAnterior,
                        onSiguientePaso = onSiguientePaso,
                        onGuardar = onGuardar,
                        onSolicitarEliminar = onSolicitarEliminar,
                        s = s
                    )
                }
            }
        }
    }
}

/**
 * Aviso de error con el aspecto de iOS: caja de color, causa real escrita en
 * palabras simples y, solo cuando el fallo es temporal, la acción de volver a
 * intentarlo (R28).
 *
 * @param mensaje Causa real del fallo.
 * @param esDefecto true si la causa es del sistema y no del usuario.
 * @param permiteReintentar true si tiene sentido ofrecer "guardar de nuevo".
 * @param onReintentar Aviso al volver a guardar.
 */
@Composable
private fun AvisoErrorGuardado(
    mensaje: String,
    esDefecto: Boolean,
    permiteReintentar: Boolean,
    onReintentar: () -> Unit
) {
    val color = if (esDefecto) EstiloApple.rojo else EstiloApple.ambar
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = color.copy(alpha = 0.10f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .background(color.copy(alpha = 0.18f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Text(
                    text = mensaje,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
            }

            if (permiteReintentar) {
                BotonPastilla(
                    texto = "Guardar de nuevo",
                    onClick = onReintentar,
                    principal = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
