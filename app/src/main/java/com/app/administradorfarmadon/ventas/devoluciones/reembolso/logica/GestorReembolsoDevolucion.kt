package com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState

/**
 * Gestor de validaciones de negocio y cálculo de liquidación para devoluciones y reembolsos (R1, R3, R8).
 * Todo procede directo con los candados vigentes (motivo, topes, turno, efectivo).
 */
class GestorReembolsoDevolucion {

    sealed class EvaluacionDevolucion {
        object ProcederDirecto : EvaluacionDevolucion()
        data class Bloqueado(val razon: String) : EvaluacionDevolucion()
    }

    fun validarPrecondiciones(uiState: DevolucionesUiState): Result<Unit> {
        val venta = uiState.ventaSeleccionada ?: return Result.failure(IllegalStateException("No hay ninguna venta seleccionada."))
        if (uiState.totalItemsADevolver <= 0) {
            return Result.failure(IllegalStateException("Seleccione al menos un producto y cantidad a devolver."))
        }
        if (!uiState.condicionesCompletas) {
            return Result.failure(IllegalStateException("Marque la condición física de cada producto: apto, abierto, dañado o vencido."))
        }
        if (!CatalogoMotivosCaja.esMotivoDevolucionValido(uiState.motivo)) {
            return Result.failure(IllegalStateException("Seleccione el motivo de la devolución en la lista."))
        }
        val instanciaDeseada = uiState.metodosPagoDisponibles.firstOrNull { it.id == uiState.instanciaReembolsoId }
        if (instanciaDeseada?.tipoId == "TARJETA_POS" || uiState.instanciaReembolsoSeleccionada?.tipoId == "TARJETA_POS") {
            return Result.failure(IllegalStateException("No se puede emitir un reembolso directo a Tarjeta (POS). Las devoluciones con tarjeta deben procesarse a través del operador bancario o reembolsarse en efectivo o billetera digital."))
        }
        if (uiState.instanciaReembolsoSeleccionada == null) {
            return Result.failure(IllegalStateException("Seleccione un método de reembolso válido."))
        }
        if (uiState.efectivoInsuficienteEnCaja) {
            return Result.failure(IllegalStateException("Efectivo insuficiente en caja para realizar el reembolso."))
        }

        val cId = SessionManager.idCajera
        val validacionTurno = ReglaBloqueoTurnoCaja.validarOperacionMutante(uiState.estadoCaja, "procesar devoluciones o reembolsos", cId)
        if (validacionTurno.isFailure) {
            return Result.failure(validacionTurno.exceptionOrNull() ?: IllegalStateException("Turno de caja bloqueado."))
        }
        return Result.success(Unit)
    }

    fun evaluarAprobacion(uiState: DevolucionesUiState): EvaluacionDevolucion {
        val validacion = validarPrecondiciones(uiState)
        if (validacion.isFailure) {
            return EvaluacionDevolucion.Bloqueado(validacion.exceptionOrNull()?.message ?: "Operación bloqueada.")
        }
        return EvaluacionDevolucion.ProcederDirecto
    }
}
