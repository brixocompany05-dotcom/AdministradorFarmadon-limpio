package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.ui.graphics.Color
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.soporte.modelo.SoporteEstado
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket

/**
 * Color del estado de una solicitud: único dueño visual del estado en todo
 * el módulo (la bandeja y la cabecera del caso muestran el mismo color para
 * la misma situación).
 *
 * - Verde: ya se resolvió.
 * - Azul: hay un agente atendiéndola ahora mismo.
 * - Ámbar: la pelota está del lado de la farmacia o espera agente.
 * - Gris: cerrada, sin más que hacer.
 *
 * @param ticket Solicitud real.
 */
fun colorEstadoSoporte(ticket: SoporteTicket): Color = when {
    ticket.estaCerradoDefinitivo -> FDColors.TextTertiary
    ticket.estaResuelto -> EstiloApple.verde
    ticket.estadoNormalizado == SoporteEstado.WAITING_CUSTOMER -> EstiloApple.ambar
    ticket.tieneAgenteAsignado -> EstiloApple.acento
    else -> EstiloApple.ambar
}
