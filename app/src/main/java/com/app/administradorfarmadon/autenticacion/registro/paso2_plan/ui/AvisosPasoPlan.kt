package com.app.administradorfarmadon.autenticacion.registro.paso2_plan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonTexto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple

/** Aviso temprano del paso 2: informa, no bloquea. El envío decide. */
@Composable
fun BannerAvisoPlan(
    avisoTexto: String,
    resumenRuc: String,
    planSeleccionadoId: String?,
    onCorregir: () -> Unit,
    s: MedidaAdaptativa
) {
    val esAvisoPlan = avisoTexto.contains("plan", ignoreCase = true)
    val esProblemaConexion = avisoTexto.contains("internet", ignoreCase = true) ||
        avisoTexto.contains("servidor", ignoreCase = true)
    val mostrar = resumenRuc.trim().isNotBlank() &&
        (!esAvisoPlan || planSeleccionadoId?.isNotBlank() == true)
    if (!mostrar) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 900.dp)
            .padding(bottom = s.gapMedium)
            .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = EstiloApple.ambar,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    esAvisoPlan -> "Plan no disponible"
                    esProblemaConexion -> "Problema de conexión"
                    else -> "Atención con tus datos"
                },
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = avisoTexto,
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }
        BotonTexto(
            texto = "Corregir",
            onClick = onCorregir,
            color = EstiloApple.ambar
        )
    }
}

/**
 * BRIXO pidió corregir el plan: el cliente ve POR QUÉ está eligiendo plan.
 * Los campos legacy sugerirCambioPlan/accionSugerida se mantienen por compatibilidad.
 */
@Composable
fun BannerSugerenciaCambioPlan(s: MedidaAdaptativa) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 900.dp)
            .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = null,
            tint = EstiloApple.ambar,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = "BRIXO sugiere cambiar de plan",
                style = EstiloApple.cuerpo.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = FDColors.TextPrimary
            )
            Text(
                text = "Por favor selecciona un plan diferente al plan que fue observado.",
                style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }
    }
    Spacer(modifier = Modifier.height(s.gapMedium))
}
