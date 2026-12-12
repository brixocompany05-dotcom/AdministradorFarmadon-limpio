package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CrearProductoRepository
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.ImportacionArchivoLector
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.AnalizadorGeminiImportacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CampoImportacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaImportacionLista
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ImportacionListaContrato
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Pantalla del asistente «Importar lista»: elegir el archivo o ver cómo quedarán. */
enum class PasoImportarLista { ARCHIVO, REVISION }

/** Campo editable de la ficha en revisión (pantalla completa). */
enum class CampoFormularioImportacion {
    NOMBRE, CODIGO, PRECIO, EMPAQUE, CONTENIDO, UNIDAD, CATEGORIA, LABORATORIO,
    PRINCIPIO_ACTIVO, STOCK_CANTIDAD, STOCK_LOTE, STOCK_VENCIMIENTO, STOCK_COSTO
}

/** Estado del asistente: archivo leído, productos interpretados y creación en curso. */
data class ImportarListaUiState(
    val paso: PasoImportarLista = PasoImportarLista.ARCHIVO,
    val nombreArchivo: String = "",
    val cargandoArchivo: Boolean = false,
    val errorArchivo: String? = null,
    val encabezados: List<String> = emptyList(),
    val totalFilasDatos: Int = 0,
    /** true si el archivo superó el tope de filas: el resto no entró. */
    val archivoTruncado: Boolean = false,
    /** true si el Excel trae varias hojas (solo se leyó la primera). */
    val archivoMultiHoja: Boolean = false,
    val mapeo: List<CampoImportacion> = emptyList(),
    /** true si la IA ayudó a interpretar columnas poco claras de este archivo. */
    val interpretadoConIa: Boolean = false,
    val filas: List<FilaImportacionLista> = emptyList(),
    /** Fila abierta en el formulario de la derecha (pantalla completa). */
    val seleccionadoLinea: Int? = null,
    /** Filas que la persona quitó de esta importación (checkbox/interruptor). */
    val excluidas: Set<Int> = emptySet(),
    val importando: Boolean = false,
    val hechos: Int = 0,
    val total: Int = 0,
    val creados: Int = 0,
    val conProblema: Int = 0,
    val yaExistian: Int = 0,
    /** Productos recién creados (id + nombre), para auditarlos al terminar. */
    val creadosDetalle: List<com.app.administradorfarmadon.inventario
        .crearproductogeneral.datos.ProductoCreadoImportacion> = emptyList(),
    /** Segundos estimados restantes mientras importa; null si aún no hay ritmo. */
    val estimadoSegundosRestantes: Int? = null,
    val problemas: List<String> = emptyList(),
    val terminado: Boolean = false
) {
    val filasValidas: Int get() = filas.count { it.valida }
    val filasSaltadas: Int get() = filas.size - filasValidas
    /** Listas para crear: válidas y además incluidas por la persona. */
    val filasListas: Int get() = filas.count { it.valida && it.numeroLinea !in excluidas }
    /** Productos reales a crear: filas agrupadas (mismo producto = una ficha). */
    val productosListos: Int get() = filas
        .filter { it.valida && it.numeroLinea !in excluidas }
        .groupBy {
            ImportacionListaContrato.normalizarClave(it.nombre) + "|" +
                ImportacionListaContrato.normalizarClave(it.principioActivo)
        }.size
    /** Requieren atención: no válidas pero incluidas (se muestran para corregir). */
    val filasAtencion: Int get() = filas.count { !it.valida && it.numeroLinea !in excluidas }
    /** Omitidas a propósito por la persona. */
    val filasOmitidas: Int get() = filas.count { it.numeroLinea in excluidas }
    /** Productos (grupos) incluidos con alguna fila que requiere atención. */
    val productosAtencion: Int get() = filas
        .filter { it.numeroLinea !in excluidas }
        .groupBy {
            ImportacionListaContrato.normalizarClave(it.nombre) + "|" +
                ImportacionListaContrato.normalizarClave(it.principioActivo)
        }.values.count { grupo -> grupo.any { !it.valida } }
    /** Productos (grupos) omitidos por completo por la persona. */
    val productosOmitidos: Int get() = filas
        .groupBy {
            ImportacionListaContrato.normalizarClave(it.nombre) + "|" +
                ImportacionListaContrato.normalizarClave(it.principioActivo)
        }.values.count { grupo -> grupo.all { it.numeroLinea in excluidas } }
    val hayArchivo: Boolean get() = nombreArchivo.isNotBlank()
    val nombreMapeado: Boolean get() = CampoImportacion.NOMBRE in mapeo
    val columnasUsadas: Int get() = mapeo.count { it != CampoImportacion.NO_USAR }
}

/**
 * Dueño del asistente «Importar lista»: lee el Excel o CSV del cliente tal
 * como viene, lo entiende solo (títulos y contenido), deja ver cómo
 * quedarán los productos fila por fila y recién ahí crea las fichas — sin
 * stock — por la puerta canónica de alta. Lo que no se entiende no entra.
 */
class ImportarListaViewModel(application: Application) : AndroidViewModel(application) {

    private val creador = CrearProductoRepository()

    /** Filas de datos crudas del archivo (sin encabezado). Nunca se exponen. */
    private var filasCrudas: List<List<String>> = emptyList()

    /** Lo que ya vive en la sede, para revalidar al editar una fila. */
    private var nombresExistentesImportacion: Set<String> = emptySet()
    private var codigosExistentesImportacion: Set<String> = emptySet()

    private val _uiState = MutableStateFlow(ImportarListaUiState())
    val uiState: StateFlow<ImportarListaUiState> = _uiState.asStateFlow()

    private var jobImportacion: Job? = null
    private var inicioImportacionMs: Long = 0L

    private val preferencias by lazy {
        getApplication<Application>().getSharedPreferences(
            "importacion_productos_borrador",
            Context.MODE_PRIVATE
        )
    }

    init {
        viewModelScope.launch(Dispatchers.IO) { cargarBorrador() }
    }

    /** true si hay una revisión guardada para continuar sin elegir archivo. */
    fun hayBorrador(): Boolean =
        _uiState.value.paso == PasoImportarLista.REVISION && _uiState.value.filas.isNotEmpty()

    /** Persiste la revisión actual (ediciones incluidas) para retomarla otro día. */
    fun guardarBorradorAhora() {
        persistirActual()
    }

    /** Descarta el borrador guardado por completo (sin importar nada). */
    fun descartarBorrador() {
        reiniciar()
    }

    /**
     * Deja la revisión lista para reintentar tras un cierre con problemas:
     * limpia el estado de «terminado» para que el aviso y la pantalla
     * vuelvan a la revisión (las filas y ediciones se conservan).
     */
    fun prepararReintento() {
        _uiState.update {
            it.copy(
                terminado = false,
                importando = false,
                estimadoSegundosRestantes = null
            )
        }
    }

    /**
     * Lee el archivo elegido, lo entiende solo (títulos y contenido) y deja
     * los productos interpretados listos para ver cómo quedarán.
     *
     * @param nombresExistentes Nombres que ya viven en la sede.
     * @param codigosExistentes Códigos que ya viven en la sede.
     */
    fun onArchivoElegido(uri: Uri, nombresExistentes: Set<String>, codigosExistentes: Set<String>) {
        if (_uiState.value.cargandoArchivo || _uiState.value.importando) return
        nombresExistentesImportacion = nombresExistentes
        codigosExistentesImportacion = codigosExistentes
        _uiState.update { it.copy(cargandoArchivo = true, errorArchivo = null) }
        viewModelScope.launch {
            try {
                val leido = withContext(Dispatchers.IO) {
                    ImportacionArchivoLector.leer(getApplication<Application>(), uri)
                }
                // Otros software ponen el título del reporte arriba y los
                // encabezados más abajo: se busca la fila de títulos entre
                // las primeras, no se asume que es la primera.
                val indiceEncabezado = ImportacionListaContrato.buscarIndiceEncabezado(leido.filas)
                val encabezados = if (indiceEncabezado >= 0) {
                    leido.filas[indiceEncabezado]
                } else {
                    val cantidad = leido.filas.maxOfOrNull { it.size } ?: 0
                    (1..cantidad).map { "Columna $it" }
                }
                filasCrudas = if (indiceEncabezado >= 0) {
                    leido.filas.drop(indiceEncabezado + 1)
                } else {
                    leido.filas
                }
                // Entendimiento automático: por los títulos y, si no alcanza,
                // por el contenido. La persona no mapea columnas a mano.
                var mapeo = ImportacionListaContrato.sugerirCamposConContenido(
                    encabezados = encabezados,
                    filasDatos = filasCrudas
                )
                var interpretadoConIa = false
                // Respaldo IA solo cuando lo determinístico no alcanza (sin
                // Nombre o casi nada reconocido): propone, nuestro contrato
                // funde sin pisar jamás lo ya entendido. Si la IA no responde
                // (20 s), se sigue con el mapeo local tal cual.
                val necesitaIa = CampoImportacion.NOMBRE !in mapeo ||
                    mapeo.count { it != CampoImportacion.NO_USAR } < 2
                if (necesitaIa) {
                    val propuesta = withTimeoutOrNull(20_000) {
                        AnalizadorGeminiImportacion.proponerMapeo(encabezados, filasCrudas)
                    }
                    if (propuesta != null) {
                        val fusionado = ImportacionListaContrato.fusionarPropuestaIa(mapeo, propuesta)
                        if (fusionado != mapeo) {
                            mapeo = fusionado
                            interpretadoConIa = true
                        }
                    }
                }
                if (CampoImportacion.NOMBRE !in mapeo) {
                    filasCrudas = emptyList()
                    _uiState.update {
                        it.copy(
                            paso = PasoImportarLista.ARCHIVO,
                            cargandoArchivo = false,
                            errorArchivo = "No encontramos el nombre de tus productos en este archivo. " +
                                "La primera fila debe traer una columna como «Producto» o «Nombre». " +
                                "Corrige el Excel y vuelve a elegirlo.",
                            encabezados = emptyList(),
                            mapeo = emptyList(),
                            interpretadoConIa = false,
                            filas = emptyList()
                        )
                    }
                    return@launch
                }
                // Si no hubo fila de títulos reconocible, la primera fila
                // puede ser el encabezado mismo con siglas de otro software
                // («REF | DET | IMP»): solo tokens cortos en mayúscula, sin
                // códigos ni precios. Eso no es un producto: se descarta.
                val primeraFila = filasCrudas.firstOrNull()
                val primeraEsTituloSiglas = primeraFila != null &&
                    primeraFila.filter { it.isNotBlank() }.isNotEmpty() &&
                    primeraFila.filter { it.isNotBlank() }.all { celda ->
                        celda.trim().matches(Regex("^[A-ZÁÉÍÓÚÑ]{1,5}$"))
                    }
                val filasParaInterpretar = if (indiceEncabezado < 0 && primeraEsTituloSiglas) {
                    filasCrudas.drop(1)
                } else {
                    filasCrudas
                }
                val filasInterpretadas = ImportacionListaContrato.desdeFilasCrudas(
                    filas = filasParaInterpretar,
                    mapeo = mapeo,
                    nombresExistentes = nombresExistentes,
                    codigosExistentes = codigosExistentes
                )
                _uiState.update {
                    it.copy(
                        paso = PasoImportarLista.REVISION,
                        nombreArchivo = leido.nombreArchivo,
                        cargandoArchivo = false,
                        errorArchivo = null,
                        encabezados = encabezados,
                        totalFilasDatos = filasParaInterpretar.size,
                        archivoTruncado = leido.truncado,
                        archivoMultiHoja = leido.multiHoja,
                        mapeo = mapeo,
                        interpretadoConIa = interpretadoConIa,
                        filas = filasInterpretadas,
                        seleccionadoLinea = (filasInterpretadas.firstOrNull { it.valida }
                            ?: filasInterpretadas.firstOrNull())?.numeroLinea,
                        terminado = false,
                        problemas = emptyList()
                    )
                }
                persistirActual()
            } catch (e: CancellationException) {
                _uiState.update { it.copy(cargandoArchivo = false) }
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        cargandoArchivo = false,
                        errorArchivo = e.message ?: "No se pudo leer ese archivo."
                    )
                }
            }
        }
    }

    /** Abre una fila en el formulario de la derecha. */
    fun seleccionarFila(numeroLinea: Int) {
        if (_uiState.value.filas.any { it.numeroLinea == numeroLinea }) {
            _uiState.update { it.copy(seleccionadoLinea = numeroLinea) }
        }
    }

    /**
     * Aplica la edición de un campo del formulario y revalida la fila al
     * instante: corregir el precio «consultar» o un envase desconocido la
     * vuelve creable sin salir de la pantalla.
     */
    fun actualizarCampo(numeroLinea: Int, campo: CampoFormularioImportacion, valor: String) {
        _uiState.update { estado ->
            val objetivo = estado.filas.firstOrNull { it.numeroLinea == numeroLinea }
                ?: return@update estado
            val editada = when (campo) {
                CampoFormularioImportacion.NOMBRE -> objetivo.copy(nombre = valor)
                CampoFormularioImportacion.CODIGO -> objetivo.copy(
                    codigoBarras = CodigoBarraHelper.limpiar(valor)
                        .take(CodigoBarraHelper.LONGITUD_MAXIMA)
                )
                CampoFormularioImportacion.PRECIO -> objetivo.copy(
                    precioCrudo = MonedaHelper.normalizarTexto(valor)
                )
                CampoFormularioImportacion.EMPAQUE -> {
                    // Misma regla que el alta: el envase manda; la unidad se
                    // conserva solo si sigue sirviendo para el envase nuevo.
                    val compatibles = com.app.administradorfarmadon.inventario
                        .crearproductogeneral.logica.ReglaSeleccionPresentacion
                        .unidadesCompatibles(
                            empaque = valor,
                            esMedicamento = objetivo.principioActivo.isNotBlank(),
                            formaFarmaceutica = ""
                        )
                    val unidadQueQueda =
                        com.app.administradorfarmadon.inventario
                            .crearproductogeneral.logica.ReglaSeleccionPresentacion
                            .unidadQueQueda(
                                unidadActual = objetivo.unidad,
                                unidadSugerida = "",
                                unidadesCompatibles = compatibles
                            )
                    objetivo.copy(empaque = valor, unidad = unidadQueQueda)
                }
                CampoFormularioImportacion.CONTENIDO -> objetivo.copy(
                    contenido = CatalogoEmpaques.normalizarCantidad(valor, objetivo.unidad)
                )
                CampoFormularioImportacion.UNIDAD -> {
                    // Como en el alta: una unidad que no combina con el
                    // envase ni siquiera se aplica.
                    val compatibles = com.app.administradorfarmadon.inventario
                        .crearproductogeneral.logica.ReglaSeleccionPresentacion
                        .unidadesCompatibles(
                            empaque = objetivo.empaque,
                            esMedicamento = objetivo.principioActivo.isNotBlank(),
                            formaFarmaceutica = ""
                        )
                    if (compatibles.none { it.equals(valor.trim(), ignoreCase = true) }) {
                        return@update estado
                    }
                    objetivo.copy(unidad = valor)
                }
                CampoFormularioImportacion.CATEGORIA -> objetivo.copy(categoriaNombre = valor)
                CampoFormularioImportacion.LABORATORIO -> objetivo.copy(laboratorio = valor)
                CampoFormularioImportacion.PRINCIPIO_ACTIVO -> objetivo.copy(principioActivo = valor)
                CampoFormularioImportacion.STOCK_CANTIDAD -> objetivo.copy(
                    cantidadStockCruda = MonedaHelper.normalizarTexto(valor)
                )
                CampoFormularioImportacion.STOCK_LOTE -> objetivo.copy(lote = valor.trim())
                CampoFormularioImportacion.STOCK_VENCIMIENTO -> objetivo.copy(vencimiento = valor)
                CampoFormularioImportacion.STOCK_COSTO -> objetivo.copy(
                    costoCrudo = MonedaHelper.normalizarTexto(valor)
                )
            }
            val revalidada = ImportacionListaContrato.revalidarFila(
                fila = editada,
                otras = estado.filas.filter { it.numeroLinea != numeroLinea },
                nombresExistentes = nombresExistentesImportacion,
                codigosExistentes = codigosExistentesImportacion,
                permitirUnidadPorDefecto = false
            )
            estado.copy(
                filas = estado.filas.map { fila ->
                    if (fila.numeroLinea == numeroLinea) revalidada else fila
                }
            )
        }
        persistirActual()
    }

    /** Incluye o quita una fila de esta importación sin borrar sus datos. */
    fun establecerIncluida(numeroLinea: Int, incluida: Boolean) {
        _uiState.update { estado ->
            val nuevas = if (incluida) {
                estado.excluidas - numeroLinea
            } else {
                estado.excluidas + numeroLinea
            }
            estado.copy(excluidas = nuevas)
        }
        persistirActual()
    }

    /** Quita una fila de la revisión (la persona manda sobre su lista). */
    fun quitarFila(numeroLinea: Int) {
        _uiState.update { estado ->
            val restantes = estado.filas.filterNot { it.numeroLinea == numeroLinea }
            val nuevoSeleccionado = if (estado.seleccionadoLinea == numeroLinea) {
                (restantes.firstOrNull { it.valida } ?: restantes.firstOrNull())?.numeroLinea
            } else {
                estado.seleccionadoLinea
            }
            estado.copy(
                filas = restantes,
                seleccionadoLinea = nuevoSeleccionado,
                excluidas = estado.excluidas - numeroLinea
            )
        }
        persistirActual()
    }

    /** Crea las filas válidas, una por una, con progreso visible. */
    fun confirmarCreacion() {
        val estado = _uiState.value
        if (estado.importando) return
        val validas = estado.filas.filter { it.valida && it.numeroLinea !in estado.excluidas }
        if (validas.isEmpty()) return
        inicioImportacionMs = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                importando = true,
                hechos = 0,
                total = validas.size,
                creados = 0,
                conProblema = 0,
                yaExistian = 0,
                creadosDetalle = emptyList(),
                estimadoSegundosRestantes = null,
                problemas = emptyList(),
                terminado = false
            )
        }
        jobImportacion = viewModelScope.launch {
            try {
                val resultado = creador.crearProductosDesdeLista(validas) { hechos, total, creados, conProblema ->
                    val transcurridoMs = System.currentTimeMillis() - inicioImportacionMs
                    val estimado = if (hechos > 0 && total > hechos) {
                        ((transcurridoMs / hechos) * (total - hechos) / 1000).toInt()
                    } else {
                        null
                    }
                    _uiState.update {
                        it.copy(
                            hechos = hechos,
                            total = total,
                            creados = creados,
                            conProblema = conProblema,
                            estimadoSegundosRestantes = estimado
                        )
                    }
                }
                _uiState.update {
                    it.copy(
                        importando = false,
                        terminado = true,
                        creados = resultado.creados,
                        conProblema = resultado.conProblema,
                        yaExistian = resultado.yaExistian,
                        creadosDetalle = resultado.creadosDetalle,
                        estimadoSegundosRestantes = null,
                        problemas = resultado.nombresProblema
                    )
                }
            } catch (e: CancellationException) {
                // Detener a propósito (o al salir): lo ya creado quedó
                // atómico y completo; el resto simplemente no se intentó.
                _uiState.update { actual ->
                    actual.copy(
                        importando = false,
                        terminado = true,
                        estimadoSegundosRestantes = null,
                        problemas = actual.problemas +
                            "Importación detenida en ${actual.hechos} de ${actual.total}: " +
                            "lo ya creado quedó completo. Vuelve a importar el mismo " +
                            "archivo para continuar con el resto."
                    )
                }
            } catch (e: Exception) {
                _uiState.update { actual ->
                    actual.copy(
                        importando = false,
                        terminado = true,
                        estimadoSegundosRestantes = null,
                        conProblema = actual.total - actual.creados,
                        problemas = actual.problemas +
                            "La importación se detuvo (${e.message ?: "error inesperado"})."
                    )
                }
            }
        }
    }

    /** Detiene la importación en curso entre productos; lo hecho queda hecho. */
    fun detenerImportacion() {
        jobImportacion?.cancel()
    }

    /** Empieza de cero: otro archivo, otro mapeo, otra revisión. */
    fun reiniciar() {
        jobImportacion?.cancel()
        jobImportacion = null
        filasCrudas = emptyList()
        nombresExistentesImportacion = emptySet()
        codigosExistentesImportacion = emptySet()
        preferencias.edit().remove("borrador_json_v1").apply()
        _uiState.value = ImportarListaUiState()
    }

    // ── Borrador persistido: cerrar la app a mitad no pierde las ediciones ──

    private fun persistirActual() {
        val estado = _uiState.value
        if (estado.paso != PasoImportarLista.REVISION || estado.filas.isEmpty()) {
            return
        }
        runCatching {
            preferencias.edit()
                .putString("borrador_json_v1", serializarBorrador(estado))
                .apply()
        }
    }

    private fun cargarBorrador() {
        val crudo = runCatching {
            preferencias.getString("borrador_json_v1", null)
        }.getOrNull() ?: return
        val restaurado = runCatching { restaurarBorrador(crudo) }.getOrNull() ?: return
        _uiState.value = restaurado
    }

    private fun serializarBorrador(estado: ImportarListaUiState): String {
        val filasJson = JSONArray()
        estado.filas.forEach { fila ->
            filasJson.put(
                JSONObject().apply {
                    put("numeroLinea", fila.numeroLinea)
                    put("nombre", fila.nombre)
                    put("codigoBarras", fila.codigoBarras)
                    put("precioCrudo", fila.precioCrudo)
                    if (fila.precioVenta != null) put("precioVenta", fila.precioVenta)
                    put("codigoSugerido", fila.codigoSugerido)
                    put("categoriaNombre", fila.categoriaNombre)
                    put("laboratorio", fila.laboratorio)
                    put("principioActivo", fila.principioActivo)
                    put("empaque", fila.empaque)
                    put("contenido", fila.contenido)
                    put("unidad", fila.unidad)
                    put("cantidadStockCruda", fila.cantidadStockCruda)
                    put("lote", fila.lote)
                    put("vencimiento", fila.vencimiento)
                    put("costoCrudo", fila.costoCrudo)
                    put("proveedorCrudo", fila.proveedorCrudo)
                    put("avisoStock", fila.avisoStock)
                    put("valida", fila.valida)
                    put("motivo", fila.motivo)
                }
            )
        }
        return JSONObject().apply {
            put("nombreArchivo", estado.nombreArchivo)
            put("encabezados", JSONArray(estado.encabezados))
            put("totalFilasDatos", estado.totalFilasDatos)
            put("archivoTruncado", estado.archivoTruncado)
            put("archivoMultiHoja", estado.archivoMultiHoja)
            put("interpretadoConIa", estado.interpretadoConIa)
            put("mapeo", JSONArray(estado.mapeo.map { it.name }))
            put("filas", filasJson)
            if (estado.seleccionadoLinea != null) {
                put("seleccionadoLinea", estado.seleccionadoLinea)
            }
            put("excluidas", JSONArray(estado.excluidas.toList()))
            put("nombresExistentes", JSONArray(nombresExistentesImportacion.toList()))
            put("codigosExistentes", JSONArray(codigosExistentesImportacion.toList()))
        }.toString()
    }

    private fun restaurarBorrador(crudo: String): ImportarListaUiState {
        val raiz = JSONObject(crudo)
        fun arregloDeStrings(nombre: String): List<String> {
            val arreglo = raiz.optJSONArray(nombre) ?: return emptyList()
            return (0 until arreglo.length()).map { arreglo.optString(it) }
        }
        nombresExistentesImportacion = arregloDeStrings("nombresExistentes").toSet()
        codigosExistentesImportacion = arregloDeStrings("codigosExistentes").toSet()
        val filasJson = raiz.optJSONArray("filas") ?: JSONArray()
        val filas = (0 until filasJson.length()).map { indice ->
            val objeto = filasJson.getJSONObject(indice)
            FilaImportacionLista(
                numeroLinea = objeto.optInt("numeroLinea", indice + 1),
                nombre = objeto.optString("nombre"),
                codigoBarras = objeto.optString("codigoBarras"),
                precioVenta = if (objeto.has("precioVenta")) {
                    objeto.optDouble("precioVenta")
                } else {
                    null
                },
                precioCrudo = objeto.optString("precioCrudo"),
                codigoSugerido = objeto.optString("codigoSugerido"),
                categoriaNombre = objeto.optString("categoriaNombre"),
                laboratorio = objeto.optString("laboratorio"),
                principioActivo = objeto.optString("principioActivo"),
                empaque = objeto.optString("empaque", "Unidad"),
                contenido = objeto.optString("contenido", "1"),
                unidad = objeto.optString("unidad", "Und"),
                cantidadStock = ImportacionListaContrato.parsearPrecio(
                    objeto.optString("cantidadStockCruda")
                )?.takeIf { it > 0.0 },
                cantidadStockCruda = objeto.optString("cantidadStockCruda"),
                lote = objeto.optString("lote"),
                vencimiento = ImportacionListaContrato.normalizarVencimiento(
                    objeto.optString("vencimiento")
                ).orEmpty(),
                costo = ImportacionListaContrato.parsearPrecio(
                    objeto.optString("costoCrudo")
                ),
                costoCrudo = objeto.optString("costoCrudo"),
                proveedorCrudo = objeto.optString("proveedorCrudo"),
                avisoStock = objeto.optString("avisoStock"),
                valida = objeto.optBoolean("valida", false),
                motivo = objeto.optString("motivo")
            )
        }
        val mapeo = arregloDeStrings("mapeo").mapNotNull { nombreCampo ->
            runCatching { CampoImportacion.valueOf(nombreCampo) }.getOrNull()
        }
        val excluidasArreglo = raiz.optJSONArray("excluidas") ?: JSONArray()
        val excluidas = (0 until excluidasArreglo.length())
            .map { excluidasArreglo.optInt(it) }.toSet()
        return ImportarListaUiState(
            paso = PasoImportarLista.REVISION,
            nombreArchivo = raiz.optString("nombreArchivo"),
            encabezados = arregloDeStrings("encabezados"),
            totalFilasDatos = raiz.optInt("totalFilasDatos", filas.size),
            archivoTruncado = raiz.optBoolean("archivoTruncado", false),
            archivoMultiHoja = raiz.optBoolean("archivoMultiHoja", false),
            mapeo = mapeo,
            interpretadoConIa = raiz.optBoolean("interpretadoConIa", false),
            filas = filas,
            seleccionadoLinea = if (raiz.has("seleccionadoLinea")) {
                raiz.optInt("seleccionadoLinea")
            } else {
                (filas.firstOrNull { it.valida } ?: filas.firstOrNull())?.numeroLinea
            },
            excluidas = excluidas
        )
    }
}
