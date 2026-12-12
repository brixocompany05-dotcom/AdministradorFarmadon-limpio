package com.app.administradorfarmadon.soporte.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.soporte.modelo.CanalesSoporteOficial

/**
 * Cabecera única de una sola línea para Soporte (Apple HIG 2026).
 *
 * Muestra directamente el título de la bandeja de chats (`Soporte`) + el
 * contador de conversaciones abiertas a la izquierda y los canales rápidos +
 * el botón `+ Nuevo chat` a la derecha.
 */
@Composable
fun BarraSoporteApple(
    casosAbiertos: Int,
    canales: CanalesSoporteOficial,
    onCanalLlamar: () -> Unit,
    onCanalWhatsApp: () -> Unit,
    onCanalEmail: () -> Unit,
    onNuevoCaso: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 14.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Soporte",
                color = EstiloApple.textoTitulo,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            if (casosAbiertos > 0) {
                Surface(
                    color = EstiloApple.acento.copy(alpha = 0.12f),
                    shape = CircleShape
                ) {
                    Text(
                        text = if (casosAbiertos == 1) "1 activo" else "$casosAbiertos activos",
                        color = EstiloApple.acento,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canales.tieneTelefono) {
                CanalSoportePilla(
                    texto = "Llamar",
                    icono = Icons.Rounded.Call,
                    onClick = onCanalLlamar
                )
            }
            if (canales.tieneWhatsapp) {
                CanalSoportePilla(
                    texto = "WhatsApp",
                    icono = null,
                    onClick = onCanalWhatsApp
                )
            }
            if (canales.tieneEmail) {
                CanalSoportePilla(
                    texto = "Correo",
                    icono = Icons.Rounded.Email,
                    onClick = onCanalEmail
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .height(38.dp)
                    .clip(CircleShape)
                    .background(EstiloApple.acento)
                    .toqueApple(onClick = onNuevoCaso)
                    .padding(horizontal = 15.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                Text(
                    text = "Nuevo chat",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CanalSoportePilla(
    texto: String,
    icono: ImageVector?,
    onClick: () -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = CircleShape,
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        modifier = Modifier
            .height(38.dp)
            .clip(CircleShape)
            .toqueApple(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (icono != null) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.textoSecundario,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = texto,
                color = EstiloApple.textoTitulo,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}
