package com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes

import androidx.compose.foundation.background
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MetricKpiSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de KPIs ejecutivos de valorización y capital en inventario (Enterprise SaaS 2026).
 *
 * @param inventario Métricas consolidadas del inventario.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun PanelKpisInventario(
    inventario: InventarioAnalytics,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Alerta de Auditoría de Verdad si existen productos con stock físico pero costo S/ 0.00
        if (inventario.productosSinCostoDefinido > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.ambar.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Auditoría de verdad: ${inventario.productosSinCostoDefinido} producto(s) tienen existencia física pero costo de compra $sim 0.00. No sumarán al valorizado hasta registrar su factura de compra o costo base.",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextPrimary
                )
            }
        }

        // Solo las dos cifras que los bloques de abajo NO repiten: el dinero
        // inmovilizado y el riesgo de vencimiento son protagonistas de sus
        // propios bloques.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            MetricKpiSaaS(
                titulo = "Valorizado total",
                valor = "${sim} %.2f".format(Locale.US, inventario.valorInventarioTotal),
                tag = "Costo activo de la mercadería",
                modifier = Modifier.weight(1f)
            )
            MetricKpiSaaS(
                titulo = "En rotación",
                valor = "${sim} %.2f".format(Locale.US, inventario.capitalEnRotacion),
                tag = "Mercadería que se está vendiendo",
                colorValor = EstiloApple.verde,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
