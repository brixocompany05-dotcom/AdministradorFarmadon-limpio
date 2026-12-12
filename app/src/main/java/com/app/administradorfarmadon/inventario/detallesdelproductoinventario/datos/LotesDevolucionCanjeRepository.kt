package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.datos.handlers.ClasificadorErrorFirestore
import com.app.administradorfarmadon.compras.saldoafavor.datos.ContratoSaldoProveedor
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorFirestore
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.CanjeContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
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
class LotesDevolucionCanjeRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object { private const val TAG = "LotesDevolucionCanjeRepository" }

    internal suspend fun registrarCanjeProducto(
        clienteId: String,
        sucursalId: String,
        productId: String,
        loteOrigen: LoteProducto,
        cantidadCanjeada: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        guiaCanje: String,
        motivo: String,
        usuarioEmail: String,
        operacionId: String = "",
        huella: String = "",
        usuarioNombre: String = ""
    ): ResultadoOperacionFinanciera {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                SecurityException("Aislamiento entre farmacias: contexto de farmacia o sucursal no válido."),
                "Aislamiento entre farmacias: contexto de farmacia o sucursal no válido."
            )
        }
        if (productId.isBlank() || loteOrigen.numero.isBlank() || cantidadCanjeada <= 0 || nuevoLoteNumero.isBlank() || nuevoVencimiento.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Datos insuficientes para procesar el canje de producto."),
                "Datos insuficientes para procesar el canje de producto."
            )
        }
        if (motivo.trim().isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de canje es obligatorio."),
                "El motivo de canje es obligatorio."
            )
        }
        val diasNuevo = FechaVencimientoHelper.diasHastaVencer(nuevoVencimiento.trim())
        if (diasNuevo != null && diasNuevo <= 0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El vencimiento nuevo $nuevoVencimiento está vencido o es hoy."),
                "El vencimiento nuevo $nuevoVencimiento está vencido o es hoy."
            )
        }

        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val idemFinal = resolverIdentidadCanje(operacionId, huella)
            val opRef = if (operacionId.isNotBlank()) {
                FarmadonPaths.operacionesCompras(db, clienteId, sucursalId).document(operacionId.trim())
            } else null
            val ahoraMs = HoraServidor.ahoraMs()
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val fechaLegible = sdf.format(Date(ahoraMs))

            val productRef = tiendaRef.collection("inventario").document(productId)
            val movimientoSalidaRef = tiendaRef.collection("movimientos").document("idem_$idemFinal")
            val movimientoEntradaRef = tiendaRef.collection("movimientos").document(UUID.randomUUID().toString())
            val canjeRef = tiendaRef.collection("canjes_proveedores").document(UUID.randomUUID().toString())

            val cleanKeyOrigen = FechaVencimientoHelper.llaveLote(loteOrigen.numero)
            val cleanKeyNuevo = FechaVencimientoHelper.llaveLote(nuevoLoteNumero)

            val resultadoTx = db.runTransaction { tx ->
                // 1. Verificación atómica en operaciones_compras (R14)
                if (opRef != null) {
                    val opSnap = tx.get(opRef)
                    if (opSnap.exists()) {
                        val huellaOp = opSnap.getString("huella").orEmpty()
                        return@runTransaction if (huellaOp == huella) {
                            ResultadoOperacionFinanciera.YaAplicada("El canje de producto ya estaba registrado; no se repitió.")
                        } else {
                            ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '$operacionId' pero distinto contenido.")
                        }
                    }
                }

                val snap = tx.get(productRef)
                if (!snap.exists()) throw IllegalStateException("El producto no existe en inventario.")

                // La unidad física del inventario manda: Caja/Blíster/Tableta se
                // canjean por piezas completas; kg/ml/L admiten decimales. La
                // decisión sale de PerfilUnidades, no de una lista fija (R13).
                val empaqueProducto = (snap.getString("empaque")
                    ?: snap.getString("unidadVisualInventario") ?: "").trim()
                if ((empaqueProducto.isBlank() ||
                        CalculoFinancieroFactura.esPresentacionDiscreta(empaqueProducto)) &&
                    kotlin.math.abs(cantidadCanjeada - kotlin.math.round(cantidadCanjeada)) > 0.001
                ) {
                    throw IllegalArgumentException(
                        "La cantidad a canjear debe ser un número entero de " +
                            "${empaqueProducto.ifBlank { "unidad" }}."
                    )
                }

                if (tx.get(movimientoSalidaRef).exists()) {
                    return@runTransaction ResultadoOperacionFinanciera.YaAplicada("El canje ya fue aplicado.")
                }

                val lotesMap = (snap.get("lotes") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
                lotesMap.entries.removeIf { (_, v) ->
                    val m = v as? Map<*, *>
                    val c = (m?.get("cantidad") as? Number)?.toDouble() ?: 0.0
                    val cb = (m?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
                    c < 0.001 && cb < 0.001
                }
                val res3 = FechaVencimientoHelper.resolverLote(lotesMap, loteOrigen.numero)
                    ?: throw IllegalStateException("El lote origen '${loteOrigen.numero}' ya no está disponible en inventario o fue consumido en otra terminal.")
                val (cleanKeyOrigenReal, loteDataOrigen) = res3
                val cantDisponible = (loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0
                val cantBloqueada = (loteDataOrigen["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                val totalOrigen = cantDisponible + cantBloqueada

                if (cantidadCanjeada > totalOrigen) {
                    throw IllegalStateException("La cantidad a canjear ($cantidadCanjeada) supera el saldo total del lote origen ($totalOrigen).")
                }

                // El canje opera sobre el SALDO TOTAL del lote (disponible + cuarentena).
                // Un medicamento sospechoso jamás debe volver a estar "disponible" para poder canjearlo.
                val totalOperable = cantDisponible + cantBloqueada
                if (cantidadCanjeada > totalOperable) {
                    throw IllegalStateException("La cantidad a canjear ($cantidadCanjeada) supera el saldo total del lote ($totalOperable).")
                }

                val desdeDisponible = minOf(cantidadCanjeada, cantDisponible)
                val desdeBloqueada = cantidadCanjeada - desdeDisponible
                loteDataOrigen["cantidad"] = (cantDisponible - desdeDisponible).coerceAtLeast(0.0)
                loteDataOrigen["cantidadBloqueada"] = (cantBloqueada - desdeBloqueada).coerceAtLeast(0.0)
                loteDataOrigen["ultimoCanje"] = Timestamp(Date(HoraServidor.ahoraMs()))
                lotesMap[cleanKeyOrigenReal] = loteDataOrigen

                // 2. Acreditar en el lote nuevo
                val costoUnitarioHistorico = CostoRealLote.costoUnitario(loteDataOrigen)

                // Proveedor/factura FRESCOS del lote origen (leídos dentro del candado):
                // el lote nuevo hereda la cadena de trazabilidad completa, nunca vacía.
                val proveedorOrigenId = (loteDataOrigen["proveedorId"] as? String)?.trim().orEmpty()
                    .ifBlank { loteOrigen.proveedorId.trim() }
                val proveedorOrigenNombre = ((loteDataOrigen["proveedor"] as? String)
                    ?: (loteDataOrigen["proveedorNombre"] as? String)
                    ?: "").trim().ifBlank { loteOrigen.proveedorNombre.trim() }
                val facturaOrigenTxt = (loteDataOrigen["factura"] as? String)?.trim().orEmpty()
                    .ifBlank { loteOrigen.nroFactura.trim() }

                // El lote nuevo puede existir bajo llave moderna, legada o con otra capitalización:
                // resolverLote lo encuentra en los 3 casos y jamás crea una llave duplicada.
                val resNuevo = FechaVencimientoHelper.resolverLote(lotesMap, nuevoLoteNumero)
                val keyLoteNuevo = resNuevo?.first ?: cleanKeyNuevo
                val loteDataNuevo = resNuevo?.second ?: mutableMapOf<String, Any>()
                val cantNuevoActual = (loteDataNuevo["cantidad"] as? Number)?.toDouble() ?: 0.0
                val vtoExistenteNuevo = (loteDataNuevo["vencimiento"] as? String)?.takeIf { it.isNotBlank() }?.let { FechaVencimientoHelper.normalizar(it) }
                val vtoNuevoNorm = FechaVencimientoHelper.normalizar(nuevoVencimiento.trim()) ?: nuevoVencimiento.trim()
                if (vtoExistenteNuevo != null && vtoExistenteNuevo.isNotBlank() && vtoNuevoNorm.isNotBlank() && vtoExistenteNuevo != vtoNuevoNorm) {
                    throw IllegalArgumentException("El lote $nuevoLoteNumero ya vive con vencimiento $vtoExistenteNuevo. Ingresaste $vtoNuevoNorm — si es el mismo lote, usa $vtoExistenteNuevo.")
                }
                loteDataNuevo["numero"] = nuevoLoteNumero.trim().uppercase()
                loteDataNuevo["loteId"] = FechaVencimientoHelper.llaveLote(nuevoLoteNumero)
                loteDataNuevo["vencimiento"] = vtoExistenteNuevo ?: vtoNuevoNorm
                loteDataNuevo["cantidad"] = (cantNuevoActual + cantidadCanjeada).coerceAtLeast(0.0)
                loteDataNuevo["costoCompraUnitario"] = costoUnitarioHistorico
                loteDataNuevo["costoUnitario"] = costoUnitarioHistorico
                loteDataNuevo["proveedor"] = proveedorOrigenNombre
                loteDataNuevo["proveedorId"] = proveedorOrigenId
                loteDataNuevo["factura"] = facturaOrigenTxt
                // Compatibilidad: también deja llaves lectoras antiguas por si cliente viejo lee nroFactura
                loteDataNuevo["proveedorNombre"] = proveedorOrigenNombre
                loteDataNuevo["nroFactura"] = facturaOrigenTxt
                loteDataNuevo["esCanje"] = true
                loteDataNuevo["actualizadoEl"] = Timestamp(Date(HoraServidor.ahoraMs()))
                lotesMap[keyLoteNuevo] = loteDataNuevo

                // Si el lote origen quedó en 0 (y la reposición NO es el mismo lote),
                // desaparece del stock activo; su historial queda en el kardex.
                val cantidadOrigenFinal = (loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0
                val bloqueadaOrigenFinal = (loteDataOrigen["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
                val esMismoLote = cleanKeyNuevo.equals(cleanKeyOrigenReal, true)
                if (!esMismoLote && cantidadOrigenFinal <= 0.001 && bloqueadaOrigenFinal <= 0.001) {
                    lotesMap.remove(cleanKeyOrigenReal)
                }

                // Paquete único del canje (R25): ficha, asientos, expediente y diario
                // nacen del mismo Padre con los mismos valores.
                val empaqueCanje = (snap.getString("empaque") ?: snap.getString("unidadVisualInventario") ?: "").trim()
                val paquete = CanjeContrato.paqueteCanje(
                    lotes = lotesMap,
                    movimientoSalidaId = movimientoSalidaRef.id,
                    movimientoEntradaId = movimientoEntradaRef.id,
                    canjeId = canjeRef.id,
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productId = productId,
                    productoNombre = (snap.getString("nombre") ?: ""),
                    empaque = empaqueCanje,
                    loteOrigenNumero = loteOrigen.numero,
                    nuevoLoteNumero = nuevoLoteNumero,
                    nuevoVencimiento = nuevoVencimiento,
                    cantidadCanjeada = cantidadCanjeada,
                    costoUnitarioHistorico = costoUnitarioHistorico,
                    proveedorNombre = proveedorOrigenNombre,
                    facturaOrigen = facturaOrigenTxt,
                    guiaCanje = guiaCanje,
                    motivo = motivo,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = usuarioNombre,
                    operacionId = operacionId,
                    huella = huella,
                    fechaLegible = fechaLegible,
                    ahoraMs = ahoraMs
                )
                val updatesProducto = paquete.ficha
                // Si el lote origen principal de consumo queda en 0, se limpia solo.
                if (((loteDataOrigen["cantidad"] as? Number)?.toDouble() ?: 0.0) <= 0.0) {
                    val principalActual = snap.getString("lotePrioritarioId") ?: ""
                    if (principalActual.isNotBlank() &&
                        (principalActual.equals(cleanKeyOrigen, true) || principalActual.equals(loteOrigen.numero, true))
                    ) {
                        StockLotesContrato.limpiarLotePrincipal(updatesProducto)
                    }
                }
                tx.update(
                    productRef,
                    updatesProducto
                )
                tx.set(movimientoSalidaRef, paquete.kardexSalida)
                tx.set(movimientoEntradaRef, paquete.kardexEntrada)
                tx.set(canjeRef, paquete.canje)
                if (opRef != null) {
                    tx.set(opRef, paquete.journal)
                }

                ResultadoOperacionFinanciera.Aplicada("Canje de producto registrado con éxito. Lote nuevo: ${nuevoLoteNumero.trim().uppercase()}.")
            }.await()

            when (resultadoTx) {
                is ResultadoOperacionFinanciera.Aplicada -> resultadoTx
                is ResultadoOperacionFinanciera.YaAplicada -> resultadoTx
                is ResultadoOperacionFinanciera.Conflicto -> resultadoTx
                is ResultadoOperacionFinanciera.ErrorPermanente -> resultadoTx
                else -> resultadoTx
            }
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Canje rechazado por validación: ${e.message}", e)
            ResultadoOperacionFinanciera.ErrorPermanente(e, e.message ?: "Datos inválidos para el canje.")
        } catch (e: IllegalStateException) {
            Log.e(TAG, "Canje rechazado por estado: ${e.message}", e)
            ResultadoOperacionFinanciera.ErrorPermanente(e, e.message ?: "Estado inválido para el canje.")
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando canje de $cantidadCanjeada unidades del producto $productId (lote ${loteOrigen.numero}): ${e.message}", e)
            clasificarFallaCanje(e)
        }
    }

    /**
     * Resuelve la identidad idempotente del canje con respaldo estable.
     *
     * Usa la identidad que trae la operación; si viene vacía, usa la huella
     * del contenido (igual contenido = igual identidad, así el reintento se
     * reconoce en el diario y no duplica). Solo sin ambas genera una nueva,
     * porque ahí no hay operación anterior que reconocer.
     *
     * @param operacionId Identidad que trae la operación (puede venir vacía).
     * @param huella Huella SHA-256 del contenido, estable entre reintentos.
     * @return Identidad a usar en el diario y en el asiento de salida.
     */
    internal fun resolverIdentidadCanje(operacionId: String, huella: String): String =
        operacionId.trim().ifBlank { huella.trim().ifBlank { UUID.randomUUID().toString() } }

    /**
     * Clasifica una falla del canje sin vestirla de definitiva.
     *
     * Un corte de red o un tiempo agotado NO es permanente: la nube quizá
     * guardó y solo se perdió la respuesta. Esos casos quedan DESCONOCIDOS
     * (pendientes de confirmar) con causa y siguiente paso en palabras de
     * persona; el reintento usa la misma identidad y no duplica. Solo lo
     * demás queda permanente, como antes.
     *
     * @param error Falla tal como llegó.
     * @return Desconocido si fue red o tiempo agotado; permanente en otro caso.
     */
    internal fun clasificarFallaCanje(error: Exception): ResultadoOperacionFinanciera {
        if (ClasificadorErrorFirestore.esErrorReintentable(error)) {
            return ResultadoOperacionFinanciera.Desconocido(
                TraductorErroresHumanos.traducir(error, "registrar el canje").texto()
            )
        }
        return ResultadoOperacionFinanciera.ErrorPermanente(error, error.message ?: "No se pudo registrar el canje.")
    }

    /**
     * Revisa los datos para resolver un reclamo antes de tocar la base.
     *
     * Todo en lenguaje de persona: si algo falta, devuelve el aviso listo
     * para mostrar en pantalla con su siguiente paso.
     *
     * @param reclamoId Identificador del reclamo a resolver.
     * @param resolucion Resultado elegido (canje, nota de crédito, rechazo).
     * @param clienteId Farmacia activa de la sesión.
     * @param sucursalId Sucursal activa de la sesión.
     * @return Aviso para la persona, o null cuando todo está completo.
     */
    internal fun validarResolucionReclamo(
        reclamoId: String,
        resolucion: String,
        clienteId: String,
        sucursalId: String
    ): String? {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return "No hay farmacia activa. Cierra y vuelve a entrar, luego reintenta."
        }
        if (reclamoId.isBlank()) {
            return "El reclamo no tiene identificador. Cierra y vuelve a abrir la lista."
        }
        if (resolucion.trim().isBlank()) {
            return "Falta elegir el resultado del reclamo antes de guardar."
        }
        return null
    }

    /**
     * Arma los datos de la solución del reclamo con una sola forma canónica.
     *
     * @param resolucion Resultado elegido ya validado.
     * @param detalle Explicación de la solución.
     * @param ahoraMs Momento de la solución en milisegundos.
     * @return Mapa listo para actualizar la ficha del reclamo.
     */
    internal fun datosResolucionReclamo(
        resolucion: String,
        detalle: String,
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "estado" to "RESUELTO",
        "resolucion" to resolucion.trim(),
        "detalleResolucion" to detalle.trim(),
        "fechaResolucion" to Timestamp(Date(ahoraMs))
    )

    /**
     * Resuelve un reclamo abierto y espera la confirmación del servidor.
     *
     * Guarda dentro de una transacción: lee la ficha, y si ya quedó resuelta
     * el reintento no duplica nada. Si algo falla, devuelve el error con su
     * causa para mostrarlo en pantalla con reintento.
     *
     * @param productId Producto del reclamo (se conserva por compatibilidad).
     * @param reclamo Expediente del reclamo a resolver.
     * @param resolucion Resultado elegido (canje, nota de crédito, rechazo).
     * @param detalle Explicación de la solución.
     * @param clienteId Farmacia activa de la sesión.
     * @param sucursalId Sucursal activa de la sesión.
     * @return Éxito vacío, o la falla con el aviso para la persona.
     */
    /**
     * Verifica antes de descontar stock si el número de Nota de Crédito ya fue usado
     * en la factura de origen o en otro reclamo resuelto de la sede.
     */
    internal suspend fun verificarNotaCreditoDuplicada(
        clienteId: String,
        sucursalId: String,
        numeroNota: String,
        facturaNumero: String
    ): String? {
        val numero = numeroNota.trim()
        if (numero.isBlank() || clienteId.isBlank() || sucursalId.isBlank()) return null
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            if (facturaNumero.isNotBlank()) {
                val factSnap = FarmadonPaths.comprasFacturas(db, clienteId, sucursalId)
                    .whereEqualTo("numeroFactura", facturaNumero.trim())
                    .limit(1)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                @Suppress("UNCHECKED_CAST")
                val ajustes = (factSnap?.get("ajustesFactura") as? List<*>)
                    ?.filterIsInstance<Map<String, Any>>()
                    .orEmpty()
                if (ajustes.any { (it["numeroDocumento"] as? String)?.trim()?.equals(numero, true) == true }) {
                    return "La nota de crédito $numero ya está registrada en la factura $facturaNumero."
                }
            }
            val reclamosSnap = tiendaRef.collection("reclamos_proveedores")
                .whereEqualTo("resolucion", EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO)
                .limit(50)
                .get()
                .await()
            val repetidaEnReclamo = reclamosSnap.documents.any { doc ->
                val nc = doc.getString("notaCreditoNumero")?.trim().orEmpty()
                val detalle = doc.getString("resolucionDetalle")?.trim().orEmpty()
                nc.equals(numero, ignoreCase = true) ||
                    detalle.contains("Nota de crédito $numero", ignoreCase = true)
            }
            if (repetidaEnReclamo) {
                "La nota de crédito $numero ya fue aplicada en otro reclamo anterior."
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    internal suspend fun resolverReclamo(
        productId: String,
        reclamo: ExpedienteReclamoProveedor,
        resolucion: String,
        detalle: String,
        clienteId: String,
        sucursalId: String,
        facturaId: String = "",
        notaCreditoNumero: String = "",
        montoNota: Double = 0.0,
        productoNombre: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0,
        cantidadTexto: String = "",
        usuarioNombre: String = "",
        usuarioEmail: String = ""
    ): Result<Unit> {
        val aviso = validarResolucionReclamo(reclamo.id, resolucion, clienteId, sucursalId)
        if (aviso != null) return Result.failure(IllegalArgumentException(aviso))
        // Cerrar como nota de crédito sin número o sin monto deja el dinero en
        // el aire: el documento se exige antes de tocar la factura (R3, R30).
        if (resolucion == EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO) {
            if (notaCreditoNumero.trim().isBlank()) {
                return Result.failure(
                    IllegalArgumentException("Escribe el número de la nota de crédito del proveedor.")
                )
            }
            if (montoNota <= 0.0) {
                return Result.failure(
                    IllegalArgumentException(
                        "El monto de la nota no puede ser cero. Corrige el costo del lote " +
                            "o de la factura antes de cerrar el reclamo."
                    )
                )
            }
        }
        return try {
            val tiendaRef = FarmadonPaths.sucursal(db, clienteId, sucursalId)
            val ref = tiendaRef.collection("reclamos_proveedores").document(reclamo.id.trim())
            val updates = datosResolucionReclamo(resolucion, detalle, HoraServidor.ahoraMs())
            db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw IllegalStateException("El reclamo ya no existe. Cierra y vuelve a abrir la lista.")
                }
                if (snap.getString("estado") == "RESUELTO") return@runTransaction

                // ── LECTURAS PRIMERO ──
                // Firestore exige leer todo antes de escribir dentro de una
                // transacción; leer después de escribir la aborta.
                val esNota = resolucion == EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO &&
                    facturaId.isNotBlank()
                val factRef = if (esNota) {
                    FarmadonPaths.comprasFacturas(db, clienteId, sucursalId)
                        .document(facturaId.trim())
                } else {
                    null
                }
                val factSnap = factRef?.let { tx.get(it) }
                if (esNota && (factSnap == null || !factSnap.exists())) {
                    throw IllegalStateException(
                        "La factura del reclamo ya no existe. El reclamo no se cerró."
                    )
                }

                // El proveedor es la otra mitad del dinero: si la nota deja la
                // factura pagada de más, ese excedente queda a favor de la
                // farmacia. Se lee aquí (antes de escribir) para respetar el
                // orden de Firestore.
                val refSaldoProveedor = if (esNota && reclamo.proveedorId.isNotBlank()) {
                    SaldoAFavorFirestore.refSaldo(
                        db = db,
                        clienteId = clienteId,
                        sucursalId = sucursalId,
                        proveedorId = reclamo.proveedorId.trim()
                    )
                } else {
                    null
                }
                val saldoProveedorSnap = refSaldoProveedor?.let { tx.get(it) }

                // Una nota de crédito no puede quedar solo en el expediente: la
                // factura es la única fuente del saldo. Se prepara el ajuste y se
                // escribe junto con el cierre, sin duplicar si el número ya existe.
                var factUpdate: Map<String, Any>? = null
                var saldoProveedorUpdate: Map<String, Any>? = null
                if (esNota && factSnap != null) {
                    val ajustesPrevios = (factSnap.get("ajustesFactura") as? List<*>)
                        ?.filterIsInstance<Map<String, Any>>()?.toMutableList() ?: mutableListOf()
                    val numero = notaCreditoNumero.trim()
                    val yaRegistrada = ajustesPrevios.any {
                        (it["numeroDocumento"] as? String)?.trim()?.equals(numero, true) == true
                    }
                    if (yaRegistrada) {
                        throw IllegalStateException(
                            "La nota de crédito $numero ya fue registrada en esta factura. Usa otro número."
                        )
                    }
                    if (numero.isNotBlank() && montoNota > 0.0) {
                        val ahoraMs = HoraServidor.ahoraMs()
                        ajustesPrevios.add(
                            mapOf(
                                "id" to "RECLAMO-${reclamo.id}",
                                "tipo" to "NOTA_CREDITO",
                                "numeroDocumento" to numero,
                                "monto" to CalculoFinancieroFactura.redondear2(montoNota),
                                "motivo" to detalle.trim(),
                                "fechaLegible" to SimpleDateFormat(
                                    "dd/MM/yyyy HH:mm",
                                    Locale.getDefault()
                                ).format(Date(ahoraMs)),
                                "fechaMs" to ahoraMs,
                                "usuarioNombre" to usuarioNombre,
                                "usuarioEmail" to usuarioEmail,
                                "productoId" to productId,
                                "productoNombre" to productoNombre,
                                "loteNumero" to loteNumero,
                                "cantidad" to cantidad,
                                "cantidadTexto" to cantidadTexto.trim(),
                                "huella" to "RECLAMO-${reclamo.id}"
                            )
                        )
                        // El total del papel vive en `montoTotal`/`montoAcumulado`
                        // (o en la suma de ítems), no en un campo "totalPapel".
                        @Suppress("UNCHECKED_CAST")
                        val itemsRaw = (factSnap.get("items") as? List<*>)
                            ?.filterIsInstance<Map<String, Any>>().orEmpty()
                        val totalPapel = CalculoFinancieroFactura.calcularTotalPapel(
                            montoTotal = factSnap.getDouble("montoTotal") ?: 0.0,
                            montoAcumulado = factSnap.getDouble("montoAcumulado") ?: 0.0,
                            itemsCostoTotal = itemsRaw.sumOf {
                                (it["costoTotal"] as? Number)?.toDouble() ?: 0.0
                            }
                        )
                        // Lo pagado vive en `abonos` (y `montoPagado` como
                        // respaldo). Se usa el desglose canónico para no leer
                        // un campo inexistente y creer que no se pagó nada.
                        @Suppress("UNCHECKED_CAST")
                        val abonosRaw = (factSnap.get("abonos") as? List<*>)
                            ?.filterIsInstance<Map<String, Any>>()
                        val totalAbonado = CalculoFinancieroFactura
                            .desglosarPagosRaw(
                                abonosRaw = abonosRaw,
                                montoPagadoFallback = factSnap.getDouble("montoPagado") ?: 0.0
                            )
                            .totalAbonado
                        val esAnulada = factSnap.getBoolean("esAnulada") ?: false
                        val totalAjustes = CalculoFinancieroFactura.redondear2(
                            ajustesPrevios.sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 }
                        )
                        val totalEfectivo = CalculoFinancieroFactura
                            .calcularTotalEfectivo(totalPapel, totalAjustes)
                        val saldoPendiente = CalculoFinancieroFactura
                            .calcularSaldoPendiente(totalEfectivo, totalAbonado, esAnulada)
                        val nuevoEstado = CalculoFinancieroFactura.clasificarEstadoPago(
                            saldoPendiente = saldoPendiente,
                            totalAbonadoVigente = totalAbonado,
                            esAnulada = esAnulada,
                            totalPapel = totalPapel,
                            totalAjustes = totalAjustes,
                            dineroReal = totalAbonado,
                            creditoAplicado = 0.0
                        )
                        factUpdate = mapOf(
                            "ajustesFactura" to ajustesPrevios,
                            "estadoPago" to nuevoEstado,
                            "actualizadoEl" to FieldValue.serverTimestamp()
                        )

                        // El crédito del proveedor debe ser exactamente el
                        // excedente pagado (lo pagado que ya no cabe en la
                        // factura). Se recalcula con los hechos y se ajusta la
                        // diferencia: nunca duplica y repara un crédito viejo
                        // que no cuadre (R25/R30).
                        if (refSaldoProveedor != null &&
                            saldoProveedorSnap != null &&
                            saldoProveedorSnap.exists()
                        ) {
                            val idBase = "RECLAMO-${reclamo.id}"
                            @Suppress("UNCHECKED_CAST")
                            val historial = (saldoProveedorSnap.get("historialSaldoAFavor") as? List<*>)
                                ?.filterIsInstance<Map<String, Any>>()?.toMutableList()
                                ?: mutableListOf()
                            val yaAcreditado = CalculoFinancieroFactura.redondear2(
                                historial.filter {
                                    val tipo = (it["tipo"] as? String).orEmpty()
                                    (it["facturaId"] as? String)?.trim() == facturaId.trim() &&
                                        (tipo.startsWith("SALDO_A_FAVOR") ||
                                            tipo.startsWith("RECONCILIACION"))
                                }.sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 }
                            )
                            val creditoCorrecto = CalculoFinancieroFactura.redondear2(
                                (totalAbonado - totalEfectivo).coerceAtLeast(0.0)
                            )
                            val diferencia = CalculoFinancieroFactura.redondear2(
                                creditoCorrecto - yaAcreditado
                            )
                            val idMovimiento = if (diferencia >= 0.0) {
                                idBase
                            } else {
                                "$idBase-reconciliacion"
                            }
                            val yaExiste = historial.any {
                                (it["id"] as? String)?.trim() == idMovimiento
                            }
                            if (!yaExiste &&
                                kotlin.math.abs(diferencia) >
                                CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
                            ) {
                                val saldoActual = saldoProveedorSnap.getDouble("saldoAFavor") ?: 0.0
                                val nuevoSaldo = CalculoFinancieroFactura.redondear2(
                                    (saldoActual + diferencia).coerceAtLeast(0.0)
                                )
                                val numeroLegible = factSnap.getString("numeroFactura")
                                    ?: facturaId
                                val esIngreso = diferencia >= 0.0
                                // Un ajuste negativo pertenece a la nota que
                                // corrige: así el detalle del proveedor resta
                                // el consumo de ESA nota y no inventa un saldo.
                                val creditoOrigen = if (!esIngreso) {
                                    historial
                                        .filter {
                                            (it["tipo"] as? String) == "SALDO_A_FAVOR_NOTA_CREDITO" &&
                                                (it["facturaId"] as? String)?.trim() ==
                                                facturaId.trim() &&
                                                ((it["monto"] as? Number)?.toDouble() ?: 0.0) > 0.0
                                        }
                                        .maxByOrNull {
                                            (it["monto"] as? Number)?.toDouble() ?: 0.0
                                        }
                                        ?.get("creditoId") as? String
                                } else {
                                    null
                                }
                                val creditoDestino = creditoOrigen
                                    ?.takeIf { it.isNotBlank() }
                                    ?: idMovimiento
                                historial.add(
                                    ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                                        id = idMovimiento,
                                        tipo = if (esIngreso) {
                                            "SALDO_A_FAVOR_NOTA_CREDITO"
                                        } else {
                                            "RECONCILIACION_SALDO_A_FAVOR"
                                        },
                                        monto = diferencia,
                                        facturaId = facturaId.trim(),
                                        facturaNumero = numeroLegible,
                                        creditoId = creditoDestino,
                                        notaCreditoId = creditoDestino,
                                        numeroDocumento = numero,
                                        documento = numero,
                                        origenNota = numero,
                                        motivo = if (esIngreso) {
                                            "Nota de crédito por devolución al proveedor"
                                        } else {
                                            "Reconciliación: el crédito registrado no " +
                                                "coincidía con el excedente real de la factura"
                                        },
                                        fechaLegible = SimpleDateFormat(
                                            "dd/MM/yyyy HH:mm",
                                            Locale.getDefault()
                                        ).format(Date(ahoraMs)),
                                        fechaMs = ahoraMs,
                                        usuarioNombre = usuarioNombre,
                                        usuarioEmail = usuarioEmail,
                                        creditoAnterior = saldoActual,
                                        creditoNuevo = nuevoSaldo
                                    )
                                )
                                saldoProveedorUpdate = mapOf(
                                    "saldoAFavor" to nuevoSaldo,
                                    "historialSaldoAFavor" to historial,
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                )
                            }
                        }
                    }
                }

                // ── ESCRITURAS DESPUÉS DE TODAS LAS LECTURAS ──
                val updatesFinales = if (resolucion == EstadoReclamoProveedor.RESOLUCION_REEMBOLSO) {
                    updates + mapOf(
                        "montoReembolsado" to CalculoFinancieroFactura.redondear2(montoNota),
                        "resueltoPorNombre" to usuarioNombre,
                        "resueltoPorEmail" to usuarioEmail
                    )
                } else {
                    updates
                }
                tx.update(ref, updatesFinales)
                if (resolucion == EstadoReclamoProveedor.RESOLUCION_REEMBOLSO) {
                    val ahoraMovMs = HoraServidor.ahoraMs()
                    val movRef = tiendaRef.collection("movimientos").document("REEMBOLSO-${reclamo.id}")
                    tx.set(
                        movRef,
                        mapOf(
                            "id" to "REEMBOLSO-${reclamo.id}",
                            "productId" to productId,
                            "productoId" to productId,
                            "productoNombre" to productoNombre,
                            "lote" to loteNumero,
                            "loteNumero" to loteNumero,
                            "tipo" to "REEMBOLSO_PROVEEDOR",
                            "cantidad" to 0.0,
                            "monto" to CalculoFinancieroFactura.redondear2(montoNota),
                            "motivo" to detalle.trim(),
                            "observacion" to detalle.trim(),
                            "usuario" to usuarioNombre,
                            "usuarioNombre" to usuarioNombre,
                            "usuarioEmail" to usuarioEmail,
                            "fechaMs" to ahoraMovMs,
                            "fecha" to SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                                .format(Date(ahoraMovMs)),
                            "referenciaId" to reclamo.id
                        )
                    )
                }
                val factFinal = factUpdate
                if (factRef != null && factFinal != null) {
                    tx.update(factRef, factFinal)
                }
                val saldoFinal = saldoProveedorUpdate
                if (refSaldoProveedor != null && saldoFinal != null) {
                    tx.update(refSaldoProveedor, saldoFinal)
                }
            }.await()
            Result.success(Unit)
        } catch (e: IllegalStateException) {
            Log.e(TAG, "No se pudo resolver reclamo ${reclamo.id}: ${e.message}", e)
            Result.failure(e)
        } catch (e: IllegalArgumentException) {
            Log.e(TAG, "Resolución de reclamo rechazada: ${e.message}", e)
            Result.failure(e)
        } catch (e: Exception) {
            Log.e(TAG, "Error resolviendo reclamo ${reclamo.id}: ${e.message}", e)
            Result.failure(
                IllegalStateException(
                    TraductorErroresHumanos.traducir(e, "guardar la solución del reclamo").texto(),
                    e
                )
            )
        }
    }
}
