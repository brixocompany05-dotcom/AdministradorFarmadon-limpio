package com.app.administradorfarmadon.ventas.compartido.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

/**
 * Celda valor + etiqueta para tiras ejecutivas (solo pinta).
 */
@Composable
fun DatoStrip(
    valor: String,
    etiqueta: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            valor,
            style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
            color = FDColors.TextPrimary,
            maxLines = 1
        )
        Text(
            etiqueta,
            style = FDType.Label.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextTertiary,
            maxLines = 1
        )
    }
}
