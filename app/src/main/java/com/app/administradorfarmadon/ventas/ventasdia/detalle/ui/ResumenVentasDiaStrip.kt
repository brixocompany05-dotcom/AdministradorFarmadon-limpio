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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.configuracion.tutoriales.ui.componentes.BotonGuiaDirecta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import java.util.Locale

/**
 * Cabecera limpia estilo Apple sin tarjeta envolvente ni chips redundantes:
 * métricas compactas alineadas a la izquierda sobre el lienzo y botón Guía a la derecha.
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
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Ventas netas",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                )
                Text(
                    text = dinero(neto),
                    fontFamily = InterPremium,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = EstiloApple.textoTitulo,
                    style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
                )
            }

            Box(
                modifier = Modifier
                    .size(width = 1.dp, height = 26.dp)
                    .background(EstiloApple.bordeTarjeta.copy(alpha = 0.7f))
            )

            DatoInlineVentasDia(
                etiqueta = "Tickets",
                valor = "$operaciones"
            )
            DatoInlineVentasDia(
                etiqueta = "Ticket prom.",
                valor = dinero(ticketPromedio)
            )
            val hayDev = reembolsos > 0.0 || notasConDevolucion > 0
            DatoInlineVentasDia(
                etiqueta = if (hayDev) "Reembolsos" else "Brutas",
                valor = if (hayDev) "-${dinero(reembolsos)}" else dinero(brutas),
                valorColor = if (hayDev) EstiloApple.ambar else null
            )
        }

        BotonGuiaDirecta(tutorialId = "ventas_ver_y_reimprimir")
    }
}

/**
 * Dato secundario de la cabecera: etiqueta limpia y valor tabular, sin tarjetas.
 */
@Composable
private fun DatoInlineVentasDia(
    etiqueta: String,
    valor: String,
    modifier: Modifier = Modifier,
    valorColor: androidx.compose.ui.graphics.Color? = null
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = etiqueta,
            fontFamily = InterPremium,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium,
            color = EstiloApple.textoSecundario
        )
        Text(
            text = valor,
            fontFamily = InterPremium,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = valorColor ?: EstiloApple.textoTitulo,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum")
        )
    }
}
