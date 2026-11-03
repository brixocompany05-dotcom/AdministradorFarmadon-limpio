package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.coincideBusquedaLocal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para validar que el filtro y buscador de inventario solo admitan
 * proveedores comerciales reales y descarten etiquetas internas de sistema (R11, R25).
 */
class FiltroProveedorLimpiezaTest {

    @Test
    fun `normalizarProveedor descarta etiquetas internas de sistema`() {
        val etiquetasInternas = listOf(
            "Sin proveedor identificado",
            "sin proveedor",
            "SIN PROVEEDOR IDENTIFICADO",
            "Carga inicial / Ajuste",
            "carga inicial",
            "ajuste",
            "n/a",
            "s/p",
            "no especificado"
        )

        etiquetasInternas.forEach { etiqueta ->
            val normalizado = InventarioFilterLogic.normalizarProveedor(etiqueta)
            assertEquals("La etiqueta '$etiqueta' debe normalizarse a vacío", "", normalizado)
        }
    }

    @Test
    fun `normalizarProveedor conserva nombres de proveedores reales`() {
        val proveedores = mapOf(
            "Droguería Inti" to "drogueria inti",
            "Cofar S.A." to "cofar s.a.",
            "  ALBIS PERU  " to "albis peru",
            "Distribuidora Médica" to "distribuidora medica"
        )

        proveedores.forEach { (original, esperado) ->
            val normalizado = InventarioFilterLogic.normalizarProveedor(original)
            assertEquals(esperado, normalizado)
        }
    }

    @Test
    fun `getProveedores omite proveedores ficticios o de sistema en las opciones de filtro`() {
        val p1 = PharmProduct(
            id = "prod-1",
            name = "Paracetamol 500mg",
            presentation = "Caja x 100",
            code = "775001",
            category = "Analgésicos",
            empaque = "Caja",
            stock = 10,
            stockFisico = 10.0,
            minStock = 2,
            expiryDate = "2027-12-31",
            status = "Disponible",
            proveedor = "Sin proveedor identificado",
            proveedorId = "",
            lotes = listOf(
                LoteProducto(numero = "L1", vencimiento = "2027-12-31", cantidad = 10.0, proveedorNombre = "Carga inicial / Ajuste")
            )
        )

        val p2 = PharmProduct(
            id = "prod-2",
            name = "Ibuprofeno 400mg",
            presentation = "Caja x 20",
            code = "775002",
            category = "Antiinflamatorios",
            empaque = "Caja",
            stock = 5,
            stockFisico = 5.0,
            minStock = 1,
            expiryDate = "2028-06-30",
            status = "Disponible",
            proveedor = "Droguería Suiza",
            proveedorId = "prov-suiza",
            lotes = listOf(
                LoteProducto(numero = "L2", vencimiento = "2028-06-30", cantidad = 5.0, proveedorNombre = "Droguería Suiza")
            )
        )

        val opciones = InventarioFilterLogic.getProveedores(listOf(p1, p2))

        assertEquals("Solo debe existir 1 proveedor comercial real", 1, opciones.size)
        assertEquals("drogueria suiza", opciones[0].clave)
        assertEquals("Droguería Suiza", opciones[0].nombre)
    }

    @Test
    fun `coincideBusquedaLocal no coincide con etiquetas internas de proveedor al buscar sin`() {
        val p = PharmProduct(
            id = "prod-ajustado",
            name = "Guantes Quirúrgicos",
            presentation = "Caja x 50",
            code = "775099",
            category = "Descartables",
            empaque = "Caja",
            stock = 10,
            stockFisico = 10.0,
            minStock = 2,
            expiryDate = "2027-12-31",
            status = "Disponible",
            proveedor = "Sin proveedor identificado",
            proveedorId = "",
            lotes = listOf(
                LoteProducto(numero = "L99", vencimiento = "2027-12-31", cantidad = 10.0, proveedorNombre = "Carga inicial / Ajuste")
            )
        )

        assertFalse(
            "Buscar 'sin' no debe coincidir con un producto cuya única coincidencia sea la etiqueta interna 'Sin proveedor identificado'",
            coincideBusquedaLocal(p, "sin")
        )
    }
}
