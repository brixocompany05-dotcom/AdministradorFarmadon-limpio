package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Unidad base de la ficha: dueña única de la decisión.
 *
 * Crear y editar producto deben guardar el mismo significado de `unidadBase`:
 * ml para líquidos, g para pesos y la propia unidad para lo que se cuenta.
 */
class PerfilUnidadesUnidadBaseTest {

    @Test
    fun `liquidos usan mililitros`() {
        assertEquals("ml", PerfilUnidades.unidadBaseDe("L"))
        assertEquals("ml", PerfilUnidades.unidadBaseDe("ml"))
        assertEquals("ml", PerfilUnidades.unidadBaseDe("cc"))
    }

    @Test
    fun `pesos usan gramos`() {
        assertEquals("g", PerfilUnidades.unidadBaseDe("mg"))
        assertEquals("g", PerfilUnidades.unidadBaseDe("kg"))
        assertEquals("g", PerfilUnidades.unidadBaseDe("mcg"))
    }

    @Test
    fun `conteo conserva su propia unidad`() {
        assertEquals("Tab", PerfilUnidades.unidadBaseDe("Tab"))
        assertEquals("Und", PerfilUnidades.unidadBaseDe("Und"))
        assertEquals("Dosis", PerfilUnidades.unidadBaseDe("Dosis"))
    }

    @Test
    fun `sin unidad hereda el envase`() {
        assertEquals("Caja", PerfilUnidades.unidadBaseDe("", "Caja"))
        assertEquals("", PerfilUnidades.unidadBaseDe("", ""))
    }
}
