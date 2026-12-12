package com.app.administradorfarmadon.clientes

import com.app.administradorfarmadon.clientes.logica.ClienteFormularioReglas
import com.app.administradorfarmadon.clientes.logica.ClientesFrecuentesCalculadora
import com.app.administradorfarmadon.clientes.logica.FidelizacionReglas
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FidelizacionReglasTest {

    private val configActiva = FidelizacionConfig(
        activo = true,
        montoPorPunto = 10.0,
        puntosMinimosCanje = 20L,
        valorCanjePorPunto = 0.25
    )

    @Test
    fun programaApagado_nuncaAcumulaNiCanjea() {
        val apagado = configActiva.copy(activo = false)
        assertEquals(0L, FidelizacionReglas.calcularPuntosGanados(150.0, apagado))

        val canje = FidelizacionReglas.calcularCanjeDisponible(100L, 50.0, apagado)
        assertFalse(canje.esElegible)
        assertEquals(0L, canje.puntosAUsar)
        assertEquals(0.0, canje.descuentoMonto, 0.001)
    }

    @Test
    fun acumulacionPorMontoNeto_esEnteraYExacta() {
        assertEquals(0L, FidelizacionReglas.calcularPuntosGanados(9.90, configActiva))
        assertEquals(1L, FidelizacionReglas.calcularPuntosGanados(10.00, configActiva))
        assertEquals(3L, FidelizacionReglas.calcularPuntosGanados(38.50, configActiva))
    }

    @Test
    fun canjePuntos_respetaMinimoYDejaSaldoParaComprobante() {
        val pocos = FidelizacionReglas.calcularCanjeDisponible(15L, 40.0, configActiva)
        assertFalse(pocos.esElegible)

        // 40 puntos * 0.25 = 10.00, sobre compra de 30.00 cabe entero
        val valido = FidelizacionReglas.calcularCanjeDisponible(40L, 30.0, configActiva)
        assertTrue(valido.esElegible)
        assertEquals(40L, valido.puntosAUsar)
        assertEquals(10.0, valido.descuentoMonto, 0.001)

        // 100 puntos * 0.25 = 25.00, pero compra es 8.00 -> deja >= 0.10 (max canje 7.90 -> 31 pts = 7.75)
        val topado = FidelizacionReglas.calcularCanjeDisponible(100L, 8.0, configActiva)
        assertTrue(topado.esElegible)
        assertEquals(31L, topado.puntosAUsar)
        assertEquals(7.75, topado.descuentoMonto, 0.001)
    }

    @Test
    fun saldosTrasVentaYAnulacion_nuncaQuedanNegativos() {
        val trasVenta = FidelizacionReglas.calcularSaldoTrasVenta(
            saldoActual = 30L,
            puntosGanados = 2L,
            puntosCanjeados = 20L
        )
        assertEquals(12L, trasVenta)

        val trasAnular = FidelizacionReglas.calcularSaldoTrasAnulacion(
            saldoActual = trasVenta,
            puntosGanadosVenta = 2L,
            puntosCanjeadosVenta = 20L
        )
        assertEquals(30L, trasAnular)
    }

    @Test
    fun clientesFrecuentes_ordenaPorVisitasYDetectaProductoHabitual() {
        val ana = ClienteFarmacia(
            id = "12345678",
            tipoDocumento = "DNI",
            numeroDocumento = "12345678",
            nombre = "Ana Pérez",
            telefono = "999888777",
            puntos = 35L
        )
        val luis = ClienteFarmacia(
            id = "87654321",
            tipoDocumento = "DNI",
            numeroDocumento = "87654321",
            nombre = "Luis Gómez",
            puntos = 10L
        )

        val ventas = listOf(
            ventaDemo("v1", "12345678", "Ana Pérez", 25.0, 1000L, "Losartán 50 mg"),
            ventaDemo("v2", "12345678", "Ana Pérez", 25.0, 2000L, "Losartán 50 mg"),
            ventaDemo("v3", "12345678", "Ana Pérez", 18.0, 3000L, "Omeprazol 20 mg"),
            ventaDemo("v4", "87654321", "Luis Gómez", 120.0, 4000L, "Ensure Advance"),
            // Anulada no debe contar
            ventaDemo("v5", "87654321", "Luis Gómez", 200.0, 5000L, "Ensure Advance", Venta.ESTADO_ANULADA)
        )

        val ranking = ClientesFrecuentesCalculadora.calcular(listOf(ana, luis), ventas)
        assertEquals(2, ranking.size)
        assertEquals("Ana Pérez", ranking[0].nombre)
        assertEquals(3, ranking[0].comprasCount)
        assertEquals("Losartán 50 mg", ranking[0].productoHabitual)
        assertEquals(2, ranking[0].comprasProductoHabitual)
        assertEquals(35L, ranking[0].puntos)

        assertEquals("Luis Gómez", ranking[1].nombre)
        assertEquals(1, ranking[1].comprasCount)
        assertEquals(120.0, ranking[1].totalComprado, 0.01)
    }

    @Test
    fun formularioCliente_pideLoNecesario_noObligaOpcionalesYRechazaInvalido() {
        val sinDoc = ClienteFormularioReglas.validar(
            tipoDocumento = "DNI",
            numeroDocumento = "123",
            nombre = "Ana Gómez",
            telefono = "",
            paisIso = "PE"
        )
        assertFalse(sinDoc.esValido)

        val consumidorFinal = ClienteFormularioReglas.validar(
            tipoDocumento = "DNI",
            numeroDocumento = "12345678",
            nombre = "Consumidor Final",
            telefono = "",
            paisIso = "PE"
        )
        assertFalse(consumidorFinal.esValido)

        val rucInvalido = ClienteFormularioReglas.validar(
            tipoDocumento = "RUC",
            numeroDocumento = "20123456789",
            nombre = "Botica Test",
            telefono = "",
            paisIso = "PE"
        )
        assertFalse(rucInvalido.esValido)

        val validoSinOpcionales = ClienteFormularioReglas.validar(
            tipoDocumento = "DNI",
            numeroDocumento = "12345678",
            nombre = "María Quispe",
            telefono = "",
            paisIso = "PE"
        )
        assertTrue(validoSinOpcionales.esValido)

        val celCorto = ClienteFormularioReglas.validar(
            tipoDocumento = "DNI",
            numeroDocumento = "12345678",
            nombre = "María Quispe",
            telefono = "99",
            paisIso = "PE"
        )
        assertFalse(celCorto.esValido)
    }

    @Test
    fun reglasPuntos_rechazaValoresVaciosOCero() {
        assertFalse(FidelizacionReglas.validarInputs("", "20", "0.25").esValido)
        assertFalse(FidelizacionReglas.validarInputs("0", "20", "0.25").esValido)
        assertFalse(FidelizacionReglas.validarInputs("10", "0", "0.25").esValido)
        assertFalse(FidelizacionReglas.validarInputs("10", "20", "0").esValido)
        assertTrue(FidelizacionReglas.validarInputs("10", "20", "0.25").esValido)
    }

    private fun ventaDemo(
        id: String,
        doc: String,
        nombre: String,
        total: Double,
        fechaMs: Long,
        producto: String,
        estado: String = Venta.ESTADO_COMPLETADA
    ): Venta = Venta(
        id = id,
        cliente = ClienteDeVenta(
            tipoDocumento = "DNI",
            numeroDocumento = doc,
            nombre = nombre,
            clienteId = doc
        ),
        items = listOf(ItemVenta(productoId = producto, nombreProducto = producto, cantidad = 1)),
        subtotal = total,
        total = total,
        fechaHoraMs = fechaMs,
        estado = estado
    )
}
