package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.datos.MoverCategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.CategoriaProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaMantenimientoCategoria
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Estado que gobierna la ventana modal de progreso atómico de categorías.
 *
 * Sigue el patrón SSOT (Regla R25): una sola estructura inmutable que transporta
 * el tipo de operación, la categoría origen, el destino o nuevo nombre, el
 * progreso real, el resultado y los mensajes de cierre.
 *
 * @property esFusion true si es fusión/unificación; false si es renombrado.
 * @property origenNombre Categoría que se modifica o traslada.
 * @property destinoONuevoNombre Categoría destino o nombre nuevo asignado.
 * @property enCurso true mientras las tandas atómicas se ejecutan en Firestore.
 * @property progreso Contadores y fase reportados por [MoverCategoriaRepository].
 * @property exitoMensaje Confirmación final cuando la operación terminó bien.
 * @property errorMensaje Causa en lenguaje humano si la operación falló.
 * @property resultado Categoría que queda seleccionada al cerrar con éxito.
 */
data class EstadoProgresoOperacion(
    val esFusion: Boolean,
    val origenNombre: String,
    val destinoONuevoNombre: String,
    val enCurso: Boolean = true,
    val progreso: MoverCategoriaRepository.Progreso = MoverCategoriaRepository.Progreso(0, 0),
    val exitoMensaje: String? = null,
    val errorMensaje: String? = null,
    val resultado: CategoriaProducto? = null
)

/**
 * Dueña de la ejecución del organizador de categorías.
 *
 * Vive en el `viewModelScope` del inventario: si la tablet gira o la ventana se
 * reacomoda, el renombrado o la fusión siguen corriendo en todas las sucursales
 * y la pantalla vuelve a dibujar el mismo progreso (no se corta a mitad).
 * La UI solo dibuja el estado y avisa la intención; jamás crea repositorios ni
 * lanza la operación desde el scope de la composición (R5/R25).
 *
 * @param scope Scope dueño de las corrutinas (siempre el del ViewModel).
 */
internal class MantenimientoCategoriasLogica(private val scope: CoroutineScope) {

    private val repoCategorias = CategoriaRepository()
    private val repoMovimiento = MoverCategoriaRepository()

    private val _catalogo = MutableStateFlow<List<CategoriaProducto>>(emptyList())
    /** Diccionario de categorías de la farmacia, en vivo. */
    val catalogo: StateFlow<List<CategoriaProducto>> = _catalogo.asStateFlow()

    private val _errorCatalogo = MutableStateFlow<String?>(null)
    /** Causa en palabras simples si el diccionario no se pudo leer. */
    val errorCatalogo: StateFlow<String?> = _errorCatalogo.asStateFlow()

    private val _operacion = MutableStateFlow<EstadoProgresoOperacion?>(null)
    /** Operación en curso o recién terminada (null = sin ventana de progreso). */
    val operacion: StateFlow<EstadoProgresoOperacion?> = _operacion.asStateFlow()

    private var escuchaCatalogo: Job? = null
    private var operacionJob: Job? = null
    private var repetirUltimaOperacion: (() -> Unit)? = null

    /**
     * Empieza a escuchar el diccionario y auto-descubre categorías en memoria.
     *
     * @param categoriasEnMemoria Categorías vistas en la tabla de inventario.
     */
    fun abrir(categoriasEnMemoria: List<String>) {
        if (escuchaCatalogo?.isActive == true) return
        val clienteId = SessionManager.clienteIdGarantizado
        escuchaCatalogo = scope.launch {
            try {
                repoCategorias.autoDescubrirCategorias(clienteId, categoriasEnMemoria)
                repoCategorias.observarCategorias().collect { lista ->
                    _catalogo.value = lista
                    _errorCatalogo.value = null
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _errorCatalogo.value = TraductorErroresHumanos
                    .traducir(e, "cargar tu diccionario de categorías")
                    .texto()
            }
        }
    }

    /** Apaga la escucha del diccionario al salir del organizador (cero pantallas zombis). */
    fun cerrar() {
        escuchaCatalogo?.cancel()
        escuchaCatalogo = null
        _catalogo.value = emptyList()
        _errorCatalogo.value = null
    }

    /**
     * Cuenta los productos vinculados a una categoría en todas las sucursales.
     *
     * Es solo una lectura de apoyo para mostrar el número real antes de fusionar.
     *
     * @param categoria Categoría a contar.
     * @return Productos vinculados en toda la farmacia.
     */
    suspend fun contarProductos(categoria: CategoriaProducto): Int =
        repoMovimiento.contarEnFarmacia(categoria)

    /**
     * Renombra o unifica una categoría según lo que la persona escribió.
     *
     * El plan se recalcula aquí con el diccionario vigente (no con la copia que
     * tenía la pantalla), así el destino es la verdad del servidor.
     *
     * @param categoria Categoría abierta en el lienzo.
     * @param nuevoNombre Texto que escribió la persona.
     */
    fun renombrar(categoria: CategoriaProducto, nuevoNombre: String) {
        if (_operacion.value?.enCurso == true) return
        val ejecutar = { ejecutarRenombre(categoria, nuevoNombre) }
        repetirUltimaOperacion = ejecutar
        ejecutar()
    }

    /**
     * Fusiona la categoría origen dentro de la receptora elegida.
     *
     * @param origen Categoría que desaparece.
     * @param destino Categoría que recibe los productos.
     */
    fun fusionar(origen: CategoriaProducto, destino: CategoriaProducto) {
        if (_operacion.value?.enCurso == true) return
        val ejecutar = { ejecutarFusion(origen, destino) }
        repetirUltimaOperacion = ejecutar
        ejecutar()
    }

    /** Reintenta exactamente la última operación que falló. */
    fun reintentar() {
        repetirUltimaOperacion?.invoke()
    }

    /** Cierra la ventana de progreso y olvida el reintento pendiente. */
    fun cerrarOperacion() {
        if (_operacion.value?.enCurso == true) return
        _operacion.value = null
        repetirUltimaOperacion = null
    }

    private fun ejecutarRenombre(categoria: CategoriaProducto, nuevoNombre: String) {
        val diccionario = _catalogo.value
        val plan = ReglaMantenimientoCategoria.planRenombre(categoria, nuevoNombre, diccionario)
        if (plan is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado) {
            _operacion.value = EstadoProgresoOperacion(
                esFusion = false,
                origenNombre = categoria.nombre,
                destinoONuevoNombre = nuevoNombre.trim(),
                enCurso = false,
                errorMensaje = plan.motivo
            )
            return
        }
        val nombreDestino = nombreCanonicoDelPlan(plan, nuevoNombre)
        val esUnion = plan is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente
        _operacion.value = EstadoProgresoOperacion(
            esFusion = esUnion,
            origenNombre = categoria.nombre,
            destinoONuevoNombre = nombreDestino,
            enCurso = true,
            progreso = MoverCategoriaRepository.Progreso(
                0, 0, fase = "Consultando catálogo en todas las sucursales..."
            )
        )
        operacionJob?.cancel()
        operacionJob = scope.launch {
            try {
                when (plan) {
                    is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> {
                        val r = repoMovimiento.renombrarTexto(categoria, plan.canonico) { progreso ->
                            aplicarProgreso(progreso)
                        }
                        val actualizada = categoria.copy(nombre = plan.canonico)
                        cerrarConExito(
                            resultado = actualizada,
                            mensaje = "Listo: renombrada a \"${plan.canonico}\" (${r.movidos} productos actualizados en ${r.sucursales} sucursal(es))."
                        )
                    }

                    is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> {
                        val r = repoMovimiento.moverTodo(categoria, plan.destino.id, plan.destino.nombre) { progreso ->
                            aplicarProgreso(progreso)
                        }
                        cerrarConExito(
                            resultado = plan.destino,
                            mensaje = "Listo: productos fusionados en \"${plan.destino.nombre}\" (${r.movidos} productos en ${r.sucursales} sucursal(es))."
                        )
                    }

                    is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> {
                        val destino = repoMovimiento.asegurarDestino(plan.llaveNueva, plan.canonico)
                        val r = repoMovimiento.moverTodo(categoria, destino.id, destino.nombre) { progreso ->
                            aplicarProgreso(progreso)
                        }
                        cerrarConExito(
                            resultado = destino,
                            mensaje = "Listo: creada \"${destino.nombre}\" con ${r.movidos} productos en ${r.sucursales} sucursal(es)."
                        )
                    }

                    is ReglaMantenimientoCategoria.PlanRenombre.Bloqueado -> Unit
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                cerrarConError(e, "No se pudo renombrar. Revisa tu conexión a internet.")
            }
        }
    }

    private fun ejecutarFusion(origen: CategoriaProducto, destino: CategoriaProducto) {
        _operacion.value = EstadoProgresoOperacion(
            esFusion = true,
            origenNombre = origen.nombre,
            destinoONuevoNombre = destino.nombre,
            enCurso = true,
            progreso = MoverCategoriaRepository.Progreso(
                0, 0, fase = "Consultando productos en todas las sucursales..."
            )
        )
        operacionJob?.cancel()
        operacionJob = scope.launch {
            try {
                val r = repoMovimiento.moverTodo(origen, destino.id, destino.nombre) { progreso ->
                    aplicarProgreso(progreso)
                }
                cerrarConExito(
                    resultado = destino,
                    mensaje = "Listo: ${r.movidos} productos trasladados exitosamente a \"${destino.nombre}\" en ${r.sucursales} sucursal(es). La categoría origen se retiró del catálogo sin dejar productos sueltos."
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                cerrarConError(e, "No se pudo fusionar. Revisa tu conexión a internet.")
            }
        }
    }

    private fun aplicarProgreso(progreso: MoverCategoriaRepository.Progreso) {
        _operacion.value = _operacion.value?.copy(progreso = progreso)
    }

    private fun cerrarConExito(resultado: CategoriaProducto, mensaje: String) {
        _operacion.value = _operacion.value?.copy(
            enCurso = false,
            exitoMensaje = mensaje,
            resultado = resultado
        )
    }

    private fun cerrarConError(error: Throwable, respaldo: String) {
        _operacion.value = _operacion.value?.copy(
            enCurso = false,
            errorMensaje = error.message ?: respaldo
        )
    }

    /**
     * Nombre definitivo que quedará en el catálogo según el plan calculado.
     *
     * @param plan Plan de renombre vigente.
     * @param nuevoNombre Texto que escribió la persona.
     * @return Nombre canónico del destino.
     */
    private fun nombreCanonicoDelPlan(
        plan: ReglaMantenimientoCategoria.PlanRenombre,
        nuevoNombre: String
    ): String = when (plan) {
        is ReglaMantenimientoCategoria.PlanRenombre.SoloTexto -> plan.canonico
        is ReglaMantenimientoCategoria.PlanRenombre.MoverAExistente -> plan.destino.nombre
        is ReglaMantenimientoCategoria.PlanRenombre.CrearYMover -> plan.canonico
        else -> nuevoNombre.trim()
    }
}
