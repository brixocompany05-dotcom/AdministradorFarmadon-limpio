package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.BarChart2
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.compartido.ui.apple.TituloGrupoTarjeta
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.VentaSemanal

/**
 * Comportamiento comercial del producto: cómo se movió la demanda y qué
 * formatos se despacharon, con su rentabilidad.
 *
 * En pantalla ancha son dos columnas (tendencia / formatos y rentabilidad);
 * en pantalla estrecha se apilan para que ningún texto se corte.
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 * @param simbolo Símbolo de la moneda del negocio.
 * @param esCompacto true cuando el ancho no permite dos columnas.
 * @param modifier Modificador del bloque.
 */
@Composable
fun PanelComportamientoComercial(
    resumen: ResumenAnaliticaProducto,
    simbolo: String,
    esCompacto: Boolean = false,
    modifier: Modifier = Modifier
) {
    if (esCompacto) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SeccionTendenciaSemanal(resumen = resumen)
            SeccionFormatosYRentabilidad(resumen = resumen, simbolo = simbolo)
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SeccionTendenciaSemanal(
                resumen = resumen,
                modifier = Modifier.weight(1.15f)
            )
            SeccionFormatosYRentabilidad(
                resumen = resumen,
                simbolo = simbolo,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

/**
 * Tarjeta con la evolución semanal de la demanda.
 *
 * Las barras se animan al entrar y se pueden tocar para ver el detalle de esa
 * semana (rango de fechas y unidades netas).
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 * @param modifier Modificador de la tarjeta.
 */
@Composable
fun SeccionTendenciaSemanal(
    resumen: ResumenAnaliticaProducto,
    modifier: Modifier = Modifier
) {
    val sinVentas = resumen.totalVendidoUltimos30Dias <= 0.001
    var semanaSeleccionadaIndex by remember { mutableStateOf<Int?>(null) }
    var animarBarras by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animarBarras = true }

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TituloGrupoTarjeta("Tendencia semanal de demanda")
                Text(
                    text = if (sinVentas) "Sin salidas registradas" else resumen.tendenciaGeneral,
                    style = EstiloApple.auxiliar.copy(color = FDColors.TextSecondary),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            LineaFina()

            if (sinVentas) {
                EstadoVacioApple(
                    icono = FeatherIcons.BarChart2,
                    titulo = "Sin salidas en las últimas 4 semanas",
                    detalle = "Cuando el producto empiece a venderse, aquí se verá su ritmo semana a semana."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        resumen.tendenciaSemanas.forEachIndexed { index, semana ->
                            BarraSemanalAdaptable(
                                modifier = Modifier.weight(1f),
                                semana = semana,
                                animar = animarBarras,
                                esSeleccionada = semanaSeleccionadaIndex == index,
                                onSeleccionar = {
                                    semanaSeleccionadaIndex =
                                        if (semanaSeleccionadaIndex == index) null else index
                                }
                            )
                        }
                    }

                    val semanaActiva = semanaSeleccionadaIndex?.let { resumen.tendenciaSemanas.getOrNull(it) }
                    if (semanaActiva != null) {
                        Surface(
                            color = EstiloApple.fondoCampo,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${semanaActiva.etiqueta}: ${semanaActiva.rangoTexto}",
                                    style = EstiloApple.auxiliar.copy(fontSize = 13.sp),
                                    color = FDColors.TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${formatearNumeroAnalitica(semanaActiva.unidadesVendidas)} unid. netas",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EstiloApple.acento,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Barra de una semana dentro del gráfico de demanda.
 *
 * @param semana Datos reales de esa semana.
 * @param animar true si las barras deben crecer al entrar.
 * @param esSeleccionada true si la persona tocó esta semana.
 * @param onSeleccionar Aviso al tocarla.
 * @param modifier Modificador de la columna.
 */
@Composable
fun BarraSemanalAdaptable(
    semana: VentaSemanal,
    animar: Boolean = true,
    esSeleccionada: Boolean = false,
    onSeleccionar: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val alturaFactor by animateFloatAsState(
        targetValue = if (animar) semana.porcentajeSobreMax else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "alturaSemana"
    )

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onSeleccionar),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom
    ) {
        Text(
            text = formatearNumeroAnalitica(semana.unidadesVendidas),
            style = EstiloApple.cuerpo.copy(
                fontSize = 13.sp,
                fontWeight = if (esSeleccionada) FontWeight.Bold else FontWeight.Medium
            ),
            color = when {
                esSeleccionada -> EstiloApple.acento
                semana.unidadesVendidas > 0 -> FDColors.TextPrimary
                else -> FDColors.TextTertiary
            },
            maxLines = 1
        )

        Spacer(modifier = Modifier.height(6.dp))

        val alturaMinima = 6.dp
        val alturaBarra = (86.dp * alturaFactor).coerceAtLeast(alturaMinima)
        Box(
            modifier = Modifier
                .fillMaxWidth(if (esSeleccionada) 0.6f else 0.45f)
                .height(alturaBarra)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(
                    when {
                        esSeleccionada -> EstiloApple.acento
                        semana.unidadesVendidas > 0 -> EstiloApple.acento.copy(alpha = 0.30f)
                        else -> EstiloApple.separador
                    }
                )
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = semana.etiqueta,
            style = EstiloApple.auxiliar.copy(
                fontSize = 11.sp,
                fontWeight = if (esSeleccionada) FontWeight.SemiBold else FontWeight.Normal
            ),
            color = if (esSeleccionada) EstiloApple.acento else EstiloApple.grisGrupo,
            maxLines = 1
        )
    }
}
