package com.app.administradorfarmadon.inventario.compartido

import com.app.administradorfarmadon.inventario.compartido.ui.aplicarPasoCantidad
import com.app.administradorfarmadon.inventario.compartido.ui.armarVencimientoSiCompleto
import com.app.administradorfarmadon.inventario.compartido.ui.etiquetaAnioVencimiento
import com.app.administradorfarmadon.inventario.compartido.ui.etiquetaMesVencimiento
import com.app.administradorfarmadon.inventario.compartido.ui.formatearCantidadDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.minimoStepperDecimal
import com.app.administradorfarmadon.inventario.compartido.ui.parsearAnioVencimiento
import com.app.administradorfarmadon.inventario.compartido.ui.parsearMesVencimiento
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Controles compartidos: vencimiento vacío muestra "Elige" (nunca inventa
 * fecha) y el stepper opera decimales exactos respetando mínimo y máximo.
 */
class ControlesCantidadVencimientoTest {

    @Test
    fun `vencimiento vacio no inventa fecha y pide elegir`() {
        assertNull(parsearMesVencimiento(""))
        assertNull(parsearAnioVencimiento(""))
        assertEquals("Elige", etiquetaMesVencimiento(null))
        assertEquals("Elige", etiquetaAnioVencimiento(null))
        assertNull(armarVencimientoSiCompleto(null, 2028))
        assertNull(armarVencimientoSiCompleto(5, null))
    }

    @Test
    fun `vencimiento escrito se respeta y se arma completo`() {
        assertEquals(5, parsearMesVencimiento("05/2028"))
        assertEquals(2028, parsearAnioVencimiento("05/2028"))
        assertEquals("05", etiquetaMesVencimiento(5))
        assertEquals("2028", etiquetaAnioVencimiento(2028))
        assertEquals("05/2028", armarVencimientoSiCompleto(5, 2028))
    }

    @Test
    fun `mes fuera de rango no vale`() {
        assertNull(parsearMesVencimiento("13/2028"))
        assertNull(parsearMesVencimiento("00/2028"))
    }

    @Test
    fun `stepper conserva la fraccion al subir y bajar`() {
        assertEquals(1.5, aplicarPasoCantidad(2.5, 1.0, false, 1.0, 2.5), 0.001)
        assertEquals(3.5, aplicarPasoCantidad(2.5, 1.0, true, 1.0, 5.0), 0.001)
    }

    @Test
    fun `stepper respeta minimo y maximo`() {
        assertEquals(1.0, aplicarPasoCantidad(1.0, 1.0, false, 1.0, 5.0), 0.001)
        assertEquals(5.0, aplicarPasoCantidad(5.0, 1.0, true, 1.0, 5.0), 0.001)
    }

    @Test
    fun `formato exacto sin recortar decimales`() {
        assertEquals("3", formatearCantidadDecimal(3.0))
        assertEquals("2.5", formatearCantidadDecimal(2.5))
        assertEquals("0.3", formatearCantidadDecimal(0.1 + 0.2))
    }

    @Test
    fun `minimo permite lotes fraccionados menores a uno`() {
        assertEquals(1.0, minimoStepperDecimal(2.5), 0.001)
        assertEquals(0.5, minimoStepperDecimal(0.5), 0.001)
    }
}
