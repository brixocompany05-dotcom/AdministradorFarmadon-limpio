package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import kotlinx.coroutines.tasks.await

/**
 * Operaciones de lotes —” bloqueo, devolución, canje, anulación y merma. Transacciones atómicas todo-o-nada.
 * Fachada compatibilidad: delega a LotesBloqueoRepository y LotesDevolucionCanjeRepository.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) y God Lotes 673 → 2 repos.
 */
class LotesOperacionesRepository(
    private val db: com.google.firebase.firestore.FirebaseFirestore = com.app.administradorfarmadon.compartido.datos.FarmadonFirestore.db
) {
    private val bloqueo = LotesBloqueoRepository(db)

    /**
     * Pone o quita la cuarentena pasando el ticket único al dueño (R9).
     *
     * @param operacionId Ticket único del intento; lo genera la pantalla con su clave.
     */
    suspend fun cambiarBloqueoLote(clienteId: String, productId: String, lote: com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto, ponerEnCuarentena: Boolean, cantidadAfectada: Double, motivo: String, usuarioEmail: String, operacionId: String = "") = bloqueo.cambiarBloqueoLote(clienteId, productId, lote, ponerEnCuarentena, cantidadAfectada, motivo, usuarioEmail, operacionId)
    /**
     * Corrige el vencimiento pasando el ticket único al dueño (R9).
     *
     * @param operacionId Ticket único del intento; lo genera la pantalla con su clave.
     */
    suspend fun corregirVencimientoLote(clienteId: String, productId: String, lote: com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto, nuevoVencimiento: String, motivo: String, usuarioEmail: String, operacionId: String = "") = bloqueo.corregirVencimientoLote(clienteId, productId, lote, nuevoVencimiento, motivo, usuarioEmail, operacionId)
    @Deprecated("Usar AplicarDevolucionProveedor como única puerta canónica (R5.1).", level = DeprecationLevel.ERROR)
    internal suspend fun registrarDevolucionProveedor(clienteId: String, productId: String, lote: com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto, cantidadDevuelta: Double, guiaRetiro: String, notaCredito: String, motivo: String, modalidadCompensacion: String, usuarioEmail: String, idempotenciaId: String = ""): Result<Unit> =
        throw UnsupportedOperationException("Usar AplicarDevolucionProveedor como única puerta canónica (R5.1).")

    @Deprecated("Usar AplicarCanjeProducto como única puerta canónica (R5.1).", level = DeprecationLevel.ERROR)
    internal suspend fun registrarCanjeProducto(clienteId: String, productId: String, loteOrigen: com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto, cantidadCanjeada: Double, nuevoLoteNumero: String, nuevoVencimiento: String, guiaCanje: String, motivo: String, usuarioEmail: String, idempotenciaId: String = ""): Result<Unit> =
        throw UnsupportedOperationException("Usar AplicarCanjeProducto como única puerta canónica (R5.1).")

    /**
     * PRIORIDAD DE VENTA: define qué lote se consume primero. loteId = null/vacío vuelve a FEFO.
     * AUDITORÍA OBLIGATORIA: dentro de la misma transacción se registra QUIÉN (email), CON QUÉ
     * ROL, qué lote anterior quedaba y cuál queda ahora — la decisión nunca es anónima.
     */
    suspend fun definirLotePrioritario(clienteId: String, productId: String, loteId: String?, usuarioRol: String, usuarioEmail: String): Result<Unit> {
        if (clienteId.isBlank() || productId.isBlank()) return Result.failure(Exception("Sesión no válida."))
        return try {
            val sucursalId = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.sucursalIdEfectiva
            val tiendaRef = com.app.administradorfarmadon.compartido.datos.FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val loteFinal = loteId?.trim().orEmpty()
            db.runTransaction { tx ->
                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto no existe en inventario.")
                val esFefoRestaurado = loteFinal.isBlank()
                if (loteFinal.isNotBlank()) {
                    val lotes = snap.get("lotes") as? Map<*, *> ?: emptyMap<Any?, Any?>()
                    val existe = lotes.values.mapNotNull { it as? Map<*, *> }.any {
                        val cDisp = (it["cantidad"] as? Number)?.toDouble() ?: 0.0
                        val venc = (it["vencimiento"] as? String).orEmpty()
                        val noVencido = com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper.clasificarLote(venc) !=
                            com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote.VENCIDO
                        (cDisp > 0.001 && noVencido) && (
                            (it["loteId"] as? String)?.equals(loteFinal, ignoreCase = true) == true ||
                            (it["numero"] as? String)?.equals(loteFinal, ignoreCase = true) == true
                        )
                    }
                    if (!existe) throw IllegalStateException("El lote indicado no cuenta con stock disponible vendible para ser prioritario en caja.")
                }
                val loteAnterior = snap.getString("lotePrioritarioId") ?: ""
                val fefoAnterior = snap.getBoolean("fefoAutomatico") ?: (loteAnterior.isBlank())

                // Idempotencia: Si no hay cambio real, retornar sin duplicar auditoría (R9, R10)
                if (loteAnterior.equals(loteFinal, ignoreCase = true) && fefoAnterior == esFefoRestaurado) {
                    return@runTransaction null
                }

                // Puntero de prioridad: nace del Padre con el trío entero.
                val updatesPrioridad = mutableMapOf<String, Any>(
                    "fefoAutomatico" to esFefoRestaurado,
                    "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "actualizadoEn" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                    "actualizadoPor" to usuarioEmail
                )
                StockLotesContrato.fijarLotePrincipal(updatesPrioridad, loteFinal, usuarioEmail, usuarioRol)
                tx.update(productRef, updatesPrioridad)

                // Asiento de auditoría atómico: quién, con qué rol, antes → ahora.
                tx.set(
                    RutasAuditoriaInventario.auditoriaPlana(tiendaRef).document(),
                    StockLotesContrato.auditoriaPrioridadLote(
                        productoId = productId,
                        loteAnterior = loteAnterior,
                        loteNuevo = loteFinal,
                        rol = usuarioRol,
                        usuarioEmail = usuarioEmail
                    )
                )
                null
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            android.util.Log.e("LotesOperacionesRepo", "Error definiendo lote prioritario: ${e.message}", e)
            Result.failure(e)
        }
    }
}
