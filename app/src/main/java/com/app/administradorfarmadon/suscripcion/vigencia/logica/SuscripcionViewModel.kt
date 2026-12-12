package com.app.administradorfarmadon.suscripcion.vigencia.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.compartido.logica.FechasUtils
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.suscripcion.nucleo.ValidadorEstadoBloqueo
import com.app.administradorfarmadon.suscripcion.vigencia.datos.SuscripcionRepository
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.EstadoComercialFarmacia
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.SuscripcionContrato
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Dueño único del estado y las alertas de vigencia de la suscripción (R5, R21, ValidadorEstadoBloqueo).
 * Única fuente del plan, features y bloqueo por vencimiento de contrato.
 *
 * El gate deja operar SOLO cuando la vigencia está confirmada (R21): contrato
 * vencido bloquea, contrato ilegible o sin respuesta de la central bloquea como
 * NO_VERIFICADO con su causa real, y jamás se toma "vigente" por defecto.
 */
class SuscripcionViewModel @JvmOverloads constructor(
    private val repository: SuscripcionRepository = SuscripcionRepository()
) : ViewModel() {

    private val TAG = "SuscripcionViewModel"

    private val _vencida = MutableStateFlow(false)
    val vencida: StateFlow<Boolean> = _vencida.asStateFlow()

    private val _suspendida = MutableStateFlow(false)
    val suspendida: StateFlow<Boolean> = _suspendida.asStateFlow()

    private val _noVerificable = MutableStateFlow<String?>(null)

    /**
     * Causa de "la vigencia no se pudo confirmar" (null = todo confirmado).
     * Con causa, la persona no opera: solo ve el aviso honesto y su salida (R21).
     */
    val noVerificable: StateFlow<String?> = _noVerificable.asStateFlow()

    private val _estadoBloqueo = MutableStateFlow(ValidadorEstadoBloqueo.ESTADO_ACTIVO)
    val estadoBloqueo: StateFlow<String> = _estadoBloqueo.asStateFlow()

    /**
     * ¿Corresponde ofrecer reportar un pago? Espejo de la regla que la puerta
     * de pago exige ([CalculadorSuscripcion.enVentanaPago]): en suspensión o
     * pausa con contrato aún lejos de vencer, ofrecer el botón es mentir,
     * porque el servidor lo rechazaría. Vencido siempre permite.
     */
    private val _puedeReportar = MutableStateFlow(true)
    val puedeReportar: StateFlow<Boolean> = _puedeReportar.asStateFlow()

    private val _motivoBloqueo = MutableStateFlow("")
    val motivoBloqueo: StateFlow<String> = _motivoBloqueo.asStateFlow()

    private val _modalidadPausa = MutableStateFlow("")
    val modalidadPausa: StateFlow<String> = _modalidadPausa.asStateFlow()

    private val _pausadoDesdeTexto = MutableStateFlow("")
    val pausadoDesdeTexto: StateFlow<String> = _pausadoDesdeTexto.asStateFlow()

    private val _pausadoHastaTexto = MutableStateFlow("")
    val pausadoHastaTexto: StateFlow<String> = _pausadoHastaTexto.asStateFlow()

    private val _diasRestantesPausa = MutableStateFlow(0L)
    val diasRestantesPausa: StateFlow<Long> = _diasRestantesPausa.asStateFlow()

    private val _planPermiteMultiSede = MutableStateFlow(false)
    val planPermiteMultiSede: StateFlow<Boolean> = _planPermiteMultiSede.asStateFlow()

    private val _featuresPlan = MutableStateFlow<Set<String>>(emptySet())
    val featuresPlan: StateFlow<Set<String>> = _featuresPlan.asStateFlow()

    private val _isLoading = MutableStateFlow(true)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _errorCarga = MutableStateFlow<String?>(null)
    val errorCarga: StateFlow<String?> = _errorCarga.asStateFlow()

    private var clienteIdActivo: String = ""
    private var alarmaVigenciaJob: Job? = null
    private var escuchaContratoJob: Job? = null

    private var contratoActual: SuscripcionContrato = SuscripcionContrato()
    private var estadoComercialActual: EstadoComercialFarmacia = EstadoComercialFarmacia()
    private var primerContratoCargado: Boolean = false

    @Volatile private var ultimaFechaFinVigencia: Any? = null
    @Volatile private var ultimaEtiquetaEstado: String = ""

    /**
     * Desmontaje total al cerrar sesión: cancela la escucha del contrato y la
     * alarma de vigencia, y devuelve cada estado a su valor inicial. El
     * ViewModel vive a nivel de Activity: sin esto seguiría consumiendo
     * lecturas fuera de sesión con datos de la cuenta que se fue.
     */
    fun alCerrarSesion() {
        alarmaVigenciaJob?.cancel()
        alarmaVigenciaJob = null
        escuchaContratoJob?.cancel()
        escuchaContratoJob = null
        clienteIdActivo = ""
        contratoActual = SuscripcionContrato()
        estadoComercialActual = EstadoComercialFarmacia()
        primerContratoCargado = false
        ultimaFechaFinVigencia = null
        ultimaEtiquetaEstado = ""
        _vencida.value = false
        _suspendida.value = false
        _noVerificable.value = null
        _estadoBloqueo.value = ValidadorEstadoBloqueo.ESTADO_ACTIVO
        _puedeReportar.value = true
        _motivoBloqueo.value = ""
        _modalidadPausa.value = ""
        _pausadoDesdeTexto.value = ""
        _pausadoHastaTexto.value = ""
        _diasRestantesPausa.value = 0L
        _planPermiteMultiSede.value = false
        _featuresPlan.value = emptySet()
        _isLoading.value = true
        _errorCarga.value = null
    }

    /**
     * Único disparador público de inicio. Idempotente y reactivo.
     */
    fun iniciar(clienteId: String) {
        if (clienteId.isBlank()) return
        if (clienteIdActivo == clienteId && (escuchaContratoJob?.isActive == true)) return
        clienteIdActivo = clienteId
        recargarSuscripcion()
    }

    /**
     * Recibe en tiempo real el estado comercial administrado por la sesión (R8).
     * Cero lecturas duplicadas al documento farmacia.
     */
    fun actualizarEstadoComercial(comercial: EstadoComercialFarmacia) {
        estadoComercialActual = comercial
        _motivoBloqueo.value = comercial.motivoBloqueo
        _modalidadPausa.value = comercial.modalidadPausa
        _pausadoDesdeTexto.value = FechasUtils.formatearFechaLegible(comercial.pausadoDesdeObj)
        _pausadoHastaTexto.value = FechasUtils.formatearFechaLegible(comercial.pausadoHastaObj)
        recalcularEstadoVisual()
    }

    fun recargarSuscripcion() {
        if (clienteIdActivo.isBlank()) {
            _isLoading.value = false
            return
        }

        alarmaVigenciaJob?.cancel()
        alarmaVigenciaJob = null
        escuchaContratoJob?.cancel()
        primerContratoCargado = false

        _isLoading.value = true
        _errorCarga.value = null

        escuchaContratoJob = viewModelScope.launch {
            repository.observarSuscripcion(clienteIdActivo)
                .catch { e ->
                    Log.e(TAG, "Error escuchando contrato de suscripción: ${e.message}", e)
                    _errorCarga.value = "Error al verificar suscripción."
                    _noVerificable.value = CAUSA_LECTURA_FALLIDA
                    _isLoading.value = false
                }
                .collect { contrato ->
                    contratoActual = contrato
                    primerContratoCargado = true
                    // Transición error → éxito: la verdad nueva limpia el aviso viejo.
                    _errorCarga.value = null
                    _planPermiteMultiSede.value = contrato.planPermiteMultiSede
                    _featuresPlan.value = contrato.features

                    ultimaFechaFinVigencia = contrato.fechaFinObj
                    ultimaEtiquetaEstado = contrato.etiquetaEstado

                    programarAlarmaVigencia()
                    recalcularEstadoVisual()
                }
        }
    }

    private fun actualizarPuedeReportar() {
        val finMs = CalculadorSuscripcion.parsearFecha(contratoActual.fechaFinObj)?.time ?: 0L
        _puedeReportar.value = CalculadorSuscripcion.enVentanaPago(finMs, HoraServidor.ahoraMs())
    }

    private fun recalcularEstadoVisual() {
        if (!primerContratoCargado) {
            return
        }
        val ahora = HoraServidor.ahoraMs()

        // 1. Estado del contrato: una sola regla (ValidadorEstadoBloqueo.estadoDeContrato).
        val estadoContrato = ValidadorEstadoBloqueo.estadoDeContrato(
            fechaFinObj = contratoActual.fechaFinObj,
            etiquetaEstado = contratoActual.etiquetaEstado,
            tieneDocumento = contratoActual.tieneDocumento,
            ahoraMs = ahora
        )

        // 2. Calcular marcas temporales para pausa programada
        val hastaMs = CalculadorSuscripcion.parsearFecha(estadoComercialActual.pausadoHastaObj)?.time ?: 0L
        val diasRestantes = if (hastaMs > ahora) {
            ((hastaMs - ahora) / (1000L * 60 * 60 * 24)).coerceAtLeast(1L)
        } else {
            0L
        }
        _diasRestantesPausa.value = diasRestantes

        // 3. Determinar estado raw de bloqueo (la pausa/suspensión administrativa manda)
        val stComercial = estadoComercialActual.estado.lowercase()
        val rawBloqueo = when {
            stComercial == "pausado" || stComercial == "pausada" -> ValidadorEstadoBloqueo.ESTADO_PAUSADO
            stComercial == "suspendido" || stComercial == "suspendida" -> ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO
            else -> estadoContrato
        }

        // 4. Delegar resolución honesta y sin duplicación a ValidadorEstadoBloqueo (R3, R5)
        val estadoFinal = if (rawBloqueo == ValidadorEstadoBloqueo.ESTADO_ACTIVO) {
            ValidadorEstadoBloqueo.ESTADO_ACTIVO
        } else {
            ValidadorEstadoBloqueo.resolverEstadoVisual(
                estadoBloqueo = rawBloqueo,
                modalidadPausa = estadoComercialActual.modalidadPausa,
                pausadoDesdeTexto = _pausadoDesdeTexto.value,
                pausadoHastaTexto = _pausadoHastaTexto.value,
                diasRestantesPausa = diasRestantes,
                hastaMs = hastaMs,
                ahoraMs = ahora
            )
        }

        _estadoBloqueo.value = estadoFinal
        _vencida.value = (estadoFinal == ValidadorEstadoBloqueo.ESTADO_VENCIDO)
        _suspendida.value = (estadoFinal == ValidadorEstadoBloqueo.ESTADO_SUSPENDIDO || estadoFinal == ValidadorEstadoBloqueo.ESTADO_PAUSADO)
        _noVerificable.value =
            if (estadoFinal == ValidadorEstadoBloqueo.ESTADO_NO_VERIFICADO) CAUSA_FECHA_ILEGIBLE else null
        actualizarPuedeReportar()
        _isLoading.value = false
    }

    private fun programarAlarmaVigencia() {
        alarmaVigenciaJob?.cancel()
        alarmaVigenciaJob = viewModelScope.launch {
            while (isActive) {
                val finMs = CalculadorSuscripcion.parsearFecha(ultimaFechaFinVigencia)?.time ?: 0L
                if (finMs <= 0L) return@launch
                val ahoraMs = HoraServidor.ahoraMs()
                val faltante = finMs - ahoraMs
                // Además del vencimiento, despertar al entrar en ventana de
                // pago: una tablet suspendida debe ofrecer reportar apenas toca.
                val esperaVentana = CalculadorSuscripcion.msParaInicioVentana(finMs, ahoraMs)
                val espera = listOfNotNull(
                    faltante.takeIf { it > 0L },
                    esperaVentana.takeIf { it > 0L }
                ).minOrNull() ?: REINTENTO_ALARMA_MS
                delay(if (espera > REINTENTO_ALARMA_MS) espera else REINTENTO_ALARMA_MS)
                reevaluarPuertaVigencia()
                if (_vencida.value) return@launch
            }
        }
    }

    private fun reevaluarPuertaVigencia() {
        val hayContrato = ultimaFechaFinVigencia != null || ultimaEtiquetaEstado.isNotBlank()
        if (!hayContrato) return
        // Misma regla que el pintado (F1): el contrato bloquea cuando no está ACTIVO.
        val contratoBloqueado = ValidadorEstadoBloqueo.estadoDeContrato(
            fechaFinObj = ultimaFechaFinVigencia,
            etiquetaEstado = ultimaEtiquetaEstado,
            tieneDocumento = true,
            ahoraMs = HoraServidor.ahoraMs()
        ) != ValidadorEstadoBloqueo.ESTADO_ACTIVO
        if (_vencida.value != contratoBloqueado) {
            Log.i(TAG, "Gate maestro de vigencia tictaquea: bloqueada=$contratoBloqueado")
            recalcularEstadoVisual()
        } else {
            actualizarPuedeReportar()
        }
    }

    override fun onCleared() {
        super.onCleared()
        alarmaVigenciaJob?.cancel()
        escuchaContratoJob?.cancel()
    }

    private companion object {
        const val REINTENTO_ALARMA_MS = 60_000L

        /** Causa honesta cuando la fecha de fin del contrato no se puede leer. */
        const val CAUSA_FECHA_ILEGIBLE =
            "El contrato de tu farmacia no trae una fecha de fin legible, así que no se " +
                "puede confirmar si está vigente. Contacta a soporte de BRIXO para revisarlo."

        /** Causa honesta cuando la central no respondió y el contrato no se pudo leer. */
        const val CAUSA_LECTURA_FALLIDA =
            "No pudimos leer tu contrato en la central, así que no se puede confirmar si " +
                "está vigente. Revisa tu conexión e intenta de nuevo; si continúa, contacta " +
                "a soporte de BRIXO."
    }
}
