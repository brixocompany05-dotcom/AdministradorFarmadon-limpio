package com.app.administradorfarmadon.ventas.compartido.modelo

/**
 * Puerta única del Punto de Venta (R1/R3/R8/R12).
 *
 * Solo lo que la cajera necesita para cobrar HOY: emisor fiscal, métodos de
 * pago, reglas POS guardadas y caja abierta. Farmacia, suscripción, sede y
 * series viven en la administración, no en el mostrador.
 */
data class ChecklistAperturaSede(
    val emisorFiscalCompleto: Boolean = false,
    val emisorRuc: String = "",
    val metodosPagoConfigurados: Boolean = false,
    val cantidadMetodosActivos: Int = 0,
    val posConfigGuardado: Boolean = false,
    val posConfigDetalle: String = "",
    val cajaAbierta: Boolean = false,
    val cajaDetalle: String = "",
    val cajaPendienteDeCierreAnterior: Boolean = false,
    val fechaCajaPendiente: String = ""
) {
    val totalRequisitos: Int = 4

    val cajaOperativaHoy: Boolean
        get() = cajaAbierta && !cajaPendienteDeCierreAnterior

    val totalCompletados: Int
        get() = listOf(
            emisorFiscalCompleto,
            metodosPagoConfigurados,
            posConfigGuardado,
            cajaOperativaHoy
        ).count { it }

    val todoListo: Boolean
        get() = emisorFiscalCompleto &&
                metodosPagoConfigurados &&
                posConfigGuardado &&
                cajaOperativaHoy

    fun obtenerItems(): List<ItemChecklistApertura> = listOf(
        ItemChecklistApertura(
            clave = "EMISOR",
            titulo = "Emisor Fiscal SUNAT",
            completado = emisorFiscalCompleto,
            detalle = if (emisorFiscalCompleto) "RUC $emisorRuc verificado con APISUNAT" else "Falta completar o verificar credenciales APISUNAT",
            rutaNavegacion = "facturacion_emisor",
            textoAccion = "Configurar Emisor"
        ),
        ItemChecklistApertura(
            clave = "METODOS",
            titulo = "Métodos de Pago Activos",
            completado = metodosPagoConfigurados,
            detalle = if (metodosPagoConfigurados) "$cantidadMetodosActivos método(s) activo(s)" else "Sin métodos de pago activos para cobrar",
            rutaNavegacion = "config_metodos_pago",
            textoAccion = "Activar Métodos"
        ),
        ItemChecklistApertura(
            clave = "POS_CONFIG",
            titulo = "Reglas de Venta y Caja (POS)",
            completado = posConfigGuardado,
            detalle = if (posConfigGuardado) posConfigDetalle.ifBlank { "Reglas vigentes guardadas en BD" } else "Borrador sin guardar — Guarda para operar",
            rutaNavegacion = "config_pos",
            textoAccion = "Guardar Reglas"
        ),
        ItemChecklistApertura(
            clave = "CAJA",
            titulo = if (cajaPendienteDeCierreAnterior) "Caja pendiente de cierre ($fechaCajaPendiente)" else "Apertura de Caja",
            completado = cajaOperativaHoy,
            detalle = when {
                cajaPendienteDeCierreAnterior -> "Existe una caja abierta del $fechaCajaPendiente. Debes cerrarla en Cierre de Caja para operar hoy."
                cajaAbierta -> cajaDetalle.ifBlank { "Turno abierto" }
                else -> "Caja física cerrada para este turno"
            },
            rutaNavegacion = "caja",
            textoAccion = if (cajaPendienteDeCierreAnterior) "Cerrar Turno Pendiente" else "Abrir Caja"
        )
    )
}

data class ItemChecklistApertura(
    val clave: String,
    val titulo: String,
    val completado: Boolean,
    val detalle: String,
    val rutaNavegacion: String?,
    val textoAccion: String?
)
