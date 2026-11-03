package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contradicciones entre forma, contenido, unidad y dosis que no deben llegar a la ficha. */
class CoherenciaFichaTest {

    @Test
    fun jarabeContadoEnTabletasEsContradiccion() {
        assertNotNull(CatalogoFarmaceutico.errorFormaYUnidad("JARABE", "Tab"))
        assertNotNull(CatalogoFarmaceutico.errorFormaYUnidad("Crema", "Cáp"))
    }

    @Test
    fun tabletaMedidaEnVolumenEsContradiccion() {
        assertNotNull(CatalogoFarmaceutico.errorFormaYUnidad("Tableta", "ml"))
        assertNotNull(CatalogoFarmaceutico.errorFormaYUnidad("Cápsula", "Got"))
    }

    @Test
    fun combinacionesNormalesNoSeRechazan() {
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("Tableta", "Tab"))
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("Jarabe", "ml"))
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("Crema", "g"))
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("Inyectable", "Und"))
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("Efervescente", "Tab"))
        assertNull(CatalogoFarmaceutico.errorFormaYUnidad("", "Tab"))
    }

    @Test
    fun tabletaConDosisDeLiquidoEsContradiccion() {
        assertNotNull(CatalogoFarmaceutico.errorFormaYConcentracion("Tableta", "mg/mL"))
        assertNull(CatalogoFarmaceutico.errorFormaYConcentracion("Tableta", "mg"))
        assertNull(CatalogoFarmaceutico.errorFormaYConcentracion("Jarabe", "mg/5mL"))
    }

    @Test
    fun dosisNoEsContenidoDeCajaNiBlister() {
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "mg"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Blíster", "mg"))
        assertFalse(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "mcg"))
        assertTrue(CatalogoEmpaques.combinaEnvaseYUnidad("Caja", "Tab"))
        assertTrue(CatalogoEmpaques.combinaEnvaseYUnidad("Tubo", "g"))
    }

    @Test
    fun formaYEmpaqueIncompatibles_seDetectanYFiltran() {
        assertNotNull(CatalogoFarmaceutico.errorFormaYEmpaque("TABLETA", "Tubo"))
        assertNotNull(CatalogoFarmaceutico.errorFormaYEmpaque("JARABE", "Blíster"))
        assertNotNull(CatalogoFarmaceutico.errorFormaYEmpaque("CREMA", "Botella"))
        assertNotNull(CatalogoFarmaceutico.errorFormaYEmpaque("AMPOLLA", "Gotero"))
        assertNull(CatalogoFarmaceutico.errorFormaYEmpaque("TABLETA", "Caja"))
        assertNull(CatalogoFarmaceutico.errorFormaYEmpaque("JARABE", "Frasco"))
        assertNull(CatalogoFarmaceutico.errorFormaYEmpaque("CREMA", "Tubo"))

        val empaquesTableta = CatalogoFarmaceutico.obtenerEmpaquesPorForma(
            "TABLETA",
            CatalogoEmpaques.EMPAQUES_VALIDOS
        )
        assertTrue("Caja" in empaquesTableta)
        assertTrue("Blíster" in empaquesTableta)
        assertFalse("Tubo" in empaquesTableta)
        assertFalse("Botella" in empaquesTableta)
    }

    @Test
    fun unidadesContablesExigenNumerosEnteros() {
        assertNotNull(CatalogoEmpaques.errorCantidadYUnidad("1.5", "Tab"))
        assertNotNull(CatalogoEmpaques.errorCantidadYUnidad("2,5", "Cáp"))
        assertNull(CatalogoEmpaques.errorCantidadYUnidad("10", "Tab"))
        assertNull(CatalogoEmpaques.errorCantidadYUnidad("1.5", "L"))
        assertNull(CatalogoEmpaques.errorCantidadYUnidad("25.5", "g"))
        assertTrue(CatalogoEmpaques.normalizarCantidad("10.5", "Tab") == "10")
        assertTrue(CatalogoEmpaques.normalizarCantidad("1.5", "L") == "1.5")
    }

    @Test
    fun fraccionamientoSoloSePermiteEnEnvaseDivisibleConMasDeUnaPiezaContable() {
        assertTrue(CatalogoEmpaques.permiteFraccionarPresentacion("Caja", "Tab", "30"))
        assertTrue(CatalogoEmpaques.permiteFraccionarPresentacion("Blíster", "Cáp", "10"))
        assertFalse(CatalogoEmpaques.permiteFraccionarPresentacion("Caja", "Tab", "1"))
        assertFalse(CatalogoEmpaques.permiteFraccionarPresentacion("Frasco", "ml", "120"))
        assertFalse(CatalogoEmpaques.permiteFraccionarPresentacion("Tubo", "g", "30"))
        assertFalse(CatalogoEmpaques.permiteFraccionarPresentacion("Botella", "L", "1.5"))
        assertFalse(CatalogoEmpaques.permiteFraccionarPresentacion("Ampolla", "Und", "5"))
    }
}
