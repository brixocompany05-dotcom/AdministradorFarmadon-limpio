package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.BoxWithConstraints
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
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TextoAutoAjustadoApple
import java.util.Locale
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.*

/**
 * ProductRow ENTERPRISE LARGE-SCREEN — Estándar Profesional Apple iPadOS / macOS.
 *
 * Muestra el nombre comercial, presentación y estado operativo con tipografía nítida
 * y sangría perfecta alineada a la cabecera (Cero avatares de fantasía o emojis artificiales).
 * Columnas: PRODUCTO | STOCK ACTUAL | STOCK MÍNIMO | VENCE. La presentación
 * física (envase · contenido · unidad) se lee UNA sola vez: como subtítulo
 * discreto bajo el nombre, sin columna propia que la repita.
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
    val textPrimary = EstiloApple.textoTitulo
    val textSecondary = EstiloApple.textoSecundario
    val horizontalPad = 24.dp

    val (subtitulo, stockTexto, stockColor, textoVence, colorVence, esAlertaVence, etiquetasExtra) = androidx.compose.runtime.remember(product) {
        val etiquetas = buildList {
            if (product.salePrice <= 0.0) add("Sin precio")
            if (product.controlReceta) add("Rx")
            if (product.requiereRefrigeracion) add("2-8°C")
            if (!product.activo) add("Pausado")
        }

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
        val sub = if (product.laboratorio.isNotBlank()) {
            if (subtituloBase.isNotBlank()) "$subtituloBase · ${product.laboratorio.trim()}"
            else product.laboratorio.trim()
        } else subtituloBase

        val tieneStockVendible = product.stockFisico > 0.001
        val tienePorRetirar = product.stockPorRetirar > 0.001
        val tieneIlegible = product.stockFechaIlegible > 0.001
        val enCuarentenaSola = !tieneStockVendible && product.stockBloqueado > 0
        val esStockBajo = InventarioFilterLogic.esStockBajo(product)
        val diasAutonomia = product.diasAutonomia
        val diasEnRiesgo = if (
            tieneStockVendible &&
            product.activo &&
            diasAutonomia != null &&
            diasAutonomia <= RotacionStockHelper.DIAS_AUTONOMIA_ALERTA
        ) {
            diasAutonomia
        } else null

        val (stTxt, stCol) = when {
            tieneStockVendible -> {
                val baseTxt = product.stockHumanReadable.ifBlank { "${product.stock} und" }
                val txt = if (diasEnRiesgo != null) "$baseTxt · ${diasEnRiesgo}d" else baseTxt
                val col = if (esStockBajo || diasEnRiesgo != null) EstiloApple.ambar else EstiloApple.verde
                txt to col
            }
            tieneIlegible -> {
                val cantFmt = if (product.stockFechaIlegible % 1.0 == 0.0) product.stockFechaIlegible.toLong().toString() else String.format(Locale.US, "%.1f", product.stockFechaIlegible)
                "$cantFmt por revisar" to EstiloApple.ambar
            }
            tienePorRetirar -> {
                val cantFmt = if (product.stockPorRetirar % 1.0 == 0.0) product.stockPorRetirar.toLong().toString() else String.format(Locale.US, "%.1f", product.stockPorRetirar)
                "$cantFmt por retirar" to EstiloApple.rojo
            }
            enCuarentenaSola -> "${product.stockBloqueado} en cuarentena" to EstiloApple.ambar
            else -> "Sin stock" to EstiloApple.rojo
        }

        val tienePorRetirarVence = product.tieneMercaderiaPorRetirar()
        val cantPorRetirar = product.cantidadPorRetirar()
        val cantIlegible = product.stockFechaIlegible
        val hayVendibles = product.stockFisico > 0.001 || product.stock > 0

        fun fmtCant(v: Double): String =
            if (v % 1.0 == 0.0) v.toLong().toString() else String.format(Locale.US, "%.1f", v)

        val (txtV, colV, esAlV) = when {
            tienePorRetirarVence && tieneIlegible -> {
                val totalNoVendible = cantPorRetirar + cantIlegible
                Triple("${fmtCant(totalNoVendible)} no vendibles", FDColors.Error, true)
            }
            tienePorRetirarVence && !tieneIlegible -> {
                val cantStr = fmtCant(cantPorRetirar)
                val txt = if (hayVendibles) "$cantStr por retirar" else "$cantStr por retirar · 0 vendibles"
                Triple(txt, FDColors.Error, true)
            }
            !tienePorRetirarVence && tieneIlegible -> {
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

        Tuple7(sub, stTxt, stCol, txtV, colV, esAlV, etiquetas)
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
            }
            .clickable { onProductClick(product) }
            .padding(horizontal = horizontalPad, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Nombre del Producto y presentación/concentración (Tipografía limpia, sin insignias)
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
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                // Alertas operativas con dueño visual: el color vive solo en
                // el punto; el texto queda neutro y legible (sin precio = ámbar).
                etiquetasExtra.forEach { etiqueta ->
                    val colorPunto = when (etiqueta) {
                        "Sin precio" -> EstiloApple.ambar
                        "Rx" -> EstiloApple.acento
                        "Pausado" -> EstiloApple.rojo
                        else -> textSecondary
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colorPunto)
                        )
                        Text(
                            text = etiqueta,
                            color = textSecondary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (subtitulo.isNotBlank()) {
                Text(
                    text = subtitulo,
                    color = textSecondary.copy(alpha = 0.85f),
                    fontSize = 11.5.sp,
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
                    color = textPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Col 2b: Precio de venta vigente (el que decide la reposición)
        if (cols.mostrarPrecio) {
            Box(modifier = Modifier.width(cols.precio), contentAlignment = Alignment.Center) {
                Text(
                    text = if (product.salePrice > 0.0) {
                        "${MonedaHelper.simboloMoneda()} ${String.format(Locale.US, "%.2f", product.salePrice)}"
                    } else {
                        "—"
                    },
                    color = if (product.salePrice > 0.0) textPrimary else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    style = EstiloApple.cuerpo.copy(fontFeatureSettings = "tnum"),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Col 3: Stock
        Box(modifier = Modifier.width(cols.stock), contentAlignment = Alignment.Center) {
            val tieneStockVendible = product.stockFisico > 0.001
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(stockColor))
                Text(
                    text = stockTexto,
                    color = if (tieneStockVendible) textPrimary else textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Col 5: Mínimo (centrado en su columna, como el resto de valores)
        if (cols.mostrarMinimo) {
            Box(
                modifier = Modifier.width(cols.min),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    // Sin mínimo definido se lee «—»: «0 Frascos» no dice nada.
                    text = if (product.minStock <= 0) "—" else product.minStockHumanReadable.ifBlank { "${product.minStock} und" },
                    color = textSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Col 6: Vence (opcional)
        if (cols.mostrarVence) {
            Box(modifier = Modifier.width(cols.vence), contentAlignment = Alignment.Center) {
                if (esAlertaVence) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(colorVence)
                        )
                        Text(
                            text = textoVence,
                            color = textPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
}

private data class Tuple7<A, B, C, D, E, F, G>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D,
    val fifth: E,
    val sixth: F,
    val seventh: G
)
