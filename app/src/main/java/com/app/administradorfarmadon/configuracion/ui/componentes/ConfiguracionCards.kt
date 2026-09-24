package com.app.administradorfarmadon.configuracion.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.*
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium

/**
 * Contenedor para grupos de configuración (SaaS Enterprise Tablet/Web).
 */
@Composable
fun ConfigGroupCard(
    tituloGrupo: String,
    items: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = tituloGrupo.uppercase(),
            style = FDType.Label.copy(
                letterSpacing = 1.2.sp,
                fontFamily = InterPremium,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
            ),
            color = FDColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 2.dp)
        )

        Surface(
            color = FDColors.Surface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth()
            ) {
                items()
            }
        }
    }
}

/**
 * Fila interactiva para cada opción de configuración con tamaños estándar para tablet/web.
 */
@Composable
fun ConfigOptionRow(
    icono: ImageVector,
    titulo: String,
    descripcion: String = "",
    habilitado: Boolean,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = { if (habilitado) onClick() },
        color = Color.Transparent,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Icono en contenedor redondeado estándar (42dp x 42dp)
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (habilitado) FDColors.Primary.copy(alpha = 0.10f)
                        else FDColors.Border.copy(alpha = 0.35f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = if (habilitado) FDColors.Primary else FDColors.TextDisabled,
                    modifier = Modifier.size(22.dp)
                )
            }

            // Título con tamaños tipográficos estándar (15.5sp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = titulo,
                        style = FDType.Heading3.copy(
                            fontFamily = InterPremium,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = if (habilitado) FDColors.TextPrimary else FDColors.TextDisabled
                    )

                    if (!badgeText.isNullOrBlank()) {
                        Surface(
                            color = if (habilitado) FDColors.Primary.copy(alpha = 0.08f) else FDColors.Border.copy(alpha = 0.5f),
                            shape = FDShapes.Full,
                            border = BorderStroke(
                                1.dp,
                                if (habilitado) FDColors.Primary.copy(alpha = 0.25f) else FDColors.Border
                            )
                        ) {
                            Text(
                                text = badgeText.uppercase(),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                style = FDType.Caption.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (habilitado) FDColors.Primary else FDColors.TextDisabled,
                                    fontFamily = InterPremium
                                )
                            )
                        }
                    }
                }

                if (descripcion.isNotBlank()) {
                    Text(
                        text = descripcion,
                        style = FDType.Caption.copy(
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        ),
                        color = FDColors.TextSecondary
                    )
                }
            }

            // Flecha indicadora
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = if (habilitado) FDColors.TextSecondary.copy(alpha = 0.7f) else FDColors.TextDisabled,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Badge de estado del usuario o sede.
 */
@Composable
fun StatusTag(label: String, icono: ImageVector, color: Color) {
    Surface(
        color = color.copy(alpha = 0.08f),
        shape = FDShapes.Full,
        border = BorderStroke(1.dp, color.copy(alpha = 0.2f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = FDType.Caption.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = color,
                    fontFamily = InterPremium
                )
            )
        }
    }
}
