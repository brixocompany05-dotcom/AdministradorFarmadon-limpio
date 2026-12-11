package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import com.app.administradorfarmadon.compartido.logica.PermisosSesion
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class PromptYValidacionChatbotTest {

    private fun ficha() = PharmProduct(
        id = "p1",
        name = "Paracetamol 500 mg",
        presentation = "Caja",
        code = "775001",
        category = "Analgesicos",
        stock = 5,
        stockFisico = 5.0,
        minStock = 1,
        expiryDate = "12/2028",
        status = "Disponible",
        salePrice = 10.0,
        purchasePrice = 5.0,
        proveedor = "Proveedor X",
        proveedorId = "prov-1",
        lotes = listOf(LoteProducto(numero = "LOTE-1", vencimiento = "12/2028", cantidad = 5.0))
    )

    @Before
    fun sesionDueno() {
        PermisosSesion.aplicar(
            esDueno = true,
            rolNombre = "Administrador",
            permisos = emptyMap(),
            permisosModulos = emptyMap()
        )
    }

    @After
    fun limpiarSesion() {
        PermisosSesion.limpiar()
    }

    private fun jsonAccion(
        tipo: String,
        ids: List<String> = listOf("p1"),
        aplicar: JSONObject.() -> Unit = {}
    ): JSONObject {
        val json = JSONObject()
            .put("tipo", tipo)
            .put("ids", JSONArray(ids))
        json.aplicar()
        return json
    }

    @Test
    fun `lote existente se reconoce sin importar mayusculas`() {
        val productos = listOf(ficha())

        assertTrue(PromptYValidacionChatbot.loteExisteEnSeleccion(productos, listOf("p1"), "lote-1"))
        assertFalse(PromptYValidacionChatbot.loteExisteEnSeleccion(productos, listOf("p1"), "LOTE-X"))
        assertFalse(PromptYValidacionChatbot.loteExisteEnSeleccion(productos, listOf("p1"), ""))
        assertFalse(PromptYValidacionChatbot.loteExisteEnSeleccion(productos, listOf("otro"), "LOTE-1"))
    }

    @Test
    fun `retener lote real propone y lote inventado no`() {
        val productos = listOf(ficha())
        val valido = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("RETENER_LOTE") {
                put("loteNumero", "LOTE-1")
                put("cantidadRetener", 1)
                put("valorNuevo", "control de calidad")
            },
            productos
        )
        assertNotNull(valido)
        assertEquals("LOTE-1", valido!!.loteNumero)
        assertEquals(1.0, valido.cantidadRetener, 0.001)

        val inventado = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("RETENER_LOTE") {
                put("loteNumero", "LOTE-X")
                put("cantidadRetener", 1)
                put("valorNuevo", "control de calidad")
            },
            productos
        )
        assertNull(inventado)
    }

    @Test
    fun `corregir vencimiento con fecha ilegible no propone y con dia completo normaliza`() {
        val productos = listOf(ficha())
        val ilegible = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("CORREGIR_VENCIMIENTO_LOTE") {
                put("loteNumero", "LOTE-1")
                put("nuevoVencimiento", "manana")
            },
            productos
        )
        assertNull(ilegible)

        val valida = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("CORREGIR_VENCIMIENTO_LOTE") {
                put("loteNumero", "LOTE-1")
                put("nuevoVencimiento", "30/06/2028")
            },
            productos
        )
        assertNotNull(valida)
        assertEquals("06/2028", valida!!.nuevoVencimiento)
    }

    @Test
    fun `id que no es de esta sede se descarta completo`() {
        val propuesta = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("ACTUALIZAR_PRECIO", ids = listOf("falso")) {
                put("precioNuevo", 20.0)
            },
            listOf(ficha())
        )

        assertNull(propuesta)
    }

    @Test
    fun `sin sesion publicada ninguna accion pasa el candado`() {
        PermisosSesion.limpiar()
        val propuesta = PromptYValidacionChatbot.parsearYValidarAccion(
            jsonAccion("ABRIR_PRODUCTO"),
            listOf(ficha())
        )

        assertNull(propuesta)
    }
}
