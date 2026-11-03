package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.formulario.CampoTextoSimetrico
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoFilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.filasResultado

/**
 * Panel de éxito estilo iPadOS Inset Sheet tras registrar un nuevo producto en inventario.
 *
 * Sigue los principios de Apple Human Interface Guidelines:
 * - Hero de confirmación en verde Apple con icono de check y chip de estado.
 * - Nombre y metadatos del producto (presentación, categoría y código de barras) sin ruido visual.
 * - Lista Inset Grouped con esquinas continuas (squircles) de colores vivos para precio y stock.
 * - Botones de acción equilibrados y claros para continuar la jornada.
 *
 * @param productoNombre Nombre que quedó guardado.
 * @param presentacionDetalle Presentación creada ("Botella · 1.5 L").
 * @param yaExistia true si este borrador ya se había guardado antes.
 * @param codigoBarras Código de barras de la ficha.
 * @param categoriaNombre Categoría asignada al producto.
 * @param onRegistrarOtro Aviso para crear otro producto.
 * @param onSalir Aviso para volver al inventario (o a la recepción).
 * @param precioTexto Texto del precio que está escribiendo la persona.
 * @param precioGuardado Precio real que ya quedó en la ficha (si se fijó).
 * @param precioFijado true si el precio inicial ya se guardó.
 * @param guardandoPrecio true mientras se escribe el precio en la nube.
 * @param mensajeErrorPrecio Causa real si el precio no se pudo guardar.
 * @param onPrecioChange Aviso cuando cambia el texto del precio.
 * @param onGuardarPrecio Aviso para guardar el precio inicial.
 * @param onCargarStock Aviso para abrir la entrada de stock inicial (sin factura).
 * @param esOrigenRecepcion true si el alta nació de una factura de recepción.
 * @param modifier Modificador del panel.
 */
@Composable
fun EstadoExitoPanel(
    productoNombre: String,
    presentacionDetalle: String = "",
    yaExistia: Boolean = false,
    codigoBarras: String = "",
    categoriaNombre: String = "",
    onRegistrarOtro: () -> Unit,
    onSalir: () -> Unit,
    precioTexto: String = "",
    precioGuardado: Double = 0.0,
    precioFijado: Boolean = false,
    guardandoPrecio: Boolean = false,
    mensajeErrorPrecio: String? = null,
    onPrecioChange: (String) -> Unit = {},
    onGuardarPrecio: () -> Unit = {},
    onCargarStock: () -> Unit = {},
    esOrigenRecepcion: Boolean = false,
    modifier: Modifier = Modifier
) {
    val haptico = LocalHapticFeedback.current
    var enPosicion by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        haptico.performHapticFeedback(HapticFeedbackType.LongPress)
        enPosicion = true
    }
    val escalaCheck by animateFloatAsState(
        targetValue = if (enPosicion) 1f else 0.82f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "escalaCheckExito"
    )
    val aparicionTexto by animateFloatAsState(
        targetValue = if (enPosicion) 1f else 0f,
        animationSpec = tween(durationMillis = 280, delayMillis = 60),
        label = "aparicionTextoExito"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // ── HERO ICONO ÉXITO APPLE ──
            Surface(
                shape = CircleShape,
                color = EstiloApple.verde.copy(alpha = 0.14f),
                border = BorderStroke(1.5.dp, EstiloApple.verde.copy(alpha = 0.28f)),
                modifier = Modifier
                    .size(64.dp)
                    .graphicsLayer {
                        scaleX = escalaCheck
                        scaleY = escalaCheck
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = SFSymbols.Checkmark,
                        contentDescription = null,
                        tint = EstiloApple.verde,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            // ── CHIP SUPERIOR DE CONFIRMACIÓN ──
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = EstiloApple.verde.copy(alpha = 0.10f),
                modifier = Modifier
                    .padding(top = 10.dp)
                    .graphicsLayer { alpha = aparicionTexto }
            ) {
                Text(
                    text = if (yaExistia) "PRODUCTO YA EXISTENTE" else "FICHA REGISTRADA CON ÉXITO",
                    style = FDType.Caption.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    ),
                    color = EstiloApple.verde,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp)
                )
            }

            // ── NOMBRE PRINCIPAL DEL PRODUCTO (SF PRO BOLD) ──
            Text(
                text = productoNombre,
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = FDColors.TextPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(start = 14.dp, end = 14.dp, top = 6.dp)
                    .graphicsLayer { alpha = aparicionTexto }
            )

            // ── METADATOS COMPACTOS (PRESENTACIÓN, CATEGORÍA, CÓDIGO) ──
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                    .graphicsLayer { alpha = aparicionTexto }
            ) {
                if (presentacionDetalle.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EstiloApple.fondoPista,
                        modifier = Modifier.padding(end = 6.dp)
                    ) {
                        Text(
                            text = presentacionDetalle,
                            style = FDType.Caption.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                        )
                    }
                }
                if (categoriaNombre.isNotBlank()) {
                    Text(
                        text = categoriaNombre,
                        style = FDType.Caption.copy(fontSize = 11.5.sp),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                if (codigoBarras.isNotBlank()) {
                    Text(
                        text = "• $codigoBarras",
                        style = FDType.Caption.copy(
                            fontSize = 11.sp,
                            fontFamily = FontFamily.Monospace
                        ),
                        color = FDColors.TextTertiary
                    )
                }
            }

            if (yaExistia) {
                Text(
                    text = "Este borrador ya se encontraba guardado en la base de datos.",
                    style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.TextSecondary),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 6.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // ── LISTA AGRUPADA INSET (APPLE INSET GROUPED CARD) ──
            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Fila 1: PRECIO DE VENTA
                    FilaPrecioVentaApple(
                        productoNombre = productoNombre,
                        presentacionDetalle = presentacionDetalle,
                        precioTexto = precioTexto,
                        precioGuardado = precioGuardado,
                        precioFijado = precioFijado,
                        guardandoPrecio = guardandoPrecio,
                        mensajeErrorPrecio = mensajeErrorPrecio,
                        onPrecioChange = onPrecioChange,
                        onGuardarPrecio = onGuardarPrecio,
                        esPrincipal = esOrigenRecepcion
                    )

                    // Fila 2: STOCK INICIAL (Si no viene de una recepción de compra)
                    if (!esOrigenRecepcion) {
                        HorizontalDivider(
                            color = EstiloApple.separador.copy(alpha = 0.35f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(start = 66.dp)
                        )
                        FilaStockExitoApple(
                            onCargarStock = onCargarStock
                        )
                    }
                }
            }

            // ── TEXTO DE TRANQUILIDAD AL PIE ──
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 14.dp, bottom = 4.dp, start = 8.dp, end = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (esOrigenRecepcion) {
                        "El stock entra con la factura de recepción."
                    } else {
                        "Con stock y precio el producto queda listo para mostrador."
                    },
                    style = FDType.Caption.copy(fontSize = 11.5.sp),
                    color = FDColors.TextTertiary,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
        }

        // ── BARRA DE BOTONES DE SALIDA ESTILO IPADOS TOOLBAR ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonPastilla(
                texto = "+ Crear otro",
                onClick = onRegistrarOtro,
                principal = false,
                modifier = Modifier
                    .weight(1f)
                    .bounceClick()
            )

            BotonPastilla(
                texto = if (esOrigenRecepcion) "Volver a la recepción" else "Listo • Ir a inventario",
                onClick = onSalir,
                icono = Icons.AutoMirrored.Filled.ArrowForward,
                principal = true,
                modifier = Modifier
                    .weight(1.25f)
                    .bounceClick()
            )
        }
    }
}

/**
 * Fila de Stock Inicial estilo Ajustes Inset de Apple.
 */
@Composable
private fun FilaStockExitoApple(
    onCargarStock: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Squircle naranja/ámbar Apple con caja de inventario
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = EstiloApple.ambar,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = SFSymbols.ShippingBox,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Stock Inicial",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = FDColors.TextTertiary.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "0 unidades",
                        style = FDType.Caption.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = "Entrada rápida sin factura (anaquel o muestra).",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
        }

        BotonPastilla(
            texto = "Cargar stock",
            onClick = onCargarStock,
            principal = false,
            destacado = true,
            modifier = Modifier.bounceClick()
        )
    }
}

/**
 * Fila de Precio de Venta estilo Ajustes Inset de Apple.
 */
@Composable
private fun FilaPrecioVentaApple(
    productoNombre: String,
    presentacionDetalle: String,
    precioTexto: String,
    precioGuardado: Double,
    precioFijado: Boolean,
    guardandoPrecio: Boolean,
    mensajeErrorPrecio: String?,
    onPrecioChange: (String) -> Unit,
    onGuardarPrecio: () -> Unit,
    esPrincipal: Boolean = true
) {
    var mostrarDialogo by remember { mutableStateOf(false) }
    LaunchedEffect(precioFijado) {
        if (precioFijado) mostrarDialogo = false
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Squircle verde Apple con símbolo $
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = EstiloApple.verde,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "$",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Precio de Venta",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 14.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )

                    if (precioFijado) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EstiloApple.verde.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Listo para caja",
                                style = FDType.Caption.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.verde,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = EstiloApple.ambar.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "Requerido en caja",
                                style = FDType.Caption.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.ambar,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Text(
                    text = if (precioFijado) {
                        MonedaHelper.formatearSimple(precioGuardado)
                    } else {
                        "Sin precio (no se puede cobrar en caja)"
                    },
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = if (precioFijado) 15.sp else 12.sp,
                        fontWeight = if (precioFijado) FontWeight.Bold else FontWeight.Normal
                    ),
                    color = if (precioFijado) FDColors.TextPrimary else FDColors.TextSecondary
                )
            }

            if (precioFijado) {
                BotonPastilla(
                    texto = "Editar",
                    onClick = { mostrarDialogo = true },
                    principal = false,
                    destacado = false,
                    modifier = Modifier.bounceClick()
                )
            } else {
                BotonPastilla(
                    texto = "Fijar precio",
                    onClick = { mostrarDialogo = true },
                    principal = esPrincipal,
                    destacado = !esPrincipal,
                    modifier = Modifier.bounceClick()
                )
            }
        }

        if (mensajeErrorPrecio != null && !mostrarDialogo) {
            Text(
                text = mensajeErrorPrecio,
                style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.Error),
                modifier = Modifier.padding(start = 16.dp, bottom = 8.dp)
            )
        }
    }

    if (mostrarDialogo) {
        DialogoPrecioVenta(
            productoNombre = productoNombre,
            presentacionDetalle = presentacionDetalle,
            precioTexto = precioTexto,
            guardando = guardandoPrecio,
            mensajeError = mensajeErrorPrecio,
            onPrecioChange = onPrecioChange,
            onGuardar = onGuardarPrecio,
            onCerrar = { mostrarDialogo = false }
        )
    }
}

/**
 * Insignia de precio ya fijado: cápsula verde con check, sin botón.
 */
@Composable
private fun InsigniaPrecioFijado() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(FDColors.Success.copy(alpha = 0.12f))
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = SFSymbols.Checkmark,
            contentDescription = null,
            tint = FDColors.Success,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = "Fijado",
            style = FDType.Caption.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            ),
            color = FDColors.Success
        )
    }
}

/**
 * Diálogo de un solo campo para fijar el precio de venta inicial.
 *
 * Dice con claridad de qué se está hablando —la presentación que se acaba de
 * crear— y muestra en vivo el monto exacto que va a quedar guardado, ya
 * redondeado a dos decimales. Nada de unidad supuesta: el precio es del envase.
 *
 * Se abre solo si la persona toca "Fijar precio". Si guarda, se cierra solo; si
 * falla, conserva lo escrito y muestra la causa real.
 *
 * @param productoNombre Nombre guardado, para preguntar con contexto.
 * @param presentacionDetalle Presentación creada ("Botella · 1.5 L").
 * @param precioTexto Texto actual (sobrevive si cierra y vuelve a abrir).
 * @param guardando true mientras se guarda en la nube.
 * @param mensajeError Causa real del fallo, si hubo.
 * @param onPrecioChange Aviso cuando cambia el texto.
 * @param onGuardar Aviso para guardar el precio.
 * @param onCerrar Aviso para cerrar sin guardar.
 */
/**
 * Diálogo modal para fijar el precio de venta inicial estilo iPadOS.
 *
 * Características estilo Apple:
 * - Modal acotado con esquinas continuas (squircles) y micro-borde sutil.
 * - Cabecera con botón táctil circular ✕ (cero botón "Dejarlo luego").
 * - Ficha Inset con contexto del producto y empaque.
 * - Hero Currency Display con tipografía gigante de Apple (SF Pro 36sp).
 * - Teclado numérico táctil Apple integrado en el modal para mostrador.
 * - Botón único full-width "Guardar Precio de Venta" en Azul Cupertino.
 *
 * @param productoNombre Nombre guardado del producto.
 * @param presentacionDetalle Presentación creada ("Botella · 1.5 L").
 * @param precioTexto Texto actual del precio.
 * @param guardando true mientras se guarda en Firestore.
 * @param mensajeError Causa real si el guardado falla.
 * @param onPrecioChange Aviso cuando cambia el texto.
 * @param onGuardar Aviso para guardar el precio.
 * @param onCerrar Aviso para cerrar el diálogo sin guardar.
 */
@Composable
private fun DialogoPrecioVenta(
    productoNombre: String,
    presentacionDetalle: String,
    precioTexto: String,
    guardando: Boolean,
    mensajeError: String?,
    onPrecioChange: (String) -> Unit,
    onGuardar: () -> Unit,
    onCerrar: () -> Unit
) {
    val precioVista = MonedaHelper.parsear(precioTexto)
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?.let { MonedaHelper.redondearMoneda(it) }
    val precioValido = precioVista != null
    val simbolo = MonedaHelper.simboloMoneda()
    val haptico = LocalHapticFeedback.current

    fun onTecla(char: String) {
        if (guardando) return
        haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val textoLimpio = precioTexto.trim()
        val nuevo = when {
            textoLimpio.isEmpty() || textoLimpio == "0" -> {
                if (char == ".") "0." else char
            }
            char == "." -> {
                if (textoLimpio.contains(".")) textoLimpio else "$textoLimpio."
            }
            textoLimpio.contains(".") -> {
                val partes = textoLimpio.split(".")
                if ((partes.getOrNull(1)?.length ?: 0) >= 2) textoLimpio else textoLimpio + char
            }
            textoLimpio.length >= 7 -> textoLimpio
            else -> textoLimpio + char
        }
        onPrecioChange(nuevo)
    }

    fun onBorrar() {
        if (guardando) return
        haptico.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val textoLimpio = precioTexto.trim()
        val nuevo = if (textoLimpio.length <= 1) "" else textoLimpio.dropLast(1)
        onPrecioChange(nuevo)
    }

    Dialog(
        onDismissRequest = { if (!guardando) onCerrar() },
        properties = DialogProperties(
            dismissOnBackPress = !guardando,
            dismissOnClickOutside = !guardando
        )
    ) {
        Surface(
            modifier = Modifier
                .widthIn(max = 410.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp)),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(11.dp)
            ) {
                // ── CABECERA CON BOTÓN ✕ CIRCULAR (SIN BOTÓN "DEJARLO LUEGO") ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "CONFIGURACIÓN DE MOSTRADOR",
                            style = FDType.Caption.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = EstiloApple.acento
                        )
                        Text(
                            text = "Fijar Precio de Venta",
                            style = EstiloApple.tituloSeccion.copy(
                                fontSize = 17.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = FDColors.TextPrimary
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = EstiloApple.fondoPista,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !guardando) { onCerrar() }
                            .bounceClick()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // ── FICHA INSET DEL PRODUCTO ──
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = EstiloApple.acento.copy(alpha = 0.16f),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Inventory2,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = productoNombre,
                                style = FDType.Body.copy(
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (presentacionDetalle.isNotBlank()) {
                                    Text(
                                        text = presentacionDetalle,
                                        style = FDType.Caption.copy(fontSize = 11.5.sp),
                                        color = FDColors.TextSecondary
                                    )
                                    Text(text = "•", style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextTertiary)
                                }
                                Text(
                                    text = "Envase completo",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = EstiloApple.verde
                                )
                            }
                        }
                    }
                }

                // ── DISPLAY HERO DE PRECIO (TIPOGRAFÍA GIGANTE SF PRO) ──
                Surface(
                    color = if (FDColors.isDark) Color(0xFF000000).copy(alpha = 0.45f) else Color(0xFFF2F2F7),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(
                        0.5.dp,
                        if (precioValido) EstiloApple.verde.copy(alpha = 0.45f) else EstiloApple.separador.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "INGRESA EL PRECIO AL PÚBLICO",
                            style = FDType.Caption.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = FDColors.TextTertiary
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "$simbolo ",
                                style = EstiloApple.tituloGrande.copy(
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.padding(bottom = 3.dp)
                            )
                            Text(
                                text = if (precioTexto.isBlank()) "0.00" else precioTexto,
                                style = EstiloApple.tituloGrande.copy(
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = if (precioValido) FDColors.TextPrimary else FDColors.TextTertiary
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        AnimatedContent(
                            targetState = precioVista,
                            label = "feedbackPrecioAnim"
                        ) { monto ->
                            if (monto != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Check,
                                        contentDescription = null,
                                        tint = EstiloApple.verde,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Listo para cobrar en caja registradora",
                                        style = FDType.Caption.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = EstiloApple.verde
                                    )
                                }
                            } else {
                                Text(
                                    text = "Sin precio, no se puede cobrar en mostrador",
                                    style = FDType.Caption.copy(fontSize = 11.sp),
                                    color = FDColors.TextTertiary
                                )
                            }
                        }
                    }
                }

                // ── TECLADO NUMÉRICO TÁCTIL APPLE (IPADOS KEYPAD) ──
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    listOf(
                        listOf("1", "2", "3"),
                        listOf("4", "5", "6"),
                        listOf("7", "8", "9")
                    ).forEach { fila ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            fila.forEach { num ->
                                TeclaPrecioApple(
                                    texto = num,
                                    onClick = { onTecla(num) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        TeclaPrecioApple(
                            texto = ".",
                            onClick = { onTecla(".") },
                            modifier = Modifier.weight(1f)
                        )
                        TeclaPrecioApple(
                            texto = "0",
                            onClick = { onTecla("0") },
                            modifier = Modifier.weight(1f)
                        )
                        TeclaBorrarPrecioApple(
                            onBorrar = ::onBorrar,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                if (mensajeError != null) {
                    Text(
                        text = mensajeError,
                        style = FDType.Caption.copy(fontSize = 11.sp, color = FDColors.Error),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // ── BOTÓN ÚNICO DOMINANTE APPLE (AZUL CUPERTINO, SIN 'DEJARLO LUEGO') ──
                BotonPastilla(
                    texto = if (guardando) "Guardando precio…" else "Guardar Precio de Venta",
                    onClick = onGuardar,
                    principal = true,
                    icono = SFSymbols.Checkmark,
                    habilitado = precioValido && !guardando,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick()
                )
            }
        }
    }
}

/**
 * Tecla numérica táctil individual estilo Apple con squircle y respuesta táctil.
 */
@Composable
private fun TeclaPrecioApple(
    texto: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.35f)),
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .bounceClick()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = texto,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
        }
    }
}

/**
 * Tecla de retroceso/borrar para el teclado numérico de precio estilo Apple.
 */
@Composable
private fun TeclaBorrarPrecioApple(
    onBorrar: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.35f)),
        modifier = modifier
            .height(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onBorrar() }
            .bounceClick()
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = SFSymbols.DeleteLeft,
                contentDescription = "Borrar",
                tint = EstiloApple.rojo,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Panel de diagnóstico y aviso estilo iPadOS tras un conflicto o error al guardar.
 *
 * Características estilo Apple:
 * - Hero icon circular en ámbar o rojo Apple nítido, sin dependencias de Lottie externas.
 * - Chip sutil de estado (ej: "PRODUCTO YA REGISTRADO").
 * - Título y subtítulo con tipografía SF Pro clara y jerarquía directa.
 * - Tarjeta Inset con la ficha en conflicto destacada.
 * - Lista agrupada (Inset Grouped) con divisores finos y badges de cápsula de estado.
 * - Nota de seguridad destacando que los datos siguen intactos en el formulario.
 * - Botones de acción ergonómicos de iPadOS.
 *
 * @param mensajeError Causa real del conflicto o error.
 * @param fasesCompletadas Fases que concluyeron con éxito.
 * @param faseFallida Fase donde se detuvo el guardado.
 * @param onReintentar Aviso para reintentar la operación.
 * @param onEditar Aviso para volver a la ficha a corregir.
 * @param permiteReintentar true si la causa admite reintento (red/sesión/permiso).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EstadoErrorPanel(
    mensajeError: String,
    fasesCompletadas: List<FaseVerificacion>,
    faseFallida: FaseVerificacion?,
    onReintentar: () -> Unit,
    onEditar: () -> Unit,
    permiteReintentar: Boolean = true,
    modifier: Modifier = Modifier
) {
    val esDuplicado = remember(mensajeError, faseFallida) {
        mensajeError.contains("duplicar", ignoreCase = true) ||
            mensajeError.contains("ya tienes", ignoreCase = true) ||
            faseFallida?.name?.contains("DUPLICADO", ignoreCase = true) == true
    }
    val colorAcento = if (esDuplicado) EstiloApple.ambar else EstiloApple.rojo
    val titulo = if (esDuplicado) "Este producto ya existe en catálogo" else "No se pudo guardar la ficha"

    // Extraer nombre entre comillas si existe en el mensaje (ej: 'Pepsi • Botella • 600 ml')
    val nombreConflicto = remember(mensajeError) {
        val regex = "'([^']+)'".toRegex()
        regex.find(mensajeError)?.groupValues?.getOrNull(1)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // ── HERO ICONO ÁMBAR / ROJO APPLE (SQUIRCLE HIG) ──
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = colorAcento.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colorAcento.copy(alpha = 0.25f)),
                modifier = Modifier.size(56.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (esDuplicado) SFSymbols.ExclamationmarkTriangle else SFSymbols.Xmark,
                        contentDescription = null,
                        tint = colorAcento,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            // ── TÍTULO SF PRO BOLD ──
            Text(
                text = titulo,
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp,
                    lineHeight = 24.sp
                ),
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .padding(top = 12.dp)
            )

            // ── SUBTÍTULO EXPLICATIVO TRANQUILIZADOR (CERO BANNER AZUL) ──
            Text(
                text = if (esDuplicado) {
                    "Ya existe una ficha registrada con este nombre y presentación en el inventario. Tus datos siguen intactos para que ajustes lo que necesites."
                } else {
                    mensajeError
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Normal,
                    letterSpacing = (-0.2).sp,
                    lineHeight = 18.5.sp
                ),
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(horizontal = 16.dp)
                    .padding(top = 6.dp)
            )

            // ── TARJETA INSET DEL CONFLICTO (SLATE NEUTRO, CERO AMARILLO DUPLICADO) ──
            if (!nombreConflicto.isNullOrBlank()) {
                Surface(
                    color = EstiloApple.fondoPista,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(0.5.dp, EstiloApple.separador.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (FDColors.isDark) Color(0xFF3A3A3C) else Color(0xFFE5E5EA),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = SFSymbols.ShippingBox,
                                    contentDescription = null,
                                    tint = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF8E8E93),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = nombreConflicto,
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = EstiloApple.textoTitulo,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Ficha activa en inventario • Para más unidades usa su stock",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 11.sp,
                                    letterSpacing = (-0.1).sp
                                ),
                                color = EstiloApple.textoSecundario
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // ── BOTONES DE ACCIÓN IPADOS TOOLBAR ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            BotonPastilla(
                texto = "Ajustar ficha",
                onClick = onEditar,
                principal = !permiteReintentar,
                icono = SFSymbols.Pencil,
                destacado = permiteReintentar,
                modifier = Modifier
                    .weight(1.2f)
                    .bounceClick()
            )
            if (permiteReintentar) {
                BotonPastilla(
                    texto = "Reintentar",
                    onClick = onReintentar,
                    icono = SFSymbols.ArrowClockwise,
                    principal = true,
                    modifier = Modifier
                        .weight(1f)
                        .bounceClick()
                )
            }
        }
    }
}
