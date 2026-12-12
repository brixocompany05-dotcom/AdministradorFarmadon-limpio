package com.app.administradorfarmadon.autenticacion.login.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

/**
 * Almacenamiento local canónico y Fuente Única de la Verdad (SSOT - R25) para la sesión activa en Farmadon (Multi-Tenant).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R25 (Modelo Padre-Hijos / Cero Huérfanos):** Centraliza la identidad activa del usuario, su tenant (clienteId),
 *   sucursal asignada, parámetros fiscales y configuración de moneda. Todos los repositorios y pantallas que
 *   requieran contexto de sesión leen exclusivamente de este contrato unificado, evitando estados huérfanos o desfasados.
 * - **R1 (Aislamiento Multi-Tenant):** Garantiza que cada consulta o mutación lleve inyectado el tenant y sucursal verificados.
 * - **Higiene estricta anti-fantasmas:** En [limpiarSesion], purga completamente el estado en memoria, SharedPreferences
 *   y la persistencia local de Firestore para evitar contaminación entre sesiones.
 */
object SessionManager {
    private const val TAG = "SessionManager"
    private const val PREF_NAME = "usuario"
    
    private var prefs: SharedPreferences? = null

    // Delegados para persistencia automática de sesión
    var idCajera: String by StringPreference("id", "")
    var nombreUsuario: String by StringPreference("usuario", "")
    private var _rol: String by StringPreference("rol", "")
    var testRol: String? = null
    var rol: String
        get() = testRol ?: _rol
        set(value) {
            testRol = value
            _rol = value
        }
    private var _posTerminalId: String by StringPreference("posTerminalId", "")
    private var _posTerminalIdMemoria: String = ""
    var testPosTerminalId: String? = null
    var posTerminalId: String
        get() {
            val test = testPosTerminalId
            if (!test.isNullOrBlank()) return test
            val p = prefs
            val guardado = p?.getString("posTerminalId", null)
            if (!guardado.isNullOrBlank()) {
                _posTerminalId = guardado
                _posTerminalIdMemoria = guardado
                return guardado
            }
            if (_posTerminalIdMemoria.isNotBlank()) {
                p?.edit()?.putString("posTerminalId", _posTerminalIdMemoria)?.apply()
                return _posTerminalIdMemoria
            }
            if (_posTerminalId.isNotBlank()) {
                _posTerminalIdMemoria = _posTerminalId
                p?.edit()?.putString("posTerminalId", _posTerminalId)?.apply()
                return _posTerminalId
            }
            val nuevo = UUID.randomUUID().toString().take(6).uppercase()
            _posTerminalId = nuevo
            _posTerminalIdMemoria = nuevo
            p?.edit()?.putString("posTerminalId", nuevo)?.apply()
            return nuevo
        }
        set(value) {
            testPosTerminalId = value
            _posTerminalId = value
            _posTerminalIdMemoria = value
            prefs?.edit()?.putString("posTerminalId", value)?.apply()
        }
    private val _clienteIdFlow = kotlinx.coroutines.flow.MutableStateFlow(clienteId)
    val clienteIdFlow: kotlinx.coroutines.flow.StateFlow<String> = _clienteIdFlow

    private val _fidelizacionConfigFlow = kotlinx.coroutines.flow.MutableStateFlow(
        com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig()
    )
    val fidelizacionConfigFlow: kotlinx.coroutines.flow.StateFlow<com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig> =
        _fidelizacionConfigFlow
    val fidelizacionConfig: com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
        get() = _fidelizacionConfigFlow.value

    fun actualizarFidelizacionConfig(config: com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig) {
        _fidelizacionConfigFlow.value = config
    }
    var clienteId: String
        get() = prefs?.getString("cliente_id", "") ?: ""
        set(value) {
            prefs?.edit()?.putString("cliente_id", value)?.apply()
            _clienteIdFlow.value = value
        }

    var testClienteId: String? = null
    var testSucursalId: String? = null

    val clienteIdGarantizado: String get() = testClienteId ?: clienteId

    /** La farmacia usa el mismo id que el cliente (vínculo 1:1: el uid del dueño es su farmacia). */
    val farmaciaId: String get() = clienteIdGarantizado

    /** Sucursal activa de la sesión; la Sede Principal es el ancla de la farmacia. */
    val sucursalIdEfectiva: String get() = testSucursalId ?: sucursalId.ifBlank { "principal" }

    private val _sucursalFlow = kotlinx.coroutines.flow.MutableStateFlow(sucursalId)
    val sucursalFlow: kotlinx.coroutines.flow.StateFlow<String> = _sucursalFlow

    var sucursalId: String
        get() = prefs?.getString("sucursal_id", "") ?: ""
        set(value) {
            prefs?.edit()?.putString("sucursal_id", value)?.apply()
            _sucursalFlow.value = value
        }
    var sucursalNombre: String by StringPreference("sucursal_nombre", "")
    /**
     * Sede verificada por el login (o por el último cambio legítimo de sede).
     *
     * Es el ancla contra fichas de usuario viejas: una ficha cacheada con otra
     * sede no puede mover la operación por su cuenta (R1/R8).
     */
    var sedeAutenticadaId: String = ""
    var sedeAutenticadaNombre: String = ""
    var farmaciaNombre: String by StringPreference("farmacia_nombre", "")
    var farmaciaRuc: String by StringPreference("farmacia_ruc", "")
    var email: String by StringPreference("email", "")

    private val _cajeroFlow = kotlinx.coroutines.flow.MutableStateFlow(idCajera)
    val cajeroFlow: kotlinx.coroutines.flow.StateFlow<String> = _cajeroFlow

    /**
     * Época de la sesión: cambia al entrar, salir o cambiar de sede.
     *
     * Los ViewModels operativos la observan para soltar listas, filtros y
     * escuchas de la sesión anterior. Una huella de farmacia+sede+usuario no
     * alcanza cuando la misma persona vuelve a entrar en la misma sede.
     */
    private val _sessionEpoch = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val sessionEpoch: kotlinx.coroutines.flow.StateFlow<Long> = _sessionEpoch

    /** Marca una nueva época de sesión (login, logout o cambio de sede). */
    fun nuevaEpocaSesion() {
        _sessionEpoch.value = _sessionEpoch.value + 1L
    }

    private var _monedaCodigo: String by StringPreference("moneda_codigo", "")
    var testMonedaCodigo: String? = null
    var monedaCodigo: String
        get() = testMonedaCodigo ?: _monedaCodigo
        set(value) {
            testMonedaCodigo = value
            _monedaCodigo = value
        }

    private var _monedaSimbolo: String by StringPreference("moneda_simbolo", "")
    var testMonedaSimbolo: String? = null
    var monedaSimbolo: String
        get() = testMonedaSimbolo ?: _monedaSimbolo
        set(value) {
            testMonedaSimbolo = value
            _monedaSimbolo = value
        }

    val monedaSimboloEfectivo: String
        get() = monedaSimbolo.ifBlank { monedaCodigo.ifBlank { "—" } }
    // País ISO de la farmacia (ej: "PE"). Vacío = legado (reglas Perú por compatibilidad).
    // Puertas: documentos (CatalogoPaises), moneda e impuestos lo leen de aquí.
    var paisIso: String by StringPreference("pais_iso", "")
    /**
     * Configuración fiscal nacional aplicada a esta farmacia (grupo fiscal de la venta).
     * Nace de la ficha PUBLICADA al entrar; la venta la congela al cobrar.
     * paisVersion = 0 → legado pre-ficha (constantes Perú por compatibilidad explícita).
     */
    var paisVersion: Long by LongPreference("pais_version", 0L)
    var impuestoCodigo: String by StringPreference("impuesto_codigo", "")
    private var _impuestoTasa: Double by DoublePreference("impuesto_tasa", -1.0)
    var testImpuestoTasa: Double? = null
    var impuestoTasa: Double
        get() = testImpuestoTasa ?: _impuestoTasa
        set(value) {
            _impuestoTasa = value
        }
    var impuestoIncluido: Boolean by BooleanPreference("impuesto_incluido", true)
    // Zona horaria IANA de la farmacia (ej: "America/Lima"). Vacío = Lima
    // (verdad actual de todas las sedes). Puerta: ZonaComercial. Sin inventar
    // mapeos país→zona: se configura por sede cuando exista la pantalla.
    var zonaHorariaId: String by StringPreference("zona_horaria_id", "")

    // ── CONTEXTO DE ORGANIZACIÓN (esquema Organization-first, Fase 0) ──
    var orgIdActiva: String by StringPreference("org_id_activa", "")
    var farmaciaIdActiva: String by StringPreference("farmacia_id_activa", "")
    var membresiasJson: String by StringPreference("membresias_json", "[]")

    fun init(context: Context) {
        if (prefs == null) {
            prefs = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        }
        // Los flows nacen antes de que exista la preferencia: se sincronizan al
        // cargar la sesión para que una pantalla que escucha no vea un contexto
        // vacío cuando el disco ya tiene farmacia, sede y usuario.
        _clienteIdFlow.value = clienteId
        _sucursalFlow.value = sucursalId
        _cajeroFlow.value = idCajera
    }

    fun cargarSesion(context: Context) {
        init(context)
    }

    fun guardarSesion(
        context: Context,
        id: String,
        nombre: String,
        rolUsuario: String = "",
        tenantId: String = "",
        sedeId: String = "",
        sedeNombre: String = ""
    ) {
        cargarSesion(context)
        idCajera = id
        nombreUsuario = nombre
        rol = rolUsuario
        _cajeroFlow.value = id
        // El tenant verificado manda. Si llega vacío se limpia el anterior:
        // nunca se conserva la farmacia de la sesión pasada (R1/R21).
        clienteId = tenantId

        // R1: La sede proviene EXCLUSIVAMENTE de la verdad del servidor (Firebase).
        // Cero memoria local o SharedPreferences cacheadas que puedan revivir sedes eliminadas.
        if (sedeId.isNotBlank() && sedeId != "todas") {
            sucursalId = sedeId
            if (sedeNombre.isNotBlank()) sucursalNombre = sedeNombre
        } else {
            sucursalId = "principal"
            sucursalNombre = "Sede Principal"
        }
        sedeAutenticadaId = sucursalId
        sedeAutenticadaNombre = sucursalNombre
        nuevaEpocaSesion()
    }

    fun guardarMonedaConfigurada(context: Context, codigo: String, simbolo: String) {
        cargarSesion(context)
        monedaCodigo = codigo.trim()
        monedaSimbolo = simbolo.trim()
    }

    /** Guarda el snapshot fiscal nacional vigente (ficha PUBLICADA o legado explícito). */
    fun guardarPaisFiscal(
        iso: String,
        version: Long,
        impCodigo: String,
        impTasa: Double,
        impIncluido: Boolean
    ) {
        if (iso.isNotBlank()) paisIso = iso.uppercase().trim()
        paisVersion = version
        impuestoCodigo = impCodigo
        impuestoTasa = impTasa
        impuestoIncluido = impIncluido
    }

    // ── MEMBRESÍAS Y CONTEXTO ORGANIZATIVO ──

    /** El login alimenta aquí las organizaciones a las que pertenece la persona. */
    fun guardarMembresias(lista: List<com.app.administradorfarmadon.organizacion.modelo.MembresiaSesion>) {
        val arr = org.json.JSONArray()
        lista.forEach { arr.put(org.json.JSONObject(it.toJson())) }
        membresiasJson = arr.toString()
    }

    fun leerMembresias(): List<com.app.administradorfarmadon.organizacion.modelo.MembresiaSesion> =
        com.app.administradorfarmadon.organizacion.modelo.MembresiaSesion.listaDesdeJson(membresiasJson)

    /** La membresía de la organización actualmente seleccionada (null si aún no eligió). */
    fun membresiaActiva(): com.app.administradorfarmadon.organizacion.modelo.MembresiaSesion? =
        leerMembresias().find { it.orgId == orgIdActiva }

    /** Fija el contexto de trabajo: en qué org y en qué farmacia se opera. */
    fun seleccionarContextoOrganizacion(orgId: String, farmaciaId: String) {
        orgIdActiva = orgId
        farmaciaIdActiva = farmaciaId
    }

    fun limpiarSesion(context: Context) {
        cargarSesion(context)
        // Se capturan los ids ANTES de borrar el contexto para que la higiene
        // del borrador POS se acote a la cuenta que se cierra: en una tablet
        // compartida, lo que borra es lo suyo, nunca lo del otro cajero.
        val farmaciaQueSeCierra = clienteId
        val sucursalQueSeCierra = sucursalId
        val cajeroQueSeCierra = idCajera
        prefs?.edit()?.clear()?.apply()
        idCajera = ""
        nombreUsuario = ""
        _cajeroFlow.value = ""
        rol = ""
        clienteId = ""
        sucursalId = ""
        sucursalNombre = ""
        sedeAutenticadaId = ""
        sedeAutenticadaNombre = ""
        nuevaEpocaSesion()
        farmaciaNombre = ""
        farmaciaRuc = ""
        email = ""
        orgIdActiva = ""
        farmaciaIdActiva = ""
        membresiasJson = "[]"
        monedaCodigo = ""
        monedaSimbolo = ""
        paisIso = ""
        paisVersion = 0L
        impuestoCodigo = ""
        impuestoTasa = -1.0
        impuestoIncluido = true
        zonaHorariaId = ""
        _fidelizacionConfigFlow.value = com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig()

        // ── HIGIENE ESTRICTA ANTI-MEMORIA LOCAL Y ANTI-FANTASMA ──
        // Elimina la caché local en disco de sedes, borradores y carritos DE
        // LA CUENTA QUE SE CIERRA, para que ninguna sucursal ni farmacia deje
        // rastros en el dispositivo. Las demás cuentas en una tablet compartida
        // conservan lo suyo (R1/R27). NOTA: la impresora (pref_sistema_impresion)
        // y demás ajustes POR TABLET sobreviven a propósito: cerrar sesión
        // termina la SESIÓN de la persona, no desconfigura la CAJA.
        try {
            context.getSharedPreferences("farmadon_ultimas_sedes", Context.MODE_PRIVATE).edit().clear().apply()
            context.getSharedPreferences("registro_draft_prefs", Context.MODE_PRIVATE).edit().clear().apply()
            context.getSharedPreferences("farmadon_drafts", Context.MODE_PRIVATE).edit().clear().apply()
            com.app.administradorfarmadon.ventas.compartido.datos.VentaBorradorLocalStore
                .limpiarSesionPOS(context, farmaciaQueSeCierra, sucursalQueSeCierra, cajeroQueSeCierra)
            try {
                val dirReportes = java.io.File(context.cacheDir, "reportes")
                if (dirReportes.exists() && dirReportes.isDirectory) dirReportes.deleteRecursively()
            } catch (_: Exception) {}
        } catch (_: Exception) {}

        // La caché offline de Firestore vive en el DISPOSITIVO, fuera de la sesión.
        // Se purga al cerrar sesión para garantizar aislamiento absoluto (R1).
        CoroutineScope(Dispatchers.IO).launch {
            var limpiada = false
            var intento = 0
            while (!limpiada && intento < 2) {
                intento++
                try {
                    FarmadonFirestore.db.clearPersistence().await()
                    limpiada = true
                    Log.i(TAG, "[HIGIENE] Caché local de Firestore eliminada al cerrar sesión")
                } catch (e: Exception) {
                    Log.w(TAG, "[HIGIENE] Limpieza de caché falló (intento $intento): ${e.message}")
                    if (intento < 2) kotlinx.coroutines.delay(800)
                }
            }
        }
    }

    // --- Implementación de Delegados ---

    private class StringPreference(val key: String, val defaultValue: String) : ReadWriteProperty<Any?, String> {
        private var inMemory: String? = null

        override fun getValue(thisRef: Any?, property: KProperty<*>): String {
            return prefs?.getString(key, defaultValue) ?: inMemory ?: defaultValue
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
            inMemory = value
            prefs?.edit()?.putString(key, value)?.apply()
        }
    }

    private class LongPreference(val key: String, val defaultValue: Long) : ReadWriteProperty<Any?, Long> {
        private var inMemory: Long? = null

        override fun getValue(thisRef: Any?, property: KProperty<*>): Long {
            return prefs?.getLong(key, defaultValue) ?: inMemory ?: defaultValue
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Long) {
            inMemory = value
            prefs?.edit()?.putLong(key, value)?.apply()
        }
    }

    private class DoublePreference(val key: String, val defaultValue: Double) : ReadWriteProperty<Any?, Double> {
        private var inMemory: Double? = null

        override fun getValue(thisRef: Any?, property: KProperty<*>): Double {
            val raw = prefs?.getString(key, null)
            if (raw != null) return raw.toDoubleOrNull() ?: defaultValue
            return inMemory ?: defaultValue
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Double) {
            inMemory = value
            prefs?.edit()?.putString(key, value.toString())?.apply()
        }
    }

    private class BooleanPreference(val key: String, val defaultValue: Boolean) : ReadWriteProperty<Any?, Boolean> {
        private var inMemory: Boolean? = null

        override fun getValue(thisRef: Any?, property: KProperty<*>): Boolean {
            return prefs?.getBoolean(key, defaultValue) ?: inMemory ?: defaultValue
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
            inMemory = value
            prefs?.edit()?.putBoolean(key, value)?.apply()
        }
    }
}
