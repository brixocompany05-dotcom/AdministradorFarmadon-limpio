package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Barra inferior con totales contables de la vista de rentabilidad:
 * ventas netas totales, costo total, utilidad neta y margen ponderado.
 */
@Composable
fun TotalesMargenProductos(
    productos: List<MargenProductoItem>,
    sim: String,
    modifier: Modifier = Modifier
) {
    val totalVentasFiltradas = productos.sumOf { it.ventasNetas }
    val totalCostoFiltrado = productos.sumOf { it.costoNeto }
    val totalUtilidadFiltrada = productos.sumOf { it.utilidad }
    val margenPonderadoFiltrado = if (totalVentasFiltradas > 0.0) (totalUtilidadFiltrada / totalVentasFiltradas) * 100.0 else 0.0

    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(EstiloApple.radioCampo),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Totales de esta vista (${productos.size} ítems)",
                style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp),
                modifier = Modifier.weight(3.3f)
            )
            Text(
                text = "${sim} %.2f".format(Locale.US, totalVentasFiltradas),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                color = FDColors.TextPrimary,
                modifier = Modifier.weight(1.1f)
            )
            Text(
                text = "${sim} %.2f".format(Locale.US, totalCostoFiltrado),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                color = FDColors.TextSecondary,
                modifier = Modifier.weight(1.1f)
            )
            Text(
                text = (if (totalUtilidadFiltrada >= 0.0) "+${sim} %.2f" else "${sim} %.2f").format(Locale.US, totalUtilidadFiltrada),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                color = if (totalUtilidadFiltrada >= 0.0) EstiloApple.verde else EstiloApple.rojo,
                modifier = Modifier.weight(1.1f)
            )
            Text(
                text = "%.1f%%".format(Locale.US, margenPonderadoFiltrado),
                style = EstiloApple.cuerpo.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.End
                ),
                color = if (margenPonderadoFiltrado >= 20.0) EstiloApple.verde else EstiloApple.ambar,
                modifier = Modifier.weight(0.9f)
            )
        }
    }
}
