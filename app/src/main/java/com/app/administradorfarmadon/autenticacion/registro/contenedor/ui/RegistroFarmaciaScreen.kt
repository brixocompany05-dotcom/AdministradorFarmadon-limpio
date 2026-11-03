package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.rememberScrollState
import androidx.activity.compose.BackHandler
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import com.app.administradorfarmadon.autenticacion.registro.contenedor.logica.RegistroFarmaciaViewModel
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.BarraSuperiorRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.DialogoRestaurarBorrador
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.PanelIncidenteRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.PrecargandoExpediente
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.SeccionPasoUnoRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.VeloProgresoRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes.fondoRegistro
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui.AddressPickerDialog
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui.ExitoRegistroScreen
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui.MinimalProgressLine
import com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui.PasoSeleccionPlan
import com.app.administradorfarmadon.disenotemaapp.ui.*
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegistroFarmaciaScreen(
    viewModel: RegistroFarmaciaViewModel,
    onBackClick: () -> Unit,
    onRegistroExitoso: () -> Unit,
    onNavigateToLogin: (String) -> Unit
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val s = recordarMedidaAdaptativa()
    val scrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    
    val isImeVisible = WindowInsets.isImeVisible
    val dismissThresholdPx = with(density) { 90.dp.toPx() }
    var dragAccumulated by remember { mutableFloatStateOf(0f) }
    var ignoreDragByFocus by remember { mutableStateOf(false) }
    val isProgrammaticScroll = remember { mutableStateOf(false) }

    LaunchedEffect(isImeVisible) {
        if (!isImeVisible) dragAccumulated = 0f
    }
    
    LaunchedEffect(ignoreDragByFocus) {
        if (ignoreDragByFocus) {
            delay(700)
            ignoreDragByFocus = false
        }
    }

    val nestedScrollConnection = remember(isImeVisible, ignoreDragByFocus, isProgrammaticScroll.value) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput 
                    && isImeVisible 
                    && !ignoreDragByFocus
                    && !isProgrammaticScroll.value
                ) {
                    dragAccumulated += abs(available.y)
                    if (dragAccumulated > dismissThresholdPx) {
                        focusManager.clearFocus()
                        dragAccumulated = 0f
                    }
                }
                return Offset.Zero
            }
            
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !isImeVisible) {
                    dragAccumulated = 0f
                }
                return Offset.Zero
            }
        }
    }

    var showMapPickerForField by remember { mutableStateOf<String?>(null) }
    var showRestoreDraftDialog by remember { mutableStateOf(false) }
    val keyboardController = LocalSoftwareKeyboardController.current

    // BackHandler: prioridad -> cerrar incidentes, picker mapa, teclado, paso atrás, salida
    BackHandler(enabled = state.incidenteActual != null) { viewModel.descartarIncidente() }
    BackHandler(enabled = state.incidenteActual == null && showMapPickerForField != null) { showMapPickerForField = null }
    BackHandler(enabled = state.incidenteActual == null && showMapPickerForField == null && showRestoreDraftDialog) { showRestoreDraftDialog = false }
    BackHandler(enabled = state.incidenteActual == null && showMapPickerForField == null && !showRestoreDraftDialog && isImeVisible) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    BackHandler(enabled = state.incidenteActual == null && showMapPickerForField == null && !showRestoreDraftDialog && !isImeVisible) {
        if (state.pasoActual > 1) viewModel.previousStep() else onBackClick()
    }
    BackHandler(enabled = state.cargando) {
        // La creación de cuenta y expediente es indivisible: no se abandona a mitad.
    }

    LaunchedEffect(state.pasoActual) {
        scrollState.scrollTo(0)
    }

    LaunchedEffect(Unit) {
        // Solo preguntar por el borrador si NO es una corrección
        if (!state.esCorreccion && viewModel.hayBorrador()) {
            showRestoreDraftDialog = true
        }
    }

    DialogoRestaurarBorrador(
        visible = showRestoreDraftDialog,
        onContinuar = {
            showRestoreDraftDialog = false
            viewModel.restaurarDesdeBorrador()
        },
        onEmpezarDeCero = {
            showRestoreDraftDialog = false
            viewModel.limpiarBorradorYReiniciar()
        },
        onCerrar = { showRestoreDraftDialog = false }
    )

    if (showMapPickerForField != null) {
        AddressPickerDialog(
            onAddressSelected = { address, lat, lng ->
                val field = showMapPickerForField
                if (field != null) {
                    if (field == "direccion") {
                        viewModel.onAddressSelected(address, lat, lng)
                    } else {
                        viewModel.onFieldChanged(field, address)
                    }
                }
                showMapPickerForField = null
            },
            onDismiss = { showMapPickerForField = null }
        )
    }

    Scaffold(
        topBar = {
            if (!state.exitoso) {
                BarraSuperiorRegistro(
                    esCorreccion = state.esCorreccion,
                    pasoActual = state.pasoActual,
                    titulo = when {
                        state.esCorreccion -> "Corrige los datos observados"
                        state.pasoActual == 1 -> "Datos del negocio"
                        else -> "Elige tu plan"
                    },
                    textoAccion = when {
                        state.pasoActual == 1 && state.esCorreccion -> "Enviar"
                        state.pasoActual == 1 -> "Continuar"
                        else -> "Enviar"
                    },
                    onAccion = { viewModel.nextStep() },
                    cargando = state.cargando,
                    onBack = {
                        if (state.pasoActual > 1) viewModel.previousStep()
                        else onBackClick()
                    }
                )
            }
        },
        // El fondo lo pinta el propio Scaffold (gris agrupado de iOS); el
        // contenedor va transparente para que se vea el halo del degradado.
        containerColor = Color.Transparent,
        modifier = Modifier
            .fillMaxSize()
            .fondoRegistro(),
        contentWindowInsets = WindowInsets.systemBars
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                // El teclado se descuenta AQUÍ, a nivel de pantalla: así la
                // barra de acción sube con el teclado y nunca queda debajo
                // tapando el último campo del formulario.
                .imePadding()
        ) {
            if (state.exitoso) {
                ExitoRegistroScreen(
                    onNavigateToLogin = onNavigateToLogin,
                    email = state.paso1.email,
                    s = s,
                    esCorreccion = state.esCorreccion
                )
            } else if (state.precargandoCorreccion) {
                PrecargandoExpediente(onVolver = onBackClick)
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = s.padScreenH),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // El título grande y el avance del asistente viven en la barra
                    // superior: en iOS el título no flota suelto en la página.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .widthIn(max = 900.dp)
                    ) {
                        AnimatedContent(
                            targetState = state.pasoActual,
                            transitionSpec = {
                                if (targetState > initialState) {
                                    (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut())
                                } else {
                                    (slideInHorizontally { -it } + fadeIn()).togetherWith(slideOutHorizontally { it } + fadeOut())
                                }
                            },
                            label = "WizardStepTransition"
                        ) { step ->
                            when (step) {
                                1 -> SeccionPasoUnoRegistro(
                                    state = state,
                                    s = s,
                                    scrollState = scrollState,
                                    nestedScrollConnection = nestedScrollConnection,
                                    isProgrammaticScroll = isProgrammaticScroll,
                                    onFieldChanged = viewModel::onFieldChanged,
                                    onPaisSeleccionado = { iso, moneda, simbolo ->
                                        viewModel.setPaisSeleccionado(iso, moneda, simbolo)
                                    },
                                    onNextStep = viewModel::nextStep,
                                    onMapClick = { showMapPickerForField = it },
                                    onLocationManual = { lat, lng -> viewModel.onLocationManual(lat, lng) },
                                    onFocus = {
                                        dragAccumulated = 0f
                                        ignoreDragByFocus = true
                                    }
                                )
                                2 -> PasoSeleccionPlan(
                                    state = state.paso2,
                                    esCorreccion = state.esCorreccion,
                                    sugerirCambioPlan = state.sugerirCambioPlan,
                                    accionSugerida = state.accionSugerida,
                                    camposACorregir = state.camposACorregir,
                                    onPlanSelected = viewModel::onPlanSelected,
                                    onNextStep = viewModel::nextStep,
                                    onRetryCargaPlanes = viewModel::reintentarCargaPlanes,
                                    onBackClick = viewModel::previousStep,
                                    cargando = state.cargando,
                                    resumenNombre = state.paso1.nombreFarmacia,
                                    resumenRuc = state.paso1.ruc,
                                    resumenEmail = state.paso1.email,
                                    paisNombre = state.paso1.paisIso,
                                    s = s
                                )
                            }
                        }
                    }
                }

                PanelIncidenteRegistro(
                    incidente = state.incidenteActual,
                    email = state.paso1.email,
                    onNavigateToLogin = onNavigateToLogin,
                    ejecutar = viewModel::ejecutarAccionIncidente,
                    onDismiss = { viewModel.descartarIncidente() },
                    s = s
                )

                VeloProgresoRegistro(
                    cargando = state.cargando && (state.progresoEnvio > 0f || viewModel.enviando),
                    esCorreccion = state.esCorreccion,
                    progreso = state.progresoEnvio,
                    mensajeProgreso = state.mensajeProgreso,
                    s = s
                )
            }
        }
    }
}

