package com.app.administradorfarmadon.analitica_reportes.compras.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes.TabPagosFacturaCompra
import com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes.TabProductosFacturaCompra
import com.app.administradorfarmadon.configuracion.preferencias_sistema.teclado.ui.AplicarBloqueoTecladoVentana
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.componentes.FDBotonPrimario
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.util.Locale

/**
 * Diálogo Modal de Inspección Profunda de Factura de Compra (Enterprise SaaS).
 *
 * Arquitectura modular y limpia:
 *  1. Cabecera con datos fiscales del comprobante y proveedor emisor.
 *  2. Resumen financiero contable (Total, Base imponible, IGV 18%, Abonado y Saldo).
 *  3. Pestaña de Productos ([TabProductosFacturaCompra]).
 *  4. Pestaña de Pagos y Abonos ([TabPagosFacturaCompra]).
 */
@Composable
fun DialogoDetalleFacturaCompra(
    factura: FacturaCompra,
    onDismiss: () -> Unit
) {
    val s = recordarMedidaAdaptativa()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val isKeyboardVisible = WindowInsets.ime.getBottom(density) > 0

    BackHandler(enabled = true) {
        if (isKeyboardVisible) {
            keyboardController?.hide()
            focusManager.clearFocus(force = true)
        } else {
            onDismiss()
        }
    }

    var tabSeleccionado by remember { mutableIntStateOf(0) } // 0 = Productos, 1 = Pagos y Abonos

    val esContado = factura.esContado
    val esPagada = factura.esTotalmentePagada
    val saldoRestante = factura.saldoPendienteReal
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }

    val colorEstado = when {
        factura.esAnulada -> FDColors.Error
        esPagada -> FDColors.Success
        factura.totalAbonadoReal > 0.01 -> FDColors.Primary
        else -> FDColors.Warning
    }

    val textoEstado = when {
        factura.esAnulada -> "ANULADA"
        esPagada -> if (esContado) "CONTADO · PAGADA" else "CRÉDITO · LIQUIDADA"
        factura.totalAbonadoReal > 0.01 -> "ABONO PARCIAL"
        else -> "PENDIENTE DE PAGO"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        AplicarBloqueoTecladoVentana()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FDColors.Background.copy(alpha = 0.65f))
                .windowInsetsPadding(WindowInsets.systemBars)
                .imePadding()
                .padding(s.padCard),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, FDColors.Border.copy(alpha = 0.6f)),
                modifier = Modifier
                    .widthIn(max = 880.dp)
                    .fillMaxWidth(0.92f)
                    .fillMaxHeight(0.92f)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    // ── 1. CABECERA DEL COMPROBANTE ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(FDColors.Primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = FDColors.Primary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column {
                                val tipoDocStr = factura.tipoDoc.ifBlank { "FACTURA" }.uppercase()
                                val numDocStr = factura.numeroFactura.ifBlank {
                                    if (factura.serie.isNotBlank()) "${factura.serie}-${factura.correlativo}" else "Sin N°"
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "$tipoDocStr $numDocStr",
                                        style = FDType.Heading1.copy(fontSize = 17.sp, fontWeight = FontWeight.Black),
                                        color = FDColors.TextPrimary
                                    )
                                    Surface(
                                        color = colorEstado.copy(alpha = 0.12f),
                                        shape = RoundedCornerShape(4.dp),
                                        border = BorderStroke(1.dp, colorEstado.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = textoEstado,
                                            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                            color = colorEstado,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append(factura.proveedorNombre.ifBlank { "Proveedor Sin Especificar" })
                                        if (factura.rucProveedor.isNotBlank()) append(" · RUC: ${factura.rucProveedor}")
                                    },
                                    style = FDType.BodySmall.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                                    color = FDColors.TextSecondary
                                )
                                val fEmision = factura.fechaEmision.ifBlank { "—" }
                                val fReg = factura.fechaRegistro.ifBlank { "—" }
                                Text(
                                    text = "Emisión Papel: $fEmision · Recepción Almacén: $fReg",
                                    style = FDType.Caption.copy(fontSize = 10.5.sp),
                                    color = FDColors.TextTertiary
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Cerrar",
                                tint = FDColors.TextSecondary
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    // ── 2. RESUMEN FINANCIERO / CONTABLE (KPIs en vivo) ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        KpiFacturaMini(
                            titulo = "TOTAL FACTURA",
                            valor = "${sim} %.2f".format(Locale.US, factura.totalPapel),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.weight(1.1f)
                        )
                        KpiFacturaMini(
                            titulo = "BASE IMPONIBLE",
                            valor = "${sim} %.2f".format(Locale.US, factura.montoBaseCalculado),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiFacturaMini(
                            titulo = com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder.etiquetaImpuesto(
                                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoCodigo,
                                com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
                            ),
                            valor = "${sim} %.2f".format(Locale.US, factura.montoIgvCalculado),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiFacturaMini(
                            titulo = "MONTO ABONADO",
                            valor = "${sim} %.2f".format(Locale.US, factura.totalAbonadoReal),
                            color = if (factura.totalAbonadoReal > 0.01) FDColors.Success else FDColors.TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        KpiFacturaMini(
                            titulo = "SALDO PENDIENTE",
                            valor = "${sim} %.2f".format(Locale.US, saldoRestante),
                            color = if (saldoRestante > 0.01) FDColors.Warning else FDColors.Success,
                            modifier = Modifier.weight(1.1f)
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    // ── 3. PESTAÑAS MODERNAS (*UNDERLINE TABS*) ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        TabUnderlineItem(
                            texto = "PRODUCTOS FACTURADOS",
                            conteo = factura.items.size,
                            seleccionado = tabSeleccionado == 0,
                            onClick = { tabSeleccionado = 0 },
                            modifier = Modifier.weight(1f)
                        )
                        TabUnderlineItem(
                            texto = "MODALIDAD DE PAGO Y ABONOS",
                            conteo = factura.abonos.size,
                            seleccionado = tabSeleccionado == 1,
                            onClick = { tabSeleccionado = 1 },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.4f), thickness = 1.dp)

                    Spacer(Modifier.height(10.dp))

                    // ── 4. CONTENIDO SEGÚN PESTAÑA (SCROLLABLE) ──
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (tabSeleccionado == 0) {
                            TabProductosFacturaCompra(factura = factura)
                        } else {
                            TabPagosFacturaCompra(factura = factura)
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // ── 5. PIE DEL DIÁLOGO ──
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FDBotonPrimario(
                            texto = "CERRAR DETALLE",
                            onClick = onDismiss,
                            modifier = Modifier.height(40.dp).width(160.dp)
                        )
                    }
                }
            }
        }
    }
}

// ═════════════════════════════════════════════════════════════════════════════
// COMPONENTES AUXILIARES: KPI MINI Y PESTAÑA UNDERLINE
// ═════════════════════════════════════════════════════════════════════════════

@Composable
private fun KpiFacturaMini(
    titulo: String,
    valor: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.InputBackground.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(0.6.dp, FDColors.Border.copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = titulo,
                style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextTertiary,
                maxLines = 1
            )
            Text(
                text = valor,
                style = FDType.Numeric.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Black),
                color = color,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TabUnderlineItem(
    texto: String,
    conteo: Int,
    seleccionado: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clickable(onClick = onClick)
            .padding(bottom = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = texto,
                style = FDType.Heading2.copy(
                    fontSize = 12.sp,
                    fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (seleccionado) FDColors.Primary else FDColors.TextSecondary
            )
            Surface(
                color = if (seleccionado) FDColors.Primary.copy(alpha = 0.12f) else FDColors.SurfaceElevated,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "[ $conteo ]",
                    style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                    color = if (seleccionado) FDColors.Primary else FDColors.TextTertiary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .height(2.5.dp)
                .fillMaxWidth(if (seleccionado) 0.9f else 0f)
                .background(if (seleccionado) FDColors.Primary else Color.Transparent, CircleShape)
        )
    }
}
