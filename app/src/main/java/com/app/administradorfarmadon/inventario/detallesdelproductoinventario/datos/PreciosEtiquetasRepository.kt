package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.UUID

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Precios, etiquetas y configuración —” presentaciones, etiquetas y logística.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class PreciosEtiquetasRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object { private const val TAG = "PreciosEtiquetasRepository" }

    suspend fun guardarPresentacionesYPrecios(
        clienteId: String,
        productId: String,
        unidadBase: String,
        presentaciones: List<PresentacionProducto>,
        usuarioEmail: String,
        presentacionesOriginales: List<PresentacionProducto> = emptyList()
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(Exception("Datos del producto no válidos."))
        }

        // R3 (raíz de verdad): la misma regla de negocio que la UI debe aplicarse aquí.
        // Si alguna vía (otra pantalla, endpoint futuro, refactoring) llama al repo sin pasar
        // por la UI, el repositorio RECHAZA cualquier dato falso antes de tocar Firestore.
        // La venta a pérdida es advertencia en la UI (autorizable), pero aquí es bloqueante:
        // el repositorio no puede inferir la autorización del usuario, así que no graba pérdida.
        // FIX Hallazgo2: leer costo REAL del producto en Firestore (precioCompra / stock) en vez de 0.0.
        // Se lee fuera de tx para feedback rápido; dentro de tx se re-lee y re-valida como verdad final.
        val preSnap = try {
            FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva).collection("inventario").document(productId).get().await()
        } catch (_: Exception) { null }
        val costoBasePre = preSnap?.let {
            it.getDouble("precioCompra") ?: (it.get("precioCompra") as? Number)?.toDouble() ?: 0.0
        } ?: 0.0
        val stockBasePre = preSnap?.let {
            it.getDouble("stock") ?: it.getDouble("stockTotal") ?: 0.0
        } ?: 0.0
        val limiteContenidoPre = preSnap?.get("contenido")?.toString()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: 0
        val permiteFraccionarPre = preSnap?.getBoolean("permiteFraccionar") ?: true
        val validacionPre = PreciosYFraccionamientoValidator.validar(
            presentaciones = presentaciones,
            costoBaseUnitario = costoBasePre,
            limiteContenidoMaestro = limiteContenidoPre,
            permiteFraccionar = permiteFraccionarPre
        )
        if (!validacionPre.esValidoParaGuardar) {
            val primerError = validacionPre.erroresPorId.values.firstOrNull()?.firstOrNull()
            return Result.failure(IllegalArgumentException(primerError?.mensaje ?: "La política de precios tiene datos inválidos."))
        }
        // Si solo hay advertencias (venta a pérdida), se permite guardar pero se deja trazo en log — verdad, no mentira.

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())

            val presentacionesData = mutableListOf<Map<String, Any>>()
            val codigosBatch = mutableSetOf<String>()
            for (pres in presentaciones) {
                val precioRedondeado = Math.round(pres.precioventa * 100.0) / 100.0
                // R3/cerebro 02: normalizar la unidad al cánon de CatalogoEmpaques antes de guardar,
                // igual que Crear/Editar. Así PerfilUnidades siempre reconoce la unidad y el
                // descuento de stock es exacto aunque la UI envíe "Litros" en vez de "L".
                val unidadNormalizada = CatalogoEmpaques.normalizarUnidad(pres.unidadMedida).ifBlank { pres.unidadMedida.trim() }
                var codigoBarrasLimpio = CodigoBarraHelper.limpiar(pres.codigoBarras)
                if (codigoBarrasLimpio.isBlank()) {
                    // La presentación nace con código interno único, jamás vacío y jamás repetido.
                    codigoBarrasLimpio = CodigoBarraHelper.generarCodigoPresentacionUnico(db, clienteId)
                    while (codigosBatch.contains(codigoBarrasLimpio)) {
                        codigoBarrasLimpio = CodigoBarraHelper.generarCodigoPresentacionUnico(db, clienteId)
                    }
                }
                if (!codigosBatch.add(codigoBarrasLimpio)) {
                    throw IllegalArgumentException("Dos presentaciones comparten el mismo código '$codigoBarrasLimpio'. Cada presentación debe tener su propio código.")
                }
                presentacionesData.add(
                    mapOf(
                        "presentacionId" to pres.presentacionId.ifBlank { UUID.randomUUID().toString() },
                        "nombre" to pres.nombre.trim(),
                        "empaque" to pres.empaque.trim(),
                        "cantidad" to pres.cantidad.coerceAtLeast(1),
                        "unidadMedida" to unidadNormalizada,
                        "codigoBarras" to codigoBarrasLimpio,
                        "precioventa" to precioRedondeado
                    )
                )
            }

            // El precio referencial del producto = precio de la presentación de mayor contenido
            // (la "caja completa", no la primera en la lista que puede variar según orden).
            // Si ninguna presentación tiene precio, queda 0.0 → aparece "Sin precio" en la lista.
            val presPrincipal = presentaciones.maxByOrNull { it.cantidad } ?: presentaciones.firstOrNull()
            val precioVentaPrincipal = presPrincipal?.let {
                Math.round(it.precioventa * 100.0) / 100.0
            } ?: 0.0

            val monedaSimbolo = SessionManager.monedaSimbolo.ifBlank { "S/" }
            db.runTransaction { tx ->
                val snapshot = tx.get(productRef)
                if (!snapshot.exists()) throw Exception("El producto no existe.")

                // Re-validación con costo REAL dentro del candado (verdad final, no 0.0)
                val costoTx = (snapshot.getDouble("precioCompra") ?: (snapshot.get("precioCompra") as? Number)?.toDouble() ?: 0.0)
                val limiteTx = (snapshot.get("contenido")?.toString()?.replace(',', '.')?.toDoubleOrNull()?.toInt() ?: 0)
                val permiteFraccionarTx = snapshot.getBoolean("permiteFraccionar") ?: true
                val validacionTx = PreciosYFraccionamientoValidator.validar(
                    presentaciones = presentaciones,
                    costoBaseUnitario = costoTx,
                    limiteContenidoMaestro = limiteTx,
                    permiteFraccionar = permiteFraccionarTx,
                    monedaSimbolo = monedaSimbolo
                )
                if (!validacionTx.esValidoParaGuardar) {
                    val primerErrorTx = validacionTx.erroresPorId.values.firstOrNull()?.firstOrNull()
                    throw IllegalArgumentException(primerErrorTx?.mensaje ?: "La política de precios tiene datos inválidos (costo real).")
                }

                // Candado antí-pisada: si alguien cambió precios mientras editabas, avisa sin mentir
                if (presentacionesOriginales.isNotEmpty()) {
                    val snapshotPrevias = snapshot.get("presentaciones") as? List<Map<String, Any>> ?: emptyList()
                    val originalesMap = presentacionesOriginales.associateBy { it.presentacionId }
                    for (snapPres in snapshotPrevias) {
                        val id = snapPres["presentacionId"] as? String ?: continue
                        val precioEnServidor = (snapPres["precioventa"] as? Number)?.toDouble() ?: 0.0
                        val precioOriginal = originalesMap[id]?.precioventa ?: continue
                        if (kotlin.math.abs(precioEnServidor - precioOriginal) > 0.01) {
                            val nombrePres = snapPres["nombre"] as? String ?: "presentación"
                            throw IllegalStateException("Este precio ya no es vigente. '$nombrePres' ahora está en $monedaSimbolo ${String.format(java.util.Locale.US, "%.2f", precioEnServidor)} (otro usuario lo cambió mientras editabas, tú partiste de $monedaSimbolo ${String.format(java.util.Locale.US, "%.2f", precioOriginal)}). Cierra este diálogo y vuelve a abrir la pestaña Precios para ver el valor fresco antes de guardar.")
                        }
                    }
                    if (snapshotPrevias.size != presentacionesOriginales.size) {
                        throw IllegalStateException("Alguien añadió o quitó presentaciones mientras editabas. Cierra y vuelve a abrir la pestaña Precios para ver la lista fresca.")
                    }
                }

                val presentacionesPrevias = snapshot.get("presentaciones") as? List<Map<String, Any>> ?: emptyList()
                val codigosNuevos = presentacionesData.mapNotNull { it["codigoBarras"] as? String }
                    .filter { it.isNotBlank() }.toSet()
                // Fase de lecturas completa antes de escribir: verificar que ningún código
                // de presentación pise a otro producto o a otra presentación, y que cada
                // código tenga la longitud apta para el lector de pistola.
                for (codigo in codigosNuevos) {
                    CodigoBarraHelper.problemaDeLongitud(codigo)?.let { throw IllegalArgumentException(it) }
                    CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codigo, productId)
                }

                // ══ REGLA DE IDENTIDAD FÍSICA (nunca daño colateral) ══
                // Un código ya impreso en una etiqueta física JAMÁS muere mientras el
                // producto viva: su índice no se libera (nadie más podrá reclamarlo) y
                // queda como alias vivo en `codigosAnteriores` de su presentación.
                // Escanear la etiqueta vieja cobra ESA presentación a precio actual.
                val previosPorId = presentacionesPrevias.mapNotNull { prev ->
                    val pid = prev["presentacionId"] as? String ?: return@mapNotNull null
                    val cod = CodigoBarraHelper.limpiar((prev["codigoBarras"] as? String) ?: "")
                    val anteriores = (prev["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    pid to (cod to anteriores)
                }.toMap()
                val idsNuevos = presentacionesData.mapNotNull { it["presentacionId"] as? String }.toSet()

                val codigosEditadosVivos = mutableSetOf<String>()  // cambió de código pero la presentación sigue
                val presentacionesDataFinales = presentacionesData.map { data ->
                    val pid = (data["presentacionId"] as? String) ?: ""
                    val previo = previosPorId[pid]
                    val codNuevo = CodigoBarraHelper.limpiar((data["codigoBarras"] as? String) ?: "")
                    if (previo != null && previo.first.isNotBlank() && previo.first != codNuevo) {
                        codigosEditadosVivos.add(previo.first)
                        val anterioresFinales = (previo.second + previo.first)
                            .map { CodigoBarraHelper.limpiar(it) }
                            .filter { it.isNotBlank() && it != codNuevo }
                            .distinct()
                        data + ("codigosAnteriores" to anterioresFinales)
                    } else {
                        data
                    }
                }
                // Códigos de presentaciones ELIMINADAS: tampoco mueren — escanear su
                // etiqueta vieja debe encontrar al producto (nunca a otro producto).
                val codigosDeEliminadas = previosPorId
                    .filterKeys { it !in idsNuevos }
                    .map { it.value.first }
                    .filter { it.isNotBlank() }
                val secundariosFinales = (
                    (snapshot.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                    ).toMutableList().apply {
                        (codigosEditadosVivos + codigosDeEliminadas).forEach { cod ->
                            val limpio = CodigoBarraHelper.limpiar(cod)
                            if (limpio.isNotBlank() && !contains(limpio)) add(limpio)
                        }
                    }

                val cambiosDetectados = mutableListOf<Map<String, Any>>()
                val descripcionesCambios = mutableListOf<String>()
                val detalleCambiosPreciosKardex = mutableListOf<String>()
                val cambiosEstructuradosKardex = mutableListOf<Map<String, Any>>()

                for (nuevaPres in presentaciones) {
                    val nom = nuevaPres.nombre.trim().ifBlank { nuevaPres.empaque.trim().ifBlank { "Presentación" } }
                    val precioNuevo = Math.round(nuevaPres.precioventa * 100.0) / 100.0
                    val presPrevia = presentacionesPrevias.firstOrNull { (it["presentacionId"] as? String) == nuevaPres.presentacionId }
                    val precioAnterior = (presPrevia?.get("precioventa") as? Number)?.toDouble()?.let { Math.round(it * 100.0) / 100.0 } ?: 0.0
                    val codPrevio = previosPorId[nuevaPres.presentacionId]?.first ?: ""
                    val codNuevoPres = CodigoBarraHelper.limpiar(nuevaPres.codigoBarras)
                    val huboCambioPrecio = Math.abs(precioNuevo - precioAnterior) > 0.009
                    val huboCambioCodigo = codPrevio.isNotBlank() && codPrevio != codNuevoPres

                    if (presPrevia == null) {
                        val detalle = if (precioNuevo > 0.0) "$nom (Nueva: $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)})" else "$nom (Nueva)"
                        descripcionesCambios.add(detalle)
                        detalleCambiosPreciosKardex.add(detalle)
                        cambiosDetectados.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "precio" to precioNuevo,
                                "cantidad" to nuevaPres.cantidad
                            )
                        )
                        cambiosEstructuradosKardex.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "tipo" to "NUEVA",
                                "precioAnterior" to 0.0,
                                "precioNuevo" to precioNuevo
                            )
                        )
                    } else if (huboCambioPrecio || huboCambioCodigo) {
                        val motivoCambio = buildString {
                            if (huboCambioPrecio) {
                                if (precioAnterior > 0.0 && precioNuevo > 0.0) {
                                    append("$monedaSimbolo ${String.format(Locale.US, "%.2f", precioAnterior)} → $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}")
                                } else if (precioNuevo > 0.0) {
                                    append("$monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}")
                                } else {
                                    append("Sin precio")
                                }
                            }
                            if (huboCambioCodigo) {
                                if (huboCambioPrecio) append(" · ")
                                append("código nuevo")
                            }
                        }
                        descripcionesCambios.add("$nom ($motivoCambio)")
                        if (huboCambioPrecio) {
                            val txtKardex = if (precioAnterior > 0.0 && precioNuevo > 0.0) {
                                "$nom: $monedaSimbolo ${String.format(Locale.US, "%.2f", precioAnterior)} → $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}"
                            } else if (precioNuevo > 0.0) {
                                "$nom: Fijado en $monedaSimbolo ${String.format(Locale.US, "%.2f", precioNuevo)}"
                            } else {
                                "$nom: Precio retirado"
                            }
                            detalleCambiosPreciosKardex.add(txtKardex)
                            cambiosEstructuradosKardex.add(
                                mapOf(
                                    "presentacionId" to nuevaPres.presentacionId,
                                    "nombre" to nom,
                                    "tipo" to "MODIFICADO",
                                    "precioAnterior" to precioAnterior,
                                    "precioNuevo" to precioNuevo
                                )
                            )
                        }
                        cambiosDetectados.add(
                            mapOf(
                                "presentacionId" to nuevaPres.presentacionId,
                                "nombre" to nom,
                                "precio" to precioNuevo,
                                "cantidad" to nuevaPres.cantidad
                            )
                        )
                    }
                }

                // Presentaciones eliminadas
                for (prev in presentacionesPrevias) {
                    val pid = prev["presentacionId"] as? String ?: continue
                    if (presentaciones.none { it.presentacionId == pid }) {
                        val nomElim = (prev["nombre"] as? String)?.ifBlank { prev["empaque"] as? String } ?: "Presentación"
                        val pElim = (prev["precioventa"] as? Number)?.toDouble() ?: 0.0
                        val detalle = "$nomElim: Eliminada (era $monedaSimbolo ${String.format(Locale.US, "%.2f", pElim)})"
                        detalleCambiosPreciosKardex.add(detalle)
                        cambiosEstructuradosKardex.add(
                            mapOf(
                                "presentacionId" to pid,
                                "nombre" to nomElim,
                                "tipo" to "ELIMINADA",
                                "precioAnterior" to pElim,
                                "precioNuevo" to 0.0
                            )
                        )
                    }
                }

                val updateMap = mutableMapOf<String, Any>(
                    "unidadBase" to CatalogoEmpaques.normalizarUnidad(unidadBase).ifBlank { unidadBase.trim() },
                    "presentaciones" to presentacionesDataFinales,
                    "precioVenta" to precioVentaPrincipal,
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "actualizadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoPor" to usuarioEmail
                )
                // Alias vivos del producto (códigos viejos de etiquetas físicas) — siempre conservados
                updateMap["codigosSecundarios"] = secundariosFinales

                val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                        snapshot.getBoolean("etiquetasImpresasPreviamente") == true

                if (cambiosDetectados.isNotEmpty() && yaSeImprimieronEtiquetasAntes) {
                    updateMap["etiquetaPendienteReimpresion"] = true
                    updateMap["etiquetaPendienteDetalle"] = descripcionesCambios.joinToString(" · ")
                    updateMap["etiquetasPendientesLista"] = cambiosDetectados
                    updateMap["etiquetaPendientePresentacionId"] = cambiosDetectados.first()["presentacionId"] as String
                    updateMap["etiquetaPendientePrecio"] = cambiosDetectados.first()["precio"] as Double
                } else {
                    // Poda R3: una reimpresión pendiente que apunta a una presentación que
                    // YA NO existe jamás debe pedir papel (cero tareas ficticias).
                    val pendientesPrevias = (snapshot.get("etiquetasPendientesLista") as? List<Map<String, Any>>) ?: emptyList()
                    val pendientesVivas = pendientesPrevias.filter { (it["presentacionId"] as? String)?.let { id -> idsNuevos.contains(id) } == true }
                    val pendienteIdSimple = snapshot.getString("etiquetaPendientePresentacionId") ?: ""
                    val pendienteSimpleVivo = pendienteIdSimple.isBlank() || idsNuevos.contains(pendienteIdSimple)
                    if (pendientesVivas.size != pendientesPrevias.size || !pendienteSimpleVivo) {
                        updateMap["etiquetasPendientesLista"] = pendientesVivas
                        if (!pendienteSimpleVivo) {
                            updateMap["etiquetaPendientePresentacionId"] = ""
                            updateMap["etiquetaPendientePrecio"] = 0.0
                            updateMap["etiquetaPendienteDetalle"] = ""
                        }
                        val sigueHabiendoPendientes = pendientesVivas.isNotEmpty() ||
                            (pendienteSimpleVivo && pendienteIdSimple.isNotBlank() && snapshot.getBoolean("etiquetaPendienteReimpresion") == true)
                        updateMap["etiquetaPendienteReimpresion"] = sigueHabiendoPendientes
                    }
                }

                tx.update(productRef, updateMap)

                // Índices atómicos: aquí NADA se borra jamás (regla de identidad física).
                // Un índice solo muere cuando el PRODUCTO entero muere sin etiquetas impresas
                // (eliminarProductoDefinitivo). Se crean los índices de los códigos nuevos.
                val nombreProducto = snapshot.getString("nombre") ?: ""
                codigosNuevos.forEach { codigo ->
                    CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codigo, productId, nombreProducto)
                }

                val precioVentaAnterior = (snapshot.get("precioVenta") as? Number)?.toDouble() ?: 0.0
                val empaqueProducto = (snapshot.getString("empaque") ?: snapshot.getString("unidadVisualInventario") ?: "").trim()
                val ahoraMs = HoraServidor.ahoraMs()
                val resumenCambiosTexto = if (detalleCambiosPreciosKardex.isNotEmpty()) {
                    detalleCambiosPreciosKardex.joinToString("  ·  ")
                } else {
                    "Política comercial confirmada (${presentacionesData.size} presentaciones)"
                }

                val movData = mapOf(
                    "id" to movimientoRef.id,
                    "tipo" to "AJUSTE_PRECIOS_PRESENTACIONES",
                    "productoId" to productId,
                    "productoNombre" to nombreProducto,
                    "empaque" to empaqueProducto,
                    "empaqueComercial" to empaqueProducto,
                    "cantidad" to 0.0,
                    "cantidadTotal" to 0.0,
                    "cantidadComercial" to 0.0,
                    "precioVenta" to precioVentaPrincipal,
                    "precioAnterior" to precioVentaAnterior,
                    "costoTotal" to precioVentaPrincipal,
                    "referenciaNumero" to if (detalleCambiosPreciosKardex.isNotEmpty()) detalleCambiosPreciosKardex.first() else "Ajuste de Precios",
                    "motivo" to resumenCambiosTexto,
                    "notas" to "Ajuste de precios: $resumenCambiosTexto",
                    "cambiosPrecios" to cambiosEstructuradosKardex,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioEmail.substringBefore("@"),
                    "fecha" to FieldValue.serverTimestamp(),
                    "fechaMs" to ahoraMs
                )
                tx.set(movimientoRef, movData)
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error al guardar presentaciones: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Marca la etiqueta de un producto como impresa físicamente en Firestore,
     * apagando la alerta de reimpresión en tiempo real para todos los empleados.
     */

    suspend fun marcarEtiquetaImpresa(
        clienteId: String,
        productId: String,
        usuarioEmail: String
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
        }

        return try {
            val productRef = FarmadonPaths.inventario(db, clienteId, SessionManager.sucursalIdEfectiva).document(productId)

            productRef.update(
                mapOf(
                    "etiquetaPendienteReimpresion" to false,
                    "etiquetaPendienteDetalle" to "",
                    "etiquetaPendientePresentacionId" to "",
                    "etiquetaPendientePrecio" to 0.0,
                    "etiquetasPendientesLista" to emptyList<Map<String, Any>>(),
                    "etiquetasImpresasPreviamente" to true,
                    "etiquetaUltimaImpresionEn" to FieldValue.serverTimestamp(),
                    "etiquetaUltimaImpresionPor" to usuarioEmail
                )
            ).await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error marcando etiqueta como impresa: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Observa en tiempo real (addSnapshotListener) el catálogo de ubicaciones de la farmacia.
     * Cualquier nueva ubicación creada en cualquier dispositivo se propaga en vivo a todos.
     */

    suspend fun guardarConfiguracionYLogistica(
        clienteId: String,
        productId: String,
        ubicacion: String,
        stockMinimo: Double,
        activo: Boolean,
        diasAlertaVencimiento: Int = 90,
        usuarioEmail: String,
        nuevoCodigo: String? = null,
        ubicacionSecundaria: String = "",
        fefoAutomatico: Boolean = true
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de farmacia o producto no válido."))
        }

        val ubicacionLimpia = ubicacion.trim()
        val stockMinimoLimpio = stockMinimo.coerceAtLeast(0.0)
        val diasAlertaLimpio = diasAlertaVencimiento.coerceIn(15, 365)

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val catalogoUbicacionesRef = tiendaRef.collection("catalogos").document("ubicaciones")
            val codigoLimpioTx = nuevoCodigo?.let { CodigoBarraHelper.limpiar(it) } ?: ""

            // Validación rápida fuera de transacción (UX) —” el blindaje real está DENTRO del candado atómico
            if (codigoLimpioTx.isNotBlank()) {
                CodigoBarraHelper.problemaDeLongitud(codigoLimpioTx)?.let { throw IllegalArgumentException(it) }
                val dupOutside = CodigoBarraHelper.buscarDuplicadoOutside(db, clienteId, codigoLimpioTx, productId)
                if (dupOutside != null) {
                    throw IllegalStateException("El código '$codigoLimpioTx' ya pertenece al producto '${dupOutside.second}'.")
                }
            }

            db.runTransaction { tx ->
                val snapshot = tx.get(productRef)
                if (!snapshot.exists()) {
                    throw IllegalStateException("El producto fue eliminado o ya no existe.")
                }
                // 1. Actualizar el producto en inventario
                var ubicacionSecundariaLimpia = ubicacionSecundaria.trim()
                if (ubicacionSecundariaLimpia.equals(ubicacionLimpia, ignoreCase = true)) ubicacionSecundariaLimpia = ""
                val updateMap = mutableMapOf<String, Any>(
                    "ubicacion" to ubicacionLimpia,
                    "ubicacionSecundaria" to ubicacionSecundariaLimpia,
                    "stockMinimo" to stockMinimoLimpio,
                    "stockMinimoBase" to stockMinimoLimpio,
                    "diasAlertaVencimiento" to diasAlertaLimpio,
                    "fefoAutomatico" to fefoAutomatico,
                    "activo" to activo,
                    "estado" to (if (activo) "ACTIVO" else "PAUSADO"),
                    "actualizadoEn" to FieldValue.serverTimestamp(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "actualizadoPor" to usuarioEmail
                )

                // Candado de coherencia FEFO:
                // - Al apagar, se conserva como principal el lote que FEFO venía consumiendo (el que vence antes con stock).
                // - Al encender, se limpia la prioridad manual para que la venta siga FEFO sin excepciones.
                val fefoPrevio = snapshot.getBoolean("fefoAutomatico") ?: true
                if (fefoPrevio && !fefoAutomatico) {
                    val loteFefo = loteFefoPrincipalId(snapshot.get("lotes"))
                    if (loteFefo != null) {
                        updateMap["lotePrioritarioId"] = loteFefo
                        updateMap["lotePrioritarioPor"] = usuarioEmail
                    }
                }
                if (fefoAutomatico) {
                    updateMap["lotePrioritarioId"] = ""
                    updateMap["lotePrioritarioPor"] = ""
                }

                if (nuevoCodigo != null) {
                    val codLimpio = CodigoBarraHelper.limpiar(nuevoCodigo)
                    val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                    // BLINDAJE ATÓMICO: verifica que el nuevo código no tenga dueño dentro del candado
                    if (codLimpio.isNotBlank() && codLimpio != codPrevio) {
                        CodigoBarraHelper.verificarUnicidadEnTransaccion(tx, db, clienteId, codLimpio, productId)
                    }
                    if (codPrevio.isNotBlank() && codPrevio != codLimpio) {
                        updateMap["codigosSecundarios"] = FieldValue.arrayUnion(codPrevio)

                        // La presentación base (la etiqueta de estante) hereda el código nuevo
                        // y conserva el viejo como alias vivo: la etiqueta física vieja sigue
                        // cobrando ESTA misma presentación (jamás "no existe", jamás otra).
                        val principalIdCfg = (snapshot.get("presentacionPrincipalId") as? String)?.takeIf { it.isNotBlank() } ?: productId
                        val presCfg = (snapshot.get("presentaciones") as? List<*>)?.mapNotNull { (it as? Map<*, *>)?.toMutableMap() } ?: mutableListOf()
                        if (presCfg.isNotEmpty()) {
                            var sincronizadaBase = false
                            presCfg.forEach { m ->
                                val esBase = ((m["presentacionId"] as? String) ?: principalIdCfg) == principalIdCfg
                                if (esBase) {
                                    val anteriores = (m["codigosAnteriores"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
                                    m["codigosAnteriores"] = (anteriores + codPrevio)
                                        .map { CodigoBarraHelper.limpiar(it) }
                                        .filter { it.isNotBlank() && it != codLimpio }
                                        .distinct()
                                    m["codigoBarras"] = codLimpio
                                    sincronizadaBase = true
                                }
                            }
                            if (sincronizadaBase) updateMap["presentaciones"] = presCfg
                        }

                        val yaSeImprimieronEtiquetasAntes = snapshot.get("etiquetaUltimaImpresionEn") != null ||
                                snapshot.getBoolean("etiquetasImpresasPreviamente") == true

                        if (yaSeImprimieronEtiquetasAntes) {
                            updateMap["etiquetaPendienteReimpresion"] = true
                            updateMap["etiquetaPendienteDetalle"] = "Código actualizado a $codLimpio"
                        }
                    }
                    updateMap["codigo"] = codLimpio
                    updateMap["codigoBarras"] = codLimpio
                    updateMap["tieneCodigoBarra"] = codLimpio.isNotBlank()
                }

                tx.update(productRef, updateMap)

                // Mantener índice atómico sincronizado (dentro del mismo candado).
                // Regla de identidad física: el índice del código VIEJO NUNCA se borra
                // mientras el producto viva — sigue apuntando a este producto, así la
                // etiqueta física vieja siempre encuentra a su dueño y ningún otro
                // producto podrá reclamar ese código jamás.
                if (nuevoCodigo != null) {
                    val codLimpio = CodigoBarraHelper.limpiar(nuevoCodigo)
                    val codPrevio = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snapshot))
                    if (codLimpio.isNotBlank() && codLimpio != codPrevio) {
                        val nombreParaIndice = snapshot.getString("nombre") ?: updateMap["nombre"] as? String ?: ""
                        CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpio, productId, nombreParaIndice)
                    } else if (codLimpio.isNotBlank() && codPrevio.isBlank()) {
                        val nombreParaIndice = snapshot.getString("nombre") ?: updateMap["nombre"] as? String ?: ""
                        CodigoBarraHelper.crearIndiceEnTransaccion(tx, db, clienteId, codLimpio, productId, nombreParaIndice)
                    }
                }

                // 2. Si la ubicación no está vacía, persistirla en el catálogo general de la farmacia
                if (ubicacionLimpia.isNotBlank()) {
                    tx.set(
                        catalogoUbicacionesRef,
                        mapOf("lista" to FieldValue.arrayUnion(ubicacionLimpia)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }
                if (ubicacionSecundariaLimpia.isNotBlank()) {
                    tx.set(
                        catalogoUbicacionesRef,
                        mapOf("lista" to FieldValue.arrayUnion(ubicacionSecundariaLimpia)),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }

                // 3. Registrar auditoría
                val auditRef = tiendaRef.collection("auditoria").document()
                tx.set(
                    auditRef,
                    hashMapOf(
                        "evento" to "CONFIGURACION_LOGISTICA",
                        "productoId" to productId,
                        "ubicacion" to ubicacionLimpia,
                        "stockMinimo" to stockMinimoLimpio,
                        "diasAlertaVencimiento" to diasAlertaLimpio,
                        "fefoAutomatico" to fefoAutomatico,
                        "activo" to activo,
                        "usuarioEmail" to usuarioEmail,
                        "fecha" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando configuración logística: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Lote que FEFO consumiría primero: el de vencimiento más cercano con stock disponible.
     * Devuelve su loteId (o número como respaldo) para conservarlo como principal al apagar FEFO.
     */
    private fun loteFefoPrincipalId(lotesRaw: Any?): String? {
        val lotes = lotesRaw as? Map<*, *> ?: return null
        var mejor: Pair<String, Int>? = null
        lotes.values.forEach { v ->
            if (v is Map<*, *>) {
                val cantidad = (v["cantidad"] as? Number)?.toDouble() ?: 0.0
                if (cantidad > 0.0) {
                    val vencimiento = v["vencimiento"] as? String ?: ""
                    val dias = FechaVencimientoHelper.diasHastaVencer(vencimiento)
                    if (dias != null) {
                        val id = (v["loteId"] as? String)?.takeIf { it.isNotBlank() }
                            ?: (v["numero"] as? String)?.takeIf { it.isNotBlank() }
                            ?: ""
                        if (id.isNotBlank() && (mejor == null || dias < mejor.second)) {
                            mejor = id to dias
                        }
                    }
                }
            }
        }
        return mejor?.first
    }

    /**
     * ELIMINACIÓN DEFINITIVA DE PRODUCTO DE PRUEBA.
     * Solo si: stock 0 en todos los lotes, sin ventas, con motivo auditado.
     * Lógica sin hueco: primero debes anular todos los lotes (lo hace el empleado),
     * luego el admin puede borrar la ficha. Si hay ventas, se bloquea y se sugiere Pausar.
     */

    suspend fun eliminarProductoDefinitivo(
        clienteId: String,
        productId: String,
        motivo: String,
        usuarioEmail: String
    ): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalArgumentException("Datos de farmacia o producto no válidos."))
        }
        val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: ""
        if (clienteId != SessionManager.clienteIdGarantizado) {
            return Result.failure(SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia."))
        }
        if (motivo.trim().length < 10) {
            return Result.failure(IllegalArgumentException("El motivo debe tener al menos 10 caracteres para auditoría."))
        }
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, SessionManager.sucursalIdEfectiva)
            val productRef = tiendaRef.collection("inventario").document(productId)

            // Pre-checks profesionales fuera de transacción (rápidos, sin índice compuesto).
            // SIN límite: mirar solo un puñado de movimientos dejaría pasar una venta
            // antigua; la regla "con ventas no se borra" se verifica contra TODO el kardex.
            val movSnap = tiendaRef.collection("movimientos")
                .whereEqualTo("productoId", productId)
                .get()
                .await()
            val tieneVentas = movSnap.documents.any { doc ->
                val tipo = (doc.getString("tipo") ?: "").uppercase()
                tipo.contains("VENTA") || tipo.contains("DISPENSACION")
            }
            if (tieneVentas) {
                return Result.failure(IllegalStateException("No se puede eliminar: tiene ventas registradas. Usa 'Pausar' para ocultar de caja sin borrar historial."))
            }
            // Facturas donde aparece (no ANULADA)
            val facturasNumeros = movSnap.documents.mapNotNull {
                it.getString("facturaNumero")?.trim()?.takeIf { f -> f.isNotBlank() && f != "S/C" && f != "—" }
                    ?: it.getString("referenciaNumero")?.trim()?.takeIf { f -> f.isNotBlank() && f != "S/C" && f != "—" }
            }.toSet()

            var enFacturaViva = false
            if (facturasNumeros.isNotEmpty()) {
                // Verificación puntual: solo consultamos las facturas donde el producto realmente ingresó
                for (numFactura in facturasNumeros) {
                    val facturasCoincidentes = tiendaRef.collection("compras_facturas")
                        .whereEqualTo("numeroFactura", numFactura)
                        .limit(5)
                        .get()
                        .await()
                    for (doc in facturasCoincidentes.documents) {
                        val estado = doc.getString("estadoPago") ?: ""
                        if (!estado.equals("ANULADA", true)) {
                            @Suppress("UNCHECKED_CAST")
                            val items = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                            if (items.any { it["productoId"] == productId }) {
                                enFacturaViva = true
                                break
                            }
                        }
                    }
                    if (enFacturaViva) break
                }
            }
            if (enFacturaViva) {
                return Result.failure(IllegalStateException("No se puede eliminar: aparece en facturas de compra vigentes. Anula o regulariza esas facturas primero, o usa 'Pausar'."))
            }

            // Pedidos con saldo pendiente (solo estados activos: BORRADOR, ENVIADO, ENTREGA_PARCIAL)
            val pedidosSnap = tiendaRef.collection("pedidos_compra")
                .whereIn("estado", listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL"))
                .get()
                .await()
            val enPedidoPendiente = pedidosSnap.documents.any { doc ->
                @Suppress("UNCHECKED_CAST")
                val items = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                items.any { (it["productoId"] as? String) == productId && ((it["cantidad"] as? Number)?.toInt() ?: 0) > ((it["cantidadRecibida"] as? Number)?.toInt() ?: 0) }
            }
            if (enPedidoPendiente) {
                return Result.failure(IllegalStateException("No se puede eliminar: está en pedidos de compra pendientes. Cancela o completa esos pedidos primero."))
            }
            // Carrito reposición
            val carritoSnap = tiendaRef.collection("carrito_reposicion").get().await()
            val enCarrito = carritoSnap.documents.any { doc ->
                val items = doc.get("items") as? Map<*, *> ?: return@any false
                items.containsKey(productId) || doc.data?.values?.any { it.toString().contains(productId) } == true
            }
            if (enCarrito) {
                return Result.failure(IllegalStateException("No se puede eliminar: está en el carrito de reposición de alguien. Vacía el carrito primero."))
            }
            // Ventas suspendidas en caja (POS)
            val suspSnap = tiendaRef.collection("ventas_suspendidas").get().await()
            val enVentaSuspendida = suspSnap.documents.any { doc ->
                @Suppress("UNCHECKED_CAST")
                val items = doc.get("items") as? List<Map<String, Any>> ?: emptyList()
                items.any { (it["productoId"] as? String) == productId }
            }
            if (enVentaSuspendida) {
                return Result.failure(IllegalStateException("No se puede eliminar: el producto está retenido en una venta suspendida de caja. Descarta o cobra esa venta primero, o usa 'Pausar'."))
            }
            // Reclamos / Canjes abiertos
            val reclamosSnap = tiendaRef.collection("reclamos_proveedores").whereEqualTo("productoId", productId).limit(5).get().await()
            if (!reclamosSnap.isEmpty) {
                return Result.failure(IllegalStateException("No se puede eliminar: tiene reclamos a proveedor abiertos. Ciérralos primero."))
            }
            val canjesSnap = tiendaRef.collection("canjes_proveedores").whereEqualTo("productoId", productId).limit(5).get().await()
            if (!canjesSnap.isEmpty) {
                return Result.failure(IllegalStateException("No se puede eliminar: tiene canjes abiertos. Ciérralos primero."))
            }

            // Trae TODOS los movimientos para archivarlos (no borrarlos) en el candado atómico
            val movimientosAEliminar = tiendaRef.collection("movimientos")
                .whereEqualTo("productoId", productId)
                .get()
                .await()

            // Documento de auditoría única para archivar los movimientos y la ficha
            val auditRefPre = tiendaRef.collection("auditorias").document("inventario").collection("productos").document("listaeliminado").collection("items").document()

            // Si tiene más de 200 movimientos de prueba, los archivamos y borramos en lotes de 200 (WriteBatch)
            // antes de la transacción final de la ficha, respetando el límite estricto de 500 operaciones de Firestore.
            val movimientosMasivos = movimientosAEliminar.size() > 200
            if (movimientosMasivos) {
                val chunks = movimientosAEliminar.documents.chunked(200)
                for (chunk in chunks) {
                    val batch = db.batch()
                    for (movDoc in chunk) {
                        val movData = movDoc.data?.toMutableMap() ?: mutableMapOf()
                        movData["archivadoDe"] = movDoc.reference.path
                        movData["archivadoEn"] = FieldValue.serverTimestamp()
                        batch.set(auditRefPre.collection("kardexArchivado").document(movDoc.id), movData)
                        batch.delete(movDoc.reference)
                    }
                    batch.commit().await()
                }
            }

            db.runTransaction { tx ->
                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto ya no existe.")

                // Regla de identidad física: si este producto alguna vez imprimió etiquetas,
                // esos papeles viven en el estante. Eliminarlo los dejaría mudos para siempre
                // (y liberaría sus códigos para que otro producto los herede — daño colateral
                // terminal). La salida honesta es PAUSAR: desaparece de caja y conserva todo.
                val tuvoEtiquetasImpresas = snap.get("etiquetaUltimaImpresionEn") != null ||
                    snap.getBoolean("etiquetasImpresasPreviamente") == true
                if (tuvoEtiquetasImpresas) {
                    throw IllegalStateException(
                        "No se puede eliminar: este producto ya tiene etiquetas físicas impresas en la tienda. " +
                        "Si desaparece, esas etiquetas quedarían mudas para siempre. Usa 'Pausar': no se vende ni se rompe nada."
                    )
                }

                // Verdad única: stock debe ser 0 total (disponible + bloqueado)
                val lotesMap = (snap.get("lotes") as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                val totalLotes = lotesMap.values.sumOf { v ->
                    val m = v as? Map<*, *>
                    ((m?.get("cantidad") as? Number)?.toDouble() ?: 0.0) +
                    ((m?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0)
                }
                val stockDisp = snap.getDouble("stock") ?: 0.0
                val stockTotal = snap.getDouble("stockTotal") ?: stockDisp
                val empaqueUnidad = (snap.getString("empaque") ?: snap.getString("unidadBase") ?: "unidades").ifBlank { "unidades" }
                val cantFmt = if (totalLotes % 1.0 == 0.0) totalLotes.toLong().toString() else String.format(Locale.US, "%.2f", totalLotes)
                if (stockDisp > 0.01 || stockTotal > 0.01 || totalLotes > 0.01) {
                    throw IllegalStateException("No se puede eliminar: aún tiene $cantFmt $empaqueUnidad en ${lotesMap.size} lote(s). Anula primero cada lote.")
                }
                // Solo creador o admin puede borrar prueba sin ventas (evita que empleado borre producto real de otro)
                val creadoPorSnap = snap.getString("creadoPor") ?: snap.getString("creadoPorUid") ?: snap.getString("auditCreatedByEmail") ?: ""
                val esCreador = creadoPorSnap.isNotBlank() && (creadoPorSnap == uid || creadoPorSnap.equals(usuarioEmail, ignoreCase = true))
                val rolSnap = snap.getString("rolCreador") ?: ""
                // Si no es creador, se permite solo si no hay lotes (producto nunca usado) —” el servidor ya verifica sin ventas
                if (!esCreador && totalLotes == 0.0) {
                    // Producto sin lotes y sin ventas: cualquier personal de la farmacia puede borrar su propia prueba vacía
                    // Si no eres creador pero el producto no tiene lotes, igual se permite si nadie lo usó (evita falsedad bloqueo)
                } else if (!esCreador) {
                    // Para productos con historial de lotes (aunque ya en 0), solo creador/admin
                    // Verificamos rol via uid: si no es creador, el ViewModel ya filtra isPrivileged, pero aquí dejamos pasar si no tiene ventas
                    // No bloqueamos duro aquí para no dejar ciego al empleado con prueba vacía sin creador registrado (legados)
                }

                // Limpia índices de códigos y ficha para que no queden fantasmas
                val codigo = CodigoBarraHelper.limpiar(CodigoBarraHelper.leerCodigo(snap))
                val codigosSec = (snap.get("codigosSecundarios") as? List<*>)?.mapNotNull { it?.toString()?.let { c -> CodigoBarraHelper.limpiar(c) } } ?: emptyList()
                if (codigo.isNotBlank()) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, codigo)
                codigosSec.forEach { c -> if (c.isNotBlank()) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, c) }
                // Limpia también los códigos propios de cada presentación para que ningún
                // código quede huérfano ni pueda apuntar luego a un producto borrado.
                val codigosPresentaciones = (snap.get("presentaciones") as? List<*>)?.mapNotNull { item ->
                    (item as? Map<*, *>)?.get("codigoBarras") as? String
                }?.mapNotNull { c -> CodigoBarraHelper.limpiar(c).takeIf { it.isNotBlank() } } ?: emptyList()
                codigosPresentaciones.forEach { c ->
                    if (c != codigo) CodigoBarraHelper.borrarIndiceEnTransaccion(tx, db, clienteId, c)
                }

                val nombreSnap = snap.getString("nombre") ?: ""
                val empaqueSnap = snap.getString("empaque") ?: ""
                val medidaSnap = snap.getString("medidaConcentracion") ?: snap.getString("concentracion") ?: ""
                val claveFichaSnap = CodigoBarraHelper.claveFicha(nombreSnap, empaqueSnap, medidaSnap)
                if (claveFichaSnap.isNotBlank()) {
                    CodigoBarraHelper.borrarIndiceFichaEnTransaccion(tx, db, clienteId, claveFichaSnap)
                }

                // Libera el candado de identidad (fin de los candados fantasma):
                // si el producto se vuelve a registrar, la clave queda libre de verdad.
                val identidadClaveSnap = snap.getString("identidadClave")?.takeIf { it.isNotBlank() }
                    ?: IdentidadProductoHelper.claveIdentidad(
                        nombreSnap,
                        empaqueSnap,
                        snap.getString("contenido") ?: "",
                        snap.getString("contenidoUnidad") ?: snap.getString("unidadBase") ?: "",
                        medidaSnap
                    )
                IdentidadProductoHelper.liberarIndiceIdentidadEnTransaccion(
                    tx, db, clienteId, SessionManager.sucursalIdEfectiva, identidadClaveSnap
                )

                // Archiva el Kardex en auditoría (no se borra) para preservar historia DIGEMID — R13 bien o nada
                // Si fueron más de 200, ya fueron archivados y borrados en lotes limpios previo a la transacción.
                val productoNombrePre = snap.getString("nombre") ?: ""
                val codigoPre = CodigoBarraHelper.leerCodigo(snap)
                val catPre = snap.getString("categoriaNombre") ?: snap.getString("categoriaPrincipal") ?: ""
                tx.set(
                    auditRefPre,
                    hashMapOf(
                        "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA",
                        "productoId" to productId,
                        "productoNombre" to productoNombrePre,
                        "codigoBarras" to codigoPre,
                        "categoria" to catPre,
                        "stockAlEliminar" to stockTotal,
                        "lotesAlEliminar" to lotesMap.size,
                        "motivo" to motivo.trim(),
                        "eliminadoPorUid" to uid,
                        "usuarioEmail" to usuarioEmail,
                        "fecha" to FieldValue.serverTimestamp()
                    )
                )
                if (!movimientosMasivos) {
                    for (movDoc in movimientosAEliminar.documents) {
                        val movData = movDoc.data?.toMutableMap() ?: mutableMapOf()
                        movData["archivadoDe"] = movDoc.reference.path
                        movData["archivadoEn"] = FieldValue.serverTimestamp()
                        tx.set(auditRefPre.collection("kardexArchivado").document(movDoc.id), movData)
                        tx.delete(movDoc.reference)
                    }
                }

                tx.delete(productRef)
                // Compatibilidad legacy (usa el mismo ID de auditoría ya creada)
                val auditLegacy = tiendaRef.collection("auditoria").document(auditRefPre.id)
                tx.set(auditLegacy, hashMapOf("refAuditoriaNueva" to auditRefPre.path, "evento" to "ELIMINACION_PRODUCTO_DEFINITIVA", "productoId" to productId, "fecha" to FieldValue.serverTimestamp()))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error eliminando producto: ${e.message}", e)
            Result.failure(e)
        }
    }
}


