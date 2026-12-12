package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import compose.icons.feathericons.BarChart2
import compose.icons.feathericons.Clock
import compose.icons.feathericons.Shield
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.compartido.ui.apple.toqueApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProveedorHabitualProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.RitmoReposicion
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Tablero visual de la analítica del producto.
 *
 * Muestra tres hechos en unidades que la farmacia entiende: ventas en cajas,
 * existencia contra el mínimo y tiempo de entrega del proveedor. No repite
 * titulares ni párrafos: cada tarjeta tiene una cifra, una cápsula y, cuando
 * aporta, una barra visual.
 *
 * @param resumen Cálculo real de los últimos 30 días.
 * @param producto Ficha con existencias, mínimo y presentaciones.
 * @param ritmo Ritmo medido del proveedor; null si aún no hay historial.
 * @param ritmoCargando true mientras se leen pedidos y recepciones.
 * @param errorRitmo Causa real si la medición del proveedor falló.
 * @param esCompacto true cuando el ancho obliga a dos columnas.
 * @param modifier Modificador del bloque.
 */
@Composable
fun TableroMetricasProducto(
    resumen: ResumenAnaliticaProducto,
    producto: MoldeProductos,
    ritmo: RitmoReposicion?,
    ritmoCargando: Boolean,
    errorRitmo: String?,
    esCompacto: Boolean,
    onVerDevoluciones: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val lenguaje = remember(producto) { LenguajeProducto(producto) }

    val ventasNetas = resumen.ventasNetas30Dias
    val ticketsTotales = resumen.ticketsVenta30Dias
    val devueltas = resumen.ticketsDevueltos30Dias
    val ventasTexto = when {
        resumen.totalConsumoFisico30Dias > 0.001 -> resumen.totalVendidoTexto.ifBlank {
            lenguaje.formatear(resumen.totalConsumoFisico30Dias)
        }
        // Hubo venta(s), pero todas se devolvieron: el neto es CERO, no
        // "sin ventas". Decir "sin ventas" arriba y "1 venta" abajo era una
        // contradicción de lectura (R3).
        ticketsTotales > 0 -> "0 ventas netas"
        else -> "Sin ventas"
    }
    val stockTexto = lenguaje.formatear(producto.stockVendible)
    val minimoTexto = lenguaje.formatear(producto.stockMinimoBase)
    val stockVendible = producto.stockVendible
    val minimoFisico = producto.stockMinimoBase
    val agotado = stockVendible <= 0.001
    val sinMinimo = minimoFisico <= 0.0
    // "Bajo" es estrictamente menor; en el mínimo exacto se repone, pero no
    // se miente diciendo que la existencia no alcanza el umbral.
    val bajoMinimo = !agotado && !sinMinimo &&
        stockVendible < minimoFisico - 0.001
    val enMinimo = !agotado && !sinMinimo &&
        kotlin.math.abs(stockVendible - minimoFisico) <= 0.001
    val estadoStock = when {
        agotado -> "Agotado"
        sinMinimo -> "Sin mínimo definido"
        bajoMinimo -> "Bajo el mínimo"
        enMinimo -> "En el mínimo"
        else -> "Sobre el mínimo"
    }
    val tieneProveedor = ProveedorHabitualProducto.tieneProveedor(producto)
    val proveedorValor = when {
        !tieneProveedor -> "Sin proveedor"
        ritmo?.tiempoReposicionDias != null -> textoDias(ritmo.tiempoReposicionDias)
        ritmoCargando -> "Midiendo…"
        errorRitmo != null -> "No disponible"
        else -> "Sin historial"
    }
    val proveedorDetalle = when {
        !tieneProveedor -> "Asigna uno arriba para poder pedir"
        ritmo?.tiempoReposicionDias != null -> {
            val compra = ritmo.cicloCompraDias?.let { "compra cada ${textoDias(it)}" }
                ?: "aún sin ritmo de compra"
            "${ritmo.muestrasReposicion} pedidos · $compra"
        }
        ritmoCargando -> "Leyendo pedidos y recepciones"
        errorRitmo != null -> "No se pudo medir la entrega"
        else -> "Sin pedidos registrados"
    }

    val tarjetaVentas: @Composable (Modifier) -> Unit = { tarjetaModifier ->
        val etiquetaVentas = when {
            ventasNetas > 0 -> if (ventasNetas == 1) "1 venta neta" else "$ventasNetas ventas netas"
            ticketsTotales > 0 -> if (devueltas >= ticketsTotales) {
                if (ticketsTotales == 1) "Venta devuelta" else "Todas devueltas"
            } else {
                "Con devolución"
            }
            else -> "Sin ventas"
        }
        val detalleVentas = if (ticketsTotales > 0) {
            val hechas = if (ticketsTotales == 1) "1 venta" else "$ticketsTotales ventas"
            val devueltasTexto = if (devueltas == 1) "1 devolución" else "$devueltas devoluciones"
            val ecuacion = if (ventasNetas <= 0) " = 0 netas" else ""
            "$hechas · $devueltasTexto$ecuacion"
        } else {
            "Sin movimiento en 30 días"
        }
        val tieneDevoluciones = devueltas > 0
        val modifierVentas = if (tieneDevoluciones) {
            tarjetaModifier.toqueApple { onVerDevoluciones() }
        } else {
            tarjetaModifier
        }
        TarjetaMetrica(
            titulo = "Ventas · 30 días",
            valor = ventasTexto,
            etiqueta = etiquetaVentas,
            colorEtiqueta = when {
                ventasNetas > 0 -> EstiloApple.acento
                ticketsTotales > 0 -> FDColors.Warning
                else -> FDColors.TextSecondary
            },
            detalle = if (tieneDevoluciones) "$detalleVentas · Ver en Kardex" else detalleVentas,
            icono = FeatherIcons.BarChart2,
            colorIcono = FDColors.TextTertiary,
            modifier = modifierVentas
        )
    }

    val tarjetaStock: @Composable (Modifier) -> Unit = { tarjetaModifier ->
        TarjetaMetrica(
            titulo = "En tu estante",
            valor = stockTexto,
            etiqueta = estadoStock,
            colorEtiqueta = when {
                agotado || bajoMinimo -> EstiloApple.rojo
                sinMinimo -> FDColors.TextSecondary
                else -> EstiloApple.verde
            },
            detalle = if (minimoFisico > 0.0) "Mínimo $minimoTexto" else "Sin mínimo definido",
            icono = FeatherIcons.Shield,
            colorIcono = FDColors.TextTertiary,
            modifier = tarjetaModifier
        ) {
            GaugeStock(
                stock = stockVendible,
                minimo = minimoFisico
            )
        }
    }

    val tarjetaProveedor: @Composable (Modifier) -> Unit = { tarjetaModifier ->
        TarjetaMetrica(
            titulo = "Proveedor",
            valor = proveedorValor,
            etiqueta = when {
                !tieneProveedor -> "Falta asignarlo"
                ritmo?.tiempoReposicionDias != null -> "Entrega medida"
                ritmoCargando -> "Midiendo"
                errorRitmo != null -> "Revisar"
                else -> "Sin datos"
            },
            colorEtiqueta = when {
                !tieneProveedor -> FDColors.Warning
                ritmo?.tiempoReposicionDias != null -> EstiloApple.acento
                errorRitmo != null -> EstiloApple.ambar
                else -> FDColors.TextSecondary
            },
            detalle = proveedorDetalle,
            icono = FeatherIcons.Clock,
            colorIcono = FDColors.TextTertiary,
            modifier = tarjetaModifier
        )
    }

    if (esCompacto) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                tarjetaVentas(Modifier.weight(1f).fillMaxHeight())
                tarjetaStock(Modifier.weight(1f).fillMaxHeight())
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
            ) {
                tarjetaProveedor(Modifier.weight(1f).fillMaxHeight())
            }
        }
    } else {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            tarjetaVentas(Modifier.weight(1f).fillMaxHeight())
            tarjetaStock(Modifier.weight(1f).fillMaxHeight())
            tarjetaProveedor(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

/**
 * Tarjeta base del tablero: título pequeño, cifra grande, cápsula y detalle.
 *
 * @param titulo Concepto que se mide.
 * @param valor Cifra principal en unidad de compra.
 * @param etiqueta Cápsula corta de estado.
 * @param colorEtiqueta Color de la cápsula.
 * @param detalle Línea breve de contexto.
 * @param icono Icono del concepto.
 * @param colorIcono Color del icono.
 * @param modifier Modificador de la tarjeta.
 * @param contenido Contenido visual opcional (medidor de stock).
 */
@Composable
private fun TarjetaMetrica(
    titulo: String,
    valor: String,
    etiqueta: String,
    colorEtiqueta: Color,
    detalle: String,
    icono: ImageVector,
    colorIcono: Color,
    modifier: Modifier = Modifier,
    contenido: @Composable ColumnScope.() -> Unit = {}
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
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icono,
                    contentDescription = null,
                    tint = colorIcono,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = titulo.uppercase(),
                    style = EstiloApple.tituloColumna,
                    color = FDColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = valor,
                style = EstiloApple.cuerpo.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                color = FDColors.TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            InsigniaCapsula(texto = etiqueta, color = colorEtiqueta, colorTexto = FDColors.TextPrimary)

            Text(
                text = detalle,
                style = EstiloApple.auxiliar.copy(fontSize = 12.sp, lineHeight = 16.sp),
                color = FDColors.TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            contenido()
        }
    }
}

/**
 * Medidor horizontal de existencia contra el mínimo.
 *
 * La barra llena es el stock actual; la línea vertical marca el mínimo. Un
 * stock por debajo del mínimo se pinta en rojo, cerca del mínimo en ámbar y
 * con holgura en verde.
 *
 * @param stock Existencia actual en cajas del envase maestro.
 * @param minimo Mínimo configurado en cajas del envase maestro.
 */
@Composable
private fun GaugeStock(stock: Double, minimo: Double) {
    val techo = maxOf(stock, minimo * 2.0, 1.0)
    val fraccionStock = (stock / techo).toFloat().coerceIn(0.02f, 1f)
    val fraccionAnimada by animateFloatAsState(
        targetValue = fraccionStock,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "medidorStock"
    )
    val fraccionMinimo = (minimo / techo).toFloat().coerceIn(0f, 1f)
    val color = when {
        minimo > 0.0 && stock < minimo - 0.001 -> EstiloApple.rojo
        minimo > 0.0 && stock <= minimo * 1.5 -> EstiloApple.ambar
        else -> EstiloApple.verde
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(6.dp))
                .background(EstiloApple.fondoPista)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraccionAnimada)
                .fillMaxHeight()
                .clip(RoundedCornerShape(6.dp))
                .background(color)
        )
        if (minimo > 0.0) {
            Box(
                modifier = Modifier
                    .offset(x = maxWidth * fraccionMinimo)
                    .width(2.dp)
                    .fillMaxHeight()
                    .background(FDColors.TextPrimary.copy(alpha = 0.55f))
            )
        }
    }
}

/**
 * Formatea valores numéricos analíticos suprimiendo decimales sobrantes si es entero.
 *
 * @param valor Número real.
 * @return Texto corto sin ruido decimal.
 */
internal fun formatearNumeroAnalitica(valor: Double): String {
    return if (abs(valor - round(valor)) < 0.01) {
        valor.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", valor)
    }
}

/**
 * Texto de días con singular y plural correctos.
 *
 * @param dias Cantidad de días.
 * @return "1 día" o "10 días".
 */
private fun textoDias(dias: Int): String =
    if (dias == 1) "1 día" else "$dias días"
