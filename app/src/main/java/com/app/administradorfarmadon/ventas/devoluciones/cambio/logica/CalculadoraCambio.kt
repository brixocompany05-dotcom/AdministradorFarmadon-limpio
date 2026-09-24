package com.app.administradorfarmadon.ventas.devoluciones.cambio.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.NetoCambio

/**
 * Delegado de compatibilidad para el cálculo de neto de cambio.
 */
fun calcularNetoCambio(
    montoDevuelto: Double,
    metodoDevuelto: String,
    montoNuevo: Double,
    metodoNuevo: String
): NetoCambio = ConstructorCambio.calcularNeto(montoDevuelto, metodoDevuelto, montoNuevo, metodoNuevo)
