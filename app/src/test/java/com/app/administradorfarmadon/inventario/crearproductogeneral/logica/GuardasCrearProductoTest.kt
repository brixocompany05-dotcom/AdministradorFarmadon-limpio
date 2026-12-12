package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.compartido.logica.GuardasFichaProducto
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
        val limpios = GuardasFichaProducto.erroresTrasCodigoLibre(errores)
        assertFalse(limpios.containsKey("nombre"))
        assertFalse(limpios.containsKey("codigoBarras"))
        assertEquals("Elige la categoría.", limpios["categoria"])
    }

    @Test
    fun respuestaViejaDeCodigo_seDescartaSoloVigentePasa() {
        assertTrue(GuardasFichaProducto.esRespuestaVerificacionVigente(3, 3))
        assertFalse(GuardasFichaProducto.esRespuestaVerificacionVigente(2, 3))
        assertFalse(GuardasFichaProducto.esRespuestaVerificacionVigente(4, 3))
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
            GuardasFichaProducto.esCodigoBarrasEscaneadoEnNombre(
                nombreNuevo = "7751234567890",
                nombreAnterior = ""
            )
        )
        assertFalse(
            GuardasFichaProducto.esCodigoBarrasEscaneadoEnNombre(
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
            GuardasFichaProducto.nombreTrasEscaneo("Paracetamol 500", "0123456789")
        )
        assertEquals(
            "Vitamina B12",
            GuardasFichaProducto.nombreTrasEscaneo("Vitamina B12", "23456789")
        )
    }

    @Test
    fun medicamentoSinCondicionComercial_permiteGuardar() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "Genfar",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("condicionComercial"))
    }

    @Test
    fun medicamentoConCodigoCorto_noLlegaALaNube() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "Genfar",
            codigoBarras = "12",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("codigoBarras"))
    }

    @Test
    fun productoGeneralNoPideCondicionComercial() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "Genfar",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("condicionComercial"))
    }

    @Test
    fun fichaCompletaNoTieneErroresDeFicha() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "Genfar",
            codigoBarras = "7751234567890",
            cantidadContenido = "10"
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun concentracionConValor_conservaLaUnidadElegida() {
        assertEquals("500", GuardasFichaProducto.valorConcentracion("500 mg"))
        assertEquals("50 mg", GuardasFichaProducto.concentracionConValor("500 mg", "50"))
        assertEquals("500", GuardasFichaProducto.concentracionConValor("", "500"))
        assertEquals("", GuardasFichaProducto.valorConcentracion(""))
    }

    @Test
    fun medicamentoSinRegistroSanitario_permiteGuardar() {
        // El registro sanitario se completa cuando la persona lo tiene a mano:
        // su ausencia no bloquea el alta del medicamento.
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "Genfar",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("registroSanitario"))
    }

    @Test
    fun medicamentoSinLaboratorio_permiteGuardar() {
        // El laboratorio es opcional: la ficha nace sin él y se elige del
        // catálogo cuando la persona lo tenga.
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "  ",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("laboratorio"))
    }

    @Test
    fun productoGeneralNoPideLaboratorio() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertFalse(errores.containsKey("laboratorio"))
    }

    @Test
    fun laboratorioSinNombreReal_noLlegaALaNube() {
        assertFalse(GuardasFichaProducto.laboratorioEsNombreValido("A"))
        assertFalse(GuardasFichaProducto.laboratorioEsNombreValido(" .. "))
        assertTrue(GuardasFichaProducto.laboratorioEsNombreValido(" Bayer "))
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "A",
            codigoBarras = "",
            cantidadContenido = "10"
        )
        assertTrue(errores.containsKey("laboratorio"))
    }

    @Test
    fun contenidoDesproporcionado_noLlegaALaNube() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "",
            codigoBarras = "",
            cantidadContenido = "99999"
        )
        assertTrue(errores.containsKey("cantidadContenido"))
        assertTrue(GuardasFichaProducto.contenidoSuperaTope("10000.5"))
        assertFalse(GuardasFichaProducto.contenidoSuperaTope("10000"))
        assertFalse(GuardasFichaProducto.contenidoSuperaTope(""))
    }

    @Test
    fun unidadContableConDecimales_noLlegaALaNube() {
        val errores = GuardasFichaProducto.erroresDeFicha(
            laboratorio = "",
            codigoBarras = "",
            cantidadContenido = "1.5",
            unidadMedida = "Tab"
        )
        assertTrue(errores.containsKey("cantidadContenido"))
    }

    @Test
    fun formaYEmpaqueIncompatibles_seDetectanEnErroresDeCoherencia() {
        val errores = GuardasFichaProducto.erroresDeCoherencia(
            esMedicamento = true,
            formaFarmaceutica = "TABLETA",
            unidadMedida = "Tab",
            concentracionFarmaceutica = "500 mg",
            empaque = "Tubo"
        )
        assertTrue(errores.containsKey("formaFarmaceutica"))
    }
}
