package com.app.administradorfarmadon.analitica_reportes.resumen.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.DesgloseLineaFinanciera
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.util.Locale
import kotlin.math.abs

/**
 * Grilla Bento ejecutiva conectada a todos los submódulos de la farmacia:
 * - Izquierda: Resultados económicos y canal principal de cobro (enlazado a Ventas y Rentabilidad).
 * - Derecha: Estado operativo de la sede (enlazado a Inventario, Compras y Cajas).
 */
@Composable
fun PanelEstadoResultados(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio,
    dineroYCaja: DineroYCajaAnalytics,
    compras: ComprasAnalytics,
    inventario: InventarioAnalytics = InventarioAnalytics(),
    monedaSimbolo: String = "S/",
    onNavegarSubSeccion: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth >= 760.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                TarjetaResultadosBento(
                    metricas = metricas,
                    estadoResultado = estadoResultado,
                    sim = monedaSimbolo,
                    onVerVentas = { onNavegarSubSeccion("VENTAS") },
                    onVerRentabilidad = { onNavegarSubSeccion("RENTABILIDAD") },
                    modifier = Modifier.weight(1f)
                )
                TarjetaEstadoSedeBento(
                    dineroYCaja = dineroYCaja,
                    compras = compras,
                    inventario = inventario,
                    sim = monedaSimbolo,
                    onNavegarSubSeccion = onNavegarSubSeccion,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TarjetaResultadosBento(
                    metricas = metricas,
                    estadoResultado = estadoResultado,
                    sim = monedaSimbolo,
                    onVerVentas = { onNavegarSubSeccion("VENTAS") },
                    onVerRentabilidad = { onNavegarSubSeccion("RENTABILIDAD") },
                    modifier = Modifier.fillMaxWidth()
                )
                TarjetaEstadoSedeBento(
                    dineroYCaja = dineroYCaja,
                    compras = compras,
                    inventario = inventario,
                    sim = monedaSimbolo,
                    onNavegarSubSeccion = onNavegarSubSeccion,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TarjetaResultadosBento(
    metricas: MetricasVentas,
    estadoResultado: EstadoResultadoNegocio,
    sim: String,
    onVerVentas: () -> Unit,
    onVerRentabilidad: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gananciaPositiva = estadoResultado.utilidadNeta >= 0.0
    val proporcionCosto = if (metricas.ventasNetas > 0.0) {
        (estadoResultado.costoVentasCogs / metricas.ventasNetas).toFloat().coerceIn(0f, 1f)
    } else 0f
    val topCanal = metricas.ventasPorMetodo.entries
        .filter { it.value > 0.0 }
        .maxByOrNull { it.value }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Resultados del período",
                    style = EstiloApple.tituloSeccion.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    EnlaceModuloChip("Ventas", onVerVentas)
                }
            }

            if (metricas.ventasNetas > 0.0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(EstiloApple.verde.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(proporcionCosto)
                            .height(6.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .background(EstiloApple.textoMuted.copy(alpha = 0.45f))
                    )
                }
            }

            LineaFina()

            DesgloseLineaFinanciera("Ventas netas", "$sim %.2f".format(Locale.US, metricas.ventasNetas), EstiloApple.textoTitulo)
            DesgloseLineaFinanciera("Costo de mercadería", "− $sim %.2f".format(Locale.US, estadoResultado.costoVentasCogs), EstiloApple.textoSecundario)
            if (estadoResultado.gastosOperativos > 0.0) {
                DesgloseLineaFinanciera("Gastos operativos", "− $sim %.2f".format(Locale.US, estadoResultado.gastosOperativos), EstiloApple.textoSecundario)
            }
            if (estadoResultado.faltanteCaja > 0.0) {
                DesgloseLineaFinanciera("Faltante de caja", "− $sim %.2f".format(Locale.US, estadoResultado.faltanteCaja), EstiloApple.rojo)
            }
            if (topCanal != null) {
                val nombreCanal = topCanal.key
                    .replace("_", " ")
                    .lowercase(Locale.getDefault())
                    .replaceFirstChar { it.titlecase(Locale.getDefault()) }
                DesgloseLineaFinanciera(
                    "Principal medio de cobro",
                    "$nombreCanal ($sim %.2f)".format(Locale.US, topCanal.value),
                    EstiloApple.textoSecundario
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        if (gananciaPositiva) EstiloApple.verde.copy(alpha = 0.10f)
                        else EstiloApple.rojo.copy(alpha = 0.10f)
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                DesgloseLineaFinanciera(
                    if (estadoResultado.tieneCostosEstimados) "Ganancia neta (estimada)" else "Ganancia neta",
                    "$sim %.2f (%.1f%%)".format(Locale.US, estadoResultado.utilidadNeta, estadoResultado.margenNeto),
                    if (gananciaPositiva) EstiloApple.verde else EstiloApple.rojo,
                    esDestacada = true
                )
            }
        }
    }
}

@Composable
private fun TarjetaEstadoSedeBento(
    dineroYCaja: DineroYCajaAnalytics,
    compras: ComprasAnalytics,
    inventario: InventarioAnalytics,
    sim: String,
    onNavegarSubSeccion: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val lotesAlerta = inventario.detalleVencidosYa.size +
        inventario.detalleVencimientos30d.size +
        inventario.detalleVencimientos90d.size
    val textoLotes = when {
        lotesAlerta == 1 -> "1 lote por revisar"
        lotesAlerta > 1 -> "$lotesAlerta lotes por revisar"
        else -> "Sin vencimientos próximos"
    }

    val difCajaTexto = when {
        dineroYCaja.diferenciaCajaTotal < -0.01 -> "Faltante −$sim %.2f".format(Locale.US, abs(dineroYCaja.diferenciaCajaTotal))
        dineroYCaja.diferenciaCajaTotal > 0.01 -> "Sobrante +$sim %.2f".format(Locale.US, dineroYCaja.diferenciaCajaTotal)
        dineroYCaja.cantidadTurnosCerrados == 0 -> "Sin cierres en el período"
        else -> "Gavetas cuadradas"
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Operación de la sede",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoTitulo
                )
            )

            LineaFina()

            FilaModuloConectado(
                titulo = "Inventario valorizado",
                detalle = "$textoLotes · ${inventario.tasaRotacionPorcentaje.toInt()}% rotación",
                valor = "$sim %.2f".format(Locale.US, inventario.valorInventarioTotal),
                onClick = { onNavegarSubSeccion("INVENTARIO") }
            )

            FilaModuloConectado(
                titulo = "Deuda a proveedores",
                detalle = "${compras.cantidadFacturasCompra} comprobantes · Pagado $sim %.2f".format(Locale.US, compras.totalPagadoProveedores),
                valor = "$sim %.2f".format(Locale.US, compras.deudaPendienteProveedores),
                onClick = { onNavegarSubSeccion("COMPRAS") }
            )

            FilaModuloConectado(
                titulo = "Turnos y arqueo de caja",
                detalle = "${dineroYCaja.cantidadTurnosCerrados} turnos · $difCajaTexto",
                valor = "$sim %.2f".format(Locale.US, dineroYCaja.cajaEsperadaTotal),
                onClick = { onNavegarSubSeccion("CAJA") }
            )
        }
    }
}

@Composable
private fun EnlaceModuloChip(
    texto: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(99.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                )
            )
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = EstiloApple.textoMuted,
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun FilaModuloConectado(
    titulo: String,
    detalle: String,
    valor: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = EstiloApple.fondoPista,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = titulo,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = detalle,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 11.5.sp,
                        color = EstiloApple.textoSecundario
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = valor,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
