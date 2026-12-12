package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Panel de éxito tras registrar un nuevo producto en inventario.
 *
 * Lenguaje Apple Pay 2026: celebración limpia con anillo y check animados
 * dibujados en GPU, nombre + metadatos en 1 línea, pregunta directa de
 * continuidad y 2 píldoras balanceadas sin tarjetas anidadas ni pasos extra.
 *
 * @param productoNombre Nombre que quedó guardado.
 * @param presentacionDetalle Presentación creada ("Botella · 1.5 L").
 * @param yaExistia true si el producto ya existía en el catálogo.
 * @param cambiosNoGuardados reservado para trazabilidad del estado de guardado.
 * @param codigoBarras Código de barras de la ficha.
 * @param categoriaNombre Categoría asignada al producto.
 * @param onRegistrarOtro Aviso para crear otro producto inmediatamente.
 * @param onSalir Aviso para volver al inventario (o a la recepción).
 * @param esOrigenRecepcion true si el alta nació de una factura de recepción.
 * @param modifier Modificador del panel.
 */
@Composable
fun EstadoExitoPanel(
    productoNombre: String,
    presentacionDetalle: String = "",
    yaExistia: Boolean = false,
    @Suppress("UNUSED_PARAMETER") cambiosNoGuardados: Boolean = false,
    codigoBarras: String = "",
    categoriaNombre: String = "",
    onRegistrarOtro: () -> Unit,
    onSalir: () -> Unit,
    esOrigenRecepcion: Boolean = false,
    modifier: Modifier = Modifier
) {
    var mostrarContenido by remember { mutableStateOf(false) }
    LaunchedEffect(esOrigenRecepcion) {
        mostrarContenido = true
        if (esOrigenRecepcion) {
            onSalir()
        }
    }

    val alfaContenido by animateFloatAsState(
        targetValue = if (mostrarContenido) 1f else 0f,
        animationSpec = tween(durationMillis = 150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "alfaContenidoExito"
    )
    val desplazamientoY by animateFloatAsState(
        targetValue = if (mostrarContenido) 0f else 4f,
        animationSpec = tween(durationMillis = 150, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "desplazamientoYExito"
    )

    val metadatos = listOfNotNull(
        presentacionDetalle.ifBlank { null },
        categoriaNombre.ifBlank { null },
        codigoBarras.ifBlank { null }
    ).joinToString(separator = " · ")

    val etiquetaEstado = if (yaExistia) {
        "Ya estaba en tu inventario"
    } else {
        "Producto guardado"
    }
    val preguntaContinuidad = if (esOrigenRecepcion) {
        "Se agregará automáticamente a tu recepción."
    } else {
        "¿Seguimos creando otro o vamos al inventario?"
    }
    val etiquetaSalir = if (esOrigenRecepcion) {
        "Volver a la recepción"
    } else {
        "Ir al inventario"
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(6.dp))

        AnimacionCheckExitoApple(
            colorExito = EstiloApple.verde,
            modifier = Modifier.size(104.dp)
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    alpha = alfaContenido
                    translationY = desplazamientoY
                },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = etiquetaEstado,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.sp
                ),
                color = EstiloApple.verde,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = productoNombre.ifBlank { "Producto listo" },
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    lineHeight = 26.sp
                ),
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            if (metadatos.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = metadatos,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        letterSpacing = (-0.15).sp
                    ),
                    color = EstiloApple.textoSecundario,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
                    .height(0.5.dp)
                    .background(EstiloApple.separador.copy(alpha = 0.28f))
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = preguntaContinuidad,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp,
                    lineHeight = 20.sp
                ),
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            if (esOrigenRecepcion) {
                BotonPastilla(
                    texto = etiquetaSalir,
                    onClick = onSalir,
                    principal = true,
                    icono = Icons.AutoMirrored.Filled.ArrowForward,
                    modifier = Modifier
                        .fillMaxWidth()
                        .bounceClick()
                )
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BotonPastilla(
                        texto = "Crear otro",
                        onClick = onRegistrarOtro,
                        destacado = true,
                        icono = Icons.Filled.Add,
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick()
                    )
                    BotonPastilla(
                        texto = etiquetaSalir,
                        onClick = onSalir,
                        principal = true,
                        icono = Icons.AutoMirrored.Filled.ArrowForward,
                        modifier = Modifier
                            .weight(1f)
                            .bounceClick()
                    )
                }
            }
        }
    }
}

/**
 * Celebración vectorial estilo Apple Pay con halo expansivo, anillo circular
 * progresivo y trazo continuo de verificación en GPU (`Canvas`).
 *
 * @param colorExito Tono principal esmeralda del estado confirmado.
 * @param modifier Tamaño del lienzo cuadrado para el icono animado.
 */
@Composable
private fun AnimacionCheckExitoApple(
    colorExito: Color,
    modifier: Modifier = Modifier
) {
    val haptico = LocalHapticFeedback.current
    val progresoCheck = remember { Animatable(0f) }
    val trazoBase = remember { Path() }
    val trazoMedidor = remember { PathMeasure() }
    val trazoRecortado = remember { Path() }

    LaunchedEffect(Unit) {
        haptico.performHapticFeedback(HapticFeedbackType.LongPress)
        progresoCheck.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 150, easing = androidx.compose.animation.core.FastOutSlowInEasing)
        )
    }

    Canvas(
        modifier = modifier
    ) {
        val centro = Offset(size.width / 2f, size.height / 2f)
        val radioAnillo = size.minDimension * 0.34f

        drawCircle(
            color = colorExito,
            radius = radioAnillo,
            center = centro,
            style = Stroke(width = 3.5.dp.toPx())
        )

        val pCheck = progresoCheck.value
        if (pCheck > 0f) {
            trazoBase.reset()
            trazoBase.moveTo(centro.x - radioAnillo * 0.36f, centro.y + radioAnillo * 0.03f)
            trazoBase.lineTo(centro.x - radioAnillo * 0.09f, centro.y + radioAnillo * 0.31f)
            trazoBase.lineTo(centro.x + radioAnillo * 0.39f, centro.y - radioAnillo * 0.25f)

            trazoMedidor.setPath(trazoBase, false)
            trazoRecortado.reset()
            trazoMedidor.getSegment(
                startDistance = 0f,
                stopDistance = trazoMedidor.length * pCheck,
                destination = trazoRecortado,
                startWithMoveTo = true
            )

            drawPath(
                path = trazoRecortado,
                color = colorExito,
                style = Stroke(
                    width = 4.2.dp.toPx(),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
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
