package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.CheckCircle
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Package
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.EstadoProyeccionLote
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProyeccionLote
import java.util.Locale

/**
 * Estilo de un lote dentro de la tabla: fondo de la cápsula, color del texto,
 * icono y rótulo del diagnóstico.
 */
private data class EstiloEstadoLote(
    val color: Color,
    val icono: ImageVector,
    val rotulo: String
)

/**
 * Radar de lotes: proyección de salida, sobrante y capital en riesgo de cada
 * lote físico del producto.
 *
 * Es una tabla (no un rosario de tarjetas) porque el farmacéutico necesita
 * **comparar** lotes de un vistazo: cuántos días les quedan, cuánto se está
 * vendiendo, cuánto sobra al vencer y qué hacer con cada uno.
 *
 * En pantalla estrecha se oculta la columna de salida estimada (su dato viaja
 * dentro de la celda de existencias) para que ninguna columna quede aplastada.
 *
 * @param lotes Lotes de la página actual.
 * @param totalLotes Total de lotes analizados.
 * @param paginaActual Página visible (base 0).
 * @param totalPaginas Número de páginas.
 * @param onPaginaAnterior Aviso al pedir la página anterior.
 * @param onPaginaSiguiente Aviso al pedir la página siguiente.
 * @param simbolo Símbolo de la moneda del negocio.
 * @param esCompacto true cuando el ancho no permite todas las columnas.
 * @param modifier Modificador del bloque.
 */
@Composable
fun TablaProyeccionLotes(
    lotes: List<ProyeccionLote>,
    totalLotes: Int,
    paginaActual: Int,
    totalPaginas: Int,
    onPaginaAnterior: () -> Unit,
    onPaginaSiguiente: () -> Unit,
    simbolo: String,
    esCompacto: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // ── CABECERA DEL GRUPO ──
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TituloGrupoTarjeta("Proyección por lote físico")
                InsigniaCapsula(
                    texto = "$totalLotes lotes",
                    color = if (totalLotes > 0) EstiloApple.acento else FDColors.TextSecondary
                )
            }

            LineaFina()

            if (totalLotes == 0) {
                EstadoVacioApple(
                    icono = FeatherIcons.Package,
                    titulo = "Sin lotes físicos activos para proyectar",
                    detalle = "Este producto no tiene existencias físicas registradas en esta sucursal."
                )
            } else {
                // ── ENCABEZADOS DE COLUMNA ──
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EncabezadoColumnaTabla("Lote y vencimiento", Modifier.weight(1.3f))
                    EncabezadoColumnaTabla("Existencia", Modifier.weight(0.9f))
                    if (!esCompacto) {
                        EncabezadoColumnaTabla("Salida estimada", Modifier.weight(0.9f))
                    }
                    EncabezadoColumnaTabla("Sobrante al vencer", Modifier.weight(1.0f))
                    EncabezadoColumnaTabla("Diagnóstico y acción", Modifier.weight(1.7f))
                }

                LineaFina()

                lotes.forEachIndexed { index, lote ->
                    FilaLoteEstructurada(
                        lote = lote,
                        simbolo = simbolo,
                        esCompacto = esCompacto,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (index < lotes.lastIndex) {
                        LineaFina()
                    }
                }

                LineaFina()

                // ── PIE DE TABLA CON PAGINACIÓN ──
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Mostrando ${(paginaActual * 5) + 1} a ${((paginaActual + 1) * 5).coerceAtMost(totalLotes)} de $totalLotes lotes",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Cálculo con FEFO y rotación histórica",
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (totalPaginas > 1) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            BotonPastilla(
                                texto = "Anterior",
                                onClick = onPaginaAnterior,
                                habilitado = paginaActual > 0
                            )
                            Text(
                                text = "Página ${paginaActual + 1} de $totalPaginas",
                                style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                color = FDColors.TextSecondary,
                                modifier = Modifier.weight(1f),
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            BotonPastilla(
                                texto = "Siguiente",
                                onClick = onPaginaSiguiente,
                                habilitado = paginaActual < totalPaginas - 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de un lote dentro de la tabla analítica.
 *
 * @param lote Proyección real del lote.
 * @param simbolo Símbolo de la moneda del negocio.
 * @param esCompacto true cuando el ancho no permite todas las columnas.
 * @param modifier Modificador de la fila.
 */
@Composable
private fun FilaLoteEstructurada(
    lote: ProyeccionLote,
    simbolo: String,
    esCompacto: Boolean,
    modifier: Modifier = Modifier
) {
    val estilo = obtenerEstiloEstadoLote(lote.estado)

    var animarVida by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animarVida = true }
    val vidaAnimada by animateFloatAsState(
        targetValue = if (animarVida) lote.porcentajeVidaRestante.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "vidaLote"
    )

    Row(
        modifier = modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        // Columna 1: Lote y vencimiento con barra de frescura
        Column(
            modifier = Modifier.weight(1.3f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Lote ${lote.numeroLote.ifBlank { "S/N" }}",
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold),
                    color = FDColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val diasRestantes = lote.diasRestantes
                val colorDias = when {
                    diasRestantes == null || diasRestantes <= 0 -> EstiloApple.rojo
                    diasRestantes <= 60 -> EstiloApple.ambar
                    else -> EstiloApple.verde
                }
                InsigniaCapsula(
                    texto = if (diasRestantes != null && diasRestantes > 0) "$diasRestantes d" else "Vencido",
                    color = colorDias
                )
            }

            Text(
                text = "Vence: ${lote.vencimiento}",
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            LinearProgressIndicator(
                progress = { vidaAnimada },
                modifier = Modifier
                    .fillMaxWidth(0.85f)
                    .height(3.dp)
                    .clip(RoundedCornerShape(2.dp)),
                color = if (lote.diasRestantes != null && lote.diasRestantes > 60) EstiloApple.acento else EstiloApple.ambar,
                trackColor = EstiloApple.fondoPista
            )
        }

        // Columna 2: Existencia física
        Column(
            modifier = Modifier.weight(0.9f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "${formatearNumeroAnalitica(lote.stockVendible)} unid.",
                style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                color = FDColors.TextPrimary,
                maxLines = 1
            )
            if (lote.unidadesBloqueadas > 0.01) {
                Text(
                    text = "+ ${formatearNumeroAnalitica(lote.unidadesBloqueadas)} en depósito",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = EstiloApple.ambar,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (esCompacto) {
                Text(
                    text = "~${formatearNumeroAnalitica(lote.unidadesEstimadasVenta)} unid. estimadas",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Columna 3: Salida estimada
        if (!esCompacto) {
            Column(
                modifier = Modifier.weight(0.9f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "${formatearNumeroAnalitica(lote.unidadesEstimadasVenta)} unid.",
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.TextSecondary,
                    maxLines = 1
                )
            }
        }

        // Columna 4: Sobrante al vencer y dinero en riesgo
        Column(
            modifier = Modifier.weight(1.0f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (lote.unidadesSobrantesPorVencimiento > 0.01) {
                Text(
                    text = "${formatearNumeroAnalitica(lote.unidadesSobrantesPorVencimiento)} unid.",
                    style = EstiloApple.cuerpoPequeno.copy(fontWeight = FontWeight.SemiBold),
                    color = EstiloApple.ambar,
                    maxLines = 1
                )
                if (lote.dineroEnRiesgo > 0.01) {
                    Text(
                        text = "$simbolo ${String.format(Locale.US, "%.2f", lote.dineroEnRiesgo)}",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                        color = EstiloApple.ambar,
                        maxLines = 1
                    )
                }
            } else {
                Text(
                    text = "0 unid.",
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.TextTertiary,
                    maxLines = 1
                )
                Text(
                    text = "Sin merma",
                    style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                    color = EstiloApple.verde,
                    maxLines = 1
                )
            }
        }

        // Columna 5: Diagnóstico y acción
        Column(
            modifier = Modifier.weight(1.7f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            InsigniaCapsula(
                texto = estilo.rotulo,
                color = estilo.color,
                icono = estilo.icono
            )
            Text(
                text = lote.accionSugerida,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Encabezado de columna de la tabla (mayúsculas grises de iOS).
 *
 * @param titulo Nombre de la columna.
 * @param modifier Modificador de la celda.
 */
@Composable
private fun EncabezadoColumnaTabla(titulo: String, modifier: Modifier = Modifier) {
    Text(
        text = titulo.uppercase(),
        style = EstiloApple.tituloColumna.copy(fontSize = 10.sp),
        modifier = modifier,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/**
 * Traduce el estado de proyección del lote al estilo visual que lo explica.
 */
private fun obtenerEstiloEstadoLote(estado: EstadoProyeccionLote): EstiloEstadoLote {
    return when (estado) {
        EstadoProyeccionLote.ROTACION_SEGURA -> EstiloEstadoLote(
            color = EstiloApple.verde,
            icono = FeatherIcons.CheckCircle,
            rotulo = "ROTACIÓN SEGURA"
        )
        EstadoProyeccionLote.ROTACION_AJUSTADA -> EstiloEstadoLote(
            color = EstiloApple.ambar,
            icono = FeatherIcons.Clock,
            rotulo = "ROTACIÓN MODERADA"
        )
        EstadoProyeccionLote.RIESGO_SOBRANTE -> EstiloEstadoLote(
            color = EstiloApple.ambar,
            icono = FeatherIcons.AlertTriangle,
            rotulo = "RIESGO DE SOBRANTE"
        )
        EstadoProyeccionLote.SIN_ROTACION_ESTANCADO -> EstiloEstadoLote(
            color = EstiloApple.ambar,
            icono = FeatherIcons.AlertCircle,
            rotulo = "SIN ROTACIÓN RECIENTE"
        )
        EstadoProyeccionLote.VENCE_HOY_O_VENCIDO -> EstiloEstadoLote(
            color = EstiloApple.rojo,
            icono = FeatherIcons.AlertTriangle,
            rotulo = "VENCIDO / CADUCO"
        )
        EstadoProyeccionLote.STOCK_EN_CUARENTENA -> EstiloEstadoLote(
            color = EstiloApple.ambar,
            icono = FeatherIcons.AlertCircle,
            rotulo = "EN CUARENTENA"
        )
    }
}
