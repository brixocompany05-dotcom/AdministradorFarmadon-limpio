package com.app.administradorfarmadon.compras.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias de LOTE 2 — Carrito compartido entre tablets:
 * - Cuando llega información más nueva del servidor con menos unidades, la otra tablet sí debe bajar el número.
 * - Lo local solo se mantiene mientras haya un cambio tuyo que todavía no se haya guardado.
 */
class CarritoCompartidoSincroniaTest {

    @Test
    fun `tablet B baja de 5 a 3 y tablet A sin cambios locales baja a 3`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 3)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        // Tablet A no tiene operaciones pendientes ni en vuelo
        val colasTabletA = emptyMap<String, List<OpCarrito>>()
        val enVueloTabletA = emptyMap<String, List<OpCarrito>>()

        val conciliado = conciliarSnapshotConLocalConfirmado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertEquals(
            "El número en Tablet A debe bajar a 3 según el servidor",
            3,
            conciliado["Droguería Alfa"]?.get("prod-1")
        )

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = conciliado,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertEquals(
            "La pantalla de Tablet A debe mostrar 3 unidades",
            3,
            mostrado["Droguería Alfa"]?.get("prod-1")
        )
    }

    @Test
    fun `tablet B vacia o retira producto y tablet A sin cambios locales lo retira`() {
        val serverSnap = emptyMap<String, Map<String, Int>>()
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        val colasTabletA = emptyMap<String, List<OpCarrito>>()
        val enVueloTabletA = emptyMap<String, List<OpCarrito>>()

        val conciliado = conciliarSnapshotConLocalConfirmado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertTrue(
            "El carrito de Droguería Alfa debe quedar vacío en Tablet A",
            conciliado["Droguería Alfa"].isNullOrEmpty()
        )

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = conciliado,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertTrue(
            "La pantalla de Tablet A no debe mostrar el producto retirado",
            mostrado["Droguería Alfa"].isNullOrEmpty()
        )
    }

    @Test
    fun `tablet B baja de 5 a 3 pero tablet A tiene delta mas 2 no guardado muestra 5`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 3)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        val colasTabletA = mapOf(
            "Droguería Alfa" to listOf(OpCarrito.Sumar("prod-1", 2))
        )
        val enVueloTabletA = emptyMap<String, List<OpCarrito>>()

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertEquals(
            "3 del servidor + 2 de cola no guardada debe dar 5 en Tablet A",
            5,
            mostrado["Droguería Alfa"]?.get("prod-1")
        )
    }

    @Test
    fun `tablet B baja de 5 a 3 y tablet A tiene delta menos 1 no guardado muestra 2`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 3)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        val colasTabletA = mapOf(
            "Droguería Alfa" to listOf(OpCarrito.Sumar("prod-1", -1))
        )
        val enVueloTabletA = emptyMap<String, List<OpCarrito>>()

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA,
            enVuelo = enVueloTabletA
        )

        assertEquals(
            "3 del servidor - 1 de cola no guardada debe dar 2 en Tablet A",
            2,
            mostrado["Droguería Alfa"]?.get("prod-1")
        )
    }

    @Test
    fun `tablet B baja dos productos y tablet A solo toco uno el no tocado baja estrictamente`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 3, "prod-2" to 4)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5, "prod-2" to 10)
        )
        // Tablet A solo tiene operación pendiente sobre prod-1 (+1)
        val colasTabletA = mapOf(
            "Droguería Alfa" to listOf(OpCarrito.Sumar("prod-1", 1))
        )

        val conciliado = conciliarSnapshotConLocalConfirmado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA
        )

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = conciliado,
            colas = colasTabletA
        )

        assertEquals(
            "prod-2 no fue tocado por Tablet A: debe bajar de 10 a 4 directamente",
            4,
            mostrado["Droguería Alfa"]?.get("prod-2")
        )
        assertEquals(
            "prod-1 fue tocado con +1 por Tablet A: 3 del servidor + 1 = 4",
            4,
            mostrado["Droguería Alfa"]?.get("prod-1")
        )
    }

    @Test
    fun `remoto 3 con local 5 y sin cola muestra 3 del servidor`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 3)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = emptyMap(),
            enVuelo = emptyMap()
        )

        assertEquals(
            "Sin cola pendiente, manda estrictamente el 3 del servidor",
            3,
            mostrado["Droguería Alfa"]?.get("prod-1")
        )
    }

    @Test
    fun `tablet A tiene Vaciar en cola no guardado y la pantalla se mantiene vacia`() {
        val serverSnap = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        val localConfirmadoTabletA = mapOf(
            "Droguería Alfa" to mapOf("prod-1" to 5)
        )
        val colasTabletA = mapOf(
            "Droguería Alfa" to listOf(OpCarrito.Vaciar)
        )

        val mostrado = pintarCarritoMostrado(
            snapshot = serverSnap,
            localConfirmado = localConfirmadoTabletA,
            colas = colasTabletA
        )

        assertTrue(
            "Vaciar en cola debe vaciar la pantalla de Tablet A",
            mostrado["Droguería Alfa"].isNullOrEmpty()
        )
    }
}
