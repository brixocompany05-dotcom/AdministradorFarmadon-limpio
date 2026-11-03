package com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Banner de auditoría visual que destaca devoluciones registradas (parciales o totales),
 * con motivos, usuario responsable, monto reembolsado, método y nota de crédito.
 */
@Composable
fun BannerDevolucionVenta(
    venta: Venta,
    devoluciones: List<DevolucionVenta>,
    fmtFecha: SimpleDateFormat,
    sim: String,
    modifier: Modifier = Modifier
) {
    val devsDeEstaVenta = remember(venta.id, devoluciones) {
        devoluciones.filter { it.ventaId == venta.id }
    }
    val montoDevuelto = if (venta.totalDevueltoProrrateado > 0.0) venta.totalDevueltoProrrateado else venta.totalDevuelto

    Surface(
        color = FDColors.Warning.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.4f)),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = FDColors.Warning,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL) {
                        "DEVOLUCIÓN TOTAL REGISTRADA (STOCK Y DINERO RESTITUIDOS)"
                    } else {
                        "DEVOLUCIÓN PARCIAL REGISTRADA"
                    },
                    style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Warning
                )
            }

            if (devsDeEstaVenta.isNotEmpty()) {
                devsDeEstaVenta.forEachIndexed { idx, dev ->
                    if (idx > 0) HorizontalDivider(color = FDColors.Warning.copy(alpha = 0.25f))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "MOTIVO DE LA DEVOLUCIÓN:",
                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary
                        )
                        Surface(
                            color = FDColors.Surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = dev.motivo.ifBlank { "Sin motivo detallado registrado" },
                                style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                                color = FDColors.TextPrimary,
                                modifier = Modifier.padding(10.dp)
                            )
                        }

                        val devFechaTexto = if (dev.fechaMs > 0L) fmtFecha.format(Date(dev.fechaMs)) else ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Reembolso: -${sim} %.2f (%s) • Por: %s • %s".format(
                                    Locale.US,
                                    dev.montoReembolso,
                                    dev.metodoReembolso,
                                    dev.usuarioNombre.ifBlank { "Cajero" },
                                    devFechaTexto
                                ),
                                style = FDType.Caption.copy(fontSize = 10.5.sp),
                                color = FDColors.TextSecondary
                            )
                            if (dev.numeroCompleto.isNotBlank()) {
                                Text(
                                    text = "Nota de Crédito SUNAT: ${dev.numeroCompleto}",
                                    style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                                    color = FDColors.Warning
                                )
                            }
                        }
                    }
                }
            } else {
                // Lectura directa de los campos de devolución guardados en la Venta
                val motivoDev = venta.devolucionMotivo.ifBlank { "Devolución de productos registrada en el POS" }
                Text(
                    text = "MOTIVO DE LA DEVOLUCIÓN:",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.TextSecondary
                )
                Surface(
                    color = FDColors.Surface,
                    shape = RoundedCornerShape(6.dp),
                    border = BorderStroke(0.5.dp, FDColors.Warning.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = motivoDev,
                        style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                val devFechaTexto = if (venta.devolucionEnMs > 0L) fmtFecha.format(Date(venta.devolucionEnMs)) else ""
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Reembolso: -${sim} %.2f%s • Por: %s • %s".format(
                            Locale.US,
                            montoDevuelto,
                            if (venta.devolucionMetodoReembolso.isNotBlank()) " (${venta.devolucionMetodoReembolso})" else "",
                            venta.devolucionPorNombre.ifBlank { "Cajero" },
                            devFechaTexto
                        ),
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                    if (venta.devolucionNumeroNotaCredito.isNotBlank()) {
                        Text(
                            text = "Nota de Crédito SUNAT: ${venta.devolucionNumeroNotaCredito}",
                            style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.Warning
                        )
                    }
                }
            }
        }
    }
}
