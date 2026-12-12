package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.compartido.ui.AnimacionesM3E
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Barra de navegación del registro con el aspecto de iOS.
 *
 * Lleva el **título grande** (26sp, alineado a la izquierda) como en iOS, la
 * línea del paso con los segmentos de avance debajo y la **acción principal
 * como texto azul a la derecha**. No hay banda inferior: así nada se superpone
 * a los campos y el botón nunca queda tapado por el teclado.
 *
 * @param esCorreccion true si es una corrección de expediente.
 * @param pasoActual paso visible del asistente.
 * @param titulo Título grande de la pantalla.
 * @param textoAccion Nombre de la acción principal ("Continuar", "Enviar").
 * @param onAccion Aviso al tocar la acción principal.
 * @param cargando true si hay una operación en curso.
 * @param onBack vuelve al paso anterior o sale del registro.
 */
@Composable
fun BarraSuperiorRegistro(
    esCorreccion: Boolean,
    pasoActual: Int,
    titulo: String,
    textoAccion: String,
    onAccion: () -> Unit,
    cargando: Boolean,
    onBack: () -> Unit,
    accionHabilitada: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // El Scaffold NO reparte los insets del sistema con su topBar: sin esto,
            // la flecha y el título quedan debajo de la barra de estado del sistema.
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .border(1.dp, EstiloApple.bordeTarjeta, CircleShape)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Volver",
                tint = FDColors.TextPrimary,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "VIORA",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.8.sp
                ),
                color = FDColors.TextSecondary,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (esCorreccion) {
                    "Paso $pasoActual de 2 · corrección"
                } else {
                    "Paso $pasoActual de 2"
                },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary
            )
            Spacer(modifier = Modifier.height(8.dp))
            // Progreso del asistente debajo del indicador de paso: barra horizontal segmentada.
            Row(
                modifier = Modifier.width(220.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                repeat(2) { index ->
                    val paso = index + 1
                    val colorSegmento by animateColorAsState(
                        targetValue = if (paso <= pasoActual) EstiloApple.acento else EstiloApple.separador,
                        animationSpec = AnimacionesM3E.fastEffects(),
                        label = "segmentoPaso$paso"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(50))
                            .background(colorSegmento)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        val fondoAccion by animateColorAsState(
            targetValue = when {
                !accionHabilitada -> EstiloApple.fondoPista
                cargando -> EstiloApple.acento.copy(alpha = 0.72f)
                else -> EstiloApple.acento
            },
            animationSpec = AnimacionesM3E.fastEffects(),
            label = "fondoAccionBarra"
        )
        val colorTextoAccion = if (accionHabilitada) Color.White else FDColors.TextTertiary

        // Acción principal de la barra: cápsula azul Apple ("Continuar >" / "Enviar >").
        Row(
            modifier = (
                if (accionHabilitada) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(50),
                        ambientColor = EstiloApple.acento.copy(alpha = 0.40f),
                        spotColor = EstiloApple.acento.copy(alpha = 0.40f)
                    )
                } else {
                    Modifier
                }
            )
                .clip(RoundedCornerShape(50))
                .background(fondoAccion)
                .then(
                    if (!accionHabilitada) {
                        Modifier.border(1.dp, EstiloApple.bordeTarjeta, RoundedCornerShape(50))
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = !cargando && accionHabilitada) { onAccion() }
                .padding(horizontal = 18.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (cargando) {
                CargaApple(
                    size = 15.dp,
                    strokeWidth = 2.dp,
                    color = Color.White
                )
            }
            Text(
                text = textoAccion,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = colorTextoAccion,
                maxLines = 1
            )
            if (!cargando) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colorTextoAccion,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
    }
}
