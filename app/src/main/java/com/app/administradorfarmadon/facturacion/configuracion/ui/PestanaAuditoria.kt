package com.app.administradorfarmadon.facturacion.configuracion.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.facturacion.configuracion.datos.ActaCambioEmisor
import com.app.administradorfarmadon.facturacion.configuracion.datos.DetalleCambioEmisor
import com.app.administradorfarmadon.facturacion.configuracion.logica.FacturacionConfigUiState
import com.app.administradorfarmadon.inventario.compartido.ui.apple.CargaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.SelectorSegmentadoApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.recuerdoFlingAppleSuave
import compose.icons.FeatherIcons
import compose.icons.feathericons.ArrowRight
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Shield

/**
 * Pestaña de Auditoría Fiscal bajo estándar 2026+ (Apple HIG + M3E).
 *
 * Presenta el historial cronológico inmutable de cambios al emisor con selector segmentado,
 * trazas planas de una sola capa (0.5.dp) y comparativa limpia Antes -> Después.
 */
@Composable
fun PestanaAuditoria(
    state: FacturacionConfigUiState,
    isWide: Boolean,
    modifier: Modifier = Modifier
) {
    var filtroAuditoria by remember { mutableStateOf("TODOS") } // TODOS | OK | FALLO

    val totalEventos = state.historial.size
    val totalExitosos = state.historial.count { it.verificadoOk }
    val totalFallidos = state.historial.count { !it.verificadoOk }

    val historialFiltrado = remember(state.historial, filtroAuditoria) {
        when (filtroAuditoria) {
            "OK" -> state.historial.filter { it.verificadoOk }
            "FALLO" -> state.historial.filter { !it.verificadoOk }
            else -> state.historial
        }
    }

    val opcionesFiltro = remember(totalEventos, totalExitosos, totalFallidos) {
        listOf(
            "TODOS" to "Todos ($totalEventos)",
            "OK" to "Verificados ($totalExitosos)",
            "FALLO" to "Rechazados ($totalFallidos)"
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(EstiloApple.fondoAgrupado),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 1080.dp)
                .fillMaxSize()
                .padding(horizontal = 24.dp)
                .padding(top = 6.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Cabecera plana de auditoría con selector segmentado
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = EstiloApple.fondoTarjeta,
                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isWide) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IdentidadCabeceraAuditoria(
                            totalEventos = totalEventos,
                            totalExitosos = totalExitosos,
                            totalFallidos = totalFallidos,
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 16.dp)
                        )
                        SelectorSegmentadoApple(
                            opciones = opcionesFiltro,
                            seleccionado = filtroAuditoria,
                            onSeleccionar = { filtroAuditoria = it },
                            modifier = Modifier.widthIn(min = 320.dp, max = 380.dp)
                        )
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        IdentidadCabeceraAuditoria(
                            totalEventos = totalEventos,
                            totalExitosos = totalExitosos,
                            totalFallidos = totalFallidos,
                            modifier = Modifier.fillMaxWidth()
                        )
                        SelectorSegmentadoApple(
                            opciones = opcionesFiltro,
                            seleccionado = filtroAuditoria,
                            onSeleccionar = { filtroAuditoria = it },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.cargandoHistorial && state.historial.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CargaApple(size = 32.dp, strokeWidth = 3.dp)
                        Text(
                            text = "Cargando bitácora de auditoría…",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 13.sp,
                                color = EstiloApple.textoSecundario
                            )
                        )
                    }
                }
            } else if (historialFiltrado.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    EstadoVacioApple(
                        icono = FeatherIcons.Clock,
                        titulo = if (state.historial.isEmpty()) {
                            "Sin historial de cambios fiscales"
                        } else {
                            "Sin actas en este filtro"
                        },
                        detalle = if (state.historial.isEmpty()) {
                            "Cada intento de guardado o verificación con APISUNAT dejará aquí un acta con usuario, hora y campos cambiados."
                        } else {
                            "Cambia a \"Todos\" para visualizar todas las actas registradas."
                        }
                    )
                }
            } else {
                LazyColumn(
                    flingBehavior = recuerdoFlingAppleSuave(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    items(
                        items = historialFiltrado,
                        key = { it.id.ifBlank { "${it.fechaMs}-${it.usuarioEmail}" } },
                        contentType = { "acta_auditoria" }
                    ) { acta ->
                        TarjetaActaAuditoria(
                            acta = acta,
                            nombreSedeActiva = state.sucursalActivaNombre
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun IdentidadCabeceraAuditoria(
    totalEventos: Int,
    totalExitosos: Int,
    totalFallidos: Int,
    modifier: Modifier = Modifier
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(EstiloApple.ambar, EstiloApple.ambar.copy(alpha = 0.82f))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = FeatherIcons.Shield,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Bitácora inmutable del Emisor Fiscal",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = EstiloApple.textoTitulo
                )
            )
            Text(
                text = if (totalEventos == 0) {
                    "Sin modificaciones registradas todavía."
                } else {
                    val verifTxt = if (totalExitosos == 1) "1 verificado" else "$totalExitosos verificados"
                    val rechTxt = if (totalFallidos == 1) "1 rechazado" else "$totalFallidos rechazados"
                    val evtTxt = if (totalEventos == 1) "1 evento" else "$totalEventos eventos"
                    "$evtTxt · $verifTxt · $rechTxt"
                },
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    color = EstiloApple.textoSecundario
                )
            )
        }
    }
}

@Composable
private fun TarjetaActaAuditoria(
    acta: ActaCambioEmisor,
    nombreSedeActiva: String
) {
    val esExitoso = acta.verificadoOk
    val colorEstado = if (esExitoso) EstiloApple.verde else EstiloApple.rojo
    val sedeTexto = if (acta.sedeId.equals("principal", ignoreCase = true)) {
        "Sede principal"
    } else {
        nombreSedeActiva.ifBlank { acta.sedeId.ifBlank { "Sede activa" } }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = acta.fechaLegible.ifBlank { "Fecha pendiente" },
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum",
                        color = EstiloApple.textoTitulo
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(colorEstado)
                    )
                    Text(
                        text = if (esExitoso) "Verificado APISUNAT" else "Rechazado",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoSecundario
                        )
                    )
                }
            }

            // Metadatos planos sin tarjetas anidadas
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(EstiloApple.fondoSubbloque)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Responsable",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                    )
                    Text(
                        text = "${acta.usuarioNombre.ifBlank { "Administrador" }} · ${acta.usuarioEmail.ifBlank { "Cuenta principal" }}",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Origen",
                        style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                    )
                    Text(
                        text = sedeTexto,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoTitulo
                        ),
                        maxLines = 1
                    )
                }
            }

            if (acta.ultimoError.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(EstiloApple.fondoSubbloque)
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(EstiloApple.rojo)
                        )
                        Text(
                            text = "Detalle del rechazo APISUNAT",
                            style = EstiloApple.cuerpoPequeno.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = EstiloApple.textoTitulo
                            )
                        )
                    }
                    Text(
                        text = acta.ultimoError,
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.sp,
                            color = EstiloApple.textoSecundario
                        )
                    )
                }
            }

            if (acta.cambios.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (acta.cambios.size == 1) "CAMPO MODIFICADO" else "CAMPOS MODIFICADOS (${acta.cambios.size})",
                        style = EstiloApple.tituloGrupo.copy(
                            fontSize = 10.5.sp,
                            letterSpacing = 0.5.sp,
                            color = EstiloApple.textoMuted
                        )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoSubbloque)
                    ) {
                        acta.cambios.forEachIndexed { idx, cambio ->
                            if (idx > 0) {
                                HorizontalDivider(
                                    thickness = 0.5.dp,
                                    color = EstiloApple.separador.copy(alpha = 0.45f)
                                )
                            }
                            FilaDiferenciaAuditoria(cambio = cambio)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FilaDiferenciaAuditoria(cambio: DetalleCambioEmisor) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = cambio.campo,
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                color = EstiloApple.textoSecundario
            ),
            modifier = Modifier.widthIn(min = 120.dp, max = 160.dp)
        )

        if (cambio.antes.isNotBlank()) {
            Text(
                text = cambio.antes,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    fontFeatureSettings = "tnum",
                    textDecoration = TextDecoration.LineThrough,
                    color = EstiloApple.textoMuted
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        } else {
            Text(
                text = "Vacío",
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 12.sp,
                    color = EstiloApple.textoMuted
                )
            )
        }

        Icon(
            imageVector = FeatherIcons.ArrowRight,
            contentDescription = null,
            tint = EstiloApple.textoMuted,
            modifier = Modifier.size(13.dp)
        )

        Text(
            text = cambio.despues.ifBlank { "—" },
            style = EstiloApple.cuerpoPequeno.copy(
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
                color = EstiloApple.textoTitulo
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}
