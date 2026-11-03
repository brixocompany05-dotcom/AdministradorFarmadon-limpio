package com.app.administradorfarmadon.navegacion.ui

import androidx.camera.core.ExperimentalGetImage
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.ThemeViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.navegacion.sidebar.logica.SidebarViewModel
import com.app.administradorfarmadon.navegacion.sidebar.ui.FarmadonSidebar
import com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme
import com.app.administradorfarmadon.suscripcion.alertas.datos.TipoAlertaSuscripcion
import com.app.administradorfarmadon.suscripcion.alertas.logica.AlertaSuscripcionViewModel
import com.app.administradorfarmadon.suscripcion.alertas.ui.AlertaFlotanteBanner
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoManager
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoViewModel
import com.app.administradorfarmadon.configuracion.plan.logica.PlanFacturacionViewModel
import com.app.administradorfarmadon.sesion.logica.SesionViewModel
import com.app.administradorfarmadon.suscripcion.nucleo.ValidadorEstadoBloqueo
import com.app.administradorfarmadon.suscripcion.vigencia.logica.SuscripcionViewModel
import com.app.administradorfarmadon.suscripcion.vigencia.ui.PantallaMensajeBloqueo
import com.app.administradorfarmadon.suscripcion.vigencia.ui.PantallaSuscripcionVencida
import com.google.firebase.auth.FirebaseAuth

private const val MIN_SUPPORTED_WIDTH_DP = 600

/**
 * Shell Principal de la Aplicación.
 * Une el menú lateral (FarmadonSidebar), los guardias de seguridad/suscripción,
 * las alertas globales de red y el grafo de navegación (AppNavGraph).
 * Orquesta: SesionViewModel (contexto de usuario/farmacia), SuscripcionViewModel (vigencia) y SidebarViewModel (menú).
 */
@ExperimentalGetImage
@Composable
fun ContenedorAplicacion(
    navController: NavHostController = rememberNavController(),
    sesionViewModel: SesionViewModel = viewModel(),
    suscripcionViewModel: SuscripcionViewModel = viewModel(),
    sidebarViewModel: SidebarViewModel = viewModel(),
    themeViewModel: ThemeViewModel = viewModel(),
    alertaViewModel: AlertaSuscripcionViewModel = viewModel(),
    reportarPagoViewModel: ReportarPagoViewModel = viewModel(),
    planFacturacionViewModel: PlanFacturacionViewModel = viewModel(),
    onLogout: () -> Unit = {}
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val alertaVisible by alertaViewModel.alertaVisible.collectAsState()

    // Suscripción y Guardia de Vigencia (SuscripcionViewModel)
    val suscripcionVencida by suscripcionViewModel.vencida.collectAsState()
    val clienteSuspendido by suscripcionViewModel.suspendida.collectAsState()
    val estadoBloqueo by suscripcionViewModel.estadoBloqueo.collectAsState()
    val motivoBloqueo by suscripcionViewModel.motivoBloqueo.collectAsState()
    val modalidadPausa by suscripcionViewModel.modalidadPausa.collectAsState()
    val pausadoDesdeTexto by suscripcionViewModel.pausadoDesdeTexto.collectAsState()
    val pausadoHastaTexto by suscripcionViewModel.pausadoHastaTexto.collectAsState()
    val diasRestantesPausa by suscripcionViewModel.diasRestantesPausa.collectAsState()
    val puedeReportar by suscripcionViewModel.puedeReportar.collectAsState()
    val suscripcionNoVerificable by suscripcionViewModel.noVerificable.collectAsState()
    val planPermiteMultiSede by suscripcionViewModel.planPermiteMultiSede.collectAsState()
    val featuresPlan by suscripcionViewModel.featuresPlan.collectAsState()
    val isSuscripcionLoading by suscripcionViewModel.isLoading.collectAsState()
    val errorSuscripcion by suscripcionViewModel.errorCarga.collectAsState()

    // Datos vivos para "cómo pagar" en la pantalla de vencida (monto a pagar).
    val pagoUiState by reportarPagoViewModel.uiState.collectAsState()
    // Moneda viva del contrato: la fuente real del símbolo, nunca escrito a mano.
    val planUiState by planFacturacionViewModel.uiState.collectAsState()

    // Celebración única: si el cuadro de reporte ya festejó ESTA aprobación en
    // contexto, el aviso flotante gemelo se acusa en silencio por el mismo camino
    // que ENTENDIDO: la persona celebra una sola vez, no dos.
    LaunchedEffect(pagoUiState.aprobacionCelebradaId, alertaVisible) {
        val banner = alertaVisible
        val celebradoId = pagoUiState.aprobacionCelebradaId
        if (banner?.tipo == TipoAlertaSuscripcion.PAGO_EXITOSO &&
            celebradoId.isNotBlank() && banner.referenciaId == celebradoId
        ) {
            alertaViewModel.descartarAlertaManual(banner.id)
        }
    }

    // Sesión, Usuario, Farmacia y Sedes (SesionViewModel)
    val nombreFarmacia by sesionViewModel.nombreFarmacia.collectAsState()
    val sucursalNombre by sesionViewModel.sucursalNombre.collectAsState()
    val estadoComercial by sesionViewModel.estadoComercial.collectAsState()
    val rolNombre by sesionViewModel.rolNombre.collectAsState()
    val rolIdEfectivo by sesionViewModel.rolIdEfectivo.collectAsState()
    val sucursalIdEfectiva by sesionViewModel.sucursalIdEfectiva.collectAsState()
    val sucursalesDisponibles by sesionViewModel.sucursalesDisponibles.collectAsState()
    val esItinerante by sesionViewModel.esItinerante.collectAsState()
    val notificacionFlotante by sesionViewModel.notificacionFlotante.collectAsState()
    val avisoCambioSede by sesionViewModel.avisoCambioSede.collectAsState()
    val errorCargaSesion by sesionViewModel.errorCarga.collectAsState()
    val sesionRevocada by sesionViewModel.sesionRevocada.collectAsState()
    val isSesionLoading by sesionViewModel.isLoading.collectAsState()
    val clienteIdActivo by sesionViewModel.clienteIdActivo.collectAsState()
    val featureOverrides by sesionViewModel.featureOverrides.collectAsState()
    val permisosUsuario by sesionViewModel.permisosUsuario.collectAsState()
    val esDueno by sesionViewModel.esDueno.collectAsState()

    // Menú Lateral (SidebarViewModel)
    val sidebarItems by sidebarViewModel.items.collectAsState()
    val isSidebarLoading by sidebarViewModel.isLoading.collectAsState()
    val errorMenu by sidebarViewModel.errorCarga.collectAsState()
    val avisoMenuSinHerramientas by sidebarViewModel.avisoMenuSinHerramientas.collectAsState()
    val avisoMenuSinPermisos by sidebarViewModel.avisoMenuSinPermisos.collectAsState()

    val esTemaOscuro by themeViewModel.esTemaOscuro.collectAsState()
    SideEffect { SidebarTheme.isDark = esTemaOscuro }

    val contexto = androidx.compose.ui.platform.LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    // Sincronización entre dueños
    LaunchedEffect(clienteIdActivo) {
        if (clienteIdActivo.isNotBlank()) {
            suscripcionViewModel.iniciar(clienteIdActivo)
        }
    }

    // Vigilante de avisos: en el primer inicio arranca antes que la sesión y
    // se apaga al ver el cliente vacío. Se relanza cuando el cliente y el rol
    // ya cargaron (llamar de nuevo es seguro: cancela la escucha anterior).
    LaunchedEffect(clienteIdActivo, esDueno) {
        if (clienteIdActivo.isNotBlank()) {
            alertaViewModel.iniciarEscuchaAlertas()
        }
    }

    LaunchedEffect(estadoComercial) {
        suscripcionViewModel.actualizarEstadoComercial(estadoComercial)
    }

    LaunchedEffect(planPermiteMultiSede) {
        sesionViewModel.actualizarPlanPermiteMultiSede(planPermiteMultiSede)
    }

    LaunchedEffect(featuresPlan, featureOverrides, permisosUsuario, esDueno) {
        sidebarViewModel.actualizarContexto(
            features = featuresPlan,
            overrides = featureOverrides,
            permisos = permisosUsuario,
            esDueno = esDueno
        )
    }

    // El error de la suscripción no va al snackbar: lo muestra su propia pantalla de
    // bloqueo con su reintento (un solo aviso y una sola recuperación por causa, R19).
    val errorActivo = errorCargaSesion ?: errorMenu
    LaunchedEffect(errorActivo) {
        // El cartel siempre refleja el error vigente: si la causa se resolvió
        // (ej. el menú cargó tras el timeout), el cartel viejo se retira solo
        // en vez de acusar un error falso (F6).
        snackbarHostState.currentSnackbarData?.dismiss()
        if (errorActivo != null) {
            val result = snackbarHostState.showSnackbar(
                message = errorActivo,
                actionLabel = "Reintentar",
                withDismissAction = true
            )
            if (result == SnackbarResult.ActionPerformed) {
                sesionViewModel.recargarSesion()
                suscripcionViewModel.recargarSuscripcion()
                sidebarViewModel.recargar()
            }
        }
    }

    val currentAuthUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

    // ÚNICA puerta real de cerrar sesión
    val logoutReal = {
        sesionViewModel.registrarCierreSesionUsuario()
        onLogout()
    }

    // Sincronización de sesión en tiempo real con SessionManager
    LaunchedEffect(sucursalIdEfectiva, rolIdEfectivo, rolNombre) {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.init(contexto)
        if (sucursalIdEfectiva.isNotBlank()) {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.sucursalId = sucursalIdEfectiva
        }
        val rolFinal = if (rolNombre.isNotBlank()) rolNombre else rolIdEfectivo
        if (rolFinal.isNotBlank()) {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol = rolFinal
        }
    }

    var isInventoryDetailOpen by remember { mutableStateOf(false) }
    var isFocusModeActive by remember { mutableStateOf(false) }
    val shouldBlur by remember { derivedStateOf { isFocusModeActive } }

    LaunchedEffect(currentAuthUid) {
        if (currentAuthUid.isNotBlank()) {
            sesionViewModel.recargarSesion()
            suscripcionViewModel.recargarSuscripcion()
        }
    }

    if (FirebaseAuth.getInstance().currentUser == null) {
        LaunchedEffect(Unit) {
            onLogout()
        }
        return
    }

    val isInitialLoading = isSesionLoading || isSuscripcionLoading

    // Bloqueo de acceso por suscripción/pausa/suspensión (R21).
    // R21 + R19: el bloqueo SOLO se muestra cuando el servidor ya confirmó el estado. Mientras
    // se verifica o si la verificación falló, NO se pinta "acceso restringido" (eso sería un
    // bloqueo falso por una carga lenta o un error de red): se espera la respuesta real y, si
    // no se puede verificar, se ve el error con opción de reintentar, nunca un bloqueo inventado.
    // Bloqueo por vigencia NO confirmada (R21): sin fecha de fin legible o sin
    // respuesta de la central no se opera. La persona ve la causa real y puede
    // reintentar: nunca un "está vigente" inventado ni un bloqueo falso.
    if (suscripcionNoVerificable != null && !isSuscripcionLoading) {
        PantallaSuscripcionVencida(
            estadoBloqueo = ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO,
            motivoBloqueo = suscripcionNoVerificable.orEmpty(),
            modalidadPausa = modalidadPausa,
            pausadoDesdeTexto = pausadoDesdeTexto,
            pausadoHastaTexto = pausadoHastaTexto,
            diasRestantesPausa = diasRestantesPausa,
            cargando = isInitialLoading,
            nombreFarmacia = nombreFarmacia,
            montoARepostar = pagoUiState.precioCalculado,
            monedaSimbolo = planUiState.planInfo.monedaSimbolo,
            onCerrarSesion = logoutReal,
            onVerificarEstado = { suscripcionViewModel.recargarSuscripcion() },
            puedeReportar = puedeReportar
        )
        return
    }

    val bloqueoConfirmado = (suscripcionVencida || clienteSuspendido) &&
        !isSuscripcionLoading &&
        errorSuscripcion == null

    if (bloqueoConfirmado) {
        PantallaSuscripcionVencida(
            estadoBloqueo = estadoBloqueo,
            motivoBloqueo = motivoBloqueo,
            modalidadPausa = modalidadPausa,
            pausadoDesdeTexto = pausadoDesdeTexto,
            pausadoHastaTexto = pausadoHastaTexto,
            diasRestantesPausa = diasRestantesPausa,
            cargando = isInitialLoading,
            nombreFarmacia = nombreFarmacia,
            montoARepostar = pagoUiState.precioCalculado,
            monedaSimbolo = planUiState.planInfo.monedaSimbolo,
            tieneCorreccionPendiente = pagoUiState.ultimaSolicitud?.estaObservada == true,
            mensajeCorreccion = pagoUiState.ultimaSolicitud?.mensajeBrixo.orEmpty(),
            enRevision = pagoUiState.esEnRevision,
            puedeReportar = puedeReportar,
            onCerrarSesion = logoutReal,
            onVerificarEstado = {
                sesionViewModel.recargarSesion()
                suscripcionViewModel.recargarSuscripcion()
            }
        )
        return
    }

    // Bloqueo de sesión revocada: la pantalla se queda quieta con la causa
    // real y un botón "Entendido". Recién cuando la persona lo toca se sale
    // al inicio (nunca se salta sola al login sin dejar leer).
    if (sesionRevocada != null && !isSesionLoading) {
        val bloqueo = sesionRevocada
        if (bloqueo != null) {
            PantallaMensajeBloqueo(
                titulo = bloqueo.titulo,
                mensaje = bloqueo.mensaje,
                textoBoton = "Entendido, salir al inicio",
                onBoton = {
                    sesionViewModel.confirmarSesionRevocada()
                    logoutReal()
                }
            )
        }
        return
    }

    val screenWidth = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp

    Box(modifier = Modifier.fillMaxSize()) {
        if (screenWidth < MIN_SUPPORTED_WIDTH_DP.dp) {
            PantallaNoCompatible()
            return@Box
        }

        if (isInitialLoading) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = TokensFarmadon.colores.fondoBase
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = FDColors.Primary)
                }
            }
            return@Box
        }

        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(TokensFarmadon.colores.fondoBase)
                .then(if (shouldBlur) Modifier.blur(12.dp) else Modifier)
        ) {
            FarmadonSidebar(
                currentRoute = currentRoute,
                items = sidebarItems,
                isLoading = isSidebarLoading,
                avisoMenuSinHerramientas = avisoMenuSinHerramientas,
                avisoMenuSinPermisos = avisoMenuSinPermisos,
                nombreFarmacia = nombreFarmacia,
                sucursalNombre = sucursalNombre,
                sucursalIdActual = sucursalIdEfectiva,
                isDarkMode = esTemaOscuro,
                esItinerante = esItinerante,
                planPermiteMultiSede = planPermiteMultiSede,
                sucursales = sucursalesDisponibles,
                onCambiarSucursal = { id, nom ->
                    sesionViewModel.cambiarSucursalActiva(id, nom)
                },
                onToggleTheme = { themeViewModel.alternarTema() },
                onNavigate = { route ->
                    navigateToTab(navController, route, contexto)
                }
            )

            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .width(1.dp)
                    .background(SidebarTheme.Border)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(TokensFarmadon.colores.fondoBase)
                    // El teclado de la tablet nunca tapa el contenido: el área
                    // de trabajo se encoge y deja el espacio justo para que el
                    // campo que se está escribiendo quede siempre a la vista.
                    .imePadding()
            ) {
                BannerConexionGlobal()

                BannerImpresoraGlobal()

                AppNavGraph(
                    navController = navController,
                    onLogout = logoutReal,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.systemBars)
                        .consumeWindowInsets(WindowInsets.systemBars),
                    onInventoryDetailStateChanged = { isInventoryDetailOpen = it },
                    onFocusModeChanged = { isFocusModeActive = it }
                )
            }
        }

        // Overlay de Notificaciones Flotantes / Dynamic Island
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AnimatedVisibility(
                visible = notificacionFlotante != null,
                enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut()
            ) {
                notificacionFlotante?.let { texto ->
                    LaunchedEffect(texto) {
                        kotlinx.coroutines.delay(4000)
                        sesionViewModel.descartarNotificacionFlotante()
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(30.dp))
                            .border(0.8.dp, TokensFarmadon.colores.cardBorde, RoundedCornerShape(30.dp)),
                        color = TokensFarmadon.colores.cardElevada,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(SidebarTheme.Accent.copy(alpha = 0.15f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Storefront,
                                    contentDescription = null,
                                    tint = SidebarTheme.Accent,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = texto,
                                style = TokensFarmadon.tipografia.cuerpoPequeno.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                ),
                                color = TokensFarmadon.colores.textoPrincipal
                            )
                            IconButton(
                                onClick = { sesionViewModel.descartarNotificacionFlotante() },
                                modifier = Modifier.size(20.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = TokensFarmadon.colores.textoTerciario,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
            }

            AlertaFlotanteBanner(
                alerta = alertaVisible,
                onVerDetalle = {
                    alertaVisible?.let { a ->
                        // "Entendido" del aviso de vencimiento: solo marca visto de ESTE mes y cierra.
                        // Al renovar, el id cambia y el aviso vuelve. No arrastra a otra pantalla.
                        if (a.tipo == TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D ||
                            a.tipo == TipoAlertaSuscripcion.PAGO_EXITOSO
                        ) {
                            alertaViewModel.descartarAlertaManual(a.id)
                            return@let
                        }
                        when (a.tipo) {
                            // "Reintentar" de una falla real: vuelve a escuchar de verdad. Si sigue
                            // fallando, el aviso sigue visible con su causa: nunca se calla.
                            TipoAlertaSuscripcion.ERROR_VERIFICACION ->
                                alertaViewModel.iniciarEscuchaAlertas()
                            TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO -> {
                                alertaViewModel.descartarAlertaManual(a.id)
                                ReportarPagoManager.abrirDialogoManual()
                            }
                            else -> navController.navigate("config_plan") {
                                launchSingleTop = true
                            }
                        }
                    }
                },
                onDescartar = { alertaId ->
                    alertaViewModel.descartarAlertaManual(alertaId)
                }
            )
        }

        // Cambio de sede: diálogo que espera el "Entendido" de la persona,
        // nunca se esconde solo por tiempo mientras atiende en mostrador.
        avisoCambioSede?.let { aviso ->
            DialogoCambioSede(
                aviso = aviso,
                onEntendido = { sesionViewModel.confirmarAvisoCambioSede() }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.wrapContentSize(Alignment.BottomCenter)
        )
    }
}

/**
 * Navega a un módulo del menú. Si la app instalada aún no conoce esa ruta
 * (herramienta nueva del panel), avisa con calma en vez de un toque mudo.
 */
private fun navigateToTab(navController: NavHostController, route: String, contexto: android.content.Context) {
    if (navController.graph.findNode(route) == null) {
        android.util.Log.w("FARMADON_NAV", "Módulo sin ruta en esta versión: $route")
        android.widget.Toast.makeText(
            contexto,
            "Módulo no disponible en esta versión. Actualiza la app para verlo.",
            android.widget.Toast.LENGTH_LONG
        ).show()
        return
    }
    try {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    } catch (e: Exception) {
        android.util.Log.w("FARMADON_NAV", "Navegación a módulo sin ruta: ${e.message}", e)
        android.widget.Toast.makeText(contexto, "No se pudo abrir el módulo.", android.widget.Toast.LENGTH_SHORT).show()
    }
}
