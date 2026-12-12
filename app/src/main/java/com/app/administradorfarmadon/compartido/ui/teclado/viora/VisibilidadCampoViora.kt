package com.app.administradorfarmadon.compartido.ui.teclado.viora

import androidx.compose.ui.geometry.Rect

/**
 * Rectángulo en coordenadas de ventana para cálculos puros de visibilidad frente al teclado Viora.
 */
data class RectVentana(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val esValido: Boolean get() = width > 0f && height > 0f

    companion object {
        val CERO = RectVentana(0f, 0f, 0f, 0f)
    }
}

internal fun Rect.aRectVentana(): RectVentana = RectVentana(left, top, right, bottom)

/**
 * Calcula la coordenada Y superior (en píxeles de ventana) que ocupa el dock Viora
 * sobre el ancho horizontal del campo enfocado.
 *
 * Devuelve `Float.POSITIVE_INFINITY` si el teclado está oculto o si, estando en
 * modo flotante, quedó estacionado en otra columna sin solaparse horizontalmente.
 */
fun calcularTechoEfectivoTecladoPx(
    tecladoVisible: Boolean,
    campo: RectVentana,
    dockReal: RectVentana?,
    alturaVentanaPx: Float,
    alturaDockFijoPx: Float,
    margenInferiorPx: Float,
    esFlotante: Boolean,
    escalaFlotante: Float,
    desplazamientoYDpPx: Float,
    toleranciaHorizontalPx: Float = 0f
): Float {
    if (!tecladoVisible || alturaVentanaPx <= 0f) return Float.POSITIVE_INFINITY

    val techoFijoPredicho = (alturaVentanaPx - alturaDockFijoPx).coerceAtLeast(0f)
    val techoFlotantePredicho = (
        alturaVentanaPx - margenInferiorPx - alturaDockFijoPx * escalaFlotante + desplazamientoYDpPx
        ).coerceAtLeast(0f)

    if (dockReal != null && dockReal.esValido) {
        if (!esFlotante) {
            return minOf(dockReal.top, techoFijoPredicho)
        }
        val solapeHorizontal = !campo.esValido ||
            (campo.right > dockReal.left - toleranciaHorizontalPx &&
                campo.left < dockReal.right + toleranciaHorizontalPx)
        return if (solapeHorizontal) dockReal.top else Float.POSITIVE_INFINITY
    }

    return if (esFlotante) techoFlotantePredicho else techoFijoPredicho
}

/**
 * En modo flotante, si aun después de intentar hacer scroll el dock sigue tapando
 * la parte inferior del campo enfocado, devuelve cuántos píxeles hacia abajo debe
 * deslizarse suavemente el dock Viora para dejar visible lo que se escribe.
 */
fun calcularDesplazamientoEvitacionDockPx(
    esFlotante: Boolean,
    tecladoVisible: Boolean,
    campo: RectVentana,
    dockBase: RectVentana,
    limiteInferiorVentanaPx: Float,
    aireMinimoPx: Float,
    toleranciaHorizontalPx: Float = 0f
): Float {
    if (!esFlotante || !tecladoVisible || !campo.esValido || !dockBase.esValido) return 0f
    val solapeHorizontal = campo.right > dockBase.left - toleranciaHorizontalPx &&
        campo.left < dockBase.right + toleranciaHorizontalPx
    if (!solapeHorizontal) return 0f

    val solapeVertical = (campo.bottom + aireMinimoPx - dockBase.top).coerceAtLeast(0f)
    if (solapeVertical <= 0f) return 0f

    val espacioDisponibleAbajo = (limiteInferiorVentanaPx - dockBase.bottom).coerceAtLeast(0f)
    return solapeVertical.coerceAtMost(espacioDisponibleAbajo)
}

/**
 * Calcula el rectángulo local (respecto al origen del campo) que debe pedirse a
 * `BringIntoViewRequester` para que el campo, su etiqueta superior y su cursor
 * queden íntegramente visibles por encima del teclado Viora.
 *
 * @param forzarDespejeExtra true en la segunda pasada (tras animar el layout), si
 * el campo todavía quedó detrás del teclado porque el contenedor padre no recortó
 * su altura inferior o porque el dock flotante está más arriba.
 */
fun calcularRectLocalBringIntoView(
    campo: RectVentana,
    margenArribaPx: Float,
    margenAbajoPx: Float,
    techoTecladoPx: Float,
    alturaVentanaPx: Float,
    forzarDespejeExtra: Boolean
): Rect {
    val ancho = campo.width.coerceAtLeast(1f)
    val alto = campo.height.coerceAtLeast(1f)
    val topLocal = -margenArribaPx
    var bottomLocal = alto + margenAbajoPx

    if (forzarDespejeExtra && campo.esValido && techoTecladoPx.isFinite() && alturaVentanaPx > 0f) {
        val solape = (campo.bottom + margenAbajoPx - techoTecladoPx).coerceAtLeast(0f)
        if (solape > 0f) {
            // Si el contenedor padre no redujo su viewport hasta techoTecladoPx,
            // extendemos el borde inferior pedido para que el scroll empuje el campo arriba.
            val zonaOcultaInferior = (alturaVentanaPx - techoTecladoPx).coerceAtLeast(solape)
            val limiteAlturaRect = (techoTecladoPx * 0.85f).coerceAtLeast(alto + margenAbajoPx)
            bottomLocal = (alto + margenAbajoPx + zonaOcultaInferior)
                .coerceAtMost(topLocal + limiteAlturaRect)
        }
    }

    return Rect(left = 0f, top = topLocal, right = ancho, bottom = bottomLocal)
}

/**
 * Ejecuta las dos pasadas de visibilidad sobre el teclado Viora (inmediata al enfocar
 * y de ajuste fino tras finalizar la animación de altura del contenedor/dock).
 */
internal suspend fun ejecutarDespejeSobreViora(
    requester: androidx.compose.foundation.relocation.BringIntoViewRequester,
    controller: VioraKeyboardController?,
    tecladoVioraVisible: Boolean,
    boundsCampoProvider: () -> RectVentana,
    margenArribaPx: Float,
    margenAbajoPx: Float,
    alturaFijaDockPx: Float,
    margenInferiorDockPx: Float,
    alturaVentanaFallbackPx: Float
) {
    suspend fun solicitar(forzarDespejeExtra: Boolean) {
        val campoActual = boundsCampoProvider()
        val alturaVentana = controller?.alturaVentanaPx?.takeIf { it > 0f } ?: alturaVentanaFallbackPx
        val dockReal = controller?.boundsDockBaseEnVentana?.takeIf { it.esValido }
        val factorDensidad = if (margenInferiorDockPx > 0f) margenInferiorDockPx / 10f else 1f
        val techo = calcularTechoEfectivoTecladoPx(
            tecladoVisible = tecladoVioraVisible,
            campo = campoActual,
            dockReal = dockReal,
            alturaVentanaPx = alturaVentana,
            alturaDockFijoPx = alturaFijaDockPx,
            margenInferiorPx = margenInferiorDockPx,
            esFlotante = controller?.flotante == true,
            escalaFlotante = ESCALA_TECLADO_FLOTANTE,
            desplazamientoYDpPx = (controller?.desplazamientoYDp ?: 0f) * factorDensidad
        )
        val rectDestino = calcularRectLocalBringIntoView(
            campo = campoActual,
            margenArribaPx = margenArribaPx,
            margenAbajoPx = margenAbajoPx,
            techoTecladoPx = techo,
            alturaVentanaPx = alturaVentana,
            forzarDespejeExtra = forzarDespejeExtra
        )
        runCatching { requester.bringIntoView(rectDestino) }
    }

    kotlinx.coroutines.delay(30)
    solicitar(forzarDespejeExtra = false)
    kotlinx.coroutines.delay(175)
    solicitar(forzarDespejeExtra = true)
}
