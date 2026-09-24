package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario

/**
 * Ventana ejecutiva de Mantenimiento del Catálogo en Tablet Enterprise SaaS.
 * Muestra herramientas avanzadas para organizar categorías y verificar la
 * integridad de los productos.
 */
@Composable
fun DialogoMantenimientoCatalogo(
    onDismiss: () -> Unit,
    onAbrirCategorias: () -> Unit,
    onAbrirIdentidad: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 520.dp, max = 580.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // ── 1. CABECERA EJECUTIVA ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = FDColors.Primary.copy(alpha = 0.12f),
                            border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.25f)),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Build,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "MANTENIMIENTO DEL CATÁLOGO",
                                style = FDType.Heading2.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Herramientas de organización y diagnóstico para tu inventario",
                                style = FDType.Caption.copy(
                                    fontSize = 12.sp,
                                    lineHeight = 15.sp
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(36.dp)
                            .padding(2.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FDColors.Surface,
                            border = BorderStroke(0.5.dp, FDColors.Border),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Cerrar",
                                    tint = FDColors.TextSecondary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.6f), thickness = 0.5.dp)

                // ── 2. OPCIONES DE MANTENIMIENTO ──
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Opción 1: Gestión de Categorías
                    Surface(
                        onClick = onAbrirCategorias,
                        shape = RoundedCornerShape(14.dp),
                        color = FDColors.Surface,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FDColors.Primary.copy(alpha = 0.12f),
                                border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.25f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.Category,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Gestión de Categorías",
                                        style = FDType.Body.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "Organizar, renombrar y fusionar categorías de la farmacia",
                                    style = FDType.Caption.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    // Opción 2: Verificación del Catálogo
                    Surface(
                        onClick = onAbrirIdentidad,
                        shape = RoundedCornerShape(14.dp),
                        color = FDColors.Surface,
                        border = BorderStroke(1.dp, FDColors.Border),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = FDColors.Primary.copy(alpha = 0.12f),
                                border = BorderStroke(0.5.dp, FDColors.Primary.copy(alpha = 0.25f)),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Outlined.VerifiedUser,
                                        contentDescription = null,
                                        tint = FDColors.Primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Verificación de Productos",
                                        style = FDType.Body.copy(
                                            fontSize = 14.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = FDColors.TextPrimary
                                    )
                                }
                                Text(
                                    text = "Comprobar integridad de fichas y detectar productos duplicados",
                                    style = FDType.Caption.copy(
                                        fontSize = 12.sp,
                                        lineHeight = 15.sp
                                    ),
                                    color = FDColors.TextSecondary
                                )
                            }

                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = null,
                                tint = FDColors.TextTertiary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // ── 3. BANNER INFORMATIVO ──
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = FDColors.Surface,
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = FDColors.TextTertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Estas herramientas mantienen organizada la base de datos sin modificar existencias ni ventas.",
                            style = FDType.Caption.copy(
                                fontSize = 11.5.sp,
                                lineHeight = 15.sp
                            ),
                            color = FDColors.TextSecondary
                        )
                    }
                }

                // ── 4. PIE DE DIÁLOGO ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FDBotonSecundario(
                        texto = "CERRAR",
                        onClick = onDismiss,
                        modifier = Modifier.widthIn(min = 130.dp)
                    )
                }
            }
        }
    }
}
