package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorDiagnosticoDemandaTest {

    private fun resumenBase(
        ventas30d: Double = 0.0,
        ventasNetas: Int = 0,
        margenPct: Double = 30.0,
        precioCompra: Double = 8.0,
        precioVenta: Double = 12.0,
        costoPorDefinir: Boolean = false,
        riesgoVencimiento: Double = 0.0
    ): ResumenAnaliticaProducto {
        val promedio = ventas30d / 30.0
        return ResumenAnaliticaProducto(
            totalVendidoUltimos30Dias = ventas30d,
            totalConsumoFisico30Dias = ventas30d,
            promedioVentaDiaria = promedio,
            diasStockAutonomia = null,
            tieneHistorialSuficiente = ventas30d > 0.0,
            lotesAnalizados = emptyList(),
            totalDineroEnRiesgo = 0.0,
            totalUnidadesEnRiesgo = riesgoVencimiento,
            totalUnidadesRiesgoVencimiento = riesgoVencimiento,
            totalUnidadesBloqueadas = 0.0,
            hayLotesEnRiesgo = riesgoVencimiento > 0.0,
            tendenciaSemanas = emptyList(),
            tendenciaGeneral = "estable",
            desglosePresentaciones = emptyList(),
            metricasFinancieras = MetricasFinancierasProducto(
                precioCompra = precioCompra,
                precioVenta = precioVenta,
                margenUnitarioDinero = (precioVenta - precioCompra).coerceAtLeast(0.0),
                margenPorcentaje = margenPct,
                gananciaGenerada30Dias = ventas30d * (precioVenta - precioCompra).coerceAtLeast(0.0),
                capitalInmovilizadoStock = 0.0,
                costoPorDefinir = costoPorDefinir
            ),
            ritmoDetalle = "",
            ventasNetas30Dias = ventasNetas,
            demandaDiariaAdaptativa = promedio
        )
    }

    @Test
    fun `producto agotado con ventas sin costo ni proveedor pide 2 cajas y detecta origen manual`() {
        val producto = MoldeProductos(
            indice = "prod_amox",
            nombre = "Amoxicilina 500 mg",
            activo = true,
            stockMinimoBase = 2.0,
            precioCompra = 0.0,
            empaque = "Caja"
        )
        val resumen = resumenBase(
            ventas30d = 2.0,
            ventasNetas = 2,
            margenPct = 0.0,
            precioCompra = 0.0,
            precioVenta = 12.0,
            costoPorDefinir = true
        )
        val movimientos = listOf(
            MovimientoInventario(id = "m1", tipo = "ENTRADA", cantidad = 2.0, fechaMs = 1_700_000_000_000L)
        )

        val diag = MotorDiagnosticoDemanda.evaluar(producto, resumen, ritmo = null, movimientos = movimientos)

        assertEquals(VeredictoDemanda.CONVIENE_PEDIR, diag.veredicto)
        assertEquals(2, diag.cantidadSugerida)
        assertEquals(OrigenProductoDemanda.CARGA_MANUAL_SIN_PROVEEDOR, diag.origenProducto)
        assertFalse(diag.tieneCostoReal)
        assertNull(diag.margenRealPorcentaje)
        assertTrue(diag.preguntaAccionLocal.contains("proveedor", ignoreCase = true))
    }

    @Test
    fun `detecta proveedor en historial de lotes cuando ficha no tiene proveedor asignado`() {
        val producto = MoldeProductos(
            indice = "prod_hist",
            nombre = "Paracetamol 500 mg",
            activo = true,
            stockMinimoBase = 3.0,
            empaque = "Caja",
            lotes = mapOf(
                "l1" to LoteProducto(
                    loteId = "l1",
                    cantidad = 0.0,
                    proveedorId = "prov_1",
                    proveedorNombre = "Droguería Norte",
                    costoCompraUnitario = 7.5,
                    createdAt = "2026-11-01"
                )
            )
        )
        val resumen = resumenBase(ventas30d = 4.0, ventasNetas = 4, margenPct = 25.0, precioCompra = 7.5, precioVenta = 10.0)

        val diag = MotorDiagnosticoDemanda.evaluar(producto, resumen, ritmo = null, movimientos = emptyList())

        assertEquals(VeredictoDemanda.CONVIENE_PEDIR, diag.veredicto)
        assertEquals(OrigenProductoDemanda.PROVEEDOR_EN_HISTORIAL, diag.origenProducto)
        assertEquals("prov_1", diag.proveedorDetectadoId)
        assertEquals("Droguería Norte", diag.proveedorDetectadoNombre)
        assertTrue(diag.preguntaAccionLocal.contains("Droguería Norte"))
    }

    @Test
    fun `riesgo de vencimiento prioriza LENTO_O_RIESGO_VENCIMIENTO antes que pedir`() {
        val producto = MoldeProductos(
            indice = "prod_venc",
            nombre = "Jarabe X",
            activo = true,
            stockMinimoBase = 5.0,
            lotes = mapOf("l1" to LoteProducto(loteId = "l1", cantidad = 2.0, costoCompraUnitario = 10.0))
        )
        val resumen = resumenBase(ventas30d = 1.0, ventasNetas = 1, riesgoVencimiento = 2.0)

        val diag = MotorDiagnosticoDemanda.evaluar(producto, resumen, ritmo = null, movimientos = emptyList())

        assertEquals(VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO, diag.veredicto)
        assertEquals(0, diag.cantidadSugerida)
    }

    @Test
    fun `margen menor al 10 por ciento marca MARGEN_BAJO`() {
        val producto = MoldeProductos(
            indice = "prod_margen",
            nombre = "Vitamina C",
            activo = true,
            stockMinimoBase = 2.0,
            precioCompra = 9.5
        )
        val resumen = resumenBase(ventas30d = 5.0, ventasNetas = 5, margenPct = 5.0, precioCompra = 9.5, precioVenta = 10.0)

        val diag = MotorDiagnosticoDemanda.evaluar(producto, resumen, ritmo = null, movimientos = emptyList())

        assertEquals(VeredictoDemanda.MARGEN_BAJO, diag.veredicto)
        assertEquals(0, diag.cantidadSugerida)
    }

    @Test
    fun `stock saludable sobre minimo con cobertura amplia marca NO_HACE_FALTA_PEDIR`() {
        val producto = MoldeProductos(
            indice = "prod_ok",
            nombre = "Ibuprofeno",
            activo = true,
            stockMinimoBase = 2.0,
            precioCompra = 5.0,
            lotes = mapOf("l1" to LoteProducto(loteId = "l1", cantidad = 10.0, costoCompraUnitario = 5.0))
        )
        val resumen = resumenBase(ventas30d = 6.0, ventasNetas = 6, margenPct = 40.0, precioCompra = 5.0, precioVenta = 8.5)

        val diag = MotorDiagnosticoDemanda.evaluar(producto, resumen, ritmo = null, movimientos = emptyList())

        assertEquals(VeredictoDemanda.NO_HACE_FALTA_PEDIR, diag.veredicto)
        assertEquals(0, diag.cantidadSugerida)
    }
}
