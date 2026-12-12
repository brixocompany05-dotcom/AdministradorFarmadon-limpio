package com.app.administradorfarmadon.configuracion.pos.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CopyAll
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigUiState
import com.app.administradorfarmadon.configuracion.pos.logica.PosConfigValidador
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import java.text.SimpleDateFormat
import java.util.Date

/**
 * Panel de estado y guardado de reglas POS para la sede seleccionada, con el
 * aspecto de iOS.
 *
 * @param uiState Estado canónico del módulo.
 * @param onGuardar Aviso al guardar las reglas.
 * @param onAplicarATodas Aviso al replicar las reglas a todas las sedes.
 */
@Composable
fun PanelEstadoYGuardado(
    uiState: PosConfigUiState,
    onGuardar: () -> Unit,
    onAplicarATodas: (() -> Unit)? = null
) {
    val hayCambios = PosConfigValidador.hayCambios(uiState)
    val colorEstado = when {
        hayCambios -> EstiloApple.ambar
        uiState.existeEnServidor && !uiState.esBorrador -> EstiloApple.verde
        else -> EstiloApple.acento
    }
    val textoEstado = when {
        hayCambios -> "Tienes cambios sin guardar"
        uiState.existeEnServidor && !uiState.esBorrador -> {
            val fecha = if (uiState.actualizadoEnMs > 0L) {
                SimpleDateFormat("dd/MM HH:mm", LocalLocale.current.platformLocale).format(Date(uiState.actualizadoEnMs))
            } else "reciente"
            "Guardado · $fecha"
        }
        else -> "Funcionando con valores recomendados"
    }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(colorEstado)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = uiState.sucursalSeleccionadaNombre,
                        style = EstiloApple.cuerpo.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
                        color = FDColors.TextPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = textoEstado,
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 1
                    )
                }
            }

            BotonPastilla(
                texto = when {
                    uiState.guardando -> "Guardando…"
                    !hayCambios -> "Todo al día"
                    else -> "Guardar cambios"
                },
                onClick = onGuardar,
                icono = Icons.Default.Save,
                principal = true,
                habilitado = !uiState.guardando && !uiState.aplicandoATodas && hayCambios,
                cargando = uiState.guardando,
                modifier = Modifier.fillMaxWidth()
            )

            if (onAplicarATodas != null && uiState.puedeElegirSede && uiState.sucursales.count { it.activa } > 1) {
                BotonPastilla(
                    texto = if (uiState.aplicandoATodas) "Copiando…" else "Copiar a todas las sedes",
                    onClick = onAplicarATodas,
                    icono = Icons.Default.CopyAll,
                    habilitado = !uiState.guardando && !uiState.aplicandoATodas,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
