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
    /** Id estable de la presentación elegida (vacío en órdenes antiguas). */
    val presentacionId: String = "",
    /** Contenido de UNA unidad de [presentacion], en [unidadContenido]. */
    val factorContenido: Double = 0.0,
    /** Unidad del contenido: "Tableta", "ml", "g"... */
    val unidadContenido: String = "",
    /** Foto de todas las presentaciones al momento de pedir: nombre → contenido. */
    val contenidoPresentaciones: Map<String, Double> = emptyMap(),
    val categoria: String = "",
    val codigo: String = "",
    val precioCompra: Double = 0.0,
    val cantidad: Int = 0,
    val cantidadRecibida: Int = 0,
    /** Costo congelado de las unidades pagadas ya recibidas. Nunca se reescribe al consolidar. */
    val totalCostoRecibido: Double = 0.0,
    /** Unidades regaladas (bonificación) ya recibidas. No se pagó por ellas. */
    val cantidadRegalada: Int = 0
) {
    /** Lo pendiente de recibir (pagado). El regalo no reduce esta cantidad. */
    val cantidadPendiente: Int get() = (cantidad - cantidadRecibida).coerceAtLeast(0)
    /** Unidades pagadas recibidas = total recibido - regaladas. */
    val cantidadPagadaRecibida: Int get() = (cantidadRecibida - cantidadRegalada).coerceAtLeast(0)
    /** Costo de lo aún no recibido, al precio actual de la línea. */
    val totalCostoPendiente: Double get() = cantidadPendiente * precioCompra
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
 * Si la factura se anuló y el facturado vigente quedó en 0, no se inventa el
 * costo original como saldo: se muestra 0 como Anulado y la inversión histórica
 * se lee aparte en la UI.
 */
fun dineroRealDelPedido(pedido: PedidoCompra): DineroPedido {
    val tieneAnulacion = pedido.recepciones.any { it.esAnulacion }
    if (pedido.estado.equals("CANCELADO", ignoreCase = true))
        return DineroPedido(costado = 0.0, etiqueta = "No se compró nada")
    if (pedido.montoFacturadoReal > 0.0)
        return DineroPedido(costado = pedido.montoFacturadoReal, etiqueta = "Facturado")
    // Factura anulada y sin deuda vigente: no revivir el estimado como si fuera vigente.
    if (tieneAnulacion && pedido.recepcionesFisicas.isNotEmpty())
        return DineroPedido(costado = 0.0, etiqueta = "Anulado")
    if (pedido.estado.equals("COMPLETADA_AJUSTE", ignoreCase = true)) {
        val llegado = pedido.items.sumOf { it.costoDeLoRecibido }
        return DineroPedido(
            costado = if (llegado > 0.0) llegado else pedido.montoFacturadoReal,
            etiqueta = "Lo que llegó"
        )
    }
    return DineroPedido(costado = pedido.totalInversion, etiqueta = "Estimado")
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
    val items: List<ItemPedidoCompra>,
    val sumarAOrdenExistente: Boolean = false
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
 * Entrada en el historial físico de devoluciones al proveedor vinculadas a un pedido de compra (R25).
 */
data class EntradaDevolucionPedido(
    val id: String = "",
    val tipo: String = "DEVOLUCION_FISICA",
    val productoId: String = "",
    val productoNombre: String = "",
    val loteNumero: String = "",
    val cantidadDevuelta: Double = 0.0,
    val guiaRetiro: String = "",
    val motivo: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val usuarioEmail: String = ""
)

/**
 * Ítem recibido en una entrega contra una orden de compra.
 */
data class ItemRecepcionEntrega(
    val productoId: String = "",
    val productoNombre: String = "",
    val presentacion: String = "Und",
    /** Id de la presentación recibida; vacío en recepciones antiguas. */
    val presentacionId: String = "",
    /** Presentación con la que se PIDIÓ, para dejar visible el cambio en el acta. */
    val presentacionPedida: String = "",
    /** Contenido de una unidad de la presentación pedida, en [unidadContenido]. */
    val factorPedido: Double = 0.0,
    /** true cuando el proveedor trajo una presentación distinta a la pedida. */
    val presentacionCambiada: Boolean = false,
    /** Unidades de la presentación PEDIDA que cubre lo recibido; 0 si no cubre una completa. */
    val cantidadPedidoEquivalente: Int = 0,
    val loteNumero: String = "",
    val vencimiento: String = "",
    /** Código de barras capturado con la pistola y amarrado a este ítem y su lote. */
    val codigoBarras: String = "",
    val cantidadComprada: Int = 0,
    val bonificacionGratis: Int = 0,
    /** Unidades físicas del estante (puede ser fracción: 2 blísters de una caja ×100 = 0.2). */
    val cantidadTotal: Double = 0.0,
    val costoUnitarioReal: Double = 0.0,
    val costoTotalReal: Double = 0.0,
    val esAdicional: Boolean = false,
    /** Contenido de una unidad de [presentacion] en [unidadContenido]. */
    val factorContenido: Double = 1.0,
    /** Unidad del contenido: "Tableta", "ml", "g"... */
    val unidadContenido: String = "",
    /** Contenido de cada presentación adicional, en [unidadContenido]. */
    val contenidoPresentaciones: Map<String, Double> = emptyMap()
)

/**
 * Causa obligatoria cuando lo recibido no cuadra con el papel del proveedor.
 * Dos opciones reales (no texto libre): cada una pide una acción opuesta.
 * - COSTO_MAL_CAPTURADO: el stock está bien, el precio está mal. La deuda puede
 *   estar inflada: corregir (nota de crédito según regla fiscal del país).
 * - PROVEEDOR_ENTREGO_DE_MAS: el papel está bien. La deuda está bien: conciliar
 *   comercialmente con el proveedor.
 */
object CausaDiferenciaPapel {
    const val COSTO_MAL_CAPTURADO = "COSTO_MAL_CAPTURADO"
    const val PROVEEDOR_ENTREGO_DE_MAS = "PROVEEDOR_ENTREGO_DE_MAS"

    val OPCIONES = listOf(
        COSTO_MAL_CAPTURADO to "Costo mal capturado (el stock está bien, el precio está mal)",
        PROVEEDOR_ENTREGO_DE_MAS to "Proveedor entregó de más (el papel y deuda están bien)"
    )

    fun esValida(valor: String): Boolean =
        valor == COSTO_MAL_CAPTURADO || valor == PROVEEDOR_ENTREGO_DE_MAS

    fun etiqueta(valor: String): String = when (valor) {
        COSTO_MAL_CAPTURADO -> "Costo mal capturado"
        PROVEEDOR_ENTREGO_DE_MAS -> "Proveedor entregó de más"
        else -> ""
    }
}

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
    /** Id del documento en compras_facturas que cubrió esta recepción S/C. Vacío = pendiente. Una sola vez. */
    val facturaId: String = "",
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
    val unidadesDevueltas: Int = 0,
    val unidadesYaVendidas: Int = 0,
    // ── Diferencia papel vs recibido (dato estructurado, no texto perdido) ──
    // papelMonto: lo que dice el comprobante. 0/ausente = sin total (la deuda
    // crece con lo recibido). recibidoAcumulado: lo ya recibido + lo de hoy.
    // diferenciaPapel: papel − recibido (≠0 = descuadre confirmado con causa).
    val papelMonto: Double = 0.0,
    val recibidoAcumulado: Double = 0.0,
    val diferenciaPapel: Double = 0.0,
    val causaDiferencia: String = "",
    val detalleDiferencia: String = "",
    /**
     * El comprobante que amparaba esta recepción fue anulado y la mercadería sigue en
     * el estante: la recepción vuelve a estar pendiente del comprobante correcto.
     */
    val comprobanteAnulado: Boolean = false
) {
    /**
     * Un acta de ANULACIÓN* no es entrega física, aunque diga ANULACION_SIN_DEVOLUCION.
     * Se reconoce por el prefijo, no por igualdad exacta: el que escribe el acta ya
     * puso el tipo; aquí solo se interpreta bien.
     */
    val esAnulacion: Boolean get() = tipo.trim().startsWith("ANULACION", ignoreCase = true)
    /** Una devolución al proveedor TAMPOCO es entrega física: la mercadería sale, no entra. */
    val esDevolucion: Boolean get() = tipo.trim().startsWith("DEVOLUCION", ignoreCase = true)
    /** Una nota de crédito no es entrega física: reduce deuda o acredita mercadería devuelta/faltante. */
    val esNotaCredito: Boolean get() = tipo.trim().startsWith("NOTA_CREDITO", ignoreCase = true)
    /** Solo una recepción de mercadería cuenta como entrega física del pedido. */
    val esEntregaFisica: Boolean get() = !esAnulacion && !esDevolucion && !esNotaCredito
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
    val devoluciones: List<EntradaDevolucionPedido> = emptyList(),
    val ticketsConsolidacion: List<String> = emptyList(),
    val version: Long = 0L,
    val recepcionEditandoPor: String = "",
    val recepcionEditandoMs: Long = 0L
) {
    val recepcionesFisicas: List<RecepcionEntrega> get() = recepciones.filter { it.esEntregaFisica }
    val totalEntregasFisicas: Int get() = recepciones.count { it.esEntregaFisica }
    val totalUnidadesRecibidas: Int get() = items.sumOf { it.cantidadRecibida }
    val totalUnidadesPendientes: Int get() = items.sumOf { it.cantidadPendiente }
    val estaCompletamenteRecibido: Boolean get() = items.isNotEmpty() && items.all { it.cantidadRecibida >= it.cantidad }
    val tieneRecepcionSinFactura: Boolean
        get() {
            if (estado.equals("CANCELADO", ignoreCase = true) || estado.equals("ANULADO", ignoreCase = true)) return false
            return recepciones.any { r ->
                r.esEntregaFisica && (
                    r.comprobanteAnulado ||
                        ((r.numeroFactura.trim().uppercase() == "S/C" || r.numeroFactura.trim().uppercase().startsWith("S/C")) &&
                            r.facturaId.trim().isBlank())
                    )
            }
        }

    fun presenciaActiva(ahoraMs: Long, ttlMs: Long = 120_000L): Boolean =
        recepcionEditandoPor.isNotBlank() && esMarcaPresenciaValida(recepcionEditandoMs, ahoraMs, ttlMs)

    fun presenciaAjenaActiva(miIdentificador: String, ahoraMs: Long, ttlMs: Long = 120_000L): Boolean =
        presenciaActiva(ahoraMs, ttlMs) && !esMismaPresencia(recepcionEditandoPor, miIdentificador)
}

/**
 * Tolerancia máxima hacia el futuro (15 segundos) para absorber pequeñas discrepancias
 * de reloj o latencia de red entre dispositivos.
 */
const val MAX_DRIFT_FUTURO_PRESENCIA_MS = 15_000L

/**
 * Valida de forma unidireccional si una marca temporal de presencia sigue activa.
 *
 * Evita la vulnerabilidad de Math.abs que aceptaba diferencias negativas arbitrarias,
 * permitiendo que relojes adelantados bloquearan la orden durante minutos o crearan
 * reactivaciones fantasma en el futuro.
 *
 * Reglas de validez:
 * 1. [marcaMs] debe ser mayor a 0L.
 * 2. La marca no puede estar en el futuro más allá de [maxDriftFuturoMs] (máximo 15 s por latencia de red).
 * 3. La antigüedad de la marca no puede superar el [ttlMs] (120 s).
 */
fun esMarcaPresenciaValida(
    marcaMs: Long,
    ahoraMs: Long,
    ttlMs: Long = 120_000L,
    maxDriftFuturoMs: Long = MAX_DRIFT_FUTURO_PRESENCIA_MS
): Boolean {
    if (marcaMs <= 0L) return false
    val antiguedadMs = ahoraMs - marcaMs
    return antiguedadMs >= -maxDriftFuturoMs && antiguedadMs <= ttlMs
}

/**
 * Genera el identificador canónico para la presencia de recepción de compras.
 * Usado para distinguir de forma idéntica al usuario y su terminal actual frente a presencia ajena.
 * Si dos terminales usan la misma cuenta (mismo usuario/email), la terminal distingue la sesión física.
 */
fun identificadorPresenciaActual(
    nombre: String = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.nombreUsuario,
    email: String = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.email,
    terminalId: String = com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.posTerminalId
): String {
    val nom = nombre.trim().ifBlank { "Usuario" }
    val em = email.trim()
    val term = terminalId.trim()
    val base = if (em.isNotBlank()) "$nom ($em)" else nom
    return if (term.isNotBlank()) "$base [Terminal $term]" else base
}

/**
 * Comprueba si una marca de presencia en Firestore pertenece a la misma sesión/terminal o es ajena.
 * Maneja retrocompatibilidad con órdenes que tenían marcas sin etiqueta de terminal.
 */
fun esMismaPresencia(editandoPor: String, miIdentificador: String): Boolean {
    val ep = editandoPor.trim()
    val mi = miIdentificador.trim()
    if (ep.isBlank() || mi.isBlank()) return false
    if (ep.equals(mi, ignoreCase = true)) return true
    val epSinTerminal = ep.substringBefore(" [Terminal ").trim()
    val miSinTerminal = mi.substringBefore(" [Terminal ").trim()
    return epSinTerminal.isNotBlank() &&
            epSinTerminal.equals(miSinTerminal, ignoreCase = true) &&
            (!ep.contains(" [Terminal ", ignoreCase = true) || !mi.contains(" [Terminal ", ignoreCase = true))
}

/**
 * Extrae únicamente el nombre legible y humano del operador a partir del identificador técnico.
 * Elimina correos electrónicos entre paréntesis, corchetes de terminal y códigos técnicos
 * para que el personal de la farmacia vea una interfaz limpia, cálida y sin tecnicismos.
 */
fun extraerNombreOperadorHumano(identificador: String): String {
    val limpio = identificador.trim()
    if (limpio.isBlank()) return "Otro compañero"
    val sinTerminal = limpio.substringBefore(" [Terminal ").trim()
    if (sinTerminal.contains("(")) {
        val antesDeParentesis = sinTerminal.substringBefore("(").trim()
        if (antesDeParentesis.isNotBlank()) return antesDeParentesis
    }
    if (sinTerminal.contains("@")) {
        val usuario = sinTerminal.substringBefore("@").replace(".", " ").trim()
        if (usuario.isNotBlank()) return usuario
    }
    return sinTerminal.ifBlank { "Otro compañero" }
}

/**
 * Devuelve el texto humano y amigable para el aviso de presencia en la recepción.
 * Distingue de forma natural si es otra persona o si es la misma persona en otra tablet.
 */
fun describirAvisoPresenciaHumana(
    presenciaOcupadaPor: String,
    miIdentificador: String = identificadorPresenciaActual()
): String {
    val nombreOtro = extraerNombreOperadorHumano(presenciaOcupadaPor)
    val miNombre = extraerNombreOperadorHumano(miIdentificador)
    val esMismoOperador = nombreOtro.isNotBlank() && nombreOtro.equals(miNombre, ignoreCase = true)

    return if (esMismoOperador) {
        "Esta orden ya está abierta en tu otra tablet. Para evitar duplicar stock, continúa en esa tablet o ciérrala antes de recibir aquí."
    } else {
        "$nombreOtro está recibiendo esta orden ahora en otra tablet. Para evitar duplicar stock, espera a que termine o coordina con esa persona."
    }
}

/**
 * Devuelve el texto corto y humano para el chip o botón de la orden.
 */
fun describirChipPresenciaHumana(
    presenciaOcupadaPor: String,
    miIdentificador: String = identificadorPresenciaActual()
): String {
    val nombreOtro = extraerNombreOperadorHumano(presenciaOcupadaPor)
    val miNombre = extraerNombreOperadorHumano(miIdentificador)
    val esMismoOperador = nombreOtro.isNotBlank() && nombreOtro.equals(miNombre, ignoreCase = true)

    return if (esMismoOperador) {
        "Abierta en otra tablet"
    } else {
        "En recepción: $nombreOtro"
    }
}

/**
 * Resultado de intentar adquirir o renovar el turno de recepción en una orden.
 */
data class PresenciaResultado(
    val adquirida: Boolean,
    val ocupadaPor: String = ""
)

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
    val contribuidores: Map<String, Map<String, Map<String, AporteCarrito>>> = emptyMap(),
    val presentaciones: Map<String, Map<String, SeleccionPresentacionCarrito>> = emptyMap()
)

/**
 * Presentación elegida para una línea del carrito compartido.
 *
 * Es una decisión de COMPRA: dice en qué empaque se pide y cuánto contenido
 * trae. El stock y el lote siguen guardándose en la unidad física del estante;
 * esta selección solo explica el empaque de la línea y su equivalencia.
 *
 * @param presentacionId Id estable de la presentación (puede venir vacío en fichas antiguas).
 * @param nombre Nombre visible del empaque, ej. "Blíster".
 * @param factorContenido Contenido de una unidad de esta presentación (ej. 10 tabletas).
 * @param unidadContenido Unidad de ese contenido (ej. "Tableta").
 * @param contenidoPresentaciones Foto de todas las presentaciones al elegir.
 */
data class SeleccionPresentacionCarrito(
    val presentacionId: String = "",
    val nombre: String = "",
    val factorContenido: Double = 0.0,
    val unidadContenido: String = "",
    val contenidoPresentaciones: Map<String, Double> = emptyMap()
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
    /** Unidades físicamente presentes pero bloqueadas/retenidas. */
    val retenido: Double = 0.0,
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
 * Valida si un pedido de compra admite reabrir saldo o descontar facturado ante anulación.
 */
fun esEstadoPermitidoParaAnulacionConPedido(estadoPedido: String): Boolean {
    val limpio = estadoPedido.trim().uppercase()
    return limpio.isNotBlank() && !esEstadoTerminalPedido(limpio) && limpio in listOf("RECIBIDO", "ENTREGA_PARCIAL", "ENVIADO")
}

/**
 * La clave de agregación de un borrador de carrito es SIEMPRE el `proveedorId`.
 * No existe respaldo por nombre: el grupo especial "Sin Proveedor" conserva su
 * clave propia y los proveedores reales siempre viajan con ID.
 */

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
    tieneTrabajoPendiente: Boolean,
    proveedorValido: Boolean = true
): Boolean = tieneItems && !enviandoPedido && !tieneTrabajoPendiente && proveedorValido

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
