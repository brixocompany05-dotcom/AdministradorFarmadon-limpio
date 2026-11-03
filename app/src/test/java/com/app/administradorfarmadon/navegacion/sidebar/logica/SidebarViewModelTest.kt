package com.app.administradorfarmadon.navegacion.sidebar.logica

import com.app.administradorfarmadon.modulos.domain.CatalogoHerramienta
import com.app.administradorfarmadon.navegacion.sidebar.datos.SidebarRepository
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/**
 * El menú tras un timeout: si el catálogo llega tarde, el error se limpia y
 * el menú se muestra (nada de error falso pegado, F6).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SidebarViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `catalogo tardio tras timeout limpia error y muestra menu`() = runTest(testDispatcher) {
        val repo = mockk<SidebarRepository>()
        every { repo.observarCatalogoHerramientas() } returns flow {
            delay(20_000)
            emit(listOf(CatalogoHerramienta(id = "t1", modulo = "caja", nombre = "Caja", estado = "activo")))
        }
        val vm = SidebarViewModel(repo)
        vm.actualizarContexto(features = setOf("caja"), overrides = emptyMap(), permisos = emptyMap(), esDueno = false)
        advanceUntilIdle()

        assertNull(vm.errorCarga.value)
        assertFalse(vm.isLoading.value)
        assertEquals(listOf("caja"), vm.items.value.map { it.modulo })
    }

    @Test
    fun `catalogo a tiempo muestra menu sin error`() = runTest(testDispatcher) {
        val repo = mockk<SidebarRepository>()
        every { repo.observarCatalogoHerramientas() } returns flow {
            emit(listOf(CatalogoHerramienta(id = "t1", modulo = "caja", nombre = "Caja", estado = "activo")))
        }
        val vm = SidebarViewModel(repo)
        vm.actualizarContexto(features = setOf("caja"), overrides = emptyMap(), permisos = emptyMap(), esDueno = false)
        advanceUntilIdle()

        assertNull(vm.errorCarga.value)
        assertEquals(1, vm.items.value.size)
    }
}
