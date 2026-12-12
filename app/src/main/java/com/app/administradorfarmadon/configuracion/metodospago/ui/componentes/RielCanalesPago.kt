package com.app.administradorfarmadon.configuracion.metodospago.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TipoPagoFijo
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SeparadorFino

/**
 * Riel vertical de canales de pago para pantallas anchas (tablet/escritorio),
 * con el aspecto de Ajustes de iOS: tarjeta blanca con borde de pelo y las
 * filas de canales separadas por líneas de pelo.
 *
 * @param tipos Catálogo fijo de canales de pago.
 * @param tipoSeleccionadoId Canal abierto.
 * @param instancias Cuentas registradas de cada canal.
 * @param cargando true mientras se leen los datos.
 * @param onSeleccionarTipo Aviso al elegir otro canal.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun RielCanalesPagoVertical(
    tipos: List<TipoPagoFijo>,
    tipoSeleccionadoId: String?,
    instancias: List<InstanciaPago>,
    cargando: Boolean,
    onSeleccionarTipo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Canales de pago",
                    style = EstiloApple.tituloGrupo
                )
                Text(
                    text = "${tipos.size} disponibles",
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = FDColors.TextSecondary
                )
            }

            if (cargando) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 44.dp),
                    contentAlignment = Alignment.Center
                ) {
                    com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple(
                        color = EstiloApple.acento,
                        strokeWidth = 2.6.dp,
                        size = 24.dp
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    tipos.forEachIndexed { index, tipo ->
                        FilaTipoRiel(
                            tipo = tipo,
                            totalInstancias = instancias.count { it.tipoId == tipo.id },
                            activasInstancias = instancias.count { it.tipoId == tipo.id && it.activa },
                            seleccionado = tipo.id == tipoSeleccionadoId,
                            onClick = { onSeleccionarTipo(tipo.id) }
                        )
                        if (index < tipos.lastIndex) {
                            SeparadorFino()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Barra horizontal de selección de canales de pago para pantallas compactas,
 * con el aspecto de iOS: píldoras que cambian de color al elegirse.
 *
 * @param tipos Catálogo fijo de canales de pago.
 * @param tipoSeleccionadoId Canal abierto.
 * @param onSeleccionarTipo Aviso al elegir otro canal.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SelectorCanalesPagoHorizontal(
    tipos: List<TipoPagoFijo>,
    tipoSeleccionadoId: String?,
    onSeleccionarTipo: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(EstiloApple.fondoTarjeta, RoundedCornerShape(EstiloApple.radioTarjeta))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Canales de pago",
            style = EstiloApple.tituloGrupo
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            tipos.forEach { tipo ->
                val sel = tipo.id == tipoSeleccionadoId
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (sel) EstiloApple.acento else EstiloApple.fondoPista)
                        .clickable { onSeleccionarTipo(tipo.id) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tipo.nombre,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 13.sp,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (sel) Color.White else FDColors.TextPrimary,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
