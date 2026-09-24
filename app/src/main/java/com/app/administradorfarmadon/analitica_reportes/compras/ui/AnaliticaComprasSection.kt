package com.app.administradorfarmadon.analitica_reportes.compras.ui

import androidx.compose.foundation.layout.*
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

@Composable
fun AnaliticaComprasSection(
    compras: ComprasAnalytics,
    periodo: String,
    sedeNombre: String = "Todas las sedes",
    s: MedidaAdaptativa
) {
    // Estados de navegación interactiva: proveedor seleccionado y factura en detalle
    var proveedorSeleccionado by remember { mutableStateOf<String?>(null) }
    var facturaIdSeleccionadaParaDetalle by remember { mutableStateOf<String?>(null) }
    var facturaRespaldoParaDetalle by remember { mutableStateOf<FacturaCompra?>(null) }

    // Si la lista de facturas se actualiza en tiempo real, el detalle abierto obtiene automáticamente
    // la versión más fresca del documento (R8 Verdad Vigente).
    val facturaEnDetalle = remember(compras.facturas, facturaIdSeleccionadaParaDetalle, facturaRespaldoParaDetalle) {
        if (facturaIdSeleccionadaParaDetalle == null) null
        else compras.facturas.find { it.id == facturaIdSeleccionadaParaDetalle } ?: facturaRespaldoParaDetalle
    }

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
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // ── 1. RESUMEN EJECUTIVO Y AUDITORÍA DE COMPRAS ──
        PanelKpisCompras(compras = compras)

        // ── 2. PANEL DIVIDIDO ENTERPRISE SAAS: PROVEEDORES (38%) / FACTURAS (62%) ──
        Row(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Panel Izquierdo: Proveedores
            PanelProveedoresCompras(
                compras = compras,
                proveedorSeleccionado = proveedorSeleccionado,
                onSeleccionarProveedor = { proveedorSeleccionado = it },
                modifier = Modifier.weight(0.38f).fillMaxHeight()
            )

            // Panel Derecho: Facturas del Proveedor / Período
            PanelFacturasCompras(
                facturas = facturasFiltradas,
                proveedorSeleccionado = proveedorSeleccionado,
                onSeleccionarFactura = { f ->
                    facturaIdSeleccionadaParaDetalle = f.id
                    facturaRespaldoParaDetalle = f
                },
                modifier = Modifier.weight(0.62f).fillMaxHeight()
            )
        }
    }

    // Modal de Inspección Profunda de Factura (En Vivo)
    if (facturaEnDetalle != null) {
        DialogoDetalleFacturaCompra(
            factura = facturaEnDetalle,
            onDismiss = {
                facturaIdSeleccionadaParaDetalle = null
                facturaRespaldoParaDetalle = null
            }
        )
    }
}
