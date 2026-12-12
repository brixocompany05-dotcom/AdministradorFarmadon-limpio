package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.compartido.ui.teclado.viora.LocalVioraKeyboardController
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.PillSeleccion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tarjeta 4 (columna derecha 48%): Código y etiqueta térmica 50 × 30 mm.
 *
 * Muestra una vista previa táctil compacta de la etiqueta (tocable para ampliar),
 * la fila del código de barras con botón "Cambiar" (modal con generador FMD y
 * validación de duplicados), y la fila inferior de impresión con stepper de copias,
 * estado de impresora y botón de imprimir.
 */
@Composable
internal fun SeccionCodigoBarrasApple(
    producto: MoldeProductos,
    codigoActual: String,
    onCodigoChange: (String) -> Unit,
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: (Map<String, Int>) -> Unit = {},
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var mostrarModalCodigo by remember { mutableStateOf(false) }
    var inputCodigo by remember(codigoActual) { mutableStateOf(codigoActual) }
    var errorDuplicado by remember(codigoActual) { mutableStateOf<String?>(null) }
    var errorLongitud by remember(codigoActual) { mutableStateOf<String?>(null) }
    var verificandoDuplicado by remember { mutableStateOf(false) }
    var isGenerandoCodigo by remember { mutableStateOf(false) }
    var mostrarVistaPrevia by remember { mutableStateOf(false) }

    LaunchedEffect(inputCodigo, producto.presentaciones) {
        val limpio = CodigoBarraHelper.limpiar(inputCodigo)
        errorLongitud = CodigoBarraHelper.problemaDeLongitud(limpio)
        if (limpio.isBlank() || limpio == codigoActual || errorLongitud != null) {
            errorDuplicado = null
            verificandoDuplicado = false
            return@LaunchedEffect
        }
        val choqueOtraPres = producto.presentaciones.firstOrNull { pres ->
            pres.presentacionId != producto.presentacionPrincipalId &&
                pres.presentacionId != producto.indice &&
                CodigoBarraHelper.limpiar(pres.codigoBarras) == limpio
        }
        if (choqueOtraPres != null) {
            errorDuplicado = "Ese código ya lo usa «${choqueOtraPres.nombre}» en este producto."
            verificandoDuplicado = false
            return@LaunchedEffect
        }
        verificandoDuplicado = true
        delay(350)
        errorDuplicado = onVerificarDuplicadoCodigo(limpio)
        verificandoDuplicado = false
    }

    val presentacionesValidas = remember(producto.presentaciones) {
        producto.presentaciones.filter { it.precioventa > 0 }
    }
    var copiasPorPresentacion by remember(presentacionesValidas) {
        mutableStateOf(
            presentacionesValidas.associate { pres ->
                pres.presentacionId to if (pres == presentacionesValidas.firstOrNull()) 1 else 0
            }
        )
    }
    var presentacionFoco by remember(presentacionesValidas) {
        mutableStateOf(presentacionesValidas.firstOrNull())
    }
    val presActiva = presentacionFoco ?: presentacionesValidas.firstOrNull()
    val copiasActivas = presActiva?.let { copiasPorPresentacion[it.presentacionId] ?: 0 } ?: 0
    val totalEtiquetas = copiasPorPresentacion.values.sum()
    val totalImpresas = producto.etiquetasImpresasPorPresentacion.values.sum()

    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val hayImpresora = estadoImpresora.tieneImpresoraAsignada
    var imprimiendo by remember { mutableStateOf(false) }
    var mostrarDialogoSinImpresora by remember { mutableStateOf(false) }

    fun construirPedidosEtiqueta(): List<ImpresionEtiquetas.Pedido> = buildList {
        presentacionesValidas.forEach { pres ->
            val copias = (copiasPorPresentacion[pres.presentacionId] ?: 0).coerceIn(0, 99)
            repeat(copias) {
                add(
                    ImpresionEtiquetas.Pedido(
                        titulo = "${producto.nombre} (${pres.nombre})",
                        codigo = CodigoEtiquetaRegla.codigoFinal(producto, pres),
                        precioVenta = pres.precioventa,
                        lineaExtra = producto.concentracion,
                        presentacionId = pres.presentacionId
                    )
                )
            }
        }
    }

    fun compartirEtiquetasPdf() {
        val pedidos = construirPedidosEtiqueta()
        if (pedidos.isEmpty()) return
        try {
            val doc = android.graphics.pdf.PdfDocument()
            val anchoPt = 284 // ~100 mm
            val altoPt = 170  // ~60 mm
            val paintTitulo = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 13f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val paintPrecio = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
                textSize = 16f
                isFakeBoldText = true
                isAntiAlias = true
            }
            val paintCodigo = android.graphics.Paint().apply {
                color = android.graphics.Color.DKGRAY
                textSize = 10f
                typeface = android.graphics.Typeface.MONOSPACE
                isAntiAlias = true
            }
            val paintBarra = android.graphics.Paint().apply {
                color = android.graphics.Color.BLACK
            }

            pedidos.forEachIndexed { idx, pedido ->
                val pageInfo = android.graphics.pdf.PdfDocument.PageInfo.Builder(anchoPt, altoPt, idx + 1).create()
                val page = doc.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(android.graphics.Color.WHITE)
                canvas.drawText(pedido.titulo.take(32), 16f, 30f, paintTitulo)
                canvas.drawText(MonedaHelper.formatearSimple(pedido.precioVenta), 16f, 56f, paintPrecio)

                // Barras visuales representativas del código
                val codigoTxt = pedido.codigo.ifBlank { codigoActual }
                var bx = 16f
                codigoTxt.forEachIndexed { cIdx, ch ->
                    val anchoBarra = if ((ch.code + cIdx) % 2 == 0) 2.2f else 1.2f
                    if (bx < anchoPt - 24f) {
                        canvas.drawRect(bx, 72f, bx + anchoBarra, 126f, paintBarra)
                    }
                    bx += anchoBarra + 2.1f
                }
                canvas.drawText(codigoTxt, 16f, 144f, paintCodigo)
                doc.finishPage(page)
            }

            val archivoPdf = java.io.File(context.cacheDir, "etiquetas_${producto.indice.ifBlank { "producto" }}.pdf")
            java.io.FileOutputStream(archivoPdf).use { out -> doc.writeTo(out) }
            doc.close()

            val uri = androidx.core.content.FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                archivoPdf
            )
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(android.content.Intent.EXTRA_STREAM, uri)
                putExtra(android.content.Intent.EXTRA_SUBJECT, "Etiquetas: ${producto.nombre}")
                addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                android.content.Intent.createChooser(shareIntent, "Compartir etiqueta para imprimir")
            )
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                context,
                "No se pudo generar el PDF (${e.localizedMessage ?: "error"})",
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun imprimirEtiquetas() {
        if (imprimiendo || !hayImpresora || codigoActual.isBlank() || totalEtiquetas <= 0) return
        val pedidos = construirPedidosEtiqueta()
        if (pedidos.isEmpty()) return
        imprimiendo = true
        coroutineScope.launch {
            try {
                when (val res = ImpresionEtiquetas.imprimir(context, pedidos)) {
                    is ImpresionEtiquetas.Resultado.Ok -> {
                        onMarcarEtiquetaImpresa(
                            ImpresionEtiquetas.conteosEnviados(pedidos, pedidos.size)
                        )
                        android.widget.Toast.makeText(
                            context,
                            if (pedidos.size == 1) "1 etiqueta enviada" else "${pedidos.size} etiquetas enviadas",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                    is ImpresionEtiquetas.Resultado.Fallo -> {
                        val conteos = ImpresionEtiquetas.conteosEnviados(pedidos, res.enviadas)
                        if (conteos.isNotEmpty()) onMarcarEtiquetaImpresa(conteos)
                        android.widget.Toast.makeText(
                            context,
                            res.mensaje.take(140),
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                    }
                    is ImpresionEtiquetas.Resultado.Sistema ->
                        android.widget.Toast.makeText(
                            context,
                            "Conecta tu impresora Bluetooth en Configuración.",
                            android.widget.Toast.LENGTH_LONG
                        ).show()
                }
            } finally {
                imprimiendo = false
            }
        }
    }

    val colorPapel = Color(0xFFFCFCFD)
    val colorTinta = Color(0xFF141416)
    val colorBordeDiscontinuo = if (FDColors.isDark) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.16f)

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 4.dp,
                shape = RoundedCornerShape(22.dp),
                ambientColor = EstiloApple.sombraPanel,
                spotColor = EstiloApple.sombraPanel
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cabecera de tarjeta con chip 50 x 30 mm
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Código y etiqueta térmica",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextSecondary
                )
                Box(
                    modifier = Modifier
                        .height(24.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.fondoPista)
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "50 × 30 mm",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextSecondary
                    )
                }
            }

            // ── VISTA PREVIA COMPACTA DE ETIQUETA TÉRMICA (TOCABLE PARA AMPLIAR) ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(colorPapel)
                    .drawBehind {
                        drawRoundRect(
                            color = colorBordeDiscontinuo,
                            style = Stroke(
                                width = 1.5.dp.toPx(),
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                            ),
                            cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx())
                        )
                    }
                    .clickable { mostrarVistaPrevia = true }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ZoomIn,
                            contentDescription = null,
                            tint = Color(0xFF6E6E73),
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = (presActiva?.nombre ?: producto.empaque).uppercase(),
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = Color(0xFF6E6E73),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = producto.nombre,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = colorTinta,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = presActiva?.let { MonedaHelper.formatearSimple(it.precioventa) } ?: MonedaHelper.formatear(0.0),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = colorTinta
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    if (codigoActual.isNotBlank()) {
                        BarcodeCanvas(
                            codigo = codigoActual,
                            modifier = Modifier
                                .width(136.dp)
                                .height(42.dp),
                            barColor = colorTinta
                        )
                        Text(
                            text = codigoActual,
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace,
                                letterSpacing = 0.8.sp
                            ),
                            color = colorTinta
                        )
                    } else {
                        Text(
                            text = "Sin código",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = Color(0xFF6E6E73)
                        )
                    }
                }
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)

            // ── FILA DE CÓDIGO DE BARRAS ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoPista),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.QrCodeScanner,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Código de barras",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Para escáner e impresión",
                        style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (codigoActual.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .height(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = codigoActual,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = FontFamily.Monospace
                            ),
                            color = FDColors.TextPrimary
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(50))
                        .background(EstiloApple.acento.copy(alpha = 0.11f))
                        .clickable(enabled = !isGuardando) {
                            inputCodigo = codigoActual
                            mostrarModalCodigo = true
                        }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Cambiar",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = EstiloApple.acento
                    )
                }
            }

            HorizontalDivider(color = EstiloApple.separador.copy(alpha = 0.35f), thickness = 1.dp)

            // ── FILA INFERIOR DE IMPRESIÓN ──
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // Stepper de copias
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(EstiloApple.fondoPista)
                            .border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                            .padding(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val puedeRestar = copiasActivas > 0 && presActiva != null
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .shadow(if (puedeRestar) 1.dp else 0.dp, CircleShape)
                                .clip(CircleShape)
                                .background(
                                    if (puedeRestar) EstiloApple.fondoTarjeta
                                    else EstiloApple.fondoTarjeta.copy(alpha = 0.5f)
                                )
                                .clickable(enabled = puedeRestar) {
                                    presActiva?.let { pres ->
                                        copiasPorPresentacion = copiasPorPresentacion.toMutableMap().apply {
                                            this[pres.presentacionId] = (copiasActivas - 1).coerceAtLeast(0)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Remove,
                                contentDescription = "Menos copias",
                                tint = if (puedeRestar) FDColors.TextPrimary else FDColors.TextTertiary.copy(alpha = 0.4f),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Text(
                            text = totalEtiquetas.toString(),
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(30.dp)
                        )

                        val puedeSumar = copiasActivas < 99 && presActiva != null
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .shadow(1.dp, CircleShape)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoTarjeta)
                                .clickable(enabled = puedeSumar) {
                                    presActiva?.let { pres ->
                                        copiasPorPresentacion = copiasPorPresentacion.toMutableMap().apply {
                                            this[pres.presentacionId] = (copiasActivas + 1).coerceAtMost(99)
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Más copias",
                                tint = EstiloApple.acento,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }

                    // Botón Imprimir (verifica impresora al tocar; si no hay, ofrece compartir como PDF)
                    val puedeImprimir = totalEtiquetas > 0 && codigoActual.isNotBlank() && !imprimiendo
                    Row(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(50))
                            .background(
                                if (puedeImprimir) EstiloApple.acento
                                else EstiloApple.fondoCampo
                            )
                            .clickable(enabled = puedeImprimir) {
                                if (hayImpresora) imprimirEtiquetas()
                                else mostrarDialogoSinImpresora = true
                            }
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (imprimiendo) {
                            CargaApple(size = 16.dp, strokeWidth = 2.dp, color = Color.White)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Print,
                                contentDescription = null,
                                tint = if (puedeImprimir) Color.White else FDColors.TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (imprimiendo) "Imprimiendo…" else "Imprimir",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (puedeImprimir || imprimiendo) Color.White else FDColors.TextTertiary
                        )
                    }
                }

                // Nota al pie
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val precioTxt = presActiva?.let { MonedaHelper.formatearSimple(it.precioventa) } ?: MonedaHelper.formatear(0.0)
                    val etiquetaTxt = if (totalEtiquetas == 1) "1 etiqueta seleccionada" else "$totalEtiquetas etiquetas seleccionadas"
                    Text(
                        text = "$etiquetaTxt · $precioTxt",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextTertiary
                    )
                    Text(
                        text = "Impresas: $totalImpresas",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = FDColors.TextTertiary
                    )
                }
            }
        }
    }

    // Modal para editar / generar código de barras
    if (mostrarModalCodigo) {
        Dialog(
            onDismissRequest = { mostrarModalCodigo = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            ContenedorVentanaConTecladoViora {
                val controllerVioraCodigo = LocalVioraKeyboardController.current
                val focusManagerCodigo = LocalFocusManager.current
                BackHandler(enabled = controllerVioraCodigo?.visible == true) {
                    controllerVioraCodigo?.cerrar()
                    focusManagerCodigo.clearFocus(force = true)
                }
                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                    modifier = Modifier
                        .widthIn(max = 460.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column {
                                Text(
                                    text = "Código de barras",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = FDColors.TextPrimary
                                )
                                Text(
                                    text = "Edita el código o genera uno nuevo automáticamente",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(EstiloApple.fondoPista)
                                    .clickable { mostrarModalCodigo = false },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        ConfiguracionTextField(
                            label = "Código de barras",
                            value = inputCodigo,
                            onValueChange = { inputCodigo = it.trim().uppercase() },
                            placeholder = "Ej. FMD-661773",
                            leadingIcon = Icons.Outlined.QrCodeScanner,
                            accionTeclado = ImeAction.Done,
                            alListo = {
                                controllerVioraCodigo?.cerrar()
                                focusManagerCodigo.clearFocus(force = true)
                            },
                            mostrarLimpiar = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (errorLongitud != null || errorDuplicado != null) {
                            Text(
                                text = errorLongitud ?: errorDuplicado ?: "",
                                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                                color = EstiloApple.rojo
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(EstiloApple.acento.copy(alpha = 0.11f))
                                    .clickable(enabled = !isGenerandoCodigo) {
                                        coroutineScope.launch {
                                            isGenerandoCodigo = true
                                            try {
                                                val generado = onGenerarCodigoUnico()
                                                if (generado.isNotBlank()) inputCodigo = generado
                                            } finally {
                                                isGenerandoCodigo = false
                                            }
                                        }
                                    }
                                    .padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isGenerandoCodigo) "Generando…" else "Generar",
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 13.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BotonTexto(texto = "Cancelar", onClick = { mostrarModalCodigo = false })
                                val codigoLimpio = CodigoBarraHelper.limpiar(inputCodigo)
                                val puedeGuardarCodigo = codigoLimpio.isNotBlank() &&
                                    errorLongitud == null &&
                                    errorDuplicado == null &&
                                    !verificandoDuplicado &&
                                    codigoLimpio != codigoActual
                                BotonPastilla(
                                    texto = if (verificandoDuplicado) "Verificando…" else "Guardar código",
                                    onClick = {
                                        if (puedeGuardarCodigo) {
                                            onCodigoChange(codigoLimpio)
                                            mostrarModalCodigo = false
                                        }
                                    },
                                    destacado = true,
                                    habilitado = puedeGuardarCodigo
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Modal ampliado de etiqueta térmica 50 x 30 mm
    if (mostrarVistaPrevia) {
        Dialog(onDismissRequest = { mostrarVistaPrevia = false }) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(26.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Etiqueta térmica · 50 × 30 mm",
                                style = EstiloApple.cuerpo.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Vista previa a escala para impresora térmica",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.fondoPista)
                                .clickable { mostrarVistaPrevia = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar vista previa",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (presentacionesValidas.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            presentacionesValidas.forEach { pres ->
                                PillSeleccion(
                                    etiqueta = "${pres.nombre} (${MonedaHelper.formatearSimple(pres.precioventa)})",
                                    conteo = null,
                                    seleccionado = presActiva == pres,
                                    onClick = { presentacionFoco = pres }
                                )
                            }
                        }
                    }

                    Surface(
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, Color.Black.copy(alpha = 0.18f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = (presActiva?.nombre ?: producto.empaque).uppercase(),
                                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                                        color = Color(0xFF6E6E73)
                                    )
                                    Text(
                                        text = producto.nombre,
                                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                                        color = colorTinta,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = presActiva?.let { MonedaHelper.formatearSimple(it.precioventa) } ?: MonedaHelper.formatear(0.0),
                                    style = EstiloApple.cuerpo.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 24.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = colorTinta
                                )
                            }

                            HorizontalDivider(color = Color.Black.copy(alpha = 0.08f))

                            if (codigoActual.isNotBlank()) {
                                BarcodeCanvas(
                                    codigo = codigoActual,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(64.dp),
                                    barColor = colorTinta
                                )
                                Text(
                                    text = codigoActual,
                                    style = EstiloApple.auxiliar.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace,
                                        letterSpacing = 1.5.sp
                                    ),
                                    color = colorTinta
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonTexto(texto = "Cerrar", onClick = { mostrarVistaPrevia = false })
                        Spacer(Modifier.width(8.dp))
                        BotonPastilla(
                            texto = "Imprimir ahora",
                            onClick = {
                                mostrarVistaPrevia = false
                                if (hayImpresora) imprimirEtiquetas()
                                else mostrarDialogoSinImpresora = true
                            },
                            destacado = true,
                            habilitado = totalEtiquetas > 0 && codigoActual.isNotBlank() && !imprimiendo
                        )
                    }
                }
            }
        }
    }

    if (mostrarDialogoSinImpresora) {
        Dialog(onDismissRequest = { mostrarDialogoSinImpresora = false }) {
            Surface(
                color = EstiloApple.fondoTarjeta,
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "No hay impresora conectada",
                        style = EstiloApple.tituloSeccion.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "No se encontró una impresora térmica vinculada en este dispositivo. Puedes compartir la etiqueta en PDF para imprimirla desde otro equipo.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.5.sp),
                        color = FDColors.TextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BotonTexto(
                            texto = "Cerrar",
                            onClick = { mostrarDialogoSinImpresora = false }
                        )
                        BotonPastilla(
                            texto = "Compartir como PDF",
                            onClick = {
                                mostrarDialogoSinImpresora = false
                                compartirEtiquetasPdf()
                            },
                            destacado = true
                        )
                    }
                }
            }
        }
    }
}
