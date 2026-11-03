package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Lo ya escrito, siempre a la vista mientras se elige plan.
 *
 * Es una tira de vidrio: los datos de la farmacia van separados por líneas de
 * pelo, como las filas de un panel de Ajustes, y no como un bloque de texto
 * amontonado.
 */
@Composable
fun ResumenPaso1(nombre: String, ruc: String, email: String, s: MedidaAdaptativa) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            Icons.Default.Info,
            null,
            tint = EstiloApple.grisIcono,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = nombre,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        DatoResumen(texto = ruc)
        DatoResumen(texto = email)
    }
}

/**
 * Un dato del resumen, separado de los demás por una línea vertical.
 *
 * @param texto Valor del dato.
 */
@Composable
private fun DatoResumen(texto: String) {
    if (texto.isBlank()) return
    Column(
        horizontalAlignment = Alignment.End,
        modifier = Modifier
            .padding(start = 12.dp)
    ) {
        Text(
            text = texto,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
