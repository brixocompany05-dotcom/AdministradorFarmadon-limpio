package com.app.administradorfarmadon.inventario.traslados.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.traslados.modelo.ItemTraslado
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias JVM de las reglas de filtrado, lotes transferibles y
 * corrección de envíos entre sucursales.
 */
class TrasladosReglasTest {

    private fun productoConLotes(
        id: String,
        nombre: String,
        codigo: String = "7750001",
        lotes: List<LoteProducto>
    ) = PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja",
        code = codigo,
        category = "Analgésicos",
        stock = lotes.filter { !it.retiroLoteActivo }.sumOf { it.cantidad.toInt() },
        stockFisico = lotes.filter { !it.retiroLoteActivo }.sumOf { it.cantidad },
        minStock = 2,
        expiryDate = "12/2027",
        status = "Disponible",
        lotes = lotes
    )

    @Test
    fun `excluye productos que solo tienen lotes retirados o sin stock`() {
        val retirado = productoConLotes(
            id = "p1",
            nombre = "Jarabe Retirado",
            lotes = listOf(
                LoteProducto(numero = "L-RET", vencimiento = "10/2027", cantidad = 5.0, retiroLoteActivo = true)
            )
        )
        val mixto = productoConLotes(
            id = "p2",
            nombre = "Paracetamol 500mg",
            codigo = "7751234",
            lotes = listOf(
                LoteProducto(numero = "L-RET", vencimiento = "06/2027", cantidad = 4.0, retiroLoteActivo = true),
                LoteProducto(numero = "L-SANO", vencimiento = "12/2027", cantidad = 9.0, retiroLoteActivo = false)
            )
        )

        assertFalse(TrasladosReglas.tieneStockTransferible(retirado))
        assertTrue(TrasladosReglas.tieneStockTransferible(mixto))

        val catalogo = TrasladosReglas.productosTransferibles(listOf(retirado, mixto), "7751234")
        assertEquals(listOf("p2"), catalogo.map { it.id })

        val lotes = TrasladosReglas.lotesTransferibles(mixto)
        assertEquals(listOf("L-SANO"), lotes.map { it.numero })
        assertEquals(9.0, TrasladosReglas.stockTransferibleVisible(mixto), 0.001)
    }

    @Test
    fun `lotesParaCorreccion suma unidades devueltas y restaura lote agotado sin incluir retirados`() {
        val lotesActuales = listOf(
            LoteProducto(numero = "L-RET", vencimiento = "06/2027", cantidad = 2.0, retiroLoteActivo = true),
            LoteProducto(numero = "L-ACTIVO", vencimiento = "12/2027", cantidad = 3.0, retiroLoteActivo = false)
        )
        val items = listOf(
            ItemTraslado(
                productoIdOrigen = "p1",
                nombreProducto = "Amoxicilina",
                loteNumero = "L-ACTIVO",
                fechaVencimiento = "12/2027",
                cantidad = 4.0,
                costoUnitario = 12.0
            ),
            ItemTraslado(
                productoIdOrigen = "p1",
                nombreProducto = "Amoxicilina",
                loteNumero = "L-AGOTADO",
                fechaVencimiento = "09/2027",
                cantidad = 6.0,
                costoUnitario = 11.0
            )
        )

        val reconstruidos = TrasladosReglas.lotesParaCorreccion(
            lotesProducto = lotesActuales,
            itemsProducto = items,
            devueltosPorLote = mapOf("L-ACTIVO" to 4.0, "L-AGOTADO" to 6.0)
        )

        assertFalse(reconstruidos.any { it.numero == "L-RET" })
        assertEquals(7.0, reconstruidos.first { it.numero == "L-ACTIVO" }.disponible, 0.001)
        assertEquals(6.0, reconstruidos.first { it.numero == "L-AGOTADO" }.disponible, 0.001)
    }
}
