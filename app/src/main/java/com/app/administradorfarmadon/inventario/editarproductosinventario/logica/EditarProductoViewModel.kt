package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaCategoriaNueva
import com.app.administradorfarmadon.inventario.editarproductosinventario.datos.EditarProductoRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel Enterprise que gestiona la edición de productos basándose estrictamente en los datos reales.
 * Paridad exacta 1 a 1 con Crear Producto.
 */
class EditarProductoViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository: EditarProductoRepository = EditarProductoRepository()
    private val _uiState = MutableStateFlow(EditarProductoUiState())
    val uiState: StateFlow<EditarProductoUiState> = _uiState.asStateFlow()

    private var verificarCodigoJob: Job? = null
    private var cargarProductoJob: Job? = null
    // Texto para el que ya se advirtió typo: guardarlo de nuevo es a propósito.
    private var advertenciaCategoriaPara: String? = null
    // Confirmación humana del aviso de parecido: salta el aviso una sola vez.
    private var permitirParecidoPendiente = false

    init {
        SessionManager.init(application)
        viewModelScope.launch {
            try {
                ProveedorRepository().observarProveedores()
                    .collect { provs ->
                        _uiState.update { state -> state.copy(proveedoresDisponibles = provs) }
                    }
            } catch (e: Exception) {
                Log.w("EditarProductoVM", "No se pudo cargar la lista de proveedores: ${e.message}")
            }
        }
        viewModelScope.launch {
            try {
                com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository().observarCategorias()
                    .collect { cats ->
                        _uiState.update { state -> state.copy(categoriasDeLaFarmacia = cats) }
                    }
            } catch (e: Exception) {
                Log.w("EditarProductoVM", "No se pudo cargar el diccionario de categorías: ${e.message}")
            }
        }
    }

    fun init(productoId: String) {
        if (_uiState.value.productoId == productoId && !_uiState.value.isLoading) return

        val clienteId = SessionManager.clienteIdGarantizado

        if (clienteId.isBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "No hay una farmacia activa. Vuelve a iniciar sesión."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                clienteId = clienteId,
                productoId = productoId,
                isLoading = true,
                estadoGuardado = EstadoGuardadoEdicion.IDLE,
                mensajeErrorGuardado = null,
                fieldErrors = emptyMap()
            )
        }

        cargarProducto(clienteId, productoId)
    }

    private fun cargarProducto(clienteId: String, productoId: String) {
        cargarProductoJob?.cancel()
        cargarProductoJob = viewModelScope.launch {
            repository.cargarProducto(clienteId, productoId)
                .onSuccess { (p, tieneHistorial, stockFisico) ->
                    // Blindaje contra contaminación de contexto: Si el usuario cambió a otro producto mientras cargaba, descartar
                    if (_uiState.value.productoId != productoId) return@launch
                    val esRefrig = p.temperaturaAlmacenamiento.contains("REFRIG", ignoreCase = true)
                    val catNombre = p.categoriaPrincipal.ifBlank { p.categoriaNombre }
                    
                    val (cantFromContenido, unitFromContenido) = CatalogoEmpaques.separarContenidoYUnidad(p.contenido)
                    val cant = if (cantFromContenido.isNotBlank()) cantFromContenido else {
                        val (c, _) = CatalogoEmpaques.separarContenidoYUnidad(p.concentracion)
                        c
                    }
                    val unidad = if (p.contenidoUnidad.isNotBlank()) CatalogoEmpaques.normalizarUnidad(p.contenidoUnidad) else if (unitFromContenido.isNotBlank()) unitFromContenido else {
                        val (_, u) = CatalogoEmpaques.separarContenidoYUnidad(p.concentracion)
                        u
                    }
                    val empFinal = p.empaque
                    val empCompatibles = CatalogoEmpaques.EMPAQUES_VALIDOS
                    val uniCompatibles = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empFinal)

                    val snapshot = ProductoFichaSnapshot(
                        nombre = p.nombre.trim(),
                        principioActivo = p.principioActivo.trim(),
                        categoriaNombre = catNombre.trim(),
                        proveedorId = p.proveedorBaseId.trim(),
                        proveedorNombre = p.proveedorBaseNombre.trim(),
                        empaque = empFinal.trim(),
                        cantidadContenido = cant.trim(),
                        unidadMedida = unidad.trim(),
                        codigoBarras = p.codigo.trim(),
                        requiereReceta = p.requiereReceta,
                        esRefrigerado = esRefrig,
                        permiteFraccionar = p.permiteFraccionar
                    )

                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            originalProduct = p,
                            baselineSnapshot = snapshot,
                            tieneHistorialFisico = tieneHistorial,
                            stockDocFisico = stockFisico,
                            nombre = p.nombre,
                            principioActivo = p.principioActivo,
                            categoriaNombre = catNombre,
                            proveedorId = p.proveedorBaseId,
                            proveedorNombre = p.proveedorBaseNombre,
                            empaque = empFinal,
                            cantidadContenido = cant,
                            unidadMedida = unidad,
                            empaquesDisponibles = empCompatibles,
                            unidadesDisponibles = uniCompatibles,
                            codigoBarras = p.codigo,
                            requiereReceta = p.requiereReceta,
                            esRefrigerado = esRefrig,
                            permiteFraccionar = p.permiteFraccionar,
                            avisoCategoriaParecida = null,
                            estadoGuardado = EstadoGuardadoEdicion.IDLE,
                            mensajeErrorGuardado = null
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = e.message ?: "No se pudo cargar la información del producto."
                        )
                    }
                }
        }
    }

    fun onNombreChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return
        val esCodigoNumerico = nuevo.trim().length in 8..20 && nuevo.trim().all { it.isDigit() }
        if (esCodigoNumerico) {
            onCodigoBarrasChanged(nuevo.trim())
            return
        }
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("nombre") }
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                nombre = nuevo.take(120),
                fieldErrors = errors,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onPrincipioActivoChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                principioActivo = nuevo.take(100),
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onCategoriaChanged(nueva: String) {
        val catLimpia = CatalogoEmpaques.limpiarCategoria(nueva)
        // Texto distinto = ciclo de advertencia nuevo; el aviso se limpia al tocar.
        if (catLimpia != advertenciaCategoriaPara) advertenciaCategoriaPara = null
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("categoria") }
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                categoriaNombre = catLimpia,
                avisoCategoriaParecida = null,
                fieldErrors = errors,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onProveedorChanged(proveedorId: String, proveedorNombre: String) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                proveedorId = proveedorId,
                proveedorNombre = proveedorNombre,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onEmpaqueChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Envase protegido por existencias físicas
        val empNormalizado = CatalogoEmpaques.normalizarEmpaque(nuevo)
        val uniCompatibles = CatalogoEmpaques.obtenerUnidadesPorEmpaque(empNormalizado)
        val uniActual = _uiState.value.unidadMedida
        val uniSigueValida = uniActual.isNotBlank() && uniCompatibles.any { it.equals(uniActual, ignoreCase = true) }
        val esIndivisible = CatalogoEmpaques.esEmpaqueIndivisible(empNormalizado)
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                empaque = empNormalizado,
                unidadMedida = if (uniSigueValida) uniActual else "",
                empaquesDisponibles = CatalogoEmpaques.EMPAQUES_VALIDOS,
                unidadesDisponibles = uniCompatibles,
                permiteFraccionar = if (esIndivisible) false else it.permiteFraccionar,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onCantidadContenidoChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Contenido protegido por existencias físicas
        val soloDigitosYPunto = nuevo.replace(',', '.').filter { it.isDigit() || it == '.' }
        val partes = soloDigitosYPunto.split('.')
        val limpio = if (partes.size > 2) {
            "${partes[0]}.${partes.subList(1, partes.size).joinToString("")}"
        } else {
            soloDigitosYPunto
        }.take(15)
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("cantidadContenido") }
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                cantidadContenido = limpio,
                fieldErrors = errors,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onUnidadMedidaChanged(nueva: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Unidad protegida por existencias físicas
        val unitNormalizada = CatalogoEmpaques.normalizarUnidad(nueva)
        val empCompatibles = CatalogoEmpaques.obtenerEmpaquesPorUnidad(unitNormalizada)
        val empActual = _uiState.value.empaque
        val empSigueValido = empActual.isNotBlank() && empCompatibles.any { it.equals(empActual, ignoreCase = true) }
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("unidadMedida") }
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                unidadMedida = unitNormalizada,
                empaque = if (empSigueValido) empActual else "",
                empaquesDisponibles = empCompatibles,
                unidadesDisponibles = CatalogoEmpaques.UNIDADES_MEDIDA_VALIDAS,
                fieldErrors = errors,
                estadoGuardado = nuevoEstado,
                parecidoPorConfirmar = null,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onCodigoBarrasChanged(nuevo: String) {
        val limpio = CodigoBarraHelper.limpiar(nuevo).take(CodigoBarraHelper.LONGITUD_MAXIMA)
        val s = _uiState.value
        val cid = s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        val errorLongitud = if (limpio.isNotBlank() && limpio.length < CodigoBarraHelper.LONGITUD_MINIMA) {
            "El código de barras debe tener al menos ${CodigoBarraHelper.LONGITUD_MINIMA} caracteres."
        } else null

        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply {
                if (errorLongitud != null) {
                    put("codigoBarras", errorLongitud)
                } else {
                    remove("codigoBarras")
                }
            }
            it.copy(
                codigoBarras = limpio,
                productoExistenteDuplicado = null,
                fieldErrors = errors
            )
        }

        verificarCodigoJob?.cancel()
        if (limpio.length >= CodigoBarraHelper.LONGITUD_MINIMA) {
            verificarCodigoJob = viewModelScope.launch {
                try {
                    delay(300)
                    val existente = repository.buscarProductoPorCodigoBarras(cid, limpio, s.productoId)
                    _uiState.update { state ->
                        if (existente != null) {
                            val errors = state.fieldErrors.toMutableMap().apply {
                                put("codigoBarras", "Este código ya pertenece a '${existente.second}'.")
                            }
                            state.copy(
                                productoExistenteDuplicado = existente,
                                fieldErrors = errors
                            )
                        } else {
                            val errors = state.fieldErrors.toMutableMap().apply { remove("codigoBarras") }
                            state.copy(
                                productoExistenteDuplicado = null,
                                fieldErrors = errors
                            )
                        }
                    }
                } catch (e: Exception) {
                    // El aviso previo falla por red: el candado atómico del guardado
                    // sigue protegiendo la unicidad. Log real, cero maquillaje (R9).
                    android.util.Log.w("EditarProductoVM", "Verificación previa de código no disponible (se re-verifica al guardar): ${e.message}")
                }
            }
        }
    }

    fun onToggleCamaraScanner(mostrar: Boolean) {
        _uiState.update { it.copy(mostrarCamaraScanner = mostrar) }
    }

    fun onBarcodeScanned(codigo: String) {
        onToggleCamaraScanner(false)
        onCodigoBarrasChanged(codigo)
    }

    fun onRequiereRecetaChanged(nuevo: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                requiereReceta = nuevo,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onPermiteFraccionarChanged(nuevo: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                permiteFraccionar = nuevo,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun onEsRefrigeradoChanged(nuevo: Boolean) {
        _uiState.update {
            val nuevoEstado = if (it.estadoGuardado == EstadoGuardadoEdicion.ERROR) EstadoGuardadoEdicion.IDLE else it.estadoGuardado
            it.copy(
                esRefrigerado = nuevo,
                estadoGuardado = nuevoEstado,
                mensajeErrorGuardado = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.mensajeErrorGuardado,
                faseVerificacionActual = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseVerificacionActual,
                fasesCompletadas = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) emptyList() else it.fasesCompletadas,
                faseFallida = if (nuevoEstado == EstadoGuardadoEdicion.IDLE) null else it.faseFallida
            )
        }
    }

    fun reintentarGuardado() {
        guardarCambios()
    }

    /** La persona confirma que el parecido es un producto distinto: se guarda. */
    fun confirmarParecidoYGuardar() {
        if (_uiState.value.parecidoPorConfirmar == null) return
        permitirParecidoPendiente = true
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
        guardarCambios()
    }

    /** Revisar el nombre: se apaga el aviso sin guardar nada. */
    fun descartarParecido() {
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
    }

    fun guardarCambios() {
        val s = _uiState.value
        if (s.estadoGuardado == EstadoGuardadoEdicion.GUARDANDO) return
        if (s.isLoading) return
        // El permiso para el aviso de parecido se consume en ESTE intento.
        val permitirParecido = permitirParecidoPendiente
        permitirParecidoPendiente = false
        if (s.nombre.trim().isBlank()) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("nombre" to "El nombre comercial es obligatorio."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Por favor completa el nombre comercial del producto."
                )
            }
            return
        }
        if (com.app.administradorfarmadon.inventario.crearproductogeneral.logica.StructuralProductValidator.detectarBasuraEvidente(s.nombre.trim())) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("nombre" to "Nombre no válido: verifica el nombre del producto."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Nombre no válido: verifica el nombre del producto."
                )
            }
            return
        }

        // La categoría es OBLIGATORIA: editar nunca puede dejar un producto sin categoría.
        if (s.categoriaNombre.trim().isBlank()) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("categoria" to "Elige la categoría del producto (es obligatoria)."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Elige la categoría del producto (es obligatoria)."
                )
            }
            return
        } else {
            // Freno anti-typo SIN bloquear: primer toque avisa, segundo guarda.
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
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "El código de barras ya pertenece a '${s.productoExistenteDuplicado.second}'."
                )
            }
            return
        }

        // Coherencia Envase + Unidad + Cantidad (igual que al crear)
        val empTrimE = s.empaque.trim()
        val uniTrimE = s.unidadMedida.trim()
        val cantTrimE = s.cantidadContenido.trim()
        if (empTrimE.isBlank() || uniTrimE.isBlank() || cantTrimE.isBlank()) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Completa envase, cantidad y unidad con valores lógicos."
                )
            }
            return
        }
        val cantNumE = cantTrimE.replace(',', '.').toDoubleOrNull()
        if (cantNumE == null || cantNumE <= 0) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "La cantidad debe ser mayor a 0."
                )
            }
            return
        }

        if (s.contenidoMenorQuePresentacion) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("cantidadContenido" to "El contenido no puede ser menor a ${s.maxPresentacionSecundaria} unidades (presentación en Precios)."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "El contenido no puede ser menor a ${s.maxPresentacionSecundaria} unidades (presentación en Precios)."
                )
            }
            return
        }

        val famE = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.detectarFamiliaFisica(empTrimE, uniTrimE)
        val empOkE = famE.empaquesCompatibles.any { it.equals(empTrimE, ignoreCase = true) }
        val uniOkE = famE.unidadesCompatibles.any { it.equals(uniTrimE, ignoreCase = true) }
        if (!empOkE || !uniOkE) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Envase y unidad no combinan. Para $uniTrimE usa: ${famE.empaquesCompatibles.take(3).joinToString(", ")}"
                )
            }
            return
        }

        val cid = s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        if (cid.isBlank()) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Sesión no válida. Inicia sesión en Farmadon."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                estadoGuardado = EstadoGuardadoEdicion.GUARDANDO,
                mensajeErrorGuardado = null,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null
            )
        }

        // Sin tipo en el formulario: es medicamento solo por sus campos.
        // Se guarda el valor canónico para compatibilidad con la nube.
        val tipoFinal = if (s.requiereReceta || s.esRefrigerado || s.principioActivo.isNotBlank()) "MEDICAMENTO" else "GENERAL"
        val fraccionarFinal = if (CatalogoEmpaques.esEmpaqueIndivisible(empTrimE)) false else s.permiteFraccionar

        viewModelScope.launch {
            repository.guardarEdicionProducto(
                clienteId = cid,
                productoId = s.productoId,
                nombre = s.nombre.trim(),
                principioActivo = s.principioActivo.trim(),
                tipoProducto = tipoFinal,
                categoriaNombre = s.categoriaNombre.trim(),
                proveedorId = s.proveedorId.trim(),
                proveedorNombre = s.proveedorNombre.trim(),
                empaque = empTrimE,
                contenido = cantTrimE,
                contenidoUnidad = uniTrimE,
                medidaConcentracion = s.medidaConcentracion.trim(),
                codigoBarras = s.codigoBarras.trim(),
                requiereReceta = s.requiereReceta,
                esRefrigerado = s.esRefrigerado,
                permiteFraccionar = fraccionarFinal,
                permitirParecido = permitirParecido,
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
            ).onSuccess {
                _uiState.update { current ->
                    current.originalProduct?.apply {
                        nombre = s.nombre.trim()
                        tipoProducto = tipoFinal
                        principioActivo = s.principioActivo.trim()
                        categoriaNombre = s.categoriaNombre.trim()
                        categoriaPrincipal = s.categoriaNombre.trim()
                        proveedorBaseId = s.proveedorId.trim()
                        proveedorBaseNombre = s.proveedorNombre.trim()
                        empaque = empTrimE
                        contenido = cantTrimE
                        contenidoUnidad = uniTrimE
                        codigo = s.codigoBarras.trim()
                        requiereReceta = s.requiereReceta
                        temperaturaAlmacenamiento = if (s.esRefrigerado) "REFRIGERACION" else "AMBIENTE"
                        permiteFraccionar = fraccionarFinal
                    }
                    val newSnapshot = ProductoFichaSnapshot(
                        nombre = s.nombre.trim(),
                        principioActivo = s.principioActivo.trim(),
                        categoriaNombre = s.categoriaNombre.trim(),
                        proveedorId = s.proveedorId.trim(),
                        proveedorNombre = s.proveedorNombre.trim(),
                        empaque = empTrimE,
                        cantidadContenido = cantTrimE,
                        unidadMedida = uniTrimE,
                        codigoBarras = s.codigoBarras.trim(),
                        requiereReceta = s.requiereReceta,
                        esRefrigerado = s.esRefrigerado,
                        permiteFraccionar = fraccionarFinal
                    )
                    current.copy(
                        baselineSnapshot = newSnapshot,
                        permiteFraccionar = fraccionarFinal,
                        avisoCategoriaParecida = null,
                        estadoGuardado = EstadoGuardadoEdicion.EXITO,
                        // El checklist se cierra completo: el último paso también ocurrió.
                        fasesCompletadas = current.fasesCompletadas + listOfNotNull(current.faseVerificacionActual),
                        faseVerificacionActual = null,
                        faseFallida = null
                    )
                }
            }.onFailure { e ->
                if (e is IdentidadParecidaException) {
                    // Aviso, no error: el formulario sigue intacto y la persona decide.
                    _uiState.update {
                        it.copy(
                            estadoGuardado = EstadoGuardadoEdicion.IDLE,
                            mensajeErrorGuardado = null,
                            faseVerificacionActual = null,
                            fasesCompletadas = emptyList(),
                            faseFallida = null,
                            parecidoPorConfirmar = e.similar
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = e.message ?: "Ocurrió un error al guardar los cambios en la ficha.",
                            // El paso que estaba en curso es el que falló: se muestra en rojo.
                            faseFallida = it.faseVerificacionActual,
                            faseVerificacionActual = null
                        )
                    }
                }
            }
        }
    }
}
