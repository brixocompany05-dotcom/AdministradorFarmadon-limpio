package com.app.administradorfarmadon.inventario.editarproductosinventario.logica

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.LaboratorioGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.PrincipioActivoGlobalRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ErrorNube
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadCategoria
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadLaboratorio
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
import com.app.administradorfarmadon.inventario.compartido.logica.CampoFichaFarmaceutica
import com.app.administradorfarmadon.inventario.compartido.logica.ValidadorFichaFarmaceutica
import com.app.administradorfarmadon.inventario.editarproductosinventario.datos.ConflictoEdicionException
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
    // Turno creciente de cada pedido de ficha: solo vale la respuesta del último.
    private var correlativoCarga: Int = 0
    // Turno creciente para descartar verificaciones de código viejas al teclear rápido.
    private var correlativoVerificacionCodigo: Int = 0

    /**
     * La ficha clínica solo se edita cuando el producto no tiene stock ni
     * historial, o cuando es una ficha antigua incompleta que se está
     * completando. El tipo y los principios existentes siguen protegidos.
     */
    private fun puedeEditarFichaClinica(): Boolean =
        !_uiState.value.hasStockOrHistory || _uiState.value.fichaClinicaPorCompletar

    /**
     * En medicamentos con stock o historial, se permite agregar principios
     * adicionales faltantes sin alterar los ya guardados.
     */
    private fun puedeAgregarPrincipioAdicional(): Boolean =
        _uiState.value.modoMedicamento

    /**
     * Cantidad de principios adicionales que ya venían guardados y quedan
     * protegidos cuando el producto tiene stock o historial.
     */
    private fun cantidadPrincipiosAdicionalesProtegidos(estado: EditarProductoUiState): Int {
        if (!estado.hasStockOrHistory) return 0
        val base = estado.baselineSnapshot ?: return 0
        val adicionalesBase = base.principiosActivos.count { !it.principal }
        return if (adicionalesBase > 0) adicionalesBase else (base.principiosActivos.size - 1).coerceAtLeast(0)
    }

    /**
     * Permite editar la dosis de un principio adicional si la ficha es editable,
     * si fue agregado en esta sesión o si su dosis original estaba vacía.
     */
    private fun puedeEditarDosisAdicional(indice: Int): Boolean {
        val estado = _uiState.value
        if (puedeEditarFichaClinica()) return true
        val protegidos = cantidadPrincipiosAdicionalesProtegidos(estado)
        if (indice >= protegidos) return true
        val baseAdicionales = estado.baselineSnapshot?.principiosActivos?.filterNot { it.principal }.orEmpty()
        return baseAdicionales.getOrNull(indice)?.concentracion.isNullOrBlank()
    }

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
        viewModelScope.launch {
            try {
                CategoriaGlobalRepository().observarCategoriasGlobalesEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoCategoriasGlobales = estado) }
                    }
            } catch (e: Exception) {
                Log.w("EditarProductoVM", "No se pudo cargar el catálogo global de categorías: ${e.message}")
            }
        }
        viewModelScope.launch {
            try {
                PrincipioActivoGlobalRepository().observarPrincipiosActivosEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoPrincipiosActivosGlobales = estado) }
                    }
            } catch (e: Exception) {
                Log.w("EditarProductoVM", "No se pudo cargar el catálogo global de principios activos: ${e.message}")
            }
        }
        viewModelScope.launch {
            try {
                LaboratorioGlobalRepository().observarLaboratoriosEstado()
                    .collect { estado ->
                        _uiState.update { state -> state.copy(estadoLaboratoriosGlobales = estado) }
                    }
            } catch (e: Exception) {
                Log.w("EditarProductoVM", "No se pudo cargar el catálogo global de laboratorios: ${e.message}")
            }
        }
    }

    /**
     * Abre un producto para editar.
     *
     * Limpia la ficha anterior antes de pedir la nueva: si la carga falla, la
     * pantalla muestra el error sobre un formulario vacío, nunca sobre los datos
     * del producto anterior.
     *
     * @param productoId Producto que se va a editar.
     */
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

        // Producto nuevo, ciclo nuevo: nada del anterior queda en pantalla.
        _uiState.update { it.fichaLimpiaPara(clienteId, productoId) }

        cargarProducto(clienteId, productoId)
    }

    /**
     * Pide la ficha del producto a la nube.
     *
     * Cada pedido lleva un turno: si la persona abre otro producto mientras este
     * viaja, la respuesta tardía (buena o mala) se ignora y jamás pinta datos ni
     * errores de un producto sobre otro. Si la persona escribió algo mientras la
     * carga anterior fallaba, su escritura se conserva como cambio pendiente.
     *
     * @param clienteId Farmacia activa.
     * @param productoId Producto pedido.
     * @param avisoTrasCarga Explicación que sobrevive a la carga (conflicto):
     * queda visible sobre la ficha actualizada en vez de limpiarse.
     */
    private fun cargarProducto(clienteId: String, productoId: String, avisoTrasCarga: String? = null) {
        cargarProductoJob?.cancel()
        val turno = ++correlativoCarga
        cargarProductoJob = viewModelScope.launch {
            repository.cargarProducto(clienteId, productoId)
                .onSuccess { (p, tieneHistorial, stockFisico, versionEdicion, condicionComercialDoc, clasificacionControlDoc) ->
                    // Respuesta tardía: otro producto ya manda en pantalla, se ignora.
                    if (!esCargaVigente(turno, correlativoCarga, _uiState.value.productoId, productoId)) return@launch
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
                    val empCompatibles = if (p.tipoProducto.equals("MEDICAMENTO", ignoreCase = true) || p.principioActivo.isNotBlank()) {
                        CatalogoFarmaceutico.obtenerEmpaquesPorForma(p.formaFarmaceutica, CatalogoEmpaques.EMPAQUES_VALIDOS)
                    } else {
                        CatalogoEmpaques.EMPAQUES_VALIDOS
                    }
                    val uniCompatibles = if (p.tipoProducto.equals("MEDICAMENTO", ignoreCase = true) || p.principioActivo.isNotBlank()) {
                        CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(p.formaFarmaceutica, empFinal, CatalogoEmpaques.obtenerUnidadesPorEmpaque(empFinal))
                    } else {
                        CatalogoEmpaques.obtenerUnidadesPorEmpaque(empFinal)
                    }

                    val principios = p.principiosActivos
                    val primera = principios.firstOrNull { it.principal } ?: principios.firstOrNull()
                    val adicionales = principios.filter { it !== primera }.map { it.copy(principal = false) }
                    val principioNombre = primera?.nombre?.ifBlank { p.principioActivo } ?: p.principioActivo
                    val concentracionActiva = primera?.concentracion?.ifBlank { p.concentracionFarmaceutica }
                        ?: p.concentracionFarmaceutica

                    val snapshot = ProductoFichaSnapshot(
                        nombre = p.nombre.trim(),
                        principioActivo = principioNombre.trim(),
                        laboratorio = p.laboratorio.trim(),
                        principiosActivos = principios,
                        concentracionFarmaceutica = concentracionActiva.trim(),
                        formaFarmaceutica = p.formaFarmaceutica.trim(),
                        registroSanitario = p.registroSanitario.trim(),
                        categoriaNombre = catNombre.trim(),
                        proveedorId = p.proveedorBaseId.trim(),
                        proveedorNombre = p.proveedorBaseNombre.trim(),
                        empaque = empFinal.trim(),
                        cantidadContenido = cant.trim(),
                        unidadMedida = unidad.trim(),
                        codigoBarras = p.codigo.trim(),
                        requiereReceta = p.requiereReceta,
                        esRefrigerado = esRefrig,
                        permiteFraccionar = p.permiteFraccionar,
                        condicionComercial = condicionComercialDoc,
                        clasificacionControl = clasificacionControlDoc
                    )

                    _uiState.update { previo ->
                        previo.copy(
                            isLoading = false,
                            originalProduct = p,
                            baselineSnapshot = snapshot,
                            versionFicha = versionEdicion,
                            tieneHistorialFisico = tieneHistorial,
                            stockDocFisico = stockFisico,
                            nombre = p.nombre,
                            tipoProducto = p.tipoProducto,
                            principioActivo = principioNombre,
                            principioActivoId = primera?.principioId.orEmpty(),
                            principiosActivosAdicionales = adicionales,
                            laboratorio = p.laboratorio,
                            concentracionFarmaceutica = concentracionActiva,
                            formaFarmaceutica = p.formaFarmaceutica,
                            registroSanitario = p.registroSanitario,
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
                            condicionComercial = condicionComercialDoc,
                            clasificacionControl = clasificacionControlDoc,
                            avisoCategoriaParecida = null,
                            estadoGuardado = EstadoGuardadoEdicion.IDLE,
                            mensajeErrorGuardado = null,
                            errorReintentable = false
                        ).reaplicarLoEscrito(previo).conAvisoTrasCarga(avisoTrasCarga)
                    }
                }
                .onFailure { e ->
                    // Error tardío: no mancha al producto que ahora se está cargando.
                    if (!esCargaVigente(turno, correlativoCarga, _uiState.value.productoId, productoId)) return@launch
                    val error = e as? Exception ?: Exception(e.message)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = ErrorNube.mensaje(error, "cargar la ficha"),
                            errorReintentable = ErrorNube.esReintentable(error)
                        )
                    }
                }
        }
    }

    /**
     * Corrige el nombre del producto.
     * Solo si detecta una inserción de código de barras de hardware (6+ dígitos de golpe)
     * lo redirige al código de barras; si la persona tipea dígito a dígito, se respeta el nombre intacto.
     */
    fun onNombreChanged(nuevo: String) {
        val anterior = _uiState.value.nombre
        if (GuardasFichaProducto.esCodigoBarrasEscaneadoEnNombre(nuevo, anterior)) {
            onCodigoBarrasChanged(nuevo.trim())
            return
        }
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("nombre") }
            it.copy(
                nombre = nuevo.take(120),
                fieldErrors = errors,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Limpia en cascada los datos clínicos cuando la ficha queda sin ningún principio activo,
     * regresando el producto a estado GENERAL sin dejar ramas huérfanas (SSOT R25).
     */
    private fun EditarProductoUiState.limpiarAProductoGeneral(): EditarProductoUiState {
        val sinPrincipios = principioActivo.isBlank() && principiosActivosAdicionales.isEmpty()
        if (!sinPrincipios) return this
        return copy(
            tipoProducto = "GENERAL",
            principioActivo = "",
            principioActivoId = "",
            concentracionFarmaceutica = "",
            formaFarmaceutica = "",
            registroSanitario = "",
            condicionComercial = "",
            clasificacionControl = "VENTA_LIBRE",
            requiereReceta = false,
            esRefrigerado = false,
            fieldErrors = fieldErrors - "principioActivo" - "concentracionFarmaceutica" - "formaFarmaceutica" - "registroSanitario" - "condicionComercial" - "condicionVenta" - "principiosAdicionales"
        )
    }

    /**
     * Alterna conscientemente entre Producto General y Ficha Médica desde la Isla Dinámica superior.
     * Si pasa a General, limpia datos clínicos sin dejar huérfanos; si pasa a Médico, fija tipo MEDICAMENTO.
     */
    fun onCambiarModoMedicamento(esMedicamento: Boolean) {
        _uiState.update { state ->
            if (state.hasStockOrHistory) return@update state
            if (esMedicamento) {
                state.copy(
                    tipoProducto = "MEDICAMENTO",
                    confirmarCambioAGeneral = false
                ).limpiarEstadoGuardado()
            } else if (state.esMedicamento || state.principiosActivosAdicionales.isNotEmpty()) {
                // No se borra nada de un toque: primero se confirma.
                state.copy(confirmarCambioAGeneral = true)
            } else {
                state.copy(
                    tipoProducto = "GENERAL",
                    confirmarCambioAGeneral = false
                ).limpiarEstadoGuardado()
            }
        }
    }

    /**
     * Confirma la conversión a producto general: borra la ficha clínica y deja
     * el producto listo para guardar como general. El stock no se toca.
     */
    fun confirmarCambioAGeneral() {
        _uiState.update { state ->
            if (state.hasStockOrHistory) {
                state.copy(confirmarCambioAGeneral = false)
            } else {
                state.limpiarAProductoGeneral()
                    .copy(confirmarCambioAGeneral = false)
                    .limpiarEstadoGuardado()
            }
        }
    }

    /** Cancela la conversión: la ficha clínica queda intacta. */
    fun cancelarCambioAGeneral() {
        _uiState.update { it.copy(confirmarCambioAGeneral = false) }
    }

    /**
     * Corrige el principio activo. Si se vacía y no quedan principios adicionales,
     * permite la transición limpia a producto general.
     */
    fun onPrincipioActivoChanged(nuevo: String) {
        if (!puedeEditarFichaClinica()) return
        val limpio = nuevo.take(100)
        _uiState.update { state ->
            // Borrar el texto no borra la ficha clínica: el modo sigue siendo
            // Médico y la persona puede escribir otro principio. Convertir a
            // General es una acción explícita con confirmación.
            state.copy(
                principioActivo = limpio,
                principioActivoId = if (limpio.trim().isBlank()) "" else state.principioActivoId,
                tipoProducto = "MEDICAMENTO",
                fieldErrors = state.fieldErrors - "principioActivo"
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Limpia el principio activo principal y, si no hay adicionales, limpia en cascada
     * los datos clínicos para que el producto vuelva a ser general sin dejar ramas huérfanas (R25).
     */
    fun onLimpiarPrincipioActivoPrincipal() {
        if (_uiState.value.hasStockOrHistory) return
        _uiState.update { state ->
            if (state.principiosActivosAdicionales.isEmpty()) {
                // Quitar el último principio convierte el producto en general:
                // se confirma antes de borrar la ficha clínica.
                state.copy(confirmarCambioAGeneral = true)
            } else {
                state.copy(
                    principioActivo = "",
                    principioActivoId = "",
                    fieldErrors = state.fieldErrors - "principioActivo"
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Elige el primer principio activo del catálogo global. */
    fun onPrincipioActivoGlobalSelected(principio: PrincipioActivoGlobal) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                tipoProducto = "MEDICAMENTO",
                principioActivoId = principio.id,
                principioActivo = principio.nombre,
                errorPrincipioActivoGlobal = null,
                fieldErrors = it.fieldErrors - "principioActivo"
            ).limpiarEstadoGuardado()
        }
    }

    /** Agrega un principio adicional; el primero sigue siendo el principal. */
    fun onAgregarPrincipioActivo(principio: PrincipioActivoGlobal) {
        if (!puedeAgregarPrincipioAdicional()) return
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
                    tipoProducto = "MEDICAMENTO",
                    principiosActivosAdicionales = estado.principiosActivosAdicionales + PrincipioActivoProducto(
                        principioId = principio.id,
                        nombre = nombre,
                        concentracion = "",
                        principal = false
                    ),
                    errorPrincipioActivoGlobal = null
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Quita el principio principal cuando la ficha aún es editable (promueve el siguiente si existe). */
    fun onQuitarPrincipioActivoPrincipal() {
        if (_uiState.value.hasStockOrHistory) return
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
                    fieldErrors = estado.fieldErrors - "principioActivo" - "concentracionFarmaceutica" - "principiosAdicionales"
                ).limpiarEstadoGuardado()
            } else {
                estado.copy(
                    principioActivo = "",
                    principioActivoId = "",
                    concentracionFarmaceutica = "",
                    errorPrincipioActivoGlobal = null,
                    fieldErrors = estado.fieldErrors - "principioActivo" - "concentracionFarmaceutica"
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Quita un principio adicional de la edición. Con stock/historial solo permite quitar los recién agregados. */
    fun onQuitarPrincipioActivoAdicional(indice: Int) {
        val estadoActual = _uiState.value
        val esNuevoEnEstaSesion = indice >= cantidadPrincipiosAdicionalesProtegidos(estadoActual)
        if (estadoActual.hasStockOrHistory && !esNuevoEnEstaSesion) return
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice !in lista.indices) return@update estado
            val seriaUltimo = estado.principioActivo.isBlank() && lista.size == 1
            if (seriaUltimo) {
                // Quitar el último principio convierte el producto en general:
                // no se borra nada hasta que la persona confirme.
                estado.copy(confirmarCambioAGeneral = true)
            } else {
                lista.removeAt(indice)
                estado.copy(
                    principiosActivosAdicionales = lista,
                    fieldErrors = estado.fieldErrors - "principiosAdicionales"
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Actualiza la concentración de un principio adicional (permite completar dosis nuevas o vacías). */
    fun onConcentracionPrincipioAdicionalChanged(indice: Int, valor: String) {
        if (!puedeEditarDosisAdicional(indice)) return
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice !in lista.indices) return@update estado
            lista[indice] = lista[indice].copy(concentracion = valor.take(60))
            estado.copy(
                principiosActivosAdicionales = lista,
                fieldErrors = estado.fieldErrors - "principiosAdicionales"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza el valor numérico de la dosis de un principio adicional conservando su unidad. */
    fun onConcentracionAdicionalValorChanged(indice: Int, valor: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice !in lista.indices) return@update estado
            val (_, uni) = CatalogoFarmaceutico.separarDosis(lista[indice].concentracion)
            val nuevaDosis = CatalogoFarmaceutico.unirDosis(valor.filter { it.isDigit() || it == '.' || it == '/' }.take(15), uni)
            lista[indice] = lista[indice].copy(concentracion = nuevaDosis)
            estado.copy(
                principiosActivosAdicionales = lista,
                fieldErrors = estado.fieldErrors - "principiosAdicionales"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza la unidad de medida de la concentración de un principio adicional. */
    fun onConcentracionAdicionalUnidadChanged(indice: Int, unidad: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update { estado ->
            val lista = estado.principiosActivosAdicionales.toMutableList()
            if (indice !in lista.indices) return@update estado
            val (valor, _) = CatalogoFarmaceutico.separarDosis(lista[indice].concentracion)
            val nuevaDosis = CatalogoFarmaceutico.unirDosis(valor, unidad)
            lista[indice] = lista[indice].copy(concentracion = nuevaDosis)
            estado.copy(
                principiosActivosAdicionales = lista,
                fieldErrors = estado.fieldErrors - "principiosAdicionales"
            ).limpiarEstadoGuardado()
        }
    }

    /** Crea un principio en el catálogo global y lo aplica (primero o adicional). */
    fun crearPrincipioActivoGlobal(nombre: String, agregar: Boolean = false, requiereRevision: Boolean = false) {
        val permitido = if (agregar) puedeAgregarPrincipioAdicional() else puedeEditarFichaClinica()
        if (!permitido) return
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

    /** Actualiza la concentración farmacéutica completa. */
    fun onConcentracionFarmaceuticaChanged(nuevo: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                concentracionFarmaceutica = nuevo.take(100),
                fieldErrors = it.fieldErrors - "concentracionFarmaceutica"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza el valor numérico de la dosis farmacéutica principal. */
    fun onConcentracionDosisValorChanged(nuevoValor: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update { estado ->
            val (_, dosisUni) = CatalogoFarmaceutico.separarDosis(estado.concentracionFarmaceutica)
            val nuevaDosis = CatalogoFarmaceutico.unirDosis(nuevoValor.filter { it.isDigit() || it == '.' || it == '/' }.take(15), dosisUni)
            estado.copy(
                concentracionFarmaceutica = nuevaDosis,
                fieldErrors = estado.fieldErrors - "concentracionFarmaceutica"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza la unidad de dosis del catálogo farmacéutico principal. */
    fun onConcentracionDosisUnidadChanged(nuevaUnidad: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update { estado ->
            val (dosisVal, _) = CatalogoFarmaceutico.separarDosis(estado.concentracionFarmaceutica)
            val nuevaDosis = CatalogoFarmaceutico.unirDosis(dosisVal, nuevaUnidad)
            estado.copy(
                concentracionFarmaceutica = nuevaDosis,
                fieldErrors = estado.fieldErrors - "concentracionFarmaceutica"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza la forma farmacéutica y reconcilia envase, unidad y concentración cuando no hay existencias físicas. */
    fun onFormaFarmaceuticaChanged(nuevo: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update { estado ->
            val nuevaForma = nuevo.take(60)
            if (estado.hasStockOrHistory) {
                estado.copy(
                    formaFarmaceutica = nuevaForma,
                    fieldErrors = estado.fieldErrors - "formaFarmaceutica"
                ).limpiarEstadoGuardado()
            } else {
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
                val concentracionFinal = if (dosisUniValida) estado.concentracionFarmaceutica else dosisVal
                val adicionalesFinales = estado.principiosActivosAdicionales.map { prin ->
                    val (valAdi, uniAdi) = CatalogoFarmaceutico.separarDosis(prin.concentracion)
                    val uniAdiValida = CatalogoFarmaceutico.errorFormaYConcentracion(nuevaForma, uniAdi) == null
                    val concAdiFinal = if (uniAdiValida) prin.concentracion else valAdi
                    prin.copy(concentracion = concAdiFinal)
                }
                val empCompatibles = CatalogoFarmaceutico.obtenerEmpaquesPorForma(nuevaForma, CatalogoEmpaques.EMPAQUES_VALIDOS)
                val uniCompatibles = CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(nuevaForma, empaqueFinal, CatalogoEmpaques.obtenerUnidadesPorEmpaque(empaqueFinal))
                val fraccionarValido = CatalogoEmpaques.permiteFraccionarPresentacion(empaqueFinal, unidadFinal, cantidadFinal)
                estado.copy(
                    formaFarmaceutica = nuevaForma,
                    empaque = empaqueFinal,
                    unidadMedida = unidadFinal,
                    cantidadContenido = cantidadFinal,
                    concentracionFarmaceutica = concentracionFinal,
                    principiosActivosAdicionales = adicionalesFinales,
                    empaquesDisponibles = empCompatibles,
                    unidadesDisponibles = uniCompatibles,
                    permiteFraccionar = if (!fraccionarValido) false else estado.permiteFraccionar,
                    fieldErrors = estado.fieldErrors - "formaFarmaceutica" - "concentracionFarmaceutica" - "principiosAdicionales"
                ).limpiarEstadoGuardado()
            }
        }
    }

    /** Actualiza el registro sanitario del medicamento. */
    fun onRegistroSanitarioChanged(nuevo: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                registroSanitario = nuevo.take(80),
                fieldErrors = it.fieldErrors - "registroSanitario"
            ).limpiarEstadoGuardado()
        }
    }

    /** Actualiza el laboratorio/fabricante. */
    fun onLaboratorioChanged(nuevo: String) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                laboratorio = nuevo.take(80),
                fieldErrors = it.fieldErrors - "laboratorio"
            ).limpiarEstadoGuardado()
        }
    }

    fun onCategoriaChanged(nueva: String) {
        val catTexto = nueva.take(40)
        _uiState.update {
            val advertencia = if (catTexto != it.advertenciaCategoriaPara) null else it.advertenciaCategoriaPara
            val errors = it.fieldErrors.toMutableMap().apply { remove("categoria") }
            it.copy(
                categoriaNombre = catTexto,
                advertenciaCategoriaPara = advertencia,
                avisoCategoriaParecida = null,
                fieldErrors = errors
            ).limpiarEstadoGuardado()
        }
    }

    fun onProveedorChanged(proveedorId: String, proveedorNombre: String) {
        _uiState.update {
            it.copy(
                proveedorId = proveedorId,
                proveedorNombre = proveedorNombre
            ).limpiarEstadoGuardado()
        }
    }

    fun onEmpaqueChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Envase protegido por existencias físicas
        val empNormalizado = CatalogoEmpaques.normalizarEmpaque(nuevo)
        val s = _uiState.value
        val uniCompatibles = if (s.modoMedicamento) {
            CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(s.formaFarmaceutica, empNormalizado, CatalogoEmpaques.obtenerUnidadesPorEmpaque(empNormalizado))
        } else {
            CatalogoEmpaques.obtenerUnidadesPorEmpaque(empNormalizado)
        }
        val uniActual = s.unidadMedida
        val uniSigueValida = uniActual.isNotBlank() && uniCompatibles.any { it.equals(uniActual, ignoreCase = true) }
        val uniFinal = if (uniSigueValida) uniActual else ""
        val cantNormalizada = CatalogoEmpaques.normalizarCantidad(s.cantidadContenido, uniFinal)
        val fraccionarValido = CatalogoEmpaques.permiteFraccionarPresentacion(empNormalizado, uniFinal, cantNormalizada)
        _uiState.update {
            it.copy(
                empaque = empNormalizado,
                unidadMedida = uniFinal,
                cantidadContenido = cantNormalizada,
                empaquesDisponibles = if (it.esMedicamento) CatalogoFarmaceutico.obtenerEmpaquesPorForma(it.formaFarmaceutica, CatalogoEmpaques.EMPAQUES_VALIDOS) else CatalogoEmpaques.EMPAQUES_VALIDOS,
                unidadesDisponibles = uniCompatibles,
                permiteFraccionar = if (!fraccionarValido) false else it.permiteFraccionar,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    fun onCantidadContenidoChanged(nuevo: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Contenido protegido por existencias físicas
        val s = _uiState.value
        val normalizado = CatalogoEmpaques.normalizarCantidad(nuevo, s.unidadMedida)
        val fraccionarValido = CatalogoEmpaques.permiteFraccionarPresentacion(s.empaque, s.unidadMedida, normalizado)
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("cantidadContenido") }
            it.copy(
                cantidadContenido = normalizado,
                permiteFraccionar = if (!fraccionarValido) false else it.permiteFraccionar,
                fieldErrors = errors,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
        }
    }

    fun onUnidadMedidaChanged(nueva: String) {
        if (_uiState.value.hasStockOrHistory) return // BLOQUEADO: Unidad protegida por existencias físicas
        val unitNormalizada = CatalogoEmpaques.normalizarUnidad(nueva)
        val s = _uiState.value
        val empCompatibles = if (s.modoMedicamento) {
            CatalogoFarmaceutico.obtenerEmpaquesPorForma(s.formaFarmaceutica, CatalogoEmpaques.obtenerEmpaquesPorUnidad(unitNormalizada))
        } else {
            CatalogoEmpaques.obtenerEmpaquesPorUnidad(unitNormalizada)
        }
        val empActual = s.empaque
        val empSigueValido = empActual.isNotBlank() && empCompatibles.any { it.equals(empActual, ignoreCase = true) }
        val empFinal = if (empSigueValido) empActual else ""
        val cantNormalizada = CatalogoEmpaques.normalizarCantidad(s.cantidadContenido, unitNormalizada)
        val fraccionarValido = CatalogoEmpaques.permiteFraccionarPresentacion(empFinal, unitNormalizada, cantNormalizada)
        _uiState.update {
            val errors = it.fieldErrors.toMutableMap().apply { remove("unidadMedida") }
            it.copy(
                unidadMedida = unitNormalizada,
                empaque = empFinal,
                cantidadContenido = cantNormalizada,
                empaquesDisponibles = empCompatibles,
                unidadesDisponibles = if (it.esMedicamento) CatalogoFarmaceutico.obtenerUnidadesContenidoPorForma(it.formaFarmaceutica, empFinal, CatalogoEmpaques.obtenerUnidadesPorEmpaque(empFinal)) else CatalogoEmpaques.obtenerUnidadesPorEmpaque(empFinal),
                permiteFraccionar = if (!fraccionarValido) false else it.permiteFraccionar,
                fieldErrors = errors,
                parecidoPorConfirmar = null
            ).limpiarEstadoGuardado()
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
            ).limpiarEstadoGuardado()
        }

        val turnoCodigo = ++correlativoVerificacionCodigo
        verificarCodigoJob?.cancel()
        if (limpio.length >= CodigoBarraHelper.LONGITUD_MINIMA) {
            verificarCodigoJob = viewModelScope.launch {
                try {
                    delay(300)
                    val existente = repository.buscarProductoPorCodigoBarras(cid, limpio, s.productoId)
                    if (!GuardasFichaProducto.esRespuestaVerificacionVigente(turnoCodigo, correlativoVerificacionCodigo)) return@launch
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
                    android.util.Log.w("EditarProductoVM", "Verificación previa de código no disponible (se re-verifica al guardar): ${e.message}")
                }
            }
        }
    }

    /**
     * Sincroniza la condición de venta completa (SSOT R25): clasificacionControl y requiereReceta
     * nacen de una sola decisión canónica.
     */
    fun onCondicionVentaChanged(condicion: CondicionVenta) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                clasificacionControl = condicion.clave,
                requiereReceta = condicion.requiereReceta,
                fieldErrors = it.fieldErrors - "condicionVenta"
            ).limpiarEstadoGuardado()
        }
    }

    fun onRequiereRecetaChanged(nuevo: Boolean) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                requiereReceta = nuevo,
                clasificacionControl = if (!nuevo) "VENTA_LIBRE" else if (it.clasificacionControl == "VENTA_LIBRE") "CONTROLADO" else it.clasificacionControl
            ).limpiarEstadoGuardado()
        }
    }

    fun onPermiteFraccionarChanged(nuevo: Boolean) {
        _uiState.update {
            if (nuevo && !it.permiteFraccionarFicha) return@update it
            it.copy(
                permiteFraccionar = nuevo
            ).limpiarEstadoGuardado()
        }
    }

    fun onEsRefrigeradoChanged(nuevo: Boolean) {
        if (!puedeEditarFichaClinica()) return
        _uiState.update {
            it.copy(
                esRefrigerado = nuevo
            ).limpiarEstadoGuardado()
        }
    }

    fun onCondicionComercialChanged(condicion: String) {
        if (!puedeEditarFichaClinica()) return
        val normalizada = CatalogoFarmaceutico.normalizarCondicionComercial(condicion)
        _uiState.update {
            it.copy(
                condicionComercial = normalizada,
                fieldErrors = it.fieldErrors - "condicionComercial"
            ).limpiarEstadoGuardado()
        }
    }

    /**
     * Vuelve a la ficha desde un error de negocio, sin borrar lo escrito.
     *
     * El error ya explicó qué corregir. La persona vuelve al formulario con
     * sus datos intactos; no se reintenta a ciegas ni se pierde el borrador.
     */
    fun volverALaFicha() {
        _uiState.update {
            it.copy(
                estadoGuardado = EstadoGuardadoEdicion.IDLE,
                mensajeErrorGuardado = null,
                errorReintentable = false,
                faseVerificacionActual = null,
                fasesCompletadas = emptyList(),
                faseFallida = null
            )
        }
    }

    /**
     * Reintenta lo que falló sin borrar lo escrito.
     */
    fun reintentarGuardado() {
        val s = _uiState.value
        if (s.baselineSnapshot == null && s.productoId.isNotBlank()) {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    estadoGuardado = EstadoGuardadoEdicion.IDLE,
                    mensajeErrorGuardado = null
                )
            }
            cargarProducto(s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }, s.productoId)
            return
        }
        guardarCambios()
    }

    /** La persona confirma que el parecido es un producto distinto: se guarda. */
    fun confirmarParecidoYGuardar() {
        if (_uiState.value.parecidoPorConfirmar == null) return
        _uiState.update { it.copy(parecidoPorConfirmar = null, permitirParecidoPendiente = true) }
        guardarCambios()
    }

    /** Revisar el nombre: se apaga el aviso sin guardar nada. */
    fun descartarParecido() {
        _uiState.update { it.copy(parecidoPorConfirmar = null) }
    }

    /**
     * Guarda los cambios de la ficha en la nube.
     */
    fun guardarCambios() {
        val s = _uiState.value
        if (s.estadoGuardado == EstadoGuardadoEdicion.GUARDANDO) return
        if (s.isLoading) return
        // Sin la ficha cargada no se puede guardar: el formulario estaría
        // incompleto y pisaría datos reales del producto. Primero se reintenta
        // la carga, que conserva lo que la persona haya escrito.
        if (s.baselineSnapshot == null) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "La ficha no se cargó completa. Vuelve a cargarla antes de guardar.",
                    errorReintentable = true
                )
            }
            return
        }
        // Un reintento sin cambios no debe subir la versión ni escribir una
        // auditoría vacía (por ejemplo, después de un conflicto ya recargado).
        if (!s.isAnyFieldChanged) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.IDLE,
                    mensajeErrorGuardado = null,
                    errorReintentable = false
                )
            }
            return
        }
        val permitirParecido = s.permitirParecidoPendiente
        _uiState.update {
            it.copy(
                permitirParecidoPendiente = false,
                errorReintentable = false
            )
        }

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

        if (com.app.administradorfarmadon.inventario.compartido.logica.StructuralProductValidator.detectarBasuraEvidente(s.nombre.trim())) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("nombre" to "Nombre no válido: verifica el nombre del producto."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Nombre no válido: verifica el nombre del producto."
                )
            }
            return
        }

        // Validación clínica y farmacéutica de coherencia canónica
        val erroresCoherencia = GuardasFichaProducto.erroresDeCoherencia(
            esMedicamento = s.modoMedicamento,
            formaFarmaceutica = s.formaFarmaceutica,
            unidadMedida = s.unidadMedida,
            concentracionFarmaceutica = s.concentracionFarmaceutica,
            empaque = s.empaque,
            permitirParejaHeredada = s.parejaFisicaHeredada
        )
        val erroresFicha = GuardasFichaProducto.erroresDeFicha(
            laboratorio = s.laboratorio,
            codigoBarras = s.codigoBarras,
            cantidadContenido = s.cantidadContenido,
            unidadMedida = s.unidadMedida
        )
        val erroresClinicos = erroresCoherencia + erroresFicha
        if (erroresClinicos.isNotEmpty()) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + erroresClinicos,
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = erroresClinicos.values.first()
                )
            }
            return
        }

        // Ficha farmacéutica con su dueño único (el mismo validador que usa la
        // puerta de crear como última barrera): el error se ve en su campo
        // ANTES de tocar la nube (R28). El medicamento nace con lo esencial;
        // lo opcional que la persona escribió se valida de verdad.
        if (s.modoMedicamento) {
            val (dosisValor, dosisUnidadCruda) = CatalogoFarmaceutico.separarDosis(s.concentracionFarmaceutica)
            val erroresFicha = ValidadorFichaFarmaceutica.validar(
                esMedicamento = true,
                principioActivo = s.principioActivo,
                concentracion = dosisValor,
                concentracionUnidad = CatalogoFarmaceutico.normalizarUnidadConcentracion(dosisUnidadCruda),
                condicionComercial = s.condicionComercial,
                registroSanitario = s.registroSanitario,
                principiosAdicionales = s.principiosActivosAdicionales
            )
            if (erroresFicha.isNotEmpty()) {
                val erroresPorCampo = erroresFicha.associate { errorFicha ->
                    val clave = when (errorFicha.campo) {
                        CampoFichaFarmaceutica.PRINCIPIO_ACTIVO -> "principioActivo"
                        CampoFichaFarmaceutica.CONCENTRACION -> "concentracionFarmaceutica"
                        CampoFichaFarmaceutica.PRINCIPIOS_ADICIONALES -> "principiosAdicionales"
                        CampoFichaFarmaceutica.CONDICION_COMERCIAL -> "condicionComercial"
                        CampoFichaFarmaceutica.REGISTRO_SANITARIO -> "registroSanitario"
                    }
                    clave to errorFicha.mensaje
                }
                _uiState.update {
                    it.copy(
                        fieldErrors = it.fieldErrors + erroresPorCampo,
                        estadoGuardado = EstadoGuardadoEdicion.ERROR,
                        mensajeErrorGuardado = erroresFicha.first().mensaje
                    )
                }
                return
            }
        }

        // Resolución canónica de laboratorio
        val laboratoriosConfirmados = (s.estadoLaboratoriosGlobales as? EstadoCatalogo.Disponible)?.items?.map { it.nombre }.orEmpty()
        var laboratorioFinal = s.laboratorio.trim()
        if (laboratorioFinal.isNotBlank()) {
            when (val resLab = IdentidadLaboratorio.resolver(laboratorioFinal, laboratoriosConfirmados)) {
                is IdentidadLaboratorio.Resolucion.Existente -> laboratorioFinal = resLab.nombre
                is IdentidadLaboratorio.Resolucion.Similar -> {
                    // Si es Similar no se fusiona en silencio: se respeta el nombre escrito por el usuario
                    laboratorioFinal = s.laboratorio.trim()
                }
                is IdentidadLaboratorio.Resolucion.Nuevo -> {
                    laboratorioFinal = s.laboratorio.trim()
                }
                is IdentidadLaboratorio.Resolucion.Invalido -> {
                    _uiState.update {
                        it.copy(
                            fieldErrors = it.fieldErrors + ("laboratorio" to resLab.mensaje),
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = resLab.mensaje
                        )
                    }
                    return
                }
            }
        }

        // La categoría es OBLIGATORIA
        val categoriaResuelta = s.categoriaNombre.trim()
        var categoriaCanonica: String? = null
        if (categoriaResuelta.isBlank()) {
            _uiState.update {
                it.copy(
                    fieldErrors = it.fieldErrors + ("categoria" to "Elige la categoría del producto (es obligatoria)."),
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Elige la categoría del producto (es obligatoria)."
                )
            }
            return
        }
        when (val resolucion = IdentidadCategoria.resolver(categoriaResuelta, s.categoriasParaResolver)) {
            is IdentidadCategoria.Resolucion.Existente -> categoriaCanonica = resolucion.categoria.nombre

            is IdentidadCategoria.Resolucion.Parecida -> {
                if (s.advertenciaCategoriaPara != categoriaResuelta) {
                    _uiState.update {
                        it.copy(
                            advertenciaCategoriaPara = categoriaResuelta,
                            avisoCategoriaParecida = "Se parece a '${resolucion.categoria.nombre}', que ya existe en el catálogo. Corrige el campo, o toca Guardar otra vez para crear '$categoriaResuelta'."
                        )
                    }
                    return
                }
            }

            IdentidadCategoria.Resolucion.Nueva -> Unit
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

        // Coherencia Envase + Unidad + Cantidad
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

        if (!s.parejaFisicaHeredada && !CatalogoEmpaques.combinaEnvaseYUnidad(empTrimE, uniTrimE)) {
            val empaques = CatalogoEmpaques.obtenerEmpaquesPorUnidad(uniTrimE).take(3).joinToString(", ")
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Envase y unidad no combinan. Para $uniTrimE usa: $empaques"
                )
            }
            return
        }

        val cid = s.clienteId.ifBlank { SessionManager.clienteIdGarantizado }

        if (cid.isBlank()) {
            _uiState.update {
                it.copy(
                    estadoGuardado = EstadoGuardadoEdicion.ERROR,
                    mensajeErrorGuardado = "Sesión no válida. Inicia sesión en Viora."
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

        // Tipo canónico derivado de la regla clínica
        val tipoFinal = if (s.modoMedicamento) "MEDICAMENTO" else "GENERAL"
        val fraccionarFinal = if (!CatalogoEmpaques.permiteFraccionarPresentacion(empTrimE, uniTrimE, cantTrimE)) false else s.permiteFraccionar
        val categoriaFinal = categoriaCanonica ?: CatalogoEmpaques.limpiarCategoria(categoriaResuelta)

        viewModelScope.launch {
            repository.guardarEdicionProducto(
                clienteId = cid,
                productoId = s.productoId,
                nombre = GuardasFichaProducto.nombreParaGuardar(s.nombre),
                principioActivo = s.principioActivo.trim(),
                laboratorio = laboratorioFinal,
                principiosActivos = s.principiosActivosParaGuardar,
                concentracionFarmaceutica = s.concentracionFarmaceutica.trim(),
                formaFarmaceutica = s.formaFarmaceutica.trim(),
                registroSanitario = s.registroSanitario.trim(),
                condicionComercial = s.condicionComercial,
                clasificacionControl = s.clasificacionControl,
                tipoProducto = tipoFinal,
                categoriaNombre = categoriaFinal,
                proveedorId = s.proveedorId.trim(),
                proveedorNombre = s.proveedorNombre.trim(),
                empaque = empTrimE,
                contenido = cantTrimE,
                contenidoUnidad = uniTrimE,
                codigoBarras = s.codigoBarras.trim(),
                requiereReceta = s.requiereReceta,
                esRefrigerado = s.esRefrigerado,
                permiteFraccionar = fraccionarFinal,
                permitirParecido = permitirParecido,
                requiereRevisionCategoria = s.advertenciaCategoriaPara == categoriaResuelta,
                versionEsperada = s.versionFicha,
                onFase = { fase ->
                    _uiState.update { est ->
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
                val newSnapshot = ProductoFichaSnapshot(
                    nombre = GuardasFichaProducto.nombreParaGuardar(s.nombre),
                    principioActivo = s.principioActivo.trim(),
                    laboratorio = laboratorioFinal,
                    principiosActivos = s.principiosActivosParaGuardar,
                    concentracionFarmaceutica = s.concentracionFarmaceutica.trim(),
                    formaFarmaceutica = s.formaFarmaceutica.trim(),
                    registroSanitario = s.registroSanitario.trim(),
                    categoriaNombre = categoriaFinal,
                    proveedorId = s.proveedorId.trim(),
                    proveedorNombre = s.proveedorNombre.trim(),
                    empaque = empTrimE,
                    cantidadContenido = cantTrimE,
                    unidadMedida = uniTrimE,
                    codigoBarras = s.codigoBarras.trim(),
                    requiereReceta = s.requiereReceta,
                    esRefrigerado = s.esRefrigerado,
                    permiteFraccionar = fraccionarFinal,
                    condicionComercial = s.condicionComercial,
                    clasificacionControl = s.clasificacionControl
                )
                _uiState.update { current ->
                    current.copy(
                        categoriaNombre = categoriaFinal,
                        laboratorio = laboratorioFinal,
                        tipoProducto = tipoFinal,
                        originalProduct = current.originalProduct?.conFichaGuardada(newSnapshot, tipoFinal),
                        baselineSnapshot = newSnapshot,
                        versionFicha = current.versionFicha + 1,
                        permiteFraccionar = fraccionarFinal,
                        avisoCategoriaParecida = null,
                        estadoGuardado = EstadoGuardadoEdicion.EXITO,
                        fasesCompletadas = current.fasesCompletadas + listOfNotNull(current.faseVerificacionActual),
                        faseVerificacionActual = null,
                        faseFallida = null
                    )
                }
            }.onFailure { e ->
                if (e is ConflictoEdicionException) {
                    val aviso = e.message
                        ?: "Otra persona guardó esta ficha mientras la editabas. Revisa la ficha actualizada y vuelve a escribir tus cambios."
                    _uiState.update {
                        it.copy(
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = aviso,
                            errorReintentable = false,
                            faseFallida = it.faseVerificacionActual,
                            faseVerificacionActual = null
                        )
                    }
                    cargarProducto(cid, s.productoId, avisoTrasCarga = aviso)
                } else if (e is IdentidadParecidaException) {
                    _uiState.update {
                        it.copy(
                            estadoGuardado = EstadoGuardadoEdicion.IDLE,
                            mensajeErrorGuardado = null,
                            errorReintentable = false,
                            faseVerificacionActual = null,
                            fasesCompletadas = emptyList(),
                            faseFallida = null,
                            parecidoPorConfirmar = e.similar
                        )
                    }
                } else {
                    val error = e as? Exception ?: Exception(e.message)
                    _uiState.update {
                        it.copy(
                            estadoGuardado = EstadoGuardadoEdicion.ERROR,
                            mensajeErrorGuardado = ErrorNube.mensaje(error, "guardar los cambios"),
                            errorReintentable = ErrorNube.esReintentable(error),
                            faseFallida = it.faseVerificacionActual,
                            faseVerificacionActual = null
                        )
                    }
                }
            }
        }
    }
}

/**
 * Original refrescado tras guardar, sin mutar (UDF estricto, R25).
 */
internal fun MoldeProductos.conFichaGuardada(
    ficha: ProductoFichaSnapshot,
    tipoProducto: String
): MoldeProductos = copy(
    productoBase = productoBase.copy(
        nombre = ficha.nombre,
        tipoProducto = tipoProducto,
        principioActivo = ficha.principioActivo,
        laboratorio = ficha.laboratorio,
        principiosActivos = ficha.principiosActivos,
        concentracionFarmaceutica = ficha.concentracionFarmaceutica,
        formaFarmaceutica = ficha.formaFarmaceutica,
        registroSanitario = ficha.registroSanitario,
        categoriaNombre = ficha.categoriaNombre,
        categoriaPrincipal = ficha.categoriaNombre,
        contenido = ficha.cantidadContenido,
        contenidoUnidad = ficha.unidadMedida,
        codigo = ficha.codigoBarras,
        requiereReceta = ficha.requiereReceta
    ),
    precioStock = precioStock.copy(
        empaque = ficha.empaque,
        permiteFraccionar = ficha.permiteFraccionar
    ),
    loteInfo = loteInfo.copy(
        proveedorBaseId = ficha.proveedorId,
        proveedorBaseNombre = ficha.proveedorNombre,
        temperaturaAlmacenamiento = if (ficha.esRefrigerado) "REFRIGERACION" else "AMBIENTE"
    )
)
