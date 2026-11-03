package com.app.administradorfarmadon.configuracion.sucursales.ui.componentes.formulario

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.IconoAjusteApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InterruptorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina

/**
 * Paso 3 del alta: medios de pago que la sede podrá cobrar, con el aspecto de
 * Ajustes de iOS.
 *
 * Una fila por medio de pago con su interruptor de iOS, y arriba el atajo
 * "todas las modalidades" para no ir marcando una por una.
 *
 * @param formPagosSeleccionados Medios de pago marcados.
 * @param errorPagos Error de validación, si lo hay.
 * @param onPagoSeleccionadoChanged Aviso al marcar o desmarcar un medio.
 * @param s Medidas adaptativas del tema.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun SucursalPaso3Pagos(
    formPagosSeleccionados: Set<String>,
    errorPagos: String?,
    onPagoSeleccionadoChanged: (String, Boolean) -> Unit,
    s: MedidaAdaptativa,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Métodos de pago permitidos",
            style = EstiloApple.tituloGrupo
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(EstiloApple.fondoPista, RoundedCornerShape(12.dp))
                .padding(vertical = 4.dp)
        ) {
            val todosMarcados = formPagosSeleccionados.size == TIPOS_PAGO_FIJOS.size
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Habilitar todas las modalidades",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "La sede cobra por todos los medios habilitados.",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                        color = FDColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                InterruptorApple(
                    activo = todosMarcados,
                    onToggle = {
                        val marcar = !todosMarcados
                        TIPOS_PAGO_FIJOS.forEach { tipo ->
                            onPagoSeleccionadoChanged(tipo.id, marcar)
                        }
                    }
                )
            }

            LineaFina()

            if (!errorPagos.isNullOrBlank()) {
                Text(
                    text = errorPagos,
                    style = EstiloApple.cuerpoPequeno.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = EstiloApple.rojo,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }

            TIPOS_PAGO_FIJOS.forEachIndexed { index, tipo ->
                val marcado = tipo.id in formPagosSeleccionados
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPagoSeleccionadoChanged(tipo.id, !marcado) }
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconoAjusteApple(
                        icono = tipo.icono,
                        color = tipo.colorMarca
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        Text(
                            text = tipo.nombre,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = tipo.descripcion,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    InterruptorApple(
                        activo = marcado,
                        onToggle = { onPagoSeleccionadoChanged(tipo.id, !marcado) }
                    )
                }

                if (index < TIPOS_PAGO_FIJOS.size - 1) {
                    LineaFina()
                }
            }
        }
    }
}
