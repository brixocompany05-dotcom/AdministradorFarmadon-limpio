package com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import java.util.Locale

sealed class ResultadoDescuento {
    data class Exito(
        val nuevoDescuento: Double,
        val mensajeAviso: String? = null
    ) : ResultadoDescuento()

    data class Error(val mensaje: String) : ResultadoDescuento()
}

/**
 * Gestor especializado en el cálculo, validación y ajuste de descuentos en el Punto de Venta.
 */
object GestorDescuentosPos {

    /** Símbolo de la moneda de la sede (R16); "S/" solo como último recurso sin sesión. */
    private fun sim(): String = try {
        com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    } catch (_: Exception) { "S/" }

    /**
     * Valida y calcula la aplicación de un descuento sobre el subtotal según las reglas de la sede.
     */
    fun validarYAplicarDescuento(
        monto: Double,
        subtotal: Double,
        posConfig: PosConfig
    ): ResultadoDescuento {
        val d = kotlin.math.round(monto.coerceAtLeast(0.0) * 100.0) / 100.0
        val pct = if (subtotal > 0.0) (d / subtotal) * 100.0 else 0.0

        if (d > 0.0 && subtotal > 0.0 && d >= subtotal) {
            return ResultadoDescuento.Error(
                "El descuento (${sim()} ${String.format(Locale.US, "%.2f", d)}) no puede ser igual o mayor al subtotal (${sim()} ${String.format(Locale.US, "%.2f", subtotal)}). La venta debe quedar con total mayor a ${sim()} 0.00."
            )
        }

        if (d > 0.0 && posConfig.excedeLimitesDescuento(pct, d)) {
            return ResultadoDescuento.Error(
                "El descuento (${sim()} ${String.format(Locale.US, "%.2f", d)} / ${String.format(Locale.US, "%.1f", pct)}%) supera el tope permitido para esta sede."
            )
        }

        return ResultadoDescuento.Exito(
            nuevoDescuento = d
        )
    }

    /**
     * Calcula el descuento ajustado al tope máximo permitido para el subtotal actual.
     */
    fun calcularAjusteAlTope(subtotal: Double, posConfig: PosConfig): ResultadoDescuento {
        val tope = if (subtotal > 0.0) {
            val maxPorPct = if (posConfig.descuento.maxPct > 0.0) {
                subtotal * (posConfig.descuento.maxPct / 100.0)
            } else {
                Double.MAX_VALUE
            }
            val maxPorMonto = if (posConfig.descuento.maxMonto > 0.0) {
                posConfig.descuento.maxMonto
            } else {
                Double.MAX_VALUE
            }
            kotlin.math.min(
                kotlin.math.min(maxPorPct, maxPorMonto),
                (subtotal - 0.01).coerceAtLeast(0.0)
            )
        } else 0.0

        val mensaje = if (tope <= 0.0) "Descuento retirado: el carrito ya no lo permite."
        else "Descuento ajustado al tope: ${sim()} ${String.format(Locale.US, "%.2f", tope)}."

        return ResultadoDescuento.Exito(
            nuevoDescuento = tope,
            mensajeAviso = mensaje
        )
    }
}
