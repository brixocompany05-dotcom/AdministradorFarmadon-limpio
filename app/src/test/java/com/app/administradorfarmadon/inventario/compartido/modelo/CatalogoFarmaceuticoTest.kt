package com.app.administradorfarmadon.inventario.compartido.modelo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogoFarmaceuticoTest {

    @Test
    fun `normalizarCondicionComercial reconoce Comercial y Generico`() {
        assertEquals("COMERCIAL", CatalogoFarmaceutico.normalizarCondicionComercial("comercial"))
        assertEquals("GENERICO", CatalogoFarmaceutico.normalizarCondicionComercial("genérico"))
        assertEquals("GENERICO", CatalogoFarmaceutico.normalizarCondicionComercial("GENERICO"))
        assertEquals("", CatalogoFarmaceutico.normalizarCondicionComercial("invalida"))
    }

    @Test
    fun `normalizarForma normaliza formas conocidas y devuelvas vacio si es desconocida`() {
        assertEquals("TABLETA", CatalogoFarmaceutico.normalizarForma("tableta"))
        assertEquals("JARABE", CatalogoFarmaceutico.normalizarForma("jarabe"))
        assertEquals("CAPSULA", CatalogoFarmaceutico.normalizarForma("CÁPSULA"))
        assertEquals("", CatalogoFarmaceutico.normalizarForma("desconocido"))
        assertEquals("", CatalogoFarmaceutico.normalizarForma("forma_invalida_123"))
        assertEquals("", CatalogoFarmaceutico.normalizarForma("   "))
    }

    @Test
    fun `registro sanitario maximo es 60`() {
        assertEquals(60, CatalogoFarmaceutico.REGISTRO_SANITARIO_MAXIMO)
    }
}
