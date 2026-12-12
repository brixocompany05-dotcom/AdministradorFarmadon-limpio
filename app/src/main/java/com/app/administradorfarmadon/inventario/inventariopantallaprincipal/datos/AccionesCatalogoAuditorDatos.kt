package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.PreciosEtiquetasRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Responsabilidad única: operaciones sobre catálogo, categorías, mínimos, precios y presentaciones.
 */
internal class AccionesCatalogoAuditorDatos(
    private val firestore: FirebaseFirestore
) {
    private val preciosRepo = PreciosEtiquetasRepository()

    suspend fun pausarProductos(productIds: List<String>): Result<Unit> =
        actualizarEstadoActivoProductos(productIds, activo = false)

    suspend fun reactivarProductos(productIds: List<String>): Result<Unit> =
        actualizarEstadoActivoProductos(productIds, activo = true)

    private suspend fun actualizarEstadoActivoProductos(
        productIds: List<String>,
        activo: Boolean
    ): Result<Unit> {
        val ids = productIds.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.success(Unit)
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        return try {
            val col = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
            ids.chunked(400).forEach { bloque ->
                val batch = firestore.batch()
                bloque.forEach { pid ->
                    batch.update(col.document(pid), mapOf("activo" to activo))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unificarCategoria(productIds: List<String>, categoriaCanonica: String): Result<Unit> {
        val ids = productIds.filter { it.isNotBlank() }.distinct()
        val cat = categoriaCanonica.trim()
        if (ids.isEmpty() || cat.isBlank()) return Result.success(Unit)
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        return try {
            val col = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
            ids.chunked(400).forEach { bloque ->
                val batch = firestore.batch()
                bloque.forEach { pid ->
                    batch.update(
                        col.document(pid),
                        mapOf(
                            "categoriaPrincipal" to cat,
                            "categoriaNombre" to cat,
                            "categoriasLista" to listOf(cat)
                        )
                    )
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun actualizarStockMinimo(productId: String, nuevoMinimo: Int): Result<Unit> {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        return try {
            FarmadonPaths.inventario(firestore, clienteId, sucursalId)
                .document(productId)
                .update("stockMinimoBase", nuevoMinimo.coerceAtLeast(0).toDouble())
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun actualizarPrecioVenta(
        productId: String,
        nuevoPrecio: Double,
        presentacionObjetivo: String = ""
    ): Result<Unit> {
        if (nuevoPrecio.isNaN() || nuevoPrecio <= 0.0) {
            return Result.failure(IllegalStateException("El precio de venta debe ser mayor a cero."))
        }
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        return try {
            val snap = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
                .document(productId)
                .get()
                .await()
            if (!snap.exists()) return Result.failure(IllegalStateException("El producto no existe en esta sede."))
            val molde = ProductoParser.parseToMolde(snap)
                ?: return Result.failure(IllegalStateException("No se pudo leer la ficha del producto."))
            val originales = molde.presentaciones
            val idxObjetivo = resolverIndicePresentacion(originales, presentacionObjetivo)
                .getOrElse { return Result.failure(it) }

            val precioRedondeado = kotlin.math.round(nuevoPrecio * 100.0) / 100.0
            val actualizadas = originales.mapIndexed { idx, p ->
                if (idx == idxObjetivo) p.copy(precioventa = precioRedondeado) else p
            }
            val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
            preciosRepo.guardarPresentacionesYPrecios(
                clienteId = clienteId,
                productId = productId,
                presentaciones = actualizadas,
                usuarioEmail = userEmail,
                presentacionesOriginales = originales,
                operacionId = "chat_precio_${productId}_${UUID.randomUUID()}"
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun editarPresentacionProducto(
        productId: String,
        presentacionObjetivo: String,
        nuevoNombre: String,
        nuevoEmpaque: String,
        nuevoContenido: Double,
        nuevaUnidad: String
    ): Result<Unit> {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede activa."))
        }
        return try {
            val snap = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
                .document(productId)
                .get()
                .await()
            if (!snap.exists()) return Result.failure(IllegalStateException("El producto no existe en esta sede."))
            val molde = ProductoParser.parseToMolde(snap)
                ?: return Result.failure(IllegalStateException("No se pudo leer la ficha del producto."))
            val originales = molde.presentaciones
            val idxObjetivo = resolverIndicePresentacion(originales, presentacionObjetivo)
                .getOrElse { return Result.failure(it) }
            val actual = originales[idxObjetivo]

            val nombreFinal = nuevoNombre.trim().ifBlank { actual.nombre }
            val empaqueFinal = nuevoEmpaque.trim().ifBlank { actual.empaque }
            val contenidoFinal = if (!nuevoContenido.isNaN() && nuevoContenido > 0.0) nuevoContenido else actual.cantidad
            val unidadFinal = nuevaUnidad.trim().ifBlank { actual.unidadMedida }

            val cambiaIdentidadFisica = !empaqueFinal.equals(actual.empaque, ignoreCase = true) ||
                kotlin.math.abs(contenidoFinal - actual.cantidad) > 0.001 ||
                !unidadFinal.equals(actual.unidadMedida, ignoreCase = true)

            if (!cambiaIdentidadFisica && nombreFinal == actual.nombre) {
                return Result.failure(IllegalStateException("No hay cambios nuevos para guardar en esa presentación."))
            }

            if (cambiaIdentidadFisica) {
                val stockActivo = molde.lotes.values.sumOf { it.cantidad + it.cantidadBloqueada }
                val tuvoActividadDoc = snap.getBoolean(ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD)
                @Suppress("UNCHECKED_CAST")
                val lotesRaw = snap.get("lotes") as? Map<*, *>
                val tiposMov = runCatching {
                    FarmadonPaths.movimientos(firestore, clienteId, sucursalId)
                        .whereEqualTo("productoId", productId)
                        .limit(20)
                        .get()
                        .await()
                        .documents
                        .mapNotNull { it.getString("tipo") }
                }.getOrDefault(emptyList())
                val tieneActividad = ActividadProductoHelper.tieneActividad(tuvoActividadDoc, stockActivo, lotesRaw) ||
                    ActividadProductoHelper.hayActividadReal(tiposMov)

                if (tieneActividad) {
                    return Result.failure(
                        IllegalStateException(
                            "Este producto ya tiene existencias o historial registrado; su envase, contenido y unidad no se pueden cambiar porque el stock y el Kardex se leen con ellos. Sí puedes cambiar el nombre o el precio."
                        )
                    )
                }

                val esPrincipal = actual.presentacionId == snap.getString("presentacionPrincipalId").orEmpty() ||
                    idxObjetivo == 0
                if (esPrincipal) {
                    val updatesRaiz = mutableMapOf<String, Any>(
                        "empaque" to empaqueFinal,
                        "contenido" to contenidoFinal,
                        "contenidoUnidad" to unidadFinal
                    )
                    val unidadBaseNueva = PerfilUnidades.unidadBaseDe(unidadFinal, empaqueFinal).trim()
                    if (unidadBaseNueva.isNotBlank()) {
                        updatesRaiz["unidadBase"] = unidadBaseNueva
                    }
                    FarmadonPaths.inventario(firestore, clienteId, sucursalId)
                        .document(productId)
                        .update(updatesRaiz)
                        .await()
                }
            }

            val actualizadas = originales.mapIndexed { idx, p ->
                if (idx == idxObjetivo) {
                    p.copy(
                        nombre = nombreFinal,
                        empaque = empaqueFinal,
                        cantidad = contenidoFinal,
                        unidadMedida = unidadFinal
                    )
                } else p
            }
            val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
            preciosRepo.guardarPresentacionesYPrecios(
                clienteId = clienteId,
                productId = productId,
                presentaciones = actualizadas,
                usuarioEmail = userEmail,
                presentacionesOriginales = originales,
                operacionId = "chat_pres_${productId}_${UUID.randomUUID()}"
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun resolverIndicePresentacion(
        originales: List<PresentacionProducto>,
        presentacionObjetivo: String
    ): Result<Int> {
        if (originales.isEmpty()) {
            return Result.failure(IllegalStateException("Este producto no tiene presentaciones configuradas."))
        }
        val objetivoLimpio = presentacionObjetivo.trim()
        val idxObjetivo = when {
            originales.size == 1 && objetivoLimpio.isBlank() -> 0
            objetivoLimpio.isBlank() -> {
                val nombres = originales.joinToString(", ") { it.nombre.ifBlank { it.empaque } }
                return Result.failure(
                    IllegalStateException("Este producto tiene varias presentaciones ($nombres); indica cuál deseas actualizar.")
                )
            }
            else -> {
                originales.indexOfFirst { p ->
                    p.presentacionId.equals(objetivoLimpio, ignoreCase = true) ||
                        p.nombre.equals(objetivoLimpio, ignoreCase = true) ||
                        p.empaque.equals(objetivoLimpio, ignoreCase = true)
                }.takeIf { it >= 0 } ?: originales.indexOfFirst { p ->
                    p.nombre.contains(objetivoLimpio, ignoreCase = true) ||
                        p.empaque.contains(objetivoLimpio, ignoreCase = true)
                }
            }
        }
        if (idxObjetivo < 0) {
            val nombres = originales.joinToString(", ") { it.nombre.ifBlank { it.empaque } }
            return Result.failure(
                IllegalStateException("No encontré la presentación \"$objetivoLimpio\". Disponibles: $nombres.")
            )
        }
        return Result.success(idxObjetivo)
    }
}
