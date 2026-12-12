package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas del validador de la ficha farmacéutica con el contrato del dueño:
 * el medicamento nace con lo esencial (su principio activo) y los demás
 * datos clínicos son opcionales; lo que la persona escribe se valida de
 * verdad, lo que queda vacío no bloquea el alta.
 */
class ValidadorFichaFarmaceuticaTest {

    @Test
    fun `producto general sin errores`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = false,
            principioActivo = "",
            concentracion = "",
            concentracionUnidad = "",
            condicionComercial = "",
            registroSanitario = "RS-12345"
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `medicamento completo sin errores`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            condicionComercial = "GENERICO",
            registroSanitario = "N-12345"
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `medicamento minimo con solo principio activo pasa`() {
        // La ficha de mostrador no es un trámite de 7 campos: sin dosis,
        // laboratorio ni registro también nace; se completan cuando la
        // persona los tenga a mano.
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "",
            concentracionUnidad = "",
            condicionComercial = "",
            registroSanitario = ""
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `medicamento con principio activo vacio retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "",
            concentracion = "500",
            concentracionUnidad = "mg",
            condicionComercial = "GENERICO",
            registroSanitario = "N-12345"
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.PRINCIPIO_ACTIVO, errores.first().campo)
    }

    @Test
    fun `medicamento con concentracion invalida retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "0",
            concentracionUnidad = "mg",
            condicionComercial = "GENERICO",
            registroSanitario = "N-12345"
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.CONCENTRACION, errores.first().campo)
    }

    @Test
    fun `medicamento con concentracion sin unidad retorna error`() {
        // Si la persona escribió una dosis, va completa: el valor solo no alcanza.
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "",
            condicionComercial = "",
            registroSanitario = ""
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.CONCENTRACION, errores.first().campo)
    }

    @Test
    fun `dosis con la unidad ya escrita en el valor pasa`() {
        // Fichas legadas y copias entre sedes: la concentración llega como
        // «500 mg» en un solo campo y la unidad vacía. Se separa la pareja
        // y se valida eso, sin rechazar una dosis legible y real.
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Vitamina C",
            concentracion = "500 mg",
            concentracionUnidad = "",
            condicionComercial = "",
            registroSanitario = ""
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `condicion comercial escrita y desconocida retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "",
            concentracionUnidad = "",
            condicionComercial = "BANANA",
            registroSanitario = ""
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.CONDICION_COMERCIAL, errores.first().campo)
    }

    @Test
    fun `registro sanitario excediendo 60 caracteres retorna error`() {
        val registroLargo = "A".repeat(61)
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "",
            concentracionUnidad = "",
            condicionComercial = "",
            registroSanitario = registroLargo
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.REGISTRO_SANITARIO, errores.first().campo)
    }

    @Test
    fun `medicamento con varios principios activos validos pasa`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Amoxicilina",
            concentracion = "875",
            concentracionUnidad = "mg",
            condicionComercial = "",
            registroSanitario = "",
            principiosAdicionales = listOf(
                PrincipioActivoProducto(nombre = "Ácido Clavulánico", concentracion = "125 mg")
            )
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `principio adicional con dosis sin unidad retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Amoxicilina",
            concentracion = "875",
            concentracionUnidad = "mg",
            condicionComercial = "",
            registroSanitario = "",
            principiosAdicionales = listOf(
                PrincipioActivoProducto(nombre = "Ácido Clavulánico", concentracion = "125")
            )
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.PRINCIPIOS_ADICIONALES, errores.first().campo)
    }

    @Test
    fun `principio adicional repetido retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            condicionComercial = "",
            registroSanitario = "",
            principiosAdicionales = listOf(
                PrincipioActivoProducto(nombre = "Paracetamol", concentracion = "250 mg")
            )
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.PRINCIPIOS_ADICIONALES, errores.first().campo)
    }
}
