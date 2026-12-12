package com.app.administradorfarmadon.configuracion.usuarios.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import compose.icons.FeatherIcons
import compose.icons.feathericons.Users
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosViewModel
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.DialogoConfirmarEliminarUsuario
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.DialogoConfirmarSuspension
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.DialogoDescartarCambiosUsuarios
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.UsuarioEmptyPlaceholder
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.UsuarioFormularioPanel
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.UsuariosDirectorioPanel
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.UsuariosFilterTabs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AvisoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * PANTALLA DE EXPEDIENTES DE USUARIOS Y PERSONAL con el aspecto de iOS.
 *
 * Fondo gris agrupado (negro puro en modo oscuro, estilo AMOLED), cabecera
 * con título grande, filtros por rol en píldoras y dos paneles: a la izquierda
 * el directorio de colaboradores y a la derecha el expediente del que esté
 * abierto.
 *
 * En tablet horizontal y escritorio el reparto es 35% / 65%; en teléfono los
 * paneles se apilan y el directorio ocupa toda la pantalla.
 */
@Composable
fun UsuariosScreen(
    viewModel: UsuariosViewModel,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = recordarMedidaAdaptativa()
    val panelAbierto = state.esModoCreacion || state.usuarioSeleccionado != null
    val listState = rememberLazyListState()

    val focusManagerUsuarios = LocalFocusManager.current
    val keyboardControllerUsuarios = LocalSoftwareKeyboardController.current
    val controllerVioraUsuarios = LocalVioraKeyboardController.current
    val densityUsuarios = LocalDensity.current
    val isKeyboardVisibleUsuarios = (controllerVioraUsuarios?.visible == true) || WindowInsets.ime.getBottom(densityUsuarios) > 0

    var avisoExito by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleUsuarios -> {
                controllerVioraUsuarios?.cerrar()
                keyboardControllerUsuarios?.hide()
                focusManagerUsuarios.clearFocus(force = true)
            }
            state.mostrarDialogoSuspender || state.mostrarDialogoEliminar || state.mostrarDialogoDescartar -> viewModel.cerrarDialogos()
            panelAbierto -> viewModel.solicitarCerrarPanel()
            else -> viewModel.solicitarVolver(onVolver)
        }
    }

    LaunchedEffect(state.mensajeExito) {
        state.mensajeExito?.let {
            avisoExito = it
            viewModel.limpiarMensajes()
        }
    }

    // ── Diálogos de confirmación ──
    if (state.mostrarDialogoSuspender) {
        val usuario = state.usuarioSeleccionado
        if (usuario != null) {
            DialogoConfirmarSuspension(
                nombreUsuario = usuario.nombre,
                estaActivo = usuario.acceso,
                onConfirm = { viewModel.confirmarCambioAcceso(!usuario.acceso) },
                onDismiss = { viewModel.cerrarDialogos() }
            )
        }
    }

    if (state.mostrarDialogoEliminar) {
        val usuario = state.usuarioSeleccionado
        if (usuario != null) {
            DialogoConfirmarEliminarUsuario(
                nombreUsuario = usuario.nombre,
                motivo = state.motivoBaja,
                onMotivoChange = viewModel::setMotivoBaja,
                onConfirm = { viewModel.confirmarEliminar() },
                onDismiss = { viewModel.cerrarDialogos() }
            )
        }
    }

    if (state.mostrarDialogoDescartar) {
        DialogoDescartarCambiosUsuarios(
            onConfirmDescartar = { viewModel.confirmarDescartar() },
            onDismiss = { viewModel.cerrarDialogos() }
        )
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .despejarTecladoViora()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 820.dp
        val compactarPorTeclado = panelAbierto && isKeyboardVisibleUsuarios

        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize()
                .padding(
                    horizontal = 24.dp,
                    vertical = if (compactarPorTeclado) 8.dp else 20.dp
                ),
            verticalArrangement = Arrangement.spacedBy(if (compactarPorTeclado) 10.dp else 18.dp)
        ) {
            // ── 1. CABECERA (se repliega al escribir en el formulario para priorizar campos visibles sobre Viora) ──
            AnimatedVisibility(
                visible = !compactarPorTeclado,
                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(130))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoTarjeta)
                        .clickable { viewModel.solicitarVolver(onVolver) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Volver",
                        tint = EstiloApple.acento,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Expedientes de personal",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.4).sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val hayOtrasSedesUsuarios = com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                        .hayOtrasSedesOperativas(state.planPermiteMultiSede, state.sucursales.count { it.activa })
                    Text(
                        text = if (hayOtrasSedesUsuarios) {
                            "Gestión de cuentas, roles, sucursales asignadas y credenciales de acceso"
                        } else {
                            "Gestión de cuentas, roles y credenciales de acceso"
                        },
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                BotonGuiaDirecta(tutorialId = "personal_permisos")

                Spacer(modifier = Modifier.width(10.dp))

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista)
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = FeatherIcons.Users,
                        contentDescription = null,
                        tint = EstiloApple.indigo,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${state.usuariosFiltrados.size} colaboradores",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1
                    )
                }
                }
            }

            // ── 2. AVISO DE ÉXITO ──
            AnimatedVisibility(
                visible = avisoExito != null,
                enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
                    expandVertically(tween(180, easing = FastOutSlowInEasing)),
                exit = fadeOut(tween(140)) + shrinkVertically(tween(140))
            ) {
                AvisoApple(
                    icono = FeatherIcons.Users,
                    colorIcono = EstiloApple.verde,
                    titulo = avisoExito.orEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                    accionCerrar = { avisoExito = null }
                )
            }

            // ── 3. FILTROS POR ROL (se repliega al escribir en el formulario para ampliar la ventana de scroll) ──
            AnimatedVisibility(
                visible = !compactarPorTeclado,
                enter = fadeIn(tween(150)) + expandVertically(tween(160)),
                exit = fadeOut(tween(110)) + shrinkVertically(tween(130))
            ) {
                UsuariosFilterTabs(
                    selectedRol = state.filtroRol,
                    roles = state.roles,
                    usuarios = state.usuarios,
                    onRolSelected = { viewModel.setFiltroRol(it) },
                    verDadasDeBaja = state.verDadasDeBaja,
                    totalDadasDeBaja = state.totalDadasDeBaja,
                    onToggleDadasDeBaja = { viewModel.solicitarToggleDadasDeBaja() },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // ── 4. PANELES DE TRABAJO ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    // Directorio de personal (36%, abraza los registros sin vacío inferior)
                    UsuariosDirectorioPanel(
                        state = state,
                        onQueryChange = viewModel::setBusquedaQuery,
                        onReintentarCarga = { viewModel.reintentarCarga() },
                        onUsuarioClick = { usuario ->
                            if (state.verDadasDeBaja) viewModel.recontratarUsuario(usuario)
                            else viewModel.solicitarSeleccionarUsuario(usuario)
                        },
                        onNuevoUsuarioClick = { viewModel.solicitarIniciarNuevoUsuario() },
                        s = s,
                        listState = listState,
                        botonNuevoEnCabecera = false,
                        modifier = Modifier.weight(0.36f)
                    )

                    // Expediente del colaborador (64%)
                    Box(
                        modifier = Modifier.weight(0.64f)
                    ) {
                        if (panelAbierto) {
                            UsuarioFormularioPanel(
                                state = state,
                                onFieldChanged = viewModel::onFieldChanged,
                                onRolSelected = viewModel::onRolSelected,
                                onSucursalSelected = viewModel::onSucursalSelected,
                                onAccesoChanged = viewModel::onAccesoChanged,
                                onPermisoModuloChanged = viewModel::onPermisoModuloChanged,
                                onPermisoEspecialChanged = viewModel::onPermisoEspecialChanged,
                                onAplicarRecomendados = viewModel::aplicarRecomendadosDelRol,
                                onToggleTodosPermisos = viewModel::onToggleTodosPermisos,
                                onReintentarHerramientas = { viewModel.reintentarHerramientas() },
                                onGuardar = { viewModel.guardarUsuario() },
                                onDescartarError = viewModel::limpiarMensajes,
                                onPestanaSugeridaConsumida = viewModel::consumirPestanaSugerida,
                                onSolicitarSuspender = { viewModel.solicitarSuspender() },
                                onSolicitarEliminar = { viewModel.solicitarEliminar() },
                                onEnviarRestablecimiento = { viewModel.solicitarEnviarRestablecimiento() },
                                onDominioSeleccionado = viewModel::aplicarDominioEmail,
                                onSugerenciaCorreo = viewModel::aplicarSugerenciaCorreo,
                                onGenerarClaveFacil = viewModel::generarClaveFacilInicial,
                                onCerrarPanel = { viewModel.solicitarCerrarPanel() },
                                onPestanaSelected = viewModel::setPestanaActiva,
                                s = s
                            )
                        } else {
                            TarjetaApple { UsuarioEmptyPlaceholder() }
                        }
                    }
                }
            } else {
                // Vista vertical compacta
                Box(modifier = Modifier.fillMaxSize()) {
                    if (panelAbierto) {
                        UsuarioFormularioPanel(
                            state = state,
                            onFieldChanged = viewModel::onFieldChanged,
                            onRolSelected = viewModel::onRolSelected,
                            onSucursalSelected = viewModel::onSucursalSelected,
                            onAccesoChanged = viewModel::onAccesoChanged,
                            onPermisoModuloChanged = viewModel::onPermisoModuloChanged,
                            onPermisoEspecialChanged = viewModel::onPermisoEspecialChanged,
                            onAplicarRecomendados = viewModel::aplicarRecomendadosDelRol,
                            onToggleTodosPermisos = viewModel::onToggleTodosPermisos,
                            onReintentarHerramientas = { viewModel.reintentarHerramientas() },
                            onGuardar = { viewModel.guardarUsuario() },
                            onDescartarError = viewModel::limpiarMensajes,
                            onPestanaSugeridaConsumida = viewModel::consumirPestanaSugerida,
                            onSolicitarSuspender = { viewModel.solicitarSuspender() },
                            onSolicitarEliminar = { viewModel.solicitarEliminar() },
                            onEnviarRestablecimiento = { viewModel.solicitarEnviarRestablecimiento() },
                            onDominioSeleccionado = viewModel::aplicarDominioEmail,
                            onSugerenciaCorreo = viewModel::aplicarSugerenciaCorreo,
                            onGenerarClaveFacil = viewModel::generarClaveFacilInicial,
                            onCerrarPanel = { viewModel.solicitarCerrarPanel() },
                            onPestanaSelected = viewModel::setPestanaActiva,
                            s = s
                        )
                    } else {
                        UsuariosDirectorioPanel(
                            state = state,
                            onQueryChange = viewModel::setBusquedaQuery,
                            onReintentarCarga = { viewModel.reintentarCarga() },
                            onUsuarioClick = { usuario ->
                                if (state.verDadasDeBaja) viewModel.recontratarUsuario(usuario)
                                else viewModel.solicitarSeleccionarUsuario(usuario)
                            },
                            onNuevoUsuarioClick = { viewModel.solicitarIniciarNuevoUsuario() },
                            s = s,
                            listState = listState,
                            botonNuevoEnCabecera = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tarjeta blanca de iOS (negra carbón en modo oscuro) con borde de pelo:
 * el contenedor donde vive cada panel de trabajo.
 */
@Composable
private fun TarjetaApple(contenido: @Composable () -> Unit) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        contenido()
    }
}
