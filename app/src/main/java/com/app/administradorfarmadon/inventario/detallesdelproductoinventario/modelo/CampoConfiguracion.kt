package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo

/**
 * Qué ajuste de configuración tocó la persona en el panel del producto.
 *
 * Es la INTENCIÓN del guardado, no el valor: dice qué campo se debe escribir.
 * Con ella el repositorio actualiza solo ese ajuste dentro de la transacción y
 * conserva los demás como están en el servidor, para que dos personas editando
 * la misma ficha no se borren el trabajo (R9/R26).
 */
enum class CampoConfiguracion {
    /** Ubicación principal en el almacén. */
    UBICACION,

    /** Segunda ubicación (respaldo). */
    UBICACION_SECUNDARIA,

    /** Mínimo de stock para avisar. */
    STOCK_MINIMO,

    /** Días de aviso previo al vencimiento. */
    VENCIMIENTO,

    /** Si sale primero lo próximo a vencer (FEFO). */
    FEFO,

    /** Código de barras o código interno del producto. */
    CODIGO,

    /** Habilitado o pausado para la venta. */
    ACTIVO
}
