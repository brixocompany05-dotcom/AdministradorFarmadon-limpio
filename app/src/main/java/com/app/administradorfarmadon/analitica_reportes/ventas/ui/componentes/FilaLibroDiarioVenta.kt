package com.app.administradorfarmadon.analitica_reportes.ventas.ui.componentes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.BadgeEstadoVenta
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fila individual del libro diario de ventas con 7 columnas:
 * Fecha/hora, Comprobante y tipo, Cliente y documento, Medio de pago,
 * Cajero, Badge de estado y Total neto / emitido.
 *
 * Estilo iOS: sin franjas alternas ni cajas por fila; el aire lo dan las
 * líneas de pelo y el tamaño de la letra (13 sp), para que se lea sin
 * effort en una tablet.
 *
 * @param venta Comprobante emitido.
 * @param formatoHora Formato de fecha ya preparado.
 * @param onClick Aviso al tocar la fila (auditoría del comprobante).
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FilaLibroDiarioVenta(
    venta: Venta,
    formatoHora: SimpleDateFormat,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fechaStr = if (venta.fechaHoraMs > 0) formatoHora.format(Date(venta.fechaHoraMs)) else venta.diaClave
    val primerMetodo = venta.pagos.firstOrNull()?.nombreMetodo?.ifBlank { venta.pagos.firstOrNull()?.tipoId } ?: "Sin registro"
    val metodoResumen = if (venta.pagos.size > 1) "$primerMetodo (+${venta.pagos.size - 1})" else primerMetodo

    Column(
        modifier = modifier
            .fillMaxWidth()
            .toqueApple { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Fecha y hora
            Text(
                text = fechaStr,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.2f)
            )

            // 2. Comprobante y serie
            Column(modifier = Modifier.weight(1.5f)) {
                Text(
                    text = venta.numeroCompleto.ifBlank { "S/N" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = venta.tipoComprobante,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (venta.tipoComprobante == "FACTURA") EstiloApple.verde else EstiloApple.acento
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // 3. Cliente
            Column(modifier = Modifier.weight(2.0f)) {
                Text(
                    text = venta.cliente.nombre.ifBlank { "Consumidor Final" },
                    style = EstiloApple.cuerpo.copy(fontSize = 13.sp, color = FDColors.TextPrimary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (venta.cliente.numeroDocumento.isNotBlank()) {
                    Text(
                        text = "${venta.cliente.tipoDocumento}: ${venta.cliente.numeroDocumento}",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 4. Medio de pago
            Text(
                text = metodoResumen,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.3f)
            )

            // 5. Cajero
            Text(
                text = venta.cajeroNombre.ifBlank { "Cajero" },
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1.3f)
            )

            // 6. Estado y auditoría
            Column(
                modifier = Modifier.weight(1.1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                BadgeEstadoVenta(venta.estado)
                if (venta.estado == Venta.ESTADO_ANULADA && venta.anulacionMotivo.isNotBlank()) {
                    Text(
                        text = venta.anulacionMotivo,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 10.sp),
                        color = EstiloApple.rojo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                } else if (venta.totalDevueltoProrrateado > 0.0 || venta.devolucionMotivo.isNotBlank()) {
                    val devTexto = if (venta.devolucionMotivo.isNotBlank()) {
                        "Dev: ${venta.devolucionMotivo}"
                    } else {
                        "-${venta.simbolo} %.2f dev.".format(Locale.US, venta.totalDevueltoProrrateado)
                    }
                    Text(
                        text = devTexto,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 10.sp),
                        color = EstiloApple.ambar,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // 7. Total y neto
            Column(modifier = Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
                if (venta.estado == Venta.ESTADO_ANULADA) {
                    Text(
                        text = "${venta.simbolo} 0.00",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End
                        ),
                        color = EstiloApple.rojo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Orig: ${venta.simbolo} %.2f".format(Locale.US, venta.total),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                        color = FDColors.TextTertiary
                    )
                } else {
                    val netoFila = (venta.total - venta.totalDevueltoProrrateado).coerceAtLeast(0.0)
                    Text(
                        text = "${venta.simbolo} %.2f".format(Locale.US, netoFila),
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.End
                        ),
                        color = EstiloApple.acento,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (venta.totalDevueltoProrrateado > 0.0) {
                        Text(
                            text = "Emitido: ${venta.simbolo} %.2f".format(Locale.US, venta.total),
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                            color = FDColors.TextTertiary
                        )
                    }
                }
            }
        }

        LineaFina()
    }
}
