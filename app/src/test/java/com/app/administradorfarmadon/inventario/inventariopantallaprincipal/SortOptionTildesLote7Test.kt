package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.SortOption
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Etiquetas del orden con tildes correctas (lote 7).
 *
 * Fija "Recién agregados" y "Más antiguos" tal como los ve la persona en el
 * desplegable de orden del panel de filtros.
 */
class SortOptionTildesLote7Test {

    @Test
    fun recienAgregados_llevaTilde() {
        assertEquals("Recién agregados", SortOption.FECHA_CREACION.label)
    }

    @Test
    fun masAntiguos_llevaTilde() {
        assertEquals("Más antiguos", SortOption.FECHA_ANTIGUOS.label)
    }

    @Test
    fun alfabetico_noCambia() {
        assertEquals("Nombre (A-Z)", SortOption.ALFABETICO_AZ.label)
    }
}
