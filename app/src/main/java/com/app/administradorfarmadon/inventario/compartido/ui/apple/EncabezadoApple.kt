package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Encabezado de pantalla con el aspecto de iOS: título grande a la izquierda y
 * una sola línea de apoyo debajo que dice qué hay adentro.
 *
 * Dueño único de esta cabecera (F1): la usan Configuración, Compras y cualquier
 * otra pantalla que abra con título grande. Así el título grande, su tamaño y
 * su separación viven en un solo sitio y no se repiten por módulo.
 *
 * @param titulo Nombre de la pantalla.
 * @param subtitulo Explicación corta de qué hay adentro.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EncabezadoApple(
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = titulo,
            style = EstiloApple.cuerpo.copy(
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.6).sp
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitulo.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 14.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
