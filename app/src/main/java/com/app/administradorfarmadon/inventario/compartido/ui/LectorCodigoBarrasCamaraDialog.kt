package com.app.administradorfarmadon.inventario.compartido.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.content.pm.PackageManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

/**
 * Explica para qué necesita la cámara el lector de códigos.
 *
 * @return Mensaje en lenguaje de persona.
 */
internal fun mensajePermisoCamaraParaQue(): String =
    "La cámara sirve para leer el código de barras del producto sin escribirlo a mano."

/**
 * Explica cómo activar el permiso de cámara denegado.
 *
 * @return Pasos en lenguaje de persona.
 */
internal fun mensajePermisoCamaraComoActivar(): String =
    "Actívala en Ajustes del teléfono > Aplicaciones > Farmadon > Permisos > Cámara."

/**
 * Decide si corresponde mostrar la explicación del permiso denegado.
 *
 * @param tienePermiso Verdadero si la cámara está permitida.
 * @param denegado Verdadero si la persona negó el permiso.
 * @return Verdadero cuando hay que explicar en vez de cerrar en silencio.
 */
internal fun debeMostrarExplicacionPermiso(tienePermiso: Boolean, denegado: Boolean): Boolean =
    !tienePermiso && denegado

/**
 * Aviso cuando la cámara no se pudo abrir.
 *
 * @return Mensaje en lenguaje de persona con el siguiente paso.
 */
internal fun mensajeErrorCamara(): String =
    "No se pudo abrir la cámara. Revisa que ninguna otra aplicación la esté usando y vuelve a intentar."

/**
 * Aviso que explica por qué se necesita la cámara y cómo activarla.
 *
 * Se muestra cuando la persona negó el permiso, en vez de cerrar en silencio.
 * Ofrece abrir los ajustes, reintentar o volver.
 *
 * @param onReintentar Vuelve a pedir el permiso de cámara.
 * @param onDismiss Cierra el lector.
 */
@Composable
private fun ExplicacionPermisoCamara(
    onReintentar: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = FDColors.Surface,
            border = BorderStroke(1.dp, FDColors.Border)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    "Se necesita la cámara",
                    style = FDType.Heading3.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextPrimary
                )
                Text(
                    mensajePermisoCamaraParaQue(),
                    style = FDType.Body.copy(fontSize = 13.5.sp),
                    color = FDColors.TextSecondary
                )
                Text(
                    mensajePermisoCamaraComoActivar(),
                    style = FDType.BodySmall.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text("Volver") }
                    TextButton(onClick = onReintentar) { Text("Reintentar") }
                    Button(
                        onClick = {
                            val destino = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null)
                            )
                            destino.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(destino)
                        }
                    ) { Text("Abrir ajustes") }
                }
            }
        }
    }
}

/**
 * Aviso a pantalla completa cuando la cámara falla al abrir.
 *
 * Reemplaza el negro mudo: explica qué pasó y ofrece volver.
 *
 * @param mensaje Causa en lenguaje de persona.
 * @param onVolver Cierra el lector.
 */
@Composable
private fun AvisoErrorCamara(
    mensaje: String,
    onVolver: () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                "No se pudo abrir la cámara",
                style = FDType.Heading3.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                color = Color.White
            )
            Text(
                mensaje,
                style = FDType.Body.copy(fontSize = 13.5.sp, textAlign = TextAlign.Center),
                color = Color.White.copy(alpha = 0.8f)
            )
            Button(onClick = onVolver) { Text("Volver") }
        }
    }
}

/**
 * Escáner de Código de Barras de Alta Velocidad (Google ML Kit Vision).
 * Optimizado para:
 * - Manos temblorosas (30 frames/segundo con descarte de latencia).
 * - Cámaras de baja resolución y cajas arrugadas / cilíndricas.
 * - Feedback háptico instantáneo en <50ms.
 */
@Composable
fun LectorCodigoBarrasCamaraDialog(
    onCodigoDetectado: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    var permisoDenegado by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasCameraPermission = isGranted
        if (isGranted) permisoDenegado = false
        if (!isGranted) {
            permisoDenegado = true
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (!hasCameraPermission && !permisoDenegado) return

    if (debeMostrarExplicacionPermiso(hasCameraPermission, permisoDenegado)) {
        ExplicacionPermisoCamara(
            onReintentar = { permissionLauncher.launch(Manifest.permission.CAMERA) },
            onDismiss = onDismiss
        )
        return
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            CameraPreviewScanner(
                onVolver = onDismiss,
                onScanned = { rawCode ->
                    emitirVibracionExito(context)
                    onCodigoDetectado(rawCode.trim())
                    onDismiss()
                },
                modifier = Modifier.fillMaxSize()
            )

            // ── SUPERPOSICIÓN DE VISOR Y CONTROLES ──
            ScannerOverlay(
                onClose = onDismiss,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
/**
 * Vista previa de la cámara con lectura de códigos de barras.
 *
 * Si la cámara falla al abrir, muestra un aviso en vez de negro mudo.
 *
 * @param onScanned Avisa el código leído.
 * @param onVolver Cierra el lector (usado por el aviso de falla).
 * @param modifier Modificador externo.
 */
private fun CameraPreviewScanner(
    onScanned: (String) -> Unit,
    onVolver: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    var isScanFinished by remember { mutableStateOf(false) }

    var cameraProviderInstance by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var cameraInstance by remember { mutableStateOf<Camera?>(null) }
    var isTorchOn by remember { mutableStateOf(false) }
    var errorCamara by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraProviderInstance?.unbindAll()
                cameraExecutor.shutdown()
            } catch (e: Exception) {
                Log.e("BarcodeScanner", "Error al liberar cámara: ${e.message}")
            }
        }
    }

    Box(modifier = modifier) {
        AndroidView(
            factory = { ctx ->
                val previewView = PreviewView(ctx).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                }

                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                cameraProviderFuture.addListener({
                    try {
                        val cameraProvider = cameraProviderFuture.get()
                        cameraProviderInstance = cameraProvider

                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }

                        val options = BarcodeScannerOptions.Builder()
                            .setBarcodeFormats(
                                Barcode.FORMAT_EAN_13,
                                Barcode.FORMAT_EAN_8,
                                Barcode.FORMAT_CODE_128,
                                Barcode.FORMAT_CODE_39,
                                Barcode.FORMAT_UPC_A,
                                Barcode.FORMAT_UPC_E,
                                Barcode.FORMAT_QR_CODE,
                                Barcode.FORMAT_DATA_MATRIX
                            )
                            .build()

                        val barcodeScanner = BarcodeScanning.getClient(options)

                        val imageAnalysis = ImageAnalysis.Builder()
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                            .build()

                        imageAnalysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            procesarFrame(barcodeScanner, imageProxy) { rawValue ->
                                if (!isScanFinished && rawValue.isNotBlank()) {
                                    isScanFinished = true
                                    previewView.post {
                                        onScanned(rawValue)
                                    }
                                }
                            }
                        }

                        val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
                        cameraProvider.unbindAll()
                        val cam = cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            cameraSelector,
                            preview,
                            imageAnalysis
                        )
                        cameraInstance = cam
                    } catch (exc: Exception) {
                        Log.e("BarcodeScanner", "Error al iniciar cámara: ${exc.message}", exc)
                        errorCamara = mensajeErrorCamara()
                    }
                }, ContextCompat.getMainExecutor(ctx))

                previewView
            },
            modifier = Modifier.fillMaxSize()
        )

        val falloCamara = errorCamara
        if (falloCamara != null) {
            AvisoErrorCamara(mensaje = falloCamara, onVolver = onVolver)
        }

        // Botón de Linterna / Flash
        if (cameraInstance?.cameraInfo?.hasFlashUnit() == true) {
            IconButton(
                onClick = {
                    isTorchOn = !isTorchOn
                    cameraInstance?.cameraControl?.enableTorch(isTorchOn)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(16.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
            ) {
                Icon(
                    imageVector = if (isTorchOn) Icons.Default.FlashOn else Icons.Default.FlashOff,
                    contentDescription = "Flash",
                    tint = if (isTorchOn) Color.Yellow else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalGetImage::class)
private fun procesarFrame(
    barcodeScanner: com.google.mlkit.vision.barcode.BarcodeScanner,
    imageProxy: ImageProxy,
    onSuccess: (String) -> Unit
) {
    try {
        val mediaImage = imageProxy.image
        if (mediaImage != null) {
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            barcodeScanner.process(image)
                .addOnSuccessListener { barcodes ->
                    for (barcode in barcodes) {
                        val raw = barcode.rawValue
                        if (!raw.isNullOrBlank()) {
                            onSuccess(raw)
                            break
                        }
                    }
                }
                .addOnCompleteListener {
                    imageProxy.close()
                }
        } else {
            imageProxy.close()
        }
    } catch (e: Exception) {
        Log.w("BarcodeScanner", "Error al procesar frame: ${e.message}")
        imageProxy.close()
    }
}

@Composable
private fun ScannerOverlay(
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "LaserTransition")
    val laserPosition by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "LaserAnim"
    )

    Box(modifier = modifier) {
        // Botón Cerrar Superior Izquierdo
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(16.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .border(1.dp, Color.White.copy(alpha = 0.2f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = Color.White,
                modifier = Modifier.size(24.dp)
            )
        }

        // Título del Visor
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "APUNTA AL CÓDIGO DE BARRAS",
                        style = FDType.Label.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            letterSpacing = 0.5.sp
                        )
                    )
                }
            }
        }

        // Marco del Visor Central
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(width = 320.dp, height = 180.dp)
                .border(2.dp, FDColors.Primary.copy(alpha = 0.8f), RoundedCornerShape(12.dp))
        ) {
            // Línea Láser Animada
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .offset(y = (176.dp * laserPosition))
                    .background(FDColors.Primary)
            )
        }

        // Indicador Inferior
        Text(
            text = "Google ML Kit Vision · Escaneo instantáneo",
            style = FDType.Caption.copy(
                fontSize = 11.5.sp,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center
            ),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        )
    }
}

private fun emitirVibracionExito(context: Context) {
    try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vibratorManager?.defaultVibrator?.vibrate(
                VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(50, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(50)
            }
        }
    } catch (e: Exception) {
        Log.w("BarcodeScanner", "Vibración no disponible: ${e.message}")
    }
}
