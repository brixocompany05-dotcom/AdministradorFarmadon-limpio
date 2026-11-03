package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.resolverTenantAlertasVistas
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Contrato de aislamiento de las alertas vistas (R1).
 *
 * Las alertas vistas se leen y marcan SIEMPRE con la farmacia oficial de la sesión.
 * Si la sesión no trae farmacia, no se sustituye por el id de la usuaria ni por otro
 * identificador: se devuelve null y quien llama no lee ni escribe vistos, para no
 * mezclar sedes.
 */
class TenantAlertasVistasTest {

    @Test
    fun farmaciaValida_devuelveLaMismaFarmacia() {
        assertEquals("farmacia-123", resolverTenantAlertasVistas("farmacia-123"))
    }

    @Test
    fun farmaciaEnBlanco_devuelveNull_nuncaCaeAlIdDeUsuaria() {
        assertNull(resolverTenantAlertasVistas(""))
    }

    @Test
    fun farmaciaConEspacios_devuelveNull() {
        assertNull(resolverTenantAlertasVistas("   "))
    }
}
