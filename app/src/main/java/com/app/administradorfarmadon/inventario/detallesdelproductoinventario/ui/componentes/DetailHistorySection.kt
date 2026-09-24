package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.base_datos.MonedaHelper
import java.util.Locale

/*
@Composable
fun DetailHistorySection(
    movements: List<MovimientoInventario>,
    product: MoldeProductos
) {
    if (movements.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "SIN ACTIVIDAD RECIENTE",
                color = SaaSTextSecondary.copy(alpha = 0.4f),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            movements.take(8).forEach { mov ->
                HistoryRow(mov, product)
            }
        }
    }
}
*/

@Composable
internal fun HistoryRow(mov: MovimientoInventario, p: MoldeProductos) {
    val tipoUpper = mov.tipo.uppercase()
    val esCuarentena = tipoUpper == "BLOQUEO_CUARENTENA_LOTE"
    val esLiberacion = tipoUpper == "DESBLOQUEO_LOTE"
    val esAjustePrecio = tipoUpper == "AJUSTE_PRECIOS_PRESENTACIONES" || tipoUpper == "AJUSTE_PRECIO"
    val esCreacion = tipoUpper == "CREACION_PRODUCTO"
    val esCorreccionVenc = tipoUpper == "CORRECCION_VENCIMIENTO"
    val esEgreso = mov.cantidad < 0 || tipoUpper.startsWith("SALIDA_") || tipoUpper == "VENTA" || tipoUpper == "MERMA_DESCARTE" || tipoUpper == "BAJA_LOTE"
    
    val cantAbs = kotlin.math.abs(mov.cantidad)
    val cantStr = if (kotlin.math.abs(cantAbs - cantAbs.toInt()) < 0.001) cantAbs.toInt().toString() else String.format(Locale.US, "%.2f", cantAbs)
    val empaqueFinal = mov.unidadVisual.ifBlank { p.empaque.ifBlank { "Unidad" } }

    val cantFisicaAbs = kotlin.math.abs(mov.cantidadTotal)
    val cantFisicaStr = if (kotlin.math.abs(cantFisicaAbs - cantFisicaAbs.toInt()) < 0.001) cantFisicaAbs.toInt().toString() else String.format(Locale.US, "%.2f", cantFisicaAbs)
    val hayEquivalenciaFisica = cantFisicaAbs > 0.0 && kotlin.math.abs(cantFisicaAbs - cantAbs) > 0.001 && !esAjustePrecio && !esCreacion && !esCorreccionVenc

    val (delta, color) = when {
        esCuarentena -> "🔒 -$cantStr $empaqueFinal" to FDColors.Warning
        esLiberacion -> "🔓 +$cantStr $empaqueFinal" to FDColors.Primary
        esAjustePrecio -> "🏷️ Cambio Precio" to FDColors.Primary
        esCreacion -> "✨ Alta Catálogo" to FDColors.Primary
        esCorreccionVenc -> "📅 Vencimiento" to FDColors.Warning
        mov.cantidad == 0.0 -> "—" to FDColors.TextSecondary
        esEgreso -> "-$cantStr $empaqueFinal" to FDColors.Error
        else -> "+$cantStr $empaqueFinal" to FDColors.Success
    }
    
    val relativeDate = ProductDetailMapper.formatRelativeDate(mov.fecha)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ProductDetailMapper.formatearTipoMovimiento(mov.tipo).uppercase(),
                color = SaaSTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp
            )
            Text(
                text = if (mov.referencia.isNotBlank()) "${mov.referencia} · ${mov.usuarioNombre}" else "$relativeDate · ${mov.usuarioNombre}",
                color = if (esAjustePrecio) FDColors.Primary else SaaSTextSecondary,
                fontSize = 10.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = delta,
                color = color,
                fontSize = 13.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            if (hayEquivalenciaFisica) {
                val signoFisico = if (esEgreso) "-" else "+"
                val unidadFisica = p.unidadBase.ifBlank { "unid" }
                Text(
                    text = "($signoFisico$cantFisicaStr $unidadFisica)",
                    color = SaaSTextSecondary.copy(alpha = 0.7f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
            if (mov.costoTotal > 0.0) {
                Text(
                    text = if (esAjustePrecio) "P. Venta: ${MonedaHelper.formatearSimple(mov.costoTotal)}" else MonedaHelper.formatearSimple(mov.costoTotal),
                    color = if (esAjustePrecio) FDColors.Primary else SaaSTextSecondary.copy(alpha = 0.6f),
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }
}
