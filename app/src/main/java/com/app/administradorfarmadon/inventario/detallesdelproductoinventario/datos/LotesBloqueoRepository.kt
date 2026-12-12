package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.compras.logica.EstadoPedidoCompra
import com.app.administradorfarmadon.compras.logica.RepartoDevolucionPedidoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.BloqueoContrato
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Repositorio de Detalles de Producto en Cloud Firestore (Multi-Tenant).
 * Lee en tiempo real el producto, sus lotes activos y la bitácora de movimientos (Kardex),
 * todo aislado por sede: farmacias/{farmaciaId}/sucursales/{sucursalId}/...
 */

/**
 * Operaciones de lotes —” bloqueo, devolución, canje, anulación y merma. Transacciones atómicas todo-o-nada.
 * Extraído de ProductDetailFirestoreRepository (1.268 líneas) —” responsabilidad única.
 */
class LotesBloqueoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "LotesBloqueoRepository"
    }

    /**
     * Pone o quita la cuarentena en transacción atómica con ticket único (R9).
     *
     * El reintento con el mismo [operacionId] responde éxito sin mover el
     * stock otra vez ni duplicar el kardex: el journal manda.
     *
     * @param clienteId Farmacia activa.
     * @param productId Producto del lote.
     * @param lote Lote afectado.
     * @param ponerEnCuarentena Verdadero para congelar, falso para liberar.
     * @param cantidadAfectada Unidades movidas (0 = todas).
     * @param motivo Motivo en palabras de persona.
     * @param usuarioEmail Quién opera.
     * @param operacionId Ticket único del intento; vacío = sin protección (legado).
     */
    suspend fun cambiarBloqueoLote(
        clienteId: String,
        productId: String,
        lote: LoteProducto,
        ponerEnCuarentena: Boolean,
        cantidadAfectada: Double,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = ""
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(
            SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.")
        )
        if (clienteId.isBlank() || productId.isBlank() || lote.numero.isBlank()) {
            return Result.failure(Exception("Parámetros insuficientes."))
        }
        if (motivo.trim()
                .isBlank()
        ) return Result.failure(Exception("El motivo de cuarentena es obligatorio para auditoría."))
        if (cantidadAfectada < 0) return Result.failure(Exception("La cantidad no puede ser negativa."))

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)

            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef =
                tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            // R9: ticket único con huella del contenido, mismo patrón del canje.
            val huella = HuellaOperacionCompras.calcular(
                "BLOQUEO|$productId|${lote.numero.trim().uppercase()}|$ponerEnCuarentena|$cantidadAfectada|${motivo.trim()}"
            )
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val journalData = if (opRef != null) {
                OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "BLOQUEO_LOTE",
                    operacionId = operacionId.trim(),
                    farmaciaId = clienteId,
                    sucursalId = sucursalId,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    huella = huella,
                    fechaMs = HoraServidor.ahoraMs(),
                    datosAdicionales = mapOf(
                        "productoId" to productId,
                        "loteNumero" to lote.numero.trim().uppercase(),
                        "ponerEnCuarentena" to ponerEnCuarentena,
                        "cantidadAfectada" to cantidadAfectada
                    )
                )
            } else null
            db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        if (huellaOp == huella) {
                            return@runTransaction true
                        } else {
                            throw IllegalStateException("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }
                val snap = tx.get(productRef)
                if (!snap.exists()) throw Exception("El producto no existe.")

                val lotesMap =
                    (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                lotesMap.entries.removeIf { (_, v) ->
                    val m = v as? Map<*, *>
                    val c = (m?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                    val cb = (m?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                    c < 0.001 && cb < 0.001
                }
                val res = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                    ?: throw IllegalStateException("El lote '${lote.numero}' ya no está disponible en inventario o fue consumido en otra terminal.")
                val (cleanKeyReal, loteData) = res
                val cleanKey = cleanKeyReal

                val cantDisponible = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloqueada = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0

                val cantOperar =
                    if (cantidadAfectada > 0) cantidadAfectada else if (ponerEnCuarentena) cantDisponible else cantBloqueada

                // Cero unidades no es una operación: dejaría un asiento de kardex
                // con cantidad 0 y una historia que miente. Se dice la verdad.
                if (cantOperar <= 0.0) {
                    throw IllegalStateException(
                        if (ponerEnCuarentena) {
                            "Este lote no tiene unidades disponibles para enviar a cuarentena: su saldo disponible es 0."
                        } else {
                            "Este lote no tiene unidades en cuarentena para liberar."
                        }
                    )
                }

                if (ponerEnCuarentena) {
                    if (cantOperar > cantDisponible) {
                        throw Exception("Este lote se acaba de actualizar por otro usuario. Intentaste guardar $cantOperar pero ahora solo hay $cantDisponible disponibles. Actualicé el saldo en tu pantalla — revisa y vuelve a intentar con $cantDisponible o menos.")
                    }
                    val nuevaDisp = (cantDisponible - cantOperar).coerceAtLeast(0.0)
                    val nuevaBloq = (cantBloqueada + cantOperar).coerceAtLeast(0.0)
                    loteData["cantidad"] = nuevaDisp
                    loteData["cantidadBloqueada"] = nuevaBloq
                    loteData["estadoSanitario"] =
                        if (nuevaDisp == 0.0) "CUARENTENA_TOTAL" else "CUARENTENA_PARCIAL"
                    // El motivo es la memoria de la retención: sin él la app no
                    // puede recomendar el camino correcto ni dejar rastro.
                    val motivoLimpio = motivo.trim()
                    if (motivoLimpio.isNotBlank()) {
                        loteData["motivoBloqueo"] = motivoLimpio
                    }
                } else {
                    if (cantOperar > cantBloqueada) {
                        throw Exception("Este lote se acaba de actualizar. Intentaste liberar $cantOperar pero ahora solo hay $cantBloqueada en cuarentena. Actualicé el saldo — intenta con $cantBloqueada o menos.")
                    }
                    val nuevaDisp = (cantDisponible + cantOperar).coerceAtLeast(0.0)
                    val nuevaBloq = (cantBloqueada - cantOperar).coerceAtLeast(0.0)
                    loteData["cantidad"] = nuevaDisp
                    loteData["cantidadBloqueada"] = nuevaBloq
                    loteData["estadoSanitario"] =
                        if (nuevaBloq == 0.0) "ACTIVO_DISPONIBLE" else "CUARENTENA_PARCIAL"
                    // Si ya no queda nada retenido, el motivo deja de aplicar.
                    if (nuevaBloq == 0.0) loteData.remove("motivoBloqueo")
                }
                loteData["ultimaModificacionEstado"] = Timestamp(Date(HoraServidor.ahoraMs()))
                // Regla lote agotado: solo se borra si NO tiene nada disponible NI en cuarentena.
                // La historia queda en el kardex BLOQUEO/DESBLOQUEO.
                val restoDispBloq = (loteData["cantidad"] as? Number)?.toDouble() ?: 0.0
                val restoBloqBloq = (loteData["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                if (restoDispBloq < 0.001 && restoBloqBloq < 0.001) {
                    lotesMap.remove(cleanKeyReal)
                } else {
                    lotesMap[cleanKeyReal] = loteData
                }

                val ahoraMs = HoraServidor.ahoraMs()
                val empBloqueo = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                val paquete = BloqueoContrato.paqueteBloqueo(
                    lotes = lotesMap,
                    movimientoId = movimientoRef.id,
                    ponerEnCuarentena = ponerEnCuarentena,
                    productId = productId,
                    productoNombre = (snap.getString("nombre") ?: ""),
                    empaque = empBloqueo,
                    loteNumero = lote.numero,
                    cantOperar = cantOperar,
                    motivo = motivo,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administrador" },
                    ahoraMs = ahoraMs
                )
                val updatesProducto = paquete.ficha
                // Si el lote principal se borró por agotado o quedó sin disponible
                // (todo en cuarentena), ya no es vendible: se limpia solo.
                val lotePrincipalBorrado = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero) == null
                val resRestante = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                val dispTrasBloqueo = (resRestante?.second?.get("cantidad") as? Number)?.toDouble()
                    ?: if (lotePrincipalBorrado) 0.0 else restoDispBloq
                if (lotePrincipalBorrado || dispTrasBloqueo <= 0.0) {
                    val principalActual = snap.getString("lotePrioritarioId") ?: ""
                    if (principalActual.isNotBlank() &&
                        (principalActual.equals(cleanKey, true) || principalActual.equals(lote.numero, true))
                    ) {
                        StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                    }
                }
                tx.update(
                    productRef,
                    updatesProducto
                )
                tx.set(movimientoRef, paquete.kardex)
                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }
                false
            }.await()

            // Aplicada o ya aplicada: el reintento también es éxito, sin repetir nada.
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error cambiando estado de bloqueo de lote: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Corrección de vencimiento mal tipeado al recibir. Sin esto, un "12/2026" que era
     * "12/2027" mentiría en las alertas para siempre (y la única salida era anular el
     * lote entero — demasiado destructivo). Es una transacción atómica que NO toca
     * cantidades: solo corrige la fecha, recalcula el FEFO del producto y deja asiento
     * en el kardex con el antes → después, quién y por qué.
     * La fecha puede quedar en el pasado a propósito (la mercadería realmente está
     * vencida hoy): corregir hacia la verdad jamás se bloquea.
     * Con ticket único (R9): el reintento con el mismo [operacionId] responde
     * éxito sin duplicar el kardex, antes de chocar con el "ya tiene esa fecha".
     *
     * @param operacionId Ticket único del intento; vacío = sin protección (legado).
     */
    suspend fun corregirVencimientoLote(
        clienteId: String,
        productId: String,
        lote: LoteProducto,
        nuevoVencimiento: String,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = ""
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(
            SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.")
        )
        if (clienteId.isBlank() || productId.isBlank() || lote.numero.isBlank()) {
            return Result.failure(Exception("Datos insuficientes para corregir el vencimiento."))
        }
        val ahoraMsInicial = HoraServidor.ahoraMs()
        val validacionPrevia = FechaVencimientoHelper.validarFechaVencimientoCorreccion(
            fechaNuevaRaw = nuevoVencimiento,
            fechaActualRaw = lote.vencimiento,
            ahoraMs = ahoraMsInicial
        )
        if (validacionPrevia.isFailure) {
            return Result.failure(validacionPrevia.exceptionOrNull() ?: IllegalArgumentException("Fecha no válida."))
        }
        val vtoNorm = validacionPrevia.getOrThrow()

        if (motivo.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Escribe el motivo real de la corrección (mínimo 5 letras)."))
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            // R9: ticket único con huella del contenido, mismo patrón del canje.
            val huella = HuellaOperacionCompras.calcular(
                "VENCIMIENTO|$productId|${lote.numero.trim().uppercase()}|$vtoNorm|${motivo.trim()}"
            )
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val journalData = if (opRef != null) {
                OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "CORRECCION_VENCIMIENTO_LOTE",
                    operacionId = operacionId.trim(),
                    farmaciaId = clienteId,
                    sucursalId = sucursalId,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    huella = huella,
                    fechaMs = HoraServidor.ahoraMs(),
                    datosAdicionales = mapOf(
                        "productoId" to productId,
                        "loteNumero" to lote.numero.trim().uppercase(),
                        "vencimientoNuevo" to vtoNorm
                    )
                )
            } else null

            db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        if (huellaOp == huella) {
                            return@runTransaction true
                        } else {
                            throw IllegalStateException("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }
                val snap = tx.get(productRef)
                if (!snap.exists()) throw Exception("El producto no existe.")

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                val res = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                    ?: throw IllegalStateException("El lote '${lote.numero}' ya no existe en inventario o fue retirado en otra terminal.")
                val (cleanKeyReal, loteData) = res
                val vencActual = (loteData["vencimiento"] as? String)?.trim().orEmpty()
                val ahoraMs = HoraServidor.ahoraMs()
                val validacionTx = FechaVencimientoHelper.validarFechaVencimientoCorreccion(
                    fechaNuevaRaw = vtoNorm,
                    fechaActualRaw = vencActual,
                    ahoraMs = ahoraMs
                )
                if (validacionTx.isFailure) {
                    throw validacionTx.exceptionOrNull() ?: IllegalStateException("La fecha no pudo ser validada en el servidor.")
                }

                val vencActualNorm = FechaVencimientoHelper.normalizar(vencActual) ?: vencActual
                val diasPrev = FechaVencimientoHelper.diasHastaVencer(vencActualNorm)
                val diasNuevos = FechaVencimientoHelper.diasHastaVencer(vtoNorm) ?: 0
                val avisoVendible = if ((diasPrev == null || diasPrev <= 0) && diasNuevos > 0) {
                    " · Atención: Esta fecha vuelve VENDIBLE la mercadería de este lote en el punto de venta."
                } else ""

                loteData["vencimiento"] = vtoNorm
                lotesMap[cleanKeyReal] = loteData

                // R25: el paquete de stock sale del Padre único (las cantidades no
                // cambian, así que reescribe los mismos totales; nada se toca).
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                tx.update(productRef, updatesProducto)

                // Asiento de kardex: qué cambió (antes → después), quién y por qué.
                val empCorr = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                // Asiento de kardex: qué cambió (antes → después), quién y por qué.
                tx.set(
                    movimientoRef,
                    BloqueoContrato.kardexCorreccionVencimiento(
                        movimientoId = movimientoRef.id,
                        productId = productId,
                        productoNombre = (snap.getString("nombre") ?: ""),
                        empaque = empCorr,
                        loteNumero = lote.numero,
                        vencActual = vencActual,
                        vtoNorm = vtoNorm,
                        motivo = motivo,
                        avisoVendible = avisoVendible,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administrador" },
                        ahoraMs = ahoraMs
                    )
                )
                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }
                false
            }.await()
            // Aplicada o ya aplicada: el reintento también es éxito, sin repetir nada.
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error corrigiendo vencimiento del lote ${lote.numero}: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Corrección del costo unitario de un lote mal cargado al recibir.
     *
     * Transacción atómica que NO toca cantidades: solo corrige el costo del
     * lote, reescribe el paquete de stock del Padre y deja asiento en kardex
     * con el antes → después, quién y por qué. Con ticket único (R9): el
     * reintento con el mismo [operacionId] responde éxito sin duplicar el
     * kardex, antes de chocar con el "ya tiene ese costo".
     *
     * @param operacionId Ticket único del intento; vacío = sin protección (legado).
     */
    suspend fun corregirCostoUnitarioLote(
        clienteId: String,
        productId: String,
        lote: LoteProducto,
        nuevoCosto: Double,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = ""
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(
            SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.")
        )
        if (clienteId.isBlank() || productId.isBlank() || lote.numero.isBlank()) {
            return Result.failure(Exception("Datos insuficientes para corregir el costo."))
        }
        BloqueoContrato.validarCostoCorreccion(nuevoCosto, lote.costoCompraUnitario)?.let { mensaje ->
            return Result.failure(IllegalArgumentException(mensaje))
        }
        if (motivo.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Escribe el motivo real de la corrección (mínimo 5 letras)."))
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            // R9: ticket único con huella del contenido, mismo patrón del vencimiento.
            val huella = HuellaOperacionCompras.calcular(
                "COSTO|$productId|${lote.numero.trim().uppercase()}|$nuevoCosto|${motivo.trim()}"
            )
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val journalData = if (opRef != null) {
                OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "CORRECCION_COSTO_LOTE",
                    operacionId = operacionId.trim(),
                    farmaciaId = clienteId,
                    sucursalId = sucursalId,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    huella = huella,
                    fechaMs = HoraServidor.ahoraMs(),
                    datosAdicionales = mapOf(
                        "productoId" to productId,
                        "loteNumero" to lote.numero.trim().uppercase(),
                        "costoNuevo" to nuevoCosto.toString()
                    )
                )
            } else null

            db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        if (huellaOp == huella) {
                            return@runTransaction true
                        } else {
                            throw IllegalStateException("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }
                val snap = tx.get(productRef)
                if (!snap.exists()) throw Exception("El producto no existe.")

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                val res = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                    ?: throw IllegalStateException("El lote '${lote.numero}' ya no existe en inventario o fue retirado en otra terminal.")
                val (cleanKeyReal, loteData) = res
                val costoActual = (loteData["costoCompraUnitario"] as? Number)?.toDouble() ?: 0.0
                BloqueoContrato.validarCostoCorreccion(nuevoCosto, costoActual)?.let { mensaje ->
                    throw IllegalArgumentException(mensaje)
                }

                loteData["costoCompraUnitario"] = nuevoCosto
                lotesMap[cleanKeyReal] = loteData

                // R25: el paquete de stock sale del Padre único (las cantidades no
                // cambian, así que reescribe los mismos totales; nada se toca).
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                tx.update(productRef, updatesProducto)

                // Asiento de kardex: qué cambió (antes → después), quién y por qué.
                val empCorr = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                tx.set(
                    movimientoRef,
                    BloqueoContrato.kardexCorreccionCosto(
                        movimientoId = movimientoRef.id,
                        productId = productId,
                        productoNombre = (snap.getString("nombre") ?: ""),
                        empaque = empCorr,
                        loteNumero = lote.numero,
                        costoActual = costoActual,
                        costoNuevo = nuevoCosto,
                        motivo = motivo,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administrador" },
                        ahoraMs = HoraServidor.ahoraMs()
                    )
                )
                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }
                false
            }.await()
            // Aplicada o ya aplicada: el reintento también es éxito, sin repetir nada.
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error corrigiendo costo del lote ${lote.numero}: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Corrección del proveedor de un lote que entró sin proveedor o con el
     * equivocado. Sin proveedor esas unidades no se pueden devolver ni
     * reclamar: corregir el dato las vuelve gestionables.
     *
     * Transacción atómica que NO toca cantidades: solo corrige proveedorId y
     * proveedorNombre del lote, reescribe el paquete de stock del Padre y
     * deja asiento en kardex con el antes → después, quién y por qué. Con
     * ticket único (R9), mismo patrón que el vencimiento.
     *
     * @param operacionId Ticket único del intento; vacío = sin protección (legado).
     */
    suspend fun corregirProveedorLote(
        clienteId: String,
        productId: String,
        lote: LoteProducto,
        proveedorId: String,
        proveedorNombre: String,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = ""
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(
            SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.")
        )
        if (clienteId.isBlank() || productId.isBlank() || lote.numero.isBlank()) {
            return Result.failure(Exception("Datos insuficientes para corregir el proveedor."))
        }
        val nombreLimpio = proveedorNombre.trim()
        BloqueoContrato.validarProveedorLote(nombreLimpio)?.let { mensaje ->
            return Result.failure(IllegalArgumentException(mensaje))
        }
        if (motivo.trim().length < 5) {
            return Result.failure(IllegalArgumentException("Escribe el motivo real de la corrección (mínimo 5 letras)."))
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            // R9: ticket único con huella del contenido, mismo patrón del vencimiento.
            val huella = HuellaOperacionCompras.calcular(
                "PROVEEDOR|$productId|${lote.numero.trim().uppercase()}|${proveedorId.trim()}|$nombreLimpio|${motivo.trim()}"
            )
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val journalData = if (opRef != null) {
                OperacionComprasContrato.asientoJournal(
                    tipoOperacion = "CORRECCION_PROVEEDOR_LOTE",
                    operacionId = operacionId.trim(),
                    farmaciaId = clienteId,
                    sucursalId = sucursalId,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    huella = huella,
                    fechaMs = HoraServidor.ahoraMs(),
                    datosAdicionales = mapOf(
                        "productoId" to productId,
                        "loteNumero" to lote.numero.trim().uppercase(),
                        "proveedorId" to proveedorId.trim(),
                        "proveedorNombre" to nombreLimpio
                    )
                )
            } else null

            db.runTransaction { tx ->
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        if (huellaOp == huella) {
                            return@runTransaction true
                        } else {
                            throw IllegalStateException("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }
                val snap = tx.get(productRef)
                if (!snap.exists()) throw Exception("El producto no existe.")

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                val res = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                    ?: throw IllegalStateException("El lote '${lote.numero}' ya no existe en inventario o fue retirado en otra terminal.")
                val (cleanKeyReal, loteData) = res
                val proveedorActual = (loteData["proveedorNombre"] as? String)?.trim().orEmpty()

                loteData["proveedorId"] = proveedorId.trim()
                loteData["proveedorNombre"] = nombreLimpio
                lotesMap[cleanKeyReal] = loteData

                // R25: el paquete de stock sale del Padre único (las cantidades no
                // cambian, así que reescribe los mismos totales; nada se toca).
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                tx.update(productRef, updatesProducto)

                // Asiento de kardex: qué cambió (antes → después), quién y por qué.
                val empCorr = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                tx.set(
                    movimientoRef,
                    BloqueoContrato.kardexCorreccionProveedor(
                        movimientoId = movimientoRef.id,
                        productId = productId,
                        productoNombre = (snap.getString("nombre") ?: ""),
                        empaque = empCorr,
                        loteNumero = lote.numero,
                        proveedorAnterior = proveedorActual,
                        proveedorNuevo = nombreLimpio,
                        motivo = motivo,
                        usuarioEmail = usuarioEmail,
                        usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administrador" },
                        ahoraMs = HoraServidor.ahoraMs()
                    )
                )
                if (opRef != null && journalData != null) {
                    tx.set(opRef, journalData)
                }
                false
            }.await()
            // Aplicada o ya aplicada: el reintento también es éxito, sin repetir nada.
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error corrigiendo proveedor del lote ${lote.numero}: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Guarda la nota libre (observaciones) de un lote.
     *
     * Es una nota: no mueve stock, Kardex ni dinero. La operación es un set
     * idempotente (guardar el mismo texto dos veces no duplica nada), por eso
     * no lleva ticket ni asiento: una sola transacción que reescribe el lote
     * dentro del paquete de stock del Padre.
     */
    suspend fun guardarObservacionesLote(
        clienteId: String,
        productId: String,
        lote: LoteProducto,
        observaciones: String
    ): Result<Unit> {
        // R1: el tenant de la sesión es el clienteId de la farmacia (RUC), no el uid de auth.
        if (clienteId != SessionManager.clienteIdGarantizado) return Result.failure(
            SecurityException("Aislamiento entre farmacias: el registro no pertenece a tu farmacia.")
        )
        if (clienteId.isBlank() || productId.isBlank() || lote.numero.isBlank()) {
            return Result.failure(Exception("Datos insuficientes para guardar la nota."))
        }
        val textoLimpio = BloqueoContrato.normalizarObservacionesLote(observaciones)

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val productRef = tiendaRef.collection("inventario").document(productId)

            db.runTransaction { tx ->
                val snap = tx.get(productRef)
                if (!snap.exists()) throw Exception("El producto no existe.")

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                val res = FechaVencimientoHelper.resolverLote(lotesMap, lote.numero)
                    ?: throw IllegalStateException("El lote '${lote.numero}' ya no existe en inventario o fue retirado en otra terminal.")
                val (cleanKeyReal, loteData) = res

                loteData["observaciones"] = textoLimpio
                lotesMap[cleanKeyReal] = loteData

                // R25: el paquete de stock sale del Padre único (las cantidades no
                // cambian, así que reescribe los mismos totales; nada se toca).
                val updatesProducto = StockLotesContrato.paqueteStock(lotesMap)
                tx.update(productRef, updatesProducto)
                false
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando observaciones del lote ${lote.numero}: ${e.message}", e)
            Result.failure(e)
        }
    }

}
