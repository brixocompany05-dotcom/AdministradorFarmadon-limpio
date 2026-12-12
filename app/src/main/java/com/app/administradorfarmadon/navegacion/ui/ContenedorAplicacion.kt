package com.app.administradorfarmadon.navegacion.ui

import androidx.camera.core.ExperimentalGetImage
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import compose.icons.FeatherIcons
import compose.icons.feathericons.LogOut
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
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
import kotlinx.coroutines.flow.first
import com.app.administradorfarmadon.sesion.ui.CambioSedeOverlay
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
    soporteViewModel: com.app.administradorfarmadon.soporte.logica.SoporteViewModel = viewModel(),
    onLogout: () -> Unit = {}
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val soporteUiState by soporteViewModel.uiState.collectAsState()
    val contextoRed = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(contextoRed) {
        soporteViewModel.vincularObservadorRed(contextoRed)
    }

    val launcherPermisoNotif = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            val yaTiene = androidx.core.content.ContextCompat.checkSelfPermission(
                contextoRed,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!yaTiene) {
                val prefs = contextoRed.getSharedPreferences("farmadon_ux_prefs", android.content.Context.MODE_PRIVATE)
                if (!prefs.getBoolean("notif_perm_solicitado", false)) {
                    prefs.edit().putBoolean("notif_perm_solicitado", true).apply()
                    launcherPermisoNotif.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        }
    }

    val destinoNotif by com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.destinoPendiente.collectAsState()
    LaunchedEffect(destinoNotif) {
        val destino = destinoNotif ?: return@LaunchedEffect
        navigateToTab(navController, "inventario", contextoRed)
        val entryInv = runCatching { navController.getBackStackEntry("inventario") }.getOrNull()
        when (destino) {
            is com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.DestinoNotificacion.AbrirProducto -> {
                entryInv?.savedStateHandle?.set("productoIdParaAbrir", destino.productId)
            }
            com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.DestinoNotificacion.AbrirPanelAlertas -> {
                entryInv?.savedStateHandle?.set("abrirPanelAlertas", true)
            }
        }
        com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.consumirDestino()
    }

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
    val cambioSedeEnCurso by sesionViewModel.cambioSedeEnCurso.collectAsState()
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

    LaunchedEffect(featuresPlan, featureOverrides, permisosUsuario, esDueno, isSuscripcionLoading) {
        sidebarViewModel.actualizarContexto(
            features = featuresPlan,
            overrides = featureOverrides,
            permisos = permisosUsuario,
            esDueno = esDueno
        )
        // La misma resolución del menú queda publicada para las puertas de
        // sesión (chat): sin plan cargado se conserva lo último conocido.
        PermisosSesion.publicarPlan(
            features = featuresPlan,
            overrides = featureOverrides,
            cargado = !isSuscripcionLoading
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

    // El desmontaje total vive en la raíz (PantallaPrincipal.cerrarSesionTotal):
    // presencia, ViewModels anclados a la Activity, workers, caché local de
    // Firestore y reinicio del proceso. Aquí solo se delega.
    val logoutReal = {
        onLogout()
    }

    // Sincronización de sesión en tiempo real con SessionManager.
    // La sede la escribe ÚNICAMENTE SesionViewModel (login / cambio explícito);
    // aquí solo se sincroniza el rol. Antes esta línea volvía a escribir una
    // sede vieja y competía con el login.
    LaunchedEffect(rolIdEfectivo, rolNombre) {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.init(contexto)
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
        } else {
            soporteViewModel.alCerrarSesion()
        }
    }

    val farmaciaSoporteId = clienteIdActivo.ifBlank {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.clienteIdGarantizado
    }
    LaunchedEffect(currentAuthUid, farmaciaSoporteId) {
        if (currentAuthUid.isNotBlank() && farmaciaSoporteId.isNotBlank()) {
            soporteViewModel.sincronizarContextoSesion(currentAuthUid, farmaciaSoporteId)
        }
    }

    if (FirebaseAuth.getInstance().currentUser == null) {
        LaunchedEffect(Unit) {
            soporteViewModel.alCerrarSesion()
            onLogout()
        }
        return
    }

    val isInitialLoading = isSesionLoading || isSuscripcionLoading || isSidebarLoading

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

    // Precarga escalonada de todos los módulos desde el arranque/splash (sin esperar a entrar
    // a cada pestaña y sin recolectar sus StateFlows aquí para no provocar recomposiciones).
    val ownerPrecarga = contexto as? androidx.lifecycle.ViewModelStoreOwner
    LaunchedEffect(ownerPrecarga) {
        val vmOwner = ownerPrecarga ?: return@LaunchedEffect
        val provider = androidx.lifecycle.ViewModelProvider(vmOwner)
        provider[com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel::class.java]
        kotlinx.coroutines.delay(120L)
        provider[com.app.administradorfarmadon.ventas.nuevaventa.logica.NuevaVentaViewModel::class.java]
        kotlinx.coroutines.delay(140L)
        provider[com.app.administradorfarmadon.compras.logica.ComprasViewModel::class.java]
        kotlinx.coroutines.delay(140L)
        provider[com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosViewModel::class.java]
        provider[com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigViewModel::class.java]
        kotlinx.coroutines.delay(140L)
        provider[com.app.administradorfarmadon.clientes.logica.ClientesViewModel::class.java]
        kotlinx.coroutines.delay(140L)
        provider[com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaViewModel::class.java]
        kotlinx.coroutines.delay(140L)
        provider[com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalesViewModel::class.java]
        provider[com.app.administradorfarmadon.configuracion.usuarios.logica.UsuariosViewModel::class.java]
    }

    // Esperar a que Inventario tenga su primera foto/página antes de soltar el escenario splash
    // (si ya terminó durante el splash de VIORA, resuelve al instante sin espera extra).
    var inventarioInicialListo by remember { mutableStateOf(false) }
    LaunchedEffect(ownerPrecarga) {
        val vmOwner = ownerPrecarga
        if (vmOwner == null) {
            inventarioInicialListo = true
            return@LaunchedEffect
        }
        val invVm = androidx.lifecycle.ViewModelProvider(vmOwner)[
            com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel::class.java
        ]
        kotlinx.coroutines.withTimeoutOrNull(1800L) {
            invVm.uiState.first { !it.isLoading || it.productsList.isNotEmpty() }
        }
        inventarioInicialListo = true
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (screenWidth < MIN_SUPPORTED_WIDTH_DP.dp) {
            PantallaNoCompatible()
            return@Box
        }

        if (isInitialLoading || !inventarioInicialListo) {
            // Continuidad visual sin spinner ni inventario vacío: mantiene el escenario VIORA
            // ya completado hasta que sesión, menú e inventario inicial estén listos.
            com.app.administradorfarmadon.autenticacion.compartido.ui.SplashVioraCinematico(
                iniciarCompletado = true
            )
            return@Box
        }

        val sSidebar = com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa()
        val isSidebarCollapsed by com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs.isCollapsedFlow.collectAsState()
        val textMeasurerSidebar = androidx.compose.ui.text.rememberTextMeasurer()
        val densitySidebar = androidx.compose.ui.platform.LocalDensity.current
        val expandedSidebarWidth = remember(sidebarItems, densitySidebar) {
            com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarMetrics.calcularAnchoExpandido(
                items = sidebarItems,
                textMeasurer = textMeasurerSidebar,
                density = densitySidebar
            )
        }
        val compactSidebarWidth = com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarMetrics.anchoCompacto(sSidebar.scaleFactor)
        val enConfiguracionPantallaCompleta = com.app.administradorfarmadon.navegacion.sidebar.modelo
            .esRutaConfiguracionPantallaCompleta(currentRoute)
        val enPuntoVentaPos = com.app.administradorfarmadon.navegacion.sidebar.modelo
            .esRutaPuntoVentaPos(currentRoute)
        val targetSidebarWidth = when {
            enConfiguracionPantallaCompleta -> 0.dp
            isSidebarCollapsed -> compactSidebarWidth
            else -> expandedSidebarWidth
        }
        val progresoColapsoState = androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (isSidebarCollapsed) 1f else 0f,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                stiffness = 460f,
                visibilityThreshold = 0.001f
            ),
            label = "contenedor_sidebar_colapso"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TokensFarmadon.colores.fondoBase)
                .then(if (shouldBlur) Modifier.blur(12.dp) else Modifier)
        ) {
            // El contenido se redimensiona UNA sola vez al destino y se desliza en GPU
            // (graphicsLayer) en sincronía 1:1 con el sidebar, evitando 60 relayouts por segundo.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = targetSidebarWidth)
                    .graphicsLayer {
                        if (enConfiguracionPantallaCompleta) {
                            translationX = 0f
                        } else {
                            val actualPx = androidx.compose.ui.util.lerp(
                                expandedSidebarWidth.toPx(),
                                compactSidebarWidth.toPx(),
                                progresoColapsoState.value
                            )
                            translationX = actualPx - targetSidebarWidth.toPx()
                        }
                    }
                    .background(TokensFarmadon.colores.fondoBase)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    BannerConexionGlobal()

                    BannerImpresoraGlobal()

                    val ultimoAtrasSalidaMs = remember { androidx.compose.runtime.mutableLongStateOf(0L) }
                    var mostrarAvisoSalida by remember { mutableStateOf(false) }
                    LaunchedEffect(mostrarAvisoSalida) {
                        if (mostrarAvisoSalida) {
                            kotlinx.coroutines.delay(2000L)
                            mostrarAvisoSalida = false
                        }
                    }
                    val intentarSalirApp: () -> Unit = {
                        val ahora = android.os.SystemClock.elapsedRealtime()
                        if (ahora - ultimoAtrasSalidaMs.longValue <= 2000L) {
                            mostrarAvisoSalida = false
                            (contexto as? android.app.Activity)?.finish()
                        } else {
                            ultimoAtrasSalidaMs.longValue = ahora
                            mostrarAvisoSalida = true
                        }
                    }

                    androidx.activity.compose.BackHandler(enabled = true) {
                        if (!navController.popBackStack()) {
                            intentarSalirApp()
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.systemBars)
                                .consumeWindowInsets(WindowInsets.systemBars)
                        ) {
                            val tecladoViora = com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController.current
                            val focusManagerNav = androidx.compose.ui.platform.LocalFocusManager.current
                            androidx.activity.compose.BackHandler(enabled = tecladoViora?.visible == true) {
                                tecladoViora?.cerrar()
                                focusManagerNav.clearFocus(force = true)
                            }
                            LaunchedEffect(currentRoute) {
                                tecladoViora?.cerrar()
                                focusManagerNav.clearFocus(force = true)
                            }
                            AppNavGraph(
                                navController = navController,
                                onLogout = logoutReal,
                                planPermiteMultiSede = planPermiteMultiSede,
                                permisosModulos = permisosUsuario,
                                sucursales = sucursalesDisponibles,
                                soporteViewModel = soporteViewModel,
                                modifier = Modifier.fillMaxSize(),
                                onInventoryDetailStateChanged = { isInventoryDetailOpen = it },
                                onFocusModeChanged = { isFocusModeActive = it },
                                onNavegarAModulo = { ruta -> navigateToTab(navController, ruta, contexto) },
                                onIntentarSalirApp = intentarSalirApp
                            )
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = mostrarAvisoSalida,
                            enter = slideInVertically(tween(150)) { it / 2 } + fadeIn(tween(130)),
                            exit = slideOutVertically(tween(120)) { it / 2 } + fadeOut(tween(100)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 22.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = TokensFarmadon.colores.cardElevada,
                                border = BorderStroke(0.5.dp, TokensFarmadon.colores.cardBorde),
                                shadowElevation = 6.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = compose.icons.FeatherIcons.LogOut,
                                        contentDescription = null,
                                        tint = TokensFarmadon.colores.textoSecundario,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Presiona atrás otra vez para salir",
                                        style = TokensFarmadon.tipografia.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = TokensFarmadon.colores.textoPrincipal
                                    )
                                }
                            }
                        }
                    }
                }

                val enSoporte = currentRoute == "soporte" || currentRoute == "soporte_inapp"
                val enFormularioProducto = currentRoute?.startsWith("nuevo_producto") == true ||
                    currentRoute?.startsWith("editar_producto") == true
                val enCompras = currentRoute == "compras" ||
                    currentRoute?.startsWith("compras_") == true ||
                    currentRoute in setOf(
                        "inventario_compras",
                        "gestion_compras",
                        "proveedores",
                        "inventario_proveedores"
                    )
                if (!enSoporte &&
                    !enConfiguracionPantallaCompleta &&
                    !enPuntoVentaPos &&
                    !enCompras &&
                    !enFormularioProducto &&
                    !isFocusModeActive &&
                    !isInventoryDetailOpen &&
                    soporteUiState.casoActivoParaBurbuja != null
                ) {
                    com.app.administradorfarmadon.compartido.ui.teclado.viora.ProveedorTecladoVioraSiFalta(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        com.app.administradorfarmadon.soporte.ui.componentes.BurbujaFlotanteSoporte(
                            uiState = soporteUiState,
                            onSeleccionarCaso = { soporteViewModel.seleccionarTicket(it) },
                            onActualizarBorrador = { soporteViewModel.actualizarBorrador(it) },
                            onEnviarMensaje = { soporteViewModel.enviarMensajeEnChat(it) },
                            onReintentarMensaje = { id, clientMsgId -> soporteViewModel.reintentarEnvioMensaje(id, clientMsgId) },
                            onMarcarLeido = { soporteViewModel.marcarLeidoAhora() },
                            onEnviarCaptura = { bytes ->
                                val rutaLegible = when {
                                    currentRoute?.startsWith("inventario") == true -> "Inventario"
                                    currentRoute?.startsWith("punto_venta") == true || currentRoute?.startsWith("ventas") == true -> "Punto de Venta"
                                    currentRoute?.startsWith("facturacion") == true -> "Facturación Electrónica"
                                    currentRoute?.startsWith("analitica") == true || currentRoute == "reportes" -> "Analítica y Reportes"
                                    currentRoute?.startsWith("clientes") == true -> "Clientes"
                                    currentRoute?.startsWith("compras") == true -> "Compras"
                                    currentRoute?.startsWith("configuracion") == true -> "Configuración"
                                    else -> currentRoute.orEmpty()
                                }
                                soporteViewModel.enviarCapturaDePantalla(bytes, rutaLegible)
                            },
                            onEnviarImagenConComentario = { bytes, explicacion ->
                                soporteViewModel.enviarCapturaDePantalla(
                                    bytes = bytes,
                                    pantallaActual = "",
                                    leyendaPersonalizada = explicacion,
                                    esCapturaDePantalla = false
                                )
                            },
                            onLlamarCentral = { soporteViewModel.llamarCentral(contexto) },
                            onIrASoporteCompleto = { navigateToTab(navController, "soporte", contexto) },
                            onLimpiarError = { soporteViewModel.limpiarMensajes() },
                            onAbrirAtajoModulo = { ruta -> navigateToTab(navController, ruta, contexto) },
                            onDescartarCasoCerrado = { soporteViewModel.descartarCasoBurbuja() },
                            obtenerPosicionChat = { id -> soporteViewModel.obtenerPosicionChat(id) },
                            onGuardarPosicionChat = { id, pos -> soporteViewModel.guardarPosicionChat(id, pos) },
                            evitarZonaInferiorDerecha = enPuntoVentaPos,
                            modifier = Modifier.align(Alignment.BottomEnd)
                        )
                    }
                }

                // Notificación flotante en vivo cuando BRIXO responde desde cualquier pantalla
                // Aviso sonoro oficial de la tablet y reaparición automática de la burbuja
                // cuando llega un mensaje nuevo de BRIXO (sin banner superior duplicado).
                val rootViewNotif = androidx.compose.ui.platform.LocalView.current
                var ultimoNoLeidosNotif by remember { mutableIntStateOf(-1) }
                LaunchedEffect(soporteUiState.totalNoLeidos) {
                    val actual = soporteUiState.totalNoLeidos
                    if (ultimoNoLeidosNotif >= 0 && actual > ultimoNoLeidosNotif && !enSoporte) {
                        val ticketConNuevo = soporteUiState.tickets
                            .filter { it.mensajesSinLeerFarmacia > 0 }
                            .maxByOrNull { maxOf(it.actualizadoMs, it.fechaMs) }
                            ?: soporteUiState.casoActivoParaBurbuja
                        if (ticketConNuevo != null) {
                            com.app.administradorfarmadon.soporte.logica.SonidosSoporte.emitirRecibido(rootViewNotif)
                            com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
                                .limpiarBurbujaSoporteOculta()
                        }
                    }
                    ultimoNoLeidosNotif = actual
                }
            }

            if (!enConfiguracionPantallaCompleta) {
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
                    },
                    soporteNoLeidos = soporteUiState.totalNoLeidos,
                    collapseProgressState = progresoColapsoState,
                    modifier = Modifier.align(Alignment.CenterStart)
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

        // Transición a pantalla completa al cambiar de sede (R31 · R32).
        // Va al final del Box raíz para quedar por encima del menú, las listas
        // y los avisos: la persona ve una sola experiencia, no un salto.
        cambioSedeEnCurso?.let { cambio ->
            CambioSedeOverlay(
                sedeNombre = cambio.sedeNombre,
                esperandoDatos = isSesionLoading || isSidebarLoading,
                onTerminado = { sesionViewModel.finalizarCambioSede(cambio.sedeId) }
            )
        }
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
    // Ya estás en ese módulo: el toque no hace NADA (sin pop, sin recrear,
    // sin parpadeo). Los alias del POS (pos/ventas/caja/…) son el mismo
    // mostrador, así que tocar su ítem estando dentro tampoco recarga; los
    // datos siguen frescos por sus escuchas vivas, no por recargar.
    val rutaActual = navController.currentBackStackEntry?.destination?.route
    val nombreActual = rutaActual?.substringBefore('?')?.substringBefore('/')?.trim().orEmpty()
    val nombreDestino = route.substringBefore('?').substringBefore('/').trim()
    val aliasPos = com.app.administradorfarmadon.navegacion.sidebar.modelo.RUTAS_PUNTO_VENTA_POS +
        setOf("ventas_caja", "caja", "cierre_caja", "ventas_dia", "ventas_devoluciones")
    if (nombreActual == nombreDestino ||
        (nombreActual in aliasPos && nombreDestino in aliasPos)
    ) {
        return
    }
    try {
        val vieneDeConfig = com.app.administradorfarmadon.navegacion.sidebar.modelo
            .esRutaConfiguracionPantallaCompleta(rutaActual)
        val destinoEsConfig = com.app.administradorfarmadon.navegacion.sidebar.modelo
            .esRutaConfiguracionPantallaCompleta(route)

        // Si el módulo destino ya estaba debajo de una subruta (ej. ventas -> config_metodos_pago),
        // volver directo a su raíz evita que saveState/restoreState deje al usuario atrapado.
        if (!destinoEsConfig && navController.popBackStack(route, inclusive = false)) {
            return
        }

        val preservarEstado = !vieneDeConfig && !destinoEsConfig
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                inclusive = true
                saveState = preservarEstado
            }
            launchSingleTop = true
            restoreState = preservarEstado
        }
    } catch (e: Exception) {
        android.util.Log.w("FARMADON_NAV", "Navegación a módulo sin ruta: ${e.message}", e)
        android.widget.Toast.makeText(contexto, "No se pudo abrir el módulo.", android.widget.Toast.LENGTH_SHORT).show()
    }
}
