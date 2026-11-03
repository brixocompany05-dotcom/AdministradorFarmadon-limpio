package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple

/**
 * Fila de preferencia con interruptor de iOS: cuadro de icono a la izquierda,
 * el nombre y su explicación al centro y el interruptor verde de iOS a la
 * derecha.
 *
 * El interruptor refleja directamente el valor guardado (no guarda una copia
 * aparte), así que lo que la persona ve es siempre lo que está aplicado.
 *
 * @param titulo Nombre de la preferencia.
 * @param descripcion Explicación de qué cambia al activarla.
 * @param icono Glifo de la preferencia.
 * @param colorIcono Color del cuadro de icono.
 * @param checked true si la preferencia está activa.
 * @param onCheckedChange Aviso con el nuevo valor.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaInterruptorPreferencia(
    titulo: String,
    descripcion: String,
    icono: ImageVector,
    colorIcono: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconoAjusteApple(
            icono = icono,
            color = colorIcono
        )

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
            if (descripcion.isNotBlank()) {
                Text(
                    text = descripcion,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(modifier = Modifier.width(10.dp))

        InterruptorApple(activo = checked) { onCheckedChange(!checked) }
    }
}
