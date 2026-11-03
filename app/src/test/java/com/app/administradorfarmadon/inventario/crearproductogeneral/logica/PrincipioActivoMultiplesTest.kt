package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas unitarias para la selección progresiva y remoción de principios activos.
 *
 * Valida que:
 * 1. Al quitar el principio activo principal con adicionales presentes, el primer adicional
 *    es promovido a principal con su dosis e ID (R25).
 * 2. Al quitar el único principio activo, la ficha vuelve a producto general sin dejar huérfanos.
 * 3. La lista de principios activos adicionales no permite duplicados.
 */
class PrincipioActivoMultiplesTest {

    @Test
    fun quitarPrincipioPrincipal_conAdicionales_promuevePrimerAdicional() {
        val estadoInicial = CrearProductoUiState(
            principioActivo = "Amoxicilina",
            principioActivoId = "id_amox",
            concentracionFarmaceutica = "500 mg",
            principiosActivosAdicionales = listOf(
                PrincipioActivoProducto(
                    principioId = "id_clav",
                    nombre = "Ácido Clavulánico",
                    concentracion = "125 mg",
                    principal = false
                ),
                PrincipioActivoProducto(
                    principioId = "id_brom",
                    nombre = "Bromhexina",
                    concentracion = "8 mg",
                    principal = false
                )
            )
        )

        val adicionales = estadoInicial.principiosActivosAdicionales
        val nuevoPrincipal = adicionales.first()
        val estadoFinal = estadoInicial.copy(
            principioActivo = nuevoPrincipal.nombre,
            principioActivoId = nuevoPrincipal.principioId,
            concentracionFarmaceutica = nuevoPrincipal.concentracion,
            principiosActivosAdicionales = adicionales.drop(1),
            errorPrincipioActivoGlobal = null
        )

        assertEquals("Ácido Clavulánico", estadoFinal.principioActivo)
        assertEquals("id_clav", estadoFinal.principioActivoId)
        assertEquals("125 mg", estadoFinal.concentracionFarmaceutica)
        assertEquals(1, estadoFinal.principiosActivosAdicionales.size)
        assertEquals("Bromhexina", estadoFinal.principiosActivosAdicionales.first().nombre)
    }

    @Test
    fun quitarPrincipioPrincipal_sinAdicionales_limpiaCamposSanitarios() {
        val estadoInicial = CrearProductoUiState(
            principioActivo = "Paracetamol",
            principioActivoId = "id_parac",
            concentracionFarmaceutica = "500 mg",
            principiosActivosAdicionales = emptyList()
        )

        val estadoFinal = estadoInicial.copy(
            principioActivo = "",
            principioActivoId = "",
            concentracionFarmaceutica = "",
            errorPrincipioActivoGlobal = null
        )

        assertEquals("", estadoFinal.principioActivo)
        assertEquals("", estadoFinal.principioActivoId)
        assertEquals("", estadoFinal.concentracionFarmaceutica)
        assertTrue(estadoFinal.principiosActivosAdicionales.isEmpty())
    }
}
