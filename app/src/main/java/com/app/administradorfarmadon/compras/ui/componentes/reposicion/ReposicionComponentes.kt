package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.disenotemaapp.ui.recordarMedidaAdaptativa

/** Anchos de columna de la tabla de productos (una sola fuente: cabecera y filas). */
internal val AnchoColStock = 132.dp
internal val AnchoColEnCamino = 96.dp
internal val AnchoColPrecio = 104.dp
internal val AnchoColPedir = 172.dp

@Composable
fun MetricItemReposicion(label: String, value: String, color: Color) {
    val s = recordarMedidaAdaptativa()
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = FDType.Label.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = FDColors.TextTertiary
        )
        Text(
            text = value,
            style = FDType.Numeric.copy(fontSize = 15.sp, fontWeight = FontWeight.Black),
            color = color
        )
    }
}

/**
 * Botón redondo − / + del catálogo (una sola línea por producto).
 * Responde al instante: jamás espera al servidor (el número se confirma solo
 * por debajo y si algo falla se avisa con mensaje, sin congelar la mano).
 */
@Composable
fun BotonMasMenos(
    icono: ImageVector,
    habilitado: Boolean,
    onClick: () -> Unit,
    s: MedidaAdaptativa
) {
    // Eco táctil inmediato: el botón se hunde al dedo sin esperar el repintado.
    val interaccion = remember { MutableInteractionSource() }
    val presionado by interaccion.collectIsPressedAsState()
    val escala by animateFloatAsState(
        targetValue = if (presionado) 0.86f else 1f,
        label = "BotonMasMenosPresion"
    )
    Surface(
        color = FDColors.SurfaceElevated,
        shape = RoundedCornerShape(s.radiusInput * 0.55f),
        border = BorderStroke(s.borderWidth * 0.8f, FDColors.Border),
        modifier = Modifier
            .size(s.btnMediumH)
            .graphicsLayer(scaleX = escala, scaleY = escala)
            .clickable(
                interactionSource = interaccion,
                indication = null,
                enabled = habilitado,
                onClick = onClick
            )
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = if (habilitado) FDColors.TextPrimary else FDColors.TextTertiary,
                modifier = Modifier.size(s.iconSmall)
            )
        }
    }
}
