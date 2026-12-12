package com.app.administradorfarmadon.soporte.logica

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.soporte.datos.SoporteRepository
import com.app.administradorfarmadon.soporte.modelo.CanalesSoporteOficial
import com.app.administradorfarmadon.soporte.modelo.CitaRespuestaSoporte
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import com.app.administradorfarmadon.soporte.modelo.PosicionChatGuardada
import com.app.administradorfarmadon.soporte.modelo.SoporteImagenCodec
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import com.app.administradorfarmadon.soporte.modelo.SoporteTipoMensaje
import com.google.firebase.auth.FirebaseAuth
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class DiagnosticoServicio(
    val nombre: String,
    val estadoOk: Boolean,
    val detalle: String
)

data class SoporteUiState(
    val tickets: List<SoporteTicket> = emptyList(),
    val cargando: Boolean = true,
    val ticketSeleccionado: SoporteTicket? = null,
    /** Mensajes nuevos (subcolección) del caso seleccionado, en vivo. */
    val mensajesEnVivo: List<MensajeSoporte> = emptyList(),
    /** Enviados que aún no confirma el servidor (Enviando…/error con reintento). */
    val mensajesOptimistas: List<MensajeSoporte> = emptyList(),
    /** Primera foto del servidor ya llegó: antes, nada a medias. */
    val mensajesListos: Boolean = false,
    val mostrarModalNuevoTicket: Boolean = false,
    val creandoTicket: Boolean = false,
    val canalesOficiales: CanalesSoporteOficial = CanalesSoporteOficial(),
    val diagnosticos: List<DiagnosticoServicio> = emptyList(),
    val mensajeExito: String? = null,
    val error: String? = null,
    val hayInternet: Boolean = true,
    /** El caso abierto dejó de existir: se dice, no se esconde. */
    val casoNoDisponible: Boolean = false,
    /** Marca de tiempo del último reporte bien enviado (cierra su diálogo). */
    val ultimoReporteOkMs: Long = 0L,
    /** Borradores por caso para no perder lo escrito al cambiar de módulo. */
    val borradores: Map<String, String> = emptyMap(),
    val citasPorTicket: Map<String, CitaRespuestaSoporte> = emptyMap(),
    /** Caso abierto detectado en la misma categoría para evitar duplicados. */
    val ticketDuplicadoExistente: SoporteTicket? = null,
    val categoriaPendienteConfirmacion: String = "",
    val descripcionPendienteConfirmacion: String = "",
    /** Conserva visible el caso recién resuelto en la burbuja hasta que la persona lo cierre. */
    val casoRecienteCerradoBurbujaId: String? = null
) {
    val totalNoLeidos: Int
        get() = tickets.sumOf { it.mensajesSinLeerFarmacia }

    val cantidadEnColaRed: Int
        get() = mensajesOptimistas.count { it.estadoLectura == "EN_COLA" || it.estadoLectura == "ENVIANDO" }

    val casoActivoParaBurbuja: SoporteTicket?
        get() = ticketSeleccionado?.takeIf { it.puedeEscribir || it.id == casoRecienteCerradoBurbujaId }
            ?: tickets.firstOrNull { it.puedeEscribir }
            ?: casoRecienteCerradoBurbujaId?.let { id -> tickets.firstOrNull { it.id == id } }

    val borradorActivo: String
        get() = ticketSeleccionado?.id?.let { borradores[it] }.orEmpty()

    val citandoActivo: CitaRespuestaSoporte?
        get() = ticketSeleccionado?.id?.let { citasPorTicket[it] }
    /** Historial oficial: legacy + vivo + optimistas del caso actual, sin duplicados, ordenado. */
    val mensajesCombinados: List<MensajeSoporte>
        get() {
            val ticket = ticketSeleccionado
                ?: return com.app.administradorfarmadon.soporte.modelo.combinarHistorialSoporte(
                    emptyList(), mensajesEnVivo, "", 0L, emptyList()
                )
            val optimistasCaso = mensajesOptimistas.filter { it.conversationId == ticket.id }
            return com.app.administradorfarmadon.soporte.modelo.combinarHistorialSoporte(
                ticket.obtenerTodosLosMensajes(), mensajesEnVivo,
                ticket.descripcion, ticket.fechaMs, optimistasCaso
            )
        }
}

class SoporteViewModel @JvmOverloads constructor(
    private val soporteRepository: SoporteRepository = SoporteRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "SoporteViewModel"
    }

    private val _uiState = MutableStateFlow(SoporteUiState())
    val uiState: StateFlow<SoporteUiState> = _uiState.asStateFlow()

    private var observadorMensajesJob: Job? = null
    private var observadorTicketsJob: Job? = null
    private var observadorRedJob: Job? = null
    private var escrituraTimeoutJob: Job? = null
    private val colaMutex = Mutex()
    private val contadorSecuencia = AtomicLong(0L)
    private var ultimoTsOrdenadoMs: Long = 0L
    private var ultimoAvisoEscrituraMs: Long = 0L
    /** Origen para "nueva solicitud relacionada": jamás reabre la cerrada. */
    private var origenRelacionadoId: String? = null
    // Anti doble-toque: mismo texto dos veces seguidas se ignora.
    private var ultimoEnvioTexto: String? = null
    private var ultimoEnvioMs: Long = 0L
    private var seleccionInicialHecha: Boolean = false
    private var sesionVinculada: Pair<String, String>? = null
    private val cacheMensajesPorTicket = mutableMapOf<String, List<MensajeSoporte>>()
    private val posicionesChat = mutableMapOf<String, PosicionChatGuardada>()
    private var prefsScroll: android.content.SharedPreferences? = null

    private fun clavePersistenteScroll(ticketId: String): String {
        val fId = SessionManager.clienteIdGarantizado.ifBlank { "default" }
        return "${fId}_$ticketId"
    }

    fun guardarPosicionChat(ticketId: String, pos: PosicionChatGuardada) {
        if (ticketId.isBlank()) return
        posicionesChat[ticketId] = pos
        val clave = clavePersistenteScroll(ticketId)
        val raw = "${pos.itemIndex}|${pos.itemScrollOffset}|${pos.estabaAlFinal}|${pos.anchorKey.orEmpty()}"
        prefsScroll?.edit()?.putString(clave, raw)?.apply()
    }

    fun obtenerPosicionChat(ticketId: String): PosicionChatGuardada? {
        if (ticketId.isBlank()) return null
        posicionesChat[ticketId]?.let { return it }
        val raw = prefsScroll?.getString(clavePersistenteScroll(ticketId), null) ?: return null
        val partes = raw.split("|", limit = 4)
        if (partes.size < 3) return null
        val parsed = PosicionChatGuardada(
            itemIndex = partes[0].toIntOrNull() ?: 0,
            itemScrollOffset = partes[1].toIntOrNull() ?: 0,
            estabaAlFinal = partes[2].toBooleanStrictOrNull() ?: true,
            anchorKey = partes.getOrNull(3)?.takeIf { it.isNotBlank() }
        )
        posicionesChat[ticketId] = parsed
        return parsed
    }

    fun citarMensaje(mensaje: MensajeSoporte) {
        val ticket = _uiState.value.ticketSeleccionado ?: return
        if (mensaje.esSistema) return
        val textoCita = mensaje.texto.trim().ifBlank {
            if (mensaje.archivoUrl.isNotBlank() || mensaje.archivoNombre.isNotBlank()) "Imagen adjunta" else ""
        }.take(280)
        if (textoCita.isBlank()) return
        val autor = if (mensaje.esDeFarmacia) "Tú"
        else mensaje.autorNombre.ifBlank { ticket.responsableAgenteNombre.ifBlank { "Soporte BRIXO" } }
        val cita = CitaRespuestaSoporte(
            messageId = mensaje.clientMessageId.ifBlank { mensaje.id },
            autorNombre = autor,
            texto = textoCita,
            emisor = mensaje.emisor
        )
        _uiState.update { st ->
            st.copy(citasPorTicket = st.citasPorTicket + (ticket.id to cita))
        }
    }

    fun cancelarCita() {
        val tId = _uiState.value.ticketSeleccionado?.id ?: return
        _uiState.update { st ->
            st.copy(citasPorTicket = st.citasPorTicket - tId)
        }
    }

    init {
        cargarCanalesOficiales()
        val authUid = runCatching { FirebaseAuth.getInstance().currentUser?.uid.orEmpty() }.getOrDefault("")
        val farmaciaId = SessionManager.clienteIdGarantizado
        if (authUid.isNotBlank() && farmaciaId.isNotBlank()) {
            sincronizarContextoSesion(authUid, farmaciaId)
        } else {
            ejecutarDiagnostico()
        }
    }

    /**
     * Sincroniza la escucha en vivo de Soporte con la sesión autenticada actual.
     *
     * Evita que al cerrar sesión y volver a entrar la pantalla reutilice un
     * listener muerto de la sesión anterior o muestre tickets vacíos antes de
     * que [SessionManager] termine de restaurar `clienteIdGarantizado`.
     */
    fun sincronizarContextoSesion(authUid: String, farmaciaId: String) {
        val uidLimpio = authUid.trim()
        val fIdLimpio = farmaciaId.trim()
        if (uidLimpio.isBlank() || fIdLimpio.isBlank()) return
        val nuevoContexto = uidLimpio to fIdLimpio
        if (sesionVinculada == nuevoContexto && observadorTicketsJob?.isActive == true) {
            return
        }
        val cambioDeContexto = sesionVinculada != null && sesionVinculada != nuevoContexto
        sesionVinculada = nuevoContexto
        observadorMensajesJob?.cancel()
        if (cambioDeContexto) {
            origenRelacionadoId = null
            ultimoEnvioTexto = null
            seleccionInicialHecha = false
            cacheMensajesPorTicket.clear()
            posicionesChat.clear()
            _uiState.value = SoporteUiState(
                cargando = true,
                hayInternet = _uiState.value.hayInternet,
                canalesOficiales = _uiState.value.canalesOficiales
            )
        }
        iniciarObservadorTickets(fIdLimpio)
        cargarCanalesOficiales()
        ejecutarDiagnostico()
    }

    /**
     * Detiene listeners activos y limpia memoria efímera al cerrar sesión (R1/R8).
     */
    fun alCerrarSesion() {
        observadorTicketsJob?.cancel()
        observadorTicketsJob = null
        observadorMensajesJob?.cancel()
        observadorMensajesJob = null
        observadorRedJob?.cancel()
        observadorRedJob = null
        escrituraTimeoutJob?.cancel()
        escrituraTimeoutJob = null
        sesionVinculada = null
        origenRelacionadoId = null
        ultimoEnvioTexto = null
        seleccionInicialHecha = false
        cacheMensajesPorTicket.clear()
        posicionesChat.clear()
        _uiState.value = SoporteUiState(cargando = true)
    }

    /**
     * Conecta el monitor real de conectividad una única vez para drenar la cola FIFO
     * automáticamente apenas regrese el internet, en orden estricto 1º -> último.
     */
    private var appContext: Context? = null
    private var noLeidosPreviosPorTicket: Map<String, Int>? = null

    fun vincularObservadorRed(context: Context) {
        if (appContext == null) {
            appContext = context.applicationContext
        }
        if (prefsScroll == null) {
            prefsScroll = context.applicationContext.getSharedPreferences(
                "farmadon_soporte_scroll",
                Context.MODE_PRIVATE
            )
        }
        ObservadorRedSoporte.iniciar(context)
        if (observadorRedJob != null) return
        observadorRedJob = viewModelScope.launch {
            var estadoPrevio: Boolean? = null
            ObservadorRedSoporte.hayInternet.collect { conectado ->
                val reconectado = estadoPrevio == false && conectado
                estadoPrevio = conectado
                _uiState.update { st ->
                    val errorRedLimpiado = if (conectado && st.error?.contains("conexión", ignoreCase = true) == true) null else st.error
                    st.copy(hayInternet = conectado, error = errorRedLimpiado)
                }
                if (conectado && (reconectado || _uiState.value.mensajesOptimistas.any { it.estadoLectura == "EN_COLA" })) {
                    drenarColaFifo()
                }
            }
        }
    }

    private fun iniciarObservadorTickets(farmaciaIdExplicito: String = "") {
        // Un solo dueño: reintentar nunca duplica escuchas.
        observadorTicketsJob?.cancel()
        observadorTicketsJob = viewModelScope.launch {
            _uiState.update { it.copy(cargando = true, error = null) }
            soporteRepository.observarTickets(farmaciaIdExplicito)
                .catch { err ->
                    Log.e(TAG, "Error escuchando tickets: ${err.message}", err)
                    _uiState.update { it.copy(cargando = false, error = err.message ?: "No se pudieron cargar tus solicitudes. Revisa tu conexión.") }
                }
                .collect { lista ->
                    // Orden estricto: Más reciente primero (Hora Servidor)
                    val listaOrdenada = lista.sortedByDescending { maxOf(it.actualizadoMs, it.fechaMs) }
                    val previos = noLeidosPreviosPorTicket
                    if (previos != null) {
                        val ticketConNuevo = listaOrdenada.firstOrNull { t ->
                            t.puedeEscribir && t.mensajesSinLeerFarmacia > (previos[t.id] ?: 0)
                        }
                        val ctx = appContext
                        if (ticketConNuevo != null &&
                            ctx != null &&
                            !com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor.estaEnPrimerPlano
                        ) {
                            val totalSinLeer = listaOrdenada.sumOf { it.mensajesSinLeerFarmacia }
                            SoporteNotificadorSistema.mostrarEnSegundoPlano(
                                context = ctx,
                                ticket = ticketConNuevo,
                                totalNoLeidos = totalSinLeer
                            )
                        }
                    }
                    noLeidosPreviosPorTicket = listaOrdenada.associate { it.id to it.mensajesSinLeerFarmacia }
                    _uiState.update { estado ->
                        val selPrevia = estado.ticketSeleccionado
                        val selActualizada = selPrevia?.let { sel ->
                            listaOrdenada.firstOrNull { it.id == sel.id }
                        }
                        val previoBurbuja = estado.casoActivoParaBurbuja
                        val actualizadoBurbuja = previoBurbuja?.let { b ->
                            listaOrdenada.firstOrNull { it.id == b.id }
                        }
                        val cerradoRecienteId = when {
                            previoBurbuja != null && previoBurbuja.puedeEscribir &&
                                actualizadoBurbuja != null && !actualizadoBurbuja.puedeEscribir -> actualizadoBurbuja.id
                            else -> estado.casoRecienteCerradoBurbujaId?.takeIf { id ->
                                listaOrdenada.any { it.id == id }
                            }
                        }
                        // Al entrar no se abre ningún chat solo: la persona elige.
                        // El servidor actualiza datos pero jamás mueve la pantalla.
                        // El caso abierto ya no existe: se avisa con salida, no se esconde.
                        val desaparecio = selPrevia != null && selActualizada == null &&
                            !estado.cargando && estado.ticketSeleccionado != null
                        val citasLimpias = if (selActualizada != null && !selActualizada.puedeEscribir) {
                            estado.citasPorTicket - selActualizada.id
                        } else estado.citasPorTicket
                        estado.copy(
                            tickets = listaOrdenada,
                            cargando = false,
                            ticketSeleccionado = selActualizada,
                            citasPorTicket = citasLimpias,
                            casoRecienteCerradoBurbujaId = cerradoRecienteId,
                            mensajesEnVivo = if (desaparecio) emptyList() else estado.mensajesEnVivo,
                            mensajesOptimistas = if (desaparecio) emptyList() else estado.mensajesOptimistas,
                            casoNoDisponible = desaparecio
                        )
                    }
                }
        }
    }

    /** Reintento manual cuando la bandeja falló (el error explica y guía). */
    fun reintentarCarga() {
        iniciarObservadorTickets(sesionVinculada?.second.orEmpty())
    }

    /** Vuelve a suscribir el chat abierto (si tardó o vino vacío, sin cerrar nada). */
    fun recargarChatAbierto() {
        observarMensajesDelSeleccionado(_uiState.value.ticketSeleccionado?.id)
    }

    private fun cargarCanalesOficiales() {
        viewModelScope.launch {
            val canales = soporteRepository.obtenerCanalesOficiales()
            _uiState.update { it.copy(canalesOficiales = canales) }
        }
    }

    /**
     * Solo datos reales de la sesión (nada de "conexión en vivo" inventada:
     * la frescura la da cada listener con su propio estado carga/error).
     */
    fun ejecutarDiagnostico() {
        val lista = listOf(
            DiagnosticoServicio(
                nombre = "Sesión de farmacia",
                estadoOk = SessionManager.clienteIdGarantizado.isNotBlank(),
                detalle = if (SessionManager.clienteIdGarantizado.isNotBlank()) {
                    "Rol: ${SessionManager.rol.ifBlank { "Operador" }} · ${SessionManager.nombreUsuario.ifBlank { "Usuario" }}"
                } else {
                    "Sin sesión activa. Vuelve a ingresar."
                }
            ),
            DiagnosticoServicio(
                nombre = "Sede operativa",
                estadoOk = SessionManager.sucursalIdEfectiva.isNotBlank(),
                detalle = SessionManager.sucursalNombre.ifBlank { SessionManager.sucursalIdEfectiva.ifBlank { "Sin sede" } }
            )
        )
        _uiState.update { it.copy(diagnosticos = lista) }
    }

    fun descartarCasoBurbuja() {
        _uiState.update { it.copy(casoRecienteCerradoBurbujaId = null) }
    }

    fun seleccionarTicket(ticket: SoporteTicket?) {
        if (ticket != null && _uiState.value.ticketSeleccionado?.id == ticket.id && observadorMensajesJob?.isActive == true) {
            return
        }
        observadorMensajesJob?.cancel()
        val cacheados = ticket?.id?.let { cacheMensajesPorTicket[it] }
        // Conserva en memoria los mensajes optimistas/pendientes de cola FIFO de cada caso.
        _uiState.update {
            it.copy(
                ticketSeleccionado = ticket,
                casoRecienteCerradoBurbujaId = if (ticket?.puedeEscribir == true) null else it.casoRecienteCerradoBurbujaId,
                mensajesEnVivo = cacheados.orEmpty(),
                mensajesListos = cacheados != null,
                casoNoDisponible = false
            )
        }
        observarMensajesDelSeleccionado(ticket?.id)
    }

    /**
     * Marca leído SOLO lo que la persona realmente está viendo (al final del
     * chat). Abierto pero arriba = no leído, como WhatsApp.
     */
    fun marcarLeidoAhora() {
        val sel = _uiState.value.ticketSeleccionado ?: return
        if (sel.mensajesSinLeerFarmacia <= 0) return
        viewModelScope.launch { soporteRepository.marcarConversacionLeida(sel.id) }
    }

    /** Nueva solicitud relacionada con una cerrada (no la reabre). */
    fun prepararNuevaConsultaDesde(origenId: String) {
        observadorMensajesJob?.cancel()
        origenRelacionadoId = origenId.ifBlank { null }
        _uiState.update { it.copy(ticketSeleccionado = null, mensajesEnVivo = emptyList(), mensajesOptimistas = emptyList(), mensajesListos = false, error = null) }
    }

    private fun observarMensajesDelSeleccionado(ticketId: String?) {
        observadorMensajesJob?.cancel()
        if (ticketId.isNullOrBlank()) return
        val esperado = ticketId
        observadorMensajesJob = viewModelScope.launch {
            soporteRepository.observarMensajes(esperado, sesionVinculada?.second.orEmpty())
                .catch { err ->
                    Log.e(TAG, "Error escuchando mensajes: ${err.message}", err)
                    // Error también cierra la espera: la pantalla muestra
                    // salida (reintentar), jamás un vacío mentiroso.
                    if (_uiState.value.ticketSeleccionado?.id == esperado) {
                        _uiState.update { it.copy(mensajesListos = true) }
                    }
                }
                .collect { vivos ->
                    // Respuesta tardía de otro chat: jamás pinta la pantalla nueva.
                    if (_uiState.value.ticketSeleccionado?.id != esperado) return@collect
                    // Primera foto del servidor: recién ahí se pinta completo.
                    cacheMensajesPorTicket[esperado] = vivos
                    _uiState.update { it.copy(mensajesEnVivo = vivos, mensajesListos = true) }
                }
        }
    }

    fun abrirModalNuevoTicket() {
        _uiState.update { it.copy(mostrarModalNuevoTicket = true, error = null) }
    }

    fun cerrarModalNuevoTicket() {
        _uiState.update { it.copy(mostrarModalNuevoTicket = false) }
    }

    /**
     * Envío optimista con cola FIFO estricta:
     * - Si hay internet, envía en orden secuencial del 1º al último sin saltos ni duplicados.
     * - Si se cae el internet, queda en `"EN_COLA"` respetando el orden exacto y se drena solo al regresar.
     */
    fun enviarMensajeEnChat(texto: String) {
        val msgLimpio = texto.trim()
        if (msgLimpio.isBlank()) return

        val ticketSel = _uiState.value.ticketSeleccionado
        if (ticketSel != null) {
            if (!ticketSel.puedeEscribir) {
                _uiState.update {
                    it.copy(error = SoporteRepository.ERROR_CONVERSACION_CERRADA)
                }
                return
            }
            val ahora = HoraServidor.ahoraMs()
            if (com.app.administradorfarmadon.soporte.modelo.debeIgnorarDobleEnvio(
                    ultimoEnvioTexto, ultimoEnvioMs, msgLimpio, ahora
                )
            ) return
            ultimoEnvioTexto = msgLimpio
            ultimoEnvioMs = ahora

            val sec = contadorSecuencia.incrementAndGet()
            val fechaMonotonica = siguienteTimestampOrdenado(ahora)
            val clientId = "msg_${fechaMonotonica}_${UUID.randomUUID().toString().take(6)}"
            val cita = _uiState.value.citasPorTicket[ticketSel.id]
            val optimista = MensajeSoporte(
                id = clientId,
                clientMessageId = clientId,
                conversationId = ticketSel.id,
                emisor = "FARMACIA",
                autorNombre = SessionManager.nombreUsuario,
                usuarioEmail = SessionManager.email,
                sucursalId = SessionManager.sucursalIdEfectiva,
                sucursalNombre = SessionManager.sucursalNombre,
                clienteId = SessionManager.clienteIdGarantizado,
                texto = msgLimpio,
                fechaMs = fechaMonotonica,
                secuenciaLocal = sec,
                leido = false,
                estadoLectura = "EN_COLA",
                replyToMessageId = cita?.messageId ?: "",
                replyToAutorNombre = cita?.autorNombre ?: "",
                replyToTexto = cita?.texto ?: "",
                replyToEmisor = cita?.emisor ?: ""
            )
            ultimoAvisoEscrituraMs = 0L
            escrituraTimeoutJob?.cancel()
            _uiState.update { st ->
                st.copy(
                    error = null,
                    citasPorTicket = st.citasPorTicket - ticketSel.id,
                    mensajesOptimistas = st.mensajesOptimistas + optimista
                )
            }
            drenarColaFifo()
        } else {
            // Sin caso abierto no hay dónde escribir: se abre el diálogo único.
            abrirModalNuevoTicket()
        }
    }

    /**
     * Reintenta un mensaje fallido en cola con LA MISMA clave idempotente y mantiene orden FIFO.
     */
    fun reintentarEnvioMensaje(ticketId: String, clientMessageId: String) {
        val sel = _uiState.value.ticketSeleccionado
        if (sel != null && sel.id == ticketId && !sel.puedeEscribir) {
            _uiState.update { it.copy(error = SoporteRepository.ERROR_CONVERSACION_CERRADA) }
            return
        }
        val existe = _uiState.value.mensajesOptimistas.any {
            it.clientMessageId == clientMessageId && it.estadoLectura == "ERROR"
        }
        if (!existe) return
        _uiState.update { st ->
            st.copy(
                error = null,
                mensajesOptimistas = st.mensajesOptimistas.map {
                    if (it.clientMessageId == clientMessageId) it.copy(estadoLectura = "EN_COLA") else it
                }
            )
        }
        drenarColaFifo()
    }

    private fun siguienteTimestampOrdenado(candMs: Long): Long {
        val ultimoCola = _uiState.value.mensajesOptimistas.maxOfOrNull { it.fechaMs } ?: 0L
        val res = maxOf(candMs, ultimoTsOrdenadoMs + 1L, ultimoCola + 1L)
        ultimoTsOrdenadoMs = res
        return res
    }

    private fun drenarColaFifo() {
        viewModelScope.launch {
            colaMutex.withLock {
                while (true) {
                    val pendientes = _uiState.value.mensajesOptimistas
                        .filter { it.estadoLectura == "EN_COLA" || it.estadoLectura == "ENVIANDO" }
                        .sortedWith(compareBy({ it.secuenciaLocal }, { it.fechaMs }))
                    val head = pendientes.firstOrNull() ?: break
                    if (!_uiState.value.hayInternet) {
                        _uiState.update { st ->
                            st.copy(
                                mensajesOptimistas = st.mensajesOptimistas.map {
                                    if (it.estadoLectura == "ENVIANDO") it.copy(estadoLectura = "EN_COLA") else it
                                }
                            )
                        }
                        break
                    }

                    // Alinea la cola restante de manera monotónica para evitar saltos visuales al confirmarse head.
                    val baseEnvio = maxOf(HoraServidor.ahoraMs(), ultimoTsOrdenadoMs + 1L, head.fechaMs)
                    val desplazamiento = (baseEnvio - head.fechaMs).coerceAtLeast(0L)
                    ultimoTsOrdenadoMs = baseEnvio

                    _uiState.update { st ->
                        st.copy(
                            mensajesOptimistas = st.mensajesOptimistas.map { m ->
                                when {
                                    m.clientMessageId == head.clientMessageId ->
                                        m.copy(fechaMs = baseEnvio, estadoLectura = "ENVIANDO")
                                    (m.estadoLectura == "EN_COLA" || m.estadoLectura == "ENVIANDO") &&
                                        m.secuenciaLocal > head.secuenciaLocal && desplazamiento > 0L ->
                                        m.copy(fechaMs = maxOf(m.fechaMs + desplazamiento, baseEnvio + (m.secuenciaLocal - head.secuenciaLocal)))
                                    else -> m
                                }
                            }
                        )
                    }

                    val res = soporteRepository.enviarMensaje(
                        ticketId = head.conversationId,
                        texto = head.texto,
                        clientMessageId = head.clientMessageId,
                        tipo = head.tipo,
                        archivoNombre = head.archivoNombre,
                        archivoTamanoBytes = head.archivoTamanoBytes,
                        archivoMime = head.archivoMime,
                        archivoUrl = head.archivoUrl,
                        fechaOrdenMs = baseEnvio,
                        secuenciaLocal = head.secuenciaLocal,
                        replyToMessageId = head.replyToMessageId,
                        replyToAutorNombre = head.replyToAutorNombre,
                        replyToTexto = head.replyToTexto,
                        replyToEmisor = head.replyToEmisor
                    )

                    if (res.isSuccess) {
                        _uiState.update { st ->
                            st.copy(
                                mensajesOptimistas = st.mensajesOptimistas.filterNot {
                                    it.clientMessageId == head.clientMessageId
                                }
                            )
                        }
                    } else {
                        val err = res.exceptionOrNull()
                        val esRed = !_uiState.value.hayInternet || (err != null && SoporteRepository.esErrorRecuperableDeRed(err))
                        if (esRed) {
                            _uiState.update { st ->
                                st.copy(
                                    mensajesOptimistas = st.mensajesOptimistas.map {
                                        if (it.clientMessageId == head.clientMessageId) it.copy(estadoLectura = "EN_COLA") else it
                                    }
                                )
                            }
                            break
                        } else {
                            _uiState.update { st ->
                                st.copy(
                                    error = err?.message ?: "No se pudo enviar este mensaje.",
                                    mensajesOptimistas = st.mensajesOptimistas.map {
                                        if (it.clientMessageId == head.clientMessageId) it.copy(estadoLectura = "ERROR") else it
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * Nueva solicitud con cero fricción: la persona elige 1 opción y cuenta
     * con sus palabras. El asunto y la prioridad los deduce el sistema;
     * lo técnico (sede, usuario, equipo) viaja solo en segundo plano.
     */
    fun crearSolicitudSimple(categoria: String, descripcion: String, forzarNueva: Boolean = false) {
        val descLimpia = descripcion.trim()
        if (descLimpia.length < 8) {
            _uiState.update { it.copy(error = "Cuéntanos con al menos 8 caracteres qué está pasando.") }
            return
        }
        if (_uiState.value.creandoTicket) return

        if (!forzarNueva && origenRelacionadoId == null) {
            val existente = _uiState.value.tickets.firstOrNull {
                it.puedeEscribir && it.categoria.equals(categoria, ignoreCase = true)
            }
            if (existente != null) {
                _uiState.update {
                    it.copy(
                        mostrarModalNuevoTicket = false,
                        ticketDuplicadoExistente = existente,
                        categoriaPendienteConfirmacion = categoria,
                        descripcionPendienteConfirmacion = descLimpia
                    )
                }
                return
            }
        }

        val titular = generarTitularConversacion(descLimpia)
        val prioridad = if (categoria == "ERROR_TECNICO") "ALTA" else "MEDIA"
        viewModelScope.launch {
            _uiState.update { it.copy(creandoTicket = true, error = null) }
            val clientConversationId = "tk_${UUID.randomUUID().toString().take(8)}"
            val relacionado = origenRelacionadoId
            val res = soporteRepository.crearCasoEstructurado(
                asunto = titular,
                categoria = categoria,
                prioridad = prioridad,
                descripcion = descLimpia,
                relatedConversationId = relacionado ?: "",
                clientConversationId = clientConversationId
            )
            res.onSuccess { ticket ->
                origenRelacionadoId = null
                _uiState.update {
                    val actualizados = (listOf(ticket) + it.tickets.filterNot { x -> x.id == ticket.id })
                        .sortedByDescending { item -> maxOf(item.actualizadoMs, item.fechaMs) }
                    it.copy(
                        creandoTicket = false,
                        mostrarModalNuevoTicket = false,
                        tickets = actualizados,
                        ticketSeleccionado = ticket,
                        mensajesEnVivo = emptyList(),
                        mensajesOptimistas = emptyList(),
                        mensajesListos = true,
                        mensajeExito = "Solicitud recibida. Un agente la atenderá."
                    )
                }
                observarMensajesDelSeleccionado(ticket.id)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        creandoTicket = false,
                        error = err.message ?: "No se pudo enviar tu solicitud. Vuelve a intentarlo."
                    )
                }
            }
        }
    }

    /**
     * Reporta un error real con contexto automático (§8-§10):
     * el personal elige en simple, BrixoPanel recibe lo técnico.
     */
    fun reportarErrorConContexto(
        tipoReporte: String,
        descripcion: String,
        errorCodigo: String = "",
        modulo: String = "",
        pantalla: String = "",
        accion: String = ""
    ) {
        if (_uiState.value.creandoTicket) return
        val descLimpia = descripcion.trim()
        if (descLimpia.length < 8) {
            _uiState.update { it.copy(error = "Describe lo ocurrido con al menos 8 caracteres.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(creandoTicket = true, error = null) }
            // Contexto real del dispositivo (sin inventar versión: se deja vacío
            // si la UI no la aporta; BrixoPanel igual recibe módulo/pantalla/usuario).
            val device = "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}".trim()
            val os = "Android ${android.os.Build.VERSION.RELEASE} (SDK ${android.os.Build.VERSION.SDK_INT})"
            val asunto = if (errorCodigo.isNotBlank()) "Error $errorCodigo en $pantalla" else "Reporte: $tipoReporte"
            val res = soporteRepository.crearCasoEstructurado(
                asunto = asunto.take(140),
                categoria = "ERROR_TECNICO",
                prioridad = "ALTA",
                descripcion = "[$tipoReporte] $descLimpia",
                errorCodigo = errorCodigo,
                errorModulo = modulo.ifBlank { pantalla },
                errorPantalla = pantalla,
                errorAccion = accion,
                appVersion = "",
                deviceInfo = device,
                osVersion = os,
                clientConversationId = "tk_${UUID.randomUUID().toString().take(8)}"
            )
            res.onSuccess { ticket ->
                _uiState.update {
                    val actualizados = (listOf(ticket) + it.tickets.filterNot { x -> x.id == ticket.id })
                        .sortedByDescending { item -> maxOf(item.actualizadoMs, item.fechaMs) }
                    it.copy(
                        creandoTicket = false,
                        mostrarModalNuevoTicket = false,
                        tickets = actualizados,
                        ticketSeleccionado = ticket,
                        mensajesEnVivo = emptyList(),
                        mensajesOptimistas = emptyList(),
                        mensajesListos = true,
                        mensajeExito = "Reporte enviado a soporte con el contexto del error.",
                        ultimoReporteOkMs = HoraServidor.ahoraMs()
                    )
                }
                observarMensajesDelSeleccionado(ticket.id)
            }.onFailure { err ->
                _uiState.update { it.copy(creandoTicket = false, error = err.message ?: "No se pudo enviar el reporte. Tu texto sigue aquí.") }
            }
        }
    }

    fun contactarWhatsApp(context: Context, motivo: String = "Consulta operativa") {
        val wa = _uiState.value.canalesOficiales.whatsapp.trim()
        if (wa.isBlank()) {
            _uiState.update { it.copy(error = "La central aún no publicó un WhatsApp oficial. Escríbenos por el chat de aquí.") }
            return
        }
        val fechaServidor = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(HoraServidor.ahoraMs()))
        val nombreFarmacia = SessionManager.farmaciaNombre.ifBlank { "Mi farmacia" }
        val nombreSede = SessionManager.sucursalNombre.ifBlank { "Principal" }
        val mensaje = "Hola BRIXO Soporte, requiero asistencia para Viora.\n" +
                "• Farmacia: $nombreFarmacia\n" +
                "• Sede: $nombreSede\n" +
                "• Usuario: ${SessionManager.nombreUsuario} (${SessionManager.email})\n" +
                "• Rol: ${SessionManager.rol}\n" +
                "• Motivo: $motivo\n" +
                "• Fecha: $fechaServidor"

        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$wa&text=${Uri.encode(mensaje)}")
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: Exception) {
            contactarEmail(context, motivo)
        }
    }

    fun contactarEmail(context: Context, asunto: String = "Consulta Soporte Viora") {
        val email = _uiState.value.canalesOficiales.email.trim()
        if (email.isBlank()) {
            _uiState.update { it.copy(error = "La central aún no publicó un correo oficial. Escríbenos por el chat de aquí.") }
            return
        }
        val nombreFarmacia = SessionManager.farmaciaNombre.ifBlank { "Mi farmacia" }
        val nombreSede = SessionManager.sucursalNombre.ifBlank { "Principal" }
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:$email")
            putExtra(Intent.EXTRA_SUBJECT, "[$asunto] - $nombreSede")
            putExtra(
                Intent.EXTRA_TEXT,
                "Farmacia: $nombreFarmacia\n" +
                        "Sede: $nombreSede\n" +
                        "Usuario: ${SessionManager.nombreUsuario} (${SessionManager.email})\n" +
                        "Rol: ${SessionManager.rol}\n\n" +
                        "Detalle de la consulta:\n"
            )
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Enviar correo a soporte BRIXO"))
        } catch (_: Exception) {
            _uiState.update { it.copy(error = "No se encontró una app de correo instalada.") }
        }
    }

    /**
     * Abre el marcador telefónico con el número oficial publicado por la central (R11).
     */
    fun llamarCentral(context: Context) {
        val tel = _uiState.value.canalesOficiales.telefonoCentral.trim()
        if (tel.isBlank()) {
            _uiState.update { it.copy(error = "La central aún no publicó un teléfono oficial. Usa el chat o WhatsApp.") }
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$tel"))
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            _uiState.update { it.copy(error = "Este dispositivo no tiene aplicación de llamadas.") }
        }
    }

    /**
     * Compacta la captura en memoria, la previsualiza al instante en el chat y la encola
     * en orden FIFO junto al resto de mensajes para enviarse sin saltos ni duplicados.
     */
    fun enviarCapturaDePantalla(
        bytes: ByteArray,
        pantallaActual: String = "",
        leyendaPersonalizada: String = "",
        esCapturaDePantalla: Boolean = true
    ) {
        val ticket = _uiState.value.ticketSeleccionado ?: return
        if (!ticket.puedeEscribir) return
        viewModelScope.launch {
            val compactados = withContext(Dispatchers.Default) {
                SoporteImagenCodec.compactarParaFirestore(bytes)
            }.getOrElse { err ->
                _uiState.update {
                    it.copy(error = err.message ?: "No se pudo procesar la captura de pantalla.")
                }
                return@launch
            }
            val dataUri = withContext(Dispatchers.Default) {
                SoporteImagenCodec.aDataUriJpeg(compactados)
            }
            val ahora = HoraServidor.ahoraMs()
            val sec = contadorSecuencia.incrementAndGet()
            val fechaMonotonica = siguienteTimestampOrdenado(ahora)
            val prefijoId = if (esCapturaDePantalla) "cap" else "img"
            val capId = "${prefijoId}_${fechaMonotonica}_${UUID.randomUUID().toString().take(6)}"
            val nombreArchivo = if (esCapturaDePantalla) {
                "captura_${fechaMonotonica}.jpg"
            } else {
                "foto_${fechaMonotonica}.jpg"
            }
            val leyenda = if (esCapturaDePantalla) {
                when {
                    leyendaPersonalizada.isNotBlank() -> leyendaPersonalizada.trim()
                    pantallaActual.isNotBlank() -> "Captura de $pantallaActual"
                    else -> "Captura de pantalla"
                }
            } else {
                leyendaPersonalizada.trim()
            }

            val optimista = MensajeSoporte(
                id = capId,
                clientMessageId = capId,
                conversationId = ticket.id,
                emisor = "FARMACIA",
                autorNombre = SessionManager.nombreUsuario,
                usuarioEmail = SessionManager.email,
                sucursalId = SessionManager.sucursalIdEfectiva,
                sucursalNombre = SessionManager.sucursalNombre,
                clienteId = SessionManager.clienteIdGarantizado,
                texto = leyenda,
                tipo = SoporteTipoMensaje.IMAGE,
                archivoNombre = nombreArchivo,
                archivoTamanoBytes = compactados.size.toLong(),
                archivoMime = "image/jpeg",
                archivoUrl = dataUri,
                fechaMs = fechaMonotonica,
                secuenciaLocal = sec,
                leido = false,
                estadoLectura = "EN_COLA"
            )
            _uiState.update { st ->
                st.copy(error = null, mensajesOptimistas = st.mensajesOptimistas + optimista)
            }
            drenarColaFifo()
        }
    }

    fun actualizarBorrador(texto: String) {
        val ticket = _uiState.value.ticketSeleccionado ?: return
        val id = ticket.id
        _uiState.update { st ->
            val nuevos = st.borradores.toMutableMap()
            if (texto.isEmpty()) nuevos.remove(id) else nuevos[id] = texto
            st.copy(borradores = nuevos)
        }
        notificarEscrituraSiAplica(ticket, texto)
    }

    private fun notificarEscrituraSiAplica(ticket: SoporteTicket, texto: String) {
        if (!ticket.puedeEscribir || !_uiState.value.hayInternet) return
        val ahora = HoraServidor.ahoraMs()
        escrituraTimeoutJob?.cancel()
        if (texto.isBlank()) {
            ultimoAvisoEscrituraMs = 0L
            viewModelScope.launch { soporteRepository.reportarEstadoEscrituraFarmacia(ticket.id, false) }
            return
        }
        if (ahora - ultimoAvisoEscrituraMs >= 2500L) {
            ultimoAvisoEscrituraMs = ahora
            viewModelScope.launch { soporteRepository.reportarEstadoEscrituraFarmacia(ticket.id, true) }
        }
        escrituraTimeoutJob = viewModelScope.launch {
            delay(4500L)
            ultimoAvisoEscrituraMs = 0L
            soporteRepository.reportarEstadoEscrituraFarmacia(ticket.id, false)
        }
    }

    fun irACasoExistente() {
        val existente = _uiState.value.ticketDuplicadoExistente
        _uiState.update {
            it.copy(
                ticketDuplicadoExistente = null,
                categoriaPendienteConfirmacion = "",
                descripcionPendienteConfirmacion = ""
            )
        }
        if (existente != null) seleccionarTicket(existente)
    }

    fun confirmarCrearCasoNuevo() {
        val st = _uiState.value
        val cat = st.categoriaPendienteConfirmacion
        val desc = st.descripcionPendienteConfirmacion
        _uiState.update {
            it.copy(
                ticketDuplicadoExistente = null,
                categoriaPendienteConfirmacion = "",
                descripcionPendienteConfirmacion = ""
            )
        }
        if (cat.isNotBlank() && desc.isNotBlank()) {
            crearSolicitudSimple(cat, desc, forzarNueva = true)
        }
    }

    fun cancelarAvisoDuplicado() {
        _uiState.update {
            it.copy(
                ticketDuplicadoExistente = null,
                categoriaPendienteConfirmacion = "",
                descripcionPendienteConfirmacion = ""
            )
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeExito = null, error = null) }
    }

    private fun generarTitularConversacion(texto: String): String {
        val palabras = texto.trim().split("\\s+".toRegex())
        if (palabras.size <= 6) return texto.trim().replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val primerTexto = palabras.take(6).joinToString(" ")
        return primerTexto.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() } + "..."
    }
}
