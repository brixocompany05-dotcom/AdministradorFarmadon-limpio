package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.analitica

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.ValorInventarioHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BotonPastilla
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.InsigniaCapsula
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ResumenAnaliticaProducto
import java.util.Locale

/**
 * Tarjeta Gráfica Vívida de Rentabilidad y Capital (Estándar Apple iPadOS).
 *
 * Elimina las tablas aburridas y muestra:
 * 1. Anillo Visual de Margen (Apple Activity Ring).
 * 2. Barra Dual de Reparto (Costo Invertido vs Ganancia Pura).
 * 3. Dos bloques comparativos de capital (Invertido en Bodega vs Retorno al Venderse).
 */
@Composable
fun CardRentabilidadYCapitalVisual(
    resumen: ResumenAnaliticaProducto,
    producto: MoldeProductos,
    simbolo: String,
    onAjustarPrecio: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val financially = resumen.metricasFinancieras
    val lenguaje = remember(producto) { LenguajeProducto(producto) }
    val stockParaRetorno = producto.stockVendible
    val stockTexto = lenguaje.formatear(stockParaRetorno)

    val margenRealPct = financially.margenPorcentaje.toFloat()
    val hayPerdida = margenRealPct < -0.01f
    val sinGanancia = !hayPerdida && margenRealPct <= 0.01f
    // El anillo solo dibuja margen positivo; el número y la insignia conservan
    // el signo real para no disfrazar una venta a pérdida como 0 %.
    val margenAnilloPct = margenRealPct.coerceIn(0f, 100f)
    val gananciaUnit = financially.precioVenta - financially.precioCompra
    val perdidaUnitaria = -gananciaUnit
    // Capital y retorno deben medir la misma mercadería vendible: incluir el
    // costo de una muestra que no se vende inventaba una pérdida o una ganancia.
    val capitalInvertido = remember(producto.lotes) {
        ValorInventarioHelper.valorDeLotesVendibles(producto.lotes.values)
    }
    val retornoPotencial = stockParaRetorno * financially.precioVenta
    val resultadoPotencial = retornoPotencial - capitalInvertido
    val hayPerdidaPotencial = resultadoPotencial < -0.001
    val sinGananciaPotencial = !hayPerdidaPotencial && resultadoPotencial <= 0.001

    var animar by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animar = true }

    // Dibujo de datos vivo al abrir (900ms): barrido + conteo del centro.
    val objetivoSweep = if (animar) {
        if (hayPerdida) 360f else (margenAnilloPct / 100f) * 360f
    } else {
        0f
    }
    val sweepAnimado by animateFloatAsState(
        targetValue = objetivoSweep,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "sweepMargen"
    )
    val porcentajeAnimado by animateFloatAsState(
        targetValue = if (animar) margenRealPct else 0f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "conteoMargen"
    )

    Surface(
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
        shadowElevation = 0.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cabecera de la tarjeta
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Margen por venta",
                    style = EstiloApple.cuerpo.copy(
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = EstiloApple.textoTitulo
                )
                InsigniaCapsula(
                    texto = when {
                        hayPerdida -> "Venta a pérdida"
                        sinGanancia -> "Sin ganancia"
                        margenRealPct >= 40f -> "Alta Rentabilidad"
                        margenRealPct >= 20f -> "Rentabilidad Media"
                        else -> "Margen Ajustado"
                    },
                    color = when {
                        hayPerdida -> EstiloApple.rojo
                        sinGanancia -> EstiloApple.textoMuted
                        margenRealPct >= 40f -> EstiloApple.verde
                        else -> EstiloApple.acento
                    },
                    colorTexto = EstiloApple.textoTitulo
                )
            }

            // Anillo Visual Apple de Rentabilidad
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier.size(136.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val trackColor = EstiloApple.fondoPista
                    val gradient = remember(hayPerdida) {
                        if (hayPerdida) {
                            Brush.sweepGradient(
                                listOf(EstiloApple.rojo.copy(alpha = 0.55f), EstiloApple.rojo)
                            )
                        } else {
                            Brush.sweepGradient(listOf(EstiloApple.acento, EstiloApple.verde))
                        }
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 14.dp.toPx()
                        drawCircle(
                            color = trackColor,
                            style = Stroke(width = strokeWidth)
                        )
                        drawArc(
                            brush = gradient,
                            startAngle = -90f,
                            sweepAngle = sweepAnimado,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (financially.costoPorDefinir) "—" else "${String.format(Locale.US, "%.0f", porcentajeAnimado)}%",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = when {
                                    financially.costoPorDefinir -> EstiloApple.textoMuted
                                    hayPerdida -> EstiloApple.rojo
                                    else -> EstiloApple.textoTitulo
                                }
                            )
                        )
                        Text(
                            text = when {
                                financially.costoPorDefinir -> "COSTO POR DEFINIR"
                                hayPerdida -> "PÉRDIDA"
                                else -> "MARGEN"
                            },
                            style = EstiloApple.auxiliar.copy(
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp,
                                color = when {
                                    financially.costoPorDefinir -> EstiloApple.textoSecundario
                                    hayPerdida -> EstiloApple.rojo
                                    else -> EstiloApple.textoMuted
                                }
                            )
                        )
                    }
                }
            }

            // Barra Dual de Reparto (Costo vs Ganancia), sin tarjeta anidada:
            // el gráfico vive directamente sobre la tarjeta principal (R31).
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (financially.costoPorDefinir) {
                            Text(
                                text = "Costo por definir · margen no calculable",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = EstiloApple.textoSecundario
                                )
                            )
                        } else {
                            Text(
                                text = "■ Costo: $simbolo ${String.format(Locale.US, "%.2f", financially.precioCompra)}",
                                style = EstiloApple.cuerpoPequeno.copy(
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = EstiloApple.acento
                                )
                            )
                            if (!sinGanancia) {
                                Text(
                                    text = if (hayPerdida) {
                                        "■ Pérdida: −$simbolo ${String.format(Locale.US, "%.2f", perdidaUnitaria)}"
                                    } else {
                                        "■ Ganancia: +$simbolo ${String.format(Locale.US, "%.2f", gananciaUnit)}"
                                    },
                                    style = EstiloApple.cuerpoPequeno.copy(
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hayPerdida) EstiloApple.rojo else EstiloApple.verde
                                    )
                                )
                            }
                        }
                    }

                    // Barra dual: con ganancia reparte la venta entre costo y
                    // utilidad; con pérdida reparte el costo entre lo que la venta
                    // alcanza a cubrir y lo que se pierde. Nunca pinta verde sin
                    // ganancia real.
                    val totalBarra = if (hayPerdida) {
                        financially.precioCompra
                    } else {
                        financially.precioVenta
                    }
                    val fraccionObjetivo = if (totalBarra > 0.0001) {
                        if (hayPerdida) {
                            (financially.precioVenta / totalBarra).toFloat()
                        } else {
                            (financially.precioCompra / totalBarra).toFloat()
                        }.coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    val fraccionCubierta by animateFloatAsState(
                        targetValue = if (animar) fraccionObjetivo else 0f,
                        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
                        label = "fraccionBarra"
                    )
                    val colorResultado = if (hayPerdida) EstiloApple.rojo else EstiloApple.verde

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(EstiloApple.fondoPista)
                    ) {
                        Row(modifier = Modifier.fillMaxSize()) {
                            val pesoCubierto = fraccionCubierta.coerceIn(0f, 1f)
                            val pesoResultado = 1f - pesoCubierto
                            if (pesoCubierto > 0.001f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(pesoCubierto)
                                        .background(EstiloApple.acento)
                                )
                            }
                            if (pesoResultado > 0.001f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .weight(pesoResultado)
                                        .background(colorResultado)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (hayPerdida) {
                                "Venta cubre (${String.format(Locale.US, "%.0f", fraccionCubierta * 100)}%)"
                            } else {
                                "Inversión unitaria (${String.format(Locale.US, "%.0f", fraccionCubierta * 100)}%)"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoMuted)
                        )
                        Text(
                            text = "P. Venta: $simbolo ${String.format(Locale.US, "%.2f", financially.precioVenta)}",
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = EstiloApple.textoTitulo)
                        )
                    }
                }

            // Dos bloques de capital en bodega (Money Stack)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Invertido en bodega",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoMuted)
                    )
                    Text(
                        text = "$simbolo ${String.format(Locale.US, "%.2f", capitalInvertido)}",
                        style = EstiloApple.cuerpo.copy(fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontFeatureSettings = "tnum", color = EstiloApple.textoTitulo)
                    )
                    Text(
                        text = "$stockTexto al costo",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = EstiloApple.textoSecundario)
                    )
                }

                Box(
                    modifier = Modifier
                        .width(0.5.dp)
                        .height(52.dp)
                        .background(EstiloApple.separador.copy(alpha = 0.6f))
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = "Retorno al venderse",
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = EstiloApple.textoMuted)
                    )
                    Text(
                        text = "$simbolo ${String.format(Locale.US, "%.2f", retornoPotencial)}",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                            color = when {
                                hayPerdidaPotencial -> EstiloApple.rojo
                                sinGananciaPotencial -> EstiloApple.textoTitulo
                                else -> EstiloApple.verde
                            }
                        )
                    )
                    Text(
                        text = when {
                            hayPerdidaPotencial ->
                                "−$simbolo ${String.format(Locale.US, "%.2f", -resultadoPotencial)} de pérdida"
                            sinGananciaPotencial -> "= costo"
                            else ->
                                "+$simbolo ${String.format(Locale.US, "%.2f", resultadoPotencial)} ganancia"
                        },
                        style = EstiloApple.auxiliar.copy(fontSize = 11.sp, color = if (hayPerdidaPotencial) EstiloApple.rojo else EstiloApple.textoSecundario)
                    )
                }
            }

            if (hayPerdida || sinGanancia) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    BotonPastilla(
                        texto = "Ajustar precio",
                        onClick = onAjustarPrecio
                    )
                }
            }
        }
    }
}

