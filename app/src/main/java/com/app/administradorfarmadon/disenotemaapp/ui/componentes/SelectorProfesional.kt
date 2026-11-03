package com.app.administradorfarmadon.disenotemaapp.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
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
 * Control de selección profesional con el aspecto de Ajustes de iOS.
 *
 * Rompe el patrón de "input de texto" para ofrecer una experiencia de
 * configuración premium: la etiqueta arriba en gris y, debajo, una fila gris
 * "inset" con el valor elegido y el chevron que dice "esto se abre".
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor seleccionado (texto plano).
 * @param onClick Aviso al tocar el control.
 * @param modifier Modificador del contenedor.
 * @param habilitado false si el dato está bloqueado.
 * @param iconoInicio Glifo que identifica el dato.
 * @param contenidoValor Contenido a la derecha (por ejemplo, bandera + nombre).
 * @param error Error real del dato, si lo hay.
 * @param advertencia Aviso del dato, si lo hay.
 * @param esObligatorio true si el dato es obligatorio.
 */
@Composable
fun FDSelectorProfesional(
    etiqueta: String,
    valor: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    habilitado: Boolean = true,
    iconoInicio: androidx.compose.ui.graphics.vector.ImageVector? = null,
    contenidoValor: @Composable (RowScope.() -> Unit)? = null,
    error: String? = null,
    advertencia: String? = null,
    esObligatorio: Boolean = false,) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = if (esObligatorio) "$etiqueta *" else etiqueta,
                style = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                color = if (habilitado) FDColors.TextSecondary else FDColors.TextTertiary
            )
            if (!habilitado) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Bloqueado",
                    tint = FDColors.TextTertiary,
                    modifier = Modifier.size(12.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(EstiloApple.radioCampo))
                .background(if (habilitado) EstiloApple.fondoCampo else EstiloApple.fondoCampo.copy(alpha = 0.4f))
                .then(
                    if (error != null) {
                        Modifier.border(
                            width = 1.dp,
                            color = EstiloApple.rojo.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(EstiloApple.radioCampo)
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(enabled = habilitado) { onClick() }
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (iconoInicio != null) {
                Icon(
                    imageVector = iconoInicio,
                    contentDescription = null,
                    tint = if (habilitado) EstiloApple.acento else EstiloApple.grisIcono,
                    modifier = Modifier.size(20.dp)
                )
            }

            if (contenidoValor != null) {
                contenidoValor()
            } else {
                Text(
                    text = valor,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = if (habilitado && valor.isNotBlank()) FDColors.TextPrimary else FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            if (habilitado) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = EstiloApple.grisGrupo,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Feedback de Error o Advertencia
        if (error != null) {
            Text(
                text = error,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = EstiloApple.rojo
            )
        } else if (advertencia != null) {
            Text(
                text = advertencia,
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = EstiloApple.ambar
            )
        }
    }
}
