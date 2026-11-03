package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guardas de la ficha de producto nuevo: cada decisión pequeña que protege el
 * guardado (no duplicar, no dejar errores pegados, no pisar avisos nuevos,
 * limpiar al terminar, mensaje honesto y salida con calma).
 */
class GuardasCrearProductoTest {

    @Test
    fun trasExitoONoGuardando_noSePermiteOtroGuardado() {
        assertFalse(GuardasCrearProducto.puedeIntentarGuardado(EstadoGuardadoProducto.GUARDANDO))
        assertFalse(GuardasCrearProducto.puedeIntentarGuardado(EstadoGuardadoProducto.EXITO))
        assertTrue(GuardasCrearProducto.puedeIntentarGuardado(EstadoGuardadoProducto.IDLE))
        assertTrue(GuardasCrearProducto.puedeIntentarGuardado(EstadoGuardadoProducto.ERROR))
    }

    @Test
    fun codigoLibre_limpiaErrorDeNombreYCodigoYRespetaLosDemas() {
        val errores = mapOf(
            "nombre" to "El código ya pertenece a otro.",
            "codigoBarras" to "Este código ya pertenece.",
            "categoria" to "Elige la categoría."
        )
        val limpios = GuardasCrearProducto.erroresTrasCodigoLibre(errores)
        assertFalse(limpios.containsKey("nombre"))
        assertFalse(limpios.containsKey("codigoBarras"))
        assertEquals("Elige la categoría.", limpios["categoria"])
    }

    @Test
    fun respuestaViejaDeCodigo_seDescartaSoloVigentePasa() {
        assertTrue(GuardasCrearProducto.esRespuestaVerificacionVigente(3, 3))
        assertFalse(GuardasCrearProducto.esRespuestaVerificacionVigente(2, 3))
        assertFalse(GuardasCrearProducto.esRespuestaVerificacionVigente(4, 3))
    }

    @Test
    fun exito_limpiaAdvertenciaDeCategoriaYCierraChecklist() {
        val base = CrearProductoUiState(
            advertenciaCategoriaPara = "Analgesicos",
            avisoCategoriaParecida = "Se parece a otra.",
            faseVerificacionActual = FaseVerificacion.GUARDANDO,
            fasesCompletadas = listOf(FaseVerificacion.FICHA)
        )
        val exito = GuardasCrearProducto.aplicarExitoGuardado(base, "nuevo-id", "Panadol")
        assertEquals(EstadoGuardadoProducto.EXITO, exito.estadoGuardado)
        assertEquals("nuevo-id", exito.productoGuardadoId)
        assertEquals("Panadol", exito.productoGuardadoNombre)
        assertNull(exito.advertenciaCategoriaPara)
        assertNull(exito.avisoCategoriaParecida)
        assertNull(exito.faseVerificacionActual)
        assertTrue(exito.fasesCompletadas.contains(FaseVerificacion.GUARDANDO))
    }



    @Test
    fun codigoDeGolpe_seDetectaPeroNombreNumericoTecleadoNo() {
        assertTrue(
            GuardasCrearProducto.esCodigoBarrasEscaneadoEnNombre(
                nombreNuevo = "7751234567890",
                nombreAnterior = ""
            )
        )
        assertFalse(
            GuardasCrearProducto.esCodigoBarrasEscaneadoEnNombre(
                nombreNuevo = "77512345",
                nombreAnterior = "7751234"
            )
        )
    }

    @Test
    fun atrasDuranteGuardado_avisaConCalmaYSoloAhi() {
        assertTrue(GuardasCrearProducto.debeAvisarGuardandoEnCurso(EstadoGuardadoProducto.GUARDANDO))
        assertFalse(GuardasCrearProducto.debeAvisarGuardandoEnCurso(EstadoGuardadoProducto.IDLE))
        assertFalse(GuardasCrearProducto.debeAvisarGuardandoEnCurso(EstadoGuardadoProducto.EXITO))
        assertFalse(GuardasCrearProducto.debeAvisarGuardandoEnCurso(EstadoGuardadoProducto.ERROR))
        val mensaje = GuardasCrearProducto.mensajeGuardandoEnCurso()
        assertTrue(mensaje.contains("momento"))
    }

    @Test
    fun escaneo_nuncaRecortaElNombreEscrito() {
        assertEquals(
            "Paracetamol 500",
            GuardasCrearProducto.nombreTrasEscaneo("Paracetamol 500", "0123456789")
        )
        assertEquals(
            "Vitamina B12",
            GuardasCrearProducto.nombreTrasEscaneo("Vitamina B12", "23456789")
        )
    }

    @Test
    fun medicamentoSinCondicionComercial_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = true,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("condicionComercial"))
    }

    @Test
    fun medicamentoConCodigoCorto_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = true,
            condicionComercial = "GENERICO",
            codigoBarras = "12",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("codigoBarras"))
    }

    @Test
    fun productoGeneralNoPideCondicionComercial() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = false,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("condicionComercial"))
    }

    @Test
    fun fichaCompletaNoTieneErroresDeFicha() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = true,
            condicionComercial = "GENERICO",
            codigoBarras = "7751234567890",
            laboratorio = "Genfar",
            registroSanitario = "EE-01234",
            cantidadContenido = "10"
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun concentracionConValor_conservaLaUnidadElegida() {
        assertEquals("500", GuardasCrearProducto.valorConcentracion("500 mg"))
        assertEquals("50 mg", GuardasCrearProducto.concentracionConValor("500 mg", "50"))
        assertEquals("500", GuardasCrearProducto.concentracionConValor("", "500"))
        assertEquals("", GuardasCrearProducto.valorConcentracion(""))
    }

    @Test
    fun medicamentoSinRegistroSanitario_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = true,
            condicionComercial = "GENERICO",
            codigoBarras = "",
            laboratorio = "Genfar",
            registroSanitario = "  ",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("registroSanitario"))
    }

    @Test
    fun medicamentoSinLaboratorio_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = true,
            condicionComercial = "GENERICO",
            codigoBarras = "",
            laboratorio = "  ",
            registroSanitario = "EE-01234",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("laboratorio"))
    }

    @Test
    fun productoGeneralNoPideLaboratorio() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = false,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "",
            registroSanitario = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("laboratorio"))
    }

    @Test
    fun laboratorioSinNombreReal_noLlegaALaNube() {
        assertFalse(GuardasCrearProducto.laboratorioEsNombreValido("A"))
        assertFalse(GuardasCrearProducto.laboratorioEsNombreValido(" .. "))
        assertTrue(GuardasCrearProducto.laboratorioEsNombreValido(" Bayer "))
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = false,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "A",
            registroSanitario = "",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("laboratorio"))
    }

    @Test
    fun contenidoDesproporcionado_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = false,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "",
            registroSanitario = "",
            cantidadContenido = "99999"
        )
        assertTrue(errores.containsKey("cantidadContenido"))
        assertTrue(GuardasCrearProducto.contenidoSuperaTope("10000.5"))
        assertFalse(GuardasCrearProducto.contenidoSuperaTope("10000"))
        assertFalse(GuardasCrearProducto.contenidoSuperaTope(""))
    }

    @Test
    fun unidadContableConDecimales_noLlegaALaNube() {
        val errores = GuardasCrearProducto.erroresDeFicha(
            esMedicamento = false,
            condicionComercial = "",
            codigoBarras = "",
            laboratorio = "",
            registroSanitario = "",
            cantidadContenido = "1.5",
            unidadMedida = "Tab"
        )
        assertTrue(errores.containsKey("cantidadContenido"))
    }

    @Test
    fun formaYEmpaqueIncompatibles_seDetectanEnErroresDeCoherencia() {
        val errores = GuardasCrearProducto.erroresDeCoherencia(
            esMedicamento = true,
            formaFarmaceutica = "TABLETA",
            unidadMedida = "Tab",
            concentracionFarmaceutica = "500 mg",
            empaque = "Tubo"
        )
        assertTrue(errores.containsKey("formaFarmaceutica"))
    }
}
