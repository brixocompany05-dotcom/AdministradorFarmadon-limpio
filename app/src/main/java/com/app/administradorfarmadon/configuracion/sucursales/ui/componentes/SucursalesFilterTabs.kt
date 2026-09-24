package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/**
 * Pestañas de filtro por estado para Sedes y Sucursales.
 *
 * Alineadas a la izquierda (Start aligned) con estilo Underline Tab elegante:
 * - Posicionamiento natural desde el borde izquierdo.
 * - Indicador inferior de selección en color de acento.
 */
@Composable
fun SucursalesFilterTabs(
    selectedFilter: String,
    counts: Map<String, Int>,
    onFilterSelected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colores = TokensFarmadon.colores
    val filters = listOf(
        "TODAS" to "Todas las sedes",
        "OPERANDO" to "En operación",
        "MANTENIMIENTO" to "En mantenimiento"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        filters.forEach { (clave, etiqueta) ->
            val isSelected = selectedFilter == clave
            val count = counts[clave] ?: 0

            Column(
                modifier = Modifier
                    .clickable { onFilterSelected(clave) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.Start,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = etiqueta.uppercase(),
                        style = FDType.Label.copy(
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        ),
                        color = if (isSelected) colores.textoPrincipal else colores.textoTerciario
                    )

                    Text(
                        text = "[ $count ]",
                        style = FDType.Label.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isSelected) colores.textoPrincipal else colores.textoTerciario.copy(alpha = 0.5f)
                    )
                }

                // Línea indicadora inferior alineada
                Box(
                    modifier = Modifier
                        .width(if (isSelected) 24.dp else 0.dp)
                        .height(2.5.dp)
                        .clip(CircleShape)
                        .background(colores.textoPrincipal)
                )
            }
        }
    }
}
