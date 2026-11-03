package com.app.administradorfarmadon.autenticacion.login.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.autenticacion.login.logica.*
import com.app.administradorfarmadon.autenticacion.login.ui.componentes.*
import com.app.administradorfarmadon.compartido.util.SoporteContacto
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TarjetaVidrioApple
import kotlin.math.abs

/**
 * Pantalla principal de acceso de Farmadon.
 *
 * Experiencia **AMOLED de iOS**: lienzo negro puro, una sola fuente de luz
 * azul muy suave que respira detrás, la marca que entra letra a letra y el
 * formulario sobre una tarjeta de vidrio. Sin ondas de Material, sin colores
 * raros: negro, blanco y el azul de iOS.
 *
 * Implementa estrictamente el Modelo Padre-Hijos (R25) y Unidirectional Data Flow (UDF):
 * - Observa y proyecta el estado Padre inmutable ([LoginUiState]) emitido por [LoginViewModel].
 * - Prohibido mantener copias o banderas paralelas en componentes hijos; cualquier evento de
 *   usuario (cambio de campos, clics, reintentos) se canaliza directamente hacia el Padre.
 * - Estructura desacoplada: identidad visual ([LoginIdentidad]), consola de acceso ([LoginContent])
 *   y capas de diálogo/overlay ([LoginOverlays]).
 *
 * @param viewModel                   ViewModel Padre (SSOT) que gobierna el estado del módulo.
 * @param emailPrellenado             Correo traído de otra pantalla de la misma sesión para conveniencia.
 * @param onNavigateToRegistro        Abre el flujo de registro de una nueva farmacia.
 * @param onNavigateToRegistroCorrection Abre la corrección de una solicitud observada.
 * @param onNavigateToExpediente      Abre la consulta del estado del expediente.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun LoginScreen(
    viewModel: LoginViewModel,
    emailPrellenado: String? = null,
    onNavigateToRegistro: () -> Unit = {},
    onNavigateToRegistroCorrection: (String) -> Unit = {},
    onNavigateToExpediente: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = androidx.compose.ui.platform.LocalContext.current
    val s = com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa()
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.isImeVisible
    // Estabilizador con debounce: previene que una caída transitoria de 1 frame de isImeVisible
    // al transferir el foco entre dos campos haga parpadear o saltar la interfaz.
    var isImeVisibleEstable by remember { mutableStateOf(isImeVisible) }
    LaunchedEffect(isImeVisible) {
        if (isImeVisible) {
            isImeVisibleEstable = true
        } else {
            kotlinx.coroutines.delay(150)
            isImeVisibleEstable = false
        }
    }
    val isProgrammaticScroll = remember { mutableStateOf(false) }
    val dismissThresholdPx = with(density) { 90.dp.toPx() }
    var ignoreDragByFocus by remember { mutableStateOf(false) }

    val esOscuro = FDColors.isDark

    LaunchedEffect(ignoreDragByFocus) {
        if (ignoreDragByFocus) {
            kotlinx.coroutines.delay(700)
            ignoreDragByFocus = false
        }
    }
    LaunchedEffect(isProgrammaticScroll.value) {
        if (isProgrammaticScroll.value) {
            ignoreDragByFocus = true
        }
    }

    val userFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val passwordFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // ── BackHandler: overlays primero, luego teclado, luego navegación ──
    ManejadorAtrasLogin(
        uiState = uiState,
        viewModel = viewModel,
        isImeVisible = isImeVisible,
        focusManager = focusManager,
        keyboardController = keyboardController
    )

    val nestedScrollConnection = recordarConexionCierreTeclado(
        isImeVisible = isImeVisible,
        ignoreDragByFocus = ignoreDragByFocus,
        isProgrammaticScroll = isProgrammaticScroll.value,
        dismissThresholdPx = dismissThresholdPx,
        focusManager = focusManager
    )

    LaunchedEffect(emailPrellenado) {
        emailPrellenado?.let {
            viewModel.onUsuarioChange(it)
            passwordFocusRequester.requestFocus()
        }
    }

    // Autofoco: foco inmediato en correo si no hay prellenado; delay corto evita carrera con NavHost.
    // Si al abrir ya hay una capa modal (solicitud, incidente o diálogo), no se
    // abre el teclado detrás de ella: la persona ve el aviso y decide.
    LaunchedEffect(Unit) {
        val hayCapaModal = uiState.estadoSolicitud != null ||
            uiState.incidente != null ||
            uiState.mensajeDialogo != null
        if (emailPrellenado.isNullOrBlank() && !hayCapaModal) {
            kotlinx.coroutines.delay(250)
            try { userFocusRequester.requestFocus() } catch (_: Exception) {}
        }
    }

    // Luz ambiente: un único halo azul que respira muy despacio detrás del
    // contenido. Es lo que hace que la pantalla se sienta viva sinniestear.
    val transicionLuz = rememberInfiniteTransition(label = "luzLogin")
    val intensidadLuz by transicionLuz.animateFloat(
        initialValue = 0.10f,
        targetValue = 0.24f,
        animationSpec = infiniteRepeatable(
            animation = tween(7000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "intensidadLuz"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            // Lienzo AMOLED: negro puro en modo oscuro.
            .background(EstiloApple.fondoAgrupado)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            EstiloApple.acento.copy(alpha = intensidadLuz),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.05f),
                        radius = size.maxDimension * 1.1f
                    )
                )
            }
            .windowInsetsPadding(WindowInsets.systemBars)
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LoginIdentidad(
                esOscuro = esOscuro,
                modifier = Modifier.widthIn(max = 520.dp)
            )

            Box(modifier = Modifier.padding(top = 28.dp)) {
                TarjetaVidrioApple(
                    modifier = Modifier.widthIn(max = 440.dp),
                    colorFondo = if (esOscuro) {
                        Color.White.copy(alpha = 0.06f)
                    } else {
                        EstiloApple.fondoTarjeta
                    },
                    colorBorde = if (esOscuro) {
                        Color.White.copy(alpha = 0.14f)
                    } else {
                        FDColors.Border
                    },
                    elevacion = 18.dp,
                    colorSombra = Color.Black.copy(alpha = 0.55f),
                    brillo = true
                ) {
                    Column(modifier = Modifier.padding(26.dp)) {
                        when (uiState.estadoPantalla) {
                            LoginScreenState.LOGIN -> {
                                LoginContent(
                                    s = s,
                                    uiState = uiState,
                                    userFocusRequester = userFocusRequester,
                                    passwordFocusRequester = passwordFocusRequester,
                                    isProgrammaticScroll = isProgrammaticScroll,
                                    onUsuarioChange = viewModel::onUsuarioChange,
                                    onContrasenaChange = viewModel::onContrasenaChange,
                                    onIngresarClick = { viewModel.iniciarSesion() },
                                    onRecuperarContrasena = { viewModel.recuperarContrasena() },
                                    onNavigateToRegistro = onNavigateToRegistro,
                                    onNavigateToExpediente = onNavigateToExpediente,
                                    isImeVisible = isImeVisibleEstable,
                                    esOscuro = esOscuro
                                )
                            }
                            LoginScreenState.ACCESO_RESTRINGIDO -> {
                                AccesoRestringidoContent(
                                    s = s,
                                    titulo = uiState.tituloRestringido,
                                    message = uiState.mensajeRestringido.orEmpty(),
                                    onVolverClick = { viewModel.volverALogin() }
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Overlays de estado, incidentes y diálogos
        LoginOverlays(
            s = s,
            uiState = uiState,
            onCancelarCarga = { viewModel.cancelarCarga() },
            onDescartarSolicitud = { viewModel.descartarEstadoSolicitud() },
            onCorregirSolicitud = onNavigateToRegistroCorrection,
            onDescartarDialogo = { viewModel.descartarDialogo() },
            onAccionIncidente = { incidente, accion ->
                viewModel.ejecutarAccionIncidente(
                    incidente = incidente,
                    accion = accion,
                    onIrARegistro = onNavigateToRegistro,
                    onContactarSoporte = { incident ->
                        SoporteContacto.abrir(
                            context = context,
                            origen = "Login",
                            tipoIncidente = incident.tipo.toString(),
                            tituloIncidente = incident.titulo,
                            mensaje = incident.mensaje,
                            usuario = uiState.usuario
                        )
                    },
                    onCorregirSolicitud = onNavigateToRegistroCorrection
                )
            }
        )
    }
}

/**
 * Prioridad del botón atrás: primero se cierra lo abierto encima (incidente,
 * solicitud, diálogo), luego el teclado, y solo con la pantalla despejada se
 * cancela la carga o se vuelve del acceso restringido. Cada paso excluye a los
 * demás: ninguna combinación ejecuta dos cosas a la vez.
 *
 * @param uiState           estado actual del login.
 * @param viewModel         acciones del login (descartar, cancelar, volver).
 * @param isImeVisible      si el teclado está abierto.
 * @param focusManager      quita el foco al cerrar el teclado.
 * @param keyboardController oculta el teclado.
 */
@Composable
private fun ManejadorAtrasLogin(
    uiState: LoginUiState,
    viewModel: LoginViewModel,
    isImeVisible: Boolean,
    focusManager: FocusManager,
    keyboardController: SoftwareKeyboardController?
) {
    val hayAvisoAbierto =
        uiState.incidente != null || uiState.estadoSolicitud != null || uiState.mensajeDialogo != null

    BackHandler(enabled = uiState.incidente != null) {
        viewModel.descartarIncidente()
    }
    BackHandler(enabled = uiState.incidente == null && uiState.estadoSolicitud != null) {
        viewModel.descartarEstadoSolicitud()
    }
    BackHandler(enabled = uiState.incidente == null && uiState.estadoSolicitud == null && uiState.mensajeDialogo != null) {
        viewModel.descartarDialogo()
    }
    BackHandler(enabled = !hayAvisoAbierto && isImeVisible) {
        focusManager.clearFocus()
        keyboardController?.hide()
    }
    BackHandler(enabled = !hayAvisoAbierto && !isImeVisible && uiState.cargando) {
        viewModel.cancelarCarga()
    }
    BackHandler(
        enabled = !hayAvisoAbierto && !isImeVisible && !uiState.cargando &&
            uiState.estadoPantalla == LoginScreenState.ACCESO_RESTRINGIDO
    ) {
        viewModel.volverALogin()
    }
}

/**
 * Gesto de arrastre que cierra el teclado al deslizar el formulario. Lleva su
 * propio acumulador y sus reinicios: un solo lugar para este comportamiento.
 *
 * @param isImeVisible          si el teclado está abierto.
 * @param ignoreDragByFocus     si un cambio de foco debe ignorar el arrastre.
 * @param isProgrammaticScroll  si el desplazamiento lo provocó el foco, no la mano.
 * @param dismissThresholdPx    recorrido necesario para cerrar el teclado.
 * @param focusManager          quita el foco al superar el recorrido.
 */
@Composable
private fun recordarConexionCierreTeclado(
    isImeVisible: Boolean,
    ignoreDragByFocus: Boolean,
    isProgrammaticScroll: Boolean,
    dismissThresholdPx: Float,
    focusManager: FocusManager
): NestedScrollConnection {
    var dragAccumulated by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    LaunchedEffect(isImeVisible) { if (!isImeVisible) dragAccumulated = 0f }
    LaunchedEffect(isProgrammaticScroll) { if (isProgrammaticScroll) dragAccumulated = 0f }
    return remember(isImeVisible, ignoreDragByFocus, isProgrammaticScroll) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && isImeVisible && !ignoreDragByFocus && !isProgrammaticScroll) {
                    dragAccumulated += abs(available.y)
                    if (dragAccumulated > dismissThresholdPx) {
                        focusManager.clearFocus()
                        dragAccumulated = 0f
                    }
                }
                return Offset.Zero
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || !isImeVisible) dragAccumulated = 0f
                return Offset.Zero
            }
        }
    }
}
