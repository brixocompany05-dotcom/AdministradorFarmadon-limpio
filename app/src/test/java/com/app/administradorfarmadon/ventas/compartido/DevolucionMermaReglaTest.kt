package com.app.administradorfarmadon.ventas.compartido

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DevolucionMermaReglaTest {

    private fun esAptaParaEstante(vencimiento: String): Boolean {
        val dias = FechaVencimientoHelper.diasHastaVencer(vencimiento)
        return dias != null && dias > 0
    }

    @Test
    fun `devolucion_lineaConFechaFutura_esAptaParaEstante`() {
        val apta = esAptaParaEstante("05/2028")
        assertTrue("Una fecha futura y valida es apta para el estante", apta)
    }

    @Test
    fun `devolucion_lineaSinFecha_noEsAptaParaEstante_vaAMerma`() {
        val apta = esAptaParaEstante("")
        assertFalse("Una fecha vacia no es apta para el estante y va a merma", apta)
    }

    @Test
    fun `devolucion_lineaFechaIlegible_noEsAptaParaEstante_vaAMerma`() {
        val apta = esAptaParaEstante("2028-13")
        assertFalse("Una fecha ilegible no es apta para el estante y va a merma", apta)
    }

    @Test
    fun `devolucion_lineaVencida_noEsAptaParaEstante_vaAMerma`() {
        val apta = esAptaParaEstante("01/2020")
        assertFalse("Una fecha vencida no es apta para el estante y va a merma", apta)
    }
}
