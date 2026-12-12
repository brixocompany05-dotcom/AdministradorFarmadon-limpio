package com.app.administradorfarmadon.clientes.modelo

/**
 * Configuración del programa de puntos / fidelización de la farmacia (R12).
 *
 * Vive en `farmacias/{farmaciaId}.fidelizacion` para compartirse entre todas
 * las sedes de la farmacia. Nace apagado (`activo = false`) para que las
 * boticas que no lo usen operen con cero fricción; si el dueño lo activa,
 * acumula y permite canjear en caja automáticamente.
 */
data class FidelizacionConfig(
    val activo: Boolean = false,
    /** Monto de compra neta requerido para ganar 1 punto (en la moneda de la farmacia). */
    val montoPorPunto: Double = 10.0,
    /** Mínimo de puntos acumulados para habilitar canje en caja. */
    val puntosMinimosCanje: Long = 20L,
    /** Descuento obtenido por cada punto canjeado (en la moneda de la farmacia). */
    val valorCanjePorPunto: Double = 0.25,
    val actualizadoPor: String = "",
    val actualizadoEnMs: Long = 0L
)
