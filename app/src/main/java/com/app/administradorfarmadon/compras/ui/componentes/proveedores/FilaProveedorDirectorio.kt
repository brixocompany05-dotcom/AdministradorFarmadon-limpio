package com.app.administradorfarmadon.compras.ui.componentes.proveedores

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Fila individual para renderizar un proveedor en el directorio comercial.
 *
 * Con el aspecto de iOS: sin caja propia, sin indicador vertical de Material.
 * La fila elegida se marca con un fondo azul muy suave y el nombre en azul;
 * el resto son datos limpios separados por líneas de pelo de la tarjeta.
 *
 * - Monograma: cuadrado redondeado con las iniciales, como el del menú lateral.
 * - Nombre comercial, RUC y la etiqueta de archivado cuando corresponde.
 * - Chevron de iOS que indica que al tocarla se abre la ficha.
 *
 * @param proveedor Proveedor de la fila.
 * @param estaSeleccionado true si es el proveedor abierto en la ficha.
 * @param onSeleccionar Acción al tocar la fila.
 * @param modifier Modificador externo opcional.
 */
@Composable
fun FilaProveedorDirectorio(
    proveedor: Proveedor,
    estaSeleccionado: Boolean,
    onSeleccionar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val iniciales = remember(proveedor.nombre) { proveedor.nombre.take(2).uppercase() }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (estaSeleccionado) EstiloApple.acento.copy(alpha = 0.12f) else Color.Transparent
            )
            .clickable { onSeleccionar() }
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // Monograma redondeado
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(EstiloApple.fondoPista),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = iniciales,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp
                ),
                color = if (estaSeleccionado) EstiloApple.acento else FDColors.TextSecondary
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = proveedor.nombre,
                style = EstiloApple.cuerpo.copy(
                    fontSize = 15.sp,
                    fontWeight = if (estaSeleccionado) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (estaSeleccionado) EstiloApple.acento else FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (proveedor.idFiscal.isNotBlank()) proveedor.idFiscal else "Sin RUC",
                    style = EstiloApple.auxiliar.copy(fontSize = 12.5.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!proveedor.activo) {
                    InsigniaCapsula(
                        texto = "Archivado",
                        color = EstiloApple.ambar
                    )
                }
            }
        }

        Icon(
            imageVector = Icons.Default.ChevronRight,
            contentDescription = null,
            tint = if (estaSeleccionado) EstiloApple.acento else FDColors.TextTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}
