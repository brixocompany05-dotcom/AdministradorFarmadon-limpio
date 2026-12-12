package com.app.administradorfarmadon.ventas.nuevaventa.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.ventas.compartido.logica.ReglaBloqueoTurnoCaja

/**
 * Guardias repetidas del mostrador: resuelven si la venta está ocupada con otra
 * operación y si el turno permite mutar. Una sola respuesta para no duplicar la regla.
 * La consulta/descarte de una venta en duda también ocupa: evita que un cobro
 * simultáneo imprima dos veces la misma venta (R9/R26).
 *
 * La pausa en segundo plano (suspendiendoVenta) NO bloquea el resto del
 * mostrador: la cajera puede seguir vendiendo mientras la nube confirma la
 * pausa. Solo el botón de pausa se protege de su doble toque.
 */
internal fun NuevaVentaUiState.estaOcupado(): Boolean =
    procesandoCobro || reanudandoVentaId != null ||
        vaciandoCarrito || consultandoVentaEnDuda

/**
 * Motivo por el que el turno bloquea la acción, o null si está permitida.
 * El turno manda: sin turno operativo no hay mutación (R1/R21).
 */
internal fun NuevaVentaUiState.motivoBloqueoTurno(accion: String): String? =
    ReglaBloqueoTurnoCaja.validarOperacionMutante(estadoCaja, accion, SessionManager.idCajera)
        .exceptionOrNull()?.message