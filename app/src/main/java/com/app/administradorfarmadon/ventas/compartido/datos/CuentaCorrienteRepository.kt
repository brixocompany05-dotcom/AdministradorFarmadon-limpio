package com.app.administradorfarmadon.ventas.compartido.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.ventas.compartido.logica.CuentaCorrienteReglas
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Puerta única de la cuenta corriente (fiado) por sede.
 *
 * - La configuración por cliente (permite/límite/plazo) SOLO la escribe el
 *   dueño; el cajero vende y cobra abonos dentro de lo ya configurado.
 * - El cargo por venta vive DENTRO de la transacción de VentasRepository
 *   (misma operación que stock/kardex/caja); aquí solo viven lectura,
 *   configuración y el abono (también atómico, con su entrada a caja).
 */
class CuentaCorrienteRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun ids(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        return if (f.isBlank() || s.isBlank()) null else f to s
    }

    fun refCuenta(farmaciaId: String, sucursalId: String, ctaId: String) =
        FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            .collection("cuentas_corriente")
            .document(ctaId)

    /** Lee la cuenta del cliente en la sede activa; null = nunca tuvo cuenta (vacío real). */
    suspend fun leerCuenta(ctaId: String): Result<CuentaCorriente?> {
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        return try {
            val snap = refCuenta(f, s, ctaId).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(mapearCuenta(ctaId, snap.data))
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    /**
     * Configura el crédito de UN cliente (permite/límite/plazo). Solo el
     * dueño: es la política de crédito de su farmacia, no del mostrador.
     * Merge: jamás toca el saldo ni el libro de movimientos.
     */
    suspend fun guardarConfigCliente(
        ctaId: String,
        numeroDocumento: String,
        nombreCliente: String,
        permiteFiado: Boolean,
        limiteCentimos: Long,
        plazoDias: Int
    ): Result<Unit> {
        if (!PermisosSesion.esDueno) {
            return Result.failure(SecurityException("Solo el dueño puede configurar el fiado de un cliente."))
        }
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            refCuenta(f, s, ctaId).set(
                mapOf(
                    "clienteId" to ctaId,
                    "numeroDocumento" to numeroDocumento,
                    "nombreCliente" to nombreCliente,
                    "permiteFiado" to permiteFiado,
                    "limiteCentimos" to limiteCentimos.coerceAtLeast(0L),
                    "plazoDias" to plazoDias.coerceAtLeast(1),
                    "configuradoPorId" to SessionManager.idCajera,
                    "configuradoPorNombre" to SessionManager.nombreUsuario,
                    "configuradoEnMs" to ahoraMs,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    /**
     * Registra un abono del cliente: baja el saldo y entra el dinero a la
     * caja del turno que cobra, todo en UNA transacción (cuenta + puntero
     * de caja + movimiento INGRESO). `operationId` estable = sin duplicados.
     */
    suspend fun registrarAbono(
        ctaId: String,
        numeroDocumento: String,
        nombreCliente: String,
        montoCentimos: Long,
        metodoTipoId: String,
        metodoNombre: String,
        operationId: String
    ): Result<Unit> {
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        if (montoCentimos <= 0L) {
            return Result.failure(IllegalArgumentException("El abono debe ser mayor a cero."))
        }
        if (metodoTipoId.isBlank()) {
            return Result.failure(IllegalArgumentException("Indica con qué pagó el abono el cliente."))
        }
        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val cuentaRef = refCuenta(f, s, ctaId)
            val pointerRef = FarmadonPaths.estadoCaja(db, f, s, SessionManager.idCajera)
            val movId = "abono_$operationId"
            db.runTransaction { tx ->
                // ── Lecturas primero (regla de oro transaccional) ──
                val cuentaSnap = tx.get(cuentaRef)
                if (!cuentaSnap.exists()) {
                    throw IllegalStateException("Este cliente no tiene cuenta corriente en esta sede.")
                }
                val cuenta = mapearCuenta(ctaId, cuentaSnap.data)
                if (cuenta.saldoCentimos <= 0L) {
                    throw IllegalStateException("La cuenta de ${cuenta.nombreCliente.ifBlank { nombreCliente }} ya está en cero.")
                }
                if (montoCentimos > cuenta.saldoCentimos) {
                    val sim = SessionManager.monedaSimbolo.ifBlank { "S/" }
                    throw IllegalStateException(
                        "El abono supera la deuda actual ($sim ${
                            String.format(Locale.US, "%.2f", CuentaCorrienteReglas.montoDesdeCentimos(cuenta.saldoCentimos))
                        })."
                    )
                }
                val punteroSnap = tx.get(pointerRef)
                val estadoCajaObj = CajaRepository.parseEstadoCaja(punteroSnap.data)
                com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
                    .exigirTurnoOperativo(
                        estadoCaja = estadoCajaObj,
                        accion = "registrar abonos de cuenta corriente",
                        cajeroIdEsperado = SessionManager.idCajera,
                        ahoraMs = ahoraMs
                    )
                val sesionId = estadoCajaObj.sesionId
                if (sesionId.isBlank()) {
                    throw IllegalStateException("No hay un turno de caja válido para registrar el abono.")
                }

                val saldoPosterior = CuentaCorrienteReglas.saldoTrasAbono(cuenta, montoCentimos)
                val vencTrasAbono = if (saldoPosterior <= 0L) 0L else cuenta.proximoVencimientoMs

                // ── Escrituras: libro de la cuenta ──
                val movRef = cuentaRef.collection("movimientos").document(movId)
                tx.set(
                    movRef,
                    mapOf(
                        "id" to movId,
                        "tipo" to CuentaCorrienteContrato.MOV_ABONO,
                        "clienteId" to ctaId,
                        "numeroDocumento" to numeroDocumento,
                        "nombreCliente" to nombreCliente,
                        "montoCentimos" to montoCentimos,
                        "monto" to CuentaCorrienteReglas.montoDesdeCentimos(montoCentimos),
                        "saldoPosteriorCentimos" to saldoPosterior,
                        "metodoTipoId" to metodoTipoId,
                        "metodoNombre" to metodoNombre,
                        "cajaSesionId" to sesionId,
                        "usuarioId" to SessionManager.idCajera,
                        "usuarioNombre" to SessionManager.nombreUsuario,
                        "fechaMs" to ahoraMs,
                        "fecha" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    cuentaRef,
                    mapOf(
                        "saldoCentimos" to saldoPosterior,
                        "proximoVencimientoMs" to vencTrasAbono,
                        "version" to cuenta.version + 1L,
                        "actualizadoEn" to FieldValue.serverTimestamp()
                    )
                )

                // ── Escrituras: entrada a la caja del turno que cobra ──
                @Suppress("UNCHECKED_CAST")
                val abonosActual = (punteroSnap.get("abonosPorMetodo") as? Map<String, Any>)
                    ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                    ?.toMutableMap() ?: mutableMapOf()
                val montoDouble = CuentaCorrienteReglas.montoDesdeCentimos(montoCentimos)
                abonosActual[metodoTipoId] = kotlin.math.round(((abonosActual[metodoTipoId] ?: 0.0) + montoDouble) * 100.0) / 100.0

                val punteroUpdates = mutableMapOf<String, Any>(
                    "abonosPorMetodo" to abonosActual
                )
                if (metodoTipoId == "EFECTIVO") {
                    val ingresosActual = (punteroSnap.get("ingresos") as? Number)?.toDouble() ?: 0.0
                    punteroUpdates["ingresos"] = kotlin.math.round((ingresosActual + montoDouble) * 100.0) / 100.0
                }
                tx.update(pointerRef, punteroUpdates)

                val movCajaRef = FarmadonPaths.cajaMovimientos(db, f, s).document("mov_$movId")
                tx.set(
                    movCajaRef,
                    mapOf(
                        "id" to movCajaRef.id,
                        "farmaciaId" to f,
                        "sucursalId" to s,
                        "tipo" to MovimientoCaja.TIPO_INGRESO,
                        "metodoTipo" to metodoTipoId,
                        "metodoNombre" to CuentaCorrienteContrato.NOMBRE_VISIBLE,
                        "monto" to montoDouble,
                        "motivo" to "Abono de cuenta corriente de ${nombreCliente.ifBlank { numeroDocumento }}",
                        "referenciaId" to movId,
                        "referenciaNumero" to "",
                        "cajaSesionId" to sesionId,
                        "cajaId" to estadoCajaObj.cajaIdentificador,
                        "usuarioId" to SessionManager.idCajera,
                        "usuarioNombre" to SessionManager.nombreUsuario,
                        "numeroOperacion" to "",
                        "fechaMs" to ahoraMs,
                        "fecha" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    /** Cuentas con deuda viva en esta sede, para la pantalla de cobro. */
    suspend fun listarConDeuda(): Result<List<CuentaCorriente>> {
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        return try {
            val snap = FarmadonPaths.sucursal(db, f, s)
                .collection("cuentas_corriente")
                .whereGreaterThan("saldoCentimos", 0L)
                .limit(200L)
                .get()
                .await()
            val lista = snap.documents.map { mapearCuenta(it.id, it.data) }
                .filter { it.saldoCentimos > 0L }
                .sortedWith(
                    compareBy<CuentaCorriente> { it.proximoVencimientoMs <= 0L }
                        .thenBy { it.proximoVencimientoMs }
                        .thenByDescending { it.saldoCentimos }
                )
            Result.success(lista)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    /** Cuentas con crédito habilitado (`permiteFiado == true`), tengan o no deuda hoy. */
    suspend fun listarConCredito(): Result<List<CuentaCorriente>> {
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        return try {
            val snap = FarmadonPaths.sucursal(db, f, s)
                .collection("cuentas_corriente")
                .whereEqualTo("permiteFiado", true)
                .limit(200L)
                .get()
                .await()
            val lista = snap.documents.map { mapearCuenta(it.id, it.data) }
                .sortedWith(
                    compareByDescending<CuentaCorriente> { it.saldoCentimos }
                        .thenBy { it.nombreCliente.lowercase(Locale.ROOT) }
                )
            Result.success(lista)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    /** Historial (cargos y abonos) de una cuenta, del más reciente al más viejo. */
    suspend fun leerMovimientos(ctaId: String): Result<List<MovimientoCuentaCorriente>> {
        val (f, s) = ids()
            ?: return Result.failure(IllegalStateException("No hay una sede activa."))
        return try {
            val snap = refCuenta(f, s, ctaId)
                .collection("movimientos")
                .orderBy("fechaMs", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .limit(100L)
                .get()
                .await()
            Result.success(
                snap.documents.map { doc ->
                    val d = doc.data.orEmpty()
                    MovimientoCuentaCorriente(
                        id = doc.id,
                        tipo = d["tipo"] as? String ?: "",
                        montoCentimos = (d["montoCentimos"] as? Number)?.toLong() ?: 0L,
                        saldoPosteriorCentimos = (d["saldoPosteriorCentimos"] as? Number)?.toLong() ?: 0L,
                        fechaMs = (d["fechaMs"] as? Number)?.toLong() ?: 0L,
                        metodoNombre = d["metodoNombre"] as? String ?: "",
                        numeroVenta = d["numeroVenta"] as? String ?: "",
                        ventaId = d["ventaId"] as? String ?: ""
                    )
                }
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    companion object {
        fun mapearCuenta(ctaId: String, data: Map<String, Any?>?): CuentaCorriente {
            val d = data.orEmpty()
            return CuentaCorriente(
                clienteId = (d["clienteId"] as? String)?.takeIf { it.isNotBlank() } ?: ctaId,
                numeroDocumento = d["numeroDocumento"] as? String ?: "",
                nombreCliente = d["nombreCliente"] as? String ?: "",
                permiteFiado = d["permiteFiado"] as? Boolean ?: false,
                limiteCentimos = (d["limiteCentimos"] as? Number)?.toLong() ?: 0L,
                plazoDias = (d["plazoDias"] as? Number)?.toInt() ?: 15,
                saldoCentimos = (d["saldoCentimos"] as? Number)?.toLong() ?: 0L,
                proximoVencimientoMs = (d["proximoVencimientoMs"] as? Number)?.toLong() ?: 0L,
                version = (d["version"] as? Number)?.toLong() ?: 0L
            )
        }
    }
}
