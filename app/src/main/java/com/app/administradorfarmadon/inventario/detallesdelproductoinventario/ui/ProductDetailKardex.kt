package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProductDetailMapper
import java.util.Locale
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario

// ----------------------------------------------------------------
// MÓDULO 3: KARDEX Y AUDITORÍA DE MOVIMIENTOS (TRAZABILIDAD TOTAL)
// ----------------------------------------------------------------
@Composable
internal fun ModuloKardexYAuditoria(
    movements: List<MovimientoInventario>,
    p: MoldeProductos,
    busquedaInicial: String = ""
) {
    if (movements.isEmpty()) {
        EnterpriseEmptyState(
            icon = Icons.Outlined.History,
            title = "Sin movimientos registrados en Kardex",
            description = "Las compras, dispensaciones en mostrador, mermas y ajustes aparecerán aquí en tiempo real.",
            buttonText = null,
            onAction = {}
        )
    } else {
        var filtroSeleccionado by remember { mutableStateOf("TODOS") }
        var filtroPresentacion by remember { mutableStateOf("TODAS") }
        var busquedaKardex by remember(busquedaInicial) { mutableStateOf(busquedaInicial) }

        LaunchedEffect(busquedaInicial) {
            if (busquedaInicial.isNotBlank()) {
                val matchPres = p.presentaciones.firstOrNull {
                    it.nombre.equals(busquedaInicial, ignoreCase = true) ||
                    it.presentacionId.equals(busquedaInicial, ignoreCase = true) ||
                    it.empaque.equals(busquedaInicial, ignoreCase = true)
                }
                if (matchPres != null) {
                    filtroPresentacion = matchPres.nombre.ifBlank { matchPres.empaque }
                    busquedaKardex = ""
                } else {
                    busquedaKardex = busquedaInicial
                }
            }
        }

        val movimientosFiltrados = remember(movements, filtroSeleccionado, filtroPresentacion, busquedaKardex) {
            val q = busquedaKardex.trim().lowercase()
            movements.filter { mov ->
                val tipo = mov.tipo.uppercase()
                val coincideFiltro = when (filtroSeleccionado) {
                    "ENTRADAS" -> tipo.contains("ENTRADA") || tipo.contains("COMPRA") || tipo.contains("INGRESO") || tipo.contains("REABASTECIMIENTO") || tipo.contains("CREACION") || (mov.cantidad > 0 && !tipo.contains("DESBLOQUEO") && !tipo.contains("VENTA"))
                    "VENTAS" -> (tipo.contains("VENTA") && !tipo.startsWith("ANULACION")) || tipo.contains("DISPENS")
                    "MERMAS" -> tipo.contains("MERMA") || tipo.contains("BAJA") || tipo.contains("DESTRUC")
                    "DEVOLUCIONES" -> tipo.contains("DEVOLUCION") || tipo.contains("CANJE") || tipo.contains("RECLAMO")
                    "AJUSTES" -> tipo.contains("AJUSTE") || tipo.contains("BLOQUEO") || tipo.contains("CUARENTENA") || tipo.contains("ANULACION") || tipo.contains("CORRECCION")
                    else -> true
                }
                val coincidePresentacion = if (filtroPresentacion == "TODAS") true else {
                    val presNorm = filtroPresentacion.lowercase()
                    mov.presentacionId.equals(filtroPresentacion, ignoreCase = true) ||
                    mov.unidadVisual.lowercase().contains(presNorm) ||
                    mov.presentacionNombre.lowercase().contains(presNorm) ||
                    mov.referencia.lowercase().contains(presNorm)
                }
                val coincideBusqueda = if (q.isBlank()) true else {
                    mov.tipo.lowercase().contains(q) ||
                    ProductDetailMapper.formatearTipoMovimiento(mov.tipo).lowercase().contains(q) ||
                    mov.usuarioNombre.lowercase().contains(q) ||
                    mov.referencia.lowercase().contains(q) ||
                    mov.loteNumero.lowercase().contains(q) ||
                    mov.unidadVisual.lowercase().contains(q) ||
                    mov.presentacionNombre.lowercase().contains(q)
                }
                coincideFiltro && coincidePresentacion && coincideBusqueda
            }
        }

        Surface(
            color = FDColors.SurfaceElevated,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(0.5.dp, FDColors.Border),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Barra Superior de Filtros Rápidos
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FDColors.Background.copy(alpha = 0.5f))
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val filtros = listOf(
                            "TODOS" to "Todos (${movements.size})",
                            "ENTRADAS" to "Entradas / Compras",
                            "VENTAS" to "Ventas",
                            "MERMAS" to "Mermas",
                            "DEVOLUCIONES" to "Devoluciones / Canjes",
                            "AJUSTES" to "Ajustes"
                        )
                        filtros.forEach { (key, label) ->
                            val sel = filtroSeleccionado == key
                            Surface(
                                modifier = Modifier
                                    .height(34.dp)
                                    .clickable { filtroSeleccionado = key },
                                shape = RoundedCornerShape(6.dp),
                                color = if (sel) FDColors.Primary else FDColors.Background,
                                border = BorderStroke(1.dp, if (sel) FDColors.Primary else FDColors.Border)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = FDType.Caption.copy(
                                            fontSize = 11.5.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sel) FDColors.PrimaryText else FDColors.TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }

                    // Buscador rápido en Kardex
                    OutlinedTextField(
                        value = busquedaKardex,
                        onValueChange = { busquedaKardex = it },
                        placeholder = { Text("Buscar en kardex...", style = FDType.Caption.copy(color = FDColors.TextTertiary)) },
                        textStyle = FDType.Caption.copy(color = FDColors.TextPrimary),
                        leadingIcon = { Icon(Icons.Default.Search, null, tint = FDColors.TextSecondary, modifier = Modifier.size(16.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(6.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = FDColors.SurfaceElevated,
                            unfocusedContainerColor = FDColors.SurfaceElevated,
                            focusedBorderColor = FDColors.Primary,
                            unfocusedBorderColor = FDColors.Border
                        ),
                        modifier = Modifier.width(220.dp).height(44.dp)
                    )
                }

                // Sub-barra de Filtro por Presentación Comercial (si el producto tiene más de 1 presentación)
                if (p.presentaciones.size > 1) {
                    HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(FDColors.Background.copy(alpha = 0.35f))
                            .padding(horizontal = 20.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PRESENTACIÓN:",
                            style = FDType.Caption.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = FDColors.TextSecondary,
                                letterSpacing = 0.5.sp
                            )
                        )

                        val todasSel = filtroPresentacion == "TODAS"
                        Surface(
                            modifier = Modifier
                                .height(26.dp)
                                .clickable { filtroPresentacion = "TODAS" },
                            shape = RoundedCornerShape(13.dp),
                            color = if (todasSel) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Surface,
                            border = BorderStroke(1.dp, if (todasSel) FDColors.Primary else FDColors.Border)
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Todas (${movements.size})",
                                    style = FDType.Caption.copy(
                                        fontSize = 11.sp,
                                        fontWeight = if (todasSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (todasSel) FDColors.Primary else FDColors.TextSecondary
                                    )
                                )
                            }
                        }

                        p.presentaciones.forEach { pres ->
                            val presNombre = pres.nombre.ifBlank { pres.empaque.ifBlank { "Presentación" } }
                            val sel = filtroPresentacion.equals(presNombre, ignoreCase = true) || filtroPresentacion == pres.presentacionId
                            val count = movements.count { mov ->
                                val pNorm = presNombre.lowercase()
                                mov.presentacionId == pres.presentacionId ||
                                mov.unidadVisual.lowercase().contains(pNorm) ||
                                mov.presentacionNombre.lowercase().contains(pNorm) ||
                                mov.referencia.lowercase().contains(pNorm)
                            }
                            Surface(
                                modifier = Modifier
                                    .height(26.dp)
                                    .clickable { filtroPresentacion = if (sel) "TODAS" else presNombre },
                                shape = RoundedCornerShape(13.dp),
                                color = if (sel) FDColors.Primary.copy(alpha = 0.15f) else FDColors.Surface,
                                border = BorderStroke(1.dp, if (sel) FDColors.Primary else FDColors.Border)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$presNombre ($count)",
                                        style = FDType.Caption.copy(
                                            fontSize = 11.sp,
                                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (sel) FDColors.Primary else FDColors.TextSecondary
                                        )
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(FDColors.Background.copy(alpha = 0.6f))
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("TIPO OPERACIÓN", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.5f))
                    Text("VARIACIÓN", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1f))
                    Text("VALOR / COSTO", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.2f))
                    Text("RESPONSABLE", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.2f))
                    Text("FECHA Y HORA (SERVIDOR)", style = FDType.Label.copy(fontSize = 11.sp, color = FDColors.TextSecondary), modifier = Modifier.weight(1.4f))
                }

                HorizontalDivider(color = FDColors.Border, thickness = 0.5.dp)

                if (movimientosFiltrados.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = "No se encontraron movimientos para el filtro seleccionado.",
                            style = FDType.BodySmall.copy(color = FDColors.TextSecondary)
                        )
                    }
                } else {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(movimientosFiltrados) { mov ->
                            val tipoUpper = mov.tipo.uppercase()
                            val esCuarentena = tipoUpper == "BLOQUEO_CUARENTENA_LOTE"
                            val esLiberacion = tipoUpper == "DESBLOQUEO_LOTE"
                            val esAjustePrecio = tipoUpper == "AJUSTE_PRECIOS_PRESENTACIONES" || tipoUpper == "AJUSTE_PRECIO"
                            val esCreacion = tipoUpper == "CREACION_PRODUCTO"
                            val esCorreccionVenc = tipoUpper == "CORRECCION_VENCIMIENTO"
                            val esEgreso = mov.cantidad < 0 || tipoUpper.startsWith("SALIDA_") || tipoUpper == "VENTA" || tipoUpper == "MERMA_DESCARTE" || tipoUpper == "BAJA_LOTE"

                            val cantAbs = kotlin.math.abs(mov.cantidad)
                            val cantStr = if (kotlin.math.abs(cantAbs - cantAbs.toInt()) < 0.001) cantAbs.toInt().toString() else String.format(Locale.US, "%.2f", cantAbs)
                            val empaqueMostrar = mov.unidadVisual.ifBlank { p.empaque.ifBlank { "Unidad" } }

                            val cantFisicaAbs = kotlin.math.abs(mov.cantidadTotal)
                            val cantFisicaStr = if (kotlin.math.abs(cantFisicaAbs - cantFisicaAbs.toInt()) < 0.001) cantFisicaAbs.toInt().toString() else String.format(Locale.US, "%.2f", cantFisicaAbs)
                            val hayEquivalenciaFisica = cantFisicaAbs > 0.0 && kotlin.math.abs(cantFisicaAbs - cantAbs) > 0.001 && !esAjustePrecio && !esCreacion && !esCorreccionVenc

                            val (textoVariacion, colorVariacion) = when {
                                esCuarentena -> "🔒 -$cantStr $empaqueMostrar" to FDColors.Warning
                                esLiberacion -> "🔓 +$cantStr $empaqueMostrar" to FDColors.Primary
                                esAjustePrecio -> "🏷️ Cambio Precio" to FDColors.Primary
                                esCreacion -> "✨ Alta Catálogo" to FDColors.Primary
                                esCorreccionVenc -> "📅 Vencimiento" to FDColors.Warning
                                mov.cantidad == 0.0 -> "—" to FDColors.TextSecondary
                                esEgreso -> "-$cantStr $empaqueMostrar" to FDColors.Error
                                else -> "+$cantStr $empaqueMostrar" to FDColors.Success
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1.5f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = ProductDetailMapper.formatearTipoMovimiento(mov.tipo).uppercase(),
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, color = FDColors.TextPrimary, fontSize = 12.5.sp)
                                    )
                                    if (mov.referencia.isNotBlank()) {
                                        Text(
                                            text = mov.referencia,
                                            style = FDType.Caption.copy(
                                                color = if (esAjustePrecio) FDColors.TextPrimary else FDColors.TextSecondary,
                                                fontSize = if (esAjustePrecio) 10.5.sp else 10.sp,
                                                fontWeight = if (esAjustePrecio) FontWeight.Medium else FontWeight.Normal
                                            ),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (mov.loteNumero.isNotBlank() && !mov.referencia.contains(mov.loteNumero)) {
                                        Text(
                                            text = "Lote: ${mov.loteNumero}",
                                            style = FDType.Caption.copy(color = FDColors.TextTertiary, fontSize = 9.5.sp),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = textoVariacion,
                                        style = FDType.Body.copy(fontWeight = FontWeight.Bold, color = colorVariacion, fontFamily = FontFamily.Monospace)
                                    )
                                    if (hayEquivalenciaFisica) {
                                        val signoFisico = if (esEgreso) "-" else "+"
                                        val unidadFisica = p.unidadBase.ifBlank { "unid" }
                                        Text(
                                            text = "($signoFisico$cantFisicaStr $unidadFisica)",
                                            style = FDType.Caption.copy(
                                                fontSize = 10.sp,
                                                color = FDColors.TextTertiary,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        )
                                    }
                                }
                                val textoValorCosto = when {
                                    esAjustePrecio && mov.costoTotal > 0 -> "P. Venta: ${MonedaHelper.formatearSimple(mov.costoTotal)}"
                                    esCreacion -> "Alta Catálogo"
                                    esCorreccionVenc -> "Vencimiento"
                                    mov.costoTotal > 0 -> MonedaHelper.formatearSimple(mov.costoTotal)
                                    else -> "—"
                                }
                                Text(
                                    text = textoValorCosto,
                                    style = FDType.Body.copy(
                                        color = if (esAjustePrecio) FDColors.Primary else FDColors.TextSecondary,
                                        fontSize = 13.sp,
                                        fontWeight = if (esAjustePrecio) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    modifier = Modifier.weight(1.2f)
                                )
                                Text(
                                    text = mov.usuarioNombre.ifBlank { "Administrador" },
                                    style = FDType.BodySmall.copy(color = FDColors.TextSecondary),
                                    modifier = Modifier.weight(1.2f)
                                )
                                Text(
                                    text = ProductDetailMapper.formatRelativeDate(mov.fecha),
                                    style = FDType.Caption.copy(color = FDColors.TextTertiary),
                                    modifier = Modifier.weight(1.4f)
                                )
                            }
                            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.5f), thickness = 0.5.dp)
                        }
                    }
                }
            }
        }
    }
}
