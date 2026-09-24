package com.app.administradorfarmadon.ventas.cierrecaja.historial.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import kotlinx.coroutines.flow.Flow

/**
 * Gestor del historial de sesiones de caja (R1, R8).
 */
class GestorHistorialCaja(
    private val cajaRepository: CajaRepository = CajaRepository()
) {
    fun observarHistorial(limite: Int = 50): Flow<List<CajaSesion>> {
        val cajeroId = SessionManager.idCajera
        return cajaRepository.observarHistorialSesiones(limite, cajeroId = cajeroId)
    }
}
