package com.app.administradorfarmadon.analitica_reportes.compras.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes.PanelFacturasCompras
import com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes.PanelKpisCompras
import com.app.administradorfarmadon.analitica_reportes.compras.ui.componentes.PanelProveedoresCompras
import com.app.administradorfarmadon.analitica_reportes.modelo.ComprasAnalytics
import com.app.administradorfarmadon.disenotemaapp.ui.MedidaAdaptativa
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra

// ═════════════════════════════════════════════════════════════════════════════
// SUBMÓDULO: COMPRAS (FACTURAS, PROVEEDORES Y MODALIDAD CONTADO/CRÉDITO)
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Submódulo: Compras (Facturas, Proveedores y Modalidad Contado/Crédito).
 *
 * @param compras Métricas e historial consolidado de compras.
 * @param periodo Etiqueta legible del período analizado.
 * @param sedeNombre Sede en visualización.
 * @param s Medidas adaptativas.
 * @param monedaSimbolo Símbolo monetario canónico del contrato (Freno F3).
 * @param facturaSeleccionada Factura de compra provista externamente por el ViewModel/Padre (R25 SSOT).
 * @param onSeleccionarFactura Callback al seleccionar una factura para inspección en modal.
 * @param onCerrarDetalleFactura Callback al cerrar el modal de factura de compra.
 */
@Composable
fun AnaliticaComprasSection(
    compras: ComprasAnalytics,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa,
    monedaSimbolo: String = "S/",
    facturaSeleccionada: FacturaCompra? = null,
    onSeleccionarFactura: (FacturaCompra) -> Unit = {},
    onCerrarDetalleFactura: () -> Unit = {}
) {
    // Filtro interactivo de proveedor
    var proveedorSeleccionado by remember { mutableStateOf<String?>(null) }

    // Respaldo local reactivo solo en caso de uso standalone sin Padre
    var facturaLocalSeleccionada by remember { mutableStateOf<FacturaCompra?>(null) }

    // Factura en detalle resuelta: Padre (SSOT R25) o local
    val facturaEnDetalle = facturaSeleccionada ?: facturaLocalSeleccionada

    val facturasFiltradas = remember(compras.facturas, proveedorSeleccionado) {
        if (proveedorSeleccionado.isNullOrBlank()) {
            compras.facturas
        } else {
            compras.facturas.filter {
                it.proveedorNombre.trim().equals(proveedorSeleccionado!!.trim(), ignoreCase = true)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ── 1. RESUMEN EJECUTIVO Y AUDITORÍA DE COMPRAS ──
        PanelKpisCompras(
            compras = compras,
            monedaSimbolo = monedaSimbolo
        )

        // ── 2. PROVEEDORES Y FACTURAS (el bloque se lee de arriba hacia abajo) ──
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Panel Izquierdo: Proveedores
            PanelProveedoresCompras(
                compras = compras,
                proveedorSeleccionado = proveedorSeleccionado,
                onSeleccionarProveedor = { proveedorSeleccionado = it },
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(0.42f)
            )

            // Panel Derecho: Facturas del Proveedor / Período
            PanelFacturasCompras(
                facturas = facturasFiltradas,
                proveedorSeleccionado = proveedorSeleccionado,
                onSeleccionarFactura = { f ->
                    facturaLocalSeleccionada = f
                    onSeleccionarFactura(f)
                },
                monedaSimbolo = monedaSimbolo,
                modifier = Modifier.weight(0.58f)
            )
        }
    }

    // Modal de Inspección Profunda de Factura (En Vivo con notificación bidireccional R25)
    if (facturaEnDetalle != null) {
        DialogoDetalleFacturaCompra(
            factura = facturaEnDetalle,
            monedaSimbolo = monedaSimbolo,
            onDismiss = {
                facturaLocalSeleccionada = null
                onCerrarDetalleFactura()
            }
        )
    }
}
