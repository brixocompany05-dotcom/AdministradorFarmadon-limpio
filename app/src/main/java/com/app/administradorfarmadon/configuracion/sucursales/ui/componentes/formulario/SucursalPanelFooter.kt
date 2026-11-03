package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesUiState
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Pie del expediente con el aspecto de iOS.
 *
 * Una sola acción principal por momento ("Siguiente", "Crear sede" o
 * "Guardar"), "Volver" como acción secundaria y "Eliminar" aparte en rojo,
 * porque borrar una sede es lo único destructivo de esta pantalla.
 *
 * @param state Estado canónico del módulo.
 * @param esPrincipal true si la sede es la principal (no se puede eliminar).
 * @param onPasoAnterior Aviso al volver de paso.
 * @param onSiguientePaso Aviso al avanzar de paso.
 * @param onGuardar Aviso al guardar la sede.
 * @param onSolicitarEliminar Aviso al pedir la eliminación.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalPanelFooter(
    state: SucursalesUiState,
    esPrincipal: Boolean,
    onPasoAnterior: () -> Unit,
    onSiguientePaso: () -> Unit,
    onGuardar: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!state.esModoCreacion && !esPrincipal) {
            BotonTexto(
                texto = "Eliminar sede",
                onClick = onSolicitarEliminar,
                color = EstiloApple.rojo
            )
        }

        if (state.esModoCreacion) {
            val puedePaso1 = state.formNombre.isNotBlank() && state.formTelefono.isNotBlank() && state.formResponsable.isNotBlank()
            val puedePaso2 = state.formLatitud != null && state.formLongitud != null && state.formDireccion.isNotBlank()
            val puedeFinalizar = state.formPagosSeleccionados.isNotEmpty() && puedePaso1 && puedePaso2
            val puedeContinuar = when (state.pasoActual) {
                1 -> puedePaso1 && !state.guardando
                2 -> puedePaso2 && !state.guardando
                else -> puedeFinalizar && !state.guardando
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.pasoActual > 1) {
                    BotonPastilla(
                        texto = "Volver",
                        onClick = onPasoAnterior,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (puedeContinuar) {
                    BotonPastilla(
                        texto = when (state.pasoActual) {
                            3 -> "Crear sede"
                            else -> "Siguiente"
                        },
                        onClick = if (state.pasoActual < 3) onSiguientePaso else onGuardar,
                        principal = true,
                        cargando = state.guardando,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            val puedeGuardar = !state.guardando && state.hayCambiosSinGuardar

            if (puedeGuardar) {
                BotonPastilla(
                    texto = "Guardar expediente",
                    onClick = onGuardar,
                    principal = true,
                    cargando = state.guardando,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
