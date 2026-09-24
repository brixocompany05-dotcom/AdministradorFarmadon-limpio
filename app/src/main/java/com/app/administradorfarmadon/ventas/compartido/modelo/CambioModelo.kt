package com.app.administradorfarmadon.ventas.compartido.modelo

/**
 * MODELO DEL ACTO DE CAMBIO (decisión del dueño 2026-09-07).
 *
 * Un cambio NO es un documento nuevo: es Nota de Crédito + Boleta nueva
 * vinculadas, ejecutadas en ese orden. Cada documento guarda su verdad
 * (método, monto, fecha); el neto solo se MUESTRA para que el cajero sepa
 * qué cobra o devuelve, y solo como número único cuando ambas patas usan
 * el mismo método (si difieren, mostrar un neto único mentiría).
 */
data class ItemCambioNuevo(
    val productoId: String = "",
    val nombreProducto: String = "",
    val presentacionId: String = "",
    val presentacionNombre: String = "",
    val cantidad: Int = 1,
    /** Precio vivo de HOY (se revalida al confirmar; nunca el de ayer). */
    val precioUnitario: Double = 0.0,
    val requiereReceta: Boolean = false,
    val recetaVerificada: Boolean = false,
    val unidadesPorPresentacion: Double = 1.0
) {
    val subtotal: Double
        get() = kotlin.math.round(precioUnitario * cantidad * 100.0) / 100.0
}

/** Neto visible del acto de cambio, desglosado por método. */
data class NetoCambio(
    /** Lo que sale por la devolución (monto + método reales). */
    val montoDevuelto: Double = 0.0,
    val metodoDevuelto: String = "",
    /** Lo que entra por la venta nueva (monto + método reales). */
    val montoNuevo: Double = 0.0,
    val metodoNuevo: String = "",
    /** Solo válido si ambas patas usan el mismo método. */
    val esNetoUnico: Boolean = false,
    /** Positivo = cobra al cliente; negativo = devuelve; 0 = parejo. */
    val netoMismoMetodo: Double = 0.0
) {
    /**
     * Resumen visible de la diferencia (nuevo − devuelto). Solo lectura para
     * la liquidación: cada pata conserva su método y monto reales arriba.
     */
    val montoDiferencia: Double
        get() = kotlin.math.round((montoNuevo - montoDevuelto) * 100.0) / 100.0

    /** Hay que cobrarle al cliente. */
    val esCobroAdicional: Boolean get() = montoDiferencia > 0.0

    /** Hay que devolverle al cliente. */
    val esReembolso: Boolean get() = montoDiferencia < 0.0

    /** Etiqueta humana del resumen (el panel la muestra en mayúsculas). */
    val etiquetaNeto: String
        get() = when {
            esCobroAdicional -> "A cobrar"
            esReembolso -> "A devolver"
            else -> "Parejo"
        }
}

/** Resultado del acto de cambio: la NC siempre queda; la venta puede quedar pendiente. */
data class CambioRegistrado(
    val devolucion: DevolucionVenta,
    /** Null = la NC se emitió pero la venta nueva falló: reintentable, nunca a medias. */
    val ventaNueva: Venta? = null,
    /** Verdad del pendiente cuando ventaNueva es null (para mostrar y reintentar). */
    val errorVentaPendiente: String = ""
) {
    val completo: Boolean get() = ventaNueva != null
}
