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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import compose.icons.FeatherIcons
import compose.icons.feathericons.Percent
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigViewModel
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/**
 * Reglas visuales de descuentos en mostrador mediante píldoras y cápsula − / + (R31).
 */
@Composable
fun SeccionDescuentos(
    state: PosConfigUiState,
    viewModel: PosConfigViewModel
) {
    val pctActual = (state.maxPctStr.toDoubleOrNull()?.toInt() ?: 0).coerceIn(0, 100)
    val montoActual = state.maxMontoStr.toDoubleOrNull() ?: 0.0

    val opcionesPctBase = listOf(0, 5, 10, 15, 20)
    val opcionesPct = if (pctActual in opcionesPctBase) opcionesPctBase else (opcionesPctBase + pctActual).sorted()

    val opcionesMontoBase = listOf(0.0, 20.0, 50.0, 100.0)
    val opcionesMonto = if (montoActual <= 0.0 || opcionesMontoBase.any { kotlin.math.abs(it - montoActual) < 0.01 }) {
        opcionesMontoBase
    } else {
        (opcionesMontoBase + montoActual).sorted()
    }

    TarjetaContenedorSeccion(
        icono = FeatherIcons.Percent,
        titulo = "Descuentos en mostrador",
        descripcion = "Elige el descuento máximo que puede aplicar la persona de caja."
    ) {
        PildorasOpcionPos(
            pregunta = "¿Hasta qué porcentaje de descuento permites?",
            opciones = opcionesPct.map { pct ->
                pct to if (pct == 0) "Sin límite" else "Hasta $pct%"
            },
            seleccionada = pctActual,
            onSeleccionar = { pct -> viewModel.onMaxPctChange(pct.toString()) }
        )

        CapsulaStepperPos(
            etiqueta = "Ajuste por porcentaje",
            subtitulo = "Sube o baja de 1% en 1% si necesitas otro tope exacto",
            valorTexto = if (pctActual == 0) "Sin límite" else "$pctActual%",
            puedeRestar = pctActual > 0,
            puedeSumar = pctActual < 100,
            onRestar = { viewModel.ajustarDescuentoPct(-1) },
            onSumar = { viewModel.ajustarDescuentoPct(+1) }
        )

        PildorasOpcionPos(
            pregunta = "Tope máximo en dinero por venta (opcional)",
            opciones = opcionesMonto.map { monto ->
                monto to if (monto <= 0.0) "Sin tope" else "Hasta S/ ${monto.toInt()}"
            },
            seleccionada = montoActual,
            onSeleccionar = { monto ->
                viewModel.onMaxMontoChange(if (monto <= 0.0) "0.00" else String.format(java.util.Locale.US, "%.2f", monto))
            }
        )

        val resumen = when {
            pctActual > 0 && montoActual > 0.0 ->
                "En caja pueden descontar hasta $pctActual% (máximo S/ ${montoActual.toInt()}) por venta."
            pctActual > 0 ->
                "En caja pueden descontar hasta $pctActual% por venta."
            montoActual > 0.0 ->
                "En caja pueden descontar hasta S/ ${montoActual.toInt()} por venta."
            else ->
                "Sin límite fijo: el personal de caja decide el descuento en mostrador."
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.verde.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = EstiloApple.verde,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = resumen,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.5.sp),
                color = FDColors.TextPrimary
            )
        }
    }
}
