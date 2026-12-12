package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifica que el historial de etiquetas sume solo cantidades reales y
 * mantenga separado el conteo de cada presentación.
 */
class ConteoEtiquetasTest {

    @Test
    fun `suma las etiquetas nuevas al conteo existente`() {
        val resultado = ConteoEtiquetas.sumar(
            actual = mapOf("caja" to 2, "blister" to 1),
            nuevas = mapOf("caja" to 3)
        )

        assertEquals(mapOf("caja" to 5, "blister" to 1), resultado)
    }

    @Test
    fun `ignora presentaciones vacias y cantidades en cero`() {
        val resultado = ConteoEtiquetas.sumar(
            actual = mapOf("caja" to 1),
            nuevas = mapOf("" to 9, "blister" to 0, "caja" to 2)
        )

        assertEquals(mapOf("caja" to 3), resultado)
    }

    @Test
    fun `sin etiquetas nuevas conserva el conteo intacto`() {
        val actual = mapOf("caja" to 4)

        val resultado = ConteoEtiquetas.sumar(actual, emptyMap())

        assertEquals(actual, resultado)
    }
}
