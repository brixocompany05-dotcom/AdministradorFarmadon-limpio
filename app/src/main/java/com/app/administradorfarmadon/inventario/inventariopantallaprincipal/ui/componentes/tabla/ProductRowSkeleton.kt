package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.ShimmerBlock

@Composable
fun ProductRowSkeleton(cols: InventoryColumns) {
    val horizontalPad = 32.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .drawBehind {
                val lineY = size.height - 0.5.dp.toPx()
                drawLine(
                    color = FDColors.Border,
                    start = Offset(horizontalPad.toPx(), lineY),
                    end = Offset(size.width - horizontalPad.toPx(), lineY),
                    strokeWidth = 0.5.dp.toPx()
                )
            }
            .padding(horizontal = horizontalPad, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Nombre
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ShimmerBlock(modifier = Modifier.width(160.dp).height(12.dp))
        }

        // Col 2: Contenido (Centrado)
        Box(modifier = Modifier.width(cols.content), contentAlignment = Alignment.Center) {
            ShimmerBlock(modifier = Modifier.width(80.dp).height(12.dp))
        }

        // Col 3: Stock Actual (Centrado)
        Box(modifier = Modifier.width(cols.stock), contentAlignment = Alignment.Center) {
            ShimmerBlock(modifier = Modifier.width(40.dp).height(12.dp))
        }

        // Col 4: Stock Mínimo (Centrado)
        Box(modifier = Modifier.width(cols.min), contentAlignment = Alignment.Center) {
            ShimmerBlock(modifier = Modifier.width(30.dp).height(10.dp))
        }
    }
}
