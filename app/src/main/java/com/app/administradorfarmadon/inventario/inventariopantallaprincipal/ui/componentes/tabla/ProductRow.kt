package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.*

/**
 * ProductRow ENTERPRISE LARGE-SCREEN — Tipografía Unificada y Sangría Interna Ajustada
 * Fila de producto sin avatar. Con sangría horizontal interna para alinear con la cabecera.
 * Columnas: NOMBRE | CONTENIDO | STOCK ACTUAL | STOCK MÍNIMO
 */
@Composable
fun ProductRow(
    product: PharmProduct,
    s: MedidaAdaptativa,
    cols: InventoryColumns,
    isCompact: Boolean = false,
    isSelected: Boolean = false,
    isAlternate: Boolean = false,
    onProductClick: (PharmProduct) -> Unit
) {
    val textPrimary = SaaSTextPrimary
    val textSecondary = SaaSTextSecondary
    val borderColor = SaaSBorder
    val horizontalPad = s.padScreenH + 16.dp

    val contenidoTexto = when {
        product.presentation.isNotBlank() -> product.presentation
        product.content.isNotBlank() -> {
            if (product.contentUnit.isNotBlank() && !product.content.endsWith(product.contentUnit, ignoreCase = true)) {
                "${product.content} ${product.contentUnit}"
            } else {
                product.content
            }
        }
        product.empaque.isNotBlank() -> product.empaque
        else -> "—"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .background(
                if (isSelected) textPrimary.copy(alpha = 0.05f) else Color.Transparent
            )
            .drawBehind {
                if (isSelected) {
                    val strokeWidth = s.borderWidth.toPx() * 1.6f
                    drawLine(
                        color = textPrimary,
                        start = Offset(s.xs.toPx() * 0.3f, s.xs.toPx()),
                        end = Offset(s.xs.toPx() * 0.3f, size.height - s.xs.toPx()),
                        strokeWidth = strokeWidth
                    )
                }
                val lineY = size.height - s.separatorH.toPx()
                drawLine(
                    color = borderColor,
                    start = Offset(horizontalPad.toPx(), lineY),
                    end = Offset(size.width - horizontalPad.toPx(), lineY),
                    strokeWidth = s.separatorH.toPx() * 0.8f
                )
            }
            .clickable { onProductClick(product) }
            .padding(horizontal = horizontalPad, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Nombre del Producto (Alineado a la izquierda con su cabecera)
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = product.name,
                color = if (!product.activo) textSecondary else textPrimary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!product.activo) {
                Surface(
                    color = SaaSBorder.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, SaaSBorder)
                ) {
                    Text(
                        text = "PAUSADO",
                        color = textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Col 2: Código
        Box(modifier = Modifier.width(110.dp), contentAlignment = Alignment.Center) {
            Text(
                text = product.code.ifBlank { "—" },
                color = textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Col 3: Empaque / Presentación
        Box(modifier = Modifier.width(cols.content), contentAlignment = Alignment.Center) {
            Text(
                text = contenidoTexto,
                color = textSecondary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Col 4: Stock
        Box(modifier = Modifier.width(cols.stock), contentAlignment = Alignment.Center) {
            val tieneStockVendible = product.stockFisico > 0.001 || product.stock > 0
            val enCuarentenaSola = !tieneStockVendible && (product.stockBloqueado > 0)
            val colorCuarentena = Color(0xFF8B5CF6)
            val stockColor = when {
                enCuarentenaSola -> colorCuarentena
                !tieneStockVendible -> FDColors.TextSecondary
                product.stockFisico <= 5.0 || product.stock <= 5 -> Color(0xFFE5E5EA)
                else -> Color.White
            }
            val stockTexto = if (product.stockFisico <= 0 && product.stock <= 0) "Sin stock" else (product.stockHumanReadable.ifBlank { "${product.stock} und" })

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (product.stockFisico <= 5.0 || product.stock <= 5) {
                    Box(Modifier.size(5.dp).clip(CircleShape).background(FDColors.TextSecondary))
                }
                Text(
                    text = stockTexto,
                    color = stockColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp
                )
            }
        }

        // Col 5: Mínimo
        Box(modifier = Modifier.width(cols.min), contentAlignment = Alignment.Center) {
            Text(
                text = product.minStockHumanReadable.ifBlank { "${product.minStock} und" },
                color = textSecondary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
