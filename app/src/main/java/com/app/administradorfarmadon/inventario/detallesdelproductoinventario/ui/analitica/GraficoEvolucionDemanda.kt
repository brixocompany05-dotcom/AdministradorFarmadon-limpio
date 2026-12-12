package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.VentaSemanal

/**
 * Gráfico Gráfico Vívido de Evolución Semanal de la Demanda (Estándar Apple).
 *
 * Siempre dibuja las 4 columnas visuales (estilo Apple Health/Weather) para que
 * la persona entienda el ritmo de salida en 1 segundo sin estados vacíos grises ni textos largos.
 */
@Composable
fun SeccionTendenciaSemanal(
    resumen: ResumenAnaliticaProducto,
    onVerDevoluciones: () -> Unit = {},
    semanaSeleccionada: Int? = null,
    onSemanaSeleccionadaChange: (Int?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val sinVentasNetas = resumen.totalVendidoUltimos30Dias <= 0.001
    val huboVentas = resumen.ticketsVenta30Dias > 0
    val ventasDevueltas = resumen.ticketsDevueltos30Dias
    val textoBadge = when {
        sinVentasNetas && ventasDevueltas == 1 -> "1 venta devuelta · 0 netas"
        sinVentasNetas && ventasDevueltas > 1 -> "$ventasDevueltas ventas devueltas · 0 netas"
        sinVentasNetas && huboVentas -> "0 netas"
        sinVentasNetas -> "Sin salidas"
        else -> "${resumen.totalVendidoUltimos30Dias.toInt()} salidas"
    }
    var animarBarras by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animarBarras = true }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Movimiento de demanda · 4 semanas",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                InsigniaCapsula(
                    texto = textoBadge,
                    color = if (sinVentasNetas && ventasDevueltas > 0) EstiloApple.ambar else if (sinVentasNetas) EstiloApple.textoMuted else EstiloApple.acento,
                    colorTexto = EstiloApple.textoTitulo
                )
            }

            // Gráfico de 4 Columnas Siempre Visible
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val semanas = resumen.tendenciaSemanas
                    semanas.forEachIndexed { index, semana ->
                        BarraSemanalApple(
                            modifier = Modifier.weight(1f),
                            semana = semana,
                            animar = animarBarras,
                            esSeleccionada = semanaSeleccionada == index,
                            onSeleccionar = {
                                onSemanaSeleccionadaChange(
                                    if (semanaSeleccionada == index) null else index
                                )
                            }
                        )
                    }
                }
            }

            // El badge ya dice qué pasó; no se repite con una frase.
            if (ventasDevueltas > 0) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = "Ver devoluciones",
                        style = EstiloApple.auxiliar.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = EstiloApple.acento
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onVerDevoluciones() }
                            .padding(horizontal = 6.dp, vertical = 12.dp)
                    )
                }
            }

            val semanaActiva = semanaSeleccionada?.let { resumen.tendenciaSemanas.getOrNull(it) }
            if (semanaActiva != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(0.5.dp)
                        .background(EstiloApple.separador.copy(alpha = 0.7f))
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${semanaActiva.etiqueta}: ${semanaActiva.rangoTexto}",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp, color = EstiloApple.textoSecundario),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${semanaActiva.unidadesTexto.ifBlank { "0" }} netas",
                        style = EstiloApple.cuerpoPequeno.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = EstiloApple.textoTitulo
                        )
                    )
                }
            }
        }
    }
}

/**
 * Columna semanal Apple: la altura es la demanda neta real de esa semana.
 * La selección se marca con un contorno azul alrededor de la columna, nunca
 * pintando la barra de datos: un cero sigue siendo un cero.
 */
@Composable
private fun BarraSemanalApple(
    semana: VentaSemanal,
    animar: Boolean = true,
    esSeleccionada: Boolean = false,
    onSeleccionar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val alturaFactor = semana.porcentajeSobreMax
    // Dibujo de datos vivo al abrir (700ms), distinto de la transición de
    // estado de 220ms: la persona ve crecer la demanda en tiempo real.
    val animada by animateFloatAsState(
        targetValue = if (animar) alturaFactor else 0f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "alturaBarraApple"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onSeleccionar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        // Todas las semanas dicen su valor, incluso 0. Así el gráfico se lee
        // sin adivinar y el toque solo filtra el detalle de esa semana.
        Text(
            text = semana.unidadesBaseTexto.ifBlank { "0" },
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.5.sp,
                fontFeatureSettings = "tnum",
                fontWeight = if (esSeleccionada) FontWeight.Bold else FontWeight.SemiBold,
                color = if (semana.unidadesVendidas > 0.001) {
                    EstiloApple.acento
                } else {
                    EstiloApple.textoMuted
                }
            )
        )

        Spacer(modifier = Modifier.height(4.dp))

        // Solo hay barra donde hubo demanda: un cero es una línea al pie de
        // 8dp, nunca un muro fantasma que simule datos (R3).
        val hayDemanda = semana.unidadesVendidas > 0.001
        Box(
            modifier = Modifier
                .width(52.dp)
                .height(if (hayDemanda) 80.dp else 8.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (hayDemanda) EstiloApple.fondoPista else Color.Transparent)
                .then(
                    if (esSeleccionada) {
                        Modifier.border(
                            width = 1.5.dp,
                            color = EstiloApple.acento,
                            shape = RoundedCornerShape(8.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.BottomCenter
        ) {
            if (semana.unidadesVendidas > 0.001) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((80.dp * animada).coerceAtLeast(4.dp))
                        .clip(RoundedCornerShape(8.dp))
                        .background(EstiloApple.acento.copy(alpha = 0.85f))
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = semana.etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 12.sp,
                fontWeight = if (esSeleccionada) FontWeight.Bold else FontWeight.Medium,
                color = if (esSeleccionada) EstiloApple.acento else EstiloApple.textoMuted
            ),
            maxLines = 1
        )
    }
}
