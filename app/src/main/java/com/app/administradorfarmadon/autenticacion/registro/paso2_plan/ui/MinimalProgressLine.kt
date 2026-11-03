package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Línea de progreso del asistente con el aspecto de iOS: dos segmentos finos,
 * el ya recorrido en azul de iOS.
 */
@Composable
fun MinimalProgressLine(pasoActual: Int, s: MedidaAdaptativa) {
    Row(
        modifier = Modifier
            .widthIn(max = 300.dp)
            .fillMaxWidth()
            .padding(vertical = s.gapLarge),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        repeat(2) { index ->
            val step = index + 1
            val isActive = step <= pasoActual
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        color = if (isActive) EstiloApple.acento else EstiloApple.separador
                    )
            )
        }
    }
}
