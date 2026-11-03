package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.mockk
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Prueba durable: sin farmacia o sede, todos los caminos de lectura del inventario
 * fallan honesto con la causa canónica de la dueña (F6/R19) en vez de fingir vacío:
 * lista paginada, lista molde, productos por IDs, pharm por IDs, proveedor,
 * búsqueda paginada, moldes frescos, búsqueda acumulada POS, métricas, lectura
 * total de sede, lotes frescos y escucha vieja.
 *
 * El contexto válido con filtros vacíos (sin IDs, sin texto, sin proveedor)
 * sigue devolviendo vacío real con cierre normal: eso no es una falla.
 */
class ContextoSedeInventarioTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mensaje = InventarioFirestoreRepository.MENSAJE_SIN_CONTEXTO_SEDE

    @Test
    fun `duena con contexto valido devuelve nulo`() {
        assertNull(InventarioFirestoreRepository.fallaSinContextoSede("FARM-1", "SUC-1", "prueba"))
    }

    @Test
    fun `duena sin farmacia devuelve falla canonica`() {
        val falla = InventarioFirestoreRepository.fallaSinContextoSede("", "SUC-1", "prueba")
        assertTrue(falla is IllegalStateException)
        assertEquals(mensaje, falla?.message)
    }

    @Test
    fun `duena sin sede devuelve falla canonica`() {
        val falla = InventarioFirestoreRepository.fallaSinContextoSede("FARM-1", "  ", "prueba")
        assertTrue(falla is IllegalStateException)
        assertEquals(mensaje, falla?.message)
    }

    @Test
    fun `lista paginada sin farmacia cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarInventarioPaginado("", "SUC-1").toList()
            fail("Sin farmacia debe fallar, no fingir página vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `lista molde sin sede cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarInventarioPaginadoMolde("FARM-1", "").toList()
            fail("Sin sede debe fallar, no fingir vacío.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `productos por ids sin contexto cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarProductosPorIds("", "", listOf("PROD-1")).toList()
            fail("Sin contexto debe fallar, no fingir lista vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `productos por ids con contexto y sin ids emite vacio real`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val emisiones = repo.observarProductosPorIds("FARM-1", "SUC-1", emptyList()).toList()
        assertEquals(1, emisiones.size)
        assertTrue(emisiones[0].isEmpty())
    }

    @Test
    fun `productos pharm por ids sin contexto cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarProductosPharmPorIds("FARM-1", "", listOf("PROD-1")).toList()
            fail("Sin sede debe fallar, no fingir lista vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `productos de proveedor sin contexto cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarProductosDeProveedor("", "SUC-1", "PROV-1", "Proveedor").toList()
            fail("Sin farmacia debe fallar, no fingir lista vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `productos de proveedor con contexto y sin filtro emite vacio real`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val emisiones = repo.observarProductosDeProveedor("FARM-1", "SUC-1", "", "  ").toList()
        assertEquals(1, emisiones.size)
        assertTrue(emisiones[0].isEmpty())
    }

    @Test
    fun `busqueda paginada sin farmacia lanza falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.buscarInventarioPaginado("", "SUC-1", "ibuprofeno")
            fail("Sin farmacia debe lanzar, no fingir página vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `busqueda paginada con contexto y texto en blanco devuelve pagina vacia real`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val pagina = repo.buscarInventarioPaginado("FARM-1", "SUC-1", "   ")
        assertTrue(pagina.productos.isEmpty())
        assertTrue(pagina.productosMolde.isEmpty())
        assertTrue(pagina.esUltimaPagina)
    }

    @Test
    fun `moldes frescos sin contexto devuelve failure honesto`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val resultado = repo.obtenerMoldesFrescos("", "SUC-1", listOf("PROD-1"))
        assertTrue(resultado.isFailure)
        assertEquals(mensaje, resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `moldes frescos con contexto y sin ids devuelve exito vacio`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val resultado = repo.obtenerMoldesFrescos("FARM-1", "SUC-1", emptyList())
        assertTrue(resultado.isSuccess)
        assertTrue(resultado.getOrThrow().isEmpty())
    }

    @Test
    fun `busqueda acumulada POS sin contexto lanza falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.buscarTodoLoQueCoincida("", "SUC-1", "ibuprofeno")
            fail("Sin farmacia debe lanzar, no fingir 'sin resultados'.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `busqueda acumulada POS con contexto y texto en blanco devuelve vacio real`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val hallazgo = repo.buscarTodoLoQueCoincida("FARM-1", "SUC-1", "   ")
        assertTrue(hallazgo.productos.isEmpty())
    }

    @Test
    fun `metricas globales sin sede lanzan falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.obtenerMetricasGlobales("FARM-1", "")
            fail("Sin sede debe lanzar, no fingir ceros.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `metricas completas sin farmacia lanzan falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.obtenerMetricasCompletas("", "SUC-1")
            fail("Sin farmacia debe lanzar, no fingir ceros.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `lectura total de sede sin contexto lanza falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.leerTodosLosProductos("FARM-1", "  ")
            fail("Sin sede debe lanzar, no fingir lista vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }

    @Test
    fun `lotes frescos sin contexto devuelve failure canonico`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val resultado = repo.leerLotesFrescos("", "SUC-1", listOf("PROD-1"))
        assertTrue(resultado.isFailure)
        assertEquals(mensaje, resultado.exceptionOrNull()?.message)
    }

    @Test
    fun `escucha vieja sin farmacia cierra con falla honesta`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        try {
            repo.observarInventario("").toList()
            fail("Sin farmacia debe fallar, no fingir lista vacía.")
        } catch (e: IllegalStateException) {
            assertEquals(mensaje, e.message)
        }
    }
}
