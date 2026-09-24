package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Tarjeta contenedor para las secciones principales de configuración POS.
 */
@Composable
fun TarjetaContenedorSeccion(
    icono: ImageVector,
    titulo: String,
    descripcion: String,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Large,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(FDColors.Primary.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        icono,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        titulo,
                        style = FDType.Heading3.copy(fontWeight = FontWeight.Bold, fontSize = 15.sp),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        descripcion,
                        style = FDType.Caption,
                        color = FDColors.TextSecondary
                    )
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))

            contenido()
        }
    }
}

/**
 * Tarjeta interactiva para opciones de Switch.
 * Permite tocar en cualquier lugar del bloque para conmutar la opción.
 */
@Composable
fun TarjetaSwitchInteractiva(
    titulo: String,
    descripcion: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    contenidoAdicional: (@Composable () -> Unit)? = null
) {
    Surface(
        onClick = { onCheckedChange(!checked) },
        shape = FDShapes.Medium,
        color = if (checked) FDColors.Primary.copy(alpha = 0.04f) else FDColors.InputBackground,
        border = BorderStroke(
            1.dp,
            if (checked) FDColors.Primary.copy(alpha = 0.3f) else FDColors.Border.copy(alpha = 0.5f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = FDSpacing.md)) {
                    Text(
                        titulo,
                        style = FDType.Body.copy(fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        descripcion,
                        style = FDType.Caption,
                        color = FDColors.TextSecondary
                    )
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = FDColors.Primary,
                        checkedTrackColor = FDColors.Primary.copy(alpha = 0.3f)
                    )
                )
            }
            contenidoAdicional?.invoke()
        }
    }
}

/**
 * Banner de feedback de éxito o advertencia.
 */
@Composable
fun BannerMensaje(
    mensaje: String,
    esError: Boolean,
    onCerrar: () -> Unit
) {
    val fondo = if (esError) FDColors.Error.copy(alpha = 0.10f) else FDColors.Success.copy(alpha = 0.10f)
    val colorTexto = if (esError) FDColors.Error else FDColors.Success
    val icono = if (esError) Icons.Default.ErrorOutline else Icons.Default.CheckCircleOutline

    Surface(
        color = fondo,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, colorTexto.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FDSpacing.sm),
                modifier = Modifier.weight(1f)
            ) {
                Icon(icono, contentDescription = null, tint = colorTexto, modifier = Modifier.size(20.dp))
                Text(mensaje, style = FDType.Body.copy(fontSize = 13.sp, color = colorTexto))
            }
            IconButton(onClick = onCerrar, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = colorTexto, modifier = Modifier.size(16.dp))
            }
        }
    }
}
