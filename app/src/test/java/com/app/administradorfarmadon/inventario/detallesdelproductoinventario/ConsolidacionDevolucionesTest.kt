package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de la consolidación venta ↔ devolución.
 *
 * Regla: una devolución descuenta la venta que la originó, no otra venta del
 * mismo producto. Una venta con dos presentaciones sigue siendo una sola venta.
 */
class ConsolidacionDevolucionesTest {

    private val diaMs = 86_400_000L
    private val ahoraMs = 1_700_000_000_000L

    private fun producto(): MoldeProductos = MoldeProductos().apply {
        empaque = "Caja"
        contenido = "100"
        contenidoUnidad = "Tab"
        stockMinimoBase = 6.0
        lotes = mapOf(
            "L1" to LoteProducto(
                numero = "L1",
                cantidad = 10.0,
                vencimiento = "12/2028"
            )
        )
    }

    private fun movimiento(
        id: String,
        tipo: String,
        cantidad: Double,
        cantidadTotal: Double,
        fechaMs: Long,
        ventaId: String = "",
        ventaNumero: String = "",
        referenciaId: String = "",
        referenciaNumero: String = "",
        presentacion: String = "Caja x 100"
    ): MovimientoInventario = MovimientoInventario(
        id = id,
        productoId = "prod-1",
        tipo = tipo,
        cantidad = cantidad,
        cantidadTotal = cantidadTotal,
        fechaMs = fechaMs,
        fecha = "",
        presentacionNombre = presentacion,
        unidadVisual = presentacion,
        referenciaId = referenciaId,
        referenciaNumero = referenciaNumero,
        ventaId = ventaId,
        ventaNumero = ventaNumero
    )

    private fun venta(
        ticket: String,
        ventaId: String,
        fechaMs: Long,
        presentacion: String = "Caja x 100",
        cantidadTotal: Double = 1.0,
        idMovimiento: String = ""
    ): MovimientoInventario = movimiento(
        id = idMovimiento.ifBlank { "venta_${ventaId}_$ticket" },
        tipo = "SALIDA_VENTA",
        cantidad = -1.0,
        cantidadTotal = -cantidadTotal,
        fechaMs = fechaMs,
        ventaId = ventaId,
        referenciaId = ventaId,
        referenciaNumero = ticket,
        presentacion = presentacion
    )

    private fun devolucion(
        ticketDevolucion: String,
        ticketVenta: String,
        fechaMs: Long,
        ventaId: String = "",
        referenciaId: String = "",
        presentacion: String = "Caja x 100",
        cantidadTotal: Double = 1.0,
        tipo: String = "ENTRADA_DEVOLUCION",
        cantidad: Double = 1.0
    ): MovimientoInventario = movimiento(
        id = "dev_$ticketDevolucion",
        tipo = tipo,
        cantidad = cantidad,
        cantidadTotal = cantidadTotal,
        fechaMs = fechaMs,
        ventaId = ventaId,
        ventaNumero = ticketVenta,
        referenciaId = referenciaId,
        referenciaNumero = "$ticketDevolucion ($ticketVenta)",
        presentacion = presentacion
    )

    @Test
    fun `una devolucion con ventaId descuenta su propia venta`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000001", "v1", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "BC01-000001",
                    ticketVenta = "B001-000001",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v1",
                    referenciaId = "dev_1"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(1, lineas.size)
        assertEquals(0.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una devolucion antigua sin ventaId se vincula por el comprobante`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000003", "v3", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "BC01-000003",
                    ticketVenta = "B001-000003",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "",
                    referenciaId = "dev_3"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(1, lineas.size)
        assertEquals(0.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `devolver la caja conserva el blister de la misma venta`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000001", "v1", ahoraMs - 2L * diaMs, "Caja x 100", 1.0),
                venta("B001-000001", "v1", ahoraMs - 2L * diaMs, "Blisterx10", 0.1),
                devolucion(
                    ticketDevolucion = "BC01-000002",
                    ticketVenta = "B001-000001",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v1",
                    referenciaId = "dev_1",
                    presentacion = "Caja x 100"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(2, lineas.size)
        assertEquals(0.1, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
        assertEquals(1, lineas.count { it.consumoFisicoNeto > 0.001 })
    }

    @Test
    fun `una devolucion no descuenta la venta de otro ticket`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000010", "v10", ahoraMs - 2L * diaMs),
                venta("B001-000011", "v11", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "BC01-000010",
                    ticketVenta = "B001-000010",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v10",
                    referenciaId = "dev_10"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(1.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `la caja con y sin la palabra Tab es el mismo formato`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000021", "v21", ahoraMs - 2L * diaMs, "Caja x 100 Tab"),
                devolucion(
                    ticketDevolucion = "BC01-000021",
                    ticketVenta = "B001-000021",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v21",
                    referenciaId = "dev_21",
                    presentacion = "Caja x 100"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(0.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una devolucion a proveedor no resta ventas del mostrador`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000040", "v40", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "DP01-000040",
                    ticketVenta = "B001-000040",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v40",
                    referenciaId = "dev_prov_40",
                    tipo = "SALIDA_DEVOLUCION_PROVEEDOR",
                    cantidad = -1.0,
                    cantidadTotal = -1.0
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(1.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una anulacion de factura de compra no resta ventas del mostrador`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000041", "v41", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "ANUL-000041",
                    ticketVenta = "B001-000041",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v41",
                    referenciaId = "anul_factura_41",
                    tipo = "EGRESO_ANULACION_FACTURA",
                    cantidad = 1.0,
                    cantidadTotal = 1.0
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(1.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una anulacion de venta si descuenta su propia venta`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000042", "v42", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "ANUL-000042",
                    ticketVenta = "B001-000042",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v42",
                    referenciaId = "anul_venta_42",
                    tipo = "ANULACION_VENTA",
                    cantidad = 1.0,
                    cantidadTotal = 1.0
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(0.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una devolucion sin venta vinculada no resta una venta ajena`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta("B001-000050", "v50", ahoraMs - 2L * diaMs),
                venta("B001-000051", "v51", ahoraMs - 2L * diaMs),
                movimiento(
                    id = "dev_sin_vinculo",
                    tipo = "ENTRADA_DEVOLUCION",
                    cantidad = 1.0,
                    cantidadTotal = 1.0,
                    fechaMs = ahoraMs - diaMs,
                    referenciaId = "dev_sin_vinculo",
                    referenciaNumero = "BC01-000099"
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(2.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `una devolucion de dos cajas descuenta las dos lineas del mismo ticket`() {
        val lineas = AnaliticaRotacionHelper.consolidarLineasVenta(
            movimientos = listOf(
                venta(
                    ticket = "B001-000060",
                    ventaId = "v60",
                    fechaMs = ahoraMs - 2L * diaMs,
                    idMovimiento = "venta_v60_lote_a"
                ),
                venta(
                    ticket = "B001-000060",
                    ventaId = "v60",
                    fechaMs = ahoraMs - 2L * diaMs,
                    idMovimiento = "venta_v60_lote_b"
                ),
                devolucion(
                    ticketDevolucion = "BC01-000060",
                    ticketVenta = "B001-000060",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v60",
                    referenciaId = "dev_60",
                    cantidad = 2.0,
                    cantidadTotal = 2.0
                )
            ),
            producto = producto(),
            limiteInferior30Dias = ahoraMs - 30L * diaMs,
            ahoraMs = ahoraMs
        )

        assertEquals(0.0, lineas.sumOf { it.consumoFisicoNeto }, 0.001)
    }

    @Test
    fun `las ventas netas cuentan tickets y no lineas de movimiento`() {
        val resumen = AnaliticaRotacionHelper.calcular(
            producto = producto(),
            movimientos = listOf(
                venta("B001-000001", "v1", ahoraMs - 2L * diaMs),
                venta("B001-000002", "v2", ahoraMs - 2L * diaMs),
                venta("B001-000003", "v3", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "BC01-000001",
                    ticketVenta = "B001-000001",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v1",
                    referenciaId = "dev_1"
                )
            ),
            ahoraMs = ahoraMs
        )

        assertEquals(2.0, resumen.totalConsumoFisico30Dias, 0.001)
        assertEquals(2, resumen.ventasNetas30Dias)
        assertEquals(3, resumen.ticketsVenta30Dias)
        assertEquals(1, resumen.ticketsDevueltos30Dias)
        assertTrue(resumen.ritmoDetalle.contains("2 de 3 ventas"))
    }

    @Test
    fun `el mapa de consumo no deja una venta que fue devuelta`() {
        val mapa = AnaliticaRotacionHelper.construirMapaConsumo(
            producto = producto(),
            movimientos = listOf(
                venta("B001-000001", "v1", ahoraMs - 2L * diaMs),
                devolucion(
                    ticketDevolucion = "BC01-000001",
                    ticketVenta = "B001-000001",
                    fechaMs = ahoraMs - diaMs,
                    ventaId = "v1",
                    referenciaId = "dev_1"
                )
            ),
            ahoraMs = ahoraMs
        )

        assertTrue(mapa.isEmpty())
    }

    @Test
    fun `el mapa de consumo conserva la venta neta real`() {
        val mapa = AnaliticaRotacionHelper.construirMapaConsumo(
            producto = producto(),
            movimientos = listOf(venta("B001-000001", "v1", ahoraMs - 2L * diaMs)),
            ahoraMs = ahoraMs
        )

        assertEquals(1.0, mapa.values.sum(), 0.001)
    }

    @Test
    fun `descontar consumo ajusta el dia original de la venta`() {
        val fechaVenta = ahoraMs - 2L * diaMs
        val clave = RotacionStockHelper.claveDia(fechaVenta)

        val ajustado = RotacionStockHelper.descontarConsumo(
            mapaConsumo = mapOf(clave to 2.0),
            fechaVentaMs = fechaVenta,
            ahoraMs = ahoraMs,
            cantidadFisica = 2.0
        )

        assertTrue(ajustado!!.isEmpty())
    }

    @Test
    fun `descontar consumo ignora una venta fuera de la ventana`() {
        val fechaVenta = ahoraMs - 40L * diaMs

        val ajustado = RotacionStockHelper.descontarConsumo(
            mapaConsumo = mapOf(RotacionStockHelper.claveDia(fechaVenta) to 2.0),
            fechaVentaMs = fechaVenta,
            ahoraMs = ahoraMs,
            cantidadFisica = 1.0
        )

        assertNull(ajustado)
    }
}
