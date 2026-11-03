package com.app.administradorfarmadon.facturacion.configuracion.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.datos.SucursalesRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel encargado de la configuración fiscal del emisor y sincronización de credenciales APISUNAT.
 * Aplica UDF estricto, candado de concurrencia contra doble guardado y reporte transparente de errores (R3, R19).
 */
class FacturacionConfigViewModel @JvmOverloads constructor(
    private val configRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val sucursalesRepository: SucursalesRepository = SucursalesRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FacturacionConfigUiState())
    val uiState: StateFlow<FacturacionConfigUiState> = _uiState.asStateFlow()

    private val farmaciaId: String
        get() = SessionManager.clienteIdGarantizado

    init {
        evaluarPermisos()
        cargarDatos()
    }

    private fun evaluarPermisos() {
        val rolActual = SessionManager.rol
        val esAdmin = com.app.administradorfarmadon.compartido.logica.PuertaDueno.esDueno(rolNombre = rolActual)
        val sucursalActiva = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }
        val esSedePrincipal = sucursalActiva.equals("principal", ignoreCase = true)
        val puedeEditar = esAdmin && esSedePrincipal

        _uiState.update {
            it.copy(
                esAdmin = esAdmin,
                esSedePrincipal = esSedePrincipal,
                puedeEditar = puedeEditar
            )
        }
    }

    private fun cargarDatos() {
        if (_uiState.value.formRuc.isBlank()) {
            _uiState.update { it.copy(cargando = true) }
        }

        // 1. Iniciar observación inmediata del emisor en Firebase (tiempo real, cero copia local)
        viewModelScope.launch {
            configRepository.observarEmisor(farmaciaId)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            cargando = false,
                            mensajeError = "Error al sincronizar datos del emisor: ${e.message}"
                        )
                    }
                }
                .collect { emisor ->
                    _uiState.update { current ->
                        if (!current.formularioModificado && emisor != null) {
                            current.copy(
                                cargando = false,
                                emisor = emisor,
                                formRuc = emisor.ruc,
                                formRazonSocial = emisor.razonSocial,
                                formDireccionFiscal = emisor.direccionFiscal,
                                formPersonaId = emisor.personaId,
                                formPersonaToken = emisor.personaToken,
                                formModo = emisor.modo,
                                verificadoOk = emisor.verificadoOk,
                                ultimoError = emisor.ultimoError
                            )
                        } else {
                            current.copy(
                                cargando = false,
                                emisor = emisor,
                                verificadoOk = emisor?.verificadoOk ?: false,
                                ultimoError = emisor?.ultimoError.orEmpty()
                            )
                        }
                    }
                }
        }

        // 2. Iniciar observación de sucursales en paralelo
        viewModelScope.launch {
            sucursalesRepository.observarSucursales(farmaciaId)
                .catch { e ->
                    Log.w("FacturacionConfigVM", "Advertencia al sincronizar sedes: ${e.message}")
                }
                .collect { sedesList ->
                    _uiState.update { it.copy(sedes = sedesList) }
                }
        }

        // 3. Backfill de series en segundo plano (nunca bloquea la lectura ni la UI)
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                if (farmaciaId.isNotBlank()) {
                    sucursalesRepository.asegurarSeriesFaltantes(farmaciaId)
                }
            } catch (e: Exception) {
                Log.w("FacturacionConfigVM", "Advertencia en backfill de series fiscales: ${e.message}")
            }
        }

        // 4. Observación viva del historial de auditoría de cambios del emisor (R8 - Verdad Vigente)
        viewModelScope.launch {
            _uiState.update { it.copy(cargandoHistorial = true) }
            configRepository.observarHistorialEmisor(farmaciaId)
                .catch { e ->
                    _uiState.update {
                        it.copy(
                            cargandoHistorial = false,
                            mensajeError = "No se pudo sincronizar el historial de auditoría: ${e.message}"
                        )
                    }
                }
                .collect { listaActas ->
                    _uiState.update {
                        it.copy(
                            historial = listaActas,
                            cargandoHistorial = false
                        )
                    }
                }
        }
    }

    fun onFieldChanged(campo: String, valor: String) {
        if (!_uiState.value.puedeEditar) return

        _uiState.update { current ->
            val errores = current.formErrores.toMutableMap()
            errores.remove(campo)

            when (campo) {
                "ruc" -> {
                    // Filtrar solo dígitos y máximo 11 caracteres
                    val digitos = valor.filter { it.isDigit() }.take(11)
                    current.copy(
                        formRuc = digitos,
                        formularioModificado = true,
                        formErrores = errores,
                        verificadoOk = false // Cualquier cambio invalida la verificación previa
                    )
                }
                "razonSocial" -> current.copy(
                    formRazonSocial = valor,
                    formularioModificado = true,
                    formErrores = errores
                )
                "direccionFiscal" -> current.copy(
                    formDireccionFiscal = valor,
                    formularioModificado = true,
                    formErrores = errores
                )
                "personaId" -> current.copy(
                    formPersonaId = valor.trim(),
                    formularioModificado = true,
                    formErrores = errores,
                    verificadoOk = false
                )
                "personaToken" -> current.copy(
                    formPersonaToken = valor.trim(),
                    formularioModificado = true,
                    formErrores = errores,
                    verificadoOk = false
                )
                else -> current
            }
        }
    }

    fun onModoChanged(nuevoModo: String) {
        if (!_uiState.value.puedeEditar) return
        _uiState.update {
            it.copy(
                formModo = nuevoModo,
                formularioModificado = true,
                verificadoOk = false
            )
        }
    }

    /**
     * Guarda la configuración del emisor fiscal y verifica credenciales con APISUNAT de forma atómica.
     * Incorpora candado de concurrencia contra doble pulsación [guardando] y validaciones exhaustivas.
     */
    fun guardarYVerificar() {
        val state = _uiState.value
        if (state.guardando) return // Candado estricto anti-doble toque
        if (!state.puedeEditar) {
            _uiState.update {
                it.copy(mensajeError = "Solo el Administrador o Dueño desde la Sede Principal puede guardar la configuración fiscal.")
            }
            return
        }

        // Validación estricta de formulario
        val errores = mutableMapOf<String, String>()
        val rucTrim = state.formRuc.trim()
        if (rucTrim.length != 11 || !rucTrim.all { it.isDigit() }) {
            errores["ruc"] = "El RUC debe tener exactamente 11 dígitos numéricos."
        }
        if (state.formRazonSocial.trim().isBlank()) {
            errores["razonSocial"] = "Ingresa la Razón Social de la farmacia."
        }
        if (state.formDireccionFiscal.trim().isBlank()) {
            errores["direccionFiscal"] = "Ingresa la Dirección Fiscal registrada en SUNAT."
        }
        if (state.formPersonaId.trim().isBlank()) {
            errores["personaId"] = "Ingresa el Persona ID generado en apisunat.com."
        }
        if (state.formPersonaToken.trim().isBlank()) {
            errores["personaToken"] = "Ingresa el Persona Token generado en apisunat.com."
        }

        if (errores.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    formErrores = errores,
                    mensajeError = "Completa todos los campos obligatorios antes de verificar."
                )
            }
            return
        }

        val emisor = EmisorFiscal(
            ruc = rucTrim,
            razonSocial = state.formRazonSocial.trim(),
            direccionFiscal = state.formDireccionFiscal.trim(),
            personaId = state.formPersonaId.trim(),
            personaToken = state.formPersonaToken.trim(),
            modo = state.formModo
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    guardando = true,
                    mensajeError = null,
                    mensajeExito = null
                )
            }

            try {
                val emailUsuario = SessionManager.email.ifBlank { SessionManager.nombreUsuario.ifBlank { SessionManager.idCajera } }
                val res = configRepository.guardarYVerificarEmisor(farmaciaId, emisor, emailUsuario)

                res.fold(
                    onSuccess = { emisorGuardado ->
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                emisor = emisorGuardado,
                                verificadoOk = emisorGuardado.verificadoOk,
                                ultimoError = "",
                                formularioModificado = false,
                                mensajeExito = "Configuración fiscal guardada y verificada exitosamente con APISUNAT."
                            )
                        }
                    },
                    onFailure = { error ->
                        Log.e("FacturacionConfigVM", "Fallo al verificar emisor con APISUNAT: ${error.message}", error)
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                verificadoOk = false,
                                ultimoError = error.message ?: "Fallo de conexión o credenciales inválidas",
                                mensajeError = error.message ?: "Error al verificar credenciales fiscales con APISUNAT"
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                Log.e("FacturacionConfigVM", "Excepción no controlada guardando emisor: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        guardando = false,
                        verificadoOk = false,
                        ultimoError = e.message ?: "Error inesperado del sistema",
                        mensajeError = "Error al procesar configuración fiscal: ${e.message}"
                    )
                }
            }
        }
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(mensajeError = null, mensajeExito = null) }
    }
}
