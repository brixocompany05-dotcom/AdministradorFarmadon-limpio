package com.app.administradorfarmadon.inventario.crearproductogeneral.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.requiereRecetaSegunClasificacion
import com.app.administradorfarmadon.inventario.compartido.logica.resolverClasificacionControl
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.datos.ProductoMaestroTransaccion
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoMaestroContrato
import com.app.administradorfarmadon.compras.datos.AjusteContrato
import com.app.administradorfarmadon.inventario.compartido.logica.CrearContrato
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.PresentacionContrato
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
import com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.datos.ProductoInventario
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ValidadorFichaFarmaceutica
import com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaImportacionLista
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ImportacionListaContrato
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.tasks.await

/**
 * Resultado del nacimiento idempotente de un producto.
 *
 * @param id Identificador del producto (el mismo del borrador si ya existía).
 * @param nombreGuardado Nombre que quedó realmente guardado en la ficha.
 * @param yaExistia true si este borrador ya se había guardado antes; no se
 *                  volvió a escribir ni se duplicó nada.
 * @param cambiosDescartados true si la ficha ya existía con otros datos y los
 *                  cambios nuevos de la pantalla no se escribieron. La ficha
 *                  guardada sigue siendo la verdad; la persona la revisa.
 */
data class ResultadoCreacionProducto(
    val id: String,
    val nombreGuardado: String,
    val yaExistia: Boolean,
    val cambiosDescartados: Boolean = false
)

/**
 * Resumen de una importación de lista («Importar lista»).
 *
 * @param creados Productos nuevos que quedaron en la sede (sin stock).
 * @param conProblema Filas que no quedaron completas.
 * @param nombresProblema Nombre y motivo de cada fila con problema.
 */
data class ResultadoImportacionListaLote(
    val creados: Int,
    val conProblema: Int,
    val nombresProblema: List<String>,
    /** Filas que ya existían de un intento anterior (nunca se duplican). */
    val yaExistian: Int = 0,
    /** Productos recién creados (id + nombre + código) para auditarlos. */
    val creadosDetalle: List<ProductoCreadoImportacion> = emptyList()
)

/** Un producto recién creado por la importación, para mostrarlo al final. */
data class ProductoCreadoImportacion(
    val id: String,
    val nombre: String,
    val codigoBarras: String = ""
)

/**
 * Repositorio Enterprise de Creación de Productos en Cloud Firestore.
 * Garantiza aislamiento estricto por cliente, transacciones atómicas y compatibilidad 100% de esquema.
 * Blindaje anti-carrera: el código de barras se verifica DENTRO de la transacción vía índice atómico.
 */
class CrearProductoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "CrearProductoRepo"
        private const val PARALELISMO_IMPORTACION = 3
    }

    /**
     * Busca si un código ya existe en la farmacia (feedback rápido fuera de transacción).
     * Fuente única: CodigoBarraHelper.buscarDuplicadoOutside
     */
    suspend fun buscarProductoPorCodigoBarras(clienteId: String, codigoBarras: String, sucursalId: String = ""): Pair<String, String>? {
        val effectiveSucursalId = sucursalId.ifBlank { SessionManager.sucursalIdEfectiva }
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, "", effectiveSucursalId)
    }

    suspend fun verificarCodigoBarrasExistente(clienteId: String, codigoBarras: String, sucursalId: String = ""): Boolean {
        return buscarProductoPorCodigoBarras(clienteId, codigoBarras, sucursalId) != null
    }

    /**
     * Lee la ficha de un producto de ESTA sede para duplicarlo (botón
     * «Duplicar» de la ficha): identidad comercial completa, sin stock,
     * sin lotes y sin movimientos. El duplicado nace en cero.
     *
     * @param productoId Id del producto de esta sede que se copia.
     * @return La ficha lista para precargar el alta, o null si no existe.
     */
    suspend fun leerFichaParaDuplicar(productoId: String): FichaHeredable? {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productoId.isBlank()) return null
        val doc = FarmadonPaths.inventario(db, clienteId, sucursalId)
            .document(productoId)
            .get()
            .await()
        if (!doc.exists()) return null
        val molde = ProductoParser.parseToMolde(doc) ?: return null
        return FichaHeredable.desde(
            producto = molde,
            sucursalId = sucursalId,
            sucursalNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
        )
    }

    /**
     * Crea en lote los productos de una lista importada («Importar lista»)
     * reusando la puerta canónica de alta. **Cada producto es una sola
     * transacción atómica de Firestore** (ficha + maestro + índices +
     * kardex + todas sus presentaciones con precio, vía
     * [CrearContrato.ConfiguracionImportacion]): o entra completo o no
     * entra nada. Las filas del mismo producto con distinta presentación
     * se agrupan en una sola ficha, como modela Farmadon. El identificador
     * del intento es determinista por producto: si la app se cierra o se
     * interrumpe a mitad del lote, reimportar el mismo archivo devuelve lo
     * ya creado sin duplicarlo y solo faltan las que no entraron. Hasta
     * [PARALELISMO_IMPORTACION] productos avanzan a la vez (cada uno sigue
     * siendo atómico por su cuenta); un fallo en una fila no detiene a las
     * demás: se cuenta y se nombra.
     *
     * @param filas Filas ya revisadas y válidas ([FilaImportacionLista.valida]).
     * @param onProgreso Aviso tras cada producto (filas hechas, total de filas,
     *   creados, con problema).
     * @return Resumen honesto del lote para mostrar a la persona.
     */
    suspend fun crearProductosDesdeLista(
        filas: List<FilaImportacionLista>,
        onProgreso: (hechos: Int, total: Int, creados: Int, conProblema: Int) -> Unit = { _, _, _, _ -> }
    ): ResultadoImportacionListaLote = coroutineScope {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        val grupos = filas.groupBy { fila ->
            ImportacionListaContrato.normalizarClave(fila.nombre) + "|" +
                ImportacionListaContrato.normalizarClave(fila.principioActivo)
        }.values.toList()

        // Proveedor por nombre exacto normalizado contra la agenda global:
        // si el Excel nombra uno que existe, la ficha nace vinculada; si no
        // coincide, queda sin proveedor (jamás se crea un proveedor por error).
        val proveedoresPorClave: Map<String, Pair<String, String>> = runCatching {
            FarmadonPaths.proveedoresMaestros(db, clienteId).get().await().documents
                .mapNotNull { documento ->
                    val nombreProveedor = documento.getString("nombre")?.trim()
                        ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    ImportacionListaContrato.normalizarClave(nombreProveedor) to
                        (documento.id to nombreProveedor)
                }
                .toMap()
        }.getOrDefault(emptyMap())

        val mutex = Mutex()
        var creados = 0
        var conProblema = 0
        var yaExistian = 0
        var hechosFilas = 0
        val nombresProblema = mutableListOf<String>()
        val nombresCreados = mutableListOf<ProductoCreadoImportacion>()
        mutex.withLock { onProgreso(0, filas.size, 0, 0) }

        val semaforo = Semaphore(PARALELISMO_IMPORTACION)
        val trabajos = grupos.map { grupo ->
            async {
                semaforo.withPermit {
                    val primero = grupo.first()
                    val nombreVisible = primero.nombre.ifBlank {
                        "Línea ${primero.numeroLinea}"
                    }
                    var resultadoGrupo: ResultadoImportacionListaLote? = null
                    var detalleGrupo: ProductoCreadoImportacion? = null
                    try {
                        val idBorrador = idBorradorImportacion(clienteId, sucursalId, grupo)
                        val presentaciones = grupo.distinctBy { fila ->
                            // Mismo producto en dos lotes comparte presentación:
                            // una sola presentación en la ficha, dos entradas de stock.
                            fila.empaque.ifBlank { "Unidad" } + "|" +
                                fila.contenido.trim() + "|" +
                                fila.unidad.ifBlank { "Und" }
                        }.mapIndexed { indice, fila ->
                            val cantidad = fila.contenido.replace(',', '.').toDoubleOrNull()
                                ?.takeIf { it > 0.0 } ?: 1.0
                            val precio = fila.precioVenta?.takeIf { it.isFinite() }
                                ?.coerceAtLeast(0.0) ?: 0.0
                            PresentacionContrato.mapaPresentacion(
                                presentacionId = if (indice == 0) "principal" else "pres_${indice + 1}",
                                nombre = CrearContrato.nombrePresentacion(
                                    fila.empaque.ifBlank { "Unidad" },
                                    cantidad,
                                    fila.unidad.ifBlank { "Und" }
                                ),
                                empaque = fila.empaque.ifBlank { "Unidad" },
                                cantidad = cantidad,
                                unidadMedida = fila.unidad.ifBlank { "Und" },
                                codigoBarras = fila.codigoBarras,
                                precioventa = precio
                            )
                        }
                        val precioPrincipal = primero.precioVenta
                            ?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                        val configuracion = CrearContrato.ConfiguracionImportacion(
                            sedeOrigenId = "importacion-excel",
                            sedeOrigenNombre = "Importación Excel",
                            productoOrigenId = idBorrador,
                            presentacionPrincipalId = "principal",
                            presentaciones = presentaciones,
                            precioVenta = precioPrincipal,
                            stockMinimoBase = 0.0
                        )
                        // Timeout por producto: si Firestore se cuelga
                        // reintentando, la fila cuenta como problema y el
                        // lote sigue; el id determinista evita duplicar si
                        // la transacción termina llegando tarde.
                        val resultado = withTimeoutOrNull(60_000) {
                            guardarProductoIdempotente(
                                producto = ProductoInventario(
                                clienteId = clienteId,
                                nombre = primero.nombre,
                                // Con principio activo nace como medicamento; sin
                                // él (el Excel típico no lo trae) nace como producto
                                // general y el principio se completa en su ficha.
                                tipoProducto = if (primero.principioActivo.isNotBlank()) {
                                    "MEDICAMENTO"
                                } else {
                                    "GENERAL"
                                },
                                principioActivo = primero.principioActivo,
                                principiosActivos = if (primero.principioActivo.isNotBlank()) {
                                    listOf(
                                        com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto(
                                            nombre = primero.principioActivo,
                                            principal = true
                                        )
                                    )
                                } else {
                                    emptyList()
                                },
                                laboratorio = primero.laboratorio,
                                codigoBarras = primero.codigoBarras,
                                // Sin columna de categoría nace en «General» (el
                                // asistente lo avisa) y se corrige en su ficha.
                                categoriaNombre = primero.categoriaNombre.ifBlank { "General" },
                                // Presentación tal como vino en el archivo (envase ·
                                // cantidad · unidad ya validados contra el catálogo);
                                // sin datos, nace Unidad · 1 Und y se ajusta en la ficha.
                                empaque = primero.empaque.ifBlank { "Unidad" },
                                contenido = primero.contenido.ifBlank { "1" },
                                contenidoUnidad = primero.unidad.ifBlank { "Und" },
                                proveedorId = proveedoresPorClave[
                                    ImportacionListaContrato.normalizarClave(
                                        primero.proveedorCrudo
                                    )
                                ]?.first.orEmpty(),
                                proveedorNombre = proveedoresPorClave[
                                    ImportacionListaContrato.normalizarClave(
                                        primero.proveedorCrudo
                                    )
                                ]?.second.orEmpty(),
                                condicionComercial = "COMERCIAL"
                            ),
                            sucursalId = sucursalId,
                            // Igual que el importador de catálogo: lo parecido lo
                            // frena la propia puerta, con su motivo por fila.
                            permitirParecido = false,
                            idBorrador = idBorrador,
                                configuracionImportacion = configuracion
                            )
                        } ?: throw IllegalStateException("la creación no respondió a tiempo")
                        detalleGrupo = if (resultado.yaExistia) {
                            null
                        } else {
                            ProductoCreadoImportacion(
                                id = resultado.id,
                                nombre = primero.nombre,
                                codigoBarras = primero.codigoBarras
                            )
                        }
                        resultadoGrupo = if (resultado.yaExistia) {
                            ResultadoImportacionListaLote(
                                creados = 0,
                                conProblema = 0,
                                nombresProblema = emptyList(),
                                yaExistian = 1
                            )
                        } else {
                            ResultadoImportacionListaLote(
                                creados = 1,
                                conProblema = 0,
                                nombresProblema = emptyList()
                            )
                        }
                        // Stock inicial del Excel (cantidad + lote +
                        // vencimiento ya validados): su propia transacción
                        // con kardex de inventario inicial. En reintento, un
                        // lote ya entrado se reconoce y no se duplica.
                        val proveedorCoincide = proveedoresPorClave[
                            ImportacionListaContrato.normalizarClave(primero.proveedorCrudo)
                        ]
                        var errorStock: String? = null
                        for (filaStock in grupo) {
                            if ((filaStock.cantidadStock ?: 0.0) > 0.0) {
                                val intento = withTimeoutOrNull(120_000) {
                                    Result.success(
                                        registrarStockInicialImportacion(
                                            productoId = resultado.id,
                                            fila = filaStock,
                                            clienteId = clienteId,
                                            sucursalId = sucursalId,
                                            proveedorNombre = proveedorCoincide?.second
                                                ?: filaStock.proveedorCrudo,
                                            proveedorId = proveedorCoincide?.first.orEmpty()
                                        )
                                    )
                                }
                                errorStock = when {
                                    intento == null ->
                                        "la entrada de stock no respondió a tiempo"
                                    intento.isSuccess -> intento.getOrNull()
                                    else -> intento.exceptionOrNull()?.message
                                        ?: "error inesperado"
                                }
                                if (errorStock != null) break
                            }
                        }
                        if (errorStock != null) {
                            resultadoGrupo = ResultadoImportacionListaLote(
                                creados = 0,
                                conProblema = 1,
                                nombresProblema = listOf(
                                    "$nombreVisible: se creó el producto pero su stock " +
                                        "no entró ($errorStock). Toca Continuar en tu " +
                                        "inventario e impórtalo de nuevo para completar el stock."
                                ),
                                yaExistian = if (resultado.yaExistia) 1 else 0
                            )
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Importación de lista: no se pudo crear $nombreVisible", e)
                        resultadoGrupo = ResultadoImportacionListaLote(
                            creados = 0,
                            conProblema = 1,
                            nombresProblema = listOf(
                                "$nombreVisible: no se pudo crear " +
                                    "(${e.message ?: "error inesperado"})."
                            )
                        )
                    }
                    mutex.withLock {
                        val parcial = resultadoGrupo
                            ?: ResultadoImportacionListaLote(0, 1, listOf("$nombreVisible: error inesperado."))
                        creados += parcial.creados
                        conProblema += parcial.conProblema
                        yaExistian += parcial.yaExistian
                        nombresProblema += parcial.nombresProblema
                        detalleGrupo?.let { nombresCreados += it }
                        hechosFilas += grupo.size
                        onProgreso(hechosFilas, filas.size, creados, conProblema)
                    }
                }
            }
        }
        trabajos.awaitAll()
        ResultadoImportacionListaLote(
            creados = creados,
            conProblema = conProblema,
            nombresProblema = nombresProblema.toList(),
            yaExistian = yaExistian,
            creadosDetalle = nombresCreados.toList()
        )
    }

    /**
     * Identidad estable de un intento de importación por producto: mismo
     * archivo + mismo producto = mismo idBorrador, así un reintento tras
     * cerrar la app a mitad del lote nunca crea dos veces el mismo producto.
     * Se deriva del primer renglón del grupo (su código manda si lo trae).
     */
    private fun idBorradorImportacion(
        clienteId: String,
        sucursalId: String,
        grupo: List<FilaImportacionLista>
    ): String {
        val primero = grupo.first()
        val identidad = listOf(
            clienteId,
            sucursalId,
            ImportacionListaContrato.normalizarClave(primero.nombre),
            ImportacionListaContrato.normalizarClave(primero.principioActivo),
            primero.codigoBarras.trim().uppercase(),
            primero.empaque,
            primero.contenido,
            primero.unidad
        ).joinToString("|")
        val resumen = java.security.MessageDigest.getInstance("SHA-256")
            .digest(identidad.toByteArray(Charsets.UTF_8))
        val hexadecimal = resumen.joinToString("") { "%02x".format(it) }
        return "imp_lista_" + hexadecimal.take(32)
    }

    /**
     * Entra el stock inicial de una fila importada (cantidad + lote +
     * vencimiento ya validados) en su propia transacción: actualiza los
     * lotes de la ficha con el paquete canónico de stock y deja el kardex
     * «Inventario Inicial». Si el lote ya existe (reintento tras una
     * interrupción), no duplica nada.
     *
     * @return null si entró (o ya estaba); el mensaje de error si no pudo.
     */
    private suspend fun registrarStockInicialImportacion(
        productoId: String,
        fila: FilaImportacionLista,
        clienteId: String,
        sucursalId: String,
        proveedorNombre: String,
        proveedorId: String
    ): String? {
        val cantidad = fila.cantidadStock ?: return null
        if (cantidad <= 0.0) return null
        return try {
            db.runTransaction { tx ->
                val ref = FarmadonPaths.inventario(db, clienteId, sucursalId)
                    .document(productoId)
                val snapshot = tx.get(ref)
                if (!snapshot.exists()) {
                    throw IllegalStateException("El producto no existe.")
                }
                val lotes = mutableMapOf<String, Any>()
                (snapshot.get("lotes") as? Map<*, *>)?.forEach { (llave, valor) ->
                    val loteCopiado = mutableMapOf<String, Any>()
                    (valor as? Map<*, *>)?.forEach { (llaveInterna, valorInterno) ->
                        loteCopiado[llaveInterna.toString()] = valorInterno ?: ""
                    }
                    lotes[llave.toString()] = loteCopiado
                }
                val llaveLote = FechaVencimientoHelper.llaveLote(fila.lote)
                if (llaveLote in lotes) {
                    // Ya entró en un intento anterior: idempotente, no se suma dos veces.
                    return@runTransaction
                }
                val ahoraMs = System.currentTimeMillis()
                val costo = fila.costo?.takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                lotes[llaveLote] = AjusteContrato.loteIngreso(
                    loteNumero = fila.lote,
                    vencimiento = fila.vencimiento,
                    cantidad = cantidad,
                    proveedor = proveedorNombre,
                    proveedorId = proveedorId,
                    entradas = emptyList(),
                    costoUnitario = costo,
                    noValorizado = costo <= 0.0,
                    origen = "IMPORTACION_EXCEL",
                    ahoraMs = ahoraMs,
                    preservados = emptyMap(),
                    esNuevo = true
                )
                val updates = StockLotesContrato.paqueteStock(lotes)
                tx.update(ref, updates)
                val stockAnterior = snapshot.getDouble("stockTotal")
                    ?: snapshot.getDouble("stock") ?: 0.0
                val stockResultante = (updates["stockTotal"] as? Number)?.toDouble()
                    ?: cantidad
                val movRef = FarmadonPaths.movimientos(db, clienteId, sucursalId).document()
                tx.set(
                    movRef,
                    AjusteContrato.kardexIngreso(
                        movId = movRef.id,
                        tipoLimpio = "INVENTARIO_INICIAL",
                        productoId = productoId,
                        productoNombre = fila.nombre,
                        empaque = fila.empaque.ifBlank { "Unidad" },
                        cantidad = cantidad,
                        costoTotal = costo * cantidad,
                        costoUnitario = costo,
                        loteNumero = fila.lote,
                        vencimiento = fila.vencimiento,
                        esLoteExistente = false,
                        proveedorNombre = proveedorNombre,
                        usuarioEmail = auth.currentUser?.email.orEmpty(),
                        usuarioNombre = SessionManager.nombreUsuario,
                        motivo = "Stock inicial importado desde Excel",
                        ahoraMs = ahoraMs,
                        stockAnterior = stockAnterior,
                        stockResultante = stockResultante
                    )
                )
            }
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Importación: el stock de ${fila.nombre} no entró", e)
            e.message ?: "error inesperado"
        }
    }

    /**
     * Busca la MISMA ficha en las demás sedes del negocio (R3/R25).
     *
     * Cuando el dueño abre una sucursal nueva o recibe un medicamento que ya
     * vende en otra sede, esta búsqueda le ahorra teclearlo todo: encuentra la
     * ficha por código de barras en las sedes hermanas y devuelve solo su
     * identidad comercial (nombre, concentración, categoría, envase y
     * presentaciones). Nunca trae stock, lotes, precios ni movimientos: la
     * ficha nueva nace en cero en la sede actual.
     *
     * Solo mira dentro de la misma farmacia (R1). Las sedes se consultan en
     * paralelo y la primera que tiene la ficha responde, así la espera es de
     * una consulta y no de una por sede.
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param codigoBarras Código escaneado o escrito (se limpia aquí).
     * @param sucursalActual Sede en la que se está creando (no se busca en ella).
     * @return La ficha de la sede hermana, o null si ninguna la tiene.
     */
    suspend fun buscarFichaEnOtrasSucursales(
        clienteId: String,
        codigoBarras: String,
        sucursalActual: String = SessionManager.sucursalIdEfectiva
    ): ResultadoBusquedaOtraSede {
        val codLimpio = CodigoBarraHelper.limpiar(codigoBarras)
        if (clienteId.isBlank() || codLimpio.isBlank()) return ResultadoBusquedaOtraSede.NoExiste
        return try {
            val sedes = sedesHermanas(clienteId, sucursalActual)
            if (sedes.isEmpty()) return ResultadoBusquedaOtraSede.NoExiste
            var tuvoFallo = false
            var causaFallo = ""
            var fichaHallada: FichaHeredable? = null

            coroutineScope {
                val busquedas = sedes.map { (sedeId, nombre) ->
                    async {
                        try {
                            val encontrada = CodigoBarraHelper.buscarFichaPorCodigo(db, clienteId, codLimpio, "", sedeId)
                            val producto = encontrada?.let { ProductoParser.parseToMolde(it.documento) }
                            producto?.let { FichaHeredable.desde(it, sedeId, nombre) }
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            tuvoFallo = true
                            causaFallo = e.message ?: "Error consultando sede $nombre"
                            null
                        }
                    }
                }
                val resultados = busquedas.awaitAll()
                fichaHallada = resultados.firstOrNull { it != null }
            }

            when {
                fichaHallada != null -> ResultadoBusquedaOtraSede.Encontrada(fichaHallada!!)
                tuvoFallo -> ResultadoBusquedaOtraSede.Fallo(causaFallo.ifBlank { "Revisa tu conexión a internet." })
                else -> ResultadoBusquedaOtraSede.NoExiste
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Búsqueda de la ficha en otras sedes no disponible: ${e.message}")
            ResultadoBusquedaOtraSede.Fallo("No pudimos buscar en otras sedes: revisa tu conexión a internet.")
        }
    }

    /**
     * Sedes del negocio distintas a la actual, con su nombre visible.
     *
     * La sede principal puede existir sin documento propio (farmacias
     * antiguas): se incluye igual para no dejar su catálogo sin mirar.
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param sucursalActual Sede donde se está creando.
     * @return Pares (sedeId, nombre visible).
     */
    private suspend fun sedesHermanas(
        clienteId: String,
        sucursalActual: String
    ): List<Pair<String, String>> {
        val documentos = FarmadonPaths.sucursales(db, clienteId).get().await().documents
        val nombres = linkedMapOf<String, String>()
        if (sucursalActual != "principal") nombres["principal"] = "Sede principal"
        documentos.forEach { doc ->
            val nombre = doc.getString("nombre")?.trim().orEmpty().ifBlank { doc.id }
            nombres[doc.id] = nombre
        }
        return nombres.entries
            .filter { it.key != sucursalActual }
            .map { it.key to it.value }
    }


    /**
     * Guarda un producto nuevo y devuelve solo su identificador.
     *
     * Se conserva para los flujos que no necesitan la identidad estable del
     * borrador (por ejemplo, la recepción de mercadería). El formulario de
     * creación usa [guardarProductoIdempotente] para que un reintento tras una
     * respuesta perdida no cree un producto duplicado.
     *
     * @param producto Ficha tal como la llenó la persona.
     * @param sucursalId Sede donde nace el producto.
     * @param permitirParecido true si la persona ya confirmó crear un parecido.
     * @param onFase Aviso de cada paso real del guardado para el checklist.
     * @return Identificador del producto creado.
     */
    suspend fun guardarProducto(
        producto: ProductoInventario,
        sucursalId: String = "",
        permitirParecido: Boolean = false,
        onFase: (FaseVerificacion) -> Unit = {}
    ): String = guardarProductoIdempotente(
        producto = producto,
        sucursalId = sucursalId,
        permitirParecido = permitirParecido,
        onFase = onFase
    ).id

    /**
     * Guarda un producto nuevo con una identidad de borrador estable.
     *
     * La ficha, la categoría, los índices, la auditoría y el kardex nacen en
     * una sola unidad atómica. Si la persona no escribió código, el sistema
     * inventa uno (FMD-…) y el candado atómico lo protege: en el rarísimo caso
     * de que ese código justo esté en uso, la respuesta es un mensaje honesto
     * que pide tocar Guardar otra vez, nunca un aviso de código ajeno.
     *
     * Idempotencia: si el mismo borrador ya se guardó (por ejemplo, se perdió
     * la respuesta de red), se devuelve la ficha existente sin volver a
     * escribir ni duplicar nada. Todas las lecturas de la transacción ocurren
     * antes de la primera escritura, como exige Firestore.
     *
     * @param producto Ficha tal como la llenó la persona.
     * @param sucursalId Sede donde nace el producto.
     * @param permitirParecido true si la persona ya confirmó crear un parecido.
     * @param idBorrador Identidad estable del formulario. Si viene vacía se
     *                    genera un documento nuevo (comportamiento anterior).
     * @param onFase Aviso de cada paso real del guardado para el checklist.
     * @return Producto creado o ya existente, con su nombre real.
     */
    suspend fun guardarProductoIdempotente(
        producto: ProductoInventario,
        sucursalId: String = "",
        permitirParecido: Boolean = false,
        idBorrador: String = "",
        onFase: (FaseVerificacion) -> Unit = {},
        configuracionImportacion: CrearContrato.ConfiguracionImportacion? = null
    ): ResultadoCreacionProducto {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), NO el uid de auth.
        // El uid de Firebase Auth (auth_xxx) es distinto al RUC por diseño; compararlos
        // como si fueran la misma entidad producía una falsa alarma de "sesión no coincide"
        // y bloqueaba a dueños legítimos al crear productos.
        val clienteIdSesion = SessionManager.clienteIdGarantizado
        if (clienteIdSesion.isBlank()) {
            throw IllegalStateException("No tienes una farmacia asignada. Tu cuenta aún no fue activada por BRIXO o hubo un error de sesión. Contacta a soporte.")
        }
        // El producto debe pertenecer a la farmacia de la sesión. Si viene sin clienteId
        // lo anclamos a la sesión; si viene con uno distinto, es un intento real de
        // escribir en otra farmacia y se bloquea (aislamiento verdadero, no maquillado).
        val clienteId = if (producto.clienteId.isBlank()) clienteIdSesion else producto.clienteId
        if (clienteId != clienteIdSesion) throw SecurityException("Aislamiento entre farmacias: el producto no pertenece a tu farmacia.")
        if (producto.nombre.isBlank()) throw IllegalArgumentException("El nombre del producto es obligatorio.")

        val actorUid = auth.currentUser?.uid.orEmpty()
        val actorEmail = auth.currentUser?.email.orEmpty()
        val effectiveSucursalId = sucursalId.ifBlank { SessionManager.sucursalIdEfectiva }

        onFase(FaseVerificacion.FICHA)

        val catSolicitada = producto.categoriaNombre.trim()
        val empFinal = producto.empaque.trim()
        // Blindaje de coherencia: envase + unidad deben pertenecer a la misma familia
        val uniTemp = producto.contenidoUnidad.trim()
        if (empFinal.isNotBlank() && uniTemp.isNotBlank() &&
            !CatalogoEmpaques.combinaEnvaseYUnidad(empFinal, uniTemp)
        ) {
            val empaques = CatalogoEmpaques.obtenerEmpaquesPorUnidad(uniTemp).take(3).joinToString(", ")
            throw IllegalArgumentException("Envase '$empFinal' no combina con unidad '$uniTemp'. Usa: $empaques para $uniTemp.")
        }

        // Fraccionamiento: Cajas y Blísteres con más de 1 unidad contable SÍ pueden fraccionarse.
        // Los envases indivisibles, líquidos/cremas o envases de 1 sola unidad se bloquean.
        val cantVal = producto.contenido.trim()
        val unidadVal = producto.contenidoUnidad.trim()
        if (producto.permiteFraccionar && empFinal.isNotBlank() &&
            !CatalogoEmpaques.permiteFraccionarPresentacion(empFinal, unidadVal, cantVal)
        ) {
            if (CatalogoEmpaques.esEmpaqueIndivisible(empFinal)) {
                throw IllegalArgumentException("'$empFinal' es un envase indivisible: no se puede vender fraccionado por unidades sueltas. Cambia a Caja, Blíster o Frasco si vendes en fracciones.")
            } else {
                throw IllegalArgumentException("Solo se puede activar la venta fraccionada cuando el envase contiene más de 1 unidad contable (Tab, Cáp, Sob, Und o Par).")
            }
        }
        // Espejo legacy del envase: sale SOLO del contenido y su unidad, nunca
        // de la dosis. Es la medida que siguen leyendo los módulos viejos y la
        // que entra en la identidad física.
        val medidaEnvase = listOf(cantVal, unidadVal)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val slugVal = producto.nombre.trim().lowercase().replace("\\s+".toRegex(), "-")

        // CONTRATO DE NACIMIENTO: envase, contenido y unidad son obligatorios.
        // Nunca debe nacer un producto con valores vacíos o "N/A" que contaminen otros módulos.
        // Se valida ANTES de cualquier escritura (categoría y transacción final).
        if (producto.empaque.trim().isBlank()) {
            throw IllegalArgumentException("Elige el envase (empaque) del producto.")
        }
        if (cantVal.isBlank()) {
            throw IllegalArgumentException("Indica el contenido (cantidad) del producto.")
        }
        if (unidadVal.isBlank()) {
            throw IllegalArgumentException("Elige la unidad de medida del producto.")
        }
        // Puerta canónica: el contenido debe ser numérico y mayor a cero, y la
        // unidad debe ser una unidad válida. No se confía en un solo llamador.
        val cantNum = cantVal.replace(',', '.').toDoubleOrNull()
            ?: throw IllegalArgumentException("El contenido debe ser un número mayor a cero.")
        if (cantNum <= 0.0) {
            throw IllegalArgumentException("El contenido debe ser mayor a cero.")
        }
        if (GuardasFichaProducto.contenidoSuperaTope(cantVal)) {
            throw IllegalArgumentException(GuardasFichaProducto.mensajeContenidoSuperaTope())
        }
        if (CatalogoEmpaques.normalizarUnidad(unidadVal).isBlank()) {
            throw IllegalArgumentException("La unidad de medida no es válida.")
        }
        CatalogoEmpaques.errorCantidadYUnidad(cantVal, unidadVal)?.let {
            throw IllegalArgumentException(it)
        }

        onFase(FaseVerificacion.SIN_DUPLICADOS)

        // Identidad estable del borrador: el mismo formulario apunta siempre al
        // mismo documento. Si se perdió la respuesta de un guardado anterior,
        // este documento ya existe y se devuelve sin duplicar.
        val inventarioRef = FarmadonPaths.inventario(db, clienteId, effectiveSucursalId)
        val nuevoDocRef = if (idBorrador.isNotBlank()) {
            inventarioRef.document(idBorrador)
        } else {
            inventarioRef.document()
        }
        val productoId = nuevoDocRef.id

        // Atajo honesto para reintentos: si este borrador ya se guardó, no se
        // vuelven a lanzar las búsquedas de duplicados ni se reescribe la ficha.
        // La transacción vuelve a comprobarlo para cerrar cualquier carrera.
        if (idBorrador.isNotBlank()) {
            val yaGuardado = try {
                nuevoDocRef.get().await()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo comprobar si el borrador ya estaba guardado: ${e.message}", e)
                null
            }
            if (yaGuardado?.exists() == true) {
                val nombreGuardado = yaGuardado.getString("nombre")?.trim().orEmpty()
                    .ifBlank { producto.nombre.trim() }
                // Huella completa: la misma función se usa antes y dentro de la
                // transacción para que un reintento o una carrera entre terminales
                // nunca devuelva un documento viejo con datos distintos.
                val mismoDato = coincideHuellaProducto(
                    guardado = yaGuardado,
                    producto = producto,
                    empaque = empFinal,
                    contenido = cantVal,
                    unidad = unidadVal
                )
                // La ficha ya está guardada: es la verdad. Si la persona editó
                // después de perder la respuesta, sus cambios no se pisan; se
                // devuelve la ficha real y la pantalla la ofrece para revisar.
                Log.d(
                    TAG,
                    "Borrador ya guardado; se devuelve sin duplicar: $productoId (cambios=$mismoDato)"
                )
                return ResultadoCreacionProducto(
                    id = productoId,
                    nombreGuardado = nombreGuardado,
                    yaExistia = true,
                    cambiosDescartados = !mismoDato
                )
            }
        }

        // Validación rápida fuera de transacción (UX): el blindaje real está DENTRO de la transacción
        val codLimpioPrevio = CodigoBarraHelper.limpiar(producto.codigoBarras)
        if (codLimpioPrevio.isNotBlank()) {
            val existente = buscarProductoPorCodigoBarras(clienteId, producto.codigoBarras, effectiveSucursalId)
            if (existente != null && existente.first != productoId) {
                throw IllegalArgumentException("El código de barras '${producto.codigoBarras}' ya está asignado a '${existente.second}'.")
            }
        }

        val esGeneral = producto.tipoProducto.trim().equals("GENERAL", ignoreCase = true)
        val tipoProductoMapeado = if (esGeneral) "GENERAL" else "MEDICAMENTO"
        // La dosis real se valida y normaliza aquí, antes de tocar la nube: el
        // envase nunca entra como dosis y la unidad debe ser de catálogo.
        val dosisValorFinal = if (esGeneral) "" else CatalogoFarmaceutico.normalizarValorDosis(producto.concentracion)
        val dosisUnidadFinal = if (esGeneral) "" else CatalogoFarmaceutico.normalizarUnidadConcentracion(producto.concentracionUnidad)
        val dosisTextoFinal = if (esGeneral) "" else CatalogoFarmaceutico.unirDosis(dosisValorFinal, dosisUnidadFinal)
        val formaFarmaceuticaFinal = if (esGeneral) "" else producto.formaFarmaceutica.trim()
        val laboratorioFinal = if (esGeneral) "" else producto.laboratorio.trim()

        // GEMELOS JAMÁS (raíz): candidatos por red difusa determinística, que
        // encuentra cualquier typo de 1-2 letras sin importar dónde esté, más la
        // presentación exacta para fichas viejas sin claves difusas. La
        // comparación fina decide: solo la clave exacta bloquea; los typos
        // preguntan con la verdad a la vista; presentación distinta jamás se toca.
        val claveIdentidadNueva = IdentidadProductoHelper
            .claveIdentidad(
                producto.nombre, empFinal, cantVal, unidadVal, medidaEnvase, laboratorioFinal,
                dosis = dosisValorFinal, dosisUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal, tipoProducto = tipoProductoMapeado,
                condicionComercial = producto.condicionComercial
            )
        // La falla de fierros (red) viaja intacta con su tipo y causa: quien
        // muestra traduce (ErrorNube). Envolverla como negocio mentiría el tipo
        // y tragaría la cancelación.
        val candidatosIdentidad = IdentidadProductoHelper.buscarCandidatosIdentidad(
            db = db,
            clienteId = clienteId,
            sucursalId = effectiveSucursalId,
            nombre = producto.nombre,
            empaque = empFinal,
            contenido = cantVal,
            unidad = unidadVal,
            medida = medidaEnvase,
            laboratorio = laboratorioFinal,
            // El propio borrador no es un duplicado de sí mismo al reintentar.
            excludeId = productoId,
            dosis = dosisValorFinal,
            dosisUnidad = dosisUnidadFinal,
            formaFarmaceutica = formaFarmaceuticaFinal,
            tipoProducto = tipoProductoMapeado
        )
        val coincidenciaIdentidad = IdentidadProductoHelper.mejorCoincidencia(
            nombre = producto.nombre, empaque = empFinal, contenido = cantVal,
            unidad = unidadVal, medida = medidaEnvase,
            laboratorio = laboratorioFinal,
            candidatos = candidatosIdentidad,
            dosis = dosisValorFinal,
            dosisUnidad = dosisUnidadFinal,
            formaFarmaceutica = formaFarmaceuticaFinal,
            tipoProducto = tipoProductoMapeado,
            condicionComercial = producto.condicionComercial
        )
        if (coincidenciaIdentidad != null) {
            if (IdentidadProductoHelper.esBloqueante(coincidenciaIdentidad.clase)) {
                throw IllegalArgumentException(IdentidadProductoHelper.gemeloMensaje(coincidenciaIdentidad.similar))
            }
            if (!permitirParecido) {
                throw IdentidadParecidaException(coincidenciaIdentidad.similar)
            }
        }

        onFase(FaseVerificacion.CATEGORIA)

        // CONTRATO DE NACIMIENTO: la categoría es obligatoria y se resuelve a su
        // canónica (una por llave): "Cremas"/"cremas"/"Crema" caen a la misma.
        // Se resuelve DENTRO de la transacción final junto a la ficha: si algo
        // falla, no se guarda nada y jamás queda una categoría huérfana.
        // Idempotente (doc id = llave): dos terminales a la vez terminan con una sola.
        if (producto.categoriaNombre.trim().isBlank()) {
            throw IllegalArgumentException("Elige la categoría del producto (es obligatoria).")
        }

        // Código interno: si el usuario no escanea uno, el sistema crea un código único (FMD-…)
        // dentro de la transacción final.
        val codigoEscaneado = CodigoBarraHelper.limpiar(producto.codigoBarras)
        val fueCodigoAutoGenerado = codigoEscaneado.isBlank()
        if (!fueCodigoAutoGenerado) {
            CodigoBarraHelper.problemaDeLongitud(codigoEscaneado)?.let { throw IllegalArgumentException(it) }
        }
        // Si el código lo genera el sistema, se pre-elige ANTES de la
        // transacción contrastándolo también contra el inventario (fichas
        // viejas que quedaron con el código escrito pero sin índice).
        // Dentro de la transacción solo se re-verifica el índice, que es
        // el candado atómico real (sin consultas dentro de transacciones).
        val codigoAutoPropuesto = if (fueCodigoAutoGenerado) {
            proponerCodigoAutoVerificado(clienteId, effectiveSucursalId)
        } else ""
        val principioActivoFinal = if (esGeneral) "" else producto.principioActivo.trim()
        val registroSanitarioFinal = if (esGeneral) "" else producto.registroSanitario.trim()
        val recetaMarcada = if (esGeneral) false else producto.requiereReceta
        val esRefrigeradoFinal = if (esGeneral) false else producto.esRefrigerado
        val clasificacionControlFinal = resolverClasificacionControl(
            esGeneral = esGeneral,
            guardada = producto.clasificacionControl,
            requiereReceta = recetaMarcada
        )
        val requiereRecetaFinal = requiereRecetaSegunClasificacion(
            esGeneral = esGeneral,
            requiereReceta = recetaMarcada,
            clasificacion = clasificacionControlFinal
        )
        val tempAlmacenamientoFinal = if (esRefrigeradoFinal) "REFRIGERACION" else "AMBIENTE"

        // Validador de la ficha farmacéutica: exige lo esencial (principio
        // activo) y valida de verdad cualquier dato opcional escrito.
        val erroresFicha = ValidadorFichaFarmaceutica.validar(
            esMedicamento = !esGeneral,
            principioActivo = principioActivoFinal,
            concentracion = dosisValorFinal,
            concentracionUnidad = dosisUnidadFinal,
            condicionComercial = producto.condicionComercial,
            registroSanitario = registroSanitarioFinal
        )
        if (!esGeneral) {
            // Coherencia clínica: la forma no puede contradecir el envase, la
            // unidad del contenido ni la unidad de la concentración.
            CatalogoFarmaceutico.errorFormaYEmpaque(formaFarmaceuticaFinal, empFinal)
                ?.let { throw IllegalArgumentException(it) }
            CatalogoFarmaceutico.errorFormaYUnidad(formaFarmaceuticaFinal, unidadVal)
                ?.let { throw IllegalArgumentException(it) }
            CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(formaFarmaceuticaFinal, empFinal, unidadVal)
                ?.let { throw IllegalArgumentException(it) }
            CatalogoFarmaceutico.errorFormaYConcentracion(formaFarmaceuticaFinal, dosisUnidadFinal)
                ?.let { throw IllegalArgumentException(it) }
        }
        if (erroresFicha.isNotEmpty()) {
            throw IllegalArgumentException(erroresFicha.first().mensaje)
        }

        // Puerta final de los principios adicionales: la pantalla los valida,
        // pero el repositorio es la última barrera. Ningún llamador puede
        // escribir una lista con nombres vacíos o dosis sin unidad válida.
        // El PRINCIPAL nace sin dosis si la persona no la escribió: la dosis
        // es opcional en la ficha de mostrador y lo escrito ya lo validó
        // [ValidadorFichaFarmaceutica] antes de llegar aquí.
        if (!esGeneral) {
            val nombresPrincipios = mutableSetOf<String>()
            producto.principiosActivos.forEach { princ ->
                val (valorDosis, unidadDosis) = CatalogoFarmaceutico.separarDosis(princ.concentracion)
                val unidadDosisNorm = CatalogoFarmaceutico.normalizarUnidadConcentracion(unidadDosis)
                val llavePrincipio = princ.nombre.trim().lowercase()
                if (llavePrincipio.isNotBlank() && !nombresPrincipios.add(llavePrincipio)) {
                    throw IllegalArgumentException(
                        "No repitas el mismo principio activo en la ficha."
                    )
                }
                if (princ.principal) return@forEach
                if (princ.nombre.isBlank() ||
                    !CatalogoFarmaceutico.esDosisValida(valorDosis, unidadDosisNorm)
                ) {
                    throw IllegalArgumentException(
                        "Completa la concentración y unidad válida de cada principio activo."
                    )
                }
            }
        }

        onFase(FaseVerificacion.GUARDANDO)

        val resultado = db.runTransaction { tx ->
            // Cierre de idempotencia dentro del candado: si este mismo borrador
            // ya se guardó, se devuelve su nombre real sin reescribir nada.
            val borradorSnap = tx.get(nuevoDocRef)
            if (borradorSnap.exists()) {
                val nombreGuardadoTx = borradorSnap.getString("nombre")?.trim().orEmpty()
                    .ifBlank { producto.nombre.trim() }
                val mismoDatoTx = coincideHuellaProducto(
                    guardado = borradorSnap,
                    producto = producto,
                    empaque = empFinal,
                    contenido = cantVal,
                    unidad = unidadVal
                )
                // La ficha guardada es la verdad; los cambios nuevos no se pisan.
                return@runTransaction ResultadoCreacionProducto(
                    id = productoId,
                    nombreGuardado = nombreGuardadoTx,
                    yaExistia = true,
                    cambiosDescartados = !mismoDatoTx
                )
            }

            // Primero TODAS las lecturas: código, categoría e identidad.
            val codLimpioFinal = if (fueCodigoAutoGenerado) {
                verificarCodigoAutoEnTransaccion(tx, db, clienteId, effectiveSucursalId, codigoAutoPropuesto)
            } else {
                codigoEscaneado
            }

            if (!fueCodigoAutoGenerado && codLimpioFinal.isNotBlank()) {
                CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codLimpioFinal, productoId, effectiveSucursalId)
            }

            // Códigos de las presentaciones y secundarios: se revisan todos
            // antes de la primera escritura. Un código ya usado por otro
            // producto frena la importación de ESTA ficha, no de las demás.
            val codigosExtra = configuracionImportacion?.let { cfg ->
                (cfg.codigosPresentaciones + cfg.codigosSecundarios)
                    .map { CodigoBarraHelper.limpiar(it) }
                    .filter { it.isNotBlank() && it != codLimpioFinal }
                    .distinct()
            }.orEmpty()
            codigosExtra.forEach { codigo ->
                CodigoBarraHelper.verificarUnicidadEnTransaccion(
                    tx, db, clienteId, codigo, productoId, effectiveSucursalId
                )
            }

            val categoria = CategoriaRepository.resolverEnTransaccion(
                tx, db, clienteId, catSolicitada, producto.categoriaId.trim()
            )
            val catId = categoria.id
            val catFinal = categoria.nombre
            val etiquetasList = listOf(catFinal, empFinal, producto.tipoProducto).filter { it.isNotBlank() }

            // Etiqueta buscadora coherente: nombre + principio activo + contenido + unidad + código
            val nombreBuscado = producto.nombre.trim().lowercase()
            val contenidoBuscado = cantVal.trim().lowercase()
            val unidadBuscada = unidadVal.trim().lowercase()
            val busquedaIndice = listOf(
                nombreBuscado,
                principioActivoFinal.lowercase(),
                producto.principiosActivos.joinToString(" ") { "${it.nombre} ${it.concentracion}" }.lowercase(),
                laboratorioFinal.lowercase(),
                dosisTextoFinal.lowercase(),
                formaFarmaceuticaFinal.lowercase(),
                registroSanitarioFinal.lowercase(),
                "$contenidoBuscado$unidadBuscada",
                "$contenidoBuscado $unidadBuscada",
                codLimpioFinal.lowercase()
            ).filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
            val busquedaTokens = BusquedaTokensHelper.generarTokens(busquedaIndice)

            val unidadBaseVal = PerfilUnidades.unidadBaseDe(unidadVal, empFinal)
            val ahoraMs = HoraServidor.ahoraMs()
            val paquete = CrearContrato.paqueteCreacion(
                productoId = productoId,
                clienteId = clienteId,
                sucursalId = effectiveSucursalId,
                nombre = producto.nombre.trim(),
                slug = slugVal,
                principioActivo = principioActivoFinal,
                laboratorio = laboratorioFinal,
                principiosActivos = producto.principiosActivos.map {
                    mapOf(
                        "principioId" to it.principioId,
                        "nombre" to it.nombre,
                        "concentracion" to it.concentracion,
                        "principal" to it.principal
                    )
                },
                codLimpio = codLimpioFinal,
                tipoProductoMapeado = tipoProductoMapeado,
                tipoProductoCrudo = producto.tipoProducto,
                catId = catId,
                catFinal = catFinal,
                etiquetas = etiquetasList,
                proveedorId = producto.proveedorId.trim(),
                proveedorNombre = producto.proveedorNombre.trim(),
                empaque = empFinal,
                contenido = cantVal,
                contenidoUnidad = unidadVal,
                concentracion = dosisValorFinal,
                concentracionUnidad = dosisUnidadFinal,
                formaFarmaceutica = formaFarmaceuticaFinal,
                registroSanitario = registroSanitarioFinal,
                requiereReceta = requiereRecetaFinal,
                esRefrigerado = esRefrigeradoFinal,
                temperatura = tempAlmacenamientoFinal,
                clasificacionControl = clasificacionControlFinal,
                condicionComercial = CatalogoFarmaceutico.normalizarCondicionComercial(producto.condicionComercial),
                permiteFraccionar = producto.permiteFraccionar,
                unidadBase = unidadBaseVal,
                busquedaIndice = busquedaIndice,
                busquedaTokens = busquedaTokens,
                identidadClave = claveIdentidadNueva,
                identidadFuzzy = IdentidadProductoHelper.clavesFuzzy(producto.nombre),
                actorUid = actorUid,
                actorEmail = actorEmail,
                usuarioNombre = SessionManager.nombreUsuario
                    .ifBlank { actorEmail }
                    .ifBlank { actorUid },
                usuarioEmail = (actorEmail.ifBlank { SessionManager.email }),
                ahoraMs = ahoraMs,
                importacion = configuracionImportacion
            )

            // Identidad: dos terminales creando el mismo producto → uno gana, el otro recibe la verdad.
            val indiceFantasma = IdentidadProductoHelper
                .verificarIdentidadUnicidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadNueva, productoId
                )

            // Cédula maestra: nace o se enlaza en la MISMA transacción que la
            // ficha hija. Si algo falla, no queda ni ficha huérfana ni cédula
            // suelta. La identidad y el precio canónicos se aplican a la hija.
            val maestro = ProductoMaestroTransaccion.asegurarEnTransaccion(
                tx = tx,
                db = db,
                clienteId = clienteId,
                sucursalId = effectiveSucursalId,
                productoId = productoId,
                ficha = paquete.ficha,
                actorEmail = actorEmail,
                actorNombre = SessionManager.nombreUsuario.ifBlank { actorEmail }.ifBlank { actorUid },
                sedeNombre = SessionManager.sucursalNombre
            )
            val fichaIdentidad = ProductoMaestroContrato.aplicarIdentidad(
                ficha = paquete.ficha,
                identidad = maestro.identidad
            )
            val fichaConPrecios = ProductoMaestroContrato.aplicarPrecios(
                ficha = fichaIdentidad,
                precios = maestro.precios,
                principalId = maestro.identidad["presentacionPrincipalId"]?.toString().orEmpty()
            )
            val fichaFinal = fichaConPrecios + mapOf("productoMaestroId" to maestro.masterId)
            val claveIdentidadFinal = maestro.identidad["identidadClave"]?.toString()
                ?.takeIf { it.isNotBlank() } ?: claveIdentidadNueva

            // Ya no quedan lecturas: recién ahora se escribe la categoría y se
            // limpia el candado fantasma, junto con la ficha y sus índices.
            CategoriaRepository.escribirCategoriaEnTransaccion(tx, db, clienteId, categoria)
            indiceFantasma?.let { tx.delete(it) }

            tx.set(nuevoDocRef, fichaFinal)

            // Índices atómicos para futuras verificaciones sin carrera
            IdentidadProductoHelper
                .crearIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, effectiveSucursalId, claveIdentidadFinal, productoId, producto.nombre.trim()
                )
            if (codLimpioFinal.isNotBlank()) {
                CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpioFinal, productoId, producto.nombre.trim(), effectiveSucursalId)
            }
            if (maestro.codigoPrimario.isNotBlank() && maestro.codigoPrimario != codLimpioFinal) {
                CodigoBarraHelper.crearIndiceEnTransaccion(
                    tx, db, clienteId, maestro.codigoPrimario, productoId, producto.nombre.trim(), effectiveSucursalId
                )
            }
            codigosExtra.forEach { codigo ->
                CodigoBarraHelper.crearIndiceEnTransaccion(
                    tx, db, clienteId, codigo, productoId, producto.nombre.trim(), effectiveSucursalId
                )
            }

            val auditLocalRef = FarmadonPaths.auditoria(db, clienteId, effectiveSucursalId).document()

            tx.set(auditLocalRef, paquete.auditoria)

            val kardexRef = FarmadonPaths.movimientos(db, clienteId, effectiveSucursalId).document("creacion_$productoId")
            tx.set(kardexRef, paquete.kardex)

            ResultadoCreacionProducto(
                id = productoId,
                nombreGuardado = producto.nombre.trim(),
                yaExistia = false
            )
        }.await()

        Log.d(TAG, "Producto creado exitosamente con ID: $productoId en cliente: $clienteId sucursal: $effectiveSucursalId (yaExistia=${resultado.yaExistia})")
        return resultado
    }

    /**
     * Fija el precio de venta inicial del producto recién creado.
     *
     * Escribe SOLO el precio (ficha + presentación principal) y su rastro de
     * auditoría, en una sola transacción: no toca stock, lotes ni el resto de
     * la ficha. El alta no inventa precios; esta es la puerta que cierra el
     * paso cuando la persona decide fijarlo en ese momento.
     *
     * Primero gana: si otra terminal ya fijó un precio distinto, no se pisa y
     * se explica la causa real. Repetir el MISMO precio es idempotente (un
     * reintento tras perder la respuesta no se convierte en error).
     *
     * @param productoId Producto recién creado en la sede de la sesión.
     * @param precio Precio de venta mayor a cero, de la presentación creada.
     * @return Precio exacto que quedó guardado (redondeado a dos decimales).
     */
    suspend fun guardarPrecioInicial(productoId: String, precio: Double): Double {
        if (productoId.isBlank()) {
            throw IllegalStateException("No hay un producto guardado para fijarle el precio.")
        }
        // El dueño único del dinero redondea antes de escribir: lo que la
        // persona vio en el diálogo es exactamente lo que queda en la ficha.
        val precioRedondeado = MonedaHelper.redondearMoneda(precio)
        if (!precioRedondeado.isFinite() || precioRedondeado <= 0.0) {
            throw IllegalArgumentException("El precio de venta debe ser mayor a cero.")
        }
        val clienteId = SessionManager.clienteIdGarantizado
        if (clienteId.isBlank()) {
            throw IllegalStateException("No tienes una farmacia asignada. Contacta a soporte.")
        }
        val sucursalId = SessionManager.sucursalIdEfectiva
        val actorUid = auth.currentUser?.uid.orEmpty()
        val actorEmail = auth.currentUser?.email.orEmpty()
        val productoRef = FarmadonPaths.inventario(db, clienteId, sucursalId).document(productoId)

        val precioGuardado = db.runTransaction { tx ->
            val snapshot = tx.get(productoRef)
            if (!snapshot.exists()) {
                throw IllegalStateException("El producto ya no existe en el inventario de esta sede.")
            }
            val clienteDoc = snapshot.getString("clienteId").orEmpty()
            if (clienteDoc.isNotBlank() && clienteDoc != clienteId) {
                throw SecurityException("Aislamiento entre farmacias: el producto no pertenece a tu farmacia.")
            }

            val principalId = snapshot.getString("presentacionPrincipalId").orEmpty().ifBlank { productoId }
            @Suppress("UNCHECKED_CAST")
            val presentaciones = (snapshot.get("presentaciones") as? List<Map<String, Any>>).orEmpty()
            val indicePrincipal = presentaciones.indexOfFirst { (it["presentacionId"] as? String) == principalId }
            // Sin la presentación base el precio no llegaría a la caja: se
            // escribiría un monto en la ficha que ninguna presentación cobra.
            // Es un defecto, no un caso normal: se corta con la causa real.
            if (indicePrincipal < 0) {
                throw IllegalStateException(
                    "La ficha no tiene su presentación base. Ábrela en el inventario para fijar el precio."
                )
            }
            val precioPrincipal = (presentaciones.getOrNull(indicePrincipal)?.get("precioventa") as? Number)
                ?.toDouble() ?: 0.0
            val precioActual = (snapshot.get("precioVenta") as? Number)?.toDouble() ?: 0.0

            if (precioActual > 0.0 || precioPrincipal > 0.0) {
                val existente = if (precioActual > 0.0) precioActual else precioPrincipal
                // El mismo intento que sí llegó: no es un conflicto.
                if (kotlin.math.abs(existente - precioRedondeado) < 0.001) return@runTransaction existente
                throw IllegalArgumentException(
                    "Este producto ya tiene un precio fijado. Cámbialo desde su ficha, en Precios."
                )
            }

            val actualizaciones = mutableMapOf<String, Any>(
                "precioVenta" to precioRedondeado,
                "actualizadoEn" to FieldValue.serverTimestamp(),
                "actualizadoEl" to FieldValue.serverTimestamp()
            )
            if (actorUid.isNotBlank()) actualizaciones["actualizadoPor"] = actorUid
            // El precio vive en la presentación creada; las demás (si otra
            // terminal las agregó) se conservan intactas.
            actualizaciones["presentaciones"] = presentaciones.mapIndexed { indice, presentacion ->
                if (indice == indicePrincipal) {
                    presentacion.toMutableMap().apply { put("precioventa", precioRedondeado) }
                } else {
                    presentacion
                }
            }

            // La cédula y las sedes hermanas viajan en la MISMA transacción
            // que la ficha local. Si falla, no queda un precio local sin cédula.
            ProductoMaestroTransaccion.propagarPrecioEnTransaccion(
                tx = tx,
                db = db,
                clienteId = clienteId,
                sucursalId = sucursalId,
                productoId = productoId,
                fichaNueva = snapshot.data.orEmpty() + actualizaciones,
                actorEmail = actorEmail,
                actorNombre = SessionManager.nombreUsuario.ifBlank { actorEmail },
                sedeNombre = SessionManager.sucursalNombre
            )

            tx.update(productoRef, actualizaciones)

            // Rastro con la MISMA forma que la auditoría del alta.
            val auditoriaRef = FarmadonPaths.auditoria(db, clienteId, sucursalId).document()
            tx.set(
                auditoriaRef,
                mapOf(
                    "evento" to "PRECIO_INICIAL_PRODUCTO",
                    "productoId" to productoId,
                    "productoNombre" to (snapshot.getString("nombre") ?: ""),
                    "presentacionId" to principalId,
                    "precio" to precioRedondeado,
                    "tipoProducto" to (snapshot.getString("tipoProducto") ?: ""),
                    "categoriaNombre" to (snapshot.getString("categoriaNombre") ?: ""),
                    "actorUid" to actorUid,
                    "actorEmail" to actorEmail,
                    "fecha" to FieldValue.serverTimestamp()
                )
            )
            precioRedondeado
        }.await()

        return precioGuardado
    }

    /**
     * Pre-elige el código FMD que generará el sistema para una ficha sin código,
     * contrastándolo ANTES de la transacción contra el índice atómico y contra
     * el inventario de la sede.
     *
     * El índice cubre todo producto nacido por esta puerta; el contraste contra
     * la ficha real (`codigoBarras`, `codigo`, `codigosSecundarios` y código
     * base) cubre las fichas viejas que quedaron con un código FMD escrito pero
     * sin índice. Así el código propuesto nunca pisa uno existente.
     *
     * El código que devuelve esta función aún no está reservado: la carrera
     * entre dos terminales se cierra DENTRO de la transacción, en
     * [verificarCodigoAutoEnTransaccion], que es el candado real.
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param sucursalId Sede donde nace el producto.
     * @param random Generador (se inyecta en pruebas).
     * @return Código verificado en ambas fuentes, listo para reservarse en la transacción.
     * @throws IllegalStateException Si no hay un código libre tras los intentos.
     */
    private suspend fun proponerCodigoAutoVerificado(
        clienteId: String,
        sucursalId: String,
        random: java.util.Random = java.util.Random()
    ): String {
        repeat(6) {
            val candidato = "FMD-${random.nextInt(900000) + 100000}"
            if (codigoAutoLibre(clienteId, sucursalId, candidato)) return candidato
        }
        val candidatoTiempo = "FMD-${System.currentTimeMillis().toString().takeLast(8)}"
        if (codigoAutoLibre(clienteId, sucursalId, candidatoTiempo)) return candidatoTiempo
        throw IllegalStateException("Defecto del sistema [DEF-FMD-001]: No se pudo asignar un código automático único para el producto. Contacta a soporte.")
    }

    /**
     * ¿El código candidato está libre en la sede?
     *
     * Exige libertad en las DOS fuentes: el índice atómico (todo producto
     * nacido por esta puerta) y el inventario real (fichas viejas sin
     * índice). Una falla de red no se convierte en "libre": propaga y el
     * guardado se aborta con la causa real (R9/R28).
     *
     * @param clienteId Farmacia dueña del catálogo.
     * @param sucursalId Sede donde se está creando.
     * @param candidato Código FMD candidato.
     * @return true solo si está libre en ambas fuentes.
     */
    private suspend fun codigoAutoLibre(
        clienteId: String,
        sucursalId: String,
        candidato: String
    ): Boolean {
        val indice = CodigoBarraHelper.indiceRef(db, clienteId, sucursalId, candidato).get().await()
        if (indice.exists()) return false
        return CodigoBarraHelper.buscarDuplicadoOutside(
            db = db,
            clienteId = clienteId,
            codigoRaw = candidato,
            excludeId = "",
            sucursalId = sucursalId
        ) == null
    }

    /**
     * Re-verifica DENTRO de la transacción el código FMD pre-elegido.
     *
     * Solo lectura de punto, como exige la regla de la casa (nada de
     * consultas dentro de transacciones); para "FMD-######" la base del
     * código es el propio código, así que esta lectura cubre también el
     * chequeo de código base. Si otra terminal reclamó el índice en el
     * mismo instante, ambas escrituras chocan y Firestore reintenta; al
     * reintentar, este candado ve el índice ocupado y aborta con un
     * mensaje honesto que pide tocar Guardar otra vez.
     *
     * @param codigoAuto Código propuesto por [proponerCodigoAutoVerificado].
     * @return El mismo código, listo para escribir.
     * @throws IllegalStateException Si el índice ya está ocupado o el código viene vacío.
     */
    internal fun verificarCodigoAutoEnTransaccion(
        tx: com.google.firebase.firestore.Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        codigoAuto: String
    ): String {
        if (codigoAuto.isBlank()) {
            throw IllegalStateException("Defecto del sistema [DEF-FMD-001]: No se recibió un código automático para verificar. Contacta a soporte.")
        }
        val ref = CodigoBarraHelper.indiceRef(db, clienteId, sucursalId, codigoAuto)
        if (tx.get(ref).exists()) {
            throw IllegalStateException("El código automático justo fue asignado a otro producto. Toca Guardar otra vez.")
        }
        return codigoAuto
    }

}

/**
 * Compara el código guardado con el que escribió la persona.
 *
 * Si la persona no escribió código, el sistema generó uno automático
 * (FMD-…) y ese código es el mismo borrador: un reintento debe aceptarlo.
 *
 * @param codigoGuardado Código real de la ficha ya guardada.
 * @param codigoEscrito Código que trae el formulario (puede estar vacío).
 * @return true si el código escrito está vacío o coincide con el guardado.
 */
internal fun codigoDeBorradorCoincide(
    codigoGuardado: String,
    codigoEscrito: String
): Boolean = codigoEscrito.isBlank() || codigoGuardado.equals(codigoEscrito, ignoreCase = true)

/**
 * Compara la huella completa de una ficha ya guardada con la ficha que se
 * está intentando guardar.
 *
 * Es la única dueña de la lista de campos de idempotencia: se usa en el
 * atajo previo y dentro de la transacción, para que una carrera entre dos
 * terminales no devuelva como éxito un documento con categoría, código,
 * principio activo, receta, refrigeración, fraccionamiento, clasificación,
 * tipo o condición comercial distintos.
 *
 * @param guardado Documento existente del borrador.
 * @param producto Ficha que se quiere guardar.
 * @param empaque Empaque normalizado del formulario.
 * @param contenido Contenido tal como se guarda.
 * @param unidad Unidad tal como se guarda.
 * @return true si todos los campos de negocio coinciden.
 */
private fun coincideHuellaProducto(
    guardado: DocumentSnapshot,
    producto: ProductoInventario,
    empaque: String,
    contenido: String,
    unidad: String
): Boolean {
    val esGeneral = producto.tipoProducto.trim().equals("GENERAL", ignoreCase = true)
    val principioEsperado = if (esGeneral) "" else producto.principioActivo.trim()
    val laboratorioEsperado = if (esGeneral) "" else producto.laboratorio.trim()
    val principiosEsperados = if (esGeneral) emptyList() else {
        producto.principiosActivos
            .filter { it.nombre.isNotBlank() }
            .map { "${it.nombre.trim().lowercase()}|${it.concentracion.trim().lowercase()}" }
            .sorted()
    }
    val principiosGuardados = if (esGeneral) emptyList() else {
        ((guardado.get("principiosActivos") as? List<*>)?.mapNotNull { item ->
            if (item !is Map<*, *>) return@mapNotNull null
            val n = item["nombre"]?.toString()?.trim()?.lowercase().orEmpty()
            val c = item["concentracion"]?.toString()?.trim()?.lowercase().orEmpty()
            if (n.isBlank()) null else "$n|$c"
        }.orEmpty()).sorted()
    }
    val medidaEsperada = listOf(contenido.trim(), unidad.trim())
        .filter { it.isNotBlank() }
        .joinToString(" ")
    val dosisEsperada = if (esGeneral) "" else CatalogoFarmaceutico.unirDosis(
        CatalogoFarmaceutico.normalizarValorDosis(producto.concentracion),
        CatalogoFarmaceutico.normalizarUnidadConcentracion(producto.concentracionUnidad)
    )
    val dosisGuardada = if (esGeneral) "" else CatalogoFarmaceutico.normalizarDosisTexto(
        CatalogoFarmaceutico.dosisDesdeFicha(
            concentracion = guardado.getString("concentracion").orEmpty(),
            unidad = guardado.getString("concentracionUnidad").orEmpty(),
            legacy = guardado.getString("concentracionFarmaceutica").orEmpty(),
            envase = medidaEsperada
        )
    )
    val formaFarmaceuticaEsperada = if (esGeneral) "" else producto.formaFarmaceutica.trim()
    val registroSanitarioEsperado = if (esGeneral) "" else producto.registroSanitario.trim()
    val condicionComercialEsperada = if (esGeneral) {
        ""
    } else {
        CatalogoFarmaceutico.normalizarCondicionComercial(producto.condicionComercial)
    }
    val recetaEsperada = if (esGeneral) false else producto.requiereReceta
    val refrigeradoEsperado = if (esGeneral) false else producto.esRefrigerado
    val clasificacionEsperada = resolverClasificacionControl(
        esGeneral = esGeneral,
        guardada = producto.clasificacionControl,
        requiereReceta = recetaEsperada
    )
    val tipoEsperado = if (esGeneral) "GENERAL" else "MEDICAMENTO"
    val codigoGuardado = (guardado.getString("codigoBarras") ?: guardado.getString("codigo"))
        ?.trim()
        .orEmpty()
    // La categoría se compara por id cuando la ficha lo trae (una categoría
    // renombrada conserva su id), por nombre canónico o por la llave del texto
    // escrito. Un reintento después de un renombre no debe convertirse en un
    // falso "datos distintos".
    val categoriaCoincide =
        (producto.categoriaId.isNotBlank() &&
            guardado.getString("categoriaId")?.trim().orEmpty() == producto.categoriaId.trim()) ||
            guardado.getString("categoriaNombre")?.trim().orEmpty()
                .equals(producto.categoriaNombre.trim(), ignoreCase = true) ||
            (guardado.getString("categoriaId")?.trim().orEmpty() in
                CatalogoEmpaques.llavesCandidatas(producto.categoriaNombre))

    return guardado.getString("nombre")?.trim().orEmpty()
        .equals(producto.nombre.trim(), ignoreCase = true) &&
        guardado.getString("empaque")?.trim().orEmpty()
            .equals(empaque.trim(), ignoreCase = true) &&
        guardado.getString("contenido")?.trim().orEmpty()
            .equals(contenido.trim(), ignoreCase = true) &&
        guardado.getString("contenidoUnidad")?.trim().orEmpty()
            .equals(unidad.trim(), ignoreCase = true) &&
        guardado.getString("principioActivo")?.trim().orEmpty()
            .equals(principioEsperado, ignoreCase = true) &&
        principiosGuardados == principiosEsperados &&
        guardado.getString("laboratorio")?.trim().orEmpty()
            .equals(laboratorioEsperado, ignoreCase = true) &&
        dosisGuardada == dosisEsperada &&
        guardado.getString("formaFarmaceutica")?.trim().orEmpty()
            .equals(formaFarmaceuticaEsperada, ignoreCase = true) &&
        guardado.getString("registroSanitario")?.trim().orEmpty()
            .equals(registroSanitarioEsperado, ignoreCase = true) &&
        (guardado.getString("condicionComercial")?.trim().orEmpty()
            .let { CatalogoFarmaceutico.normalizarCondicionComercial(it) }) == condicionComercialEsperada &&
        categoriaCoincide &&
        codigoDeBorradorCoincide(codigoGuardado, CodigoBarraHelper.limpiar(producto.codigoBarras)) &&
        guardado.getString("proveedorId")?.trim().orEmpty()
            .equals(producto.proveedorId.trim(), ignoreCase = true) &&
        guardado.getString("proveedorNombre")?.trim().orEmpty()
            .equals(producto.proveedorNombre.trim(), ignoreCase = true) &&
        guardado.getString("medidaConcentracion")?.trim().orEmpty()
            .equals(medidaEsperada, ignoreCase = true) &&
        (guardado.getBoolean("requiereReceta") ?: false) == recetaEsperada &&
        (guardado.getBoolean("esRefrigerado") ?: false) == refrigeradoEsperado &&
        (guardado.getBoolean("permiteFraccionar") ?: false) == producto.permiteFraccionar &&
        guardado.getString("clasificacionControl")?.trim().orEmpty()
            .equals(clasificacionEsperada, ignoreCase = true) &&
        guardado.getString("tipoProducto")?.trim().orEmpty()
            .equals(tipoEsperado, ignoreCase = true)
}


