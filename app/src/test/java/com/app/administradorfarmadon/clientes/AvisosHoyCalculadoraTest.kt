package com.app.administradorfarmadon.clientes

import com.app.administradorfarmadon.clientes.logica.AvisosHoyCalculadora
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.TipoAvisoHoy
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvisosHoyCalculadoraTest {

    private val ahora = 1_700_000_000_000L
    private val diaMs = 86_400_000L

    private fun cuenta(
        doc: String,
        nombre: String,
        saldoCentimos: Long,
        vencioHaceDias: Long
    ) = CuentaCorriente(
        clienteId = "cta_$doc",
        numeroDocumento = doc,
        nombreCliente = nombre,
        permiteFiado = true,
        saldoCentimos = saldoCentimos,
        proximoVencimientoMs = ahora - vencioHaceDias * diaMs
    )

    @Test
    fun soloApareceElFiadoVencidoRealConSuMonto() {
        val directorio = listOf(
            ClienteFarmacia(id = "12345678", numeroDocumento = "12345678", nombre = "Ana Prueba", telefono = "987 654 321")
        )
        val cuentas = listOf(
            // Ana: debe S/ 45.50 y venció hace 3 días → aviso con teléfono normalizado.
            cuenta("12345678", "Ana Prueba", 4_550L, 3),
            // María: venció hace 5 días, sin teléfono en directorio → aviso igual, lista para cargar el contacto.
            cuenta("11111111", "Maria Mora", 12_000L, 5),
            // Duplicada de Ana con otro ctaId: no se repite la misma persona.
            cuenta("12345678", "Ana Prueba", 1_000L, 1),
            // Pedro: todavía no vence → no avisa.
            cuenta("22222222", "Pedro Al dia", 5_000L, -2),
            // Juana: pagó todo (saldo cero) aunque tenga fecha vieja → no avisa.
            cuenta("33333333", "Juana Pagada", 0L, 9)
        )

        val avisos = AvisosHoyCalculadora.calcular(
            directorio = directorio,
            cuentas = cuentas,
            ahoraMs = ahora,
            sedeNombre = "Farmacia Prueba",
            simboloMoneda = "S/"
        )

        assertEquals(2, avisos.size)

        val primero = avisos.first()
        assertEquals(TipoAvisoHoy.FIADO_VENCIDO, primero.tipo)
        assertEquals("Maria Mora", primero.nombre)
        assertEquals(5, primero.dias)
        assertEquals("", primero.telefono)
        assertTrue(primero.detalle.contains("S/ 120.00"))

        val segundo = avisos[1]
        assertEquals("Ana Prueba", segundo.nombre)
        assertEquals(3, segundo.dias)
        assertEquals("51987654321", segundo.telefono)
        assertTrue(segundo.detalle.contains("S/ 45.50"))
        assertTrue(segundo.mensajeWhatsApp.contains("Farmacia Prueba"))
    }

    @Test
    fun sinDeudaVencida_noHayAvisos() {
        val avisos = AvisosHoyCalculadora.calcular(
            directorio = emptyList(),
            cuentas = listOf(
                cuenta("12345678", "Ana Prueba", 4_550L, -3),
                cuenta("11111111", "Maria Mora", 0L, 5)
            ),
            ahoraMs = ahora,
            sedeNombre = "Farmacia Prueba",
            simboloMoneda = "S/"
        )
        assertTrue(avisos.isEmpty())
    }
}
