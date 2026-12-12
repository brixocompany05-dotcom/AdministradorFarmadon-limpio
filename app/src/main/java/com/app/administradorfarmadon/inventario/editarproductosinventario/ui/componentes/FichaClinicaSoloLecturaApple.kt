package com.app.administradorfarmadon.inventario.editarproductosinventario.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.logica.CondicionVenta
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.editarproductosinventario.logica.EditarProductoUiState

/**
 * Ficha clínica de solo lectura para un producto que ya tiene stock o historial.
 *
 * Cuando existencias o movimientos ya dependen de estos datos, cambiar el
 * principio, la concentración o la forma convertiría el stock de un medicamento
 * en otro sin un movimiento real. La pantalla muestra la información completa,
 * pero sin controles editables: no hay lápiz, X, búsqueda ni “agregar”.
 *
 * @param state Estado de la ficha en edición.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun FichaClinicaSoloLecturaApple(
    state: EditarProductoUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ficha clínica y farmacológica",
            style = FDType.Label.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = FDColors.TextPrimary
            )
        )

        state.motivoBloqueoClinico?.let { motivo ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = EstiloApple.ambar.copy(alpha = 0.12f),
                border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = EstiloApple.ambar,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = motivo,
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.ambar
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        FilaClinicaSoloLectura(
            etiqueta = "Principio activo",
            valor = state.principioActivo.ifBlank { "—" }
        )
        state.principiosActivosAdicionales.forEach { principio ->
            FilaClinicaSoloLectura(
                etiqueta = "Principio adicional",
                valor = listOf(principio.nombre, principio.concentracion)
                    .filter { it.isNotBlank() }
                    .joinToString(" · ")
                    .ifBlank { "—" }
            )
        }
        FilaClinicaSoloLectura(
            etiqueta = "Concentración",
            valor = state.concentracionFarmaceutica.ifBlank { "—" }
        )
        FilaClinicaSoloLectura(
            etiqueta = "Forma farmacéutica",
            valor = state.formaFarmaceutica.ifBlank { "—" }
        )
        FilaClinicaSoloLectura(
            etiqueta = "Laboratorio",
            valor = state.laboratorio.ifBlank { "—" }
        )
        FilaClinicaSoloLectura(
            etiqueta = "Registro sanitario",
            valor = state.registroSanitario.ifBlank { "—" }
        )
        FilaClinicaSoloLectura(
            etiqueta = "Condición de venta",
            valor = CondicionVenta.desdeClave(state.clasificacionControl)?.etiqueta ?: "—"
        )
        FilaClinicaSoloLectura(
            etiqueta = "Régimen comercial",
            valor = when (state.condicionComercial.trim().uppercase()) {
                "COMERCIAL" -> "Comercial"
                "GENERICO" -> "Genérico"
                else -> "—"
            }
        )
        FilaClinicaSoloLectura(
            etiqueta = "Cadena de frío",
            valor = if (state.esRefrigerado) "Sí, requiere refrigeración" else "No"
        )
    }
}

/**
 * Aviso para una ficha clínica antigua incompleta que se está reparando.
 *
 * No es una ficha normal: faltan datos obligatorios. Se permite completarlos
 * aunque el producto tenga stock, pero el tipo no cambia y no se pueden quitar
 * principios. El aviso lo dice antes de que la persona toque nada.
 *
 * @param modifier Modificador del contenedor.
 */
@Composable
fun AvisoFichaClinicaPorCompletarApple(
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = EstiloApple.ambar.copy(alpha = 0.12f),
        border = BorderStroke(0.5.dp, EstiloApple.ambar.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = EstiloApple.ambar,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Ficha antigua incompleta: completa los datos que faltan. El stock no se toca; revisa los datos que ya existan antes de guardar.",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.ambar
                ),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Una fila etiqueta + valor de la ficha clínica bloqueada.
 *
 * @param etiqueta Nombre del dato.
 * @param valor Valor ya resuelto para mostrar; nunca se inventa.
 */
@Composable
private fun FilaClinicaSoloLectura(
    etiqueta: String,
    valor: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(
            thickness = 0.5.dp,
            color = FDColors.Border.copy(alpha = 0.6f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Text(
                text = etiqueta,
                style = FDType.BodySmall.copy(
                    fontSize = 12.sp,
                    color = FDColors.TextSecondary
                ),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = valor,
                style = FDType.Body.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = FDColors.TextPrimary
                ),
                textAlign = TextAlign.End,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
