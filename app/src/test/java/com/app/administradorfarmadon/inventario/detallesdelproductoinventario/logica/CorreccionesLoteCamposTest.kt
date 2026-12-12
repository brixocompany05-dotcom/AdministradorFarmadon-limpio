package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Correcciones de campos de lote desde Configurar lote: costo, proveedor y
 * nota libre. Puro JVM, sin red ni Firebase.
 */
class CorreccionesLoteCamposTest {

    @Test
    fun `costo valido distinto al registrado pasa`() {
        assertNull(BloqueoContrato.validarCostoCorreccion(nuevoCosto = 6.50, costoActual = 5.00))
        assertNull(BloqueoContrato.validarCostoCorreccion(nuevoCosto = 0.0, costoActual = 5.00))
    }

    @Test
    fun `costo invalido se rechaza con mensaje de persona`() {
        assertEquals(
            "Escribe un costo válido.",
            BloqueoContrato.validarCostoCorreccion(nuevoCosto = Double.NaN, costoActual = 5.00)
        )
        assertEquals(
            "El costo no puede ser negativo.",
            BloqueoContrato.validarCostoCorreccion(nuevoCosto = -1.0, costoActual = 5.00)
        )
        assertEquals(
            "Ese ya es el costo registrado de este lote.",
            BloqueoContrato.validarCostoCorreccion(nuevoCosto = 5.00, costoActual = 5.00)
        )
    }

    @Test
    fun `proveedor en blanco se rechaza y el elegido pasa`() {
        assertEquals("Elige un proveedor de la lista.", BloqueoContrato.validarProveedorLote("   "))
        assertNull(BloqueoContrato.validarProveedorLote("Droguería Salud"))
    }

    @Test
    fun `observaciones se recortan y tienen techo`() {
        assertEquals("nota corta", BloqueoContrato.normalizarObservacionesLote("  nota corta  "))
        assertEquals("", BloqueoContrato.normalizarObservacionesLote("   "))
        assertEquals(500, BloqueoContrato.normalizarObservacionesLote("x".repeat(800)).length)
    }

    @Test
    fun `kardex de costo nace con el antes y el despues`() {
        val kardex = BloqueoContrato.kardexCorreccionCosto(
            movimientoId = "m1",
            productId = "p1",
            productoNombre = "Paracetamol 500 mg",
            empaque = "Blíster",
            loteNumero = "L2612-955",
            costoActual = 5.00,
            costoNuevo = 6.50,
            motivo = "Error de digitación",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            ahoraMs = 42L
        )

        assertEquals("CORRECCION_COSTO", kardex["tipo"])
        assertEquals("L2612-955", kardex["loteNumero"])
        assertEquals(0.0, kardex["cantidad"])
        val motivo = kardex["motivo"] as String
        assertTrue(motivo.contains("S/ 5.00"))
        assertTrue(motivo.contains("S/ 6.50"))
        assertTrue(motivo.contains("Error de digitación"))
    }

    @Test
    fun `kardex de proveedor nace con el antes y el despues`() {
        val kardex = BloqueoContrato.kardexCorreccionProveedor(
            movimientoId = "m2",
            productId = "p1",
            productoNombre = "Paracetamol 500 mg",
            empaque = "Blíster",
            loteNumero = "L2612-955",
            proveedorAnterior = "",
            proveedorNuevo = "Droguería Salud",
            motivo = "Proveedor asignado desde la ficha del lote",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            ahoraMs = 43L
        )

        assertEquals("CORRECCION_PROVEEDOR", kardex["tipo"])
        val motivo = kardex["motivo"] as String
        assertTrue(motivo.contains("Sin proveedor"))
        assertTrue(motivo.contains("Droguería Salud"))
    }
}
