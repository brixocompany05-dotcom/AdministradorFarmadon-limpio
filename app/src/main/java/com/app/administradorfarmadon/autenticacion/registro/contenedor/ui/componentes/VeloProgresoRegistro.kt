package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/**
 * Velo de envío: la creación de cuenta y expediente es indivisible y se ve.
 * Progreso real del intento, con calma y sin poder romperlo a mitad.
 */
@Composable
fun VeloProgresoRegistro(
    cargando: Boolean,
    esCorreccion: Boolean,
    progreso: Float,
    mensajeProgreso: String,
    s: MedidaAdaptativa
) {
    AnimatedVisibility(
        visible = cargando,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(TokensFarmadon.colores.velo)
                .clickable(enabled = false) {},
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(24.dp)
                    .border(1.dp, TokensFarmadon.colores.bordeSutil, RoundedCornerShape(24.dp)),
                shape = RoundedCornerShape(24.dp),
                color = TokensFarmadon.colores.superficieDefecto
            ) {
                Column(
                    modifier = Modifier.padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    val infiniteTransition = rememberInfiniteTransition(label = "iconPulse")
                    val pulseScale by infiniteTransition.animateFloat(
                        initialValue = 0.95f,
                        targetValue = 1.05f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "scale"
                    )
                    val pulseAlpha by infiniteTransition.animateFloat(
                        initialValue = 0.6f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1200, easing = LinearEasing),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "alpha"
                    )

                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .graphicsLayer(
                                scaleX = pulseScale,
                                scaleY = pulseScale,
                                alpha = pulseAlpha
                            )
                            .background(TokensFarmadon.colores.estadoExito.copy(alpha = 0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.CloudUpload,
                            contentDescription = null,
                            tint = TokensFarmadon.colores.estadoExito,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Text(
                        text = if (esCorreccion) "ENVIANDO CORRECCIÓN" else "ENVIANDO SOLICITUD",
                        color = TokensFarmadon.colores.textoPrincipal,
                        style = TokensFarmadon.tipografia.etiqueta.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            fontSize = 12.sp
                        )
                    )

                    Text(
                        text = "Conectando con la central. Por favor, no cierres la aplicación.",
                        color = TokensFarmadon.colores.textoSecundario,
                        style = TokensFarmadon.tipografia.cuerpoPequeno,
                        textAlign = TextAlign.Center
                    )

                    val animatedProgress by animateFloatAsState(
                        targetValue = progreso,
                        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
                        label = "progressBar"
                    )

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(TokensFarmadon.colores.bordeSutil)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedProgress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                TokensFarmadon.colores.estadoExito.copy(alpha = 0.7f),
                                                TokensFarmadon.colores.estadoExito
                                            )
                                        )
                                    )
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = mensajeProgreso,
                                color = TokensFarmadon.colores.textoTerciario,
                                style = TokensFarmadon.tipografia.leyenda
                            )
                            Text(
                                text = "${(animatedProgress * 100).toInt()}%",
                                color = TokensFarmadon.colores.estadoExito,
                                style = TokensFarmadon.tipografia.leyenda.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
        }
    }
}
