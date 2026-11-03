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
import kotlinx.coroutines.delay
import kotlinx.coroutines.tasks.await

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
    }

    private val themeViewModel: ThemeViewModel by viewModels()
    private val loginViewModel: LoginViewModel by viewModels()

    @androidx.camera.core.ExperimentalGetImage
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        ReportarPagoManager.capturarIntent(intent)

        setContent {
            @androidx.camera.core.ExperimentalGetImage
            @Composable
            fun RootContent() {
                val esTemaOscuro by themeViewModel.esTemaOscuro.collectAsState()
                var estadoApp by remember { mutableStateOf<EstadoApp>(EstadoApp.Verificando) }
                val uiLoginState by loginViewModel.uiState.collectAsState()

                var reintentoTrigger by remember { mutableIntStateOf(0) }
                var intentosSincronizacion by remember { mutableIntStateOf(0) }
                var mostrarSalidaSincronizacion by remember { mutableStateOf(false) }

                fun reiniciarSincronizacion() {
                    intentosSincronizacion = 0
                    mostrarSalidaSincronizacion = false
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
                        estadoApp = EstadoApp.NoAutenticado
                    }
                }

                // El resultado se dibuja tal cual llegó de la puerta canónica.
                LaunchedEffect(uiLoginState.verificacionInicial) {
                    when (val verificacion = uiLoginState.verificacionInicial) {
                        is VerificacionInicial.Ok -> {
                            reiniciarSincronizacion()
                            if (FirebaseAuth.getInstance().currentUser != null) {
                                estadoApp = EstadoApp.Autenticado
                            } else {
                                estadoApp = EstadoApp.NoAutenticado
                            }
                        }
                        is VerificacionInicial.Denegada -> {
                            // Denegación definitiva: la sesión ya se cerró con su motivo.
                            reiniciarSincronizacion()
                            estadoApp = EstadoApp.NoAutenticado
                        }
                        is VerificacionInicial.NoVerificable -> {
                            // No se pudo verificar: la sesión SIGUE EN PIE.
                            reiniciarSincronizacion()
                            if (EstadoApp.desdeEstadoRed(NetworkHealthMonitor.status.value) != null) {
                                estadoApp = EstadoApp.SinConexion
                            } else {
                                estadoApp = EstadoApp.VerificacionCaida(verificacion.causa)
                            }
                        }
                        is VerificacionInicial.PerfilEnProceso -> {
                            estadoApp = EstadoApp.Sincronizando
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
                            estadoApp = EstadoApp.NoAutenticado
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
                    when (estadoApp) {
                        EstadoApp.Verificando -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(TokensFarmadon.colores.fondoBase),
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.splash_background),
                                    contentDescription = "Farmadon Splash",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                        EstadoApp.Sincronizando -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(TokensFarmadon.colores.fondoBase),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    CircularProgressIndicator(color = FDColors.Primary)
                                    Text(
                                        text = "Sincronizando datos...",
                                        style = TokensFarmadon.tipografia.cuerpo,
                                        color = TokensFarmadon.colores.textoPrincipal
                                    )
                                    if (mostrarSalidaSincronizacion) {
                                        Text(
                                            text = "No pudimos terminar de cargar los datos de tu cuenta. " +
                                                "Vuelve al inicio e ingresa de nuevo.",
                                            style = TokensFarmadon.tipografia.cuerpo,
                                            color = TokensFarmadon.colores.textoSecundario,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 48.dp)
                                        )
                                        Button(
                                            onClick = {
                                                FirebaseAuth.getInstance().signOut()
                                                SessionManager.limpiarSesion(this@PantallaPrincipal)
                                                loginViewModel.volverALogin()
                                                reiniciarSincronizacion()
                                                estadoApp = EstadoApp.NoAutenticado
                                            },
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
                                themeViewModel = themeViewModel
                            )
                        }
                        is EstadoApp.VerificacionCaida -> {
                            // No se pudo verificar: la sesión sigue viva. Se muestra la
                            // causa real y la persona decide reintentar o cerrar sesión.
                            val caida = estadoApp as EstadoApp.VerificacionCaida
                            PanelVerificacionCaida(
                                causa = caida.causa,
                                onReintentar = { reintentoTrigger++ },
                                onCerrarSesion = {
                                    FirebaseAuth.getInstance().signOut()
                                    SessionManager.limpiarSesion(this@PantallaPrincipal)
                                    loginViewModel.detenerVigilanciaAcceso()
                                    loginViewModel.volverALogin()
                                    estadoApp = EstadoApp.NoAutenticado
                                }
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
                                onLogout = {
                                    FirebaseAuth.getInstance().signOut()
                                    SessionManager.limpiarSesion(this@PantallaPrincipal)
                                    loginViewModel.detenerVigilanciaAcceso()
                                    loginViewModel.volverALogin()
                                    reiniciarSincronizacion()
                                    estadoApp = EstadoApp.NoAutenticado
                                }
                            )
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
                            onCerrarSesion = {
                                FirebaseAuth.getInstance().signOut()
                                SessionManager.limpiarSesion(this@PantallaPrincipal)
                                loginViewModel.detenerVigilanciaAcceso()
                                loginViewModel.volverALogin()
                                estadoApp = EstadoApp.NoAutenticado
                            }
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
            RootContent()
        }
    }

    override fun onStart() {
        super.onStart()
        NetworkHealthMonitor.notificarPrimerPlano(true)
        ImpresionPrefs.notificarAppEnPrimerPlano(true)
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
    themeViewModel: ThemeViewModel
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
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(horizontal = 48.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(88.dp)
                            .background(
                                color = FDColors.Error.copy(alpha = 0.12f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (estadoRed.status == NetworkStatus.SIN_SALIDA)
                                Icons.Default.CloudOff else Icons.Default.WifiOff,
                            contentDescription = null,
                            tint = FDColors.Error,
                            modifier = Modifier.size(40.dp)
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = FDColors.Primary
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Esperando la conexión…",
                            style = TokensFarmadon.tipografia.etiqueta,
                            color = TokensFarmadon.colores.textoTerciario
                        )
                    }
                    // Reintento manual REAL (salida válida): fuerza una medición
                    // ahora mismo en vez de esperar el sondeo. El resultado lo
                    // muestra el texto vivo de arriba; nada se declara a ciegas.
                    OutlinedButton(
                        onClick = { NetworkHealthMonitor.reevaluarInmediato() }
                    ) {
                        Text("REINTENTAR CONEXIÓN")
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
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            tonalElevation = 12.dp,
            shadowElevation = 20.dp,
            modifier = Modifier
                .padding(24.dp)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .background(
                            color = FDColors.Error.copy(alpha = 0.12f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.GppMaybe,
                        contentDescription = null,
                        tint = FDColors.Error,
                        modifier = Modifier.size(36.dp)
                    )
                }

                Text(
                    text = "No pudimos verificar tu acceso",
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

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = TokensFarmadon.colores.fondoBase
                ) {
                    Text(
                        text = "Causa informada por Firebase: ${causa.codigo}",
                        style = TokensFarmadon.tipografia.etiqueta,
                        color = TokensFarmadon.colores.textoTerciario,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }

                if (causa.reintentable) {
                    Button(
                        onClick = onReintentar,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FDColors.Primary,
                            contentColor = FDColors.PrimaryText
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "REINTENTAR VERIFICACIÓN",
                            style = TokensFarmadon.tipografia.etiqueta.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }

                TextButton(onClick = onCerrarSesion) {
                    Text(
                        text = "CERRAR SESIÓN",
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


