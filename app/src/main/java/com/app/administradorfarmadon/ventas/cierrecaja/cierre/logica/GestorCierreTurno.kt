package com.app.administradorfarmadon.ventas.cierrecaja.cierre.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.cierrecaja.logica.CierreCajaUiState
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor de cierre definitivo de turno de caja (R1, R3, R8, R14).
 * Valida la ausencia de ventas en pausa y ejecuta el cierre atómico.
 */
class GestorCierreTurno(
    private val cajaRepository: CajaRepository = CajaRepository()
) {

    fun validarPrecondiciones(uiState: CierreCajaUiState): Result<Unit> {
        if (!uiState.estaAbierta) {
            return Result.failure(IllegalStateException("No hay un turno de caja abierto para cerrar."))
        }
        if (uiState.ventasEnPausa > 0) {
            val n = uiState.ventasEnPausa
            return Result.failure(
                IllegalStateException(
                    "Tienes $n venta${if (n == 1) "" else "s"} en pausa. Córbralas, reanúdalas o elimínalas en Nueva Venta antes de cerrar, para no dejar ventas fantasma."
                )
            )
        }
        return Result.success(Unit)
    }

    suspend fun cerrarTurno(
        uiState: CierreCajaUiState,
        observaciones: String
    ): Result<CajaSesion> = withContext(Dispatchers.IO) {
        val totalContado = uiState.totalContado
        val cajeroId = SessionManager.idCajera

        cajaRepository.cerrarCaja(
            efectivoContado = totalContado,
            observaciones = observaciones,
            cajeroId = cajeroId,
            conteoDenominaciones = uiState.conteoDenominaciones
        )
    }
}
