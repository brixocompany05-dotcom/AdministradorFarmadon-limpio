package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.pos.modelo.PosDevolucionConfig
import java.util.Locale

/**
 * Regla única (SSOT) de autorización para devoluciones y cambios en mostrador.
 *
 * Respeta la política real configurada por la sede ([PosDevolucionConfig]):
 * - Quien tiene permiso amplio de dinero (`operarDinero` / dueño / encargado) siempre pasa.
 * - Una cajera de turno normal puede resolver devoluciones de sus ventas o de otro turno
 *   salvo que la sede exija autorización expresa de encargado o supere el monto tope.
 */
object ReglaAutorizacionDevolucion {

    data class Evaluacion(
        val autorizado: Boolean,
        val mensajeBloqueo: String? = null
    )

    fun evaluar(
        config: PosDevolucionConfig,
        montoReembolso: Double,
        rolUsuario: String,
        simboloMoneda: String = "S/"
    ): Evaluacion {
        if (PuertaDueno.puedeOperarDinero(rolUsuario)) {
            return Evaluacion(autorizado = true)
        }
        if (config.exigirAutorizacionEncargado) {
            return Evaluacion(
                autorizado = false,
                mensajeBloqueo = "Esta sede exige autorización de encargado o administrador para registrar devoluciones."
            )
        }
        if (config.montoTopeSinAutorizacion > 0.0 && montoReembolso > config.montoTopeSinAutorizacion + 0.009) {
            val sim = simboloMoneda.ifBlank { "S/" }
            val montoFmt = String.format(Locale.US, "%.2f", montoReembolso)
            val topeFmt = String.format(Locale.US, "%.2f", config.montoTopeSinAutorizacion)
            return Evaluacion(
                autorizado = false,
                mensajeBloqueo = "El monto ($sim $montoFmt) supera el tope sin encargado ($sim $topeFmt). Pide apoyo de un supervisor o usa cambio por producto."
            )
        }
        return Evaluacion(autorizado = true)
    }

    /** Lanza excepción explícita cuando la operación no cumple la política vigente de la sede. */
    fun exigirAutorizacion(
        config: PosDevolucionConfig,
        montoReembolso: Double,
        rolUsuario: String,
        simboloMoneda: String = "S/"
    ) {
        val eval = evaluar(config, montoReembolso, rolUsuario, simboloMoneda)
        if (!eval.autorizado) {
            throw IllegalStateException(
                eval.mensajeBloqueo ?: "Operación reservada a encargado o administrador."
            )
        }
    }
}
