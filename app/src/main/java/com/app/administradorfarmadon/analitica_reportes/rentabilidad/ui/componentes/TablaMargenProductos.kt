package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.app.administradorfarmadon.analitica_reportes.modelo.MargenProductoItem
import com.app.administradorfarmadon.analitica_reportes.modelo.RentabilidadAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.FDType
import java.util.Locale

@Composable
fun TabFiltroRentabilidad(
    label: String,
    conteo: Int,
    seleccionado: Boolean,
    colorActivo: Color = FDColors.Primary,
    onClick: () -> Unit
) {
    Surface(
        color = if (seleccionado) colorActivo.copy(alpha = 0.12f) else FDColors.InputBackground.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(
            1.dp,
            if (seleccionado) colorActivo else FDColors.Border.copy(alpha = 0.5f)
        ),
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = FDType.Caption.copy(fontSize = 10.5.sp, fontWeight = if (seleccionado) FontWeight.Bold else FontWeight.Medium),
                color = if (seleccionado) colorActivo else FDColors.TextPrimary
            )
            Surface(
                color = if (seleccionado) colorActivo else FDColors.Border,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = conteo.toString(),
                    style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                    color = if (seleccionado) FDColors.PrimaryText else FDColors.TextSecondary,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                )
            }
        }
    }
}

@Composable
fun TablaMargenProductos(
    rentabilidad: RentabilidadAnalytics,
    listaMaestra: List<MargenProductoItem>,
    periodo: String,
    tabSeleccionado: String,
    onTabSeleccionadoCambiado: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // Símbolo vigente de la farmacia (nada quemado).
    val sim = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
    var filtroBusqueda by remember { mutableStateOf("") }

    val listaPorTab = remember(tabSeleccionado, listaMaestra, rentabilidad) {
        when (tabSeleccionado) {
            "MAYOR_GANANCIA" -> rentabilidad.productosMayorGananciaDinero
            "MAYOR_MARGEN" -> rentabilidad.productosMayorMargen
            "MENOR_MARGEN" -> rentabilidad.productosMenorMargen
            "PERDIDAS" -> rentabilidad.productosConPerdida
            else -> listaMaestra
        }
    }

    val productosFiltrados = remember(listaPorTab, filtroBusqueda) {
        if (filtroBusqueda.isBlank()) listaPorTab
        else listaPorTab.filter {
            it.nombre.contains(filtroBusqueda.trim(), ignoreCase = true) ||
                it.presentacion.contains(filtroBusqueda.trim(), ignoreCase = true)
        }
    }

    Surface(
        color = FDColors.Surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cabecera superior con buscador
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "AUDITORÍA DE COSTOS Y RENTABILIDAD POR PRODUCTO",
                        style = FDType.Heading2.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold),
                        color = FDColors.TextPrimary
                    )
                    Text(
                        text = "Desglose independiente por presentación física y lote (${listaMaestra.size} ítems vendidos en $periodo)",
                        style = FDType.Caption.copy(fontSize = 10.5.sp),
                        color = FDColors.TextSecondary
                    )
                }

                OutlinedTextField(
                    value = filtroBusqueda,
                    onValueChange = { filtroBusqueda = it },
                    placeholder = { Text("Buscar producto o presentación...", style = FDType.Caption.copy(fontSize = 11.sp)) },
                    leadingIcon = { Icon(Icons.Default.Search, null, modifier = Modifier.size(16.dp), tint = FDColors.TextTertiary) },
                    trailingIcon = {
                        if (filtroBusqueda.isNotBlank()) {
                            IconButton(onClick = { filtroBusqueda = "" }) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp), tint = FDColors.TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.width(280.dp).height(42.dp),
                    shape = RoundedCornerShape(8.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FDColors.Primary,
                        unfocusedBorderColor = FDColors.Border
                    )
                )
            }

            // Selector de pestañas / filtros de tabla
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TabFiltroRentabilidad(
                    label = "Todos",
                    conteo = listaMaestra.size,
                    seleccionado = tabSeleccionado == "TODOS",
                    onClick = { onTabSeleccionadoCambiado("TODOS") }
                )
                TabFiltroRentabilidad(
                    label = "Mayor Ganancia (+${sim})",
                    conteo = rentabilidad.productosMayorGananciaDinero.size,
                    seleccionado = tabSeleccionado == "MAYOR_GANANCIA",
                    colorActivo = FDColors.Success,
                    onClick = { onTabSeleccionadoCambiado("MAYOR_GANANCIA") }
                )
                TabFiltroRentabilidad(
                    label = "Mayor Margen (%)",
                    conteo = rentabilidad.productosMayorMargen.size,
                    seleccionado = tabSeleccionado == "MAYOR_MARGEN",
                    colorActivo = FDColors.Primary,
                    onClick = { onTabSeleccionadoCambiado("MAYOR_MARGEN") }
                )
                TabFiltroRentabilidad(
                    label = "Menor Margen (%)",
                    conteo = rentabilidad.productosMenorMargen.size,
                    seleccionado = tabSeleccionado == "MENOR_MARGEN",
                    colorActivo = FDColors.Warning,
                    onClick = { onTabSeleccionadoCambiado("MENOR_MARGEN") }
                )
                if (rentabilidad.productosConPerdida.isNotEmpty()) {
                    TabFiltroRentabilidad(
                        label = "Con Pérdida (-${sim})",
                        conteo = rentabilidad.productosConPerdida.size,
                        seleccionado = tabSeleccionado == "PERDIDAS",
                        colorActivo = FDColors.Error,
                        onClick = { onTabSeleccionadoCambiado("PERDIDAS") }
                    )
                }
            }

            HorizontalDivider(color = FDColors.Border.copy(alpha = 0.35f))

            // Encabezados de tabla
            Surface(
                color = FDColors.SurfaceElevated,
                shape = RoundedCornerShape(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("PRODUCTO Y PRESENTACIÓN", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold), color = FDColors.TextSecondary, modifier = Modifier.weight(2.4f))
                    Text("UNIDADES", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(0.9f))
                    Text("VENTAS NETAS", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                    Text("COSTO REAL", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                    Text("GANANCIA (${sim})", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(1.1f))
                    Text("MARGEN %", style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End), color = FDColors.TextSecondary, modifier = Modifier.weight(0.9f))
                }
            }

            // Filas de productos
            if (productosFiltrados.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Text(
                        if (filtroBusqueda.isNotBlank()) "No se encontraron productos con '$filtroBusqueda'" else "Sin productos en esta vista",
                        style = FDType.Caption,
                        color = FDColors.TextTertiary
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    productosFiltrados.forEachIndexed { idx, p ->
                        Surface(
                            color = if (idx % 2 == 1) FDColors.Background else FDColors.Surface,
                            shape = RoundedCornerShape(6.dp),
                            border = BorderStroke(0.5.dp, FDColors.Border.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 1. Nombre y Presentación
                                Column(modifier = Modifier.weight(2.4f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = p.nombre,
                                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                                            color = FDColors.TextPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (p.presentacion.isNotBlank() && !p.nombre.contains(p.presentacion, ignoreCase = true)) {
                                            Surface(
                                                color = FDColors.InputBackground,
                                                shape = RoundedCornerShape(4.dp),
                                                border = BorderStroke(0.5.dp, FDColors.Border)
                                            ) {
                                                Text(
                                                    text = p.presentacion,
                                                    style = FDType.Caption.copy(fontSize = 9.sp, fontWeight = FontWeight.Medium),
                                                    color = FDColors.TextSecondary,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (p.esEstimado) {
                                        Text("Costo histórico no registrado (Venta anterior)", style = FDType.Caption.copy(fontSize = 8.5.sp), color = FDColors.Warning)
                                    }
                                }

                                // 2. Unidades
                                Column(modifier = Modifier.weight(0.9f), horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${p.unidadesEfectivas} uds",
                                        style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
                                        color = FDColors.TextPrimary
                                    )
                                    if (p.unidadesDevueltas > 0) {
                                        Text(
                                            text = "-${p.unidadesDevueltas} dev.",
                                            style = FDType.Caption.copy(fontSize = 8.5.sp),
                                            color = FDColors.Error
                                        )
                                    }
                                }

                                // 3. Ventas Netas
                                Text(
                                    text = "${sim} %.2f".format(Locale.US, p.ventasNetas),
                                    style = FDType.BodySmall.copy(fontSize = 11.sp, textAlign = TextAlign.End),
                                    color = FDColors.TextPrimary,
                                    modifier = Modifier.weight(1.1f)
                                )

                                // 4. Costo Real
                                Text(
                                    text = "${sim} %.2f".format(Locale.US, p.costoNeto),
                                    style = FDType.BodySmall.copy(fontSize = 11.sp, textAlign = TextAlign.End),
                                    color = FDColors.TextSecondary,
                                    modifier = Modifier.weight(1.1f)
                                )

                                // 5. Ganancia (S/)
                                Text(
                                    text = (if (p.utilidad >= 0.0) "+${sim} %.2f" else "${sim} %.2f").format(Locale.US, p.utilidad),
                                    style = FDType.BodySmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.End
                                    ),
                                    color = if (p.utilidad >= 0.0) FDColors.Success else FDColors.Error,
                                    modifier = Modifier.weight(1.1f)
                                )

                                // 6. Margen %
                                Text(
                                    text = "%.1f%%".format(Locale.US, p.margenPorcentaje),
                                    style = FDType.BodySmall.copy(
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.End
                                    ),
                                    color = when {
                                        p.esPerdida -> FDColors.Error
                                        p.margenPorcentaje >= 35.0 -> FDColors.Success
                                        p.margenPorcentaje >= 15.0 -> FDColors.TextPrimary
                                        else -> FDColors.Warning
                                    },
                                    modifier = Modifier.weight(0.9f)
                                )
                            }
                        }
                    }
                }

                // Totales
                val totalVentasFiltradas = productosFiltrados.sumOf { it.ventasNetas }
                val totalCostoFiltrado = productosFiltrados.sumOf { it.costoNeto }
                val totalUtilidadFiltrada = productosFiltrados.sumOf { it.utilidad }
                val margenPonderadoFiltrado = if (totalVentasFiltradas > 0.0) (totalUtilidadFiltrada / totalVentasFiltradas) * 100.0 else 0.0

                Surface(
                    color = FDColors.SurfaceElevated,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, FDColors.Border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "TOTALES DE ESTA VISTA (${productosFiltrados.size} ÍTEMS)",
                            style = FDType.Caption.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(3.3f)
                        )
                        Text(
                            text = "${sim} %.2f".format(Locale.US, totalVentasFiltradas),
                            style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                            color = FDColors.TextPrimary,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = "${sim} %.2f".format(Locale.US, totalCostoFiltrado),
                            style = FDType.BodySmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                            color = FDColors.TextSecondary,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = (if (totalUtilidadFiltrada >= 0.0) "+${sim} %.2f" else "${sim} %.2f").format(Locale.US, totalUtilidadFiltrada),
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                            color = if (totalUtilidadFiltrada >= 0.0) FDColors.Success else FDColors.Error,
                            modifier = Modifier.weight(1.1f)
                        )
                        Text(
                            text = "%.1f%%".format(Locale.US, margenPonderadoFiltrado),
                            style = FDType.BodySmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End),
                            color = if (margenPonderadoFiltrado >= 20.0) FDColors.Success else FDColors.Warning,
                            modifier = Modifier.weight(0.9f)
                        )
                    }
                }
            }
        }
    }
}
