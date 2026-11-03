package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos

import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Rutas de auditoría del detalle de producto: una sola dueña (R25).
 *
 * Regla que protege: el borrado escribe sus fichas y "quién lo borró" las lee;
 * ambas puntas nacen de [RutasAuditoriaInventario], así lo escrito se encuentra.
 * Si alguien cambia un tramo, estas pruebas lo frenan antes de huérfanos.
 */
class RutasAuditoriaInventarioTest {

    @Test
    fun `plana pide el tramo auditoria en la sede`() {
        val plana = mockk<CollectionReference>()
        val tienda = mockk<DocumentReference> {
            every { collection("auditoria") } returns plana
        }

        val resultado = RutasAuditoriaInventario.auditoriaPlana(tienda)

        assertSame(plana, resultado)
        verify(exactly = 1) { tienda.collection("auditoria") }
    }

    @Test
    fun `anidada arma la cadena exacta auditorias inventario productos listaeliminado items`() {
        val items = mockk<CollectionReference>()
        val listaDoc = mockk<DocumentReference> {
            every { collection("items") } returns items
        }
        val productosCol = mockk<CollectionReference> {
            every { document("listaeliminado") } returns listaDoc
        }
        val inventarioDoc = mockk<DocumentReference> {
            every { collection("productos") } returns productosCol
        }
        val auditoriasCol = mockk<CollectionReference> {
            every { document("inventario") } returns inventarioDoc
        }
        val tienda = mockk<DocumentReference> {
            every { collection("auditorias") } returns auditoriasCol
        }

        val resultado = RutasAuditoriaInventario.itemsProductosEliminados(tienda)

        assertSame(items, resultado)
        verify(exactly = 1) { tienda.collection("auditorias") }
        verify(exactly = 1) { auditoriasCol.document("inventario") }
        verify(exactly = 1) { inventarioDoc.collection("productos") }
        verify(exactly = 1) { productosCol.document("listaeliminado") }
        verify(exactly = 1) { listaDoc.collection("items") }
    }

    @Test
    fun `borrado y lector resuelven la misma coleccion`() {
        val items = mockk<CollectionReference>()
        val listaDoc = mockk<DocumentReference> {
            every { collection("items") } returns items
        }
        val productosCol = mockk<CollectionReference> {
            every { document("listaeliminado") } returns listaDoc
        }
        val inventarioDoc = mockk<DocumentReference> {
            every { collection("productos") } returns productosCol
        }
        val auditoriasCol = mockk<CollectionReference> {
            every { document("inventario") } returns inventarioDoc
        }
        val tienda = mockk<DocumentReference> {
            every { collection("auditorias") } returns auditoriasCol
        }

        val desdeBorrado = RutasAuditoriaInventario.itemsProductosEliminados(tienda)
        val desdeLector = RutasAuditoriaInventario.itemsProductosEliminados(tienda)

        assertSame(items, desdeBorrado)
        assertSame(items, desdeLector)
    }

    @Test
    fun `tramos nombran el contrato vigente con la nube`() {
        assertEquals("auditoria", RutasAuditoriaInventario.COLECCION_AUDITORIA_PLANA)
        assertEquals("auditorias", RutasAuditoriaInventario.COLECCION_AUDITORIAS)
        assertEquals("inventario", RutasAuditoriaInventario.DOC_AUDITORIA_INVENTARIO)
        assertEquals("productos", RutasAuditoriaInventario.COLECCION_AUDITORIA_PRODUCTOS)
        assertEquals("listaeliminado", RutasAuditoriaInventario.DOC_AUDITORIA_LISTA_ELIMINADO)
        assertEquals("items", RutasAuditoriaInventario.COLECCION_AUDITORIA_ITEMS)
    }
}
