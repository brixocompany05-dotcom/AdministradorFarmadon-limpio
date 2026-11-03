package com.app.administradorfarmadon.configuracion.pos.ui.componentes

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
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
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
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta, RoundedCornerShape(EstiloApple.radioTarjeta))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconoAjusteApple(
                icono = Icons.Default.Store,
                color = EstiloApple.verde
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Estado de la sede",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = uiState.sucursalSeleccionadaNombre,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                    color = FDColors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        LineaFina()

        // Estado de las reglas en esta sede
        if (uiState.existeEnServidor && !uiState.esBorrador) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.verde.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = EstiloApple.verde,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val fecha = if (uiState.actualizadoEnMs > 0L) {
                        SimpleDateFormat("dd/MM/yyyy HH:mm", LocalLocale.current.platformLocale)
                            .format(Date(uiState.actualizadoEnMs))
                    } else {
                        "Reciente"
                    }
                    Text(
                        text = "Reglas activas y guardadas",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Guardado por ${uiState.actualizadoPorNombre} el $fecha",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(EstiloApple.ambar.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = EstiloApple.ambar,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cambios sin guardar",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Para activar estos límites en esta sede, presiona «Guardar reglas de esta sede».",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
            }
        }

        BotonPastilla(
            texto = if (uiState.guardando) "Guardando..." else "Guardar reglas de esta sede",
            onClick = onGuardar,
            icono = Icons.Default.Save,
            principal = true,
            habilitado = !uiState.guardando && !uiState.aplicandoATodas,
            cargando = uiState.guardando,
            modifier = Modifier.fillMaxWidth()
        )

        if (onAplicarATodas != null && uiState.sucursales.size > 1) {
            BotonPastilla(
                texto = if (uiState.aplicandoATodas) "Aplicando..." else "Aplicar a todas las sedes",
                onClick = onAplicarATodas,
                icono = Icons.Default.CopyAll,
                habilitado = !uiState.guardando && !uiState.aplicandoATodas,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
