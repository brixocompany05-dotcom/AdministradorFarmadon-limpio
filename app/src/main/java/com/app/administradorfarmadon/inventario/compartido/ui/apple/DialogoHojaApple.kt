package com.app.administradorfarmadon.inventario.compartido.ui.apple

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.compartido.ui.teclado.viora.ContenedorVentanaConTecladoViora
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors

/**
 * Hoja de diálogo de iOS: una tarjeta blanca flotante sobre el fondo
 * oscurecido, en el centro de la pantalla, con el contenido que le pase el
 * módulo.
 *
 * Es la base de los diálogos que necesitan más que un par de botones (elegir
 * una opción, reubicar personal): el armazón es iOS, el contenido es del
 * módulo.
 *
 * @param onDismissRequest Aviso al cerrar la hoja sin elegir nada.
 * @param contenido Contenido de la hoja.
 * @param modifier Modificador del contenedor.
 * @param anchoMaximo Ancho máximo de la tarjeta.
 */
@Composable
fun DialogoHojaApple(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    anchoMaximo: Dp = 380.dp,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ContenedorVentanaConTecladoViora {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = if (FDColors.isDark) 0.70f else 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier
                    .widthIn(max = anchoMaximo)
                    .padding(24.dp),
                shape = RoundedCornerShape(22.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, FDColors.Border),
                shadowElevation = 16.dp
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    contenido()
                }
            }
        }
        }
    }
}

/**
 * Fila de opción con el aspecto de Ajustes de iOS: cuadro de icono a la
 * izquierda, el nombre de la opción y su explicación debajo.
 *
 * @param icono Glifo de la opción.
 * @param colorIcono Color del cuadro de icono.
 * @param titulo Nombre de la opción.
 * @param subtitulo Explicación de qué pasa si se elige.
 * @param onClick Aviso al elegir la opción.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaOpcionApple(
    icono: ImageVector,
    colorIcono: Color,
    titulo: String,
    subtitulo: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoAjusteApple(icono = icono, color = colorIcono)

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitulo,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
