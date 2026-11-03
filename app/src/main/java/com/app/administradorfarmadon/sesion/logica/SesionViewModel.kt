package com.app.administradorfarmadon.sesion.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.AvisoSesionPendiente
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.organizacion.datos.PaisNacionalRepository
import com.app.administradorfarmadon.sesion.datos.PresenciaSesion
import com.app.administradorfarmadon.sesion.datos.SesionRepository
import com.app.administradorfarmadon.sesion.modelo.AvisoCambioSede
import com.app.administradorfarmadon.sesion.modelo.BloqueoSesion
import com.app.administradorfarmadon.sesion.modelo.FarmaciaSesion
import com.app.administradorfarmadon.sesion.modelo.UsuarioSesion
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.EstadoComercialFarmacia
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

/**
 * Dueño único del contexto de sesión: usuario, rol, farmacia, plan y sucursales (R5, R21).
 */
class SesionViewModel @JvmOverloads constructor(
    private val repository: SesionRepository = SesionRepository(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) : ViewModel() {

    private val TAG = "SesionViewModel"

    companion object {
        /**
         * Freno del cambio de sede cuando queda una sola sede viva.
         *
         * Devuelve true (frena) solo cuando la persona ya está parada en esa
         * única sede viva, porque no hay a dónde cambiar. Si su sede actual
         * murió o es otra, devuelve false para que el cambio pase y la lleve
         * a la que queda (es el caso del reacomodo automático y del menú
         * cuando su sede acaba de caer).
         *
         * @param idsSedesActivas Identificadores de las sedes operativas.
         * @param sedeActualId Sede donde la persona está parada ahora.
         */
        internal fun frenaCambioPorUnicaSedeViva(
            idsSedesActivas: List<String>,
            sedeActualId: String
        ): Boolean = idsSedesActivas.size <= 1 && idsSedesActivas.contains(sedeActualId)

        /**
         * Nombre de la sede de origen para el diálogo de cambio de sede.
         *
         * Prefiere el nombre vivo de la lista; si la sede ya no está (fue
         * borrada), usa el nombre que la sesión tenía ANTES de moverse. El
         * llamador captura ese nombre previo antes de cambiar de sede, porque
         * el cambio lo sobrescribe con el destino. Si ambos vienen vacíos, la
         * fábrica del aviso usa texto genérico sin inventar nombres.
         *
         * @param nombreEnLista nombre en la lista viva de sedes (null si se borró).
         * @param nombreSesionPrevia nombre en sesión antes de moverse.
         */
        internal fun nombreOrigenCambioSede(
            nombreEnLista: String?,
            nombreSesionPrevia: String
        ): String = if (!nombreEnLista.isNullOrBlank()) nombreEnLista else nombreSesionPrevia
    }

    private val _nombreFarmacia = MutableStateFlow("Mi Farmacia")
    val nombreFarmacia: StateFlow<String> = _nombreFarmacia.asStateFlow()

    private val _sucursalNombre = MutableStateFlow("Sede Principal")
    val sucursalNombre: StateFlow<String> = _sucursalNombre.asStateFlow()

    private val _estadoComercial = MutableStateFlow(EstadoComercialFarmacia())
    val estadoComercial: StateFlow<EstadoComercialFarmacia> = _estadoComercial.asStateFlow()

    private val _usuarioNombre = MutableStateFlow("Personal")
    val usuarioNombre: StateFlow<String> = _usuarioNombre.asStateFlow()

    private val _rolNombre = MutableStateFlow("")
    val rolNombre: StateFlow<String> = _rolNombre.asStateFlow()

    private val _rolIdEfectivo = MutableStateFlow("")
    val rolIdEfectivo: StateFlow<String> = _rolIdEfectivo.asStateFlow()

    private val _sucursalIdEfectiva = MutableStateFlow("principal")
    val sucursalIdEfectiva: StateFlow<String> = _sucursalIdEfectiva.asStateFlow()

    /** Sede FIJA de la ficha del usuario (sucursalId). Es la regla, no dónde está parado. */
    private val _sedeFichaId = MutableStateFlow("")
    val sedeFichaId: StateFlow<String> = _sedeFichaId.asStateFlow()

    private val _sucursalesDisponibles = MutableStateFlow<List<Sucursal>>(emptyList())
    val sucursalesDisponibles: StateFlow<List<Sucursal>> = _sucursalesDisponibles.asStateFlow()

    private val _esItinerante = MutableStateFlow(false)
    val esItinerante: StateFlow<Boolean> = _esItinerante.asStateFlow()

    private val _planPermiteMultiSede = MutableStateFlow(false)
    val planPermiteMultiSede: StateFlow<Boolean> = _planPermiteMultiSede.asStateFlow()

    private val _notificacionFlotante = MutableStateFlow<String?>(null)
    val notificacionFlotante: StateFlow<String?> = _notificacionFlotante.asStateFlow()

    private val _errorCarga = MutableStateFlow<String?>(null)
    val errorCarga: StateFlow<String?> = _errorCarga.asStateFlow()

    private val _sesionRevocada = MutableStateFlow<BloqueoSesion?>(null)
    val sesionRevocada: StateFlow<BloqueoSesion?> = _sesionRevocada.asStateFlow()

    /**
     * Aviso de cambio de sede que espera a la persona con botón "Entendido".
     * Reemplaza a la pastillita de 4 segundos en los cambios de sede: la
     * persona confirma cuando termina de leer, no mientras atiende.
     */
    private val _avisoCambioSede = MutableStateFlow<AvisoCambioSede?>(null)
    val avisoCambioSede: StateFlow<AvisoCambioSede?> = _avisoCambioSede.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _clienteIdActivo = MutableStateFlow("")
    val clienteIdActivo: StateFlow<String> = _clienteIdActivo.asStateFlow()

    private val _featureOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val featureOverrides: StateFlow<Map<String, Boolean>> = _featureOverrides.asStateFlow()

    private val _permisosUsuario = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    val permisosUsuario: StateFlow<Map<String, Boolean>> = _permisosUsuario.asStateFlow()

    private val _esDueno = MutableStateFlow(false)
    val esDueno: StateFlow<Boolean> = _esDueno.asStateFlow()

    private var timeoutJob: Job? = null
    private var escuchaUsuarioJob: Job? = null
    private var escuchaFarmaciaJob: Job? = null
    private var escuchaSucursalesJob: Job? = null

    private var sucursalIdInicialCargada: Boolean = false
    private var actividadInicialRegistrada: Boolean = false

    init {
        iniciarCableadoDinamico()
    }

    fun descartarNotificacionFlotante() {
        _notificacionFlotante.value = null
    }

    fun confirmarSesionRevocada() {
        _sesionRevocada.value = null
    }

    /**
     * La persona leyó el cambio de sede y tocó "Entendido": se retira el
     * diálogo. Es el único camino que lo cierra (no se esconde solo).
     */
    fun confirmarAvisoCambioSede() {
        _avisoCambioSede.value = null
    }

    /**
     * Única puerta del aviso de cambio de sede: lo muestra y a la vez retira
     * la pastillita flotante, para no informar lo mismo por dos lados.
     */
    private fun mostrarAvisoCambioSede(aviso: AvisoCambioSede) {
        _notificacionFlotante.value = null
        _avisoCambioSede.value = aviso
    }

    fun actualizarPlanPermiteMultiSede(permite: Boolean) {
        _planPermiteMultiSede.value = permite
    }

    fun cambiarSucursalActiva(sucursalId: String, sucursalNombre: String) {
        val cid = _clienteIdActivo.value.ifBlank { SessionManager.clienteIdGarantizado }
        val uid = auth.currentUser?.uid ?: ""

        if (!_esItinerante.value) {
            _notificacionFlotante.value = "No tienes permiso para operar en otras sedes."
            return
        }

        if (!_planPermiteMultiSede.value) {
            _notificacionFlotante.value = "Tu plan actual solo permite operar en una sede."
            return
        }

        val sedesActivas = _sucursalesDisponibles.value.filter { it.activa }
        if (frenaCambioPorUnicaSedeViva(sedesActivas.map { it.id }, _sucursalIdEfectiva.value)) {
            _notificacionFlotante.value = "No hay otras sedes activas registradas."
            return
        }

        val sedeValida = sedesActivas.find { it.id == sucursalId }
        if (sedeValida == null) {
            _notificacionFlotante.value = "La sede seleccionada no está disponible o está inactiva."
            return
        }

        val nombreFinal = sedeValida.nombre.ifBlank { sucursalNombre }

        _sucursalIdEfectiva.value = sucursalId
        _sucursalNombre.value = nombreFinal
        SessionManager.sucursalId = sucursalId
        SessionManager.sucursalNombre = nombreFinal

        viewModelScope.launch(Dispatchers.IO) {
            repository.guardarUltimaSedeOperada(cid, uid, sucursalId, nombreFinal)
        }

        _notificacionFlotante.value = "Operando ahora en: $nombreFinal"
    }

    fun recargarSesion() {
        actividadInicialRegistrada = false
        timeoutJob?.cancel()
        timeoutJob = null
        escuchaUsuarioJob?.cancel()
        escuchaFarmaciaJob?.cancel()
        escuchaSucursalesJob?.cancel()

        _permisosUsuario.value = emptyMap()
        _featureOverrides.value = emptyMap()
        _esDueno.value = false
        sucursalIdInicialCargada = false

        _usuarioNombre.value = "Personal"
        _rolNombre.value = ""
        _rolIdEfectivo.value = ""
        _sesionRevocada.value = null
        _notificacionFlotante.value = null
        _avisoCambioSede.value = null
        _errorCarga.value = null
        _esItinerante.value = false
        _sucursalesDisponibles.value = emptyList()

        iniciarCableadoDinamico()
    }

    fun iniciarCableadoDinamico() {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            _isLoading.value = false
            return
        }

        _isLoading.value = true
        _errorCarga.value = null
        timeoutJob?.cancel()
        timeoutJob = viewModelScope.launch {
            delay(15_000L)
            if (_isLoading.value) {
                _isLoading.value = false
                _errorCarga.value = "No se pudo cargar la sesión. Verifica tu conexión e intenta de nuevo."
            }
        }

        viewModelScope.launch {
            repository.verificarTurnoCajaDiaAnterior()
        }

        escuchaUsuarioJob?.cancel()
        escuchaUsuarioJob = viewModelScope.launch {
            repository.observarUsuario(uid)
                .catch { error ->
                    Log.e(TAG, "Error escuchando usuario: ${error.message}", error)
                    _isLoading.value = false
                    _errorCarga.value = "Error de conexión. Reintenta."
                    timeoutJob?.cancel()
                }
                .collect { usuario ->
                    if (!usuario.existe || !usuario.acceso) {
                        // Acceso revocado: NO se pinta bloqueo desde aquí. La
                        // única dueña del acceso en sesión es VigilanciaAcceso
                        // (distingue suspendido de dado de baja y lleva a la
                        // pantalla de acceso restringido con salida). Pintarlo
                        // aquí duplicaba la escucha del mismo documento y hacía
                        // competir dos pantallas de bloqueo distintas.
                        _isLoading.value = false
                        timeoutJob?.cancel()
                        return@collect
                    }

                    _usuarioNombre.value = usuario.nombre
                    val rawSucursalId = usuario.rawSucursalId
                    val rawSucursalNombre = usuario.rawSucursalNombre
                    val rolId = usuario.rolId
                    val rolNombreDirecto = usuario.rolNombre

                    _sedeFichaId.value = rawSucursalId

                    // REGLA ÚNICA de itinerancia (ResolvedorSede): "sin código de
                    // rol" NO convierte a nadie en itinerante. Una cajera de sede
                    // fija sin rolId sigue siendo de sede fija.
                    val esItin = ResolvedorSede.esItinerante(rawSucursalId, usuario.esDueno)
                    _esItinerante.value = esItin

                    val previousSucursalId = _sucursalIdEfectiva.value

                    if (!sucursalIdInicialCargada) {
                        sucursalIdInicialCargada = true
                        // Recién entró: si el login dejó un aviso de sede (su última
                        // sede cerró o la movieron desconectada), se muestra una sola
                        // vez en un diálogo que espera su "Entendido", no en la
                        // pastillita que se esconde sola.
                        AvisoSesionPendiente.consumir()?.let { aviso ->
                            mostrarAvisoCambioSede(AvisoCambioSede.alEntrar(aviso))
                        }
                    } else {
                        if (previousSucursalId.isNotBlank() && previousSucursalId != rawSucursalId && !esItin) {
                            // La reubicaron mientras está conectada: se le AVISA con el
                            // destino real que ya está en su ficha (no se la mueve a ciegas)
                            // en un diálogo Origen → Destino que espera su "Entendido".
                            val origen = _sucursalNombre.value.ifBlank {
                                _sucursalesDisponibles.value.firstOrNull { it.id == previousSucursalId }?.nombre.orEmpty()
                            }
                            val destino = rawSucursalNombre.ifBlank {
                                _sucursalesDisponibles.value.firstOrNull { it.id == rawSucursalId }?.nombre.orEmpty()
                            }
                            mostrarAvisoCambioSede(AvisoCambioSede.porReubicacion(origen, destino))
                            // Se fija la nueva sede como última operada: si no, mañana al
                            // abrir la app el resolvedor vería otra última sede y repetiría
                            // este mismo aviso que la persona ya confirmó (el aviso informa
                            // una vez, no persigue).
                            if (usuario.clienteId.isNotBlank()) {
                                val cidFicha = usuario.clienteId
                                viewModelScope.launch(Dispatchers.IO) {
                                    try {
                                        repository.guardarUltimaSedeOperada(cidFicha, uid, rawSucursalId, destino)
                                    } catch (e: Exception) {
                                        Log.e(TAG, "No se pudo fijar la sede de reubicación: ${e.message}", e)
                                    }
                                }
                            }
                        } else if (rawSucursalId == "todas" && previousSucursalId != "todas") {
                            _notificacionFlotante.value = "Acceso itinerante habilitado: ahora podés elegir sede desde el menú"
                        }
                    }

                    if (!esItin) {
                        _sucursalNombre.value = rawSucursalNombre
                        _sucursalIdEfectiva.value = rawSucursalId.ifBlank { "principal" }
                        SessionManager.sucursalId = rawSucursalId.ifBlank { "principal" }
                        SessionManager.sucursalNombre = rawSucursalNombre
                    } else {
                        val actualId = SessionManager.sucursalId
                        val actualNombre = SessionManager.sucursalNombre
                        if (actualId.isNotBlank() && actualId != "todas") {
                            _sucursalIdEfectiva.value = actualId
                            if (actualNombre.isNotBlank()) _sucursalNombre.value = actualNombre
                        }
                    }

                    _rolNombre.value = rolNombreDirecto
                    _rolIdEfectivo.value = if (rolId.isNotBlank()) rolId else rolNombreDirecto
                    _esDueno.value = usuario.esDueno
                    _permisosUsuario.value = usuario.permisosModulos

                    val clienteId = usuario.clienteId
                    if (clienteId.isBlank()) {
                        _isLoading.value = false
                        return@collect
                    }

                    _clienteIdActivo.value = clienteId

                    PresenciaSesion.marcarConectado(uid)
                    registrarActividadInicial(clienteId, uid)

                    conectarFarmaciaYSucursales(clienteId)
                }
        }
    }

    private fun conectarFarmaciaYSucursales(clienteId: String) {
        if (escuchaFarmaciaJob?.isActive != true) {
            escuchaFarmaciaJob = viewModelScope.launch {
                repository.observarFarmacia(clienteId)
                    .catch { error ->
                        Log.e(TAG, "Error escuchando farmacia: ${error.message}", error)
                        _isLoading.value = false
                        _errorCarga.value = "Error de conexión. Reintenta."
                        timeoutJob?.cancel()
                    }
                    .collect { farmacia ->
                        aplicarFarmacia(farmacia)
                    }
            }
        }

        if (escuchaSucursalesJob?.isActive != true) {
            escuchaSucursalesJob = viewModelScope.launch {
                repository.observarSucursales(clienteId)
                    .catch { error ->
                        Log.e(TAG, "Error escuchando sucursales: ${error.message}", error)
                        _isLoading.value = false
                        _errorCarga.value = "Error de conexión. Reintenta."
                        timeoutJob?.cancel()
                    }
                    .collect { list ->
                        _sucursalesDisponibles.value = list

                        val sedeActual = _sucursalIdEfectiva.value
                        val sedeAsignadaFicha = _sedeFichaId.value
                        if (sedeAsignadaFicha.isNotBlank() && sedeAsignadaFicha != "todas") {
                            // Sede FIJA: se consulta al resolvedor, la MISMA regla que
                            // usa el login. Si su sede murió y su ficha no fue reubicada,
                            // se frena la app con la causa real (antes solo avisaba y la
                            // dejaba vendiendo en una sede cerrada).
                            val destino = ResolvedorSede.resolver(
                                ResolvedorSede.Entrada(
                                    sedeAsignadaId = sedeAsignadaFicha,
                                    esDueno = _esDueno.value,
                                    planPermiteMultiSede = _planPermiteMultiSede.value,
                                    planLeido = true,
                                    sedesActivas = list.filter { it.activa }.map {
                                        ResolvedorSede.SedeViva(it.id, it.nombre, it.esPrincipal)
                                    },
                                    sedesLeidas = true,
                                    ultimaSedeNubeId = "",
                                    sedesInactivas = list.filter { !it.activa }.map {
                                        ResolvedorSede.SedeViva(it.id, it.nombre, it.esPrincipal)
                                    }
                                )
                            )
                            // Mantenimiento y cierre usan cada uno su título y mensaje
                            // (viven en el resolvedor, F1): la pausa temporal se frena
                            // con calma, sin tono de cierre definitivo.
                            when (destino) {
                                is ResolvedorSede.Destino.SedeEnMantenimiento ->
                                    _sesionRevocada.value = BloqueoSesion(destino.titulo, destino.mensaje)
                                is ResolvedorSede.Destino.SedeCerrada ->
                                    _sesionRevocada.value = BloqueoSesion(destino.titulo, destino.mensaje)
                                else -> { /* Su sede sigue viva: sin bloqueo. */ }
                            }
                        } else if (sedeActual.isNotBlank() && sedeActual != "todas") {
                            // Itinerante: su sede actual murió. Se lo mueve solo a
                            // la principal con la MISMA regla que el login
                            // (ResolvedorSede): si solo se le avisara, seguiría
                            // cobrando sobre la sede apagada.
                            val sedeSigueViva = list.filter { it.activa }.any { it.id == sedeActual }
                            if (!sedeSigueViva) {
                                val destino = ResolvedorSede.resolver(
                                    ResolvedorSede.Entrada(
                                        sedeAsignadaId = sedeAsignadaFicha,
                                        esDueno = _esDueno.value,
                                        planPermiteMultiSede = _planPermiteMultiSede.value,
                                        planLeido = true,
                                        sedesActivas = list.filter { it.activa }.map {
                                            ResolvedorSede.SedeViva(it.id, it.nombre, it.esPrincipal)
                                        },
                                        sedesLeidas = true,
                                        ultimaSedeNubeId = sedeActual,
                                        nombreUltimaSedeCerrada = list.firstOrNull { it.id == sedeActual }?.nombre.orEmpty()
                                    )
                                )
                                val entrar = destino as? ResolvedorSede.Destino.Entrar
                                if (entrar != null) {
                                    // El origen se captura ANTES de mover: cambiarSucursalActiva
                                    // sobrescribe _sucursalNombre con el destino, y si la sede fue
                                    // borrada ya no está en la lista (sin esto el diálogo diría
                                    // "Sede Principal fue cerrada... operando en Sede Principal").
                                    val origen = nombreOrigenCambioSede(
                                        list.firstOrNull { it.id == sedeActual }?.nombre,
                                        _sucursalNombre.value
                                    )
                                    val enMantenimiento = list.any { it.id == sedeActual && !it.activa }
                                    cambiarSucursalActiva(entrar.sucursalId, entrar.sucursalNombre)
                                    if (_sucursalIdEfectiva.value == entrar.sucursalId) {
                                        // Ya está en la sede nueva: se le confirma con un diálogo
                                        // Origen → Destino que espera su "Entendido", diciendo si
                                        // su sede anterior entró en pausa o fue cerrada.
                                        mostrarAvisoCambioSede(
                                            AvisoCambioSede.porSedeCaida(origen, entrar.sucursalNombre, enMantenimiento)
                                        )
                                    }
                                    // Si no se movió, cambiarSucursalActiva ya dejó su motivo.
                                } else {
                                    _notificacionFlotante.value =
                                        "Tu sede dejó de estar disponible. Elegí otra sede desde " +
                                        "el menú o avisá a la administración."
                                }
                            }
                        }
                    }
            }
        }
    }

    private fun aplicarFarmacia(farmacia: FarmaciaSesion) {
        _nombreFarmacia.value = farmacia.nombreFarmacia
        SessionManager.farmaciaNombre = farmacia.nombreFarmacia
        SessionManager.farmaciaRuc = farmacia.ruc
        _estadoComercial.value = farmacia.estadoComercial

        try {
            val paisVivo = farmacia.paisIso
            if (paisVivo != null && paisVivo != SessionManager.paisIso) {
                SessionManager.paisIso = paisVivo
            }

            val (monedaIsoCat, simboloCat) = CatalogoPaises.monedaDe(paisVivo ?: SessionManager.paisIso)

            val codigoVivo = farmacia.monedaCodigo ?: monedaIsoCat
            val simboloVivo = farmacia.monedaSimbolo ?: simboloCat

            if (codigoVivo != SessionManager.monedaCodigo ||
                simboloVivo != SessionManager.monedaSimbolo) {
                SessionManager.monedaCodigo = codigoVivo
                SessionManager.monedaSimbolo = simboloVivo
            }

            val impCodVivo = farmacia.impuestoCodigo
            val impTasaViva = farmacia.impuestoTasa
            if (impCodVivo != null && impTasaViva != null && impTasaViva >= 0) {
                SessionManager.guardarPaisFiscal(
                    iso = paisVivo ?: SessionManager.paisIso,
                    version = farmacia.paisVersion,
                    impCodigo = impCodVivo,
                    impTasa = impTasaViva,
                    impIncluido = farmacia.impuestoIncluido
                )
            }

            viewModelScope.launch {
                try {
                    val isoPub = paisVivo ?: SessionManager.paisIso
                    val pub = PaisNacionalRepository().obtenerPais(isoPub)
                    ConfigNacional.actualizar(pub, confirmadaAusencia = (pub == null))
                    val zonaPub = pub?.zonaHorariaId?.trim().orEmpty()
                    if (zonaPub.isNotBlank()) {
                        SessionManager.zonaHorariaId = zonaPub
                    }
                } catch (_: Exception) { }
            }
        } catch (_: Exception) {}

        _featureOverrides.value = farmacia.featureOverrides
        _isLoading.value = false
        timeoutJob?.cancel()
    }

    private fun registrarActividadInicial(clienteId: String, uid: String) {
        if (clienteId.isBlank() || actividadInicialRegistrada) return
        actividadInicialRegistrada = true

        viewModelScope.launch(Dispatchers.IO) {
            repository.registrarActividadInicial(clienteId, uid, _sucursalIdEfectiva.value)
        }
    }

    fun registrarCierreSesionUsuario() {
        val uid = auth.currentUser?.uid ?: return
        repository.registrarCierreSesion(uid)
    }

    override fun onCleared() {
        super.onCleared()
        timeoutJob?.cancel()
        auth.currentUser?.uid?.let { PresenciaSesion.marcarDesconectado(it) }
        escuchaUsuarioJob?.cancel()
        escuchaFarmaciaJob?.cancel()
        escuchaSucursalesJob?.cancel()
    }
}
