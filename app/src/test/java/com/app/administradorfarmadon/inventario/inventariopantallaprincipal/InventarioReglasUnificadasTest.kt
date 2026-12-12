package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterState
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventoryMetricsCalculator
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas únicas de clasificación (R25): pestaña, botones, filtros y métricas
 * miran los mismos predicados. Si un predicado cambia, todos cambian juntos.
 */
class InventarioReglasUnificadasTest {

    private val hoy = 1_750_000_000_000L
    private val diaMs = 86_400_000L

    private fun ficha(
        status: String = "Disponible",
        stock: Int = 10,
        stockFisico: Double = 10.0,
        stockBloqueado: Int = 0,
        minStock: Int = 0,
        expiryDate: String = "—",
        expiryTimestamp: Long = 0L,
        diasAlerta: Int = 90,
        clasificacion: String = "VENTA_LIBRE",
        controlReceta: Boolean = false,
        stockPorRetirar: Double = 0.0
    ) = PharmProduct(
        id = "t", name = "T", presentation = "P", code = "C", category = "C",
        stock = stock, minStock = minStock, expiryDate = expiryDate, status = status,
        stockFisico = stockFisico, stockBloqueado = stockBloqueado,
        expiryTimestamp = expiryTimestamp, diasAlertaVencimiento = diasAlerta,
        clasificacionControl = clasificacion, controlReceta = controlReceta,
        stockPorRetirar = stockPorRetirar
    )

    @Test
    fun receta_unionCompleta() {
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "RX")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "RX_RETENCION")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "RECETA_MEDICA")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "CONTROLADO")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "ANTIBIOTICO")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "PSICOTROPICO")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "ESTUPEFACIENTE")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(clasificacion = "ESTUPEFACIENTES")))
        assertTrue(InventarioFilterLogic.esReceta(ficha(controlReceta = true)))
        assertFalse(InventarioFilterLogic.esReceta(ficha()))
    }

    @Test
    fun controlado_unionCompleta() {
        assertTrue(InventarioFilterLogic.esControlado(ficha(clasificacion = "CONTROLADO")))
        assertTrue(InventarioFilterLogic.esControlado(ficha(clasificacion = "RX_RETENCION")))
        assertTrue(InventarioFilterLogic.esControlado(ficha(clasificacion = "PSICOTROPICO")))
        assertTrue(InventarioFilterLogic.esControlado(ficha(clasificacion = "ESTUPEFACIENTE")))
        assertTrue(InventarioFilterLogic.esControlado(ficha(clasificacion = "ESTUPEFACIENTES")))
        assertFalse(InventarioFilterLogic.esControlado(ficha(clasificacion = "RX")))
        assertFalse(InventarioFilterLogic.esControlado(ficha(clasificacion = "RECETA_MEDICA")))
        assertFalse(InventarioFilterLogic.esControlado(ficha(clasificacion = "ANTIBIOTICO")))
        assertFalse(InventarioFilterLogic.esControlado(ficha()))
    }

    @Test
    fun stockBajo_exigeTenerAlgo() {
        assertFalse(InventarioFilterLogic.esStockBajo(ficha(status = "Stock bajo", stock = 0, stockFisico = 0.0)))
        assertTrue(InventarioFilterLogic.esStockBajo(ficha(status = "Stock bajo")))
        assertTrue(InventarioFilterLogic.esStockBajo(ficha(minStock = 5, stock = 2, stockFisico = 2.0)))
        assertFalse(InventarioFilterLogic.esStockBajo(ficha()))
    }

    @Test
    fun enElMinimo_noEsBajoPeroPideReponer() {
        val justo = ficha(
            status = "Disponible",
            minStock = 1,
            stock = 1,
            stockFisico = 1.0
        )
        assertFalse(InventarioFilterLogic.esStockBajo(justo))
        assertFalse(InventarioFilterLogic.esStockBajoMinimo(justo))
        assertTrue(InventarioFilterLogic.esEnElMinimo(justo))
        assertTrue(InventarioFilterLogic.esPorReponer(justo))
    }

    @Test
    fun agotado_sumaEstadoOCero() {
        assertTrue(InventarioFilterLogic.esAgotado(ficha(status = "Agotado")))
        assertTrue(InventarioFilterLogic.esAgotado(ficha(stock = 0, stockFisico = 0.0)))
        assertFalse(InventarioFilterLogic.esAgotado(ficha()))
    }

    @Test
    fun porVencer_avisoSinNadaQueRetirar() {
        assertTrue(InventarioFilterLogic.esPorVencer(ficha(status = "Por vencer"), hoy))
        assertTrue(
            InventarioFilterLogic.esPorVencer(
                ficha(expiryDate = "01/01/2027", expiryTimestamp = hoy + 10 * diaMs), hoy
            )
        )
        assertFalse(
            InventarioFilterLogic.esPorVencer(
                ficha(status = "Por vencer", stockPorRetirar = 1.0), hoy
            )
        )
        assertFalse(InventarioFilterLogic.esPorVencer(ficha(), hoy))
    }

    @Test
    fun vencido_esMercaderiaPorRetirar() {
        assertTrue(InventarioFilterLogic.esVencido(ficha(stockPorRetirar = 1.0)))
        assertFalse(InventarioFilterLogic.esVencido(ficha()))
    }

    @Test
    fun porVencerYVencidoNoSeMezclan() {
        // Reclamo de BRIXO: dos filtros de vencimiento que devuelven el mismo
        // producto (o el mismo número) hacen que el panel parezca roto.
        // "Por vencer" excluye lo que hay para retirar; "Vencido" es eso.
        val vencido = ficha(stockPorRetirar = 1.0, expiryDate = "01/01/2027", expiryTimestamp = hoy + 10 * diaMs)
        assertTrue(InventarioFilterLogic.esVencido(vencido))
        assertFalse(InventarioFilterLogic.esPorVencer(vencido, hoy))

        val porVencer = ficha(expiryDate = "01/01/2027", expiryTimestamp = hoy + 10 * diaMs)
        assertTrue(InventarioFilterLogic.esPorVencer(porVencer, hoy))
        assertFalse(InventarioFilterLogic.esVencido(porVencer))
    }

    @Test
    fun porVencer_usaElPlazoDeAvisoDeLaFicha() {
        // El plazo real vive en la ficha (15 a 365 días). No hay ventanas fijas.
        val fichaConPlazoCorto = ficha(
            expiryDate = "01/01/2027",
            expiryTimestamp = hoy + 20 * diaMs,
            diasAlerta = 15
        )
        assertFalse(InventarioFilterLogic.esPorVencer(fichaConPlazoCorto, hoy))

        val fichaConPlazoLargo = ficha(
            expiryDate = "01/01/2027",
            expiryTimestamp = hoy + 20 * diaMs,
            diasAlerta = 90
        )
        assertTrue(InventarioFilterLogic.esPorVencer(fichaConPlazoLargo, hoy))
    }

    @Test
    fun filtro_stockBajoUsaElPredicado() {
        val bajoConAlgo = ficha(status = "Stock bajo")
        val bajoSinNada = ficha(status = "Stock bajo", stock = 0, stockFisico = 0.0)
        val lista = listOf(bajoConAlgo, bajoSinNada, ficha())
        val filtrada = InventarioFilterLogic.applyFilters(
            lista, InventarioFilterState(estadoStock = setOf("Stock bajo"))
        )
        assertEquals(listOf(bajoConAlgo), filtrada)
    }

    @Test
    fun filtro_recetaUsaLaUnion() {
        val lista = listOf(
            ficha(clasificacion = "RECETA_MEDICA"),
            ficha(clasificacion = "CONTROLADO"),
            ficha()
        )
        val filtrada = InventarioFilterLogic.applyFilters(
            lista, InventarioFilterState(clasificacion = setOf("receta"))
        )
        assertEquals(2, filtrada.size)
    }

    @Test
    fun metricas_cuentanConLosPredicados() {
        val calc = InventoryMetricsCalculator()
        val lista = listOf(
            ficha(status = "Agotado"),
            ficha(stock = 0, stockFisico = 0.0),
            ficha(minStock = 5, stock = 2, stockFisico = 2.0),
            ficha()
        )
        assertEquals(lista.count { InventarioFilterLogic.esAgotado(it) }, calc.calculateOutOfStockCount(lista))
        assertEquals(lista.count { InventarioFilterLogic.esStockBajo(it) }, calc.calculateLowStockCount(lista))
    }
}
