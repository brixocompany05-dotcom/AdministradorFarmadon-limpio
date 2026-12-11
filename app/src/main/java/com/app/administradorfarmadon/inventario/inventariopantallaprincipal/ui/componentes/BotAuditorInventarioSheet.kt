package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import com.app.administradorfarmadon.compartido.ui.texto.BasicTextFieldAutoAjustable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorMesFlotanteApple
import androidx.compose.ui.graphics.vector.ImageVector
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.cantidadSugeridaCompra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.diasAutonomia
import java.util.Calendar
import java.util.Locale
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.runtime.DisposableEffect
import androidx.core.content.ContextCompat
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.VozVioraHelper
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import compose.icons.feathericons.ChevronUp
import compose.icons.feathericons.Search
import compose.icons.feathericons.Truck
import android.provider.OpenableColumns
import android.provider.Settings
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ModoTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.despejarTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.vioraKeyboard
import com.app.administradorfarmadon.inventario.compartido.ui.apple.visibleSobreTeclado
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.GeneradorReporteInventarioPdf
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.AccionesAuditorInventarioDatos
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ChatbotInventarioGemini
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.HallazgoInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.MensajeChatInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PropuestaAccionChatbot
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.ReporteAuditorInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.TipoAccionChatbot
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.TipoHallazgoInventario
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.CapacidadChatbot
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PermisosChatbot
import androidx.activity.compose.BackHandler
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowUp
import compose.icons.feathericons.Calendar
import compose.icons.feathericons.Camera
import compose.icons.feathericons.Check
import compose.icons.feathericons.ChevronDown
import compose.icons.feathericons.ChevronRight
import compose.icons.feathericons.Copy
import compose.icons.feathericons.Image
import compose.icons.feathericons.Paperclip
import compose.icons.feathericons.Plus
import compose.icons.feathericons.RefreshCw
import compose.icons.feathericons.Volume2
import compose.icons.feathericons.VolumeX
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Layers
import compose.icons.feathericons.Lock
import compose.icons.feathericons.Tag
import compose.icons.feathericons.TrendingDown
import compose.icons.feathericons.X
import compose.icons.feathericons.Zap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Asistente conversacional AI de Inventario (2026 · Apple Intelligence + M3E):
 * - Orbe iridiscente con halo rotatorio y anillo vivo de salud del catálogo.
 * - Respuestas enriquecidas con tarjetas interactivas de productos reales.
 * - Ejecución paso a paso con confirmación explícita y explosión GPU de partículas al completar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BotAuditorInventarioSheet(
    productos: List<PharmProduct>,
    reporte: ReporteAuditorInventario,
    onDismiss: () -> Unit,
    onAbrirProducto: (productId: String, tabInicial: Int, loteNumero: String?) -> Unit,
    onCatalogoActualizado: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val accionesDatos = remember { AccionesAuditorInventarioDatos() }
    val listState = rememberLazyListState()
    val briefingScrollState = rememberScrollState()
    val simbolo = remember { MonedaHelper.simboloMoneda() }

    val mensajes = remember {
        mutableStateListOf<MensajeChatInventario>().apply {
            addAll(ChatbotInventarioGemini.obtenerHistorialSesion(context))
        }
    }
    // Al entrar, las órdenes ya completadas se muestran quietas: la
    // explosión de celebración es solo para la que termina AHORA, jamás
    // se repite cada vez que se reabre el chat.
    val idsResueltasAlEntrar = remember { mensajes.filter { it.propuestaResuelta }.map { it.id }.toSet() }
    // Solo los mensajes que llegan con la hoja abierta se revelan de a
    // poco; los restaurados del historial se muestran completos al instante.
    val idsAlEntrar = remember { mensajes.map { it.id }.toSet() }
    // Se guarda al cambiar el tamaño o al cerrarse cualquier propuesta
    // (también una que ya no es el último mensaje): una propuesta resuelta
    // jamás vuelve a aparecer pendiente al reabrir el chat.
    val totalPropuestasCerradas = mensajes.count { it.propuestaResuelta || it.propuestaCancelada }
    LaunchedEffect(mensajes.size, totalPropuestasCerradas) {
        ChatbotInventarioGemini.guardarHistorialSesion(context, mensajes.toList())
    }

    val pdfsPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, Uri>() }
    val resultadosPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val seleccionadosPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, Set<String>>() }
    val cantidadesEditadasPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, Map<String, Int>>() }
    // Foto previa de cada lote operado (cantidad + número): habilita
    // ofrecer "Deshacer" en la tarjeta de resultado de esa orden.
    val stockPrevioPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, Pair<Double, String>>() }
    val enviarPedidoDirectoPorMensaje = remember { androidx.compose.runtime.mutableStateMapOf<String, Boolean>() }
    var textoEntrada by remember { mutableStateOf(TextFieldValue("")) }
    var imagenPendiente by remember { mutableStateOf<Bitmap?>(null) }
    var archivoAdjuntoNombre by remember { mutableStateOf<String?>(null) }
    var archivoAdjuntoTexto by remember { mutableStateOf<String?>(null) }
    var mostrarMenuAdjuntos by remember { mutableStateOf(false) }
    var escuchandoVoz by remember { mutableStateOf(false) }
    var enviarAlTerminarVoz by remember { mutableStateOf(false) }
    var cancelarVozPendiente by remember { mutableStateOf(false) }
    var pendienteAutoEnviarTexto by remember { mutableStateOf<String?>(null) }
    var nivelVozCrudo by remember { mutableFloatStateOf(0.12f) }
    val nivelVoz by animateFloatAsState(
        targetValue = if (escuchandoVoz) nivelVozCrudo else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "nivelVozAnimado"
    )
    var textoBaseAntesDeVoz by remember { mutableStateOf("") }
    var ultimoEnvioFuePorVoz by remember { mutableStateOf(false) }
    var vozRespuestaActiva by remember { mutableStateOf(VozVioraHelper.estaVozRespuestaActiva(context)) }
    val focusRequester = remember { FocusRequester() }
    val vozViora = remember { VozVioraHelper(context) }

    DisposableEffect(vozViora) {
        onDispose { vozViora.liberar() }
    }

    fun actualizarTextoConCursorAlFinal(nuevo: String) {
        textoEntrada = TextFieldValue(text = nuevo, selection = TextRange(nuevo.length))
    }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        if (speechRecognizer != null) {
            speechRecognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    escuchandoVoz = true
                    nivelVozCrudo = 0.16f
                }
                override fun onBeginningOfSpeech() {
                    nivelVozCrudo = 0.35f
                }
                override fun onRmsChanged(rmsdB: Float) {
                    val normalizado = ((rmsdB + 2f) / 12f).coerceIn(0.10f, 1f)
                    nivelVozCrudo = normalizado
                }
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    escuchandoVoz = false
                    nivelVozCrudo = 0f
                }
                override fun onError(error: Int) {
                    escuchandoVoz = false
                    nivelVozCrudo = 0f
                    if (cancelarVozPendiente) {
                        cancelarVozPendiente = false
                        enviarAlTerminarVoz = false
                        return
                    }
                    if (enviarAlTerminarVoz) {
                        enviarAlTerminarVoz = false
                        val actual = textoEntrada.text.trim()
                        if (actual.isNotBlank()) {
                            pendienteAutoEnviarTexto = actual
                        }
                    }
                }
                override fun onResults(results: Bundle?) {
                    escuchandoVoz = false
                    nivelVozCrudo = 0f
                    if (cancelarVozPendiente) {
                        cancelarVozPendiente = false
                        enviarAlTerminarVoz = false
                        return
                    }
                    enviarAlTerminarVoz = false
                    val dicho = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    val combinado = if (dicho.isNotBlank()) {
                        if (textoBaseAntesDeVoz.isBlank()) dicho else "$textoBaseAntesDeVoz $dicho"
                    } else {
                        textoEntrada.text.trim()
                    }
                    if (combinado.isNotBlank()) {
                        textoEntrada = TextFieldValue("")
                        pendienteAutoEnviarTexto = combinado
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    if (cancelarVozPendiente) return
                    val parcial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()?.trim().orEmpty()
                    if (parcial.isNotBlank()) {
                        val combinado = if (textoBaseAntesDeVoz.isBlank()) parcial else "$textoBaseAntesDeVoz $parcial"
                        actualizarTextoConCursorAlFinal(combinado)
                    }
                }
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    fun iniciarEscuchaInApp() {
        val sr = speechRecognizer ?: return
        vozViora.detener()
        cancelarVozPendiente = false
        enviarAlTerminarVoz = false
        ultimoEnvioFuePorVoz = true
        textoBaseAntesDeVoz = textoEntrada.text.trim()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-PE")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        escuchandoVoz = true
        runCatching { sr.startListening(intent) }.onFailure { escuchandoVoz = false }
    }

    val permisoMicrofonoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { concedido ->
        if (concedido) {
            iniciarEscuchaInApp()
        }
    }
    var escribiendoRespuesta by remember { mutableStateOf(false) }
    var ejecutandoPropuestaId by remember { mutableStateOf<String?>(null) }
    // Expresión viva de la mascota: se alegra un par de segundos al
    // completar una orden; el resto lo manda el estado del chat.
    var expresionFeliz by remember { mutableStateOf(false) }
    fun marcarFeliz() {
        expresionFeliz = true
        scope.launch {
            delay(2200L)
            expresionFeliz = false
        }
    }
    val expresionActual = when {
        ejecutandoPropuestaId != null -> ExpresionMascota.TRABAJANDO
        escribiendoRespuesta -> ExpresionMascota.PENSANDO
        expresionFeliz -> ExpresionMascota.FELIZ
        reporte.hallazgos.isNotEmpty() -> ExpresionMascota.PREOCUPADO
        else -> ExpresionMascota.NORMAL
    }
    var pasoEjecucion by remember { mutableStateOf("") }
    var errorAccion by remember { mutableStateOf<String?>(null) }
    var selectorFechaDestino by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    LaunchedEffect(Unit) {
        delay(140)
        runCatching { focusRequester.requestFocus() }
    }

    val selectorFoto = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val bmp = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        val original = BitmapFactory.decodeStream(stream) ?: return@use null
                        val maxDim = maxOf(original.width, original.height)
                        if (maxDim > 1024) {
                            val ratio = 1024f / maxDim
                            Bitmap.createScaledBitmap(
                                original,
                                (original.width * ratio).toInt().coerceAtLeast(1),
                                (original.height * ratio).toInt().coerceAtLeast(1),
                                true
                            )
                        } else original
                    }
                }.getOrNull()
                withContext(Dispatchers.Main) {
                    if (bmp != null) imagenPendiente = bmp
                }
            }
        }
    }

    val selectorCamara = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bmp ->
        if (bmp != null) {
            imagenPendiente = bmp
        }
    }

    val selectorArchivo = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri).orEmpty()
                val nombre = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: uri.lastPathSegment ?: "archivo"

                if (mime.startsWith("image/")) {
                    val bmp = runCatching {
                        resolver.openInputStream(uri)?.use { stream ->
                            val original = BitmapFactory.decodeStream(stream) ?: return@use null
                            val maxDim = maxOf(original.width, original.height)
                            if (maxDim > 1024) {
                                val ratio = 1024f / maxDim
                                Bitmap.createScaledBitmap(
                                    original,
                                    (original.width * ratio).toInt().coerceAtLeast(1),
                                    (original.height * ratio).toInt().coerceAtLeast(1),
                                    true
                                )
                            } else original
                        }
                    }.getOrNull()
                    withContext(Dispatchers.Main) {
                        if (bmp != null) imagenPendiente = bmp
                    }
                } else {
                    val contenidoTexto = runCatching {
                        resolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
                            val raw = reader.readText().take(3500)
                            if (raw.count { it.code < 9 || it == '\uFFFD' } > 20) "" else raw
                        }
                    }.getOrNull().orEmpty()
                    withContext(Dispatchers.Main) {
                        archivoAdjuntoNombre = nombre
                        archivoAdjuntoTexto = contenidoTexto.ifBlank { null }
                    }
                }
            }
        }
    }

    // Al reabrir el chat con historial previo, posiciona de inmediato en el mensaje más reciente
    LaunchedEffect(Unit) {
        if (mensajes.isNotEmpty()) {
            listState.scrollToItem(mensajes.size)
        }
    }

    val densidadChat = androidx.compose.ui.platform.LocalDensity.current

    /**
     * Baja hasta el final (tanto en el resumen inicial como en el historial de mensajes)
     * dejando siempre visible el último elemento justo encima de la barra de entrada.
     */
    suspend fun bajarAlFinal(suave: Boolean = true) {
        if (mensajes.isEmpty()) {
            val destino = briefingScrollState.maxValue
            if (suave) {
                briefingScrollState.animateScrollTo(destino)
            } else {
                briefingScrollState.scrollTo(destino)
            }
            return
        }
        val total = listState.layoutInfo.totalItemsCount
        if (total == 0) return
        val ultimoIndex = total - 1
        if (suave) {
            listState.animateScrollToItem(ultimoIndex, scrollOffset = 100_000)
        } else {
            listState.scrollToItem(ultimoIndex, scrollOffset = 100_000)
        }
        kotlinx.coroutines.yield()
        val totalTrasLayout = listState.layoutInfo.totalItemsCount
        if (totalTrasLayout > 0) {
            listState.scrollToItem(totalTrasLayout - 1, scrollOffset = 100_000)
        }
    }

    val ultimoMensajeId = mensajes.lastOrNull()?.id.orEmpty()
    LaunchedEffect(mensajes.size, ultimoMensajeId, escribiendoRespuesta) {
        if (mensajes.isNotEmpty()) {
            // Al enviar, mientras responde o al recibir respuesta siempre acompaña al último mensaje.
            kotlinx.coroutines.yield()
            bajarAlFinal(suave = true)
        }
    }

    val cAzul = EstiloApple.acento
    val cVioleta = Color(0xFF8B5CF6)
    val cCyan = Color(0xFF06B6D4)

    // Sin transición infinita global: cada animación vive solo donde se ve
    // (orbe de bienvenida / onda de "pensando"). En reposo y en scroll el
    // chat no redibuja nada por su cuenta: scroll ligero, sin tirones.

    /**
     * "Resuelve todo": aplica en orden solo lo automático y seguro (pausar
     * fichas de prueba/duplicadas, unificar categorías, retirar vencidos y
     * cargar el pedido de agotados/por acabarse), cada paso por su puerta
     * canónica. Lo que necesita criterio humano (precio, retenidos) NO se
     * toca: se reporta al final. Nada se afirma hecho hasta que su paso
     * commitea, con los mismos candados que una orden normal.
     */
    fun resolverTodo() {
        if (ejecutandoPropuestaId != null) return
        ejecutandoPropuestaId = "resolver_todo"
        escribiendoRespuesta = true
        scope.launch {
            val hechos = mutableListOf<String>()
            // Cada paso pide su permiso: lo que el rol no trae asignado no
            // se toca y se reporta como omitido, jamás como hecho.
            val omitidos = mutableListOf<String>()
            val puedeCostos = PermisosChatbot.puedeCostos()
            val tieneCompras = PermisosChatbot.tieneModulo(PermisosChatbot.MODULO_COMPRAS)
            try {
                val aPausar = reporte.hallazgos
                    .filter {
                        it.puedeCorregirAuto && (
                            it.tipo == TipoHallazgoInventario.PRODUCTO_PRUEBA ||
                                it.tipo == TipoHallazgoInventario.PRODUCTO_DUPLICADO
                            )
                    }
                    .flatMap { it.idsAfectados }.distinct()
                if (aPausar.isNotEmpty() && puedeCostos) {
                    accionesDatos.pausarProductos(aPausar)
                        .onSuccess { hechos += "Pausé ${aPausar.size} ficha(s) de prueba que ensuciaban la lista" }
                        .onFailure { hechos += "No pude pausar las fichas de prueba" }
                } else if (aPausar.isNotEmpty()) {
                    omitidos += "pausar fichas de prueba/duplicadas"
                }
                val aUnificar = reporte.hallazgos
                    .filter { it.puedeCorregirAuto && it.tipo == TipoHallazgoInventario.CATEGORIA_DUPLICADA }
                if (puedeCostos) {
                    aUnificar.forEach { h ->
                        accionesDatos.unificarCategoria(h.idsAfectados, h.valorNuevo)
                            .onSuccess { hechos += "Unifiqué la categoría duplicada a ${h.valorNuevo}" }
                            .onFailure { hechos += "No pude unificar una categoría duplicada" }
                    }
                } else if (aUnificar.isNotEmpty()) {
                    omitidos += "unificar categorías duplicadas"
                }
                val vencidos = productos.filter { it.activo }.flatMap { p ->
                    p.lotes.filter { it.cantidad > 0.001 }.mapNotNull { lote ->
                        val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
                        if (dias != null && dias < 0) p to lote else null
                    }
                }
                if (puedeCostos) {
                    for ((p, lote) in vencidos) {
                        accionesDatos.sacarStockLote(p.id, lote.numero, lote.cantidad, "Vencido")
                            .onSuccess { hechos += "Retiré el lote vencido ${lote.numero} de ${p.name}" }
                            .onFailure { hechos += "No pude retirar el lote ${lote.numero} de ${p.name}" }
                    }
                } else if (vencidos.isNotEmpty()) {
                    omitidos += "retirar ${vencidos.size} lote(s) vencido(s)"
                }
                val conProv = productos.filter { p ->
                    p.activo &&
                        (p.proveedorId.isNotBlank() ||
                            (p.proveedor.isNotBlank() && !p.proveedor.equals("Sin Proveedor", ignoreCase = true))) &&
                        (p.stockFisico <= 0.001 || ((p.diasAutonomia ?: Int.MAX_VALUE) <= 7))
                }
                if (conProv.isNotEmpty() && tieneCompras) {
                    val cant = conProv.associate { p ->
                        p.id to (p.cantidadSugeridaCompra ?: maxOf(1, p.minStock - p.stock))
                    }
                    accionesDatos.armarPedidoProductos(conProv, cant, false)
                        .onSuccess { hechos += it }
                        .onFailure { hechos += "No pude cargar el pedido" }
                } else if (conProv.isNotEmpty()) {
                    omitidos += "cargar el pedido (módulo de Compras)"
                }
                val manuales = productos.count { it.activo && it.salePrice <= 0.001 } +
                    productos.count { it.activo && it.stockBloqueado > 0 }
                val texto = buildString {
                    if (hechos.isEmpty()) {
                        append("Revisé todo y no había nada automático por resolver.")
                    } else {
                        append("Listo, me encargué de lo automático:")
                        hechos.forEach { append("\n• $it") }
                    }
                    if (manuales > 0) {
                        append("\nQuedan $manuales para ti: el precio y lo retenido no los toco sin tu criterio.")
                    }
                    if (omitidos.isNotEmpty()) {
                        append("\nSin tu permiso no toqué: ${omitidos.joinToString(", ")}.")
                    }
                }
                mensajes += MensajeChatInventario(
                    id = "bot_todo_${System.currentTimeMillis()}",
                    esUsuario = false,
                    texto = texto,
                    textoVoz = texto
                )
                if (hechos.isNotEmpty()) marcarFeliz()
                onCatalogoActualizado()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                mensajes += MensajeChatInventario(
                    id = "bot_todo_err_${System.currentTimeMillis()}",
                    esUsuario = false,
                    texto = "Me quedé a mitad de camino y no quiero afirmar nada que no se haya guardado. Revisa el inventario y dime de nuevo."
                )
            } finally {
                ejecutandoPropuestaId = null
                escribiendoRespuesta = false
            }
        }
    }

    fun enviarMensaje(texto: String) {
        val limpio = texto.trim()
        val foto = imagenPendiente
        val nombreDoc = archivoAdjuntoNombre
        val textoDoc = archivoAdjuntoTexto
        if ((limpio.isBlank() && foto == null && nombreDoc == null) || escribiendoRespuesta) return
        // Nada nuevo mientras una orden se está aplicando: la conversación
        // espera a que la acción termine para no cruzar contextos.
        if (ejecutandoPropuestaId != null) return
        textoEntrada = TextFieldValue("")
        imagenPendiente = null
        archivoAdjuntoNombre = null
        archivoAdjuntoTexto = null
        errorAccion = null
        val mensajeParaUsuario = buildString {
            if (limpio.isNotBlank()) append(limpio)
            if (nombreDoc != null) {
                if (isNotEmpty()) append("\n")
                append("Archivo adjunto: $nombreDoc")
            }
        }.ifBlank { "Foto adjunta para revisar" }
        val consultaParaBot = buildString {
            append(limpio.ifBlank { "Revisa el archivo o foto adjunta y explícame qué ves o qué recomiendas." })
            if (nombreDoc != null) {
                append("\n\n[Archivo adjunto: $nombreDoc]")
                if (!textoDoc.isNullOrBlank()) {
                    append("\nContenido:\n$textoDoc")
                }
            }
        }
        val historialPrevio = mensajes.toList()
        mensajes += MensajeChatInventario(
            id = "usr_${System.currentTimeMillis()}",
            esUsuario = true,
            texto = mensajeParaUsuario,
            imagenAdjunta = foto
        )
        escribiendoRespuesta = true
        // "Resuelve todo" (texto o botón) va directo al motor, sin pasar por
        // la nube: la orden ya es completa en sí misma.
        val textoNorm = limpio.lowercase()
        if ((textoNorm.contains("resuelve") || textoNorm.contains("resolvelo")) && textoNorm.contains("todo")) {
            resolverTodo()
            return
        }
        scope.launch {
            val fuePorVoz = ultimoEnvioFuePorVoz
            ultimoEnvioFuePorVoz = false
            val resp = ChatbotInventarioGemini.responder(
                mensajeUsuario = consultaParaBot,
                historial = historialPrevio,
                productos = productos,
                reporte = reporte,
                imagenAdjunta = foto
            )
            if (vozRespuestaActiva && fuePorVoz) {
                var revelado = false
                fun revelarRespuesta() {
                    if (!revelado) {
                        revelado = true
                        mensajes += resp
                        escribiendoRespuesta = false
                    }
                }
                vozViora.hablar(resp.textoVoz.ifBlank { resp.texto }) {
                    revelarRespuesta()
                }
                scope.launch {
                    delay(3500)
                    revelarRespuesta()
                }
            } else {
                mensajes += resp
                escribiendoRespuesta = false
            }
        }
    }

    LaunchedEffect(pendienteAutoEnviarTexto) {
        val aEnviar = pendienteAutoEnviarTexto ?: return@LaunchedEffect
        pendienteAutoEnviarTexto = null
        if (aEnviar.isNotBlank()) {
            enviarMensaje(aEnviar)
        }
    }

    fun confirmarPropuesta(
        mensajeId: String,
        propuestaOriginal: PropuestaAccionChatbot
    ) {
        if (ejecutandoPropuestaId != null) return
        // Una propuesta ya resuelta o cancelada nunca se ejecuta otra vez.
        val mensajeActual = mensajes.firstOrNull { it.id == mensajeId }
        if (mensajeActual?.propuestaResuelta == true || mensajeActual?.propuestaCancelada == true) return
        val seleccion = seleccionadosPorMensaje[mensajeId]
        val idsElegidos = if (seleccion != null) {
            propuestaOriginal.idsProductos.filter { it in seleccion }
        } else {
            propuestaOriginal.idsProductos
        }
        val propuesta = if (idsElegidos.isNotEmpty() && idsElegidos != propuestaOriginal.idsProductos) {
            val nombresElegidos = idsElegidos.mapNotNull { id -> productos.firstOrNull { it.id == id }?.name }
            propuestaOriginal.copy(
                idsProductos = idsElegidos,
                nombresProductos = nombresElegidos
            )
        } else {
            propuestaOriginal
        }
        // Candado duro de rol: ni el toque ni la auto-ejecución pasan si la
        // acción excede el módulo/permiso de la persona. Se cierra la
        // tarjeta con el motivo, jamás se llama a la puerta de datos.
        if (!PermisosChatbot.tieneCapacidadSesion(propuesta.tipo)) {
            val capacidad = PermisosChatbot.capacidadParaAccion(propuesta.tipo)
            resultadosPorMensaje[mensajeId] = PermisosChatbot.mensajeSinPermiso(capacidad)
            val idx = mensajes.indexOfFirst { it.id == mensajeId }
            if (idx >= 0) {
                mensajes[idx] = mensajes[idx].copy(propuestaResuelta = true)
            }
            return
        }
        if (propuesta.tipo != TipoAccionChatbot.ENVIAR_WHATSAPP && propuesta.idsProductos.isEmpty()) return
        if (propuesta.tipo == TipoAccionChatbot.ABRIR_PRODUCTO) {
            propuesta.idsProductos.firstOrNull()?.let { pid ->
                onAbrirProducto(pid, propuesta.tabDestino, propuesta.loteNumero.ifBlank { null })
            }
            return
        }
        // Ticket estable de ESTA propuesta con ESTE contenido: si el
        // intento se corta o se reintenta, la puerta canónica responde
        // "ya aplicada" sin duplicar stock, kardex ni pedido. Si la
        // persona cambia selección o cantidades, la huella cambia y es
        // una operación nueva (correcto).
        val cantidadesHuella = if (propuesta.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
            (propuesta.cantidadesPorId + cantidadesEditadasPorMensaje[mensajeId].orEmpty())
                .entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
        } else ""
        val huellaOp = listOf(
            propuesta.tipo.name,
            propuesta.idsProductos.joinToString(","),
            propuesta.loteNumero,
            propuesta.cantidadRetener,
            propuesta.stockObjetivo,
            propuesta.cantidadSalida,
            propuesta.cantidadOperacion,
            propuesta.valorNuevo,
            propuesta.proveedorId,
            propuesta.minimoNuevo,
            propuesta.precioNuevo,
            propuesta.nuevoVencimiento,
            propuesta.nuevoLoteNumero,
            propuesta.tipoDetalle,
            cantidadesHuella
        ).joinToString("|")
        val operacionEstable = "chat_${mensajeId}_${(huellaOp.hashCode().toUInt()).toString(36)}"
        // Foto previa del lote antes de tocarlo: si la orden fue un error,
        // la tarjeta de resultado ofrecerá deshacerla con su inverso exacto.
        val prodPrevio = productos.firstOrNull { it.id == propuesta.idsProductos.firstOrNull() }
        val loteExacto = prodPrevio?.lotes?.firstOrNull {
            it.numero.equals(propuesta.loteNumero.trim(), ignoreCase = true)
        }
        when {
            loteExacto != null ->
                stockPrevioPorMensaje[mensajeId] = loteExacto.cantidad to loteExacto.numero
            propuesta.tipo == TipoAccionChatbot.INGRESAR_SIN_COMPRA && propuesta.loteNumero.isNotBlank() ->
                stockPrevioPorMensaje[mensajeId] = 0.0 to propuesta.loteNumero
            propuesta.loteNumero.isBlank() -> prodPrevio?.lotes?.firstOrNull()?.let {
                stockPrevioPorMensaje[mensajeId] = it.cantidad to it.numero
            }
        }
        errorAccion = null
        ejecutandoPropuestaId = mensajeId
        scope.launch {
          try {
            pasoEjecucion = "Verificando ${propuesta.idsProductos.size} registro(s) en esta sede…"
            delay(260)
            pasoEjecucion = when (propuesta.tipo) {
                TipoAccionChatbot.PAUSAR_PRODUCTOS -> "Pausando fichas seleccionadas…"
                TipoAccionChatbot.UNIFICAR_CATEGORIA -> "Unificando categoría a \"${propuesta.valorNuevo}\"…"
                TipoAccionChatbot.GENERAR_REPORTE_PDF -> "Generando reporte PDF…"
                TipoAccionChatbot.ENVIAR_WHATSAPP -> "Preparando envío por WhatsApp…"
                TipoAccionChatbot.ARMAR_PEDIDO -> "Cargando pedido al carrito de compras…"
                TipoAccionChatbot.RETENER_LOTE -> "Reteniendo unidades del lote…"
                TipoAccionChatbot.LIBERAR_LOTE -> "Liberando el lote retenido…"
                TipoAccionChatbot.PRIORIZAR_LOTE -> "Priorizando lote en cola de salida…"
                TipoAccionChatbot.DAR_DE_BAJA_LOTE -> "Registrando baja del lote…"
                TipoAccionChatbot.ASIGNAR_PROVEEDOR -> "Asignando proveedor habitual…"
                TipoAccionChatbot.CREAR_PROVEEDOR -> "Creando proveedor y asignándolo…"
                TipoAccionChatbot.ACTUALIZAR_MINIMO -> "Actualizando stock mínimo…"
                TipoAccionChatbot.ACTUALIZAR_PRECIO -> "Actualizando precio de venta…"
                TipoAccionChatbot.AJUSTAR_STOCK -> "Aplicando ajuste de conteo en el lote…"
                TipoAccionChatbot.SACAR_STOCK -> "Registrando salida física del lote…"
                TipoAccionChatbot.ELIMINAR_LOTE -> "Eliminando lote y actualizando kardex…"
                TipoAccionChatbot.REACTIVAR_PRODUCTOS -> "Reactivando fichas seleccionadas…"
                TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE -> "Actualizando fecha de vencimiento…"
                TipoAccionChatbot.INGRESAR_SIN_COMPRA -> "Registrando ingreso sin compra…"
                TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR -> "Registrando devolución al proveedor…"
                TipoAccionChatbot.CANJEAR_LOTE -> "Registrando canje de lote…"
                TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR -> "Cerrando reclamo con proveedor…"
                TipoAccionChatbot.EDITAR_PRESENTACION -> "Actualizando presentación del producto…"
                else -> "Aplicando cambios…"
            }
            val res = when (propuesta.tipo) {
                TipoAccionChatbot.PAUSAR_PRODUCTOS ->
                    accionesDatos.pausarProductos(propuesta.idsProductos)
                TipoAccionChatbot.UNIFICAR_CATEGORIA ->
                    accionesDatos.unificarCategoria(propuesta.idsProductos, propuesta.valorNuevo)
                TipoAccionChatbot.GENERAR_REPORTE_PDF -> {
                    val listaPdf = productos.filter { it.id in propuesta.idsProductos }
                        .ifEmpty { productos.filter { it.activo } }
                    val pdfRes = GeneradorReporteInventarioPdf.generar(
                        context = context,
                        titulo = propuesta.valorNuevo.ifBlank { "Reporte de inventario" },
                        productos = listaPdf
                    )
                    pdfRes.map { info ->
                        pdfsPorMensaje[mensajeId] = info.uri
                    }
                }
                TipoAccionChatbot.ENVIAR_WHATSAPP -> {
                    if (propuesta.idsProductos.isNotEmpty()) {
                        val listaPdf = productos.filter { it.id in propuesta.idsProductos }
                        val pdfRes = GeneradorReporteInventarioPdf.generar(
                            context = context,
                            titulo = "Reporte de inventario",
                            productos = listaPdf
                        )
                        pdfRes.map { info ->
                            pdfsPorMensaje[mensajeId] = info.uri
                            GeneradorReporteInventarioPdf.compartirPdf(
                                context = context,
                                uri = info.uri,
                                titulo = propuesta.valorNuevo,
                                soloWhatsApp = true
                            )
                        }
                    } else {
                        GeneradorReporteInventarioPdf.enviarTextoPorWhatsApp(context, propuesta.valorNuevo)
                        Result.success(Unit)
                    }
                }
                TipoAccionChatbot.ARMAR_PEDIDO -> {
                    val idsElegidos = seleccionadosPorMensaje[mensajeId] ?: propuesta.idsProductos.toSet()
                    val listaPedido = productos.filter { it.id in idsElegidos }
                    val cantidadesFinales = propuesta.cantidadesPorId + cantidadesEditadasPorMensaje[mensajeId].orEmpty()
                    val enviarDirecto = enviarPedidoDirectoPorMensaje[mensajeId] == true
                    accionesDatos.armarPedidoProductos(listaPedido, cantidadesFinales, enviarDirecto, operacionEstable)
                        .map { detalle ->
                            resultadosPorMensaje[mensajeId] = detalle
                        }
                }
                TipoAccionChatbot.RETENER_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.retenerLoteCuarentena(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        cantidad = propuesta.cantidadRetener,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.LIBERAR_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.liberarLoteCuarentena(pid, propuesta.loteNumero, operacionEstable)
                }
                TipoAccionChatbot.PRIORIZAR_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.priorizarLote(pid, propuesta.loteNumero)
                }
                TipoAccionChatbot.DAR_DE_BAJA_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.darDeBajaLote(pid, propuesta.loteNumero, operacionEstable)
                }
                TipoAccionChatbot.ASIGNAR_PROVEEDOR -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.asignarProveedor(pid, propuesta.proveedorId, propuesta.valorNuevo)
                }
                TipoAccionChatbot.CREAR_PROVEEDOR -> {
                    accionesDatos.crearProveedorYAsignar(
                        nombre = propuesta.valorNuevo,
                        documentoFiscal = propuesta.proveedorRuc,
                        telefono = propuesta.proveedorTelefono,
                        correo = propuesta.proveedorCorreo,
                        productIds = propuesta.idsProductos,
                        productos = productos
                    ).map { detalle ->
                        resultadosPorMensaje[mensajeId] = detalle
                    }
                }
                TipoAccionChatbot.ACTUALIZAR_MINIMO -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.actualizarStockMinimo(pid, propuesta.minimoNuevo)
                }
                TipoAccionChatbot.ACTUALIZAR_PRECIO -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.actualizarPrecioVenta(pid, propuesta.precioNuevo, propuesta.valorNuevo)
                }
                TipoAccionChatbot.AJUSTAR_STOCK -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.ajustarConteoLote(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        nuevoStock = propuesta.stockObjetivo,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.SACAR_STOCK -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.sacarStockLote(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        cantidad = propuesta.cantidadSalida,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.ELIMINAR_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.eliminarLoteCompleto(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.REACTIVAR_PRODUCTOS ->
                    accionesDatos.reactivarProductos(propuesta.idsProductos)
                TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.corregirVencimientoLote(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        nuevoVencimiento = propuesta.nuevoVencimiento,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.INGRESAR_SIN_COMPRA -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.ingresarSinCompraLote(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        vencimiento = propuesta.nuevoVencimiento,
                        cantidad = propuesta.cantidadOperacion,
                        tipoIngreso = propuesta.tipoDetalle,
                        motivo = propuesta.valorNuevo,
                        operacionIdEstable = operacionEstable,
                        costoUnitarioBase = propuesta.costoUnitarioBase
                    )
                }
                TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.devolverLoteProveedor(
                        productId = pid,
                        loteNumero = propuesta.loteNumero,
                        cantidad = propuesta.cantidadOperacion,
                        motivo = propuesta.valorNuevo,
                        modalidadCompensacion = propuesta.tipoDetalle,
                        guiaRetiro = propuesta.guiaDocumento,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.CANJEAR_LOTE -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.canjearLoteProveedor(
                        productId = pid,
                        loteOrigenNumero = propuesta.loteNumero,
                        cantidad = propuesta.cantidadOperacion,
                        nuevoLoteNumero = propuesta.nuevoLoteNumero,
                        nuevoVencimiento = propuesta.nuevoVencimiento,
                        motivo = propuesta.valorNuevo,
                        guiaCanje = propuesta.guiaDocumento,
                        operacionIdEstable = operacionEstable
                    )
                }
                TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.resolverReclamoProveedor(
                        productId = pid,
                        reclamoId = propuesta.reclamoId,
                        loteNumero = propuesta.loteNumero,
                        resolucion = propuesta.tipoDetalle,
                        notaCreditoNumero = propuesta.guiaDocumento,
                        detalle = propuesta.valorNuevo
                    )
                }
                TipoAccionChatbot.EDITAR_PRESENTACION -> {
                    val pid = propuesta.idsProductos.firstOrNull().orEmpty()
                    accionesDatos.editarPresentacionProducto(
                        productId = pid,
                        presentacionObjetivo = propuesta.tipoDetalle,
                        nuevoNombre = propuesta.valorNuevo,
                        nuevoEmpaque = propuesta.nuevoEmpaque,
                        nuevoContenido = propuesta.cantidadOperacion,
                        nuevaUnidad = propuesta.nuevaUnidad
                    )
                }
                else -> Result.success(Unit)
            }
            if (res.isSuccess) {
                val idx = mensajes.indexOfFirst { it.id == mensajeId }
                if (idx >= 0) {
                    mensajes[idx] = mensajes[idx].copy(propuestaResuelta = true)
                    marcarFeliz()
                }
                if (propuesta.tipo == TipoAccionChatbot.ARMAR_PEDIDO || propuesta.tipo == TipoAccionChatbot.CREAR_PROVEEDOR) {
                    val detallePedido = (res.getOrNull() as? String).orEmpty()
                    if (detallePedido.isNotBlank()) {
                        resultadosPorMensaje[mensajeId] = detallePedido
                    }
                } else if (propuesta.tipo == TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR) {
                    resultadosPorMensaje[mensajeId] =
                        "Quedó registrado en Reclamos al proveedor (Pendiente). Cuando llegue la respuesta del proveedor, pídeme cerrar el reclamo aquí o ábrelo en la ficha del producto."
                } else if (propuesta.tipo == TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR) {
                    resultadosPorMensaje[mensajeId] =
                        "Reclamo cerrado y actualizado en el expediente del proveedor."
                }
                if (propuesta.tipo == TipoAccionChatbot.PAUSAR_PRODUCTOS ||
                    propuesta.tipo == TipoAccionChatbot.UNIFICAR_CATEGORIA ||
                    propuesta.tipo == TipoAccionChatbot.RETENER_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.LIBERAR_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.PRIORIZAR_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.DAR_DE_BAJA_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.ASIGNAR_PROVEEDOR ||
                    propuesta.tipo == TipoAccionChatbot.CREAR_PROVEEDOR ||
                    propuesta.tipo == TipoAccionChatbot.ACTUALIZAR_MINIMO ||
                    propuesta.tipo == TipoAccionChatbot.ACTUALIZAR_PRECIO ||
                    propuesta.tipo == TipoAccionChatbot.AJUSTAR_STOCK ||
                    propuesta.tipo == TipoAccionChatbot.SACAR_STOCK ||
                    propuesta.tipo == TipoAccionChatbot.ELIMINAR_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.REACTIVAR_PRODUCTOS ||
                    propuesta.tipo == TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.INGRESAR_SIN_COMPRA ||
                    propuesta.tipo == TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR ||
                    propuesta.tipo == TipoAccionChatbot.CANJEAR_LOTE ||
                    propuesta.tipo == TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR ||
                    propuesta.tipo == TipoAccionChatbot.EDITAR_PRESENTACION
                ) {
                    onCatalogoActualizado()
                }
            } else {
                errorAccion = res.exceptionOrNull()?.localizedMessage ?: "No se pudo aplicar el cambio."
            }
          } catch (e: kotlinx.coroutines.CancellationException) {
              throw e
          } catch (e: Exception) {
              errorAccion = e.localizedMessage ?: "No se pudo aplicar el cambio. Inténtalo de nuevo."
          } finally {
              // Siempre se libera el candado: ningún fallo deja el chat trabado.
              ejecutandoPropuestaId = null
              pasoEjecucion = ""
          }
        }
    }

    fun cancelarPropuesta(mensajeId: String) {
        // Cancelar solo vale antes de ejecutar; a mitad de camino la orden
        // ya va en curso y debe terminar para no dejarla a medias.
        if (ejecutandoPropuestaId == mensajeId) return
        val idx = mensajes.indexOfFirst { it.id == mensajeId }
        if (idx >= 0) {
            mensajes[idx] = mensajes[idx].copy(propuestaCancelada = true)
        }
    }

    // Órdenes directas reversibles (pausar/reactivar/priorizar): la propuesta
    // válida de una respuesta NUEVA se ejecuta al instante — se deshacen con
    // un toque. Todo lo demás (stock, lotes, precios, pedidos, proveedores)
    // espera el toque Aplicar en su tarjeta: si el modelo interpretó mal un
    // lote o una cantidad, nada se aplica hasta que la persona lo ve. Si la
    // ejecución falla, la tarjeta queda pendiente con su botón para reintentar
    // (el ticket estable evita duplicar al reintentar). Al reabrir el chat,
    // la última conversación no se ejecuta sola: queda marcada.
    var ultimaAutoEjecutadaId by remember { mutableStateOf(mensajes.lastOrNull()?.id) }
    LaunchedEffect(mensajes.lastOrNull()?.id) {
        val ultimo = mensajes.lastOrNull() ?: return@LaunchedEffect
        val prop = ultimo.propuesta ?: return@LaunchedEffect
        if (ultimo.propuestaResuelta || ultimo.propuestaCancelada) return@LaunchedEffect
        if (ultimaAutoEjecutadaId == ultimo.id) return@LaunchedEffect
        val seAutoEjecuta = prop.tipo in setOf(
            TipoAccionChatbot.PAUSAR_PRODUCTOS,
            TipoAccionChatbot.REACTIVAR_PRODUCTOS,
            TipoAccionChatbot.PRIORIZAR_LOTE
        )
        if (!seAutoEjecuta) return@LaunchedEffect
        ultimaAutoEjecutadaId = ultimo.id
        confirmarPropuesta(ultimo.id, prop)
    }

    fun dispararSugerencia(h: HallazgoInventario) {
        if (!h.puedeCorregirAuto) {
            h.idsAfectados.firstOrNull()?.let { pid ->
                onAbrirProducto(pid, h.tabDestino, null)
            }
            return
        }
        val tipo = when (h.tipo) {
            TipoHallazgoInventario.CATEGORIA_DUPLICADA -> TipoAccionChatbot.UNIFICAR_CATEGORIA
            TipoHallazgoInventario.PRODUCTO_PRUEBA,
            TipoHallazgoInventario.PRODUCTO_DUPLICADO -> TipoAccionChatbot.PAUSAR_PRODUCTOS
            else -> TipoAccionChatbot.ABRIR_PRODUCTO
        }
        val nombres = h.idsAfectados.mapNotNull { id -> productos.firstOrNull { it.id == id }?.name }
        mensajes += MensajeChatInventario(
            id = "usr_sug_${System.currentTimeMillis()}",
            esUsuario = true,
            texto = h.etiquetaAccion
        )
        mensajes += MensajeChatInventario(
            id = "bot_sug_${h.id}_${System.currentTimeMillis()}",
            esUsuario = false,
            texto = h.titulo,
            propuesta = PropuestaAccionChatbot(
                tipo = tipo,
                resumenConfirmacion = h.detalle,
                idsProductos = h.idsAfectados,
                nombresProductos = nombres,
                valorNuevo = h.valorNuevo,
                tabDestino = h.tabDestino
            )
        )
    }

    // Sin el módulo de Inventario asignado, el chat ni se dibuja: nada de
    // briefing, filas ni historial de otra persona en pantalla.
    if (!PermisosChatbot.tieneModulo(PermisosChatbot.MODULO_INVENTARIO)) {
        Dialog(
            onDismissRequest = { onDismiss() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = PermisosChatbot.mensajeSinPermiso(CapacidadChatbot.INVENTARIO),
                    style = EstiloApple.cuerpo,
                    color = FDColors.TextPrimary
                )
            }
        }
        return
    }

    // Panel superpuesto no bloqueante dentro de la ventana principal:
    // tocar el Sidebar o cualquier parte de Inventario responde en el primer toque
    // sin quedar atrapado detrás de una ventana modal ni debajo del teclado Viora.
    val tecladoVentana = LocalVioraKeyboardController.current
    val focusVentana = androidx.compose.ui.platform.LocalFocusManager.current
    DisposableEffect(Unit) {
        onDispose {
            tecladoVentana?.cerrar()
            focusVentana.clearFocus(force = true)
        }
    }
    BackHandler(enabled = tecladoVentana?.visible == true) {
        tecladoVentana?.cerrar()
        focusVentana.clearFocus(force = true)
    }
    BackHandler(enabled = tecladoVentana?.visible != true && ejecutandoPropuestaId == null) {
        onDismiss()
    }
    // Al abrir el teclado Viora, cambiar su tamaño o escribir en la caja de texto,
    // desplazamos automáticamente al último mensaje para que siempre sea visible
    // lo que se envió o recibió arriba del compositor.
    val campoChatEnfocado = tecladoVentana?.visible == true &&
        tecladoVentana.sesionActiva?.idCampo == "bot_inventario_input"
    LaunchedEffect(
        campoChatEnfocado,
        tecladoVentana?.reservaAlturaDp,
        mensajes.size,
        briefingScrollState.maxValue
    ) {
        if (campoChatEnfocado) {
            bajarAlFinal(suave = false)
            delay(190L)
            bajarAlFinal(suave = false)
        }
    }
    LaunchedEffect(textoEntrada.text) {
        if (textoEntrada.text.isNotEmpty() || campoChatEnfocado) {
            bajarAlFinal(suave = false)
        }
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .despejarTecladoViora()
            .padding(
                top = 12.dp,
                bottom = if (campoChatEnfocado) 6.dp else 12.dp,
                end = 12.dp,
                start = 24.dp
            ),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
                color = EstiloApple.fondoAgrupado,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                shadowElevation = 24.dp,
                modifier = Modifier
                    .widthIn(min = 500.dp, max = 640.dp)
                    .fillMaxWidth(0.56f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
                    .ignorarClickDerecho()
            ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Barra superior minimalista con medidor de salud vivo
                EncabezadoVioraSheet(
                    saludTexto = "${reporte.productosSanos} de ${reporte.productosActivos} productos en orden",
                    expresionActual = expresionActual,
                    vozActiva = vozRespuestaActiva,
                    onToggleVoz = {
                        vozRespuestaActiva = !vozRespuestaActiva
                        VozVioraHelper.guardarVozRespuestaActiva(context, vozRespuestaActiva)
                        if (!vozRespuestaActiva) vozViora.detener()
                    },
                    hayMensajes = mensajes.isNotEmpty(),
                    puedeCerrar = ejecutandoPropuestaId == null,
                    onNuevaConsulta = {
                        mensajes.clear()
                        ChatbotInventarioGemini.limpiarHistorialSesion(context)
                    },
                    onCerrar = onDismiss
                )

                // Cuerpo central
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = mensajes.isEmpty(),
                        transitionSpec = { fadeIn(tween(240)) togetherWith fadeOut(tween(180)) },
                        label = "chat_vacio_o_hilo"
                    ) { estaVacio ->
                        if (estaVacio) {
                            BriefingVacioViora(
                                reporte = reporte,
                                productos = productos,
                                scrollState = briefingScrollState,
                                colorVioleta = cVioleta,
                                onAbrirProducto = onAbrirProducto,
                                onSugerencia = { h -> dispararSugerencia(h) },
                                onEnviar = { enviarMensaje(it) }
                            )
                        } else {
                            HiloMensajesViora(
                                mensajes = mensajes,
                                listState = listState,
                                escribiendoRespuesta = escribiendoRespuesta,
                                cAzul = cAzul,
                                cVioleta = cVioleta,
                                cCyan = cCyan,
                                confirmarPropuesta = { id, prop -> confirmarPropuesta(id, prop) },
                                cancelarPropuesta = { cancelarPropuesta(it) },
                                dispararSugerencia = { dispararSugerencia(it) },
                                enviarMensaje = { enviarMensaje(it) },
                                onBajarAlFinal = { scope.launch { bajarAlFinal() } },
                                productos = productos,
                                reporte = reporte,
                                simbolo = simbolo,
                                context = context,
                                ejecutandoPropuestaId = ejecutandoPropuestaId,
                                pasoEjecucion = pasoEjecucion,
                                errorAccion = errorAccion,
                                idsResueltasAlEntrar = idsResueltasAlEntrar,
                                idsAlEntrar = idsAlEntrar,
                                pdfsPorMensaje = pdfsPorMensaje,
                                resultadosPorMensaje = resultadosPorMensaje,
                                seleccionadosPorMensaje = seleccionadosPorMensaje,
                                cantidadesEditadasPorMensaje = cantidadesEditadasPorMensaje,
                                stockPrevioPorMensaje = stockPrevioPorMensaje,
                                enviarPedidoDirectoPorMensaje = enviarPedidoDirectoPorMensaje,
                                onAbrirProducto = onAbrirProducto,
                                onSelectorFechaDestino = { selectorFechaDestino = it }
                            )
                        }
                    }
                }

                CompositorViora(
                    textoEntrada = textoEntrada,
                    onTextoEntradaCambio = { textoEntrada = it },
                    imagenPendiente = imagenPendiente,
                    onQuitarImagen = { imagenPendiente = null },
                    archivoAdjuntoNombre = archivoAdjuntoNombre,
                    onQuitarArchivo = {
                        archivoAdjuntoNombre = null
                        archivoAdjuntoTexto = null
                    },
                    escuchandoVoz = escuchandoVoz,
                    onEscuchandoVozCambio = { escuchandoVoz = it },
                    nivelVoz = nivelVoz,
                    onNivelVozCrudoCambio = { nivelVozCrudo = it },
                    textoBaseAntesDeVoz = textoBaseAntesDeVoz,
                    mostrarMenuAdjuntos = mostrarMenuAdjuntos,
                    onMostrarMenuAdjuntosCambio = { mostrarMenuAdjuntos = it },
                    onCancelarVozPendienteCambio = { cancelarVozPendiente = it },
                    onEnviarAlTerminarVozCambio = { enviarAlTerminarVoz = it },
                    speechRecognizer = speechRecognizer,
                    focusRequester = focusRequester,
                    context = context,
                    campoChatEnfocado = campoChatEnfocado,
                    escribiendoRespuesta = escribiendoRespuesta,
                    ejecutandoPropuestaId = ejecutandoPropuestaId,
                    enviarMensaje = { enviarMensaje(it) },
                    actualizarTextoConCursorAlFinal = { actualizarTextoConCursorAlFinal(it) },
                    onSeleccionarFoto = {
                        selectorFoto.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTomarFoto = { selectorCamara.launch(null) },
                    onSubirArchivo = { selectorArchivo.launch(arrayOf("*/*")) },
                    onPedirPermisoMicrofono = {
                        permisoMicrofonoLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onIniciarEscucha = { iniciarEscuchaInApp() }
                )
            }
            }
        }

    DialogSelectorFechaVencimiento(
        destinoFecha = selectorFechaDestino,
        mensajes = mensajes,
        enviarMensaje = { enviarMensaje(it) },
        onCerrar = { selectorFechaDestino = null }
    )
}

@Composable
private fun CompositorViora(
    textoEntrada: TextFieldValue,
    onTextoEntradaCambio: (TextFieldValue) -> Unit,
    imagenPendiente: Bitmap?,
    onQuitarImagen: () -> Unit,
    archivoAdjuntoNombre: String?,
    onQuitarArchivo: () -> Unit,
    escuchandoVoz: Boolean,
    onEscuchandoVozCambio: (Boolean) -> Unit,
    nivelVoz: Float,
    onNivelVozCrudoCambio: (Float) -> Unit,
    textoBaseAntesDeVoz: String,
    mostrarMenuAdjuntos: Boolean,
    onMostrarMenuAdjuntosCambio: (Boolean) -> Unit,
    onCancelarVozPendienteCambio: (Boolean) -> Unit,
    onEnviarAlTerminarVozCambio: (Boolean) -> Unit,
    speechRecognizer: SpeechRecognizer?,
    focusRequester: FocusRequester,
    context: Context,
    campoChatEnfocado: Boolean,
    escribiendoRespuesta: Boolean,
    ejecutandoPropuestaId: String?,
    enviarMensaje: (String) -> Unit,
    actualizarTextoConCursorAlFinal: (String) -> Unit,
    onSeleccionarFoto: () -> Unit,
    onTomarFoto: () -> Unit,
    onSubirArchivo: () -> Unit,
    onPedirPermisoMicrofono: () -> Unit,
    onIniciarEscucha: () -> Unit
) {    // Compositor flotante moderno estilo 2026 con foto y auto-enfoque
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = 24.dp,
                vertical = if (campoChatEnfocado) 10.dp else 18.dp
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        imagenPendiente?.let { bmp ->
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.Start
            ) {
                Box {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Vista previa",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable { onQuitarImagen() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = FeatherIcons.X,
                            contentDescription = "Quitar foto",
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        if (archivoAdjuntoNombre != null) {
            Row(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.Start
            ) {
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = FeatherIcons.Paperclip,
                            contentDescription = "Archivo adjunto",
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = archivoAdjuntoNombre.orEmpty(),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 260.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable {
                                    onQuitarArchivo()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Quitar archivo",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        val bordeCompositor = if (escuchandoVoz) {
            BorderStroke(
                width = 1.4.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        EstiloApple.acento,
                        Color(0xFF5E5CE6),
                        Color(0xFF32ADE6)
                    )
                )
            )
        } else {
            BorderStroke(0.6.dp, EstiloApple.bordeTarjeta)
        }

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(28.dp),
            border = bordeCompositor,
            shadowElevation = if (escuchandoVoz) 10.dp else 6.dp,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = escuchandoVoz,
                transitionSpec = {
                    (fadeIn(tween(180)) + scaleIn(initialScale = 0.97f, animationSpec = tween(180)))
                        .togetherWith(fadeOut(tween(140)))
                },
                label = "modoCompositorVoz"
            ) { grabando ->
                if (grabando) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable {
                                    onCancelarVozPendienteCambio(true)
                                    onEnviarAlTerminarVozCambio(false)
                                    onEscuchandoVozCambio(false)
                                    onNivelVozCrudoCambio(0f)
                                    runCatching { speechRecognizer?.cancel() }
                                    actualizarTextoConCursorAlFinal(textoBaseAntesDeVoz)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Cancelar dictado",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        OndaVozVivaApple(
                            nivel = nivelVoz,
                            colorPrimario = EstiloApple.acento,
                            modifier = Modifier.height(24.dp)
                        )

                        Text(
                            text = if (textoEntrada.text.isBlank()) "Escuchando…" else textoEntrada.text,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 14.5.sp,
                                fontWeight = if (textoEntrada.text.isBlank()) FontWeight.Medium else FontWeight.Normal
                            ),
                            color = if (textoEntrada.text.isBlank()) EstiloApple.acento else FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )

                        Box(
                            modifier = Modifier
                                .height(40.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(EstiloApple.acento, Color(0xFF5E5CE6))
                                    )
                                )
                                .clickable {
                                    val yaTranscrito = textoEntrada.text.trim()
                                    onEscuchandoVozCambio(false)
                                    onNivelVozCrudoCambio(0f)
                                    if (yaTranscrito.isNotBlank()) {
                                        onCancelarVozPendienteCambio(true)
                                        onEnviarAlTerminarVozCambio(false)
                                        runCatching { speechRecognizer?.cancel() }
                                        enviarMensaje(yaTranscrito)
                                    } else {
                                        onEnviarAlTerminarVozCambio(true)
                                        runCatching { speechRecognizer?.stopListening() }
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowUpward,
                                    contentDescription = "Enviar voz",
                                    tint = Color.White,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Enviar",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Color.White
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .clickable { onMostrarMenuAdjuntosCambio(true) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "Adjuntar foto, cámara o archivo",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            DropdownMenu(
                                expanded = mostrarMenuAdjuntos,
                                onDismissRequest = { onMostrarMenuAdjuntosCambio(false) }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Foto o captura") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = FeatherIcons.Image,
                                            contentDescription = null,
                                            tint = EstiloApple.acento
                                        )
                                    },
                                    onClick = {
                                        onMostrarMenuAdjuntosCambio(false)
                                        onSeleccionarFoto()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Tomar foto") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = FeatherIcons.Camera,
                                            contentDescription = null,
                                            tint = EstiloApple.acento
                                        )
                                    },
                                    onClick = {
                                        onMostrarMenuAdjuntosCambio(false)
                                        onTomarFoto()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Subir archivo") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = FeatherIcons.Paperclip,
                                            contentDescription = null,
                                            tint = EstiloApple.acento
                                        )
                                    },
                                    onClick = {
                                        onMostrarMenuAdjuntosCambio(false)
                                        onSubirArchivo()
                                    }
                                )
                            }
                        }

                        val controllerTecladoBot = LocalVioraKeyboardController.current
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (textoEntrada.text.isEmpty()) {
                                Text(
                                    text = "Pregunta, pide una orden o sube una foto…",
                                    style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextFieldAutoAjustable(
                                value = textoEntrada,
                                onValueChange = { nuevo ->
                                    val esEnterTecladoVirtual = nuevo.text.length == textoEntrada.text.length + 1 &&
                                        nuevo.text.indexOf('\n') >= 0 &&
                                        textoEntrada.text.indexOf('\n') < 0
                                    if (esEnterTecladoVirtual) {
                                        val limpioEnter = nuevo.text.replace('\n', ' ').trim()
                                        if (limpioEnter.isNotBlank()) {
                                            enviarMensaje(limpioEnter)
                                        }
                                    } else {
                                        onTextoEntradaCambio(nuevo)
                                        controllerTecladoBot?.actualizarCursor(
                                            idCampo = "bot_inventario_input",
                                            posicion = nuevo.selection.end,
                                            nuevoTexto = nuevo.text
                                        )
                                    }
                                },
                                maxLines = 3,
                                textStyle = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, color = FDColors.TextPrimary),
                                cursorBrush = SolidColor(EstiloApple.acento),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { enviarMensaje(textoEntrada.text) }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .focusRequester(focusRequester)
                                    .vioraKeyboard(
                                        idCampo = "bot_inventario_input",
                                        etiqueta = "Asistente de inventario",
                                        valorActual = textoEntrada.text,
                                        modo = ModoTecladoViora.ALFANUMERICO,
                                        placeholder = "Pregunta, pide una orden o sube una foto…",
                                        longitudMaxima = 600,
                                        cerrarAlListo = true,
                                        cursorInicial = textoEntrada.selection.end,
                                        alCambiarValor = { actualizarTextoConCursorAlFinal(it) },
                                        alListo = {
                                            val limpio = textoEntrada.text.trim()
                                            if (limpio.isNotBlank()) enviarMensaje(limpio)
                                        }
                                    )
                                    .visibleSobreTeclado(64.dp)
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            (event.key == Key.Enter || event.key == Key.NumPadEnter) &&
                                            !event.isShiftPressed
                                        ) {
                                            enviarMensaje(textoEntrada.text)
                                            true
                                        } else {
                                            false
                                        }
                                    }
                            )
                        }

                        if (speechRecognizer != null) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.acento.copy(alpha = 0.10f))
                                    .clickable {
                                        val tienePermiso = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (tienePermiso) {
                                            onIniciarEscucha()
                                        } else {
                                            onPedirPermisoMicrofono()
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GraphicEq,
                                    contentDescription = "Hablar con Viora",
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        val puedeEnviar = (textoEntrada.text.isNotBlank() || imagenPendiente != null || archivoAdjuntoNombre != null) && !escribiendoRespuesta && ejecutandoPropuestaId == null
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(if (puedeEnviar) EstiloApple.acento else EstiloApple.fondoPista)
                                .clickable(enabled = puedeEnviar) { enviarMensaje(textoEntrada.text) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.ArrowUp,
                                contentDescription = "Enviar",
                                tint = if (puedeEnviar) Color.White else FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}


@Composable
private fun HiloMensajesViora(
    mensajes: MutableList<MensajeChatInventario>,
    listState: LazyListState,
    escribiendoRespuesta: Boolean,
    cAzul: Color,
    cVioleta: Color,
    cCyan: Color,
    productos: List<PharmProduct>,
    reporte: ReporteAuditorInventario,
    simbolo: String,
    context: Context,
    ejecutandoPropuestaId: String?,
    pasoEjecucion: String,
    errorAccion: String?,
    idsResueltasAlEntrar: Set<String>,
    idsAlEntrar: Set<String>,
    pdfsPorMensaje: MutableMap<String, Uri>,
    resultadosPorMensaje: MutableMap<String, String>,
    seleccionadosPorMensaje: MutableMap<String, Set<String>>,
    cantidadesEditadasPorMensaje: MutableMap<String, Map<String, Int>>,
    stockPrevioPorMensaje: MutableMap<String, Pair<Double, String>>,
    enviarPedidoDirectoPorMensaje: MutableMap<String, Boolean>,
    confirmarPropuesta: (String, PropuestaAccionChatbot) -> Unit,
    cancelarPropuesta: (String) -> Unit,
    dispararSugerencia: (HallazgoInventario) -> Unit,
    enviarMensaje: (String) -> Unit,
    onBajarAlFinal: () -> Unit,
    onAbrirProducto: (String, Int, String?) -> Unit,
    onSelectorFechaDestino: (Pair<String, Boolean>) -> Unit
) {
    // Al terminar su revelado, un mensaje queda marcado aquí: si el ítem
    // sale de pantalla y vuelve, ya no se re-anima desde cero.
    val idsAnimacionCompleta = remember { mutableStateListOf<String>() }
    Box(
        modifier = Modifier
            .widthIn(max = 620.dp)
            .fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 16.dp,
                bottom = 16.dp
            ),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
        items(
            items = mensajes,
            key = { it.id },
            contentType = { if (it.esUsuario) "user" else "bot" }
        ) { msg ->
            if (msg.esUsuario) {
                val hoverUsr = remember(msg.id) { MutableInteractionSource() }
                val hoveredUsr by hoverUsr.collectIsHoveredAsState()
                var mostrarAccionesUsr by remember(msg.id) { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .hoverable(hoverUsr),
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = if (FDColors.isDark) Color(0xFF232632) else Color(0xFFEEF1F8),
                        shape = RoundedCornerShape(
                            topStart = 20.dp,
                            topEnd = 20.dp,
                            bottomStart = 20.dp,
                            bottomEnd = 6.dp
                        ),
                        border = BorderStroke(
                            width = 0.6.dp,
                            color = if (FDColors.isDark) Color(0xFF34394A) else Color(0xFFDCE2EE)
                        ),
                        modifier = Modifier
                            .widthIn(max = 380.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { mostrarAccionesUsr = !mostrarAccionesUsr }
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            msg.imagenAdjunta?.let { bmp ->
                                val imgBmp = remember(msg.id, bmp) { bmp.asImageBitmap() }
                                Image(
                                    bitmap = imgBmp,
                                    contentDescription = "Foto adjunta",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(140.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                            }
                            SelectionContainer {
                                Text(
                                    text = msg.texto,
                                    style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                                    color = FDColors.TextPrimary
                                )
                            }
                        }
                    }
                    if (msg.texto.isNotBlank() && (hoveredUsr || mostrarAccionesUsr)) {
                        BotonCopiarMensajeApple(texto = msg.texto, destacado = true)
                    }
                }
            } else {
                val hoverViora = remember(msg.id) { MutableInteractionSource() }
                val hoveredViora by hoverViora.collectIsHoveredAsState()
                var mostrarAccionesViora by remember(msg.id) { mutableStateOf(false) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 520.dp)
                        .hoverable(hoverViora)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { mostrarAccionesViora = !mostrarAccionesViora }
                        .drawBehind {
                            val barraAncho = 2.5.dp.toPx()
                            val margenVertical = 3.dp.toPx()
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        cVioleta.copy(alpha = 0.60f),
                                        cCyan.copy(alpha = 0.35f)
                                    )
                                ),
                                topLeft = Offset(0f, margenVertical),
                                size = Size(
                                    barraAncho,
                                    (size.height - margenVertical * 2f).coerceAtLeast(0f)
                                ),
                                cornerRadius = CornerRadius(barraAncho / 2f, barraAncho / 2f)
                            )
                        }
                        .padding(start = 14.5.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                        SelectionContainer {
                            MensajeVioraEstructurado(
                                texto = msg.texto,
                                animar = msg.id !in idsAlEntrar &&
                                    msg.id !in idsAnimacionCompleta &&
                                    !msg.esErrorRecuperable,
                                onAnimacionCompleta = {
                                    if (msg.id !in idsAnimacionCompleta) {
                                        idsAnimacionCompleta.add(msg.id)
                                    }
                                }
                            )
                        }

                        if (msg.texto.isNotBlank()) {
                            BotonCopiarMensajeApple(
                                texto = msg.texto,
                                destacado = hoveredViora || mostrarAccionesViora
                            )
                        }

                        if (msg.opcionesRapidas.isNotEmpty() && msg.propuesta == null && msg.id == mensajes.lastOrNull()?.id && !escribiendoRespuesta) {
                            val esSelectorProveedor = msg.texto.contains("proveedor", ignoreCase = true) && (
                                msg.texto.contains("elige", ignoreCase = true) ||
                                    msg.texto.contains("qué proveedor", ignoreCase = true) ||
                                    msg.texto.contains("cuál proveedor", ignoreCase = true) ||
                                    msg.texto.contains("cual proveedor", ignoreCase = true)
                                )
                            if (esSelectorProveedor) {
                                var desplegadoProv by remember(msg.id) { mutableStateOf(false) }
                                var filtroProv by remember(msg.id) { mutableStateOf("") }
                                val filtradosProv = remember(msg.opcionesRapidas, filtroProv) {
                                    val q = filtroProv.trim()
                                    if (q.isBlank()) msg.opcionesRapidas
                                    else msg.opcionesRapidas.filter { it.contains(q, ignoreCase = true) }
                                }
                                Surface(
                                    color = EstiloApple.fondoTarjeta,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { desplegadoProv = !desplegadoProv }
                                                .padding(horizontal = 14.dp, vertical = 11.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = FeatherIcons.Truck,
                                                contentDescription = null,
                                                tint = cAzul,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Seleccionar proveedor (${msg.opcionesRapidas.size})",
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = FDColors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Icon(
                                                imageVector = if (desplegadoProv) FeatherIcons.ChevronUp else FeatherIcons.ChevronDown,
                                                contentDescription = null,
                                                tint = FDColors.TextSecondary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        AnimatedVisibility(visible = desplegadoProv) {
                                            Column(modifier = Modifier.fillMaxWidth()) {
                                                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = FeatherIcons.Search,
                                                        contentDescription = null,
                                                        tint = FDColors.TextTertiary,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                    Box(modifier = Modifier.weight(1f)) {
                                                        if (filtroProv.isEmpty()) {
                                                            Text(
                                                                text = "Buscar proveedor...",
                                                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                                                color = FDColors.TextTertiary
                                                            )
                                                        }
                                                        BasicTextFieldAutoAjustable(
                                                            value = filtroProv,
                                                            onValueChange = { filtroProv = it },
                                                            singleLine = true,
                                                            textStyle = EstiloApple.cuerpoPequeno.copy(
                                                                fontSize = 12.5.sp,
                                                                color = FDColors.TextPrimary
                                                            ),
                                                            cursorBrush = SolidColor(cAzul),
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .vioraKeyboard(
                                                                    idCampo = "bot_inventario_filtro_prov",
                                                                    etiqueta = "Buscar proveedor",
                                                                    valorActual = filtroProv,
                                                                    modo = ModoTecladoViora.ALFANUMERICO,
                                                                    placeholder = "Buscar proveedor...",
                                                                    longitudMaxima = 80,
                                                                    cerrarAlListo = true,
                                                                    alCambiarValor = { filtroProv = it }
                                                                )
                                                                .visibleSobreTeclado(72.dp)
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(max = 220.dp)
                                                        .verticalScroll(rememberScrollState())
                                                ) {
                                                    if (filtradosProv.isEmpty()) {
                                                        Text(
                                                            text = "Sin coincidencias",
                                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                                            color = FDColors.TextTertiary,
                                                            modifier = Modifier.padding(14.dp)
                                                        )
                                                    } else {
                                                        filtradosProv.forEach { opcion ->
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .clickable {
                                                                        desplegadoProv = false
                                                                        enviarMensaje(opcion)
                                                                    }
                                                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.SpaceBetween
                                                            ) {
                                                                Text(
                                                                    text = opcion,
                                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.Medium
                                                                    ),
                                                                    color = FDColors.TextPrimary,
                                                                    modifier = Modifier.weight(1f)
                                                                )
                                                                Icon(
                                                                    imageVector = FeatherIcons.ChevronRight,
                                                                    contentDescription = null,
                                                                    tint = cAzul,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    msg.opcionesRapidas.forEach { opcion ->
                                        Surface(
                                            color = EstiloApple.fondoTarjeta,
                                            shape = RoundedCornerShape(14.dp),
                                            border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                            shadowElevation = 1.dp,
                                            modifier = Modifier.clickable {
                                                enviarMensaje(opcion)
                                            }
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = opcion,
                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold
                                                    ),
                                                    color = FDColors.TextPrimary
                                                )
                                                Icon(
                                                    imageVector = FeatherIcons.ChevronRight,
                                                    contentDescription = null,
                                                    tint = cAzul,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (msg.requiereSelectorFecha && msg.propuesta == null && msg.id == mensajes.lastOrNull()?.id && !escribiendoRespuesta) {
                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(0.6.dp, EstiloApple.bordeTarjeta),
                                shadowElevation = 1.dp,
                                modifier = Modifier.clickable {
                                    onSelectorFechaDestino(msg.id to false)
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = FeatherIcons.Calendar,
                                        contentDescription = null,
                                        tint = cAzul,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Elegir mes y año de vencimiento",
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                            }
                        }

                        if (msg.esErrorRecuperable) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    color = cAzul,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable(enabled = !escribiendoRespuesta) {
                                        val consulta = msg.consultaOriginal.ifBlank { "Resumen del inventario" }
                                        mensajes.removeAll { it.id == msg.id }
                                        enviarMensaje(consulta)
                                    }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    ) {
                                        Icon(
                                            imageVector = FeatherIcons.RefreshCw,
                                            contentDescription = "Reintentar",
                                            tint = Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "Reintentar",
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = Color.White
                                        )
                                    }
                                }

                                Surface(
                                    color = EstiloApple.fondoPista,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.clickable {
                                        val resumenLocal = "${reporte.resumenBueno} ${reporte.resumenPendiente}".trim()
                                        mensajes += MensajeChatInventario(
                                            id = "local_${System.currentTimeMillis()}",
                                            esUsuario = false,
                                            texto = resumenLocal
                                        )
                                    }
                                ) {
                                    Text(
                                        text = "Ver resumen local",
                                        style = EstiloApple.cuerpoPequeno.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = FDColors.TextPrimary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }

                        // Tarjeta única unificada: productos reales + acción en un solo bloque limpio
                        val prop = msg.propuesta
                        val productosParaMostrar = remember(msg.id, msg.productosRelacionados, prop) {
                            val base = if (msg.productosRelacionados.isNotEmpty()) {
                                msg.productosRelacionados
                            } else if (prop != null) {
                                productos.filter { it.id in prop.idsProductos }.take(5)
                            } else {
                                emptyList()
                            }
                            if (prop?.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
                                base.filter {
                                    it.proveedorId.isNotBlank() &&
                                        !it.proveedor.equals("Sin Proveedor", ignoreCase = true)
                                }
                            } else {
                                base
                            }
                        }

                        if (productosParaMostrar.isNotEmpty() || prop != null) {
                            val permiteSeleccionMultiple = prop != null &&
                                productosParaMostrar.size >= 2 &&
                                !msg.propuestaResuelta &&
                                !msg.propuestaCancelada &&
                                (prop.tipo == TipoAccionChatbot.PAUSAR_PRODUCTOS ||
                                    prop.tipo == TipoAccionChatbot.UNIFICAR_CATEGORIA ||
                                    prop.tipo == TipoAccionChatbot.ARMAR_PEDIDO ||
                                    prop.tipo == TipoAccionChatbot.GENERAR_REPORTE_PDF)

                            val permiteNavegarAFicha = prop == null || prop.tipo == TipoAccionChatbot.ABRIR_PRODUCTO

                            val seleccionActual = seleccionadosPorMensaje[msg.id]
                                ?: prop?.idsProductos?.toSet()
                                ?: emptySet()

                            Surface(
                                color = EstiloApple.fondoTarjeta,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(
                                    width = if (msg.propuestaResuelta) 0.8.dp else 0.5.dp,
                                    color = if (msg.propuestaResuelta) EstiloApple.verde.copy(alpha = 0.45f) else EstiloApple.bordeTarjeta
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                                    val compacto = maxWidth < 460.dp
                                    val padH = if (compacto) 12.dp else 16.dp
                                    val gapFila = if (compacto) 8.dp else 12.dp
                                    val anchoStock = if (compacto) 52.dp else 64.dp
                                    val anchoPedir = if (compacto) 78.dp else 88.dp

                                    Column(modifier = Modifier.fillMaxWidth()) {
                                    if (productosParaMostrar.isNotEmpty() && !msg.propuestaResuelta && !msg.propuestaCancelada) {
                                        if (prop?.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(EstiloApple.fondoPista.copy(alpha = 0.55f))
                                                    .padding(horizontal = padH, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(gapFila)
                                            ) {
                                                Text(
                                                    text = "PRODUCTO",
                                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextSecondary,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "STOCK",
                                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextSecondary,
                                                    textAlign = TextAlign.End,
                                                    modifier = Modifier.width(anchoStock)
                                                )
                                                Text(
                                                    text = "PEDIR",
                                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                                                    color = FDColors.TextSecondary,
                                                    textAlign = TextAlign.Center,
                                                    modifier = Modifier.width(anchoPedir)
                                                )
                                            }
                                            HorizontalDivider(thickness = 0.5.dp, color = EstiloApple.bordeTarjeta)
                                        }
                                        productosParaMostrar.forEachIndexed { idx, prod ->
                                            val marcado = prod.id in seleccionActual
                                            val loteDirecto = prop?.loteNumero?.trim()
                                                ?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                                ?: msg.loteRelacionado.trim()
                                                    .takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .then(
                                                        if (permiteSeleccionMultiple || permiteNavegarAFicha) {
                                                            Modifier.clickable {
                                                                if (permiteSeleccionMultiple) {
                                                                    val nuevoSet = if (marcado) {
                                                                        seleccionActual - prod.id
                                                                    } else {
                                                                        seleccionActual + prod.id
                                                                    }
                                                                    seleccionadosPorMensaje[msg.id] = nuevoSet
                                                                } else {
                                                                    onAbrirProducto(prod.id, prop?.tabDestino ?: 0, loteDirecto)
                                                                }
                                                            }
                                                        } else Modifier
                                                    )
                                                    .padding(horizontal = padH, vertical = 11.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(gapFila)
                                            ) {
                                                if (permiteSeleccionMultiple) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(20.dp)
                                                            .clip(CircleShape)
                                                            .background(if (marcado) cAzul else EstiloApple.fondoPista),
                                                        contentAlignment = Alignment.Center
                                                    ) {
                                                        if (marcado) {
                                                            Icon(
                                                                imageVector = FeatherIcons.Check,
                                                                contentDescription = null,
                                                                tint = Color.White,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                    }
                                                } else {
                                                    val colorDot = when {
                                                        prod.stockFisico <= 0.001 -> EstiloApple.rojo
                                                        prod.stockPorRetirar > 0.001 -> EstiloApple.ambar
                                                        else -> EstiloApple.verde
                                                    }
                                                    Box(
                                                        modifier = Modifier
                                                            .size(7.dp)
                                                            .clip(CircleShape)
                                                            .background(colorDot)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = prod.name,
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 13.5.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = FDColors.TextPrimary,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    val stockTxt = prod.stockHumanReadable.ifBlank { "${prod.stock} u." }
                                                    if (prop?.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
                                                        val provTxt = prod.proveedor.takeIf {
                                                            it.isNotBlank() && !it.equals("Sin Proveedor", ignoreCase = true)
                                                        } ?: "Sin proveedor"
                                                        Text(
                                                            text = provTxt,
                                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                                                            color = FDColors.TextSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    } else {
                                                        val precioTxt = if (prod.salePrice > 0.0) {
                                                            "$simbolo${String.format("%.2f", prod.salePrice)}"
                                                        } else "Sin precio"
                                                        Text(
                                                            text = "$stockTxt · $precioTxt",
                                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                                            color = FDColors.TextSecondary
                                                        )
                                                    }
                                                }
                                                if (prop?.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
                                                    val stockTxt = prod.stockHumanReadable.ifBlank { "${prod.stock} u." }
                                                    val mapaEditado = cantidadesEditadasPorMensaje[msg.id].orEmpty()
                                                    val cantPedir = (mapaEditado[prod.id]
                                                        ?: prop.cantidadesPorId[prod.id]
                                                        ?: maxOf(1, prod.minStock - prod.stock)).coerceIn(1, 500)
                                                    Text(
                                                        text = stockTxt,
                                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                                        color = FDColors.TextSecondary,
                                                        textAlign = TextAlign.End,
                                                        maxLines = 1,
                                                        modifier = Modifier.width(anchoStock)
                                                    )
                                                    Row(
                                                        modifier = Modifier.width(anchoPedir),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(if (compacto) 4.dp else 6.dp, Alignment.End)
                                                    ) {
                                                        Box(
                                                            modifier = Modifier
                                                                .size(24.dp)
                                                                .clip(CircleShape)
                                                                .background(EstiloApple.fondoPista)
                                                                .clickable(enabled = cantPedir > 1) {
                                                                    cantidadesEditadasPorMensaje[msg.id] =
                                                                        mapaEditado + (prod.id to (cantPedir - 1).coerceAtLeast(1))
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "−",
                                                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                                color = if (cantPedir > 1) FDColors.TextPrimary else FDColors.TextTertiary
                                                            )
                                                        }
                                                        Text(
                                                            text = cantPedir.toString(),
                                                            style = EstiloApple.cuerpo.copy(
                                                                fontSize = 13.5.sp,
                                                                fontWeight = FontWeight.Bold
                                                            ),
                                                            color = FDColors.TextPrimary,
                                                            textAlign = TextAlign.Center,
                                                            modifier = Modifier.width(24.dp)
                                                        )
                                                        Box(
                                                            modifier = Modifier
                                                                .size(24.dp)
                                                                .clip(CircleShape)
                                                                .background(EstiloApple.fondoPista)
                                                                .clickable {
                                                                    cantidadesEditadasPorMensaje[msg.id] =
                                                                        mapaEditado + (prod.id to (cantPedir + 1).coerceAtMost(500))
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            Text(
                                                                text = "+",
                                                                style = EstiloApple.cuerpo.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                                                                color = cAzul
                                                            )
                                                        }
                                                    }
                                                } else if (!permiteSeleccionMultiple && permiteNavegarAFicha) {
                                                    val etiquetaVer = if (!loteDirecto.isNullOrBlank()) {
                                                        "Ver lote $loteDirecto"
                                                    } else {
                                                        "Ver ficha"
                                                    }
                                                    Text(
                                                        text = etiquetaVer,
                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = cAzul
                                                    )
                                                    Icon(
                                                        imageVector = FeatherIcons.ChevronRight,
                                                        contentDescription = null,
                                                        tint = cAzul,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                                if (permiteSeleccionMultiple && prop.tipo != TipoAccionChatbot.ARMAR_PEDIDO) {
                                                    Icon(
                                                        imageVector = FeatherIcons.ChevronRight,
                                                        contentDescription = null,
                                                        tint = FDColors.TextTertiary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            if (idx < productosParaMostrar.lastIndex || prop != null) {
                                                HorizontalDivider(
                                                    color = EstiloApple.bordeTarjeta,
                                                    thickness = 0.5.dp,
                                                    modifier = Modifier.padding(start = if (idx < productosParaMostrar.lastIndex) 35.dp else 0.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (prop != null) {
                                        // Sin AnimatedContent: medir/anime cada tarjeta al entrar en
                                        // pantalla trababa el scroll. Corte directo por estado.
                                        val ejecutando = ejecutandoPropuestaId == msg.id
                                        when {
                                            ejecutando -> {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(16.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        CargaApple(size = 20.dp, strokeWidth = 2.2.dp, color = cAzul)
                                                        Column {
                                                            Text(
                                                                text = pasoEjecucion.ifBlank { "Aplicando orden…" },
                                                                style = EstiloApple.cuerpo.copy(
                                                                    fontSize = 14.sp,
                                                                    fontWeight = FontWeight.SemiBold
                                                                ),
                                                                color = FDColors.TextPrimary
                                                            )
                                                            Text(
                                                                text = "Actualizando tu catálogo de forma segura",
                                                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                                                color = FDColors.TextSecondary
                                                            )
                                                        }
                                                    }
                                                }

                                            msg.propuestaResuelta -> {
                                                    val uriPdf = pdfsPorMensaje[msg.id]
                                                    Column(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(16.dp),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                                        ) {
                                                            CheckmarkConExplosionCanvas(
                                                                color = EstiloApple.verde,
                                                                size = 34.dp,
                                                                animar = msg.id !in idsResueltasAlEntrar
                                                            )
                                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                                Text(
                                                                    text = when {
                                                                        uriPdf != null -> "Reporte listo"
                                                                        prop.tipo == TipoAccionChatbot.ARMAR_PEDIDO -> "Pedido cargado al carrito"
                                                                        else -> "Orden completada"
                                                                    },
                                                                    style = EstiloApple.cuerpo.copy(
                                                                        fontSize = 14.5.sp,
                                                                        fontWeight = FontWeight.Bold
                                                                    ),
                                                                    color = FDColors.TextPrimary
                                                                )
                                                                val resumenPost = resultadosPorMensaje[msg.id]?.takeIf { it.isNotBlank() }
                                                                    ?: prop.resumenConfirmacion
                                                                Text(
                                                                    text = resumenPost,
                                                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                                                    color = FDColors.TextSecondary
                                                                )
                                                            }
                                                        }
                                                        if (uriPdf != null) {
                                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .height(34.dp)
                                                                        .clip(RoundedCornerShape(50))
                                                                        .background(cAzul)
                                                                        .clickable {
                                                                            GeneradorReporteInventarioPdf.abrirPdf(context, uriPdf)
                                                                        }
                                                                        .padding(horizontal = 14.dp),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = "Abrir PDF",
                                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                                            fontSize = 12.5.sp,
                                                                            fontWeight = FontWeight.SemiBold
                                                                        ),
                                                                        color = Color.White
                                                                    )
                                                                }
                                                                Box(
                                                                    modifier = Modifier
                                                                        .height(34.dp)
                                                                        .clip(RoundedCornerShape(50))
                                                                        .background(EstiloApple.fondoPista)
                                                                        .clickable {
                                                                            GeneradorReporteInventarioPdf.compartirPdf(
                                                                                context = context,
                                                                                uri = uriPdf,
                                                                                titulo = prop.valorNuevo.ifBlank { "Reporte de inventario" },
                                                                                soloWhatsApp = true
                                                                            )
                                                                        }
                                                                        .padding(horizontal = 14.dp),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = "Enviar por WhatsApp",
                                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                                            fontSize = 12.5.sp,
                                                                            fontWeight = FontWeight.SemiBold
                                                                        ),
                                                                        color = FDColors.TextPrimary
                                                                    )
                                                                }
                                                            }
                                                        }
                                                        // Deshacer: inverso exacto de la orden recién aplicada
                // (liberar lo retenido o ajustar el lote a su foto previa).
                val textoDeshacer: String? = when (prop.tipo) {
                    TipoAccionChatbot.RETENER_LOTE -> {
val nomD = prop.nombresProductos.firstOrNull().orEmpty()
if (nomD.isNotBlank() && prop.loteNumero.isNotBlank()) {
    "libera el lote ${prop.loteNumero} de $nomD"
} else null
                    }
                    TipoAccionChatbot.SACAR_STOCK, TipoAccionChatbot.AJUSTAR_STOCK, TipoAccionChatbot.INGRESAR_SIN_COMPRA -> {
val nomD = prop.nombresProductos.firstOrNull().orEmpty()
val previo = stockPrevioPorMensaje[msg.id]
val loteNum = previo?.second?.ifBlank { prop.loteNumero } ?: prop.loteNumero
if (previo != null && nomD.isNotBlank() && loteNum.isNotBlank()) {
    val prodD = productos.firstOrNull { it.name.equals(nomD, ignoreCase = true) }
    val empD = prodD?.empaque?.lowercase()?.ifBlank { null } ?: "unidades"
    // La foto previa es el destino exacto del deshacer:
    // sacar/ajustar/ingresar volvieron a ese número.
    val destino = previo.first
    val destTxt = if (destino % 1.0 == 0.0) {
        destino.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", destino).trimEnd('0').trimEnd('.')
    }
    "ajusta el stock de $nomD lote $loteNum a $destTxt $empD"
} else null
                    }
                    else -> null
                }
                if (textoDeshacer != null) {
                    Box(
modifier = Modifier
    .height(34.dp)
    .clip(RoundedCornerShape(50))
    .background(EstiloApple.fondoPista)
    .clickable(enabled = !escribiendoRespuesta && ejecutandoPropuestaId == null) {
        enviarMensaje(textoDeshacer)
    }
    .padding(horizontal = 16.dp),
contentAlignment = Alignment.Center
                    ) {
Text(
    text = "Deshacer",
    style = EstiloApple.cuerpoPequeno.copy(
        fontSize = 12.5.sp,
        fontWeight = FontWeight.SemiBold
    ),
    color = FDColors.TextPrimary
)
                    }
                }
                if (prop.tipo == TipoAccionChatbot.ASIGNAR_PROVEEDOR || prop.tipo == TipoAccionChatbot.CREAR_PROVEEDOR) {
                                                            val nombreProd = prop.nombresProductos.firstOrNull().orEmpty()
                                                            if (nombreProd.isNotBlank()) {
                                                                Box(
                                                                    modifier = Modifier
                                                                        .height(34.dp)
                                                                        .clip(RoundedCornerShape(50))
                                                                        .background(cAzul)
                                                                        .clickable(enabled = !escribiendoRespuesta) {
                                                                            enviarMensaje("Arma un pedido para $nombreProd")
                                                                        }
                                                                        .padding(horizontal = 16.dp),
                                                                    contentAlignment = Alignment.Center
                                                                ) {
                                                                    Text(
                                                                        text = "Pedir ahora",
                                                                        style = EstiloApple.cuerpoPequeno.copy(
                                                                            fontSize = 12.5.sp,
                                                                            fontWeight = FontWeight.SemiBold
                                                                        ),
                                                                        color = Color.White
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    }
                                                }

                                            msg.propuestaCancelada -> {
                                                    Text(
                                                        text = "Cancelado · No se tocó ningún registro.",
                                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                                        color = FDColors.TextSecondary,
                                                        modifier = Modifier.padding(16.dp)
                                                    )
                                                }

                                                else -> {
                                                    Column(
                                                        modifier = Modifier.padding(16.dp),
                                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                                    ) {
                                                        if (prop.tipo != TipoAccionChatbot.ARMAR_PEDIDO) {
                                                            Text(
                                                                text = prop.resumenConfirmacion,
                                                                style = EstiloApple.cuerpo.copy(
                                                                    fontSize = 13.5.sp,
                                                                    fontWeight = FontWeight.Medium
                                                                ),
                                                                color = FDColors.TextSecondary
                                                            )
                                                        }

                                                        if (prop.tipo == TipoAccionChatbot.ARMAR_PEDIDO) {
                                                            val esDirecto = enviarPedidoDirectoPorMensaje[msg.id] == true
                                                            Surface(
                                                                color = EstiloApple.fondoPista,
                                                                shape = RoundedCornerShape(12.dp),
                                                                modifier = Modifier.fillMaxWidth()
                                                            ) {
                                                                Row(
                                                                    modifier = Modifier
                                                                        .fillMaxWidth()
                                                                        .padding(3.dp),
                                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                                ) {
                                                                    listOf(
                                                                        false to "Al carrito",
                                                                        true to "Pedido directo"
                                                                    ).forEach { (modoDirecto, tituloModo) ->
                                                                        val activo = esDirecto == modoDirecto
                                                                        Surface(
                                                                            color = if (activo) EstiloApple.fondoTarjeta else Color.Transparent,
                                                                            shape = RoundedCornerShape(9.dp),
                                                                            shadowElevation = if (activo) 1.dp else 0.dp,
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .clickable(enabled = ejecutandoPropuestaId != msg.id) {
                                                                                    enviarPedidoDirectoPorMensaje[msg.id] = modoDirecto
                                                                                }
                                                                        ) {
                                                                            Box(
                                                                                modifier = Modifier.padding(vertical = 7.dp),
                                                                                contentAlignment = Alignment.Center
                                                                            ) {
                                                                                Text(
                                                                                    text = tituloModo,
                                                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                                                        fontSize = 12.sp,
                                                                                        fontWeight = if (activo) FontWeight.SemiBold else FontWeight.Medium
                                                                                    ),
                                                                                    color = if (activo) FDColors.TextPrimary else FDColors.TextSecondary
                                                                                )
                                                                            }
                                                                        }
                                                                    }
                                                                }
                                                            }

                                                            if (msg.texto.contains("sin proveedor", ignoreCase = true)) {
                                                                val sinProvRelevantes = remember(productos) {
                                                                    val sinProv = productos.filter {
                                                                        it.activo &&
                                                                            it.proveedorId.isBlank() &&
                                                                            (it.proveedor.isBlank() || it.proveedor.equals("Sin Proveedor", ignoreCase = true))
                                                                    }
                                                                    val agot = sinProv.filter { it.stockFisico <= 0.001 }
                                                                    agot.ifEmpty { sinProv.filter { it.minStock > 0 && it.stock <= it.minStock } }
                                                                }
                                                                if (sinProvRelevantes.isNotEmpty()) {
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .clip(RoundedCornerShape(10.dp))
                                                                            .background(EstiloApple.fondoPista)
                                                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                                                        verticalAlignment = Alignment.CenterVertically,
                                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                                    ) {
                                                                        Text(
                                                                            text = "Sin proveedor: ${sinProvRelevantes.joinToString(", ") { it.name }}",
                                                                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.5.sp),
                                                                            color = FDColors.TextSecondary,
                                                                            modifier = Modifier.weight(1f)
                                                                        )
                                                                        Text(
                                                                            text = "Asignar",
                                                                            style = EstiloApple.cuerpoPequeno.copy(
                                                                                fontSize = 12.sp,
                                                                                fontWeight = FontWeight.SemiBold
                                                                            ),
                                                                            color = cAzul,
                                                                            modifier = Modifier
                                                                                .clip(RoundedCornerShape(8.dp))
                                                                                .clickable(enabled = !escribiendoRespuesta) {
                                                                                    enviarMensaje(
                                                                                        "Quiero asignar proveedor a ${sinProvRelevantes.joinToString(", ") { it.name }}"
                                                                                    )
                                                                                }
                                                                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }

                                                        if (prop.nuevoVencimiento.isNotBlank() && (
                                                                prop.tipo == TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE ||
                                                                    prop.tipo == TipoAccionChatbot.INGRESAR_SIN_COMPRA ||
                                                                    prop.tipo == TipoAccionChatbot.CANJEAR_LOTE
                                                                )
                                                        ) {
                                                            Row(
                                                                verticalAlignment = Alignment.CenterVertically,
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(EstiloApple.fondoPista)
                                                                    .clickable(enabled = ejecutandoPropuestaId != msg.id) {
                                                                        onSelectorFechaDestino(msg.id to true)
                                                                    }
                                                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = FeatherIcons.Calendar,
                                                                    contentDescription = null,
                                                                    tint = cAzul,
                                                                    modifier = Modifier.size(14.dp)
                                                                )
                                                                Text(
                                                                    text = "Vencimiento: ${prop.nuevoVencimiento} · Cambiar",
                                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                                        fontSize = 12.5.sp,
                                                                        fontWeight = FontWeight.SemiBold
                                                                    ),
                                                                    color = FDColors.TextPrimary
                                                                )
                                                            }
                                                        }
                                                        if (errorAccion != null) {
                                                            Text(
                                                                text = errorAccion!!,
                                                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                                                color = EstiloApple.rojo
                                                            )
                                                        }
                                                        Row(
                                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            val conteoElegido = if (permiteSeleccionMultiple) seleccionActual.size else prop.idsProductos.size
                                                            val habilitadoBtn = !permiteSeleccionMultiple || conteoElegido > 0
                                                            Box(
                                                                modifier = Modifier
                                                                    .height(36.dp)
                                                                    .clip(RoundedCornerShape(50))
                                                                    .background(if (habilitadoBtn) cAzul else EstiloApple.fondoPista)
                                                                    .clickable(enabled = habilitadoBtn && ejecutandoPropuestaId == null) { confirmarPropuesta(msg.id, prop) }
                                                                    .padding(horizontal = 16.dp),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                val baseBtn = when (prop.tipo) {
                                                                    TipoAccionChatbot.ABRIR_PRODUCTO -> "Abrir producto"
                                                                    TipoAccionChatbot.GENERAR_REPORTE_PDF -> "Generar PDF"
                                                                    TipoAccionChatbot.ENVIAR_WHATSAPP -> "Enviar por WhatsApp"
                                                                    TipoAccionChatbot.ARMAR_PEDIDO -> "Confirmar pedido"
                                                                    TipoAccionChatbot.RETENER_LOTE -> "Retener unidades"
                                                                    TipoAccionChatbot.LIBERAR_LOTE -> "Liberar lote"
                                                                    TipoAccionChatbot.PRIORIZAR_LOTE -> "Vender primero"
                                                                    TipoAccionChatbot.DAR_DE_BAJA_LOTE -> "Dar de baja"
                                                                    TipoAccionChatbot.ASIGNAR_PROVEEDOR -> "Asignar proveedor"
                                                                    TipoAccionChatbot.CREAR_PROVEEDOR -> "Crear proveedor"
                                                                    TipoAccionChatbot.ACTUALIZAR_MINIMO -> "Guardar mínimo"
                                                                    TipoAccionChatbot.ACTUALIZAR_PRECIO -> "Guardar precio"
                                                                    TipoAccionChatbot.AJUSTAR_STOCK -> "Ajustar stock"
                                                                    TipoAccionChatbot.SACAR_STOCK -> "Sacar stock"
                                                                    TipoAccionChatbot.ELIMINAR_LOTE -> "Eliminar lote"
                                                                    TipoAccionChatbot.REACTIVAR_PRODUCTOS -> "Reactivar"
                                                                    TipoAccionChatbot.CORREGIR_VENCIMIENTO_LOTE -> "Guardar fecha"
                                                                    TipoAccionChatbot.INGRESAR_SIN_COMPRA -> "Registrar ingreso"
                                                                    TipoAccionChatbot.DEVOLVER_LOTE_PROVEEDOR -> "Registrar devolución"
                                                                    TipoAccionChatbot.CANJEAR_LOTE -> "Registrar canje"
                                                                    TipoAccionChatbot.RESOLVER_RECLAMO_PROVEEDOR -> "Cerrar reclamo"
                                                                    TipoAccionChatbot.EDITAR_PRESENTACION -> "Guardar presentación"
                                                                    else -> "Confirmar"
                                                                }
                                                                Text(
                                                                    text = if (permiteSeleccionMultiple && conteoElegido > 0) "$baseBtn ($conteoElegido)" else baseBtn,
                                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.SemiBold
                                                                    ),
                                                                    color = if (habilitadoBtn) Color.White else FDColors.TextTertiary
                                                                )
                                                            }
                                                            Text(
                                                                text = "Cancelar",
                                                                style = EstiloApple.cuerpoPequeno.copy(
                                                                    fontSize = 13.sp,
                                                                    fontWeight = FontWeight.Medium
                                                                ),
                                                                color = FDColors.TextSecondary,
                                                                modifier = Modifier
                                                                    .clip(RoundedCornerShape(50))
                                                                    .clickable(enabled = ejecutandoPropuestaId != msg.id) { cancelarPropuesta(msg.id) }
                                                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                    }
                                }
                                }
                            }
                        }
                }
            }
        }

        if (escribiendoRespuesta) {
            item(key = "escribiendo") {
                Surface(
                    color = EstiloApple.fondoPista.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(
                        0.8.dp,
                        Brush.horizontalGradient(
                            listOf(
                                cAzul.copy(alpha = 0.35f),
                                cVioleta.copy(alpha = 0.30f),
                                cCyan.copy(alpha = 0.35f)
                            )
                        )
                    ),
                    modifier = Modifier.padding(vertical = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        MascotAvatarVivo(size = 26.dp, expresion = ExpresionMascota.PENSANDO)
                        val transicionOnda = rememberInfiniteTransition(label = "ai_chat_onda_local")
                        val faseOnda by transicionOnda.animateFloat(
                            initialValue = 0f,
                            targetValue = (2.0 * Math.PI).toFloat(),
                            animationSpec = infiniteRepeatable(
                                animation = tween(durationMillis = 950, easing = LinearEasing),
                                repeatMode = RepeatMode.Restart
                            ),
                            label = "ai_chat_onda"
                        )
                        Canvas(modifier = Modifier.size(width = 58.dp, height = 18.dp)) {
                            val path = Path()
                            val midY = size.height / 2f
                            for (i in 0..20) {
                                val t = i.toFloat() / 20f
                                val x = t * size.width
                                val env = sin(t * Math.PI).toFloat()
                                val y = midY + sin((t * 10f) - faseOnda) * 6.dp.toPx() * env
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                brush = Brush.horizontalGradient(listOf(cAzul, cVioleta, cCyan)),
                                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                        Text(
                            text = "Pensando respuesta…",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = FDColors.TextPrimary.copy(alpha = 0.78f)
                        )
                    }
                }
            }
        }
        item(key = "espacio_inferior_chat") {
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    val mostrarBotonBajar by remember {
        derivedStateOf {
            if (!listState.canScrollForward) {
                false
            } else {
                val layoutInfo = listState.layoutInfo
                val total = layoutInfo.totalItemsCount
                val ultimoVisible = layoutInfo.visibleItemsInfo.lastOrNull()
                if (ultimoVisible == null || total == 0) {
                    false
                } else {
                    val esUltimoItem = ultimoVisible.index >= total - 1
                    val distanciaAlFondo =
                        (ultimoVisible.offset + ultimoVisible.size) - layoutInfo.viewportEndOffset
                    !(esUltimoItem && distanciaAlFondo <= 24)
                }
            }
        }
    }

    androidx.compose.animation.AnimatedVisibility(
        visible = mostrarBotonBajar,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 14.dp, bottom = 14.dp),
        enter = fadeIn(tween(180)) + scaleIn(
            initialScale = 0.85f,
            animationSpec = tween(180)
        ),
        exit = fadeOut(tween(150)) + scaleOut(
            targetScale = 0.85f,
            animationSpec = tween(150)
        )
    ) {
        Surface(
            onClick = {
                onBajarAlFinal()
            },
            shape = CircleShape,
            color = if (FDColors.isDark) Color(0xFF252936) else Color.White,
            border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta),
            shadowElevation = 8.dp,
            modifier = Modifier.size(34.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = FeatherIcons.ChevronDown,
                    contentDescription = "Bajar al último mensaje",
                    tint = FDColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
}


@Composable
private fun DialogSelectorFechaVencimiento(
    destinoFecha: Pair<String, Boolean>?,
    mensajes: MutableList<MensajeChatInventario>,
    enviarMensaje: (String) -> Unit,
    onCerrar: () -> Unit
) {
    if (destinoFecha != null) {
        val calActual = remember { Calendar.getInstance() }
        val anioActual = calActual.get(Calendar.YEAR)
        val mesActual = calActual.get(Calendar.MONTH) + 1
        val fechaActualCard = if (destinoFecha.second) {
            mensajes.firstOrNull { it.id == destinoFecha.first }?.propuesta?.nuevoVencimiento.orEmpty()
        } else ""
        val partes = fechaActualCard.split("/")
        val mesInit = partes.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..12 } ?: mesActual
        val anioInit = partes.getOrNull(1)?.toIntOrNull()?.takeIf { it in anioActual..(anioActual + 5) } ?: anioActual

        Dialog(onDismissRequest = { onCerrar() }) {
            AplicarBloqueoTecladoVentana()
            SelectorMesFlotanteApple(
                modifier = Modifier.ignorarClickDerecho(),
                anioInicial = anioInit,
                mesInicial = mesInit,
                permitirMesesPasados = false,
                anioMaximo = anioActual + 5,
                onMesSeleccionado = { anioSel, mesSel ->
                    val mmYyyy = String.format("%02d/%d", mesSel, anioSel)
                    val (msgIdObjetivo, esEdicion) = destinoFecha
                    onCerrar()
                    if (esEdicion) {
                        val idx = mensajes.indexOfFirst { it.id == msgIdObjetivo }
                        val propActual = if (idx >= 0) mensajes[idx].propuesta else null
                        if (idx >= 0 && propActual != null) {
                            val nuevoResumen = if (propActual.nuevoVencimiento.isNotBlank() && propActual.resumenConfirmacion.contains(propActual.nuevoVencimiento)) {
                                propActual.resumenConfirmacion.replace(propActual.nuevoVencimiento, mmYyyy)
                            } else {
                                propActual.resumenConfirmacion
                            }
                            mensajes[idx] = mensajes[idx].copy(
                                propuesta = propActual.copy(
                                    nuevoVencimiento = mmYyyy,
                                    resumenConfirmacion = nuevoResumen
                                )
                            )
                        }
                    } else {
                        enviarMensaje(mmYyyy)
                    }
                }
            )
        }
    }
}


@Composable
private fun EncabezadoVioraSheet(
    saludTexto: String,
    expresionActual: ExpresionMascota,
    vozActiva: Boolean,
    onToggleVoz: () -> Unit,
    hayMensajes: Boolean,
    puedeCerrar: Boolean,
    onNuevaConsulta: () -> Unit,
    onCerrar: () -> Unit
) {                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MascotAvatarVivo(size = 32.dp, expresion = expresionActual)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Viora",
                                style = EstiloApple.cuerpo.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary,
                                maxLines = 1
                            )
                            Text(
                                text = saludTexto,
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                                color = FDColors.TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { onToggleVoz() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (vozActiva) FeatherIcons.Volume2 else FeatherIcons.VolumeX,
                                contentDescription = if (vozActiva) "Silenciar voz" else "Activar voz",
                                tint = if (vozActiva) EstiloApple.acento else FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }

                        if (hayMensajes) {
                            Text(
                                text = "Nueva consulta",
                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                                color = FDColors.TextSecondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(EstiloApple.fondoPista)
                                    .clickable(enabled = puedeCerrar) { onNuevaConsulta() }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable(enabled = puedeCerrar) { onCerrar() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = FeatherIcons.X,
                                contentDescription = "Cerrar",
                                tint = if (puedeCerrar) FDColors.TextSecondary else FDColors.TextTertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BriefingVacioViora(
    reporte: ReporteAuditorInventario,
    productos: List<PharmProduct>,
    scrollState: ScrollState,
    colorVioleta: Color,
    onAbrirProducto: (String, Int, String?) -> Unit,
    onSugerencia: (HallazgoInventario) -> Unit,
    onEnviar: (String) -> Unit
) {                            Column(
                                modifier = Modifier
                                    .widthIn(max = 620.dp)
                                    .fillMaxWidth()
                                    .verticalScroll(scrollState)
                                    .padding(horizontal = 24.dp, vertical = 20.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp)
                            ) {
                                // Agente moderno, no tablero: estado en una línea,
                                // saludo humano y pendientes de un toque. Nada acumulado.
                                val saludPct = if (reporte.productosActivos > 0) {
                                    (reporte.productosSanos.toFloat() / reporte.productosActivos.toFloat()).coerceIn(0f, 1f)
                                } else 1f

                                fun construirFilasHoy(): List<FilaHoy> {
                                    val filas = mutableListOf<FilaHoy>()
                                    val activosHoy = productos.filter { it.activo }
                                    activosHoy.flatMap { p ->
                                        p.lotes.filter { it.cantidad > 0.001 }.mapNotNull { lote ->
                                            val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
                                            if (dias != null && dias <= 7) Triple(p, lote, dias) else null
                                        }
                                    }.sortedBy { it.third }.take(2).forEach { (p, lote, dias) ->
                                        val detalle = when {
                                            dias < 0 -> "Lote ${lote.numero} · venció ${lote.vencimiento}"
                                            dias == 0 -> "Lote ${lote.numero} · vence hoy"
                                            dias == 1 -> "Lote ${lote.numero} · vence mañana"
                                            else -> "Lote ${lote.numero} · vence en $dias días"
                                        } + " · ${fmtCantHoy(lote.cantidad, p.empaque)}"
                                        filas += FilaHoy(
                                            titulo = p.name,
                                            detalle = detalle,
                                            accion = "Ver",
                                            icono = FeatherIcons.AlertTriangle,
                                            color = EstiloApple.rojo
                                        ) { onAbrirProducto(p.id, 0, lote.numero) }
                                    }
                                    activosHoy
                                        .filter { p -> p.stockBloqueado > 0 || p.lotes.any { it.cantidadBloqueada > 0.001 } }
                                        .take(2).forEach { p ->
                                            val cant = p.lotes.sumOf { it.cantidadBloqueada }
                                                .let { if (it > 0.001) it else p.stockBloqueado.toDouble() }
                                            val loteNum = p.lotes.firstOrNull { it.cantidadBloqueada > 0.001 }?.numero.orEmpty()
                                            filas += FilaHoy(
                                                titulo = p.name,
                                                detalle = "${fmtCantHoy(cant, p.empaque)} retenidos · no se venden",
                                                accion = "Ver",
                                                icono = FeatherIcons.Lock,
                                                color = EstiloApple.ambar
                                            ) { onAbrirProducto(p.id, 0, loteNum.ifBlank { null }) }
                                        }
                                    activosHoy.mapNotNull { p -> p.diasAutonomia?.let { p to it } }
                                        .filter { it.second <= 7 }.sortedBy { it.second }.take(2).forEach { (p, dias) ->
                                            filas += FilaHoy(
                                                titulo = p.name,
                                                detalle = when {
                                                    p.stockFisico <= 0.001 -> "Agotado · ${p.stockHumanReadable}"
                                                    dias == 0 -> "Se acaba hoy · ${p.stockHumanReadable}"
                                                    else -> "~$dias días de stock · ${p.stockHumanReadable}"
                                                },
                                                accion = "Pedir",
                                                icono = FeatherIcons.TrendingDown,
                                                color = EstiloApple.acento,
                                                onClick = { onEnviar("Pedir los que se acaban") }
                                            )
                                        }
                                    reporte.hallazgos
                                        .filter { it.tipo != TipoHallazgoInventario.LOTE_VENCIDO }.take(2).forEach { h ->
                                            val iconoColor: Pair<ImageVector, Color> = when (h.tipo) {
                                                TipoHallazgoInventario.SIN_PRECIO_VENTA ->
                                                    FeatherIcons.Tag to EstiloApple.ambar
                                                TipoHallazgoInventario.CATEGORIA_DUPLICADA ->
                                                    FeatherIcons.Layers to EstiloApple.acento
                                                else -> FeatherIcons.Copy to EstiloApple.acento
                                            }
                                            filas += FilaHoy(
                                                titulo = h.titulo,
                                                detalle = h.detalle,
                                                accion = h.etiquetaAccion,
                                                icono = iconoColor.first,
                                                color = iconoColor.second
                                            ) { onSugerencia(h) }
                                        }
                                    return filas.take(6)
                                }

                                val filasHoy = remember(productos, reporte.hallazgos) { construirFilasHoy() }

                                val colorSalud = if (saludPct >= 1f) EstiloApple.verde else EstiloApple.ambar
                                val porcentajeSalud = String.format(Locale.US, "%.0f%%", saludPct * 100f)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                                ) {
                                    MascotAvatarVivo(
                                        size = 84.dp,
                                        expresion = if (filasHoy.isEmpty()) {
                                            ExpresionMascota.FELIZ
                                        } else {
                                            ExpresionMascota.PREOCUPADO
                                        }
                                    )
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                Modifier.size(8.dp).clip(CircleShape)
                                                    .background(colorSalud)
                                            )
                                            Text(
                                                text = "${reporte.productosSanos} de ${reporte.productosActivos} en orden",
                                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                                                color = FDColors.TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Text(
                                                text = porcentajeSalud,
                                                style = EstiloApple.cuerpoPequeno.copy(
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = colorSalud
                                            )
                                        }
                                        Text(
                                            text = saludoHoy(),
                                            style = EstiloApple.tituloSeccion.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold),
                                            color = FDColors.TextPrimary
                                        )
                                        Text(
                                            text = "Toca un pendiente, o dime «resuelve todo» y me encargo.",
                                            style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp),
                                            color = FDColors.TextSecondary
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(50.dp))
                                                .background(EstiloApple.fondoPista)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth(saludPct)
                                                    .fillMaxHeight()
                                                    .background(colorSalud)
                                            )
                                        }
                                    }
                                }

                                // Filas del briefing: vence esta semana, retenidos,
                                // se acaba pronto y hallazgos del auditor. Cada fila
                                // es escaneable en un vistazo: ícono, título corto,
                                // una línea de detalle y su acción a la derecha.

                                // ¿Hay algo que el agente puede resolver solo?
                                // (pausar/unificar, retirar vencidos, cargar pedido).
                                val hayAutoResoluble = remember(productos, reporte.hallazgos) {
                                    // El botón solo aparece si hay pasos que ESTE
                                    // rol sí puede ejecutar.
                                    val puedeCostosAqui = PermisosChatbot.puedeCostos()
                                    val tieneComprasAqui =
                                        PermisosChatbot.tieneModulo(PermisosChatbot.MODULO_COMPRAS)
                                    val hayPausablesOUnificables = puedeCostosAqui && reporte.hallazgos.any {
                                        it.puedeCorregirAuto && it.tipo in listOf(
                                            TipoHallazgoInventario.PRODUCTO_PRUEBA,
                                            TipoHallazgoInventario.PRODUCTO_DUPLICADO,
                                            TipoHallazgoInventario.CATEGORIA_DUPLICADA
                                        )
                                    }
                                    val hayVencidos = puedeCostosAqui && productos.any { p ->
                                        p.activo && p.lotes.any { lote ->
                                            lote.cantidad > 0.001 &&
                                                ((FechaVencimientoHelper.diasHastaVencer(lote.vencimiento) ?: 99) < 0)
                                        }
                                    }
                                    val hayPedibles = tieneComprasAqui && productos.any { p ->
                                        p.activo &&
                                            (p.proveedorId.isNotBlank() ||
                                                (p.proveedor.isNotBlank() && !p.proveedor.equals("Sin Proveedor", ignoreCase = true))) &&
                                            (p.stockFisico <= 0.001 || ((p.diasAutonomia ?: Int.MAX_VALUE) <= 7))
                                    }
                                    hayPausablesOUnificables || hayVencidos || hayPedibles
                                }

                                if (filasHoy.isEmpty()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            Modifier.size(36.dp).clip(CircleShape)
                                                .background(EstiloApple.verde.copy(alpha = 0.13f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(FeatherIcons.CheckCircle, contentDescription = null, tint = EstiloApple.verde, modifier = Modifier.size(17.dp))
                                        }
                                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                            Text(
                                                text = "Todo en orden por ahora",
                                                style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                                                color = FDColors.TextPrimary
                                            )
                                            Text(
                                                text = "Nada urgente en tu inventario hoy.",
                                                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                                color = FDColors.TextSecondary
                                            )
                                        }
                                    }
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(20.dp),
                                        color = EstiloApple.fondoTarjeta,
                                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                                    ) {
                                        Column {
                                            filasHoy.forEachIndexed { indice, fila ->
                                                FilaBriefingHoy(fila)
                                                if (indice < filasHoy.lastIndex) {
                                                    HorizontalDivider(
                                                        thickness = 0.5.dp,
                                                        color = EstiloApple.bordeTarjeta,
                                                        modifier = Modifier.padding(start = 64.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                // Atajos de conversación: tres preguntas que el
                                // cerebro local responde sin salir a la nube.
                                // Neutros a propósito: el color es del botón
                                // principal, no de las sugerencias.
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "También puedes preguntarme:",
                                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf(
                                            "¿Qué se acaba esta semana?",
                                            "¿Cuánto vale el inventario?",
                                            "¿Hay productos sin precio?"
                                        ).forEach { pregunta ->
                                            Surface(
                                                shape = RoundedCornerShape(50.dp),
                                                color = EstiloApple.fondoTarjeta,
                                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                                                modifier = Modifier.clickable { onEnviar(pregunta) }
                                            ) {
                                                Text(
                                                    text = pregunta,
                                                    style = EstiloApple.cuerpoPequeno.copy(
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Medium
                                                    ),
                                                    color = FDColors.TextPrimary,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // La acción va DESPUÉS de la información: primero
                                // lees qué pasa, recién ahí decides resolver todo.
                                if (hayAutoResoluble) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(Brush.horizontalGradient(listOf(EstiloApple.acento, colorVioleta)))
                                            .clickable { onEnviar("Resuelve todo") }
                                            .padding(horizontal = 20.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(FeatherIcons.Zap, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                            Text(
                                                text = "Resolver todo por mí",
                                                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                                                color = Color.White
                                            )
                                        }
                                    }
                                }

                            }
}


@Suppress("DEPRECATION")
@Composable
private fun BotonCopiarMensajeApple(
    texto: String,
    destacado: Boolean
) {
    val clipboard = LocalClipboardManager.current
    var copiado by remember(texto) { mutableStateOf(false) }

    LaunchedEffect(copiado) {
        if (copiado) {
            delay(1500)
            copiado = false
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable {
                clipboard.setText(AnnotatedString(texto))
                copiado = true
            }
            .padding(horizontal = 6.dp, vertical = 3.dp)
            .graphicsLayer {
                alpha = if (copiado || destacado) 1f else 0.45f
            }
    ) {
        Icon(
            imageVector = if (copiado) FeatherIcons.Check else FeatherIcons.Copy,
            contentDescription = if (copiado) "Copiado" else "Copiar mensaje",
            tint = if (copiado) EstiloApple.verde else FDColors.TextSecondary,
            modifier = Modifier.size(13.dp)
        )
        if (copiado || destacado) {
            Text(
                text = if (copiado) "Copiado" else "Copiar",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = if (copiado) EstiloApple.verde else FDColors.TextSecondary
            )
        }
    }
}

private fun Modifier.ignorarClickDerecho(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        var secundarioActivo = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                secundarioActivo = true
                event.changes.forEach { it.consume() }
            } else if (secundarioActivo) {
                event.changes.forEach { it.consume() }
                if (event.type == PointerEventType.Release && !event.buttons.isSecondaryPressed) {
                    secundarioActivo = false
                }
            }
        }
    }
}

private data class FilaHoy(
    val titulo: String,
    val detalle: String,
    val accion: String,
    val icono: ImageVector,
    val color: Color,
    val onAccion: (() -> Unit)? = null,
    val onClick: () -> Unit
)

@Composable
private fun FilaBriefingHoy(fila: FilaHoy) {
    // Fila agrupada: insignia con el ícono propio de cada pendiente +
    // título + una línea + chevron. Tocar la fila ES la acción.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { fila.onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(fila.color.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = fila.icono,
                contentDescription = null,
                tint = fila.color,
                modifier = Modifier.size(19.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = fila.titulo,
                style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = fila.detalle,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            FeatherIcons.ChevronRight,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

private fun saludoHoy(): String {
    val hora = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hora < 12 -> "Buenos días"
        hora < 20 -> "Buenas tardes"
        else -> "Buenas noches"
    }
}

private fun fmtCantHoy(valor: Double, empaque: String): String {
    val n = if (valor % 1.0 == 0.0) {
        valor.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
    }
    val emp = empaque.lowercase().trim().ifBlank { "und" }
    val plural = when {
        emp.endsWith("s") || valor == 1.0 -> emp
        emp == "blíster" -> "blísteres"
        else -> emp + "s"
    }
    return "$n $plural"
}

@Composable
private fun MensajeVioraEstructurado(
    texto: String,
    animar: Boolean = false,
    onAnimacionCompleta: () -> Unit = {}
) {
    // Revelado progresivo solo en pantalla: el texto ya llegó completo y
    // validado; esto nunca toca el historial ni el orden de llegada.
    // Respeta la escala de animaciones del sistema (accesibilidad).
    val context = LocalContext.current
    val animacionPermitida = remember {
        Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        ) > 0f
    }
    val debeAnimar = animar && animacionPermitida
    var mostrarHasta by remember(texto, debeAnimar) {
        mutableIntStateOf(if (debeAnimar) 0 else texto.length)
    }
    LaunchedEffect(texto, debeAnimar) {
        if (!debeAnimar) return@LaunchedEffect
        val paso = maxOf(1, texto.length / 90)
        while (mostrarHasta < texto.length) {
            mostrarHasta = (mostrarHasta + paso).coerceAtMost(texto.length)
            delay(16)
        }
        onAnimacionCompleta()
    }
    val textoVisible = if (debeAnimar) texto.take(mostrarHasta) else texto
    val lineas = remember(textoVisible) {
        textoVisible.trim().lines()
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        lineas.forEach { lineaRaw ->
            val linea = lineaRaw.trim()
            if (linea.isEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
            } else if (linea.startsWith("• ") || linea.startsWith("- ") || linea.startsWith("* ")) {
                val contenido = linea.drop(2).trim()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "•",
                        style = EstiloApple.cuerpo.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextSecondary
                    )
                    Text(
                        text = contenido,
                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val esEncabezadoSeccion = linea.endsWith(":") && linea.length <= 52
                Text(
                    text = linea,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = if (esEncabezadoSeccion) 13.5.sp else 15.sp,
                        fontWeight = if (esEncabezadoSeccion) FontWeight.SemiBold else FontWeight.Normal,
                        lineHeight = 22.sp
                    ),
                    color = if (esEncabezadoSeccion) FDColors.TextSecondary else FDColors.TextPrimary
                )
            }
        }
    }
}

enum class ExpresionMascota { NORMAL, FELIZ, PREOCUPADO, PENSANDO, TRABAJANDO }

/**
 * Mascota Viora VIVA: farmacéutica con bata blanca dibujada en vectorial,
 * con parpadeo esporádico, inclinación de cabeza y expresiones según el
 * momento del chat (trabajando, pensando, feliz al completar, preocupada
 * cuando hay pendientes). Sin animaciones continuas: solo reacciona, para
 * no costarle frames al scroll (R34). Espejo animable del arte maestro
 * SVG (docs/mascota-viora) creado para Figma.
 */
@Composable
private fun MascotAvatarVivo(
    size: Dp,
    expresion: ExpresionMascota = ExpresionMascota.NORMAL,
    animado: Boolean = true,
    modifier: Modifier = Modifier
) {
    // Parpadeo esporádico (sin reloj continuo: duerme entre parpadeos).
    var parpadeo by remember { mutableStateOf(false) }
    if (animado) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(kotlin.random.Random.nextLong(2600L, 4600L))
                parpadeo = true
                delay(140L)
                parpadeo = false
            }
        }
    }
    // Brinquito alegre al ponerse feliz; vuelve solo a su tamaño.
    val escalaFeliz by animateFloatAsState(
        targetValue = if (expresion == ExpresionMascota.FELIZ) 1.07f else 1f,
        animationSpec = spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMedium),
        label = "mascota_feliz"
    )
    Box(
        modifier = modifier.size(size).clip(CircleShape)
            .graphicsLayer { scaleX = escalaFeliz; scaleY = escalaFeliz },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val u = this.size.minDimension / 100f
            fun o(x: Float, y: Float) = Offset(x * u, y * u)
            val esFeliz = expresion == ExpresionMascota.FELIZ
            val esPreocupado = expresion == ExpresionMascota.PREOCUPADO
            val esPensando = expresion == ExpresionMascota.PENSANDO
            val esTrabajando = expresion == ExpresionMascota.TRABAJANDO

            // Fondo retrato cálido oscuro
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF2E4B7D), Color(0xFF16233D)),
                    startY = 0f,
                    endY = this.size.height
                )
            )

            // Cuello
            drawRect(Color(0xFFF0C297), topLeft = o(45f, 52f), size = Size(10f * u, 12f * u))

            // Bata blanca (cuerpo) con escote en V
            val bata = Path().apply {
                moveTo(22f * u, 100f * u)
                lineTo(28f * u, 64f * u)
                quadraticBezierTo(34f * u, 58f * u, 43f * u, 57f * u)
                lineTo(50f * u, 66f * u)
                lineTo(57f * u, 57f * u)
                quadraticBezierTo(66f * u, 58f * u, 72f * u, 64f * u)
                lineTo(78f * u, 100f * u)
                close()
            }
            drawPath(
                bata,
                brush = Brush.verticalGradient(
                    colors = listOf(Color.White, Color(0xFFE4ECF8)),
                    startY = 55f * u,
                    endY = 100f * u
                )
            )
            // Pijama quirúrgica (escote)
            val escote = Path().apply {
                moveTo(43f * u, 57f * u)
                lineTo(57f * u, 57f * u)
                lineTo(50f * u, 73f * u)
                close()
            }
            drawPath(escote, Color(0xFF0E9594))
            // Solapas y costura central de la bata
            drawLine(Color(0xFFCBD8EA), o(43f, 57f), o(50f, 73f), strokeWidth = 2f * u, cap = StrokeCap.Round)
            drawLine(Color(0xFFCBD8EA), o(57f, 57f), o(50f, 73f), strokeWidth = 2f * u, cap = StrokeCap.Round)
            drawLine(Color(0xFFD5DFEE), o(50f, 73f), o(50f, 100f), strokeWidth = 1.8f * u)
            // Botones
            drawCircle(Color(0xFF8FA3BC), radius = 1.7f * u, center = o(50f, 82f))
            drawCircle(Color(0xFF8FA3BC), radius = 1.7f * u, center = o(50f, 92f))
            // Cruz roja en el pecho
            drawRoundRect(Color(0xFFEF4444), topLeft = o(61.3f, 73f), size = Size(3.4f * u, 12f * u), cornerRadius = CornerRadius(1f * u, 1f * u))
            drawRoundRect(Color(0xFFEF4444), topLeft = o(57f, 77.3f), size = Size(12f * u, 3.4f * u), cornerRadius = CornerRadius(1f * u, 1f * u))
            // Estetoscopio alrededor del cuello
            val estetoscopio = Path().apply {
                moveTo(35f * u, 62f * u)
                quadraticBezierTo(50f * u, 90f * u, 65f * u, 62f * u)
            }
            drawPath(estetoscopio, Color(0xFF334155), style = Stroke(width = 2.6f * u, cap = StrokeCap.Round))
            drawCircle(Color(0xFF334155), radius = 3.4f * u, center = o(37f, 82f))
            drawCircle(Color(0xFFCBD5E1), radius = 1.5f * u, center = o(37f, 82f))

            // Portapapeles cuando está trabajando/pensando
            if (esTrabajando || esPensando) {
                withTransform({ rotate(if (esTrabajando) -6f else -3f, pivot = o(50f, 84f)) }) {
                    drawRoundRect(Color(0xFFB07D4F), topLeft = o(37f, 68f), size = Size(26f * u, 32f * u), cornerRadius = CornerRadius(3f * u, 3f * u))
                    drawRoundRect(Color.White, topLeft = o(40.5f, 73f), size = Size(19f * u, 24f * u), cornerRadius = CornerRadius(1.5f * u, 1.5f * u))
                    drawLine(Color(0xFF94A3B8), o(43.5f, 80f), o(56.5f, 80f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                    drawLine(Color(0xFF94A3B8), o(43.5f, 86f), o(54.5f, 86f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                    drawLine(Color(0xFF94A3B8), o(43.5f, 92f), o(55.5f, 92f), strokeWidth = 1.6f * u, cap = StrokeCap.Round)
                    drawRoundRect(Color(0xFF64748B), topLeft = o(45f, 65.5f), size = Size(10f * u, 5f * u), cornerRadius = CornerRadius(2f * u, 2f * u))
                }
            }

            // Cabeza con leve inclinación según expresión
            val inclinacion = when (expresion) {
                ExpresionMascota.PENSANDO -> -2.5f
                ExpresionMascota.TRABAJANDO -> 2.5f
                else -> 0f
            }
            withTransform({ rotate(inclinacion, pivot = o(50f, 46f)) }) {
                // Orejas y cabeza
                drawCircle(Color(0xFFFFDCB8), radius = 4.2f * u, center = o(29.5f, 41f))
                drawCircle(Color(0xFFFFDCB8), radius = 4.2f * u, center = o(70.5f, 41f))
                drawCircle(Color(0xFFFFDCB8), radius = 21f * u, center = o(50f, 38f))
                // Pelo: flequillo superior
                val pelo = Path().apply {
                    moveTo(29f * u, 41f * u)
                    quadraticBezierTo(32f * u, 14f * u, 50f * u, 15f * u)
                    quadraticBezierTo(68f * u, 14f * u, 71f * u, 41f * u)
                    quadraticBezierTo(60f * u, 29f * u, 50f * u, 33f * u)
                    quadraticBezierTo(40f * u, 29f * u, 29f * u, 41f * u)
                    close()
                }
                drawPath(pelo, Color(0xFF4A3226))
                // Cejas según expresión
                val colorCeja = Color(0xFF4A3226)
                if (esPreocupado) {
                    drawLine(colorCeja, o(37f, 35f), o(45f, 32f), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                    drawLine(colorCeja, o(63f, 35f), o(55f, 32f), strokeWidth = 1.9f * u, cap = StrokeCap.Round)
                } else if (esFeliz) {
                    drawLine(colorCeja, o(37f, 32f), o(45f, 31f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                    drawLine(colorCeja, o(55f, 31f), o(63f, 32f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                } else if (esPensando) {
                    drawLine(colorCeja, o(37f, 34f), o(45f, 33f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                    drawLine(colorCeja, o(55f, 31.5f), o(63f, 32.5f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                } else {
                    drawLine(colorCeja, o(37f, 34f), o(45f, 33f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                    drawLine(colorCeja, o(55f, 33f), o(63f, 34f), strokeWidth = 1.8f * u, cap = StrokeCap.Round)
                }
                // Ojos: arcos felices, parpadeo o abiertos (brillo según mirada)
                if (esFeliz) {
                    val ojoIzq = Path().apply {
                        addArc(Rect(o(38f, 36f), Size(7f * u, 7f * u)), 180f, 180f)
                    }
                    val ojoDer = Path().apply {
                        addArc(Rect(o(55f, 36f), Size(7f * u, 7f * u)), 180f, 180f)
                    }
                    drawPath(ojoIzq, Color(0xFF263238), style = Stroke(width = 2f * u, cap = StrokeCap.Round))
                    drawPath(ojoDer, Color(0xFF263238), style = Stroke(width = 2f * u, cap = StrokeCap.Round))
                } else if (parpadeo && animado) {
                    drawLine(Color(0xFF263238), o(38.5f, 41.5f), o(44f, 41.5f), strokeWidth = 2f * u, cap = StrokeCap.Round)
                    drawLine(Color(0xFF263238), o(56f, 41.5f), o(61.5f, 41.5f), strokeWidth = 2f * u, cap = StrokeCap.Round)
                } else {
                    drawOval(Color(0xFF263238), topLeft = o(38.5f, 38f), size = Size(5.5f * u, 7f * u))
                    drawOval(Color(0xFF263238), topLeft = o(56f, 38f), size = Size(5.5f * u, 7f * u))
                    val dxBrillo = when (expresion) {
                        ExpresionMascota.PENSANDO -> 1.2f to -0.8f
                        ExpresionMascota.TRABAJANDO -> 0.8f to 1.2f
                        else -> 0f to 0f
                    }
                    drawCircle(Color.White, radius = 1.1f * u, center = o(40.3f + dxBrillo.first, 40f + dxBrillo.second))
                    drawCircle(Color.White, radius = 1.1f * u, center = o(57.8f + dxBrillo.first, 40f + dxBrillo.second))
                }
                if (esPreocupado) {
                    // Gota de sudor en la sien
                    val gota = Path().apply {
                        moveTo(71.5f * u, 24f * u)
                        quadraticBezierTo(75f * u, 30f * u, 71.5f * u, 33f * u)
                        quadraticBezierTo(68f * u, 30f * u, 71.5f * u, 24f * u)
                        close()
                    }
                    drawPath(gota, Color(0xFF7DD3FC))
                }
                // Nariz
                val nariz = Path().apply {
                    moveTo(48.5f * u, 45f * u)
                    quadraticBezierTo(50f * u, 47.5f * u, 51.5f * u, 45f * u)
                }
                drawPath(nariz, Color(0xFFE8A97E), style = Stroke(width = 1.4f * u, cap = StrokeCap.Round))
                // Boca según expresión
                when (expresion) {
                    ExpresionMascota.FELIZ -> {
                        val boca = Path().apply {
                            addArc(Rect(o(41f, 43f), Size(18f * u, 14f * u)), 15f, 150f)
                            close()
                        }
                        drawPath(boca, Color(0xFF7C3F21))
                        drawOval(
                            Color(0xFFFF8FA3),
                            topLeft = o(45.5f, 52f),
                            size = Size(9f * u, 4f * u)
                        )
                    }
                    ExpresionMascota.PREOCUPADO -> {
                        val boca = Path().apply {
                            moveTo(45f * u, 51f * u)
                            quadraticBezierTo(47.5f * u, 49.5f * u, 50f * u, 51f * u)
                            quadraticBezierTo(52.5f * u, 52.5f * u, 55f * u, 51f * u)
                        }
                        drawPath(boca, Color(0xFF9C5B33), style = Stroke(width = 2f * u, cap = StrokeCap.Round))
                    }
                    ExpresionMascota.PENSANDO -> {
                        drawCircle(
                            Color(0xFF9C5B33),
                            radius = 2f * u,
                            center = o(52f, 50f),
                            style = Stroke(width = 1.8f * u)
                        )
                    }
                    ExpresionMascota.TRABAJANDO -> {
                        drawLine(Color(0xFF9C5B33), o(45f, 50.5f), o(54f, 50.5f), strokeWidth = 2f * u, cap = StrokeCap.Round)
                    }
                    ExpresionMascota.NORMAL -> {
                        val sonrisa = Path().apply {
                            addArc(Rect(o(42f, 42f), Size(16f * u, 12f * u)), 15f, 150f)
                        }
                        drawPath(sonrisa, Color(0xFF9C5B33), style = Stroke(width = 2.2f * u, cap = StrokeCap.Round))
                    }
                }
                // Rubor (más marcado al verse feliz)
                val alphaRubor = if (esFeliz) 0.65f else 0.45f
                drawOval(Color(0xFFFF9D9D).copy(alpha = alphaRubor), topLeft = o(32f, 45f), size = Size(9f * u, 5f * u))
                drawOval(Color(0xFFFF9D9D).copy(alpha = alphaRubor), topLeft = o(59f, 45f), size = Size(9f * u, 5f * u))
            }
        }
    }
}


@Composable
private fun CheckmarkConExplosionCanvas(
    color: Color,
    size: Dp,
    animar: Boolean = true
) {
    var iniciado by remember(animar) { mutableStateOf(!animar) }
    LaunchedEffect(Unit) { if (animar) iniciado = true }

    val escala by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0.45f,
        animationSpec = spring(dampingRatio = 0.50f, stiffness = Spring.StiffnessMediumLow),
        label = "exp_escala"
    )
    val progreso by animateFloatAsState(
        targetValue = if (iniciado) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "exp_trazo"
    )

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { scaleX = escala; scaleY = escala }
    ) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val radioBase = this.size.minDimension * 0.36f

        // Destello radial de partículas al completar la orden
        val alphaParticulas = (1f - progreso).coerceIn(0f, 1f) * 0.85f
        if (alphaParticulas > 0.02f) {
            val cantParticulas = 8
            for (i in 0 until cantParticulas) {
                val ang = (i.toFloat() / cantParticulas) * (2.0 * Math.PI)
                val dist = radioBase * (1.05f + progreso * 0.85f)
                val px = cx + (cos(ang) * dist).toFloat()
                val py = cy + (sin(ang) * dist).toFloat()
                drawCircle(
                    color = color.copy(alpha = alphaParticulas),
                    radius = 2.2.dp.toPx() * (1f - progreso * 0.5f),
                    center = Offset(px, py)
                )
            }
        }

        drawCircle(color = color.copy(alpha = 0.14f), radius = radioBase)
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progreso,
            useCenter = false,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
        )

        val w = this.size.width
        val h = this.size.height
        val p1 = Offset(w * 0.30f, h * 0.52f)
        val p2 = Offset(w * 0.44f, h * 0.66f)
        val p3 = Offset(w * 0.71f, h * 0.38f)
        val path = Path().apply {
            moveTo(p1.x, p1.y)
            if (progreso <= 0.45f) {
                val seg = (progreso / 0.45f).coerceIn(0f, 1f)
                lineTo(p1.x + (p2.x - p1.x) * seg, p1.y + (p2.y - p1.y) * seg)
            } else {
                lineTo(p2.x, p2.y)
                val seg = ((progreso - 0.45f) / 0.55f).coerceIn(0f, 1f)
                lineTo(p2.x + (p3.x - p2.x) * seg, p2.y + (p3.y - p2.y) * seg)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = 2.3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Ecualizador fluido de barras redondeadas que reacciona en GPU al volumen real del micrófono.
 */
@Composable
private fun OndaVozVivaApple(
    nivel: Float,
    colorPrimario: Color,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "ondaVoz")
    val fase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "faseOnda"
    )
    val colorSecundario = Color(0xFF5E5CE6)
    val pesosBase = remember { listOf(0.42f, 0.72f, 1.0f, 0.68f, 0.92f, 0.56f, 0.38f) }

    Canvas(
        modifier = modifier
            .widthIn(min = 44.dp)
            .size(width = 46.dp, height = 24.dp)
    ) {
        val cantidad = pesosBase.size
        val anchoBarra = 3.2.dp.toPx()
        val espacio = (size.width - cantidad * anchoBarra) / (cantidad - 1).coerceAtLeast(1)
        val centroY = size.height / 2f
        val amplitud = (0.24f + nivel * 0.76f).coerceIn(0.24f, 1f)

        pesosBase.forEachIndexed { idx, peso ->
            val oscilacion = 0.5f + 0.5f * sin(fase + idx * 0.85f).toFloat()
            val altura = (size.height * (0.18f + 0.82f * peso * amplitud * (0.45f + 0.55f * oscilacion)))
                .coerceIn(4.dp.toPx(), size.height)
            val x = idx * (anchoBarra + espacio) + anchoBarra / 2f
            val colorBarra = if (idx % 2 == 0) colorPrimario else colorSecundario
            drawLine(
                color = colorBarra,
                start = Offset(x, centroY - altura / 2f),
                end = Offset(x, centroY + altura / 2f),
                strokeWidth = anchoBarra,
                cap = StrokeCap.Round
            )
        }
    }
}
