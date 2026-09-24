package com.app.administradorfarmadon.facturacionelectronica.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDSpacing
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.facturacion.documentos.logica.FacturacionDocumentosUiState
import java.util.Locale

@Composable
fun PestanaResumen(state: FacturacionDocumentosUiState) {
    val scroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(FDSpacing.xl)
    ) {
        Text(
            text = "INDICADORES OPERATIVOS EN VIVO",
            style = FDType.Label.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextTertiary
        )

        // Tarjetas métricas (moneda e impuesto vigentes de la farmacia, nunca fijos).
        val simFiscal = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
        val etiqImp = com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder.etiquetaImpuesto(
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoCodigo,
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            TarjetaMetrica(
                titulo = "TOTAL EMITIDOS",
                valor = state.totalDocumentos.toString(),
                icono = Icons.AutoMirrored.Filled.ReceiptLong,
                color = FDColors.Primary,
                modifier = Modifier.weight(1f)
            )

            TarjetaMetrica(
                titulo = "MONTO FACTURADO",
                valor = "$simFiscal ${String.format(Locale.US, "%.2f", state.montoTotalFacturado)}",
                subtitulo = "Base: $simFiscal ${String.format(Locale.US, "%.2f", state.baseGravadaTotal)} | $etiqImp: $simFiscal ${String.format(Locale.US, "%.2f", state.igvTotal)}",
                icono = Icons.Default.Payments,
                color = FDColors.Success,
                modifier = Modifier.weight(1f)
            )

            TarjetaMetrica(
                titulo = "PENDIENTES",
                valor = state.totalPendientes.toString(),
                icono = Icons.Default.HourglassEmpty,
                color = FDColors.Warning,
                modifier = Modifier.weight(1f)
            )

            TarjetaMetrica(
                titulo = "ACEPTADOS SUNAT",
                valor = state.totalAceptados.toString(),
                icono = Icons.Default.CheckCircle,
                color = FDColors.Success,
                modifier = Modifier.weight(1f)
            )
        }

        // Desglose por tipo de documento
        Text(
            text = "DESGLOSE POR TIPO DE COMPROBANTE",
            style = FDType.Label.copy(letterSpacing = 1.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextTertiary
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            FilaConteoTipo("Boletas de Venta", state.totalBoletas, Icons.Default.Receipt, Modifier.weight(1f))
            FilaConteoTipo("Facturas Electrónicas", state.totalFacturas, Icons.Default.Business, Modifier.weight(1f))
            FilaConteoTipo("Notas de Crédito", state.totalNotasCredito, Icons.Default.RemoveCircleOutline, Modifier.weight(1f))
            FilaConteoTipo("Comunicaciones de Baja", state.totalBajas, Icons.Default.Cancel, Modifier.weight(1f))
        }

        // Explicación operativa honesta
        Surface(
            color = FDColors.Surface,
            shape = FDShapes.Medium,
            border = BorderStroke(1.dp, FDColors.Border),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(FDSpacing.xl),
                verticalArrangement = Arrangement.spacedBy(FDSpacing.sm)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Info, null, tint = FDColors.Primary)
                    Text("Acerca del ciclo de envío fiscal", style = FDType.Heading3)
                }
                Text(
                    text = "Los comprobantes generados en caja viajan a SUNAT a través del servicio oficial APISUNAT. Si no hay conexión a internet, los comprobantes quedan en cola de contingencia (PENDIENTE) y se reintentan automáticamente cuando regresa la conectividad.",
                    style = FDType.BodySmall,
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}

@Composable
fun TarjetaMetrica(
    titulo: String,
    valor: String,
    icono: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    subtitulo: String = ""
) {
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(FDSpacing.lg),
            verticalArrangement = Arrangement.spacedBy(FDSpacing.xs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(titulo, style = FDType.Label.copy(fontSize = 11.sp), color = FDColors.TextTertiary)
                Icon(icono, null, tint = color, modifier = Modifier.size(20.dp))
            }
            Text(valor, style = FDType.Heading1.copy(fontWeight = FontWeight.Black), color = FDColors.TextPrimary)
            if (subtitulo.isNotBlank()) {
                Text(subtitulo, style = FDType.Caption.copy(fontSize = 10.sp), color = FDColors.TextSecondary)
            }
        }
    }
}

@Composable
fun FilaConteoTipo(titulo: String, cantidad: Int, icono: ImageVector, modifier: Modifier = Modifier) {
    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(FDSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FDSpacing.md)
        ) {
            Icon(icono, null, tint = FDColors.Primary, modifier = Modifier.size(24.dp))
            Column {
                Text(titulo, style = FDType.Caption, color = FDColors.TextSecondary)
                Text(cantidad.toString(), style = FDType.Heading2.copy(fontWeight = FontWeight.Bold), color = FDColors.TextPrimary)
            }
        }
    }
}
