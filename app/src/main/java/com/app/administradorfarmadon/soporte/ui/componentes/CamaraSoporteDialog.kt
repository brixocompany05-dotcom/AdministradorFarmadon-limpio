package com.app.administradorfarmadon.soporte.ui.componentes

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Cámara integrada con CameraX para Soporte:
 * - Cambio entre cámara trasera y frontal.
 * - Control de flash (Apagado / Encendido / Auto), incluyendo flash de pantalla
 *   en cámara frontal para que funcione incluso en tablets sin LED frontal.
 * - Entrega el Bitmap capturado directamente al editor tipo WhatsApp.
 */
@Composable
fun CamaraSoporteDialog(
    onCerrar: () -> Unit,
    onFotoCapturada: (Bitmap) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var flashPantallaActivo by remember { mutableStateOf(false) }
    var tomandoFoto by remember { mutableStateOf(false) }
    var errorCamara by remember { mutableStateOf<String?>(null) }

    val previewView = remember { PreviewView(context) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }

    LaunchedEffect(lensFacing, flashMode) {
        try {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                try {
                    val provider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val capture = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .setFlashMode(flashMode)
                        .build()

                    val selector = CameraSelector.Builder()
                        .requireLensFacing(lensFacing)
                        .build()

                    provider.unbindAll()
                    provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                    imageCapture = capture
                    errorCamara = null
                } catch (e: Exception) {
                    errorCamara = "No se pudo iniciar esta cámara en el dispositivo."
                }
            }, ContextCompat.getMainExecutor(context))
        } catch (_: Exception) {
            errorCamara = "No se pudo acceder a la cámara."
        }
    }

    Dialog(
        onDismissRequest = onCerrar,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Flash de pantalla blanco para cámara frontal cuando flash está encendido
            if (flashPantallaActivo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.White.copy(alpha = 0.94f))
                )
            }

            // Controles superiores: Cerrar y Flash (disponible en trasera y frontal)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 20.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier
                        .size(44.dp)
                        .toqueApple(onClick = onCerrar)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cerrar cámara",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (flashMode != ImageCapture.FLASH_MODE_OFF) Color(0xFFFFD60A).copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(
                        0.8.dp,
                        if (flashMode != ImageCapture.FLASH_MODE_OFF) Color(0xFFFFD60A) else Color.White.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .height(42.dp)
                        .toqueApple {
                            flashMode = when (flashMode) {
                                ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                else -> ImageCapture.FLASH_MODE_OFF
                            }
                            imageCapture?.flashMode = flashMode
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val (iconoFlash, textoFlash, colorFlash) = when (flashMode) {
                            ImageCapture.FLASH_MODE_ON -> Triple(Icons.Rounded.FlashOn, "Flash activo", Color(0xFFFFD60A))
                            ImageCapture.FLASH_MODE_AUTO -> Triple(Icons.Rounded.FlashAuto, "Flash auto", Color(0xFFFFD60A))
                            else -> Triple(Icons.Rounded.FlashOff, "Sin flash", Color.White)
                        }
                        Icon(
                            imageVector = iconoFlash,
                            contentDescription = textoFlash,
                            tint = colorFlash,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = textoFlash,
                            color = colorFlash,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (errorCamara != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Text(
                        text = errorCamara.orEmpty(),
                        color = Color.White,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }

            // Controles inferiores: Disparador + Cambio frontal/trasera
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 28.dp, start = 28.dp, end = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Spacer(modifier = Modifier.size(50.dp))

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (tomandoFoto) Color.White.copy(alpha = 0.5f) else Color.White)
                        .toqueApple(enabled = !tomandoFoto && imageCapture != null) {
                            val cap = imageCapture ?: return@toqueApple
                            tomandoFoto = true
                            scope.launch {
                                val usarFlashPantalla =
                                    lensFacing == CameraSelector.LENS_FACING_FRONT &&
                                        flashMode != ImageCapture.FLASH_MODE_OFF
                                if (usarFlashPantalla) {
                                    flashPantallaActivo = true
                                    delay(180L)
                                }
                                cap.takePicture(
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            flashPantallaActivo = false
                                            val bmp = imageProxyABitmapRotado(image)
                                            image.close()
                                            tomandoFoto = false
                                            if (bmp != null) {
                                                onFotoCapturada(bmp)
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            flashPantallaActivo = false
                                            tomandoFoto = false
                                            errorCamara = "No se pudo capturar la foto."
                                        }
                                    }
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (tomandoFoto) {
                        CargaApple(size = 24.dp, strokeWidth = 2.5.dp, color = Color.Black)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.55f),
                    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.25f)),
                    modifier = Modifier
                        .size(50.dp)
                        .toqueApple {
                            lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                CameraSelector.LENS_FACING_FRONT
                            } else {
                                CameraSelector.LENS_FACING_BACK
                            }
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = "Cambiar cámara frontal o trasera",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun imageProxyABitmapRotado(image: ImageProxy): Bitmap? = try {
    val buffer = image.planes[0].buffer
    val bytes = ByteArray(buffer.remaining())
    buffer.get(bytes)
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val rot = image.imageInfo.rotationDegrees.toFloat()
    if (rot != 0f) {
        val matrix = Matrix().apply { postRotate(rot) }
        val rotado = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (rotado !== raw) raw.recycle()
        rotado
    } else {
        raw
    }
} catch (_: Exception) {
    null
}
