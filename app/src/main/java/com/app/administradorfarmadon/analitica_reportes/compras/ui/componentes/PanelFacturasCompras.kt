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
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.TituloPanelAnalytics
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.rotuloYColorEstadoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale

/**
 * Panel de listado y auditoría de facturas de compras del período (Enterprise SaaS 2026).
 *
 * @param facturas Lista de facturas de compras filtradas.
 * @param proveedorSeleccionado Proveedor actualmente filtrado o null.
 * @param onSeleccionarFactura Callback para abrir el detalle de una factura.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelFacturasCompras(
    facturas: List<FacturaCompra>,
    proveedorSeleccionado: String?,
    onSeleccionarFactura: (FacturaCompra) -> Unit,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val tituloPanel = if (proveedorSeleccionado != null) {
                        "Facturas de $proveedorSeleccionado"
                    } else {
                        "Todas las facturas del período"
                    }
                    Text(
                        text = tituloPanel,
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val totalFiltrado = facturas.sumOf { it.totalEfectivo }
                    Text(
                        text = "Total en este filtro: ${sim} %.2f".format(Locale.US, totalFiltrado),
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary
                    )
                }
                Text(
                    text = "${facturas.size}",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }

            LineaFina()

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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    facturas.take(MAXIMO_FILAS_ANALITICA).forEach { f ->
                        val esContado = f.esContado
                        val esPagada = f.esTotalmentePagada
                        val (textoEstadoBadge, colorEstadoBadge) = rotuloYColorEstadoFactura(f)

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .toqueApple { onSeleccionarFactura(f) }
                        ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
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
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )

                                    InsigniaCapsula(
                                        texto = if (esContado) "Contado" else "Crédito",
                                        color = if (esContado) EstiloApple.verde else EstiloApple.acento
                                    )

                                    InsigniaCapsula(
                                        texto = textoEstadoBadge,
                                        color = colorEstadoBadge
                                    )
                                }

                                Spacer(Modifier.height(3.dp))

                                Text(
                                    text = f.proveedorNombre.ifBlank { "Proveedor no especificado" },
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = FDColors.TextSecondary
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                val fechaEmision = f.fechaEmision.ifBlank { f.fechaRegistro.ifBlank { "Fecha s/r" } }
                                val itemsCount = f.items.size
                                Text(
                                    text = "Emisión: $fechaEmision · $itemsCount ${if (itemsCount == 1) "producto" else "productos"} facturados",
                                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
                                    color = FDColors.TextTertiary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = FDColors.TextPrimary
                                        ),
                                        maxLines = 1
                                    )
                                    if (!esContado && !esPagada && f.saldoPendienteReal > 0.01) {
                                        Text(
                                            text = "Saldo: ${sim} %.2f".format(Locale.US, f.saldoPendienteReal),
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = EstiloApple.ambar
                                            ),
                                            maxLines = 1
                                        )
                                    } else if (f.totalAbonadoReal > 0.01) {
                                        Text(
                                            text = "Abonado: ${sim} %.2f".format(Locale.US, f.totalAbonadoReal),
                                            style = EstiloApple.cuerpoPequeno.copy(
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = EstiloApple.verde
                                            ),
                                            maxLines = 1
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
                        LineaFina()
                        }
                    }

                    if (facturas.size > MAXIMO_FILAS_ANALITICA) {
                        PieListaAcotada("y ${facturas.size - MAXIMO_FILAS_ANALITICA} comprobantes más")
                    }
                }
            }
        }
    }
}
