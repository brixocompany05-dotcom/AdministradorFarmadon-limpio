package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorAuditorInventarioTest {

    private fun ficha(
        id: String,
        name: String,
        code: String = "COD-$id",
        category: String = "General",
        stock: Int = 5,
        stockFisico: Double = 5.0,
        minStock: Int = 0,
        salePrice: Double = 10.0,
        proveedor: String = "Proveedor X",
        proveedorId: String = "prov-1",
        lotes: List<LoteProducto> = emptyList(),
        secondaryCodes: List<String> = emptyList(),
        activo: Boolean = true
    ) = PharmProduct(
        id = id,
        name = name,
        presentation = "Caja",
        code = code,
        category = category,
        stock = stock,
        stockFisico = stockFisico,
        minStock = minStock,
        expiryDate = "12/2028",
        status = "Disponible",
        salePrice = salePrice,
        purchasePrice = 5.0,
        proveedor = proveedor,
        proveedorId = proveedorId,
        lotes = lotes,
        secondaryCodes = secondaryCodes,
        activo = activo
    )

    @Test
    fun `catalogo sano no genera hallazgos`() {
        val reporte = MotorAuditorInventario.auditar(
            listOf(ficha("p1", "Paracetamol 500 mg"), ficha("p2", "Ibuprofeno 400 mg"))
        )

        assertTrue(reporte.hallazgos.isEmpty())
        assertEquals(2, reporte.productosSanos)
        assertTrue(reporte.resumenPendiente.startsWith("No encontré"))
    }

    @Test
    fun `duplicado por nombre con stock se puede pausar solo el vacio`() {
        val conStock = ficha("p1", "Paracetamol 500 mg", stock = 5, stockFisico = 5.0)
        val sinStock = ficha("p2", "PARACETAMOL 500 MG", stock = 0, stockFisico = 0.0)

        val reporte = MotorAuditorInventario.auditar(listOf(conStock, sinStock))

        val hallazgo = reporte.hallazgos.single { it.tipo == TipoHallazgoInventario.PRODUCTO_DUPLICADO }
        assertTrue(hallazgo.puedeCorregirAuto)
        assertEquals(listOf("p2"), hallazgo.idsAfectados)
    }

    @Test
    fun `codigo repetido entre primario y secundario no se autocorrige`() {
        val a = ficha("p1", "Producto A", code = "775001")
        val b = ficha("p2", "Producto B", code = "775002", secondaryCodes = listOf("775001"))

        val reporte = MotorAuditorInventario.auditar(listOf(a, b))

        val porCodigo = reporte.hallazgos.filter { it.tipo == TipoHallazgoInventario.PRODUCTO_DUPLICADO }
        assertEquals(1, porCodigo.size)
        assertFalse(porCodigo.single().puedeCorregirAuto)
        assertEquals("Revisar", porCodigo.single().etiquetaAccion)
    }

    @Test
    fun `categorias que solo difieren en tildes se unifican a la mas usada`() {
        val reporte = MotorAuditorInventario.auditar(
            listOf(
                ficha("p1", "Prod Uno", category = "Analgésicos"),
                ficha("p2", "Prod Dos", category = "Analgésicos"),
                ficha("p3", "Prod Tres", category = "Analgesicos")
            )
        )

        val hallazgo = reporte.hallazgos.single { it.tipo == TipoHallazgoInventario.CATEGORIA_DUPLICADA }
        assertEquals("Analgésicos", hallazgo.valorNuevo)
        assertEquals(listOf("p3"), hallazgo.idsAfectados)
    }

    @Test
    fun `ficha de prueba solo se senala si esta vacia`() {
        val vacia = ficha("p1", "PRUEBA_A", stock = 0, stockFisico = 0.0)
        val conStock = ficha("p2", "PRUEBA_B", stock = 3, stockFisico = 3.0)

        val reporte = MotorAuditorInventario.auditar(listOf(vacia, conStock))

        val pruebas = reporte.hallazgos.filter { it.tipo == TipoHallazgoInventario.PRODUCTO_PRUEBA }
        assertEquals(1, pruebas.size)
        assertEquals(listOf("p1"), pruebas.single().idsAfectados)
    }

    @Test
    fun `lote vencido con existencias se senala y el vigente no`() {
        val vencido = ficha(
            "p1", "Prod Vencido",
            lotes = listOf(LoteProducto(numero = "L-VIEJO", vencimiento = "01/01/2020", cantidad = 2.0))
        )
        val vigente = ficha(
            "p2", "Prod Vigente",
            lotes = listOf(LoteProducto(numero = "L-NUEVO", vencimiento = "12/2028", cantidad = 2.0))
        )

        val reporte = MotorAuditorInventario.auditar(listOf(vencido, vigente))

        val hallazgos = reporte.hallazgos.filter { it.tipo == TipoHallazgoInventario.LOTE_VENCIDO }
        assertEquals(1, hallazgos.size)
        assertEquals(listOf("p1"), hallazgos.single().idsAfectados)
        assertFalse(hallazgos.single().puedeCorregirAuto)
    }

    @Test
    fun `sin precio se reporta con tope de ocho`() {
        val productos = (1..10).map { ficha("p$it", "Prod $it", salePrice = 0.0) }

        val reporte = MotorAuditorInventario.auditar(productos)

        assertEquals(
            8,
            reporte.hallazgos.count { it.tipo == TipoHallazgoInventario.SIN_PRECIO_VENTA }
        )
    }

    @Test
    fun `agotado sin proveedor se reporta con tope de seis`() {
        val productos = (1..8).map {
            ficha(
                "p$it", "Prod $it",
                stock = 0, stockFisico = 0.0, minStock = 2,
                proveedor = "", proveedorId = ""
            )
        }

        val reporte = MotorAuditorInventario.auditar(productos)

        assertEquals(
            6,
            reporte.hallazgos.count { it.tipo == TipoHallazgoInventario.SIN_PROVEEDOR_O_COSTO }
        )
    }
}
