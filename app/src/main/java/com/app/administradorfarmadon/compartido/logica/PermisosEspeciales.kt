package com.app.administradorfarmadon.compartido.logica

/**
 * Claves canónicas de los permisos especiales de un colaborador.
 *
 * Los módulos del plan deciden qué aparece en el menú lateral. Estos permisos
 * deciden qué puede hacer la persona dentro de Configuración y en las
 * operaciones que mueven dinero. Viven en una sola lista para que el formulario
 * de Personal, la sesión y las puertas de escritura hablen el mismo idioma.
 */
object PermisosEspeciales {

    /** Crear, editar, suspender y dar de baja colaboradores. */
    const val GESTIONAR_PERSONAL = "gestionar_personal"

    /** Crear, editar y suspender sedes y sucursales. */
    const val GESTIONAR_SEDES = "gestionar_sedes"

    /** Cambiar reglas de venta, descuentos, comprobantes y caja. */
    const val CONFIGURAR_POS = "configurar_pos"

    /** Cambiar medios de cobro y pago de la farmacia. */
    const val CONFIGURAR_PAGOS = "configurar_pagos"

    /** Editar emisor, series y datos fiscales de facturación. */
    const val CONFIGURAR_FACTURACION = "configurar_facturacion"

    /** Anular ventas, registrar devoluciones, ver costos y ajustar stock. */
    const val OPERAR_DINERO = "operar_dinero"

    /** Enviar y confirmar traslados de mercadería entre sucursales (requiere acceso a Inventario). */
    const val TRASLADAR_STOCK = "trasladar_stock"

    /** Todas las claves, en el orden en que se muestran en el formulario. */
    val TODAS: List<String> = listOf(
        GESTIONAR_PERSONAL,
        GESTIONAR_SEDES,
        CONFIGURAR_POS,
        CONFIGURAR_PAGOS,
        CONFIGURAR_FACTURACION,
        OPERAR_DINERO,
        TRASLADAR_STOCK
    )
}
