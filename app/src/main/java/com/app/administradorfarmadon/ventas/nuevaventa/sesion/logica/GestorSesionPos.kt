package com.app.administradorfarmadon.ventas.nuevaventa.sesion.logica

import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.facturacion.configuracion.datos.EmisorFiscal
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.ChecklistAperturaSede
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja

/**
 * Gestor y calculador de la sesión de mostrador, reglas de sede y checklist de apertura (R1, R3, R8).
 */
object GestorSesionPos {

    /**
     * Calcula reactivamente el estado de preparación de la sede para operar en POS.
     */
    fun calcularChecklist(
        estadoCaja: EstadoCaja,
        posConfig: PosConfig,
        metodosActivos: List<InstanciaPago>,
        emisor: EmisorFiscal?
    ): ChecklistAperturaSede {
        val emisorCompleto = emisor?.estaCompleta == true
        val tieneMetodos = metodosActivos.isNotEmpty()
        // La sede opera desde el primer día con los valores por defecto. Si el
        // dueño todavía no guardó sus preferencias, eso no bloquea el mostrador.
        val posConfigGuardado = true
        val cajaAbierta = estadoCaja.estado == CajaSesion.ESTADO_ABIERTA
        val esDeJornadaAnterior = estadoCaja.esDeJornadaAnterior()
        val fechaCajaAnterior = if (esDeJornadaAnterior) estadoCaja.fechaAperturaLegible() else ""

        return ChecklistAperturaSede(
            emisorFiscalCompleto = emisorCompleto,
            emisorRuc = emisor?.ruc ?: "",
            metodosPagoConfigurados = tieneMetodos,
            cantidadMetodosActivos = metodosActivos.size,
            posConfigGuardado = posConfigGuardado,
            posConfigDetalle = if (posConfig.estaVigente) {
                "Guardado por ${posConfig.actualizadoPorNombre.ifBlank { "el dueño" }}"
            } else {
                "Valores por defecto; puedes ajustarlos en Configuración"
            },
            cajaAbierta = cajaAbierta,
            cajaDetalle = if (cajaAbierta) "Abierta (${estadoCaja.abiertoPorNombre})" else "Cerrada",
            cajaPendienteDeCierreAnterior = esDeJornadaAnterior,
            fechaCajaPendiente = fechaCajaAnterior
        )
    }
}
