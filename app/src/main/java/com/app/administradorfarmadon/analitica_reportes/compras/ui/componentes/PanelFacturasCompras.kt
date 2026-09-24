package com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale

@Composable
fun PanelFacturasCompras(
    facturas: List<FacturaCompra>,
    proveedorSeleccionado: String?,
    onSeleccionarFactura: (FacturaCompra) -> Unit,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val tituloPanel = if (proveedorSeleccionado != null) {
                        "Facturas: $proveedorSeleccionado"
                    } else {
                        "Todas las Facturas del Período"
                    }
                    Text(
                        text = tituloPanel,
                        style = FDType.Heading2.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val totalFiltrado = facturas.sumOf { it.totalEfectivo }
                    Text(
                        text = "Total en este filtro: ${sim} %.2f".format(Locale.US, totalFiltrado),
                        style = FDType.Caption.copy(fontSize = 10.sp),
                        color = FDColors.TextSecondary
                    )
                }
                Text(
                    "[ ${facturas.size} ]",
                    style = FDType.Caption.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    color = FDColors.Primary
                )
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))

            if (facturas.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EstadoVacioSaaS(
                        titulo = if (proveedorSeleccionado != null) "Sin facturas para este proveedor" else "Sin facturas de compra",
                        subtitulo = if (proveedorSeleccionado != null)
                            "No se encontraron facturas emitidas por $proveedorSeleccionado en este período."
                        else "No hay facturas ni comprobantes registrados en el período seleccionado."
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    facturas.forEach { f ->
                        val esContado = f.esContado
                        val esPagada = f.esTotalmentePagada
                        val colorEstadoBadge = when {
                            f.esAnulada -> FDColors.Error
                            esPagada -> FDColors.Success
                            f.totalAbonadoReal > 0.01 -> FDColors.Primary
                            else -> FDColors.Warning
                        }
                        val textoEstadoBadge = when {
                            f.esAnulada -> "ANULADA"
                            esPagada -> "PAGADA"
                            f.totalAbonadoReal > 0.01 -> "ABONADA PARCIAL"
                            else -> "PENDIENTE"
                        }

                        Surface(
                            color = FDColors.InputBackground.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.6.dp, FDColors.Border.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSeleccionarFactura(f) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        val tipoDocStr = f.tipoDoc.ifBlank { "FACTURA" }.uppercase()
                                        val numDoc = f.numeroFactura.ifBlank {
                                            if (f.serie.isNotBlank()) "${f.serie}-${f.correlativo}" else "Sin número"
                                        }
                                        Text(
                                            text = "$tipoDocStr $numDoc",
                                            style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.Black),
                                            color = FDColors.TextPrimary
                                        )

                                        // Badge Condición (Contado / Crédito)
                                        Surface(
                                            color = if (esContado) FDColors.Success.copy(alpha = 0.1f) else FDColors.Primary.copy(alpha = 0.1f),
                                            shape = RoundedCornerShape(3.dp),
                                            border = BorderStroke(0.8.dp, if (esContado) FDColors.Success.copy(alpha = 0.3f) else FDColors.Primary.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                text = if (esContado) "CONTADO" else "CRÉDITO",
                                                style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                                color = if (esContado) FDColors.Success else FDColors.Primary,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }

                                        // Badge Estado de Pago
                                        Surface(
                                            color = colorEstadoBadge.copy(alpha = 0.1f),
                                            shape = RoundedCornerShape(3.dp),
                                            border = BorderStroke(0.8.dp, colorEstadoBadge.copy(alpha = 0.3f))
                                        ) {
                                            Text(
                                                text = textoEstadoBadge,
                                                style = FDType.Label.copy(fontSize = 8.5.sp, fontWeight = FontWeight.Bold),
                                                color = colorEstadoBadge,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }

                                    Spacer(Modifier.height(3.dp))

                                    Text(
                                        text = f.proveedorNombre.ifBlank { "Proveedor no especificado" },
                                        style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                        color = FDColors.TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )

                                    val fechaEmision = f.fechaEmision.ifBlank { f.fechaRegistro.ifBlank { "Fecha s/r" } }
                                    val itemsCount = f.items.size
                                    Text(
                                        text = "Emisión: $fechaEmision · $itemsCount ${if (itemsCount == 1) "producto" else "productos"} facturados",
                                        style = FDType.Caption.copy(fontSize = 10.sp),
                                        color = FDColors.TextTertiary
                                    )
                                }

                                Spacer(Modifier.width(12.dp))

                                // Total y Saldo a la derecha con cursor de acción
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "${sim} %.2f".format(Locale.US, f.totalPapel),
                                            style = FDType.Numeric.copy(fontSize = 13.sp, fontWeight = FontWeight.Black),
                                            color = FDColors.TextPrimary
                                        )
                                        if (!esContado && !esPagada && f.saldoPendienteReal > 0.01) {
                                            Text(
                                                text = "Saldo: ${sim} %.2f".format(Locale.US, f.saldoPendienteReal),
                                                style = FDType.Caption.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
                                                color = FDColors.Warning
                                            )
                                        } else if (f.totalAbonadoReal > 0.01) {
                                            Text(
                                                text = "Abonado: ${sim} %.2f".format(Locale.US, f.totalAbonadoReal),
                                                style = FDType.Caption.copy(fontSize = 9.5.sp),
                                                color = FDColors.Success
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = "Ver detalle",
                                        tint = FDColors.TextTertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
