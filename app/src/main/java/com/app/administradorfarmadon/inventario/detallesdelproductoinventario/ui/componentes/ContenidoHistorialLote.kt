package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.HistorialLoteMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.TipoImpactoLote

@Composable
internal fun ContenidoHistorialLote(
    lote: LoteProducto,
    movimientos: List<MovimientoInventario>,
    onVolver: () -> Unit,
    onDismissDrawer: () -> Unit
) {
    val delLote = remember(movimientos, lote.numero, lote.loteId) {
        HistorialLoteMapper.extraerHistorialLote(lote, movimientos)
    }
    Column(Modifier.fillMaxSize()) {
        InlineHeader(
            titulo = "Historial · Lote ${lote.numero.ifBlank { "Sin número" }}",
            icono = Icons.Outlined.History,
            colorIcono = FDColors.Primary,
            onVolver = onVolver,
            onClose = onDismissDrawer
        )
        if (delLote.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.History, null, tint = FDColors.TextTertiary.copy(alpha = 0.5f), modifier = Modifier.size(40.dp))
                    Text("Este lote aún no tiene movimientos registrados", style = FDType.BodySmall, color = FDColors.TextSecondary)
                    Text(
                        "Las entradas, salidas, ventas y anulaciones de ESTE lote aparecerán aquí en tiempo real.",
                        style = FDType.Caption.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().background(FDColors.TextPrimary.copy(alpha = 0.05f)).padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("TIPO OPERACIÓN", style = FDType.Label.copy(fontSize = 9.5.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.6f))
                Text("CANT", style = FDType.Label.copy(fontSize = 9.5.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(0.7f))
                Text("MOTIVO / DOCUMENTO", style = FDType.Label.copy(fontSize = 9.5.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.7f))
                Text("RESPONSABLE", style = FDType.Label.copy(fontSize = 9.5.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.1f))
                Text("FECHA", style = FDType.Label.copy(fontSize = 9.5.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.2f))
            }
            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 0.5.dp)
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(delLote, key = { it.id }) { mov ->
                    val cantStr = HistorialLoteMapper.formatearCantidad(mov.cantidadAbsoluta)

                    val (textoVariacion, colorVariacion) = when (mov.impacto) {
                        TipoImpactoLote.ENTRADA -> "+$cantStr" to FDColors.Success
                        TipoImpactoLote.SALIDA, TipoImpactoLote.ANULACION -> "-$cantStr" to FDColors.Error
                        TipoImpactoLote.CUARENTENA_BLOQUEO -> "🔒 -$cantStr" to FDColors.Warning
                        TipoImpactoLote.CUARENTENA_LIBERACION -> "🔓 +$cantStr" to FDColors.Primary
                        TipoImpactoLote.INFORMATIVO -> "—" to FDColors.TextSecondary
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            mov.tipoLegible.uppercase(),
                            style = FDType.Body.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.6f)
                        )
                        Text(
                            textoVariacion,
                            style = FDType.Body.copy(fontSize = 12.sp, fontWeight = FontWeight.Black, fontFamily = FontFamily.Monospace),
                            color = colorVariacion,
                            modifier = Modifier.weight(0.7f)
                        )
                        val detalleDoc = when {
                            mov.referenciaDocumento.isNotBlank() && mov.motivo.isNotBlank() -> "${mov.referenciaDocumento} · ${mov.motivo}"
                            mov.referenciaDocumento.isNotBlank() -> mov.referenciaDocumento
                            mov.motivo.isNotBlank() -> mov.motivo
                            else -> "—"
                        }
                        Text(
                            detalleDoc,
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.7f)
                        )
                        Text(
                            mov.responsableNombre,
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            mov.fechaRelativa,
                            style = FDType.Caption.copy(fontSize = 10.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1.2f)
                        )
                    }
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f), thickness = 0.5.dp)
                }
            }
        }
    }
}
