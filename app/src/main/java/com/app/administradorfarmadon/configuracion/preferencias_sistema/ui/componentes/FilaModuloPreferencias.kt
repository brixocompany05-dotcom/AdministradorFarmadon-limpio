package com.app.administradorfarmadon.configuracion.preferencias_sistema.ui.componentes

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

import androidx.compose.ui.graphics.graphicsLayer

/**
 * Fila de módulo en la hoja de Preferencias (drill-down tipo Ajustes de iOS).
 *
 * Muestra el icono 3D esculpido del módulo (40x40 dp), el nombre en negrita
 * y una línea de resumen de su contenido.
 *
 * @param iconoRes Recurso drawable del icono 3D del módulo.
 * @param titulo Nombre del módulo.
 * @param resumen Una línea corta de qué contiene.
 * @param onClick Acción al tocar (normalmente abrir el detalle).
 */
@Composable
fun FilaModuloPreferencias(
    @DrawableRes iconoRes: Int,
    titulo: String,
    resumen: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(
            painter = painterResource(id = iconoRes),
            contentDescription = null,
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer()
        )

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = titulo,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (resumen.isNotBlank()) {
                Text(
                    text = resumen,
                    style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        Icon(
            imageVector = Icons.Outlined.ChevronRight,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}
