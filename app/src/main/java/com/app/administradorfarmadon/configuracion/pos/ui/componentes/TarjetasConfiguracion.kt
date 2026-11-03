package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Tarjeta contenedor de las secciones de configuración POS, con el aspecto de
 * Ajustes de iOS: tarjeta blanca con borde de pelo, cuadro de icono de color
 * y una línea de pelo que separa la cabecera del contenido.
 *
 * @param icono Glifo de la sección.
 * @param titulo Nombre de la sección.
 * @param descripcion Explicación de qué se configura ahí.
 * @param contenido Contenido de la sección.
 */
@Composable
fun TarjetaContenedorSeccion(
    icono: ImageVector,
    titulo: String,
    descripcion: String,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta, RoundedCornerShape(EstiloApple.radioTarjeta))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(EstiloApple.acento),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
        }

        LineaFina()

        contenido()
    }
}

/**
 * Fila de opción con interruptor de iOS.
 *
 * Permite tocar en cualquier lugar de la fila para conmutar la opción, como
 * en Ajustes de iOS.
 *
 * @param titulo Nombre de la opción.
 * @param descripcion Explicación de qué hace.
 * @param checked true si la opción está activa.
 * @param onCheckedChange Aviso con el nuevo valor.
 * @param contenidoAdicional Contenido opcional bajo la fila.
 */
@Composable
fun TarjetaSwitchInteractiva(
    titulo: String,
    descripcion: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contenidoAdicional: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary
                )
            }
            InterruptorApple(activo = checked) { onCheckedChange(!checked) }
        }
        contenidoAdicional?.invoke()
    }
}

/**
 * Banner de feedback de éxito o advertencia, con el aspecto de iOS: caja de
 * color con el mensaje y una X para cerrarla.
 *
 * @param mensaje Texto del aviso.
 * @param esError true si es un error.
 * @param onCerrar Aviso al cerrar el aviso.
 */
@Composable
fun BannerMensaje(
    mensaje: String,
    esError: Boolean,
    onCerrar: () -> Unit
) {
    val color = if (esError) EstiloApple.rojo else EstiloApple.verde

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (esError) Icons.Default.ErrorOutline else Icons.Default.CheckCircleOutline,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = mensaje,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextPrimary,
            modifier = Modifier.weight(1f)
        )
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(EstiloApple.fondoPista)
                .clickable { onCerrar() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Cerrar",
                tint = FDColors.TextSecondary,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}
