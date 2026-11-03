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
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.MAXIMO_FILAS_ANALITICA
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.PieListaAcotada
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.BuscadorApple
import com.app.administradorfarmadon.disenotemaapp.ui.FDType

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

/**
 * Tabla de auditoría de costos y rentabilidad por producto y lote (Enterprise SaaS 2026).
 * Integra buscador, pestañas de filtrado (ganancia, margen alto/bajo, pérdidas),
 * encabezados, filas individuales de producto y barra de totales calculados.
 *
 * @param rentabilidad Datos consolidados de rentabilidad de la farmacia.
 * @param listaMaestra Lista completa de productos vendidos con costo y margen.
 * @param periodo Etiqueta legible del período.
 * @param tabSeleccionado Pestaña activa de filtrado.
 * @param onTabSeleccionadoCambiado Callback al cambiar de filtro.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param modifier Modificador visual Compose.
 */
@Composable
fun TablaMargenProductos(
    rentabilidad: RentabilidadAnalytics,
    listaMaestra: List<MargenProductoItem>,
    periodo: String,
    tabSeleccionado: String,
    onTabSeleccionadoCambiado: (String) -> Unit,
    monedaSimbolo: String = "S/",
    modifier: Modifier = Modifier
) {
    val sim = monedaSimbolo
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
        color = EstiloApple.fondoTarjeta,
        shape = RoundedCornerShape(EstiloApple.radioTarjeta),
        border = BorderStroke(0.5.dp, FDColors.Border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Cabecera superior con buscador
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Costos y rentabilidad por producto",
                        style = EstiloApple.cuerpo.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = FDColors.TextPrimary
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Desglose por presentación física y lote (${listaMaestra.size} ítems vendidos en $periodo)",
                        style = EstiloApple.auxiliar.copy(fontSize = 12.sp),
                        color = FDColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                BuscadorApple(
                    texto = filtroBusqueda,
                    onTextoCambiado = { filtroBusqueda = it },
                    marcador = "Buscar producto o presentación",
                    modifier = Modifier.width(280.dp)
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
                    modifier = Modifier.fillMaxWidth()
                ) {
                    productosFiltrados.take(MAXIMO_FILAS_ANALITICA * 2).forEachIndexed { idx, p ->
                        FilaMargenProducto(
                            indice = idx,
                            producto = p,
                            sim = sim
                        )
                    }
                }

                if (productosFiltrados.size > MAXIMO_FILAS_ANALITICA * 2) {
                    PieListaAcotada(
                        "y ${productosFiltrados.size - MAXIMO_FILAS_ANALITICA * 2} productos más (usa la búsqueda para verlos)"
                    )
                }

                // Totales
                TotalesMargenProductos(
                    productos = productosFiltrados,
                    sim = sim
                )
            }
        }
    }
}
