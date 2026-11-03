package com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.comunes.ui.EstadoVacioSaaS
import com.app.administradorfarmadon.analitica_reportes.modelo.EstadoResultadoNegocio
import com.app.administradorfarmadon.analitica_reportes.modelo.RentabilidadAnalytics
import com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes.PanelKpisRentabilidad
import com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes.PanelRankingRentabilidad
import com.app.administradorfarmadon.analitica_reportes.rentabilidad.ui.componentes.TablaMargenProductos
import com.app.administradorfarmadon.disenotemaapp.ui.FDColors
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

/**
 * Submódulo: Rentabilidad (Auditoría Contable y Verdad Económica de Producto).
 * Orquesta paneles de KPIs de Rentabilidad, Rankings de Margen y Ganancia, y la Tabla Maestra de Productos.
 *
 * @param rentabilidad Datos consolidados de rentabilidad de la farmacia.
 * @param estadoResultado Estado de resultados y P&L.
 * @param tieneCostosEstimados Banderín de advertencia si existen costos estimados.
 * @param periodo Etiqueta legible del período.
 * @param sedeNombre Sede en visualización.
 * @param s Medidas adaptativas.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 */
@Composable
fun AnaliticaRentabilidadSection(
    rentabilidad: RentabilidadAnalytics,
    estadoResultado: EstadoResultadoNegocio = EstadoResultadoNegocio(),
    tieneCostosEstimados: Boolean,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/"
) {
    val listaMaestra = remember(rentabilidad) {
        if (rentabilidad.todosLosProductos.isNotEmpty()) {
            rentabilidad.todosLosProductos
        } else {
            (rentabilidad.productosMayorGananciaDinero + rentabilidad.productosMayorMargen + rentabilidad.productosMenorMargen).distinctBy { it.productoId }
        }
    }

    if (listaMaestra.isEmpty()) {
        EstadoVacioSaaS(
            titulo = "Sin movimientos en este período",
            subtitulo = "No se registraron ventas con costo calculado para determinar márgenes en $periodo."
        )
        return
    }

    var tabSeleccionado by remember { mutableStateOf("TODOS") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── 1. BANNERS Y KPIS CENTRALES DE RENTABILIDAD ──
        PanelKpisRentabilidad(
            rentabilidad = rentabilidad,
            tieneCostosEstimados = tieneCostosEstimados,
            onVerPerdidas = { tabSeleccionado = "PERDIDAS" },
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. TABLERO COMPARATIVO EJECUTIVO (3 PANELES RIGUROSOS) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PanelRankingRentabilidad(
                titulo = "Mayor Ganancia en Dinero",
                subtitulo = "Productos que más soles aportan a la farmacia",
                tagConteo = "[ ${rentabilidad.productosMayorGananciaDinero.size} ]",
                colorAcento = FDColors.Success,
                items = rentabilidad.productosMayorGananciaDinero,
                criterioEsDinero = true,
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(1f)
            )

            PanelRankingRentabilidad(
                titulo = "Mayor Margen (%)",
                subtitulo = "Mayor rendimiento por cada sol invertido",
                tagConteo = "[ ${rentabilidad.productosMayorMargen.size} ]",
                colorAcento = FDColors.Primary,
                items = rentabilidad.productosMayorMargen,
                criterioEsDinero = false,
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(1f)
            )

            PanelRankingRentabilidad(
                titulo = "Menor Margen / Ajustado",
                subtitulo = "Margen comercial positivo bajo",
                tagConteo = "[ ${rentabilidad.productosMenorMargen.size} ]",
                colorAcento = FDColors.Warning,
                items = rentabilidad.productosMenorMargen,
                criterioEsDinero = false,
                colorMargenBajo = true,
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(1f)
            )
        }

        // ── 3. TABLA COMPLETA DE TODOS LOS PRODUCTOS VENDIDOS ──
        TablaMargenProductos(
            rentabilidad = rentabilidad,
            listaMaestra = listaMaestra,
            periodo = periodo,
            tabSeleccionado = tabSeleccionado,
            onTabSeleccionadoCambiado = { tabSeleccionado = it },
            monedaSimbolo = monedaSimbolo
        )
    }
}
