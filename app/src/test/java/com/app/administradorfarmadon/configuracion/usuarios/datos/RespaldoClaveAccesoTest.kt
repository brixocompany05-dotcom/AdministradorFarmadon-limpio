package com.app.administradorfarmadon.configuracion.usuarios.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias del contrato aislado [ContratosUsuarioPadre.mapaRespaldoAccesoBrixo].
 *
 * Verifica que:
 * 1. La contraseña inicial en crudo SOLO viva en el mapa de respaldo para BrixoPanel (`accesos_brixo`).
 * 2. La ficha compartida (`usuarios` e índice global) nunca contenga la contraseña legible.
 */
class RespaldoClaveAccesoTest {

    @Test
    fun `respaldo para BRIXO conserva la clave inicial con email normalizado`() {
        val mapa = ContratosUsuarioPadre.mapaRespaldoAccesoBrixo(
            uid = "uid_emp_1",
            farmaciaId = "farm_abc",
            email = "  Cajera@Botica.COM ",
            nombre = "  Ana López  ",
            rolNombre = "Cajero",
            claveAcceso = "Botica2026!",
            actorUid = "uid_admin"
        )

        assertEquals("uid_emp_1", mapa["uid"])
        assertEquals("farm_abc", mapa["farmaciaId"])
        assertEquals("cajera@botica.com", mapa["email"])
        assertEquals("Ana López", mapa["nombre"])
        assertEquals("Cajero", mapa["rolNombre"])
        assertEquals("Botica2026!", mapa["claveAcceso"])
        assertEquals("uid_admin", mapa["creadoPor"])
        assertTrue(mapa.containsKey("creadoEl"))
    }

    @Test
    fun `fichas visibles dentro de la farmacia no incluyen claveAcceso`() {
        val tenant = ContratosUsuarioPadre.mapaSubcoleccionTenant(
            clienteId = "farm_abc",
            nombre = "Ana López",
            dni = "12345678",
            telefono = "999888777",
            email = "cajera@botica.com",
            rolId = "cajero",
            rolNombre = "Cajero",
            sucursalId = "principal",
            sucursalNombre = "Sede Principal",
            acceso = true,
            permisosModulos = mapOf("pos" to true),
            esCreacion = true,
            actorUid = "uid_admin"
        )
        val global = ContratosUsuarioPadre.mapaIndiceGlobal(
            clienteId = "farm_abc",
            nombre = "Ana López",
            dni = "12345678",
            telefono = "999888777",
            email = "cajera@botica.com",
            rolId = "cajero",
            rolNombre = "Cajero",
            sucursalId = "principal",
            sucursalNombre = "Sede Principal",
            acceso = true,
            permisosModulos = mapOf("pos" to true),
            esCreacion = true,
            actorUid = "uid_admin"
        )

        assertFalse(tenant.containsKey("claveAcceso"))
        assertFalse(tenant.containsKey("password"))
        assertFalse(global.containsKey("claveAcceso"))
        assertFalse(global.containsKey("password"))
    }
}
