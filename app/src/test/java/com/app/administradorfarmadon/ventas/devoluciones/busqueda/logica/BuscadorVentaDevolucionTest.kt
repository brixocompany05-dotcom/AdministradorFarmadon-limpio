package com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica

import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuscadorVentaDevolucionTest {

    private open class FakeVentasRepository(
        private val ventasPorNumero: List<Venta> = emptyList()
    ) : VentasRepository() {
        var llamoNumero = false

        override suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
            llamoNumero = true
            return Result.success(ventasPorNumero)
        }
    }

    @Test
    fun buscarVentas_conQueryVacio_retornaListaVaciaSinConsultarRepo() = runBlocking {
        val repo = FakeVentasRepository()
        val buscador = BuscadorVentaDevolucion(repo)
        val result = buscador.buscarVentas("   ")
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
        assertFalse(repo.llamoNumero)
    }

    @Test
    fun buscarVentas_porNumeroTicket_descartaDevueltasAnuladas() = runBlocking {
        val ventaValida = Venta(id = "v1", numeroCompleto = "B001-0001", estado = Venta.ESTADO_COMPLETADA, fechaHoraMs = 100L)
        val ventaAnulada = Venta(id = "v2", numeroCompleto = "B001-0002", estado = Venta.ESTADO_ANULADA, fechaHoraMs = 200L)
        val ventaDevueltTotal = Venta(id = "v3", numeroCompleto = "B001-0003", estado = Venta.ESTADO_DEVOLUCION_TOTAL, fechaHoraMs = 300L)

        val repo = FakeVentasRepository(ventasPorNumero = listOf(ventaValida, ventaAnulada, ventaDevueltTotal))
        val buscador = BuscadorVentaDevolucion(repo)

        val result = buscador.buscarVentas("B001-0001")
        val lista = result.getOrThrow()

        assertEquals(1, lista.size)
        assertEquals("v1", lista.first().id)
        assertTrue(repo.llamoNumero)
    }

    @Test
    fun buscarVentas_cuandoFallaConsultaPorNumero_retornaFailureConErrorReal() = runBlocking {
        val repoFallo = object : VentasRepository() {
            override suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
                return Result.failure(IllegalStateException("Fallo de red en servidor"))
            }
        }
        val buscador = BuscadorVentaDevolucion(repoFallo)
        val result = buscador.buscarVentas("B001-0001")

        assertTrue(result.isFailure)
        assertEquals("Fallo de red en servidor", result.exceptionOrNull()?.message)
    }

    @Test
    fun filtrarVentasDevolvibles_excluyeAnuladasYDevolucionesTotales() {
        val buscador = BuscadorVentaDevolucion(FakeVentasRepository())
        val lista = listOf(
            Venta(id = "v1", estado = Venta.ESTADO_COMPLETADA),
            Venta(id = "v2", estado = Venta.ESTADO_ANULADA),
            Venta(id = "v3", estado = Venta.ESTADO_DEVOLUCION_TOTAL)
        )
        val filtradas = buscador.filtrarVentasDevolvibles(lista)
        assertEquals(1, filtradas.size)
        assertEquals("v1", filtradas.first().id)
    }
}
