package com.app.administradorfarmadon.navegacion.sidebar.modelo

/**
 * Regla única de "qué ítem del menú sigue encendido" (F1, R18).
 *
 * El menú lateral marca el **módulo dueño** de la ruta visible. Antes solo se
 * encendía cuando la ruta era exactamente el nombre del módulo, así que al
 * crear o editar un producto (o entrar a cualquier subpantalla) la marca se
 * perdía y la persona ya no ubicaba dónde estaba.
 *
 * Cada familia agrupa las rutas que pertenecen a la misma herramienta. Un
 * módulo del menú pertenece a la familia que contiene su código, de modo que
 * el nombre exacto con el que el plan catalogue la herramienta (por ejemplo
 * `analitica` o `analitica_reportes`) no importa: lo que manda es la
 * familia.
 */
private val FAMILIAS_RUTAS: Map<String, Set<String>> = mapOf(
    "inventario" to setOf(
        "inventario",
        "nuevo_producto",
        "editar_producto",
        "inventario_vencimientos",
        "inventario_transferencias"
    ),
    "ventas" to setOf(
        "ventas",
        "ventas_nueva",
        "ventas_dia",
        "ventas_devoluciones",
        "ventas_caja",
        "dispensacion_recetas",
        "recetas",
        "libro_recetas"
    ),
    "punto_venta" to setOf(
        "pos",
        "caja",
        "cierre_caja"
    ),
    "compras" to setOf(
        "compras",
        "compras_reposicion",
        "compras_pedidos",
        "gestion_compras",
        "inventario_compras",
        "compras_proveedores",
        "proveedores",
        "inventario_proveedores",
        "compras_distribuidores",
        "compras_facturas",
        "portal_proveedores"
    ),
    "clientes" to setOf(
        "clientes",
        "clientes_directorio",
        "clientes_crm",
        "clientes_historial"
    ),
    "soporte" to setOf(
        "soporte",
        "soporte_inapp",
        "estado_servicio"
    ),
    "analitica" to setOf(
        "analitica",
        "analitica_reportes",
        "bi",
        "reportes",
        "reportes_dashboard",
        "reportes_caja",
        "reportes_inventario",
        "reportes_fiscal",
        "reportes_ventas",
        "reportes_compras",
        "reportes_clientes",
        "kardex_valorizacion",
        "finanzas"
    ),
    "facturacion" to setOf(
        "facturacion",
        "facturacion_electronica",
        "facturacion_config",
        "facturacion_emisor",
        "config_facturacion"
    ),
    "configuracion" to setOf(
        "configuracion",
        "config_farmacia",
        "marca_blanca",
        "config_metodos_pago",
        "config_pos",
        "reglas_negocio",
        "hardware",
        "config_sucursales",
        "sucursales",
        "config_usuarios",
        "usuarios",
        "config_plan",
        "plan",
        "config_tutoriales"
    )
)

/**
 * Rutas hijas de configuración que se abren a pantalla completa sin menú lateral
 * visible. La raíz `configuracion` / `config_farmacia` conserva el menú lateral
 * normal y solo al entrar a configurar algo en particular se expande a pantalla completa.
 */
val RUTAS_CONFIGURACION_PANTALLA_COMPLETA: Set<String> = setOf(
    "config_metodos_pago",
    "config_pos",
    "reglas_negocio",
    "hardware",
    "config_sucursales",
    "sucursales",
    "config_usuarios",
    "usuarios",
    "config_plan",
    "plan",
    "config_facturacion",
    "facturacion_config",
    "facturacion_emisor",
    "config_tutoriales",
    "config_fiado",
    "config_puntos",
    "cuentas_por_cobrar"
)

val RUTAS_PUNTO_VENTA_POS: Set<String> = setOf(
    "ventas",
    "ventas_nueva",
    "pos"
)

/**
 * Quita los parámetros de una ruta para poder compararla con los nombres
 * conocidos (`editar_producto/{productId}` → `editar_producto`,
 * `nuevo_producto?codigo=7751234` → `nuevo_producto`).
 *
 * @param ruta Ruta del navegador (puede traer parámetros de ruta o de consulta).
 * @return El nombre de la ruta sin sus parámetros.
 */
private fun nombreRuta(ruta: String?): String =
    ruta?.substringBefore('?')?.substringBefore('/')?.trim().orEmpty()

/**
 * Indica si la ruta actual pertenece a una vista de Configuración y por tanto
 * debe presentarse a pantalla completa, sin barra lateral visible.
 */
fun esRutaConfiguracionPantallaCompleta(ruta: String?): Boolean =
    nombreRuta(ruta) in RUTAS_CONFIGURACION_PANTALLA_COMPLETA

/**
 * Indica si la ruta actual corresponde al mostrador de Punto de Venta (POS),
 * donde el botón principal "Cobrar" vive en la esquina inferior derecha.
 */
fun esRutaPuntoVentaPos(ruta: String?): Boolean =
    nombreRuta(ruta) in RUTAS_PUNTO_VENTA_POS

/**
 * Familia a la que pertenece una ruta.
 *
 * @param ruta Ruta del navegador.
 * @return La familia de la ruta; si no se conoce, la propia ruta.
 */
fun familiaDeRuta(ruta: String?): String {
    val nombre = nombreRuta(ruta)
    if (nombre.isBlank()) return ""
    return FAMILIAS_RUTAS.entries.firstOrNull { nombre in it.value }?.key ?: nombre
}

/**
 * Familia a la que pertenece un módulo del menú.
 *
 * @param modulo Código del módulo (el que escribe el plan).
 * @return La familia del módulo; si no se conoce, el propio módulo.
 */
fun familiaDeModulo(modulo: String): String {
    val nombre = modulo.trim()
    if (nombre.isBlank()) return ""
    return FAMILIAS_RUTAS.entries.firstOrNull { nombre in it.value }?.key ?: nombre
}

/**
 * Dice si el módulo del menú debe verse encendido con la ruta visible.
 *
 * @param ruta Ruta actual del navegador (o null si aún no hay).
 * @param modulo Código del módulo del menú.
 * @return true si ese módulo es el dueño de la ruta.
 */
fun esMismoModulo(ruta: String?, modulo: String): Boolean {
    if (nombreRuta(ruta).isBlank() || modulo.isBlank()) return false
    return familiaDeRuta(ruta) == familiaDeModulo(modulo)
}
