package com.app.administradorfarmadon.soporte.ui.componentes

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.app.administradorfarmadon.compartido.ui.teclado.rememberTextoSincronizado
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.compartido.ui.texto.OutlinedCajaTextoAutoAjustable
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

private enum class ModoEditorImagen {
    VER,
    RECORTAR,
    DIBUJAR,
    TEXTO
}

private data class TrazoDibujo(
    val puntosNorm: List<Offset>,
    val color: Color
)

private data class EtiquetaTextoImagen(
    val texto: String,
    val posNorm: Offset,
    val color: Color
)

/**
 * Editor de imagen estilo WhatsApp para cámara y galería antes de enviar a Soporte:
 * - Recortar (con proporción libre / 1:1 / 4:3 o rotación 90°).
 * - Dibujar a mano alzada con colores y deshacer.
 * - Agregar anotaciones de texto movibles sobre la imagen.
 * - Escribir explicación / pie de foto antes de enviar.
 */
@Composable
fun EditorImagenSoporteDialog(
    bitmapInicial: Bitmap,
    onCancelar: () -> Unit,
    onEnviar: (bytesJpeg: ByteArray, explicacion: String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var bitmapActual by remember(bitmapInicial) { mutableStateOf(bitmapInicial) }
    var modo by remember { mutableStateOf(ModoEditorImagen.VER) }
    var colorActivo by remember { mutableStateOf(Color(0xFFFF3B30)) }
    var trazos by remember { mutableStateOf<List<TrazoDibujo>>(emptyList()) }
    var trazoEnCurso by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var textos by remember { mutableStateOf<List<EtiquetaTextoImagen>>(emptyList()) }
    var explicacion by remember { mutableStateOf("") }
    var procesandoEnvio by remember { mutableStateOf(false) }

    // Rectángulo de recorte normalizado (0f..1f)
    var cropLeft by remember { mutableFloatStateOf(0.08f) }
    var cropTop by remember { mutableFloatStateOf(0.08f) }
    var cropRight by remember { mutableFloatStateOf(0.92f) }
    var cropBottom by remember { mutableFloatStateOf(0.92f) }
    // Bitmask de bordes activos al arrastrar: 1=izq, 2=der, 4=arriba, 8=abajo, 16=mover todo el cuadro
    var arrastreRecorteMask by remember { mutableIntStateOf(0) }

    var dialogoTextoAbierto by remember { mutableStateOf(false) }
    var borradorTextoImagen by remember { mutableStateOf("") }
    var tamanoLienzo by remember { mutableStateOf(IntSize(1, 1)) }

    val colores = remember {
        listOf(
            Color(0xFFFF3B30),
            Color(0xFFFFCC00),
            Color(0xFF007AFF),
            Color(0xFF34C759),
            Color.White
        )
    }

    Dialog(
        onDismissRequest = onCancelar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0B0D))
        ) {
            // ── Barra superior de herramientas ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier
                        .size(40.dp)
                        .toqueApple(onClick = onCancelar)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Close, contentDescription = "Cancelar", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonHerramientaEditor(
                        icono = Icons.Rounded.Crop,
                        activo = modo == ModoEditorImagen.RECORTAR,
                        descripcion = "Recortar",
                        onClick = {
                            modo = if (modo == ModoEditorImagen.RECORTAR) ModoEditorImagen.VER else ModoEditorImagen.RECORTAR
                        }
                    )
                    BotonHerramientaEditor(
                        icono = Icons.Rounded.RotateRight,
                        activo = false,
                        descripcion = "Rotar 90°",
                        onClick = {
                            val m = android.graphics.Matrix().apply { postRotate(90f) }
                            val rot = Bitmap.createBitmap(bitmapActual, 0, 0, bitmapActual.width, bitmapActual.height, m, true)
                            bitmapActual = rot
                            trazos = emptyList()
                            textos = emptyList()
                        }
                    )
                    BotonHerramientaEditor(
                        icono = Icons.Rounded.Draw,
                        activo = modo == ModoEditorImagen.DIBUJAR,
                        descripcion = "Dibujar",
                        onClick = {
                            modo = if (modo == ModoEditorImagen.DIBUJAR) ModoEditorImagen.VER else ModoEditorImagen.DIBUJAR
                        }
                    )
                    BotonHerramientaEditor(
                        icono = Icons.Rounded.TextFields,
                        activo = modo == ModoEditorImagen.TEXTO,
                        descripcion = "Texto",
                        onClick = {
                            modo = ModoEditorImagen.TEXTO
                            borradorTextoImagen = ""
                            dialogoTextoAbierto = true
                        }
                    )
                    if (trazos.isNotEmpty() || textos.isNotEmpty()) {
                        BotonHerramientaEditor(
                            icono = Icons.AutoMirrored.Rounded.Undo,
                            activo = false,
                            descripcion = "Deshacer",
                            onClick = {
                                if (modo == ModoEditorImagen.TEXTO && textos.isNotEmpty()) {
                                    textos = textos.dropLast(1)
                                } else if (trazos.isNotEmpty()) {
                                    trazos = trazos.dropLast(1)
                                } else if (textos.isNotEmpty()) {
                                    textos = textos.dropLast(1)
                                }
                            }
                        )
                    }
                }
            }

            // ── Sub-barra contextual (Colores para Dibujar/Texto, o Presets para Recortar) ──
            if (modo == ModoEditorImagen.DIBUJAR || modo == ModoEditorImagen.TEXTO) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    colores.forEach { c ->
                        val sel = c == colorActivo
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 6.dp)
                                .size(if (sel) 28.dp else 22.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(if (sel) 2.5.dp else 1.dp, Color.White, CircleShape)
                                .toqueApple { colorActivo = c }
                        )
                    }
                }
            } else if (modo == ModoEditorImagen.RECORTAR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        "Libre" to {
                            cropLeft = 0.08f; cropTop = 0.08f; cropRight = 0.92f; cropBottom = 0.92f
                        },
                        "1:1" to {
                            cropLeft = 0.15f; cropTop = 0.15f; cropRight = 0.85f; cropBottom = 0.85f
                        },
                        "Aplicar recorte" to {
                            val x = (cropLeft * bitmapActual.width).roundToInt().coerceIn(0, bitmapActual.width - 2)
                            val y = (cropTop * bitmapActual.height).roundToInt().coerceIn(0, bitmapActual.height - 2)
                            val w = ((cropRight - cropLeft) * bitmapActual.width).roundToInt().coerceIn(2, bitmapActual.width - x)
                            val h = ((cropBottom - cropTop) * bitmapActual.height).roundToInt().coerceIn(2, bitmapActual.height - y)
                            bitmapActual = Bitmap.createBitmap(bitmapActual, x, y, w, h)
                            trazos = emptyList()
                            textos = emptyList()
                            cropLeft = 0.08f; cropTop = 0.08f; cropRight = 0.92f; cropBottom = 0.92f
                            modo = ModoEditorImagen.VER
                        }
                    ).forEach { (etiqueta, accion) ->
                        Surface(
                            shape = CircleShape,
                            color = if (etiqueta == "Aplicar recorte") EstiloApple.acento else Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.toqueApple { accion() }
                        ) {
                            Text(
                                text = etiqueta,
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // ── Lienzo de la imagen + dibujo + recorte + textos ──
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                val imgBitmap = remember(bitmapActual) { bitmapActual.asImageBitmap() }
                Box(
                    modifier = Modifier
                        .aspectRatio(
                            (bitmapActual.width.toFloat() / bitmapActual.height.coerceAtLeast(1).toFloat())
                                .coerceIn(0.4f, 2.2f)
                        )
                        .fillMaxSize()
                        .onSizeChanged { tamanoLienzo = it }
                ) {
                    Image(
                        bitmap = imgBitmap,
                        contentDescription = "Vista previa",
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier.fillMaxSize()
                    )

                    // Capa de dibujo a mano alzada + marco de recorte
                    Canvas(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(modo, colorActivo, tamanoLienzo) {
                                if (modo == ModoEditorImagen.DIBUJAR) {
                                    detectDragGestures(
                                        onDragStart = { offset ->
                                            val norm = Offset(
                                                (offset.x / tamanoLienzo.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                (offset.y / tamanoLienzo.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            )
                                            trazoEnCurso = listOf(norm)
                                        },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            val norm = Offset(
                                                (change.position.x / tamanoLienzo.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                                                (change.position.y / tamanoLienzo.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                            )
                                            trazoEnCurso = trazoEnCurso + norm
                                        },
                                        onDragEnd = {
                                            if (trazoEnCurso.isNotEmpty()) {
                                                trazos = trazos + TrazoDibujo(trazoEnCurso, colorActivo)
                                                trazoEnCurso = emptyList()
                                            }
                                        },
                                        onDragCancel = { trazoEnCurso = emptyList() }
                                    )
                                } else if (modo == ModoEditorImagen.RECORTAR) {
                                    detectDragGestures(
                                        onDragStart = { inicio ->
                                            val w = tamanoLienzo.width.coerceAtLeast(1).toFloat()
                                            val h = tamanoLienzo.height.coerceAtLeast(1).toFloat()
                                            val px = inicio.x / w
                                            val py = inicio.y / h
                                            val tolX = (28.dp.toPx() / w).coerceIn(0.04f, 0.14f)
                                            val tolY = (28.dp.toPx() / h).coerceIn(0.04f, 0.14f)

                                            val cercaIzq = kotlin.math.abs(px - cropLeft) <= tolX && py in (cropTop - tolY)..(cropBottom + tolY)
                                            val cercaDer = kotlin.math.abs(px - cropRight) <= tolX && py in (cropTop - tolY)..(cropBottom + tolY)
                                            val cercaArr = kotlin.math.abs(py - cropTop) <= tolY && px in (cropLeft - tolX)..(cropRight + tolX)
                                            val cercaAba = kotlin.math.abs(py - cropBottom) <= tolY && px in (cropLeft - tolX)..(cropRight + tolX)

                                            var mask = 0
                                            if (cercaIzq) mask = mask or 1
                                            if (cercaDer && !cercaIzq) mask = mask or 2
                                            if (cercaArr) mask = mask or 4
                                            if (cercaAba && !cercaArr) mask = mask or 8

                                            // Si tocó dentro del cuadro (lejos de bordes/esquinas), solo mover el cuadro sin estirarlo
                                            if (mask == 0 && px in cropLeft..cropRight && py in cropTop..cropBottom) {
                                                mask = 16
                                            }
                                            arrastreRecorteMask = mask
                                        },
                                        onDragEnd = { arrastreRecorteMask = 0 },
                                        onDragCancel = { arrastreRecorteMask = 0 },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            val mask = arrastreRecorteMask
                                            if (mask == 0) return@detectDragGestures
                                            val w = tamanoLienzo.width.coerceAtLeast(1).toFloat()
                                            val h = tamanoLienzo.height.coerceAtLeast(1).toFloat()
                                            val dx = dragAmount.x / w
                                            val dy = dragAmount.y / h

                                            if (mask == 16) {
                                                val ancho = cropRight - cropLeft
                                                val alto = cropBottom - cropTop
                                                val nuevoLeft = (cropLeft + dx).coerceIn(0f, 1f - ancho)
                                                val nuevoTop = (cropTop + dy).coerceIn(0f, 1f - alto)
                                                cropLeft = nuevoLeft
                                                cropRight = nuevoLeft + ancho
                                                cropTop = nuevoTop
                                                cropBottom = nuevoTop + alto
                                            } else {
                                                if ((mask and 1) != 0) cropLeft = (cropLeft + dx).coerceIn(0f, cropRight - 0.15f)
                                                if ((mask and 2) != 0) cropRight = (cropRight + dx).coerceIn(cropLeft + 0.15f, 1f)
                                                if ((mask and 4) != 0) cropTop = (cropTop + dy).coerceIn(0f, cropBottom - 0.15f)
                                                if ((mask and 8) != 0) cropBottom = (cropBottom + dy).coerceIn(cropTop + 0.15f, 1f)
                                            }
                                        }
                                    )
                                }
                            }
                    ) {
                        val w = size.width
                        val h = size.height
                        fun dibujarTrazo(puntos: List<Offset>, c: Color) {
                            if (puntos.size < 2) return
                            val path = Path().apply {
                                moveTo(puntos.first().x * w, puntos.first().y * h)
                                for (i in 1 until puntos.size) {
                                    lineTo(puntos[i].x * w, puntos[i].y * h)
                                }
                            }
                            drawPath(
                                path = path,
                                color = c,
                                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        trazos.forEach { dibujarTrazo(it.puntosNorm, it.color) }
                        if (trazoEnCurso.isNotEmpty()) dibujarTrazo(trazoEnCurso, colorActivo)

                        if (modo == ModoEditorImagen.RECORTAR) {
                            val l = cropLeft * w
                            val t = cropTop * h
                            val r = cropRight * w
                            val b = cropBottom * h
                            drawRect(
                                color = Color.Black.copy(alpha = 0.55f),
                                topLeft = Offset.Zero,
                                size = Size(w, t)
                            )
                            drawRect(
                                color = Color.Black.copy(alpha = 0.55f),
                                topLeft = Offset(0f, b),
                                size = Size(w, h - b)
                            )
                            drawRect(
                                color = Color.Black.copy(alpha = 0.55f),
                                topLeft = Offset(0f, t),
                                size = Size(l, b - t)
                            )
                            drawRect(
                                color = Color.Black.copy(alpha = 0.55f),
                                topLeft = Offset(r, t),
                                size = Size(w - r, b - t)
                            )
                            drawRect(
                                color = Color.White,
                                topLeft = Offset(l, t),
                                size = Size(r - l, b - t),
                                style = Stroke(width = 2.dp.toPx())
                            )
                            // Guías sutiles de tercios y esquinas para indicar dónde mover vs redimensionar
                            val anchoRecorte = r - l
                            val altoRecorte = b - t
                            val guiaColor = Color.White.copy(alpha = 0.28f)
                            val grosorGuia = 0.8.dp.toPx()
                            drawLine(guiaColor, Offset(l + anchoRecorte / 3f, t), Offset(l + anchoRecorte / 3f, b), grosorGuia)
                            drawLine(guiaColor, Offset(l + anchoRecorte * 2f / 3f, t), Offset(l + anchoRecorte * 2f / 3f, b), grosorGuia)
                            drawLine(guiaColor, Offset(l, t + altoRecorte / 3f), Offset(r, t + altoRecorte / 3f), grosorGuia)
                            drawLine(guiaColor, Offset(l, t + altoRecorte * 2f / 3f), Offset(r, t + altoRecorte * 2f / 3f), grosorGuia)

                            val asa = 18.dp.toPx().coerceAtMost(minOf(anchoRecorte, altoRecorte) * 0.35f)
                            val grosorAsa = 3.5.dp.toPx()
                            // Esquina sup-izq
                            drawLine(Color.White, Offset(l, t), Offset(l + asa, t), grosorAsa, StrokeCap.Round)
                            drawLine(Color.White, Offset(l, t), Offset(l, t + asa), grosorAsa, StrokeCap.Round)
                            // Esquina sup-der
                            drawLine(Color.White, Offset(r, t), Offset(r - asa, t), grosorAsa, StrokeCap.Round)
                            drawLine(Color.White, Offset(r, t), Offset(r, t + asa), grosorAsa, StrokeCap.Round)
                            // Esquina inf-izq
                            drawLine(Color.White, Offset(l, b), Offset(l + asa, b), grosorAsa, StrokeCap.Round)
                            drawLine(Color.White, Offset(l, b), Offset(l, b - asa), grosorAsa, StrokeCap.Round)
                            // Esquina inf-der
                            drawLine(Color.White, Offset(r, b), Offset(r - asa, b), grosorAsa, StrokeCap.Round)
                            drawLine(Color.White, Offset(r, b), Offset(r, b - asa), grosorAsa, StrokeCap.Round)
                        }
                    }

                    // Anotaciones de texto movibles sobre la foto
                    textos.forEachIndexed { idx, item ->
                        Box(
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (item.posNorm.x * tamanoLienzo.width).roundToInt(),
                                        (item.posNorm.y * tamanoLienzo.height).roundToInt()
                                    )
                                }
                                .pointerInput(idx, tamanoLienzo) {
                                    detectDragGestures { change, dragAmount ->
                                        change.consume()
                                        val nx = (item.posNorm.x + dragAmount.x / tamanoLienzo.width.coerceAtLeast(1)).coerceIn(0.02f, 0.8f)
                                        val ny = (item.posNorm.y + dragAmount.y / tamanoLienzo.height.coerceAtLeast(1)).coerceIn(0.02f, 0.85f)
                                        textos = textos.toMutableList().also { list ->
                                            list[idx] = item.copy(posNorm = Offset(nx, ny))
                                        }
                                    }
                                }
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.55f))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = item.texto,
                                color = item.color,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // ── Barra inferior estilo WhatsApp: Explicación + Enviar ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xFF1C1C1E),
                    border = BorderStroke(0.6.dp, Color.White.copy(alpha = 0.16f)),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (explicacion.isEmpty()) {
                            Text(
                                text = "Agrega una explicación o comentario…",
                                color = Color.White.copy(alpha = 0.5f),
                                fontSize = 14.sp
                            )
                        }
                        val controllerEditorExp = LocalVioraKeyboardController.current
                        val estadoExplicacion = rememberTextoSincronizado(explicacion) { nuevo ->
                            if (nuevo.length <= 300) explicacion = nuevo
                        }
                        BasicTextFieldAutoAjustable(
                            value = estadoExplicacion.value,
                            onValueChange = { nuevo ->
                                val filtrado = if (nuevo.text.length <= 300) nuevo else nuevo.copy(text = nuevo.text.take(300))
                                estadoExplicacion.onValueChange(filtrado)
                                controllerEditorExp?.actualizarCursor(
                                    idCampo = "soporte_editor_explicacion",
                                    posicion = filtrado.selection.end,
                                    nuevoTexto = filtrado.text
                                )
                            },
                            textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                            cursorBrush = SolidColor(EstiloApple.acento),
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .visibleSobreTeclado(48.dp)
                                .vioraKeyboard(
                                    idCampo = "soporte_editor_explicacion",
                                    etiqueta = "Explicación de la captura",
                                    valorActual = estadoExplicacion.value.text,
                                    modo = ModoTecladoViora.ALFANUMERICO,
                                    placeholder = "Agrega una explicación o comentario…",
                                    longitudMaxima = 300,
                                    cursorInicial = estadoExplicacion.value.selection.end,
                                    alCambiarValor = { estadoExplicacion.onTextoDirecto(it.take(300)) }
                                )
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = EstiloApple.acento,
                    modifier = Modifier
                        .size(46.dp)
                        .toqueApple(enabled = !procesandoEnvio) {
                            procesandoEnvio = true
                            scope.launch {
                                val bytes = renderizarImagenFinalJpeg(bitmapActual, trazos, textos)
                                procesandoEnvio = false
                                if (bytes != null) {
                                    onEnviar(bytes, explicacion.trim())
                                }
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Enviar imagen",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (dialogoTextoAbierto) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.58f))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = EstiloApple.fondoTarjeta,
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    shadowElevation = 18.dp,
                    modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Texto sobre la imagen",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        )
                        val controllerEditorTxt = LocalVioraKeyboardController.current
                        val estadoTextoImg = rememberTextoSincronizado(borradorTextoImagen) { nuevo ->
                            if (nuevo.length <= 60) borradorTextoImagen = nuevo
                        }
                        OutlinedCajaTextoAutoAjustable(
                            value = estadoTextoImg.value,
                            onValueChange = { nuevo ->
                                val filtrado = if (nuevo.text.length <= 60) nuevo else nuevo.copy(text = nuevo.text.take(60))
                                estadoTextoImg.onValueChange(filtrado)
                                controllerEditorTxt?.actualizarCursor(
                                    idCampo = "soporte_editor_texto_imagen",
                                    posicion = filtrado.selection.end,
                                    nuevoTexto = filtrado.text
                                )
                            },
                            placeholder = "Ej. Lote dañado aquí",
                            textStyle = TextStyle(fontSize = 14.sp, color = FDColors.TextPrimary),
                            placeholderStyle = TextStyle(fontSize = 13.5.sp),
                            placeholderColor = FDColors.TextTertiary,
                            cursorColor = EstiloApple.acento,
                            containerColor = EstiloApple.fondoPista,
                            focusedBorderColor = EstiloApple.acento,
                            unfocusedBorderColor = FDColors.Border,
                            singleLine = true,
                            minHeight = 46.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .visibleSobreTeclado(46.dp),
                            campoModifier = Modifier.vioraKeyboard(
                                idCampo = "soporte_editor_texto_imagen",
                                etiqueta = "Texto sobre la imagen",
                                valorActual = estadoTextoImg.value.text,
                                modo = ModoTecladoViora.ALFANUMERICO,
                                placeholder = "Ej. Lote dañado aquí",
                                longitudMaxima = 60,
                                cursorInicial = estadoTextoImg.value.selection.end,
                                alCambiarValor = { estadoTextoImg.onTextoDirecto(it.take(60)) }
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TextButton(onClick = { dialogoTextoAbierto = false }) { Text("Cancelar") }
                            TextButton(onClick = {
                                val txt = borradorTextoImagen.trim()
                                if (txt.isNotEmpty()) {
                                    textos = textos + EtiquetaTextoImagen(
                                        texto = txt,
                                        posNorm = Offset(0.25f, 0.35f),
                                        color = colorActivo
                                    )
                                }
                                dialogoTextoAbierto = false
                            }) { Text("Agregar") }
                        }
                    }
                }
            }
        }
        }
        }
    }
}

@Composable
private fun BotonHerramientaEditor(
    icono: androidx.compose.ui.graphics.vector.ImageVector,
    activo: Boolean,
    descripcion: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (activo) EstiloApple.acento else Color.White.copy(alpha = 0.12f),
        modifier = Modifier
            .size(40.dp)
            .toqueApple(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = descripcion,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private suspend fun renderizarImagenFinalJpeg(
    base: Bitmap,
    trazos: List<TrazoDibujo>,
    textos: List<EtiquetaTextoImagen>
): ByteArray? = withContext(Dispatchers.Default) {
    try {
        val maxLado = 960
        val w = base.width
        val h = base.height
        val mayor = maxOf(w, h)
        val escalado = if (mayor > maxLado && mayor > 0) {
            val ratio = maxLado.toFloat() / mayor.toFloat()
            Bitmap.createScaledBitmap(
                base,
                (w * ratio).roundToInt().coerceAtLeast(1),
                (h * ratio).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            base.copy(Bitmap.Config.ARGB_8888, true)
        }
        val salida = if (escalado.isMutable) escalado else escalado.copy(Bitmap.Config.ARGB_8888, true)
        if (salida !== escalado && escalado !== base) escalado.recycle()

        val canvas = android.graphics.Canvas(salida)
        val cw = salida.width.toFloat()
        val ch = salida.height.toFloat()

        val paintTrazo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (cw * 0.009f).coerceIn(5f, 12f)
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        trazos.forEach { t ->
            if (t.puntosNorm.size >= 2) {
                paintTrazo.color = t.color.toArgb()
                val p = android.graphics.Path()
                p.moveTo(t.puntosNorm.first().x * cw, t.puntosNorm.first().y * ch)
                for (i in 1 until t.puntosNorm.size) {
                    p.lineTo(t.puntosNorm[i].x * cw, t.puntosNorm[i].y * ch)
                }
                canvas.drawPath(p, paintTrazo)
            }
        }

        val paintFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(165, 0, 0, 0)
        }
        val paintTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = (cw * 0.042f).coerceIn(26f, 44f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        textos.forEach { et ->
            paintTexto.color = et.color.toArgb()
            val x = et.posNorm.x * cw
            val y = et.posNorm.y * ch + paintTexto.textSize
            val anchoTxt = paintTexto.measureText(et.texto)
            canvas.drawRoundRect(
                x - 14f,
                y - paintTexto.textSize - 6f,
                x + anchoTxt + 14f,
                y + 12f,
                14f,
                14f,
                paintFondo
            )
            canvas.drawText(et.texto, x, y, paintTexto)
        }

        val bytes = ByteArrayOutputStream().use { out ->
            salida.compress(Bitmap.CompressFormat.JPEG, 84, out)
            out.toByteArray()
        }
        if (salida !== base) salida.recycle()
        bytes
    } catch (_: Exception) {
        null
    }
}
