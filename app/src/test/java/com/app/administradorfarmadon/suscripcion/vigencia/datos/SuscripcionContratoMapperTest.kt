package com.app.administradorfarmadon.suscripcion.vigencia.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato panel-app del documento de suscripción.
 *
 * El mapa de cada prueba copia la FORMA que escribe BrixoPanel al dar el alta.
 * Si el panel renombra una llave y este lado no se entera, el menú sale vacío
 * (incidencia grave post-aprobación): estas pruebas gritan antes que el cliente.
 */
class SuscripcionContratoMapperTest {

    /** Forma exacta del alta: llaves congeladas que escribe BrixoPanel. */
    private fun mapaAlta(): Map<String, Any?> = mapOf(
        "planId" to "plan_multisede",
        "planNombre" to "Plan Multi-Sede",
        "estado" to "activa",
        "maxSucursalesAlContratar" to 3L,
        "planHerramientasContratadas" to listOf("ventas", "inventario"),
        "precioAlContratar" to 149.0,
        "fechaInicio" to 1760313600000L,
        "fechaFin" to 1762992000000L,
        "pagosRealizados" to 1L
    )

    @Test
    fun mapear_altaPanel_menuRecibeHerramientasCongeladas() {
        val contrato = SuscripcionContratoMapper.mapear(mapaAlta())
        assertEquals(setOf("ventas", "inventario"), contrato.features)
        assertTrue(contrato.planPermiteMultiSede)
        assertEquals("activa", contrato.etiquetaEstado)
        assertEquals(1762992000000L, contrato.fechaFinObj)
        assertTrue(contrato.tieneDocumento)
    }

    @Test
    fun mapear_sinLlaveHerramientas_menuVacioHonesto() {
        val contrato = SuscripcionContratoMapper.mapear(
            mapaAlta() - "planHerramientasContratadas"
        )
        assertTrue(contrato.features.isEmpty())
        assertTrue(contrato.planPermiteMultiSede)
    }

    @Test
    fun mapear_llaveViejaFeatures_noSeLee() {
        // La vieja "features" no la escribe nadie: si solo existe ella, el menú
        // sale vacío a propósito (falla visible, no invento). Si el dueño ordena
        // aceptarla de nuevo, esta prueba se actualiza con la decisión.
        val contrato = SuscripcionContratoMapper.mapear(
            mapOf(
                "estado" to "activa",
                "features" to listOf("ventas"),
                "fechaFin" to 1762992000000L
            )
        )
        assertTrue(contrato.features.isEmpty())
    }

    @Test
    fun mapear_estadoSeNormalizaAMinusculas() {
        val contrato = SuscripcionContratoMapper.mapear(
            mapaAlta() + ("estado" to "ACTIVA")
        )
        assertEquals("activa", contrato.etiquetaEstado)
    }

    @Test
    fun mapear_topePrefiereAlContratar() {
        val contrato = SuscripcionContratoMapper.mapear(
            mapaAlta() + mapOf(
                "maxSucursalesAlContratar" to 1L,
                "maxSucursales" to 5L
            )
        )
        assertFalse(contrato.planPermiteMultiSede)
    }

    @Test
    fun mapear_fechaFinAceptaVarianteLegada() {
        val contrato = SuscripcionContratoMapper.mapear(
            (mapaAlta() - "fechaFin") + ("fechaVencimiento" to 1762992000000L)
        )
        assertEquals(1762992000000L, contrato.fechaFinObj)
    }
}
