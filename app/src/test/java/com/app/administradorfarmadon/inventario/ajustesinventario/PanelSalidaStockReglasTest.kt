package com.app.administradorfarmadon.inventario.ajustesinventario

import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.cantidadInicialSalida
import com.app.administradorfarmadon.inventario.ajustesinventario.ui.componentes.nombreEmpaqueSalida
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Reglas puras de la salida por ajuste que sostienen el blindaje del panel:
 * la selección vive por identidad del lote (no por la lista ni por la cantidad
 * vieja) y la cantidad inicial nunca supera el stock real.
 */
class PanelSalidaStockReglasTest {

    @Test
    fun `identidad del lote usa loteId y cae al numero sin importar mayusculas`() {
        val conId = LoteProducto(numero = "L1", loteId = "LOTE-1", cantidad = 10.0)
        val sinId = LoteProducto(numero = " l2 ", cantidad = 10.0)

        assertEquals("LOTE-1", conId.claveIdentidad)
        assertEquals("L2", sinId.claveIdentidad)
    }

    @Test
    fun `identidad no cambia cuando otra terminal baja el stock`() {
        val antes = LoteProducto(numero = "L1", loteId = "LOTE-1", cantidad = 10.0)
        val despues = antes.copy(cantidad = 7.0)

        assertEquals(antes.claveIdentidad, despues.claveIdentidad)
    }

    @Test
    fun `cantidad inicial es una unidad salvo que el lote tenga menos`() {
        assertEquals(1.0, cantidadInicialSalida(10.0), 0.001)
        assertEquals(0.5, cantidadInicialSalida(0.5), 0.001)
        assertEquals(0.0, cantidadInicialSalida(0.0), 0.001)
    }

    @Test
    fun `nombre de empaque nunca queda vacio`() {
        val caja = MoldeProductos().apply { empaque = "Caja"; unidadBase = "tableta" }
        val sinEmpaque = MoldeProductos().apply { empaque = ""; unidadBase = "tableta" }
        val vacio = MoldeProductos().apply { empaque = ""; unidadBase = "" }

        assertEquals("Caja", nombreEmpaqueSalida(caja))
        assertEquals("tableta", nombreEmpaqueSalida(sinEmpaque))
        assertEquals("unidades", nombreEmpaqueSalida(vacio))
    }
}
