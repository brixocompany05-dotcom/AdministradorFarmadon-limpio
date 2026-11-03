package com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Tarjeta ejecutiva con el aspecto de iOS: tarjeta blanca con borde de pelo,
 * el nombre del indicador en gris y la cifra protagonista debajo.
 *
 * La etiqueta (el "tag") es una línea de texto, no una pastilla: informa sin
 * gritar y solo se pinta de rojo cuando el dato es un problema real.
 *
 * @param titulo Nombre del indicador.
 * @param monto Cifra del indicador.
 * @param subtitulo Explicación corta bajo la cifra.
 * @param tag Etiqueta del indicador (informativa o de riesgo).
 * @param icono Icono del indicador.
 * @param destacado true si la cifra es la protagonista de la pantalla.
 * @param esNegativo true si el dato es una mala señal.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun TarjetaResumenEjecutiva(
    titulo: String,
    monto: String,
    subtitulo: String,
    tag: String,
    icono: ImageVector,
    destacado: Boolean = false,
    esNegativo: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colorTitulo = when {
        esNegativo -> EstiloApple.rojo
        destacado -> EstiloApple.acento
        else -> EstiloApple.grisIcono
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            0.5.dp,
            if (esNegativo) EstiloApple.rojo.copy(alpha = 0.35f) else FDColors.Border
        ),
        modifier = modifier.shadow(
            elevation = 6.dp,
            shape = RoundedCornerShape(EstiloApple.radioTarjeta),
            ambientColor = EstiloApple.sombraSuave,
            spotColor = EstiloApple.sombraSuave
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorTitulo,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = monto,
                style = EstiloApple.cifra.copy(
                    fontSize = 30.sp,
                    letterSpacing = (-0.9).sp
                ),
                color = if (esNegativo) EstiloApple.rojo else FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = if (esNegativo) EstiloApple.rojo else FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (tag.isNotBlank()) {
                Text(
                    text = tag,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = if (esNegativo) EstiloApple.rojo else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
