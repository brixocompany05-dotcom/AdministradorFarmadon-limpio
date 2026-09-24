package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.InventarioSortColumn
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground

/**
 * Encabezado de la tabla de inventario: NOMBRE | CONTENIDO | STOCK ACTUAL | STOCK MÍNIMO
 * Con sangría horizontal interna para alineación limpia con el contenido.
 * Sigue la regla R6: UI modular con responsabilidad única.
 */
@Composable
fun InventarioTableHeader(
    cols: InventoryColumns,
    s: MedidaAdaptativa,
    onToggleSort: (InventarioSortColumn) -> Unit,
    modifier: Modifier = Modifier
) {
    val horizontalPad = s.padScreenH + 16.dp

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SaaSBackground)
                .padding(horizontal = horizontalPad, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onToggleSort(InventarioSortColumn.PRODUCTO) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    "Nombre",
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
                Icon(
                    Icons.Default.UnfoldMore,
                    contentDescription = "Ordenar por nombre",
                    tint = FDColors.TextSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(14.dp)
                )
            }
            Box(
                modifier = Modifier.width(110.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Código",
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
            Box(
                modifier = Modifier.width(cols.content),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Empaque",
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
            Box(
                modifier = Modifier.width(cols.stock),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Stock",
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
            Box(
                modifier = Modifier.width(cols.min),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Mínimo",
                    color = FDColors.TextSecondary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPad)
                .height(s.separatorH)
                .background(FDColors.Border.copy(alpha = 0.6f))
        )
    }
}
