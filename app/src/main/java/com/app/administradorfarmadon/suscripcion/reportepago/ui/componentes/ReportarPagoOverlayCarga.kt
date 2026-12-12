package com.app.administradorfarmadon.suscripcion.reportepago.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Velo de espera mientras la constancia se envía a BRIXO.
 *
 * Cubre la hoja para que la persona no toque dos veces ni cierre a medias.
 *
 * @param modifier ajustes de posición y tamaño.
 */
@Composable
fun ReportarPagoOverlayCarga(
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                color = Color.White,
                size = 36.dp,
                strokeWidth = 3.dp
            )
            Text(
                text = "Enviando constancia...",
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
