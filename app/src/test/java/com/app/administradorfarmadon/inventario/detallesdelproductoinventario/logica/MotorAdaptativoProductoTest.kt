package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotorAdaptativoProductoTest {

    private fun resumenBase(
        consumo30d: Double = 30.0,
        ventasNetas: Int = 15,
        demandaAdaptativa: Double = 1.0,
        unidadesRiesgoVencimiento: Double = 0.0,
        hayLotesEnRiesgo: Boolean = false
    ) = ResumenAnaliticaProducto(
        totalVendidoUltimos30Dias = consumo30d,
        totalConsumoFisico30Dias = consumo30d,
        promedioVentaDiaria = consumo30d / 30.0,
        diasStockAutonomia = null,
        tieneHistorialSuficiente = ventasNetas >= 5,
        lotesAnalizados = emptyList(),
        totalDineroEnRiesgo = 0.0,
        totalUnidadesEnRiesgo = unidadesRiesgoVencimiento,
        totalUnidadesRiesgoVencimiento = unidadesRiesgoVencimiento,
        totalUnidadesBloqueadas = 0.0,
        hayLotesEnRiesgo = hayLotesEnRiesgo,
        tendenciaSemanas = emptyList(),
        tendenciaGeneral = "Estable",
        desglosePresentaciones = emptyList(),
        metricasFinancieras = MetricasFinancierasProducto(
            precioCompra = 0.0,
            precioVenta = 0.0,
            margenUnitarioDinero = 0.0,
            margenPorcentaje = 0.0,
            gananciaGenerada30Dias = 0.0,
            capitalInmovilizadoStock = 0.0
        ),
        ritmoDetalle = "",
        ventasNetas30Dias = ventasNetas,
        desviacionDiariaFisica = 0.5,
        demandaDiariaAdaptativa = demandaAdaptativa
    )

    private fun productoConStock(stock: Double, minimo: Double = 5.0) = MoldeProductos(
        indice = "p1",
        nombre = "Paracetamol 500 mg",
        empaque = "Caja",
        stockMinimoBase = minimo,
        diasAlertaVencimiento = 30,
        activo = true,
        lotes = mapOf("L1" to LoteProducto(numero = "L1", cantidad = stock, vencimiento = "12/2028"))
    )

    @Test
    fun `producto agotado con ventas eleva factor Z para evitar nuevos quiebres`() {
        val perfil = MotorAdaptativoProducto.evaluar(
            producto = productoConStock(stock = 0.0),
            resumen = resumenBase(consumo30d = 30.0, ventasNetas = 20, demandaAdaptativa = 1.4),
            leadDias = 10
        )
        assertEquals(1.0, perfil.riesgoQuiebre, 0.001)
        assertTrue(perfil.factorServicioZ > MotorAdaptativoProducto.Z_BASE)
    }

    @Test
    fun `producto con alto riesgo de vencimiento baja factor Z y adelanta dias de alerta`() {
        val perfil = MotorAdaptativoProducto.evaluar(
            producto = productoConStock(stock = 20.0),
            resumen = resumenBase(
                consumo30d = 10.0,
                ventasNetas = 5,
                demandaAdaptativa = 0.33,
                unidadesRiesgoVencimiento = 12.0,
                hayLotesEnRiesgo = true
            ),
            leadDias = 10
        )
        assertTrue(perfil.riesgoVencimiento >= 0.5)
        assertTrue(perfil.factorServicioZ < MotorAdaptativoProducto.Z_BASE)
        assertEquals(30, perfil.adelantarDiasVencimiento)
    }

    @Test
    fun `stock sin ventas recientes marca riesgo de inmovilizado y adelanta vigilancia`() {
        val perfil = MotorAdaptativoProducto.evaluar(
            producto = productoConStock(stock = 10.0),
            resumen = resumenBase(consumo30d = 0.0, ventasNetas = 0, demandaAdaptativa = 0.0),
            leadDias = 15
        )
        assertTrue(perfil.riesgoInmovilizado >= 0.70)
        assertEquals(30, perfil.adelantarDiasVencimiento)
    }
}
