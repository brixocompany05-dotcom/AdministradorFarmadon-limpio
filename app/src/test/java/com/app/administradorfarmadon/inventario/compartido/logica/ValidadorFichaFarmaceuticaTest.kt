package com.app.administradorfarmadon.inventario.compartido.logica

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ValidadorFichaFarmaceuticaTest {

    @Test
    fun `producto general sin errores`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = false,
            principioActivo = "",
            concentracion = "",
            concentracionUnidad = "",
            formaFarmaceutica = "",
            condicionComercial = "",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "RS-12345",
            laboratorio = ""
        )
        assertTrue(errores.isEmpty())
    }

    @Test
    fun `medicamento valido sin errores`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "TABLETA",
            condicionComercial = "GENERICO",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "N-12345",
            laboratorio = "Genfar"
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
            formaFarmaceutica = "TABLETA",
            condicionComercial = "GENERICO",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "N-12345",
            laboratorio = "Genfar"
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
            formaFarmaceutica = "TABLETA",
            condicionComercial = "GENERICO",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "N-12345",
            laboratorio = "Genfar"
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.CONCENTRACION, errores.first().campo)
    }

    @Test
    fun `medicamento con forma farmaceutica vacia retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "",
            condicionComercial = "GENERICO",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "N-12345",
            laboratorio = "Genfar"
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.FORMA_FARMACEUTICA, errores.first().campo)
    }

    @Test
    fun `medicamento con condicion comercial vacia retorna error`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "TABLETA",
            condicionComercial = "",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "N-12345",
            laboratorio = "Genfar"
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.CONDICION_COMERCIAL, errores.first().campo)
    }

    @Test
    fun `medicamento sin registro sanitario ni laboratorio retorna ambos errores`() {
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = true,
            principioActivo = "Paracetamol",
            concentracion = "500",
            concentracionUnidad = "mg",
            formaFarmaceutica = "TABLETA",
            condicionComercial = "GENERICO",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = "",
            laboratorio = ""
        )
        assertEquals(
            setOf(CampoFichaFarmaceutica.REGISTRO_SANITARIO, CampoFichaFarmaceutica.LABORATORIO),
            errores.map { it.campo }.toSet()
        )
    }

    @Test
    fun `registro sanitario excediendo 60 caracteres retorna error`() {
        val registroLargo = "A".repeat(61)
        val errores = ValidadorFichaFarmaceutica.validar(
            esMedicamento = false,
            principioActivo = "",
            concentracion = "",
            concentracionUnidad = "",
            formaFarmaceutica = "",
            condicionComercial = "",
            clasificacionControl = "VENTA_LIBRE",
            registroSanitario = registroLargo,
            laboratorio = ""
        )
        assertEquals(1, errores.size)
        assertEquals(CampoFichaFarmaceutica.REGISTRO_SANITARIO, errores.first().campo)
    }
}
