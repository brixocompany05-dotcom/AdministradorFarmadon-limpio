package com.app.administradorfarmadon.configuracion.usuarios.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosViewModel
import com.app.administradorfarmadon.configuracion.usuarios.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/**
 * PANTALLA DE EXPEDIENTES DE USUARIOS Y PERSONAL (ENTERPRISE).
 *
 * Estructura dividida de alta claridad:
 * - Pestañas de filtro de roles FUERA de los paneles (en la franja superior amplia).
 * - Panel Izquierdo: Directorio / Lista de Colaboradores con buscador y botón de registro.
 * - Panel Derecho: Expediente Detallado o Formulario de Registro / Edición.
 */
@Composable
fun UsuariosScreen(
    viewModel: UsuariosViewModel,
    onVolver: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentDensity = LocalDensity.current
    val scaledDensity = remember(currentDensity) {
        Density(
            density = currentDensity.density * 0.85f,
            fontScale = currentDensity.fontScale * 0.85f
        )
    }

    CompositionLocalProvider(LocalDensity provides scaledDensity) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
    val s = recordarMedidaAdaptativa()
    val context = LocalContext.current
    val colores = TokensFarmadon.colores
    val panelAbierto = state.esModoCreacion || state.usuarioSeleccionado != null
    val listState = rememberLazyListState()

    val focusManagerUsuarios = LocalFocusManager.current
    val keyboardControllerUsuarios = LocalSoftwareKeyboardController.current
    val densityUsuarios = LocalDensity.current
    val isKeyboardVisibleUsuarios = WindowInsets.ime.getBottom(densityUsuarios) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleUsuarios -> {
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
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.limpiarMensajes()
        }
    }

    // Diálogos de confirmación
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
            var motivoBaja by remember { mutableStateOf("") }
            DialogoConfirmarEliminarUsuario(
                nombreUsuario = usuario.nombre,
                motivo = motivoBaja,
                onMotivoChange = { motivoBaja = it },
                onConfirm = {
                    viewModel.confirmarEliminar(motivoBaja)
                    motivoBaja = ""
                },
                onDismiss = {
                    motivoBaja = ""
                    viewModel.cerrarDialogos()
                }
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
            .imePadding()
            .background(colores.fondoBase)
    ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FDSpacing.xl, vertical = FDSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            // ── 1. CABECERA PRINCIPAL ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                ) {
                    Surface(
                        onClick = { viewModel.solicitarVolver(onVolver) },
                        shape = CircleShape,
                        color = FDColors.Surface,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Volver",
                                tint = FDColors.TextPrimary
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Expedientes de Personal",
                            style = FDType.Heading2.copy(fontFamily = InterPremium, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Gestión de cuentas, roles, sucursales asignadas y credenciales de acceso",
                            style = FDType.Caption.copy(fontFamily = InterPremium),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                Surface(
                    color = FDColors.Surface,
                    shape = FDShapes.Medium,
                    border = BorderStroke(1.dp, FDColors.Border)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Group,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${state.usuariosFiltrados.size} colaboradores",
                            style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            // ── 2. PESTAÑAS DE FILTRO DE ROLES (UBICADAS FUERA DE LOS PANELES) ──
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                UsuariosFilterTabs(
                    selectedRol = state.filtroRol,
                    roles = state.roles,
                    usuarios = state.usuarios,
                    onRolSelected = { viewModel.setFiltroRol(it) },
                    verDadasDeBaja = state.verDadasDeBaja,
                    totalDadasDeBaja = state.totalDadasDeBaja,
                    onToggleDadasDeBaja = { viewModel.toggleVerDadasDeBaja() },
                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 4.dp)
                )
            }

            // ── 3. ÁREA DIVIDIDA DE PANELES (IZQUIERDO VS DERECHO) ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                ) {
                    // ── PANEL IZQUIERDO: Directorio / Lista de Usuarios (35% ancho) ──
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(0.35f)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier.padding(FDSpacing.lg),
                            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                        ) {
                            Text(
                                text = "DIRECTORIO DE PERSONAL",
                                style = FDType.Label.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = FDColors.TextSecondary
                            )

                            // Buscador
                            Surface(
                                color = FDColors.InputBackground,
                                shape = FDShapes.Medium,
                                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = FDSpacing.md),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Default.Search,
                                        contentDescription = null,
                                        tint = FDColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    TextField(
                                        value = state.busquedaQuery,
                                        onValueChange = viewModel::setBusquedaQuery,
                                        placeholder = {
                                            Text(
                                                "Buscar por nombre o DNI...",
                                                style = FDType.Caption,
                                                color = FDColors.TextSecondary
                                            )
                                        },
                                        singleLine = true,
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = Color.Transparent,
                                            unfocusedContainerColor = Color.Transparent,
                                            focusedIndicatorColor = Color.Transparent,
                                            unfocusedIndicatorColor = Color.Transparent,
                                            cursorColor = FDColors.Primary,
                                            focusedTextColor = FDColors.TextPrimary,
                                            unfocusedTextColor = FDColors.TextPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // Banner de Error
                            if (state.mensajeError != null && state.usuariosFiltrados.isEmpty() && !state.esModoCreacion) {
                                Surface(
                                    color = FDColors.Error.copy(alpha = 0.08f),
                                    shape = FDShapes.Medium,
                                    border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.3f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(FDSpacing.md),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
                                    ) {
                                        Icon(
                                            Icons.Default.WarningAmber,
                                            contentDescription = null,
                                            tint = FDColors.Error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = state.mensajeError ?: "",
                                            style = FDType.Caption.copy(color = FDColors.Error),
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = { viewModel.reintentarCarga() }) {
                                            Text(
                                                "Reintentar",
                                                style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                                                color = FDColors.Error
                                            )
                                        }
                                    }
                                }
                            }

                            // Lista de Colaboradores
                            if (state.cargando) {
                                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = FDColors.Primary, strokeWidth = 3.dp)
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                                ) {
                                    if (state.esModoCreacion) {
                                        item(key = "creacion_activa") {
                                            Surface(
                                                color = FDColors.Primary.copy(alpha = 0.08f),
                                                shape = FDShapes.Medium,
                                                border = BorderStroke(1.5.dp, FDColors.Primary),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(FDSpacing.md),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(36.dp)
                                                            .clip(CircleShape)
                                                            .background(FDColors.Primary.copy(alpha = 0.15f)),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        Icon(
                                                            Icons.Default.PersonAdd,
                                                            contentDescription = null,
                                                            tint = FDColors.Primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            "Nuevo Colaborador",
                                                            style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                                            color = FDColors.Primary
                                                        )
                                                        Text(
                                                            "Completando registro...",
                                                            style = FDType.Caption,
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    if (state.usuariosFiltrados.isEmpty() && !state.esModoCreacion) {
                                        item {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = FDSpacing.xxl),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
                                                ) {
                                                    Icon(
                                                        imageVector = if (state.verDadasDeBaja) Icons.Default.Inventory2 else Icons.Default.Group,
                                                        contentDescription = null,
                                                        tint = FDColors.TextSecondary.copy(alpha = 0.5f),
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                    Text(
                                                        text = if (state.verDadasDeBaja) "No hay colaboradores dados de baja"
                                                        else "Sin colaboradores en esta lista",
                                                        style = FDType.Caption,
                                                        color = FDColors.TextSecondary
                                                    )
                                                }
                                            }
                                        }
                                    } else {
                                        items(state.usuariosFiltrados, key = { it.id }) { usuario ->
                                            UsuarioItemCard(
                                                usuario = usuario,
                                                estaSeleccionado = !state.esModoCreacion && state.usuarioSeleccionado?.id == usuario.id,
                                                esUsuarioActual = state.usuarioActualUid == usuario.id,
                                                s = s,
                                                onClick = {
                                                    if (state.verDadasDeBaja) viewModel.recontratarUsuario(usuario)
                                                    else viewModel.solicitarSeleccionarUsuario(usuario)
                                                }
                                            )
                                        }
                                    }
                                }
                            }

                            // Botón de Registrar Nuevo Colaborador
                            Button(
                                onClick = { viewModel.solicitarIniciarNuevoUsuario() },
                                enabled = !state.esModoCreacion && !state.cargando,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                                    .bounceClick(),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FDColors.Primary,
                                    contentColor = FDColors.PrimaryText
                                ),
                                shape = FDShapes.Small
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PersonAdd,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (state.esModoCreacion) "Registrando..." else "Registrar Nuevo Colaborador",
                                    style = FDType.Label.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }

                    // ── PANEL DERECHO: Expediente Detallado o Formulario de Registro (65% ancho) ──
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                    ) {
                        if (panelAbierto) {
                            UsuarioFormularioPanel(
                                state = state,
                                onFieldChanged = viewModel::onFieldChanged,
                                onRolSelected = viewModel::onRolSelected,
                                onSucursalSelected = viewModel::onSucursalSelected,
                                onAccesoChanged = viewModel::onAccesoChanged,
                                onPermisoModuloChanged = viewModel::onPermisoModuloChanged,
                                onToggleTodosPermisos = viewModel::onToggleTodosPermisos,
                                onReintentarHerramientas = { viewModel.reintentarHerramientas() },
                                onGuardar = { viewModel.guardarUsuario() },
                                onSolicitarSuspender = { viewModel.solicitarSuspender() },
                                onSolicitarEliminar = { viewModel.solicitarEliminar() },
                                onEnviarRestablecimiento = { viewModel.solicitarEnviarRestablecimiento() },
                                onDominioSeleccionado = viewModel::aplicarDominioEmail,
                                onCerrarPanel = { viewModel.solicitarCerrarPanel() },
                                s = s
                            )
                        } else {
                            // Estado vacío cuando no hay colaborador seleccionado
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(56.dp)
                                            .clip(CircleShape)
                                            .background(FDColors.Primary.copy(alpha = 0.12f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = null,
                                            tint = FDColors.Primary,
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "Expediente del Colaborador",
                                            style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                                            color = FDColors.TextPrimary
                                        )
                                        Text(
                                            text = "Selecciona un colaborador de la lista izquierda para ver sus datos, rol y accesos.",
                                            style = FDType.Caption,
                                            color = FDColors.TextSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Vista vertical compacta
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.lg)
                ) {
                    if (panelAbierto) {
                        Surface(
                            color = FDColors.Surface,
                            shape = FDShapes.Large,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            UsuarioFormularioPanel(
                                state = state,
                                onFieldChanged = viewModel::onFieldChanged,
                                onRolSelected = viewModel::onRolSelected,
                                onSucursalSelected = viewModel::onSucursalSelected,
                                onAccesoChanged = viewModel::onAccesoChanged,
                                onPermisoModuloChanged = viewModel::onPermisoModuloChanged,
                                onToggleTodosPermisos = viewModel::onToggleTodosPermisos,
                                onReintentarHerramientas = { viewModel.reintentarHerramientas() },
                                onGuardar = { viewModel.guardarUsuario() },
                                onSolicitarSuspender = { viewModel.solicitarSuspender() },
                                onSolicitarEliminar = { viewModel.solicitarEliminar() },
                                onEnviarRestablecimiento = { viewModel.solicitarEnviarRestablecimiento() },
                                onDominioSeleccionado = viewModel::aplicarDominioEmail,
                                onCerrarPanel = { viewModel.solicitarCerrarPanel() },
                                s = s
                            )
                        }
                    } else {
                        Surface(
                            color = FDColors.Surface,
                            shape = FDShapes.Large,
                            border = BorderStroke(1.dp, FDColors.Border),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier.padding(FDSpacing.lg),
                                verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "DIRECTORIO DE PERSONAL",
                                        style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Button(
                                        onClick = { viewModel.solicitarIniciarNuevoUsuario() },
                                        shape = FDShapes.Small,
                                        colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Nuevo", style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                                    }
                                }

                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(state.usuariosFiltrados, key = { it.id }) { usuario ->
                                        UsuarioItemCard(
                                            usuario = usuario,
                                            estaSeleccionado = false,
                                            esUsuarioActual = state.usuarioActualUid == usuario.id,
                                            s = s,
                                            onClick = { viewModel.solicitarSeleccionarUsuario(usuario) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
