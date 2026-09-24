package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EtiquetaEscPosBuilder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Longitud apta para el lector: la etiqueta jamás sale con un código más corto
 * que el lector no lee de forma confiable, ni más largo que sale cortado.
 * Cortar en silencio sería peor: imprimiría un código que NO es el guardado.
 */
class LongitudCodigoTest {

    @Test
    fun longitudMinimaYMaximaAptas() {
        assertNull(CodigoBarraHelper.problemaDeLongitud("7501"))
        assertNull(CodigoBarraHelper.problemaDeLongitud("FMD-123456"))
        assertNull(CodigoBarraHelper.problemaDeLongitud("7501234567890"))
        assertNull(CodigoBarraHelper.problemaDeLongitud("ABCDEFGHIJKLMNOPQRST"))
    }

    @Test
    fun codigoMuyCortoSeRechaza() {
        val problema = CodigoBarraHelper.problemaDeLongitud("AB")
        assertTrue(problema!!.contains("al menos 4"))
    }

    @Test
    fun codigoMuyLargoSeRechaza() {
        val problema = CodigoBarraHelper.problemaDeLongitud("75012345678901234567890")
        assertTrue(problema!!.contains("máximo de 20"))
    }

    @Test
    fun etiquetaConCodigoAptoSeConstruye() {
        val bytes = EtiquetaEscPosBuilder.construir(
            EtiquetaEscPosBuilder.Etiqueta(titulo = "Paracetamol 500mg", codigo = "FMD-123456", precioVenta = 10.0)
        )
        assertTrue(bytes.isNotEmpty())
    }

    @Test
    fun etiquetaConCodigoCortoNoSeConstruye() {
        val error = runCatching {
            EtiquetaEscPosBuilder.construir(
                EtiquetaEscPosBuilder.Etiqueta(titulo = "Paracetamol", codigo = "AB", precioVenta = 10.0)
            )
        }.exceptionOrNull()
        assertTrue("Debe rechazar un código de 2 caracteres", error != null)
        assertTrue(error!!.message!!.contains("al menos 4"))
    }

    @Test
    fun etiquetaConCodigoLargoNoSeConstruye() {
        val error = runCatching {
            EtiquetaEscPosBuilder.construir(
                EtiquetaEscPosBuilder.Etiqueta(
                    titulo = "Paracetamol",
                    codigo = "FMD-123456-B10-EXTRA-LARGO",
                    precioVenta = 10.0
                )
            )
        }.exceptionOrNull()
        assertTrue("Debe rechazar un código de 26 caracteres", error != null)
        assertTrue(error!!.message!!.contains("máximo de 20"))
    }

    @Test
    fun derivadoEnElLimiteAptoSeConstruye() {
        val derivado = "FMD-123456-B10"
        assertEquals(14, derivado.length)
        assertNull(CodigoBarraHelper.problemaDeLongitud(derivado))
        val bytes = EtiquetaEscPosBuilder.construir(
            EtiquetaEscPosBuilder.Etiqueta(titulo = "Paracetamol (Blíster x10)", codigo = derivado, precioVenta = 18.0)
        )
        assertTrue(bytes.isNotEmpty())
    }
}
