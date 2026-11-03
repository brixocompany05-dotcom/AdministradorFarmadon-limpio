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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonSecundario

/**
 * Ventana ejecutiva del Catálogo Maestro en Tablet Enterprise SaaS.
 *
 * Proporciona un centro de mando limpio para dos herramientas administrativas clave:
 * 1. Organización de Categorías: Clasificación, renombres y fusiones limpias.
 * 2. Salud y Diagnóstico de Fichas: Auditoría de duplicados e índices en la nube.
 *
 * Sigue la filosofía Apple HIG: diseño claro, cards amplias, etiquetas informativas,
 * contraste AMOLED y lenguaje humano que no confunde al farmacéutico.
 */
@Composable
fun DialogoMantenimientoCatalogo(
    onDismiss: () -> Unit,
    onAbrirCategorias: () -> Unit,
    onAbrirIdentidad: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = FDColors.SurfaceElevated,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier
                .widthIn(min = 620.dp, max = 700.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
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
                            shape = RoundedCornerShape(14.dp),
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

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Catálogo de productos",
                                style = FDType.Heading2.copy(
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Herramientas de organización, clasificación y salud de fichas",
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
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Opción 1: Organización de Categorías
                    TarjetaOpcionCatalogo(
                        icono = Icons.Outlined.Category,
                        iconoTint = FDColors.Primary,
                        etiquetaPill = "Familias y categorías",
                        titulo = "Organización de categorías",
                        descripcion = "Renombra o fusiona categorías duplicadas (ej: unificar 'Antibiotico' con 'Antibióticos'). Reclasifica todos tus productos en todas las sucursales sin tocar existencias.",
                        textoAccion = "Administrar",
                        onClick = onAbrirCategorias
                    )

                    // Opción 2: Salud y Diagnóstico de Fichas
                    TarjetaOpcionCatalogo(
                        icono = Icons.Outlined.VerifiedUser,
                        iconoTint = FDColors.Success,
                        etiquetaPill = "Auditoría e integridad",
                        titulo = "Salud y diagnóstico de fichas",
                        descripcion = "Comprueba que cada producto tenga su código e índice de búsqueda íntegro en la nube. Detecta productos duplicados o fichas con problemas y las sincroniza con seguridad.",
                        textoAccion = "Diagnosticar",
                        onClick = onAbrirIdentidad
                    )
                }

                // ── 3. BANNER DE GARANTÍA Y SEGURIDAD ──
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = FDColors.Surface,
                    border = BorderStroke(0.5.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = FDColors.Primary.copy(alpha = 0.1f),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "100% seguro para tu operación diaria",
                                style = FDType.Caption.copy(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = FDColors.TextPrimary
                            )
                            Text(
                                text = "Ninguna de estas herramientas altera las cantidades de existencias, precios de venta ni movimientos de caja.",
                                style = FDType.Caption.copy(
                                    fontSize = 11.sp,
                                    lineHeight = 14.sp
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }
                }

                // ── 4. PIE DE DIÁLOGO ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    FDBotonSecundario(
                        texto = "Cerrar",
                        onClick = onDismiss,
                        modifier = Modifier.widthIn(min = 130.dp)
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta interactiva estilo Apple HIG para las herramientas maestras del catálogo.
 */
@Composable
private fun TarjetaOpcionCatalogo(
    icono: ImageVector,
    iconoTint: androidx.compose.ui.graphics.Color,
    etiquetaPill: String,
    titulo: String,
    descripcion: String,
    textoAccion: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = FDColors.Surface,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = iconoTint.copy(alpha = 0.12f),
                border = BorderStroke(0.5.dp, iconoTint.copy(alpha = 0.25f)),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icono,
                        contentDescription = null,
                        tint = iconoTint,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = iconoTint.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = etiquetaPill,
                            style = FDType.Caption.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = iconoTint,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                Text(
                    text = titulo,
                    style = FDType.Body.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = FDColors.TextPrimary
                )

                Text(
                    text = descripcion,
                    style = FDType.Caption.copy(
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    ),
                    color = FDColors.TextSecondary
                )
            }

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = FDColors.SurfaceElevated,
                border = BorderStroke(0.5.dp, FDColors.Border)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = textoAccion,
                        style = FDType.Caption.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = FDColors.Primary
                    )
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = FDColors.Primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
