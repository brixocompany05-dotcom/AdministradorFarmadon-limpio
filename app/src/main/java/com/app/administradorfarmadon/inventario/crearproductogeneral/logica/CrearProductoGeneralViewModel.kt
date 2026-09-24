package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ClasificadorProductoIaRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoInventario
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CrearProductoGeneralViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository: CrearProductoRepository = CrearProductoRepository()
    private val _uiState = MutableStateFlow(CrearProductoUiState())
    val uiState: StateFlow<CrearProductoUiState> = _uiState.asStateFlow()

    private var verificarCodigoJob: Job? = null
    // Blindaje anti-doble-lupa: el estado tarda un instante en propagarse y dos
    // toques rapidísimos leerían "no está pensando" los dos. El job manda.
    private var analisisJob: Job? = null
    // Nombre que se está analizando: si la persona cambia de idea a mitad del
    // viaje, se cancela (no se espera a que vuelva para descartarlo).
    // Si sigue escribiendo lo mismo, el viaje se aprovecha.
    private var nombreEnAnalisis: String = ""
    // Texto para el que ya se advirtió typo: guardarlo de nuevo es a propósito.
    private var advertenciaCategoriaPara: String? = null
    // Confirmación humana del aviso de parecido: salta el aviso una sola vez.
    private var permitirParecidoPendiente = false

    init {
        SessionManager.init(application)
        val cid = SessionManager.clienteIdGarantizado
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        _uiState.update { it.copy(clienteId = cid, usuarioActualUid = uid) }

        viewModelScope.launch {
            try {
                ProveedorRepository().observarProveedores()
                    .collect { provs ->
                        _uiState.update { state -> state.copy(proveedoresDisponibles = provs) }
                    }
            } catch (e: Exception) {
                Log.w("CrearProductoVM", "No se pudo cargar la lista de proveedores: ${e.message}")
            }
        }

        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository().observarCategorias()
                    .collect { cats ->
                        _uiState.update { state -> state.copy(categoriasDeLaFarmacia = cats) }
                    }
            } catch (e: Exception) {
                Log.w("CrearProductoVM", "No se pudo cargar el diccionario de categorías: ${e.message}")
            }
        }
    }

    /**
     * El usuario escribe tranquilamente sin que la IA compita ni dispare llamadas en segundo plano.
     */
    fun onNombreChanged(nuevoNombre: String) {
        val valorSanitizado = nuevoNombre.take(120)
        val cid = _uiState.value.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        // Cambio de idea a mitad del análisis: se cancela el viaje en curso
        // (una sola cancelación; el finally apaga el spinner). Seguir escribiendo
        // lo mismo no cancela nada: al volver se aplica a lo que siga vacío.
        if (analisisJob?.isActive == true) {
            val textoNuevo = valorSanitizado.trim().lowercase()
            val textoBase = nombreEnAnalisis.trim().lowercase()
            val cambioDeIdea = textoBase.isNotBlank() &&
                (textoNuevo.isBlank() ||
                    (!textoNuevo.startsWith(textoBase) && !textoBase.startsWith(textoNuevo)))
            if (cambioDeIdea) analisisJob?.cancel()
        }


        // DETECCIÓN INTELIGENTE: Si el usuario pistoleó un código de barras en el campo de Nombre
        val esCodigoNumerico = valorSanitizado.trim().length in 8..20 && valorSanitizado.trim().all { it.isDigit() }

        if (esCodigoNumerico) {
            viewModelScope.launch {
                try {
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val existente = repository.buscarProductoPorCodigoBarras(cid, valorSanitizado.trim(), sucursalId)
                    if (existente != null) {
                        _uiState.update {
                            it.copy(
                                productoExistenteDuplicado = existente,
                                nombre = "",
                                errores = it.errores + ("nombre" to "El código ${valorSanitizado.trim()} ya pertenece a '${existente.second}'.")
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                codigoBarras = valorSanitizado.trim(),
                                nombre = "",
                                productoExistenteDuplicado = null
                            )
                        }
                    }
                } catch (e: Exception) {
                    // La verificación previa es un aviso; si la red falla aquí, el candado
                    // atómico del guardado sigue protegiendo. Jamás convertir el fallo en
                    // "código libre" ni tumbar la app (R9).
                    android.util.Log.w("CrearProductoVM", "Verificación previa de código no disponible (se re-verifica al guardar): ${e.message}")
                }
            }
            return
        }

        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("nombre") }
            val nuevoEstado = if (state.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else state.estadoGuardado
            // Retocar el nombre limpia sugerencias pendientes pero
            // jamás destruye el principio activo ni reglas sanitarias.
            state.copy(
                nombre = valorSanitizado,
                nombreSugeridoCorregido = "",
                sugerenciaIaAplicada = false,
                mensajeErrorIa = null,
                camposRellenadosIa = emptySet(),
                errores = errores,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else state.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseFallida
            )
        }
    }

    fun ejecutarAnalisisIa() {
        val s = _uiState.value
        // Lupa bloqueada mientras piensa: ni el estado ni el dedo la reactivan.
        // No hay doble disparo aunque toquen dos veces en el mismo instante.
        if (s.clasificandoIa || analisisJob?.isActive == true) return

        val nombreLimpio = s.nombre.trim()

        if (nombreLimpio.length < 2) {
            _uiState.update {
                it.copy(
                    errores = it.errores + ("nombre" to "Ingresa el nombre del producto primero."),
                    mensajeErrorIa = null
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                clasificandoIa = true,
                mensajeErrorGuardado = null,
                mensajeErrorIa = null,
                nombreSugeridoCorregido = ""
            )
        }

        analisisJob = viewModelScope.launch {
            nombreEnAnalisis = nombreLimpio
            try {
                // Corte a los ~8 segundos, sin reintentos: si tarda, no toca nada y avisa.
                val sugerencia = kotlinx.coroutines.withTimeout(8000L) {
                    ClasificadorProductoIaRepository.clasificarProducto(nombreLimpio)
                }
                // Si la persona siguió escribiendo LO MISMO, se aplica igual
                // (solo rellena vacíos). Si cambió de idea, se descarta en silencio,
                // apagando el spinner para no dejarlo girando.
                val nombreActual = _uiState.value.nombre.trim()
                if (!nombreActual.lowercase().startsWith(nombreLimpio.lowercase())) {
                    _uiState.update { state -> state.copy(clasificandoIa = false) }
                    return@launch
                }
                if (!sugerencia.exitoIa) {
                    val causa = sugerencia.motivoFallo.ifBlank { "respuesta vacía" }
                    _uiState.update { state ->
                        state.copy(
                            clasificandoIa = false,
                            mensajeErrorIa = "No se pudo completar el análisis: $causa. Puedes llenar los campos a mano."
                        )
                    }
                    return@launch
                }
                _uiState.update { state ->
                    ReglaAplicacionIa.aplicar(state, sugerencia, nombreActual)
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                if (!_uiState.value.nombre.trim().lowercase().startsWith(nombreLimpio.lowercase())) {
                    _uiState.update { state -> state.copy(clasificandoIa = false) }
                    return@launch
                }
                android.util.Log.w("CrearProductoVM", "Análisis IA cortado por tiempo: ${e.message}")
                _uiState.update { state ->
                    state.copy(
                        clasificandoIa = false,
                        mensajeErrorIa = "No se pudo completar el análisis: tardó demasiado. Puedes llenar los campos a mano."
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                // Cancelado porque la persona cambió de idea (o se salió):
                // se apaga el spinner en silencio y se respeta la cancelación.
                // Va antes del catch genérico para no disfrazarla de fallo.
                _uiState.update { state -> state.copy(clasificandoIa = false) }
                throw e
            } catch (e: Exception) {
                if (!_uiState.value.nombre.trim().lowercase().startsWith(nombreLimpio.lowercase())) {
                    _uiState.update { state -> state.copy(clasificandoIa = false) }
                    return@launch
                }
                android.util.Log.w("CrearProductoVM", "Análisis IA falló sin tocar el formulario: ${e.message}")
                val causa = ClasificadorProductoIaRepository.causaHumana(e)
                _uiState.update { state ->
                    state.copy(
                        clasificandoIa = false,
                        mensajeErrorIa = "No se pudo completar el análisis: $causa. Puedes llenar los campos a mano."
                    )
                }
            } finally {
                // La lupa se habilita solo aquí: al tener resultado, sea éxito o no.
                // También se suelta el nombre en análisis (cierra el ciclo).
                analisisJob = null
                nombreEnAnalisis = ""
            }
        }
    }

    fun onAplicarNombreCorregido() {
        val corregido = _uiState.value.nombreSugeridoCorregido
        if (corregido.isNotBlank()) {
            _uiState.update {
                // Cambia el nombre: ciclo nuevo. El brillo del análisis anterior
                // se apaga porque correspondía al nombre viejo.
                it.copy(
                    nombre = corregido,
                    nombreSugeridoCorregido = "",
                    sugerenciaIaAplicada = false,
                    camposRellenadosIa = emptySet()
                )
            }
        }
    }

    fun onAbrirCamaraScanner(abrir: Boolean) {
        _uiState.update { it.copy(mostrarCamaraScanner = abrir) }
    }

    fun onCodigoBarrasDetectadoPorCamara(codigo: String) {
        onCodigoBarrasChanged(codigo)
        _uiState.update { it.copy(mostrarCamaraScanner = false) }
    }

    fun onCantidadContenidoChanged(valor: String) {
        val soloDigitosYPunto = valor.replace(',', '.').filter { it.isDigit() || it == '.' }
        val partes = soloDigitosYPunto.split('.')
        val limpio = if (partes.size > 2) {
            "${partes[0]}.${partes.subList(1, partes.size).joinToString("")}"
        } else {
            soloDigitosYPunto
        }.take(15)
        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("cantidadContenido") }
            val nuevoEstado = if (state.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else state.estadoGuardado
            val resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_CANTIDAD
            state.copy(
                cantidadContenido = limpio,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else state.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseFallida
            )
        }
    }

    fun onUnidadMedidaSelected(unidad: String) {
        val unitValida = CatalogoEmpaques.normalizarUnidad(unidad)
        val empCompatibles = CatalogoEmpaques.obtenerEmpaquesPorUnidad(unitValida)
        val empActual = _uiState.value.empaque
        val empSigueValido = empActual.isNotBlank() && empCompatibles.any { it.equals(empActual, ignoreCase = true) }
        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("unidadMedida") }
            val nuevoEstado = if (state.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else state.estadoGuardado
            // Si el envase se vació por incompatible, su brillo se va con él.
            var resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_UNIDAD
            if (!empSigueValido) resto = resto - ReglaAplicacionIa.CAMPO_EMPAQUE
            state.copy(
                unidadMedida = unitValida,
                empaque = if (empSigueValido) empActual else "",
                empaquesDisponibles = empCompatibles,
                unidadesDisponibles = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else state.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseFallida
            )
        }
    }

    fun onCategoriaSelected(categoria: String) {
        val catLimpia = CatalogoEmpaques.limpiarCategoria(categoria)
        // Texto distinto = ciclo de advertencia nuevo; el aviso se limpia al tocar.
        if (catLimpia != advertenciaCategoriaPara) advertenciaCategoriaPara = null
        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("categoria") }
            val nuevoEstado = if (state.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else state.estadoGuardado
            val resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_CATEGORIA
            state.copy(
                categoriaNombre = catLimpia,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                avisoCategoriaParecida = null,
                usuarioModificoManualmente = true,
                errores = errores,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else state.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseFallida
            )
        }
    }

    fun onEmpaqueSelected(empaque: String) {
        val empValido = CatalogoEmpaques.normalizarEmpaque(empaque)
        val uniCompatibles = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empValido)
        val uniActual = _uiState.value.unidadMedida
        val uniSigueValida = uniActual.isNotBlank() && uniCompatibles.any { it.equals(uniActual, ignoreCase = true) }
        val esIndivisible = CatalogoEmpaques.esEmpaqueIndivisible(empValido)
        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("empaque") }
            val nuevoEstado = if (state.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else state.estadoGuardado
            // Si la unidad se vació por incompatible, su brillo se va con ella.
            var resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_EMPAQUE
            if (!uniSigueValida) resto = resto - ReglaAplicacionIa.CAMPO_UNIDAD
            state.copy(
                empaque = empValido,
                unidadMedida = if (uniSigueValida) uniActual else "",
                empaquesDisponibles = CatalogoEmpaques.EMPAQUES_VALIDOS,
                unidadesDisponibles = uniCompatibles,
                permiteFraccionar = if (esIndivisible) false else state.permiteFraccionar,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else state.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else state.faseFallida
            )
        }
    }

    fun onProveedorSelected(provId: String, provNombre: String) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            it.copy(
                proveedorId = provId,
                proveedorNombre = provNombre,
                usuarioModificoManualmente = true,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }
    }

    fun onPrincipioActivoChanged(valor: String) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            val resto = it.camposRellenadosIa - ReglaAplicacionIa.CAMPO_PRINCIPIO
            it.copy(
                principioActivo = valor.take(100),
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else it.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }
    }

    fun onCodigoBarrasChanged(valor: String) {
        val limpio = CodigoBarraHelper.limpiar(valor).take(CodigoBarraHelper.LONGITUD_MAXIMA)
        val cid = _uiState.value.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        val errorLongitud = if (limpio.isNotBlank() && limpio.length < CodigoBarraHelper.LONGITUD_MINIMA) {
            "El código de barras debe tener al menos ${CodigoBarraHelper.LONGITUD_MINIMA} caracteres."
        } else null

        _uiState.update {
            val errores = it.errores.toMutableMap().apply {
                if (errorLongitud != null) {
                    put("codigoBarras", errorLongitud)
                } else {
                    remove("codigoBarras")
                }
            }
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            it.copy(
                codigoBarras = limpio,
                productoExistenteDuplicado = null,
                errores = errores,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }

        verificarCodigoJob?.cancel()
        if (limpio.length >= CodigoBarraHelper.LONGITUD_MINIMA) {
            verificarCodigoJob = viewModelScope.launch {
                try {
                    delay(300)
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val existente = repository.buscarProductoPorCodigoBarras(cid, limpio, sucursalId)
                    _uiState.update { state ->
                        if (existente != null) {
                            val errores = state.errores.toMutableMap().apply {
                                put("codigoBarras", "Este código ya pertenece a '${existente.second}'.")
                            }
                            state.copy(
                                productoExistenteDuplicado = existente,
                                errores = errores
                            )
                        } else {
                            val errores = state.errores.toMutableMap().apply { remove("codigoBarras") }
                            state.copy(
                                productoExistenteDuplicado = null,
                                errores = errores
                            )
                        }
                    }
                } catch (e: Exception) {
                    // Falla de red en el aviso previo: el candado atómico del guardado
                    // sigue siendo la verdad. Log real, cero maquillaje (R9).
                    android.util.Log.w("CrearProductoVM", "Verificación previa de código no disponible (se re-verifica al guardar): ${e.message}")
                }
            }
        }
    }

    fun onRequiereRecetaChanged(requiere: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            val resto = it.camposRellenadosIa - ReglaAplicacionIa.CAMPO_RECETA
            it.copy(
                requiereReceta = requiere,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else it.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }
    }

    fun onPermiteFraccionarChanged(permite: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            it.copy(
                permiteFraccionar = permite,
                usuarioModificoManualmente = true,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }
    }

    fun onEsRefrigeradoChanged(refrigerado: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoProducto.ERROR) EstadoGuardadoProducto.IDLE else it.estadoGuardado
            val resto = it.camposRellenadosIa - ReglaAplicacionIa.CAMPO_REFRI
            it.copy(
                esRefrigerado = refrigerado,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else it.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoProducto.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoProducto.IDLE) null else it.faseFallida
            )
        }
    }

    fun descartarProductoDuplicadoDetectado() {
        _uiState.update { state ->
            val erroresLimpio = state.errores.toMutableMap().apply {
                remove("codigoBarras")
                remove("nombre")
            }
            state.copy(
                productoExistenteDuplicado = null,
                codigoBarras = "",
                errores = erroresLimpio
            )
        }
    }

    fun onRegistrarOtroProducto() {
        val cid = _uiState.value.clienteId.ifBlank { SessionManager.clienteIdGarantizado }
        val uid = _uiState.value.usuarioActualUid
        val provs = _uiState.value.proveedoresDisponibles
        val cats = _uiState.value.categoriasDeLaFarmacia
        _uiState.update {
            CrearProductoUiState(
                clienteId = cid,
                usuarioActualUid = uid,
                proveedoresDisponibles = provs,
                categoriasDeLaFarmacia = cats
            )
        }
    }

    fun onReintentarGuardado() {
        guardarProducto()
    }

    /** La persona confirma que el parecido es un producto distinto: se crea. */
    fun confirmarParecidoYCrear() {
        if (_uiState.value.parecidoPorConfirmar == null) return
        permitirParecidoPendiente = true
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
        guardarProducto()
    }

    /** Revisar el nombre: se apaga el aviso sin guardar nada. */
    fun descartarParecido() {
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
    }

    /**
     * Guarda el producto. Si ocurre un error, muestra el estado de error en el panel derecho sin perder datos.
     */
    fun guardarProducto() {
        val s = _uiState.value
        if (s.estadoGuardado == EstadoGuardadoProducto.GUARDANDO) return
        // El permiso para el aviso de parecido se consume en ESTE intento.
        val permitirParecido = permitirParecidoPendiente
        permitirParecidoPendiente = false

        val errores = mutableMapOf<String, String>()
        val nombreTrim = s.nombre.trim()
        if (nombreTrim.isBlank()) {
            errores["nombre"] = "El nombre del producto es obligatorio"
        } else if (nombreTrim.length < 3) {
            errores["nombre"] = "El nombre debe tener al menos 3 caracteres"
        } else if (StructuralProductValidator.detectarBasuraEvidente(nombreTrim)) {
            errores["nombre"] = "Nombre no válido: verifica el nombre del producto"
        }

        // La categoría es OBLIGATORIA: nunca debe nacer un producto sin categoría.
        if (s.categoriaNombre.trim().isBlank()) {
            errores["categoria"] = "Elige la categoría del producto (es obligatoria)"
        } else {
            // Freno anti-typo SIN bloquear: si es nueva y está a 1-2 letras de
            // una existente, el primer toque avisa y el segundo crea. El botón
            // nunca se deshabilita: la persona manda.
            val catTexto = s.categoriaNombre.trim()
            val llaves = CatalogoEmpaques.llavesCandidatas(catTexto)
            val esNueva = s.categoriasDeLaFarmacia.none { it.id in llaves }
            if (esNueva) {
                val cercana = ReglaCategoriaNueva.cercanaA(catTexto, s.categoriasDeLaFarmacia)
                if (cercana != null && advertenciaCategoriaPara != catTexto) {
                    advertenciaCategoriaPara = catTexto
                    _uiState.update {
                        it.copy(
                            avisoCategoriaParecida = "Se parece a '${cercana.nombre}', que ya usas. Corrige el campo, o toca Guardar otra vez para crear '$catTexto'."
                        )
                    }
                    return
                }
            }
        }

        if (s.productoExistenteDuplicado != null) {
            errores["codigoBarras"] = "El código ya pertenece a '${s.productoExistenteDuplicado.second}'"
        }

        // Validación de coherencia Envase + Unidad + Cantidad (desde la ficha, no solo en Precios)
        val empTrim = s.empaque.trim()
        val uniTrim = s.unidadMedida.trim()
        val cantTrim = s.cantidadContenido.trim()
        if (empTrim.isBlank()) {
            errores["empaque"] = "Elige el envase (Caja, Frasco, Blíster...)"
        }
        if (cantTrim.isBlank()) {
            errores["cantidadContenido"] = "Indica cuántas unidades trae el envase"
        } else {
            val cantNum = cantTrim.replace(',', '.').toDoubleOrNull()
            if (cantNum == null || cantNum <= 0) {
                errores["cantidadContenido"] = "La cantidad debe ser mayor a 0"
            }
        }
        if (uniTrim.isBlank()) {
            errores["unidadMedida"] = "Elige la unidad (Tab, ml, g...)"
        }
        if (empTrim.isNotBlank() && uniTrim.isNotBlank()) {
            val familia = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.detectarFamiliaFisica(empTrim, uniTrim)
            val empOk = familia.empaquesCompatibles.any { it.equals(empTrim, ignoreCase = true) }
            val uniOk = familia.unidadesCompatibles.any { it.equals(uniTrim, ignoreCase = true) }
            if (!empOk || !uniOk) {
                errores["empaque"] = "Envase y unidad no combinan. Para $uniTrim usa: ${familia.empaquesCompatibles.take(3).joinToString(", ")}"
            }
        }

        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, estadoGuardado = EstadoGuardadoProducto.IDLE) }
            return
        }

        val nombreSanitizado = nombreTrim.split("\\s+".toRegex())
            .filter { it.isNotBlank() }
            .joinToString(" ") { p ->
                p.lowercase().replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }

        val empaqueFinal = CatalogoEmpaques.normalizarEmpaque(s.empaque)
        val categoriaFinal = CatalogoEmpaques.limpiarCategoria(s.categoriaNombre)
        val medidaFinal = s.medidaConcentracion
        // Sin tipo en el formulario: es medicamento solo por sus campos.
        // Se guarda el valor canónico para compatibilidad con la nube.
        val tipoFinal = if (s.esMedicamento) "MEDICAMENTO" else "GENERAL"

        val cidFinal = s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }
        val sucursalIdFinal = SessionManager.sucursalIdEfectiva
        val producto = ProductoInventario(
            clienteId = cidFinal,
            nombre = nombreSanitizado,
            principioActivo = s.principioActivo.trim(),
            codigoBarras = s.codigoBarras.trim(),
            tipoProducto = tipoFinal,
            categoriaNombre = categoriaFinal,
            proveedorId = s.proveedorId.trim(),
            proveedorNombre = s.proveedorNombre.trim(),
            empaque = empaqueFinal,
            contenido = s.cantidadContenido.trim(),
            contenidoUnidad = s.unidadMedida.trim(),
            medidaConcentracion = medidaFinal,
            requiereReceta = if (s.esMedicamento) s.requiereReceta else false,
            esRefrigerado = if (s.esMedicamento) s.esRefrigerado else false,
            permiteFraccionar = if (CatalogoEmpaques.esEmpaqueIndivisible(empaqueFinal)) false else s.permiteFraccionar,
            clasificacionControl = if (s.esMedicamento) s.clasificacionControl else "VENTA_LIBRE"
        )

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoProducto.GUARDANDO,
                    mensajeErrorGuardado = null,
                    faseVerificacionActual = null,
                    fasesCompletadas = emptyList(),
                    faseFallida = null
                )
            }
            try {
                val nuevoId = repository.guardarProducto(producto, sucursalIdFinal, permitirParecido) { fase ->
                    _uiState.update { est ->
                        // Solo avanza: un aviso repetido o fuera de orden jamás
                        // pinta un paso como logrado ni retrocede el checklist.
                        val ordinalActual = est.faseVerificacionActual?.ordinal ?: -1
                        if (fase.ordinal <= ordinalActual || est.fasesCompletadas.contains(fase)) {
                            est
                        } else {
                            est.copy(
                                fasesCompletadas = est.fasesCompletadas + listOfNotNull(est.faseVerificacionActual),
                                faseVerificacionActual = fase
                            )
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        estadoGuardado = EstadoGuardadoProducto.EXITO,
                        productoGuardadoId = nuevoId,
                        productoGuardadoNombre = nombreSanitizado,
                        // El checklist se cierra completo: el último paso también ocurrió.
                        fasesCompletadas = it.fasesCompletadas + listOfNotNull(it.faseVerificacionActual),
                        faseVerificacionActual = null,
                        faseFallida = null
                    )
                }
            } catch (e: IdentidadParecidaException) {
                // Aviso, no error: el formulario sigue intacto y la persona decide.
                _uiState.update {
                    it.copy(
                        estadoGuardado = EstadoGuardadoProducto.IDLE,
                        mensajeErrorGuardado = null,
                        faseVerificacionActual = null,
                        fasesCompletadas = emptyList(),
                        faseFallida = null,
                        parecidoPorConfirmar = e.similar
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        estadoGuardado = EstadoGuardadoProducto.ERROR,
                        mensajeErrorGuardado = e.message ?: "No se pudo conectar con el servidor. Revisa tu conexión.",
                        // El paso que estaba en curso es el que falló: se muestra en rojo.
                        faseFallida = it.faseVerificacionActual,
                        faseVerificacionActual = null
                    )
                }
            }
        }
    }
}
