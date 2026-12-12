package com.app.administradorfarmadon.ventas.ventasdia.listado.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Fila interactiva de Ventas del Día: escaneo de un vistazo (R31).
 *
 * - Dos líneas ordenadas: identidad + hora con el monto a la derecha; quién +
 *   método con el estado a la derecha.
 * - Sin divisor, sin chips de color, sin emoji: el único color con estado es
 *   el punto + palabra (verde completada, ámbar devolución, rojo anulada).
 * - Borde de acento del tema al seleccionada; resto neutro.
 */
@Composable
fun FilaVentaDia(
    venta: Venta,
    estaSeleccionada: Boolean,
    simboloMoneda: String,
    onClick: () -> Unit
) {
    val fmtHora = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val hora = if (venta.fechaHoraMs > 0) fmtHora.format(Date(venta.fechaHoraMs)) else "--:--"

    val (colorEstado, textoEstado) = when (venta.estado) {
        Venta.ESTADO_COMPLETADA -> EstiloApple.verde to "Completada"
        Venta.ESTADO_DEVOLUCION_PARCIAL -> EstiloApple.ambar to "Dev. parcial"
        Venta.ESTADO_DEVOLUCION_TOTAL -> EstiloApple.rojo to "Dev. total"
        Venta.ESTADO_ANULADA -> EstiloApple.rojo to "Anulada"
        else -> EstiloApple.grafito to venta.estado
    }

    // Vínculo de corrección: la fila dice con qué comprobante quedó enlazada.
    val textoEnlace = when {
        venta.reemplazadaPorNumero.isNotBlank() -> " · Reemplazada por ${venta.reemplazadaPorNumero}"
        venta.reemplazaANumero.isNotBlank() -> " · Reemplaza a ${venta.reemplazaANumero}"
        else -> ""
    }

    // Método predominante: icono de trazo fino + texto neutral. Sin emoji, sin fondo de color.
    val metodoPredominante = venta.pagos.firstOrNull()?.nombreMetodo?.lowercase(Locale.getDefault()) ?: "efectivo"
    val (iconoMetodo, labelMetodo) = when {
        metodoPredominante.contains("yape") -> Icons.Default.PhoneAndroid to "Yape QR"
        metodoPredominante.contains("plin") -> Icons.Default.PhoneAndroid to "Plin QR"
        metodoPredominante.contains("tarjeta") || metodoPredominante.contains("pos") -> Icons.Default.CreditCard to "Tarjeta"
        metodoPredominante.contains("transferencia") -> Icons.Default.Payments to "Transferencia"
        else -> Icons.Default.Payments to (venta.pagos.firstOrNull()?.nombreMetodo ?: "Efectivo")
    }

    Surface(
        onClick = onClick,
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            width = if (estaSeleccionada) 1.5.dp else 0.5.dp,
            color = if (estaSeleccionada) EstiloApple.acento else EstiloApple.bordeTarjeta
        ),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Fila 1: identidad + hora | monto anclado a la derecha
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EstiloApple.fondoPista,
                        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                    ) {
                        Text(
                            text = "${venta.tipoComprobante.uppercase()} ${venta.numeroCompleto}".trim(),
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp,
                            color = EstiloApple.textoTitulo,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = hora,
                        fontFamily = InterPremium,
                        fontSize = 11.5.sp,
                        color = EstiloApple.textoSecundario
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = "$simboloMoneda ${String.format(Locale.US, "%.2f", venta.total)}",
                    fontFamily = InterPremium,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp,
                    color = EstiloApple.textoTitulo
                )
            }

            // Fila 2: quién + método | estado
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = iconoMetodo,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = EstiloApple.textoSecundario
                    )
                    Text(
                        text = "${venta.cliente.nombre.ifBlank { "Consumidor Final" }} · $labelMetodo$textoEnlace",
                        fontFamily = InterPremium,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Medium,
                        color = EstiloApple.textoSecundario,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .background(colorEstado, CircleShape)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = textoEstado,
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorEstado
                )
            }
        }
    }
}
