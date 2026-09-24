package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Regla pura del plazo configurable para aceptar devoluciones (R1, R3, R17).
 *
 * Una sola verdad del plazo: usada por la lista, la selección y el registro.
 * Nace en 0 (sin límite) para que ninguna sede cambie su comportamiento hasta que lo active.
 */
object ReglaPlazoDevolucion {

    data class Evaluacion(
        val dentroDePlazo: Boolean,
        val mensajeBloqueo: String? = null
    )

    /**
     * Evalúa si una venta está dentro del plazo permitido para devoluciones.
     *
     * @param ventaFechaMs Milisegundos de la fecha de la venta.
     * @param plazoDias Plazo en días configurado para la sede (0 = sin límite).
     * @param ahoraMs Milisegundos del instante actual (por defecto HoraServidor.ahoraMs()).
     */
    fun evaluar(
        ventaFechaMs: Long,
        plazoDias: Int,
        ahoraMs: Long = HoraServidor.ahoraMs()
    ): Evaluacion {
        // 0 = sin límite (nace así, nada cambia hasta que cada farmacia lo active)
        if (plazoDias <= 0) {
            return Evaluacion(dentroDePlazo = true)
        }

        val diferenciaMs = ahoraMs - ventaFechaMs
        if (diferenciaMs <= 0L) {
            return Evaluacion(dentroDePlazo = true)
        }

        val diasTranscurridos = diferenciaMs.toDouble() / TimeUnit.DAYS.toMillis(1L).toDouble()
        if (diasTranscurridos <= plazoDias.toDouble()) {
            return Evaluacion(dentroDePlazo = true)
        }

        val fechaStr = try {
            SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(ventaFechaMs))
        } catch (_: Exception) { "" }

        val mensajeExacto = "Esta venta es del $fechaStr; las devoluciones se aceptan hasta $plazoDias día(s) después de la compra."
        return Evaluacion(dentroDePlazo = false, mensajeBloqueo = mensajeExacto)
    }

    fun evaluar(
        venta: Venta,
        plazoDias: Int,
        ahoraMs: Long = HoraServidor.ahoraMs()
    ): Evaluacion {
        return evaluar(venta.fechaHoraMs, plazoDias, ahoraMs)
    }
}
