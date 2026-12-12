package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino

/**
 * Panel izquierdo: directorio de sedes con el aspecto de iOS.
 *
 * Es una sola tarjeta blanca (negra carbón en modo oscuro) con borde de pelo.
 * Dentro viven el banner del plan, la lista de sedes separadas por líneas de
 * pelo y, al pie, la acción de crear una sede nueva.
 *
 * @param state Estado canónico del módulo.
 * @param onSeleccionarSucursal Aviso al elegir una sede de la lista.
 * @param onIniciarNuevaSucursal Aviso al querer registrar una sede nueva.
 * @param listState Estado del scroll de la lista.
 * @param isWide true en tablet horizontal y escritorio.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalesDirectorioPanel(
    state: SucursalesUiState,
    onSeleccionarSucursal: (Sucursal) -> Unit,
    onIniciarNuevaSucursal: () -> Unit,
    listState: LazyListState,
    isWide: Boolean,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (state.planPermiteMultiSede) "Directorio de sedes" else "Tu sede",
                    style = EstiloApple.tituloGrupo,
                    modifier = Modifier.weight(1f)
                )

                // Visible solo si el plan permite varias sedes (también con cupo lleno para explicar el tope).
                if (!isWide && state.planPermiteMultiSede && !state.limiteNoConfigurado) {
                    BotonPastilla(
                        texto = "Nueva",
                        onClick = onIniciarNuevaSucursal,
                        icono = Icons.Default.Add,
                        principal = true
                    )
                }
            }

            // Banner de Plan de Capacidad
            PlanCapacidadBanner(
                planNombre = state.planNombre,
                sedesOcupadas = state.sedesOcupadas,
                maxSucursales = state.maxSucursales,
                porcentaje = state.porcentajeOcupado,
                puedeCrearMas = state.puedeCrearMas,
                limiteNoConfigurado = state.limiteNoConfigurado,
                planPermiteMultiSede = state.planPermiteMultiSede,
                s = s
            )

            // Lista de Sedes
            if (state.cargando) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                        size = 22.dp,
                        strokeWidth = 2.8.dp,
                        color = EstiloApple.acento
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    flingBehavior = com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (state.esModoCreacion) {
                        item(key = "creacion_activa") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .background(EstiloApple.acento, RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    androidx.compose.material3.Icon(
                                        Icons.Default.Add,
                                        contentDescription = null,
                                        tint = androidx.compose.ui.graphics.Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Nueva Sede",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 15.sp,
                                            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                                        ),
                                        color = EstiloApple.acento
                                    )
                                    Text(
                                        text = "Completando dirección...",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                        color = FDColors.TextSecondary
                                    )
                                }
                            }
                            SeparadorFino()
                        }
                    }

                    itemsIndexed(state.sucursalesFiltradas, key = { _, sede -> sede.id }) { _, sede ->
                        val seleccionada = !state.esModoCreacion && state.sucursalSeleccionada?.id == sede.id
                        SucursalItemCard(
                            sucursal = sede,
                            estaSeleccionada = seleccionada,
                            onClick = { onSeleccionarSucursal(sede) }
                        )
                    }
                }
            }

            // Botón para Crear Nueva Sede en pantalla ancha: solo si el plan permite múltiples sedes.
            if (isWide && state.planPermiteMultiSede && !state.limiteNoConfigurado) {
                BotonPastilla(
                    texto = if (state.esModoCreacion) "Registrando sede..." else "Crear Nueva Sede",
                    onClick = onIniciarNuevaSucursal,
                    icono = Icons.Default.Add,
                    principal = true,
                    habilitado = !state.esModoCreacion && !state.cargando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
