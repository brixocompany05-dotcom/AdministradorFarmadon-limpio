package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

data class InventarioFilterState(
    val estadoStock: Set<String> = emptySet(),
    val clasificacion: Set<String> = emptySet(),
    val categorias: Set<String> = emptySet(),
    val proveedores: Set<String> = emptySet(),
    val precioMax: Float = Float.MAX_VALUE,
    val ubicacion: String = "",
    val soloConLotes: Boolean = false,
    val requiereReceta: Boolean = false,
    val soloRefrigerados: Boolean = false,
    val stockBajoMinimo: Boolean = false,
    val soloSinPrecio: Boolean = false,
    val soloAgotados: Boolean = false
)

/** Opción real del filtro de proveedores, identificada por su nombre normalizado. */
data class ProveedorFiltroInventario(
    val clave: String,
    val nombre: String
)
