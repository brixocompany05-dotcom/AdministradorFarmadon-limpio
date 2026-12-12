package com.app.administradorfarmadon.inventario.detallesdelproductoinventario

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.CalculadoraRitmoReposicion
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MetricasFinancierasProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.MotorRecomendacionAnalitica
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PedidoRitmo
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del ritmo de reposición medido desde pedidos y recepciones reales,
 * y de la cantidad sugerida que nace de ese ritmo.
 *
 * Regla: sin muestras reales no se inventa ni el tiempo ni la cantidad.
 */
class ReposicionAutomaticaTest {

    private val diaMs = 86_400_000L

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
        desviacionCajas: Double = 0.0,
        ventasNetas: Int = 12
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

    // ── Medición del ritmo ──────────────────────────────────────────────

    @Test
    fun `un pedido recibido el mismo dia mide al menos un dia`() {
        val ritmo = CalculadoraRitmoReposicion.calcular(
            listOf(PedidoRitmo(emisionMs = 1_000_000L, primeraRecepcionMs = 1_060_000L))
        )

        assertEquals(1, ritmo.tiempoReposicionDias)
        assertEquals(1, ritmo.muestrasReposicion)
        assertNull(ritmo.cicloCompraDias)
        assertEquals(0, ritmo.muestrasCiclo)
    }

    @Test
    fun `la mediana ignora una entrega tardia`() {
        val base = 1_700_000_000_000L
        val ritmo = CalculadoraRitmoReposicion.calcular(
            listOf(
                PedidoRitmo(base, base + 2L * diaMs),
                PedidoRitmo(base + 10L * diaMs, base + 14L * diaMs),
                PedidoRitmo(base + 20L * diaMs, base + 50L * diaMs)
            )
        )

        // Mediana de 2, 4 y 30 días: 4. La entrega tardía no arrastra el dato.
        assertEquals(4, ritmo.tiempoReposicionDias)
        assertEquals(3, ritmo.muestrasReposicion)
        assertTrue(ritmo.variabilidadReposicionDias > 0.0)
    }

    @Test
    fun `el ciclo se mide entre pedidos consecutivos`() {
        val base = 1_700_000_000_000L
        val ritmo = CalculadoraRitmoReposicion.calcular(
            listOf(
                PedidoRitmo(base, base + 1L * diaMs),
                PedidoRitmo(base + 10L * diaMs, base + 11L * diaMs),
                PedidoRitmo(base + 20L * diaMs, base + 21L * diaMs)
            )
        )

        assertEquals(10, ritmo.cicloCompraDias)
        assertEquals(2, ritmo.muestrasCiclo)
    }

    @Test
    fun `pedidos del mismo dia no inventan ciclo`() {
        val base = 1_700_000_000_000L
        val ritmo = CalculadoraRitmoReposicion.calcular(
            listOf(
                PedidoRitmo(base, base + 1_000L),
                PedidoRitmo(base + 3_600_000L, base + 4_000_000L),
                PedidoRitmo(base + 7_200_000L, base + 8_000_000L)
            )
        )

        assertNull(ritmo.cicloCompraDias)
        assertEquals(0, ritmo.muestrasCiclo)
    }

    @Test
    fun `recepcion anterior a la emision o tiempo absurdo se descarta`() {
        val ritmo = CalculadoraRitmoReposicion.calcular(
            listOf(
                PedidoRitmo(emisionMs = 10L * diaMs, primeraRecepcionMs = 5L * diaMs),
                PedidoRitmo(emisionMs = 0L, primeraRecepcionMs = 1L * diaMs),
                PedidoRitmo(emisionMs = 30L * diaMs, primeraRecepcionMs = 200L * diaMs)
            )
        )

        assertNull(ritmo.tiempoReposicionDias)
        assertEquals(0, ritmo.muestrasReposicion)
    }

    @Test
    fun `sin pedidos no hay ritmo`() {
        val ritmo = CalculadoraRitmoReposicion.calcular(emptyList())

        assertNull(ritmo.tiempoReposicionDias)
        assertNull(ritmo.cicloCompraDias)
        assertEquals(0, ritmo.muestrasReposicion)
    }

    // ── Cantidad sugerida ───────────────────────────────────────────────

    @Test
    fun `con ritmo y ciclo pide cajas completas`() {
        val ritmo = RitmoReposicion(
            tiempoReposicionDias = 3,
            muestrasReposicion = 4,
            variabilidadReposicionDias = 1.0,
            cicloCompraDias = 10,
            muestrasCiclo = 3
        )

        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 0.5),
            resumen(ventaCajas = 3.1, desviacionCajas = 0.5),
            ritmo = ritmo
        )

        assertEquals("Repón: estás bajo el mínimo", r.titulo)
        // 50 tabletas en stock, mínimo 600: faltan 550 y se pide en cajas de 100.
        assertTrue(r.detalle.contains("Pide 6 cajas"))
        assertTrue(r.datosProveedor.contains("Entrega 3 días"))
        assertTrue(r.datosProveedor.contains("compra cada 10 días"))
        assertTrue(r.datosProveedor.contains("4 pedidos"))
    }

    @Test
    fun `sin ciclo usa el punto de pedido medido como cantidad`() {
        val ritmo = RitmoReposicion(
            tiempoReposicionDias = 2,
            muestrasReposicion = 3,
            variabilidadReposicionDias = 0.0,
            cicloCompraDias = null,
            muestrasCiclo = 0
        )

        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 0.5),
            resumen(ventaCajas = 3.1),
            ritmo = ritmo
        )

        assertEquals("Repón: estás bajo el mínimo", r.titulo)
        assertTrue(r.datosProveedor.contains("aún sin ritmo de compra"))
        assertTrue(r.detalle.contains("Pide 6 cajas"))
    }

    @Test
    fun `sin tiempo de entrega cubre 15 dias con la demanda real`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 0.5),
            resumen(ventaCajas = 3.1),
            ritmo = null
        )

        assertEquals("Repón: estás bajo el mínimo", r.titulo)
        assertTrue(r.detalle.contains("Pide "))
        assertTrue(r.detalle.contains("Se cubren 15 días"))
    }

    @Test
    fun `sin proveedor informa compra libre y cobertura`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 9.8),
            resumen(ventaCajas = 3.1)
        )

        assertEquals("No compres todavía", r.titulo)
        assertTrue(r.datosProveedor.contains("Compra libre"))
        assertTrue(r.datosProveedor.contains("15 días"))
        assertNotNull(r.coberturaDias)
    }

    @Test
    fun `mientras mide el ritmo no afirma que no hay historial`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 9.8),
            resumen(ventaCajas = 3.1),
            cargandoRitmo = true
        )

        assertTrue(r.datosProveedor.contains("Midiendo el tiempo real de reposición"))
        assertEquals(false, r.datosProveedor.contains("Sin proveedor identificado"))
    }

    @Test
    fun `un fallo de lectura no se disfraza de proveedor sin historial`() {
        val r = MotorRecomendacionAnalitica.calcular(
            producto(stockCajas = 9.8),
            resumen(ventaCajas = 3.1),
            falloRitmo = "Revisa tu conexión a internet e inténtalo de nuevo."
        )

        assertEquals("No compres todavía", r.titulo)
        assertTrue(r.datosProveedor.contains("No se pudo medir la entrega"))
        assertTrue(r.datosProveedor.contains("Revisa tu conexión"))
        assertEquals(false, r.datosProveedor.contains("Sin historial de compras"))
    }
}
