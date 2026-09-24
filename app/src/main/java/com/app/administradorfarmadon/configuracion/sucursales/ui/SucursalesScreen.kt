package com.app.administradorfarmadon.configuracion.sucursales.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui.AddressPickerDialog
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesViewModel
import com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * PANTALLA DE GESTIÓN DE SEDES Y SUCURSALES (ENTERPRISE / MOUSE OPTIMIZED).
 *
 * Diseño amplio, cómodo y profesional para uso con mouse y teclado:
 * - Cabecera amplia con selector de filtros por estado.
 * - Panel Izquierdo: Directorio de Sedes con Banner de Capacidad del Plan y lista de sucursales.
 * - Panel Derecho: Detalle de Sede o Formulario de Registro / Edición.
 */
@Composable
fun SucursalesScreen(
    viewModel: SucursalesViewModel,
    onVolver: () -> Unit,
    onIrAConfiguracionFiscal: () -> Unit = {},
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
    val panelAbierto = state.esModoCreacion || state.sucursalSeleccionada != null
    val listState = rememberLazyListState()

    var mostrarSelectorMapa by remember { mutableStateOf(false) }
    var dispararConfeti by remember { mutableStateOf(false) }

    val mensajeExito = state.mensajeExito
    LaunchedEffect(mensajeExito) {
        if (!mensajeExito.isNullOrBlank()) {
            if (mensajeExito.contains("Sede registrada", ignoreCase = true) || mensajeExito.contains("exitosamente", ignoreCase = true)) {
                dispararConfeti = true
            }
            Toast.makeText(context, mensajeExito, Toast.LENGTH_LONG).show()
            viewModel.limpiarMensajes()
        }
    }

    val focusManagerSuc = LocalFocusManager.current
    val keyboardControllerSuc = LocalSoftwareKeyboardController.current
    val densitySuc = LocalDensity.current
    val isKeyboardVisibleSuc = WindowInsets.ime.getBottom(densitySuc) > 0

    BackHandler(enabled = true) {
        when {
            isKeyboardVisibleSuc -> {
                keyboardControllerSuc?.hide()
                focusManagerSuc.clearFocus(force = true)
            }
            mostrarSelectorMapa -> mostrarSelectorMapa = false
            state.mostrarDialogoDescartar -> viewModel.seguirEditando()
            state.mostrarDialogoEliminar || state.mostrarDialogoLimite || state.mostrarDialogoEmisorIncompleto -> viewModel.cerrarDialogos()
            panelAbierto -> viewModel.solicitarCerrarPanel()
            else -> viewModel.solicitarVolver(onVolver)
        }
    }

    // Diálogos de alerta y confirmación
    if (state.mostrarDialogoEmisorIncompleto) {
        DialogoEmisorFiscalIncompleto(
            onIrAConfiguracionFiscal = {
                viewModel.cerrarDialogoEmisorIncompleto()
                onIrAConfiguracionFiscal()
            },
            onDismiss = { viewModel.cerrarDialogoEmisorIncompleto() }
        )
    }

    if (state.mostrarDialogoLimite) {
        DialogoLimitePlan(state.planNombre, state.maxSucursales) { viewModel.cerrarDialogos() }
    }

    if (state.mostrarDialogoEliminar && state.sucursalSeleccionada != null) {
        DialogoEliminarSedePasos(
            nombreSucursal = state.sucursalSeleccionada!!.nombre,
            colaboradores = state.colaboradoresAsignados,
            sedesDisponibles = state.sucursales.filter { it.id != state.sucursalSeleccionada!!.id },
            pasoActual = state.pasoEliminarSede,
            opcionMacro = state.opcionMacroEliminarPersonal,
            subOpcionReubicar = state.subOpcionReubicar,
            sedeDestinoTodosId = state.sedeDestinoTodosId,
            mapaDestinoIndividual = state.mapaDestinoIndividual,
            onSeleccionarOpcionMacro = viewModel::seleccionarOpcionMacroEliminarPersonal,
            onSetSubOpcionReubicar = viewModel::setSubOpcionReubicar,
            onSetSedeDestinoTodos = viewModel::setSedeDestinoTodos,
            onSetSedeDestinoIndividual = viewModel::setSedeDestinoIndividual,
            onVolverPaso = viewModel::volverPasoEliminarSede,
            onConfirmarEliminar = viewModel::confirmarEliminar,
            onDismiss = viewModel::cerrarDialogos
        )
    }

    if (state.mostrarDialogoDescartar) {
        DialogoDescartarCambios({ viewModel.confirmarDescartar() }) { viewModel.seguirEditando() }
    }

    if (mostrarSelectorMapa) {
        AddressPickerDialog(
            onDismiss = { mostrarSelectorMapa = false },
            onAddressSelected = { address, lat, lng ->
                viewModel.onAddressSelected(address, lat, lng)
                mostrarSelectorMapa = false
            }
        )
    }

    if (state.accesoRestringido) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Background)
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Large,
                border = BorderStroke(1.dp, FDColors.Border)
            ) {
                Column(
                    modifier = Modifier.padding(FDSpacing.xxl),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
                ) {
                    Icon(
                        Icons.Default.Storefront,
                        contentDescription = null,
                        tint = FDColors.Warning,
                        modifier = Modifier.size(36.dp)
                    )
                    Text(
                        "ACCESO RESTRINGIDO",
                        style = FDType.Heading2.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        "Solo la sede principal puede gestionar el alta y baja de sucursales.",
                        style = FDType.Body,
                        color = FDColors.TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return@CompositionLocalProvider
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
            .background(FDColors.Background)
    ) {
        val isWide = maxWidth >= 880.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = FDSpacing.xl, vertical = FDSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            // ── 1. CABECERA PRINCIPAL CON NAVEGACIÓN ──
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
                        onClick = {
                            if (panelAbierto) viewModel.solicitarCerrarPanel()
                            else viewModel.solicitarVolver(onVolver)
                        },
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
                            text = "Sedes y Sucursales",
                            style = FDType.Heading2.copy(fontFamily = InterPremium, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "Administración de locales, direcciones físicas y series de facturación",
                            style = FDType.Caption.copy(fontFamily = InterPremium),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                // Resumen de sedes del plan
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
                            Icons.Default.Storefront,
                            contentDescription = null,
                            tint = FDColors.Primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${state.totalSucursales} de ${if (state.limiteNoConfigurado) "∞" else state.maxSucursales} sedes",
                            style = FDType.Label.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            // ── 2. PESTAÑAS DE FILTRO POR ESTADO (FUERA DE LOS PANELES) ──
            Surface(
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border),
                modifier = Modifier.fillMaxWidth()
            ) {
                SucursalesFilterTabs(
                    selectedFilter = state.filtroEstado,
                    counts = mapOf(
                        "TODAS" to state.sucursales.size,
                        "OPERANDO" to state.sucursales.count { it.activa },
                        "MANTENIMIENTO" to state.sucursales.count { !it.activa }
                    ),
                    onFilterSelected = { viewModel.setFiltroEstado(it) },
                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 4.dp)
                )
            }

            // ── 3. PANELES DE TRABAJO (IZQUIERDO VS DERECHO) ──
            if (isWide) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FDSpacing.xl)
                ) {
                    // ── PANEL IZQUIERDO: Directorio de Sedes (35% ancho) ──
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
                                text = "DIRECTORIO DE SEDES",
                                style = FDType.Label.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = FDColors.TextSecondary
                            )

                            // Banner de Plan de Capacidad
                            PlanCapacidadBanner(
                                planNombre = state.planNombre,
                                totalSucursales = state.totalSucursales,
                                maxSucursales = state.maxSucursales,
                                porcentaje = state.porcentajeOcupado,
                                puedeCrearMas = state.puedeCrearMas,
                                limiteNoConfigurado = state.limiteNoConfigurado,
                                s = s
                            )

                            // Lista de Sedes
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
                                                            Icons.Default.Add,
                                                            contentDescription = null,
                                                            tint = FDColors.Primary,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                    Column {
                                                        Text(
                                                            "Nueva Sede",
                                                            style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                                                            color = FDColors.Primary
                                                        )
                                                        Text(
                                                            "Completando dirección...",
                                                            style = FDType.Caption,
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    items(state.sucursalesFiltradas, key = { it.id }) { sucursal ->
                                        val sel = !state.esModoCreacion && state.sucursalSeleccionada?.id == sucursal.id
                                        SucursalItemCard(
                                            sucursal = sucursal,
                                            estaSeleccionada = sel,
                                            onClick = { viewModel.solicitarSeleccionarSucursal(sucursal) }
                                        )
                                    }
                                }
                            }

                            // Botón para Crear Nueva Sede
                            if (state.puedeCrearMas) {
                                FDBotonPrimario(
                                    texto = if (state.esModoCreacion) "Registrando sede..." else "Crear Nueva Sede",
                                    onClick = { viewModel.solicitarIniciarNuevaSucursal() },
                                    icono = Icons.Default.Add,
                                    habilitado = !state.esModoCreacion && !state.cargando,
                                    modifier = Modifier.fillMaxWidth().height(44.dp)
                                )
                            }
                        }
                    }

                    // ── PANEL DERECHO: Detalle / Formulario de Sede (65% ancho) ──
                    Surface(
                        color = FDColors.Surface,
                        shape = FDShapes.Large,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier
                            .weight(0.65f)
                            .fillMaxHeight()
                    ) {
                        if (panelAbierto) {
                            SucursalFormularioPanel(
                                state,
                                viewModel::onFieldChanged,
                                viewModel::onActivaChanged,
                                viewModel::onPagoSeleccionadoChanged,
                                { mostrarSelectorMapa = true },
                                { viewModel.avanzarPasoCreacion() },
                                { viewModel.retrocederPasoCreacion() },
                                { viewModel.guardarSucursal() },
                                { viewModel.solicitarEliminar() },
                                { viewModel.solicitarCerrarPanel() },
                                s,
                                onAddressSelected = viewModel::onAddressSelected
                            )
                        } else {
                            EmptyDetailPlaceholder()
                        }
                    }
                }
            } else {
                // Layout vertical para pantallas estrechas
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
                            SucursalFormularioPanel(
                                state,
                                viewModel::onFieldChanged,
                                viewModel::onActivaChanged,
                                viewModel::onPagoSeleccionadoChanged,
                                { mostrarSelectorMapa = true },
                                { viewModel.avanzarPasoCreacion() },
                                { viewModel.retrocederPasoCreacion() },
                                { viewModel.guardarSucursal() },
                                { viewModel.solicitarEliminar() },
                                { viewModel.solicitarCerrarPanel() },
                                s,
                                onAddressSelected = viewModel::onAddressSelected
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
                                        text = "DIRECTORIO DE SEDES",
                                        style = FDType.Label.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    if (state.puedeCrearMas) {
                                        Button(
                                            onClick = { viewModel.solicitarIniciarNuevaSucursal() },
                                            shape = FDShapes.Small,
                                            colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Nueva", style = FDType.Label.copy(fontWeight = FontWeight.Bold))
                                        }
                                    }
                                }

                                LazyColumn(
                                    verticalArrangement = Arrangement.spacedBy(FDSpacing.xs),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    items(state.sucursalesFiltradas, key = { it.id }) { sucursal ->
                                        SucursalItemCard(
                                            sucursal = sucursal,
                                            estaSeleccionada = false,
                                            onClick = { viewModel.solicitarSeleccionarSucursal(sucursal) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ConfettiAnimation(
            mostrar = dispararConfeti,
            onTerminado = { dispararConfeti = false },
            modifier = Modifier.fillMaxSize()
        )
    }
}
}

@Composable
private fun EmptyDetailPlaceholder() {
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
                    Icons.Default.Storefront,
                    contentDescription = null,
                    tint = FDColors.Primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(
                "Configuración de la Sede",
                style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                color = FDColors.TextPrimary
            )
            Text(
                "Selecciona una sede de la lista izquierda para ver su dirección, series fiscales y datos de atención.",
                style = FDType.Caption,
                color = FDColors.TextSecondary
            )
        }
    }
}

@Composable
fun DialogoEmisorFiscalIncompleto(
    onIrAConfiguracionFiscal: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = FDColors.Warning)
                Text(
                    "Facturación Electrónica Requerida",
                    style = FDType.Heading2.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Antes de abrir una nueva sucursal, la farmacia debe tener su Emisor Fiscal (RUC, datos y credenciales) configurado y verificado desde la Sede Principal.",
                    style = FDType.Body,
                    color = FDColors.TextPrimary
                )
                Text(
                    "Esto garantiza que la nueva sede nazca con sus series fiscales oficiales (B00n, F00n) y pueda emitir comprobantes legalmente ante SUNAT.",
                    style = FDType.Caption,
                    color = FDColors.TextSecondary
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onIrAConfiguracionFiscal,
                colors = ButtonDefaults.buttonColors(containerColor = FDColors.Primary)
            ) {
                Text("Configurar Facturación")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Entendido", color = FDColors.TextSecondary)
            }
        },
        containerColor = FDColors.Surface,
        shape = FDShapes.Medium
    )
}
