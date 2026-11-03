package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Padre único de la presentación: las 7 llaves salen iguales siempre,
 * nazca en crear o en precios.
 */
class PresentacionContratoTest {
    @Test
    fun `llaves canonicas siempre iguales`() {
        val mapa = PresentacionContrato.mapaPresentacion(
            presentacionId = "p1",
            nombre = "Caja x 100",
            empaque = "Caja",
            cantidad = 100.0,
            unidadMedida = "Tab",
            codigoBarras = "FMD-1",
            precioventa = 50.0
        )
        assertEquals(PresentacionContrato.LLAVES, mapa.keys.toList())
        assertEquals("p1", mapa["presentacionId"])
        assertEquals("Caja x 100", mapa["nombre"])
        assertEquals("Caja", mapa["empaque"])
        assertEquals(100.0, mapa["cantidad"])
        assertEquals("Tab", mapa["unidadMedida"])
        assertEquals("FMD-1", mapa["codigoBarras"])
        assertEquals(50.0, mapa["precioventa"])
    }

    @Test
    fun `contenido decimal se conserva en el contrato`() {
        val mapa = PresentacionContrato.mapaPresentacion(
            presentacionId = "p2",
            nombre = "Caja x 500 mg",
            empaque = "Caja",
            cantidad = 0.5,
            unidadMedida = "g",
            codigoBarras = "FMD-2",
            precioventa = 2.0
        )

        assertEquals(0.5, mapa["cantidad"])
    }
}