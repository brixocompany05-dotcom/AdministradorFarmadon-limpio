package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HealthAndSafety
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import compose.icons.FeatherIcons
import compose.icons.feathericons.RotateCcw
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Reglas esenciales de devoluciones y cambios en 3 decisiones claras.
 * La protección sanitaria de farmacia (cajas abiertas, cadena de frío y recetas a merma)
 * opera de manera automática sin abrumar con múltiples interruptores técnicos.
 */
@Composable
fun SeccionDevoluciones(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    val diasActual = state.plazoDevolucionDiasStr.toIntOrNull() ?: 0
    val opcionesDiasBase = listOf(1, 7, 15, 30, 0)
    val opcionesDias = if (diasActual in opcionesDiasBase) opcionesDiasBase else (opcionesDiasBase + diasActual)

    val topeActual = state.montoTopeDevolucionSinAuthStr.toDoubleOrNull() ?: 0.0
    val modoAprobacionActual = when {
        state.exigirAutorizacionEncargadoDev -> "SIEMPRE"
        topeActual > 0.0 && kotlin.math.abs(topeActual - 50.0) < 0.01 -> "50"
        topeActual > 0.0 && kotlin.math.abs(topeActual - 100.0) < 0.01 -> "100"
        topeActual > 0.0 -> "CUSTOM"
        else -> "LIBRE"
    }

    TarjetaContenedorSeccion(
        icono = FeatherIcons.RotateCcw,
        titulo = "Devoluciones y cambios",
        descripcion = "Plazo máximo, cambio de producto y quién puede aprobar."
    ) {
        PildorasOpcionPos(
            pregunta = "¿Hasta cuántos días después aceptas devoluciones?",
            opciones = opcionesDias.map { dias ->
                dias to when (dias) {
                    1 -> "Solo hoy"
                    0 -> "Siempre"
                    else -> "$dias días"
                }
            },
            seleccionada = diasActual,
            onSeleccionar = { dias -> viewModel.onPlazoDevolucionDiasChange(dias.toString()) }
        )

        TarjetaSwitchInteractiva(
            titulo = "Permitir cambiar por otro producto",
            descripcion = "Permite intercambiar un producto de la boleta por otro igual o distinto.",
            checked = state.permitirCambioProducto,
            onCheckedChange = { viewModel.onPermitirCambioProductoDevChange(it) }
        )

        if (state.permitirCambioProducto) {
            TarjetaSwitchInteractiva(
                titulo = "Permitir cambio por producto de menor precio (devolviendo diferencia)",
                descripcion = if (state.permitirCambioMenorValorConVuelto) {
                    "Si el cliente lleva algo más barato, se le puede devolver la diferencia en efectivo o billetera."
                } else {
                    "Solo se aceptan cambios de igual o mayor valor. Si lleva algo más barato, el POS lo bloquea."
                },
                checked = state.permitirCambioMenorValorConVuelto,
                onCheckedChange = { viewModel.onPermitirCambioMenorValorDevChange(it) }
            )
        }

        val opcionesAprobacion = buildList {
            add("LIBRE" to "Cualquier cajero")
            add("50" to "Hasta S/ 50 sin encargado")
            add("100" to "Hasta S/ 100 sin encargado")
            if (modoAprobacionActual == "CUSTOM") {
                add("CUSTOM" to "Hasta S/ ${topeActual.toInt()} sin encargado")
            }
            add("SIEMPRE" to "Siempre con encargado")
        }

        PildorasOpcionPos(
            pregunta = "¿Quién puede aprobar una devolución?",
            opciones = opcionesAprobacion,
            seleccionada = modoAprobacionActual,
            onSeleccionar = { modo ->
                when (modo) {
                    "LIBRE" -> viewModel.seleccionarAprobacionDevolucion(false, 0.0)
                    "50" -> viewModel.seleccionarAprobacionDevolucion(false, 50.0)
                    "100" -> viewModel.seleccionarAprobacionDevolucion(false, 100.0)
                    "SIEMPRE" -> viewModel.seleccionarAprobacionDevolucion(true, 0.0)
                }
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.verde.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.HealthAndSafety,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Seguridad sanitaria automática: empaques abiertos, cadena de frío y recetas no regresan a la venta; los reembolsos priorizan el mismo medio de pago.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextSecondary
            )
        }
    }
}
