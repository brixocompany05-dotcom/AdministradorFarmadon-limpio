package com.app.administradorfarmadon.analitica_reportes.comunes.ui.componentes

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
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
import java.util.Locale

/**
 * Tarjeta de auditoría de medios de pago, importes cobrados,
 * dinero recibido y vuelto entregado.
 */
@Composable
fun DesgloseMediosPagoVenta(
    venta: Venta,
    simV: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Spacer(Modifier.height(4.dp))
        Text(
            text = "MEDIOS DE PAGO UTILIZADOS",
            style = FDType.Label.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextTertiary
        )
        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                venta.pagos.forEach { p ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "💳 ${p.nombreMetodo.ifBlank { p.tipoId }}",
                            style = FDType.BodySmall.copy(fontWeight = FontWeight.Medium),
                            color = FDColors.TextPrimary
                        )
                        Text(
                            text = "${simV} %.2f".format(Locale.US, p.monto),
                            style = FDType.BodySmall.copy(fontWeight = FontWeight.Bold),
                            color = FDColors.TextPrimary
                        )
                    }
                }
                if (venta.vuelto > 0.0 || venta.montoRecibido > 0.0) {
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        if (venta.montoRecibido > 0.0) {
                            Text(
                                text = "Recibido: ${simV} %.2f".format(Locale.US, venta.montoRecibido),
                                style = FDType.Caption.copy(fontSize = 10.sp),
                                color = FDColors.TextSecondary
                            )
                        }
                        if (venta.vuelto > 0.0) {
                            Text(
                                text = "Vuelto entregado: ${simV} %.2f".format(Locale.US, venta.vuelto),
                                style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = FDColors.Warning
                            )
                        }
                    }
                }
            }
        }
    }
}
