package com.app.administradorfarmadon.analitica_reportes.caja.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.caja.ui.componentes.PanelKpisCaja
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.ui.TablaHistorialCajaSesiones

// ═════════════════════════════════════════════════════════════════════════════
// SUBMÓDULO: CAJA (TURNOS DE CAJA Y ARQUEOS CON MEDIOS DE PAGO INTEGRADOS)
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Submódulo: Caja (Turnos de caja y arqueos con medios de pago integrados).
 *
 * @param metricas Métricas de ventas y cobros por método.
 * @param estadoCaja Estado de caja en tiempo real.
 * @param historialSesiones Historial de turnos y cierres de caja.
 * @param movimientos Registro de ingresos y retiros de gaveta.
 * @param periodo Etiqueta legible del período.
 * @param sedeNombre Sede en visualización.
 * @param metodosConfigurados Catálogo de métodos de pago configurados.
 * @param s Medidas adaptativas de diseño responsive.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param onNavegarSubSeccion Callback para navegación interna entre submódulos.
 */
@Composable
fun AnaliticaCajaSection(
    metricas: MetricasVentas,
    estadoCaja: EstadoCaja = EstadoCaja(),
    historialSesiones: List<CajaSesion> = emptyList(),
    movimientos: List<MovimientoCaja> = emptyList(),
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    metodosConfigurados: List<InstanciaPago> = emptyList(),
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/",
    onNavegarSubSeccion: (String) -> Unit = {}
) {
    // Si la caja actual está abierta y no está en la lista de sesiones, se integra para auditoría en vivo
    val sesionActiva = remember(estadoCaja, historialSesiones) {
        val viva = CajaSesion.sintetizarTurnoEnCurso(estadoCaja)
        if (viva != null && historialSesiones.none { it.id == viva.id }) {
            listOf(viva)
        } else emptyList()
    }

    // Puerta única de la verdad: sesiones y movimientos reales provenientes de Firestore
    val sesionesUnificadas = remember(historialSesiones, sesionActiva) {
        (sesionActiva + historialSesiones).distinctBy { it.id }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // ── 1. KPIS EJECUTIVOS DE CAJA Y ARQUEO ──
        PanelKpisCaja(
            metricas = metricas,
            sesiones = sesionesUnificadas,
            movimientos = movimientos,
            periodo = periodo,
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. TABLA HISTORIAL DE SESIONES Y MOVIMIENTOS ──
        TablaHistorialCajaSesiones(
            sesiones = sesionesUnificadas,
            movimientos = movimientos,
            simboloMoneda = monedaSimbolo,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        )
    }
}
