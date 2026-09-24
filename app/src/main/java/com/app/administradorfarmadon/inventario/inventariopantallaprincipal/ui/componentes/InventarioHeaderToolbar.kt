package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui.componentes.comunes.SaaSBackground

/**
 * Barra superior de Inventario — Buscador con Ancho Fijo Estándar Tablet/PC (380.dp).
 * Herramientas secundarias (Filtros, Alertas, Mantenimiento) reunidas dentro de un solo bloque estético.
 * Sigue la regla R6: UI modular con responsabilidad clara y limitada.
 */
@Composable
fun InventarioHeaderToolbar(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    focusRequester: FocusRequester,
    onSearchSubmit: () -> Unit,
    activeFiltersCount: Int,
    onOpenFilters: () -> Unit,
    hayAlertasActivas: Boolean,
    hayCriticas: Boolean = false,
    onOpenAlerts: () -> Unit,
    onNavigateToCrearProducto: () -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier,
    puedeMantenimiento: Boolean = false,
    onOpenMantenimiento: () -> Unit = {}
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(SaaSBackground)
            .drawBehind {
                val lineY = size.height - s.separatorH.toPx()
                drawLine(
                    color = FDColors.Border,
                    start = Offset(0f, lineY),
                    end = Offset(size.width, lineY),
                    strokeWidth = s.separatorH.toPx()
                )
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = s.padScreenH, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(s.xs)
        ) {
            val interactionSource = remember { MutableInteractionSource() }
            val isFocused by interactionSource.collectIsFocusedAsState()

            // 1. Buscador con ancho fijo estándar Tablet/PC (380.dp)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(s.inputMinH)
                    .clip(RoundedCornerShape(s.radiusInput))
                    .background(FDColors.InputBackground)
                    .border(
                        width = if (isFocused) s.borderWidth * 1.4f else s.borderWidth,
                        color = if (isFocused) FDColors.Primary else FDColors.InputBorder,
                        shape = RoundedCornerShape(s.radiusInput)
                    )
                    .padding(horizontal = s.padCard),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(s.xs)
                ) {
                    Icon(
                        Icons.Default.Search, null,
                        tint = if (isFocused) FDColors.Primary else FDColors.TextTertiary,
                        modifier = Modifier.size(s.iconSmall)
                    )
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        interactionSource = interactionSource,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSearchSubmit() }),
                        textStyle = FDType.Body.copy(
                            color = FDColors.TextPrimary,
                            fontSize = s.textBody.value.sp,
                            letterSpacing = 0.1.sp
                        ),
                        cursorBrush = SolidColor(FDColors.Primary),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        singleLine = true,
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) {
                                Text(
                                    "Buscar por nombre, código o lote…",
                                    style = FDType.Body.copy(
                                        color = FDColors.InputPlaceholder,
                                        fontSize = s.textBody.value.sp * 0.92f
                                    ),
                                    maxLines = 1
                                )
                            }
                            inner()
                        }
                    )
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            Icons.Default.Close, null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier
                                .size(16.dp)
                                .clickable { onSearchQueryChange("") }
                        )
                    }
                }
            }

            // 2, 3, 4. Bloque Unificado de Herramientas (Filtros + Alertas + Mantenimiento)
            Surface(
                shape = RoundedCornerShape(s.radiusButton),
                color = FDColors.InputBackground,
                border = BorderStroke(s.borderWidth * 0.8f, FDColors.InputBorder)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(s.inputMinH)
                ) {
                    // Elemento 1: Filtros
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable { onOpenFilters() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.FilterList,
                                contentDescription = "Filtros",
                                tint = if (activeFiltersCount > 0) FDColors.Primary else FDColors.TextPrimary,
                                modifier = Modifier.size(s.iconSmall)
                            )
                            Text(
                                if (activeFiltersCount > 0) "Filtros ($activeFiltersCount)" else "Filtros",
                                color = if (activeFiltersCount > 0) FDColors.Primary else FDColors.TextPrimary,
                                fontSize = s.textLabel.value.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }

                    // Divisor 1
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .fillMaxHeight(0.5f)
                            .background(FDColors.Border.copy(alpha = 0.6f))
                    )

                    // Elemento 2: Auditoría / Estado del Catálogo (Shield)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .clickable { onOpenAlerts() }
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Shield,
                            contentDescription = "Estado del catálogo",
                            tint = FDColors.TextSecondary,
                            modifier = Modifier.size(s.iconSmall)
                        )
                    }

                    // Elemento 3: Mantenimiento (si aplica)
                    if (puedeMantenimiento) {
                        // Divisor 2
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .fillMaxHeight(0.5f)
                                .background(FDColors.Border.copy(alpha = 0.6f))
                        )

                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .clickable { onOpenMantenimiento() }
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.MoreVert,
                                contentDescription = "Mantenimiento del catálogo",
                                tint = FDColors.TextSecondary,
                                modifier = Modifier.size(s.iconSmall)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // 5. Botón Primario: Nuevo Producto (al extremo derecho)
            Button(
                onClick = onNavigateToCrearProducto,
                colors = ButtonDefaults.buttonColors(
                    containerColor = FDColors.Primary,
                    contentColor = FDColors.PrimaryText
                ),
                shape = RoundedCornerShape(s.radiusButton),
                modifier = Modifier.height(s.inputMinH),
                contentPadding = PaddingValues(horizontal = s.padCard)
            ) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(s.iconTiny))
                Spacer(Modifier.width(s.xs * 0.7f))
                Text(
                    "NUEVO",
                    style = FDType.Label.copy(
                        color = FDColors.PrimaryText,
                        fontSize = s.textLabel.value.sp,
                        fontWeight = FontWeight.Black
                    )
                )
            }
        }
    }
}
