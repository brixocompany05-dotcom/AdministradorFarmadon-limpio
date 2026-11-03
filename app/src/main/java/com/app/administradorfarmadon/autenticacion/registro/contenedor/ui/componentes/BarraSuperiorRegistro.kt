package com.app.administradorfarmadon.autenticacion.registro.contenedor.ui.componentes

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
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
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // El Scaffold NO reparte los insets del sistema con su topBar: sin esto,
            // la flecha y el título quedan debajo de la barra de estado del sistema.
            .statusBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable { onBack() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Volver",
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (esCorreccion) {
                        "Paso $pasoActual de 2 · corrección"
                    } else {
                        "Paso $pasoActual de 2"
                    },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
                Spacer(modifier = Modifier.width(10.dp))
                // Progreso del asistente: dos segmentos finos, el recorrido en azul.
                Row(
                    modifier = Modifier.width(56.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    repeat(2) { index ->
                        val paso = index + 1
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(
                                    if (paso <= pasoActual) EstiloApple.acento else EstiloApple.separador
                                )
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Acción principal de la barra: texto azul de iOS.
        Text(
            text = textoAccion,
            style = EstiloApple.cuerpo.copy(
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = EstiloApple.acento,
            maxLines = 1,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !cargando) { onAccion() }
                .padding(horizontal = 8.dp, vertical = 8.dp)
        )
    }
}
