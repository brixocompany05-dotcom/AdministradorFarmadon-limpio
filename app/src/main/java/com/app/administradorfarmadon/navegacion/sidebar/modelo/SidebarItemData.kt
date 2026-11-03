package com.app.administradorfarmadon.navegacion.sidebar.modelo

/**
 * Modelo de datos para un item del Sidebar.
 */
data class SidebarItemData(
    val nombre: String = "",
    val modulo: String = "",
    val icono: String = "",
    val categoria: String = "",
    val orden: Int = 0
)

/**
 * Entrada fija de Configuración (decisión BRIXO 14/10).
 *
 * Es la única entrada del menú que no depende del plan, del catálogo ni de
 * la asignación de la persona: siempre está visible y abre la pantalla de
 * configuración general. No pasa por el filtro de permisos a propósito: es
 * la salida (cerrar sesión) y cada tarjeta de esa pantalla defiende lo suyo.
 * El `modulo` es la ruta exacta del NavGraph: si se renombra allá, se
 * renombra aquí (la prueba viva en tablet lo confirma).
 */
val ItemConfiguracionFijo = SidebarItemData(
    nombre = "Configuración",
    modulo = "configuracion",
    icono = "settings",
    categoria = "SISTEMA"
)

/**
 * Módulos que no deben figurar como ítems en el menú del Sidebar porque
 * su gestión oficial vive dentro de la pantalla de Configuración (decisión BRIXO).
 */
val MODULOS_INTERNOS_CONFIGURACION: Set<String> = setOf(
    ItemConfiguracionFijo.modulo, // "configuracion"
    "sucursales",
    "config_sucursales",
    "sedes"
)

/**
 * Filtra los ítems dinámicos del Sidebar para excluir Configuración (que tiene
 * su entrada fija al pie) y Sucursales (que vive dentro de Configuración).
 *
 * @param items Items dinámicos resueltos por el plan.
 * @return Los mismos items sin Configuración ni Sucursales.
 */
fun quitarGemeloConfiguracion(items: List<SidebarItemData>): List<SidebarItemData> =
    items.filterNot { item ->
        item.modulo in MODULOS_INTERNOS_CONFIGURACION ||
        item.nombre.equals("sucursales", ignoreCase = true) ||
        item.nombre.equals("sedes y sucursales", ignoreCase = true)
    }

