package com.app.administradorfarmadon.ventas.devoluciones.busqueda.logica

import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BuscadorVentaDevolucionTest {

    private open class FakeVentasRepository(
        private val ventasPorNumero: List<Venta> = emptyList(),
        private val ventasPorDoc: List<Venta> = emptyList()
    ) : VentasRepository() {
        var llamoNumero = false
        var llamoDoc = false

        override suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
            llamoNumero = true
            return Result.success(ventasPorNumero)
        }

        override suspend fun buscarVentasPorDocumentoCliente(numeroDocumento: String): Result<List<Venta>> {
            llamoDoc = true
            return Result.success(ventasPorDoc)
        }
    }

    @Test
    fun esDocumentoValido_validaDniYRucCorrectamente() {
        val buscador = BuscadorVentaDevolucion(FakeVentasRepository())
        assertTrue(buscador.esDocumentoValido("12345678")) // DNI 8 dígitos
        assertTrue(buscador.esDocumentoValido("20601234567")) // RUC 11 dígitos
        assertTrue(buscador.esDocumentoValido("  87654321  ")) // DNI con espacios

        assertFalse(buscador.esDocumentoValido("1234567")) // 7 dígitos
        assertFalse(buscador.esDocumentoValido("123456789")) // 9 dígitos
        assertFalse(buscador.esDocumentoValido("123456789012")) // 12 dígitos
        assertFalse(buscador.esDocumentoValido("B001-00042")) // Texto alfa
        assertFalse(buscador.esDocumentoValido("")) // Vacío
    }

    @Test
    fun buscarVentas_conQueryVacio_retornaListaVaciaSinConsultarRepo() = runBlocking {
        val repo = FakeVentasRepository()
        val buscador = BuscadorVentaDevolucion(repo)
        val result = buscador.buscarVentas("   ")
        assertTrue(result.isSuccess)
        assertTrue(result.getOrThrow().isEmpty())
        assertFalse(repo.llamoNumero)
        assertFalse(repo.llamoDoc)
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
        assertFalse(repo.llamoDoc)
    }

    @Test
    fun buscarVentas_porDocumentoDni_combinaYDeduplicaResultados() = runBlocking {
        val dni = "12345678"
        val venta1 = Venta(id = "v1", numeroCompleto = "B001-0001", cliente = ClienteDeVenta(numeroDocumento = dni), estado = Venta.ESTADO_COMPLETADA, fechaHoraMs = 1000L)
        val venta2 = Venta(id = "v2", numeroCompleto = "B001-0002", cliente = ClienteDeVenta(numeroDocumento = dni), estado = Venta.ESTADO_COMPLETADA, fechaHoraMs = 2000L)

        val repo = FakeVentasRepository(ventasPorNumero = listOf(venta1), ventasPorDoc = listOf(venta1, venta2))
        val buscador = BuscadorVentaDevolucion(repo)

        val result = buscador.buscarVentas(dni)
        val lista = result.getOrThrow()

        assertEquals(2, lista.size)
        assertEquals("v2", lista[0].id) // Ordenado por fechaHoraMs descendente
        assertEquals("v1", lista[1].id)
        assertTrue(repo.llamoNumero)
        assertTrue(repo.llamoDoc)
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
    fun buscarVentas_cuandoFallaConsultaPorDocumento_retornaFailureConErrorReal() = runBlocking {
        val repoFalloDoc = object : VentasRepository() {
            override suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
                return Result.success(emptyList())
            }

            override suspend fun buscarVentasPorDocumentoCliente(numeroDocumento: String): Result<List<Venta>> {
                return Result.failure(IllegalStateException("Permisos insuficientes en Firestore"))
            }
        }
        val buscador = BuscadorVentaDevolucion(repoFalloDoc)
        val result = buscador.buscarVentas("12345678")

        assertTrue(result.isFailure)
        assertEquals("Permisos insuficientes en Firestore", result.exceptionOrNull()?.message)
    }

    @Test
    fun buscarVentas_conResultadosPorNumeroYFalloPorDocumento_retornaFailureConErrorReal() = runBlocking {
        val dni = "12345678"
        val ventaPrev = Venta(id = "v1", numeroCompleto = "12345678", estado = Venta.ESTADO_COMPLETADA, fechaHoraMs = 1000L)
        val repoMixtoFallo = object : VentasRepository() {
            override suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
                return Result.success(listOf(ventaPrev))
            }

            override suspend fun buscarVentasPorDocumentoCliente(numeroDocumento: String): Result<List<Venta>> {
                return Result.failure(IllegalStateException("Fallo de red al consultar documento"))
            }
        }
        val buscador = BuscadorVentaDevolucion(repoMixtoFallo)
        val result = buscador.buscarVentas(dni)

        assertTrue(result.isFailure)
        assertEquals("Fallo de red al consultar documento", result.exceptionOrNull()?.message)
    }
}
