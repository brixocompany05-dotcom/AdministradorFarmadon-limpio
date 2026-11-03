package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion

import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regla única de códigos de etiqueta: NUNCA dos presentaciones con el mismo código
 * de barras. Un código repetido hace que la pistola cobre siempre la primera
 * presentación que lo tenga, aunque la etiqueta del estante diga otro precio.
 */
class CodigoEtiquetaReglaTest {

    private fun pres(
        id: String,
        nombre: String,
        cantidad: Int,
        codigo: String = ""
    ) = PresentacionProducto(
        presentacionId = id,
        nombre = nombre,
        empaque = "Caja",
        cantidad = cantidad.toDouble(),
        unidadMedida = "unidad",
        precioventa = 10.0,
        codigoBarras = codigo
    )

    @Test
    fun dosPresentacionesMismaCantidadSinCodigoPropioSeBloquean() {
        val presentaciones = listOf(pres("a", "Blister x10", 10), pres("b", "Caja x10", 10))
        val conflicto = CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones)
        assertNotNull("El mismo código final debe bloquearse", conflicto)
        assertTrue(
            "El mensaje debe decir el código repetido",
            conflicto!!.contains("750123-B10")
        )
    }

    @Test
    fun cantidadesDistintasProducenCodigosDistintos() {
        val presentaciones = listOf(pres("a", "Unidad", 1), pres("b", "Caja x10", 10))
        assertNull(CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones))
        assertEquals(
            listOf("750123-U1", "750123-B10"),
            CodigoEtiquetaRegla.codigosFinales("750123", presentaciones).map { it.codigo }
        )
    }

    @Test
    fun dosPresentacionesConElMismoCodigoPropioSeBloquean() {
        val presentaciones = listOf(
            pres("a", "Blister", 10, "750999"),
            pres("b", "Caja", 20, "750999")
        )
        assertNotNull(CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones))
    }

    @Test
    fun codigosPropiosDistintosNoSeBloquean() {
        val presentaciones = listOf(
            pres("a", "Blister", 10, "750001"),
            pres("b", "Caja", 20, "750002")
        )
        assertNull(CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones))
    }

    @Test
    fun sinCodigoDeProductoNoSeImprime() {
        val presentaciones = listOf(pres("a", "Unidad", 1), pres("b", "Caja x10", 10))
        assertNotNull(
            "Imprimir sin código real debe bloquearse",
            CodigoEtiquetaRegla.conflictoDeUnicidad("", presentaciones, exigirCodigo = true)
        )
        assertNull(
            "Al guardar no se exige código: el guardado asigna uno propio",
            CodigoEtiquetaRegla.conflictoDeUnicidad("", presentaciones, exigirCodigo = false)
        )
    }

    @Test
    fun unaSolaPresentacionUsaElCodigoDelProducto() {
        val presentaciones = listOf(pres("a", "Unidad", 1))
        assertNull(CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones))
        assertEquals("750123", CodigoEtiquetaRegla.codigoFinal("750123", presentaciones, presentaciones[0]))
    }

    @Test
    fun loteConDosPresentacionesDistintasYMismoCodigoSeBloquea() {
        val lote = listOf(
            CodigoEtiquetaRegla.CodigoDePresentacion("750123-B10", "Blister x10"),
            CodigoEtiquetaRegla.CodigoDePresentacion("750123-B10", "Caja x10")
        )
        assertNotNull(CodigoEtiquetaRegla.conflictoDeCodigos(lote))
    }

    @Test
    fun copiasDeLaMismaEtiquetaNoSonColision() {
        val lote = List(5) {
            CodigoEtiquetaRegla.CodigoDePresentacion("750123-B10", "Paracetamol (Caja x10)")
        }
        assertNull(CodigoEtiquetaRegla.conflictoDeCodigos(lote))
    }

    @Test
    fun codigoFinalDemasiadoLargoSeBloquea() {
        val base = "7501234567890ABCDE"
        val presentaciones = listOf(
            pres("a", "Blister", 10, "7501234567890ABCDE0001"),
            pres("b", "Caja", 20, "7501234567890ABCDE0002")
        )
        val conflicto = CodigoEtiquetaRegla.conflictoDeUnicidad(base, presentaciones)
        assertNotNull("Un código de 22 caracteres no es legible y debe bloquearse", conflicto)
        assertTrue(
            "El mensaje debe explicar la longitud apta",
            conflicto!!.contains("máximo")
        )
    }

    @Test
    fun longitudAptaNoSeBloquea() {
        val presentaciones = listOf(pres("a", "Blister", 10, "7501234567890"), pres("b", "Caja", 20, "7501234567899"))
        assertNull(CodigoEtiquetaRegla.conflictoDeUnicidad("750123", presentaciones))
    }
}
