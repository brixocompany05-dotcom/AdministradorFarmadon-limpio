package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.esRespuestaTardiaDeSede
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Llama a la función REAL del modelo (esRespuestaTardiaDeSede), la misma que
 * usa el ViewModel para descartar respuestas de otra sede (R1: cero mezcla).
 */
class ContextoGeneracionTest {

    @Test
    fun respuestaDeLaSedeActualSePinta() {
        assertFalse(
            "Una respuesta de la generación vigente NO es tardía",
            esRespuestaTardiaDeSede(generacionCapturada = 2, generacionActual = 2)
        )
    }

    @Test
    fun respuestaLentaDeSedeAnteriorSeDescartaAlCambiarDeSucursal() {
        assertTrue(
            "La respuesta de Sede A (gen 1) llegando con la Sede B activa (gen 2) es tardía y se descarta",
            esRespuestaTardiaDeSede(generacionCapturada = 1, generacionActual = 2)
        )
    }
}
