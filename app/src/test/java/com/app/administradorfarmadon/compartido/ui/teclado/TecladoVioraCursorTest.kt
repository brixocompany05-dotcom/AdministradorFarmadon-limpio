package com.app.administradorfarmadon.compartido.ui.teclado.viora

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

/**
 * El cursor del editor y el del teclado Viora deben avanzar juntos.
 */
class TecladoVioraCursorTest {

    @Test
    fun `escribir despues del cursor deja la barra justo despues de la letra`() {
        var texto = "Hola"
        val controller = VioraKeyboardController()
        controller.abrirCampo(
            idCampo = "nombre",
            etiqueta = "Nombre",
            valorActual = texto,
            modo = ModoTecladoViora.ALFANUMERICO,
            alCambiarValor = { texto = it }
        )

        controller.actualizarCursor("nombre", posicion = 2, nuevoTexto = "Hola")
        controller.escribir("X")

        assertEquals("HoXla", controller.sesionActiva?.valorActual)
        assertEquals(3, controller.sesionActiva?.cursorPos)
    }

    @Test
    fun `editar el texto actualiza la longitud que usa el teclado`() {
        var texto = ""
        val controller = VioraKeyboardController()
        controller.abrirCampo(
            idCampo = "nombre",
            etiqueta = "Nombre",
            valorActual = texto,
            modo = ModoTecladoViora.ALFANUMERICO,
            alCambiarValor = { texto = it }
        )

        controller.actualizarCursor("nombre", posicion = 4, nuevoTexto = "Hola")
        controller.escribir("!")

        assertEquals("Hola!", controller.sesionActiva?.valorActual)
        assertEquals(5, controller.sesionActiva?.cursorPos)
    }

    @Test
    fun `una escritura externa mueve el cursor al final para seguir escribiendo ahi`() {
        var texto = ""
        val controller = VioraKeyboardController()
        controller.abrirCampo(
            idCampo = "nombre",
            etiqueta = "Nombre",
            valorActual = texto,
            modo = ModoTecladoViora.ALFANUMERICO,
            alCambiarValor = { texto = it }
        )

        controller.sincronizarSiActivo("nombre", valorActual = "Hola")
        controller.escribir("!")

        assertEquals("Hola!", controller.sesionActiva?.valorActual)
        assertEquals(5, controller.sesionActiva?.cursorPos)
    }

    @Test
    fun `el valor visual sigue el cursor del teclado al insertar`() {
        val visible = TextFieldValue("Hola", TextRange(2))

        val sincronizado = calcularTextFieldValueViora(
            valorActual = "HoXla",
            visible = visible,
            cursorSesion = 3
        )

        assertEquals("HoXla", sincronizado.text)
        assertEquals(TextRange(3), sincronizado.selection)
    }

    @Test
    fun `un cambio externo de texto lleva el cursor al final`() {
        val visible = TextFieldValue("Hola", TextRange(1))

        val sincronizado = calcularTextFieldValueViora(
            valorActual = "Hola mundo",
            visible = visible,
            cursorSesion = null
        )

        assertEquals("Hola mundo", sincronizado.text)
        assertEquals(TextRange(10), sincronizado.selection)
        assertNull(sincronizado.composition)
    }

    @Test
    fun `conectarSesionSistema y abrirCampo no muestran el teclado cuando la terminal lo oculto`() {
        var habilitado = false
        val controller = VioraKeyboardController(tecladoHabilitado = { habilitado })
        val conexionStub = Proxy.newProxyInstance(
            InputConnection::class.java.classLoader,
            arrayOf(InputConnection::class.java)
        ) { _, _, _ -> false } as InputConnection

        controller.conectarSesionSistema(EditorInfo(), conexionStub)

        assertFalse(controller.visible)
        assertNull(controller.sesionActiva)
        assertSame(conexionStub, controller.conexion)

        controller.abrirCampo(
            idCampo = "pos_buscar_producto",
            etiqueta = "Buscar producto",
            valorActual = "",
            modo = ModoTecladoViora.ALFANUMERICO,
            alCambiarValor = {}
        )
        assertFalse(controller.visible)
        assertNull(controller.sesionActiva)

        controller.mostrar()
        assertFalse(controller.visible)

        habilitado = true
        controller.conectarSesionSistema(EditorInfo(), conexionStub)
        assertTrue(controller.visible)
    }
}
