package com.app.administradorfarmadon.ventas.nuevaventa.receta.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Contrato JVM de la verificación de receta al cobrar: la clasificación del
 * formulario decide si la dispensación asienta en el Libro Oficial (DIGEMID)
 * o se registra como verificación a la vista. Regla aprobada con BRIXO.
 */
class EstadoVerificacionRecetaTest {

    private val completas = CamposFormularioReceta(
        numeroReceta = "R-001854",
        fechaReceta = "30/11/2026",
        medicoNombre = "Dra. Quiroz Ramos",
        pacienteNombre = "Juan Pérez Soto"
    )

    @Test
    fun `formulario sin nada escrito es VACIO`() {
        val estado = evaluarEstadoFormularioReceta(CamposFormularioReceta())
        assertEquals(EstadoFormularioReceta.VACIO, estado)
    }

    @Test
    fun `solo el interruptor de custodia encendido no cuenta como escrito`() {
        val estado = evaluarEstadoFormularioReceta(
            CamposFormularioReceta(esRetenida = true)
        )
        assertEquals(EstadoFormularioReceta.VACIO, estado)
    }

    @Test
    fun `claves completas asientan en el Libro`() {
        val estado = evaluarEstadoFormularioReceta(completas)
        assertEquals(EstadoFormularioReceta.COMPLETO, estado)
    }

    @Test
    fun `claves completas con extras siguen siendo COMPLETO`() {
        val estado = evaluarEstadoFormularioReceta(
            completas.copy(
                medicoColegiatura = "CMP 45821",
                pacienteDocumento = "40218376",
                observaciones = "1 tableta cada 8 horas",
                esRetenida = true
            )
        )
        assertEquals(EstadoFormularioReceta.COMPLETO, estado)
    }

    @Test
    fun `solo numero de receta escrito queda a medias`() {
        val estado = evaluarEstadoFormularioReceta(
            CamposFormularioReceta(numeroReceta = "R-001854")
        )
        assertEquals(EstadoFormularioReceta.A_MEDIAS, estado)
    }

    @Test
    fun `falta el paciente queda a medias`() {
        val estado = evaluarEstadoFormularioReceta(
            completas.copy(pacienteNombre = "")
        )
        assertEquals(EstadoFormularioReceta.A_MEDIAS, estado)
    }

    @Test
    fun `solo observaciones escritas queda a medias`() {
        val estado = evaluarEstadoFormularioReceta(
            CamposFormularioReceta(observaciones = "1 tableta cada 8 horas")
        )
        assertEquals(EstadoFormularioReceta.A_MEDIAS, estado)
    }

    @Test
    fun `paciente precargado del cliente con claves vacias queda a medias`() {
        val estado = evaluarEstadoFormularioReceta(
            CamposFormularioReceta(pacienteNombre = "Juan Pérez Soto")
        )
        assertEquals(EstadoFormularioReceta.A_MEDIAS, estado)
    }

    @Test
    fun `espacios en blanco cuentan como vacios`() {
        val estado = evaluarEstadoFormularioReceta(
            CamposFormularioReceta(numeroReceta = "   ", fechaReceta = "  ")
        )
        assertEquals(EstadoFormularioReceta.VACIO, estado)
    }

    @Test
    fun `solo precarga de pantalla sin nada tecleado es VACIO camino de un toque`() {
        val precarga = CamposFormularioReceta(
            fechaReceta = "30/11/2026",
            pacienteNombre = "Juan Pérez Soto",
            pacienteDocumento = "40218376"
        )
        val estado = evaluarEstadoFormularioReceta(precarga, precarga)
        assertEquals(EstadoFormularioReceta.VACIO, estado)
    }

    @Test
    fun `precarga mas numero tecleado queda a medias`() {
        val precarga = CamposFormularioReceta(
            fechaReceta = "30/11/2026",
            pacienteNombre = "Juan Pérez Soto"
        )
        val estado = evaluarEstadoFormularioReceta(
            precarga.copy(numeroReceta = "R-001854"),
            precarga
        )
        assertEquals(EstadoFormularioReceta.A_MEDIAS, estado)
    }

    @Test
    fun `precarga de fecha y paciente cuenta para las claves del Libro`() {
        val precarga = CamposFormularioReceta(
            fechaReceta = "30/11/2026",
            pacienteNombre = "Juan Pérez Soto"
        )
        val estado = evaluarEstadoFormularioReceta(
            precarga.copy(numeroReceta = "R-001854", medicoNombre = "Dra. Quiroz Ramos"),
            precarga
        )
        assertEquals(EstadoFormularioReceta.COMPLETO, estado)
    }

    @Test
    fun `persona borra la fecha precargada sin escribir nada es VACIO`() {
        val precarga = CamposFormularioReceta(fechaReceta = "30/11/2026")
        val estado = evaluarEstadoFormularioReceta(precarga.copy(fechaReceta = ""), precarga)
        assertEquals(EstadoFormularioReceta.VACIO, estado)
    }

    @Test
    fun `construir datos recorta espacios en todos los campos`() {
        val datos = construirDatosReceta(
            completas.copy(
                numeroReceta = "  R-001854  ",
                medicoColegiatura = " CMP 45821 ",
                observaciones = "  1 tableta cada 8 horas "
            )
        )
        assertEquals("R-001854", datos.numeroReceta)
        assertEquals("CMP 45821", datos.medicoColegiatura)
        assertEquals("1 tableta cada 8 horas", datos.observaciones)
        assertEquals("30/11/2026", datos.fechaReceta)
        assertEquals("Juan Pérez Soto", datos.pacienteNombre)
    }
}
