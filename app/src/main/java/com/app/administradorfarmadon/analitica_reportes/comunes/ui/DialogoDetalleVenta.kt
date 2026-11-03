package com.app.administradorfarmadon.analitica_reportes.comunes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes.*
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes.*
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Modal de auditoría y drill-down profundo para una venta seleccionada.
 * Arquitectura modular: ensambla cabecera, banners de auditoría,
 * ítems con lotes, medios de pago y liquidación financiera final.
 *
 * Cumple con el Freno F3 priorizando el símbolo registrado en el contrato de la venta
 * ([venta.simbolo]) y retrocediendo a [monedaSimbolo] provisto por el UiState Padre.
 *
 * @param venta Entidad completa de la venta auditada.
 * @param devoluciones Lista opcional de devoluciones registradas vinculadas a la venta.
 * @param monedaSimbolo Símbolo monetario por defecto del negocio en caso la venta no especifique uno.
 * @param onCerrar Callback invocado al descartar el diálogo modal.
 */
@Composable
fun DialogoDetalleVenta(
    venta: Venta,
    devoluciones: List<DevolucionVenta> = emptyList(),
    monedaSimbolo: String = venta.simbolo.ifBlank { "S/" },
    onCerrar: () -> Unit
) {
    val fmtFecha = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US) }
    val fechaEmisionTexto = if (venta.fechaHoraMs > 0L) fmtFecha.format(Date(venta.fechaHoraMs)) else venta.diaClave
    val simV = venta.simbolo.ifBlank { monedaSimbolo }
    val sim = simV

    Dialog(onDismissRequest = onCerrar) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, FDColors.Border),
            shadowElevation = 16.dp,
            modifier = Modifier.fillMaxWidth(0.95f).fillMaxHeight(0.88f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. CABECERA PRINCIPAL CON NÚMERO, ESTADO Y CLIENTE
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${venta.tipoComprobante}: ${venta.numeroCompleto.ifBlank { venta.id.take(8) }}",
                                style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                                color = FDColors.TextPrimary
                            )
                            BadgeEstadoVenta(venta.estado)
                        }
                        val docCliente = if (venta.cliente.numeroDocumento.isNotBlank()) " (${venta.cliente.tipoDocumento}: ${venta.cliente.numeroDocumento})" else ""
                        Text(
                            text = "Cliente: ${venta.cliente.nombre.ifBlank { "Consumidor Final" }}$docCliente · Cajero: ${venta.cajeroNombre.ifBlank { "Cajero" }} · Emitido: $fechaEmisionTexto",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )
                    }
                    IconButton(onClick = onCerrar) {
                        Icon(Icons.Default.Close, contentDescription = "Cerrar", tint = FDColors.TextSecondary)
                    }
                }

                LineaFina()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // 2. AUDITORÍA: BANNER SI LA VENTA ESTÁ ANULADA
                    if (venta.estado == Venta.ESTADO_ANULADA) {
                        BannerAnulacionVenta(venta = venta, fmtFecha = fmtFecha)
                    }

                    // 3. AUDITORÍA: BANNER SI TIENE DEVOLUCIÓN PARCIAL O TOTAL
                    val tieneDevolucion = venta.estado == Venta.ESTADO_DEVOLUCION_PARCIAL ||
                            venta.estado == Venta.ESTADO_DEVOLUCION_TOTAL ||
                            venta.totalDevueltoProrrateado > 0.0 ||
                            venta.totalDevuelto > 0.0 ||
                            venta.devolucionMotivo.isNotBlank()
                    if (tieneDevolucion && venta.estado != Venta.ESTADO_ANULADA) {
                        BannerDevolucionVenta(
                            venta = venta,
                            devoluciones = devoluciones,
                            fmtFecha = fmtFecha,
                            sim = sim
                        )
                    }

                    // 4. LÍNEAS Y COSTOS GUARDADOS AL VENDER
                    Text(
                        text = "LÍNEAS DE VENTA Y COSTOS REALES EN LA OPERACIÓN",
                        style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextTertiary
                    )

                    venta.items.forEach { item ->
                        ItemDetalleVentaCard(
                            item = item,
                            simV = simV,
                            estadoVenta = venta.estado
                        )
                    }

                    // 5. MEDIOS DE PAGO REGISTRADOS
                    DesgloseMediosPagoVenta(
                        venta = venta,
                        simV = simV
                    )
                }

                HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f))

                // 6. LIQUIDACIÓN FINANCIERA FINAL
                LiquidacionFinancieraVenta(
                    venta = venta,
                    simV = simV,
                    onCerrar = onCerrar
                )
            }
        }
    }
}
