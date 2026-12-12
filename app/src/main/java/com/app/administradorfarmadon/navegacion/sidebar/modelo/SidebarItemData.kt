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
 * Entrada fija del Libro de Control de Recetas, justo encima de Configuración.
 *
 * A diferencia de Configuración, esta NO se muestra siempre: el pie del menú
 * la pinta solo cuando la puerta del Libro autoriza a la persona (dueño,
 * quien opera dinero o farmacéutico con Ventas; ver `PuertaLibroRecetas`).
 * Vive fija —y no como herramienta del catálogo— porque una inspección
 * DIGEMID no puede depender de abrir un turno ni de que el plan catalogue
 * la herramienta: un toque desde cualquier pantalla.
 * El `modulo` es la ruta exacta del NavGraph (familia Ventas).
 */
val ItemLibroRecetasFijo = SidebarItemData(
    nombre = "Libro de Recetas",
    modulo = "libro_recetas",
    icono = "book-open",
    categoria = "SISTEMA"
)

/** Rutas del Libro: la fija manda; un gemelo dinámico del catálogo se excluye. */
val MODULOS_LIBRO_RECETAS: Set<String> = setOf(
    ItemLibroRecetasFijo.modulo, // "libro_recetas"
    "recetas",
    "dispensacion_recetas"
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
 * Filtra los ítems dinámicos del Sidebar para excluir las entradas fijas del
 * pie (Configuración y Libro de Recetas, que se pintan aparte solo cuando
 * corresponde) y Sucursales (que vive dentro de Configuración).
 *
 * @param items Items dinámicos resueltos por el plan.
 * @return Los mismos items sin Configuración, Libro de Recetas ni Sucursales.
 */
fun quitarGemeloConfiguracion(items: List<SidebarItemData>): List<SidebarItemData> =
    items.filterNot { item ->
        item.modulo in MODULOS_INTERNOS_CONFIGURACION ||
        item.modulo in MODULOS_LIBRO_RECETAS ||
        item.nombre.equals("sucursales", ignoreCase = true) ||
        item.nombre.equals("sedes y sucursales", ignoreCase = true)
    }

