package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.tabla

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.ShimmerBlock

/**
 * Fila esqueleto ligera alineada al píxel con [ProductRow] para evitar saltos o estiramientos
 * visuales mientras llega la primera página del servidor.
 */
@Composable
fun ProductRowSkeleton(cols: InventoryColumns, @Suppress("UNUSED_PARAMETER") s: MedidaAdaptativa? = null) {
    val horizontalPad = 24.dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = horizontalPad, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Col 1: Nombre + subtítulo (misma altura que ProductRow)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            ShimmerBlock(modifier = Modifier.width(170.dp).height(13.dp), shape = RoundedCornerShape(6.dp))
            ShimmerBlock(modifier = Modifier.width(110.dp).height(10.dp), shape = RoundedCornerShape(5.dp))
        }

        if (cols.mostrarCodigo) {
            Box(modifier = Modifier.width(cols.codigo), contentAlignment = Alignment.Center) {
                ShimmerBlock(modifier = Modifier.width(56.dp).height(11.dp))
            }
        }

        Box(modifier = Modifier.width(cols.stock), contentAlignment = Alignment.Center) {
            ShimmerBlock(modifier = Modifier.width(58.dp).height(12.dp))
        }

        if (cols.mostrarMinimo) {
            Box(modifier = Modifier.width(cols.min), contentAlignment = Alignment.CenterEnd) {
                ShimmerBlock(modifier = Modifier.width(44.dp).height(11.dp))
            }
        }

        if (cols.mostrarVence) {
            Box(modifier = Modifier.width(cols.vence), contentAlignment = Alignment.Center) {
                ShimmerBlock(modifier = Modifier.width(52.dp).height(11.dp))
            }
        }
    }
}
