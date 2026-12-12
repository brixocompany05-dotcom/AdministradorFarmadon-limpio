package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * OPCIONES DE DECISIÓN (R31) — capa UI compartida.
 *
 * Todo camino de dos o más opciones (anular o corregir, motivo, método)
 * usa estas tarjetas: fila completa, elegida con acento + palomita
 * (el color nunca va solo), cero píldoras sueltas, cero desplegables.
 * Una sola pieza para todas las hojas del punto de venta.
 */

/**
 * Tarjeta de decisión: el camino + su consecuencia en el subtítulo (ya no
 * hay tarjeta aparte de consecuencias). Elegida = acento + palomita.
 */
@Composable
fun OpcionCamino(
    titulo: String,
    subtitulo: String,
    icono: ImageVector,
    colorIcono: Color,
    seleccionado: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(14.dp),
        color = if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista,
        border = BorderStroke(
            1.dp,
            if (seleccionado) EstiloApple.acento else EstiloApple.bordeTarjeta
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        if (seleccionado) Color.White.copy(alpha = 0.22f) else EstiloApple.fondoTarjeta,
                        RoundedCornerShape(9.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (seleccionado) Color.White else colorIcono
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = titulo,
                    fontFamily = InterPremium,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (seleccionado) Color.White else EstiloApple.textoTitulo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitulo,
                    fontFamily = InterPremium,
                    fontSize = 12.5.sp,
                    fontWeight = if (seleccionado) FontWeight.Medium else FontWeight.Normal,
                    color = if (seleccionado) Color.White.copy(alpha = 0.85f) else EstiloApple.textoSecundario,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (seleccionado) {
                Spacer(Modifier.width(8.dp))
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = Color.White
                )
            }
        }
    }
}

/**
 * Opción acotada en fila completa: motivo, método o cualquier decisión de
 * lista. Elegida = acento + palomita (el color nunca va solo).
 */
@Composable
fun OpcionMotivo(
    texto: String,
    seleccionado: Boolean,
    habilitado: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = habilitado,
        shape = RoundedCornerShape(12.dp),
        color = if (seleccionado) EstiloApple.acento else EstiloApple.fondoPista,
        border = BorderStroke(0.5.dp, if (seleccionado) EstiloApple.acento else EstiloApple.bordeTarjeta),
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = texto,
                fontFamily = InterPremium,
                fontSize = 14.sp,
                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium,
                color = if (seleccionado) Color.White else EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (seleccionado) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp),
                    tint = Color.White
                )
            }
        }
    }
}
