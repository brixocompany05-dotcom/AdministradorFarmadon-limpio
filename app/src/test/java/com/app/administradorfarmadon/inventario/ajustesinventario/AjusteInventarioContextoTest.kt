package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.respuestaContextoVigente
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Abrir otro producto (o reiniciar) invalida el contexto anterior: si había
 * un guardado en vuelo, su respuesta tardía se descarta y jamás pinta la
 * pantalla nueva, ni con éxito ni con error.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AjusteInventarioContextoTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        mockkObject(SessionManager)
        every { SessionManager.clienteIdGarantizado } returns "FARMACIA_TEST"
        every { SessionManager.sucursalIdEfectiva } returns "SUC_CENTRAL"
        every { SessionManager.email } returns "test@farmacia.com"
        every { SessionManager.nombreUsuario } returns "Test"
        every { SessionManager.rol } returns "Administrador"
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    @Test
    fun `abrir durante entrada en vuelo descarta la respuesta tardia`() = runTest(testDispatcher) {
        val casoEntrada = mockk<AplicarIngresoNoCompra>()
        coEvery { casoEntrada.ejecutar(any()) } returns ResultadoOperacionFinanciera.Desconocido("Respuesta vieja del producto A.")
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = casoEntrada, aplicarSalidaAjuste = mockk())
        val productoA = productoPrueba("prod-A", "Producto A")
        val productoB = productoPrueba("prod-B", "Producto B")

        vm.abrir(productoA)
        vm.registrarEntrada(productoA, "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        assertTrue(vm.state.value.procesando)

        // La respuesta aún no llegó: abrir invalida lo en vuelo y la respuesta
        // tardía del producto A jamás pinta la pantalla del producto B.
        vm.abrir(productoB)
        advanceUntilIdle()

        val estado = vm.state.value
        assertEquals("prod-B", estado.producto?.indice)
        assertFalse(estado.procesando)
        assertFalse(estado.exito)
        assertNull(estado.mensajeError)
    }

    @Test
    fun `abrir durante salida en vuelo descarta la respuesta tardia`() = runTest(testDispatcher) {
        val casoSalida = mockk<AplicarSalidaAjuste>()
        coEvery { casoSalida.ejecutar(any()) } returns ResultadoOperacionFinanciera.Desconocido("Respuesta vieja del producto A.")
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = casoSalida)
        val productoA = productoPrueba("prod-A", "Producto A")
        val productoB = productoPrueba("prod-B", "Producto B")

        vm.abrir(productoA)
        vm.registrarSalida(productoA, "L1", 2.0, "MERMA", "Rotura")
        assertTrue(vm.state.value.procesando)

        // La respuesta aún no llegó: abrir invalida lo en vuelo y la respuesta
        // tardía del producto A jamás pinta la pantalla del producto B.
        vm.abrir(productoB)
        advanceUntilIdle()

        val estado = vm.state.value
        assertEquals("prod-B", estado.producto?.indice)
        assertFalse(estado.procesando)
        assertFalse(estado.exito)
        assertNull(estado.mensajeError)
    }

    @Test
    fun `guardado del contexto actual sigue pintando su respuesta`() = runTest(testDispatcher) {
        val casoEntrada = mockk<AplicarIngresoNoCompra>()
        coEvery { casoEntrada.ejecutar(any()) } returns ResultadoOperacionFinanciera.Desconocido("")
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = casoEntrada, aplicarSalidaAjuste = mockk())
        val productoB = productoPrueba("prod-B", "Producto B")

        vm.abrir(productoB)
        vm.registrarEntrada(productoB, "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()

        val estado = vm.state.value
        assertEquals("prod-B", estado.producto?.indice)
        assertTrue(estado.mensajeError!!.contains("Reintentar"))
    }

    @Test
    fun `respuesta vigente solo cuando la generacion no cambio`() {
        assertTrue(respuestaContextoVigente(generacionCapturada = 2, generacionActual = 2))
        assertFalse(respuestaContextoVigente(generacionCapturada = 2, generacionActual = 3))
    }

    private fun productoPrueba(indice: String, nombre: String): MoldeProductos =
        MoldeProductos().apply {
            this.indice = indice
            this.nombre = nombre
        }
}
