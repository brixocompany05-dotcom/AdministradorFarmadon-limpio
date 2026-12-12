package com.app.administradorfarmadon.inventario.traslados.modelo

/**
 * Estados posibles de un traslado de mercadería entre sucursales.
 */
enum class EstadoTraslado {
    EN_TRANSITO,
    RECIBIDO,
    ANULADO;

    companion object {
        fun desdeTexto(valor: String?): EstadoTraslado = when (valor?.trim()?.uppercase()) {
            "RECIBIDO" -> RECIBIDO
            "ANULADO" -> ANULADO
            else -> EN_TRANSITO
        }
    }
}

/**
 * Línea individual de un traslado entre sedes, ligada a un lote específico.
 *
 * @property productoIdOrigen Id del producto en la sede origen.
 * @property productoMaestroId Id maestro compartido entre sedes (si existe).
 * @property nombreProducto Nombre visible del producto.
 * @property codigo Código de barras o interno del producto.
 * @property empaque Unidad de empaque (Caja, Frasco, Blíster...).
 * @property loteNumero Número de lote enviado.
 * @property fechaVencimiento Fecha de vencimiento del lote (dd/MM/yyyy o vacía).
 * @property cantidad Cantidad trasladada en unidades de empaque.
 * @property costoUnitario Costo unitario de compra del lote para conservar valorización.
 */
data class ItemTraslado(
    val productoIdOrigen: String = "",
    val productoMaestroId: String = "",
    val nombreProducto: String = "",
    val codigo: String = "",
    val empaque: String = "",
    val loteNumero: String = "",
    val fechaVencimiento: String = "",
    val cantidad: Double = 0.0,
    val costoUnitario: Double = 0.0
)

/**
 * Documento Padre de un traslado de mercadería entre sucursales de la misma farmacia.
 */
data class TrasladoSucursal(
    val id: String = "",
    val farmaciaId: String = "",
    val sucursalOrigenId: String = "",
    val sucursalOrigenNombre: String = "",
    val sucursalDestinoId: String = "",
    val sucursalDestinoNombre: String = "",
    val estado: EstadoTraslado = EstadoTraslado.EN_TRANSITO,
    val nota: String = "",
    val items: List<ItemTraslado> = emptyList(),
    val creadoPor: String = "",
    val creadoEnMs: Long = 0L,
    val recibidoPor: String = "",
    val notaRecepcion: String = "",
    val recibidoEnMs: Long = 0L
)
