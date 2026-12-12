package com.app.administradorfarmadon.ventas.cierrecaja.historial.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

/**
 * Reglas puras del historial de turnos dentro del POS.
 */
object HistorialCajaReglas {
    /**
     * En el POS cada persona solo debe ver sus propios turnos, incluso si tiene
     * rol de administrador o dueño. Si el ID de sesión está vacío, retorna null
     * para evitar abrir una lectura sin filtro de toda la sucursal.
     */
    fun idCajeroPermitidoEnPos(idCajeroSesion: String): String? =
        idCajeroSesion.trim().takeIf { it.isNotBlank() }
}

/**
 * Gestor del historial personal de sesiones de caja dentro del POS (R1, R8).
 * Muestra únicamente los turnos del usuario autenticado en el mostrador;
 * la auditoría global de turnos por cajero vive en Analítica y Reportes → Cajas.
 */
class GestorHistorialCaja(
    private val cajaRepository: CajaRepository = CajaRepository()
) {
    fun esEncargado(): Boolean = false

    fun observarHistorial(limite: Int = 50): Flow<List<CajaSesion>> {
        val cajeroId = HistorialCajaReglas.idCajeroPermitidoEnPos(SessionManager.idCajera)
            ?: return flowOf(emptyList())
        return cajaRepository.observarHistorialSesiones(limite, cajeroId = cajeroId)
    }
}
