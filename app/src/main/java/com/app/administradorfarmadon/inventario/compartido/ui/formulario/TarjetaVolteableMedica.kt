package com.app.administradorfarmadon.inventario.compartido.ui.formulario

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Una sola carta que voltea según los campos del producto.
 * Sin preguntas, sin No/Sí: de un lado producto común, del otro médico.
 * Compartida por Crear y Editar producto para mantener simetría UI exacta (R13).
 */
@Composable
fun TarjetaVolteableMedica(
    esMedicamento: Boolean,
    brillaIa: Boolean,
    modifier: Modifier = Modifier
) {
    val rotacion by animateFloatAsState(
        targetValue = if (esMedicamento) 180f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "VolteoMedica"
    )
    val densidad = LocalDensity.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    rotationY = rotacion
                    cameraDistance = 12f * densidad.density
                }
        ) {
            if (rotacion <= 90f) {
                CaraVolteable(
                    esMedicamento = false,
                    brillaIa = brillaIa && !esMedicamento
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f }
                ) {
                    CaraVolteable(
                        esMedicamento = true,
                        brillaIa = brillaIa && esMedicamento
                    )
                }
            }
        }
    }
}

@Composable
private fun CaraVolteable(
    esMedicamento: Boolean,
    brillaIa: Boolean
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (brillaIa) FDColors.IaDesde.copy(alpha = 0.08f) else EstiloApple.fondoPista,
        border = if (brillaIa) BorderStroke(
            2.dp,
            Brush.horizontalGradient(listOf(FDColors.IaDesde, FDColors.IaHasta))
        ) else BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (esMedicamento) Icons.Outlined.Medication else Icons.Outlined.ShoppingBag,
                contentDescription = null,
                tint = if (brillaIa) FDColors.IaDesde else FDColors.TextSecondary,
                modifier = Modifier.size(20.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (esMedicamento) "PRODUCTO MÉDICO" else "PRODUCTO COMÚN",
                    style = FDType.Label.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (brillaIa) FDColors.IaDesde else FDColors.TextPrimary
                    )
                )
                Text(
                    text = if (brillaIa) "Puesto por la IA, revísalo" else "Se define por sus campos",
                    style = FDType.Caption.copy(fontSize = 10.5.sp, color = FDColors.TextTertiary)
                )
            }
        }
    }
}
