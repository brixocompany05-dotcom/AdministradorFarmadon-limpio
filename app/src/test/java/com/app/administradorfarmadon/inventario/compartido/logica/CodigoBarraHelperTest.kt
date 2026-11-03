package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodigoBarraHelperTest {

    @Test
    fun `limpiar remueve espacios y caracteres vacios`() {
        assertEquals("7501234567890", CodigoBarraHelper.limpiar("  7501234567890  "))
        assertEquals("", CodigoBarraHelper.limpiar("   "))
    }

    @Test
    fun `problemaDeLongitud avisa cuando un codigo es demasiado largo`() {
        val largo = "1234567890123456789012345"
        val aviso = CodigoBarraHelper.problemaDeLongitud(largo)
        assertTrue(aviso != null && aviso.contains("caracteres"))
    }

    @Test
    fun `problemaDeLongitud acepta codigos de longitud valida`() {
        assertEquals(null, CodigoBarraHelper.problemaDeLongitud("7501234567890"))
    }
}
