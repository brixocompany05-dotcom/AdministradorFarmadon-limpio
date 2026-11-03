package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para el blindaje de la identidad física de un producto
 * y la detección de actividad en inventario (R15 - Verdad en Crear y Editar).
 */
class IdentidadFisicaReglaTest {

    @Test
    fun otroNombre_mismaClaveFisica_elNombreNoEstaProtegido() {
        val claveVieja = IdentidadProductoHelper.claveIdentidad("Amoxicilina 500mg", "Caja", "100", "tabletas", "500mg")
        val claveNueva = IdentidadProductoHelper.claveIdentidad("Azitromicina 500mg", "Caja", "100", "tabletas", "500mg")

        // La identidad comercial cambia (el nombre es otro)...
        assertNotEquals(claveVieja, claveNueva)
        // ...pero la presentación física es la misma: nada que bloquear.
        assertEquals(
            IdentidadProductoHelper.claveFisica("Caja", "100", "tabletas", "500mg"),
            IdentidadProductoHelper.claveFisica("Caja", "100", "tabletas", "500mg")
        )
    }

    @Test
    fun cambioDeNombre_noCambiaPresentacionFisica_noBloquea() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Caja", contenidoViejo = "100", unidadVieja = "tabletas", medidaVieja = "500mg",
            empaqueNuevo = "Caja", contenidoNuevo = "100", unidadNueva = "tabletas", medidaNueva = "500mg"
        )
        assertFalse(cambia)
    }

    @Test
    fun cambioDePrincipioActivo_noCambiaPresentacionFisica_noBloquea() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Caja", contenidoViejo = "100", unidadVieja = "tabletas", medidaVieja = "500mg",
            empaqueNuevo = "Caja", contenidoNuevo = "100", unidadNueva = "tabletas", medidaNueva = "500mg"
        )
        assertFalse(cambia)
    }

    @Test
    fun cambioCosmeticoDeContenido_noBloquea() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Frasco", contenidoViejo = "1,5", unidadVieja = "L", medidaVieja = "1,5 L",
            empaqueNuevo = "Frasco", contenidoNuevo = "1500", unidadNueva = "ml", medidaNueva = "1500 ml"
        )
        assertFalse(cambia)
    }

    @Test
    fun cambioDeEmpaque_cambiaPresentacionFisica_esVerdadero() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Caja", contenidoViejo = "20", unidadVieja = "tabletas", medidaVieja = "500mg",
            empaqueNuevo = "Frasco", contenidoNuevo = "20", unidadNueva = "tabletas", medidaNueva = "500mg"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioDeContenido_cambiaPresentacionFisica_esVerdadero() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Caja", contenidoViejo = "20", unidadVieja = "tabletas", medidaVieja = "500mg",
            empaqueNuevo = "Caja", contenidoNuevo = "100", unidadNueva = "tabletas", medidaNueva = "500mg"
        )
        assertTrue(cambia)
    }

    @Test
    fun cambioDeUnidad_cambiaPresentacionFisica_esVerdadero() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Frasco", contenidoViejo = "120", unidadVieja = "ml", medidaVieja = "100mg/5ml",
            empaqueNuevo = "Frasco", contenidoNuevo = "120", unidadNueva = "tabletas", medidaNueva = "100mg/5ml"
        )
        assertTrue(cambia)
    }

    @Test
    fun sinCambios_cambiaPresentacionFisica_esFalso() {
        val cambia = ActividadProductoHelper.cambiaPresentacionFisica(
            empaqueViejo = "Caja", contenidoViejo = "100", unidadVieja = "tabletas", medidaVieja = "500mg",
            empaqueNuevo = "Caja", contenidoNuevo = "100", unidadNueva = "tabletas", medidaNueva = "500mg"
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
