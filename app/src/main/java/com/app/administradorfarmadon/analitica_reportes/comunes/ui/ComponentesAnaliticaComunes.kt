package com.app.administradorfarmadon.analitica_reportes.comunes.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstadoVacioApple
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Piezas visuales compartidas por TODAS las secciones de Analítica.
 *
 * Son el "lenguaje" del módulo: si estas piezas cambian, cambian las siete
 * secciones a la vez (Resumen, Ventas, Rentabilidad, Inventario, Compras,
 * Clientes y Caja). Por eso viven aquí y no repetidas en cada panel (F1).
 *
 * Todas usan los tokens de [EstiloApple]: ninguna lleva colores ni medidas
 * propias.
 */

/**
 * Tarjeta de indicador con el aspecto de iOS: tarjeta blanca con borde de
 * pelo, el nombre del indicador en gris y la cifra protagonista debajo.
 *
 * El pie (la etiqueta) va como texto gris y no como pastilla: informa sin
 * gritar, y solo se pinta de rojo cuando el dato es un problema real.
 *
 * @param titulo Nombre del indicador.
 * @param valor Cifra o dato principal.
 * @param tag Explicación corta del indicador.
 * @param esPositivo false cuando el indicador es una mala señal.
 * @param icono Icono del indicador.
 * @param s Medidas adaptativas (reservado; no afecta al diseño actual).
 * @param modifier Modificador del contenedor.
 * @param colorValor Color de la cifra (por ejemplo, azul para el total).
 */
@Composable
fun MetricKpiSaaS(
    titulo: String,
    valor: String,
    tag: String,
    esPositivo: Boolean = true,
    icono: ImageVector = Icons.Default.TrendingUp,
    s: MedidaAdaptativa? = null,
    modifier: Modifier = Modifier,
    colorValor: Color = FDColors.TextPrimary
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = EstiloApple.textoMuted,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloGrupo.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = EstiloApple.textoMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = valor,
                style = EstiloApple.cifra.copy(
                    fontSize = 23.sp,
                    letterSpacing = (-0.5).sp,
                    fontFeatureSettings = "tnum"
                ),
                color = if (!esPositivo) EstiloApple.rojo else EstiloApple.textoTitulo,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (tag.isNotBlank()) {
                Text(
                    text = tag,
                    style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
                    color = if (esPositivo) EstiloApple.textoSecundario else EstiloApple.rojo,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Máximo de filas que muestra un bloque de la analítica.
 *
 * Un bloque no lleva su propio scroll: la página entera se desplaza como una
 * sola. Si hay más elementos, el bloque dice cuántos son (sin esconderlos ni
 * inventarlos) para que la persona sepa que puede filtrar o buscar.
 */
const val MAXIMO_FILAS_ANALITICA = 5

/**
 * Pie de un bloque acotado: dice cuántos elementos más hay, sin abrir un
 * scroll dentro del bloque.
 *
 * @param texto Texto del pie (por ejemplo, "y 7 canales más").
 */
@Composable
fun PieListaAcotada(texto: String) {
    Text(
        text = texto,
        style = EstiloApple.cuerpoPequeno.copy(fontSize = 12.sp),
        color = FDColors.TextTertiary,
        modifier = Modifier.padding(top = 8.dp)
    )
}

/**
 * Tarjeta de panel con el aspecto de iOS: blanca, con borde de pelo, esquinas
 * de 12 dp y aire interior de 16 dp.
 *
 * Es el contenedor de todas las secciones: así los paneles se ven como
 * hermanos (mismo fondo, mismo borde, mismo aire) y no como cajas sueltas.
 *
 * @param modifier Modificador del contenedor.
 * @param contenido Contenido del panel.
 */
@Composable
fun TarjetaPanelAnalytics(
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, EstiloApple.bordeTarjeta),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = contenido
        )
    }
}

/**
 * Rótulo de un panel con el aspecto de iOS: icono discreto y título en
 * seminegrita, con su tamaño de lectura comfortable.
 *
 * @param texto Nombre del panel.
 * @param icono Icono opcional a la izquierda.
 * @param colorIcono Color del icono.
 * @param modifier Modificador del contenedor (usa `weight(1f)` si comparte
 * fila con otro elemento, para que ese elemento nunca quede sin espacio).
 */
@Composable
fun TituloPanelAnalytics(
    texto: String,
    icono: ImageVector? = null,
    colorIcono: Color = EstiloApple.grisIcono,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (icono != null) {
            Icon(
                imageVector = icono,
                contentDescription = null,
                tint = colorIcono,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = texto,
            style = EstiloApple.cuerpo.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = FDColors.TextPrimary
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
    }
}

/**
 * Cifra pequeña de iOS: el dato grande y su nombre, sobre una ficha gris
 * ("inset"), sin bordes que griten.
 *
 * @param label Nombre del dato.
 * @param valor Cifra.
 * @param color Color de la cifra.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun MetricMiniSaaS(
    label: String,
    valor: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(vertical = 10.dp, horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = valor,
            style = EstiloApple.cifra.copy(fontSize = 16.sp),
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = EstiloApple.cuerpoPequeno.copy(fontSize = 11.sp),
            color = FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Estado vacío de iOS: icono en un círculo suave, título y explicación.
 *
 * @param titulo Qué falta, en una frase corta.
 * @param subtitulo Explicación honesta del motivo.
 * @param modifier Modificador del contenedor.
 */
@Composable
fun EstadoVacioSaaS(
    titulo: String,
    subtitulo: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        EstadoVacioApple(
            icono = Icons.Default.Inbox,
            titulo = titulo,
            detalle = subtitulo
        )
    }
}

/**
 * Línea de desglose financiero con el aire de iOS: el concepto a la izquierda
 * y el monto a la derecha, sin boxes.
 *
 * @param concepto Nombre del concepto.
 * @param monto Monto del concepto (con el símbolo de la moneda del negocio).
 * @param colorMonto Color del monto.
 * @param esDestacada true si es la línea que resume el desglose.
 */
@Composable
fun DesgloseLineaFinanciera(
    concepto: String,
    monto: String,
    colorMonto: Color,
    esDestacada: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = concepto,
            style = if (esDestacada) {
                EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold)
            } else {
                EstiloApple.cuerpoPequeno.copy(fontSize = 13.sp)
            },
            color = if (esDestacada) FDColors.TextPrimary else FDColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = monto,
            style = EstiloApple.cuerpo.copy(
                fontSize = if (esDestacada) 15.sp else 14.sp,
                fontWeight = FontWeight.SemiBold
            ),
            color = colorMonto,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Estado de una venta con el aspecto de iOS: cápsula de color con la palabra
 * clara (Cobrada, Dev. Parcial, Devuelta, Anulada).
 *
 * @param estado Estado real de la venta.
 */
@Composable
fun BadgeEstadoVenta(estado: String) {
    val (texto, colorPunto) = when (estado) {
        Venta.ESTADO_COMPLETADA -> "Cobrada" to EstiloApple.verde
        Venta.ESTADO_DEVOLUCION_PARCIAL -> "Dev. parcial" to EstiloApple.ambar
        Venta.ESTADO_DEVOLUCION_TOTAL -> "Devuelta" to EstiloApple.rojo
        Venta.ESTADO_ANULADA -> "Anulada" to EstiloApple.textoMuted
        else -> estado to EstiloApple.textoMuted
    }
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = EstiloApple.fondoPista,
        border = BorderStroke(0.8.dp, EstiloApple.bordeTarjeta)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .background(colorPunto, androidx.compose.foundation.shape.CircleShape)
            )
            Text(
                text = texto,
                style = EstiloApple.cuerpoPequeno.copy(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = EstiloApple.textoSecundario
                ),
                maxLines = 1
            )
        }
    }
}
