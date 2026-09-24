package com.app.administradorfarmadon.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import java.util.TimeZone

/**
 * ÚNICA PUERTA de zona horaria comercial (multi-cliente, R6).
 * Antes: "America/Lima" regado en 60+ sitios (un cliente nuevo = cazarlos todos).
 * Ahora: todo día contable, turno, corte y reporte pasa por aquí.
 * La zona nace de la ficha nacional PUBLICADA (login/sidebar la guardan);
 * sin zona publicada = Lima (verdad actual, cero cambio de conducta).
 * Sin mapeos país→zona inventados: la zona la define BrixoPanel por país.
 */
object ZonaComercial {

    const val POR_DEFECTO_ID = "America/Lima"

    /** Id IANA vigente de la farmacia ("" = Lima). */
    fun id(): String {
        val configurada = try { SessionManager.zonaHorariaId.trim() } catch (_: Throwable) { "" }
        return configurada.ifBlank { POR_DEFECTO_ID }
    }

    /** Zona vigente, con paracaídas a Lima si el id guardado fuera inválido. */
    fun horaria(): TimeZone = try {
        TimeZone.getTimeZone(id())
    } catch (_: Exception) {
        TimeZone.getTimeZone(POR_DEFECTO_ID)
    }
}
