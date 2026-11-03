package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.CrearProductoUiState
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * La línea de estado debe nombrar el primer faltante en orden visual, decir
 * "todo listo" solo cuando de verdad lo está y no tapar errores con un texto
 * optimista.
 */
class EstadoFichaTextoTest {

    @Test
    fun `ficha vacia pide el nombre primero`() {
        val linea = textoEstadoFicha(CrearProductoUiState())
        assertEquals("Falta: Nombre y 4 más", linea.texto)
        assertEquals(TonoEstadoFicha.PENDIENTE, linea.tono)
    }

    @Test
    fun `solo falta el nombre`() {
        val linea = textoEstadoFicha(fichaCompleta().copy(nombre = ""))
        assertEquals("Falta: Nombre", linea.texto)
        assertEquals(TonoEstadoFicha.PENDIENTE, linea.tono)
    }

    @Test
    fun `faltan dos y se resume el resto`() {
        val linea = textoEstadoFicha(fichaCompleta().copy(nombre = "", categoriaNombre = ""))
        assertEquals("Falta: Nombre y 1 más", linea.texto)
        assertEquals(TonoEstadoFicha.PENDIENTE, linea.tono)
    }

    @Test
    fun `ficha completa esta lista`() {
        val linea = textoEstadoFicha(fichaCompleta())
        assertEquals("Todo listo para guardar", linea.texto)
        assertEquals(TonoEstadoFicha.LISTO, linea.tono)
    }

    @Test
    fun `codigo duplicado no se disfraza de listo`() {
        val linea = textoEstadoFicha(
            fichaCompleta().copy(productoExistenteDuplicado = "prod-1" to "Panadol")
        )
        assertEquals("Revisa el código de barras", linea.texto)
        assertEquals(TonoEstadoFicha.ERROR, linea.tono)
    }

    @Test
    fun `envase y unidad incoherentes se avisan antes de guardar`() {
        val linea = textoEstadoFicha(
            fichaCompleta().copy(empaque = "Botella", unidadMedida = "Tab")
        )
        assertEquals("Revisa la presentación", linea.texto)
        assertEquals(TonoEstadoFicha.ERROR, linea.tono)
    }

    @Test
    fun `un error de campo no se tapa con todo listo`() {
        val linea = textoEstadoFicha(
            fichaCompleta().copy(errores = mapOf("nombre" to "Nombre no válido"))
        )
        assertEquals("Revisa los campos marcados", linea.texto)
        assertEquals(TonoEstadoFicha.ERROR, linea.tono)
    }

    @Test
    fun `el aviso de categoria parecida se nombra`() {
        val linea = textoEstadoFicha(
            fichaCompleta().copy(avisoCategoriaParecida = "Se parece a Ortopedia")
        )
        assertEquals("Revisa la categoría", linea.texto)
        assertEquals(TonoEstadoFicha.ERROR, linea.tono)
    }

    @Test
    fun `un medicamento sin condicion de venta no esta listo`() {
        val linea = textoEstadoFicha(
            fichaCompleta().copy(
                principioActivo = "Azitromicina",
                concentracionFarmaceutica = "500 mg",
                formaFarmaceutica = "Tableta",
                laboratorio = "Genfar",
                registroSanitario = "EE-01234",
                condicionComercial = "GENERICO"
            )
        )
        assertEquals("Falta: Condición de venta", linea.texto)
        assertEquals(TonoEstadoFicha.PENDIENTE, linea.tono)
    }

    private fun fichaCompleta() = CrearProductoUiState(
        nombre = "Paracetamol",
        categoriaNombre = "Analgésicos",
        empaque = "Caja",
        cantidadContenido = "30",
        unidadMedida = "Tab"
    )
}
