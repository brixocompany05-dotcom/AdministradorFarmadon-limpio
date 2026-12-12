package com.app.administradorfarmadon.ventas.cierrecaja.movimientos.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Gestor de movimientos manuales e incidencias/ajustes de caja (R1, R3, R8, R14).
 * Todo procede directo con los candados vigentes (turno, topes, motivo).
 */
class GestorMovimientosCaja(
    private val cajaRepository: CajaRepository? = null
) {

    sealed class EvaluacionAjuste {
        object ProcederDirecto : EvaluacionAjuste()
        data class Bloqueado(val razon: String) : EvaluacionAjuste()
    }

    /**
     * Valida si un movimiento manual estándar (Ingreso/Retiro) puede ejecutarse.
     */
    fun validarMovimientoManual(
        estadoCaja: EstadoCaja,
        tipo: String,
        monto: Double,
        motivo: String,
        observacion: String
    ): Result<Unit> {
        val cajeroId = SessionManager.idCajera
        // Declaración de conciliación: el turno vencido pero aún abierto
        // admite ingreso/egreso del propio cajero; ventas y devoluciones no.
        val validacionTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estadoCaja,
            "registrar ingresos o retiros de caja",
            cajeroId,
            permiteVencido = true
        )
        if (validacionTurno.isFailure) {
            return Result.failure(validacionTurno.exceptionOrNull() ?: IllegalStateException("Turno bloqueado."))
        }
        if (monto <= 0.0) {
            return Result.failure(IllegalArgumentException("El monto debe ser mayor a 0."))
        }
        if (!CatalogoMotivosCaja.esMotivoValido(tipo, motivo)) {
            return Result.failure(IllegalArgumentException("Seleccione un motivo válido de la lista."))
        }
        val pideObservacion = motivo.trim().startsWith("Otro", ignoreCase = true)
        if (pideObservacion && observacion.trim().length < 4) {
            return Result.failure(IllegalArgumentException("Explique el detalle de la operación (mínimo 4 caracteres)."))
        }
        return Result.success(Unit)
    }

    /**
     * Registra un ingreso o retiro manual en Firestore.
     */
    suspend fun registrarMovimientoManual(
        tipo: String,
        monto: Double,
        motivo: String,
        observacion: String
    ): Result<MovimientoCaja> = withContext(Dispatchers.IO) {
        val cajeroId = SessionManager.idCajera
        val idemMov = "m_${UUID.randomUUID()}"
        requireNotNull(cajaRepository).registrarMovimientoManual(
            tipo = tipo,
            monto = monto,
            motivo = motivo,
            cajeroId = cajeroId,
            observacion = observacion,
            idempotenciaId = idemMov
        )
    }

    /**
     * Valida un Ajuste de Cierre con los candados vigentes (topes y motivo).
     */
    fun evaluarAjusteCierre(
        estadoCaja: EstadoCaja,
        direccion: String,
        monto: Double,
        motivo: String,
        observacion: String
    ): EvaluacionAjuste {
        val cajeroId = SessionManager.idCajera
        val validacion = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            estadoCaja,
            "registrar ajustes de cierre",
            cajeroId,
            permiteVencido = true
        )
        if (validacion.isFailure) {
            return EvaluacionAjuste.Bloqueado(validacion.exceptionOrNull()?.message ?: "Turno no disponible.")
        }
        if (direccion != MovimientoCaja.AJUSTE_SUMA && direccion != MovimientoCaja.AJUSTE_RESTA) {
            return EvaluacionAjuste.Bloqueado("El ajuste debe indicar si suma a caja o sale de caja.")
        }
        if (monto <= 0.0) {
            return EvaluacionAjuste.Bloqueado("El monto debe ser mayor a 0.")
        }
        if (!CatalogoMotivosCaja.esMotivoValido(MovimientoCaja.TIPO_AJUSTE_CIERRE, motivo)) {
            return EvaluacionAjuste.Bloqueado("Seleccione un motivo válido para el ajuste.")
        }
        if (observacion.trim().length < 4) {
            return EvaluacionAjuste.Bloqueado("El ajuste exige observación: qué se corrigió y por qué (mínimo 4 caracteres).")
        }
        return EvaluacionAjuste.ProcederDirecto
    }

    /**
     * Registra un Ajuste de Cierre en Firestore.
     */
    suspend fun registrarAjusteCierre(
        direccion: String,
        monto: Double,
        motivo: String,
        observacion: String
    ): Result<MovimientoCaja> = withContext(Dispatchers.IO) {
        val cajeroId = SessionManager.idCajera
        val idemMov = "m_${UUID.randomUUID()}"
        requireNotNull(cajaRepository).registrarMovimientoManual(
            tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE,
            monto = monto,
            motivo = motivo,
            cajeroId = cajeroId,
            direccion = direccion,
            observacion = observacion,
            idempotenciaId = idemMov
        )
    }
}
