package com.app.administradorfarmadon.compartido.logica

import com.google.firebase.firestore.DocumentSnapshot
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * Regla única de contrato vigente (F1).
 *
 * Clava qué documento gana cuando hay varios: operan `activa`, `vigente`,
 * `pagada`, `prueba`, `cortesia` y `por_vencer` (vocabulario que escribe
 * BrixoPanel); `pendiente` y los terminales jamás ganan. Login, menú, sedes,
 * usuarios y vigencia deciden desde acá: si esto se rompe, todo decide mal.
 */
class PermisoSedeTest {

    private fun docMock(
        estado: String,
        fechaFinMs: Long? = null,
        updatedAtMs: Long? = null
    ): DocumentSnapshot {
        val doc = mockk<DocumentSnapshot>(relaxed = true)
        every { doc.getString("estado") } returns estado
        fechaFinMs?.let { ms -> every { doc.get("fechaFin") } returns ms }
        updatedAtMs?.let { ms -> every { doc.get("updatedAt") } returns ms }
        return doc
    }

    @Test
    fun elegirVigente_listaVacia_devuelveNull() {
        assertNull(PermisoSede.elegirVigente(emptyList()))
    }

    @Test
    fun elegirVigente_unSoloPrueba_loDevuelve() {
        val prueba = docMock("prueba", fechaFinMs = 200L)
        assertSame(prueba, PermisoSede.elegirVigente(listOf(prueba)))
    }

    @Test
    fun elegirVigente_activaMasVencida_eligeActiva() {
        val activa = docMock("activa", fechaFinMs = 200L)
        val vencida = docMock("vencida", fechaFinMs = 100L, updatedAtMs = 999L)
        assertSame(activa, PermisoSede.elegirVigente(listOf(vencida, activa)))
    }

    @Test
    fun elegirVigente_pruebaMasVencidaNueva_eligePrueba() {
        // La vencida es más reciente por alta: sin la regla 1, ganaría ella.
        val prueba = docMock("prueba", fechaFinMs = 200L, updatedAtMs = 100L)
        val vencida = docMock("vencida", fechaFinMs = 150L, updatedAtMs = 999L)
        assertSame(prueba, PermisoSede.elegirVigente(listOf(vencida, prueba)))
    }

    @Test
    fun elegirVigente_cortesiaMasVencida_eligeCortesia() {
        val cortesia = docMock("cortesia", fechaFinMs = 200L, updatedAtMs = 100L)
        val vencida = docMock("vencida", fechaFinMs = 150L, updatedAtMs = 999L)
        assertSame(cortesia, PermisoSede.elegirVigente(listOf(vencida, cortesia)))
    }

    @Test
    fun elegirVigente_porVencerMasVencida_eligePorVencer() {
        val porVencer = docMock("por_vencer", fechaFinMs = 200L, updatedAtMs = 100L)
        val vencida = docMock("vencida", fechaFinMs = 150L, updatedAtMs = 999L)
        assertSame(porVencer, PermisoSede.elegirVigente(listOf(vencida, porVencer)))
    }

    @Test
    fun elegirVigente_dosActivas_eligeLaQueVenceMasTarde() {
        val vieja = docMock("activa", fechaFinMs = 100L)
        val nueva = docMock("activa", fechaFinMs = 200L)
        assertSame(nueva, PermisoSede.elegirVigente(listOf(vieja, nueva)))
    }

    @Test
    fun elegirVigente_pendienteMasActiva_eligeActiva() {
        val pendiente = docMock("pendiente", fechaFinMs = 999L, updatedAtMs = 999L)
        val activa = docMock("activa", fechaFinMs = 100L, updatedAtMs = 100L)
        assertSame(activa, PermisoSede.elegirVigente(listOf(pendiente, activa)))
    }

    @Test
    fun elegirVigente_dosVencidas_eligeLaMasRecientePorAlta() {
        val vieja = docMock("vencida", updatedAtMs = 100L)
        val nueva = docMock("vencida", updatedAtMs = 200L)
        assertSame(nueva, PermisoSede.elegirVigente(listOf(vieja, nueva)))
    }

    @Test
    fun topeEscrito_sinCampo_devuelveNullEnVezDeInventarUno() {
        assertNull(PermisoSede.topeEscrito(mapOf("estado" to "activa")))
        assertNull(PermisoSede.topeEscrito(emptyMap()))
        assertNull(PermisoSede.topeEscrito(null))
    }

    @Test
    fun topeEscrito_ceroONegativo_devuelveNull() {
        assertNull(PermisoSede.topeEscrito(mapOf("maxSucursalesAlContratar" to 0)))
        assertNull(PermisoSede.topeEscrito(mapOf("maxSucursales" to -3)))
    }

    @Test
    fun topeEscrito_conTope_devuelveValor() {
        assertEquals(3L, PermisoSede.topeEscrito(mapOf("maxSucursalesAlContratar" to 3)))
        assertEquals(1L, PermisoSede.topeEscrito(mapOf("maxSucursales" to 1)))
    }

    @Test
    fun topeEscrito_respetaPreferenciaDeClaves() {
        val doc = mapOf(
            "maxSucursalesAlContratar" to 5,
            "maxSucursales" to 2,
            "max_sucursales" to 9
        )
        assertEquals(5L, PermisoSede.topeEscrito(doc))
        assertEquals(9L, PermisoSede.topeEscrito(mapOf("max_sucursales" to 9)))
    }
}
