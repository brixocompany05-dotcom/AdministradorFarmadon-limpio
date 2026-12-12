package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Resuelve el proveedor que debe usarse para medir el ritmo de reposición.
 *
 * La ficha manda cuando tiene proveedor base. Si no lo tiene, solo se acepta
 * el proveedor de los lotes cuando TODOS coinciden: elegir uno al azar
 * mezclaría tiempos de entrega de proveedores distintos.
 */
object ProveedorHabitualProducto {

    /**
     * Dice si la ficha tiene algún proveedor identificable.
     *
     * Sirve para no pedir "tiempo de entrega" cuando el problema real es que
     * falta asignar el proveedor. La ficha manda; los lotes son respaldo.
     *
     * @param producto Ficha con proveedor base y lotes.
     * @return true si hay un proveedor en la ficha o en sus lotes.
     */
    fun tieneProveedor(producto: MoldeProductos): Boolean =
        producto.proveedorBaseId.isNotBlank() ||
            producto.proveedorBaseNombre.isNotBlank() ||
            producto.lotes.values.any { it.proveedorId.isNotBlank() }

    /**
     * Devuelve el proveedor habitual verificable del producto.
     *
     * @param producto Ficha con proveedor base y lotes.
     * @return Id del proveedor, o vacío si no hay una respuesta única.
     */
    fun resolver(producto: MoldeProductos): String {
        val proveedorBase = producto.proveedorBaseId.trim()
        if (proveedorBase.isNotBlank()) return proveedorBase

        return producto.lotes.values
            .map { it.proveedorId.trim() }
            .filter { it.isNotBlank() }
            .distinct()
            .singleOrNull()
            .orEmpty()
    }
}
