package com.app.administradorfarmadon.ventas.compartido.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.ventas.cierrecaja.logica.ReglaArqueoCierre
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.estadoOperativoDe
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * CAJA REAL DEL POS (R3/R8/R10).
 *
 * Regla madre: UNA sucursal = UNA caja abierta como máximo.
 * Eso se garantiza en el servidor con transacciones sobre el puntero
 * `caja_sesiones/actual`: si dos tablets abren a la vez, solo una gana.
 *
 * Ventas, devoluciones e ingresos/retiros actualizan el puntero DENTRO de su
 * propia transacción (ver VentasRepository): el esperado de caja jamás se desfasa.
 */
class CajaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    private val posConfigRepo = PosConfigRepository(db)

    companion object {
        private const val TAG = "CajaRepository"
        // Nuevo en cada uso: el formateador compartido se corrompe si dos
        // transacciones lo usan a la vez en hilos distintos.
        private fun fmtLegible() = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

        fun esAperturaYaResuelta(e: Throwable): Boolean =
            e.message.orEmpty().contains("Ya tienes un turno de caja abierto")

        fun esCierreYaResuelto(e: Throwable): Boolean =
            e.message.orEmpty().contains("ya está cerrada")

        /** Lee el acumulado por método (una sola forma en caja y ventas). */
        fun mapaVentasPorMetodo(
            data: Map<String, Any>?,
            campo: String = "ventasPorMetodo"
        ): MutableMap<String, Double> {
            @Suppress("UNCHECKED_CAST")
            return (data?.get(campo) as? Map<String, Any>)
                ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                ?.toMutableMap() ?: mutableMapOf()
        }

        fun parseEstadoCaja(data: Map<String, Any>?): EstadoCaja {
            if (data == null) return EstadoCaja()
            val ventasPorMetodo = mapaVentasPorMetodo(data)
            val abiertoPorId = data["abiertoPorId"] as? String ?: ""
            val cajeroId = data["cajeroId"] as? String ?: abiertoPorId
            val cajaId = data["cajaId"] as? String ?: (if (cajeroId.isNotBlank()) "caja_$cajeroId" else "")
            return EstadoCaja(
                estado = data["estado"] as? String ?: CajaSesion.ESTADO_CERRADA,
                sesionId = data["sesionId"] as? String ?: "",
                fondoInicial = (data["fondoInicial"] as? Number)?.toDouble() ?: 0.0,
                aperturaMs = (data["aperturaMs"] as? Number)?.toLong() ?: 0L,
                abiertoPorNombre = data["abiertoPorNombre"] as? String ?: "",
                abiertoPorId = abiertoPorId,
                cajeroId = cajeroId,
                cajaId = cajaId,
                ventasPorMetodo = ventasPorMetodo,
                abonosPorMetodo = (@Suppress("UNCHECKED_CAST")
                (data["abonosPorMetodo"] as? Map<String, Any>)
                    ?.mapValues { (_, v) -> (v as? Number)?.toDouble() ?: 0.0 }
                    ?: emptyMap()),
                ingresos = (data["ingresos"] as? Number)?.toDouble() ?: 0.0,
                retiros = (data["retiros"] as? Number)?.toDouble() ?: 0.0,
                devolucionesEfectivo = (data["devolucionesEfectivo"] as? Number)?.toDouble() ?: 0.0,
                cantidadVentas = (data["cantidadVentas"] as? Number)?.toInt() ?: 0,
                cantidadDevoluciones = (data["cantidadDevoluciones"] as? Number)?.toInt() ?: 0
            )
        }
    }

    private fun ids(): Pair<String, String>? {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return null
        return f to s
    }

    // ───────────────────────────── LECTURA EN VIVO ─────────────────────────────

    /** Estado vivo de la caja del cajero autenticado (R1/R8). Si no existe puntero todavía → caja cerrada. */
    fun observarEstadoCaja(cajeroId: String = SessionManager.idCajera): Flow<EstadoCaja> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val idLimpio = cajeroId.trim()
        val ref = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, idLimpio)
        val reg = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando estado de caja para '$idLimpio': ${err.message}", err)
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            val parsed = parseEstadoCaja(snap?.data).let {
                if (it.cajeroId.isBlank() && idLimpio.isNotBlank()) {
                    it.copy(cajeroId = idLimpio, cajaId = "caja_$idLimpio")
                } else it
            }
            trySend(parsed)
        }
        awaitClose { reg.remove() }
    }

    /** Movimientos del turno indicado (ventas, devoluciones, ingresos, retiros), recientes primero. */
    fun observarMovimientosSesion(sesionId: String): Flow<List<MovimientoCaja>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        if (sesionId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId)
            .whereEqualTo("cajaSesionId", sesionId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.e(TAG, "Error escuchando movimientos de caja: ${err.message}", err)
                    cerrarPorErrorEscucha(err)
                    return@addSnapshotListener
                }
                val lista = snap?.documents?.mapNotNull { parseMovimiento(it.id, it.data) }
                    ?.sortedByDescending { it.fechaMs }
                    ?: emptyList()
                trySend(lista)
            }
        awaitClose { reg.remove() }
    }

    // ───────────────────────────── APERTURA ─────────────────────────────

    /**
     * Abre la caja individual del cajero con su fondo inicial.
     * Atómica: si el cajero ya tiene un turno abierto (o vencido), se bloquea con mensaje veraz.
     */
    suspend fun abrirCaja(
        fondoInicial: Double,
        cajeroId: String = SessionManager.idCajera,
        cajeroNombre: String = SessionManager.nombreUsuario
    ): Result<CajaSesion> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (fondoInicial < 0.0) return Result.failure(IllegalArgumentException("El fondo inicial no puede ser negativo."))

        val cIdLimpio = cajeroId.trim()
        val cNomLimpio = cajeroNombre.trim().ifBlank { "Cajero" }
        val cajaId = if (cIdLimpio.isNotBlank()) "caja_$cIdLimpio" else "caja_principal"

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val sesionRef = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId).document()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, cIdLimpio)

            db.runTransaction { tx ->
                val puntero = tx.get(pointerRef)
                val estadoActual = puntero.getString("estado") ?: CajaSesion.ESTADO_CERRADA
                if (estadoActual == CajaSesion.ESTADO_ABIERTA) {
                    val estadoCajaObj = parseEstadoCaja(puntero.data)
                    val mensaje = if (estadoOperativoDe(estadoCajaObj, ahoraMs) == EstadoOperativoTurno.TURNO_VENCIDO) {
                        "BLOQUEO OPERATIVO: Tu turno de caja anterior (${estadoCajaObj.fechaAperturaLegible()}) sigue pendiente de cierre. Debes resolver el cierre formal antes de abrir el turno actual."
                    } else {
                        "Ya tienes un turno de caja abierto en tu caja ($cajaId). Debes cerrarlo para volver a abrir."
                    }
                    throw IllegalStateException(mensaje)
                }
                val sesionData = mapOf(
                    "id" to sesionRef.id,
                    "farmaciaId" to farmaciaId,
                    "sucursalId" to sucursalId,
                    "cajaId" to cajaId,
                    "estado" to CajaSesion.ESTADO_ABIERTA,
                    "fondoInicial" to fondoInicial,
                    "aperturaMs" to ahoraMs,
                    "aperturaLegible" to fmtLegible().format(Date(ahoraMs)),
                    "abiertoPorId" to cIdLimpio,
                    "abiertoPorNombre" to cNomLimpio
                )
                tx.set(sesionRef, sesionData)
                tx.set(
                    pointerRef,
                    mapOf(
                        "estado" to CajaSesion.ESTADO_ABIERTA,
                        "sesionId" to sesionRef.id,
                        "cajaId" to cajaId,
                        "cajeroId" to cIdLimpio,
                        "abiertoPorId" to cIdLimpio,
                        "abiertoPorNombre" to cNomLimpio,
                        "fondoInicial" to fondoInicial,
                        "aperturaMs" to ahoraMs,
                        "ventasPorMetodo" to emptyMap<String, Double>(),
                        "abonosPorMetodo" to emptyMap<String, Double>(),
                        "ingresos" to 0.0,
                        "retiros" to 0.0,
                        "devolucionesEfectivo" to 0.0,
                        "cantidadVentas" to 0,
                        "cantidadDevoluciones" to 0
                    )
                )
            }.await()
            Result.success(
                CajaSesion(
                    id = sesionRef.id,
                    estado = CajaSesion.ESTADO_ABIERTA,
                    cajaId = cajaId,
                    fondoInicial = fondoInicial,
                    aperturaMs = ahoraMs,
                    aperturaLegible = fmtLegible().format(Date(ahoraMs)),
                    abiertoPorId = cIdLimpio,
                    abiertoPorNombre = cNomLimpio
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error abriendo caja para $cIdLimpio: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── INGRESOS / RETIROS ─────────────────────────────

    /**
     * Ingreso, retiro manual o AJUSTE DE CIERRE (doctrina de caja 2026-09-07).
     * Una sola puerta: el ajuste suma/resta igual que un ingreso/retiro (así
     * cuadra el esperado), pero queda marcado como AJUSTE_CIERRE, con motivo
     * de catálogo, observación obligatoria, usuario y fecha/hora REALES de
     * registro. Jamás reescribe el pasado. La política de la sede
     * (retiro máximo, no dejar caja en negativo) rige para TODAS las salidas,
     * sin excepciones por la vía del ajuste.
     */
    suspend fun registrarMovimientoManual(
        tipo: String,
        monto: Double,
        motivo: String,
        cajeroId: String = SessionManager.idCajera,
        direccion: String = "",
        observacion: String = "",
        idempotenciaId: String = ""
    ): Result<MovimientoCaja> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val esAjuste = tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE
        if (!esAjuste && tipo != MovimientoCaja.TIPO_INGRESO && tipo != MovimientoCaja.TIPO_RETIRO) {
            return Result.failure(IllegalArgumentException("Tipo de movimiento no válido."))
        }
        if (esAjuste && direccion != MovimientoCaja.AJUSTE_SUMA && direccion != MovimientoCaja.AJUSTE_RESTA) {
            return Result.failure(IllegalArgumentException("El ajuste debe indicar si suma a caja o sale de caja."))
        }
        if (monto <= 0.0) return Result.failure(IllegalArgumentException("El monto debe ser mayor a 0."))
        if (motivo.trim().isBlank()) return Result.failure(IllegalArgumentException("Elige el motivo del movimiento."))
        if (esAjuste && observacion.trim().length < 4) {
            return Result.failure(IllegalArgumentException("El ajuste de cierre exige observación: qué se corrigió y por qué (mínimo 4 caracteres)."))
        }
        if (!esAjuste && motivo.trim().length < 4) return Result.failure(IllegalArgumentException("Describe el motivo del movimiento."))
        // "Otro…" sin explicación es un cheque en blanco: se exige observación.
        if (!esAjuste && motivo.trim().startsWith("Otro", ignoreCase = true) && observacion.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Si el motivo es 'Otro', explica en la observación de qué se trata (mínimo 4 caracteres)."))
        }

        val esSalida = tipo == MovimientoCaja.TIPO_RETIRO ||
            (esAjuste && direccion == MovimientoCaja.AJUSTE_RESTA)
        // La configuración solo aporta topes opcionales de retiro. Si no se puede
        // leer (red/permiso), el movimiento no se bloquea: se registra con el
        // motivo y queda en la auditoría para revisión del dueño.
        val posConfig = try {
            posConfigRepo.obtener(sucursalId)
        } catch (_: Exception) {
            com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig(
                farmaciaId = farmaciaId,
                sucursalId = sucursalId
            )
        }

        fun soles(x: Double) = String.format(Locale.US, "%.2f", x)
        val sim = SessionManager.monedaSimbolo.ifBlank { "S/" }
        if (esSalida && posConfig.caja.retiroMax > 0.0 && monto > posConfig.caja.retiroMax) {
            val montoStr = String.format(Locale.US, "%.2f", monto)
            val maxStr = String.format(Locale.US, "%.2f", posConfig.caja.retiroMax)
            return Result.failure(
                IllegalArgumentException(
                    "La salida ($sim $montoStr) supera el máximo permitido de la sede (máx $sim $maxStr)."
                )
            )
        }

        val cIdLimpio = cajeroId.trim()
        val cajaId = if (cIdLimpio.isNotBlank()) "caja_$cIdLimpio" else "caja_principal"

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, cIdLimpio)
            // Idempotencia anti reintento (igual que ventas v_uuid): si el servidor
            // SÍ grabó pero la red cayó antes de responder, el reintento encuentra
            // el documento y NO duplica el movimiento ni el puntero.
            val rawIdem = idempotenciaId.trim().ifBlank { UUID.randomUUID().toString() }
            val movId = if (rawIdem.startsWith("mov_")) rawIdem else "mov_$rawIdem"
            val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document(movId)
            var movimientoExistente: MovimientoCaja? = null
            var sesionIdTx = ""
            db.runTransaction { tx ->
                val previo = tx.get(movRef)
                if (previo.exists()) {
                    movimientoExistente = parseMovimiento(movRef.id, previo.data)
                        ?: throw IllegalStateException("El movimiento ya fue registrado pero no se pudo leer.")
                    return@runTransaction
                }
                val puntero = tx.get(pointerRef)
                val estadoCajaObj = parseEstadoCaja(puntero.data)
                if (esAjuste) {
                    val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
                        estadoCaja = estadoCajaObj,
                        accion = "registrar ajustes de cierre",
                        cajeroIdEsperado = cIdLimpio,
                        ahoraMs = ahoraMs,
                        permiteVencido = true
                    )
                    if (validacion.isFailure) {
                        throw validacion.exceptionOrNull() ?: IllegalStateException("Turno de caja no disponible para ajustes.")
                    }
                } else {
                    // Conciliación: vencido con sesión abierta declara movimientos.
                    val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
                        estadoCaja = estadoCajaObj,
                        accion = "registrar ingresos o retiros de caja",
                        cajeroIdEsperado = cIdLimpio,
                        ahoraMs = ahoraMs,
                        permiteVencido = true
                    )
                    if (validacion.isFailure) {
                        throw validacion.exceptionOrNull() ?: IllegalStateException("Turno de caja vencido.")
                    }
                }
                val sesionId = puntero.getString("sesionId").orEmpty()
                sesionIdTx = sesionId
                val campo = if (esSalida) "retiros" else "ingresos"
                val actual = (puntero.get(campo) as? Number)?.toDouble() ?: 0.0

                // Anti-fraccionamiento: 10 retiros de S/ 499 no burlan el tope.
                if (!esAjuste && tipo == MovimientoCaja.TIPO_RETIRO &&
                    posConfig.caja.retiroMaxDiario > 0.0 &&
                    actual + monto > posConfig.caja.retiroMaxDiario
                ) {
                    val maxStr = String.format(Locale.US, "%.2f", posConfig.caja.retiroMaxDiario)
                    throw IllegalStateException(
                        "Con este retiro el turno sumaría más de $sim $maxStr retirados. Tope diario de la sede alcanzado."
                    )
                }

                if (esSalida) {
                    val saldoFinalEfectivo = estadoCajaObj.efectivoEsperado - monto
                    if (saldoFinalEfectivo < -0.009) {
                        throw IllegalStateException(
                            "En gaveta solo hay $sim ${String.format(Locale.US, "%.2f", estadoCajaObj.efectivoEsperado.coerceAtLeast(0.0))} disponible. No puedes retirar más efectivo del que hay."
                        )
                    }
                }

                tx.update(pointerRef, campo, actual + monto)
                tx.set(
                    movRef,
                    mapOf(
                        "id" to movRef.id,
                        "farmaciaId" to farmaciaId,
                        "sucursalId" to sucursalId,
                        "cajaId" to cajaId,
                        "tipo" to tipo,
                        "direccion" to if (esAjuste) direccion else "",
                        "observacion" to observacion.trim(),
                        "metodoTipo" to "EFECTIVO",
                        "metodoNombre" to "Efectivo",
                        "monto" to if (esSalida) -monto else monto,
                        "motivo" to motivo.trim(),
                        "referenciaId" to "",
                        "referenciaNumero" to "",
                        "cajaSesionId" to sesionId,
                        "usuarioId" to cIdLimpio.ifBlank { SessionManager.idCajera },
                        "usuarioNombre" to SessionManager.nombreUsuario,
                        "fechaMs" to ahoraMs
                    )
                )
            }.await()
            movimientoExistente?.let { return Result.success(it) }
            Result.success(
                MovimientoCaja(
                    id = movRef.id, tipo = tipo,
                    direccion = if (esAjuste) direccion else "",
                    observacion = observacion.trim(),
                    metodoTipo = "EFECTIVO", metodoNombre = "Efectivo",
                    monto = if (esSalida) -monto else monto,
                    motivo = motivo.trim(), cajaSesionId = sesionIdTx, cajaId = cajaId,
                    usuarioId = cIdLimpio.ifBlank { SessionManager.idCajera },
                    usuarioNombre = SessionManager.nombreUsuario,
                    fechaMs = ahoraMs
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error registrando movimiento de caja: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Edita monto, motivo y observación de un Ingreso o Egreso manual del turno abierto actual,
     * ajustando atómicamente el puntero de caja (`ingresos` o `retiros`).
     */
    suspend fun editarMovimientoManual(
        movimientoId: String,
        nuevoMonto: Double,
        nuevoMotivo: String,
        nuevaObservacion: String = "",
        cajeroId: String = SessionManager.idCajera
    ): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (movimientoId.isBlank()) return Result.failure(IllegalArgumentException("Movimiento no válido."))
        if (nuevoMonto <= 0.0) return Result.failure(IllegalArgumentException("El monto debe ser mayor a 0."))
        if (nuevoMotivo.trim().length < 4) return Result.failure(IllegalArgumentException("Elige un motivo válido."))
        if (nuevoMotivo.trim().startsWith("Otro", ignoreCase = true) && nuevaObservacion.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Explica brevemente el motivo (mínimo 4 caracteres)."))
        }

        val cIdLimpio = cajeroId.trim()
        val sim = SessionManager.monedaSimbolo.ifBlank { "S/" }
        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, cIdLimpio)
            val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document(movimientoId)
            val posConfig = try {
                posConfigRepo.obtener(sucursalId)
            } catch (_: Exception) {
                com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId
                )
            }

            db.runTransaction { tx ->
                val movSnap = tx.get(movRef)
                if (!movSnap.exists()) throw IllegalStateException("El movimiento ya no existe.")
                val mov = parseMovimiento(movSnap.id, movSnap.data)
                    ?: throw IllegalStateException("No se pudo leer el movimiento.")
                if (mov.tipo != MovimientoCaja.TIPO_INGRESO && mov.tipo != MovimientoCaja.TIPO_RETIRO) {
                    throw IllegalStateException("Solo se pueden editar ingresos o egresos manuales.")
                }
                if (mov.metodoNombre == com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.NOMBRE_VISIBLE) {
                    throw IllegalStateException("Un abono de fiado no se edita desde caja: corrígelo desde Cuentas por cobrar.")
                }

                val puntero = tx.get(pointerRef)
                val estadoCajaObj = parseEstadoCaja(puntero.data)
                val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
                    estadoCaja = estadoCajaObj,
                    accion = "editar movimientos del turno",
                    cajeroIdEsperado = cIdLimpio,
                    ahoraMs = ahoraMs,
                    permiteVencido = true
                )
                if (validacion.isFailure) {
                    throw validacion.exceptionOrNull() ?: IllegalStateException("Turno de caja no disponible.")
                }
                if (mov.cajaSesionId.isNotBlank() && mov.cajaSesionId != estadoCajaObj.sesionId) {
                    throw IllegalStateException("Solo se pueden editar movimientos del turno actual.")
                }

                val esSalida = mov.tipo == MovimientoCaja.TIPO_RETIRO
                val montoPrevioAbs = kotlin.math.abs(mov.monto)
                val delta = kotlin.math.round((nuevoMonto - montoPrevioAbs) * 100.0) / 100.0
                val campo = if (esSalida) "retiros" else "ingresos"
                val actual = (puntero.get(campo) as? Number)?.toDouble() ?: 0.0
                val nuevoAcumulado = (actual + delta).coerceAtLeast(0.0)

                if (esSalida && posConfig.caja.retiroMax > 0.0 && nuevoMonto > posConfig.caja.retiroMax) {
                    throw IllegalStateException("El egreso supera el máximo permitido (${String.format(Locale.US, "$sim %.2f", posConfig.caja.retiroMax)}).")
                }
                if (esSalida && posConfig.caja.retiroMaxDiario > 0.0 && nuevoAcumulado > posConfig.caja.retiroMaxDiario) {
                    throw IllegalStateException("Con este cambio se supera el tope diario de egresos de la sede.")
                }

                val nuevoEsperado = if (esSalida) {
                    estadoCajaObj.efectivoEsperado - delta
                } else {
                    estadoCajaObj.efectivoEsperado + delta
                }
                if (nuevoEsperado < -0.009) {
                    throw IllegalStateException("Este cambio dejaría la caja por debajo de $sim 0.00.")
                }

                tx.update(pointerRef, campo, nuevoAcumulado)
                tx.update(
                    movRef,
                    mapOf(
                        "monto" to (if (esSalida) -nuevoMonto else nuevoMonto),
                        "motivo" to nuevoMotivo.trim(),
                        "observacion" to nuevaObservacion.trim(),
                        "actualizadoEl" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error editando movimiento de caja: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Elimina un Ingreso o Egreso manual del turno abierto actual y revierte su efecto en caja.
     */
    suspend fun eliminarMovimientoManual(
        movimientoId: String,
        cajeroId: String = SessionManager.idCajera
    ): Result<Unit> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (movimientoId.isBlank()) return Result.failure(IllegalArgumentException("Movimiento no válido."))

        val cIdLimpio = cajeroId.trim()
        val sim = SessionManager.monedaSimbolo.ifBlank { "S/" }
        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, cIdLimpio)
            val movRef = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId).document(movimientoId)

            db.runTransaction { tx ->
                val movSnap = tx.get(movRef)
                if (!movSnap.exists()) return@runTransaction
                val mov = parseMovimiento(movSnap.id, movSnap.data)
                    ?: throw IllegalStateException("No se pudo leer el movimiento.")
                if (mov.tipo != MovimientoCaja.TIPO_INGRESO && mov.tipo != MovimientoCaja.TIPO_RETIRO) {
                    throw IllegalStateException("Solo se pueden borrar ingresos o egresos manuales.")
                }
                if (mov.metodoNombre == com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato.NOMBRE_VISIBLE) {
                    throw IllegalStateException("Un abono de fiado no se borra desde caja: corrígelo desde Cuentas por cobrar.")
                }

                val puntero = tx.get(pointerRef)
                val estadoCajaObj = parseEstadoCaja(puntero.data)
                val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
                    estadoCaja = estadoCajaObj,
                    accion = "eliminar movimientos del turno",
                    cajeroIdEsperado = cIdLimpio,
                    ahoraMs = ahoraMs,
                    permiteVencido = true
                )
                if (validacion.isFailure) {
                    throw validacion.exceptionOrNull() ?: IllegalStateException("Turno de caja no disponible.")
                }
                if (mov.cajaSesionId.isNotBlank() && mov.cajaSesionId != estadoCajaObj.sesionId) {
                    throw IllegalStateException("Solo se pueden borrar movimientos del turno actual.")
                }

                val esSalida = mov.tipo == MovimientoCaja.TIPO_RETIRO
                val montoAbs = kotlin.math.abs(mov.monto)
                if (!esSalida && estadoCajaObj.efectivoEsperado - montoAbs < -0.009) {
                    throw IllegalStateException("No se puede borrar este ingreso porque ya se usó ese efectivo en caja ($sim ${String.format(Locale.US, "%.2f", estadoCajaObj.efectivoEsperado - montoAbs)}).")
                }

                val campo = if (esSalida) "retiros" else "ingresos"
                val actual = (puntero.get(campo) as? Number)?.toDouble() ?: 0.0
                tx.update(pointerRef, campo, (actual - montoAbs).coerceAtLeast(0.0))
                tx.delete(movRef)
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error eliminando movimiento de caja: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── CIERRE ─────────────────────────────

    /**
     * Cierra el turno: deja foto final (contado vs esperado y diferencia) en la sesión
     * y libera el puntero. Si otra tablet ya cerró, esta recibe el mensaje real.
     *
     * REGLA CONTABLE DE TURNO VENCIDO (decisión del dueño 2026-09-07):
     * si se liquida en día calendario posterior al de apertura, el cierre se
     * asienta con fecha del DÍA DE APERTURA (cierreMs = 23:59:59 de ese día).
     * La fecha real de liquidación queda aparte en cierreFisicoRealMs solo como
     * auditoría. La contabilidad nunca se mueve de día.
     */
    suspend fun cerrarCaja(
        efectivoContado: Double,
        observaciones: String,
        cajeroId: String = SessionManager.idCajera,
        conteoDenominaciones: Map<String, Int> = emptyMap()
    ): Result<CajaSesion> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (efectivoContado < 0.0) return Result.failure(IllegalArgumentException("El conteo no puede ser negativo."))

        val cIdLimpio = cajeroId.trim()
        val cajaId = if (cIdLimpio.isNotBlank()) "caja_$cIdLimpio" else "caja_principal"

        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val pointerRef = FarmadonPaths.estadoCaja(db, farmaciaId, sucursalId, cIdLimpio)
            var sesionResultado: CajaSesion? = null

            db.runTransaction { tx ->
                val puntero = tx.get(pointerRef)
                if (puntero.getString("estado") != CajaSesion.ESTADO_ABIERTA) {
                    throw IllegalStateException("Tu caja ya está cerrada. No hay turno que cerrar.")
                }
                val estadoCajaObj = parseEstadoCaja(puntero.data)
                val titular = estadoCajaObj.cajeroId.ifBlank { estadoCajaObj.abiertoPorId }
                if (cIdLimpio.isNotBlank() && titular.isNotBlank() && titular != cIdLimpio) {
                    throw IllegalStateException("AISLAMIENTO DE CAJA: Este turno pertenece a otro cajero ($titular). No puedes cerrarlo.")
                }
                val sesionId = puntero.getString("sesionId").orEmpty()
                if (sesionId.isBlank() || sesionId.startsWith("actual")) {
                    throw IllegalStateException("La caja abierta no tiene un turno válido asociado.")
                }
                val sesionRef = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId).document(sesionId)
                val sesionSnap = tx.get(sesionRef)

                val ventasPorMetodo = mapaVentasPorMetodo(puntero.data)
                val abonosPorMetodo = mapaVentasPorMetodo(puntero.data, "abonosPorMetodo")
                val ingresos = (puntero.get("ingresos") as? Number)?.toDouble() ?: 0.0
                val retiros = (puntero.get("retiros") as? Number)?.toDouble() ?: 0.0
                val devolucionesEfectivo = (puntero.get("devolucionesEfectivo") as? Number)?.toDouble() ?: 0.0
                val fondoInicial = (puntero.get("fondoInicial") as? Number)?.toDouble() ?: 0.0
                val esperado = estadoCajaObj.efectivoEsperado
                val diferencia = efectivoContado - esperado

                val aperturaMs = (sesionSnap.get("aperturaMs") as? Number)?.toLong()
                    ?: (puntero.get("aperturaMs") as? Number)?.toLong()
                    ?: ahoraMs

                val tzLima = ZonaComercial.horaria()
                val calApertura = Calendar.getInstance(tzLima).apply { timeInMillis = aperturaMs }
                val calAhora = Calendar.getInstance(tzLima).apply { timeInMillis = ahoraMs }

                // Si se está cerrando en una fecha calendario posterior a la de apertura:
                val esCierreDeOtroDia = (calAhora.get(Calendar.YEAR) > calApertura.get(Calendar.YEAR)) ||
                    (calAhora.get(Calendar.YEAR) == calApertura.get(Calendar.YEAR) &&
                     calAhora.get(Calendar.DAY_OF_YEAR) > calApertura.get(Calendar.DAY_OF_YEAR))

                // Regla contable de farmacia: Si se cierra al día siguiente, la fecha contable
                // del turno pertenece al día en que se abrió, asignándole la hora final de esa jornada (23:59:59).
                val (cierreMsContable, cierreLegibleContable) = if (esCierreDeOtroDia && aperturaMs > 0L) {
                    val calFinalJornada = Calendar.getInstance(tzLima).apply {
                        timeInMillis = aperturaMs
                        set(Calendar.HOUR_OF_DAY, 23)
                        set(Calendar.MINUTE, 59)
                        set(Calendar.SECOND, 59)
                        set(Calendar.MILLISECOND, 999)
                    }
                    val finMs = calFinalJornada.timeInMillis
                    finMs to fmtLegible().format(Date(finMs))
                } else {
                    ahoraMs to fmtLegible().format(Date(ahoraMs))
                }

                val observacionesFinales = if (esCierreDeOtroDia) {
                    val fechaAbreStr = fmtLegible().format(Date(aperturaMs))
                    val fechaRealStr = fmtLegible().format(Date(ahoraMs))
                    val notaExtemporanea = "[Cierre de jornada anterior: abierto $fechaAbreStr, liquidado físicamente el $fechaRealStr]"
                    if (observaciones.isNotBlank()) "$notaExtemporanea ${observaciones.trim()}" else notaExtemporanea
                } else {
                    observaciones.trim()
                }

                val cierreData = mapOf(
                    "estado" to CajaSesion.ESTADO_CERRADA,
                    "cajaId" to cajaId,
                    "cierreMs" to cierreMsContable,
                    "cierreLegible" to cierreLegibleContable,
                    "cierreExtemporaneo" to esCierreDeOtroDia,
                    "cierreFisicoRealMs" to ahoraMs,
                    "cierreFisicoRealLegible" to fmtLegible().format(Date(ahoraMs)),
                    "cerradoPorId" to cIdLimpio.ifBlank { SessionManager.idCajera },
                    "cerradoPorNombre" to SessionManager.nombreUsuario,
                    "efectivoContado" to efectivoContado,
                    "efectivoEsperado" to esperado,
                    "diferenciaEfectivo" to diferencia,
                    "observaciones" to observacionesFinales,
                    // Desglose billete/moneda: permite re-contar y auditar después.
                    "conteoDenominaciones" to conteoDenominaciones.filterValues { it > 0 },
                    // Foto final del turno completo (para reportes sin recalcular)
                    "ventasPorMetodo" to ventasPorMetodo,
                    "abonosPorMetodo" to abonosPorMetodo,
                    "totalVentas" to ventasPorMetodo.values.sum(),
                    "totalVentasCierre" to ventasPorMetodo.values.sum(),
                    "efectivoEsperadoCierre" to esperado,
                    "diferenciaEfectivoCierre" to diferencia,
                    "ingresos" to ingresos,
                    "retiros" to retiros,
                    "devolucionesEfectivo" to devolucionesEfectivo,
                    "cantidadVentas" to ((puntero.get("cantidadVentas") as? Number)?.toInt() ?: 0),
                    "cantidadDevoluciones" to ((puntero.get("cantidadDevoluciones") as? Number)?.toInt() ?: 0)
                )
                tx.update(sesionRef, cierreData)
                tx.set(
                    pointerRef,
                    mapOf(
                        "estado" to CajaSesion.ESTADO_CERRADA,
                        "sesionId" to "",
                        "cajaId" to cajaId,
                        "cajeroId" to cIdLimpio,
                        "abiertoPorId" to "",
                        "fondoInicial" to 0.0,
                        "aperturaMs" to 0L,
                        "abiertoPorNombre" to "",
                        "ventasPorMetodo" to emptyMap<String, Double>(),
                        "abonosPorMetodo" to emptyMap<String, Double>(),
                        "ingresos" to 0.0,
                        "retiros" to 0.0,
                        "devolucionesEfectivo" to 0.0,
                        "cantidadVentas" to 0,
                        "cantidadDevoluciones" to 0
                    )
                )
                sesionResultado = CajaSesion(
                    id = sesionId,
                    estado = CajaSesion.ESTADO_CERRADA,
                    cajaId = cajaId,
                    fondoInicial = (sesionSnap.get("fondoInicial") as? Number)?.toDouble() ?: fondoInicial,
                    aperturaMs = aperturaMs,
                    aperturaLegible = sesionSnap.getString("aperturaLegible") ?: (puntero.getString("aperturaLegible") ?: ""),
                    abiertoPorId = sesionSnap.getString("abiertoPorId") ?: "",
                    abiertoPorNombre = sesionSnap.getString("abiertoPorNombre") ?: (puntero.getString("abiertoPorNombre") ?: ""),
                    cierreMs = cierreMsContable,
                    cierreLegible = cierreLegibleContable,
                    cierreExtemporaneo = esCierreDeOtroDia,
                    cierreFisicoRealMs = ahoraMs,
                    cierreFisicoRealLegible = fmtLegible().format(Date(ahoraMs)),
                    cerradoPorId = cIdLimpio.ifBlank { SessionManager.idCajera },
                    cerradoPorNombre = SessionManager.nombreUsuario,
                    efectivoContado = efectivoContado,
                    efectivoEsperado = esperado,
                    diferenciaEfectivo = diferencia,
                    observaciones = observacionesFinales,
                    conteoDenominaciones = conteoDenominaciones.filterValues { it > 0 },
                    ventasPorMetodo = ventasPorMetodo,
                    abonosPorMetodo = abonosPorMetodo,
                    totalVentas = ventasPorMetodo.values.sum(),
                    ingresos = ingresos,
                    retiros = retiros,
                    devolucionesEfectivo = devolucionesEfectivo,
                    cantidadVentas = ((puntero.get("cantidadVentas") as? Number)?.toInt() ?: 0),
                    cantidadDevoluciones = ((puntero.get("cantidadDevoluciones") as? Number)?.toInt() ?: 0)
                )
            }.await()
            val resultadoFinal = sesionResultado
                ?: return Result.failure(IllegalStateException("No se pudo completar el cierre de caja."))
            Result.success(resultadoFinal)
        } catch (e: Exception) {
            Log.e(TAG, "Error cerrando caja: ${e.message}", e)
            Result.failure(e)
        }
    }

    // ───────────────────────────── PARSERS ─────────────────────────────

    fun parseEstadoCaja(data: Map<String, Any>?): EstadoCaja = Companion.parseEstadoCaja(data)

    fun parseMovimiento(id: String, data: Map<String, Any>?): MovimientoCaja? {
        if (data == null) return null
        return MovimientoCaja(
            id = id,
            tipo = data["tipo"] as? String ?: "",
            direccion = data["direccion"] as? String ?: "",
            observacion = data["observacion"] as? String ?: "",
            metodoTipo = data["metodoTipo"] as? String ?: "",
            metodoNombre = data["metodoNombre"] as? String ?: "",
            monto = (data["monto"] as? Number)?.toDouble() ?: 0.0,
            motivo = data["motivo"] as? String ?: "",
            referenciaId = data["referenciaId"] as? String ?: "",
            referenciaNumero = data["referenciaNumero"] as? String ?: "",
            cajaSesionId = data["cajaSesionId"] as? String ?: "",
            cajaId = data["cajaId"] as? String ?: "",
            usuarioId = data["usuarioId"] as? String ?: "",
            usuarioNombre = data["usuarioNombre"] as? String ?: "",
            fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L
        )
    }

    // ───────────────────────────── AUDITORÍA HISTÓRICA DE CAJA ─────────────────────────────

    fun parseSesion(id: String, data: Map<String, Any>?): CajaSesion? {
        if (data == null || id.startsWith("actual")) return null
        val ventasPorMetodo = mapaVentasPorMetodo(data)
        return CajaSesion(
            id = id,
            estado = data["estado"] as? String ?: CajaSesion.ESTADO_CERRADA,
            fondoInicial = (data["fondoInicial"] as? Number)?.toDouble() ?: 0.0,
            aperturaMs = (data["aperturaMs"] as? Number)?.toLong() ?: 0L,
            aperturaLegible = data["aperturaLegible"] as? String ?: "",
            abiertoPorId = data["abiertoPorId"] as? String ?: "",
            abiertoPorNombre = data["abiertoPorNombre"] as? String ?: "",
            cajaId = data["cajaId"] as? String ?: "",
            cierreMs = (data["cierreMs"] as? Number)?.toLong() ?: 0L,
            cierreLegible = data["cierreLegible"] as? String ?: "",
            cierreExtemporaneo = data["cierreExtemporaneo"] as? Boolean ?: false,
            cierreFisicoRealMs = (data["cierreFisicoRealMs"] as? Number)?.toLong() ?: 0L,
            cierreFisicoRealLegible = data["cierreFisicoRealLegible"] as? String ?: "",
            cerradoPorId = data["cerradoPorId"] as? String ?: "",
            cerradoPorNombre = data["cerradoPorNombre"] as? String ?: "",
            efectivoContado = (data["efectivoContado"] as? Number)?.toDouble() ?: 0.0,
            efectivoEsperado = (data["efectivoEsperado"] as? Number)?.toDouble() ?: 0.0,
            diferenciaEfectivo = (data["diferenciaEfectivo"] as? Number)?.toDouble() ?: 0.0,
            observaciones = data["observaciones"] as? String ?: "",
            conteoDenominaciones = (data["conteoDenominaciones"] as? Map<*, *>)
                ?.mapNotNull { (k, v) ->
                    val cant = (v as? Number)?.toInt() ?: 0
                    if (k != null && cant > 0) k.toString() to cant else null
                }?.toMap() ?: emptyMap(),
            ventasPorMetodo = ventasPorMetodo,
            abonosPorMetodo = mapaVentasPorMetodo(data, "abonosPorMetodo"),
            totalVentas = (data["totalVentas"] as? Number)?.toDouble() ?: ventasPorMetodo.values.sum(),
            ingresos = (data["ingresos"] as? Number)?.toDouble() ?: 0.0,
            retiros = (data["retiros"] as? Number)?.toDouble() ?: 0.0,
            devolucionesEfectivo = (data["devolucionesEfectivo"] as? Number)?.toDouble() ?: 0.0,
            cantidadVentas = (data["cantidadVentas"] as? Number)?.toInt() ?: 0,
            cantidadDevoluciones = (data["cantidadDevoluciones"] as? Number)?.toInt() ?: 0,
            totalVentasCierre = (data["totalVentasCierre"] as? Number)?.toDouble() ?: 0.0,
            efectivoEsperadoCierre = (data["efectivoEsperadoCierre"] as? Number)?.toDouble() ?: 0.0,
            diferenciaEfectivoCierre = (data["diferenciaEfectivoCierre"] as? Number)?.toDouble() ?: 0.0
        )
    }

    /**
     * Escucha en vivo el historial de turnos de caja (aperturas, cierres, arqueos).
     * Muestra las sesiones cerradas y la sesión activa en orden cronológico inverso.
     * Permite filtrar por cajero para mantener el aislamiento estricto por cajero (R1/R3).
     */
    fun observarHistorialSesiones(limite: Int = 50, cajeroId: String? = null): Flow<List<CajaSesion>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val ref = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId)
            .orderBy("aperturaMs", Query.Direction.DESCENDING)
            .limit((limite + 20).toLong())
        val reg = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando historial de sesiones de caja: ${err.message}", err)
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            val lista = snap?.documents?.mapNotNull { doc ->
                if (doc.id.startsWith("actual")) null else parseSesion(doc.id, doc.data)
            }?.filter { sesion ->
                val cid = cajeroId?.trim()
                if (cid.isNullOrBlank()) true else sesion.abiertoPorId == cid
            }?.take(limite) ?: emptyList()
            trySend(lista)
        }
        awaitClose { reg.remove() }
    }

    /**
     * Consulta de una sola lectura el detalle analítico de un turno cerrado:
     * ventas por hora, movimientos manuales (ingresos/egresos) y devoluciones.
     */
    suspend fun obtenerDetalleTurnoCerrado(
        sesionId: String
    ): Result<com.app.administradorfarmadon.ventas.cierrecaja.logica.DetalleTurnoCerrado> {
        val (farmaciaId, sucursalId) = ids()
            ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (sesionId.isBlank()) {
            return Result.success(com.app.administradorfarmadon.ventas.cierrecaja.logica.DetalleTurnoCerrado())
        }
        return try {
            val ventasSnap = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
                .whereEqualTo("cajaSesionId", sesionId)
                .get()
                .await()
            val movsSnap = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId)
                .whereEqualTo("cajaSesionId", sesionId)
                .get()
                .await()
            val devsSnap = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)
                .whereEqualTo("cajaSesionId", sesionId)
                .get()
                .await()

            val ventas = ventasSnap.documents.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                val fechaRaw = d["fechaHoraMs"]
                val fechaMs = when (fechaRaw) {
                    is Number -> fechaRaw.toLong()
                    is com.google.firebase.Timestamp -> fechaRaw.toDate().time
                    else -> 0L
                }
                com.app.administradorfarmadon.ventas.cierrecaja.logica.ResumenVentaTurno(
                    id = doc.id,
                    numeroCompleto = (d["numeroCompleto"] as? String).orEmpty(),
                    total = (d["total"] as? Number)?.toDouble() ?: 0.0,
                    totalItems = (d["totalItems"] as? Number)?.toInt() ?: 0,
                    fechaHoraMs = fechaMs,
                    estado = (d["estado"] as? String).orEmpty().ifBlank { "COMPLETADA" }
                )
            }.sortedBy { it.fechaHoraMs }

            val movimientosManuales = movsSnap.documents.mapNotNull { doc ->
                parseMovimiento(doc.id, doc.data)
            }.filter {
                it.tipo == MovimientoCaja.TIPO_INGRESO ||
                    it.tipo == MovimientoCaja.TIPO_RETIRO ||
                    it.tipo == MovimientoCaja.AJUSTE_SUMA ||
                    it.tipo == MovimientoCaja.AJUSTE_RESTA
            }.sortedBy { it.fechaMs }

            val devoluciones = devsSnap.documents.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                val fechaRaw = d["fechaMs"]
                val fechaMs = when (fechaRaw) {
                    is Number -> fechaRaw.toLong()
                    is com.google.firebase.Timestamp -> fechaRaw.toDate().time
                    else -> 0L
                }
                val ventaNuevaNum = (d["ventaNuevaNumero"] as? String).orEmpty()
                val tipoDoc = when {
                    ventaNuevaNum.isNotBlank() -> "CAMBIO_PRODUCTO"
                    (d["tipoDocumento"] as? String).equals("ANULACION", ignoreCase = true) -> "ANULACION"
                    else -> (d["tipoDocumento"] as? String).orEmpty().ifBlank { "DEVOLUCION" }
                }
                com.app.administradorfarmadon.ventas.cierrecaja.logica.ResumenDevolucionTurno(
                    id = doc.id,
                    numeroVenta = (d["numeroVenta"] as? String).orEmpty(),
                    montoReembolso = (d["montoReembolso"] as? Number)?.toDouble() ?: 0.0,
                    metodoReembolso = (d["metodoReembolso"] as? String).orEmpty().ifBlank { "EFECTIVO" },
                    motivo = (d["motivo"] as? String).orEmpty(),
                    tipoDevolucion = tipoDoc,
                    fechaMs = fechaMs
                )
            }.sortedBy { it.fechaMs }

            Result.success(
                com.app.administradorfarmadon.ventas.cierrecaja.logica.DetalleTurnoCerrado(
                    sesionId = sesionId,
                    cargando = false,
                    ventas = ventas,
                    movimientosManuales = movimientosManuales,
                    devoluciones = devoluciones
                )
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo detalle de turno $sesionId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Regla R3/R12: Las cajas de jornadas anteriores NO se cierran automáticamente con diferencia 0 ficticia.
     * El usuario debe realizar el arqueo formal con conteo físico en la pantalla de Cierre de Caja.
     */
    suspend fun verificarYCerrarTurnoDiaAnterior(): Boolean {
        // Operación deshabilitada por regla de producto: la caja debe ser cerrada formalmente por el personal con conteo físico.
        return false
    }
}
