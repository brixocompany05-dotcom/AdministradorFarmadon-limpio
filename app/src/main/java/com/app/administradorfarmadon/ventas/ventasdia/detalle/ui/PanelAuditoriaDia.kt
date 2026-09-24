package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDShapes
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

/**
 * Panel de auditoría rápida del día: anuladas, devoluciones y descuentos.
 * Permite desplegar información explicativa para el supervisor o cajero.
 */
@Composable
fun PanelAuditoriaDia(
    anuladas: Int,
    devoluciones: Int,
    reembolsos: Double,
    descuentos: Double,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    var abierto by remember { mutableStateOf(false) }
    fun dinero(v: Double) = "$simboloMoneda ${String.format(Locale.US, "%.2f", v)}"

    Surface(
        color = FDColors.Surface,
        shape = FDShapes.Medium,
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { abierto = !abierto },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Hoy: $anuladas anuladas · $devoluciones devoluciones (${dinero(reembolsos)}) · ${dinero(descuentos)} en descuentos",
                    style = FDType.Body.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    if (abierto) "Ocultar" else "Ver",
                    style = FDType.Caption.copy(fontWeight = FontWeight.Bold, color = FDColors.Primary)
                )
            }
            if (abierto) {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Las anuladas devuelven stock a sus lotes; las devoluciones salen por nota de crédito. Si algo no cuadra, revisa quién firmó cada una en su detalle.",
                    style = FDType.Caption.copy(fontSize = 11.sp),
                    color = FDColors.TextSecondary
                )
            }
        }
    }
}
