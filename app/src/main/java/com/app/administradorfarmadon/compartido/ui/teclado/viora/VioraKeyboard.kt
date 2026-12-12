package com.app.administradorfarmadon.compartido.ui.teclado.viora

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.app.administradorfarmadon.configuracion.preferencias_sistema.ux.datos.UxPrefs
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Alto del dock Viora fijo (4 filas de 60 dp + separaciones + márgenes). */
val ALTURA_DOCK_VIORA_DP: Dp = 288.dp

/**
 * Límite derecho (en píxeles dentro de la ventana) que ocupa el sidebar lateral.
 * El dock Viora lo respeta: nace siempre a la derecha del sidebar, nunca encima.
 */
object LimiteSidebarTeclado {
    var anchoSidebarPx by mutableFloatStateOf(0f)
}

private val FORMA_TECLA = RoundedCornerShape(20.dp)

/** Ícono del modo flotante: un teclado grande con flecha hacia un teclado chico. */
private val ICONO_TECLADO_FLOTANTE: ImageVector = ImageVector.Builder(
    name = "TecladoFlotanteDoble",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(fill = SolidColor(Color.Black), pathFillType = PathFillType.EvenOdd) {
        // Teclado grande (solo contorno)
        moveTo(4f, 4.5f)
        lineTo(12.5f, 4.5f)
        quadTo(14.5f, 4.5f, 14.5f, 6.5f)
        lineTo(14.5f, 11.5f)
        quadTo(14.5f, 13.5f, 12.5f, 13.5f)
        lineTo(4f, 13.5f)
        quadTo(2f, 13.5f, 2f, 11.5f)
        lineTo(2f, 6.5f)
        quadTo(2f, 4.5f, 4f, 4.5f)
        close()
        // Interior (hueco del contorno)
        moveTo(4.5f, 5.8f)
        lineTo(12f, 5.8f)
        quadTo(13.2f, 5.8f, 13.2f, 7f)
        lineTo(13.2f, 11f)
        quadTo(13.2f, 12.2f, 12f, 12.2f)
        lineTo(4.5f, 12.2f)
        quadTo(3.3f, 12.2f, 3.3f, 11f)
        lineTo(3.3f, 7f)
        quadTo(3.3f, 5.8f, 4.5f, 5.8f)
        close()
        // Puntos del teclado grande
        for (filaY in listOf(7.2f, 9.3f)) {
            for (colX in listOf(4.8f, 7.6f, 10.4f)) {
                moveTo(colX, filaY)
                lineTo(colX + 1.5f, filaY)
                lineTo(colX + 1.5f, filaY + 1.5f)
                lineTo(colX, filaY + 1.5f)
                close()
            }
        }
        // Flecha del teclado grande al chico
        moveTo(13f, 13.6f)
        lineTo(14.2f, 12.4f)
        lineTo(19.3f, 15.3f)
        lineTo(17.6f, 17f)
        lineTo(15.9f, 18.7f)
        close()
        // Teclado chico (relleno)
        moveTo(18.2f, 17.6f)
        lineTo(21.2f, 17.6f)
        quadTo(22.4f, 17.6f, 22.4f, 18.8f)
        lineTo(22.4f, 21.6f)
        quadTo(22.4f, 22.8f, 21.2f, 22.8f)
        lineTo(18.2f, 22.8f)
        quadTo(17f, 22.8f, 17f, 21.6f)
        lineTo(17f, 18.8f)
        quadTo(17f, 17.6f, 18.2f, 17.6f)
        close()
    }
}.build()

/** Escala del teclado flotante abierto: mismo teclado completo, reducido para no tapar la pantalla. */
const val ESCALA_TECLADO_FLOTANTE = 0.75f
private val ALTO_TECLA = 60.dp
private val GAP_TECLAS = 7.dp
private val GAP_FILAS = 8.dp

private val AZUL_APPLE = Color(0xFF007AFF)

/** Paleta sólida (cero transparencias) del dock Viora 2026. */
private data class PaletaViora(
    val dock: Color,
    val bordeDock: Color,
    val tecla: Color,
    val teclaAccion: Color,
    val texto: Color,
    val relieve: Color,
    val primaria: Color
)

@Composable
private fun paletaViora(): PaletaViora = if (FDColors.isDark) {
    PaletaViora(
        dock = Color(0xFF1C1C1E),
        bordeDock = Color(0xFF38383A),
        tecla = Color(0xFF2C2C2E),
        teclaAccion = Color(0xFF3A3A3C),
        texto = Color(0xFFF5F5F7),
        relieve = Color(0xFF000000),
        primaria = AZUL_APPLE
    )
} else {
    PaletaViora(
        dock = Color(0xFFEDEFF4),
        bordeDock = Color(0xFFD7DAE1),
        tecla = Color(0xFFFFFFFF),
        teclaAccion = Color(0xFFDCE0E8),
        texto = Color(0xFF111827),
        relieve = Color(0xFFD2D6DE),
        primaria = AZUL_APPLE
    )
}

/** Conecta un `BasicTextField` al teclado Viora y abre el dock al enfocarlo. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.vioraKeyboard(
    idCampo: String,
    etiqueta: String,
    valorActual: String,
    modo: ModoTecladoViora,
    habilitado: Boolean = true,
    placeholder: String = "",
    longitudMaxima: Int = 120,
    alCambiarValor: (String) -> Unit,
    alListo: (() -> Unit)? = null,
    alSiguiente: (() -> Unit)? = null,
    cerrarAlListo: Boolean = true,
    cursorInicial: Int = valorActual.length
): Modifier = composed {
    val controller = LocalVioraKeyboardController.current
    val valorRef by rememberUpdatedState(valorActual)
    val cursorRef by rememberUpdatedState(cursorInicial)
    val cambiarRef by rememberUpdatedState(alCambiarValor)
    val listoRef by rememberUpdatedState(alListo)
    val siguienteRef by rememberUpdatedState(alSiguiente)
    val cerrarRef by rememberUpdatedState(cerrarAlListo)
    val mostrarTeclado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val bringIntoViewRequester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val pantallaAltoDp = LocalConfiguration.current.screenHeightDp
    var boundsCampo by remember { mutableStateOf(Rect.Zero) }
    var tieneFoco by remember { mutableStateOf(false) }

    LaunchedEffect(mostrarTeclado) {
        if (!mostrarTeclado && controller?.sesionActiva?.idCampo == idCampo) controller.cerrar()
    }

    val esSesionActivaViora = controller?.sesionActiva?.idCampo == idCampo &&
        controller.visible &&
        mostrarTeclado

    // Publica siempre la posición real del campo mientras está enfocado o seleccionado en Viora.
    SideEffect {
        if ((tieneFoco || esSesionActivaViora) && boundsCampo != Rect.Zero) {
            controller?.actualizarBoundsCampoEnfocado(idCampo, boundsCampo.aRectVentana())
        }
        controller?.sincronizarSiActivo(idCampo = idCampo, valorActual = valorActual)
    }

    // Al enfocarse o activarse desde una píldora rápida, desplazamos el contenedor
    // en dos pasadas (inmediata y tras animarse el padding/dock) para garantizar que
    // el campo, su etiqueta superior y el cursor queden siempre visibles arriba de Viora.
    LaunchedEffect(
        tieneFoco,
        esSesionActivaViora,
        controller?.visible,
        controller?.flotante,
        controller?.desplazamientoYDp,
        controller?.opcionesTecla != null
    ) {
        if (!tieneFoco && !esSesionActivaViora) return@LaunchedEffect
        val visibilidadViora = controller?.visible == true && mostrarTeclado
        val margenArribaPx = with(density) { 24.dp.toPx() }
        val margenAbajoPx = with(density) { 24.dp.toPx() }
        val margenInferiorDockPx = with(density) { 10.dp.toPx() }
        val alturaFijaPx = with(density) {
            (ALTURA_DOCK_VIORA_DP + (if (controller?.opcionesTecla != null) 52.dp else 0.dp) + 10.dp).toPx()
        }
        val alturaVentanaFallbackPx = with(density) { pantallaAltoDp.dp.toPx() }

        ejecutarDespejeSobreViora(
            requester = bringIntoViewRequester,
            controller = controller,
            tecladoVioraVisible = visibilidadViora,
            boundsCampoProvider = { boundsCampo.aRectVentana() },
            margenArribaPx = margenArribaPx,
            margenAbajoPx = margenAbajoPx,
            alturaFijaDockPx = alturaFijaPx,
            margenInferiorDockPx = margenInferiorDockPx,
            alturaVentanaFallbackPx = alturaVentanaFallbackPx
        )
    }

    val abrirCampo: () -> Unit = {
        if (habilitado && mostrarTeclado && controller != null) {
            controller.abrirCampo(
                idCampo = idCampo,
                etiqueta = etiqueta,
                valorActual = valorRef,
                modo = modo,
                placeholder = placeholder,
                longitudMaxima = longitudMaxima,
                alCambiarValor = { nuevo -> cambiarRef(nuevo) },
                alListo = listoRef,
                alSiguiente = siguienteRef,
                cerrarAlListo = cerrarRef,
                cursorInicial = cursorRef
            )
        }
    }

    this
        .bringIntoViewRequester(bringIntoViewRequester)
        .onGloballyPositioned { coords ->
            val nueva = Rect(
                offset = coords.positionInWindow(),
                size = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
            )
            boundsCampo = nueva
            if (tieneFoco || esSesionActivaViora) {
                controller?.actualizarBoundsCampoEnfocado(idCampo, nueva.aRectVentana())
            }
        }
        .pointerInput(idCampo, habilitado, mostrarTeclado) {
            if (!habilitado || !mostrarTeclado) return@pointerInput
            awaitEachGesture {
                awaitFirstDown(pass = PointerEventPass.Initial, requireUnconsumed = false)
                if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                abrirCampo()
            }
        }
        .onFocusChanged { foco ->
            val enfocado = foco.isFocused || foco.hasFocus
            tieneFoco = enfocado
            if (foco.isFocused) abrirCampo() else controller?.alPerderFoco(idCampo)
        }
}

/**
 * Dock Viora 2026: sólido, opaco, sin cabecera, sin sugerencias y con cuatro
 * filas de teclas. Solo se dibuja en la ventana que tiene el foco para que un
 * diálogo abierto no muestre dos docks superpuestos.
 */
@Composable
fun VioraKeyboardOverlay(controller: VioraKeyboardController, modifier: Modifier = Modifier) {
    if (!LocalWindowInfo.current.isWindowFocused) return
    val tecladoHabilitado by UxPrefs.tecladoVioraEnPantallaFlow.collectAsState()
    val dockVisible = controller.visible && tecladoHabilitado

    LaunchedEffect(dockVisible) {
        if (!dockVisible) controller.limpiarBoundsDockBase()
    }

    AnimatedVisibility(
        visible = dockVisible,
        enter = slideInVertically(
            animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing)
        ) { alto -> alto / 3 } + fadeIn(tween(durationMillis = 140)),
        exit = slideOutVertically(
            animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)
        ) { alto -> alto / 3 } + fadeOut(tween(durationMillis = 120)),
        modifier = modifier
            .fillMaxSize()
            .zIndex(60f)
    ) {
        val paleta = paletaViora()
        // El dock vive solo en el área libre a la derecha del sidebar: nunca lo tapa.
        val density = LocalDensity.current
        var origenXVentanaPx by remember { mutableFloatStateOf(0f) }
        var limiteInferiorVentanaPx by remember { mutableFloatStateOf(0f) }
        val paddingInicioSidebarDp = with(density) {
            (LimiteSidebarTeclado.anchoSidebarPx - origenXVentanaPx).coerceAtLeast(0f).toDp()
        }
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInWindow()
                    origenXVentanaPx = pos.x
                    limiteInferiorVentanaPx = pos.y + coords.size.height.toFloat()
                }
                .padding(start = 16.dp + paddingInicioSidebarDp, end = 16.dp, bottom = 10.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
          // Límites del modo flotante: el dock se mueve a los lados y hacia arriba,
          // siempre completo dentro del área libre (nunca se pierde fuera de pantalla).
          // Fijo: todo el ancho libre (junto al sidebar). Flotante: mismo dock, reducido al 75%.
          val anchoMaxDockDp = if (controller.flotante) maxWidth.coerceAtMost(920.dp) else maxWidth
          val margenXFloat = if (controller.flotante) {
              // El dock se ve reducido: puede ir hasta el borde sin salirse (visual = layout × escala).
              ((maxWidth - anchoMaxDockDp).value / 2f + anchoMaxDockDp.value * (1f - ESCALA_TECLADO_FLOTANTE) / 2f)
                  .coerceAtLeast(0f)
          } else {
              ((maxWidth - anchoMaxDockDp).value / 2f).coerceAtLeast(0f)
          }
          val limiteArribaFloat = if (controller.flotante) {
              (maxHeight.value - ALTURA_DOCK_VIORA_DP.value * ESCALA_TECLADO_FLOTANTE).coerceAtLeast(0f)
          } else {
              (maxHeight.value - 300f).coerceAtLeast(0f)
          }
          val desplXFloat = if (controller.flotante) {
              controller.desplazamientoXDp.coerceIn(-margenXFloat, margenXFloat)
          } else 0f
          val desplYFloat = if (controller.flotante) {
              controller.desplazamientoYDp.coerceIn(-limiteArribaFloat, 40f)
          } else 0f
          val evitacionObjetivoPx = calcularDesplazamientoEvitacionDockPx(
              esFlotante = controller.flotante,
              tecladoVisible = dockVisible,
              campo = controller.boundsCampoEnfocado,
              dockBase = controller.boundsDockBaseEnVentana,
              limiteInferiorVentanaPx = limiteInferiorVentanaPx,
              aireMinimoPx = with(density) { 16.dp.toPx() }
          )
          val evitacionYAnimadaPx by animateFloatAsState(
              targetValue = evitacionObjetivoPx,
              animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
              label = "evitacionDockVioraY"
          )
            // Ancho explícito: fijo = todo el área libre; flotante = ese mismo dock reducido al 75%.
            Box(
                modifier = Modifier
                    .width(anchoMaxDockDp)
                    .offset(x = desplXFloat.dp, y = desplYFloat.dp)
                    .onGloballyPositioned { coords ->
                        val pos = coords.positionInWindow()
                        val w = coords.size.width.toFloat()
                        val h = coords.size.height.toFloat()
                        val escala = if (controller.flotante) ESCALA_TECLADO_FLOTANTE else 1f
                        val centroX = pos.x + w / 2f
                        val wVis = w * escala
                        val hVis = h * escala
                        val bottom = pos.y + h
                        controller.actualizarBoundsDockBase(
                            bounds = RectVentana(
                                left = centroX - wVis / 2f,
                                top = bottom - hVis,
                                right = centroX + wVis / 2f,
                                bottom = bottom
                            ),
                            altoVentanaPx = limiteInferiorVentanaPx
                        )
                    }
                    .graphicsLayer {
                        translationY = evitacionYAnimadaPx
                    }
            ) {
              // En flotante el teclado completo se reduce (mismas teclas, más chiquito y movible);
              // fijo mide ancho completo. El origen es abajo-al-centro: encoge desde su base.
              Box(
                  modifier = Modifier.graphicsLayer {
                      if (controller.flotante) {
                          scaleX = ESCALA_TECLADO_FLOTANTE
                          scaleY = ESCALA_TECLADO_FLOTANTE
                          transformOrigin = TransformOrigin(0.5f, 1f)
                      }
                  }
              ) {
                // Sombra suave dibujada por capas: mismo halo que una elevación
                // difusa, pero sin que la GPU re-difumine una sombra enorme en
                // cada pulsación (eso costaba ~80 ms por frame en la tablet).
                val formaSombra = RoundedCornerShape(26.dp)
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(y = 3.dp)
                        .background(Color.Black.copy(alpha = 0.055f), formaSombra)
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(y = 6.dp)
                        .background(Color.Black.copy(alpha = 0.035f), formaSombra)
                )
                Box(
                    Modifier
                        .matchParentSize()
                        .offset(y = 10.dp)
                        .background(Color.Black.copy(alpha = 0.02f), formaSombra)
                )
                Surface(
                    shape = formaSombra,
                    color = paleta.dock,
                    border = BorderStroke(1.dp, paleta.bordeDock),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(GAP_FILAS)
                    ) {
                        val opciones = controller.opcionesTecla
                        if (opciones != null) {
                            FilaOpcionesViora(
                                opciones = opciones,
                                onElegir = { controller.reemplazarUltimoCon(it) }
                            )
                        }
                        if (controller.capa == CapaViora.NUMERICA) {
                            TecladoNumericoViora(controller)
                        } else {
                            TecladoAlfabeticoViora(controller)
                        }
                    }
                }
                }
                if (controller.flotante) {
                    // Agarradera sobre el borde superior: se arrastra el teclado reducido a donde quieras.
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .offset(y = (-12).dp)
                            .width(56.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(paleta.teclaAccion, RoundedCornerShape(999.dp))
                            .border(1.dp, paleta.bordeDock, RoundedCornerShape(999.dp))
                            .pointerInput(margenXFloat, limiteArribaFloat) {
                                detectDragGestures(
                                    onDragEnd = { controller.guardarDesplazamiento() },
                                    onDragCancel = { controller.guardarDesplazamiento() }
                                ) { cambio, arrastre ->
                                    cambio.consume()
                                    controller.desplazarFlotante(
                                        (controller.desplazamientoXDp + arrastre.x.toDp().value)
                                            .coerceIn(-margenXFloat, margenXFloat),
                                        (controller.desplazamientoYDp + arrastre.y.toDp().value)
                                            .coerceIn(-limiteArribaFloat, 40f)
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .width(36.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(paleta.bordeDock)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TecladoAlfabeticoViora(controller: VioraKeyboardController) {
    val fila1 = remember { listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p") }
    val fila2 = remember { listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ñ") }
    val fila3 = remember { listOf("z", "x", "c", "v", "b", "n", "m") }

    Column(verticalArrangement = Arrangement.spacedBy(GAP_FILAS)) {
        FilaTeclasViora {
            fila1.forEach { letra -> TeclaLetraViora(controller, letra) }
            TeclaViora(
                etiqueta = "Borrar",
                modifier = Modifier.weight(1.3f),
                tipo = TipoTeclaViora.ACCION,
                icono = Icons.Rounded.Backspace,
                repetirAlMantener = true,
                onClick = controller::borrar
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(GAP_TECLAS)
        ) {
            fila2.forEach { letra -> TeclaLetraViora(controller, letra) }
            TeclaViora(
                etiqueta = if (controller.sesionActiva?.alSiguiente != null) "Siguiente" else "Listo",
                modifier = Modifier.weight(1.7f),
                tipo = TipoTeclaViora.PRIMARIA,
                textoPequeno = true
            ) {
                controller.avanzarOCerrar()
            }
        }
        FilaTeclasViora {
            TeclaShiftViora(controller, Modifier.weight(1.3f))
            fila3.forEach { letra -> TeclaLetraViora(controller, letra) }
            TeclaViora(",", Modifier.weight(1f)) { controller.escribir(",") }
            TeclaViora(".", Modifier.weight(1f)) { controller.escribir(".") }
        }
        FilaTeclasViora {
            TeclaViora("123", Modifier.weight(1.4f), tipo = TipoTeclaViora.ACCION, textoPequeno = true) {
                controller.alternarCapa()
            }
            TeclaViora(
                etiqueta = "",
                modifier = Modifier.weight(1.1f),
                tipo = TipoTeclaViora.ACCION,
                icono = ICONO_TECLADO_FLOTANTE,
                onClick = { controller.alternarFlotante() }
            )
            TeclaViora("Espacio", Modifier.weight(4.6f), textoPequeno = true) { controller.escribir(" ") }
            TeclaViora("-", Modifier.weight(1f)) { controller.escribir("-") }
            TeclaViora("/", Modifier.weight(1f)) { controller.escribir("/") }
            TeclaViora(
                etiqueta = "",
                modifier = Modifier.weight(1.1f),
                tipo = TipoTeclaViora.ACCION,
                icono = Icons.Rounded.KeyboardArrowDown,
                onClick = { controller.ocultar() }
            )
        }
    }
}

@Composable
private fun TecladoNumericoViora(controller: VioraKeyboardController) {
    Column(verticalArrangement = Arrangement.spacedBy(GAP_FILAS)) {
        FilaTeclasViora {
            (1..9).forEach { numero ->
                TeclaViora(numero.toString(), Modifier.weight(1f), onClick = { controller.escribir(numero.toString()) })
            }
            TeclaViora("0", Modifier.weight(1f), onClick = { controller.escribir("0") })
        }
        FilaTeclasViora {
            listOf(".", ",", "S/", "%", "mg", "ml", "mcg", "g", "UI", "x").forEach { simbolo ->
                val esUnidad = simbolo in setOf("mg", "ml", "mcg", "g", "UI")
                TeclaViora(
                    etiqueta = simbolo,
                    modifier = Modifier.weight(1f),
                    textoPequeno = simbolo.length > 1,
                    onClick = {
                        if (esUnidad) controller.insertarUnidad(simbolo, conEspacioFinal = false)
                        else controller.escribir(simbolo)
                    }
                )
            }
        }
        FilaTeclasViora {
            listOf("/", "-", ":", ";", "(", ")", "&", "@", "\"").forEach { simbolo ->
                TeclaViora(simbolo, Modifier.weight(1f), onClick = { controller.escribir(simbolo) })
            }
            TeclaViora(
                etiqueta = "Borrar",
                modifier = Modifier.weight(1.3f),
                tipo = TipoTeclaViora.ACCION,
                icono = Icons.Rounded.Backspace,
                repetirAlMantener = true,
                onClick = controller::borrar
            )
        }
        FilaTeclasViora {
            TeclaViora("ABC", Modifier.weight(1.4f), tipo = TipoTeclaViora.ACCION, textoPequeno = true) {
                controller.alternarCapa()
            }
            TeclaViora("Espacio", Modifier.weight(3.8f), textoPequeno = true) { controller.escribir(" ") }
            TeclaViora(
                etiqueta = "",
                modifier = Modifier.weight(1.1f),
                tipo = TipoTeclaViora.ACCION,
                icono = ICONO_TECLADO_FLOTANTE,
                onClick = { controller.alternarFlotante() }
            )
            TeclaViora(
                etiqueta = "",
                modifier = Modifier.weight(1.1f),
                tipo = TipoTeclaViora.ACCION,
                icono = Icons.Rounded.KeyboardArrowDown,
                onClick = { controller.ocultar() }
            )
            TeclaViora(
                etiqueta = if (controller.sesionActiva?.alSiguiente != null) "Siguiente" else "Listo",
                modifier = Modifier.weight(1.8f),
                tipo = TipoTeclaViora.PRIMARIA,
                textoPequeno = true
            ) {
                controller.avanzarOCerrar()
            }
        }
    }
}

/**
 * Letra del teclado: escribe al tocar y, al mantener, ofrece tildes y variantes.
 */
@Composable
private fun RowScope.TeclaLetraViora(controller: VioraKeyboardController, letra: String) {
    val etiqueta = controller.etiquetaLetra(letra)
    val variantes = controller.variantesDeTecla(etiqueta)
    TeclaViora(
        etiqueta = etiqueta,
        modifier = Modifier.weight(1f),
        opcionesAlMantener = if (variantes.isEmpty()) null else ({ controller.mostrarOpciones(etiqueta) }),
        onClick = { controller.escribir(etiqueta) }
    )
}

/** Tira de variantes de la tecla mantenida (á, à, ä…), solo visible mientras se elige. */
@Composable
private fun FilaOpcionesViora(opciones: OpcionesViora, onElegir: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GAP_TECLAS, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        opciones.variantes.forEach { variante ->
            TeclaViora(
                etiqueta = variante,
                modifier = Modifier.width(54.dp),
                altura = 44.dp,
                onClick = { onElegir(variante) }
            )
        }
    }
}

@Composable
private fun FilaTeclasViora(contenido: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(GAP_TECLAS),
        content = contenido
    )
}

@Composable
private fun TeclaShiftViora(controller: VioraKeyboardController, modifier: Modifier = Modifier) {
    val activa = controller.mayusculas != MayusculasViora.APAGADO
    TeclaViora(
        etiqueta = "Mayúsculas",
        modifier = modifier,
        tipo = if (activa) TipoTeclaViora.ACTIVA else TipoTeclaViora.ACCION,
        glifo = "⇧",
        bloqueada = controller.mayusculas == MayusculasViora.BLOQUEADO,
        onClick = controller::alternarMayusculas
    )
}

private enum class TipoTeclaViora {
    LETRA,
    ACCION,
    PRIMARIA,
    ACTIVA
}

/**
 * Tecla squircle con micro-escala en GPU, burbuja emergente y repetición
 * opcional al mantener presionado. El estado presionado vive aquí: pulsar una
 * tecla no reconstruye el resto del teclado.
 */
@Composable
private fun TeclaViora(
    etiqueta: String,
    modifier: Modifier = Modifier,
    altura: Dp = ALTO_TECLA,
    tipo: TipoTeclaViora = TipoTeclaViora.LETRA,
    textoPequeno: Boolean = false,
    glifo: String? = null,
    bloqueada: Boolean = false,
    icono: ImageVector? = null,
    repetirAlMantener: Boolean = false,
    opcionesAlMantener: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val paleta = paletaViora()
    val vista = LocalView.current
    val accion by rememberUpdatedState(onClick)
    val opcionesRef by rememberUpdatedState(opcionesAlMantener)
    var presionada by remember { mutableStateOf(false) }
    var mostrarBurbuja by remember { mutableStateOf(false) }
    val escala by animateFloatAsState(
        targetValue = if (presionada) 0.94f else 1f,
        animationSpec = tween(durationMillis = 70),
        label = "escalaTeclaViora"
    )

    LaunchedEffect(presionada) {
        if (presionada) {
            mostrarBurbuja = true
            delay(170)
            mostrarBurbuja = false
        } else {
            mostrarBurbuja = false
        }
    }

    val fondo = when (tipo) {
        TipoTeclaViora.LETRA -> paleta.tecla
        TipoTeclaViora.ACCION -> paleta.teclaAccion
        TipoTeclaViora.PRIMARIA -> paleta.primaria
        TipoTeclaViora.ACTIVA -> paleta.primaria
    }
    val colorTexto = when (tipo) {
        TipoTeclaViora.LETRA, TipoTeclaViora.ACCION -> paleta.texto
        TipoTeclaViora.PRIMARIA, TipoTeclaViora.ACTIVA -> Color.White
    }

    val relieve = if (tipo == TipoTeclaViora.LETRA) paleta.relieve else Color.Transparent

    Box(modifier = modifier.height(altura)) {
        if (tipo == TipoTeclaViora.LETRA) {
            // Sombra suave inferior: la tecla se ve levantada, sin borde ni línea alrededor.
            Box(
                Modifier
                    .matchParentSize()
                    .offset(y = 2.dp)
                    .background(Color.Black.copy(alpha = 0.16f), FORMA_TECLA)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = escala
                    scaleY = escala
                }
                .clip(FORMA_TECLA)
                .background(fondo)
                .pointerInput(repetirAlMantener, opcionesAlMantener != null) {
                    coroutineScope {
                        awaitEachGesture {
                            val inicio = awaitFirstDown(requireUnconsumed = false)
                            if (currentEvent.buttons.isSecondaryPressed) return@awaitEachGesture
                            runCatching {
                                vista.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                            }
                            presionada = true
                            accion()
                            val mantener = opcionesRef
                            if (mantener != null) {
                                val sostenido = awaitLongPressOrCancellation(inicio.id)
                                if (sostenido != null) {
                                    runCatching {
                                        vista.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    }
                                    mantener.invoke()
                                    // Solo aquí hay que esperar el levantamiento:
                                    // si la espera larga terminó con el dedo ya
                                    // fuera, esperar otra vez se tragaría el
                                    // siguiente toque. `awaitEachGesture` cierra
                                    // el gesto cuando todos los dedos se sueltan.
                                    waitForUpOrCancellation()
                                }
                            } else {
                                val repeticion = if (repetirAlMantener) {
                                    launch {
                                        delay(280)
                                        while (true) {
                                            accion()
                                            delay(45)
                                        }
                                    }
                                } else {
                                    null
                                }
                                waitForUpOrCancellation()
                                repeticion?.cancel()
                            }
                            presionada = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            when {
                icono != null -> Icon(
                    imageVector = icono,
                    contentDescription = etiqueta,
                    tint = colorTexto,
                    modifier = Modifier.size(21.dp)
                )
                glifo != null -> Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = glifo,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorTexto
                    )
                    if (bloqueada) {
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 2.dp)
                                .background(colorTexto, RoundedCornerShape(1.dp))
                        )
                    }
                }
                else -> Text(
                    text = etiqueta,
                    fontSize = if (textoPequeno) 16.sp else 19.sp,
                    fontWeight = FontWeight.Medium,
                    color = colorTexto,
                    maxLines = 1,
                    style = TextStyle(fontFeatureSettings = "tnum")
                )
            }
            if (relieve != Color.Transparent) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(relieve)
                )
            }
        }

        if (mostrarBurbuja) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (FDColors.isDark) Color(0xFF3A3A3C) else Color.White,
                shadowElevation = 10.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = (-56).dp)
                    .heightIn(min = 46.dp)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = glifo ?: etiqueta,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (FDColors.isDark) Color(0xFFF5F5F7) else Color(0xFF111827),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
