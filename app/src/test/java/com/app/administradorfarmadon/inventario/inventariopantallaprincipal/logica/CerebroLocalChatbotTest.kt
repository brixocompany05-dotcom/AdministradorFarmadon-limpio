package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class CerebroLocalChatbotTest {

    private fun ficha(
        id: String,
        name: String,
        stock: Int = 5,
        stockFisico: Double = 5.0,
        salePrice: Double = 10.0,
        purchasePrice: Double = 4.0
    ) = PharmProduct(
        id = id,
        name = name,
        presentation = "Caja",
        code = "COD-$id",
        category = "General",
        stock = stock,
        stockFisico = stockFisico,
        minStock = 0,
        expiryDate = "12/2028",
        status = "Disponible",
        salePrice = salePrice,
        purchasePrice = purchasePrice,
        proveedor = "Proveedor X",
        proveedorId = "prov-1"
    )

    @Before
    fun sinSesion() {
        PermisosSesion.limpiar()
    }

    @After
    fun limpiarSesion() {
        PermisosSesion.limpiar()
    }

    @Test
    fun `resumen local sale del escaneador sin salir a la nube`() {
        val productos = listOf(ficha("p1", "Paracetamol 500 mg"), ficha("p2", "Ibuprofeno 400 mg"))
        val reporte = MotorAuditorInventario.auditar(productos)

        val resp = CerebroLocalChatbot.responderLocal(
            "resumen del inventario", productos, reporte, "id-resumen"
        )

        assertTrue(resp!!.texto.contains("ordenados"))
    }

    @Test
    fun `conteo sin stock en singular se dice bien`() {
        val productos = listOf(
            ficha("p1", "Paracetamol 500 mg"),
            ficha("p2", "Ibuprofeno 400 mg", stock = 0, stockFisico = 0.0)
        )
        val reporte = MotorAuditorInventario.auditar(productos)

        val resp = CerebroLocalChatbot.responderLocal(
            "¿hay productos sin stock?", productos, reporte, "id-stock"
        )

        assertEquals("Hay 1 producto sin stock en esta sede.", resp!!.texto)
    }

    @Test
    fun `precio de un producto se responde en local`() {
        val productos = listOf(ficha("p1", "Paracetamol 500 mg"))
        val reporte = MotorAuditorInventario.auditar(productos)

        val resp = CerebroLocalChatbot.responderLocal(
            "¿cuánto cuesta el Paracetamol?", productos, reporte, "id-precio"
        )

        assertTrue(resp!!.texto.contains("Paracetamol 500 mg cuesta"))
    }

    @Test
    fun `valor a costo sin permiso de dinero se corta`() {
        val productos = listOf(ficha("p1", "Paracetamol 500 mg"))
        val reporte = MotorAuditorInventario.auditar(productos)

        val resp = CerebroLocalChatbot.responderLocal(
            "¿cuánto vale el inventario?", productos, reporte, "id-valor"
        )

        assertTrue(resp!!.texto.contains("costos"))
    }

    @Test
    fun `valor a costo con sesion de dueno si responde`() {
        PermisosSesion.aplicar(
            esDueno = true,
            rolNombre = "Administrador",
            permisos = emptyMap(),
            permisosModulos = emptyMap()
        )
        val productos = listOf(ficha("p1", "Paracetamol 500 mg", purchasePrice = 4.0))
        val reporte = MotorAuditorInventario.auditar(productos)

        val resp = CerebroLocalChatbot.responderLocal(
            "¿cuánto vale el inventario?", productos, reporte, "id-valor-ok"
        )

        assertTrue(resp!!.texto.contains("Tu stock vale"))
    }

    @Test
    fun `los tres atajos del briefing responden en local`() {
        val productos = listOf(
            ficha("p1", "Paracetamol 500 mg", salePrice = 0.0),
            ficha("p2", "Ibuprofeno 400 mg", purchasePrice = 4.0)
        )
        val reporte = MotorAuditorInventario.auditar(productos)

        val seAcaba = CerebroLocalChatbot.responderLocal(
            "¿Qué se acaba esta semana?", productos, reporte, "id-atajo-acaba"
        )
        val vale = CerebroLocalChatbot.responderLocal(
            "¿Cuánto vale el inventario?", productos, reporte, "id-atajo-vale"
        )
        val sinPrecio = CerebroLocalChatbot.responderLocal(
            "¿Hay productos sin precio?", productos, reporte, "id-atajo-precio"
        )

        assertTrue(seAcaba != null)
        assertTrue(vale != null)
        assertTrue(sinPrecio!!.texto.contains("sin precio de venta"))
    }
}
