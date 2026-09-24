package com.app.administradorfarmadon.analitica_reportes.inventario.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelKpisInventario
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelMercaderiaInmovilizada
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelQuiebresStock
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.SemaforoVencimientosSection
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

// ═════════════════════════════════════════════════════════════════════════════
// SUBMÓDULO: INVENTARIO (VERDAD CONTABLE DE CAPITAL Y ROTACIÓN)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AnaliticaInventarioSection(
    inventario: InventarioAnalytics,
    periodo: String = "Período actual",
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. RESUMEN EJECUTIVO Y AUDITORÍA DE COSTOS ──
        PanelKpisInventario(inventario = inventario)

        // ── 2. SEMÁFORO DE VENCIMIENTOS Y CAPITAL EN RIESGO (DINERO ATADO X VELOCIDAD) ──
        SemaforoVencimientosSection(inventario = inventario)

        // ── 3. PANEL DIVIDIDO ENTERPRISE SAAS (50% QUIEBRES / 50% CAPITAL INMOVILIZADO) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Panel Izquierdo: Quiebres de Stock y Desglose Financiero
            PanelQuiebresStock(
                inventario = inventario,
                modifier = Modifier.weight(0.5f)
            )

            // Panel Derecho: Productos Sin Rotación (Capital Inmovilizado)
            PanelMercaderiaInmovilizada(
                inventario = inventario,
                modifier = Modifier.weight(0.5f)
            )
        }
    }
}
