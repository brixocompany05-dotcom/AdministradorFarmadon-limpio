package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MetricasFinancierasProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorRecomendacionAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProyeccionLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del motor de recomendación de Analítica.
 *
 * Regla: la acción debe nacer de números reales, sin inventar tiempo de
 * proveedor ni cantidad de compra cuando ese dato no existe.
 */
class MotorRecomendacionAnaliticaTest {

    private fun producto(stockCajas: Double, minimoCajas: Double = 6.0): MoldeProductos =
        MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            stockMinimoBase = minimoCajas
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    cantidad = stockCajas,
                    vencimiento = "12/2028"
                )
            )
        }

    private fun resumen(
        ventaCajas: Double,
        lotes: List<ProyeccionLote> = emptyList(),
        ventasNetas: Int = 4
    ): ResumenAnaliticaProducto = ResumenAnaliticaProducto(
        totalVendidoUltimos30Dias = ventaCajas,
        totalConsumoFisico30Dias = ventaCajas,
        promedioVentaDiaria = ventaCajas / 30.0,
        diasStockAutonomia = null,
        tieneHistorialSuficiente = ventasNetas > 0,
        lotesAnalizados = lotes,
        totalDineroEnRiesgo = lotes.sumOf { it.dineroEnRiesgo },
        totalUnidadesEnRiesgo = lotes.sumOf { it.unidadesSobrantesEstimadas },
        totalUnidadesRiesgoVencimiento = lotes.sumOf { it.unidadesSobrantesPorVencimiento },
        totalUnidadesBloqueadas = 0.0,
        hayLotesEnRiesgo = lotes.any { it.dineroEnRiesgo > 0.01 },
        tendenciaSemanas = emptyList(),
        tendenciaGeneral = "",
        desglosePresentaciones = emptyList(),
        metricasFinancieras = MetricasFinancierasProducto(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        ritmoDetalle = "",
        ventasNetas30Dias = ventasNetas
    )

    private fun loteConSobrante(
        numero: String = "L1",
        sobranteCajas: Double = 1.0,
        dinero: Double = 2.0
    ): ProyeccionLote = ProyeccionLote(
        loteId = numero,
        numeroLote = numero,
        vencimiento = "12/2026",
        diasRestantes = 20,
        stockDisponible = 5.0,
        stockVendible = 4.0,
        unidadesBloqueadas = 0.0,
        costoUnitario = 2.0,
        unidadesEstimadasVenta = 3.0,
        unidadesSobrantesPorVencimiento = sobranteCajas,
        unidadesSobrantesEstimadas = sobranteCajas,
        dineroEnRiesgo = dinero,
        estado = EstadoProyeccionLote.RIESGO_SOBRANTE,
        explicacionSincera = "",
        accionSugerida = "",
        porcentajeVidaRestante = 0.2f,
        fechaLimiteCanje = "30/11/2026"
    )

    @Test
    fun `sin ventas no repone a ciegas`() {
        val r = MotorRecomendacionAnalitica.calcular(producto(9.8), resumen(0.0, ventasNetas = 0))

        assertTrue(r.titulo.contains("no repongas", ignoreCase = true))
        assertEquals(null, r.coberturaDias)
    }

    @Test
    fun `agotado sin ventas netas repone, no dice no repongas`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(0.0, minimoCajas = 0.0),
            resumen(0.0, ventasNetas = 0)
        )

        assertTrue(r.titulo.contains("no hay stock", ignoreCase = true))
        assertFalse(r.titulo.contains("no repongas", ignoreCase = true))
        assertEquals(0, r.coberturaDias)
        assertTrue(r.detalle.contains("Quedan 0 cajas", ignoreCase = true))
    }

    @Test
    fun `cobertura critica repone con cobertura sin entrega`() {
        val r = MotorRecomendacionAnalitica.calcular(producto(0.5, minimoCajas = 0.0), resumen(3.1))

        assertEquals("Repón ahora", r.titulo)
        assertEquals(5, r.coberturaDias)
        assertTrue(r.detalle.contains("Pide ", ignoreCase = true))
        assertTrue(r.detalle.contains("15 días", ignoreCase = true))
    }

    @Test
    fun `cobertura ajustada programa la reposicion`() {
        val r = MotorRecomendacionAnalitica.calcular(producto(2.0, minimoCajas = 0.0), resumen(3.1))

        assertEquals("Compra pronto", r.titulo)
        assertEquals(19, r.coberturaDias)
    }

    @Test
    fun `cobertura suficiente no compra`() {
        val r = MotorRecomendacionAnalitica.calcular(producto(9.8), resumen(3.1))

        assertEquals("No compres todavía", r.titulo)
        assertEquals(95, r.coberturaDias)
        assertTrue(r.detalle.contains("Revisa cuando queden"))
    }

    @Test
    fun `lote con sobrante manda sobre la compra`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(9.8),
            resumen(3.1, lotes = listOf(loteConSobrante()))
        )

        assertTrue(r.titulo.contains("Canjea el lote L1"))
        assertTrue(r.detalle.contains("1 caja"))
        assertTrue(r.detalle.contains("S/ 2.00"))
    }

    @Test
    fun `pocas ventas se declaran como historial corto`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(9.8),
            resumen(3.1, ventasNetas = 1)
        )

        assertTrue(r.confianza.contains("Historial corto"))
    }

    @Test
    fun `el stock en cuarentena no se cuenta como vendible`() {
        val p = MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            stockMinimoBase = 0.0
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    cantidad = 1.0,
                    cantidadBloqueada = 10.0,
                    vencimiento = "12/2028"
                )
            )
        }

        val r = MotorRecomendacionAnalitica.calcular(p, resumen(3.1))

        // 1 caja = 100 tabletas; a 10.3/día alcanza para 9 días.
        assertEquals(10, r.coberturaDias)
        assertEquals("Compra pronto", r.titulo)
    }

    @Test
    fun `demanda adaptativa reciente adelanta aviso y baja rotacion no infla colchon`() {
        val resumenAcelerado = resumen(ventaCajas = 3.0, ventasNetas = 6).copy(
            demandaDiariaAdaptativa = 0.25
        )
        val rAlta = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 2.0, minimoCajas = 0.0),
            resumenAcelerado
        )
        assertEquals("Compra pronto", rAlta.titulo)
        assertEquals(8, rAlta.coberturaDias)

        val resumenLento = resumen(ventaCajas = 1.0, ventasNetas = 1).copy(
            demandaDiariaAdaptativa = 0.033
        )
        val rBaja = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 1.0, minimoCajas = 0.0),
            resumenLento
        )
        assertEquals("Compra pronto", rBaja.titulo)
    }
}
