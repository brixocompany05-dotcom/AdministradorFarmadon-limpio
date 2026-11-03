package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.bounceClick
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.HistorialLoteMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.TipoImpactoLote

/**
 * Inspector de Historial Exclusivo y Trazabilidad del Lote (Panel Derecho).
 *
 * Despliega únicamente los movimientos (compras, ventas, mermas, cuarentenas, altas)
 * pertenecientes a este lote específico, garantizando:
 * - Cero contaminación cruzada (no revuelve movimientos de otros lotes).
 * - Cero alucinaciones de stock o cantidades infladas de facturas multi-lote.
 * - Cero duplicación de registros o de textos de documentos.
 * - Lenguaje 100% humano y comprensible para el personal de farmacia.
 */
@Composable
internal fun InspectorHistorialLote(
    lote: LoteProducto,
    p: MoldeProductos,
    movimientosLote: List<MovimientoLote>,
    onVerKardexGeneral: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colores = TokensFarmadon.colores
    val (singular, plural) = resolverPerfilUnidad(p)

    // Cálculo verificado de trazabilidad del lote (SSOT Padre-Hijos)
    val totalVendidoEfectivo = if (lote.ventasRegistradas > 0.001) {
        lote.ventasRegistradas
    } else {
        movimientosLote.filter {
            it.impacto == TipoImpactoLote.SALIDA &&
                it.tipo in listOf("SALIDA_VENTA", "VENTA", "VENTA_POS", "DISPENSACION")
        }.sumOf { it.cantidadAbsoluta }
    }
    val totalIngresado = lote.cantidad + lote.cantidadBloqueada + totalVendidoEfectivo
    val empaqueTotalStr = if (totalIngresado == 1.0) singular else plural

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Cabecera del Inspector de Historial
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "TRAZABILIDAD Y HISTORIAL",
                        style = FDType.Label.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = FDColors.TextSecondary,
                            letterSpacing = 0.5.sp
                        )
                    )
                    Text(
                        text = "Lote ${lote.numero.ifBlank { "Sin número" }.uppercase()}",
                        style = FDType.Heading2.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = InterPremium
                        ),
                        color = FDColors.TextPrimary
                    )
                }

                Surface(
                    color = EstiloApple.fondoTarjeta,
                    shape = RoundedCornerShape(EstiloApple.radioTarjeta),
                    border = BorderStroke(0.5.dp, FDColors.Border)
                ) {
                    Text(
                        text = "${movimientosLote.size} ${if (movimientosLote.size == 1) "movimiento" else "movimientos"}",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Resumen de Trazabilidad del Lote (4 métricas con espacio de respeto)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricaTrazabilidadItem(
                    etiqueta = "Total recibido",
                    valor = "${HistorialLoteMapper.formatearCantidad(totalIngresado)} $empaqueTotalStr",
                    colorTexto = FDColors.TextPrimary,
                    modifier = Modifier.weight(1f)
                )
                MetricaTrazabilidadItem(
                    etiqueta = "Vendido caja",
                    valor = "${HistorialLoteMapper.formatearCantidad(totalVendidoEfectivo)} $empaqueTotalStr",
                    colorTexto = if (totalVendidoEfectivo > 0.001) FDColors.Primary else FDColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                if (lote.cantidadBloqueada > 0.001) {
                    MetricaTrazabilidadItem(
                        etiqueta = "En cuarentena",
                        valor = "${HistorialLoteMapper.formatearCantidad(lote.cantidadBloqueada)} $empaqueTotalStr",
                        colorTexto = FDColors.Warning,
                        modifier = Modifier.weight(1f)
                    )
                }
                MetricaTrazabilidadItem(
                    etiqueta = "Disponible",
                    valor = "${HistorialLoteMapper.formatearCantidad(lote.cantidad)} $empaqueTotalStr",
                    colorTexto = if (lote.cantidad > 0.001) colores.estadoExito else FDColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Contenido: Listado o Vacío
            if (movimientosLote.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = FDColors.TextTertiary.copy(alpha = 0.5f),
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Sin movimientos registrados para este lote",
                            style = FDType.BodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = FDColors.TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Las compras, ventas, mermas o retenciones en cuarentena de este lote se reflejarán aquí en tiempo real.",
                            style = FDType.Caption.copy(fontSize = 11.sp),
                            color = FDColors.TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(movimientosLote, key = { it.id }) { mov ->
                        TarjetaMovimientoLoteItem(mov = mov, p = p)
                    }
                }
            }

            HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

            // Acceso opcional al Kardex General del producto
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ver Kardex general del producto →",
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextSecondary
                    ),
                    modifier = Modifier
                        .clickable { onVerKardexGeneral() }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                        .bounceClick()
                )
            }
        }
    }
}

/**
 * Métrica individual de balance de existencias del lote.
 */
@Composable
private fun MetricaTrazabilidadItem(
    etiqueta: String,
    valor: String,
    colorTexto: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = etiqueta.uppercase(),
                style = FDType.Caption.copy(
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = FDColors.TextSecondary,
                    letterSpacing = 0.3.sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = valor,
                style = FDType.BodySmall.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterPremium,
                    color = colorTexto
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tarjeta individual para cada evento en el historial del lote.
 * Presenta el tipo de operación en lenguaje 100% humano, la variación neta
 * de existencias con su color semántico, el respaldo documental y los metadatos
 * de auditoría con espacio de respeto.
 */
@Composable
internal fun TarjetaMovimientoLoteItem(
    mov: MovimientoLote,
    p: MoldeProductos
) {
    val colores = TokensFarmadon.colores
    val (singular, plural) = resolverPerfilUnidad(p)
    val empaqueStr = if (mov.cantidadAbsoluta == 1.0) singular else plural
    val cantStr = HistorialLoteMapper.formatearCantidad(mov.cantidadAbsoluta)

    val (textoVariacion, colorVariacion) = when (mov.impacto) {
        TipoImpactoLote.ENTRADA -> "+$cantStr $empaqueStr" to colores.estadoExito
        TipoImpactoLote.SALIDA -> "-$cantStr $empaqueStr" to colores.estadoPeligro
        TipoImpactoLote.CUARENTENA_BLOQUEO -> "🔒 -$cantStr $empaqueStr" to FDColors.Warning
        TipoImpactoLote.CUARENTENA_LIBERACION -> "🔓 +$cantStr $empaqueStr" to FDColors.Primary
        TipoImpactoLote.ANULACION -> "↩ -$cantStr $empaqueStr" to colores.estadoPeligro
        TipoImpactoLote.INFORMATIVO -> "0 $empaqueStr" to FDColors.TextSecondary
    }

    val badgeColor = when (mov.impacto) {
        TipoImpactoLote.ENTRADA -> colores.estadoExito
        TipoImpactoLote.SALIDA, TipoImpactoLote.ANULACION -> colores.estadoPeligro
        TipoImpactoLote.CUARENTENA_BLOQUEO -> FDColors.Warning
        TipoImpactoLote.CUARENTENA_LIBERACION -> FDColors.Primary
        TipoImpactoLote.INFORMATIVO -> FDColors.TextSecondary
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Fila 1: Badge del tipo de operación en lenguaje humano + Variación de existencias
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = badgeColor.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(0.5.dp, badgeColor.copy(alpha = 0.4f)),
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                ) {
                    Text(
                        text = mov.tipoLegible,
                        style = FDType.Label.copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = textoVariacion,
                    style = FDType.Body.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterPremium
                    ),
                    color = colorVariacion,
                    modifier = Modifier.wrapContentWidth()
                )
            }

            // Fila 2: Documento, proveedor o motivo humano sin duplicación
            val detalleTexto = when {
                mov.motivo.isNotBlank() && mov.referenciaDocumento.isNotBlank() -> {
                    if (mov.motivo.contains(mov.referenciaDocumento, ignoreCase = true)) {
                        mov.motivo
                    } else {
                        "Doc: ${mov.referenciaDocumento} · ${mov.motivo}"
                    }
                }
                mov.motivo.isNotBlank() -> mov.motivo
                mov.referenciaDocumento.isNotBlank() -> "Comprobante: ${mov.referenciaDocumento}"
                else -> null
            }

            if (detalleTexto != null) {
                Text(
                    text = detalleTexto,
                    style = FDType.Caption.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Fila 3: Responsable verificado y Fecha / Hora detallada
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        modifier = Modifier.size(11.dp),
                        tint = FDColors.TextTertiary
                    )
                    Text(
                        text = mov.responsableNombre,
                        style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextSecondary),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(11.dp),
                        tint = FDColors.TextTertiary
                    )
                    Text(
                        text = mov.fechaRelativa,
                        style = FDType.Caption.copy(fontSize = 10.sp, color = FDColors.TextTertiary),
                        maxLines = 1
                    )
                }
            }
        }
    }
}
