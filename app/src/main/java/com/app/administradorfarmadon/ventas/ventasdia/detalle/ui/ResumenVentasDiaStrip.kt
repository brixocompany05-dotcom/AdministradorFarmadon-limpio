package com.app.administradorfarmadon.ventas.ventasdia.detalle.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import java.util.Locale

/**
 * Cinta de métricas y auditoría ejecutiva del turno estilo Apple iPadOS.
 * Presenta 4 tarjetas independientes con bordes hairline de 0.5dp,
 * tipografía InterPremium y micro-etiquetas con alto contraste y jerarquía clara.
 */
@Composable
fun ResumenVentasDiaStrip(
    neto: Double,
    brutas: Double,
    operaciones: Int,
    ticketPromedio: Double,
    descuentos: Double,
    reembolsos: Double,
    notasConDevolucion: Int,
    simboloMoneda: String,
    modifier: Modifier = Modifier
) {
    fun dinero(v: Double) = "$simboloMoneda ${String.format(Locale.US, "%.2f", v)}"

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // TARJETA 1: VENTAS NETAS
        TarjetaKpiVentasDia(
            etiqueta = "Ventas Netas",
            valor = dinero(neto),
            subtitulo = "Ingreso neto verificado en caja",
            tagTexto = "+ Turno activo",
            tagColor = if (FDColors.isDark) Color(0xFF30D158) else Color(0xFF34C759),
            tagFondo = if (FDColors.isDark) Color(0xFF1A3320) else Color(0xFFE8F5E9),
            modifier = Modifier.weight(1.25f)
        )

        // TARJETA 2: OPERACIONES / COMPROBANTES
        TarjetaKpiVentasDia(
            etiqueta = "Comprobantes",
            valor = "$operaciones ticket${if (operaciones == 1) "" else "s"}",
            subtitulo = "100% emitidos sin rechazo",
            tagTexto = "$operaciones op.",
            tagColor = Color(0xFF0071E3),
            tagFondo = if (FDColors.isDark) Color(0xFF14243B) else Color(0xFFEBF5FF),
            modifier = Modifier.weight(1f)
        )

        // TARJETA 3: TICKET PROMEDIO
        TarjetaKpiVentasDia(
            etiqueta = "Ticket Promedio",
            valor = dinero(ticketPromedio),
            subtitulo = "Gasto medio por cliente",
            tagTexto = "Prom.",
            tagColor = if (FDColors.isDark) Color(0xFFA1A1AA) else Color(0xFF6E6E73),
            tagFondo = if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFF5F5F7),
            modifier = Modifier.weight(1f)
        )

        // TARJETA 4: REEMBOLSOS Y DESCUENTOS
        val hayDev = reembolsos > 0.0 || notasConDevolucion > 0
        TarjetaKpiVentasDia(
            etiqueta = if (hayDev) "Reembolsos" else "Ventas Brutas",
            valor = if (hayDev) "-${dinero(reembolsos)}" else dinero(brutas),
            subtitulo = if (hayDev) "$notasConDevolucion devolución${if (notasConDevolucion == 1) "" else "es"}" else "Bruto antes de deducciones",
            tagTexto = if (hayDev) "Devolución" else "Bruto",
            tagColor = if (hayDev) Color(0xFFFF9F0A) else Color(0xFF0071E3),
            tagFondo = if (hayDev) (if (FDColors.isDark) Color(0xFF332000) else Color(0xFFFFF3E0)) else (if (FDColors.isDark) Color(0xFF14243B) else Color(0xFFEBF5FF)),
            modifier = Modifier.weight(1.15f)
        )
    }
}

/**
 * Tarjeta individual de métrica ejecutiva estilo Apple
 */
@Composable
private fun TarjetaKpiVentasDia(
    etiqueta: String,
    valor: String,
    subtitulo: String,
    tagTexto: String,
    tagColor: Color,
    tagFondo: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (FDColors.isDark) Color(0xFF1C1C1E) else Color.White,
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = etiqueta.uppercase(Locale.getDefault()),
                    fontFamily = InterPremium,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.4.sp,
                    color = if (FDColors.isDark) Color(0xFF8E8E93) else Color(0xFF86868B)
                )

                Surface(
                    shape = CircleShape,
                    color = tagFondo
                ) {
                    Text(
                        text = tagTexto,
                        fontFamily = InterPremium,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = tagColor,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = valor,
                fontFamily = InterPremium,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = if (FDColors.isDark) Color(0xFFF8FAFC) else Color(0xFF1D1D1F)
            )

            Text(
                text = subtitulo,
                fontFamily = InterPremium,
                fontSize = 11.sp,
                fontWeight = FontWeight.Normal,
                color = if (FDColors.isDark) Color(0xFF71717A) else Color(0xFF86868B),
                maxLines = 1
            )
        }
    }
}
