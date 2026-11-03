package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Controles de paginación para el libro diario de comprobantes emitidos.
 */
@Composable
fun PaginadorLibroDiario(
    paginaActual: Int,
    totalPaginas: Int,
    totalRegistros: Int,
    itemsPorPagina: Int,
    onPaginaAnterior: () -> Unit,
    onPaginaSiguiente: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        val startIdx = (paginaActual - 1) * itemsPorPagina + 1
        val endIdx = minOf(paginaActual * itemsPorPagina, totalRegistros)

        Text(
            text = "Mostrando $startIdx - $endIdx de $totalRegistros comprobantes",
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BotonPastilla(
                texto = "Anterior",
                onClick = onPaginaAnterior,
                icono = Icons.Default.ChevronLeft,
                habilitado = paginaActual > 1,
                modifier = Modifier.heightIn(min = 34.dp)
            )

            Surface(
                color = EstiloApple.fondoPista,
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = "$paginaActual / $totalPaginas",
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                )
            }

            BotonPastilla(
                texto = "Siguiente",
                onClick = onPaginaSiguiente,
                icono = Icons.Default.ChevronRight,
                habilitado = paginaActual < totalPaginas,
                modifier = Modifier.heightIn(min = 34.dp)
            )
        }
    }
}
