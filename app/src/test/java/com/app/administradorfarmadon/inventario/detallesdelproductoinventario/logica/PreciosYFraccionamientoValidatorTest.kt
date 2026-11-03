package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regresión de contenido decimal en el cálculo de rentabilidad.
 *
 * Un envase de 0.5 g (500 mg) debe repartir su costo completo entre 0.5 g;
 * de lo contrario la ganancia y el margen quedan inflados.
 */
class PreciosYFraccionamientoValidatorTest {

    @Test
    fun `contenido menor a uno reparte el costo del envase completo`() {
        val metricas = PreciosYFraccionamientoValidator.calcularRentabilidad(
            costoBaseUnitario = 1.0,
            limiteContenidoMaestro = 0.5,
            cantidad = 0.5,
            precioVenta = 2.0
        )

        assertEquals(2.0, metricas.costoUnitarioFisico, 0.000001)
        assertEquals(1.0, metricas.costoProporcional, 0.000001)
        assertEquals(1.0, metricas.ganancia, 0.000001)
        assertEquals(50.0, metricas.margenPorcentual, 0.000001)
    }
}
