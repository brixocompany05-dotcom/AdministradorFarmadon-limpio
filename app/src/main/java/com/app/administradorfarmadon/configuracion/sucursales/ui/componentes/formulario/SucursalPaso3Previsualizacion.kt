package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DatoFilaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Previsualización de la sede antes de crearla, con el aspecto de iOS.
 *
 * Muestra, tal cual quedará, el nombre, el código, el responsable, el
 * teléfono y la ubicación, más los medios de pago marcados. Es una lectura
 * limpia: no es un botón ni un campo editable.
 *
 * @param state Estado canónico del módulo.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SucursalPaso3Previsualizacion(
    state: SucursalesUiState,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Previsualización de la sede",
            style = EstiloApple.tituloGrupo
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconoAjusteApple(
                        icono = Icons.Default.Storefront,
                        color = EstiloApple.acento
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = state.formNombre.ifBlank { "Nombre comercial de la sede" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Código interno: ${state.formCodigoInterno.ifBlank { "SEDE-0X" }}",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                }
            }

            Column {
                DatoFilaApple(
                    etiqueta = "Encargado",
                    valor = state.formResponsable.ifBlank { "No asignado" }
                )
                DatoFilaApple(
                    etiqueta = "Teléfono",
                    valor = state.formTelefono.ifBlank { "No registrado" }
                )
                DatoFilaApple(
                    etiqueta = "Ubicación",
                    valor = state.formDireccion.ifBlank { "Sin geolocalización" }
                )
            }

            Text(
                text = "Cobros habilitados (${state.formPagosSeleccionados.size})",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextSecondary
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val marcados = TIPOS_PAGO_FIJOS.filter { it.id in state.formPagosSeleccionados }
                if (marcados.isEmpty()) {
                    Text(
                        text = "Sin métodos seleccionados",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = EstiloApple.rojo
                    )
                } else {
                    marcados.forEach { metodo ->
                        InsigniaCapsula(
                            texto = metodo.nombre,
                            color = metodo.colorMarca
                        )
                    }
                }
            }
        }
    }
}
