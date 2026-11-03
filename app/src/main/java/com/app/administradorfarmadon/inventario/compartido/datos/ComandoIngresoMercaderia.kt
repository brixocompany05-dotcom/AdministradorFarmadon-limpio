package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle

/**
 * Pedido completo de un ingreso: los 26 parámetros de la puerta en un solo
 * objeto para que las fases no arrastren listas interminables de argumentos.
 */
internal data class ComandoIngresoMercaderia(
    val pedidoId: String? = null,
    val numeroFactura: String = "",
    val condicionPago: String = "Contado",
    val fechaVencimientoPago: String = "",
    val fechaEmisionPapel: String = "",
    val montoFactura: Double = 0.0,
    val montoPagadoEnRecepcion: Double = 0.0,
    val metodoPago: String = "",
    val pagosRecepcion: List<PagoDetalle> = emptyList(),
    val saldoAFavorUsado: Double = 0.0,
    val items: List<ItemRecepcionEntrega> = emptyList(),
    val cerrarConAjuste: Boolean = false,
    val usuarioEmail: String = "",
    val usuarioNombre: String = "",
    val terminalIdParam: String? = null,
    val idempotenciaId: String = "",
    val notasActa: String = "",
    val causaDiferencia: String = "",
    val detalleDiferencia: String = "",
    val faltantesDescartados: List<String> = emptyList(),
    val versionPedidoAlAbrir: Long? = null,
    val farmaciaIdParam: String? = null,
    val sucursalIdParam: String? = null,
    val huella: String = ""
)