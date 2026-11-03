package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.usuarios.logica.PendienteGuardado
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.BannerErrorFormulario
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.GuiaPendientesGuardado
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.GuiaSinConexionUsuarios
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Columna derecha del Formulario: ficha del colaborador, accesos del plan y
 * botón de guardado, con el aspecto de iOS.
 *
 * Sobre el botón muestra el cartel de error general cuando la escritura falla
 * (último recurso R19: visible donde está la acción) o la guía viva preventiva
 * cuando no hay salida para guardar.
 *
 * @param state Estado único del módulo de personal.
 * @param nombreMostrar Nombre a mostrar en la ficha.
 * @param iniciales Iniciales para el avatar de la ficha.
 * @param esRecontratacion true si se está reactivando un dado de baja.
 * @param puedeGuardar true si el botón de guardado está habilitado.
 * @param onGuardar Avisa que la persona apretó guardar.
 * @param onDescartarError Avisa que la persona ya vio el error general.
 * @param pendientes Pendientes ordenados para la guía viva sobre el botón.
 * @param onIrAPestana Avisa que la persona quiere ir a una pestaña.
 * @param onReintentarHerramientas Reintenta cargar las herramientas del plan.
 * @param s Medidas adaptativas de la app.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun UsuarioResumenLiquidacion(
    state: UsuariosUiState,
    nombreMostrar: String,
    iniciales: String,
    esRecontratacion: Boolean,
    puedeGuardar: Boolean,
    onGuardar: () -> Unit,
    onDescartarError: () -> Unit,
    pendientes: List<PendienteGuardado>,
    onIrAPestana: (Int) -> Unit,
    onReintentarHerramientas: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(EstiloApple.fondoPista)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Ficha del colaborador
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(EstiloApple.indigo),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = iniciales,
                            color = Color.White,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = nombreMostrar.ifBlank { "—" },
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.formEmail.ifBlank { "sin correo" },
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(
                                if (state.formAcceso) EstiloApple.verde else EstiloApple.rojo
                            )
                    )
                }

                LineaFina()

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Work, null, tint = EstiloApple.grisIcono, modifier = Modifier.size(14.dp))
                        Text(
                            text = state.formRolNombre.ifBlank { "—" },
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Icon(Icons.Default.Storefront, null, tint = EstiloApple.grisIcono, modifier = Modifier.size(14.dp))
                        Text(
                            text = state.formSucursalNombre,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Badge, null, tint = EstiloApple.grisIcono, modifier = Modifier.size(14.dp))
                        Text(
                            text = state.formDni.ifBlank { "—" },
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (state.formTelefono.isNotBlank()) {
                            Icon(Icons.Default.Phone, null, tint = EstiloApple.grisIcono, modifier = Modifier.size(14.dp))
                            Text(
                                text = state.formTelefono,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Accesos del plan
        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            border = BorderStroke(0.5.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Accesos",
                        style = EstiloApple.tituloGrupo
                    )
                    InsigniaCapsula(
                        texto = "${state.totalHerramientasHabilitadas}/${state.totalHerramientasPlan}",
                        color = if (state.totalHerramientasHabilitadas == state.totalHerramientasPlan) {
                            EstiloApple.verde
                        } else {
                            EstiloApple.grafito
                        }
                    )
                }

                if (state.herramientasPlan.isEmpty()) {
                    if (state.cargandoHerramientas) {
                        Text(
                            text = "Cargando…",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    } else if (state.errorHerramientas) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "No se pudo cargar el plan contratado. Revisa tu conexión.",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = EstiloApple.rojo
                            )
                            BotonTexto(
                                texto = "Reintentar",
                                onClick = onReintentarHerramientas,
                                color = EstiloApple.rojo
                            )
                        }
                    } else {
                        Text(
                            text = "Sin herramientas por plan",
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.herramientasPlan.take(6).forEach { modulo ->
                            val on = state.formPermisosModulos[modulo.modulo] ?: true
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (on) Icons.Default.CheckCircle else Icons.Default.Cancel,
                                    contentDescription = null,
                                    tint = if (on) EstiloApple.verde else EstiloApple.grisIcono,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = modulo.nombre,
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (on) FontWeight.Medium else FontWeight.Normal
                                    ),
                                    color = if (on) FDColors.TextPrimary else FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        if (state.herramientasPlan.size > 6) {
                            Text(
                                text = "+${state.herramientasPlan.size - 6} más",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Sobre el botón, un solo mensaje por prioridad: error general (último
        // recurso R19), guía sin conexión, o guía viva de pendientes.
        if (state.mensajeError != null) {
            BannerErrorFormulario(
                mensaje = state.mensajeError,
                onDescartar = onDescartarError,
                s = s
            )
        } else if (!state.haySalidaParaGuardar && !state.guardando) {
            GuiaSinConexionUsuarios(s = s)
        } else if (pendientes.isNotEmpty() && !state.guardando) {
            GuiaPendientesGuardado(
                pendientes = pendientes,
                onIrAPestana = onIrAPestana,
                s = s
            )
        }

        // Botón Guardar / Recontratar / Crear
        BotonPastilla(
            texto = when {
                state.esModoCreacion -> "Crear y habilitar"
                esRecontratacion -> "Recontratar"
                else -> "Guardar cambios"
            },
            onClick = onGuardar,
            icono = if (esRecontratacion) Icons.Default.RestartAlt else Icons.Default.Check,
            principal = true,
            colorFondo = if (esRecontratacion) EstiloApple.verde else null,
            habilitado = puedeGuardar,
            cargando = state.guardando,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = if (state.esModoCreacion) {
                "Se creará el acceso y la ficha en esta farmacia. El correo debe ser único."
            } else {
                "Los cambios se guardan en esta farmacia y su acceso global."
            },
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextTertiary
        )
    }
}
