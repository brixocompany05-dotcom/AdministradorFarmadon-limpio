package com.app.administradorfarmadon.ventas.compartido.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class NombreProductoVisibleTest {

    @Test
    fun paracetamolConCodigoInterno_seMuestraConMg() {
        assertEquals(
            "Paracetamol 500 mg",
            nombreProductoVisible("Paracetamol 500 PRD-002", "Caja x 100 Tab")
        )
    }

    @Test
    fun alcoholConCodigoInterno_noInventaMg() {
        assertEquals(
            "Alcohol 70",
            nombreProductoVisible("Alcohol 70 PRD-001", "Botella x 500 ml")
        )
    }

    @Test
    fun nombreQueYaTieneUnidad_noSeDuplica() {
        assertEquals(
            "Paracetamol 500 mg",
            nombreProductoVisible("Paracetamol 500 mg PRD-002", "Caja x 100 Tab")
        )
    }

    @Test
    fun blisterConConcentracion_seMuestraConMg() {
        assertEquals(
            "Paracetamol 500 mg",
            nombreProductoVisible("Paracetamol 500", "Blisterx10")
        )
    }

    @Test
    fun capsulaConConcentracion_seMuestraConMg() {
        assertEquals(
            "Ibuprofeno 400 mg",
            nombreProductoVisible("Ibuprofeno 400", "Cápsula")
        )
    }

    @Test
    fun nombreNormalSinCodigo_seConserva() {
        assertEquals(
            "Alcohol 70°",
            nombreProductoVisible("Alcohol 70°", "Botella x 500 ml")
        )
    }
}
