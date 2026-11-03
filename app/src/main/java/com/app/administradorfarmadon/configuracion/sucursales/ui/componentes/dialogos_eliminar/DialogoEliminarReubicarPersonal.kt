package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.dialogos_eliminar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.DialogoHojaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Paso 2 de la eliminación: a qué sede se reubica al personal, con el
 * aspecto de iOS.
 *
 * Dos caminos con radio estilo iOS: llevarlos todos a la misma sede o
 * asignarlos uno por uno. Al final, una sola acción principal.
 *
 * @param nombreSucursal Nombre de la sede a eliminar.
 * @param colaboradores Personal fijo que se reubica.
 * @param sedesDisponibles Sedes donde el personal puede reubicarse.
 * @param subOpcionReubicar Sub-opción elegida ("TODOS_IGUAL" / "INDIVIDUAL").
 * @param sedeDestinoTodosId Sede destino cuando se reubica todo el personal.
 * @param mapaDestinoIndividual Destino de cada persona cuando se reubican por separado.
 * @param planPermiteMultiSede true si el plan permite trabajar en varias sedes.
 * @param onSetSubOpcionReubicar Aviso al cambiar la sub-opción.
 * @param onSetSedeDestinoTodos Aviso al elegir la sede destino de todo el personal.
 * @param onSetSedeDestinoIndividual Aviso al elegir la sede destino de una persona.
 * @param onVolverPaso Aviso al volver al paso anterior.
 * @param onConfirmarEliminar Aviso al confirmar la eliminación.
 * @param onDismiss Aviso al cerrar el diálogo.
 */
@Composable
fun DialogoEliminarReubicarPersonal(
    nombreSucursal: String,
    colaboradores: List<ColaboradorItem>,
    sedesDisponibles: List<Sucursal>,
    subOpcionReubicar: String,
    sedeDestinoTodosId: String,
    mapaDestinoIndividual: Map<String, String>,
    planPermiteMultiSede: Boolean = false,
    onSetSubOpcionReubicar: (String) -> Unit,
    onSetSedeDestinoTodos: (String) -> Unit,
    onSetSedeDestinoIndividual: (String, String) -> Unit,
    onVolverPaso: () -> Unit,
    onConfirmarEliminar: () -> Unit,
    onDismiss: () -> Unit
) {
    DialogoHojaApple(onDismissRequest = onDismiss) {
        Text(
            text = "Paso 2 de 2",
            style = EstiloApple.tituloGrupo,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Destino del personal",
            style = EstiloApple.cuerpo.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = "Selecciona cómo reubicar al personal de \"$nombreSucursal\":",
            style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FilaRadioApple(
                etiqueta = "Reubicar a todos a la misma sede",
                seleccionada = subOpcionReubicar == "TODOS_IGUAL",
                onClick = { onSetSubOpcionReubicar("TODOS_IGUAL") }
            )

            if (subOpcionReubicar == "TODOS_IGUAL") {
                SelectorSucursalApple(
                    label = "Sede destino para todo el personal",
                    sucursales = sedesDisponibles,
                    sucursalSeleccionadaId = sedeDestinoTodosId,
                    planPermiteMultiSede = planPermiteMultiSede,
                    onSucursalSelected = onSetSedeDestinoTodos
                )
            }

            FilaRadioApple(
                etiqueta = "Asignar individualmente por colaborador",
                seleccionada = subOpcionReubicar == "INDIVIDUAL",
                onClick = { onSetSubOpcionReubicar("INDIVIDUAL") }
            )

            if (subOpcionReubicar == "INDIVIDUAL") {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                ) {
                    colaboradores.forEach { colab ->
                        val actualId = mapaDestinoIndividual[colab.id] ?: sedeDestinoTodosId
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "${colab.nombre} (${colab.rol})",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            SelectorSucursalApple(
                                label = "",
                                sucursales = sedesDisponibles,
                                sucursalSeleccionadaId = actualId,
                                planPermiteMultiSede = planPermiteMultiSede,
                                onSucursalSelected = { nuevaId ->
                                    onSetSedeDestinoIndividual(colab.id, nuevaId)
                                }
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonPastilla(
                texto = "Volver",
                onClick = onVolverPaso,
                modifier = Modifier.weight(1f)
            )
            BotonPastilla(
                texto = "Confirmar y eliminar",
                onClick = onConfirmarEliminar,
                principal = true,
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}

/**
 * Fila con radio estilo iOS: el círculo se pinta de azul con un punto blanco
 * cuando está elegida.
 *
 * @param etiqueta Texto de la opción.
 * @param seleccionada true si esta opción está elegida.
 * @param onClick Aviso al elegir la opción.
 */
@Composable
private fun FilaRadioApple(
    etiqueta: String,
    seleccionada: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(20.dp)
                .border(
                    width = 1.5.dp,
                    color = if (seleccionada) EstiloApple.acento else EstiloApple.grisIcono,
                    shape = CircleShape
                )
                .background(
                    if (seleccionada) EstiloApple.acento else androidx.compose.ui.graphics.Color.Transparent,
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (seleccionada) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(androidx.compose.ui.graphics.Color.White, CircleShape)
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        Text(
            text = etiqueta,
            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * Selector de sede con el aspecto de iOS: campo gris con la flecha del
 * desplegable y un menú con el visto bueno a la derecha.
 *
 * @param label Nombre del campo (vacío si no lo tiene).
 * @param sucursales Sedes disponibles.
 * @param sucursalSeleccionadaId Id de la sede elegida.
 * @param planPermiteMultiSede true si el plan permite "Todas las sedes".
 * @param onSucursalSelected Aviso con la sede elegida.
 */
@Composable
private fun SelectorSucursalApple(
    label: String,
    sucursales: List<Sucursal>,
    sucursalSeleccionadaId: String,
    planPermiteMultiSede: Boolean,
    onSucursalSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    val nombreActual = sucursales.find { it.id == sucursalSeleccionadaId }?.nombre
        ?: if (sucursalSeleccionadaId == "todas" && planPermiteMultiSede) {
            "Todas las Sedes (Itinerante)"
        } else {
            sucursales.firstOrNull { it.esPrincipal }?.nombre ?: "Sede Principal"
        }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label.isNotBlank()) {
            Text(
                text = label,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(EstiloApple.fondoCampo)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = nombreActual,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = EstiloApple.grisIcono,
                    modifier = Modifier.size(18.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                shape = RoundedCornerShape(14.dp),
                containerColor = EstiloApple.fondoTarjeta,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                modifier = Modifier.border(0.5.dp, FDColors.Border, RoundedCornerShape(14.dp))
            ) {
                if (planPermiteMultiSede) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = "Todas las Sedes (Itinerante)",
                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp)
                            )
                        },
                        onClick = {
                            onSucursalSelected("todas")
                            expanded = false
                        },
                        trailingIcon = {
                            if (sucursalSeleccionadaId == "todas") {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                }
                sucursales.forEach { sede ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = sede.nombre,
                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp)
                            )
                        },
                        onClick = {
                            onSucursalSelected(sede.id)
                            expanded = false
                        },
                        trailingIcon = {
                            if (sucursalSeleccionadaId == sede.id) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
