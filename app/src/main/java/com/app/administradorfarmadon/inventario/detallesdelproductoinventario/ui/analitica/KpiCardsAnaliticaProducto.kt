package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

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
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import compose.icons.FeatherIcons
import compose.icons.feathericons.AlertCircle
import compose.icons.feathericons.AlertTriangle
import compose.icons.feathericons.BarChart2
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Shield
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.LineaFina
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.FrecuenciaDemanda
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Veredicto ejecutivo del producto: el semáforo de la salud comercial en
 * una sola frase que el farmacéutico pueda leer de un vistazo.
 */
private data class VeredictoComercial(
    val titulo: String,
    val mensaje: String,
    val etiqueta: String,
    val color: Color,
    val icono: ImageVector
)

/**
 * Indicador clave de la analítica: una cifra, su estado y su explicación.
 */
private data class IndicadorAnalitico(
    val titulo: String,
    val valor: String,
    val etiqueta: String?,
    val colorEtiqueta: Color,
    val detalle: String,
    val icono: ImageVector
)

/**
 * Banda de diagnóstico ejecutivo con lenguaje visual de iOS.
 *
 * Se lee en tres segundos, de arriba hacia abajo:
 * 1. Un veredicto con titular claro (qué está pasando) y su explicación.
 * 2. Tres indicadores: ritmo de salida, autonomía de stock y capital en riesgo.
 *
 * En pantalla ancha los tres indicadores son tarjetas propias; en pantalla
 * estrecha se apilan como filas de una sola tarjeta (Ajustes de iOS), para que
 * nunca se amontonen ni se corten los textos.
 *
 * @param resumen Veredicto ya calculado por la lógica de rotación.
 * @param simbolo Símbolo de la moneda del negocio.
 * @param esCompacto true cuando el ancho no permite tres tarjetas en línea.
 * @param modifier Modificador del bloque.
 */
@Composable
fun IndicadoresEjecutivosProducto(
    resumen: ResumenAnaliticaProducto,
    simbolo: String,
    esCompacto: Boolean = false,
    modifier: Modifier = Modifier
) {
    val veredicto = remember(resumen, simbolo) { construirVeredicto(resumen, simbolo) }
    val indicadores = remember(resumen, simbolo) { construirIndicadores(resumen, simbolo) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        TarjetaVeredictoComercial(veredicto = veredicto)

        if (esCompacto) {
            TarjetaIndicadoresApilados(indicadores = indicadores)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                indicadores.forEach { indicador ->
                    TarjetaIndicador(
                        indicador = indicador,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta blanca con el veredicto: icono en círculo suave, titular y explicación.
 *
 * @param veredicto Titular, mensaje, estado, color e icono del veredicto.
 */
@Composable
private fun TarjetaVeredictoComercial(
    veredicto: VeredictoComercial,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(veredicto.color.copy(alpha = 0.12f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = veredicto.icono,
                    contentDescription = null,
                    tint = veredicto.color,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = veredicto.titulo,
                    style = EstiloApple.tituloSeccion.copy(fontSize = 18.sp),
                    color = FDColors.TextPrimary
                )
                Text(
                    text = veredicto.mensaje,
                    style = EstiloApple.cuerpoPequeno,
                    color = FDColors.TextSecondary
                )
                InsigniaCapsula(
                    texto = veredicto.etiqueta,
                    color = veredicto.color
                )
            }
        }
    }
}

/**
 * Indicador en tarjeta propia (pantalla ancha): cifra grande y su lectura.
 *
 * @param indicador Datos del indicador.
 * @param modifier Modificador de la tarjeta.
 */
@Composable
private fun TarjetaIndicador(
    indicador: IndicadorAnalitico,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = indicador.icono,
                    contentDescription = null,
                    tint = indicador.colorEtiqueta,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = indicador.titulo.uppercase(),
                    style = EstiloApple.tituloColumna,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = indicador.valor,
                style = EstiloApple.cifra,
                color = FDColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (indicador.etiqueta != null) {
                InsigniaCapsula(
                    texto = indicador.etiqueta,
                    color = indicador.colorEtiqueta
                )
            }

            Text(
                text = indicador.detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Los tres indicadores como filas de una sola tarjeta (pantalla estrecha).
 *
 * @param indicadores Indicadores a listar.
 */
@Composable
private fun TarjetaIndicadoresApilados(
    indicadores: List<IndicadorAnalitico>,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            indicadores.forEachIndexed { index, indicador ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = indicador.icono,
                        contentDescription = null,
                        tint = indicador.colorEtiqueta,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = indicador.titulo.uppercase(),
                            style = EstiloApple.tituloColumna,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = indicador.detalle,
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = indicador.valor,
                            style = EstiloApple.cuerpo.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = FDColors.TextPrimary,
                            maxLines = 1
                        )
                        if (indicador.etiqueta != null) {
                            InsigniaCapsula(
                                texto = indicador.etiqueta,
                                color = indicador.colorEtiqueta
                            )
                        }
                    }
                }
                if (index < indicadores.lastIndex) {
                    LineaFina()
                }
            }
        }
    }
}

/**
 * Calcula el veredicto comercial a partir del resumen real.
 *
 * El texto es honesto: si no hay datos, lo dice; si hay riesgo, dice de
 * dónde sale y cuánto dinero está en juego.
 */
private fun construirVeredicto(
    resumen: ResumenAnaliticaProducto,
    simbolo: String
): VeredictoComercial {
    val hayRiesgo = resumen.totalDineroEnRiesgo > 0.01
    val dias = resumen.diasStockAutonomia
    val sinVentas = resumen.totalVendidoUltimos30Dias <= 0.001

    return when {
        hayRiesgo -> VeredictoComercial(
            titulo = "Capital en riesgo de merma",
            mensaje = "Se proyectan $simbolo ${String.format(Locale.US, "%.2f", resumen.totalDineroEnRiesgo)} " +
                "en riesgo por vencimiento o baja rotación. Revisa el radar de lotes para planificar ofertas o devoluciones.",
            etiqueta = "En riesgo",
            color = EstiloApple.rojo,
            icono = FeatherIcons.AlertTriangle
        )

        dias == 0 -> VeredictoComercial(
            titulo = "Stock agotado con demanda activa",
            mensaje = "El stock vendible de este producto está en cero y hay demanda de mostrador registrada este mes.",
            etiqueta = "Reponer ya",
            color = EstiloApple.rojo,
            icono = FeatherIcons.AlertCircle
        )

        sinVentas -> VeredictoComercial(
            titulo = "Sin rotación en los últimos 30 días",
            mensaje = "Este producto no registra ventas en los últimos 30 días: su stock permanece estático.",
            etiqueta = "Sin movimiento",
            color = EstiloApple.ambar,
            icono = FeatherIcons.Clock
        )

        else -> VeredictoComercial(
            titulo = "Estado comercial saludable",
            mensaje = "Al ritmo actual de despacho, el stock vendible cubre $dias días sin riesgo de vencimiento cercano.",
            etiqueta = "Protegido",
            color = EstiloApple.verde,
            icono = FeatherIcons.Shield
        )
    }
}

/**
 * Calcula los tres indicadores clave con su color de estado.
 */
private fun construirIndicadores(
    resumen: ResumenAnaliticaProducto,
    simbolo: String
): List<IndicadorAnalitico> {
    val frecuencia = resumen.frecuenciaDemanda
    val colorFrecuencia = when (frecuencia) {
        FrecuenciaDemanda.VENTA_DIARIA -> EstiloApple.verde
        FrecuenciaDemanda.VENTA_SEMANAL -> EstiloApple.acento
        FrecuenciaDemanda.BAJA_DEMANDA -> EstiloApple.ambar
        FrecuenciaDemanda.SIN_SALIDAS -> FDColors.TextSecondary
    }

    val dias = resumen.diasStockAutonomia
    val colorAutonomia = when {
        dias == null -> FDColors.TextSecondary
        dias <= 7 -> EstiloApple.rojo
        dias <= 20 -> EstiloApple.verde
        else -> EstiloApple.acento
    }
    val detalleAutonomia = when {
        dias == null -> "Sin salidas registradas en 30 días"
        dias == 0 -> "Stock agotado · Demanda activa reciente"
        dias <= 7 -> "Cobertura crítica: reponer pronto"
        dias <= 20 -> "Cobertura moderada para el mes"
        else -> "Stock suficiente para el periodo"
    }

    val hayRiesgo = resumen.totalDineroEnRiesgo > 0.01
    val valorRiesgo = if (hayRiesgo) {
        "$simbolo ${String.format(Locale.US, "%.2f", resumen.totalDineroEnRiesgo)}"
    } else {
        "Sin riesgo"
    }
    val detalleRiesgo = when {
        !hayRiesgo -> "Existencias al día sin riesgo de merma"
        resumen.totalDineroRiesgoInmediato > 0.01 && resumen.totalDineroRiesgoProyectado > 0.01 ->
            "Merma hoy: $simbolo ${String.format(Locale.US, "%.0f", resumen.totalDineroRiesgoInmediato)} · " +
                "Proyección: $simbolo ${String.format(Locale.US, "%.0f", resumen.totalDineroRiesgoProyectado)}"
        resumen.totalUnidadesRiesgoVencimiento > 0.01 ->
            "${formatearNumeroAnalitica(resumen.totalUnidadesRiesgoVencimiento)} unid. sin salida antes de caducar"
        else ->
            "${formatearNumeroAnalitica(resumen.totalUnidadesBloqueadas)} unid. en cuarentena"
    }

    val detalleRitmo = if (resumen.totalVendidoUltimos30Dias > 0.0) {
        val promedio = if (resumen.promedioVentaDiaria > 0.001) {
            " · ~${String.format(Locale.US, "%.1f", resumen.promedioVentaDiaria)}/día"
        } else {
            ""
        }
        "${resumen.ritmoDetalle}$promedio"
    } else {
        "Sin rotación en 30 días"
    }

    return listOf(
        IndicadorAnalitico(
            titulo = "Ritmo de salida (30 días)",
            valor = "${formatearNumeroAnalitica(resumen.totalVendidoUltimos30Dias)} unid.",
            etiqueta = if (frecuencia != FrecuenciaDemanda.SIN_SALIDAS) frecuencia.etiqueta else "SIN SALIDAS",
            colorEtiqueta = colorFrecuencia,
            detalle = detalleRitmo,
            icono = FeatherIcons.BarChart2
        ),
        IndicadorAnalitico(
            titulo = "Autonomía del stock",
            valor = if (dias != null) "$dias días" else "Sin salidas",
            etiqueta = when {
                dias == null -> null
                dias == 0 -> "AGOTADO"
                dias <= 7 -> "REABASTECER"
                else -> "COBERTURA"
            },
            colorEtiqueta = colorAutonomia,
            detalle = detalleAutonomia,
            icono = FeatherIcons.Clock
        ),
        IndicadorAnalitico(
            titulo = "Capital en riesgo",
            valor = valorRiesgo,
            etiqueta = if (hayRiesgo) "RIESGO" else "PROTEGIDO",
            colorEtiqueta = if (hayRiesgo) EstiloApple.rojo else EstiloApple.verde,
            detalle = detalleRiesgo,
            icono = if (hayRiesgo) FeatherIcons.AlertTriangle else FeatherIcons.Shield
        )
    )
}

/**
 * Formatea valores numéricos analíticos suprimiendo decimales sobrantes si es entero.
 */
internal fun formatearNumeroAnalitica(valor: Double): String {
    return if (abs(valor - round(valor)) < 0.01) {
        valor.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", valor)
    }
}
