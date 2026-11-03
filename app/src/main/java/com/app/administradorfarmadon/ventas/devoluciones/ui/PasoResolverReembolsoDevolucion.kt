package com.app.administradorfarmadon.ventas.devoluciones.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.configuracion.metodospago.modelo.TIPOS_PAGO_FIJOS
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale

/**
 * Mesa de trabajo de Devolución por Dinero (Reembolso) estilo Apple SaaS (R18, R22).
 * Formato compacto, sin textos decorativos de relleno y con espacio garantizado para botones y datos.
 */
@Composable
fun PasoResolverReembolsoDevolucion(
    uiState: DevolucionesUiState,
    simboloMoneda: String,
    onVolverElegirAccion: () -> Unit,
    onToggleItem: (ItemVenta, Boolean) -> Unit,
    onCondicionItem: (ItemVenta, String) -> Unit,
    onSumarCantidad: (ItemVenta, Int) -> Unit,
    onRestarCantidad: (ItemVenta, Int) -> Unit,
    onMetodoReembolsoChange: (String) -> Unit,
    onConfirmarReembolso: () -> Unit,
    onCancelar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val venta = uiState.ventaSeleccionada ?: return
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio
    val totalDevolucion = uiState.montoReembolsoCalculado
    var menuMetodosAbierto by remember { mutableStateOf(false) }

    val metodoActual = uiState.metodosReembolsoDisponibles.firstOrNull { it.id == uiState.instanciaReembolsoId }
    val nombreMetodoActual = if (metodoActual != null) {
        TIPOS_PAGO_FIJOS.firstOrNull { it.id == metodoActual.tipoId }?.nombre ?: metodoActual.tipoId
    } else {
        "Seleccionar método..."
    }

    val metodoSeleccionadoValido = uiState.instanciaReembolsoId.isNotBlank()
    val puedeConfirmar = uiState.puedeRegistrarDevolucion && metodoSeleccionadoValido && !ocupado

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // TABLA DE PRODUCTOS (Master Work Panel)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // ENCABEZADO DE TABLA (Cero texto decorativo)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(Modifier.width(36.dp))
                    Text(
                        text = "PRODUCTO",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "DESTINO",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.width(165.dp)
                    )
                    Text(
                        text = "CANTIDAD",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.width(110.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Text(
                        text = "TOTAL",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                        letterSpacing = 0.5.sp,
                        modifier = Modifier.width(90.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.End
                    )
                }

                // CUERPO DE TABLA
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(venta.items, key = { item: ItemVenta -> "${item.productoId}_${item.presentacionId}" }) { item: ItemVenta ->
                        val clave = "${item.productoId}_${item.presentacionId}"
                        val cantElegida = uiState.itemsSeleccionados[clave] ?: 0
                        val estaSeleccionado = cantElegida > 0
                        val condicionActual = uiState.condicionesPorItem[clave].orEmpty()
                        val habilitado = item.cantidadDevolvible > 0

                        FilaProductoTabla(
                            item = item,
                            simboloMoneda = simboloMoneda,
                            seleccionado = estaSeleccionado,
                            cantidad = cantElegida,
                            condicion = condicionActual,
                            habilitado = habilitado,
                            bloqueado = ocupado,
                            onToggle = { sel -> onToggleItem(item, sel) },
                            onCondicion = { cond -> onCondicionItem(item, cond) },
                            onSumar = { onSumarCantidad(item, cantElegida + 1) },
                            onRestar = { onRestarCantidad(item, cantElegida - 1) }
                        )
                    }
                }
            }
        }

        // BARRA INFERIOR INTEGRADA APPLE (Sin elementos sueltos ni hacinamiento)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (FDColors.isDark) Color(0xFF121215) else Color.White,
            border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Selector de método de reembolso Apple Popover / Dropdown
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Método:",
                        fontFamily = InterPremium,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                    )

                    Box {
                        Surface(
                            onClick = { if (!ocupado) menuMetodosAbierto = true },
                            shape = RoundedCornerShape(7.dp),
                            color = if (FDColors.isDark) Color(0xFF18181C) else Color(0xFFF0F0F3),
                            border = BorderStroke(
                                width = 0.5.dp,
                                color = if (metodoSeleccionadoValido) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF2E2E36) else Color(0xFFD4D4D8))
                            ),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = nombreMetodoActual,
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    fontWeight = if (metodoSeleccionadoValido) FontWeight.Bold else FontWeight.Medium,
                                    color = if (metodoSeleccionadoValido) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E))
                                )
                                Text(
                                    text = "▾",
                                    fontSize = 11.sp,
                                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = menuMetodosAbierto,
                            onDismissRequest = { menuMetodosAbierto = false },
                            modifier = Modifier.background(if (FDColors.isDark) Color(0xFF18181C) else Color.White)
                        ) {
                            uiState.metodosReembolsoDisponibles.forEach { metodo ->
                                val nombre = TIPOS_PAGO_FIJOS.firstOrNull { it.id == metodo.tipoId }?.nombre ?: metodo.tipoId
                                val seleccionado = metodo.id == uiState.instanciaReembolsoId
                                DropdownMenuItem(
                                    text = {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = nombre,
                                                fontFamily = InterPremium,
                                                fontSize = 12.5.sp,
                                                fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Normal,
                                                color = if (seleccionado) Color(0xFF2563EB) else (if (FDColors.isDark) Color.White else Color(0xFF111113))
                                            )
                                            if (seleccionado) {
                                                Spacer(Modifier.width(14.dp))
                                                Text("✓", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                    },
                                    onClick = {
                                        onMetodoReembolsoChange(metodo.id)
                                        menuMetodosAbierto = false
                                    }
                                )
                            }
                        }
                    }
                }

                // Acciones a la derecha (Total y Botones)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "TOTAL A DEVOLVER",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                            letterSpacing = 0.5.sp
                        )
                        Text(
                            text = "$simboloMoneda ${String.format(Locale.US, "%.2f", totalDevolucion)}",
                            fontFamily = InterPremium,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                        )
                    }

                    Surface(
                        onClick = onCancelar,
                        shape = RoundedCornerShape(7.dp),
                        color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
                    ) {
                        Text(
                            text = "Cancelar",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    Surface(
                        onClick = onConfirmarReembolso,
                        enabled = puedeConfirmar,
                        shape = RoundedCornerShape(7.dp),
                        color = if (puedeConfirmar) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF26262E) else Color(0xFFE2E2E7))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (ocupado) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = "Confirmar Devolución",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (puedeConfirmar) Color.White else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA))
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Fila de producto compacta en formato de tabla Apple.
 */
@Composable
private fun FilaProductoTabla(
    item: ItemVenta,
    simboloMoneda: String,
    seleccionado: Boolean,
    cantidad: Int,
    condicion: String,
    habilitado: Boolean,
    bloqueado: Boolean,
    onToggle: (Boolean) -> Unit,
    onCondicion: (String) -> Unit,
    onSumar: () -> Unit,
    onRestar: () -> Unit
) {
    val puedeRestar = seleccionado && cantidad > 1 && !bloqueado
    val puedeSumar = seleccionado && cantidad < item.cantidadDevolvible && !bloqueado

    Surface(
        color = if (seleccionado) (if (FDColors.isDark) Color(0xFF161F30) else Color(0xFFEFF6FF)) else (if (FDColors.isDark) Color(0xFF18181C) else Color.White),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            width = if (seleccionado) 1.dp else 0.5.dp,
            color = if (seleccionado) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7))
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Checkbox Apple
            Surface(
                onClick = { if (habilitado && !bloqueado) onToggle(!seleccionado) },
                shape = CircleShape,
                color = if (seleccionado) Color(0xFF2563EB) else Color.Transparent,
                border = BorderStroke(1.5.dp, if (seleccionado) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF3F3F46) else Color(0xFFD4D4D8))),
                modifier = Modifier.size(20.dp)
            ) {
                if (seleccionado) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            // Nombre y Datos del Producto
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = item.nombreProducto,
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (habilitado) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val detalleLote = if (item.loteSugerido.isNotBlank()) " · Lote ${item.loteSugerido}" else ""
                Text(
                    text = "${item.presentacionNombre}$detalleLote · P.U. $simboloMoneda ${String.format(Locale.US, "%.2f", item.precioUnitario)}",
                    fontFamily = InterPremium,
                    fontSize = 11.sp,
                    color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Selector de Condición Monocromático (165dp)
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF),
                modifier = Modifier.width(165.dp)
            ) {
                Row(modifier = Modifier.padding(2.dp)) {
                    val esApto = condicion == CondicionDevolucion.APTA
                    Surface(
                        onClick = { onCondicion(CondicionDevolucion.APTA) },
                        enabled = seleccionado && !bloqueado,
                        shape = RoundedCornerShape(5.dp),
                        color = if (esApto && seleccionado) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "En Stock",
                                fontFamily = InterPremium,
                                fontSize = 11.sp,
                                fontWeight = if (esApto) FontWeight.Bold else FontWeight.Medium,
                                color = if (esApto && seleccionado) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)),
                                maxLines = 1
                            )
                        }
                    }

                    Surface(
                        onClick = { onCondicion(CondicionDevolucion.DANADA) },
                        enabled = seleccionado && !bloqueado,
                        shape = RoundedCornerShape(5.dp),
                        color = if (!esApto && seleccionado) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else Color.Transparent,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(modifier = Modifier.padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "Merma",
                                fontFamily = InterPremium,
                                fontSize = 11.sp,
                                fontWeight = if (!esApto) FontWeight.Bold else FontWeight.Medium,
                                color = if (!esApto && seleccionado) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.width(14.dp))

            // Stepper de Cantidad (95dp ancho fijo, centrado, con deshabilitación precisa de botones - y +)
            Row(
                modifier = Modifier.width(95.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
                ) {
                    Row(
                        modifier = Modifier.padding(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            onClick = onRestar,
                            enabled = puedeRestar,
                            shape = RoundedCornerShape(5.dp),
                            color = if (puedeRestar) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else (if (FDColors.isDark) Color(0xFF18181C).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "−",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (puedeRestar) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB))
                                )
                            }
                        }

                        Text(
                            text = if (seleccionado) "$cantidad" else "0",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (seleccionado) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB)),
                            modifier = Modifier.width(18.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )

                        Surface(
                            onClick = onSumar,
                            enabled = puedeSumar,
                            shape = RoundedCornerShape(5.dp),
                            color = if (puedeSumar) (if (FDColors.isDark) Color(0xFF18181C) else Color.White) else (if (FDColors.isDark) Color(0xFF18181C).copy(alpha = 0.3f) else Color.White.copy(alpha = 0.3f)),
                            modifier = Modifier.size(24.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (puedeSumar) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB))
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.width(14.dp))

            // Subtotal del Ítem
            val montoFila = if (seleccionado) item.precioUnitario * cantidad else 0.0
            Text(
                text = "$simboloMoneda ${String.format(Locale.US, "%.2f", montoFila)}",
                fontFamily = InterPremium,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                modifier = Modifier.width(90.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 1
            )
        }
    }
}
