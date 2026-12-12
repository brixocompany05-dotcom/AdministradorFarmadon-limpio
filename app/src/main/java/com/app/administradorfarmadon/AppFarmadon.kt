package com.app.administradorfarmadon

import android.app.Application
import android.util.Log
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.RelojServidorSincronizador
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.usuarios.datos.AuthSecundariaRegistro
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePendienteStore
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarPrefs
import com.app.administradorfarmadon.facturacion.envio.worker.FacturacionEnvioWorker
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.trabajos.ConfiguracionAutomaticaWorker
import com.app.administradorfarmadon.notificaciones.AlertasInventarioWorker
import com.app.administradorfarmadon.notificaciones.NotificationChannels
import com.app.administradorfarmadon.suscripcion.alertas.datos.AcusesLeidasPrefs
import com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

/**
 * Clase Application principal de Farmadon.
 * Responsabilidad exclusiva: Inicialización de nivel proceso/sistema operativo
 * (SDKs, persistencia offline, canales de notificación, gestores de preferencias y monitores globales).
 */
class AppFarmadon : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Arranque del proceso: deja listos SDKs, persistencia, preferencias,
     * monitores globales y la conexión secundaria de registro de personal.
     */
    override fun onCreate() {
        super.onCreate()

        // 1. Configuración diferida de mapas en segundo plano (no frena el primer frame)
        appScope.launch {
            Configuration.getInstance().userAgentValue = packageName
        }

        // 2. Configuración de persistencia offline de base de datos a nivel de proceso
        FarmadonFirestore.db
        try {
            val appCheck = com.google.firebase.appcheck.FirebaseAppCheck.getInstance()
            val factory = if (BuildConfig.DEBUG) {
                com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory.getInstance()
            } else {
                com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory.getInstance()
            }
            appCheck.installAppCheckProviderFactory(factory)
        } catch (e: Exception) {
            Log.w("AppFarmadon", "No se pudo inicializar AppCheck: ${e.message}")
        }
        try {
            FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        } catch (e: Exception) {
            Log.e("AppFarmadon", "Persistencia offline de RealtimeDB falló", e)
        }

        // 3. Inicialización de Canales de Notificación del Sistema
        NotificationChannels.createNotificationChannels(this)
        com.app.administradorfarmadon.notificaciones.StockNotificationDispatcher.init(this)

        // 4. Inicialización sincrónica de gestores de preferencias locales
        SessionManager.init(this)
        configurarObservabilidadCrashlytics()
        AcusesLeidasPrefs.init(this)
        VentaBorradorLocalStore.init(this)
        IntentoAjustePendienteStore.init(this)
        ImpresionPrefs.init(this)
        UxPrefs.init(this)
        SidebarPrefs.init(this)

        // 5. Inicialización asíncrona de reloj del servidor y monitor de salud de red
        appScope.launch {
            RelojServidorSincronizador.cargar(this@AppFarmadon)
            RelojServidorSincronizador.sincronizar(this@AppFarmadon)
            NetworkHealthMonitor.init(this@AppFarmadon)
        }

        // 6. Resincronización al reconectar la red en segundo plano
        appScope.launch {
            var prevConectado = false
            NetworkHealthMonitor.status.collect { status ->
                val conectado = status == NetworkStatus.CONECTADO
                if (conectado && !prevConectado) {
                    RelojServidorSincronizador.sincronizar(this@AppFarmadon)

                    // Al reconectar, delega la contingencia fiscal al WorkManager especializado
                    val farmaciaId = SessionManager.clienteIdGarantizado
                    if (farmaciaId.isNotBlank()) {
                        FacturacionEnvioWorker.encolarReintento(this@AppFarmadon, farmaciaId)
                    }
                }
                prevConectado = conectado
            }
        }

        // 7. Conexión secundaria de registro de personal lista desde el arranque
        // (el primer registro del día no carga con su preparación ni su fallo).
        AuthSecundariaRegistro.preparar(this)

        // 8. Revisión automática del catálogo, aunque nadie abra Ajustes.
        // Solo con sesión viva: tras cerrar sesión el proceso se reinicia
        // sin cuenta y no debe quedar ningún trabajo programado consumiendo.
        // Al iniciar sesión, el listener de auth de abajo lo reactiva.
        if (SessionManager.clienteIdGarantizado.isNotBlank()) {
            ConfiguracionAutomaticaWorker.programarPeriodica(this)
            ConfiguracionAutomaticaWorker.encolarArranque(this)
            AlertasInventarioWorker.programarPeriodica(this)
            AlertasInventarioWorker.encolarArranque(this)
        }

        // 9. Sincronización automática de reloj del servidor al iniciar sesión
        FirebaseAuth.getInstance().addAuthStateListener { auth ->
            if (auth.currentUser != null) {
                appScope.launch {
                    RelojServidorSincronizador.sincronizar(this@AppFarmadon)
                }
                ConfiguracionAutomaticaWorker.programarPeriodica(this@AppFarmadon)
                ConfiguracionAutomaticaWorker.encolarArranque(this@AppFarmadon)
                AlertasInventarioWorker.programarPeriodica(this@AppFarmadon)
                AlertasInventarioWorker.encolarArranque(this@AppFarmadon)
                registrarContextoCrashlytics()
            }
        }
    }

    /**
     * Activa Crashlytics solo en compilaciones Release y adjunta claves no sensibles
     * para diagnosticar fallos reales por negocio/sede en producción.
     */
    private fun configurarObservabilidadCrashlytics() {
        try {
            val crashlytics = FirebaseCrashlytics.getInstance()
            crashlytics.isCrashlyticsCollectionEnabled = !BuildConfig.DEBUG
            registrarContextoCrashlytics(crashlytics)
        } catch (e: Exception) {
            Log.w("AppFarmadon", "Crashlytics no disponible en este entorno: ${e.message}")
        }
    }

    private fun registrarContextoCrashlytics(
        crashlytics: FirebaseCrashlytics = FirebaseCrashlytics.getInstance()
    ) {
        try {
            val farmaciaId = SessionManager.clienteIdGarantizado.trim()
            val sucursalId = SessionManager.sucursalId.trim()
            val cajeroId = SessionManager.idCajera.trim()
            if (farmaciaId.isNotBlank()) crashlytics.setCustomKey("farmacia_id", farmaciaId)
            if (sucursalId.isNotBlank()) crashlytics.setCustomKey("sucursal_id", sucursalId)
            if (cajeroId.isNotBlank()) crashlytics.setUserId(cajeroId)
        } catch (_: Exception) {
            // No bloquear arranque ni login si Crashlytics aún no inicializó
        }
    }
}
