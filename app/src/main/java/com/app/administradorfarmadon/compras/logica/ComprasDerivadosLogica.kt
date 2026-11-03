package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.PedidoProveedor
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Estado derivado de compras para la interfaz gráfica (R5, R12).
 *
 * Responsabilidad única:
 * Agrupa los cálculos puros de negocio (agrupaciones, conteos, deudas, filtros)
 * derivados del [ComprasUiState], manteniéndolos fuera de la capa Compose.
 */
data class ComprasEstadoDerivado(
    val gruposPorProveedor: Map<String, List<PharmProduct>>,
    val pedidosEnCamino: Map<String, ProductoEnCamino>,
    val pedidosActivos: List<PedidoProveedor>,
    val proveedorSeleccionado: Proveedor?,
    val facturasProveedor: List<FacturaCompra>,
    val deudaPendienteProveedor: Double,
    val facturasPendientesCount: Int,
    val facturasPagadasCount: Int,
    val productosDelProveedorSeleccionado: List<PharmProduct>,
    val proveedoresFiltradosDirectorio: List<Proveedor>,
    val saldoYaAcreditadoFacturaAnular: Double
)

/**
 * Función pura que calcula todos los derivados necesarios para la UI de compras
 * a partir de la verdad actual del estado.
 */
fun calcularDerivadosCompras(state: ComprasUiState): ComprasEstadoDerivado {
    val provActivos = state.proveedores.filter { it.activo }
    val grupos = agruparProductosPorProveedor(state.todosLosProductos, provActivos, state.busquedaQuery)
    val enCamino = pedidosEnCaminoPorProducto(state.pedidosAbiertos)
    val activos = pedidosActivosPorProveedor(state.pedidosPorProveedor, state.todosLosProductos, state.proveedores)
    val provSel = seleccionarProveedorEntidad(state.proveedores, state.proveedorSeleccionadoId)
    val facturasProv = if (provSel != null) state.facturas.filter { it.proveedorId == provSel.id } else emptyList()
    val deuda = if (provSel != null) deudaPendienteProveedor(state.facturas, provSel, state.proveedores) else 0.0
    val cantPend = if (provSel != null) facturasPendientesCountProveedor(state.facturas, provSel, state.proveedores) else 0
    val cantPag = if (provSel != null) facturasPagadasCountProveedor(state.facturas, provSel, state.proveedores) else 0
    val delProv = productosDelProveedorSeleccionado(
        state.todosLosProductos,
        state.facturas,
        state.proveedores,
        state.proveedorSeleccionadoId
    )
    // El directorio gestiona su propio filtro local (activos, con saldo, archivados, búsqueda).
    // Proveer la lista total de proveedores para que los contadores y archivados funcionen correctamente.
    val dirProveedores = state.proveedores
    val saldoYaAcreditado = state.facturaParaAnular?.let { fact ->
        saldoYaAcreditadoPorNotas(state.proveedores.firstOrNull { it.id == fact.proveedorId }, fact.id)
    } ?: 0.0

    return ComprasEstadoDerivado(
        gruposPorProveedor = grupos,
        pedidosEnCamino = enCamino,
        pedidosActivos = activos,
        proveedorSeleccionado = provSel,
        facturasProveedor = facturasProv,
        deudaPendienteProveedor = deuda,
        facturasPendientesCount = cantPend,
        facturasPagadasCount = cantPag,
        productosDelProveedorSeleccionado = delProv,
        proveedoresFiltradosDirectorio = dirProveedores,
        saldoYaAcreditadoFacturaAnular = saldoYaAcreditado
    )
}
