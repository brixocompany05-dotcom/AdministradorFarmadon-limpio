package com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Banner de auditoría visual que destaca una venta anulada,
 * mostrando motivo, usuario responsable, fecha y nota de crédito vinculada.
 */
@Composable
fun BannerAnulacionVenta(
    venta: Venta,
    fmtFecha: SimpleDateFormat,
    modifier: Modifier = Modifier
) {
    Surface(
        color = FDColors.Error.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, FDColors.Error.copy(alpha = 0.4f)),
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
                    imageVector = Icons.Default.Cancel,
                    contentDescription = null,
                    tint = FDColors.Error,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "COMPROBANTE ANULADO (SIN EFECTO EN CAJA NI EN STOCK)",
                    style = FDType.Label.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Black),
                    color = FDColors.Error
                )
            }

            Text(
                text = "MOTIVO DE LA ANULACIÓN:",
                style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextSecondary
            )

            Surface(
                color = FDColors.Surface,
                shape = RoundedCornerShape(6.dp),
                border = BorderStroke(0.5.dp, FDColors.Error.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = venta.anulacionMotivo.ifBlank { "Sin motivo detallado registrado en el sistema" },
                    style = FDType.Body.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    modifier = Modifier.padding(10.dp)
                )
            }

            val fechaAnulacionStr = if (venta.anuladaEnMs > 0L) fmtFecha.format(Date(venta.anuladaEnMs)) else "Hora no registrada"
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Anulado por: ${venta.anuladaPorNombre.ifBlank { "Usuario del sistema" }} • $fechaAnulacionStr",
                    style = FDType.Caption.copy(fontSize = 10.5.sp),
                    color = FDColors.TextSecondary
                )
                if (venta.numeroNotaCredito.isNotBlank()) {
                    Text(
                        text = "Nota de Crédito SUNAT: ${venta.numeroNotaCredito}",
                        style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.Error
                    )
                }
            }
        }
    }
}
