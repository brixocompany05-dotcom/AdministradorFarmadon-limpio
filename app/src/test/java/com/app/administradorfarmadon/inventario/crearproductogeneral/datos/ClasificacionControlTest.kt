package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

import com.app.administradorfarmadon.inventario.compartido.logica.requiereRecetaSegunClasificacion
import com.app.administradorfarmadon.inventario.compartido.logica.resolverClasificacionControl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Clasificación que se guarda: respeta la detectada por la lupa cuando trae
 * vocabulario del sistema; si no, deriva por receta. Nada se pierde en silencio.
 */
class ClasificacionControlTest {

    @Test
    fun general_siempreVentaLibreAunqueTraigaPsicotropico() {
        assertEquals(
            "VENTA_LIBRE",
            resolverClasificacionControl(esGeneral = true, guardada = "PSICOTROPICO", requiereReceta = true)
        )
    }

    @Test
    fun ventaLibreGuardadaConReceta_jamasSeGuardaComoVentaLibre() {
        assertEquals(
            "CONTROLADO",
            resolverClasificacionControl(esGeneral = false, guardada = "VENTA_LIBRE", requiereReceta = true)
        )
    }

    @Test
    fun antibioticoDetectado_seGuardaTalCual() {
        assertEquals(
            "ANTIBIOTICO",
            resolverClasificacionControl(esGeneral = false, guardada = "ANTIBIOTICO", requiereReceta = true)
        )
    }

    @Test
    fun antibioticoDetectado_sinRecetaTambienSeRespeta() {
        assertEquals(
            "ANTIBIOTICO",
            resolverClasificacionControl(esGeneral = false, guardada = "ANTIBIOTICO", requiereReceta = false)
        )
    }

    @Test
    fun ventaLibreSinReceta_seConserva() {
        assertEquals(
            "VENTA_LIBRE",
            resolverClasificacionControl(esGeneral = false, guardada = "VENTA_LIBRE", requiereReceta = false)
        )
    }

    @Test
    fun psicotropicoDetectado_seGuardaTalCual() {
        assertEquals(
            "PSICOTROPICO",
            resolverClasificacionControl(esGeneral = false, guardada = "PSICOTROPICO", requiereReceta = true)
        )
    }

    @Test
    fun estupefacienteDetectado_seGuardaTalCual() {
        assertEquals(
            "ESTUPEFACIENTE",
            resolverClasificacionControl(esGeneral = false, guardada = "ESTUPEFACIENTE", requiereReceta = true)
        )
    }

    @Test
    fun recetaMedicaDetectada_seGuardaTalCual() {
        assertEquals(
            "RECETA_MEDICA",
            resolverClasificacionControl(esGeneral = false, guardada = "RECETA_MEDICA", requiereReceta = true)
        )
    }

    @Test
    fun valorSucio_seLimpiaYNormaliza() {
        assertEquals(
            "ANTIBIOTICO",
            resolverClasificacionControl(esGeneral = false, guardada = "  antibiotico ", requiereReceta = true)
        )
    }

    @Test
    fun vacioConReceta_derivaControlado() {
        assertEquals(
            "CONTROLADO",
            resolverClasificacionControl(esGeneral = false, guardada = "", requiereReceta = true)
        )
    }

    @Test
    fun vacioSinReceta_derivaVentaLibre() {
        assertEquals(
            "VENTA_LIBRE",
            resolverClasificacionControl(esGeneral = false, guardada = "  ", requiereReceta = false)
        )
    }

    @Test
    fun valorDesconocido_noSeInventa_derivaPorReceta() {
        assertEquals(
            "CONTROLADO",
            resolverClasificacionControl(esGeneral = false, guardada = "INVENTO_IA", requiereReceta = true)
        )
        assertEquals(
            "VENTA_LIBRE",
            resolverClasificacionControl(esGeneral = false, guardada = "INVENTO_IA", requiereReceta = false)
        )
    }

    @Test
    fun antibioticoDetectado_obligaAPedirRecetaAunqueLaPantallaNoLaHayaMarcado() {
        assertTrue(
            requiereRecetaSegunClasificacion(
                esGeneral = false,
                requiereReceta = false,
                clasificacion = "ANTIBIOTICO"
            )
        )
    }

    @Test
    fun ventaLibre_noObligaAPedirReceta() {
        assertFalse(
            requiereRecetaSegunClasificacion(
                esGeneral = false,
                requiereReceta = false,
                clasificacion = "VENTA_LIBRE"
            )
        )
    }

    @Test
    fun productoGeneral_nuncaPideReceta() {
        assertFalse(
            requiereRecetaSegunClasificacion(
                esGeneral = true,
                requiereReceta = true,
                clasificacion = "ANTIBIOTICO"
            )
        )
    }
}
