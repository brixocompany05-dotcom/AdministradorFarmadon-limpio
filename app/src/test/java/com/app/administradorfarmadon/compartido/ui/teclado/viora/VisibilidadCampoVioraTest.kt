package com.app.administradorfarmadon.compartido.ui.teclado.viora

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VisibilidadCampoVioraTest {

    @Test
    fun `techo fijo usa la menor altura entre bounds reales y dock fijo predicho`() {
        val techo = calcularTechoEfectivoTecladoPx(
            tecladoVisible = true,
            campo = RectVentana(40f, 500f, 300f, 548f),
            dockReal = RectVentana(240f, 510f, 1200f, 800f),
            alturaVentanaPx = 800f,
            alturaDockFijoPx = 298f,
            margenInferiorPx = 10f,
            esFlotante = false,
            escalaFlotante = 0.75f,
            desplazamientoYDpPx = 0f
        )
        assertEquals(502f, techo, 0.01f)
    }

    @Test
    fun `techo flotante ignora dock cuando no hay solape horizontal`() {
        val techo = calcularTechoEfectivoTecladoPx(
            tecladoVisible = true,
            campo = RectVentana(40f, 550f, 320f, 600f),
            dockReal = RectVentana(500f, 350f, 1180f, 570f),
            alturaVentanaPx = 800f,
            alturaDockFijoPx = 288f,
            margenInferiorPx = 10f,
            esFlotante = true,
            escalaFlotante = 0.75f,
            desplazamientoYDpPx = -100f
        )
        assertTrue(techo.isInfinite())
    }

    @Test
    fun `evitacion de dock flotante baja exactamente el solape disponible`() {
        val bajada = calcularDesplazamientoEvitacionDockPx(
            esFlotante = true,
            tecladoVisible = true,
            campo = RectVentana(100f, 280f, 420f, 340f),
            dockBase = RectVentana(80f, 250f, 700f, 470f),
            limiteInferiorVentanaPx = 780f,
            aireMinimoPx = 16f
        )
        // campo.bottom (340) + aire (16) - dockBase.top (250) = 106px, y hay 310px libres abajo
        assertEquals(106f, bajada, 0.01f)
    }

    @Test
    fun `bringIntoView extiende borde inferior cuando sigue solapado en segunda pasada`() {
        val campo = RectVentana(20f, 560f, 320f, 608f)
        val rect = calcularRectLocalBringIntoView(
            campo = campo,
            margenArribaPx = 24f,
            margenAbajoPx = 24f,
            techoTecladoPx = 500f,
            alturaVentanaPx = 800f,
            forzarDespejeExtra = true
        )
        assertEquals(-24f, rect.top, 0.01f)
        // altura (48) + margenAbajo (24) + zonaOculta (300) = 372, dentro del tope 0.85 * 500 - 24 = 401
        assertEquals(372f, rect.bottom, 0.01f)
    }
}
