package com.app.administradorfarmadon.ventas.ventasdia.anulacion.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor de lógica de negocio para la anulación atómica de ventas (R1, R3, R8, R14).
 * Todo procede directo con los candados vigentes (turno, motivo, estado).
 */
class GestorAnulacionVentaDia(
    private val ventasRepository: VentasRepository = VentasRepository()
) {

    sealed class EvaluacionAnulacion {
        object ProcederDirecto : EvaluacionAnulacion()
        data class Bloqueado(val razon: String) : EvaluacionAnulacion()
    }

    /**
     * Valida precondiciones operativas antes de abrir el flujo de anulación.
     */
    fun validarPrecondiciones(estadoCaja: EstadoCaja, venta: Venta): Result<Unit> {
        val cajeroId = SessionManager.idCajera
        val validacionTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(estadoCaja, "anular comprobantes de venta", cajeroId)
        if (validacionTurno.isFailure) {
            return Result.failure(validacionTurno.exceptionOrNull() ?: IllegalStateException("Turno de caja bloqueado o no disponible."))
        }

        if (venta.cajaSesionId.isNotBlank() && estadoCaja.sesionId.isNotBlank() && venta.cajaSesionId != estadoCaja.sesionId) {
            return Result.failure(
                IllegalStateException(
                    "Esta venta pertenece a un turno de caja ya cerrado. " +
                        "Para no descuadrar el balance de la caja actual, utilice DEVOLUCIÓN (Nota de Crédito) en su lugar."
                )
            )
        }

        if (venta.estado == Venta.ESTADO_ANULADA) {
            return Result.failure(IllegalStateException("La venta '${venta.numeroCompleto}' ya fue anulada previamente."))
        }

        return Result.success(Unit)
    }

    /**
     * Evalúa si la anulación puede proceder con los candados vigentes.
     */
    fun evaluarAprobacion(venta: Venta, motivo: String): EvaluacionAnulacion {
        val motivoLimpio = motivo.trim()
        if (!CatalogoMotivosCaja.esMotivoAnulacionValido(motivoLimpio)) {
            return EvaluacionAnulacion.Bloqueado("Seleccione un motivo válido para la anulación.")
        }
        return EvaluacionAnulacion.ProcederDirecto
    }

    /**
     * Ejecuta la anulación atómica en Firestore con idempotencia blindada.
     */
    suspend fun ejecutarAnulacion(
        ventaId: String,
        motivo: String
    ): Result<Venta> = withContext(Dispatchers.IO) {
        ventasRepository.anularVenta(
            ventaId = ventaId,
            motivo = motivo.trim()
        )
    }
}
