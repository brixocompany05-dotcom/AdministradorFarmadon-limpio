package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository.PaginaInventario
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Prueba durable: la búsqueda acumulada dice la verdad sobre lo parcial y
 * ninguna ficha ilegible se suelta sin contar.
 *
 * La marca de parcial solo se apaga cuando la última página confirma que era
 * la final (por tope con pendientes, por techo de recorrido o por cursor
 * perdido, el hallazgo se declara parcial). Cada documento que no se entiende
 * se cuenta una sola vez con la dueña (contarMoldeOmitido) en la misma pasada
 * que arma las listas.
 */
class BusquedaParcialOmitidosTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    private fun molde(indice: String): MoldeProductos =
        MoldeProductos().apply { this.indice = indice }

    private fun pagina(
        moldes: List<MoldeProductos>,
        esUltima: Boolean,
        conCursor: Boolean = !esUltima,
        omitidos: Int = 0
    ): PaginaInventario = PaginaInventario(
        productos = emptyList(),
        productosMolde = moldes,
        ultimoDocumento = if (conCursor) mockk() else null,
        esUltimaPagina = esUltima,
        moldesOmitidos = omitidos
    )

    @Test
    fun `todo cabe en una pagina final y no se marca parcial`() = runBlocking {
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 300,
            traerPagina = {
                pagina(listOf(molde("P-1"), molde("P-2")), esUltima = true)
            }
        )
        assertFalse(hallazgo.truncada)
        assertEquals(2, hallazgo.productos.size)
        assertEquals(300, hallazgo.maximoPedido)
        assertEquals(0, hallazgo.moldesOmitidos)
    }

    @Test
    fun `tope alcanzado con mas pendientes se marca parcial`() = runBlocking {
        val paginas = listOf(
            pagina(listOf(molde("P-1"), molde("P-2")), esUltima = false),
            pagina(listOf(molde("P-3"), molde("P-4")), esUltima = false)
        )
        var llamadas = 0
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 3,
            traerPagina = {
                paginas[llamadas++]
            }
        )
        assertTrue(hallazgo.truncada)
        // No recorta: trae la página entera aunque pase el tope.
        assertEquals(4, hallazgo.productos.size)
        assertEquals(3, hallazgo.maximoPedido)
        assertEquals(2, llamadas)
    }

    @Test
    fun `tope alcanzado justo al final se declara completo`() = runBlocking {
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 2,
            traerPagina = {
                pagina(listOf(molde("P-1"), molde("P-2")), esUltima = true)
            }
        )
        assertFalse(hallazgo.truncada)
        assertEquals(2, hallazgo.productos.size)
    }

    @Test
    fun `techo de recorrido con pendientes se marca parcial`() = runBlocking {
        var llamadas = 0
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 500,
            maximoPaginas = 2,
            traerPagina = {
                llamadas++
                pagina(listOf(molde("P-$llamadas")), esUltima = false)
            }
        )
        assertTrue(hallazgo.truncada)
        assertEquals(2, hallazgo.productos.size)
        assertEquals(500, hallazgo.maximoPedido)
        assertEquals(2, llamadas)
    }

    @Test
    fun `techo alcanzado justo al final se declara completo`() = runBlocking {
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 500,
            maximoPaginas = 1,
            traerPagina = {
                pagina(listOf(molde("P-1")), esUltima = true)
            }
        )
        assertFalse(hallazgo.truncada)
        assertEquals(1, hallazgo.productos.size)
    }

    @Test
    fun `cursor perdido sin confirmacion final se marca parcial`() = runBlocking {
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 300,
            traerPagina = {
                pagina(listOf(molde("P-1")), esUltima = false, conCursor = false)
            }
        )
        assertTrue(hallazgo.truncada)
        assertEquals(1, hallazgo.productos.size)
    }

    @Test
    fun `los omitidos de cada pagina se suman en el hallazgo`() = runBlocking {
        val paginas = listOf(
            pagina(listOf(molde("P-1")), esUltima = false, omitidos = 2),
            pagina(listOf(molde("P-2")), esUltima = true, omitidos = 1)
        )
        var llamadas = 0
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 300,
            traerPagina = {
                paginas[llamadas++]
            }
        )
        assertFalse(hallazgo.truncada)
        assertEquals(2, hallazgo.productos.size)
        assertEquals(3, hallazgo.moldesOmitidos)
    }

    @Test
    fun `las paginas no repiten fichas por indice`() = runBlocking {
        val paginas = listOf(
            pagina(listOf(molde("P-1")), esUltima = false),
            pagina(listOf(molde("P-1"), molde("P-2")), esUltima = true)
        )
        var llamadas = 0
        val hallazgo = InventarioFirestoreRepository.acumularPaginasBusqueda(
            tope = 300,
            traerPagina = {
                paginas[llamadas++]
            }
        )
        assertFalse(hallazgo.truncada)
        assertEquals(listOf("P-1", "P-2"), hallazgo.productos.map { it.indice })
    }

    @Test
    fun `texto en blanco devuelve vacio real con el tope pedido`() = runBlocking {
        val repo = InventarioFirestoreRepository(mockDb)
        val hallazgo = repo.buscarTodoLoQueCoincida("FARM-1", "SUC-1", "   ", maximoResultados = 500)
        assertTrue(hallazgo.productos.isEmpty())
        assertFalse(hallazgo.truncada)
        assertEquals(500, hallazgo.maximoPedido)
        assertEquals(0, hallazgo.moldesOmitidos)
    }

    private fun fichaIlegible(): DocumentSnapshot = mockk(relaxed = true)

    private fun fichaLegible(): DocumentSnapshot = mockk<DocumentSnapshot>(relaxed = true) {
        every { exists() } returns true
        every { id } returns "PROD-OK"
    }

    @Test
    fun `la lectora liviana entiende la ficha sana y suelta la ilegible`() {
        assertNotNull(InventarioFirestoreRepository.leerFichaLiviana(fichaLegible()))
        assertNull(InventarioFirestoreRepository.leerFichaLiviana(fichaIlegible()))
    }

    @Test
    fun `la lectora completa entiende la ficha sana y suelta la ilegible`() {
        assertNotNull(InventarioFirestoreRepository.leerFichaMolde(fichaLegible()))
        assertNull(InventarioFirestoreRepository.leerFichaMolde(fichaIlegible()))
    }

    @Test
    fun `la tanda liviana cuenta cada ilegible una sola vez`() {
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        val fichas = InventarioFirestoreRepository.mapearTandaLiviana(
            listOf(fichaLegible(), fichaIlegible(), fichaIlegible()),
            omitidos
        )
        assertEquals(1, fichas.size)
        assertEquals(2, omitidos.get())
    }

    @Test
    fun `la tanda completa cuenta cada ilegible una sola vez`() {
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        val fichas = InventarioFirestoreRepository.mapearTandaMolde(
            listOf(fichaLegible(), fichaIlegible(), fichaIlegible()),
            omitidos
        )
        assertEquals(1, fichas.size)
        assertEquals(2, omitidos.get())
    }

    @Test
    fun `la tanda doble arma ambas listas y cuenta cada ilegible una vez`() {
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        val (livianas, moldes) = InventarioFirestoreRepository.mapearTandaLivianaYMolde(
            listOf(fichaLegible(), fichaIlegible(), fichaIlegible()),
            omitidos
        )
        assertEquals(1, livianas.size)
        assertEquals(1, moldes.size)
        assertEquals(2, omitidos.get())
    }
}
