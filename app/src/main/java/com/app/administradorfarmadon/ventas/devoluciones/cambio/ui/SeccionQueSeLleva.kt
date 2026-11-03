package com.app.administradorfarmadon.ventas.devoluciones.cambio.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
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
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.tokens.InterPremium
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.logica.PosNavState
import com.app.administradorfarmadon.ventas.compartido.ui.TecladoTactilPadre
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.ReglaCambioPos
import com.app.administradorfarmadon.ventas.devoluciones.logica.DevolucionesUiState
import java.util.Locale

/**
 * Catálogo y Buscador Spotlight de productos de reemplazo estilo Apple iPadOS (R18, R22).
 * - Campo de búsqueda ergonómico en pastilla (42dp), sin apariencia genérica de Android.
 * - Teclado virtual integrado tipo Apple que NO activa el teclado del sistema Android,
 *   evitando que se tape la lista de resultados o se desplace la pantalla.
 * - Tarjetas de producto relajadas con stock visible, precio destacado y botón "+ Llevar" directo.
 */
@Composable
fun SeccionQueSeLleva(
    uiState: DevolucionesUiState,
    simbolo: String,
    onBusquedaCambioChange: (String) -> Unit,
    onTogglePresentaciones: (String) -> Unit,
    onAgregarItemNuevo: (MoldeProductos, PresentacionProducto) -> Unit,
    modifier: Modifier = Modifier
) {
    val ocupado = uiState.procesandoDevolucion || uiState.procesandoCambio
    val tecladoVisible = PosNavState.tecladoTactilVisible

    DisposableEffect(Unit) {
        onDispose {
            PosNavState.tecladoTactilVisible = false
        }
    }

    val scrollResultadosState = rememberLazyListState()
    LaunchedEffect(scrollResultadosState.isScrollInProgress) {
        if (scrollResultadosState.isScrollInProgress && PosNavState.tecladoTactilVisible) {
            PosNavState.tecladoTactilVisible = false
        }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // BUSCADOR SPOTLIGHT APPLE (Pastilla desahogada de 42dp con toggle de teclado)
        BuscadorReemplazoApple(
            busqueda = uiState.busquedaCambio,
            placeholder = "Buscar producto por nombre...",
            tecladoActivo = tecladoVisible,
            onToggleTeclado = { PosNavState.tecladoTactilVisible = !PosNavState.tecladoTactilVisible },
            onLimpiar = { onBusquedaCambioChange("") },
            onActivarBusqueda = { PosNavState.tecladoTactilVisible = true },
            modifier = Modifier.fillMaxWidth()
        )

        // ÁREA DE RESULTADOS (Ocupa todo el espacio flexible disponible)
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (uiState.buscandoCambio) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            color = Color(0xFF2563EB),
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Buscando en catálogo...",
                            fontFamily = InterPremium,
                            fontSize = 12.5.sp,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                        )
                    }
                }
            } else if (uiState.busquedaCambio.isNotBlank() && uiState.resultadosCambio.isEmpty()) {
                // SIN COINCIDENCIAS
                Surface(
                    color = if (FDColors.isDark) Color(0xFF18181C) else Color(0xFFF5F5F7),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(text = "🔍", fontSize = 20.sp)
                        Text(
                            text = "No se encontraron productos coincidentes",
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                        )
                        Text(
                            text = "Verifica el nombre o prueba con otro término.",
                            fontFamily = InterPremium,
                            fontSize = 11.5.sp,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                        )
                    }
                }
            } else if (uiState.busquedaCambio.isBlank() && uiState.resultadosCambio.isEmpty()) {
                // GUÍA INFORMATIVA AMABLE APPLE
                Surface(
                    color = if (FDColors.isDark) Color(0xFF18181C) else Color(0xFFF5F5F7),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(text = "💡", fontSize = 18.sp)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Catálogo de cambio",
                                fontFamily = InterPremium,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                            )
                            Text(
                                text = "Usa el teclado inferior para escribir el producto que el cliente llevará.",
                                fontFamily = InterPremium,
                                fontSize = 11.5.sp,
                                color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                            )
                        }
                    }
                }
            } else {
                // LISTA DE RESULTADOS
                LazyColumn(
                    state = scrollResultadosState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(uiState.resultadosCambio, key = { it.indice }) { prod ->
                        val expandido = uiState.presentacionesExpandidas.contains(prod.indice)
                        val presUnica = prod.presentaciones.size == 1

                        if (presUnica) {
                            val pres = prod.presentaciones.first()
                            val eval = ReglaCambioPos.evaluar(prod, pres, simbolo)
                            val sePuede = eval.sePuedeAgregar && !ocupado

                            TarjetaProductoReemplazoApple(
                                nombreProducto = prod.nombre,
                                nombrePresentacion = pres.nombre,
                                precio = pres.precioventa,
                                stock = eval.stockVendible,
                                motivoInsignia = eval.motivoInsignia,
                                simbolo = simbolo,
                                sePuedeAgregar = sePuede,
                                onAgregar = {
                                    onAgregarItemNuevo(prod, pres)
                                    PosNavState.tecladoTactilVisible = false
                                }
                            )
                        } else {
                            // Multi-presentación desahogada
                            TarjetaMultiPresentacionApple(
                                prod = prod,
                                expandido = expandido,
                                simbolo = simbolo,
                                ocupado = ocupado,
                                onToggle = { onTogglePresentaciones(prod.indice) },
                                onAgregar = { pres ->
                                    onAgregarItemNuevo(prod, pres)
                                    PosNavState.tecladoTactilVisible = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // TECLADO TÁCTIL PADRE DOCKED FLUIDO (R18, R22, R25)
        AnimatedVisibility(
            visible = tecladoVisible,
            enter = slideInVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
            ) { it } + fadeIn(animationSpec = tween(180)),
            exit = slideOutVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 420f)
            ) { it } + fadeOut(animationSpec = tween(150))
        ) {
            TecladoTactilPadre(
                onCaracter = { char ->
                    onBusquedaCambioChange(uiState.busquedaCambio + char)
                },
                onBorrar = {
                    if (uiState.busquedaCambio.isNotEmpty()) {
                        onBusquedaCambioChange(uiState.busquedaCambio.dropLast(1))
                    }
                },
                onLimpiar = {
                    onBusquedaCambioChange("")
                },
                onOcultar = {
                    PosNavState.tecladoTactilVisible = false
                }
            )
        }
    }
}

/**
 * Campo de búsqueda Spotlight Apple (42dp, bordes curvos suaves, no despliega teclado Android).
 */
@Composable
private fun BuscadorReemplazoApple(
    busqueda: String,
    placeholder: String,
    tecladoActivo: Boolean,
    onToggleTeclado: () -> Unit,
    onLimpiar: () -> Unit,
    onActivarBusqueda: () -> Unit,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "cursorBuscadorCambio")
    val cursorAlpha by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursorAlphaBuscadorCambio"
    )

    Surface(
        color = if (FDColors.isDark) Color(0xFF1C1C21) else Color(0xFFF0F0F3),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, if (tecladoActivo) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7))),
        modifier = modifier
            .height(42.dp)
            .clickable { onActivarBusqueda() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("🔍", fontSize = 13.sp)

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (busqueda.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontFamily = InterPremium,
                            fontSize = 13.sp,
                            color = if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB)
                        )
                        if (tecladoActivo) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 2.dp)
                                    .width(2.dp)
                                    .height(16.dp)
                                    .background(
                                        color = Color(0xFF2563EB).copy(alpha = cursorAlpha),
                                        shape = RoundedCornerShape(1.dp)
                                    )
                            )
                        }
                    } else {
                        Text(
                            text = busqueda,
                            fontFamily = InterPremium,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                        )
                        if (tecladoActivo) {
                            Box(
                                modifier = Modifier
                                    .padding(start = 2.dp)
                                    .width(2.dp)
                                    .height(16.dp)
                                    .background(
                                        color = Color(0xFF2563EB).copy(alpha = cursorAlpha),
                                        shape = RoundedCornerShape(1.dp)
                                    )
                            )
                        }
                    }
                }
            }

            if (busqueda.isNotEmpty()) {
                Surface(
                    onClick = onLimpiar,
                    shape = CircleShape,
                    color = if (FDColors.isDark) Color(0xFF2C2C34) else Color(0xFFE2E2E7),
                    modifier = Modifier.size(22.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = "✕",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                        )
                    }
                }
            }

            // Botón de alternar teclado ⌨
            Surface(
                onClick = onToggleTeclado,
                shape = RoundedCornerShape(6.dp),
                color = if (tecladoActivo) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                modifier = Modifier.size(28.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = "⌨",
                        fontSize = 13.sp,
                        color = if (tecladoActivo) Color.White else (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E))
                    )
                }
            }
        }
    }
}

/**
 * Tarjeta individual de producto para reemplazo estilo Apple iPadOS.
 */
@Composable
private fun TarjetaProductoReemplazoApple(
    nombreProducto: String,
    nombrePresentacion: String,
    precio: Double,
    stock: Int,
    motivoInsignia: String?,
    simbolo: String,
    sePuedeAgregar: Boolean,
    onAgregar: () -> Unit
) {
    Surface(
        onClick = onAgregar,
        enabled = sePuedeAgregar,
        color = if (FDColors.isDark) Color(0xFF18181C) else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFF2F2F7),
                modifier = Modifier.size(32.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("💊", fontSize = 15.sp)
                }
            }

            // Datos del producto
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    text = nombreProducto,
                    fontFamily = InterPremium,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (sePuedeAgregar) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = nombrePresentacion,
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)
                    )
                    Text(text = "·", color = if (FDColors.isDark) Color(0xFF5E5E66) else Color(0xFFA0A0AB))
                    val textoStock = if (stock == Int.MAX_VALUE) "Stock disp." else "Stock: $stock"
                    Text(
                        text = textoStock,
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (stock > 0) (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)) else Color(0xFFEF4444)
                    )
                    if (motivoInsignia != null) {
                        Text(
                            text = "· $motivoInsignia",
                            fontFamily = InterPremium,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFEF4444)
                        )
                    }
                }
            }

            // Precio destacado
            Text(
                text = "$simbolo ${String.format(Locale.US, "%.2f", precio)}",
                fontFamily = InterPremium,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (FDColors.isDark) Color.White else Color(0xFF111113)
            )

            // Botón directo + Llevar
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = if (sePuedeAgregar) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF2A2A32) else Color(0xFFE2E2E7))
            ) {
                Text(
                    text = "+ Llevar",
                    fontFamily = InterPremium,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (sePuedeAgregar) Color.White else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * Tarjeta para productos con múltiples presentaciones con expansión suave.
 */
@Composable
private fun TarjetaMultiPresentacionApple(
    prod: MoldeProductos,
    expandido: Boolean,
    simbolo: String,
    ocupado: Boolean,
    onToggle: () -> Unit,
    onAgregar: (PresentacionProducto) -> Unit
) {
    Surface(
        color = if (FDColors.isDark) Color(0xFF18181C) else Color.White,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFF2F2F7),
                    modifier = Modifier.size(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("📦", fontSize = 15.sp)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = prod.nombre,
                        fontFamily = InterPremium,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (FDColors.isDark) Color.White else Color(0xFF111113),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${prod.presentaciones.size} presentaciones",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        color = Color(0xFF2563EB)
                    )
                }

                Surface(
                    onClick = onToggle,
                    shape = RoundedCornerShape(6.dp),
                    color = if (FDColors.isDark) Color(0xFF222228) else Color(0xFFEAEAEF)
                ) {
                    Text(
                        text = if (expandido) "Ocultar ▲" else "Opciones ▼",
                        fontFamily = InterPremium,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                    )
                }
            }

            if (expandido) {
                prod.presentaciones.forEach { pres ->
                    val eval = ReglaCambioPos.evaluar(prod, pres, simbolo)
                    val sePuede = eval.sePuedeAgregar && !ocupado

                    Surface(
                        onClick = { onAgregar(pres) },
                        enabled = sePuede,
                        color = if (FDColors.isDark) Color(0xFF141417) else Color(0xFFF9F9FB),
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(0.5.dp, if (FDColors.isDark) Color(0xFF24242A) else Color(0xFFE2E2E7)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pres.nombre,
                                    fontFamily = InterPremium,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (sePuede) (if (FDColors.isDark) Color.White else Color(0xFF111113)) else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA))
                                )
                                val textoStock = if (eval.stockVendible == Int.MAX_VALUE) "Stock disp." else "Stock: ${eval.stockVendible}"
                                Text(
                                    text = textoStock,
                                    fontFamily = InterPremium,
                                    fontSize = 10.5.sp,
                                    color = if (eval.stockVendible > 0) (if (FDColors.isDark) Color(0xFF9E9EA7) else Color(0xFF64646E)) else Color(0xFFEF4444)
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "$simbolo ${String.format(Locale.US, "%.2f", pres.precioventa)}",
                                    fontFamily = InterPremium,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (FDColors.isDark) Color.White else Color(0xFF111113)
                                )
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = if (sePuede) Color(0xFF2563EB) else (if (FDColors.isDark) Color(0xFF2A2A32) else Color(0xFFE2E2E7))
                                ) {
                                    Text(
                                        text = "+",
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (sePuede) Color.White else (if (FDColors.isDark) Color(0xFF71717A) else Color(0xFFA1A1AA)),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
