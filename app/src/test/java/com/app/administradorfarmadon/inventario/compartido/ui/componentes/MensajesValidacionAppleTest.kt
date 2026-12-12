package com.app.administradorfarmadon.inventario.compartido.ui.componentes

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * La píldora de validación debe conservar la causa real del estado y priorizar
 * el primer campo en el orden visual de la ficha.
 */
class MensajesValidacionAppleTest {

    @Test
    fun `sin errores no hay aviso`() {
        assertNull(mensajeValidacionApple(emptyMap()))
    }

    @Test
    fun `prioriza nombre sobre categoria sin importar el orden del mapa`() {
        val errores = linkedMapOf(
            "categoria" to "Elige la categoría del producto",
            "nombre" to "El nombre debe tener al menos 3 caracteres"
        )

        val aviso = mensajeValidacionApple(errores)

        assertEquals("Revisa el nombre comercial", aviso?.titulo)
        assertEquals("El nombre debe tener al menos 3 caracteres", aviso?.subtitulo)
        assertEquals("nombre", aviso?.campoClave)
    }

    @Test
    fun `codigo invalido conserva la causa exacta`() {
        val aviso = mensajeValidacionApple(
            mapOf("codigoBarras" to "El código debe tener entre 8 y 13 dígitos")
        )

        assertEquals("Revisa el código de barras", aviso?.titulo)
        assertEquals("El código debe tener entre 8 y 13 dígitos", aviso?.subtitulo)
        assertEquals("codigoBarras", aviso?.campoClave)
    }

    @Test
    fun `presentacion prioriza envase antes que cantidad y unidad`() {
        val errores = linkedMapOf(
            "unidadMedida" to "Falta la unidad",
            "cantidadContenido" to "La cantidad debe ser mayor a 0",
            "empaque" to "Elige el envase"
        )

        val aviso = mensajeValidacionApple(errores)

        assertEquals("Revisa el envase", aviso?.titulo)
        assertEquals("Elige el envase", aviso?.subtitulo)
        assertEquals("empaque", aviso?.campoClave)
    }

    @Test
    fun `concentraciones adicionales tienen titulo propio`() {
        val aviso = mensajeValidacionApple(
            mapOf("principiosAdicionales" to "Completa la concentración de Ibuprofeno")
        )

        assertEquals("Revisa las concentraciones", aviso?.titulo)
        assertEquals("Completa la concentración de Ibuprofeno", aviso?.subtitulo)
        assertEquals("principiosAdicionales", aviso?.campoClave)
    }

    @Test
    fun `ignora errores vacios y usa el siguiente con causa real`() {
        val aviso = mensajeValidacionApple(
            linkedMapOf(
                "nombre" to "",
                "categoria" to "Elige la categoría del producto"
            )
        )

        assertEquals("Revisa la categoría", aviso?.titulo)
        assertEquals("categoria", aviso?.campoClave)
    }
}
