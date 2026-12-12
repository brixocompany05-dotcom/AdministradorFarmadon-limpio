package com.app.administradorfarmadon.suscripcion.alertas.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.suscripcion.alertas.datos.AlertaSuscripcionItem
import com.app.administradorfarmadon.suscripcion.alertas.datos.AlertaSuscripcionRepository
import com.app.administradorfarmadon.suscripcion.alertas.datos.TipoAlertaSuscripcion
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AlertaSuscripcionViewModel @JvmOverloads constructor(
    private val repository: AlertaSuscripcionRepository = AlertaSuscripcionRepository()
) : ViewModel() {

    private val _alertaVisible = MutableStateFlow<AlertaSuscripcionItem?>(null)
    val alertaVisible: StateFlow<AlertaSuscripcionItem?> = _alertaVisible.asStateFlow()

    /**
     * Verdad persistente de la verificación: el texto de lo que no se pudo comprobar.
     * El aviso emergente se puede descartar, pero mientras esto tenga texto el problema
     * continúa y debe seguir visible.
     */
    val fallaVerificacion: StateFlow<String?> = repository.fallaVerificacion

    private var escuchaJob: Job? = null
    private var reconexionJob: Job? = null

    // Error de conexión suprimido en memoria de sesión hasta que el sistema se recupere o cambie el error
    private var ultimoErrorSuprimido: String? = null

    init {
        iniciarEscuchaAlertas()
        reintentarAcusesAlReconectar()
    }

    /**
     * Un acuse que no llegó a guardarse no se pierde ni queda en silencio: se reintenta
     * cuando la conexión con Firebase vuelve. Así el estado pendiente tiene una
     * recuperación real y no depende de que otra acción dispare el reintento.
     */
    private fun reintentarAcusesAlReconectar() {
        reconexionJob = viewModelScope.launch {
            var estabaOperativo = false
            NetworkHealthMonitor.status.collect { status ->
                val operativo = status.tieneSalidaInternet
                if (operativo && !estabaOperativo) {
                    val clienteId = SessionManager.clienteIdGarantizado
                    val usuarioUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
                    if (clienteId.isNotBlank() && usuarioUid.isNotBlank()) {
                        repository.reintentarAcusesPendientes(clienteId, usuarioUid)
                    }
                }
                estabaOperativo = operativo
            }
        }
    }

    /**
     * Desmontaje total al cerrar sesión: cancela la escucha de alertas y el
     * reintento de acuses al reconectar, retira el aviso visible y limpia la
     * memoria de acuses de la cuenta que se fue.
     */
    fun alCerrarSesion() {
        escuchaJob?.cancel()
        escuchaJob = null
        reconexionJob?.cancel()
        reconexionJob = null
        ultimoErrorSuprimido = null
        _alertaVisible.value = null
        repository.limpiarMemoriaSesion()
    }

    fun iniciarEscuchaAlertas() {
        escuchaJob?.cancel()
        ultimoErrorSuprimido = null
        val clienteId = SessionManager.clienteIdGarantizado
        val usuarioUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        val esAdminODueno = com.app.administradorfarmadon.compartido.logica.PuertaDueno.esDueno(rolNombre = SessionManager.rol)

        if (clienteId.isBlank() || usuarioUid.isBlank()) {
            _alertaVisible.value = null
            return
        }

        escuchaJob = viewModelScope.launch {
            repository.escucharAlertaPendiente(
                clienteId = clienteId,
                usuarioUid = usuarioUid,
                esAdminODueno = esAdminODueno
            ).collect { nuevaAlerta ->
                // REGLA 3: Error de conexión suprimido — no vuelve a aparecer hasta que cambie o se recupere
                if (nuevaAlerta?.tipo == TipoAlertaSuscripcion.ERROR_VERIFICACION &&
                    nuevaAlerta.mensaje == ultimoErrorSuprimido
                ) {
                    return@collect
                }

                // Desaparece definitivamente cuando la verificación sale bien
                if (nuevaAlerta?.tipo != TipoAlertaSuscripcion.ERROR_VERIFICACION) {
                    ultimoErrorSuprimido = null
                }

                val alertaActual = _alertaVisible.value

                // Si la nueva alerta es exactamente la misma que ya está visible, no reiniciar nada
                if (alertaActual?.id == nuevaAlerta?.id) {
                    return@collect
                }

                // El aviso aparece y SE QUEDA. No se marca "visto" por el simple hecho de
                // mostrarse ni se borra solo a los pocos segundos: desaparece recién cuando la
                // persona toca "Entendido". Como el id lleva la fecha de vencimiento, al renovar
                // el id cambia y el aviso vuelve a salir el mes siguiente.
                _alertaVisible.value = nuevaAlerta
            }
        }
    }

    fun onAlertaRenderizadaSilenciosa(alertaId: String) {
        descartarAlertaInterna(alertaId)
    }

    fun descartarAlertaManual(alertaId: String) {
        descartarAlertaInterna(alertaId)
    }

    private fun descartarAlertaInterna(alertaId: String) {
        if (alertaId.isBlank()) return

        // REGLA 3: Error de conexión — Al descartarlo se suprime en memoria de sesión hasta que el sistema
        // vuelva a fallar o se recupere. No se guarda en Firestore: es un mensaje de sesión.
        if (alertaId == "ERROR_VERIFICACION") {
            ultimoErrorSuprimido = _alertaVisible.value?.mensaje ?: "ERROR"
            _alertaVisible.value = null
            return
        }

        val clienteId = SessionManager.clienteIdGarantizado
        val usuarioUid = FirebaseAuth.getInstance().currentUser?.uid ?: ""

        // Supresión inmediata en memoria (cero parpadeo en la sesión activa)
        if (usuarioUid.isNotBlank()) {
            repository.marcarLeidaEnMemoria(usuarioUid, alertaId)
        }

        // Ocultar inmediatamente de la UI
        if (_alertaVisible.value?.id == alertaId) {
            _alertaVisible.value = null
        }

        // REGLA 1 y 2: Persistir acuse en Firestore con reintento automático si falla
        // - Para AVISO_7D: acuse único de vigencia.
        // - Para COMPROBANTE_OBSERVADO (PAGO_OBS_${id}_${updatedAtMs}): acuse con marca temporal del último
        //   cambio de BRIXO. Si BRIXO no toca nada, no vuelve a molestar. Si BRIXO lo modifica, reaparece.
        if (clienteId.isNotBlank() && usuarioUid.isNotBlank()) {
            repository.marcarAlertaLeidaSilenciosa(clienteId, usuarioUid, alertaId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        escuchaJob?.cancel()
    }
}
