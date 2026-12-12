package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.TokensFarmadon

/** Primera fila del diálogo: usar el GPS del teléfono. */
@Composable
fun LazyItemScope.FilaUbicacionActual(
    isLocating: Boolean,
    onUsarUbicacion: () -> Unit
) {
    val colores = TokensFarmadon.colores
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isLocating) { onUsarUbicacion() },
        color = colores.cardElevada.copy(alpha = 0.5f),
        shape = RoundedCornerShape(12.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, colores.bordeSutil)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .background(colores.textoPrincipal.copy(alpha = 0.08f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isLocating) {
                    com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                        size = 16.dp,
                        strokeWidth = 2.dp,
                        color = colores.textoPrincipal
                    )
                } else {
                    Icon(
                        Icons.Default.MyLocation,
                        null,
                        tint = colores.textoPrincipal,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Usar mi ubicación actual",
                    style = TokensFarmadon.tipografia.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                    color = colores.textoPrincipal
                )
                Text(
                    text = "Detectar posición GPS automática",
                    style = TokensFarmadon.tipografia.cuerpoPequeno.copy(fontSize = 11.5.sp),
                    color = colores.textoSecundario
                )
            }
        }
    }
}
