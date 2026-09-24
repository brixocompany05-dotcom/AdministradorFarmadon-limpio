package com.app.administradorfarmadon.ventas.cierrecaja.apertura.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor de apertura de turno de caja (R1, R3, R8, R14).
 * Responsable de validar reglas de apertura, fondo inicial y ejecución directa.
 */
class GestorAperturaCaja(
    private val cajaRepository: CajaRepository = CajaRepository()
) {

    fun validarPrecondiciones(estadoCaja: EstadoCaja, fondoInicial: Double): Result<Unit> {
        if (estadoCaja.esTurnoVencido) {
            return Result.failure(IllegalStateException(ReglaBloqueoTurnoCaja.MENSAJE_BLOQUEO_TURNO_VENCIDO))
        }
        if (estadoCaja.estado == CajaSesion.ESTADO_ABIERTA) {
            return Result.failure(IllegalStateException("La caja ya se encuentra abierta."))
        }
        if (fondoInicial < 0.0) {
            return Result.failure(IllegalArgumentException("El fondo inicial no puede ser negativo."))
        }
        return Result.success(Unit)
    }

    suspend fun abrirCaja(
        fondoInicial: Double
    ): Result<CajaSesion> = withContext(Dispatchers.IO) {
        val cajeroId = SessionManager.idCajera
        val cajeroNombre = SessionManager.nombreUsuario
        cajaRepository.abrirCaja(fondoInicial, cajeroId = cajeroId, cajeroNombre = cajeroNombre)
    }
}
