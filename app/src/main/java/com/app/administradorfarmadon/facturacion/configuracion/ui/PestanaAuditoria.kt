package com.app.administradorfarmadon.facturacion.configuracion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.facturacion.configuracion.datos.ActaCambioEmisor
import com.app.administradorfarmadon.facturacion.configuracion.datos.DetalleCambioEmisor
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.FilaValorApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula

/**
 * Pestaña de Auditoría Fiscal: el historial de cambios del emisor.
 *
 * Una sola cosa: **el registro cronológico de quién cambió los datos
 * tributarios, cuándo y qué cambió**. Arriba, una línea con el resumen (sin
 * tablero de métricas, que la confundía con el Resumen); debajo, el listado
 * de actas con un único scroll de página.
 */
@Composable
fun PestanaAuditoria(
    state: FacturacionConfigUiState,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val totalEventos = state.historial.size
        val totalExitosos = state.historial.count { it.verificadoOk }
        val totalFallidos = state.historial.count { !it.verificadoOk }

        // ── ENCABEZADO: qué es esta pantalla, en una línea ──
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Cambios del emisor fiscal",
                style = EstiloApple.tituloSeccion.copy(fontSize = 19.sp),
                color = FDColors.TextPrimary
            )
            Text(
                text = if (totalEventos == 0) {
                    "Todavía no se ha modificado nada."
                } else {
                    "$totalEventos ${if (totalEventos == 1) "cambio" else "cambios"} · " +
                        "$totalExitosos verificados por SUNAT" +
                        if (totalFallidos > 0) " · $totalFallidos rechazados" else ""
                },
                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                color = FDColors.TextSecondary
            )
        }

        // ── LISTADO (un solo scroll de página) ──
        if (state.cargandoHistorial && state.historial.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                androidx.compose.material3.CircularProgressIndicator(
                    color = EstiloApple.acento,
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
            }
        } else if (state.historial.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                EstadoVacioApple(
                    icono = Icons.Default.History,
                    titulo = "Sin cambios registrados",
                    detalle = "Aquí quedará anotado cada cambio en el emisor fiscal: fecha, hora, responsable y qué dato cambió."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp)
            ) {
                items(state.historial, key = { it.id }) { acta ->
                    TarjetaActaAuditoria(acta = acta)
                }
            }
        }
    }
}

/**
 * Tarjeta de un acta de auditoría fiscal.
 *
 * @param acta Acta registrada (append-only).
 */
@Composable
private fun TarjetaActaAuditoria(
    acta: ActaCambioEmisor
) {
    val esExitoso = acta.verificadoOk
    val colorEstado = if (esExitoso) EstiloApple.verde else EstiloApple.rojo

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(
            0.5.dp,
            if (esExitoso) FDColors.Border else EstiloApple.rojo.copy(alpha = 0.35f)
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ── CUÁNDO Y CON QUÉ RESULTADO ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = acta.fechaLegible.ifBlank { "Fecha pendiente" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = FDColors.TextPrimary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                InsigniaCapsula(
                    texto = if (esExitoso) "Verificado" else "Rechazado",
                    color = colorEstado,
                    icono = if (esExitoso) Icons.Default.CheckCircle else Icons.Default.Cancel
                )
            }

            // ── QUIÉN Y DESDE DÓNDE ──
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FilaValorApple(
                    etiqueta = "Responsable",
                    valor = "${acta.usuarioNombre.ifBlank { "Administrador" }} · ${acta.usuarioEmail.ifBlank { "cuenta principal" }}"
                )
                FilaValorApple(
                    etiqueta = "Sede",
                    valor = if (acta.sedeId.equals("principal", ignoreCase = true)) "Sede principal" else acta.sedeId
                )
            }

            // ── MOTIVO DEL RECHAZO ──
            if (acta.ultimoError.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    color = EstiloApple.rojo.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Motivo del rechazo",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.rojo
                            )
                        )
                        Text(
                            text = acta.ultimoError,
                            style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                            color = FDColors.TextPrimary
                        )
                    }
                }
            }

            // ── QUÉ CAMBIÓ ──
            if (acta.cambios.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "CAMPO MODIFICADO".let {
                            if (acta.cambios.size == 1) it else "CAMPOS MODIFICADOS (${acta.cambios.size})"
                        },
                        style = EstiloApple.tituloGrupo.copy(fontSize = 11.sp)
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(EstiloApple.fondoPista, RoundedCornerShape(EstiloApple.radioCampo))
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        for (cambio in acta.cambios) {
                            FilaDiferenciaAuditoria(cambio = cambio)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila "antes → después" de un campo modificado.
 *
 * @param cambio Detalle del cambio registrado.
 */
@Composable
private fun FilaDiferenciaAuditoria(
    cambio: DetalleCambioEmisor
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Nombre del campo
        Surface(
            color = EstiloApple.acento.copy(alpha = 0.10f),
            shape = RoundedCornerShape(50)
        ) {
            Text(
                text = cambio.campo,
                style = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold
                ),
                color = EstiloApple.acento,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        // Valor anterior
        Text(
            text = cambio.antes.ifBlank { "(sin valor previo)" },
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                textDecoration = if (cambio.antes.isNotBlank()) TextDecoration.LineThrough else TextDecoration.None
            ),
            color = FDColors.TextTertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        Icon(
            imageVector = Icons.Default.ArrowForward,
            contentDescription = null,
            tint = FDColors.TextTertiary,
            modifier = Modifier.size(13.dp)
        )

        // Nuevo valor aplicado
        Text(
            text = cambio.despues.ifBlank { "(vacío)" },
            style = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = FDColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1.2f)
        )
    }
}
