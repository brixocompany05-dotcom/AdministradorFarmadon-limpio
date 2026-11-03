package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sección 3: Código de Barras y Góndola (Apple Inset Grouped).
 *
 * Muestra el código asignado con botón para generar o modificar, y la opción de
 * previsualizar e imprimir etiquetas físicas con stepper de copias Apple.
 */
@Composable
internal fun SeccionCodigoBarrasApple(
    producto: MoldeProductos,
    codigoActual: String,
    onCodigoChange: (String) -> Unit,
    onGenerarCodigoUnico: suspend () -> String = { "" },
    onVerificarDuplicadoCodigo: suspend (String) -> String? = { null },
    onMarcarEtiquetaImpresa: () -> Unit = {},
    isGuardando: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var editandoCodigo by remember { mutableStateOf(false) }
    var inputCodigo by remember(codigoActual) { mutableStateOf(codigoActual) }
    var errorDuplicado by remember { mutableStateOf<String?>(null) }
    var errorLongitud by remember { mutableStateOf<String?>(null) }
    var isGenerandoCodigo by remember { mutableStateOf(false) }
    var mostrarVistaPrevia by remember { mutableStateOf(false) }

    var cantidadCopias by remember { mutableIntStateOf(1) }

    // Validación de código en vivo
    LaunchedEffect(inputCodigo) {
        val limpio = CodigoBarraHelper.limpiar(inputCodigo)
        errorLongitud = CodigoBarraHelper.problemaDeLongitud(limpio)
        if (limpio.isBlank() || limpio == codigoActual || errorLongitud != null) {
            errorDuplicado = null
            return@LaunchedEffect
        }
        delay(400)
        errorDuplicado = onVerificarDuplicadoCodigo(limpio)
    }

    val presentacionesValidas = remember(producto.presentaciones) {
        producto.presentaciones.filter { it.precioventa > 0 }
    }
    var presentacionSeleccionada by remember(presentacionesValidas) {
        mutableStateOf(presentacionesValidas.firstOrNull())
    }

    val estadoImpresora by ImpresionPrefs.estadoFlow.collectAsState()
    val hayImpresora = estadoImpresora.tieneImpresoraAsignada
    var imprimiendo by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "CÓDIGO DE BARRAS Y GÓNDOLA",
            style = EstiloApple.tituloGrupo.copy(fontSize = 11.5.sp, letterSpacing = 0.5.sp),
            color = EstiloApple.grisGrupo,
            modifier = Modifier.padding(start = 12.dp)
        )

        Surface(
            color = EstiloApple.fondoTarjeta,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {

                // ── FILA 1: CÓDIGO DE BARRAS ASIGNADO ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle índigo Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.indigo.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = EstiloApple.indigo,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "Código de barras asignado",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Para escáner láser e identificación rápida en caja",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (codigoActual.isNotBlank()) {
                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = codigoActual,
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = FDColors.TextPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "Sin código",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextTertiary
                            )
                        }

                        BotonTexto(
                            texto = if (editandoCodigo) "Cerrar" else "Modificar",
                            onClick = {
                                editandoCodigo = !editandoCodigo
                                if (editandoCodigo) inputCodigo = codigoActual
                            }
                        )
                    }
                }

                // Editor inline de código
                AnimatedVisibility(
                    visible = editandoCodigo,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista.copy(alpha = 0.5f))
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BuscadorApple(
                            texto = inputCodigo,
                            onTextoCambiado = { inputCodigo = it.trim() },
                            marcador = "Escribe o escanea el código de barras…",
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
                            BotonPastilla(
                                texto = if (isGenerandoCodigo) "Generando…" else "Generar código FMD",
                                onClick = {
                                    coroutineScope.launch {
                                        isGenerandoCodigo = true
                                        try {
                                            val generado = onGenerarCodigoUnico()
                                            if (generado.isNotBlank()) inputCodigo = generado
                                        } finally {
                                            isGenerandoCodigo = false
                                        }
                                    }
                                },
                                habilitado = !isGenerandoCodigo
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                BotonTexto(texto = "Cancelar", onClick = { editandoCodigo = false })
                                val codigoLimpio = CodigoBarraHelper.limpiar(inputCodigo)
                                BotonPastilla(
                                    texto = "Guardar código",
                                    onClick = {
                                        if (codigoLimpio.isNotBlank() && errorLongitud == null && errorDuplicado == null) {
                                            onCodigoChange(codigoLimpio)
                                            editandoCodigo = false
                                        }
                                    },
                                    destacado = true,
                                    habilitado = codigoLimpio.isNotBlank() && errorLongitud == null && errorDuplicado == null && codigoLimpio != codigoActual
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    color = EstiloApple.separador.copy(alpha = 0.35f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(start = 58.dp)
                )

                // ── FILA 2: ETIQUETA DE GÓNDOLA E IMPRESIÓN ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Squircle grafito Apple
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(EstiloApple.fondoPista),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Print,
                            contentDescription = null,
                            tint = EstiloApple.grafito,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Etiqueta de góndola (50 × 30 mm)",
                                style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            BotonTexto(
                                texto = if (mostrarVistaPrevia) "Ocultar vista" else "Ver etiqueta",
                                onClick = { mostrarVistaPrevia = !mostrarVistaPrevia }
                            )
                        }

                        val precioTxt = presentacionSeleccionada?.let { MonedaHelper.formatearSimple(it.precioventa) } ?: "Sin precio"
                        Text(
                            text = "Precio de venta actual: $precioTxt",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Stepper de copias y botón imprimir
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StepperCopiasApple(
                            copias = cantidadCopias,
                            onRestar = { if (cantidadCopias > 1) cantidadCopias-- },
                            onSumar = { if (cantidadCopias < 99) cantidadCopias++ }
                        )

                        BotonPastilla(
                            texto = if (imprimiendo) "Imprimiendo…" else "Imprimir",
                            onClick = {
                                if (imprimiendo || !hayImpresora || codigoActual.isBlank()) return@BotonPastilla
                                val pres = presentacionSeleccionada ?: return@BotonPastilla
                                imprimiendo = true
                                coroutineScope.launch {
                                    try {
                                        val pedidos = List(cantidadCopias.coerceIn(1, 50)) {
                                            ImpresionEtiquetas.Pedido(
                                                "${producto.nombre} (${pres.nombre})",
                                                CodigoEtiquetaRegla.codigoFinal(producto, pres),
                                                pres.precioventa,
                                                producto.concentracion
                                            )
                                        }
                                        when (val res = ImpresionEtiquetas.imprimir(context, pedidos)) {
                                            is ImpresionEtiquetas.Resultado.Ok -> onMarcarEtiquetaImpresa()
                                            is ImpresionEtiquetas.Resultado.Fallo ->
                                                android.widget.Toast.makeText(context, res.mensaje.take(140), android.widget.Toast.LENGTH_LONG).show()
                                            is ImpresionEtiquetas.Resultado.Sistema ->
                                                android.widget.Toast.makeText(context, "Conecta tu impresora Bluetooth en Configuración.", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    } finally {
                                        imprimiendo = false
                                    }
                                }
                            },
                            destacado = true,
                            habilitado = hayImpresora && codigoActual.isNotBlank() && !imprimiendo && presentacionSeleccionada != null
                        )
                    }
                }

                // Vista previa compacta desplegable
                AnimatedVisibility(
                    visible = mostrarVistaPrevia,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista.copy(alpha = 0.5f))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (presentacionesValidas.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Formato:",
                                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                    color = FDColors.TextTertiary
                                )
                                presentacionesValidas.forEach { pres ->
                                    PillSeleccion(
                                        etiqueta = "${pres.nombre} (${MonedaHelper.formatearSimple(pres.precioventa)})",
                                        conteo = null,
                                        seleccionado = presentacionSeleccionada == pres,
                                        onClick = { presentacionSeleccionada = pres }
                                    )
                                }
                            }
                        }

                        // Tarjeta simulada de etiqueta física de góndola (50x30 mm)
                        Surface(
                            color = Color.White,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.5.dp, Color(0xFFD1D1D6)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 420.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = producto.nombre,
                                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                            color = Color.Black,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${presentacionSeleccionada?.nombre ?: producto.empaque} · Ubic: ${producto.ubicacion.ifBlank { "Mostrador" }}",
                                            style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                                            color = Color.DarkGray,
                                            maxLines = 1
                                        )
                                    }
                                    Text(
                                        text = presentacionSeleccionada?.let { MonedaHelper.formatearSimple(it.precioventa) } ?: "S/ 0.00",
                                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.ExtraBold, fontSize = 15.sp),
                                        color = Color.Black
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))

                                // Renderizado de barras
                                if (codigoActual.isNotBlank()) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = "||| | |||| | ||| |||| | ||",
                                            style = EstiloApple.cuerpo.copy(
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 18.sp,
                                                letterSpacing = 2.sp,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = Color.Black
                                        )
                                        Text(
                                            text = codigoActual,
                                            style = EstiloApple.auxiliar.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                                            color = Color.DarkGray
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

/**
 * Stepper táctil para número de copias estilo Apple.
 */
@Composable
private fun StepperCopiasApple(
    copias: Int,
    onRestar: () -> Unit,
    onSumar: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(EstiloApple.fondoPista)
            .padding(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = copias > 1) { onRestar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = "Menos copias",
                tint = if (copias > 1) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.4f),
                modifier = Modifier.size(14.dp)
            )
        }

        Text(
            text = "$copias",
            style = EstiloApple.cuerpo.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = FDColors.TextPrimary,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.width(28.dp)
        )

        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(enabled = copias < 99) { onSumar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Más copias",
                tint = if (copias < 99) EstiloApple.acento else FDColors.TextTertiary.copy(alpha = 0.4f),
                modifier = Modifier.size(14.dp)
            )
        }
    }
}
