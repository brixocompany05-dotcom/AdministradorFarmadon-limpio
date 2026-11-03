package com.app.administradorfarmadon.analitica_reportes.inventario.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelKpisInventario
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelPrincipiosInventario
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelMercaderiaInmovilizada
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.PanelQuiebresStock
import com.app.administradorfarmadon.analitica_reportes.inventario.ui.componentes.SemaforoVencimientosSection
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

// ═════════════════════════════════════════════════════════════════════════════
// SUBMÓDULO: INVENTARIO (VERDAD CONTABLE DE CAPITAL Y ROTACIÓN)
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Submódulo: Inventario (Verdad contable de capital y rotación de mercadería).
 *
 * @param inventario Métricas e información consolidada de inventario.
 * @param periodo Etiqueta legible del período analizado.
 * @param sedeNombre Nombre de la sede en visualización.
 * @param s Medidas adaptativas de diseño responsive.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 */
@Composable
fun AnaliticaInventarioSection(
    inventario: InventarioAnalytics,
    periodo: String = "Período actual",
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/"
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. RESUMEN EJECUTIVO Y AUDITORÍA DE COSTOS ──
        PanelKpisInventario(
            inventario = inventario,
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. REPORTE POR PRINCIPIO ACTIVO (CATÁLOGO GLOBAL) ──
        PanelPrincipiosInventario(
            inventario = inventario,
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. SEMÁFORO DE VENCIMIENTOS Y CAPITAL EN RIESGO (DINERO ATADO X VELOCIDAD) ──
        SemaforoVencimientosSection(
            inventario = inventario,
            monedaSimbolo = monedaSimbolo
        )

        // ── 3. PANEL DIVIDIDO ENTERPRISE SAAS (50% QUIEBRES / 50% CAPITAL INMOVILIZADO) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Panel Izquierdo: Quiebres de Stock y Desglose Financiero
            PanelQuiebresStock(
                inventario = inventario,
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(0.5f)
            )

            // Panel Derecho: Productos Sin Rotación (Capital Inmovilizado)
            PanelMercaderiaInmovilizada(
                inventario = inventario,
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(0.5f)
            )
        }
    }
}
