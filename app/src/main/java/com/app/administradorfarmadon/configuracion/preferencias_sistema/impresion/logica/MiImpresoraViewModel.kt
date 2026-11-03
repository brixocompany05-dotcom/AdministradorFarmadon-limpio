package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.BluetoothImpresoraManager.DispositivoBt
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresoraOwnershipRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Textos únicos de la puerta de Bluetooth (una sola verdad, sin variantes):
 * al abrirse sola la ventana de Android y al cancelarla la persona.
 */
private const val TEXTO_BT_APAGADO =
    "Tu Bluetooth está apagado. Actívalo en la ventana y seguimos nosotros."
private const val TEXTO_BT_CANCELADO =
    "El Bluetooth quedó apagado. Toca el botón y seguimos."
private const val TEXTO_BT_SIN_CONFIRMAR =
    "El Bluetooth todavía no terminó de encender. Toca el botón y seguimos."

/**
 * Orquesta la impresora de la caja (lógica, R6).
 *
 * Delega: Bluetooth en `datos/`, toma en [TomaImpresoraUseCase], formatos en
 * builders. Aquí solo estado + orden de los pasos. La UI solo pinta.
 */
class MiImpresoraViewModel(application: Application) : AndroidViewModel(application) {

    private val ctx: Context get() = getApplication<Application>().applicationContext
    private val toma = TomaImpresoraUseCase(ctx)

    private val _ui = MutableStateFlow(MiImpresoraUiState())
    val ui: StateFlow<MiImpresoraUiState> = _ui.asStateFlow()

    /** El permiso ya se denegó una vez: no re-pedir a ciegas, ir a Ajustes. */
    private var permisoBloqueado = false

    init {
        ImpresionPrefs.init(ctx)
        viewModelScope.launch {
            ImpresionPrefs.estadoFlow.collect { estadoPadre ->
                _ui.update { actual ->
                    val bluetoothSeApago =
                        estadoPadre.estadoConexion == EstadoConexionImpresora.BLUETOOTH_APAGADO
                    val pasoAConectada =
                        actual.estadoConexion != estadoPadre.estadoConexion && estadoPadre.estaConectada
                    val mensajeActualizado = when {
                        bluetoothSeApago && actual.buscando ->
                            "El Bluetooth de la tablet se apagó. Enciéndelo para buscar impresoras."
                        estadoPadre.tieneProblemaConexion && !actual.esError && !actual.buscando ->
                            null
                        pasoAConectada && actual.esError ->
                            null
                        else -> actual.mensaje
                    }
                    val esErrorActualizado = when {
                        bluetoothSeApago && actual.buscando -> true
                        pasoAConectada && actual.esError -> false
                        mensajeActualizado == null -> false
                        else -> actual.esError
                    }
                    actual.copy(
                        nombreMio = estadoPadre.nombre,
                        macMia = estadoPadre.mac,
                        anchoMm = estadoPadre.anchoPapelMm,
                        estadoConexion = estadoPadre.estadoConexion,
                        detalleEstado = estadoPadre.detalleEstado,
                        esAdmin = PuertaDueno.esDueno(rolNombre = SessionManager.rol),
                        buscando = if (bluetoothSeApago || pasoAConectada) false else actual.buscando,
                        vinculados = if (bluetoothSeApago || pasoAConectada) emptyList() else actual.vinculados,
                        encontrados = if (bluetoothSeApago || pasoAConectada) emptyList() else actual.encontrados,
                        mensaje = mensajeActualizado,
                        esError = esErrorActualizado
                    )
                }
            }
        }
        // Marca "en otra caja" cada vez que cambia la lista visible.
        viewModelScope.launch {
            _ui.map { it.vinculados to it.encontrados }
                .distinctUntilChanged()
                .collect { (vinculados, encontrados) -> marcarDuenias(vinculados, encontrados) }
        }
    }

    // ── Búsqueda: cadena completa, nada a medias ──
    // Orden: ¿hay Bluetooth? → ¿permiso? → ¿encendido? → ¿ubicación
    // encendida? → buscar. Cada paso dice QUÉ falta y CÓMO seguir.
    //
    // El permiso va PRIMERO a propósito: Android exige el permiso de
    // Bluetooth para poder abrir la ventana que lo enciende. Revisando antes
    // "está apagado", la app anunciaba la ventana y ésta no se abría: la
    // persona tocaba Buscar y no pasaba nada. Ese era el defecto real.

    fun alTocarBuscar(): AccionBuscar = resolverSiguientePaso()

    private fun resolverSiguientePaso(): AccionBuscar {
        BluetoothImpresoraManager.adaptador(ctx)
            ?: return AccionBuscar.SinBluetooth.also {
                _ui.update { s -> s.copy(pendiente = null) }
                avisar("Esta tablet no tiene Bluetooth. Usa otra tablet para imprimir.", true)
            }
        if (PermisosBt.faltantes(ctx).isNotEmpty()) {
            if (permisoBloqueado) return AccionBuscar.AbrirAjustesApp.also {
                _ui.update { s -> s.copy(pendiente = it) }
                avisar(
                    "El permiso quedó denegado. Abre Ajustes de esta app, activa " +
                        "el permiso y vuelve a tocar Buscar.",
                    true
                )
            }
            return AccionBuscar.PedirPermisos(PermisosBt.requeridos()).also {
                _ui.update { s -> s.copy(pendiente = it) }
                avisar(PermisosBt.textoPedido(), false)
            }
        }
        // Ya con permiso: si el Bluetooth está apagado, la app abre sola la
        // ventana de Android y sigue sola al aceptar. Sin botón intermedio:
        // el único toque de la persona es "Permitir" (Android lo exige).
        if (!BluetoothImpresoraManager.bluetoothEncendido(ctx)) {
            return AccionBuscar.EncenderBluetooth.also {
                _ui.update { s -> s.copy(pendiente = null) }
                avisar(TEXTO_BT_APAGADO, false)
            }
        }
        if (!PermisosBt.servicioUbicacionEncendido(ctx)) return AccionBuscar.EncenderUbicacion.also {
            _ui.update { s -> s.copy(pendiente = it) }
            avisar(
                "Activa la Ubicación de la tablet: Android la exige para encontrar " +
                    "impresoras. Te abrimos Ajustes para encenderla.",
                false
            )
        }
        return comenzarBusqueda()
    }

    fun onPermisosResultado(concedidos: Map<String, Boolean>): AccionBuscar? {
        val ok = if (android.os.Build.VERSION.SDK_INT >= 31) {
            (concedidos[android.Manifest.permission.BLUETOOTH_SCAN] == true) &&
                (concedidos[android.Manifest.permission.BLUETOOTH_CONNECT] == true)
        } else {
            concedidos[android.Manifest.permission.ACCESS_FINE_LOCATION] == true
        }
        if (!ok) {
            permisoBloqueado = true
            avisar(
                "Sin ese permiso no podemos buscar. Toca Buscar de nuevo: " +
                    "te llevamos a Ajustes para activarlo.",
                true
            )
            return null
        }
        permisoBloqueado = false
        // La cadena sigue SOLA: con el permiso recién concedido se resuelve el
        // siguiente paso y, si es una ventana del sistema (encender el
        // Bluetooth o la Ubicación), se devuelve para que la UI la abra. Una
        // sola resolución: no se arranca nada dos veces.
        return resolverSiguientePaso().takeIf { necesitaVentanaDelSistema(it) }
    }

    fun onBtHabilitado(encendido: Boolean): AccionBuscar? {
        if (!encendido) {
            // Canceló la ventana: se deja la puerta visible para reintentar.
            _ui.update { it.copy(pendiente = AccionBuscar.EncenderBluetooth) }
            avisar(TEXTO_BT_CANCELADO, true)
            return null
        }
        val siguiente = resolverSiguientePaso()
        if (siguiente is AccionBuscar.EncenderBluetooth) {
            // El sistema todavía no reporta el encendido. No se reabre la
            // ventana encima (nada de bucles): queda el botón para reintentar.
            _ui.update { it.copy(pendiente = siguiente) }
            avisar(TEXTO_BT_SIN_CONFIRMAR, true)
            return null
        }
        // La cadena sigue sola: si ahora falta la Ubicación, se devuelve esa
        // ventana para que la UI la abra; si ya está todo, la búsqueda arrancó.
        return siguiente.takeIf { necesitaVentanaDelSistema(it) }
    }

    /**
     * La tablet no dejó abrir la ventana de encendido (permiso, política del
     * equipo u otra causa real): se cuenta la causa tal cual y se deja la
     * puerta manual visible. Cero callejón sin salida (R3/R9).
     */
    fun onVentanaBtNoAbrible(detalle: String) {
        _ui.update { it.copy(pendiente = AccionBuscar.EncenderBluetooth) }
        avisar(detalle, true)
    }

    /**
     * La persona vuelve de Ajustes: se re-evalúa toda la cadena. Si vuelve de
     * activar el permiso y el Bluetooth sigue apagado, devuelve esa ventana
     * para que la UI la abra (antes quedaba un texto sin puerta). No devuelve
     * la de Ubicación para no rebotar a Ajustes una y otra vez: ahí queda el
     * botón visible como salida.
     */
    fun onVolverDeAjustes(): AccionBuscar? =
        resolverSiguientePaso().takeIf { it is AccionBuscar.EncenderBluetooth }

    /** Acciones que la UI ejecuta abriendo una ventana del propio sistema. */
    private fun necesitaVentanaDelSistema(a: AccionBuscar): Boolean =
        a is AccionBuscar.EncenderBluetooth ||
            a is AccionBuscar.EncenderUbicacion ||
            a is AccionBuscar.AbrirAjustesApp

    private fun comenzarBusqueda(): AccionBuscar {
        try {
            _ui.update {
                it.copy(
                    vinculados = BluetoothImpresoraManager.vinculados(ctx),
                    encontrados = emptyList(),
                    mensaje = "Buscando cerca de esta caja… Deja la impresora encendida, " +
                        "con papel y a menos de 3 metros.",
                    esError = false
                )
            }
        } catch (se: SecurityException) {
            permisoBloqueado = true
            val acc = AccionBuscar.AbrirAjustesApp
            _ui.update { it.copy(pendiente = acc) }
            avisar("Falta el permiso de Bluetooth. Toca Buscar: te llevamos a Ajustes.", true)
            return acc
        } catch (e: Exception) {
            android.util.Log.w("MiImpresora", "No se pudo listar: ${e.message}")
            _ui.update { it.copy(pendiente = null) }
            avisar("No pudimos empezar a buscar: ${e.message}. Reintenta.", true)
            return AccionBuscar.SinBluetooth
        }
        // El receptor (UI) ya escucha: basta levantar la bandera.
        _ui.update { it.copy(buscando = true, pendiente = null) }
        // Red de seguridad: si el barrido muere sin avisar, no dejar
        // "Buscando…" para siempre. A los 25s se suelta con su checklist.
        viewModelScope.launch {
            kotlinx.coroutines.delay(25_000L)
            if (_ui.value.buscando) {
                detenerBusqueda()
                avisar(
                    "No encontramos ninguna. Revisa: 1) impresora encendida con papel, " +
                        "2) luz azul parpadeando, 3) a menos de 3 metros, " +
                        "4) emparejada en Ajustes Bluetooth de la tablet. Luego toca Buscar.",
                    true
                )
            }
        }
        return AccionBuscar.Lista
    }

    fun detenerBusqueda() {
        try { BluetoothImpresoraManager.adaptador(ctx)?.cancelDiscovery() } catch (_: Exception) {}
        _ui.update { actual ->
            if (actual.configurada) {
                actual.copy(
                    buscando = false,
                    vinculados = emptyList(),
                    encontrados = emptyList(),
                    mensaje = null,
                    esError = false
                )
            } else {
                actual.copy(buscando = false)
            }
        }
    }

    fun onEquipoEncontrado(mac: String, nombre: String) {
        _ui.update { actual ->
            if (actual.encontrados.any { it.mac.equals(mac, ignoreCase = true) }) return@update actual
            actual.copy(
                encontrados = (actual.encontrados + DispositivoBt(nombre, mac, false))
                    .sortedBy { it.nombre.lowercase() }
            )
        }
    }

    /**
     * Si una impresora se apaga o desconecta durante la búsqueda, actualiza la lista al instante.
     */
    fun onEquipoDesconectado(mac: String) {
        val vinculadosActuales = try {
            BluetoothImpresoraManager.vinculados(ctx)
        } catch (_: Exception) {
            _ui.value.vinculados
        }
        _ui.update { actual ->
            actual.copy(
                vinculados = vinculadosActuales,
                encontrados = actual.encontrados.filterNot { it.mac.equals(mac, ignoreCase = true) }
            )
        }
    }

    fun onDescubrimientoTerminado() {
        _ui.update { it.copy(buscando = false) }
        val total = _ui.value.equipos.size
        if (total == 0) {
            _ui.update { it.copy(pendiente = AccionBuscar.AbrirAjustesBluetooth) }
            avisar(
                "No encontramos ninguna cerca. Revisa: 1) impresora encendida con papel, " +
                    "2) luz azul parpadeando, 3) a menos de 3 metros, " +
                    "4) emparejada en Ajustes Bluetooth de la tablet. Luego toca Buscar.",
                true
            )
        } else {
            _ui.update { it.copy(pendiente = null) }
            avisar("Encontramos $total. Elige la impresora de esta caja.", false)
        }
    }

    /**
     * El colector de la UI murió sin evento (excepción, cierre raro):
     * se apaga la bandera SIN inventar mensaje. El timeout del VM o el
     * mensaje vigente dicen la verdad.
     */
    fun cerrarBusquedaSilenciosa() {
        _ui.update { it.copy(buscando = false) }
    }

    /** Error visible desde la UI (intents que fallan): cero catch vacío (R3/R9). */
    fun mostrarError(texto: String) = avisar(texto, true)

    // ── Tomar / soltar ──

    fun usarAqui(mac: String) {
        if (_ui.value.procesandoMac != null) return
        val equipo = _ui.value.equipos.firstOrNull { it.mac == mac } ?: return
        _ui.update { it.copy(procesandoMac = mac, mensaje = "", esError = false) }
        viewModelScope.launch {
            try {
                when (val r = toma.ejecutar(mac, equipo.nombre, _ui.value.anchoMm)) {
                    is TomaImpresoraUseCase.Resultado.Lista -> {
                        _ui.update {
                            it.copy(
                                nombreMio = ImpresionPrefs.impresoraNombre,
                                macMia = ImpresionPrefs.impresoraMac,
                                buscando = false,
                                vinculados = emptyList(),
                                encontrados = emptyList(),
                                pendiente = null
                            )
                        }
                        avisar("Conectada. ${r.nombre} responde por Bluetooth y quedó asignada a esta caja.")
                    }
                    is TomaImpresoraUseCase.Resultado.Ocupada -> avisar(r.mensaje, true)
                    is TomaImpresoraUseCase.Resultado.Fallo -> avisar(r.mensaje, true)
                }
            } finally {
                _ui.update { it.copy(procesandoMac = null) }
            }
        }
    }

    /**
     * Comprobación REAL de la impresora asignada (puerta "comprobar" de la
     * ficha): intenta hablar por Bluetooth ahora mismo e informa el resultado
     * verdadero. Es también el reintento manual cuando una impresión falló.
     * No cambia nada guardado: solo pregunta y cuenta la verdad.
     */
    fun probarImpresora() {
        val mac = _ui.value.macMia
        if (mac.isBlank() || _ui.value.probando) return
        _ui.update { it.copy(probando = true, mensaje = "Comprobando respuesta por Bluetooth…", esError = false) }
        viewModelScope.launch {
            try {
                when (val r = BluetoothImpresoraManager.validarListaParaUsar(mac)) {
                    is BluetoothImpresoraManager.ResultadoImpresion.Ok ->
                        avisar("Responde por Bluetooth. Lista para imprimir.")
                    is BluetoothImpresoraManager.ResultadoImpresion.Ocupada -> avisar(r.detalle, true)
                    is BluetoothImpresoraManager.ResultadoImpresion.Fallo -> avisar(r.mensajeHumano, true)
                }
            } finally {
                _ui.update { it.copy(probando = false) }
            }
        }
    }

    fun pedirLiberar() {
        _ui.update { it.copy(confirmarLiberar = true) }
    }    fun cancelarLiberar() {
        _ui.update { it.copy(confirmarLiberar = false) }
    }

    fun liberar() {
        val mac = _ui.value.macMia
        viewModelScope.launch {
            ImpresoraOwnershipRepository.liberarSiSoyDuena(ctx, mac)
            ImpresionPrefs.liberarMiImpresora()
            _ui.update { it.copy(nombreMio = "", macMia = "", confirmarLiberar = false, pendiente = null) }
            avisar("Listo. Esta caja quedó sin impresora.")
        }
    }

    fun liberarAdmin(mac: String) {
        viewModelScope.launch {
            val ok = ImpresoraOwnershipRepository.liberacionForzada(mac, "rescate-admin")
            avisar(
                if (ok) "Liberada. Ahora puedes usarla en esta caja."
                else "No se pudo liberar. Revisa tu conexión.",
                !ok
            )
            _ui.update { it.copy(duenas = it.duenas + (mac to null)) }
        }
    }

    fun cambiarAncho(mm: Int) {
        val ancho = if (mm == 58) 58 else 80
        ImpresionPrefs.anchoPapelMm = ancho
        _ui.update { it.copy(anchoMm = ancho) }
    }

    // ── Privado ──

    private fun avisar(texto: String, error: Boolean = false) {
        _ui.update { it.copy(mensaje = texto, esError = error) }
    }

    private suspend fun marcarDuenias(
        vinculados: List<DispositivoBt>,
        encontrados: List<DispositivoBt>
    ) {
        val todas = (vinculados + encontrados).distinctBy { it.mac }.take(12)
        if (todas.isEmpty()) return
        val mapa = mutableMapOf<String, ImpresoraOwnershipRepository.DuenaInfo?>()
        for (d in todas) {
            val duena = try {
                ImpresoraOwnershipRepository.obtenerDuena(d.mac)
            } catch (_: Exception) { null }
            val mia = duena != null && duena.tabletId == ImpresoraOwnershipRepository.miTabletId(ctx)
            mapa[d.mac] = if (mia) null else duena
        }
        _ui.update { it.copy(duenas = mapa) }
    }
}
