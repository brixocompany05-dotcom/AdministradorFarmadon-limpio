package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePendienteStore
import com.app.administradorfarmadon.inventario.ajustesinventario.datos.IntentoAjustePersistido
import com.app.administradorfarmadon.inventario.ajustesinventario.logica.AjusteInventarioViewModel
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.mockkObject
import io.mockk.unmockkAll
import io.mockk.verify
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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Tras un resultado sin confirmar, el ajuste conserva su identidad: reintentar
 * repite la MISMA identidad y la nube reconoce la operación en vez de
 * duplicarla; salir y volver al producto (incluso tras cerrarse la app) la
 * reanuda en lugar de abrir la puerta a un ajuste duplicado. El aviso trae
 * causa y siguiente paso.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AjusteInventarioIdempotenciaTest {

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
    fun `entrada sin confirmar reintenta con la misma identidad y avisa el paso`() = runTest(testDispatcher) {
        val caso = mockk<AplicarIngresoNoCompra>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.IngresoNoCompra>().operacionId)
            ResultadoOperacionFinanciera.Desconocido("")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = caso, aplicarSalidaAjuste = mockk())

        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()

        assertEquals(1, identidades.size)
        assertFalse(vm.state.value.exito)
        assertTrue(vm.state.value.mensajeError!!.contains("Reintentar"))

        vm.reintentar()
        advanceUntilIdle()

        assertEquals(2, identidades.size)
        assertEquals(identidades[0], identidades[1])
    }

    @Test
    fun `salida sin confirmar reintenta con la misma identidad y avisa el paso`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)

        vm.registrarSalida(productoPrueba(), "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()

        assertEquals(1, identidades.size)
        assertTrue(vm.state.value.mensajeError!!.contains("Reintentar"))

        vm.reintentar()
        advanceUntilIdle()

        assertEquals(2, identidades.size)
        assertEquals(identidades[0], identidades[1])
    }

    @Test
    fun `entrada editada tras error ambiguo conserva la identidad y no duplica`() = runTest(testDispatcher) {
        val caso = mockk<AplicarIngresoNoCompra>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.IngresoNoCompra>().operacionId)
            ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = caso, aplicarSalidaAjuste = mockk())

        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()
        // La persona edita cantidad y motivo antes de reintentar.
        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 6.0, "CARGA_INICIAL", "Stock inicial corregido")
        advanceUntilIdle()

        assertEquals(2, identidades.size)
        assertEquals(identidades[0], identidades[1])
    }

    @Test
    fun `conflicto por edicion mantiene la identidad y orienta al kardex`() = runTest(testDispatcher) {
        val caso = mockk<AplicarIngresoNoCompra>()
        val identidades = mutableListOf<String>()
        var llamadas = 0
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.IngresoNoCompra>().operacionId)
            llamadas += 1
            if (llamadas == 1) ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
            else ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID 'x' pero distinto contenido.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = caso, aplicarSalidaAjuste = mockk())

        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()
        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 6.0, "CARGA_INICIAL", "Stock inicial corregido")
        advanceUntilIdle()

        assertEquals(2, identidades.size)
        assertEquals(identidades[0], identidades[1])
        assertTrue(vm.state.value.mensajeError!!.contains("kardex", ignoreCase = true))

        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 7.0, "CARGA_INICIAL", "otro intento")
        advanceUntilIdle()
        assertEquals(3, identidades.size)
        assertEquals(identidades[0], identidades[2])
    }

    @Test
    fun `error definitivo no ofrece reintentar y deja corregir`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        coEvery { caso.ejecutar(any()) } returns ResultadoOperacionFinanciera.ErrorPermanente(
            IllegalArgumentException("motivo no permitido"),
            "El motivo no es válido para este rol."
        )
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)

        vm.registrarSalida(productoPrueba(), "L1", 2.0, "ERROR_INVENTARIO", "Error de conteo")
        advanceUntilIdle()

        assertFalse(vm.state.value.procesando)
        assertFalse(vm.state.value.reintentoDisponible)
        assertFalse(vm.state.value.errorRequiereReabrir)
        assertTrue(vm.state.value.mensajeError!!.isNotBlank())

        vm.limpiarError()
        assertEquals(null, vm.state.value.mensajeError)
        assertFalse(vm.state.value.reintentoDisponible)
    }

    @Test
    fun `conflicto pide cerrar el registro y no ofrece reintentar`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        coEvery { caso.ejecutar(any()) } returns ResultadoOperacionFinanciera.Conflicto(
            "Existe una operación con el mismo ID 'x' pero distinto contenido."
        )
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)

        vm.registrarSalida(productoPrueba(), "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()

        assertFalse(vm.state.value.reintentoDisponible)
        assertTrue(vm.state.value.errorRequiereReabrir)
        assertTrue(vm.state.value.mensajeError!!.contains("kardex", ignoreCase = true))
    }

    @Test
    fun `salir y volver al producto reanuda la duda con la misma identidad`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)
        val producto = productoPrueba()

        vm.registrarSalida(producto, "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()
        // La persona sale del registro sin resolver y luego vuelve al mismo producto.
        vm.reiniciar()
        assertNull(vm.state.value.mensajeError)

        vm.reanudarDuda(producto, esSalida = true)
        assertTrue(vm.state.value.reintentoDisponible)
        assertTrue(vm.state.value.mensajeError!!.contains("Reintentar"))

        vm.reintentar()
        advanceUntilIdle()

        assertEquals(2, identidades.size)
        assertEquals(identidades[0], identidades[1])
    }

    @Test
    fun `la duda pendiente pertenece a su producto y no contamina a otro`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)
        val productoUno = productoPrueba()
        val productoDos = MoldeProductos().apply {
            indice = "prod-2"
            nombre = "Ibuprofeno 400mg"
        }

        vm.registrarSalida(productoUno, "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()
        vm.reiniciar()

        // Otro producto arranca limpio: la duda no es suya.
        vm.reanudarDuda(productoDos, esSalida = true)
        assertNull(vm.state.value.mensajeError)

        vm.registrarSalida(productoDos, "L9", 1.0, "MERMA", "Rotura")
        advanceUntilIdle()
        assertEquals(2, identidades.size)
        assertNotEquals(identidades[0], identidades[1])

        // La duda original sigue disponible para SU producto.
        vm.reiniciar()
        vm.reanudarDuda(productoUno, esSalida = true)
        assertTrue(vm.state.value.reintentoDisponible)
        vm.reintentar()
        advanceUntilIdle()

        assertEquals(3, identidades.size)
        assertEquals(identidades[0], identidades[2])
    }

    @Test
    fun `muerte de la app reanuda la duda guardada con su misma identidad`() = runTest(testDispatcher) {
        val persistido = IntentoAjustePersistido(
            esSalida = true,
            idem = "idem-persistido",
            farmaciaId = "FARMACIA_TEST",
            productoId = "prod-1",
            sucursalId = "SUC_CENTRAL",
            mensajeError = "No se pudo confirmar si se guardó el ajuste. Tocá Reintentar.",
            loteNumero = "L1",
            cantidad = 2.0,
            tipo = "MERMA",
            motivo = "Rotura"
        )
        mockkObject(IntentoAjustePendienteStore)
        every { IntentoAjustePendienteStore.buscar(true, "FARMACIA_TEST", "prod-1", "SUC_CENTRAL") } returns persistido
        every { IntentoAjustePendienteStore.buscar(false, any(), any(), any()) } returns null
        every { IntentoAjustePendienteStore.guardar(any()) } just Runs
        every { IntentoAjustePendienteStore.eliminar(any(), any(), any(), any()) } just Runs

        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            ResultadoOperacionFinanciera.YaAplicada("Ya estaba registrado.")
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)
        val producto = productoPrueba()

        vm.reanudarDuda(producto, esSalida = true)
        assertTrue(vm.state.value.reintentoDisponible)
        vm.reintentar()
        advanceUntilIdle()

        assertEquals(1, identidades.size)
        assertEquals("idem-persistido", identidades[0])
        assertNull(vm.state.value.mensajeError)
        assertFalse(vm.state.value.reintentoDisponible)
    }

    @Test
    fun `el conflicto se suelta al cerrar y el siguiente intento estrena identidad`() = runTest(testDispatcher) {
        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        var llamadas = 0
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            llamadas += 1
            when (llamadas) {
                1 -> ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
                2 -> ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID 'x' pero distinto contenido.")
                else -> ResultadoOperacionFinanciera.YaAplicada("Nuevo intento aplicado.")
            }
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)
        val producto = productoPrueba()

        vm.registrarSalida(producto, "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()
        vm.registrarSalida(producto, "L1", 3.0, "MERMA", "Rotura")
        advanceUntilIdle()
        assertTrue(vm.state.value.errorRequiereReabrir)

        // Cierra el registro: el conflicto se suelta y no se reanuda.
        vm.reiniciar()
        vm.reanudarDuda(producto, esSalida = true)
        assertNull(vm.state.value.mensajeError)

        // El siguiente intento nace con identidad nueva.
        vm.registrarSalida(producto, "L1", 4.0, "MERMA", "Rotura")
        advanceUntilIdle()

        assertEquals(3, identidades.size)
        assertNotEquals(identidades[0], identidades[2])
    }

    @Test
    fun `entrada con rechazo definitivo conserva la identidad del intento anterior`() = runTest(testDispatcher) {
        mockkObject(IntentoAjustePendienteStore)
        every { IntentoAjustePendienteStore.buscar(any(), any(), any(), any()) } returns null
        every { IntentoAjustePendienteStore.guardar(any()) } just Runs
        every { IntentoAjustePendienteStore.eliminar(any(), any(), any(), any()) } just Runs

        val caso = mockk<AplicarIngresoNoCompra>()
        val identidades = mutableListOf<String>()
        var llamadas = 0
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.IngresoNoCompra>().operacionId)
            llamadas += 1
            when (llamadas) {
                1 -> ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
                2 -> ResultadoOperacionFinanciera.ErrorPermanente(
                    IllegalArgumentException("fecha vencida"),
                    "La fecha de vencimiento ya está vencida."
                )
                else -> ResultadoOperacionFinanciera.YaAplicada("Ya estaba registrado.")
            }
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = caso, aplicarSalidaAjuste = mockk())

        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()
        assertEquals(1, identidades.size)

        // Un rechazo local no confirma que el intento anterior se haya guardado.
        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 5.0, "CARGA_INICIAL", "Stock inicial")
        advanceUntilIdle()
        assertEquals(identidades[0], identidades[1])
        assertFalse(vm.state.value.reintentoDisponible)
        assertTrue(vm.state.value.mensajeError!!.contains("kardex", ignoreCase = true))
        verify(exactly = 0) {
            IntentoAjustePendienteStore.eliminar(any(), any(), any(), any())
        }

        // Al corregir y volver a guardar, la identidad sigue siendo la misma.
        vm.registrarEntrada(productoPrueba(), "L1", "12/2030", 6.0, "CARGA_INICIAL", "Stock inicial corregido")
        advanceUntilIdle()
        assertEquals(3, identidades.size)
        assertEquals(identidades[0], identidades[2])
        verify(exactly = 1) {
            IntentoAjustePendienteStore.eliminar(false, "FARMACIA_TEST", "prod-1", "SUC_CENTRAL")
        }
    }

    @Test
    fun `salida con rechazo definitivo conserva la identidad del intento anterior`() = runTest(testDispatcher) {
        mockkObject(IntentoAjustePendienteStore)
        every { IntentoAjustePendienteStore.buscar(any(), any(), any(), any()) } returns null
        every { IntentoAjustePendienteStore.guardar(any()) } just Runs
        every { IntentoAjustePendienteStore.eliminar(any(), any(), any(), any()) } just Runs

        val caso = mockk<AplicarSalidaAjuste>()
        val identidades = mutableListOf<String>()
        var llamadas = 0
        coEvery { caso.ejecutar(any()) } answers {
            identidades.add(firstArg<ComandoOperacionCompras.SalidaAjuste>().operacionId)
            llamadas += 1
            when (llamadas) {
                1 -> ResultadoOperacionFinanciera.Desconocido("La nube no respondió.")
                2 -> ResultadoOperacionFinanciera.ErrorPermanente(
                    IllegalArgumentException("motivo no permitido"),
                    "El motivo no es válido para este rol."
                )
                else -> ResultadoOperacionFinanciera.YaAplicada("Ya estaba registrado.")
            }
        }
        val vm = AjusteInventarioViewModel(aplicarIngresoNoCompra = mockk(), aplicarSalidaAjuste = caso)

        vm.registrarSalida(productoPrueba(), "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()
        assertEquals(1, identidades.size)

        vm.registrarSalida(productoPrueba(), "L1", 2.0, "MERMA", "Rotura")
        advanceUntilIdle()
        assertEquals(identidades[0], identidades[1])
        assertFalse(vm.state.value.reintentoDisponible)
        assertTrue(vm.state.value.mensajeError!!.contains("kardex", ignoreCase = true))
        verify(exactly = 0) {
            IntentoAjustePendienteStore.eliminar(any(), any(), any(), any())
        }

        vm.registrarSalida(productoPrueba(), "L1", 3.0, "MERMA", "Rotura")
        advanceUntilIdle()
        assertEquals(3, identidades.size)
        assertEquals(identidades[0], identidades[2])
        verify(exactly = 1) {
            IntentoAjustePendienteStore.eliminar(true, "FARMACIA_TEST", "prod-1", "SUC_CENTRAL")
        }
    }

    private fun productoPrueba(): MoldeProductos =
        MoldeProductos().apply {
            indice = "prod-1"
            nombre = "Paracetamol 500mg"
        }
}
