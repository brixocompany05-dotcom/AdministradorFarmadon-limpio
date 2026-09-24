package com.app.administradorfarmadon.compras.modelo

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

// ═════════════════════════════════════════════════════════════════════════════
// CAPA MODELO (MOLDES): CONTRATOS, ENUMS Y ENTIDADES DE COMPRAS Y PROVEEDORES
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Ítem individual dentro de una orden de reposición / pedido a proveedor.
 *
 * CAJONES SEPARADOS (la verdad del pedido):
 * - [cantidad] / [cantidadRecibida]: lo PAGADO que cierra el pedido. El regalo no entra aquí.
 * - [totalCostoRecibido]: suma congelada de lo ya recibido y pagado. Al cambiar el precio
 *   de lo pendiente, este monto NO se reescribe: lo ya ocurrido no se pisa.
 * - [precioCompra]: precio de lo que aún falta por recibir.
 * - El regalo y la mercadería física viven en el inventario (lotes/stock), no en estos campos.
 */
data class ItemPedidoCompra(
    val productoId: String = "",
    val productoNombre: String = "",
    val presentacion: String = "Und",
    val categoria: String = "",
    val codigo: String = "",
    val precioCompra: Double = 0.0,
    val cantidad: Int = 0,
    val cantidadRecibida: Int = 0,
    /** Costo congelado de las unidades pagadas ya recibidas. Nunca se reescribe al consolidar. */
    val totalCostoRecibido: Double = 0.0
) {
    /** Lo pendiente de recibir (pagado). El regalo no reduce este saldo. */
    val saldoPendiente: Int get() = (cantidad - cantidadRecibida).coerceAtLeast(0)
    /** Costo de lo aún no recibido, al precio actual de la línea. */
    val totalCostoPendiente: Double get() = saldoPendiente * precioCompra
    /** Inversión de la línea = lo ya recibido (congelado) + lo pendiente (precio actual). */
    val subtotal: Double get() = totalCostoRecibido + totalCostoPendiente

    /**
     * Costo REAL de una unidad ya recibida (lo que se congeló al entrar).
     * null = todavía no llegó nada de esta línea.
     */
    val costoRealUnitarioRecibido: Double?
        get() = if (cantidadRecibida > 0 && totalCostoRecibido > 0.0) totalCostoRecibido / cantidadRecibida else null

    /** Lo que de verdad costó lo que YA LLEGÓ de esta línea (0 si no llegó nada). */
    val costoDeLoRecibido: Double get() = totalCostoRecibido.coerceAtLeast(0.0)
}

/**
 * Cuánto dinero representó ESTA orden según lo que pasó de verdad.
 * Un pedido cancelado no costó nada; uno con ajuste costó solo lo que llegó.
 */
fun dineroRealDelPedido(pedido: PedidoCompra): DineroPedido = when {
    pedido.estado.equals("CANCELADO", ignoreCase = true) ->
        DineroPedido(costado = 0.0, etiqueta = "No se compró nada")
    pedido.estado.equals("COMPLETADA_AJUSTE", ignoreCase = true) -> {
        val llegado = pedido.items.sumOf { it.costoDeLoRecibido }
        DineroPedido(
            costado = if (llegado > 0.0) llegado else pedido.montoFacturadoReal,
            etiqueta = "Lo que llegó"
        )
    }
    pedido.montoFacturadoReal > 0.0 ->
        DineroPedido(costado = pedido.montoFacturadoReal, etiqueta = "Facturado")
    else ->
        DineroPedido(costado = pedido.totalInversion, etiqueta = "Estimado")
}

data class DineroPedido(val costado: Double, val etiqueta: String)

/**
 * Contrato de un pedido agrupado por proveedor para emisión o guardado.
 */
data class PedidoProveedor(
    val proveedorId: String,
    val proveedorNombre: String,
    val proveedorRuc: String = "",
    val proveedorTelefono: String = "",
    val items: List<ItemPedidoCompra>
) {
    val itemsValidos: List<ItemPedidoCompra> get() = items.filter { it.cantidad > 0 }
    val totalProductos: Int get() = itemsValidos.size
    val totalUnidades: Int get() = itemsValidos.sumOf { it.cantidad }
    val totalInversion: Double get() = itemsValidos.sumOf { it.subtotal }
    val tieneItems: Boolean get() = totalProductos > 0
}

/**
 * Cuánto viene en UNA orden concreta de un producto (para el desglose del aviso).
 */
data class DetalleEnCaminoOrden(
    val numeroOrden: String,
    val proveedorNombre: String,
    val unidadesPendientes: Int
)

/**
 * Mercadería pedida y en camino para un producto (órdenes ENVIADO o PARCIAL).
 */
data class ProductoEnCamino(
    val unidades: Int,
    val ordenes: List<String>,
    /** Desglose por orden: de qué proveedor viene cada parte del total. */
    val detalle: List<DetalleEnCaminoOrden> = emptyList()
)

/**
 * Entrada de la bitácora interna de un pedido: creación, edición y cancelación.
 */
data class EntradaBitacoraPedido(
    val tipo: String = "", // "CREACION" | "EDICION" | "CANCELACION"
    val usuario: String = "",
    val fecha: String = "",
    val fechaMs: Long = 0L,
    val detalle: String = ""
)

/**
 * Ítem recibido en una entrega contra una orden de compra.
 */
data class ItemRecepcionEntrega(
    val productoId: String = "",
    val productoNombre: String = "",
    val presentacion: String = "Und",
    val loteNumero: String = "",
    val vencimiento: String = "",
    val cantidadComprada: Int = 0,
    val bonificacionGratis: Int = 0,
    val cantidadTotal: Int = 0,
    val costoUnitarioReal: Double = 0.0,
    val costoTotalReal: Double = 0.0,
    val esAdicional: Boolean = false,
    val factorContenido: Double = 1.0
)

/**
 * Entrega / recepción física de mercadería contra un pedido de compra.
 */
data class RecepcionEntrega(
    val id: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val usuarioNombre: String = "",
    val usuarioEmail: String = "",
    val numeroFactura: String = "",
    val fechaEmisionPapel: String = "",
    val condicionPago: String = "Contado",
    val fechaVencimientoPago: String = "",
    val montoFactura: Double = 0.0,
    val montoPagado: Double = 0.0,
    val items: List<ItemRecepcionEntrega> = emptyList(),
    val notas: String = "",
    val cierreConAjuste: Boolean = false,
    val tipo: String = "RECEPCION",
    val motivo: String = "",
    val conDevolucion: Boolean = false,
    val unidadesDevueltas: Int = 0
) {
    /**
     * Un acta de ANULACIÓN* no es entrega física, aunque diga ANULACION_SIN_DEVOLUCION.
     * Se reconoce por el prefijo, no por igualdad exacta: el que escribe el acta ya
     * puso el tipo; aquí solo se interpreta bien.
     */
    val esAnulacion: Boolean get() = tipo.trim().startsWith("ANULACION", ignoreCase = true)
    /** Solo una recepción de mercadería cuenta como entrega física del pedido. */
    val esEntregaFisica: Boolean get() = !esAnulacion
}

/**
 * Orden de pedido de compra persistida en Firestore.
 */
data class PedidoCompra(
    val id: String = "",
    val numeroOrden: String = "",
    val farmaciaId: String = "",
    val sucursalId: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val proveedorRuc: String = "",
    val proveedorTelefono: String = "",
    val items: List<ItemPedidoCompra> = emptyList(),
    val recepciones: List<RecepcionEntrega> = emptyList(),
    val totalProductos: Int = 0,
    val totalUnidades: Int = 0,
    val totalInversion: Double = 0.0,
    val montoFacturadoReal: Double = 0.0,
    val estado: String = "ENVIADO", // "ENVIADO", "ENTREGA_PARCIAL", "RECIBIDO", "COMPLETADA_AJUSTE", "CANCELADO"
    val fechaEmision: String = "",
    val fechaEmisionMs: Long = 0L,
    val fechaRecepcion: String = "",
    val notas: String = "",
    val usuarioEmisor: String = "",
    val bitacora: List<EntradaBitacoraPedido> = emptyList(),
    val ticketsConsolidacion: List<String> = emptyList()
) {
    val recepcionesFisicas: List<RecepcionEntrega> get() = recepciones.filter { it.esEntregaFisica }
    val totalEntregasFisicas: Int get() = recepciones.count { it.esEntregaFisica }
    val totalUnidadesRecibidas: Int get() = items.sumOf { it.cantidadRecibida }
    val totalUnidadesPendientes: Int get() = items.sumOf { it.saldoPendiente }
    val estaCompletamenteRecibido: Boolean get() = items.isNotEmpty() && items.all { it.cantidadRecibida >= it.cantidad }
}

/**
 * Vista de un lote existente en inventario para recepción guiada.
 */
data class LoteExistenteVista(
    val productoId: String,
    val productoNombre: String,
    val numero: String,
    val cantidad: Double,
    val vencimiento: String
)

/**
 * Aporte de una persona a un producto del carrito colaborativo de reposición.
 */
data class AporteCarrito(
    val cantidad: Int = 0,
    val actualizadoMs: Long = 0L
)

/**
 * Foto viva del carrito compartido: totales + quién aportó cada producto.
 */
data class CarritoReposicionSnapshot(
    val totales: Map<String, Map<String, Int>> = emptyMap(),
    val contribuidores: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap()
)

/**
 * Desenlace honesto de descartar un producto de un pedido enviado.
 */
enum class ResultadoDescarteProducto {
    LINEA_RETIRADA,
    FALTANTE_DESCARTADO,
    ORDEN_CANCELADA
}

/**
 * Línea de factura leída en vivo para anulación con retorno de stock / dinero.
 */
data class LineaAnulacionVista(
    val productoId: String = "",
    val productoNombre: String = "",
    val loteNumero: String = "",
    val vencimiento: String = "",
    val entro: Double = 0.0,
    val hoy: Double = 0.0,
    val devuelve: Double = 0.0,
    val noVuelve: Double = 0.0,
    val loteExiste: Boolean = true,
    val productoExiste: Boolean = true
)

/**
 * Ítem de producto y cantidad en el carrito local de reposición.
 */
data class ItemPedidoCarrito(
    val producto: PharmProduct,
    val cantidad: Int,
    val subtotal: Double
)

/**
 * Resumen agregado del carrito para un proveedor.
 */
data class ResumenPedidoCarrito(
    val items: List<ItemPedidoCarrito>,
    val unidades: Int,
    val subtotal: Double
)

/**
 * Resumen de aporte por miembro del equipo en el pedido compartido.
 */
data class AporteEquipo(
    val nombre: String,
    val unidades: Int,
    val ultimoMs: Long
)

/**
 * Liquidación de saldo a favor contra una factura.
 */
data class SaldoAFavorLiquidacion(
    val disponible: Double,
    val aplicado: Double,
    val totalFactura: Double,
    val netoAPagar: Double
)

// ═════════════════════════════════════════════════════════════════════════════
// UNA SOLA VERDAD PARA MOVER EL SALDO DEL PEDIDO
// ═════════════════════════════════════════════════════════════════════════════

/**
 * Al devolver/anular, ¿cuántas unidades PAGADAS se restan del saldo del pedido?
 *
 * Regla de oro (el regalo no cierra ni reabre el pedido):
 * 1. primero se descuentan las de REGALO (nunca contaron para el pedido);
 * 2. solo si sobran unidades, se descuentan las PAGADAS.
 *
 * Trabaja en unidades de PEDIDO (presentación), nunca en unidades base de estante.
 * Los caminos que REABREN el saldo (anular factura, anular lote) pasan por aquí.
 * El descarte de línea no la usa: entierra el pendiente sin tocar lo pagado.
 */
fun pagadoDevueltoAlCerrar(
    pagadoLinea: Int,
    regaloLinea: Int,
    unidadesQueSeDevuelven: Int
): Int {
    if (unidadesQueSeDevuelven <= 0) return 0
    if (pagadoLinea <= 0 && regaloLinea <= 0) return 0
    val regaloDevuelto = minOf(unidadesQueSeDevuelven, regaloLinea.coerceAtLeast(0))
    val restanParaPagado = unidadesQueSeDevuelven - regaloDevuelto
    return minOf(restanParaPagado, pagadoLinea.coerceAtLeast(0))
}

/**
 * Costo congelado de la línea tras devolver [pagadoDevuelto] unidades pagadas.
 * Se descuenta al precio medio de lo ya recibido; nunca deja el acumulado en negativo.
 */
fun totalCostoRecibidoTrasDevolucion(
    totalCostoRecibidoPrevio: Double,
    cantidadRecibidaPrevia: Int,
    pagadoDevuelto: Int
): Double {
    if (pagadoDevuelto <= 0 || cantidadRecibidaPrevia <= 0 || totalCostoRecibidoPrevio <= 0.0) {
        return totalCostoRecibidoPrevio.coerceAtLeast(0.0)
    }
    val precioMedio = totalCostoRecibidoPrevio / cantidadRecibidaPrevia
    val descuento = minOf(pagadoDevuelto, cantidadRecibidaPrevia) * precioMedio
    return (totalCostoRecibidoPrevio - descuento).coerceAtLeast(0.0)
}

/**
 * ¿Este estado es un SELLO FINAL?
 * Los terminales (RECIBIDO, COMPLETADA_AJUSTE, CANCELADO) no se reescriben jamás:
 * la historia del pedido es lo que pasó, no lo que conviene después de una devolución.
 */
fun esEstadoTerminalPedido(estado: String): Boolean {
    val e = estado.trim().uppercase()
    return e == "RECIBIDO" || e == "COMPLETADA_AJUSTE" || e == "CANCELADO"
}

/**
 * Estado del pedido tras una DEVOLUCIÓN (anulación con retorno de stock).
 *
 * MODELO PROFESIONAL — la historia no se reescribe:
 * - Si el pedido ya estaba TERMINAL (RECIBIDO / CERRADO CON AJUSTE / CANCELADO),
 *   el estado NO cambia. La devolución se registra como acta aparte y el pedido
 *   se queda sellado en el Historial. Para reponer mercadería: pedido nuevo.
 * - Si el pedido sigue ABIERTO (ENVIADO / ENTREGA_PARCIAL), la devolución hace
 *   que SIGA FALTANDO más y el estado se mueve solo entre los estados abiertos
 *   (o a RECIBIDO si con lo que queda ya está completo), pasando por la máquina.
 */
fun estadoTrasDevolucion(
    estadoActual: String,
    items: List<ItemPedidoCompra>
): String {
    if (esEstadoTerminalPedido(estadoActual)) return estadoActual.trim().uppercase()
    val todasCompletas = items.isNotEmpty() && items.all { it.cantidadRecibida >= it.cantidad }
    val hayRecibido = items.any { it.cantidadRecibida > 0 }
    val candidato = when {
        todasCompletas -> "RECIBIDO"
        hayRecibido -> "ENTREGA_PARCIAL"
        else -> "ENVIADO"
    }
    // Solo transiciones legales desde el estado actual abierto.
    return if (puedeTransicionarPedido(estadoActual, candidato)) candidato else estadoActual.trim().uppercase()
}

/**
 * Misma regla que MaquinaEstadosPedido.puedeTransicionar, expuesta desde el modelo
 * para que la devolución no se salte la máquina de estados.
 */
fun puedeTransicionarPedido(actual: String, nuevo: String): Boolean {
    val a = actual.trim().uppercase()
    val n = nuevo.trim().uppercase()
    if (esEstadoTerminalPedido(a)) return false
    if (a == n) return a == "ENTREGA_PARCIAL"
    return when (a) {
        "BORRADOR" -> n == "ENVIADO" || n == "CANCELADO"
        "ENVIADO" -> n == "ENTREGA_PARCIAL" || n == "RECIBIDO" || n == "COMPLETADA_AJUSTE" || n == "CANCELADO"
        // De ENTREGA_PARCIAL se puede volver a ENVIADO: si se devuelve TODO lo
        // recibido, el pedido vuelve a estar en camino esperando las 10.
        "ENTREGA_PARCIAL" -> n == "ENVIADO" || n == "RECIBIDO" || n == "COMPLETADA_AJUSTE" || n == "ENTREGA_PARCIAL"
        else -> false
    }
}

/**
 * ¿Se puede pulsar REALIZAR PEDIDO / SUMAR A ORDEN?
 * Una sola verdad para la UI y el test (antes el test copiaba la fórmula).
 */
fun puedeEnviarPedido(
    tieneItems: Boolean,
    enviandoPedido: Boolean,
    tieneTrabajoPendiente: Boolean
): Boolean = tieneItems && !enviandoPedido && !tieneTrabajoPendiente

/**
 * ¿Esta respuesta llegó tarde, de una sede que ya no es la actual?
 * Si es tardía, se descarta y NO se pinta en pantalla (R1: cero mezcla de sedes).
 */
fun esRespuestaTardiaDeSede(generacionCapturada: Int, generacionActual: Int): Boolean =
    generacionCapturada != generacionActual

/**
 * Congela el costo de lo que entra hoy como PAGADO sobre la línea.
 * El regalo no se cobra ni se acumula aquí.
 */
fun totalCostoRecibidoTrasIngreso(
    totalCostoRecibidoPrevio: Double,
    unidadesPagadasHoy: Int,
    precioCompraLinea: Double
): Double {
    if (unidadesPagadasHoy <= 0) return totalCostoRecibidoPrevio.coerceAtLeast(0.0)
    return (totalCostoRecibidoPrevio + unidadesPagadasHoy * precioCompraLinea).coerceAtLeast(0.0)
}
