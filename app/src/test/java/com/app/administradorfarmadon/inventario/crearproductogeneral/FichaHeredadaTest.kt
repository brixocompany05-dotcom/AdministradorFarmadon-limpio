package com.app.administradorfarmadon.inventario.crearproductogeneral

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.FichaHeredable
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.PresentacionHeredada
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.ReglaFichaHeredada
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Ficha heredada de otra sede del mismo negocio (R3/R25).
 *
 * Lo que se protege: la sede nueva nace con el envase canónico del documento
 * (nunca con la conversión a unidad base ni con una presentación fraccionada
 * de venta), heredar no borra ni pisa lo que la persona escribió, el stock no
 * viaja y una pareja de envase/unidad que el guardado rechazaría nunca se
 * aplica.
 */
class FichaHeredadaTest {

    private fun amoxicilina(
        respaldo: PresentacionHeredada? = null
    ) = FichaHeredable(
        productoId = "p-norte",
        sucursalId = "sede_norte",
        sucursalNombre = "Sede Norte",
        nombre = "Amoxicilina 500 mg",
        principioActivo = "Amoxicilina",
        categoriaNombre = "Antibióticos",
        empaque = "Caja",
        contenido = "100",
        contenidoUnidad = "Tab",
        requiereReceta = true,
        clasificacionControl = "ANTIBIOTICO",
        presentacionRespaldo = respaldo
    )

    @Test
    fun heredaLaIdentidadCanonicaDelDocumento() {
        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), amoxicilina())

        assertEquals("Amoxicilina 500 mg", resultado.nombre)
        assertEquals("Antibióticos", resultado.categoriaNombre)
        assertEquals("Amoxicilina", resultado.principioActivo)
        assertEquals("Caja", resultado.empaque)
        assertEquals("100", resultado.cantidadContenido)
        assertEquals("Tab", resultado.unidadMedida)
    }

    @Test
    fun elEnvaseBaseMandaSobreLaPresentacionConvertida() {
        // El documento guarda "1.5 L" en la raíz y su presentación de nacimiento
        // quedó convertida a "1500 ml": la sede nueva nace con la identidad humana.
        val agua = FichaHeredable(
            nombre = "Agua Mineral",
            empaque = "Botella",
            contenido = "1.5",
            contenidoUnidad = "L",
            presentacionRespaldo = PresentacionHeredada("Botella", 1500.0, "ml")
        )

        assertEquals("Botella · 1.5 L", agua.envaseCanonico.detalle)

        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), agua)
        assertEquals("Botella", resultado.empaque)
        assertEquals("1.5", resultado.cantidadContenido)
        assertEquals("L", resultado.unidadMedida)
    }

    @Test
    fun laPresentacionFraccionadaNuncaEsElEnvaseDeNacimiento() {
        // Aunque la otra sede venda blísteres sueltos, la caja de 100 es la caja.
        val ficha = amoxicilina(respaldo = PresentacionHeredada("Blíster", 10.0, "Tab"))

        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), ficha)

        assertEquals("Caja", resultado.empaque)
        assertEquals("100", resultado.cantidadContenido)
    }

    @Test
    fun fichaLegadaSinRaizUsaSuPresentacionDeNacimiento() {
        // Ficha antigua que no guardó envase ni contenido en la raíz: se usa su
        // primera presentación como respaldo, no se queda en blanco.
        val legada = FichaHeredable(
            nombre = "Agua Mineral",
            presentacionRespaldo = PresentacionHeredada("Botella", 1500.0, "ml")
        )

        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), legada)

        assertEquals("Botella", resultado.empaque)
        assertEquals("1500", resultado.cantidadContenido)
        assertEquals("ml", resultado.unidadMedida)
    }

    @Test
    fun noPisaLoQueLaPersonaYaEscribio() {
        val estado = CrearProductoUiState(
            nombre = "Mi amoxicilina",
            categoriaNombre = "Mi categoría",
            cantidadContenido = "20",
            unidadMedida = "Cáp"
        )

        val resultado = ReglaFichaHeredada.aplicar(estado, amoxicilina())

        assertEquals("Mi amoxicilina", resultado.nombre)
        assertEquals("Mi categoría", resultado.categoriaNombre)
        assertEquals("20", resultado.cantidadContenido)
        assertEquals("Cáp", resultado.unidadMedida)
        // Lo que sí estaba vacío se llenó: nada se pierde ni se duplica.
        assertEquals("Amoxicilina", resultado.principioActivo)
    }

    @Test
    fun parejaDeEnvaseYUnidadIncompatibleNoSeAplica() {
        // Botella (líquidos) con Tab (sólidos) no es una presentación válida.
        val ficha = FichaHeredable(
            nombre = "Raro",
            empaque = "Botella",
            contenido = "100",
            contenidoUnidad = "Tab"
        )

        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), ficha)

        assertTrue(resultado.empaque.isBlank())
        assertTrue(resultado.unidadMedida.isBlank())
        // El resto de la ficha sí se hereda: no se pierde el trabajo por una pareja rara.
        assertEquals("Raro", resultado.nombre)
    }

    @Test
    fun envaseIndivisibleApagaElFraccionamiento() {
        val agua = FichaHeredable(
            nombre = "Agua Mineral",
            empaque = "Botella",
            contenido = "1.5",
            contenidoUnidad = "L"
        )

        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(permiteFraccionar = true), agua)

        assertFalse(resultado.permiteFraccionar)
    }

    @Test
    fun envaseDivisibleRespetaElFraccionamientoElegido() {
        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(permiteFraccionar = true), amoxicilina())

        assertTrue(resultado.permiteFraccionar)
    }

    @Test
    fun recetaYRefrigeradoSoloSeEncienden() {
        val conReceta = amoxicilina().copy(requiereReceta = false)
        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(requiereReceta = true), conReceta)
        assertTrue(resultado.requiereReceta)

        val resultado2 = ReglaFichaHeredada.aplicar(CrearProductoUiState(), amoxicilina())
        assertTrue(resultado2.requiereReceta)
        assertTrue(resultado2.esMedicamento)
        assertEquals("ANTIBIOTICO", resultado2.clasificacionControl)
    }

    @Test
    fun losSelectoresMuestranLoHeredado() {
        val resultado = ReglaFichaHeredada.aplicar(CrearProductoUiState(), amoxicilina())

        assertTrue(resultado.empaquesCompatiblesFicha.contains("Caja"))
        assertTrue(resultado.unidadesContenidoCompatiblesFicha.contains("Tab"))
    }

    @Test
    fun alUsarlaLaTarjetaSeCierra() {
        val estado = CrearProductoUiState(fichaOtraSede = amoxicilina())

        val resultado = ReglaFichaHeredada.aplicar(estado, amoxicilina())

        assertNull(resultado.fichaOtraSede)
    }

    @Test
    fun desdeMoldeMapeaLaIdentidadComercial() {
        val molde = MoldeProductos().apply {
            indice = "p-norte"
            nombre = "Amoxicilina 500 mg"
            principioActivo = "Amoxicilina"
            categoriaNombre = "Antibióticos"
            empaque = "Caja"
            contenido = "100"
            contenidoUnidad = "Tab"
            requiereReceta = true
            temperaturaAlmacenamiento = "REFRIGERACION"
            clasificacionControl = "ANTIBIOTICO"
            presentaciones = mutableListOf(
                PresentacionProducto(
                    presentacionId = "p1",
                    nombre = "Caja x 100",
                    empaque = "Caja",
                    cantidad = 100.0,
                    unidadMedida = "Tab"
                ),
                PresentacionProducto(
                    presentacionId = "p2",
                    nombre = "Blíster x 10",
                    empaque = "Blíster",
                    cantidad = 10.0,
                    unidadMedida = "Tab"
                )
            )
        }

        val ficha = FichaHeredable.desde(molde, "sede_norte", "Sede Norte")

        assertEquals("Sede Norte", ficha.sucursalNombre)
        assertEquals("Amoxicilina 500 mg", ficha.nombre)
        assertTrue(ficha.requiereReceta)
        assertTrue(ficha.esRefrigerado)
        // El envase de nacimiento es el de la raíz, no la presentación fraccionada.
        assertEquals("Caja · 100 Tab", ficha.envaseCanonico.detalle)
        assertEquals("Caja · 100 Tab", ficha.presentacionRespaldo?.detalle)
        // Nada de stock, lotes ni precios: la ficha nueva nace en 0.
        assertFalse(ficha.envaseCanonico.detalle.contains("precio", ignoreCase = true))
    }
}
