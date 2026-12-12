package com.app.administradorfarmadon.compartido.demanda.logica

import com.app.administradorfarmadon.compartido.demanda.modelo.DemandaPerdidaItem
import com.app.administradorfarmadon.compartido.demanda.modelo.EstadoDemandaPerdida
import com.app.administradorfarmadon.compartido.demanda.modelo.TipoDemandaPerdida
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DemandaPerdidaReglasTest {

    @Test
    fun normalizaTextoYGeneraMismoDocumentoIdParaVariantesDeEscritura() {
        val id1 = DemandaPerdidaReglas.construirDocumentoId(null, "  Járabe   Abrilar!! ")
        val id2 = DemandaPerdidaReglas.construirDocumentoId(null, "jarabe abrilar")
        val id3 = DemandaPerdidaReglas.construirDocumentoId(null, "Amoxicilina")

        assertEquals(id1, id2)
        assertTrue(id1.startsWith("txt_jarabe_abrilar_"))
        assertNotEquals(id1, id3)
    }

    @Test
    fun priorizaProductoIdCuandoExisteEnCatalogo() {
        val idCatalogo = DemandaPerdidaReglas.construirDocumentoId("abc123", "Panadol antigripal")
        assertEquals("prod_abc123", idCatalogo)
    }

    @Test
    fun formatearNombreVisibleCapitalizaMinimaSinRomperMayusculas() {
        assertEquals("Jarabe abrilar", DemandaPerdidaReglas.formatearNombreVisible("  jarabe   abrilar "))
        assertEquals("PRUEBA_X", DemandaPerdidaReglas.formatearNombreVisible("PRUEBA_X"))
    }

    @Test
    fun clasificaYSeparaSoloPendientesDeLaSedeActivaOrdenadosPorDemanda() {
        val items = listOf(
            DemandaPerdidaItem(
                id = "a1",
                tipo = TipoDemandaPerdida.PRODUCTO_AGOTADO.name,
                estado = EstadoDemandaPerdida.PENDIENTE.name,
                productoId = "p1",
                nombreVisible = "Panadol",
                consultasCount = 2,
                ultimaConsultaMs = 1000L,
                farmaciaId = "f1",
                sucursalId = "s1"
            ),
            DemandaPerdidaItem(
                id = "a2",
                tipo = TipoDemandaPerdida.PRODUCTO_AGOTADO.name,
                estado = EstadoDemandaPerdida.PENDIENTE.name,
                productoId = "p2",
                nombreVisible = "Ibuprofeno",
                consultasCount = 7,
                ultimaConsultaMs = 900L,
                farmaciaId = "f1",
                sucursalId = "s1"
            ),
            DemandaPerdidaItem(
                id = "n1",
                tipo = TipoDemandaPerdida.NO_EN_CATALOGO.name,
                estado = EstadoDemandaPerdida.PENDIENTE.name,
                nombreVisible = "Abrilar",
                consultasCount = 5,
                ultimaConsultaMs = 1200L,
                farmaciaId = "f1",
                sucursalId = "s1"
            ),
            DemandaPerdidaItem(
                id = "otro_estado",
                tipo = TipoDemandaPerdida.PRODUCTO_AGOTADO.name,
                estado = EstadoDemandaPerdida.ATENDIDA.name,
                productoId = "p3",
                nombreVisible = "Ya atendido",
                consultasCount = 10,
                farmaciaId = "f1",
                sucursalId = "s1"
            ),
            DemandaPerdidaItem(
                id = "otra_sede",
                tipo = TipoDemandaPerdida.NO_EN_CATALOGO.name,
                estado = EstadoDemandaPerdida.PENDIENTE.name,
                nombreVisible = "Otra sede",
                consultasCount = 9,
                farmaciaId = "f1",
                sucursalId = "s2"
            )
        )

        val (agotados, sinFicha) = DemandaPerdidaReglas.clasificarParaReposicion(items, "f1", "s1")
        assertEquals(listOf("p2", "p1"), agotados.map { it.productoId })
        assertEquals(listOf("Abrilar"), sinFicha.map { it.nombreVisible })
    }
}
