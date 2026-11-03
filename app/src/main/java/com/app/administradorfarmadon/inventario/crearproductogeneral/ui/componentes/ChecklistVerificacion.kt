package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SFSymbols
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoFilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaVerificacion
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Guardado en vivo como UNA sola animación continua.
 *
 * Un anillo de progreso que gira y respira, y debajo una línea que cambia de
 * paso con un desvanecido corto. Nada aparece fila tras fila: el movimiento es
 * uno solo y fluye mientras el guardado trabaja.
 *
 * El avance sigue siendo real: el anillo solo crece cuando el guardado avisa
 * que un paso terminó, y la línea muestra el paso en curso. Nunca se inventa un
 * paso ni se adelanta un resultado (R3 · R11).
 *
 * @param nombre Nombre del producto que se está guardando.
 * @param fasesCompletadas Pasos que el guardado ya confirmó.
 * @param faseActual Paso en curso (null si todavía no empezó ninguno).
 */
/**
 * 🍏 HUD DE GUARDADO EN VIVO ESTILO APPLE IPADOS.
 *
 * Presenta el icónico indicador de actividad de Apple (8 aspas radiantes con degradado rotativo),
 * tipografía SF Pro clara, barra de progreso sutil y la fase actual en una píldora suave.
 *
 * @param nombre Nombre del producto que se está guardando.
 * @param fasesCompletadas Pasos que el guardado ya confirmó.
 * @param faseActual Paso en curso (null si todavía no empezó ninguno).
 */
@Composable
fun PanelVerificacionGuardado(
    nombre: String,
    fasesCompletadas: List<FaseVerificacion>,
    faseActual: FaseVerificacion?,
    onCancelarGuardado: (() -> Unit)? = null
) {
    val total = FaseVerificacion.entries.size.toFloat()
    val pasoActual = (fasesCompletadas.size + (if (faseActual != null) 1 else 0)).coerceIn(1, FaseVerificacion.entries.size)
    val objetivo = if (fasesCompletadas.size >= FaseVerificacion.entries.size) {
        1f
    } else {
        ((fasesCompletadas.size + 0.5f) / total).coerceIn(0.15f, 1f)
    }
    val progreso by animateFloatAsState(
        targetValue = objetivo,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 120f),
        label = "progresoGuardado"
    )
    val esOscuro = FDColors.isDark

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 🍏 CENTRO DE ACTIVIDAD VIVO (AURA SIRI / VISIONOS + ANILLO ORBITAL)
        AppleLivingHaloHub(
            progreso = progreso,
            esOscuro = esOscuro
        )

        // 🍏 TÍTULO Y NOMBRE DEL PRODUCTO CON SF PRO
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = "Guardando producto...",
                style = EstiloApple.tituloGrande.copy(
                    fontSize = 18.5.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                ),
                color = EstiloApple.textoTitulo,
                textAlign = TextAlign.Center
            )
            Text(
                text = "\u201C${nombre.ifBlank { "Producto" }}\u201D",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp
                ),
                color = EstiloApple.textoSecundario,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // 🍏 FILA DE METADATOS VIVOS: PASO X DE 4 + PORCENTAJE SF MONO
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = EstiloApple.acento.copy(alpha = 0.10f)
            ) {
                Text(
                    text = "PASO $pasoActual DE ${FaseVerificacion.entries.size}",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = EstiloApple.acento,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                )
            }
            Text(
                text = "${(progreso * 100).toInt()}%",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.2).sp
                ),
                color = EstiloApple.textoTitulo
            )
        }

        // 🍏 BARRA DE PROGRESO LÍQUIDA (LIQUID SHIMMER BAR - CERO RAYA PINTADA)
        Box(modifier = Modifier.padding(horizontal = 14.dp)) {
            AppleLiquidProgressBar(
                progreso = progreso,
                esOscuro = esOscuro
            )
        }

        // 🍏 CÁPSULA DYNAMIC ISLAND CON EFECTO SONAR / PING Y ANIMACIÓN DE FASE
        DynamicIslandStatusCapsule(
            texto = faseActual?.etiqueta ?: "Verificando en catálogo...",
            esOscuro = esOscuro
        )

        // 🍏 SALIDA DE EMERGENCIA SIN BLOQUEO SI EL INTERNET FALLA
        if (onCancelarGuardado != null) {
            Text(
                text = "Volver a la ficha",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = (-0.2).sp
                ),
                color = EstiloApple.acento,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onCancelarGuardado() }
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

/**
 * 🍏 Centro de actividad visual estilo Apple Halo Hub.
 *
 * Combina un aura ambiental difusa con respiración continua,
 * un anillo de progreso de doble capa con degradado Cupertino,
 * una chispa orbital que recorre la circunferencia y el icono
 * de la ficha con micro-flotación vertical orgánica.
 */
@Composable
fun AppleLivingHaloHub(
    progreso: Float,
    modifier: Modifier = Modifier,
    colorAcento: Color = EstiloApple.acento,
    esOscuro: Boolean = FDColors.isDark
) {
    val infiniteTransition = rememberInfiniteTransition(label = "appleHaloTransitions")

    // Aura ambiental que respira suavemente (efecto visionOS / Siri)
    val auraScale by infiniteTransition.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraScale"
    )
    val auraAlpha by infiniteTransition.animateFloat(
        initialValue = 0.22f,
        targetValue = 0.50f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraAlpha"
    )

    // Órbita continua de la chispa de luz sobre el anillo (1800ms por vuelta)
    val anguloOrbita by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "anguloOrbita"
    )

    // Micro-flotación vertical del icono central
    val flotacionY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = -3.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "flotacionY"
    )

    val colorPista = if (esOscuro) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)
    val colorAura = if (esOscuro) Color(0xFF0A84FF) else Color(0xFF5AC8FA)

    Box(
        modifier = modifier.size(86.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val centro = Offset(size.width / 2f, size.height / 2f)
            val radio = size.minDimension / 2f - 7.dp.toPx()

            // 1. Aura difusa ambiental detrás del anillo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colorAura.copy(alpha = auraAlpha * 0.45f),
                        colorAcento.copy(alpha = auraAlpha * 0.20f),
                        Color.Transparent
                    ),
                    center = centro,
                    radius = (size.minDimension / 2f) * auraScale
                ),
                center = centro,
                radius = (size.minDimension / 2f) * auraScale
            )

            // 2. Pista circular de fondo
            drawCircle(
                color = colorPista,
                radius = radio,
                center = centro,
                style = Stroke(width = 4.5.dp.toPx())
            )

            // 3. Arco de progreso activo con degradado Apple
            val barrido = (progreso * 360f).coerceIn(12f, 360f)
            drawArc(
                brush = Brush.sweepGradient(
                    colors = listOf(
                        colorAcento,
                        Color(0xFF5AC8FA),
                        colorAcento
                    ),
                    center = centro
                ),
                startAngle = -90f,
                sweepAngle = barrido,
                useCenter = false,
                style = Stroke(width = 4.5.dp.toPx(), cap = StrokeCap.Round)
            )

            // 4. Chispa orbital que da vida continua al proceso
            val rad = ((anguloOrbita - 90f) * (PI / 180.0)).toFloat()
            val sparkX = centro.x + (radio * cos(rad))
            val sparkY = centro.y + (radio * sin(rad))

            // Halo de la chispa
            drawCircle(
                color = Color(0xFF5AC8FA).copy(alpha = 0.55f),
                radius = 5.dp.toPx(),
                center = Offset(sparkX, sparkY)
            )
            // Núcleo blanco brillante
            drawCircle(
                color = Color.White,
                radius = 2.5.dp.toPx(),
                center = Offset(sparkX, sparkY)
            )
        }

        // Icono flotante de inventario en el centro con SF Symbols
        Box(
            modifier = Modifier.graphicsLayer { translationY = flotacionY.dp.toPx() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = SFSymbols.ShippingBox,
                contentDescription = null,
                tint = colorAcento,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}

/**
 * 🍏 Barra de progreso líquida estilo Apple (Liquid Shimmer Bar).
 *
 * En lugar de una raya plana estática, utiliza un degradado fluido animado
 * de izquierda a derecha con brillo de cristal líquido y una micro-cuenta
 * resplandeciente en la punta activa de avance.
 */
@Composable
fun AppleLiquidProgressBar(
    progreso: Float,
    modifier: Modifier = Modifier,
    colorAcento: Color = EstiloApple.acento,
    esOscuro: Boolean = FDColors.isDark
) {
    val infiniteTransition = rememberInfiniteTransition(label = "liquidShimmer")

    // Barrido continuo del destello de luz líquido (1400ms por ciclo)
    val destelloOffset by infiniteTransition.animateFloat(
        initialValue = -300f,
        targetValue = 900f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "destelloOffset"
    )

    val colorPista = if (esOscuro) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(50))
            .background(colorPista)
    ) {
        // Barra activa rellena con destello líquido
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progreso.coerceIn(0.04f, 1f))
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colorAcento,
                            Color(0xFF38A0FF),
                            Color(0xFF75CAFF),
                            Color(0xFFF0F9FF),
                            Color(0xFF75CAFF),
                            colorAcento
                        ),
                        start = Offset(destelloOffset, 0f),
                        end = Offset(destelloOffset + 320f, 0f)
                    )
                )
        ) {
            // Cuenta resplandeciente en la punta activa
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 1.dp)
                    .size(5.5.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

/**
 * 🍏 Cápsula de estado en vivo estilo Dynamic Island.
 *
 * Muestra el paso actual con un indicador de sonar / ping concéntrico
 * y una transición suave de texto cuando cambia la fase.
 */
@Composable
fun DynamicIslandStatusCapsule(
    texto: String,
    modifier: Modifier = Modifier,
    colorAcento: Color = EstiloApple.acento,
    esOscuro: Boolean = FDColors.isDark
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pingDot")
    val pingScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 2.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pingScale"
    )
    val pingAlpha by infiniteTransition.animateFloat(
        initialValue = 0.75f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pingAlpha"
    )

    Surface(
        shape = RoundedCornerShape(50),
        color = if (esOscuro) Color(0xFF2C2C2E) else Color(0xFFF2F2F7),
        border = BorderStroke(0.5.dp, if (esOscuro) Color(0x28FFFFFF) else Color(0x14000000)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Punto activo con efecto ping / sonar
            Box(
                modifier = Modifier.size(10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = pingScale
                            scaleY = pingScale
                            alpha = pingAlpha
                        }
                        .clip(CircleShape)
                        .background(colorAcento)
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colorAcento)
                )
            }

            AnimatedContent(
                targetState = texto,
                transitionSpec = {
                    (fadeIn(tween(220)) + slideInVertically(tween(260)) { it / 2 }) togetherWith
                        (fadeOut(tween(140)) + slideOutVertically(tween(200)) { -it / 2 })
                },
                label = "faseTextoAnim"
            ) { textoFase ->
                Text(
                    text = textoFase,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = (-0.2).sp
                    ),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Indicador de actividad icónico de Apple iOS / iPadOS (UIActivityIndicatorView).
 * Dibuja 8 aspas radiantes con bordes redondeados y desvanecido rotativo secuencial.
 */
@Composable
fun AppleActivityIndicator(
    modifier: Modifier = Modifier,
    color: Color = EstiloApple.acento,
    bladeCount: Int = 8
) {
    val transition = rememberInfiniteTransition(label = "appleSpinner")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = bladeCount.toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing)
        ),
        label = "rotation"
    )

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val bladeLength = radius * 0.40f
        val bladeWidth = radius * 0.18f
        val center = Offset(size.width / 2f, size.height / 2f)

        for (i in 0 until bladeCount) {
            val angle = i * (360f / bladeCount)
            val stepDiff = ((rotation.toInt() - i) % bladeCount + bladeCount) % bladeCount
            val alpha = (1f - (stepDiff.toFloat() / bladeCount) * 0.75f).coerceIn(0.18f, 1f)

            rotate(degrees = angle, pivot = center) {
                drawRoundRect(
                    color = color.copy(alpha = alpha),
                    topLeft = Offset(center.x - bladeWidth / 2f, center.y - radius),
                    size = Size(bladeWidth, bladeLength),
                    cornerRadius = CornerRadius(bladeWidth / 2f, bladeWidth / 2f)
                )
            }
        }
    }
}

/**
 * Fila única del checklist con su estado real:
 * pendiente (punto gris), en curso (giro), completada (check con rebote) y
 * fallida (equis en rojo). La usa el resultado del error para decir en qué
 * paso se detuvo el guardado.
 */
@Composable
fun FilaVerificacionItem(
    fila: FilaVerificacion,
    animarAparicion: Boolean = false,
    index: Int = 0
) {
    var visible by remember { mutableStateOf(!animarAparicion) }
    if (animarAparicion) {
        LaunchedEffect(Unit) {
            delay(70L * index)
            visible = true
        }
    }

    val fondo by animateColorAsState(
        targetValue = when (fila.estado) {
            EstadoFilaVerificacion.EN_CURSO -> FDColors.Primary.copy(alpha = 0.07f)
            EstadoFilaVerificacion.FALLIDA -> FDColors.Error.copy(alpha = 0.07f)
            else -> Color.Transparent
        },
        animationSpec = tween(250),
        label = "FondoFilaVerificacion"
    )
    val escalaIcono = remember { Animatable(0.6f) }
    LaunchedEffect(fila.estado) {
        if (fila.estado == EstadoFilaVerificacion.COMPLETADA || fila.estado == EstadoFilaVerificacion.FALLIDA) {
            escalaIcono.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(220)) +
                slideInVertically(animationSpec = tween(220)) { alto -> alto / 3 }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(FDShapes.XSmall)
                .background(fondo)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm)
        ) {
            Box(
                modifier = Modifier.size(18.dp),
                contentAlignment = Alignment.Center
            ) {
                when (fila.estado) {
                    EstadoFilaVerificacion.PENDIENTE -> {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(FDColors.TextTertiary.copy(alpha = 0.35f))
                        )
                    }

                    EstadoFilaVerificacion.EN_CURSO -> {
                        AppleActivityIndicator(
                            color = EstiloApple.acento,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    EstadoFilaVerificacion.COMPLETADA -> {
                        Icon(
                            imageVector = SFSymbols.Checkmark,
                            contentDescription = null,
                            tint = FDColors.Success,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = escalaIcono.value
                                    scaleY = escalaIcono.value
                                }
                        )
                    }

                    EstadoFilaVerificacion.FALLIDA -> {
                        Icon(
                            imageVector = SFSymbols.Xmark,
                            contentDescription = null,
                            tint = FDColors.Error,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    scaleX = escalaIcono.value
                                    scaleY = escalaIcono.value
                                }
                        )
                    }
                }
            }

            Text(
                text = fila.fase.etiqueta,
                style = FDType.Body.copy(
                    fontSize = 12.5.sp,
                    fontWeight = when (fila.estado) {
                        EstadoFilaVerificacion.EN_CURSO, EstadoFilaVerificacion.FALLIDA -> FontWeight.Bold
                        else -> FontWeight.Normal
                    },
                    color = when (fila.estado) {
                        EstadoFilaVerificacion.PENDIENTE -> FDColors.TextTertiary
                        EstadoFilaVerificacion.EN_CURSO -> FDColors.TextPrimary
                        EstadoFilaVerificacion.COMPLETADA -> FDColors.TextSecondary
                        EstadoFilaVerificacion.FALLIDA -> FDColors.Error
                    }
                )
            )
        }
    }
}
