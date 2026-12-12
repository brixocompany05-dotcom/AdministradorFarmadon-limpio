package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Tienda elegir (directorio de sedes) con el aspecto moderno de iPadOS.
 *
 * Cada sede es una tarjeta viva y elegante: monograma con la inicial,
 * nombre con jerarquía, estado en una palabra con su punto y, en quieto,
 * dirección y series. Sin chevron ni lista de hairlines: la persona elige
 * la tienda de un vistazo y abre su expediente.
 *
 * @param sucursal Datos reales de la sede.
 * @param estaSeleccionada true si es la sede abierta en el panel derecho.
 * @param onClick Aviso al tocar la tarjeta.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalItemCard(
    sucursal: Sucursal,
    estaSeleccionada: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorPuntoEstado = if (sucursal.activa) EstiloApple.verde else EstiloApple.ambar
    val textoEstado = if (sucursal.activa) "Operando" else "Mantenimiento"

    Surface(
        color = if (estaSeleccionada) {
            EstiloApple.acento.copy(alpha = 0.06f)
        } else {
            EstiloApple.fondoTarjeta
        },
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            0.5.dp,
            if (estaSeleccionada) {
                EstiloApple.acento.copy(alpha = 0.5f)
            } else {
                EstiloApple.bordeTarjeta
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(EstiloApple.radioTarjeta))
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Monograma con la inicial: identidad de la tienda sin decoración.
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (estaSeleccionada) EstiloApple.acento else EstiloApple.fondoPista),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = sucursal.nombre.take(1).uppercase().ifBlank { "S" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (estaSeleccionada) androidx.compose.ui.graphics.Color.White else EstiloApple.textoTitulo
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = sucursal.nombre,
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                // El estado va en su propia línea: con la barra lateral abierta
                // el nombre ya no compite por el ancho con "Mantenimiento" y
                // se puede leer completo (R31).
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorPuntoEstado)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = textoEstado,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextSecondary
                    )
                    if (sucursal.esPrincipal) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Principal",
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = EstiloApple.acento,
                            maxLines = 1
                        )
                    }
                }

                Text(
                    text = sucursal.direccion.ifBlank { "Sin dirección" },
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (sucursal.serieBoleta.isNotBlank()) {
                    Text(
                        text = "Serie ${sucursal.serieBoleta} · ${sucursal.serieFactura} · ${sucursal.serieNotaCreditoBoleta} · ${sucursal.serieNotaCreditoFactura}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
