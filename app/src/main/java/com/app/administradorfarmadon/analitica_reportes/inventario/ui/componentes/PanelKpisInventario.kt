package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun PanelKpisInventario(
    inventario: InventarioAnalytics,
    modifier: Modifier = Modifier
) {
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Alerta de Auditoría de Verdad si existen productos con stock físico pero costo S/ 0.00
        if (inventario.productosSinCostoDefinido > 0) {
            Surface(
                color = FDColors.Warning.copy(alpha = 0.08f),
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(1.dp, FDColors.Warning.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.WarningAmber,
                        contentDescription = null,
                        tint = FDColors.Warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Auditoría de Verdad: ${inventario.productosSinCostoDefinido} producto(s) tienen existencia física pero costo de compra $sim 0.00. No sumarán al valorizado hasta registrar su factura de compra o costo base.",
                        style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        color = FDColors.TextPrimary
                    )
                }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricKpiSaaS(
                titulo = "VALORIZADO TOTAL",
                valor = "${sim} %.2f".format(Locale.US, inventario.valorInventarioTotal),
                tag = "Costo Activo Total",
                modifier = Modifier.weight(1.1f)
            )
            MetricKpiSaaS(
                titulo = "EN ROTACIÓN",
                valor = "${sim} %.2f".format(Locale.US, inventario.capitalEnRotacion),
                tag = "Mercadería con Ventas",
                colorValor = FDColors.Success,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "INMOVILIZADO",
                valor = "${sim} %.2f".format(Locale.US, inventario.capitalInmovilizado),
                tag = "Dinero Sin Rotación",
                colorValor = if (inventario.capitalInmovilizado > 0) FDColors.Warning else FDColors.Success,
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "RIESGO VENCIMIENTO",
                valor = "${sim} %.2f".format(Locale.US, inventario.dineroEnRiesgoVencimiento30d),
                tag = "Pérdida Estimada (30d)",
                colorValor = if (inventario.dineroEnRiesgoVencimiento30d > 0) FDColors.Error else FDColors.Success,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
