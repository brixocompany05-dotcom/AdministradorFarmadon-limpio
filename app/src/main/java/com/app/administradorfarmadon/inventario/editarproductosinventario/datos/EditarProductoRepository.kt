package com.app.administradorfarmadon.inventario.editarproductosinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.BusquedaTokensHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadParecidaException
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Repositorio de Edición de Producto en Cloud Firestore (Enterprise SaaS).
 * Garantiza aislamiento estricto por cliente, transacciones atómicas y compatibilidad 100% de esquema.
 * Blindaje anti-carrera vía índice atómico de códigos.
 */
data class DatosProductoEdicion(
    val producto: MoldeProductos,
    val tieneHistorialFisico: Boolean,
    val stockFisico: Double
)

class EditarProductoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "EditarProductoRepo"
    }

    suspend fun cargarProducto(clienteId: String, productoId: String): Result<DatosProductoEdicion> {
        return try {
            if (clienteId.isBlank() || productoId.isBlank()) {
                return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
            }

            val doc = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productoId)
                .get()
                .await()

            if (!doc.exists()) {
                return Result.failure(IllegalStateException("El producto no existe en el inventario de esta farmacia."))
            }

            val producto = ProductoParser.parseToMolde(doc)
                ?: return Result.failure(IllegalStateException("No se pudo leer el producto."))

            val stockDoc = (doc.get("stock") as? Number)?.toDouble() ?: (doc.get("totalStock") as? Number)?.toDouble() ?: 0.0
            var tieneHistorialFisico = ActividadProductoHelper.tieneActividad(
                tuvoActividad = doc.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD),
                stock = stockDoc,
                lotes = doc.get("lotes") as? Map<*, *>
            ) || producto.stockDisponibleFisico > 0.0 || producto.stockFisicoTotalUnidades > 0.0 ||
                    producto.lotes.isNotEmpty()

            // Si es un producto previo que no tenía la marca tuvoActividad en su documento y actualmente tiene stock 0
            // y lotes vacíos (ej. lotes agotados antes de la marca), verificamos si existe historial en Kardex/movimientos
            // para auto-sanar la ficha y proteger la identidad física.
            if (!tieneHistorialFisico) {
                try {
                    val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
                    val movimientos = FarmadonPaths.movimientos(db, clienteId, sucursalId)
                        .whereEqualTo("productoId", productoId)
                        .limit(1)
                        .get()
                        .await()
                    if (!movimientos.isEmpty) {
                        tieneHistorialFisico = true
                        // Auto-sanación en segundo plano: sellar la marca en el documento del producto
                        FarmadonPaths.inventario(db, clienteId, sucursalId)
                            .document(productoId)
                            .update(ActividadProductoHelper.marcaActividadMap())
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo consultar movimientos históricos para auto-sanación: ${e.message}")
                }
            }

            val stockReal = maxOf(stockDoc, producto.stockDisponibleFisico, producto.stockFisicoTotalUnidades)

            Result.success(DatosProductoEdicion(producto, tieneHistorialFisico, stockReal))
        } catch (e: Exception) {
            Log.e(TAG, "Error cargando producto: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Busca si un código ya pertenece a OTRO producto (feedback rápido fuera de transacción).
     */
    suspend fun buscarProductoPorCodigoBarras(clienteId: String, codigoBarras: String, currentProductoId: String): Pair<String, String>? {
        return CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoBarras, currentProductoId)
    }

    suspend fun guardarEdicionProducto(
        clienteId: String,
        productoId: String,
        nombre: String,
        principioActivo: String,
        tipoProducto: String,
        categoriaNombre: String,
        proveedorId: String = "",
        proveedorNombre: String = "",
        empaque: String,
        contenido: String = "",
        contenidoUnidad: String = "",
        medidaConcentracion: String,
        codigoBarras: String,
        requiereReceta: Boolean,
        esRefrigerado: Boolean,
        permiteFraccionar: Boolean,
        permitirParecido: Boolean = false,
        onFase: (FaseVerificacion) -> Unit = {}
    ): Result<Unit> {
        return try {
            if (clienteId.isBlank() || productoId.isBlank()) {
                return Result.failure(IllegalArgumentException("Datos de sesión no válidos."))
            }
            // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
            if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
            if (nombre.isBlank()) {
                return Result.failure(IllegalArgumentException("El nombre del producto no puede estar vacío."))
            }

            onFase(FaseVerificacion.FICHA)

            val catSolicitada = categoriaNombre.trim()
            val empFinal = empaque.trim()
            val uniTempE = contenidoUnidad.ifBlank {
                val (_, u) = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.separarContenidoYUnidad(medidaConcentracion)
                u
            }
            if (empFinal.isNotBlank() && uniTempE.isNotBlank()) {
                val fam2 = com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques.detectarFamiliaFisica(empFinal, uniTempE)
                if (!fam2.empaquesCompatibles.any { it.equals(empFinal, ignoreCase = true) } || !fam2.unidadesCompatibles.any { it.equals(uniTempE, ignoreCase = true) }) {
                    return Result.failure(IllegalArgumentException("Envase '$empFinal' no combina con unidad '$uniTempE'. Usa: ${fam2.empaquesCompatibles.take(3).joinToString(", ")} para $uniTempE."))
                }
            }
            if (permiteFraccionar && empFinal.isNotBlank() && CatalogoEmpaques.esEmpaqueIndivisible(empFinal)) {
                return Result.failure(IllegalArgumentException("'$empFinal' es un envase indivisible: no se puede vender fraccionado. Cambia a Caja, Blíster o Frasco si vendes en fracciones."))
            }
            val (cantFromConcentracion, unitFromConcentracion) = CatalogoEmpaques.separarContenidoYUnidad(medidaConcentracion)
            val cantVal = contenido.ifBlank { cantFromConcentracion }
            val unidadVal = contenidoUnidad.ifBlank { unitFromConcentracion }
            val slugVal = nombre.trim().lowercase().replace("\\s+".toRegex(), "-")

            // CONTRATO DE EDICIÓN: categoría, envase, contenido y unidad son obligatorios.
            // Se valida ANTES de cualquier escritura (categoría y transacción final),
            // igual que en Crear.
            if (categoriaNombre.trim().isBlank()) {
                return Result.failure(IllegalArgumentException("Elige la categoría del producto (es obligatoria)."))
            }
            if (empFinal.isBlank()) {
                return Result.failure(IllegalArgumentException("Elige el envase (empaque) del producto."))
            }
            if (cantVal.isBlank()) {
                return Result.failure(IllegalArgumentException("Indica el contenido (cantidad) del producto."))
            }
            if (unidadVal.isBlank()) {
                return Result.failure(IllegalArgumentException("Elige la unidad de medida del producto."))
            }

            // GEMELOS JAMÁS (raíz): candidatos por red difusa determinística
            // (cualquier typo de 1-2 letras) + presentación exacta para fichas
            // viejas. Solo la clave exacta bloquea; los typos preguntan con la
            // verdad a la vista; presentación distinta jamás se toca.
            onFase(FaseVerificacion.SIN_DUPLICADOS)
            val candidatosIdentidad = try {
                IdentidadProductoHelper.buscarCandidatosIdentidad(
                    db = db,
                    clienteId = clienteId,
                    sucursalId = SessionManager.sucursalIdEfectiva,
                    nombre = nombre,
                    empaque = empFinal,
                    contenido = cantVal,
                    unidad = unidadVal,
                    medida = medidaConcentracion,
                    excludeId = productoId
                )
            } catch (e: Exception) {
                return Result.failure(
                    IllegalArgumentException(e.message ?: "No se pudo verificar el inventario. Revisa tu conexión.")
                )
            }
            val coincidenciaIdentidad = IdentidadProductoHelper.mejorCoincidencia(
                nombre = nombre, empaque = empFinal, contenido = cantVal,
                unidad = unidadVal, medida = medidaConcentracion,
                candidatos = candidatosIdentidad
            )
            if (coincidenciaIdentidad != null) {
                if (IdentidadProductoHelper.esBloqueante(coincidenciaIdentidad.clase)) {
                    return Result.failure(
                        IllegalArgumentException(IdentidadProductoHelper.gemeloMensaje(coincidenciaIdentidad.similar))
                    )
                }
                if (!permitirParecido) {
                    return Result.failure(IdentidadParecidaException(coincidenciaIdentidad.similar))
                }
            }

            // Diccionario propio: la categoría se resuelve a su canónica (una por llave).
            // Se hace DESPUÉS de validar e identificar: una edición rechazada ya no
            // deja una categoría huérfana (mismo orden que Crear).
            onFase(FaseVerificacion.CATEGORIA)
            val (catId, catFinal) = try {
                db.runTransaction { tx ->
                    com.app.administradorfarmadon.inventario.compartido.datos.CategoriaRepository
                        .resolverOCrearEnTransaccion(tx, db, clienteId, catSolicitada)
                }.await()
            } catch (e: Exception) {
                return Result.failure(
                    IllegalArgumentException(e.message ?: "No se pudo registrar la categoría. Revisa tu conexión.")
                )
            }
            val etiquetasList = listOf(catFinal, empFinal, tipoProducto).filter { it.isNotBlank() }

            val docRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productoId)

            // El código es la identidad de la etiqueta: editar jamás deja el producto sin código.
            // Si se borra el campo, se conserva el anterior; si nunca tuvo código, se crea uno único.
            val docPrevio = docRef.get().await()
            val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(docPrevio))
            val codFinal = CodigoBarraHelper.limpiar(codigoBarras).ifBlank {
                if (codPrevio.isNotBlank()) codPrevio else CodigoBarraHelper.generarCodigoInternoUnico(db, clienteId)
            }
            // Longitud apta para el lector: se rechaza antes de tocar Firestore (R15).
            CodigoBarraHelper.problemaDeLongitud(codFinal)?.let {
                return Result.failure(IllegalArgumentException(it))
            }

            // Validación rápida fuera de transacción (UX) —” el blindaje real está dentro
            if (codFinal != codPrevio) {
                val codExistente = buscarProductoPorCodigoBarras(clienteId, codFinal, productoId)
                if (codExistente != null) {
                    return Result.failure(IllegalArgumentException("El código de barras '$codFinal' ya está asignado a '${codExistente.second}'."))
                }
            }

            // Verificación previa de movimientos históricos para productos previos con stock 0
            var tuvoActividadPrevia = ActividadProductoHelper.tieneActividad(
                tuvoActividad = docPrevio.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD),
                stock = (docPrevio.get("stock") as? Number)?.toDouble() ?: (docPrevio.get("totalStock") as? Number)?.toDouble() ?: 0.0,
                lotes = docPrevio.get("lotes") as? Map<*, *>
            )
            if (!tuvoActividadPrevia) {
                try {
                    val sucursalId = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }.ifBlank { "principal" }
                    val movs = FarmadonPaths.movimientos(db, clienteId, sucursalId)
                        .whereEqualTo("productoId", productoId)
                        .limit(1)
                        .get()
                        .await()
                    if (!movs.isEmpty) {
                        tuvoActividadPrevia = true
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo consultar movimientos históricos previos: ${e.message}")
                }
            }

            val actorUid = auth.currentUser?.uid.orEmpty()
            val actorEmail = auth.currentUser?.email.orEmpty()

            onFase(FaseVerificacion.GUARDANDO)

            db.runTransaction { tx ->
                val snapshot = tx.get(docRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("El producto fue eliminado o ya no existe.")
                }

                val codAnterior = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                val codigosSecundariosActuales = (snapshot.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() }?.toMutableList() ?: mutableListOf()
                val codNuevoLimpio = codFinal

                val nombreAnterior = snapshot.getString("nombre") ?: ""
                val empaqueAnterior = snapshot.getString("empaque") ?: ""
                val medidaAnterior = snapshot.getString("medidaConcentracion") ?: snapshot.getString("concentracion") ?: ""
                val contenidoAnterior = snapshot.getString("contenido") ?: ""
                val unidadAnterior = snapshot.getString("contenidoUnidad") ?: snapshot.getString("unidadBase") ?: ""
                val claveIdentidadAnterior = IdentidadProductoHelper.claveIdentidad(
                    nombreAnterior, empaqueAnterior, contenidoAnterior, unidadAnterior, medidaAnterior
                )
                val claveIdentidadNueva = IdentidadProductoHelper.claveIdentidad(
                    nombre, empFinal, cantVal, unidadVal, medidaConcentracion
                )

                val esGeneral = tipoProducto.trim().equals("GENERAL", ignoreCase = true)
                val principioActivoFinal = if (esGeneral) "" else principioActivo.trim()

                // BLOQUEO DE IDENTIDAD FÍSICA Y COMERCIAL CON STOCK O HISTORIAL
                val stockActual = (snapshot.get("stock") as? Number)?.toDouble() ?: (snapshot.get("totalStock") as? Number)?.toDouble() ?: 0.0
                val lotesRaw = snapshot.get("lotes") as? Map<*, *>
                val tuvoActividadDoc = snapshot.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD)
                val tieneActividad = tuvoActividadPrevia || ActividadProductoHelper.tieneActividad(tuvoActividadDoc, stockActual, lotesRaw)

                val principioActivoAnterior = snapshot.getString("principioActivo").orEmpty()
                if (tieneActividad && ActividadProductoHelper.cambiaIdentidadFisica(
                        claveIdentidadVieja = claveIdentidadAnterior,
                        claveIdentidadNueva = claveIdentidadNueva,
                        principioActivoViejo = principioActivoAnterior,
                        principioActivoNuevo = principioActivoFinal
                    )
                ) {
                    throw IllegalArgumentException(
                        "Este producto ya tiene movimientos, existencias o ventas: su identidad (nombre, principio, envase, contenido y unidad) no se puede cambiar porque la historia se interpreta con ella. Si es un producto distinto, crea una ficha nueva."
                    )
                }

                if (tieneActividad || stockActual > 0.001) {
                    val (_, unitAnterior) = CatalogoEmpaques.separarContenidoYUnidad(medidaAnterior)
                    val famAnterior = CatalogoEmpaques.detectarFamiliaFisica(empaqueAnterior, unitAnterior)
                    val famNueva = CatalogoEmpaques.detectarFamiliaFisica(empFinal, unidadVal)

                    if (famAnterior != famNueva) {
                        throw IllegalArgumentException(
                            "Este producto ya tiene stock ($stockActual und) o historial de movimientos. " +
                            "No se puede cambiar de familia (${famAnterior.etiqueta} → ${famNueva.etiqueta}). " +
                            "Agota el stock actual o crea una ficha nueva."
                        )
                    }
                }

                // INVARIANTE DEL FACTOR DE STOCK (misma regla que al guardar presentaciones):
                // ninguna presentación puede superar el contenido del envase. Si la edición
                // achica el contenido por debajo de una presentación existente, el factor de
                // conversión cambiaría de significado y el stock descontaría fracciones
                // fantasmas desde ese instante. Se bloquea con la verdad y el paso correcto.
                val contenidoNuevoInt = cantVal.replace(',', '.').toDoubleOrNull()?.toInt() ?: 0
                if (contenidoNuevoInt > 1) {
                    val principalIdTx = (snapshot.get("presentacionPrincipalId") as? String)?.takeIf { it.isNotBlank() } ?: productoId
                    val mayorOtraPresentacion = (snapshot.get("presentaciones") as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        ?.filter { (it["presentacionId"] as? String) != principalIdTx }
                        ?.maxOfOrNull { (it["cantidad"] as? Number)?.toInt() ?: 0 } ?: 0
                    if (mayorOtraPresentacion > contenidoNuevoInt) {
                        throw IllegalArgumentException(
                            "El contenido nuevo ($contenidoNuevoInt) queda por debajo de la presentación existente de $mayorOtraPresentacion unidades. " +
                                "Primero ajusta o elimina esa presentación en la pestaña Precios del producto, y luego edita el contenido."
                        )
                    }
                }

                // BLINDAJE ATÓMICO: si cambia la identidad, verifica que la nueva no tenga dueño dentro del candado
                if (claveIdentidadNueva != claveIdentidadAnterior) {
                    IdentidadProductoHelper.verificarIdentidadUnicidadEnTransaccion(
                        tx, db, clienteId, SessionManager.sucursalIdEfectiva, claveIdentidadNueva, productoId
                    )
                }
                if (codNuevoLimpio.isNotBlank() && codNuevoLimpio != codAnterior) {
                    CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codNuevoLimpio, productoId)
                }

                val requiereRecetaFinal = if (esGeneral) false else requiereReceta
                val esRefrigeradoFinal = if (esGeneral) false else esRefrigerado
                val clasificacionControlFinal = if (esGeneral) "VENTA_LIBRE" else if (requiereRecetaFinal) "CONTROLADO" else "VENTA_LIBRE"
                val temperaturaAlmacenamientoFinal = if (esRefrigeradoFinal) "REFRIGERACION" else "AMBIENTE"

                // Etiqueta buscadora coherente (misma que al nacer: nombre, principio activo, contenido, unidad, código)
                val nombreBuscadoEdit = nombre.trim().lowercase()
                val contenidoBuscadoEdit = cantVal.trim().lowercase()
                val unidadBuscadaEdit = unidadVal.trim().lowercase()
                val busquedaIndiceEdit = listOf(
                    nombreBuscadoEdit,
                    principioActivoFinal.lowercase(),
                    "$contenidoBuscadoEdit$unidadBuscadaEdit",
                    "$contenidoBuscadoEdit $unidadBuscadaEdit",
                    codNuevoLimpio.lowercase()
                ).filter { it.isNotBlank() }.joinToString(" ").replace(Regex("\\s+"), " ").trim()
                val busquedaTokensEdit = BusquedaTokensHelper.generarTokens(busquedaIndiceEdit)

                val updates = hashMapOf<String, Any>(
                    "nombre" to nombre.trim(),
                    "slug" to slugVal,
                    "principioActivo" to principioActivoFinal,
                    "tipoProducto" to if (esGeneral) "GENERAL" else "MEDICAMENTO",
                    "categoriaId" to catId,
                    "categoriaNombre" to catFinal,
                    "categoriaPrincipal" to catFinal,
                    "categoriasLista" to listOf(catFinal),
                    "etiquetas" to etiquetasList,
                    "proveedorId" to proveedorId.trim(),
                    "proveedorNombre" to proveedorNombre.trim(),
                    "proveedor" to proveedorNombre.trim(),
                    "proveedorBaseNombre" to proveedorNombre.trim(),
                    "empaque" to empFinal,
                    "contenido" to cantVal,
                    "contenidoUnidad" to unidadVal,
                    "concentracion" to medidaConcentracion.trim(),
                    "concentracionUnidad" to unidadVal,
                    "medidaConcentracion" to medidaConcentracion.trim(),
                    "unidadBase" to (if (unidadVal.isNotBlank()) unidadVal else empFinal),
                    "unidadVisualInventario" to empFinal,
                    "codigo" to codNuevoLimpio,
                    "codigoBarras" to codNuevoLimpio,
                    "tieneCodigoBarra" to codNuevoLimpio.isNotBlank(),
                    "requiereReceta" to requiereRecetaFinal,
                    "esRefrigerado" to esRefrigeradoFinal,
                    "temperaturaAlmacenamiento" to temperaturaAlmacenamientoFinal,
                    "clasificacionControl" to clasificacionControlFinal,
                    "permiteFraccionar" to permiteFraccionar,
                    "sugerenciasEnvase" to CatalogoEmpaques.obtenerEmpaquesCompatibles(empFinal, unidadVal),
                    "sugerenciasPerfil" to CatalogoEmpaques.obtenerUnidadesCompatibles(empFinal, unidadVal),
                    "busquedaIndice" to busquedaIndiceEdit,
                    "busquedaTokens" to busquedaTokensEdit,
                    "identidadClave" to claveIdentidadNueva,
                    "identidadFuzzy" to IdentidadProductoHelper.clavesFuzzy(nombre),
                    "identidadVersion" to 1,
                    "actualizadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "actualizadoPor" to actorUid
                )

                // Preservar código anterior como alias para que las etiquetas físicas sigan funcionando en caja
                if (codAnterior.isNotBlank() && codAnterior != codNuevoLimpio && !codigosSecundariosActuales.contains(codAnterior)) {
                    codigosSecundariosActuales.add(codAnterior)
                    updates["codigosSecundarios"] = codigosSecundariosActuales
                }

                // Sellar marca de actividad histórica en el documento si ya tuvo actividad
                if (tieneActividad) {
                    ActividadProductoHelper.aplicarMarcaActividad(updates)
                }

                // Si ya se habían impreso etiquetas físicas de este producto, marcar pendiente de reimpresión
                val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                        snapshot.getBoolean("etiquetasImpresasPreviamente") == true

                if (codAnterior.isNotBlank() && codNuevoLimpio.isNotBlank() && codAnterior != codNuevoLimpio && yaSeImprimieronEtiquetasAntes) {
                    updates["etiquetaPendienteReimpresion"] = true
                    updates["etiquetaPendienteDetalle"] = "Código actualizado a $codNuevoLimpio"
                }

                // SINCRONIZAR LA PRESENTACIÓN BASE con el nombre/código/envase nuevos.
                // La presentación base es la que coincide con presentacionPrincipalId
                // (o la primera si el producto es antiguo y no tiene la marca). Se conserva
                // su precioventa para no borrar el precio que fijó el usuario en caja.
                // Esto evita que el ticket y el Kardex queden con el nombre/código viejos.
                val principalId = (snapshot.get("presentacionPrincipalId") as? String)
                    ?.takeIf { it.isNotBlank() } ?: productoId
                val presRawList = (snapshot.get("presentaciones") as? List<*>) ?: emptyList<Any>()
                val presentacionesFinal: List<Map<String, Any>> = if (presRawList.isEmpty()) {
                    listOf(
                        mapOf(
                            "presentacionId" to productoId,
                            "nombre" to nombre.trim(),
                            "empaque" to empFinal,
                            "cantidad" to (cantVal.replace(',', '.').toDoubleOrNull()?.toInt() ?: cantVal.toIntOrNull() ?: 1).coerceAtLeast(1),
                            "unidadMedida" to unidadVal.ifBlank { empFinal },
                            "codigoBarras" to codNuevoLimpio,
                            "precioventa" to 0.0
                        )
                    )
                } else {
                    presRawList.filterIsInstance<Map<*, *>>().map { raw ->
                        @Suppress("UNCHECKED_CAST")
                        val mutable = (raw as Map<String, Any>).toMutableMap()
                        if (mutable["presentacionId"] == principalId) {
                            mutable["nombre"] = nombre.trim()
                            mutable["empaque"] = empFinal
                            mutable["cantidad"] = (cantVal.replace(',', '.').toDoubleOrNull()?.toInt() ?: cantVal.toIntOrNull() ?: 1).coerceAtLeast(1)
                            mutable["unidadMedida"] = unidadVal.ifBlank { empFinal }
                            // Regla de identidad física: el código viejo de la presentación
                            // base queda como alias (sus etiquetas impresas siguen cobrando
                            // esta presentación al precio actual).
                            if (codAnterior.isNotBlank() && codAnterior != codNuevoLimpio) {
                                val anteriores = (mutable["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                mutable["codigosAnteriores"] = (anteriores + codAnterior)
                                    .map { CodigoBarraHelper.limpiar(it) }
                                    .filter { it.isNotBlank() && it != codNuevoLimpio }
                                    .distinct()
                            }
                            mutable["codigoBarras"] = codNuevoLimpio
                        }
                        mutable
                    }
                }
                updates["presentacionPrincipalId"] = principalId
                updates["presentaciones"] = presentacionesFinal

                // Códigos de presentaciones: conservar y mantener índice único, sin huérfanos.
                val presentacionesPreviasEdit = (snapshot.get("presentaciones") as? List<*>) ?: emptyList<Any?>()
                val codigosPreviosPresentaciones = presentacionesPreviasEdit.mapNotNull { item ->
                    (item as? Map<*, *>)?.get("codigoBarras") as? String
                }.map { CodigoBarraHelper.limpiar(it) }.filter { it.isNotBlank() }.toSet()
                val codigosNuevosPresentaciones = presentacionesFinal.mapNotNull { item ->
                    item["codigoBarras"] as? String
                }.map { CodigoBarraHelper.limpiar(it) }.filter { it.isNotBlank() }.toSet()

                for (codigo in codigosNuevosPresentaciones) {
                    CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codigo, productoId)
                }

                // Ninguna presentación puede quedar con el MISMO código final que otra
                // (el que se imprime): la pistola cobraría siempre la primera. Se verifica
                // con la regla única, sobre el estado final que va a quedar guardado.
                val codigoBaseEditado = CodigoBarraHelper.limpiar(codNuevoLimpio)
                val conflictoCodigos = com.app.administradorfarmadon.configuracion.preferencias_sistema
                    .impresion.logica.CodigoEtiquetaRegla.conflictoDeUnicidad(
                        baseCodigo = codigoBaseEditado,
                        presentaciones = presentacionesFinal.map { datos ->
                            com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto(
                                presentacionId = (datos["presentacionId"] as? String).orEmpty(),
                                nombre = (datos["nombre"] as? String).orEmpty(),
                                empaque = (datos["empaque"] as? String).orEmpty(),
                                cantidad = (datos["cantidad"] as? Number)?.toInt() ?: 0,
                                unidadMedida = (datos["unidadMedida"] as? String).orEmpty(),
                                precioventa = (datos["precioventa"] as? Number)?.toDouble() ?: 0.0,
                                codigoBarras = (datos["codigoBarras"] as? String).orEmpty()
                            )
                        },
                        exigirCodigo = false
                    )
                if (conflictoCodigos != null) {
                    throw IllegalArgumentException(conflictoCodigos)
                }

                tx.update(docRef, updates)

                // Regla de identidad física: ningún índice de código se borra mientras
                // el producto viva. Los códigos que ya no son actuales quedan apuntando
                // a este producto para que las etiquetas físicas viejas nunca queden mudas.
                codigosNuevosPresentaciones.forEach { codigo ->
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codigo, productoId, nombre.trim())
                }

                // Mantener índice atómico de identidad sincronizado (gemelos jamás).
                // Libera la clave vieja si cambió y registra la nueva (crea aunque
                // el producto sea viejo y no tuviera índice).
                IdentidadProductoHelper.actualizarIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, SessionManager.sucursalIdEfectiva,
                    claveIdentidadAnterior, claveIdentidadNueva, productoId, nombre.trim()
                )

                // Mantener índice atómico de códigos sincronizado.
                // Regla de identidad física: el índice del código anterior NUNCA se borra
                // mientras el producto viva (las etiquetas físicas viejas lo necesitan).
                if (codNuevoLimpio.isNotBlank() && codNuevoLimpio != codAnterior) {
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codNuevoLimpio, productoId, nombre.trim())
                } else if (codNuevoLimpio.isNotBlank() && codAnterior.isBlank()) {
                    // Producto que no tenía código y ahora sí → crear índice
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codNuevoLimpio, productoId, nombre.trim())
                }

                // Registro atómico de auditoría
                val auditRef = FarmadonPaths.auditoria(db, clienteId, SessionManager.sucursalIdEfectiva).document()

                tx.set(
                    auditRef,
                    hashMapOf(
                        "evento" to "EDICION_PRODUCTO",
                        "productoId" to productoId,
                        "productoNombre" to nombre.trim(),
                        "tipoProducto" to tipoProducto,
                        "categoriaNombre" to catFinal,
                        "actorUid" to actorUid,
                        "actorEmail" to actorEmail,
                        "fecha" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: IdentidadParecidaException) {
            // Aviso, no error: la persona confirma si es un producto distinto.
            Result.failure(e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando edición de producto: ${e.message}", e)
            Result.failure(e)
        }
    }
}
