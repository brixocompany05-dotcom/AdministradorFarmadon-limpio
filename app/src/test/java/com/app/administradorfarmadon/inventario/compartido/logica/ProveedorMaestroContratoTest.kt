package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato de la identidad maestra: guarda solo la identidad compartida,
 * nunca el dinero de una sede, y decide con honestidad cuándo archivar la
 * agenda completa.
 */
class ProveedorMaestroContratoTest {

    @Test
    fun `la creacion maestra guarda identidad y sede sin dinero`() {
        val ficha = ProveedorContrato.fichaMaestraCreacion(
            provId = "prov_20999999999",
            nomLimpio = "Distribuidora XYZ",
            nomKey = "DISTRIBUIDORA XYZ",
            rucLimpio = "20999999999",
            contacto = "Ana",
            telefono = "999111222",
            email = "compras@xyz.pe",
            direccion = "Av. Siempre Viva 123",
            sedeId = "principal",
            sedeNombre = "Sede Principal"
        )

        assertEquals("prov_20999999999", ficha["id"])
        assertEquals("Distribuidora XYZ", ficha["nombre"])
        assertEquals("20999999999", ficha["idFiscal"])
        assertEquals(true, ficha["activo"])
        assertFalse(ficha.containsKey("montoMinimoPedido"))
        assertFalse(ficha.containsKey("saldoAFavor"))
        assertFalse(ficha.containsKey("historialSaldoAFavor"))

        @Suppress("UNCHECKED_CAST")
        val sedes = ficha["sedes"] as Map<String, Map<String, Any>>
        @Suppress("UNCHECKED_CAST")
        val principal = sedes["principal"] as Map<String, Any>
        assertEquals("Sede Principal", principal["nombre"])
        assertEquals(true, principal["activo"])
    }

    @Test
    fun `la edicion maestra envia solo lo que cambio y nunca el minimo local`() {
        val foto = mapOf<String, Any?>(
            "nombre" to "Distribuidora XYZ",
            "idFiscal" to "20999999999",
            "contacto" to "Ana",
            "telefono" to "999111222",
            "email" to "",
            "direccion" to "",
            "montoMinimoPedido" to 80.0
        )

        val ficha = ProveedorContrato.fichaMaestraEdicionParcial(
            provId = "prov_20999999999",
            nomLimpio = "Distribuidora XYZ",
            nomKey = "DISTRIBUIDORA XYZ",
            rucLimpio = "20999999999",
            contacto = "Ana",
            telefono = "988777666",
            email = "",
            direccion = "",
            fichaOriginal = foto
        )

        assertEquals(setOf("id", "telefono", "actualizadoEl"), ficha.keys)
        assertFalse(ficha.containsKey("montoMinimoPedido"))
    }

    @Test
    fun `pausar una sede no archiva la identidad si otra sigue activa`() {
        val cambios = ProveedorContrato.fichaMaestraBajaEnSede(
            sedeId = "sede2",
            sedeNombre = "Sede Prueba 2",
            quedanOtrasSedes = true,
            ahoraMs = 1_000L,
            usuarioEmail = "ana@farmacia.pe"
        )

        assertFalse(cambios.containsKey("activo"))
        assertFalse(cambios.containsKey("archivadoElMs"))
        @Suppress("UNCHECKED_CAST")
        val sede = (cambios["sedes"] as Map<String, Map<String, Any>>)["sede2"]!!
        assertEquals("Sede Prueba 2", sede["nombre"])
        assertEquals(false, sede["activo"])
    }

    @Test
    fun `la ultima sede archiva la identidad completa`() {
        val cambios = ProveedorContrato.fichaMaestraBajaEnSede(
            sedeId = "principal",
            sedeNombre = "Sede Principal",
            quedanOtrasSedes = false,
            ahoraMs = 1_000L,
            usuarioEmail = "ana@farmacia.pe"
        )

        assertEquals(false, cambios["activo"])
        assertEquals(1_000L, cambios["archivadoElMs"])
        assertEquals("ana@farmacia.pe", cambios["archivadoPorEmail"])
    }

    @Test
    fun `reactivar devuelve la identidad y la sede a activas`() {
        val cambios = ProveedorContrato.fichaMaestraReactivarEnSede(
            sedeId = "sede2",
            sedeNombre = "Sede Prueba 2"
        )

        assertEquals(true, cambios["activo"])
        assertTrue(cambios.containsKey("archivadoElMs"))
        @Suppress("UNCHECKED_CAST")
        val sede = (cambios["sedes"] as Map<String, Map<String, Any>>)["sede2"]!!
        assertEquals(true, sede["activo"])
    }

    @Test
    fun `la entrada de sede siempre dice nombre y estado`() {
        val entrada = ProveedorContrato.entradaSede("  Sede Prueba 3  ", activo = true)

        assertEquals("Sede Prueba 3", entrada["nombre"])
        assertEquals(true, entrada["activo"])
        assertTrue(entrada.containsKey("actualizadoEl"))
    }
}
