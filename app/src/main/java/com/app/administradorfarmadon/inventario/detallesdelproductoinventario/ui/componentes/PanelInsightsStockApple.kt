package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.componentes

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper

/**
 * Panel lateral de Métricas Ejecutivas y Radar de Inventario estilo Apple iPadOS.
 *
 * Transforma el espacio libre del workspace en un centro de control de alto valor:
 * - Capital inmovilizado y retorno comercial proyectado con barra dual animada.
 * - Próximo vencimiento con semáforo de días restantes.
 * - Ubicación física en mostrador y comprobación del piso mínimo de seguridad.
 *
 * @param producto Ficha canónica del producto [MoldeProductos].
 * @param totalStock Existencias consolidadas en tienda.
 * @param stockMinimo Umbral de alerta de reposición.
 * @param valorTotalInventario Inversión en costo del stock actual.
 * @param nearestExpiryLote Lote más próximo a vencer.
 * @param diasVencimiento Días calculados hasta el primer vencimiento.
 * @param loteEnUso Lote activo en dispensación FEFO.
 * @param modifier Modificador de layout.
 */
@Composable
internal fun PanelInsightsStockApple(
    producto: MoldeProductos,
    totalStock: Double,
    stockMinimo: Double,
    valorTotalInventario: Double,
    nearestExpiryLote: LoteProducto?,
    diasVencimiento: Int?,
    loteEnUso: LoteProducto?,
    modifier: Modifier = Modifier
) {
    // ── 1. CÁLCULOS DERIVADOS DE CAPITAL Y RETORNO COMERCIAL (SSOT) ──
    val costoUnitario = remember(producto, nearestExpiryLote, loteEnUso) {
        val loteCosto = nearestExpiryLote?.costoCompraUnitario?.takeIf { it > 0.001 }
            ?: loteEnUso?.costoCompraUnitario?.takeIf { it > 0.001 }
            ?: producto.precioCompra.takeIf { it > 0.001 }
            ?: 0.0
        if (loteCosto > 0.001) loteCosto
        else if (totalStock > 0.001 && valorTotalInventario > 0.001) (valorTotalInventario / totalStock)
        else 0.0
    }

    val precioUnitario = remember(producto) {
        if (producto.precioVenta > 0) producto.precioVenta
        else producto.presentaciones.firstOrNull()?.precioventa ?: 0.0
    }

    val inversionCosto = if (valorTotalInventario > 0.001) valorTotalInventario else (totalStock * costoUnitario)
    val retornoVenta = totalStock * precioUnitario
    // Sin stock no hay capital ni retorno que mostrar. Y sin costo o sin precio
    // no existe ganancia real: un 100 % de margen era una cifra inventada (R3/R11).
    val hayStock = totalStock > 0.001
    val hayCosto = hayStock && inversionCosto > 0.001
    val hayPrecio = hayStock && precioUnitario > 0.001
    // La ganancia puede ser negativa: el valor de mostrador no siempre cubre el
    // costo. Recortarla a cero escondía la pérdida real (R3/R19).
    val gananciaProyectada = if (hayCosto && hayPrecio) retornoVenta - inversionCosto else 0.0
    val hayPerdida = hayCosto && hayPrecio && gananciaProyectada < -0.001
    val sinGanancia = hayCosto && hayPrecio && !hayPerdida && gananciaProyectada <= 0.001
    // El costo se lee en gris; el valor de venta toma el color del resultado:
    // verde si deja ganancia, rojo si vende a pérdida y neutro si falta un dato.
    val colorValorVenta = when {
        !hayStock || !hayPrecio -> FDColors.TextSecondary
        hayPerdida -> EstiloApple.rojo
        else -> EstiloApple.verde
    }
    val porcentajeMargen = remember(retornoVenta, gananciaProyectada, hayCosto, hayPrecio) {
        if (hayCosto && hayPrecio && retornoVenta > 0.001) {
            (gananciaProyectada / retornoVenta) * 100.0
        } else {
            0.0
        }
    }

    // ── 2. CÁLCULO DE DIAS HASTA EL VENCIMIENTO DEL LOTE EN USO ──
    // El radar mira el lote que realmente sale en caja. Si no hay uno
    // vendible, usa el lote más próximo como referencia física, sin llamarlo
    // "lote más próximo" como si se consumiera.
    val loteFoco = loteEnUso ?: nearestExpiryLote
    // Sin fecha registrada no se inventa una vida útil de 180 días: el radar
    // muestra un estado neutro y pide completar la fecha (R3/R11/R19).
    val diasRestantes = remember(diasVencimiento, loteFoco) {
        if (loteFoco == null) {
            diasVencimiento
        } else {
            loteFoco.vencimiento
                .takeIf { it.isNotBlank() }
                ?.let { ProductDetailMapper.diasHastaVencer(it) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── TARJETA 1: CAPITAL INMOVILIZADO Y RENTABILIDAD VISUAL ──
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Capital y retorno",
                        style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = when {
                            !hayStock -> "Sin stock disponible"
                            !hayPrecio && !hayCosto -> "Sin precio ni costo"
                            !hayPrecio -> "Sin precio de venta"
                            !hayCosto -> "Sin costo registrado"
                            sinGanancia -> "Sin ganancia"
                            else -> "${String.format(java.util.Locale.US, "%.1f", porcentajeMargen)}% margen base"
                        },
                        style = EstiloApple.auxiliar.copy(fontWeight = FontWeight.Bold, fontSize = 11.5.sp),
                        color = when {
                            !hayPrecio || !hayCosto || sinGanancia -> FDColors.TextSecondary
                            hayPerdida -> EstiloApple.rojo
                            else -> EstiloApple.verde
                        }
                    )
                }

                // Cuadrícula de 2 valores monetarios limpios
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Tile Costo
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Costo del stock",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                text = when {
                                    !hayStock -> "—"
                                    hayCosto -> MonedaHelper.formatearSimple(inversionCosto)
                                    else -> "Sin costo"
                                },
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = FDColors.TextSecondary
                            )
                        }
                    }

                    // Tile Venta
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(EstiloApple.fondoPista)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Valor a precio base",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                                color = FDColors.TextSecondary
                            )
                            Text(
                                text = when {
                                    !hayStock -> "—"
                                    hayPrecio -> MonedaHelper.formatearSimple(retornoVenta)
                                    else -> "Sin precio"
                                },
                                style = EstiloApple.tituloSeccion.copy(
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace
                                ),
                                color = colorValorVenta
                            )
                        }
                    }
                }

                // Gráfico de barra dual animada (Costo vs Ganancia), solo cuando
                // ambos datos son reales. Sin costo o sin precio no se dibuja.
                if (hayCosto && hayPrecio) {
                    BarraDualGananciaVisual(
                        inversion = inversionCosto,
                        ganancia = gananciaProyectada
                    )
                }
            }
        }

        // ── TARJETA 2: PRÓXIMO VENCIMIENTO (VISUAL CIRCULAR) ──
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (loteEnUso != null) {
                        "Vencimiento en uso"
                    } else {
                        "Próximo vencimiento"
                    },
                    style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.Bold, fontSize = 13.5.sp),
                    color = FDColors.TextPrimary
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Visual circular animado del radar de días
                    RadarCircularVencimiento(dias = diasRestantes)

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        val loteTxt = loteFoco?.numero
                            ?.takeIf { it.isNotBlank() }
                            ?: "sin número"
                        val fechaTxt = loteFoco?.vencimiento
                            ?.takeIf { it.isNotBlank() }
                            ?: "sin fecha"
                        val encabezadoLote = when {
                            loteEnUso != null -> "Lote en uso: $loteTxt"
                            nearestExpiryLote != null -> "Sin lote vendible · referencia $loteTxt"
                            else -> "Sin lote vendible"
                        }

                        Text(
                            text = encabezadoLote,
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (diasRestantes == null) {
                                "Sin fecha de vencimiento"
                            } else {
                                "Caduca en $fechaTxt"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                            color = FDColors.TextSecondary
                        )

                        val estadoTexto = when {
                            diasRestantes == null -> "Falta fecha de vencimiento"
                            diasRestantes < 0 -> "Vencido · Retirar de anaquel"
                            diasRestantes <= 30 -> "Caducidad inminente"
                            diasRestantes <= 120 -> "Vence en menos de 4 meses"
                            else -> "Caducidad lejana"
                        }
                        val estadoColor = when {
                            diasRestantes == null -> FDColors.TextSecondary
                            diasRestantes <= 30 -> EstiloApple.rojo
                            diasRestantes <= 120 -> EstiloApple.ambar
                            else -> EstiloApple.verde
                        }

                        Text(
                            text = estadoTexto,
                            style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                            color = estadoColor
                        )

                        // El radar vigila la caducidad, no promete una venta: si el
                        // lote que vence primero es muestra o no tiene costo, se dice.
                        val avisoNoVendible = remember(loteFoco, producto.precioCompra) {
                            loteFoco?.let { VendibilidadLote.motivoNoVendible(it, producto.precioCompra) }
                        }
                        if (avisoNoVendible != null) {
                            Text(
                                text = "Este lote no se vende: $avisoNoVendible.",
                                style = EstiloApple.auxiliar.copy(fontSize = 11.5.sp),
                                color = EstiloApple.ambar
                            )
                        }
                    }
                }
            }
        }

        // ── TARJETA 3: UBICACIÓN FÍSICA Y PISO DE SEGURIDAD ──
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = EstiloApple.fondoTarjeta,
            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Fila Ubicación física
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.acento.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Place,
                            contentDescription = null,
                            tint = EstiloApple.acento,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val tieneUbicacion = producto.ubicacion.isNotBlank()
                        Text(
                            text = if (tieneUbicacion) producto.ubicacion else "Sin ubicación asignada",
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                            color = FDColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (tieneUbicacion) {
                                "Visible en venta rápida (POS)"
                            } else {
                                "No aparece en venta rápida (POS)"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = if (tieneUbicacion) FDColors.TextSecondary else EstiloApple.ambar
                        )
                    }
                }

                // Fila Piso de seguridad
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EstiloApple.fondoPista)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(EstiloApple.verde.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = EstiloApple.verde,
                            modifier = Modifier.size(16.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        val tolerancia = 0.001
                        val tieneMinimo = stockMinimo > tolerancia
                        Text(
                            text = if (tieneMinimo) {
                                "Mínimo: ${FormatoCantidadInventario.formatear(stockMinimo, producto)}"
                            } else {
                                "Sin mínimo de reposición"
                            },
                            style = EstiloApple.cuerpo.copy(fontWeight = FontWeight.SemiBold, fontSize = 13.sp),
                            color = FDColors.TextPrimary
                        )
                        // Estar en el mínimo no es estar por debajo: es el
                        // punto exacto en que toca reponer.
                        val bajoMinimo = tieneMinimo && totalStock < stockMinimo - tolerancia
                        val enMinimo = tieneMinimo &&
                            kotlin.math.abs(totalStock - stockMinimo) <= tolerancia
                        Text(
                            text = when {
                                !tieneMinimo -> "Sin aviso de reposición"
                                bajoMinimo -> "Por debajo del mínimo"
                                enMinimo -> "En el mínimo · repón cuando puedas"
                                else -> "Stock suficiente (" +
                                    FormatoCantidadInventario.formatear(totalStock, producto) + ")"
                            },
                            style = EstiloApple.auxiliar.copy(fontSize = 11.sp),
                            color = when {
                                !tieneMinimo -> FDColors.TextSecondary
                                bajoMinimo || enMinimo -> EstiloApple.ambar
                                else -> EstiloApple.verde
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Gráfico animado de la barra dual (costo de adquisición vs resultado comercial).
 *
 * Con ganancia reparte el valor de venta entre el costo recuperado (azul) y la
 * utilidad (verde). Con pérdida reparte la inversión entre lo que la venta
 * alcanza a cubrir (azul) y lo que se pierde (rojo). Nunca pinta verde cuando
 * no hay ganancia.
 */
@Composable
private fun BarraDualGananciaVisual(
    inversion: Double,
    ganancia: Double
) {
    val esPerdida = ganancia < -0.001
    val sinGanancia = !esPerdida && ganancia <= 0.001
    val perdida = if (esPerdida) -ganancia else 0.0
    val total = if (esPerdida) inversion else inversion + ganancia
    val fraccionCosto = if (total > 0.001) {
        if (esPerdida) (inversion - perdida) / total else inversion / total
    } else {
        0.0
    }

    val animCosto by animateFloatAsState(
        targetValue = fraccionCosto.toFloat().coerceIn(0f, 1f),
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "animCostoBarra"
    )
    val colorResultado = when {
        esPerdida -> EstiloApple.rojo
        sinGanancia -> FDColors.TextSecondary
        else -> EstiloApple.verde
    }
    val colorCosto = FDColors.TextSecondary

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(EstiloApple.fondoPista)
        ) {
            if (total > 0.001) {
                Row(modifier = Modifier.fillMaxSize()) {
                    val pesoCosto = animCosto.coerceIn(0f, 1f)
                    val pesoResultado = 1f - pesoCosto
                    if (pesoCosto > 0.001f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(pesoCosto)
                                .background(colorCosto)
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
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colorCosto))
                Text(
                    text = if (esPerdida) "Venta cubre" else "Costo invertido",
                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                    color = FDColors.TextSecondary
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(colorResultado))
                Text(
                    text = when {
                        esPerdida -> "Pérdida ${MonedaHelper.formatearSimple(perdida)}"
                        sinGanancia -> "Sin ganancia"
                        else -> "Ganancia"
                    },
                    style = EstiloApple.auxiliar.copy(fontSize = 10.5.sp),
                    color = colorResultado
                )
            }
        }
    }
}

/**
 * Radar visual circular de días restantes con anillo de frescura dinámico.
 */
@Composable
private fun RadarCircularVencimiento(dias: Int?) {
    val fraccionVida = if (dias == null) {
        0f
    } else {
        (dias.toFloat() / 365f).coerceIn(0.08f, 1f)
    }
    val animFraccion by animateFloatAsState(
        targetValue = fraccionVida,
        animationSpec = tween(750, easing = FastOutSlowInEasing),
        label = "animRadar"
    )

    val colorAnillo = when {
        dias == null -> FDColors.TextTertiary
        dias <= 30 -> EstiloApple.rojo
        dias <= 120 -> EstiloApple.ambar
        else -> EstiloApple.verde
    }

    Box(
        modifier = Modifier.size(54.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(50.dp)) {
            val diametro = size.minDimension
            val strokeWidth = 4.5.dp.toPx()
            val centro = Offset(size.width / 2f, size.height / 2f)
            val radio = (diametro - strokeWidth) / 2f

            // Pista de fondo
            drawCircle(
                color = colorAnillo.copy(alpha = 0.18f),
                radius = radio,
                center = centro,
                style = Stroke(width = strokeWidth)
            )

            // Arco activo
            drawArc(
                color = colorAnillo,
                startAngle = -90f,
                sweepAngle = 360f * animFraccion,
                useCenter = false,
                topLeft = Offset(centro.x - radio, centro.y - radio),
                size = Size(radio * 2f, radio * 2f),
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = dias?.toString() ?: "—",
                style = EstiloApple.tituloSeccion.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                ),
                color = colorAnillo
            )
            Text(
                text = if (dias == null) "SIN FECHA" else "DÍAS",
                style = EstiloApple.auxiliar.copy(
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp
                ),
                color = colorAnillo
            )
        }
    }
}
