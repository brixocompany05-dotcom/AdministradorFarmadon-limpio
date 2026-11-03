package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Pestaña 2 del Formulario: ACCESO (rol en la farmacia, matriz de
 * herramientas y sede asignada), con el aspecto de iOS.
 *
 * El interruptor On/Off en fichas existentes NO cambia directo: tocarlo pide
 * confirmación con el diálogo de suspensión ([onSolicitarSuspender]) y la
 * puerta dedicada aplica el cambio. Solo al crear se marca directo, porque
 * ahí es el valor inicial y no una suspensión en vivo. En recontratación
 * el interruptor se muestra quieto en On: la reactivación ocurre al guardar.
 *
 * @param state Estado canónico del módulo.
 * @param esPropioFormulario true si es la cuenta con la que se entró.
 * @param onRolSelected Aviso con el rol elegido.
 * @param onSucursalSelected Aviso con la sede elegida.
 * @param onAccesoChanged Aviso al cambiar el acceso en alta.
 * @param onSolicitarSuspender Aviso al pedir la suspensión (pide confirmación).
 * @param onPermisoModuloChanged Aviso al activar o desactivar una herramienta.
 * @param onToggleTodosPermisos Aviso para activar o desactivar todas.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun UsuarioPasoAccesoPermisos(
    state: UsuariosUiState,
    esPropioFormulario: Boolean,
    onRolSelected: (String, String) -> Unit,
    onSucursalSelected: (String, String) -> Unit,
    onAccesoChanged: (Boolean) -> Unit,
    onSolicitarSuspender: () -> Unit,
    onPermisoModuloChanged: (String, Boolean) -> Unit,
    onToggleTodosPermisos: (Boolean) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    var menuSedesExpandido by remember { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Plan contratado
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconoAjusteApple(
                icono = Icons.Default.WorkspacePremium,
                color = EstiloApple.grafito
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Plan contratado",
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                )
                Text(
                    text = if (state.cargandoHerramientas) "Sincronizando…" else state.planNombre.ifBlank { "Plan de la farmacia" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (state.cargandoHerramientas) "—" else "${state.totalHerramientasPlan} herramientas incluidas",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        // Rol en la farmacia
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Rol en la farmacia",
                style = EstiloApple.tituloGrupo
            )
            SegmentoAppleControl(
                segmentos = state.roles.map { SegmentoApple(clave = it.id, etiqueta = it.nombre) },
                seleccionado = state.formRolId,
                onSeleccion = { id ->
                    state.roles.firstOrNull { it.id == id }?.let { onRolSelected(it.id, it.nombre) }
                },
                modifier = Modifier.fillMaxWidth()
            )
            if (state.formErrores["rol"] != null) {
                Text(
                    text = state.formErrores["rol"]!!,
                    color = EstiloApple.rojo,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                )
            }
            if (esPropioFormulario) {
                Text(
                    text = "Tu propio rol, sede y herramientas solo los cambia otro administrador o el dueño.",
                    color = FDColors.TextTertiary,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                )
            }
        }

        // Herramientas que podrá operar
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Qué podrá operar este usuario",
                        style = EstiloApple.tituloGrupo
                    )
                    Text(
                        text = "${state.totalHerramientasHabilitadas} de ${state.totalHerramientasPlan} activas",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                if (state.herramientasPlan.isNotEmpty()) {
                    Row {
                        BotonTexto(
                            texto = "Todas",
                            onClick = { onToggleTodosPermisos(true) },
                            color = if (esPropioFormulario) FDColors.TextTertiary else EstiloApple.acento
                        )
                        BotonTexto(
                            texto = "Ninguna",
                            onClick = { onToggleTodosPermisos(false) },
                            color = if (esPropioFormulario) FDColors.TextTertiary else FDColors.TextSecondary
                        )
                    }
                }
            }

            if (state.cargandoHerramientas) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        Modifier.size(18.dp),
                        color = EstiloApple.acento,
                        strokeWidth = 2.dp
                    )
                }
            } else if (state.herramientasPlan.isEmpty()) {
                Text(
                    text = "Tu plan no tiene herramientas activas. Contacta a BRIXO.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextTertiary
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                ) {
                    state.herramientasPlan.forEachIndexed { idx, modulo ->
                        val on = state.formPermisosModulos[modulo.modulo] ?: true
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !esPropioFormulario) {
                                    onPermisoModuloChanged(modulo.modulo, !on)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconoAjusteApple(
                                icono = if (on) Icons.Default.Check else Icons.Default.Block,
                                color = if (on) EstiloApple.verde else EstiloApple.grafito,
                                atenuado = !on
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(1.dp)
                            ) {
                                Text(
                                    text = modulo.nombre,
                                    style = EstiloApple.cuerpo.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp
                                    ),
                                    color = if (on) FDColors.TextPrimary else FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${modulo.categoria} · ${modulo.modulo}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            InterruptorApple(
                                activo = on,
                                enabled = !esPropioFormulario
                            ) {
                                onPermisoModuloChanged(modulo.modulo, !on)
                            }
                        }
                        if (idx < state.herramientasPlan.lastIndex) {
                            LineaFina()
                        }
                    }
                }
            }
        }

        // Sede asignada y acceso
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Sede",
                    style = EstiloApple.tituloGrupo
                )
                Box {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.fondoCampo)
                            .clickable(enabled = !esPropioFormulario) { menuSedesExpandido = true }
                            .padding(horizontal = 12.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Storefront,
                            contentDescription = null,
                            tint = EstiloApple.grisIcono,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = state.formSucursalNombre,
                            style = EstiloApple.cuerpo.copy(fontSize = 15.sp),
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

                    MenuOpcionesConClave(
                        expanded = menuSedesExpandido,
                        onDismissRequest = { menuSedesExpandido = false },
                        opciones = buildList {
                            state.sucursales.forEach { sede ->
                                add(sede.id to sede.nombre)
                            }
                            if (state.planPermiteMultiSede) {
                                add("todas" to "Todas las Sedes (Itinerante)")
                            }
                        },
                        seleccionado = state.formSucursalId,
                        onSeleccion = { id ->
                            val nombre = state.sucursales.firstOrNull { it.id == id }?.nombre ?: "Todas las Sedes"
                            onSucursalSelected(id, nombre)
                            menuSedesExpandido = false
                        }
                    )
                }
                if (state.formErrores["sucursal"] != null) {
                    Text(
                        text = state.formErrores["sucursal"]!!,
                        color = EstiloApple.rojo,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                    )
                } else if (state.formSucursalId == "todas" && !state.planPermiteMultiSede) {
                    Text(
                        text = "Figura como itinerante pero tu plan es de 1 sede. Asigna una sede fija para guardar.",
                        color = EstiloApple.rojo,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Acceso",
                    style = EstiloApple.tituloGrupo
                )
                val esRecontratacion = state.usuarioSeleccionado?.dadoDeBaja == true
                if (!state.esModoCreacion) {
                    Text(
                        text = if (esRecontratacion) "Se reactiva al tocar Recontratar" else "Tocar pide confirmación",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextTertiary
                    )
                }
                val esPropio = esPropioFormulario
                SegmentoAppleControl(
                    segmentos = listOf(
                        SegmentoApple(clave = "true", etiqueta = "Activo"),
                        SegmentoApple(clave = "false", etiqueta = "Inactivo")
                    ),
                    seleccionado = state.formAcceso.toString(),
                    onSeleccion = { valor ->
                        val v = valor == "true"
                        if (state.esModoCreacion) {
                            onAccesoChanged(v)
                        } else if (!esRecontratacion && (v || !esPropio) && v != state.formAcceso) {
                            onSolicitarSuspender()
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
