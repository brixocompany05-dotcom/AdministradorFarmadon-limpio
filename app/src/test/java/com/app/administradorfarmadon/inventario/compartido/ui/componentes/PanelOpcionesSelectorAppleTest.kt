package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PanelOpcionesSelectorAppleTest {

    @Test
    fun `filtrarOpcionesSelector busca sin depender de tildes ni mayusculas y prioriza coincidencia exacta`() {
        val categorias = listOf("Vitaminas y Suplementos", "Analgésicos", "Antibióticos", "Cuidado Bucal")

        val resultado = filtrarOpcionesSelector(categorias, "analges")
        assertEquals(listOf("Analgésicos"), resultado)

        val resultadoConExacta = filtrarOpcionesSelector(
            listOf("Dolor Muscular", "Dolor", "Dolores Articulares"),
            "  dolor "
        )
        assertEquals("Dolor", resultadoConExacta.first())
    }

    @Test
    fun `existeCoincidenciaExactaSelector evita duplicar categorias con o sin tildes`() {
        val categorias = listOf("Analgésicos", "Dermatología", "Pediatría")

        assertTrue(existeCoincidenciaExactaSelector(categorias, "analgesicos"))
        assertTrue(existeCoincidenciaExactaSelector(categorias, "  PEDIATRIA  "))
        assertFalse(existeCoincidenciaExactaSelector(categorias, "Suplementos Naturales"))
    }
}
