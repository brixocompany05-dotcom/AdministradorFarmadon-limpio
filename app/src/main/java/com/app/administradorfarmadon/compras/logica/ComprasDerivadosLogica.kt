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
    val saldoYaAcreditadoFacturaAnular: Double,
    val sugerenciasReposicion: List<SugerenciaReposicion>
)

/**
 * Función pura que calcula todos los derivados necesarios para la UI de compras
 * a partir de la verdad actual del estado.
 */
fun calcularDerivadosCompras(state: ComprasUiState): ComprasEstadoDerivado {
    val tab = state.tabSeleccionada
    val esReposicion = tab == "REPOSICION" || tab.isBlank()
    val esProveedores = tab == "PROVEEDORES"

    // Cálculos pesados de catálogo y reposición solo cuando la pestaña los necesita (R34)
    val grupos = if (esReposicion) {
        val provActivos = state.proveedores.filter { it.activo }
        agruparProductosPorProveedor(state.todosLosProductos, provActivos, state.busquedaQuery)
    } else emptyMap()

    val enCamino = if (esReposicion) pedidosEnCaminoPorProducto(state.pedidosAbiertos) else emptyMap()

    val activos = if (esReposicion) {
        pedidosActivosPorProveedor(
            pedidosPorProveedor = state.pedidosPorProveedor,
            todosLosProductos = state.todosLosProductos,
            proveedores = state.proveedores,
            presentaciones = state.presentacionesCarrito
        )
    } else emptyList()

    val provSel = seleccionarProveedorEntidad(state.proveedores, state.proveedorSeleccionadoId)
    val facturasProv = if (provSel != null) state.facturas.filter { it.proveedorId == provSel.id } else emptyList()
    val deuda = if (provSel != null) deudaPendienteProveedor(state.facturas, provSel) else 0.0
    val cantPend = if (provSel != null) facturasPendientesCountProveedor(state.facturas, provSel) else 0
    val cantPag = if (provSel != null) facturasPagadasCountProveedor(state.facturas, provSel) else 0
    val delProv = if (esProveedores) {
        productosDelProveedorSeleccionado(
            state.todosLosProductos,
            state.facturas,
            state.proveedores,
            state.proveedorSeleccionadoId
        )
    } else emptyList()

    // El directorio gestiona su propio filtro local (activos, con saldo, archivados, búsqueda).
    val dirProveedores = state.proveedores
    val saldoYaAcreditado = if (esProveedores) {
        state.facturaParaAnular?.let { fact ->
            saldoYaAcreditadoPorNotas(state.proveedores.firstOrNull { it.id == fact.proveedorId }, fact.id)
        } ?: 0.0
    } else 0.0

    val sugerencias = if (esReposicion) {
        filtrarSugerenciasBloqueadas(
            sugerencias = calcularSugerenciasReposicion(
                productos = state.todosLosProductos,
                enCamino = enCamino,
                carrito = carritoPlano(state.pedidosPorProveedor)
            ),
            pedidosAbiertos = state.pedidosAbiertos,
            proveedores = state.proveedores
        )
    } else emptyList()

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
        saldoYaAcreditadoFacturaAnular = saldoYaAcreditado,
        sugerenciasReposicion = sugerencias
    )
}
