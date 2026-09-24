package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para el blindaje de la identidad física de un producto
 * y la detección de actividad en inventario (R15 - Verdad en Crear y Editar).
 */
class IdentidadFisicaReglaTest {

    @Test
    fun cambioDeNombre_cambiaIdentidadFisica_esVerdadero() {
        val claveAnterior = IdentidadProductoHelper.claveIdentidad("Amoxicilina 500mg", "Caja", "100", "tabletas", "500mg")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("Azitromicina 500mg", "Caja", "100", "tabletas", "500mg")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = claveAnterior,
            claveIdentidadNueva = claveNueva,
            principioActivoViejo = "Amoxicilina",
            principioActivoNuevo = "Amoxicilina"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioCosmeticoDeNombre_noCambiaClaveIdentidad_noBloquea() {
        val claveAnterior = IdentidadProductoHelper.claveIdentidad("Amoxicilina 500 mg", "Caja", "100", "tabletas", "500 mg")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("amoxicilina  500mg", "Caja", "100", "tabletas", "500mg")
        
        assertEquals(claveAnterior, claveNueva)
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = claveAnterior,
            claveIdentidadNueva = claveNueva,
            principioActivoViejo = "Amoxicilina",
            principioActivoNuevo = "amoxicilina"
        )
        assertFalse(cambia)
    }

    @Test
    fun cambioDePrincipioActivo_cambiaIdentidadFisica_esVerdadero() {
        val clave = IdentidadProductoHelper.claveIdentidad("Genérico X 500mg", "Caja", "100", "tabletas", "500mg")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = clave,
            claveIdentidadNueva = clave,
            principioActivoViejo = "Amoxicilina",
            principioActivoNuevo = "Ampicilina"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioDeEmpaque_cambiaIdentidadFisica_esVerdadero() {
        val claveAnterior = IdentidadProductoHelper.claveIdentidad("Paracetamol", "Caja", "20", "tabletas", "500mg")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("Paracetamol", "Frasco", "20", "tabletas", "500mg")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = claveAnterior,
            claveIdentidadNueva = claveNueva,
            principioActivoViejo = "Paracetamol",
            principioActivoNuevo = "Paracetamol"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioDeContenido_cambiaIdentidadFisica_esVerdadero() {
        val claveAnterior = IdentidadProductoHelper.claveIdentidad("Paracetamol", "Caja", "20", "tabletas", "500mg")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("Paracetamol", "Caja", "100", "tabletas", "500mg")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = claveAnterior,
            claveIdentidadNueva = claveNueva,
            principioActivoViejo = "Paracetamol",
            principioActivoNuevo = "Paracetamol"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioDeUnidad_cambiaIdentidadFisica_esVerdadero() {
        val claveAnterior = IdentidadProductoHelper.claveIdentidad("Ibuprofeno", "Frasco", "120", "ml", "100mg/5ml")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("Ibuprofeno", "Frasco", "120", "tabletas", "100mg/5ml")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = claveAnterior,
            claveIdentidadNueva = claveNueva,
            principioActivoViejo = "Ibuprofeno",
            principioActivoNuevo = "Ibuprofeno"
        )
        assertTrue(cambia)
    }

    @Test
    fun sinCambios_cambiaIdentidadFisica_esFalso() {
        val clave = IdentidadProductoHelper.claveIdentidad("Paracetamol 500mg", "Caja", "100", "tabletas", "500mg")
        
        val cambia = ActividadProductoHelper.cambiaIdentidadFisica(
            claveIdentidadVieja = clave,
            claveIdentidadNueva = clave,
            principioActivoViejo = "Paracetamol",
            principioActivoNuevo = "Paracetamol"
        )
        assertFalse(cambia)
    }

    @Test
    fun tieneActividad_conMarcaTuvoActividadTrue_retornaTrue() {
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = true, stock = 0.0, lotes = emptyMap<String, Any>()))
    }

    @Test
    fun tieneActividad_conStockMayorACero_retornaTrue() {
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = false, stock = 0.5, lotes = null))
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = null, stock = 10, lotes = null))
    }

    @Test
    fun tieneActividad_conLoteConCantidad_retornaTrue() {
        val lotes = mapOf(
            "lote1" to mapOf("cantidad" to 5.0, "cantidadBloqueada" to 0.0)
        )
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = false, stock = 0.0, lotes = lotes))
    }

    @Test
    fun tieneActividad_conLoteConCantidadBloqueada_retornaTrue() {
        val lotes = mapOf(
            "lote1" to mapOf("cantidad" to 0.0, "cantidadBloqueada" to 2.0)
        )
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = null, stock = 0.0, lotes = lotes))
    }

    @Test
    fun tieneActividad_conLoteConEntradasHistoricas_retornaTrue() {
        val lotes = mapOf(
            "lote1" to mapOf(
                "cantidad" to 0.0,
                "cantidadBloqueada" to 0.0,
                "entradas" to listOf(mapOf("factura" to "F001", "cantidad" to 10.0))
            )
        )
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = false, stock = 0.0, lotes = lotes))
    }

    @Test
    fun tieneActividad_conLoteConFechaIngreso_retornaTrue() {
        val lotes = mapOf(
            "lote1" to mapOf(
                "cantidad" to 0.0,
                "cantidadBloqueada" to 0.0,
                "fechaIngreso" to "2026-09-19"
            )
        )
        assertTrue(ActividadProductoHelper.tieneActividad(tuvoActividad = false, stock = 0.0, lotes = lotes))
    }

    @Test
    fun tieneActividad_sinActividadSinStockSinLotes_retornaFalse() {
        assertFalse(ActividadProductoHelper.tieneActividad(tuvoActividad = false, stock = 0.0, lotes = emptyMap<String, Any>()))
        assertFalse(ActividadProductoHelper.tieneActividad(tuvoActividad = null, stock = 0, lotes = null))
    }

    @Test
    fun marcaActividadMap_contieneCamposCorrectos() {
        val map = ActividadProductoHelper.marcaActividadMap()
        assertEquals(true, map[ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD])
        assertTrue(map.containsKey(ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN))
    }

    @Test
    fun aplicarMarcaActividad_agregaCamposAMapExistente() {
        val destino = mutableMapOf<String, Any>("stock" to 10.0)
        ActividadProductoHelper.aplicarMarcaActividad(destino)
        assertEquals(true, destino[ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD])
        assertTrue(destino.containsKey(ActividadProductoHelper.CAMPO_ULTIMA_ACTIVIDAD_EN))
    }
}
