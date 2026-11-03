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

/**
 * Sección principal de analítica de clientes y hábitos de consumo.
 * Presenta métricas consolidadas (KPIs) y el ranking de mayores compradores.
 *
 * Implementa el Freno F3 propagando el símbolo monetario resuelto [monedaSimbolo] hacia sus paneles hijos.
 *
 * @param clientes Modelo analítico con métricas y lista de ranking de clientes.
 * @param periodo Texto descriptivo del rango temporal evaluado.
 * @param sedeNombre Nombre o identificador de la sucursal seleccionada.
 * @param s Configuración de medidas adaptativas de la pantalla.
 * @param monedaSimbolo Símbolo monetario del contrato del negocio (F3).
 */
@Composable
fun AnaliticaClientesSection(
    clientes: ClientesAnalytics,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/"
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── 1. 4 KPIS CLAVE CON VERDAD MATEMÁTICA ──
        PanelKpisClientes(
            clientes = clientes,
            periodo = periodo,
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. TARJETA TOP 10 CLIENTES DE MAYOR CONSUMO (CON SCROLL INTERNO INDEPENDIENTE) ──
        PanelRankingClientes(
            clientes = clientes,
            periodo = periodo,
            sedeNombre = sedeNombre,
            monedaSimbolo = monedaSimbolo,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
