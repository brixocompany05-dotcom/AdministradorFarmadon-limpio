package com.app.administradorfarmadon.ventas.nuevaventa.carrito.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.ui.componentes.GloboAlertaFlotante
import java.util.Locale

/**
 * Fila de ítem en el carrito con estética Apple nativa ultra-desahogada:
 * - Cero cajas grises pesadas: trazabilidad médica mostrada como subtítulo limpio y compacto.
 * - Stepper táctil unificado en cápsula ovalada (999dp).
 * - Altura reducida en un 40% para visualizar el doble de productos sin scroll.
 */
@Composable
fun FilaCarritoItem(
    item: ItemVenta,
    disponibilidad: DisponibilidadItemCarrito,
    simbolo: String,
    alertaFlotante: String? = null,
    alertaTimestamp: Long = 0L,
    presentacionesDisponibles: List<PresentacionProducto> = emptyList(),
    onSumar: () -> Unit,
    onRestar: () -> Unit,
    onClickCantidad: () -> Unit,
    onSolicitarCambiarPresentacion: () -> Unit,
    onCambiarPresentacionDirecta: ((String) -> Unit)? = null,
    onEliminar: () -> Unit,
    onDismissAlerta: () -> Unit = {},
    onToggleReceta: (Boolean) -> Unit = {}
) {
    var menuPresentacionesExpandido by remember { mutableStateOf(false) }
    val textoTrazabilidad = remember(item.loteSugerido, item.loteVencimientoSugerido, item.ubicacionAnaquel) {
        val partes = mutableListOf<String>()
        val estanteLimpio = item.ubicacionAnaquel
            .replace(Regex("^(anaquel:?|estante:?|pasillo:?)\\s*", RegexOption.IGNORE_CASE), "")
            .trim()
        if (estanteLimpio.isNotBlank()) {
            partes.add("Estante $estanteLimpio")
        }
        if (item.loteSugerido.isNotBlank()) {
            val vence = if (item.loteVencimientoSugerido.isNotBlank()) " (vence ${item.loteVencimientoSugerido.trim()})" else ""
            partes.add("Lote ${item.loteSugerido.trim()}$vence")
        } else if (item.loteVencimientoSugerido.isNotBlank()) {
            partes.add("Vence ${item.loteVencimientoSugerido.trim()}")
        }
        if (partes.isNotEmpty()) partes.joinToString(" · ") else "Ubicación y lote automático"
    }

    Box(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Fila 1: Título del producto + Micro-trazabilidad + Botón Quitar discreto
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildString {
                            append(item.nombreProducto)
                            if (item.presentacionNombre.isNotBlank() && !item.nombreProducto.contains(item.presentacionNombre, ignoreCase = true)) {
                                append(" · ")
                                append(item.presentacionNombre)
                            }
                        },
                        style = EstiloApple.cuerpo.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        ),
                        color = EstiloApple.textoTitulo,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Subtítulo limpio: Cero caja gris pesada
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Text(
                            text = textoTrazabilidad,
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Normal
                            ),
                            color = EstiloApple.textoSecundario,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )

                        if (item.requiereReceta) {
                            val verificada = item.recetaVerificada
                            Surface(
                                onClick = { onToggleReceta(!verificada) },
                                color = if (verificada) EstiloApple.verde.copy(alpha = 0.12f) else EstiloApple.ambar.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(999.dp),
                                border = BorderStroke(0.5.dp, if (verificada) EstiloApple.verde.copy(alpha = 0.4f) else EstiloApple.ambar.copy(alpha = 0.4f))
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = if (verificada) Icons.Default.CheckCircle else Icons.Default.MedicalServices,
                                        contentDescription = null,
                                        tint = if (verificada) EstiloApple.verde else EstiloApple.ambar,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = if (verificada) "Receta ✓" else "Receta",
                                        style = EstiloApple.cuerpo.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (verificada) EstiloApple.verde else EstiloApple.ambar
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.width(8.dp))

                // Botón Quitar Apple circular discreto
                IconButton(
                    onClick = onEliminar,
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(EstiloApple.fondoPista.copy(alpha = 0.6f))
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Quitar del carrito",
                        modifier = Modifier.size(13.dp),
                        tint = EstiloApple.textoSecundario
                    )
                }
            }

            // Fila Intermedia: Selector de Presentación Apple Pull-Down Menu (Solo si hay más de 1 presentación)
            if (presentacionesDisponibles.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(EstiloApple.fondoPista.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                        .border(BorderStroke(0.5.dp, EstiloApple.bordeTarjeta), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Presentación:",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = EstiloApple.textoSecundario
                        )
                    )

                    Box {
                        Surface(
                            onClick = { menuPresentacionesExpandido = true },
                            color = EstiloApple.fondoTarjeta,
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta),
                            shadowElevation = 1.dp
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${item.presentacionNombre} · $simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoTitulo
                                )
                                Icon(
                                    imageVector = Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Cambiar presentación",
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuPresentacionesExpandido,
                            onDismissRequest = { menuPresentacionesExpandido = false },
                            modifier = Modifier
                                .background(EstiloApple.fondoTarjeta)
                                .widthIn(min = 230.dp, max = 290.dp)
                        ) {
                            Text(
                                text = "FORMATO DE VENTA",
                                style = EstiloApple.auxiliar.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp,
                                    color = EstiloApple.textoMuted
                                ),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                            HorizontalDivider(color = EstiloApple.bordeTarjeta.copy(alpha = 0.5f), thickness = 0.5.dp)

                            presentacionesDisponibles.forEach { pres ->
                                val esActiva = pres.presentacionId == item.presentacionId
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = pres.nombre,
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 12.5.sp,
                                                        fontWeight = if (esActiva) FontWeight.Bold else FontWeight.SemiBold
                                                    ),
                                                    color = if (esActiva) EstiloApple.acento else EstiloApple.textoTitulo,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (pres.cantidad > 0) {
                                                    Text(
                                                        text = "${pres.cantidad.toInt()} ${pres.unidadMedida}",
                                                        style = EstiloApple.cuerpo.copy(fontSize = 10.5.sp),
                                                        color = EstiloApple.textoSecundario
                                                    )
                                                }
                                            }
                                            Spacer(Modifier.width(8.dp))
                                            Column(horizontalAlignment = Alignment.End) {
                                                Text(
                                                    text = "$simbolo ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                                    style = EstiloApple.cuerpo.copy(
                                                        fontSize = 12.5.sp,
                                                        fontWeight = FontWeight.Bold
                                                    ),
                                                    color = if (esActiva) EstiloApple.acento else EstiloApple.textoTitulo
                                                )
                                                if (esActiva) {
                                                    Text(
                                                        text = "✓ Activo",
                                                        style = EstiloApple.cuerpo.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = EstiloApple.acento
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onClick = {
                                        menuPresentacionesExpandido = false
                                        if (pres.presentacionId != item.presentacionId) {
                                            onCambiarPresentacionDirecta?.invoke(pres.presentacionId)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Fila 2: Stepper Apple en Cápsula Ovalada + Subtotal numérico a la derecha
            when (disponibilidad) {
                is DisponibilidadItemCarrito.PresentacionAgotada -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                color = EstiloApple.fondoPista,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Text(
                                    text = "Sin stock",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = EstiloApple.textoSecundario,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }

                            OutlinedButton(
                                onClick = onSolicitarCambiarPresentacion,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(0.5.dp, EstiloApple.acento.copy(alpha = 0.4f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = EstiloApple.acento),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SwapHoriz,
                                    contentDescription = null,
                                    tint = EstiloApple.acento,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Cambiar presentación",
                                    style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }

                        Text(
                            text = "—",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = EstiloApple.textoMuted
                        )
                    }
                }

                is DisponibilidadItemCarrito.ProductoAgotado -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = EstiloApple.fondoPista,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                        ) {
                            Text(
                                text = "Agotado en farmacia",
                                style = EstiloApple.cuerpo.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = EstiloApple.textoSecundario,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        OutlinedButton(
                            onClick = onEliminar,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.5.dp, EstiloApple.rojo.copy(alpha = 0.35f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = EstiloApple.rojo),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                            modifier = Modifier.height(30.dp)
                        ) {
                            Text(
                                "Retirar",
                                style = EstiloApple.cuerpo.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }

                is DisponibilidadItemCarrito.Disponible -> {
                    val maxStock = disponibilidad.stockDisponible
                    val puedeSumar = item.cantidad < maxStock

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Stepper Táctil Apple en Cápsula Ovalada: ( − | Cantidad | + )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = EstiloApple.fondoPista,
                                border = BorderStroke(0.5.dp, EstiloApple.bordeTarjeta)
                            ) {
                                Row(
                                    modifier = Modifier.padding(2.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Botón Menos [ − ]
                                    Surface(
                                        onClick = onRestar,
                                        shape = CircleShape,
                                        color = EstiloApple.fondoTarjeta,
                                        shadowElevation = 1.dp,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Remove,
                                                contentDescription = "Disminuir",
                                                tint = EstiloApple.textoTitulo,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }

                                    // Cantidad numérica táctil (tocar abre modal para cantidades grandes)
                                    Surface(
                                        onClick = onClickCantidad,
                                        color = Color.Transparent,
                                        modifier = Modifier
                                            .height(28.dp)
                                            .widthIn(min = 34.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 6.dp)
                                        ) {
                                            Text(
                                                text = "${item.cantidad}",
                                                style = EstiloApple.cuerpo.copy(
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = EstiloApple.textoTitulo
                                            )
                                        }
                                    }

                                    // Botón Más [ + ]
                                    Surface(
                                        onClick = onSumar,
                                        enabled = puedeSumar,
                                        shape = CircleShape,
                                        color = if (puedeSumar) EstiloApple.fondoTarjeta else EstiloApple.fondoPista,
                                        shadowElevation = if (puedeSumar) 1.dp else 0.dp,
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "Aumentar",
                                                tint = if (puedeSumar) EstiloApple.textoTitulo else EstiloApple.textoMuted,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (maxStock != Int.MAX_VALUE) {
                                Text(
                                    text = "Stock: $maxStock",
                                    style = EstiloApple.cuerpo.copy(
                                        fontSize = 11.5.sp,
                                        color = EstiloApple.textoSecundario,
                                        fontWeight = FontWeight.Medium
                                    )
                                )
                            } else if (item.cantidad > 1) {
                                Text(
                                    text = "($simbolo ${String.format(Locale.US, "%.2f", item.precioUnitario)} c/u)",
                                    style = EstiloApple.cuerpo.copy(fontSize = 11.sp),
                                    color = EstiloApple.textoMuted
                                )
                            }
                        }

                        // Subtotal de la línea a la derecha
                        Text(
                            text = "$simbolo ${String.format(Locale.US, "%.2f", item.subtotal)}",
                            style = EstiloApple.cuerpo.copy(
                                fontSize = 16.5.sp,
                                fontWeight = FontWeight.Black
                            ),
                            color = EstiloApple.textoTitulo
                        )
                    }
                }
            }
        }

        if (alertaFlotante != null) {
            GloboAlertaFlotante(
                mensaje = alertaFlotante,
                timestamp = alertaTimestamp,
                onDismiss = onDismissAlerta,
                alignment = Alignment.BottomStart,
                offset = IntOffset(x = 16, y = 4)
            )
        }
    }
}
