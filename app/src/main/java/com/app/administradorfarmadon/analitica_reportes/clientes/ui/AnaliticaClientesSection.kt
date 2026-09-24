package com.app.administradorfarmadon.analitica_reportes.clientes.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.clientes.ui.componentes.PanelKpisClientes
import com.app.administradorfarmadon.analitica_reportes.clientes.ui.componentes.PanelRankingClientes
import com.app.administradorfarmadon.analitica_reportes.modelo.ClientesAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa

// ═════════════════════════════════════════════════════════════════════════════
// SUBMÓDULO: CLIENTES (CONSUMO NETO, RECURRENCIA Y RANKING)
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun AnaliticaClientesSection(
    clientes: ClientesAnalytics,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── 1. 4 KPIS CLAVE CON VERDAD MATEMÁTICA ──
        PanelKpisClientes(
            clientes = clientes,
            periodo = periodo
        )

        // ── 2. TARJETA TOP 10 CLIENTES DE MAYOR CONSUMO (CON SCROLL INTERNO INDEPENDIENTE) ──
        PanelRankingClientes(
            clientes = clientes,
            periodo = periodo,
            sedeNombre = sedeNombre,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
