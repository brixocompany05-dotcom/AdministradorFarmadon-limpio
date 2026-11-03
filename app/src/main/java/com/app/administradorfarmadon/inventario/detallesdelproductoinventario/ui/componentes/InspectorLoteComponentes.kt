package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Modo de visualización del inspector lateral derecho.
 */
internal enum class ModoInspectorLote {
    FICHA,
    HISTORIAL,
    GESTION
}

/**
 * Selector segmentado AMOLED para alternar entre la Ficha Técnica,
 * el Historial exclusivo y la Gestión operativa del lote sin salir de la pantalla.
 */
@Composable
internal fun SelectorModoInspector(
    modoActual: ModoInspectorLote,
    totalMovimientos: Int,
    onSeleccionarModo: (ModoInspectorLote) -> Unit
) {
    Surface(
        color = EstiloApple.fondoPista,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
        ) {
        Row(
        modifier = Modifier
        .fillMaxWidth()
        .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val esFicha = modoActual == ModoInspectorLote.FICHA
            Surface(
                color = if (esFicha) EstiloApple.fondoTarjeta else Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSeleccionarModo(ModoInspectorLote.FICHA) }
                    .bounceClick()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Inventory2,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (esFicha) EstiloApple.acento else FDColors.TextSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Ficha",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = if (esFicha) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (esFicha) FDColors.TextPrimary else FDColors.TextSecondary
                    )
                }
            }

            val esHistorial = modoActual == ModoInspectorLote.HISTORIAL
            Surface(
                color = if (esHistorial) EstiloApple.fondoTarjeta else Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .weight(1.15f)
                    .clickable { onSeleccionarModo(ModoInspectorLote.HISTORIAL) }
                    .bounceClick()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (esHistorial) EstiloApple.acento else FDColors.TextSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Historial ($totalMovimientos)",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = if (esHistorial) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (esHistorial) FDColors.TextPrimary else FDColors.TextSecondary
                    )
                }
            }

            val esGestion = modoActual == ModoInspectorLote.GESTION
            Surface(
                color = if (esGestion) EstiloApple.fondoTarjeta else Color.Transparent,
                    shape = RoundedCornerShape(7.dp),
                modifier = Modifier
                    .weight(1f)
                    .clickable { onSeleccionarModo(ModoInspectorLote.GESTION) }
                    .bounceClick()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = if (esGestion) EstiloApple.acento else FDColors.TextSecondary
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Gestión",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = if (esGestion) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (esGestion) FDColors.TextPrimary else FDColors.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Inspector operativo del lote en el panel derecho (Ficha Técnica).
 *
 * Presenta la ficha integral de trazabilidad, economía y acciones directas del lote:
 * - Identificación del lote y origen del criterio de salida (FEFO o Lote prioritario).
 * - Existencia disponible en unidades de empaque y fecha de expiración.
 * - Ciclo de consumo y unidades dispensadas en mostrador con barra de nivel.
 * - Trazabilidad de origen: Proveedor de compra, número de factura y fecha de ingreso.
 * - Resumen económico: Costo unitario de adquisición e inversión activa en stock.
 */
@Composable
internal fun InspectorLoteActivo(
    lote: LoteProducto,
    esActivoDispensacion: Boolean,
    p: MoldeProductos,
    fuente: String,
    isPrivileged: Boolean,
    modifier: Modifier = Modifier
) {
    val (singular, plural) = resolverPerfilUnidad(p)
    val unidadDisp = if (lote.cantidad == 1.0) singular else plural
    val unidadVend = if (lote.ventasRegistradas == 1.0) singular else plural

    val totalLote = lote.cantidad + lote.ventasRegistradas
    val ratioRestante = if (totalLote > 0.0) {
        (lote.cantidad / totalLote).toFloat().coerceIn(0.05f, 1f)
    } else {
        1f
    }
    val fechaIngreso = lote.fecha.trim().ifBlank { lote.createdAt.trim() }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Badge Superior
            if (esActivoDispensacion) {
                Surface(
                    color = FDColors.SuccessSubtle,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FDColors.Success.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "● Lote activo en dispensación ($fuente)",
                        color = FDColors.Success,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else if (lote.cantidadBloqueada > 0.001) {
                Surface(
                    color = FDColors.WarningSubtle,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = "⚠ Lote en cuarentena / bloqueado",
                        color = FDColors.Warning,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            } else {
                Surface(
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, FDColors.Border)
                ) {
                    Text(
                        text = "○ Lote en espera · En inventario",
                        color = FDColors.TextSecondary,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // 2. Título e Identificador del Lote
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Número de lote",
                    style = FDType.Label.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = FDColors.TextSecondary)
                )
                Text(
                    text = lote.numero.ifBlank { "Sin número" },
                    style = FDType.Heading1.copy(fontSize = 28.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                    color = FDColors.TextPrimary
                )
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // 3. Existencia Disponible y Vencimiento
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Stock disponible", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    Text(
                        text = "${formatearCantidadLote(lote.cantidad)} $unidadDisp",
                        style = FDType.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.End) {
                    Text("Fecha de vencimiento", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    Text(
                        text = lote.vencimiento.ifBlank { "Sin fecha" },
                        style = FDType.Body.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }
            }

            // 4. Barra de Consumo y Unidades Dispensadas
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Consumo del lote",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = FDColors.TextSecondary)
                    )
                    Text(
                        text = "${formatearCantidadLote(lote.ventasRegistradas)} $unidadVend dispensadas",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = FDColors.TextTertiary)
                    )
                }

                LinearProgressIndicator(
                    progress = { ratioRestante },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = FDColors.Primary,
                    trackColor = FDColors.Border
                )
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // 5. Trazabilidad de Origen (Proveedor, Factura, Fecha de Ingreso)
            Text(
                text = "Trazabilidad de origen",
                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp, color = FDColors.TextTertiary)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text("Proveedor", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    Text(
                        text = lote.proveedorNombre.trim().ifBlank { "Ingreso directo / Ajuste" },
                        style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    Text("Factura / Comprobante", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    Text(
                        text = lote.nroFactura.trim().ifBlank { "Sin factura" },
                        style = FDType.Body.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }
            }

            if (fechaIngreso.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Fecha de ingreso", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    Text(
                        text = fechaIngreso,
                        style = FDType.Caption.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium, color = FDColors.TextPrimary)
                    )
                }
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // 6. Costo e Inversión en Lote
            Text(
                text = "Resumen económico del lote",
                style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp, color = FDColors.TextTertiary)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val costoUnit = CostoRealLote.costoUnitario(lote)
                val totalUnidadesFisicas = lote.cantidad + lote.cantidadBloqueada
                val valorRestante = CostoRealLote.monto(totalUnidadesFisicas, costoUnit)

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Costo unitario", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    val costoUnitStr = if (isPrivileged) MonedaHelper.formatearSimple(costoUnit) else "—"
                    Text(
                        text = costoUnitStr,
                        style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp), horizontalAlignment = Alignment.End) {
                    Text("Inversión en stock", style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextSecondary))
                    val valorStr = if (isPrivileged) MonedaHelper.formatearSimple(valorRestante) else "—"
                    Text(
                        text = valorStr,
                        style = FDType.Heading3.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, fontFamily = InterPremium),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }
    }
}
