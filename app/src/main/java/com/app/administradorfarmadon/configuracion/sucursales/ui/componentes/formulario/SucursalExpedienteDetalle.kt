package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.UbicacionPasoMapaUberStyle
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CampoEtiquetaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Ficha de la sede abierta con el aspecto de Ajustes de iOS.
 *
 * Nombre y código arriba, luego el estado operativo con su interruptor, y
 * debajo los datos en filas de etiqueta → valor separadas por líneas de pelo.
 * Si la sede está en mantenimiento, se dice qué consecuencia tiene, sin
 * alarmar.
 *
 * @param state Estado canónico del módulo.
 * @param esPrincipal true si es la sede principal (no se puede desactivar).
 * @param onFieldChanged Aviso de cambio al editar responsable o teléfono.
 * @param onActivaChanged Aviso al activar o desactivar la sede.
 * @param onAddressSelected Aviso con la dirección elegida en el mapa.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalExpedienteDetalle(
    state: SucursalesUiState,
    esPrincipal: Boolean,
    onFieldChanged: (String, String) -> Unit,
    onActivaChanged: (Boolean) -> Unit,
    onAddressSelected: (String, Double?, Double?) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusManager = LocalFocusManager.current
    val controllerViora = LocalVioraKeyboardController.current
    val focusResponsable = remember { FocusRequester() }
    val focusTelefono = remember { FocusRequester() }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── Identificación ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = Icons.Default.Storefront,
                color = EstiloApple.acento
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = state.formNombre.ifBlank { "Sede" },
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (esPrincipal) {
                        InsigniaCapsula(
                            texto = "Principal",
                            color = EstiloApple.grafito
                        )
                    }
                }
                Text(
                    text = "Código interno: ${state.formCodigoInterno.ifBlank { "SEDE-01" }}",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // ── Estado operativo (solo en multisede o sedes secundarias) ──
        if (state.planPermiteMultiSede || !esPrincipal || !state.formActiva) {
            LineaFina()

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Estado operativo",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = if (state.formActiva) {
                            "La sede está operando con normalidad."
                        } else {
                            "En mantenimiento: el personal fijo no puede ingresar."
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = if (state.formActiva) FDColors.TextSecondary else EstiloApple.ambar,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                InterruptorApple(
                    activo = state.formActiva,
                    onToggle = { onActivaChanged(!state.formActiva) },
                    enabled = !esPrincipal
                )
            }
        }

        // Consecuencia visible: apagar la sede congela el acceso de su personal fijo.
        if (!state.formActiva) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        EstiloApple.ambar.copy(alpha = 0.10f),
                        RoundedCornerShape(12.dp)
                    )
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Storefront,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.width(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Mientras esté en mantenimiento, los colaboradores fijos de esta sede no podrán ingresar ni operar hasta que la reactives.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextPrimary
                )
            }
        }

        LineaFina()

        // ── Datos de contacto editables y dirección registrada ──
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            CampoEtiquetaApple(
                valor = state.formResponsable,
                onValorCambio = { onFieldChanged("responsable", it) },
                etiqueta = "Administrador responsable",
                placeholder = "Nombre del encargado de la sede",
                iconoInicio = Icons.Default.Person,
                textoError = state.formErrores["responsable"],
                habilitado = !state.guardando,
                accionTeclado = ImeAction.Next,
                alSiguiente = { focusTelefono.requestFocus() },
                mostrarLimpiar = true,
                campoModifier = Modifier.focusRequester(focusResponsable)
            )
            CampoEtiquetaApple(
                valor = state.formTelefono,
                onValorCambio = { nuevo ->
                    onFieldChanged("telefono", nuevo.filter { it.isDigit() || it == '+' || it == ' ' })
                },
                etiqueta = "Teléfono de contacto",
                placeholder = "987 654 321",
                teclado = KeyboardType.Phone,
                iconoInicio = Icons.Default.Phone,
                textoError = state.formErrores["telefono"],
                habilitado = !state.guardando,
                accionTeclado = ImeAction.Done,
                alListo = {
                    controllerViora?.cerrar()
                    focusManager.clearFocus(force = true)
                },
                mostrarLimpiar = true,
                campoModifier = Modifier.focusRequester(focusTelefono)
            )
            DatoFilaApple(
                etiqueta = "Dirección fiscal registrada",
                valor = state.formDireccion.ifBlank { "Dirección no registrada" }
            )
        }

        val sedeSeleccionada = state.sucursalSeleccionada
        if (sedeSeleccionada != null && sedeSeleccionada.serieBoleta.isNotBlank()) {
            LineaFina()
            Column {
                DatoFilaApple(
                    etiqueta = "Series de comprobantes",
                    valor = "Serie ${sedeSeleccionada.serieBoleta} · ${sedeSeleccionada.serieFactura} · ${sedeSeleccionada.serieNotaCreditoBoleta} · ${sedeSeleccionada.serieNotaCreditoFactura}"
                )
            }
        }

        // ── Mapa de geolocalización ──
        UbicacionPasoMapaUberStyle(
            direccionActual = state.formDireccion,
            latitudActual = state.formLatitud,
            longitudActual = state.formLongitud,
            onUbicacionSeleccionada = { direccion, lat, lng ->
                onAddressSelected(direccion, lat, lng)
            },
            s = com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa(),
            esModoEdicionEstatico = true
        )
    }
}
