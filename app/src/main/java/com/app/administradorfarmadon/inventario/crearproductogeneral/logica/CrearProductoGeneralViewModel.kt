package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import android.app.Application
import android.util.Log
import com.app.administradorfarmadon.inventario.compartido.logica.ErrorNube
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.LaboratorioGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.PrincipioActivoGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
import com.app.administradorfarmadon.inventario.compartido.logica.CampoFichaFarmaceutica
import com.app.administradorfarmadon.inventario.compartido.logica.ValidadorFichaFarmaceutica
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.compartido.logica.StructuralProductValidator
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.ProductosCreadosRecientes
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ClasificadorProductoIaRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.PresentacionSugeridaIa
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ProductoIaSugerencia
import com.app.administradorfarmadon.inventario.compartido.datos.ProductoInventario
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ResultadoBusquedaOtraSede
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CrearProductoGeneralViewModel(
    application: Application
) : AndroidViewModel(application) {

    private companion object {
        /** La semilla de catálogos globales corre una vez por proceso. */
        @Volatile
        private var semillaGlobalHecha = false
    }

    private val repository: CrearProductoRepository = CrearProductoRepository()
    // Identidad estable del borrador: sobrevive a reintentos y giros de pantalla.
    private val _uiState = MutableStateFlow(
        CrearProductoUiState(productoIdBorrador = java.util.UUID.randomUUID().toString())
    )
    val uiState: StateFlow<CrearProductoUiState> = _uiState.asStateFlow()

    private var verificarCodigoJob: Job? = null
    // Blindaje anti-doble-lupa: el estado tarda un instante en propagarse y dos
    // toques rapidísimos leerían "no está pensando" los dos. El job manda.
    private var analisisJob: Job? = null
    // Control del guardado en segundo plano: permite cancelar si la red demora o si el usuario pide volver.
    private var guardadoJob: Job? = null
    // Nombre que se está analizando: si la persona cambia de idea a mitad del
    // viaje, se cancela (no se espera a que vuelva para descartarlo).
    // Si sigue escribiendo lo mismo, el viaje se aprovecha.
    private var nombreEnAnalisis: String = ""
    // Turno de la última verificación de código pedida (pistoleo en el nombre
    // o campo de código): las respuestas viejas se descartan en silencio para
    // no pisar el aviso más nuevo. La decisión vive en GuardasCrearProducto.
    private var secuenciaVerificacionCodigo: Int = 0
    // Código con el que se abrió la ficha desde la pistola de Inventario: se
    // escribe una sola vez para que un giro de pantalla no pise lo corregido.
    private var codigoInicialEscaneadoAplicado: Boolean = false
    private var nombreInicialSugeridoAplicado: Boolean = false
    private var copiaDuplicadoAplicada: Boolean = false

    init {
        SessionManager.init(application)
        val cid = SessionManager.clienteIdGarantizado
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: ""
        _uiState.update { it.copy(clienteId = cid, usuarioActualUid = uid) }

        // Catálogos vivos: el estado viaja solo (caché, red, reconexión) y la
        // pantalla decide qué dibujar. Nunca se convierte un fallo en lista vacía.
        viewModelScope.launch {
            try {
                ProveedorRepository().observarProveedoresEstado().collect { estado ->
                    _uiState.update { state -> state.copy(estadoProveedores = estado) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo observar la lista de proveedores: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        estadoProveedores = EstadoCatalogo.SinAcceso(
                            "No se pudo cargar la lista de proveedores. Avisa a soporte."
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository()
                    .observarCategoriasEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoCategorias = estado) }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo observar el diccionario de categorías: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        estadoCategorias = EstadoCatalogo.SinAcceso(
                            "No se pudo cargar el diccionario de categorías. Avisa a soporte."
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaGlobalRepository()
                    .observarCategoriasGlobalesEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoCategoriasGlobales = estado) }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo observar el catálogo global de categorías: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        estadoCategoriasGlobales = EstadoCatalogo.SinAcceso(
                            "No se pudo cargar el catálogo global de categorías. Avisa a soporte."
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.PrincipioActivoGlobalRepository()
                    .observarPrincipiosActivosEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoPrincipiosActivosGlobales = estado) }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo observar el catálogo global de principios activos: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        estadoPrincipiosActivosGlobales = EstadoCatalogo.SinAcceso(
                            "No se pudo cargar el catálogo global de principios activos. Avisa a soporte."
                        )
                    )
                }
            }
        }

        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.LaboratorioGlobalRepository()
                    .observarLaboratoriosEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoLaboratoriosGlobales = estado) }
                    }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo observar el catálogo global de laboratorios: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        estadoLaboratoriosGlobales = EstadoCatalogo.SinAcceso(
                            "No se pudo cargar el catálogo global de laboratorios. Avisa a soporte."
                        )
                    )
                }
            }
        }

        sembrarCatalogosGlobalesSiHaceFalta()
    }

    /**
     * Alimenta los catálogos globales con lo que ya existe en esta farmacia.
     *
     * Se ejecuta una vez por proceso, sin bloquear la pantalla y sin tocar los
     * productos: solo crea en el vocabulario común los principios, categorías
     * y laboratorios que faltan. Si falla, la ficha sigue funcionando.
     */
    private fun sembrarCatalogosGlobalesSiHaceFalta() {
        if (semillaGlobalHecha) return
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) return
        semillaGlobalHecha = true
        viewModelScope.launch {
            runCatching {
                PrincipioActivoGlobalRepository().sembrarDesdeFarmacia(clienteId)
            }.onFailure {
                Log.w("CrearProductoVM", "Semilla de principios no crítica: ${it.message}")
            }
            runCatching {
                CategoriaGlobalRepository().sembrarDesdeFarmacia(clienteId)
            }.onFailure {
                Log.w("CrearProductoVM", "Semilla de categorías no crítica: ${it.message}")
            }
            runCatching {
                LaboratorioGlobalRepository().sembrarDesdeFarmacia(clienteId)
            }.onFailure {
                Log.w("CrearProductoVM", "Semilla de laboratorios no crítica: ${it.message}")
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


        // DETECCIÓN INTELIGENTE: solo si el campo recibió un código de golpe
        // (lector o pegado), no cuando una persona teclea un nombre numérico.
        val esCodigoNumerico = GuardasFichaProducto.esCodigoBarrasEscaneadoEnNombre(
            nombreNuevo = valorSanitizado,
            nombreAnterior = _uiState.value.nombre
        )

        if (esCodigoNumerico) {
            val secuencia = ++secuenciaVerificacionCodigo
            viewModelScope.launch {
                try {
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val existente = repository.buscarProductoPorCodigoBarras(cid, valorSanitizado.trim(), sucursalId)
                    if (!GuardasFichaProducto.esRespuestaVerificacionVigente(secuencia, secuenciaVerificacionCodigo)) return@launch
                    if (existente != null) {
                        _uiState.update {
                            it.copy(
                                productoExistenteDuplicado = existente,
                                fichaOtraSede = null,
                                nombre = "",
                                sugerenciaPendienteIa = null,
                                errores = it.errores + ("nombre" to "El código ${valorSanitizado.trim()} ya pertenece a '${existente.second}'.")
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                codigoBarras = valorSanitizado.trim(),
                                nombre = "",
                                productoExistenteDuplicado = null,
                                sugerenciaPendienteIa = null,
                                errores = GuardasFichaProducto.erroresTrasCodigoLibre(it.errores)
                            )
                        }
                        // El código quedó libre en esta sede: puede ser el mismo
                        // producto que ya se vende en otra sede del negocio.
                        ofrecerFichaDeOtraSede(cid, valorSanitizado.trim(), sucursalId, secuencia)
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
            // Retocar el nombre limpia sugerencias pendientes pero
            // jamás destruye el principio activo ni reglas sanitarias.
            state.copy(
                nombre = valorSanitizado,
                nombreSugeridoCorregido = "",
                sugerenciaIaAplicada = false,
                mensajeErrorIa = null,
                camposRellenadosIa = emptySet(),
                presentacionesSugeridasIa = emptyList(),
                // Si había una propuesta flotante, ya no corresponde al nombre.
                sugerenciaPendienteIa = null,
                errores = errores,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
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
                nombreSugeridoCorregido = "",
                // Un análisis nuevo reemplaza cualquier tarjeta anterior.
                sugerenciaPendienteIa = null
            )
        }

        analisisJob = viewModelScope.launch {
            nombreEnAnalisis = nombreLimpio
            try {
                // La ayuda recibe el vocabulario de categorías de esta farmacia:
                // así reutiliza las que ya existen en vez de inventar variantes.
                val categoriasDeLaFarmacia = _uiState.value.categoriasDeLaFarmacia.map { it.nombre }
                // Corte a los ~8 segundos, sin reintentos: si tarda, no toca nada y avisa.
                val sugerencia = kotlinx.coroutines.withTimeout(8000L) {
                    ClasificadorProductoIaRepository.clasificarProducto(nombreLimpio, categoriasDeLaFarmacia)
                }
                // Si la persona siguió escribiendo LO MISMO, se propone igual.
                // Si cambió de idea, se descarta en silencio, apagando el spinner
                // para no dejarlo girando.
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
                // La ayuda no toca la ficha: deja su propuesta en una tarjeta y la
                // persona decide con "Usar" o "Descartar". Si no trae nada real,
                // se dice con honestidad en vez de fingir que hizo algo.
                if (!sugerenciaAportaDatos(sugerencia, nombreActual)) {
                    _uiState.update { state ->
                        state.copy(
                            clasificandoIa = false,
                            sugerenciaPendienteIa = null,
                            mensajeErrorIa = "La ayuda no reconoció este nombre. Puedes llenar los campos a mano."
                        )
                    }
                    return@launch
                }
                _uiState.update { state ->
                    state.copy(
                        clasificandoIa = false,
                        mensajeErrorIa = null,
                        sugerenciaPendienteIa = sugerencia
                    )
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

    /**
     * La persona toca "Usar" en la tarjeta flotante de la ayuda.
     *
     * Aplica la propuesta a los campos VACÍOS (lo escrito a mano manda) y, si la
     * ayuda corrigió el nombre, lo corrige: lo hizo después de verlo y tocarlo.
     * Cierra la tarjeta y deja el brillo de lo rellenado.
     */
    fun aplicarSugerenciaIa() {
        val s = _uiState.value
        val sugerencia = s.sugerenciaPendienteIa ?: return
        _uiState.update { estado ->
            val aplicada = ReglaAplicacionIa.aplicar(
                estado.copy(sugerenciaPendienteIa = null),
                sugerencia,
                estado.nombre.trim()
            )
            val nombreCorregido = aplicada.nombreSugeridoCorregido
            if (nombreCorregido.isNotBlank()) {
                aplicada.copy(nombre = nombreCorregido, nombreSugeridoCorregido = "")
            } else {
                aplicada
            }
        }
    }

    /**
     * La persona toca "Descartar" en la tarjeta de la ayuda.
     *
     * No cambia nada: la propuesta desaparece y el formulario sigue como estaba.
     */
    fun descartarSugerenciaIa() {
        _uiState.update { it.copy(sugerenciaPendienteIa = null) }
    }

    /**
     * Dice si la respuesta de la ayuda trae algo real que ofrecer.
     *
     * Una respuesta vacía, o que solo repite el mismo nombre, no merece una
     * tarjeta: se avisa que no reconoció el nombre, sin inventar datos.
     *
     * @param sugerencia Respuesta de la ayuda.
     * @param nombreActual Nombre que escribió la persona.
     * @return true si hay algo que proponer.
     */
    private fun sugerenciaAportaDatos(
        sugerencia: ProductoIaSugerencia,
        nombreActual: String
    ): Boolean =
        (sugerencia.nombreComercialSugerido.isNotBlank() &&
            !sugerencia.nombreComercialSugerido.equals(nombreActual, ignoreCase = true)) ||
            (sugerencia.nombreCorregido.isNotBlank() &&
                !sugerencia.nombreCorregido.equals(nombreActual, ignoreCase = true)) ||
            sugerencia.categoriaNombre.isNotBlank() ||
            sugerencia.principioActivo.isNotBlank() ||
            sugerencia.empaque.isNotBlank() ||
            sugerencia.cantidadContenido.isNotBlank() ||
            sugerencia.unidadMedida.isNotBlank() ||
            sugerencia.requiereReceta ||
            sugerencia.esRefrigerado ||
            sugerencia.presentacionesSugeridas.isNotEmpty() ||
            sugerencia.clasificacionControl.uppercase() !in listOf("", "VENTA_LIBRE")

    /**
     * La persona elige una presentación que ofreció la ayuda.
     *
     * Completa envase, cantidad y unidad pasando por las mismas puertas que
     * llenar a mano (una sola dueña por campo) y retira las opciones. Si las
     * opciones ya no están visibles, no hace nada: un doble toque jamás aplica
     * dos veces.
     *
     * @param sugerida Presentación elegida por la persona.
     */
    fun onElegirPresentacionSugerida(sugerida: PresentacionSugeridaIa) {
        if (!_uiState.value.mostrarSugerenciasPresentacion) return
        // Primero manda la pareja envase + unidad; la cantidad se normaliza
        // después, con la unidad definitiva, para no recortar decimales contra
        // una unidad vieja.
        onEmpaqueSelected(sugerida.empaque, sugerida.unidadMedida)
        onUnidadMedidaSelected(sugerida.unidadMedida)
        onCantidadContenidoChanged(sugerida.cantidadContenido)
        _uiState.update { it.copy(presentacionesSugeridasIa = emptyList()) }
    }

    /**
     * La persona cierra las presentaciones ofrecidas sin elegir ninguna.
     *
     * Las opciones desaparecen y el formulario queda intacto para seguir
     * llenando a mano. Nada se bloquea y nada vuelve a insistir.
     */
    fun onDescartarSugerenciasPresentacion() {
        _uiState.update { it.copy(presentacionesSugeridasIa = emptyList()) }
    }

    /**
     * Un lector ya entregó el código de barras de esta ficha nueva.
     *
     * Es la puerta única de un código que llega escaneado: la usa la pistola
     * física (la ráfaga la detecta [tecladoFisicoCrearProducto] y llega aquí)
     * y también la pistola de Inventario cuando el código no era de ningún
     * producto y la persona aceptó crearlo. Escribe el campo con la misma
     * validación de duplicados y dispara la búsqueda automática en otras
     * sedes.
     *
     * El nombre escrito NUNCA se recorta por un escaneo: la ráfaga de la
     * pistola no se escribe en los campos (la detecta el teclado físico y la
     * vuelca aquí completa); si aun así el código quedó pegado al nombre,
     * [GuardasFichaProducto.nombreTrasEscaneo] lo retira. Esa regla vive en
     * [GuardasFichaProducto] para poder probarse sin Firebase.
     *
     * @param codigo Código leído por el lector.
     */
    fun onCodigoBarrasDetectado(codigo: String) {
        onCodigoBarrasChanged(codigo)
        _uiState.update {
            it.copy(
                nombre = GuardasFichaProducto.nombreTrasEscaneo(it.nombre, codigo)
            )
        }
    }

    /**
     * Escribe el código con el que se abrió esta ficha desde Inventario, UNA
     * sola vez.
     *
     * La navegación lo pide al entrar y también cuando la tablet gira; sin esta
     * guarda, un giro volvería a escribir el código escaneado encima del que la
     * persona acaba de corregir a mano (R14). Un escaneo real siempre usa
     * [onCodigoBarrasDetectado], que sí escribe lo último que leyó el lector.
     *
     * @param codigo Código con el que se abrió la ficha nueva.
     */
    fun onCodigoInicialEscaneado(codigo: String) {
        if (codigoInicialEscaneadoAplicado) return
        codigoInicialEscaneadoAplicado = true
        onCodigoBarrasDetectado(codigo)
    }

    /** Prellena una única vez el nombre cuando la ficha nace desde Demanda perdida (R33). */
    fun onNombreInicialSugerido(nombre: String) {
        if (nombreInicialSugeridoAplicado) return
        val limpio = nombre.trim()
        if (limpio.isBlank()) return
        nombreInicialSugeridoAplicado = true
        if (_uiState.value.nombre.isBlank()) {
            onNombreChanged(limpio)
        }
    }

    /**
     * Precarga una copia de un producto existente (botón «Duplicar» de la
     * ficha): identidad y presentación de nacimiento, sin stock, sin lotes
     * y **sin código de barras** — el duplicado captura el suyo al guardarse.
     * Una sola vez por apertura: un giro no pisa lo ya editado a mano.
     *
     * @param productoId Id del producto de esta sede que se copia.
     */
    fun cargarCopiaParaDuplicar(productoId: String) {
        if (copiaDuplicadoAplicada || productoId.isBlank()) return
        copiaDuplicadoAplicada = true
        viewModelScope.launch {
            try {
                val ficha = repository.leerFichaParaDuplicar(productoId) ?: return@launch
                val envase = ficha.envaseCanonico
                _uiState.update { estado ->
                    estado.copy(
                        nombre = ficha.nombre,
                        principioActivo = ficha.principioActivo,
                        principiosActivosAdicionales = ficha.principiosActivos.drop(1),
                        laboratorio = ficha.laboratorio,
                        concentracionFarmaceutica = ficha.concentracionFarmaceutica,
                        formaFarmaceutica = ficha.formaFarmaceutica,
                        registroSanitario = ficha.registroSanitario,
                        categoriaNombre = ficha.categoriaNombre,
                        empaque = envase.empaque,
                        cantidadContenido = if (envase.cantidad > 0.0) {
                            if (envase.cantidad % 1.0 == 0.0) {
                                envase.cantidad.toLong().toString()
                            } else {
                                envase.cantidad.toString()
                            }
                        } else {
                            estado.cantidadContenido
                        },
                        unidadMedida = envase.unidadMedida,
                        requiereReceta = ficha.requiereReceta,
                        esRefrigerado = ficha.esRefrigerado,
                        clasificacionControl = ficha.clasificacionControl,
                        condicionComercial = ficha.condicionComercial,
                        precioVentaTexto = if (ficha.precioVenta > 0.0) {
                            String.format(java.util.Locale.US, "%.2f", ficha.precioVenta)
                        } else {
                            estado.precioVentaTexto
                        },
                        errores = emptyMap()
                    )
                }
                if (ficha.proveedorId.isNotBlank()) {
                    onProveedorSelected(ficha.proveedorId, ficha.proveedorNombre)
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                // La ficha queda en blanco: crear desde cero sigue disponible.
            }
        }
    }

    fun onCantidadContenidoChanged(valor: String) {
        // Una sola dueña de la limpieza (CatalogoEmpaques.normalizarCantidad):
        // la usan este campo y la ayuda, para que lo escrito a mano y lo
        // sugerido por la IA terminen exactamente igual.
        val stateActual = _uiState.value
        val limpio = CatalogoEmpaques.normalizarCantidad(valor, stateActual.unidadMedida)
        _uiState.update { state ->
            val errores = state.errores.toMutableMap().apply { remove("cantidadContenido") }
            val resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_CANTIDAD
            val puedeFraccionar = CatalogoEmpaques.permiteFraccionarPresentacion(
                state.empaque,
                state.unidadMedida,
                limpio
            )
            state.copy(
                cantidadContenido = limpio,
                permiteFraccionar = if (!puedeFraccionar) false else state.permiteFraccionar,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Elige la unidad del contenido sin tocar el envase.
     *
     * El envase es la decisión padre: la unidad solo se acepta si combina con
     * él y con la forma farmacéutica. Si no combina, no se aplica: el envase
     * se queda como está. La cantidad escrita tampoco se toca ni se agrega un
     * aviso nuevo; la validación normal de la ficha sigue siendo la única que
     * habla cuando hace falta.
     *
     * @param unidad Unidad elegida en el selector.
     */
    fun onUnidadMedidaSelected(unidad: String) {
        val unitValida = CatalogoEmpaques.normalizarUnidad(unidad)
        if (unitValida.isBlank()) return
        _uiState.update { state ->
            val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
                empaque = state.empaque,
                esMedicamento = state.esMedicamento,
                formaFarmaceutica = state.formaFarmaceutica
            )
            // La unidad no manda sobre el envase: si no combina, no se aplica.
            if (compatibles.none { it.equals(unitValida, ignoreCase = true) }) return@update state

            val cambiaUnidad = !unitValida.equals(state.unidadMedida.trim(), ignoreCase = true)
            val cantidadFinal = state.cantidadContenido
            val errores = state.errores.toMutableMap().apply {
                remove("unidadMedida")
                remove("formaFarmaceutica")
                // El error anterior era para la unidad vieja; se limpia sin
                // inventar un aviso nuevo.
                if (cambiaUnidad) remove("cantidadContenido")
            }
            val puedeFraccionar = CatalogoEmpaques.permiteFraccionarPresentacion(
                state.empaque,
                unitValida,
                cantidadFinal
            )
            val resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_UNIDAD
            state.copy(
                unidadMedida = unitValida,
                cantidadContenido = cantidadFinal,
                permiteFraccionar = if (!puedeFraccionar) false else state.permiteFraccionar,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    fun onCategoriaSelected(categoria: String) {
        // El tope vive en el catálogo (dueño único); el campo ya impide escribir
        // de más, así que aquí solo se protege el estado.
        val catTexto = categoria.take(CatalogoEmpaques.LONGITUD_MAXIMA_CATEGORIA)
        _uiState.update { state ->
            // Texto distinto = ciclo de advertencia nuevo; el aviso se limpia al tocar.
            val advertencia = if (catTexto != state.advertenciaCategoriaPara) null else state.advertenciaCategoriaPara
            val errores = state.errores.toMutableMap().apply { remove("categoria") }
            val resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_CATEGORIA
            state.copy(
                categoriaNombre = catTexto,
                advertenciaCategoriaPara = advertencia,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                avisoCategoriaParecida = null,
                usuarioModificoManualmente = true,
                errores = errores
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Elige el envase y deja la unidad coherente con él.
     *
     * El envase es la decisión padre: nunca se filtra por la unidad ni se
     * borra cuando la unidad no combina. La unidad actual se conserva si sigue
     * sirviendo para el envase nuevo; si deja de servir, se limpia para que la
     * persona elija. No se autoelige otra unidad ni se agrega un aviso nuevo a
     * la pantalla. La cantidad escrita se conserva tal como está.
     *
     * @param empaque Envase elegido por la persona.
     * @param unidadSugerida Unidad que propone el selector para ese envase.
     */
    fun onEmpaqueSelected(empaque: String, unidadSugerida: String = "") {
        val empValido = CatalogoEmpaques.normalizarEmpaque(empaque)
        if (empValido.isBlank()) return
        _uiState.update { state ->
            val compatibles = ReglaSeleccionPresentacion.unidadesCompatibles(
                empaque = empValido,
                esMedicamento = state.esMedicamento,
                formaFarmaceutica = state.formaFarmaceutica
            )
            val unidadFinal = ReglaSeleccionPresentacion.unidadQueQueda(
                unidadActual = state.unidadMedida,
                unidadSugerida = unidadSugerida,
                unidadesCompatibles = compatibles
            )
            val cambiaUnidad = !unidadFinal.equals(state.unidadMedida.trim(), ignoreCase = true)
            // La cantidad escrita nunca se toca por cambiar de envase: si la
            // unidad queda vacía, la persona la elige y el número sigue ahí.
            val cantidadFinal = if (cambiaUnidad) {
                state.cantidadContenido
            } else {
                CatalogoEmpaques.normalizarCantidad(state.cantidadContenido, unidadFinal)
            }
            val errores = state.errores.toMutableMap().apply {
                remove("empaque")
                remove("formaFarmaceutica")
                // El error anterior era para la unidad vieja; se limpia sin
                // inventar un aviso nuevo.
                if (cambiaUnidad) remove("cantidadContenido")
            }
            val puedeFraccionar = CatalogoEmpaques.permiteFraccionarPresentacion(
                empValido,
                unidadFinal,
                cantidadFinal
            )
            // Si la unidad se reemplazó por incompatible, su brillo se va con ella.
            var resto = state.camposRellenadosIa - ReglaAplicacionIa.CAMPO_EMPAQUE
            if (cambiaUnidad) resto = resto - ReglaAplicacionIa.CAMPO_UNIDAD
            state.copy(
                empaque = empValido,
                unidadMedida = unidadFinal,
                cantidadContenido = cantidadFinal,
                permiteFraccionar = if (!puedeFraccionar) false else state.permiteFraccionar,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else state.sugerenciaIaAplicada,
                usuarioModificoManualmente = true,
                errores = errores,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    fun onProveedorSelected(provId: String, provNombre: String) {
        _uiState.update {
            it.copy(
                proveedorId = provId,
                proveedorNombre = provNombre,
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Escribe el nombre del principio activo de la ficha.
     *
     * El principio se elige del catálogo global, así que su id solo sobrevive
     * mientras el nombre siga escrito. Si la persona borra el principio y no
     * quedan adicionales, los datos sanitarios de la ficha se limpian juntos
     * para que el formulario vuelva a producto general sin campos médicos
     * colgados en pantalla (R7/R25).
     *
     * @param valor Nombre canónico del principio elegido.
     */
    fun onPrincipioActivoChanged(valor: String) {
        _uiState.update {
            val limpio = valor.take(100)
            val sinPrincipios = limpio.isBlank() && it.principiosActivosAdicionales.isEmpty()
            val nombreCambio = !limpio.equals(it.principioActivo.trim(), ignoreCase = true)
            var resto = it.camposRellenadosIa - ReglaAplicacionIa.CAMPO_PRINCIPIO
            if (sinPrincipios) {
                resto = resto - ReglaAplicacionIa.CAMPO_CLASIFICACION - ReglaAplicacionIa.CAMPO_REFRI
            }
            val erroresMedicos = setOf(
                "principioActivo",
                "concentracionFarmaceutica",
                "formaFarmaceutica",
                "registroSanitario",
                "principiosAdicionales",
                "condicionComercial",
                "condicionVenta",
                "laboratorio"
            )
            it.copy(
                principioActivo = limpio,
                // Un nombre distinto invalida el id del catálogo anterior: la
                // identidad del principio no puede quedar mezclada. El selector
                // del catálogo vuelve a fijar el id correcto después.
                principioActivoId = if (limpio.isBlank() || nombreCambio) "" else it.principioActivoId,
                concentracionFarmaceutica = if (sinPrincipios) "" else it.concentracionFarmaceutica,
                formaFarmaceutica = if (sinPrincipios) "" else it.formaFarmaceutica,
                registroSanitario = if (sinPrincipios) "" else it.registroSanitario,
                laboratorio = if (sinPrincipios) "" else it.laboratorio,
                requiereReceta = if (sinPrincipios) false else it.requiereReceta,
                esRefrigerado = if (sinPrincipios) false else it.esRefrigerado,
                clasificacionControl = if (sinPrincipios) "" else it.clasificacionControl,
                condicionComercial = if (sinPrincipios) "" else it.condicionComercial,
                errores = if (sinPrincipios) it.errores - erroresMedicos else it.errores - "principioActivo",
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else it.sugerenciaIaAplicada,
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Alterna explícitamente entre producto general y medicamento desde el selector segmentado Apple.
     * Si se cambia a producto general, limpia en cascada todos los campos clínicos (R25).
     */
    fun onCambiarModoMedicamento(esMedicamento: Boolean) {
        if (!esMedicamento) {
            _uiState.update { state ->
                val camposClinicosIa = setOf(
                    ReglaAplicacionIa.CAMPO_PRINCIPIO,
                    ReglaAplicacionIa.CAMPO_CLASIFICACION,
                    ReglaAplicacionIa.CAMPO_REFRI
                )
                val restoIa = state.camposRellenadosIa - camposClinicosIa
                state.copy(
                    esMedicamentoManual = false,
                    principioActivo = "",
                    principioActivoId = "",
                    principiosActivosAdicionales = emptyList(),
                    laboratorio = "",
                    concentracionFarmaceutica = "",
                    formaFarmaceutica = "",
                    condicionComercial = "",
                    requiereReceta = false,
                    esRefrigerado = false,
                    clasificacionControl = "",
                    registroSanitario = "",
                    camposRellenadosIa = restoIa,
                    sugerenciaIaAplicada = if (restoIa.isEmpty()) false else state.sugerenciaIaAplicada,
                    errores = state.errores - setOf(
                        "principioActivo",
                        "principiosAdicionales",
                        "concentracion",
                        "concentracionFarmaceutica",
                        "formaFarmaceutica",
                        "laboratorio",
                        "registroSanitario",
                        "condicionComercial",
                        "condicionVenta",
                        "clasificacionControl"
                    )
                ).limpiarEstadoGuardado()
            }
        } else {
            _uiState.update { it.copy(esMedicamentoManual = true).limpiarEstadoGuardado() }
        }
    }

    /**
     * Registra el laboratorio/fabricante escrito por la persona.
     *
     * Es obligatorio para medicamentos: la ficha no nace sin fabricante. Un
     * producto general no lo lleva. Sí es el dato que permite crear una segunda
     * marca con el mismo nombre y presentación sin renombrar el producto.
     */
    fun onLaboratorioChanged(valor: String) {
        _uiState.update {
            it.copy(
                laboratorio = valor.take(80),
                errores = it.errores - "laboratorio",
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Elige un principio activo del catálogo global.
     *
     * El texto canónico se escribe en el mismo campo de siempre para que la
     * ficha, la IA y el guardado no cambien de contrato. El catálogo es solo
     * el origen del nombre; el producto sigue guardando su concentración.
     *
     * @param nombre Nombre canónico devuelto por el catálogo.
     */
    fun onPrincipioActivoGlobalSelected(principio: PrincipioActivoGlobal) {
        // Primero se escribe el nombre (eso limpia cualquier id viejo) y luego
        // se fija el id real del catálogo. Nunca al revés.
        onPrincipioActivoChanged(principio.nombre)
        _uiState.update {
            it.copy(principioActivoId = principio.id, errorPrincipioActivoGlobal = null)
        }
    }

    /**
     * Agrega un principio activo adicional a la ficha.
     *
     * El primero sigue siendo el principal; los adicionales se guardan en la
     * lista con su propia concentración y sin duplicar nombres.
     *
     * @param principio Principio elegido del catálogo global.
     */
    fun onAgregarPrincipioActivo(principio: PrincipioActivoGlobal) {
        val nombre = principio.nombre.trim()
        if (nombre.isBlank()) return
        _uiState.update { estado ->
            val yaEsta = estado.principioActivo.equals(nombre, ignoreCase = true) ||
                estado.principiosActivosAdicionales.any { it.nombre.equals(nombre, ignoreCase = true) }
            if (yaEsta) {
                estado.copy(errorPrincipioActivoGlobal = "\"$nombre\" ya está en esta ficha.")
            } else if (estado.principiosActivosAdicionales.size >= 4) {
                estado.copy(errorPrincipioActivoGlobal = "Máximo 5 principios activos por ficha.")
            } else {
                estado.copy(
                    principiosActivosAdicionales = estado.principiosActivosAdicionales + PrincipioActivoProducto(
                        principioId = principio.id,
                        nombre = nombre,
                        concentracion = "",
                        principal = false
                    ),
                    errorPrincipioActivoGlobal = null,
                    usuarioModificoManualmente = true
                ).limpiarEstadoGuardado()
            }
        }
    }

    /**
     * Quita el principio activo principal de la ficha.
     *
     * Si la ficha tenía principios adicionales agregados, el primero de ellos
     * es promovido automáticamente a principal (con su concentración e id)
     * para mantener la coherencia clínica de la ficha (R25).
     * Si no quedaba ningún principio adicional, se limpian los campos sanitarios.
     */
    fun onQuitarPrincipioActivoPrincipal() {
        _uiState.update { estado ->
            val adicionales = estado.principiosActivosAdicionales
            if (adicionales.isNotEmpty()) {
                val nuevoPrincipal = adicionales.first()
                estado.copy(
                    principioActivo = nuevoPrincipal.nombre,
                    principioActivoId = nuevoPrincipal.principioId,
                    concentracionFarmaceutica = nuevoPrincipal.concentracion,
                    principiosActivosAdicionales = adicionales.drop(1),
                    errorPrincipioActivoGlobal = null,
                    usuarioModificoManualmente = true
                ).limpiarEstadoGuardado()
            } else {
                val erroresMedicos = setOf(
                    "principioActivo",
                    "concentracionFarmaceutica",
                    "formaFarmaceutica",
                    "registroSanitario",
                    "principiosAdicionales",
                    "condicionComercial",
                    "condicionVenta",
                    "laboratorio"
                )
                estado.copy(
                    principioActivo = "",
                    principioActivoId = "",
                    concentracionFarmaceutica = "",
                    formaFarmaceutica = "",
                    registroSanitario = "",
                    laboratorio = "",
                    requiereReceta = false,
                    esRefrigerado = false,
                    clasificacionControl = "",
                    condicionComercial = "",
                    errorPrincipioActivoGlobal = null,
                    errores = estado.errores - erroresMedicos,
                    camposRellenadosIa = estado.camposRellenadosIa - ReglaAplicacionIa.CAMPO_PRINCIPIO -
                        ReglaAplicacionIa.CAMPO_CLASIFICACION - ReglaAplicacionIa.CAMPO_REFRI,
                    usuarioModificoManualmente = true
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Quita un principio adicional; el principal de la ficha no se quita desde aquí. */
    fun onQuitarPrincipioActivoAdicional(indice: Int) {
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice in lista.indices) lista.removeAt(indice)
            val sinPrincipios = estado.principioActivo.isBlank() && lista.isEmpty()
            val erroresMedicos = setOf(
                "principioActivo",
                "concentracionFarmaceutica",
                "formaFarmaceutica",
                "registroSanitario",
                "principiosAdicionales",
                "condicionComercial",
                "condicionVenta",
                "laboratorio"
            )
            estado.copy(
                principiosActivosAdicionales = lista,
                concentracionFarmaceutica = if (sinPrincipios) "" else estado.concentracionFarmaceutica,
                formaFarmaceutica = if (sinPrincipios) "" else estado.formaFarmaceutica,
                registroSanitario = if (sinPrincipios) "" else estado.registroSanitario,
                laboratorio = if (sinPrincipios) "" else estado.laboratorio,
                requiereReceta = if (sinPrincipios) false else estado.requiereReceta,
                esRefrigerado = if (sinPrincipios) false else estado.esRefrigerado,
                clasificacionControl = if (sinPrincipios) "" else estado.clasificacionControl,
                condicionComercial = if (sinPrincipios) "" else estado.condicionComercial,
                errores = if (sinPrincipios) estado.errores - erroresMedicos else estado.errores
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza la concentración de un principio adicional (la del principal es la suya). */
    fun onConcentracionPrincipioAdicionalChanged(indice: Int, valor: String) {
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice !in lista.indices) return@update estado
            lista[indice] = lista[indice].copy(concentracion = valor.take(60))
            estado.copy(
                principiosActivosAdicionales = lista,
                errores = estado.errores - "principiosAdicionales",
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Crea el principio activo en el catálogo global y lo elige en la ficha.
     *
     * Cualquier farmacia alimenta el catálogo; si el nombre ya existe, el
     * repositorio devuelve el canónico y no se duplica. El producto no se
     * guarda hasta que la persona complete la ficha y toque Guardar.
     *
     * @param nombre Nombre escrito en el buscador del selector.
     */
    fun crearPrincipioActivoGlobal(nombre: String, agregar: Boolean = false, requiereRevision: Boolean = false) {
        val canonico = IdentidadPrincipioActivo.canonizar(nombre)
        if (!canonico.esValido) {
            _uiState.update { it.copy(errorPrincipioActivoGlobal = canonico.invalido) }
            return
        }
        if (_uiState.value.creandoPrincipioActivoGlobal) return
        _uiState.update {
            it.copy(creandoPrincipioActivoGlobal = true, errorPrincipioActivoGlobal = null)
        }
        viewModelScope.launch {
            val creados = mutableListOf<PrincipioActivoGlobal>()
            var fallo: Throwable? = null
            canonico.componentes.forEach { componente ->
                PrincipioActivoGlobalRepository()
                    .crearSiNoExiste(componente, requiereRevision)
                    .onSuccess { creados.add(it) }
                    .onFailure { fallo = it }
            }
            val primero = creados.firstOrNull()
            if (primero != null) {
                if (agregar) {
                    creados.forEach { onAgregarPrincipioActivo(it) }
                } else {
                    onPrincipioActivoGlobalSelected(primero)
                    creados.drop(1).forEach { onAgregarPrincipioActivo(it) }
                }
            }
            _uiState.update {
                it.copy(
                    creandoPrincipioActivoGlobal = false,
                    errorPrincipioActivoGlobal = fallo?.let { e ->
                        ErrorNube.mensaje(e as? Exception ?: Exception(e.message), "crear el principio activo")
                    }
                )
            }
        }
    }

    /**
     * Borra el aviso del último intento de crear un principio activo.
     *
     * La pantalla lo llama al abrir el catálogo: el error de un intento
     * anterior no debe verse como si fuera de este (R19).
     */
    fun onDescartarErrorPrincipioActivoGlobal() {
        _uiState.update { it.copy(errorPrincipioActivoGlobal = null) }
    }

    /** Actualiza la concentración médica sin mezclarla con el contenido del envase. */
    fun onConcentracionFarmaceuticaChanged(valor: String) {
        _uiState.update { estado ->
            estado.copy(
                concentracionFarmaceutica = valor.take(80),
                errores = estado.errores - "concentracionFarmaceutica"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza la forma farmacéutica escrita por la persona y reconcilia envase, unidad y concentración. */
    fun onFormaFarmaceuticaChanged(valor: String) {
        _uiState.update { estado ->
            val nuevaForma = valor.take(80)
            val empValido = CatalogoFarmaceutico.errorFormaYEmpaque(nuevaForma, estado.empaque) == null
            val empaqueFinal = if (empValido) estado.empaque else ""
            val uniValida = if (empaqueFinal.isNotBlank() && estado.unidadMedida.isNotBlank()) {
                CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                    nuevaForma,
                    empaqueFinal,
                    estado.unidadMedida
                ) == null
            } else {
                CatalogoFarmaceutico.errorFormaYUnidad(nuevaForma, estado.unidadMedida) == null
            }
            val unidadFinal = if (uniValida) estado.unidadMedida else ""
            val cantidadFinal = CatalogoEmpaques.normalizarCantidad(estado.cantidadContenido, unidadFinal)
            val (dosisVal, dosisUni) = CatalogoFarmaceutico.separarDosis(estado.concentracionFarmaceutica)
            val dosisUniValida = CatalogoFarmaceutico.errorFormaYConcentracion(nuevaForma, dosisUni) == null
            val concentracionFinal = if (dosisUniValida) {
                estado.concentracionFarmaceutica
            } else {
                dosisVal
            }
            val adicionalesFinales = estado.principiosActivosAdicionales.map { prin ->
                val (valAdi, uniAdi) = CatalogoFarmaceutico.separarDosis(prin.concentracion)
                val uniAdiValida = CatalogoFarmaceutico.errorFormaYConcentracion(nuevaForma, uniAdi) == null
                val concAdiFinal = if (uniAdiValida) prin.concentracion else valAdi
                prin.copy(concentracion = concAdiFinal)
            }
            val puedeFraccionar = CatalogoEmpaques.permiteFraccionarPresentacion(
                empaqueFinal,
                unidadFinal,
                cantidadFinal
            )
            var resto = estado.camposRellenadosIa
            if (!empValido) resto = resto - ReglaAplicacionIa.CAMPO_EMPAQUE
            if (!uniValida) resto = resto - ReglaAplicacionIa.CAMPO_UNIDAD
            estado.copy(
                formaFarmaceutica = nuevaForma,
                empaque = empaqueFinal,
                unidadMedida = unidadFinal,
                cantidadContenido = cantidadFinal,
                concentracionFarmaceutica = concentracionFinal,
                principiosActivosAdicionales = adicionalesFinales,
                permiteFraccionar = if (!puedeFraccionar) false else estado.permiteFraccionar,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else estado.sugerenciaIaAplicada,
                errores = estado.errores - "formaFarmaceutica" - "empaque" - "unidadMedida" - "concentracionFarmaceutica"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza el registro sanitario opcional del medicamento. */
    fun onRegistroSanitarioChanged(valor: String) {
        _uiState.update { estado ->
            estado.copy(
                registroSanitario = valor.take(CatalogoFarmaceutico.REGISTRO_SANITARIO_MAXIMO),
                errores = estado.errores - "registroSanitario"
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * La persona escribe o escanea el código de barras de la ficha.
     *
     * Limpia el texto, avisa si está corto y, tras una pausa breve, pregunta a
     * la nube si el código ya pertenece a otro producto. La respuesta toma un
     * número de turno: si al volver ya se pidió otra verificación (por este
     * campo o por pistoleo en el nombre), el aviso viejo se descarta para no
     * pisar el más nuevo.
     *
     * @param valor Texto tal como lo escribió o escaneó la persona.
     */
    fun onCodigoBarrasChanged(valor: String) {
        // Código tocado: el aviso pospuesto con Atrás puede volver si aplica.
        _uiState.update { it.copy(avisoDuplicadoPospuesto = false) }
        val limpio = CodigoBarraHelper.limpiar(valor).take(CodigoBarraHelper.LONGITUD_MAXIMA)
        val cid = _uiState.value.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        // La longitud del código tiene un solo dueño ([CodigoBarraHelper]): el
        // campo y el guardado dicen exactamente lo mismo.
        val errorLongitud = CodigoBarraHelper.problemaDeLongitud(limpio)

        _uiState.update {
            val errores = it.errores.toMutableMap().apply {
                if (errorLongitud != null) {
                    put("codigoBarras", errorLongitud)
                } else {
                    remove("codigoBarras")
                }
            }
            it.copy(
                codigoBarras = limpio,
                productoExistenteDuplicado = null,
                // Código nuevo: la ficha de otra sede que se ofreció antes ya no
                // corresponde a lo que hay escrito (nada viejo sobre otro código).
                fichaOtraSede = null,
                // El fallo de la búsqueda anterior ya no corresponde a este código:
                // se limpia y, si la nueva búsqueda falla, vuelve a avisarse solo.
                mensajeErrorOtraSede = null,
                errores = errores
            ).limpiarEstadoGuardado()
        }

        verificarCodigoJob?.cancel()
        if (limpio.length >= CodigoBarraHelper.LONGITUD_MINIMA) {
            val secuencia = ++secuenciaVerificacionCodigo
            verificarCodigoJob = viewModelScope.launch {
                try {
                    delay(300)
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    val existente = repository.buscarProductoPorCodigoBarras(cid, limpio, sucursalId)
                    if (!GuardasFichaProducto.esRespuestaVerificacionVigente(secuencia, secuenciaVerificacionCodigo)) return@launch
                    if (existente != null) {
                        _uiState.update { state ->
                            val errores = state.errores.toMutableMap().apply {
                                put("codigoBarras", "Este código ya pertenece a '${existente.second}'.")
                            }
                            state.copy(
                                productoExistenteDuplicado = existente,
                                fichaOtraSede = null,
                                errores = errores
                            )
                        }
                    } else {
                        _uiState.update { state ->
                            val errores = state.errores.toMutableMap().apply { remove("codigoBarras") }
                            state.copy(
                                productoExistenteDuplicado = null,
                                errores = errores
                            )
                        }
                        // El código está libre en esta sede: puede ser el mismo
                        // producto que ya se vende en otra sede del negocio.
                        ofrecerFichaDeOtraSede(cid, limpio, sucursalId, secuencia)
                    }
                } catch (e: Exception) {
                    // Falla de red en el aviso previo: el candado atómico del guardado
                    // sigue siendo la verdad. Log real, cero maquillaje (R9).
                    android.util.Log.w("CrearProductoVM", "Verificación previa de código no disponible (se re-verifica al guardar): ${e.message}")
                }
            }
        }
    }

    /**
     * Ofrece la ficha que ya existe en otra sede del mismo negocio (R3/R25).
     *
     * Solo se llama cuando el código está LIBRE en esta sede: si ya existe
     * aquí, manda el aviso de duplicado y no hay nada que heredar. La respuesta
     * viaja con número de turno, así un resultado viejo jamás pisa el de un
     * código nuevo.
     *
     * @param cid Farmacia activa.
     * @param codigo Código limpio que se acaba de verificar.
     * @param sucursalId Sede donde se está creando.
     * @param secuencia Turno de la verificación que lo pidió.
     */
    private suspend fun ofrecerFichaDeOtraSede(
        cid: String,
        codigo: String,
        sucursalId: String,
        secuencia: Int
    ) {
        if (!com.app.administradorfarmadon.compartido.logica.PuertaMultisede
                .hayOtrasSedesOperativas(farmaciaId = cid)
        ) {
            if (!GuardasFichaProducto.esRespuestaVerificacionVigente(secuencia, secuenciaVerificacionCodigo)) return
            _uiState.update { it.copy(fichaOtraSede = null, mensajeErrorOtraSede = null) }
            return
        }
        val resultado = repository.buscarFichaEnOtrasSucursales(cid, codigo, sucursalId)
        if (!GuardasFichaProducto.esRespuestaVerificacionVigente(secuencia, secuenciaVerificacionCodigo)) return
        _uiState.update { estado ->
            when (resultado) {
                is ResultadoBusquedaOtraSede.Encontrada -> estado.copy(
                    fichaOtraSede = resultado.ficha,
                    mensajeErrorOtraSede = null
                )
                is ResultadoBusquedaOtraSede.NoExiste -> estado.copy(
                    fichaOtraSede = null,
                    mensajeErrorOtraSede = null
                )
                is ResultadoBusquedaOtraSede.Fallo -> estado.copy(
                    fichaOtraSede = null,
                    mensajeErrorOtraSede = "No pudimos buscar en otras sedes: revisa la conexión"
                )
            }
        }
    }

    /**
     * Hereda la ficha de la otra sede sin pisar lo que la persona ya escribió.
     *
     * La tarjeta se cierra al terminar: se usó y no queda nada flotando.
     */
    fun aplicarFichaOtraSede() {
        _uiState.update { estado ->
            val ficha = estado.fichaOtraSede ?: return@update estado
            ReglaFichaHeredada.aplicar(estado, ficha)
        }
    }

    /** La persona prefiere escribir a mano: la propuesta se cierra y no cambia nada. */
    fun descartarFichaOtraSede() {
        _uiState.update { it.copy(fichaOtraSede = null) }
    }

    /**
     * Registra la condición de venta elegida por la persona.
     *
     * Es la única puerta que escribe la clasificación desde la interfaz: fija
     * también la receta para que ambos datos no se contradigan. La ayuda solo
     * propone; si la persona elige, esa elección manda.
     *
     * @param clave Clave de [CondicionVenta] elegida en el selector.
     */
    fun onCondicionVentaChanged(clave: String) {
        val condicion = CondicionVenta.desdeClave(clave) ?: return
        _uiState.update { estado ->
            val resto = estado.camposRellenadosIa - ReglaAplicacionIa.CAMPO_CLASIFICACION
            estado.copy(
                clasificacionControl = condicion.clave,
                requiereReceta = condicion.requiereReceta,
                errores = estado.errores - "condicionVenta",
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else estado.sugerenciaIaAplicada,
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Registra la condición comercial (COMERCIAL o GENERICO) elegida por la persona.
     */
    fun onCondicionComercialChanged(condicion: String) {
        val normalizada = CatalogoFarmaceutico.normalizarCondicionComercial(condicion)
        _uiState.update { estado ->
            estado.copy(
                condicionComercial = normalizada,
                errores = estado.errores - "condicionComercial",
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    fun onPermiteFraccionarChanged(permite: Boolean) {
        _uiState.update {
            it.copy(
                permiteFraccionar = permite,
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    fun onEsRefrigeradoChanged(refrigerado: Boolean) {
        _uiState.update {
            val resto = it.camposRellenadosIa - ReglaAplicacionIa.CAMPO_REFRI
            it.copy(
                esRefrigerado = refrigerado,
                camposRellenadosIa = resto,
                sugerenciaIaAplicada = if (resto.isEmpty()) false else it.sugerenciaIaAplicada,
                usuarioModificoManualmente = true
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Esconde el aviso de duplicado sin borrar el código (Atrás del diálogo).
     *
     * El bloqueo sigue: el error visible en el campo manda hasta re-escanear
     * o editar el código, que es lo que reabre el aviso.
     */
    fun posponerAvisoDuplicado() {
        _uiState.update { it.copy(avisoDuplicadoPospuesto = true) }
    }

    fun descartarProductoDuplicadoDetectado() {
        _uiState.update { it.copy(avisoDuplicadoPospuesto = false) }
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
        val actual = _uiState.value
        val cid = actual.clienteId.ifBlank { SessionManager.clienteIdGarantizado }
        _uiState.update {
            CrearProductoUiState(
                clienteId = cid,
                usuarioActualUid = actual.usuarioActualUid,
                productoIdBorrador = java.util.UUID.randomUUID().toString(),
                // R33: recuerda si la persona estaba creando Productos o Medicamentos
                // para evitar un toque repetido al registrar lotes seguidos.
                esMedicamentoManual = actual.esMedicamento,
                estadoProveedores = actual.estadoProveedores,
                estadoCategorias = actual.estadoCategorias,
                estadoCategoriasGlobales = actual.estadoCategoriasGlobales,
                estadoPrincipiosActivosGlobales = actual.estadoPrincipiosActivosGlobales,
                estadoLaboratoriosGlobales = actual.estadoLaboratoriosGlobales
            )
        }
    }

    fun onReintentarGuardado() {
        guardarProducto()
    }

    /**
     * Vuelve del error a la ficha sin perder nada de lo escrito.
     *
     * En pantallas angostas el formulario no está visible durante el error;
     * este paso devuelve el estado a reposo para que la persona pueda corregir
     * o revisar antes de reintentar.
     *
     * La causa del error NO se borra: sigue visible en el aviso de la ficha
     * hasta que la persona lo cierre o edite un campo (R19/R28). Editar cualquier
     * campo limpia el aviso por su cuenta (ver [CrearProductoUiState.limpiarEstadoGuardado]).
     */
    fun onVolverAEditarTrasError() {
        _uiState.update {
            it.copy(
                estadoGuardado = EstadoGuardadoProducto.IDLE,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null,
                errorPermiteReintentar = true,
                mensajeErrorGuardado = null
            )
        }
    }

    /**
     * Cancela el intento de guardado en curso (o el bloqueo por lentitud de red) y
     * regresa de inmediato al formulario manteniendo intactos todos los datos ingresados.
     */
    fun cancelarGuardadoYVolverAEditar() {
        guardadoJob?.cancel()
        _uiState.update {
            it.copy(
                estadoGuardado = EstadoGuardadoProducto.IDLE,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null,
                errorPermiteReintentar = true,
                mensajeErrorGuardado = null
            )
        }
    }

    /**
     * La persona cierra el aviso de la ficha con "Entendido".
     *
     * Solo esconde el mensaje: no borra lo escrito ni cambia el estado del
     * guardado. Si el problema sigue ahí, al volver a guardar reaparece con su
     * causa real.
     */
    fun onDescartarAvisoFicha() {
        _uiState.update { it.copy(mensajeErrorGuardado = null) }
    }

    /** La persona confirma que el parecido es un producto distinto: se crea. */
    fun confirmarParecidoYCrear() {
        if (_uiState.value.parecidoPorConfirmar == null) return
        _uiState.update { it.copy(parecidoPorConfirmar = null, permitirParecidoPendiente = true) }
        guardarProducto()
    }

    /** Revisar el nombre: se apaga el aviso sin guardar nada. */
    fun descartarParecido() {
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
    }

    /**
     * La persona elige revisar la categoría parecida en vez de crearla.
     *
     * Cierra el aviso sin tocar la categoría escrita: si vuelve a guardar con
     * el mismo texto, el aviso reaparece. Nada queda aprobado a escondidas.
     */
    fun descartarAvisoCategoriaParecida() {
        _uiState.update { it.copy(avisoCategoriaParecida = null) }
    }

    /**
     * La persona confirma que la categoría nueva es DISTINTA de la parecida.
     *
     * Deja el permiso para ese texto exacto y reintenta el guardado: el aviso
     * no vuelve y la categoría nace como nueva. Un segundo toque no duplica
     * nada porque el guardado ya está bloqueado por su propio candado.
     */
    fun confirmarCategoriaNuevaYCrear() {
        val texto = _uiState.value.categoriaNombre.trim()
        if (texto.isBlank()) return
        _uiState.update {
            it.copy(
                avisoCategoriaParecida = null,
                advertenciaCategoriaPara = texto
            )
        }
        guardarProducto()
    }

    /**
     * La persona pidió salir mientras la app guardaba.
     *
     * La salida queda pendiente en el estado (sobrevive al giro): al terminar
     * el guardado sale sola si hubo éxito, o se queda mostrando el error.
     * Si ya no se está guardando, no marca nada.
     */
    fun onSalidaPedidaDuranteGuardado() {
        if (_uiState.value.estadoGuardado != EstadoGuardadoProducto.GUARDANDO) return
        _uiState.update { it.copy(salidaPendienteTrasGuardado = true) }
    }

    /**
     * La salida pendiente se consumió: salió al producto o el guardado
     * terminó sin éxito y la persona se queda viendo el resultado.
     */
    fun onSalidaPendienteConsumida() {
        _uiState.update { it.copy(salidaPendienteTrasGuardado = false) }
    }

    /**
     * Guarda el producto en la nube de la farmacia.
     *
     * Solo parte desde el reposo o tras un error visible: mientras la app está
     * guardando, o cuando ya guardó, el intento se ignora para jamás crear el
     * producto dos veces. Si ocurre un error, muestra el estado de error en el
     * panel derecho sin perder los datos de la ficha.
     */
    fun guardarProducto() {
        val s = _uiState.value
        if (!GuardasCrearProducto.puedeIntentarGuardado(s.estadoGuardado)) return
        // El permiso para el aviso de parecido se consume en ESTE intento.
        val permitirParecido = s.permitirParecidoPendiente
        _uiState.update { it.copy(permitirParecidoPendiente = false) }

        val errores = mutableMapOf<String, String>()
        // La dosis se separa en valor y unidad de catálogo al guardar. El texto
        // libre del formulario no se escribe crudo: si la unidad no existe, se
        // avisa aquí antes de tocar la nube y nunca se guarda "Tab" como dosis.
        val (dosisValorFinal, dosisUnidadDetectada) = if (s.esMedicamento) {
            CatalogoFarmaceutico.separarDosis(s.concentracionFarmaceutica)
        } else {
            "" to ""
        }
        val dosisUnidadFinal = if (s.esMedicamento) {
            CatalogoFarmaceutico.normalizarUnidadConcentracion(dosisUnidadDetectada)
        } else ""
        val nombreTrim = s.nombre.trim()
        if (nombreTrim.isBlank()) {
            errores["nombre"] = "El nombre del producto es obligatorio"
        } else if (nombreTrim.length < 3) {
            errores["nombre"] = "El nombre debe tener al menos 3 caracteres"
        } else if (StructuralProductValidator.detectarBasuraEvidente(nombreTrim)) {
            errores["nombre"] = "Nombre no válido: verifica el nombre del producto"
        }

        // La categoría es OBLIGATORIA: nunca debe nacer un producto sin categoría.
        // Antes de escribir se resuelve a la categoría REAL de la farmacia: si ya
        // existe una con otro plural, tildes o palabras de más ("Cremas Dentales"
        // frente a "Crema Dental"), el producto se guarda en ELLA y con su id,
        // para que no nazca una gemela (R25).
        var categoriaResuelta = s.categoriaNombre.trim()
        var categoriaIdResuelta = ""
        if (categoriaResuelta.isBlank()) {
            errores["categoria"] = "Elige la categoría del producto (es obligatoria)"
        } else {
            // Una sola llamada decide si es la misma, una parecida o una nueva.
            // La regla vive en IdentidadCategoria; aquí solo se actúa (R25).
            when (val resolucion = IdentidadCategoria.resolver(categoriaResuelta, s.categoriasParaResolver)) {
                is IdentidadCategoria.Resolucion.Existente -> {
                    categoriaResuelta = resolucion.categoria.nombre
                    categoriaIdResuelta = resolucion.categoria.id
                }

                is IdentidadCategoria.Resolucion.Parecida -> {
                    if (s.advertenciaCategoriaPara != categoriaResuelta) {
                        _uiState.update {
                            // El permiso NO se deja puesto aquí: solo el botón
                            // "Es distinta, crear" del diálogo lo concede.
                            it.copy(
                                avisoCategoriaParecida = "Se parece a '${resolucion.categoria.nombre}', que ya existe en el catálogo. Si es la misma, corrígela; si es distinta, toca Guardar otra vez para crearla."
                            )
                        }
                        return
                    }
                }

                IdentidadCategoria.Resolucion.Nueva -> Unit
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
            errores["cantidadContenido"] = "Falta la cantidad"
        } else {
            val cantNum = cantTrim.replace(',', '.').toDoubleOrNull()
            if (cantNum == null || cantNum <= 0) {
                errores["cantidadContenido"] = "La cantidad debe ser mayor a 0"
            }
        }
        if (uniTrim.isBlank()) {
            errores["unidadMedida"] = "Falta la unidad"
        }
        if (empTrim.isNotBlank() && uniTrim.isNotBlank() &&
            !com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques.combinaEnvaseYUnidad(empTrim, uniTrim)
        ) {
            val empaques = com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques.obtenerEmpaquesPorUnidad(uniTrim).take(3).joinToString(", ")
            errores["empaque"] = "Envase y unidad no combinan. Para $uniTrim usa: $empaques"
        }

        // Reglas que la nube exige y que el formulario dejaba pasar: la
        // condición comercial del medicamento, la coherencia forma-envase-unidad-dosis,
        // los enteros en unidades contables y la longitud del código de barras.
        // Se resuelven ANTES de tocar la red, con los mensajes de sus dueños
        // ([GuardasCrearProducto]).
        errores.putAll(
            GuardasFichaProducto.erroresDeCoherencia(
                esMedicamento = s.esMedicamento,
                formaFarmaceutica = s.formaFarmaceutica,
                unidadMedida = s.unidadMedida,
                concentracionFarmaceutica = s.concentracionFarmaceutica,
                empaque = s.empaque
            )
        )
        errores.putAll(
            GuardasFichaProducto.erroresDeFicha(
                laboratorio = s.laboratorio,
                codigoBarras = s.codigoBarras,
                cantidadContenido = s.cantidadContenido,
                unidadMedida = s.unidadMedida
            )
        )

        // Ficha farmacéutica con su dueño único: el mismo validador que usa la
        // puerta del repositorio como última barrera, aquí para que el error se
        // vea en su campo ANTES de tocar la nube (R28). El medicamento nace con
        // lo esencial; lo opcional escrito se valida de verdad.
        ValidadorFichaFarmaceutica.validar(
            esMedicamento = s.esMedicamento,
            principioActivo = s.principioActivo,
            concentracion = dosisValorFinal,
            concentracionUnidad = dosisUnidadFinal,
            condicionComercial = s.condicionComercial,
            registroSanitario = s.registroSanitario,
            principiosAdicionales = s.principiosActivosAdicionales
        ).forEach { errorFicha ->
            val clave = when (errorFicha.campo) {
                CampoFichaFarmaceutica.PRINCIPIO_ACTIVO -> "principioActivo"
                CampoFichaFarmaceutica.CONCENTRACION -> "concentracionFarmaceutica"
                CampoFichaFarmaceutica.PRINCIPIOS_ADICIONALES -> "principiosAdicionales"
                CampoFichaFarmaceutica.CONDICION_COMERCIAL -> "condicionComercial"
                CampoFichaFarmaceutica.REGISTRO_SANITARIO -> "registroSanitario"
            }
            errores.putIfAbsent(clave, errorFicha.mensaje)
        }

        if (errores.isNotEmpty()) {
            _uiState.update { it.copy(errores = errores, estadoGuardado = EstadoGuardadoProducto.IDLE) }
            return
        }

        // El nombre se guarda EXACTAMENTE como la persona lo escribió
        // (solo se colapsan espacios de más): la identidad y el buscador
        // ignoran mayúsculas y tildes, así que nadie ve reescrita su
        // marca ("ABC Farma" se queda "ABC Farma").
        val nombreSanitizado = GuardasFichaProducto.nombreParaGuardar(nombreTrim)

        val empaqueFinal = CatalogoEmpaques.normalizarEmpaque(s.empaque)
        // Si la categoría ya existía, se guarda su nombre canónico TAL CUAL
        // (no se re-capitaliza ni se recorta: es el que muestra la farmacia).
        val categoriaFinal = if (categoriaIdResuelta.isNotBlank()) {
            categoriaResuelta
        } else {
            CatalogoEmpaques.limpiarCategoria(categoriaResuelta)
        }
        // Sin tipo en el formulario: es medicamento solo por sus campos.
        // Se guarda el valor canónico para compatibilidad con la nube.
        val tipoFinal = if (s.esMedicamento) "MEDICAMENTO" else "GENERAL"

        val cidFinal = s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }
        // El laboratorio que ya existe en el catálogo se guarda con SU nombre
        // ("Genfar S.A." y "Laboratorios Genfar" caen al mismo): así la
        // identidad del producto no se parte en variantes de escritura.
        val laboratorioFinal = when (
            val resolucion = IdentidadLaboratorio.resolver(
                s.laboratorio,
                (s.estadoLaboratoriosGlobales as? EstadoCatalogo.Disponible)?.items.orEmpty().map { it.nombre }
            )
        ) {
            is IdentidadLaboratorio.Resolucion.Existente -> resolucion.nombre
            else -> s.laboratorio.trim()
        }
        val sucursalIdFinal = SessionManager.sucursalIdEfectiva
        // Una sola verdad para la condición y la receta: lo que se guarda es
        // la condición elegida; la receta se deriva de ella. Un general no
        // arrastra clasificación sanitaria.
        val condicionVentaFinal = CondicionVenta.desdeClave(s.clasificacionControl)
            ?: if (s.requiereReceta) CondicionVenta.RECETA_MEDICA else CondicionVenta.VENTA_LIBRE
        val producto = ProductoInventario(
            clienteId = cidFinal,
            nombre = nombreSanitizado,
            // Un producto general no arrastra datos clínicos aunque se hayan
            // escrito antes de cambiar el tipo: se guardan vacíos.
            principioActivo = if (s.esMedicamento) s.principioActivo.trim() else "",
            // El laboratorio es exclusivo de medicamentos; un producto general
            // jamás arrastra laboratorio a Firebase.
            laboratorio = if (s.esMedicamento) laboratorioFinal else "",
            principiosActivos = if (s.esMedicamento) s.principiosActivosParaGuardar else emptyList(),
            concentracion = if (s.esMedicamento) dosisValorFinal else "",
            concentracionUnidad = if (s.esMedicamento) dosisUnidadFinal else "",
            formaFarmaceutica = if (s.esMedicamento) s.formaFarmaceutica.trim() else "",
            registroSanitario = if (s.esMedicamento) s.registroSanitario.trim() else "",
            codigoBarras = s.codigoBarras.trim(),
            tipoProducto = tipoFinal,
            categoriaId = categoriaIdResuelta,
            categoriaNombre = categoriaFinal,
            proveedorId = s.proveedorId.trim(),
            proveedorNombre = s.proveedorNombre.trim(),
            empaque = empaqueFinal,
            contenido = s.cantidadContenido.trim(),
            contenidoUnidad = s.unidadMedida.trim(),
            requiereReceta = if (s.esMedicamento) condicionVentaFinal.requiereReceta else false,
            esRefrigerado = if (s.esMedicamento) s.esRefrigerado else false,
            permiteFraccionar = if (!CatalogoEmpaques.permiteFraccionarPresentacion(
                    empaqueFinal,
                    s.unidadMedida.trim(),
                    s.cantidadContenido.trim()
                )
            ) false else s.permiteFraccionar,
            clasificacionControl = if (s.esMedicamento) condicionVentaFinal.clave else "VENTA_LIBRE",
            // La condición comercial es un dato del medicamento: un general no
            // la arrastra aunque se haya elegido antes de cambiar el tipo.
            // Sin esta línea el validador de la puerta rechazaba todo
            // medicamento con "Elige si es Comercial o Genérico" ya elegido.
            condicionComercial = if (s.esMedicamento) {
                CatalogoFarmaceutico.normalizarCondicionComercial(s.condicionComercial)
            } else ""
        )

        // La presentación que nace con la ficha, en palabras de la persona:
        // el precio del éxito se pregunta sobre ella, jamás sobre una unidad
        // que la persona no eligió.
        val detallePresentacion = listOf(
            empaqueFinal,
            "${s.cantidadContenido.trim()} ${s.unidadMedida.trim()}".trim()
        ).filter { it.isNotBlank() }.joinToString(" · ")

        // Candado síncrono ANTES del lanzamiento: dos toques rapidísimos ya no
        // pasan los dos (el segundo ve GUARDANDO y se ignora). Marcarlo dentro
        // del launch dejaba una ventana donde nacían dos guardados.
        _uiState.update {
            it.copy(
                estadoGuardado = EstadoGuardadoProducto.GUARDANDO,
                mensajeErrorGuardado = null,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null,
                // La ficha muestra el nombre canónico con el que se va a
                // guardar (la persona ve si se unió a una categoría existente).
                categoriaNombre = categoriaFinal,
                // Al guardar ya no hay propuesta flotante: la ficha se está enviando.
                sugerenciaPendienteIa = null
            )
        }
        guardadoJob?.cancel()
        guardadoJob = viewModelScope.launch {
            try {
                val (resultado, precioGuardadoInicial) = withContext(Dispatchers.IO) {
                    val res = repository.guardarProductoIdempotente(
                        producto = producto,
                        sucursalId = sucursalIdFinal,
                        permitirParecido = permitirParecido,
                        idBorrador = s.productoIdBorrador,
                        onFase = { fase ->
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
                    )
                    val precioEscrito = MonedaHelper.parsear(s.precioVentaTexto)
                        ?.takeIf { it.isFinite() && it > 0.0 }
                        ?.let { MonedaHelper.redondearMoneda(it) }
                        ?.takeIf { it > 0.0 }
                    val precioInicial = if (precioEscrito != null && !res.yaExistia) {
                        runCatching { repository.guardarPrecioInicial(res.id, precioEscrito) }.getOrNull()
                    } else null
                    res to precioInicial
                }

                _uiState.update {
                    GuardasCrearProducto.aplicarExitoGuardado(
                        base = it,
                        nuevoId = resultado.id,
                        nombreGuardado = resultado.nombreGuardado,
                        yaExistia = resultado.yaExistia
                    ).copy(
                        presentacionGuardadaDetalle = if (resultado.yaExistia) "" else detallePresentacion,
                        cambiosNoGuardados = resultado.cambiosDescartados,
                        precioFijado = precioGuardadoInicial != null,
                        precioGuardado = precioGuardadoInicial ?: 0.0
                    )
                }
                // Compras trabaja con una foto del catálogo: avisar el ID permite
                // sumar la ficha recién creada a «Vincular producto» y «Sin
                // proveedor» sin esperar a la próxima lectura completa.
                ProductosCreadosRecientes.registrar(resultado.id)
                // El producto ya está guardado. Alimentar los catálogos globales en IO:
                withContext(Dispatchers.IO) {
                    runCatching {
                        CategoriaGlobalRepository().crearSiNoExiste(
                            categoriaFinal,
                            requiereRevision = s.advertenciaCategoriaPara == categoriaFinal
                        )
                    }.onFailure {
                        Log.w("CrearProductoVM", "Catálogo global de categorías no actualizado: ${it.message}")
                    }
                    if (s.esMedicamento) {
                        val nombresPrincipios = buildList {
                            if (s.principioActivo.isNotBlank()) add(s.principioActivo)
                            s.principiosActivosAdicionales.forEach { if (it.nombre.isNotBlank()) add(it.nombre) }
                        }
                        nombresPrincipios.forEach { nombrePrin ->
                            runCatching {
                                PrincipioActivoGlobalRepository().crearSiNoExiste(nombrePrin)
                            }.onFailure {
                                Log.w("CrearProductoVM", "Catálogo global de principios activos no actualizado: ${it.message}")
                            }
                        }
                    }
                    if (producto.laboratorio.isNotBlank()) {
                        runCatching {
                            LaboratorioGlobalRepository().crearSiNoExiste(producto.laboratorio)
                        }.onFailure {
                            Log.w("CrearProductoVM", "Catálogo global de laboratorios no actualizado: ${it.message}")
                        }
                    }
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
                        errorPermiteReintentar = true,
                        parecidoPorConfirmar = e.similar
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("CrearProductoVM", "No se pudo guardar el producto: ${e.message}", e)
                val permiteReintentar = ErrorNube.esReintentable(e)
                val causaTecnica = e.message?.trim().orEmpty()
                    .ifBlank { e::class.java.simpleName }
                val mensaje = if (permiteReintentar) {
                    ErrorNube.mensaje(e, "guardar el producto")
                } else {
                    "No se pudo guardar el producto. Causa: $causaTecnica. Nada se perdió."
                }
                _uiState.update {
                    it.copy(
                        estadoGuardado = EstadoGuardadoProducto.ERROR,
                        mensajeErrorGuardado = mensaje,
                        errorPermiteReintentar = permiteReintentar,
                        // El paso que estaba en curso es el que falló: se muestra en rojo.
                        faseFallida = it.faseVerificacionActual,
                        faseVerificacionActual = null
                    )
                }
            }
        }
    }

    /**
     * La persona escribe el precio de venta en el panel de éxito.
     *
     * Se limpia con el mismo normalizador de dinero que usan Precios y Caja
     * (un solo dueño del formato: acepta "12,50" y "S/ 12.50"). La validación
     * ocurre al guardar para no regañar mientras escribe.
     *
     * @param valor Texto tal como lo escribió la persona.
     */
    fun onPrecioVentaChanged(valor: String) {
        _uiState.update {
            it.copy(
                precioVentaTexto = MonedaHelper.normalizarTexto(valor),
                mensajeErrorPrecio = null
            )
        }
    }

    /**
     * Fija el precio de venta inicial del producto recién creado.
     *
     * El precio es SIEMPRE de la presentación que se acaba de crear (la que
     * muestra la tarjeta): no se reparte entre unidades ni se adivina. Se
     * redondea a dos decimales con el dueño único del dinero antes de escribir,
     * para que lo que la persona ve sea exactamente lo que queda guardado.
     *
     * Solo aplica en el éxito (el producto ya existe). Bloquea el doble toque,
     * conserva lo escrito si falla y muestra la causa real; si otra terminal ya
     * fijó otro precio, el primero gana y se explica.
     */
    fun guardarPrecioInicial() {
        val s = _uiState.value
        if (s.estadoGuardado != EstadoGuardadoProducto.EXITO) return
        if (s.guardandoPrecio || s.precioFijado) return

        val escrito = MonedaHelper.parsear(s.precioVentaTexto)
        if (escrito == null || !escrito.isFinite() || escrito <= 0.0) {
            _uiState.update { it.copy(mensajeErrorPrecio = "Escribe un precio mayor a cero.") }
            return
        }
        val precio = MonedaHelper.redondearMoneda(escrito)
        if (precio <= 0.0) {
            _uiState.update { it.copy(mensajeErrorPrecio = "Escribe un precio mayor a cero.") }
            return
        }
        val productoId = s.productoGuardadoId.orEmpty()
        if (productoId.isBlank()) {
            _uiState.update {
                it.copy(mensajeErrorPrecio = "No hay un producto guardado para fijarle el precio.")
            }
            return
        }

        _uiState.update { it.copy(guardandoPrecio = true, mensajeErrorPrecio = null) }
        viewModelScope.launch {
            try {
                val precioQueQuedo = repository.guardarPrecioInicial(productoId, precio)
                _uiState.update {
                    it.copy(
                        guardandoPrecio = false,
                        precioFijado = true,
                        precioGuardado = precioQueQuedo,
                        precioVentaTexto = ""
                    )
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        guardandoPrecio = false,
                        mensajeErrorPrecio = ErrorNube.mensaje(e, "fijar el precio")
                    )
                }
            }
        }
    }
}
