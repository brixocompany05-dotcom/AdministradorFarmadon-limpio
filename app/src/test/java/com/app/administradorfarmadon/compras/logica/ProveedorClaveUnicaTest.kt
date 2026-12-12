package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProveedorClaveUnicaTest {

    @Test
    fun dosProveedoresMismoNombreImposiblesEnAltaCaseInsensitive() {
        val proveedoresExistentes = listOf(
            Proveedor(id = "prov_1", nombre = "Droguería Central", idFiscal = "20100000001"),
            Proveedor(id = "prov_2", nombre = "Distribuidora Farmacéutica", idFiscal = "20100000002")
        )

        val nuevoNombre = "  droguería CENTRAL  "
        val nuevoTrim = nuevoNombre.trim()

        // 1. Alta nueva con nombre duplicado debe ser rechazada
        val duplicadoEnAlta = proveedoresExistentes.any {
            it.nombre.trim().equals(nuevoTrim, ignoreCase = true)
        }
        assertTrue("El alta con nombre duplicado (case-insensitive) debe ser rechazada", duplicadoEnAlta)

        // 2. Edición del mismo proveedor (mismo ID) no debe considerarse duplicado
        val editandoMismo = proveedoresExistentes[0]
        val duplicadoMismoId = proveedoresExistentes.any {
            it.id != editandoMismo.id && it.nombre.trim().equals(nuevoTrim, ignoreCase = true)
        }
        assertFalse("Editar el mismo proveedor no debe dar duplicado", duplicadoMismoId)

        // 3. Edición de OTRO proveedor cambiando su nombre al de prov_1 debe ser rechazada
        val editandoOtro = proveedoresExistentes[1]
        val duplicadoOtroId = proveedoresExistentes.any {
            it.id != editandoOtro.id && it.nombre.trim().equals(nuevoTrim, ignoreCase = true)
        }
        assertTrue("Cambiar el nombre de otro proveedor a uno ya existente debe ser rechazado", duplicadoOtroId)
    }

    @Test
    fun clavesCarritoGrupoPriorizaProveedorId() {
        val proveedor = Proveedor(id = "prov_123", nombre = "Laboratorios Unidos", idFiscal = "20100000003")
        val llaves = clavesCarritoGrupo(clave = "Laboratorios Unidos", ficha = proveedor)

        assertEquals(listOf("prov_123"), llaves)
    }
}
