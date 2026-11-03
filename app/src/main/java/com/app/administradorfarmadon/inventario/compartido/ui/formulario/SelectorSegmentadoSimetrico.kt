package com.app.administradorfarmadon.inventario.compartido.ui.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SegmentoAppleControl

/**
 * Control Segmentado tipo Píldora Ejecutiva (1 Toque) compartido para Crear y Editar Producto.
 */
@Composable
fun SelectorSegmentadoSimetrico(
    label: String,
    opcionA: String,
    opcionB: String,
    seleccionadoEsB: Boolean,
    onSeleccionChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isModified: Boolean = false
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label.uppercase(),
                style = FDType.Label.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextSecondary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (isModified) {
                Text(
                    text = "EDITADO",
                    style = FDType.Caption.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = FDColors.Warning
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Control segmentado de iOS: una pista gris con el segmento elegido
        // encima en blanco.
        SegmentoAppleControl(
            segmentos = listOf(
                SegmentoApple("A", opcionA),
                SegmentoApple("B", opcionB)
            ),
            seleccionado = if (seleccionadoEsB) "B" else "A",
            onSeleccion = { clave -> onSeleccionChange(clave == "B") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
