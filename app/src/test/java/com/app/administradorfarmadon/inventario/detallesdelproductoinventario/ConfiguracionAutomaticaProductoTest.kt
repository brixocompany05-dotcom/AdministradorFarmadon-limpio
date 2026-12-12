package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ConfiguracionAutomaticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MetricasFinancierasProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del motor de configuración automática.
 *
 * Regla: sin entrega medida no se inventa; con ventas se calcula mínimo y
 * aviso; sin ventas se mantiene 1 caja y se avisa el vencimiento a 120 días.
 */
class ConfiguracionAutomaticaProductoTest {

    private fun producto(minimoCajas: Double = 6.0): MoldeProductos =
        MoldeProductos().apply {
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            stockMinimoBase = minimoCajas
            lotes = mapOf(
                "L1" to LoteProducto(
                    numero = "L1",
                    cantidad = 10.0,
                    vencimiento = "12/2028"
                )
            )
        }

    private fun resumen(
        ventaCajas: Double,
        desviacionCajas: Double = 0.0,
        ventasNetas: Int = 10
    ): ResumenAnaliticaProducto = ResumenAnaliticaProducto(
        totalVendidoUltimos30Dias = ventaCajas,
        totalConsumoFisico30Dias = ventaCajas,
        promedioVentaDiaria = ventaCajas / 30.0,
        diasStockAutonomia = null,
        tieneHistorialSuficiente = ventasNetas > 0,
        lotesAnalizados = emptyList(),
        totalDineroEnRiesgo = 0.0,
        totalUnidadesEnRiesgo = 0.0,
        totalUnidadesRiesgoVencimiento = 0.0,
        totalUnidadesBloqueadas = 0.0,
        hayLotesEnRiesgo = false,
        tendenciaSemanas = emptyList(),
        tendenciaGeneral = "",
        desglosePresentaciones = emptyList(),
        metricasFinancieras = MetricasFinancierasProducto(0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        ritmoDetalle = "",
        ventasNetas30Dias = ventasNetas,
        desviacionDiariaFisica = desviacionCajas
    )

    private fun ritmo(
        lead: Int,
        variabilidad: Double = 0.0,
        ciclo: Int? = null
    ): RitmoReposicion = RitmoReposicion(
        tiempoReposicionDias = lead,
        muestrasReposicion = 3,
        variabilidadReposicionDias = variabilidad,
        cicloCompraDias = ciclo,
        muestrasCiclo = if (ciclo != null) 2 else 0
    )

    @Test
    fun `sin entrega medida sugiere con cobertura operativa`() {
        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = producto(),
            resumen = resumen(ventaCajas = 2.1),
            ritmo = null
        )

        assertTrue(s.tieneSugerencia)
        assertNotNull(s.stockMinimoBase)
        assertNotNull(s.diasAlertaVencimiento)
        assertTrue(s.motivo.contains("cobertura de 15"))
    }

    @Test
    fun `no baja el minimo de un producto agotado`() {
        val agotado = producto(minimoCajas = 6.0).apply { lotes = emptyMap() }

        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = agotado,
            resumen = resumen(2.1, ventasNetas = 10),
            ritmo = ritmo(lead = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(false, d.aplicar)
        assertTrue(d.motivo.contains("agotado"))
        assertTrue(d.motivo.contains("no bajo el mínimo"))
    }

    @Test
    fun `sin entrega y sin ventas mantiene el piso de una caja`() {
        val agotado = producto().apply { lotes = emptyMap() }

        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = agotado,
            resumen = resumen(ventaCajas = 0.0, ventasNetas = 0),
            ritmo = null
        )

        assertTrue(s.tieneSugerencia)
        assertEquals(1.0, s.stockMinimoBase!!, 0.001)
        assertEquals(120, s.diasAlertaVencimiento)
        assertTrue(s.motivo.contains("piso de seguridad"))
    }

    @Test
    fun `sin ventas mantiene una caja y avisa a 120 dias`() {
        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = producto(),
            resumen = resumen(ventaCajas = 0.0, ventasNetas = 0),
            ritmo = ritmo(lead = 1)
        )

        assertEquals(1.0, s.stockMinimoBase!!, 0.001)
        assertEquals(120, s.diasAlertaVencimiento)
        assertTrue(s.motivo.contains("Sin ventas"))
    }

    @Test
    fun `con ventas calcula minimo y aviso de 30 dias`() {
        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = producto(),
            resumen = resumen(ventaCajas = 3.1, desviacionCajas = 0.5),
            ritmo = ritmo(lead = 3, variabilidad = 1.0)
        )

        // 0.1033 cajas/día × 3 días + colchón ≈ 2 cajas.
        assertEquals(2.0, s.stockMinimoBase!!, 0.001)
        assertEquals(30, s.diasAlertaVencimiento)
        assertTrue(s.motivo.contains("2 cajas"))
    }

    @Test
    fun `un producto poco vendible baja a una caja`() {
        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = producto(minimoCajas = 6.0),
            resumen = resumen(ventaCajas = 0.5, desviacionCajas = 0.1),
            ritmo = ritmo(lead = 10, variabilidad = 0.5)
        )

        assertEquals(1.0, s.stockMinimoBase!!, 0.001)
        assertEquals(30, s.diasAlertaVencimiento)
    }

    @Test
    fun `el minimo nunca supera noventa dias de demanda`() {
        val s = ConfiguracionAutomaticaProducto.calcular(
            producto = producto(),
            resumen = resumen(ventaCajas = 30.0, desviacionCajas = 9.0),
            ritmo = ritmo(lead = 90, variabilidad = 10.0)
        )

        assertTrue(s.stockMinimoBase!! <= 90.0)
        assertEquals(120, s.diasAlertaVencimiento)
    }

    @Test
    fun `el aviso crece con la entrega del proveedor`() {
        val veinte = ConfiguracionAutomaticaProducto.calcular(
            producto(), resumen(2.1), ritmo(lead = 20)
        )
        val cuarenta = ConfiguracionAutomaticaProducto.calcular(
            producto(), resumen(2.1), ritmo(lead = 40)
        )
        val noventa = ConfiguracionAutomaticaProducto.calcular(
            producto(), resumen(2.1), ritmo(lead = 90)
        )

        assertEquals(60, veinte.diasAlertaVencimiento)
        assertEquals(90, cuarenta.diasAlertaVencimiento)
        assertEquals(120, noventa.diasAlertaVencimiento)
    }

    @Test
    fun `el ajuste automatico se apaga desde la ficha`() {
        val p = producto().apply { configuracionAutomatica = false }

        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = p,
            resumen = resumen(2.1, ventasNetas = 10),
            ritmo = ritmo(lead = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(false, d.aplicar)
        assertTrue(d.motivo.contains("apagado"))
    }

    @Test
    fun `con pocas ventas no ajusta sin confianza`() {
        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = producto(),
            resumen = resumen(0.5, ventasNetas = 2),
            ritmo = ritmo(lead = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(false, d.aplicar)
        assertTrue(d.motivo.contains("pocas ventas"))
    }

    @Test
    fun `con pocos pedidos ajusta con cobertura operativa`() {
        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = producto(),
            resumen = resumen(2.1, ventasNetas = 10),
            ritmo = ritmo(lead = 1).copy(muestrasReposicion = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertTrue(d.aplicar)
        assertNotNull(d.stockMinimoBase)
    }

    @Test
    fun `no ajusta dos veces en la misma semana`() {
        val p = producto().apply {
            configuracionAutoAplicadaMs = 1_700_000_000_000L - 86_400_000L
        }

        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = p,
            resumen = resumen(2.1, ventasNetas = 10),
            ritmo = ritmo(lead = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(false, d.aplicar)
        assertTrue(d.motivo.contains("reciente"))
    }

    @Test
    fun `el primer ajuste baja como maximo la mitad del minimo`() {
        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = producto(minimoCajas = 6.0),
            resumen = resumen(2.1, ventasNetas = 10),
            ritmo = ritmo(lead = 1),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(true, d.aplicar)
        assertEquals(3.0, d.stockMinimoBase!!, 0.001)
        assertEquals(60, d.diasAlertaVencimiento)
        assertTrue(d.motivo.contains("quedó en 3 cajas"))
        assertTrue(d.motivo.contains("60 días"))
        assertTrue(d.motivo.contains("meta 1 caja"))
    }

    @Test
    fun `sin ventas mantiene una caja y avisa el vencimiento`() {
        val d = ConfiguracionAutomaticaProducto.decidirAuto(
            producto = producto(minimoCajas = 6.0),
            resumen = resumen(0.0, ventasNetas = 0),
            ritmo = ritmo(lead = 20),
            ahoraMs = 1_700_000_000_000L
        )

        assertEquals(true, d.aplicar)
        assertEquals(3.0, d.stockMinimoBase!!, 0.001)
        assertEquals(120, d.diasAlertaVencimiento)
    }
}
