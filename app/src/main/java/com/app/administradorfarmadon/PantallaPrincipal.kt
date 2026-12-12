package com.app.administradorfarmadon
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.app.administradorfarmadon.autenticacion.compartido.ui.SplashVioraCinematico
import com.app.administradorfarmadon.autenticacion.navegacion.AuthNavGraph
import com.app.administradorfarmadon.autenticacion.login.logica.LoginViewModel
import com.app.administradorfarmadon.autenticacion.login.logica.LoginScreenState
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.EstadoVigilanciaAcceso
import com.app.administradorfarmadon.autenticacion.login.modelo.VerificacionInicial
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.navegacion.ui.ContenedorAplicacion
import com.app.administradorfarmadon.navegacion.sidebar.ui.SidebarTheme
import com.app.administradorfarmadon.disenotemaapp.ui.ThemeViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FarmadonAppTheme
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseNetworkException
import androidx.camera.core.ExperimentalGetImage
import com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoManager
import com.app.administradorfarmadon.suscripcion.reportepago.ui.ReportarPagoDialog
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.WifiOff
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Estados de Navegación de la Aplicación (Single-Activity Architecture).
 */
sealed class EstadoApp {
    data object Autenticado : EstadoApp()
    data object NoAutenticado : EstadoApp()
    data object Verificando : EstadoApp()
    /** La verificación de sesión no pudo ejecutarse porque el dispositivo no tiene salida real a internet. */
    data object SinConexion : EstadoApp()
    /** La cuenta fue aprobada pero sus datos aún no terminan de sincronizar en Firestore. */
    data object Sincronizando : EstadoApp()
    /** No se pudo completar la verificación: se muestra la causa real y se reintenta. */
    data class VerificacionCaida(val causa: CausaVerificacion) : EstadoApp()

    companion object {
        /**
         * Traduce el estado REAL de red medido por NetworkHealthMonitor a una verdad
         * para el usuario. Devuelve null si la situación NO es "sin conexión"
         * (conexión lenta o central degradada pero con salida → se espera a Firebase,
         * R11: Firebase decide la conectividad, la app no se rinde antes de tiempo).
         */
        fun desdeEstadoRed(status: NetworkStatus): EstadoApp? =
            if (status.sinConexionReal) SinConexion else null
    }
}

/**
 * PANTALLA PRINCIPAL — Única Activity de Farmadon (Arquitectura 1+1=2).
 *
 * Flujo Maestro:
 * 1. Muestra el Splash de bienvenida durante el tiempo de aprecio (2 segundos).
 * 2. En paralelo, verifica si hay sesión activa en Firebase Auth y valida el acceso en Firestore.
 * 3. Si la sesión es válida → Muestra el Sidebar + Inventario (ContenedorAplicacion).
 * 4. Si no hay sesión o fue revocada → Muestra la pantalla de Login (AuthNavGraph).
 * 5. Al iniciar sesión o cerrar sesión → Alterna el estado en la misma ventana sin saltos de Activity.
 */
class PantallaPrincipal : AppCompatActivity() {

    companion object {
        private const val TAG = "PantallaPrincipal"
        private const val MAX_INTENTOS_SINCRONIZACION = 5
        private const val ESPERA_SINCRONIZACION_MS = 1500L
        /** Marca el reinicio tras cerrar sesión: directo al login, sin splash de bienvenida. */
        private const val EXTRA_TRAS_CIERRE_SESION = "extra_tras_cierre_sesion"
    }

    private val themeViewModel: ThemeViewModel by viewModels()
    private val loginViewModel: LoginViewModel by viewModels()

    /** True solo en el arranque que sigue a un cierre total de sesión. */
    private var inicioTrasCierreSesion = false

    override fun dispatchTouchEvent(ev: android.view.MotionEvent): Boolean {
        val esRatonSecundario = ev.isFromSource(android.view.InputDevice.SOURCE_MOUSE) &&
            ((ev.buttonState and android.view.MotionEvent.BUTTON_SECONDARY) != 0 ||
                ev.actionButton == android.view.MotionEvent.BUTTON_SECONDARY)
        if (esRatonSecundario && (
                ev.actionMasked == android.view.MotionEvent.ACTION_DOWN ||
                    ev.actionMasked == android.view.MotionEvent.ACTION_UP ||
                    ev.actionMasked == android.view.MotionEvent.ACTION_POINTER_DOWN ||
                    ev.actionMasked == android.view.MotionEvent.ACTION_POINTER_UP
                )
        ) {
            return true
        }
        return super.dispatchTouchEvent(ev)
    }

    @androidx.camera.core.ExperimentalGetImage
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ReportarPagoManager.capturarIntent(intent)
        com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.capturarIntent(intent)
        inicioTrasCierreSesion = intent?.getBooleanExtra(EXTRA_TRAS_CIERRE_SESION, false) == true

        setContent {
            @androidx.camera.core.ExperimentalGetImage
            @Composable
            fun RootContent() {
                val esTemaOscuro by themeViewModel.esTemaOscuro.collectAsState()
                // Tras cerrar sesión el proceso renace directo en el login:
                // sin cuenta no hay bienvenida que apreciar (el splash queda
                // solo para el arranque normal con sesión por verificar).
                val inicioDirectoLogin = inicioTrasCierreSesion &&
                    FirebaseAuth.getInstance().currentUser == null
                var estadoApp by remember {
                    mutableStateOf<EstadoApp>(if (inicioDirectoLogin) EstadoApp.NoAutenticado else EstadoApp.Verificando)
                }
                var splashMinimoCumplido by remember { mutableStateOf(inicioDirectoLogin) }
                var estadoPendienteSplash by remember { mutableStateOf<EstadoApp?>(null) }
                val uiLoginState by loginViewModel.uiState.collectAsState()

                var reintentoTrigger by remember { mutableIntStateOf(0) }
                var intentosSincronizacion by remember { mutableIntStateOf(0) }
                var mostrarSalidaSincronizacion by remember { mutableStateOf(false) }

                fun reiniciarSincronizacion() {
                    intentosSincronizacion = 0
                    mostrarSalidaSincronizacion = false
                }

                /**
                 * Cierre TOTAL de sesión (única puerta): primero la presencia
                 * (aún autenticado), luego se desmonta TODO lo vivo —escuchas,
                 * trabajos, worker de facturación, notificaciones y memoria
                 * de cuenta—, recién entonces sale de Firebase y limpia la
                 * sesión; al final borra la caché local de Firestore y
                 * reinicia el proceso. Nada de la cuenta que se fue puede
                 * sobrevivir ni mezclarse con la siguiente en la misma
                 * tablet compartida.
                 */
                fun cerrarSesionTotal() {
                    val provider = androidx.lifecycle.ViewModelProvider(this@PantallaPrincipal)
                    val sesionVm = provider[com.app.administradorfarmadon.sesion.logica.SesionViewModel::class.java]
                    sesionVm.registrarCierreSesionUsuario()
                    provider[com.app.administradorfarmadon.soporte.logica.SoporteViewModel::class.java].alCerrarSesion()
                    sesionVm.alCerrarSesion()
                    provider[com.app.administradorfarmadon.suscripcion.vigencia.logica.SuscripcionViewModel::class.java].alCerrarSesion()
                    provider[com.app.administradorfarmadon.navegacion.sidebar.logica.SidebarViewModel::class.java].alCerrarSesion()
                    provider[com.app.administradorfarmadon.suscripcion.alertas.logica.AlertaSuscripcionViewModel::class.java].alCerrarSesion()
                    provider[com.app.administradorfarmadon.suscripcion.reportepago.logica.ReportarPagoViewModel::class.java].alCerrarSesion()
                    provider[com.app.administradorfarmadon.configuracion.plan.logica.PlanFacturacionViewModel::class.java].alCerrarSesion()
                    provider[com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel::class.java].alCerrarSesion()
                    com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.limpiarAlCerrarSesion()
                    val farmaciaQueCierra = SessionManager.clienteIdGarantizado
                    if (farmaciaQueCierra.isNotBlank()) {
                        com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
                            .cancelarReintentos(this@PantallaPrincipal, farmaciaQueCierra)
                    }
                    com.app.administradorfarmadon.inventario.detallesdelproductoinventario.trabajos.ConfiguracionAutomaticaWorker
                        .cancelarTodo(this@PantallaPrincipal)
                    com.app.administradorfarmadon.notificaciones.AlertasInventarioWorker
                        .cancelarTodo(this@PantallaPrincipal)
                    FirebaseAuth.getInstance().signOut()
                    SessionManager.limpiarSesion(this@PantallaPrincipal)
                    loginViewModel.detenerVigilanciaAcceso()
                    loginViewModel.volverALogin()
                    reiniciarSincronizacion()
                    estadoApp = EstadoApp.NoAutenticado
                    lifecycleScope.launch {
                        try {
                            withTimeoutOrNull(10_000L) {
                                val firestore = FirebaseFirestore.getInstance()
                                withContext(Dispatchers.IO) {
                                    firestore.terminate().await()
                                    firestore.clearPersistence().await()
                                }
                            }
                        } catch (e: Exception) {
                            android.util.Log.w(
                                "PantallaPrincipal",
                                "No se pudo purgar la caché local al cerrar sesión: ${e.message}"
                            )
                        }
                        val intentReinicio = packageManager.getLaunchIntentForPackage(packageName)?.apply {
                            putExtra(EXTRA_TRAS_CIERRE_SESION, true)
                            addFlags(
                                android.content.Intent.FLAG_ACTIVITY_NEW_TASK or
                                    android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                            )
                        }
                        if (intentReinicio != null) {
                            startActivity(intentReinicio)
                            Runtime.getRuntime().exit(0)
                        }
                    }
                }

                fun publicarEstadoConRespetoSplash(destino: EstadoApp) {
                    if (splashMinimoCumplido || estadoApp != EstadoApp.Verificando) {
                        estadoPendienteSplash = null
                        estadoApp = destino
                    } else {
                        estadoPendienteSplash = destino
                    }
                }

                // Tiempo de aprecio garantizado (1.4s) para que la animación cinematográfica
                // de VIORA se aprecie completa mientras la sesión se verifica en paralelo.
                LaunchedEffect(Unit) {
                    delay(1400L)
                    splashMinimoCumplido = true
                }

                LaunchedEffect(splashMinimoCumplido, estadoPendienteSplash) {
                    val pendiente = estadoPendienteSplash
                    if (splashMinimoCumplido && pendiente != null && estadoApp == EstadoApp.Verificando) {
                        estadoPendienteSplash = null
                        estadoApp = pendiente
                    }
                }

                // Sincronizar tema con la barra del sistema y el SidebarTheme
                SidebarTheme.isDark = esTemaOscuro

                // Bloqueo GLOBAL de teclado (regla "Bloquear Teclado" / Modo Escáner Externo):
                // se aplica a la ventana principal y a cada diálogo con campos, sin excepciones.
                AplicarBloqueoTecladoVentana()

                LaunchedEffect(esTemaOscuro) {
                    val color = if (esTemaOscuro) Color.BLACK else Color.rgb(242, 242, 247)
                    window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(color))
                    // Las barras del sistema ya son transparentes por enableEdgeToEdge().
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !esTemaOscuro
                        isAppearanceLightNavigationBars = !esTemaOscuro
                    }
                }

                // Sincronización al completar login desde el formulario
                LaunchedEffect(uiLoginState.loginExitoso) {
                    if (uiLoginState.loginExitoso) {
                        estadoApp = EstadoApp.Autenticado
                        loginViewModel.clearLoginSuccess()
                    }
                }

                // Verificación al abrir la app: UNA sola puerta (LoginViewModel).
                // Esta pantalla ya no decide nada: pide verificar y dibuja el
                // resultado. Ninguna sesión se destruye por una duda.
                LaunchedEffect(reintentoTrigger) {
                    if (FirebaseAuth.getInstance().currentUser != null) {
                        loginViewModel.verificarSesionInicial()
                    } else {
                        reiniciarSincronizacion()
                        publicarEstadoConRespetoSplash(EstadoApp.NoAutenticado)
                    }
                }

                // El resultado se dibuja tal cual llegó de la puerta canónica.
                LaunchedEffect(uiLoginState.verificacionInicial) {
                    when (val verificacion = uiLoginState.verificacionInicial) {
                        is VerificacionInicial.Ok -> {
                            reiniciarSincronizacion()
                            if (FirebaseAuth.getInstance().currentUser != null) {
                                // Precarga silenciosa durante la ventana del splash para que
                                // Inventario y los módulos clave ya estén poblados al entrar.
                                val provider = androidx.lifecycle.ViewModelProvider(this@PantallaPrincipal)
                                provider[com.app.administradorfarmadon.sesion.logica.SesionViewModel::class.java]
                                provider[com.app.administradorfarmadon.navegacion.sidebar.logica.SidebarViewModel::class.java]
                                provider[com.app.administradorfarmadon.suscripcion.alertas.logica.AlertaSuscripcionViewModel::class.java]
                                provider[com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioViewModel::class.java]
                                provider[com.app.administradorfarmadon.soporte.logica.SoporteViewModel::class.java]
                                publicarEstadoConRespetoSplash(EstadoApp.Autenticado)
                            } else {
                                publicarEstadoConRespetoSplash(EstadoApp.NoAutenticado)
                            }
                        }
                        is VerificacionInicial.Denegada -> {
                            // Denegación definitiva: la sesión ya se cerró con su motivo.
                            reiniciarSincronizacion()
                            publicarEstadoConRespetoSplash(EstadoApp.NoAutenticado)
                        }
                        is VerificacionInicial.NoVerificable -> {
                            // No se pudo verificar: la sesión SIGUE EN PIE.
                            reiniciarSincronizacion()
                            if (EstadoApp.desdeEstadoRed(NetworkHealthMonitor.status.value) != null) {
                                publicarEstadoConRespetoSplash(EstadoApp.SinConexion)
                            } else {
                                publicarEstadoConRespetoSplash(EstadoApp.VerificacionCaida(verificacion.causa))
                            }
                        }
                        is VerificacionInicial.PerfilEnProceso -> {
                            publicarEstadoConRespetoSplash(EstadoApp.Sincronizando)
                            if (intentosSincronizacion < MAX_INTENTOS_SINCRONIZACION) {
                                intentosSincronizacion++
                                delay(ESPERA_SINCRONIZACION_MS)
                                reintentoTrigger++
                            } else {
                                mostrarSalidaSincronizacion = true
                            }
                        }
                        is VerificacionInicial.SolicitudEnProceso -> {
                            // Todavía no hay ficha utilizable, pero sí una
                            // solicitud Brixo: la sesión se conserva y la
                            // pantalla de acceso muestra su estado real.
                            reiniciarSincronizacion()
                            publicarEstadoConRespetoSplash(EstadoApp.NoAutenticado)
                        }
                        else -> Unit
                    }
                }

                // Vigía de reconexión: si la verificación quedó pendiente por red o no se
                // pudo completar, y el monitor reporta salida real a internet, se relanza
                // sola. El usuario no toca nada — la app misma completa lo que quedó a medias.
                LaunchedEffect(Unit) {
                    NetworkHealthMonitor.status.collect { status ->
                        if (EstadoApp.desdeEstadoRed(status) == null &&
                            (estadoApp == EstadoApp.SinConexion ||
                                estadoApp is EstadoApp.VerificacionCaida)
                        ) {
                            reintentoTrigger++
                        }
                    }
                }

                // Reintento periódico mientras se está en pantalla de espera:
                // si el internet vuelve sin que el monitor cambie de estado
                // (fallo transitorio justo al despertar la tablet), la
                // verificación se relanza sola cada 4 s en vez de quedar
                // pegada en «sin conexión» hasta tocar Reintentar.
                LaunchedEffect(estadoApp) {
                    if (estadoApp == EstadoApp.SinConexion || estadoApp is EstadoApp.VerificacionCaida) {
                        while (true) {
                            delay(4_000L)
                            NetworkHealthMonitor.reevaluarInmediato()
                            reintentoTrigger++
                        }
                    }
                }

                // Al volver a primer plano se re-verifica de inmediato: la
                // tablet pudo quedarse sin red en segundo plano y el estado
                // viejo no debe retener la pantalla de espera.
                androidx.lifecycle.compose.LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                    if (estadoApp == EstadoApp.SinConexion || estadoApp is EstadoApp.VerificacionCaida) {
                        NetworkHealthMonitor.reevaluarInmediato()
                        reintentoTrigger++
                    }
                }

                // Vigilancia en vivo del acceso: una sola puerta (LoginViewModel).
                // La pantalla pide iniciar/detener y dibuja el resultado; ninguna
                // lectura de Firebase vive aquí.
                LaunchedEffect(estadoApp == EstadoApp.Autenticado) {
                    if (estadoApp == EstadoApp.Autenticado) {
                        val uid = FirebaseAuth.getInstance().currentUser?.uid
                        if (uid.isNullOrBlank()) {
                            loginViewModel.detenerVigilanciaAcceso()
                        } else {
                            loginViewModel.iniciarVigilanciaAcceso(uid)
                        }
                    } else {
                        loginViewModel.detenerVigilanciaAcceso()
                    }
                }

                // Si la verificación en vivo revoca el acceso o no puede hacerlo,
                // la app vuelve al inicio: el login muestra la causa real.
                LaunchedEffect(uiLoginState.estadoPantalla) {
                    if (uiLoginState.estadoPantalla == LoginScreenState.ACCESO_RESTRINGIDO &&
                        estadoApp != EstadoApp.NoAutenticado
                    ) {
                        estadoApp = EstadoApp.NoAutenticado
                    }
                }

                FarmadonAppTheme(darkTheme = esTemaOscuro) {
                    Crossfade(
                        targetState = estadoApp,
                        animationSpec = tween(durationMillis = 360),
                        label = "estadoAppCrossfade"
                    ) { estadoActual ->
                        when (estadoActual) {
                            EstadoApp.Verificando -> {
                                SplashVioraCinematico()
                            }
                        EstadoApp.Sincronizando -> {
                            Box(modifier = Modifier.fillMaxSize()) {
                                SplashVioraCinematico(iniciarCompletado = true)
                                if (mostrarSalidaSincronizacion) {
                                    Column(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 48.dp, vertical = 48.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "No pudimos terminar de cargar los datos de tu cuenta. " +
                                                "Vuelve al inicio e ingresa de nuevo.",
                                            style = TokensFarmadon.tipografia.cuerpo,
                                            color = ComposeColor(0xFFD6E2F5),
                                            textAlign = TextAlign.Center
                                        )
                                        Button(
                                            onClick = { cerrarSesionTotal() },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = FDColors.Primary,
                                                contentColor = FDColors.PrimaryText
                                            )
                                        ) {
                                            Text("VOLVER AL INICIO")
                                        }
                                    }
                                }
                            }
                        }
                        EstadoApp.SinConexion -> {
                            PantallaSinConexionVerdad(
                                themeViewModel = themeViewModel,
                                onReintentar = {
                                    NetworkHealthMonitor.reevaluarInmediato()
                                    reintentoTrigger++
                                }
                            )
                        }
                        is EstadoApp.VerificacionCaida -> {
                            // No se pudo verificar: la sesión sigue viva. Se muestra la
                            // causa real y la persona decide reintentar o cerrar sesión.
                            val caida = estadoApp as EstadoApp.VerificacionCaida
                            PanelVerificacionCaida(
                                causa = caida.causa,
                                onReintentar = { reintentoTrigger++ },
                                onCerrarSesion = { cerrarSesionTotal() }
                            )
                        }
                        EstadoApp.NoAutenticado -> {
                            AuthNavGraph(
                                loginViewModel = loginViewModel,
                                onRegistroExitoso = {
                                    loginViewModel.volverALogin()
                                }
                            )
                        }
                        EstadoApp.Autenticado -> {
                            VistaAutenticada(
                                themeViewModel = themeViewModel,
                                onLogout = { cerrarSesionTotal() }
                            )
                        }
                        }
                    }

                    // Verificación en vivo caída: se ve la CAUSA REAL que entregó
                    // Firebase y se actúa según ella. Nunca se sigue como si nada.
                    val vigilancia = uiLoginState.vigilanciaAcceso
                    if (vigilancia is EstadoVigilanciaAcceso.FallaVerificacion &&
                        estadoApp == EstadoApp.Autenticado
                    ) {
                        PanelVerificacionCaida(
                            causa = vigilancia.causa,
                            onReintentar = { loginViewModel.reintentarVigilanciaAcceso() },
                            onCerrarSesion = { cerrarSesionTotal() }
                        )
                    }

                    // Diálogo de Reportar Pago (Nativo o Compartido desde Yape/Banca Móvil)
                    val comprobanteCompartido by ReportarPagoManager.comprobanteCompartido.collectAsState()
                    val mostrarDialogoManual by ReportarPagoManager.mostrarDialogoManual.collectAsState()

                    if (estadoApp == EstadoApp.Autenticado && (comprobanteCompartido != null || mostrarDialogoManual)) {
                        ReportarPagoDialog(
                            dataCompartida = comprobanteCompartido,
                            onDismiss = {
                                ReportarPagoManager.cerrarDialogo()
                            }
                        )
                    }
                }
            }
            com.app.administradorfarmadon.compartido.ui.teclado.viora.VioraKeyboardHost {
                RootContent()
            }
        }
    }

    override fun onStart() {
        super.onStart()
        NetworkHealthMonitor.notificarPrimerPlano(true)
        ImpresionPrefs.notificarAppEnPrimerPlano(true)
        com.app.administradorfarmadon.soporte.logica.SoporteNotificadorSistema.cancelar(this)
    }

    override fun onStop() {
        super.onStop()
        NetworkHealthMonitor.notificarPrimerPlano(false)
        ImpresionPrefs.notificarAppEnPrimerPlano(false)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        ReportarPagoManager.capturarIntent(intent)
        com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.capturarIntent(intent)
    }
}

/**
 * PANTALLA SIN CONEXIÓN (verdad completa, no un cartel).
 *
 * Aparece SOLO cuando el monitor de red confirma que el dispositivo no tiene
 * salida real a internet (DESCONECTADO = sin wifi/datos, SIN_SALIDA = hay señal
 * pero sin datos del operador). Dice la causa verdadera y ofrece un reintento
 * manual real además de la reconexión automática: cuando la conexión vuelve,
 * la app sola relanza la verificación de sesión. No es una pantalla de login
 * disfrazada: aquí nadie "no es bienvenido", simplemente todavía no se pudo
 * preguntar (R9 — la verdad real, siempre).
 */
@Composable
private fun PantallaSinConexionVerdad(
    themeViewModel: ThemeViewModel,
    onReintentar: () -> Unit
) {
    val estadoRed by NetworkHealthMonitor.estadoFlow.collectAsState()

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = TokensFarmadon.colores.fondoBase
    ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(WindowInsets.systemBars.asPaddingValues()),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .widthIn(max = 420.dp)
                        .padding(horizontal = 24.dp)
                ) {
                    // Insignia neutra: esperar conexión es calma, no alarma.
                    // Cero colores de alerta compitiendo (sin ámbar/rojo/azul).
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(22.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.WifiOff,
                            contentDescription = null,
                            tint = TokensFarmadon.colores.textoSecundario,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                    Text(
                        text = estadoRed.tituloPantallaSinConexion,
                        style = TokensFarmadon.tipografia.titulo1,
                        color = TokensFarmadon.colores.textoPrincipal,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = estadoRed.mensajePantallaSinConexion,
                        style = TokensFarmadon.tipografia.cuerpo,
                        color = TokensFarmadon.colores.textoSecundario,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Última conexión ${estadoRed.horaUltimaConexion}",
                        style = TokensFarmadon.tipografia.etiqueta,
                        color = TokensFarmadon.colores.textoTerciario
                    )
                    Spacer(Modifier.height(4.dp))
                    // Reintento manual REAL: fuerza medición y verificación ya,
                    // sin esperar el ciclo automático. Píldora oscura neutra.
                    Button(
                        onClick = onReintentar,
                        modifier = Modifier
                            .width(240.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TokensFarmadon.colores.textoPrincipal,
                            contentColor = TokensFarmadon.colores.fondoBase
                        )
                    ) {
                        Icon(
                            imageVector = FeatherIcons.RefreshCw,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Reintentar",
                            style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
}

/**
 * VERIFICACIÓN EN VIVO CAÍDA (causa real, manejo según la causa).
 *
 * Aparece cuando el vigía del acceso no pudo completar la verificación. Muestra
 * la causa exacta que entregó Firebase (con su código) y actúa en consecuencia:
 * - causa temporal (servicio/red): se reintenta la verificación;
 * - causa que impide verificar (permiso rechazado): se invita a cerrar sesión.
 * No se finge que todo sigue bien y ningún error se traga en silencio.
 */
@Composable
private fun PanelVerificacionCaida(
    causa: CausaVerificacion,
    onReintentar: () -> Unit,
    onCerrarSesion: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(FDColors.Overlay),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = EstiloApple.fondoTarjeta,
            shadowElevation = 12.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Insignia neutra: es una atención temporal, no un peligro.
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(22.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = FeatherIcons.AlertCircle,
                        contentDescription = null,
                        tint = TokensFarmadon.colores.textoSecundario,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Text(
                    text = "No pudimos verificar tu sesión",
                    style = TokensFarmadon.tipografia.titulo1,
                    color = TokensFarmadon.colores.textoPrincipal,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = causa.detalle,
                    style = TokensFarmadon.tipografia.cuerpo,
                    color = TokensFarmadon.colores.textoSecundario,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Tu sesión sigue abierta.",
                    style = TokensFarmadon.tipografia.etiqueta,
                    color = TokensFarmadon.colores.textoTerciario,
                    textAlign = TextAlign.Center
                )

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = EstiloApple.fondoPista
                ) {
                    Text(
                        text = "Firebase informó: ${causa.codigo}",
                        style = TokensFarmadon.tipografia.etiqueta,
                        color = TokensFarmadon.colores.textoTerciario,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                if (causa.reintentable) {
                    Button(
                        onClick = onReintentar,
                        modifier = Modifier
                            .width(240.dp)
                            .height(50.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TokensFarmadon.colores.textoPrincipal,
                            contentColor = TokensFarmadon.colores.fondoBase
                        )
                    ) {
                        Icon(
                            imageVector = FeatherIcons.RefreshCw,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Reintentar",
                            style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                TextButton(onClick = onCerrarSesion) {
                    Text(
                        text = "Cerrar sesión",
                        style = TokensFarmadon.tipografia.etiqueta,
                        color = TokensFarmadon.colores.textoTerciario
                    )
                }
            }
        }
    }
}

@androidx.camera.core.ExperimentalGetImage
@Composable
private fun VistaAutenticada(
    themeViewModel: ThemeViewModel,
    onLogout: () -> Unit
) {
    ContenedorAplicacion(
        themeViewModel = themeViewModel,
        onLogout = onLogout
    )
}


