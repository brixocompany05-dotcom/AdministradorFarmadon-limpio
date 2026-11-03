package com.app.administradorfarmadon.configuracion.metodospago.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MetodosPagoMapperTest {

    @Test
    fun mapaNuevaInstancia_llevaFormaYSellosCompletos() {
        val mapa = MetodosPagoMapper.mapaNuevaInstancia(
            farmaciaId = "farmacia-1",
            sucursalId = "sede-2",
            tipoId = "YAPE",
            datos = mapOf("numero" to "987654321"),
            actorUid = "uid-actor"
        )

        assertEquals(
            setOf("farmaciaId", "sucursalId", "tipoId", "activa", "datos", "actualizadoPorId", "actualizadoEnMs"),
            mapa.keys
        )
        assertEquals("farmacia-1", mapa["farmaciaId"])
        assertEquals("sede-2", mapa["sucursalId"])
        assertEquals("YAPE", mapa["tipoId"])
        assertEquals(true, mapa["activa"])
        assertEquals(mapOf("numero" to "987654321"), mapa["datos"])
        assertEquals("uid-actor", mapa["actualizadoPorId"])
        val selloMs = mapa["actualizadoEnMs"] as? Long
        assertNotNull(selloMs)
        assertTrue(selloMs!! > 0L)
    }

    @Test
    fun mapaNuevaInstancia_recortaEspaciosDeDatos() {
        val mapa = MetodosPagoMapper.mapaNuevaInstancia(
            farmaciaId = "f",
            sucursalId = "s",
            tipoId = "TRANSFERENCIA",
            datos = mapOf("cuenta" to "  001123  "),
            actorUid = "uid"
        )

        assertEquals(mapOf("cuenta" to "001123"), mapa["datos"])
    }

    @Test
    fun mapaNuevaInstancia_datosVacios_naceActivaSinCuentas() {
        val mapa = MetodosPagoMapper.mapaNuevaInstancia(
            farmaciaId = "f",
            sucursalId = "s",
            tipoId = "PLIN",
            datos = emptyMap(),
            actorUid = "uid"
        )

        assertEquals(true, mapa["activa"])
        assertEquals(emptyMap<String, String>(), mapa["datos"])
    }
}
