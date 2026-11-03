package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Inteligencia de rotación de 30 días: la velocidad real de venta vive en la
 * ficha (la escribe la caja) y de ahí salen la autonomía, la compra sugerida y
 * el "Por reponer" de la pantalla principal.
 */
class RotacionStockTest {

    private val diaMs = 86_400_000L
    private val ahora = 1_800_000_000_000L // instante fijo: la ventana no depende del reloj real

    private fun claveHoy() = RotacionStockHelper.claveDia(ahora)

    @Test
    fun ventaDeHoy_seSumaAlConsumoDeLaVentana() {
        val mapa = RotacionStockHelper.registrarConsumo(null, ahora, 6.0)!!

        assertEquals(6.0, mapa[claveHoy()]!!, 0.0001)
        assertEquals(6.0, RotacionStockHelper.sumarConsumoVentana(mapa, ahora), 0.0001)
    }

    @Test
    fun dosVentasDelMismoDia_seAcumulan() {
        val primera = RotacionStockHelper.registrarConsumo(null, ahora, 6.0)!!
        val segunda = RotacionStockHelper.registrarConsumo(primera, ahora, 2.0)!!

        assertEquals(8.0, segunda[claveHoy()]!!, 0.0001)
    }

    @Test
    fun loQueQuedaFueraDeLaVentana_sePodaYNoCuenta() {
        val mapaViejo = mapOf(RotacionStockHelper.claveDia(ahora - 45L * diaMs) to 99.0)
        val nuevo = RotacionStockHelper.registrarConsumo(mapaViejo, ahora, 4.0)!!

        assertFalse(nuevo.containsKey(RotacionStockHelper.claveDia(ahora - 45L * diaMs)))
        assertEquals(4.0, RotacionStockHelper.sumarConsumoVentana(nuevo, ahora), 0.0001)
    }

    @Test
    fun sinConsumoQueSumar_noSeEscribeNada() {
        assertNull(RotacionStockHelper.registrarConsumo(null, ahora, 0.0))
        assertNull(RotacionStockHelper.registrarConsumo(null, ahora, -3.0))
    }

    @Test
    fun velocidadEsElConsumoEntreLosTreintaDias() {
        assertEquals(0.2, RotacionStockHelper.velocidadDiaria(6.0), 0.0001)
        assertEquals(0.0, RotacionStockHelper.velocidadDiaria(0.0), 0.0001)
    }

    @Test
    fun doceFrascosConSeisPorDia_quedanParaDosDias() {
        val dias = RotacionStockHelper.diasAutonomia(stockFisico = 12.0, consumoVentana = 180.0)

        assertEquals(2, dias)
    }

    @Test
    fun sinVentasMedidas_noSeInventaAutonomia() {
        assertNull(RotacionStockHelper.diasAutonomia(stockFisico = 12.0, consumoVentana = 0.0))
        assertNull(RotacionStockHelper.cantidadSugerida(stockFisico = 12.0, consumoVentana = 0.0))
    }

    @Test
    fun laCompraSugeridaCubreUnaSemanaDeDemanda() {
        // 6 por día → 42 en la semana; hay 12 → faltan 30.
        assertEquals(30, RotacionStockHelper.cantidadSugerida(stockFisico = 12.0, consumoVentana = 180.0))
    }

    @Test
    fun siElStockYaAlcanza_noSeSugiereCompra() {
        // 6 por día → 42 en la semana; hay 100.
        assertNull(RotacionStockHelper.cantidadSugerida(stockFisico = 100.0, consumoVentana = 180.0))
    }

    @Test
    fun porReponerPorDemanda_avisaAunqueSobreElMinimo() {
        val jarabe = producto(stock = 12, minStock = 5, consumo30 = 180.0)

        assertFalse(InventarioFilterLogic.esStockBajo(jarabe))
        assertTrue(InventarioFilterLogic.esPorReponerPorDemanda(jarabe))
        assertTrue(InventarioFilterLogic.esPorReponer(jarabe))
    }

    @Test
    fun conAutonomiaSana_noEntraEnPorReponer() {
        val holgado = producto(stock = 200, minStock = 5, consumo30 = 180.0)

        assertFalse(InventarioFilterLogic.esPorReponerPorDemanda(holgado))
        assertFalse(InventarioFilterLogic.esPorReponer(holgado))
    }

    @Test
    fun sinDemandaMedida_elMinimoFijoSigueMandando() {
        val sinVentas = producto(stock = 3, minStock = 5, consumo30 = 0.0)

        assertFalse(InventarioFilterLogic.esPorReponerPorDemanda(sinVentas))
        assertTrue(InventarioFilterLogic.esPorReponer(sinVentas))
    }

    @Test
    fun elMesMovilSeDefineUnaSolaVez() {
        // La misma ventana que usa el mapa de consumo define la consulta del
        // Kardex por fecha (Analítica y Mermas): 30 días atrás, ni uno más.
        assertEquals(ahora - 30L * diaMs, RotacionStockHelper.inicioVentanaMs(ahora))
    }

    private fun producto(stock: Int, minStock: Int, consumo30: Double) = PharmProduct(
        id = "p1",
        name = "Jarabe",
        presentation = "Frasco x 120 ml",
        code = "7751234",
        category = "Jarabes",
        stock = stock,
        stockFisico = stock.toDouble(),
        minStock = minStock,
        expiryDate = "—",
        status = "Disponible",
        consumo30Dias = consumo30
    )
}
