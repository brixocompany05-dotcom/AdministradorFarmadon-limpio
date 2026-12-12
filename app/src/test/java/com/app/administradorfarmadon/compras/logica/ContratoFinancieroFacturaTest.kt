package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para la Fase 1 del Plan Maestro de Corrección Financiera (R1, R3, R14).
 * Valida:
 * 1. Cálculos contables puros y verdad de saldo.
 * 2. Corrección del crédito acumulado en Notas de Crédito sucesivas.
 * 3. Reparto de devolución con regalo primero y reapertura solo de pagadas.
 * 4. Contrato de idempotencia y resolución de conflictos.
 */
class ContratoFinancieroFacturaTest {

    // ── 1. UNA SOLA VERDAD DE SALDO Y CÁLCULOS PUROS ──

    @Test
    fun `calculo de total papel respeta jerarquia y redondeo`() {
        // Prioridad: montoTotal > montoAcumulado > items
        assertEquals(100.0, CalculoFinancieroFactura.calcularTotalPapel(100.0, 60.0, 40.0), 0.001)
        assertEquals(60.0, CalculoFinancieroFactura.calcularTotalPapel(0.0, 60.0, 40.0), 0.001)
        assertEquals(40.0, CalculoFinancieroFactura.calcularTotalPapel(0.0, 0.0, 40.0), 0.001)
    }

    @Test
    fun `total efectivo y saldo pendiente descuentan ajustes y abonos vigentes`() {
        val totalPapel = 500.0
        val ajustes = listOf(50.0, 25.0) // Total ajustes: 75.0
        val totalAjustes = CalculoFinancieroFactura.calcularTotalAjustes(ajustes)
        assertEquals(75.0, totalAjustes, 0.001)

        val totalEfectivo = CalculoFinancieroFactura.calcularTotalEfectivo(totalPapel, totalAjustes)
        assertEquals(425.0, totalEfectivo, 0.001)

        // Abonos con uno anulado
        val abonos = listOf(
            AbonoFactura(id = "1", monto = 100.0, anulado = false),
            AbonoFactura(id = "2", monto = 50.0, anulado = true), // Anulado no cuenta
            AbonoFactura(id = "3", monto = 125.0, anulado = false)
        )
        val abonadoVigente = CalculoFinancieroFactura.calcularTotalAbonadoVigente(abonos, 0.0)
        assertEquals(225.0, abonadoVigente, 0.001)

        val saldoPendiente = CalculoFinancieroFactura.calcularSaldoPendiente(totalEfectivo, abonadoVigente, esAnulada = false)
        assertEquals(200.0, saldoPendiente, 0.001)

        // Factura anulada debe tener siempre deuda 0.0
        val saldoAnulada = CalculoFinancieroFactura.calcularSaldoPendiente(totalEfectivo, abonadoVigente, esAnulada = true)
        assertEquals(0.0, saldoAnulada, 0.001)
    }

    // ── 2. CORRECCIÓN DEL CRÉDITO ACUMULADO DE NOTAS DE CRÉDITO ──

    @Test
    fun `dos notas de credito sucesivas sobre factura pagada acreditan solo la diferencia nueva`() {
        // Escenario del Plan Maestro:
        // Factura 100, pagada 100.
        val totalPapel = 100.0
        val pagado = 100.0

        // Primera NC por 20 (ajustes previos = 0)
        val creditoNc1 = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
            totalPapel = totalPapel,
            totalAjustesPrevios = 0.0,
            montoNuevaNc = 20.0,
            totalAbonadoVigente = pagado
        )
        assertEquals(20.0, creditoNc1, 0.001)

        // Segunda NC por 20 (ajustes previos = 20)
        val creditoNc2 = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
            totalPapel = totalPapel,
            totalAjustesPrevios = 20.0,
            montoNuevaNc = 20.0,
            totalAbonadoVigente = pagado
        )
        // El bug anterior calculaba 40 y acreditaba 40 (acumulando 60 en total).
        // La corrección debe devolver exactamente 20:
        assertEquals(20.0, creditoNc2, 0.001)
        assertEquals(40.0, creditoNc1 + creditoNc2, 0.001)
    }

    @Test
    fun `nota de credito sobre factura parcialmente pagada no genera credito falso hasta superar el total efectivo`() {
        // Factura 100, pagada 70 (deuda pendiente = 30)
        val totalPapel = 100.0
        val pagado = 70.0

        // Primera NC por 20: reduce deuda viva de 30 a 10. No hay exceso pagado.
        val creditoNc1 = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
            totalPapel = totalPapel,
            totalAjustesPrevios = 0.0,
            montoNuevaNc = 20.0,
            totalAbonadoVigente = pagado
        )
        assertEquals(0.0, creditoNc1, 0.001)

        // Segunda NC por 20: total efectivo pasa a 60.
        // Como pagamos 70, ahora el exceso es 70 - 60 = 10.
        val creditoNc2 = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
            totalPapel = totalPapel,
            totalAjustesPrevios = 20.0,
            montoNuevaNc = 20.0,
            totalAbonadoVigente = pagado
        )
        assertEquals(10.0, creditoNc2, 0.001)
    }

    // ── 3. REPARTO ÚNICO DE UNIDADES DEVUELTAS (REGALO PRIMERO) ──

    @Test
    fun `devolucion devuelve primero unidades regaladas sin tocar costo ni reabrir pagadas`() {
        // Ítem con 10 pagadas ($10 c/u) y 2 regaladas (bonificación gratis).
        // Total físico recibido: 12. Costo recibido: $100.
        val reparto = RepartoDevolucionPedidoHelper.calcularRepartoItem(
            cantidadRecibidaPrevia = 10,
            cantidadRegaladaPrevia = 2,
            totalCostoRecibidoPrevio = 100.0,
            precioCompraFallback = 10.0,
            unidadesADevolver = 2
        )

        assertTrue(reparto.huboCambio)
        assertEquals(10, reparto.nuevaCantidadRecibida) // Sigue en 10 pagadas
        assertEquals(0, reparto.nuevaCantidadRegalada)   // Las 2 de regalo se devolvieron
        assertEquals(2, reparto.unidadesRegaladasDevueltas)
        assertEquals(0, reparto.unidadesPagadasDevueltas)
        // El costo debe seguir siendo 100 porque solo devolvimos regalo gratis
        assertEquals(100.0, reparto.nuevoTotalCostoRecibido, 0.001)
    }

    @Test
    fun `devolucion que excede el regalo descuenta regalo primero y luego reabre unidades pagadas con costo`() {
        // Ítem con 10 pagadas ($10 c/u) y 2 regaladas (bonificación gratis).
        // Total recibido: 12. Costo recibido: $100.
        // Se devuelven 4 unidades: 2 de regalo primero + 2 pagadas.
        val reparto = RepartoDevolucionPedidoHelper.calcularRepartoItem(
            cantidadRecibidaPrevia = 10,
            cantidadRegaladaPrevia = 2,
            totalCostoRecibidoPrevio = 100.0,
            precioCompraFallback = 10.0,
            unidadesADevolver = 4
        )

        assertTrue(reparto.huboCambio)
        assertEquals(8, reparto.nuevaCantidadRecibida)
        assertEquals(0, reparto.nuevaCantidadRegalada)
        assertEquals(2, reparto.unidadesRegaladasDevueltas)
        assertEquals(2, reparto.unidadesPagadasDevueltas)
        // El costo recibido debe bajar de 100 a 80 (2 pagadas a $10 c/u)
        assertEquals(80.0, reparto.nuevoTotalCostoRecibido, 0.001)
    }

    // ── 4. CONTRATO DE IDEMPOTENCIA Y HUELLAS ──

    @Test
    fun `estados del contrato de idempotencia son distinguibles`() {
        val aplicada = ResultadoOperacionFinanciera.Aplicada("OK")
        val yaAplicada = ResultadoOperacionFinanciera.YaAplicada("Duplicado seguro")
        val conflicto = ResultadoOperacionFinanciera.Conflicto("Montos no coinciden")
        val reintentable = ResultadoOperacionFinanciera.ErrorReintentable(Exception("timeout"), "Error de red")
        val permanente = ResultadoOperacionFinanciera.ErrorPermanente(Exception("invalido"), "Dato corrupto")

        assertTrue(aplicada.esExitosaOYaAplicada)
        assertTrue(yaAplicada.esExitosaOYaAplicada)
        assertFalse(conflicto.esExitosaOYaAplicada)
        assertFalse(reintentable.esExitosaOYaAplicada)
        assertFalse(permanente.esExitosaOYaAplicada)

        assertTrue(aplicada.esAplicada)
        assertFalse(aplicada.esYaAplicada)
        assertTrue(yaAplicada.esYaAplicada)
    }

    @Test
    fun `generacion de huella es determinista y sensible a cambios de contenido`() {
        val h1 = CalculoFinancieroFactura.generarHuellaAbono(
            monto = 50.0,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-1",
            pagos = null,
            usuarioEmail = "caja@farmacia.com",
            notas = "Abono inicial"
        )
        val h2 = CalculoFinancieroFactura.generarHuellaAbono(
            monto = 50.0,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-1",
            pagos = null,
            usuarioEmail = "caja@farmacia.com",
            notas = "Abono inicial"
        )
        val h3 = CalculoFinancieroFactura.generarHuellaAbono(
            monto = 50.01,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-1",
            pagos = null,
            usuarioEmail = "caja@farmacia.com",
            notas = "Abono inicial"
        )
        assertEquals(h1, h2)
        assertFalse(h1 == h3)
    }

    @Test
    fun `factura con nota de credito al 100 por ciento queda totalmente saldada y pagada`() {
        val factura = com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra(
            montoTotal = 100.0,
            montoPagado = 0.0,
            ajustesFactura = listOf(
                com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura(
                    id = "nc1",
                    monto = 100.0,
                    numeroDocumento = "NC-100"
                )
            )
        )
        assertEquals(100.0, factura.totalPapel, 0.001)
        assertEquals(100.0, factura.totalAjustes, 0.001)
        assertEquals(0.0, factura.totalEfectivo, 0.001)
        assertEquals(0.0, factura.saldoPendienteReal, 0.001)
        assertEquals(
            "CUBIERTA POR NC",
            CalculoFinancieroFactura.clasificarEstadoPago(
                saldoPendiente = factura.saldoPendienteReal,
                totalAbonadoVigente = factura.totalAbonadoReal,
                esAnulada = false,
                totalPapel = factura.totalPapel,
                totalAjustes = factura.totalAjustes,
                dineroReal = factura.dineroRealPagado,
                creditoAplicado = factura.creditoProveedorAplicado
            )
        )
        assertTrue(factura.esCubiertaPorNotaCredito)
        assertTrue(factura.esTotalmentePagada)
    }

    @Test
    fun `nota de credito que genera exactamente 1 centavo de credito se calcula correctamente`() {
        val credito = CalculoFinancieroFactura.calcularCreditoNuevoPorNotaCredito(
            totalPapel = 100.0,
            totalAjustesPrevios = 0.0,
            montoNuevaNc = 0.01,
            totalAbonadoVigente = 100.0
        )
        assertEquals(0.01, credito, 0.0001)
        assertTrue(credito > 0.00)
    }

    @Test
    fun `anulacion de factura con NC previa resta totalEfectivo al pedido evitando doble descuento`() {
        // Orden facturada originalmente por 100.0
        val montoFacturadoOrdenInicial = 100.0

        // Factura de 100.0 con una NC previa de 20.0 (totalEfectivo = 80.0)
        val totalPapelFactura = 100.0
        val ncPrevia = 20.0
        val totalAjustes = CalculoFinancieroFactura.calcularTotalAjustes(listOf(ncPrevia))
        val totalEfectivoFactura = CalculoFinancieroFactura.calcularTotalEfectivo(totalPapelFactura, totalAjustes)
        assertEquals(80.0, totalEfectivoFactura, 0.001)

        // Al aplicar la NC previa, la orden ya bajó su montoFacturadoReal en 20.0 -> queda en 80.0
        val montoOrdenTrasNc = CalculoFinancieroFactura.redondear2(montoFacturadoOrdenInicial - ncPrevia)
        assertEquals(80.0, montoOrdenTrasNc, 0.001)

        // Al anular la factura, restar totalEfectivoFactura (80.0) deja la orden exactamente en 0.0
        val montoFinalOrden = CalculoFinancieroFactura.redondear2(
            (montoOrdenTrasNc - totalEfectivoFactura).coerceAtLeast(0.0)
        )
        assertEquals(0.0, montoFinalOrden, 0.001)

        // Si se hubiera restado totalPapel (100.0) erróneamente:
        // 80.0 - 100.0 habría intentado descontar 120.0 en total de la orden original de 100.0
        val montoErroneo = (montoOrdenTrasNc - totalPapelFactura)
        assertTrue("Restar totalPapel causa doble descuento", montoErroneo < 0.0)
    }

    @Test
    fun `anulacion calcula remanente decidido descontando el saldo ya acreditado por notas de credito`() {
        val totalPagado = 100.0
        val yaAcreditadoPorNotas = 30.0

        // El remanente a decidir no debe ser el bruto (100.0), sino lo que queda por devolver (70.0)
        val plataDevolvible = (totalPagado - yaAcreditadoPorNotas).coerceAtLeast(0.0)
        assertEquals(70.0, plataDevolvible, 0.001)

        // Si todo ya fue acreditado por NCs (ej. 100.0 de 100.0), no queda dinero por decidir
        val totalAcreditadoCompleto = 100.0
        val remanenteCero = (totalPagado - totalAcreditadoCompleto).coerceAtLeast(0.0)
        assertEquals(0.0, remanenteCero, 0.001)
    }

    // ── 5. MÉTODO DE CRÉDITO EXACTO Y CLASIFICACIÓN DE ESTADO (R1, R3, R5.1) ──

    @Test
    fun `esMetodoCreditoProveedor coincide exactamente y rechaza subcadenas parciales`() {
        assertTrue(CalculoFinancieroFactura.esMetodoCreditoProveedor("Crédito del proveedor"))
        assertTrue(CalculoFinancieroFactura.esMetodoCreditoProveedor("Credito del proveedor"))
        assertTrue(CalculoFinancieroFactura.esMetodoCreditoProveedor("  crédito del proveedor  "))
        assertTrue(CalculoFinancieroFactura.esMetodoCreditoProveedor("CREDITO DEL PROVEEDOR"))

        // Subcadenas parciales deben ser rechazadas estrictamente (no regex/contains)
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor("Crédito"))
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor("proveedor"))
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor("Crédito bancario"))
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor("Crédito 30 días"))
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor("Saldo a favor del proveedor"))
        assertFalse(CalculoFinancieroFactura.esMetodoCreditoProveedor(""))
    }

    @Test
    fun `pago cubierto con credito proveedor jamas pasa a Pagada sino a Cubierta por credito`() {
        val estado = CalculoFinancieroFactura.clasificarEstadoPago(
            saldoPendiente = 0.0,
            totalAbonadoVigente = 100.0,
            esAnulada = false,
            totalPapel = 100.0,
            totalAjustes = 0.0,
            dineroReal = 0.0,
            creditoAplicado = 100.0
        )
        assertEquals("CUBIERTA POR CRÉDITO", estado)
    }

    @Test
    fun `pago cubierto con dinero real pasa a Pagada`() {
        val estado = CalculoFinancieroFactura.clasificarEstadoPago(
            saldoPendiente = 0.0,
            totalAbonadoVigente = 100.0,
            esAnulada = false,
            totalPapel = 100.0,
            totalAjustes = 0.0,
            dineroReal = 100.0,
            creditoAplicado = 0.0
        )
        assertEquals("PAGADA", estado)
    }

    @Test
    fun `factura cubierta totalmente por notas de credito pasa a Cubierta por NC`() {
        val estado = CalculoFinancieroFactura.clasificarEstadoPago(
            saldoPendiente = 0.0,
            totalAbonadoVigente = 0.0,
            esAnulada = false,
            totalPapel = 150.0,
            totalAjustes = 150.0,
            dineroReal = 0.0,
            creditoAplicado = 0.0
        )
        assertEquals("CUBIERTA POR NC", estado)
    }

    @Test
    fun `nota de credito parcial sin pagos se clasifica como ajuste parcial y no como abono`() {
        val estado = CalculoFinancieroFactura.clasificarEstadoPago(
            saldoPendiente = 80.0,
            totalAbonadoVigente = 0.0,
            esAnulada = false,
            totalPapel = 100.0,
            totalAjustes = 20.0,
            dineroReal = 0.0,
            creditoAplicado = 0.0
        )
        assertEquals("AJUSTE PARCIAL", estado)
    }
}

