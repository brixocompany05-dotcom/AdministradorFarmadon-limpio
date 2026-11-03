package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.ui.claveFilaAlerta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * Claves estables de la lista diferida de alertas (lote 7).
 *
 * Fija que cada tarjeta tenga identidad única por producto + tipo + detalle,
 * para que la lista conserve cada fila aunque lleguen muchas alertas.
 */
class ClaveFilaAlertaLote7Test {

    @Test
    fun mismosDatos_mismaClave() {
        assertEquals(
            claveFilaAlerta("p1", "STOCK_BAJO", "caja"),
            claveFilaAlerta("p1", "STOCK_BAJO", "caja")
        )
    }

    @Test
    fun distintoProducto_distintaClave() {
        assertNotEquals(
            claveFilaAlerta("p1", "STOCK_BAJO", ""),
            claveFilaAlerta("p2", "STOCK_BAJO", "")
        )
    }

    @Test
    fun distintoTipo_distintaClave() {
        assertNotEquals(
            claveFilaAlerta("p1", "STOCK_BAJO", ""),
            claveFilaAlerta("p1", "VENCIDO", "")
        )
    }

    @Test
    fun subclave_distiguePresentaciones() {
        assertNotEquals(
            claveFilaAlerta("p1", "STOCK_BAJO", ""),
            claveFilaAlerta("p1", "STOCK_BAJO", "Caja x10")
        )
    }

    @Test
    fun subclaveEnBlanco_valeComoVacia() {
        assertEquals(
            claveFilaAlerta("p1", "STOCK_BAJO", ""),
            claveFilaAlerta("p1", "STOCK_BAJO", "   ")
        )
    }
}
