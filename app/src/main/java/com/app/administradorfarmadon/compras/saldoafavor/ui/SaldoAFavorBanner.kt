package com.app.administradorfarmadon.compras.saldoafavor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.compras.saldoafavor.SaldoAFavorLiquidacion
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino
import java.util.Locale

/**
 * Recuerda con calma que el proveedor nos debe dinero y ofrece aplicarlo como
 * descuento en esta factura, con la liquidación en vivo (total − saldo = a pagar).
 *
 * Usa una sola pieza de color suave (sin borde ni tarjeta dentro de tarjeta) para
 * que se lea como una nota del sistema y no como otro formulario.
 *
 * @param liquidacion Cálculo canónico del saldo a favor de esta factura.
 * @param usar Indica si la persona decidió aplicarlo.
 * @param onUsarChange Aviso al activar o desactivar el descuento.
 * @param simboloMoneda Símbolo del contrato del negocio (F3).
 * @param soloLectura Cuando es true el interruptor no responde.
 * @param modifier Modificador externo.
 */
@Composable
fun SaldoAFavorBanner(
    liquidacion: SaldoAFavorLiquidacion,
    usar: Boolean,
    onUsarChange: (Boolean) -> Unit,
    simboloMoneda: String,
    soloLectura: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (liquidacion.disponible <= 0.01) return

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(EstiloApple.acento.copy(alpha = 0.08f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.AccountBalanceWallet,
                contentDescription = null,
                tint = EstiloApple.acento,
                modifier = Modifier.size(18.dp)
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Este proveedor tiene $simboloMoneda " +
                        String.format(Locale.US, "%.2f", liquidacion.disponible) + " a favor",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "Es dinero que nos debe. Puedes usarlo como descuento en esta factura.",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                    color = FDColors.TextSecondary
                )
            }
            Switch(
                checked = usar,
                onCheckedChange = { if (!soloLectura) onUsarChange(it) },
                enabled = !soloLectura,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = EstiloApple.acento,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = FDColors.TextTertiary.copy(alpha = 0.35f),
                    uncheckedBorderColor = Color.Transparent
                )
            )
        }

        if (usar) {
            SeparadorFino()
            FilaBanner(
                etiqueta = "Total de la factura",
                valor = "$simboloMoneda " + String.format(Locale.US, "%.2f", liquidacion.totalFactura),
                colorValor = FDColors.TextPrimary
            )
            FilaBanner(
                etiqueta = "Saldo a favor aplicado",
                valor = "− $simboloMoneda " + String.format(Locale.US, "%.2f", liquidacion.aplicado),
                colorValor = EstiloApple.verde
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total a pagar",
                    style = EstiloApple.auxiliar.copy(
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = "$simboloMoneda " + String.format(Locale.US, "%.2f", liquidacion.netoAPagar),
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = EstiloApple.acento
                )
            }
            Text(
                text = "Se aplica al guardar la recepción. Si sales sin guardar, el saldo queda intacto.",
                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                color = FDColors.TextTertiary
            )
        }
    }
}

/**
 * Fila clave-valor de la liquidación del saldo a favor.
 *
 * @param etiqueta Concepto que se explica.
 * @param valor Monto ya formateado con su símbolo.
 * @param colorValor Color del monto según su papel (neutro o ahorro).
 */
@Composable
private fun FilaBanner(etiqueta: String, valor: String, colorValor: Color) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
            text = etiqueta,
            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
            color = FDColors.TextSecondary
        )
        Text(
            text = valor,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorValor
        )
    }
}
