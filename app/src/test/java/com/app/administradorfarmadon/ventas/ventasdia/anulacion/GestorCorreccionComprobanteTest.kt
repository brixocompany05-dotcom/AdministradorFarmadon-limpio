package com.app.administradorfarmadon.ventas.ventasdia.anulacion

import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.ventasdia.anulacion.logica.GestorAnulacionVentaDia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas puras del camino Corregir comprobante: la guía en memoria que
 * anticipa lo que la transacción exige (tipo contra regla nacional).
 * Sin red, sin Firebase: solo la regla vive una vez en ConfigNacional.
 */
class GestorCorreccionComprobanteTest {

    private val gestor = GestorAnulacionVentaDia()

    private val consumidorFinal = ClienteDeVenta()
    private val empresaRuc = ClienteDeVenta(
        tipoDocumento = "RUC",
        numeroDocumento = "20524659671",
        nombre = "Farmacia Andina SAC"
    )

    @Test
    fun `boleta con consumidor final es valida`() {
        assertNull(gestor.errorCorreccion("BOLETA", consumidorFinal, "PE"))
    }

    @Test
    fun `factura con consumidor final se rechaza`() {
        val error = gestor.errorCorreccion("FACTURA", consumidorFinal, "PE")
        assertEquals("Para emitir FACTURA el cliente necesita RUC válido de empresa.", error)
    }

    @Test
    fun `factura con RUC empresa es valida`() {
        assertNull(gestor.errorCorreccion("FACTURA", empresaRuc, "PE"))
    }

    @Test
    fun `boleta con RUC empresa se rechaza porque exige factura`() {
        val error = gestor.errorCorreccion("BOLETA", empresaRuc, "PE")
        assertEquals("El cliente tiene RUC (empresa): su comprobante es FACTURA.", error)
    }

    @Test
    fun `conservar sin tipo pedido es valida`() {
        assertNull(gestor.errorCorreccion("", empresaRuc, "PE"))
        assertNull(gestor.errorCorreccion("", consumidorFinal, "PE"))
    }

    @Test
    fun `tipo desconocido se rechaza`() {
        val error = gestor.errorCorreccion("CHEQUE", consumidorFinal, "PE")
        assertEquals("Tipo de comprobante no válido.", error)
    }

    @Test
    fun `tipo en minuscula se acepta`() {
        assertNull(gestor.errorCorreccion("boleta", consumidorFinal, "PE"))
    }

    @Test
    fun `documento sin ficha publicada usa legado explicito`() {
        // paisIso vacío = legado pre-ficha: RUC 11 → FACTURA, resto → BOLETA.
        assertTrue(gestor.errorCorreccion("FACTURA", empresaRuc, "") == null)
        val error = gestor.errorCorreccion("BOLETA", empresaRuc, "")
        assertEquals("El cliente tiene RUC (empresa): su comprobante es FACTURA.", error)
    }
}
