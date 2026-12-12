package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reglas de desempate del orden FEFO.
 *
 * Un empate de vencimiento no puede depender del orden en que Firebase
 * devuelva el mapa: primero ingresa, primero sale; luego el número de lote.
 */
class OrdenLotesFefoTest {

    private fun lote(
        numero: String,
        vencimiento: String = "12/2028",
        fecha: String = "",
        createdAt: String = ""
    ) = LoteProducto(
        loteId = numero,
        numero = numero,
        vencimiento = vencimiento,
        cantidad = 1.0,
        costoCompraUnitario = 4.0,
        fecha = fecha,
        createdAt = createdAt
    )

    @Test
    fun `mismo vencimiento sale primero el que ingreso antes`() {
        val marzo = lote("L-B", fecha = "01/03/2026")
        val enero = lote("L-A", fecha = "01/01/2026")

        val ordenados = OrdenLotesFefo.ordenar(listOf(marzo, enero))

        assertEquals("El ingreso de enero debe salir primero", "L-A", ordenados[0].numero)
        assertEquals("El ingreso de marzo queda después", "L-B", ordenados[1].numero)
    }

    @Test
    fun `mismo vencimiento y mismo ingreso sale el numero menor`() {
        val loteB = lote("LOT-B", fecha = "01/01/2026")
        val loteA = lote("LOT-A", fecha = "01/01/2026")

        val ordenados = OrdenLotesFefo.ordenar(listOf(loteB, loteA))

        assertEquals("El número menor es el desempate final", "LOT-A", ordenados[0].numero)
    }

    @Test
    fun `un lote sin fecha de ingreso queda despues del que si tiene`() {
        val sinFecha = lote("L-SIN-FECHA")
        val conFecha = lote("L-CON-FECHA", fecha = "15/06/2026")

        val ordenados = OrdenLotesFefo.ordenar(listOf(sinFecha, conFecha))

        assertEquals("El lote con ingreso legible va primero", "L-CON-FECHA", ordenados[0].numero)
        assertEquals("El lote sin ingreso queda al final del empate", "L-SIN-FECHA", ordenados[1].numero)
    }

    @Test
    fun `lee fecha diaria y createdAt ISO`() {
        val diaria = lote("L-DIARIA", fecha = "05/02/2026")
        val iso = lote("L-ISO", createdAt = "2026-02-06T10:30:00")

        assertTrue(
            "La fecha diaria debe ser anterior a la ISO",
            OrdenLotesFefo.fechaIngresoMs(diaria) < OrdenLotesFefo.fechaIngresoMs(iso)
        )
    }
}
