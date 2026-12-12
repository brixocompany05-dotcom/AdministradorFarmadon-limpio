package com.app.administradorfarmadon.facturacion.configuracion.logica

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.ApiDocumentosPeru
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.sucursales.datos.SucursalesRepository
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel encargado de la configuración fiscal del emisor y sincronización de credenciales APISUNAT.
 * Aplica UDF estricto, aislamiento total por sucursal activa (R1), candado contra doble guardado
 * y reporte transparente de errores (R3, R19).
 */
class FacturacionConfigViewModel @JvmOverloads constructor(
    private val configRepository: FacturacionConfigRepository = FacturacionConfigRepository(),
    private val sucursalesRepository: SucursalesRepository = SucursalesRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(FacturacionConfigUiState())
    val uiState: StateFlow<FacturacionConfigUiState> = _uiState.asStateFlow()

    private var observacionSedeJob: Job? = null

    private val farmaciaId: String
        get() = SessionManager.clienteIdGarantizado

    init {
        observarCambiosDeSede()
    }

    private fun observarCambiosDeSede() {
        viewModelScope.launch {
            combine(SessionManager.sucursalFlow, SessionManager.sessionEpoch) { sucursal, epoch ->
                val sucursalActiva = sucursal.ifBlank { SessionManager.sucursalIdEfectiva.ifBlank { "principal" } }
                sucursalActiva to epoch
            }
                .distinctUntilChanged()
                .collect { (sucursalActiva, _) ->
                    recargarParaSede(sucursalActiva)
                }
        }
    }

    private fun recargarParaSede(sucursalActiva: String) {
        observacionSedeJob?.cancel()

        val esSedePrincipal = sucursalActiva.equals("principal", ignoreCase = true)
        val puedeEditar = com.app.administradorfarmadon.compartido.logica.PermisosSesion.configurarFacturacion
        val nombreSede = SessionManager.sucursalNombre.ifBlank {
            if (esSedePrincipal) "Sede principal" else sucursalActiva
        }

        // Reinicio atómico del estado para evitar fuga visual de datos de la sede previa (R1).
        _uiState.value = FacturacionConfigUiState(
            cargando = true,
            cargandoHistorial = true,
            esAdmin = puedeEditar,
            esSedePrincipal = esSedePrincipal,
            sucursalActivaId = sucursalActiva,
            sucursalActivaNombre = nombreSede,
            puedeEditar = puedeEditar
        )

        val fId = farmaciaId
        if (fId.isBlank()) {
            _uiState.update { it.copy(cargando = false, cargandoHistorial = false) }
            return
        }

        observacionSedeJob = viewModelScope.launch {
            // 1. Escucha aislada del emisor fiscal de la sede activa
            launch {
                configRepository.observarEmisor(fId, sucursalActiva)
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
                            if (!current.formularioModificado) {
                                current.copy(
                                    cargando = false,
                                    emisor = emisor,
                                    formRuc = emisor?.ruc.orEmpty(),
                                    formRazonSocial = emisor?.razonSocial.orEmpty(),
                                    formDireccionFiscal = emisor?.direccionFiscal.orEmpty(),
                                    formPersonaId = emisor?.personaId.orEmpty(),
                                    formPersonaToken = emisor?.personaToken.orEmpty(),
                                    formModo = emisor?.modo ?: EmisorFiscal.MODO_DESARROLLO,
                                    verificadoOk = emisor?.verificadoOk ?: false,
                                    ultimoError = emisor?.ultimoError.orEmpty()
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

            // 2. Escucha de series filtrada exclusivamente a la sede activa
            launch {
                sucursalesRepository.observarSucursales(fId)
                    .catch { e ->
                        Log.w("FacturacionConfigVM", "Advertencia al sincronizar sede activa: ${e.message}")
                    }
                    .collect { sedesList ->
                        val soloSedeActiva = sedesList.filter { it.id == sucursalActiva }
                        val nombreReal = soloSedeActiva.firstOrNull()?.nombre?.takeIf { it.isNotBlank() } ?: nombreSede
                        _uiState.update {
                            it.copy(
                                sedes = soloSedeActiva,
                                sucursalActivaNombre = nombreReal
                            )
                        }
                    }
            }

            // 3. Backfill puntual de series faltantes en segundo plano
            launch(kotlinx.coroutines.Dispatchers.IO) {
                try {
                    sucursalesRepository.asegurarSeriesFaltantes(fId)
                } catch (e: Exception) {
                    Log.w("FacturacionConfigVM", "Advertencia en backfill de series fiscales: ${e.message}")
                }
            }

            // 4. Escucha viva del historial de auditoría aislado para esta sede (R8 + R1)
            launch {
                configRepository.observarHistorialEmisor(fId, sucursalActiva)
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
    }

    fun onFieldChanged(campo: String, valor: String) {
        if (!_uiState.value.puedeEditar) return

        var lanzarConsultaAutomaticaRuc: String? = null
        _uiState.update { current ->
            val errores = current.formErrores.toMutableMap()
            errores.remove(campo)

            when (campo) {
                "ruc" -> {
                    // Filtrar solo dígitos y máximo 11 caracteres
                    val digitos = valor.filter { it.isDigit() }.take(11)
                    if (digitos.length == 11 &&
                        digitos != current.formRuc &&
                        (current.formRazonSocial.isBlank() || current.formDireccionFiscal.isBlank())
                    ) {
                        lanzarConsultaAutomaticaRuc = digitos
                    }
                    current.copy(
                        formRuc = digitos,
                        formularioModificado = true,
                        formErrores = errores,
                        infoConsultaRuc = if (digitos.length < 11) null else current.infoConsultaRuc,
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
        lanzarConsultaAutomaticaRuc?.let { rucObjetivo ->
            consultarRucEnSunat(soloCompletarVacios = true, rucExplicito = rucObjetivo)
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
    fun guardarYVerificar(confirmarCambioRuc: Boolean = false) {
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

        val rucAnterior = state.emisor?.ruc?.trim().orEmpty()
        if (state.emisor?.verificadoOk == true && rucAnterior.isNotBlank() && rucAnterior != rucTrim && !confirmarCambioRuc) {
            _uiState.update { it.copy(confirmarCambioRucPendiente = true) }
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
                    confirmarCambioRucPendiente = false,
                    mensajeError = null,
                    mensajeExito = null,
                    resultadoPruebaSandbox = null
                )
            }

            try {
                val emailUsuario = SessionManager.email.ifBlank { SessionManager.nombreUsuario.ifBlank { SessionManager.idCajera } }
                val res = configRepository.guardarYVerificarEmisor(
                    farmaciaId = farmaciaId,
                    emisor = emisor,
                    usuarioEmail = emailUsuario,
                    sucursalId = state.sucursalActivaId
                )

                res.fold(
                    onSuccess = { emisorGuardado ->
                        val sedeActiva = state.sedes.firstOrNull { it.id == state.sucursalActivaId }
                        val syncRes = configRepository.sincronizarCorrelativosDesdeApisunat(
                            farmaciaId = farmaciaId,
                            sucursalId = state.sucursalActivaId,
                            emisor = emisorGuardado,
                            serieBoleta = sedeActiva?.serieBoleta.orEmpty().ifBlank { "B001" },
                            serieFactura = sedeActiva?.serieFactura.orEmpty().ifBlank { "F001" },
                            serieNcBoleta = sedeActiva?.serieNotaCreditoBoleta.orEmpty().ifBlank { "BC01" },
                            serieNcFactura = sedeActiva?.serieNotaCreditoFactura.orEmpty().ifBlank { "FC01" }
                        ).getOrNull().orEmpty()
                        val textoSync = if (syncRes.isNotEmpty()) {
                            "Correlativos sincronizados desde APISUNAT: " +
                                syncRes.entries.joinToString(" · ") { "${it.key} #${it.value}" }
                        } else null
                        _uiState.update {
                            it.copy(
                                guardando = false,
                                emisor = emisorGuardado,
                                verificadoOk = emisorGuardado.verificadoOk,
                                ultimoError = "",
                                formularioModificado = false,
                                resumenCorrelativosSincronizados = textoSync,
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

    /**
     * Consulta el RUC de 11 dígitos en el padrón SUNAT y rellena Razón Social y
     * Dirección Fiscal exactas para evitar rechazos por errores tipográficos (R33).
     */
    fun consultarRucEnSunat(
        soloCompletarVacios: Boolean = false,
        rucExplicito: String? = null
    ) {
        val state = _uiState.value
        if (!state.puedeEditar || state.consultandoSunatRuc) return
        val rucLimpio = (rucExplicito ?: state.formRuc).trim()
        if (rucLimpio.length != 11 || !rucLimpio.all { it.isDigit() }) {
            _uiState.update {
                it.copy(
                    formErrores = it.formErrores + ("ruc" to "Ingresa un RUC válido de 11 dígitos para consultar.")
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(consultandoSunatRuc = true, infoConsultaRuc = null, mensajeError = null)
            }
            when (val res = ApiDocumentosPeru.consultar("RUC", rucLimpio)) {
                is ResultadoConsultaDoc.Encontrado -> {
                    val estadoSunat = res.estado.uppercase()
                    val alertaEstado = if (estadoSunat.isNotBlank() && !estadoSunat.contains("ACTIVO")) {
                        " · Atención: en SUNAT figura ${res.estado}"
                    } else ""
                    _uiState.update { cur ->
                        if (cur.formRuc.trim() != rucLimpio) return@update cur.copy(consultandoSunatRuc = false)
                        val nuevaRazon = if (!soloCompletarVacios || cur.formRazonSocial.isBlank()) {
                            res.nombreCompleto.ifBlank { cur.formRazonSocial }
                        } else cur.formRazonSocial
                        val nuevaDir = if (!soloCompletarVacios || cur.formDireccionFiscal.isBlank()) {
                            res.direccion.ifBlank { cur.formDireccionFiscal }
                        } else cur.formDireccionFiscal
                        val erroresLimpios = cur.formErrores.toMutableMap().apply {
                            if (nuevaRazon.isNotBlank()) remove("razonSocial")
                            if (nuevaDir.isNotBlank()) remove("direccionFiscal")
                        }
                        cur.copy(
                            consultandoSunatRuc = false,
                            formRazonSocial = nuevaRazon,
                            formDireccionFiscal = nuevaDir,
                            formErrores = erroresLimpios,
                            formularioModificado = true,
                            infoConsultaRuc = "Cargado desde SUNAT${alertaEstado}"
                        )
                    }
                }
                ResultadoConsultaDoc.NoEncontrado -> {
                    _uiState.update {
                        it.copy(
                            consultandoSunatRuc = false,
                            infoConsultaRuc = if (soloCompletarVacios) null else "RUC no encontrado en el padrón público; escribe tus datos manualmente."
                        )
                    }
                }
                is ResultadoConsultaDoc.SinToken -> {
                    _uiState.update {
                        it.copy(
                            consultandoSunatRuc = false,
                            infoConsultaRuc = if (soloCompletarVacios) null else res.mensaje
                        )
                    }
                }
                is ResultadoConsultaDoc.Error -> {
                    _uiState.update {
                        it.copy(
                            consultandoSunatRuc = false,
                            infoConsultaRuc = if (soloCompletarVacios) null else res.mensaje
                        )
                    }
                }
            }
        }
    }

    fun confirmarCambioRucYGuardar() {
        _uiState.update { it.copy(confirmarCambioRucPendiente = false) }
        guardarYVerificar(confirmarCambioRuc = true)
    }

    fun cancelarCambioRuc() {
        _uiState.update { it.copy(confirmarCambioRucPendiente = false) }
    }

    /**
     * Sincroniza manualmente los correlativos de esta sede con el último número
     * emitido en APISUNAT (útil al migrar desde otro sistema de facturación).
     */
    fun sincronizarCorrelativosManual() {
        val state = _uiState.value
        val emisor = state.emisor
        if (!state.puedeEditar || state.sincronizandoCorrelativos || emisor == null || !emisor.estaCompleta) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(sincronizandoCorrelativos = true, mensajeError = null, resumenCorrelativosSincronizados = null)
            }
            val sedeActiva = state.sedes.firstOrNull { it.id == state.sucursalActivaId }
            val res = configRepository.sincronizarCorrelativosDesdeApisunat(
                farmaciaId = farmaciaId,
                sucursalId = state.sucursalActivaId,
                emisor = emisor,
                serieBoleta = sedeActiva?.serieBoleta.orEmpty().ifBlank { "B001" },
                serieFactura = sedeActiva?.serieFactura.orEmpty().ifBlank { "F001" },
                serieNcBoleta = sedeActiva?.serieNotaCreditoBoleta.orEmpty().ifBlank { "BC01" },
                serieNcFactura = sedeActiva?.serieNotaCreditoFactura.orEmpty().ifBlank { "FC01" }
            )
            res.fold(
                onSuccess = { cambios ->
                    val texto = if (cambios.isEmpty()) {
                        "Tus correlativos locales ya están al día con APISUNAT."
                    } else {
                        "Sincronizado desde APISUNAT: " + cambios.entries.joinToString(" · ") { "${it.key} #${it.value}" }
                    }
                    _uiState.update {
                        it.copy(
                            sincronizandoCorrelativos = false,
                            resumenCorrelativosSincronizados = texto
                        )
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            sincronizandoCorrelativos = false,
                            mensajeError = e.message ?: "No se pudieron sincronizar los correlativos."
                        )
                    }
                }
            )
        }
    }

    /**
     * Envía una boleta de prueba real (S/ 1.00) al entorno Sandbox de APISUNAT sin
     * registrar ventas ni alterar los contadores reales de la farmacia.
     */
    fun emitirPruebaSandbox() {
        val state = _uiState.value
        val emisor = state.emisor
        if (!state.puedeEditar || state.probandoEmisionSandbox || emisor == null || !emisor.estaCompleta) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(probandoEmisionSandbox = true, resultadoPruebaSandbox = null, mensajeError = null)
            }
            val sedeActiva = state.sedes.firstOrNull { it.id == state.sucursalActivaId }
            val serieBoleta = sedeActiva?.serieBoleta.orEmpty().ifBlank { "B001" }
            val res = configRepository.emitirComprobantePruebaDesarrollo(emisor, serieBoleta)
            res.fold(
                onSuccess = { msg ->
                    _uiState.update {
                        it.copy(probandoEmisionSandbox = false, resultadoPruebaSandbox = msg)
                    }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(
                            probandoEmisionSandbox = false,
                            ultimoError = e.message ?: it.ultimoError,
                            mensajeError = e.message ?: "No se pudo emitir la boleta de prueba."
                        )
                    }
                }
            )
        }
    }

    fun limpiarMensajes() {
        _uiState.update {
            it.copy(
                mensajeError = null,
                mensajeExito = null,
                resumenCorrelativosSincronizados = null,
                resultadoPruebaSandbox = null
            )
        }
    }
}
