package com.app.administradorfarmadon.suscripcion.reportepago.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.suscripcion.nucleo.ValidadorPropiedadComprobante
import com.app.administradorfarmadon.suscripcion.reportepago.datos.SolicitudPagoRepository
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.ReportarPagoComando
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.ResumenPlanPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SolicitudPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SubsanarPagoComando
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Estado inmutable y reactivo para la pantalla de reporte de pago (SSOT).
 * Todas las derivaciones de negocio viven aquí como propiedades puras.
 */
data class ReportarPagoUiState(
    // Datos en tiempo real de Firestore
    val canalesPago: BrixoCanalesPagoInfo = BrixoCanalesPagoInfo(),
    val planInfo: ResumenPlanPago = ResumenPlanPago(),
    val ultimaSolicitud: SolicitudPago? = null,
    val estadoSolicitudVerificado: Boolean = false,

    // Errores de carga de datos
    val errorCanales: String? = null,
    val errorPlan: String? = null,
    val errorSolicitud: String? = null,

    // Formulario de usuario
    val bancoSeleccionado: String = "",
    val numeroOperacion: String = "",
    val notaAclaratoria: String = "",

    // Estados de procesamiento
    val isLoading: Boolean = false,
    val errorMensaje: String? = null,
    // Cada envío fallido suma uno: aunque el texto del error se repita, la
    // pantalla distingue el intento nuevo y vuelve arriba a mostrarlo.
    val intentosFallidosEnvio: Int = 0,
    val confirmacionRecienteEnvio: Boolean = false,
    // El envío salió bien y el cuadro debe cerrarse solo: la persona no tiene que tocar
    // nada más para salir de algo que ya terminó.
    val listoParaCerrar: Boolean = false,
    // BRIXO aprobó la constancia mientras se miraba: el cuadro celebra una vez
    // en vez de mostrar el formulario como si hubiera que enviar de nuevo.
    val mostrarExitoAprobacion: Boolean = false,
    // Constancia que el cuadro ya celebró: sobrevive al ENTENDIDO para que el
    // aviso flotante gemelo se silencie y la persona festeje una sola vez.
    val aprobacionCelebradaId: String = ""
) {
    val errorCargaDatos: String?
        get() = errorCanales ?: errorPlan ?: errorSolicitud

    val estadoActual: String
        get() = ultimaSolicitud?.estado?.uppercase() ?: ""

    val estaObservada: Boolean
        get() = ultimaSolicitud?.estaObservada == true

    val esPendiente: Boolean
        get() = ultimaSolicitud?.esPendiente == true

    val esSubsanada: Boolean
        get() = ultimaSolicitud?.esSubsanada == true

    val esEnRevision: Boolean
        get() = ultimaSolicitud?.esEnRevision == true

    val bancosDisponibles: List<String>
        get() = canalesPago.metodosActivos
            .map { it.bancoNombre.trim() }
            .filter { it.isNotBlank() }
            .distinct()

    val hayBancosPublicados: Boolean
        get() = bancosDisponibles.isNotEmpty()

    val precioCalculado: Double
        get() = (planInfo.precioProximaRenovacion ?: planInfo.precioMensual).let {
            if (it > 0.0) it else (ultimaSolicitud?.montoReportado ?: 0.0)
        }
}

/**
 * ViewModel que gobierna el ciclo de reporte de pago a BRIXO.
 * Aisla la UI de Firebase, orquesta escuchas en tiempo real y ejecuta mutaciones canónicas.
 */
class ReportarPagoViewModel @JvmOverloads constructor(
    private val repoSolicitud: SolicitudPagoRepository = SolicitudPagoRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "ReportarPagoVM"
    }

    private val _uiState = MutableStateFlow(ReportarPagoUiState())
    val uiState: StateFlow<ReportarPagoUiState> = _uiState.asStateFlow()

    // Ticket único de ESTE intento de pago. Nace al abrir el diálogo y es estable durante
    // todos los reintentos: así un corte de red o un doble toque reconocen el mismo pago y no
    // crean otro. Al cerrarse el cuadro se renueva (reiniciarAlCerrar), porque el cuadro
    // comparte este cerebro con la pantalla: sin renovación, el pago siguiente reusaría
    // el ticket viejo y no se crearía. Es la defensa contra duplicados.
    private var intentoId: String = java.util.UUID.randomUUID().toString()

    // Id de la constancia observada ya precargada en el formulario. Evita recargar encima
    // de lo que la persona está escribiendo cuando la escucha emite de nuevo.
    private var solicitudPrecargadaId: String = ""

    // Memoria de la celebración: para qué constancia ya se mostró y cuál fue el
    // último estado visto. Así solo se celebra el paso a APROBADA en vivo, nunca
    // una aprobación vieja al abrir la app.
    private var ultimaAprobacionVistaId: String = ""
    private var estadoAnteriorUltima: String? = null

    // Dueña del borrador conservado al cerrar sin enviar. Si al reabrir es otra
    // persona, el borrador se descarta: nadie recibe texto ajeno a medio escribir.
    private var emailBorrador: String = ""

    private var escuchaJob: Job? = null

    init {
        iniciarEscuchas()
    }

    fun recargarDatos() {
        iniciarEscuchas()
    }

    /**
     * Desmontaje total al cerrar sesión: cancela la escucha de canales y
     * solicitud, devuelve el estado a su valor inicial y renueva el ticket
     * de intento. Nada del pago de la cuenta que se fue sobrevive al
     * siguiente ingreso en la misma tablet.
     */
    fun alCerrarSesion() {
        escuchaJob?.cancel()
        escuchaJob = null
        intentoId = java.util.UUID.randomUUID().toString()
        solicitudPrecargadaId = ""
        ultimaAprobacionVistaId = ""
        estadoAnteriorUltima = null
        emailBorrador = ""
        _uiState.value = ReportarPagoUiState()
    }

    private fun iniciarEscuchas() {
        escuchaJob?.cancel()
        _uiState.update {
            it.copy(
                errorCanales = null,
                errorPlan = null,
                errorSolicitud = null,
                estadoSolicitudVerificado = false
            )
        }

        escuchaJob = viewModelScope.launch {
            val clienteId = SessionManager.clienteIdGarantizado

            launch {
                repoSolicitud.observarCanalesPagoBrixo()
                    .catch { e ->
                        Log.e(TAG, "No se pudieron cargar canales de pago: ${e.message}", e)
                        _uiState.update {
                            it.copy(
                                errorCanales = "No pudimos cargar las cuentas de BRIXO.",
                                canalesPago = BrixoCanalesPagoInfo()
                            )
                        }
                    }
                    .collect { canales ->
                        _uiState.update { actual ->
                            // Si BRIXO publica una sola cuenta, no tiene sentido
                            // obligar a elegir: se deja seleccionada y visible.
                            val bancoUnico = canales.metodosActivos
                                .singleOrNull()
                                ?.bancoNombre
                                .orEmpty()
                            actual.copy(
                                canalesPago = canales,
                                errorCanales = null,
                                bancoSeleccionado = if (
                                    actual.bancoSeleccionado.isBlank() &&
                                    bancoUnico.isNotBlank()
                                ) {
                                    bancoUnico
                                } else {
                                    actual.bancoSeleccionado
                                }
                            )
                        }
                    }
            }

            launch {
                repoSolicitud.observarResumenPlan(clienteId)
                    .catch { e ->
                        Log.e(TAG, "No se pudo cargar plan de la farmacia: ${e.message}", e)
                        _uiState.update {
                            it.copy(
                                errorPlan = "No pudimos cargar los datos de tu plan.",
                                planInfo = ResumenPlanPago()
                            )
                        }
                    }
                    .collect { plan ->
                        _uiState.update {
                            it.copy(
                                planInfo = plan,
                                errorPlan = null
                            )
                        }
                    }
            }

            launch {
                repoSolicitud.observarUltimaSolicitud(clienteId)
                    .catch { e ->
                        Log.e(TAG, "No se pudo cargar última solicitud: ${e.message}", e)
                        _uiState.update {
                            it.copy(
                                errorSolicitud = "No pudimos verificar tu último comprobante.",
                                estadoSolicitudVerificado = true
                            )
                        }
                    }
                    .collect { solicitud ->
                        // Ticket jubilado: si la constancia de ESTE ticket ya quedó aprobada, el
                        // ciclo cerró y el próximo reporte necesita ticket nuevo. Sin esto, el pago
                        // siguiente reusaría el ticket viejo y no se crearía.
                        if (solicitud != null && solicitud.esAprobada && solicitud.id == intentoId) {
                            intentoId = java.util.UUID.randomUUID().toString()
                        }
                        // Celebración única al aprobarse en vivo: solo si se VIO el paso a
                        // aprobada (había un estado anterior distinto). Una aprobada vieja al
                        // abrir la app se marca en silencio y no celebra.
                        // Si la constancia celebrada dejó de estar aprobada (BRIXO la
                        // observó de nuevo), se olvida: una próxima aprobación es un
                        // hecho nuevo y merece celebrarse en contexto otra vez.
                        if (solicitud != null && !solicitud.esAprobada && solicitud.id == ultimaAprobacionVistaId) {
                            ultimaAprobacionVistaId = ""
                        }
                        val estadoAhora = solicitud?.estado?.uppercase()
                        if (solicitud != null && solicitud.esAprobada && solicitud.id != ultimaAprobacionVistaId &&
                            esSubidoPorMi(solicitud.reportadoPorEmail)
                        ) {
                            ultimaAprobacionVistaId = solicitud.id
                            if (estadoAnteriorUltima != null && estadoAnteriorUltima != estadoAhora) {
                                _uiState.update { it.copy(mostrarExitoAprobacion = true, aprobacionCelebradaId = solicitud.id) }
                            }
                        }
                        estadoAnteriorUltima = estadoAhora
                        _uiState.update { actual ->
                            // Corrección observada: se precargan banco, número y nota enviados para
                            // que la persona CORRIJA sobre lo suyo en vez de reescribir a ciegas.
                            // Solo una vez por constancia y solo en campos vacíos: jamás se pisa
                            // lo que ya escribió.
                            var nuevoBanco = actual.bancoSeleccionado
                            var nuevaOp = actual.numeroOperacion
                            var nuevaNota = actual.notaAclaratoria
                            if (solicitud != null && solicitud.estaObservada && solicitud.id != solicitudPrecargadaId) {
                                solicitudPrecargadaId = solicitud.id
                                if (nuevoBanco.isBlank()) nuevoBanco = solicitud.banco
                                if (nuevaOp.isBlank()) nuevaOp = solicitud.numeroOperacion
                                if (nuevaNota.isBlank()) nuevaNota = solicitud.notaAclaratoriaCliente
                            }
                            actual.copy(
                                ultimaSolicitud = solicitud,
                                estadoSolicitudVerificado = true,
                                errorSolicitud = null,
                                bancoSeleccionado = nuevoBanco,
                                numeroOperacion = nuevaOp,
                                notaAclaratoria = nuevaNota
                            )
                        }
                    }
            }
        }
    }

    /**
     * Precarga el Nº de operación desde un texto compartido de otro banco.
     *
     * Si la persona aún no escribió el número, lo busca en el texto compartido
     * (op, operación, nro o código seguido del valor) y lo deja escrito.
     *
     * @param data texto compartido desde otra aplicación, si lo hay.
     */
    fun inicializarConDataCompartida(data: ComprobanteCompartidoData?) {
        if (data == null) return
        _uiState.update { actual ->
            var nuevaOp = actual.numeroOperacion
            if (nuevaOp.isBlank() && data.textContent.isNotBlank()) {
                val matchOp = Regex(
                    """(?:op|operaci[oó]n|nro|c[oó]digo)[\s:]*([0-9A-Za-z]+)""",
                    RegexOption.IGNORE_CASE
                ).find(data.textContent)
                if (matchOp != null) {
                    nuevaOp = matchOp.groupValues[1]
                }
            }
            actual.copy(numeroOperacion = nuevaOp)
        }
    }

    fun onBancoSeleccionado(banco: String) {
        _uiState.update { it.copy(bancoSeleccionado = banco) }
    }

    fun onNumeroOperacionCambiado(op: String) {
        _uiState.update { it.copy(numeroOperacion = op) }
    }

    fun onNotaAclaratoriaCambiada(nota: String) {
        _uiState.update { it.copy(notaAclaratoria = nota) }
    }

    fun onLimpiarError() {
        _uiState.update { it.copy(errorMensaje = null) }
    }

    /**
     * Limpia el intento al cerrarse el cuadro de reporte.
     *
     * El cuadro comparte este cerebro con la pantalla: sin limpieza, reabrirlo
     * mostraría el envío anterior como listo y el ticket viejo impediría crear
     * el pago siguiente. Se renueva el ticket y se limpian marcas y errores;
     * los datos vivos (cuentas, plan, última constancia) se conservan.
     *
     * El formulario solo se vacía si el ciclo se cerró (se envió o se celebró):
     * si se cierra a la mitad, lo escrito se conserva como borrador y se ata a
     * su dueña para que otra persona no lo reciba al reabrir.
     */
    fun reiniciarAlCerrar() {
        intentoId = java.util.UUID.randomUUID().toString()
        solicitudPrecargadaId = ""
        val estado = _uiState.value
        val cicloCerrado = estado.confirmacionRecienteEnvio || estado.listoParaCerrar ||
            estado.mostrarExitoAprobacion || estado.aprobacionCelebradaId.isNotBlank()
        emailBorrador = repoSolicitud.emailActual()
        _uiState.update {
            it.copy(
                bancoSeleccionado = if (cicloCerrado) "" else it.bancoSeleccionado,
                numeroOperacion = if (cicloCerrado) "" else it.numeroOperacion,
                notaAclaratoria = if (cicloCerrado) "" else it.notaAclaratoria,
                isLoading = false,
                errorMensaje = null,
                intentosFallidosEnvio = 0,
                confirmacionRecienteEnvio = false,
                listoParaCerrar = false,
                mostrarExitoAprobacion = false,
                aprobacionCelebradaId = ""
            )
        }
    }

    /**
     * Prepara el cuadro al abrirse: descarta borradores ajenos.
     *
     * Si quien abre no es la dueña del borrador conservado (cambió la persona
     * en el mismo teléfono), el texto a medio escribir se vacía: nadie recibe
     * lo que otra escribió. La misma persona recupera su borrador intacto.
     */
    fun prepararApertura() {
        val email = repoSolicitud.emailActual()
        if (email != emailBorrador) {
            if (emailBorrador.isNotBlank()) {
                _uiState.update {
                    it.copy(bancoSeleccionado = "", numeroOperacion = "", notaAclaratoria = "")
                }
            }
            emailBorrador = email
        }
    }

    /**
     * Cierra la celebración de aprobación y vuelve al formulario fresco.
     *
     * La persona ya vio que BRIXO aprobó: se apaga la fiesta; la marca de
     * lo celebrado sobrevive para que el aviso gemelo no aparezca después.
     */
    fun onExitoAprobacionVisto() {
        // Al cerrar la fiesta el formulario queda fresco: los valores enviados ya
        // cumplieron su ciclo y no deben parecer un borrador por enviar.
        _uiState.update {
            it.copy(
                mostrarExitoAprobacion = false,
                bancoSeleccionado = "",
                numeroOperacion = "",
                notaAclaratoria = "",
                errorMensaje = null
            )
        }
    }

    /**
     * Dice si un comprobante lo subió quien está en sesión.
     *
     * Usa la regla única del núcleo con el correo de la sesión. Si alguno
     * falta (documentos viejos), responde que no: la celebración solo sale
     * cuando hay certeza de que es tuyo.
     *
     * @param correoDocumento correo guardado en la constancia.
     * @return true solo si coincide con la sesión actual.
     */
    private fun esSubidoPorMi(correoDocumento: String): Boolean {
        return ValidadorPropiedadComprobante.esMio(
            correoDocumento,
            repoSolicitud.emailActual())
    }

    /**
     * Envía la constancia a BRIXO: nuevo pago o corrección de uno observado.
     *
     * Valida el formulario y, si pasa, guarda por la puerta canónica. La única
     * prueba del pago es el Nº de operación; no se adjuntan fotos.
     */
    fun enviarPago() {
        val state = _uiState.value
        val clienteId = SessionManager.clienteIdGarantizado
        val monto = state.precioCalculado
        val ultimaSolicitud = state.ultimaSolicitud
        val estaObservada = state.estaObservada

        val validacion = ValidadorReportePago.validar(
            clienteId = clienteId,
            bancoSeleccionado = state.bancoSeleccionado,
            numeroOperacion = state.numeroOperacion,
            notaAclaratoria = state.notaAclaratoria,
            monto = monto,
            bancosDisponibles = state.bancosDisponibles,
            hayBancosPublicados = state.hayBancosPublicados,
            errorCanales = state.errorCanales,
            solicitudActual = ultimaSolicitud
        )

        if (validacion is ValidacionReporteResult.Invalido) {
            _uiState.update { it.copy(errorMensaje = validacion.motivo, intentosFallidosEnvio = it.intentosFallidosEnvio + 1) }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMensaje = null) }

        viewModelScope.launch {
            val resultado = if (estaObservada && ultimaSolicitud != null && ultimaSolicitud.id.isNotBlank()) {
                val comando = SubsanarPagoComando(
                    solicitudId = ultimaSolicitud.id,
                    clienteId = clienteId,
                    banco = state.bancoSeleccionado,
                    numeroOperacion = state.numeroOperacion,
                    monto = monto,
                    comprobanteUrlActual = ultimaSolicitud.comprobanteUrl,
                    notaAclaratoria = state.notaAclaratoria
                )
                repoSolicitud.subsanarPagoObservado(comando)
            } else {
                val comando = ReportarPagoComando(
                    clienteId = clienteId,
                    banco = state.bancoSeleccionado,
                    numeroOperacion = state.numeroOperacion,
                    monto = monto,
                    notaAclaratoria = state.notaAclaratoria,
                    intentoId = intentoId
                )
                repoSolicitud.reportarNuevoPago(comando)
            }

            resultado
                .onSuccess {
                    // El envío salió bien: en lugar de dejar a la persona frente al mismo
                    // formulario esperando que cierre ella, se avisa "listo, ya está" y el
                    // diálogo se cierra solo. La marca de recién enviado queda para la
                    // despedida breve, no para que el cuadro siga abierto.
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            confirmacionRecienteEnvio = true,
                            listoParaCerrar = true
                        )
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "Error procesando reporte de pago: ${e.message}", e)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorMensaje = mensajeErrorHumano(e),
                            intentosFallidosEnvio = it.intentosFallidosEnvio + 1
                        )
                    }
                }
        }
    }
}

/**
 * Traduce excepciones reales a lenguaje honesto y comprensible para el usuario.
 */
fun mensajeErrorHumano(e: Throwable): String = when {
    e is java.net.UnknownHostException || e is java.io.IOException ->
        "No pudimos conectarnos. Revisa tu internet."
    e is com.google.firebase.FirebaseNetworkException ||
        (e.message?.contains("UNAVAILABLE", ignoreCase = true) == true) ->
        "El servidor no está disponible. Intenta más tarde."
    e.message?.contains("PERMISSION_DENIED", ignoreCase = true) == true ->
        "No tienes permiso para hacer esto. Contacta a BRIXO."
    e.message?.contains("ABORTED", ignoreCase = true) == true ->
        "La operación fue cancelada porque otro agente actuó primero."
    e.message?.contains("El monto del voucher", ignoreCase = true) == true ->
        e.message ?: "El monto del voucher no es válido."
    e.message?.contains("VENTANA", ignoreCase = true) == true ||
        e.message?.contains("CONSTANCIA", ignoreCase = true) == true ||
        e.message?.contains("CONTRATO", ignoreCase = true) == true ||
        e.message?.contains("CLIENTE_SUSPENDIDO", ignoreCase = true) == true ||
        e.message?.contains("SINCRONIZACION_PENDIENTE", ignoreCase = true) == true ->
        e.message?.split(":", limit = 2)?.getOrNull(1)?.trim()?.ifBlank { null }
            ?: (e.message ?: "No se pudo completar.")
    e.message?.isNotBlank() == true -> e.message!!
    else -> "No se pudo completar: ${e.javaClass.simpleName}"
}
