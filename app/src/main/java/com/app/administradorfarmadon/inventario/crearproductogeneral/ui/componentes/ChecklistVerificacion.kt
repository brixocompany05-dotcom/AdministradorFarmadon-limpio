package com.app.administradorfarmadon.inventario.crearproductogeneral.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.R
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDLottieFeedback
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.EstadoFilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FaseVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.FilaVerificacion
import com.app.administradorfarmadon.inventario.crearproductogeneral.logica.filasVerificacion
import kotlinx.coroutines.delay

/**
 * Checklist real del guardado: cada paso se enciende cuando el guardado avisa
 * que de verdad ocurrió, sin tiempos ni pasos inventados. Vive en su propio
 * componente para que el mismo lenguaje visual sirva durante el guardado y al
 * mostrar el resultado de una falla (misma fila, mismo significado).
 */
@Composable
fun PanelVerificacionGuardado(
    nombre: String,
    fasesCompletadas: List<FaseVerificacion>,
    faseActual: FaseVerificacion?
) {
    val filas = filasVerificacion(
        fasesCompletadas = fasesCompletadas,
        faseActual = faseActual
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            FDLottieFeedback(
                resId = R.raw.anim_guardando,
                isLoop = true,
                size = 82.dp
            )

            Spacer(modifier = Modifier.height(FDSpacing.lg))

            Text(
                text = "VERIFICANDO Y GUARDANDO",
                style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = FDColors.TextPrimary)
            )
            Spacer(modifier = Modifier.height(FDSpacing.xs))
            Text(
                text = "\u201C$nombre\u201D",
                style = FDType.Body.copy(fontSize = 12.5.sp, color = FDColors.TextSecondary),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = FDSpacing.xl)
            )

            Spacer(modifier = Modifier.height(FDSpacing.xxl))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                filas.forEachIndexed { index, fila ->
                    FilaVerificacionItem(fila = fila, animarAparicion = true, index = index)
                }
            }
        }
    }
}

/**
 * Fila única del checklist con su estado real:
 * pendiente (punto gris), en curso (giro), completada (check con rebote) y
 * fallida (equis en rojo). La usan el guardado en vivo y el resultado del error.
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
                        CircularProgressIndicator(
                            color = FDColors.Primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    EstadoFilaVerificacion.COMPLETADA -> {
                        Icon(
                            imageVector = Icons.Default.Check,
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
                            imageVector = Icons.Default.Close,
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
