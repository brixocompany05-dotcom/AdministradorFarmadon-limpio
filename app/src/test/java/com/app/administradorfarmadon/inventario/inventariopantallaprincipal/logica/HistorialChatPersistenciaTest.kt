package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HistorialChatPersistenciaTest {

    @Test
    fun `mensaje y propuesta sobreviven a la serializacion completa`() {
        val propuesta = PropuestaAccionChatbot(
            tipo = TipoAccionChatbot.RETENER_LOTE,
            resumenConfirmacion = "Retener 1 caja del lote L-1",
            idsProductos = listOf("p1", "p2"),
            nombresProductos = listOf("Paracetamol 500 mg", "Ibuprofeno 400 mg"),
            valorNuevo = "control de calidad",
            tabDestino = 2,
            loteNumero = "L-1",
            cantidadesPorId = mapOf("p1" to 3, "p2" to 7),
            proveedorId = "prov-9",
            minimoNuevo = 4,
            precioNuevo = 12.5,
            costoUnitarioBase = 3.25,
            cantidadRetener = 1.5,
            stockObjetivo = 8.0,
            cantidadSalida = 2.0,
            nuevoVencimiento = "06/2028",
            nuevoLoteNumero = "L-NUEVO",
            cantidadOperacion = 5.0,
            tipoDetalle = "merma",
            guiaDocumento = "G-001",
            reclamoId = "rec-1",
            nuevoEmpaque = "Caja",
            nuevaUnidad = "Und",
            proveedorRuc = "20123456789",
            proveedorTelefono = "999888777",
            proveedorCorreo = "ventas@proveedor.pe"
        )
        val original = listOf(
            MensajeChatInventario(
                id = "m-user",
                esUsuario = true,
                texto = "Retén 1 caja del lote L-1"
            ),
            MensajeChatInventario(
                id = "m-bot",
                esUsuario = false,
                texto = "Te preparé esta orden:",
                textoVoz = "Te preparé esta orden",
                propuesta = propuesta,
                propuestaResuelta = true,
                esErrorRecuperable = false,
                consultaOriginal = "Retén 1 caja del lote L-1",
                opcionesRapidas = listOf("Resumen del inventario"),
                loteRelacionado = "L-1",
                requiereSelectorFecha = true
            )
        )

        val restaurado = ChatbotInventarioGemini.deserializarHistorial(
            ChatbotInventarioGemini.serializarHistorial(original)
        )

        assertEquals(original, restaurado)
    }

    @Test
    fun `historial corrupto o vacio restaura a lista vacia sin romper`() {
        assertTrue(ChatbotInventarioGemini.deserializarHistorial(null).isEmpty())
        assertTrue(ChatbotInventarioGemini.deserializarHistorial("").isEmpty())
        assertTrue(ChatbotInventarioGemini.deserializarHistorial("no es json").isEmpty())
        assertTrue(ChatbotInventarioGemini.deserializarHistorial("[{\"texto\":\"sin id\"}]").isEmpty())
    }

    @Test
    fun `tipo de accion desconocido restaura como ninguna propuesta ejecutable`() {
        val crudo = """
            [{"id":"m1","esUsuario":false,"texto":"hola",
              "propuesta":{"tipo":"ACCION_FUTURA_INVENTADA","resumenConfirmacion":"x"}}]
        """.trimIndent()

        val restaurado = ChatbotInventarioGemini.deserializarHistorial(crudo)

        assertEquals(1, restaurado.size)
        assertEquals(TipoAccionChatbot.NINGUNA, restaurado.single().propuesta?.tipo)
    }
}
