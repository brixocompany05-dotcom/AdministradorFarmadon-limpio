package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compras.logica.AbonoContrato
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import org.junit.Assert.*
import org.junit.Test

/**
 * Padre único del abono: las 16 llaves fijas salen iguales siempre, más las
 * 2 opcionales cuando traen valor; venga de recepción, de saldo a favor o
 * de migración histórica.
 */
class AbonoContratoTest {

    private fun base() = AbonoContrato.abono(
        id = "abono-1",
        fechaLegible = "14/10/2026",
        fechaMs = 1L,
        monto = 100.0,
        metodoPago = "Efectivo",
        numeroOperacion = "OP-1",
        pagos = listOf(PagoDetalle(metodoPago = "Efectivo", monto = 100.0)),
        usuarioNombre = "Ana",
        usuarioEmail = "ana@farmacia.pe",
        motivo = "Pago junto con la recepción",
        facturaNumero = "F001-1",
        notas = "Pago junto con la recepción"
    )

    @Test
    fun `llaves canonicas siempre iguales`() {
        val abono = base()
        assertEquals(
            (AbonoContrato.LLAVES + AbonoContrato.LLAVES_OPCIONALES).toSet(),
            abono.keys
        )
    }

    @Test
    fun `opcionales en blanco no se guardan`() {
        val abono = AbonoContrato.abono(
            id = "abono-2",
            fechaLegible = "14/10/2026",
            fechaMs = 1L,
            monto = 10.0,
            metodoPago = "Efectivo",
            usuarioNombre = "Ana",
            usuarioEmail = "ana@farmacia.pe",
            motivo = "  ",
            facturaNumero = ""
        )
        assertEquals(AbonoContrato.LLAVES.toSet(), abono.keys)
        assertFalse(abono.containsKey("motivo"))
        assertFalse(abono.containsKey("facturaNumero"))
    }

    @Test
    fun `valores pasan intactos`() {
        val abono = base()
        assertEquals("abono-1", abono["id"])
        assertEquals(100.0, abono["monto"])
        assertEquals("Efectivo", abono["metodoPago"])
        assertEquals("OP-1", abono["numeroOperacion"])
        assertEquals("F001-1", abono["facturaNumero"])
        assertEquals("Pago junto con la recepción", abono["motivo"])
        assertEquals(false, abono["anulado"])
    }

    @Test
    fun `pagos se guardan con sus tres datos`() {
        val abono = base()
        @Suppress("UNCHECKED_CAST")
        val pagos = abono["pagos"] as List<Map<String, Any>>
        assertEquals(1, pagos.size)
        assertEquals("Efectivo", pagos[0]["metodoPago"])
        assertEquals(100.0, pagos[0]["monto"])
    }

    @Test
    fun `huella calculada y estable`() {
        val a = base()["huella"] as String
        val b = base()["huella"] as String
        assertTrue(a.isNotBlank())
        assertEquals(a, b)
    }

    @Test
    fun `saldo a favor usa su metodo y lista unica`() {
        val metodo = CalculoFinancieroFactura.METODO_CREDITO_PROVEEDOR
        val abono = AbonoContrato.abono(
            id = "saldo-x",
            fechaLegible = "14/10/2026",
            fechaMs = 1L,
            monto = 25.0,
            metodoPago = metodo,
            pagos = listOf(PagoDetalle(metodoPago = metodo, monto = 25.0)),
            usuarioNombre = "Administración",
            usuarioEmail = "a@f.pe",
            motivo = "Saldo aplicado",
            facturaNumero = "F001-1",
            notas = "Saldo aplicado"
        )
        assertEquals(metodo, abono["metodoPago"])
        @Suppress("UNCHECKED_CAST")
        assertEquals(1, (abono["pagos"] as List<*>).size)
    }

    @Test
    fun `migracion conserva su marca legacy`() {
        val abono = AbonoContrato.abono(
            id = "abono-legado-f1",
            fechaLegible = "14/10/2026",
            fechaMs = 1L,
            monto = 50.0,
            metodoPago = "",
            pagos = emptyList(),
            usuarioNombre = "Migración Histórica",
            usuarioEmail = "",
            motivo = "Histórico",
            facturaNumero = "F001-1",
            notas = "Histórico",
            huellaFija = "legacy-f1-50.0"
        )
        assertEquals("legacy-f1-50.0", abono["huella"])
        assertEquals(
            (AbonoContrato.LLAVES + AbonoContrato.LLAVES_OPCIONALES).toSet(),
            abono.keys
        )
    }
}
