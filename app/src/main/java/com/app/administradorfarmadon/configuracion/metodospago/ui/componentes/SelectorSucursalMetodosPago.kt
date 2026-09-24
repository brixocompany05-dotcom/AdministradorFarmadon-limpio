package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.datos.SucursalCatalogo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Selector desplegable de sede para el módulo de Métodos de Pago.
 */
@Composable
fun SelectorSucursal(
    sucursales: List<SucursalCatalogo>,
    sucursalConfiguradaId: String?,
    onSeleccionar: (String) -> Unit
) {
    if (sucursales.size <= 1) return

    var abierto by remember { mutableStateOf(false) }
    val nombreActual = sucursales.firstOrNull { it.id == sucursalConfiguradaId }?.nombre
        ?: SessionManager.sucursalNombre.ifBlank { "Sede" }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FDSpacing.xs)
    ) {
        Text(
            text = "Sede:",
            style = FDType.Caption,
            color = FDColors.TextSecondary
        )

        Box {
            Surface(
                onClick = { abierto = true },
                color = FDColors.Surface,
                shape = FDShapes.Medium,
                border = BorderStroke(1.dp, FDColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Default.Storefront,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        nombreActual,
                        style = FDType.Label.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = null,
                        tint = FDColors.TextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            DropdownMenu(
                expanded = abierto,
                onDismissRequest = { abierto = false },
                containerColor = FDColors.Surface,
                shape = FDShapes.Medium,
                modifier = Modifier.widthIn(min = 220.dp)
            ) {
                Text(
                    text = "Seleccionar sede a configurar:",
                    modifier = Modifier.padding(horizontal = FDSpacing.md, vertical = FDSpacing.xs),
                    style = FDType.Caption,
                    color = FDColors.TextSecondary
                )
                sucursales.forEach { sucursal ->
                    val seleccionada = sucursal.id == sucursalConfiguradaId
                    DropdownMenuItem(
                        text = {
                            Text(
                                sucursal.nombre,
                                style = FDType.Body.copy(
                                    fontWeight = if (seleccionada) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.sp
                                ),
                                color = if (seleccionada) FDColors.Primary else FDColors.TextPrimary
                            )
                        },
                        leadingIcon = {
                            Icon(
                                if (seleccionada) Icons.Default.Check else Icons.Default.Storefront,
                                contentDescription = null,
                                tint = if (seleccionada) FDColors.Primary else FDColors.TextSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        onClick = {
                            onSeleccionar(sucursal.id)
                            abierto = false
                        }
                    )
                }
            }
        }
    }
}
