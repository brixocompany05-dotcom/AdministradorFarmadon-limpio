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
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioFilterLogic
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.cantidadSugeridaCompra
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.diasAutonomia
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.tieneMercaderiaPorRetirar
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.cantidadPorRetirar
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import java.util.Locale
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.*

/**
 * ProductRow ENTERPRISE LARGE-SCREEN — Estándar Profesional Apple iPadOS / macOS.
 *
 * Muestra el nombre comercial, presentación y estado operativo con tipografía nítida
 * y sangría perfecta alineada a la cabecera (Cero avatares de fantasía o emojis artificiales).
 * Columnas: NOMBRE | CÓDIGO | EMPAQUE | STOCK ACTUAL | STOCK MÍNIMO | VENCE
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
            .heightIn(min = 54.dp)
            .background(
                if (isSelected) EstiloApple.acento.copy(alpha = 0.10f) else Color.Transparent
            )
            .drawBehind {
                if (isSelected) {
                    val strokeWidth = 3.dp.toPx()
                    drawLine(
                        color = EstiloApple.acento,
                        start = Offset(2.dp.toPx(), 6.dp.toPx()),
                        end = Offset(2.dp.toPx(), size.height - 6.dp.toPx()),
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
            .padding(horizontal = horizontalPad, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Nombre del Producto y presentación/concentración (Tipografía limpia)
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = product.name,
                    color = if (!product.activo) textSecondary else textPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (product.salePrice <= 0.0) {
                    // Pendiente comercial: el producto existe, pero la caja no
                    // lo puede vender hasta que tenga precio de venta.
                    InsigniaCapsula(
                        texto = "Sin precio",
                        color = FDColors.Warning
                    )
                }
                if (product.controlReceta) {
                    InsigniaCapsula(
                        texto = "Rx",
                        color = FDColors.TextSecondary
                    )
                }
                if (product.requiereRefrigeracion) {
                    InsigniaCapsula(
                        texto = "❄️ 2°-8°C",
                        color = Color(0xFF0284C7)
                    )
                }
                if (!product.activo) {
                    InsigniaCapsula(
                        texto = "Pausado",
                        color = FDColors.TextTertiary
                    )
                }
            }

            // Subtítulo limpio: presentación, concentración y laboratorio.
            val subtituloBase = when {
                product.presentation.isNotBlank() && product.concentration.isNotBlank() -> {
                    if (product.presentation.contains(product.concentration, ignoreCase = true)) {
                        product.presentation
                    } else {
                        "${product.presentation} · ${product.concentration}"
                    }
                }
                product.presentation.isNotBlank() -> product.presentation
                product.concentration.isNotBlank() -> product.concentration
                product.category.isNotBlank() -> product.category
                else -> ""
            }
            val subtitulo = listOf(subtituloBase, product.laboratorio.trim())
                .filter { it.isNotBlank() }
                .joinToString(" · ")
            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    color = textSecondary.copy(alpha = 0.85f),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Col 2: Código
        if (cols.mostrarCodigo) {
            Box(modifier = Modifier.width(cols.codigo), contentAlignment = Alignment.Center) {
                Text(
                    text = product.code.ifBlank { "—" },
                    color = textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Col 3: Empaque / Presentación
        if (cols.mostrarEmpaque) {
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
        }

        // Col 4: Stock (con la inteligencia de rotación: días de autonomía y compra sugerida)
        Box(modifier = Modifier.width(cols.stock), contentAlignment = Alignment.Center) {
            val tieneStockVendible = product.stockFisico > 0.001
            val tienePorRetirar = product.stockPorRetirar > 0.001
            val tieneIlegible = product.stockFechaIlegible > 0.001
            val enCuarentenaSola = !tieneStockVendible && product.stockBloqueado > 0
            val colorCuarentena = Color(0xFFA78BFA)
            val esStockBajo = InventarioFilterLogic.esStockBajo(product)
            val sugeridoCompra = product.cantidadSugeridaCompra
            val diasAutonomia = product.diasAutonomia
            val diasEnRiesgo = if (
                product.activo && diasAutonomia != null &&
                diasAutonomia <= RotacionStockHelper.DIAS_AUTONOMIA_ALERTA
            ) {
                diasAutonomia
            } else {
                null
            }

            val (stockTexto, stockColor, esAlertaPill) = when {
                tieneStockVendible -> {
                    val txt = product.stockHumanReadable.ifBlank { "${product.stock} und" }
                    val col = if (esStockBajo) FDColors.Warning else textPrimary
                    Triple(txt, col, esStockBajo)
                }
                tieneIlegible -> {
                    val cantFmt = if (product.stockFechaIlegible % 1.0 == 0.0) product.stockFechaIlegible.toLong().toString() else String.format(Locale.US, "%.1f", product.stockFechaIlegible)
                    Triple("$cantFmt por revisar", FDColors.Warning, true)
                }
                tienePorRetirar -> {
                    val cantFmt = if (product.stockPorRetirar % 1.0 == 0.0) product.stockPorRetirar.toLong().toString() else String.format(Locale.US, "%.1f", product.stockPorRetirar)
                    Triple("$cantFmt por retirar", FDColors.Error, true)
                }
                enCuarentenaSola -> {
                    Triple("${product.stockBloqueado} en cuarentena", colorCuarentena, true)
                }
                else -> Triple("Sin stock", FDColors.Error, true)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (esAlertaPill) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(stockColor.copy(alpha = 0.12f))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(Modifier.size(5.dp).clip(CircleShape).background(stockColor))
                        Text(
                            text = stockTexto,
                            color = stockColor,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp
                        )
                    }
                } else {
                    Text(
                        text = stockTexto,
                        color = stockColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp
                    )
                }

                if (diasEnRiesgo != null) {
                    Text(
                        text = if (sugeridoCompra != null) {
                            "~$diasEnRiesgo días · pedir $sugeridoCompra"
                        } else {
                            "~$diasEnRiesgo días"
                        },
                        color = if (diasEnRiesgo <= 2) FDColors.Error else FDColors.Warning,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 9.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Col 5: Mínimo
        if (cols.mostrarMinimo) {
            Box(modifier = Modifier.width(cols.min), contentAlignment = Alignment.Center) {
                Text(
                    text = product.minStockHumanReadable.ifBlank { "${product.minStock} und" },
                    color = textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Col 6: Vence
        Box(modifier = Modifier.width(cols.vence), contentAlignment = Alignment.Center) {
            val tienePorRetirar = product.tieneMercaderiaPorRetirar()
            val cantPorRetirar = product.cantidadPorRetirar()
            val tieneIlegible = product.stockFechaIlegible > 0.001
            val cantIlegible = product.stockFechaIlegible
            val hayVendibles = product.stockFisico > 0.001 || product.stock > 0

            fun fmtCant(v: Double): String =
                if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

            val (textoVence, colorVence, esAlertaVence) = when {
                tienePorRetirar && tieneIlegible -> {
                    val totalNoVendible = cantPorRetirar + cantIlegible
                    Triple("⚠ ${fmtCant(totalNoVendible)} no vendibles", FDColors.Error, true)
                }
                tienePorRetirar && !tieneIlegible -> {
                    val cantStr = fmtCant(cantPorRetirar)
                    val txt = if (hayVendibles) {
                        "⚠ $cantStr por retirar"
                    } else {
                        "⚠ $cantStr por retirar · 0 vendibles"
                    }
                    Triple(txt, FDColors.Error, true)
                }
                !tienePorRetirar && tieneIlegible -> {
                    val cantStr = fmtCant(cantIlegible)
                    Triple("Fecha por revisar · $cantStr", textSecondary, false)
                }
                product.expiryDate.isNotBlank() && product.expiryDate != "—" -> {
                    val color = if (product.status == "Por vencer") FDColors.Warning else textSecondary
                    val isAlerta = product.status == "Por vencer"
                    Triple(product.expiryDate, color, isAlerta)
                }
                else -> Triple("—", textSecondary, false)
            }

            if (esAlertaVence) {
                Text(
                    text = textoVence,
                    color = colorVence,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(colorVence.copy(alpha = 0.12f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                )
            } else {
                Text(
                    text = textoVence,
                    color = colorVence,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
