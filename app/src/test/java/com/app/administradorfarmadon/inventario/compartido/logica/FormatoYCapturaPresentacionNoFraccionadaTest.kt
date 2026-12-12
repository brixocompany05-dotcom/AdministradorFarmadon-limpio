package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatoYCapturaPresentacionNoFraccionadaTest {

    private fun ibuprofeno(permiteFraccionar: Boolean): MoldeProductos = MoldeProductos().apply {
        indice = "prod-ibu"
        nombre = "Ibuprofeno"
        empaque = "Frasco"
        contenido = "100"
        contenidoUnidad = "Tab"
        this.permiteFraccionar = permiteFraccionar
        formaFarmaceutica = "TABLETA"
    }

    @Test
    fun `producto no fraccionable sin otras presentaciones solo ofrece envase completo en entrada y salida`() {
        val captura = CapturaPresentaciones.de(
            producto = ibuprofeno(permiteFraccionar = false),
            incluirSoloConteo = false
        )

        assertEquals(listOf("Frasco"), captura.filas.map { it.etiqueta })
    }

    @Test
    fun `producto fraccionable conserva ambas presentaciones y formatea resumen humano sin decimales crudos`() {
        val producto = ibuprofeno(permiteFraccionar = true)
        val captura = CapturaPresentaciones.de(
            producto = producto,
            incluirSoloConteo = false
        ).conCantidad(0, 5.0).conCantidad(1, 5.0)

        assertEquals(listOf("Frasco", "Tableta"), captura.filas.map { it.etiqueta })
        assertEquals(5.05, captura.totalCajas, 0.0001)
        assertEquals("5 frascos + 5 tabletas", captura.textoCaptura())
        assertEquals(
            "5 frascos" to "+ 5 tabletas",
            FormatoCantidadInventario.formatearResumenVisual(5.05, producto)
        )
        assertEquals(
            "5" to "frascos",
            FormatoCantidadInventario.formatearResumenVisual(5.0, producto)
        )
    }
}
