package com.app.administradorfarmadon.configuracion.usuarios.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosUiState
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoAccesoPermisos
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoIdentidad
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.formulario.UsuarioPasoSeguridad
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.MenuOpcionesConClave
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl
import compose.icons.FeatherIcons
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.ChevronUp
import compose.icons.feathericons.MapPin
import compose.icons.feathericons.Shield
import compose.icons.feathericons.UserCheck
import compose.icons.feathericons.UserPlus
import compose.icons.feathericons.X

/**
 * Panel moderno de Personal (creación rápida en 1 sola vista con píldoras de rol
 * y automatización, o edición por pestañas directas sin asistente bloqueante).
 * Abraza su contenido real sin estiramientos verticales vacíos.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UsuarioFormularioPanel(
    state: UsuariosUiState,
    onFieldChanged: (String, String) -> Unit,
    onRolSelected: (String, String) -> Unit,
    onSucursalSelected: (String, String) -> Unit,
    onAccesoChanged: (Boolean) -> Unit,
    onPermisoModuloChanged: (String, Boolean) -> Unit = { _, _ -> },
    onPermisoEspecialChanged: (String, Boolean) -> Unit = { _, _ -> },
    onAplicarRecomendados: () -> Unit = {},
    onToggleTodosPermisos: (Boolean) -> Unit = {},
    onReintentarHerramientas: () -> Unit = {},
    onGuardar: () -> Unit,
    onDescartarError: () -> Unit,
    onPestanaSugeridaConsumida: () -> Unit,
    onSolicitarSuspender: () -> Unit,
    onSolicitarEliminar: () -> Unit,
    onEnviarRestablecimiento: () -> Unit,
    onDominioSeleccionado: (String) -> Unit,
    onSugerenciaCorreo: (String) -> Unit = {},
    onGenerarClaveFacil: () -> Unit = {},
    onCerrarPanel: () -> Unit,
    onPestanaSelected: (Int) -> Unit = {},
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    val pestanaActiva = state.pestanaActiva
    val scrollState = rememberScrollState()
    var personalizarPermisosCreacion by remember(state.esModoCreacion) { mutableStateOf(false) }
    val tecladoVioraVisible = LocalVioraKeyboardController.current?.visible == true
    val focusPasswordCreacion = remember(state.esModoCreacion) { FocusRequester() }

    LaunchedEffect(state.pestanaSugerida) {
        val destino = state.pestanaSugerida
        if (destino != null) {
            onPestanaSelected(destino)
            onPestanaSugeridaConsumida()
        }
    }

    val nombreMostrar = if (state.esModoCreacion) state.formNombre.ifBlank { "Nuevo colaborador" } else state.formNombre
    val esRecontratacion = !state.esModoCreacion && state.usuarioSeleccionado?.dadoDeBaja == true
    val tieneErroresActivos = state.formErrores.any { it.value.isNotBlank() }
    val esPropioFormulario = !state.esModoCreacion && state.usuarioSeleccionado?.id == state.usuarioActualUid
    val puedeGuardar = if (state.esModoCreacion) {
        !state.guardando &&
            state.haySalidaParaGuardar &&
            state.formNombre.isNotBlank() &&
            state.formDni.isNotBlank() &&
            state.formTelefono.isNotBlank() &&
            state.formEmail.isNotBlank() &&
            state.formPassword.isNotBlank() &&
            !tieneErroresActivos
    } else {
        !state.guardando && state.haySalidaParaGuardar && (state.hayCambiosSinGuardar || esRecontratacion) && !tieneErroresActivos
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 680.dp),
        shape = RoundedCornerShape(18.dp),
        color = EstiloApple.fondoTarjeta,
        border = BorderStroke(0.5.dp, FDColors.Border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = if (tecladoVioraVisible) 10.dp else 18.dp)
        ) {
            // Cabecera compacta con ícono moderno y estado en píldora
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            (if (state.esModoCreacion) EstiloApple.acento else EstiloApple.indigo).copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (state.esModoCreacion) FeatherIcons.UserPlus else FeatherIcons.UserCheck,
                        contentDescription = null,
                        tint = if (state.esModoCreacion) EstiloApple.acento else EstiloApple.indigo,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (state.esModoCreacion) "Alta rápida de colaborador" else nombreMostrar,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (state.formAcceso) EstiloApple.verde else EstiloApple.rojo)
                        )
                        Text(
                            text = when {
                                state.esModoCreacion -> "Rol ${state.formRolNombre.ifBlank { "Cajero" }} · Listo en un paso"
                                else -> "${if (state.formAcceso) "Activo" else "Suspendido"} · ${state.formRolNombre}"
                            },
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                            color = if (state.formAcceso) FDColors.TextSecondary else EstiloApple.rojo,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    onClick = onCerrarPanel,
                    shape = CircleShape,
                    color = EstiloApple.fondoPista,
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Cerrar",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            if (esRecontratacion) {
                Spacer(Modifier.padding(top = 12.dp))
                TarjetaModoRecontratacion()
            }

            if (!state.esModoCreacion) {
                Spacer(Modifier.padding(top = 14.dp))
                SegmentoAppleControl(
                    segmentos = listOf(
                        SegmentoApple("0", "Perfil y rol"),
                        SegmentoApple("1", "Permisos"),
                        SegmentoApple("2", "Seguridad")
                    ),
                    seleccionado = pestanaActiva.toString(),
                    onSeleccion = { clave -> onPestanaSelected(clave.toIntOrNull() ?: 0) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(Modifier.height(if (tecladoVioraVisible) 8.dp else 14.dp))
            LineaFina()

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(scrollState)
                    .padding(top = if (tecladoVioraVisible) 10.dp else 14.dp, bottom = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (state.esModoCreacion) {
                    // ── CREACIÓN RÁPIDA EN UNA SOLA VISTA (Cero fatiga R33) ──
                    SelectorRolRapidoApple(
                        state = state,
                        onRolSelected = onRolSelected,
                        onSucursalSelected = onSucursalSelected
                    )

                    UsuarioPasoIdentidad(
                        state = state,
                        onFieldChanged = onFieldChanged,
                        onDominioSeleccionado = onDominioSeleccionado,
                        onSugerenciaCorreo = onSugerenciaCorreo,
                        s = s,
                        focusPasswordSiguiente = focusPasswordCreacion
                    )

                    UsuarioPasoSeguridad(
                        state = state,
                        esPropioFormulario = false,
                        onFieldChanged = onFieldChanged,
                        onGenerarClaveFacil = onGenerarClaveFacil,
                        onEnviarRestablecimiento = onEnviarRestablecimiento,
                        onSolicitarEliminar = onSolicitarEliminar,
                        s = s,
                        focusRequesterPassword = focusPasswordCreacion
                    )

                    // Acordeón opcional: el rol ya trae los permisos óptimos precargados.
                    Surface(
                        onClick = { personalizarPermisosCreacion = !personalizarPermisosCreacion },
                        shape = RoundedCornerShape(12.dp),
                        color = EstiloApple.fondoPista,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = FeatherIcons.Shield,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Permisos del rol (${state.totalHerramientasHabilitadas} de ${state.totalHerramientasPlan} módulos)",
                                    style = EstiloApple.cuerpo.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = if (personalizarPermisosCreacion) "Toca para ocultar detalle" else "Ya configurados para ${state.formRolNombre}; toca si quieres ajustar",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (personalizarPermisosCreacion) FeatherIcons.ChevronUp else FeatherIcons.ChevronDown,
                                contentDescription = null,
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = personalizarPermisosCreacion) {
                        UsuarioPasoAccesoPermisos(
                            state = state,
                            esPropioFormulario = false,
                            onRolSelected = onRolSelected,
                            onSucursalSelected = onSucursalSelected,
                            onAccesoChanged = onAccesoChanged,
                            onSolicitarSuspender = onSolicitarSuspender,
                            onPermisoModuloChanged = onPermisoModuloChanged,
                            onPermisoEspecialChanged = onPermisoEspecialChanged,
                            onAplicarRecomendados = onAplicarRecomendados,
                            onToggleTodosPermisos = onToggleTodosPermisos,
                            s = s
                        )
                    }
                } else {
                    when (pestanaActiva) {
                        0 -> {
                            SelectorRolRapidoApple(
                                state = state,
                                esPropioFormulario = esPropioFormulario,
                                onRolSelected = onRolSelected,
                                onSucursalSelected = onSucursalSelected
                            )
                            UsuarioPasoIdentidad(
                                state = state,
                                onFieldChanged = onFieldChanged,
                                onDominioSeleccionado = onDominioSeleccionado,
                                s = s
                            )
                        }
                        1 -> UsuarioPasoAccesoPermisos(
                            state = state,
                            esPropioFormulario = esPropioFormulario,
                            onRolSelected = onRolSelected,
                            onSucursalSelected = onSucursalSelected,
                            onAccesoChanged = onAccesoChanged,
                            onSolicitarSuspender = onSolicitarSuspender,
                            onPermisoModuloChanged = onPermisoModuloChanged,
                            onPermisoEspecialChanged = onPermisoEspecialChanged,
                            onAplicarRecomendados = onAplicarRecomendados,
                            onToggleTodosPermisos = onToggleTodosPermisos,
                            s = s
                        )
                        else -> UsuarioPasoSeguridad(
                            state = state,
                            esPropioFormulario = esPropioFormulario,
                            onFieldChanged = onFieldChanged,
                            onGenerarClaveFacil = onGenerarClaveFacil,
                            onEnviarRestablecimiento = onEnviarRestablecimiento,
                            onSolicitarEliminar = onSolicitarEliminar,
                            s = s
                        )
                    }
                }

                // Con Viora abierto el pie viaja al final del scroll para dar toda la ventana libre a los campos.
                if (tecladoVioraVisible) {
                    PieAccionUsuarioPanel(
                        state = state,
                        esRecontratacion = esRecontratacion,
                        puedeGuardar = puedeGuardar,
                        onGuardar = onGuardar,
                        onDescartarError = onDescartarError,
                        onCerrarPanel = onCerrarPanel,
                        s = s
                    )
                }
            }

            if (!tecladoVioraVisible) {
                PieAccionUsuarioPanel(
                    state = state,
                    esRecontratacion = esRecontratacion,
                    puedeGuardar = puedeGuardar,
                    onGuardar = onGuardar,
                    onDescartarError = onDescartarError,
                    onCerrarPanel = onCerrarPanel,
                    s = s
                )
            }
        }
    }
}

@Composable
private fun PieAccionUsuarioPanel(
    state: UsuariosUiState,
    esRecontratacion: Boolean,
    puedeGuardar: Boolean,
    onGuardar: () -> Unit,
    onDescartarError: () -> Unit,
    onCerrarPanel: () -> Unit,
    s: MedidaAdaptativa
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        LineaFina()

        if (state.mensajeError != null) {
            Spacer(Modifier.height(10.dp))
            BannerErrorFormulario(
                mensaje = state.mensajeError,
                onDescartar = onDescartarError,
                s = s
            )
        } else if (!state.haySalidaParaGuardar && !state.guardando) {
            Spacer(Modifier.height(10.dp))
            GuiaSinConexionUsuarios(s = s)
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!state.esModoCreacion && state.hayCambiosSinGuardar) {
                BotonTexto(
                    texto = "Cancelar",
                    onClick = onCerrarPanel
                )
                Spacer(Modifier.weight(1f))
            }
            BotonPastilla(
                texto = when {
                    state.esModoCreacion -> "Crear colaborador"
                    esRecontratacion -> "Recontratar"
                    else -> "Guardar cambios"
                },
                onClick = onGuardar,
                principal = true,
                colorFondo = if (esRecontratacion) EstiloApple.verde else null,
                habilitado = puedeGuardar,
                cargando = state.guardando,
                modifier = if (state.esModoCreacion) Modifier.fillMaxWidth() else Modifier.width(210.dp)
            )
        }
    }
}

/**
 * Selector táctil de rol en píldoras y sede (cuando el plan permite varias sedes).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectorRolRapidoApple(
    state: UsuariosUiState,
    esPropioFormulario: Boolean = false,
    onRolSelected: (String, String) -> Unit,
    onSucursalSelected: (String, String) -> Unit
) {
    var menuSedesExpandido by remember { mutableStateOf(false) }

    val multisedeSedeActiva = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
        .hayOtrasSedesOperativas(state.planPermiteMultiSede, state.sucursales.count { it.activa })
    val opcionesSede = buildList {
        state.sucursales.forEach { sede -> add(sede.id to sede.nombre) }
        if (multisedeSedeActiva) add("todas" to "Todas las sedes (Itinerante)")
    }
    val puedeElegirOtraSede = opcionesSede.size > 1 && !esPropioFormulario

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "Rol en la farmacia",
            style = EstiloApple.tituloGrupo
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.roles.forEach { rol ->
                val seleccionado = state.formRolId == rol.id ||
                    (state.formRolId.isBlank() && state.formRolNombre.equals(rol.nombre, ignoreCase = true))
                Surface(
                    onClick = { if (!esPropioFormulario) onRolSelected(rol.id, rol.nombre) },
                    shape = CircleShape,
                    color = if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista,
                    border = BorderStroke(0.6.dp, if (seleccionado) EstiloApple.acento else FDColors.Border)
                ) {
                    Text(
                        text = rol.nombre,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (seleccionado) Color.White else FDColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (opcionesSede.size > 1 || state.formSucursalId == "todas") {
                Box {
                    Surface(
                        onClick = { if (puedeElegirOtraSede) menuSedesExpandido = true },
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.6.dp, FDColors.Border)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = FeatherIcons.MapPin,
                                contentDescription = null,
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = state.formSucursalNombre.ifBlank { "Sede" },
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                            if (puedeElegirOtraSede) {
                                Icon(
                                    imageVector = FeatherIcons.ChevronDown,
                                    contentDescription = null,
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    if (puedeElegirOtraSede) {
                        MenuOpcionesConClave(
                            expanded = menuSedesExpandido,
                            onDismissRequest = { menuSedesExpandido = false },
                            opciones = opcionesSede,
                            seleccionado = state.formSucursalId,
                            onSeleccion = { id ->
                                val nombre = state.sucursales.firstOrNull { it.id == id }?.nombre ?: "Todas las Sedes"
                                onSucursalSelected(id, nombre)
                                menuSedesExpandido = false
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaModoRecontratacion() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.verde.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Modo recontratación",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.verde
            )
            Text(
                text = "Estás reactivando una ficha archivada: al guardar vuelve con su mismo correo. Si no recuerda su clave, pídela en Seguridad.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
