package com.app.administradorfarmadon.compartido.demanda.modelo

/** Origen de un registro de demanda perdida en el mostrador POS. */
enum class TipoDemandaPerdida {
    PRODUCTO_AGOTADO,
    NO_EN_CATALOGO
}

/** Estado del ciclo de atención en Compras → Reposición. */
enum class EstadoDemandaPerdida {
    PENDIENTE,
    ATENDIDA,
    DESCARTADA
}

/**
 * Solicitud no concretada en el mostrador POS por falta de stock o porque
 * el producto aún no existe en el catálogo de esta sede (R1, R7).
 */
data class DemandaPerdidaItem(
    val id: String = "",
    val claveNormalizada: String = "",
    val tipo: String = TipoDemandaPerdida.NO_EN_CATALOGO.name,
    val estado: String = EstadoDemandaPerdida.PENDIENTE.name,
    val productoId: String = "",
    val nombreVisible: String = "",
    val consultasCount: Int = 1,
    val ultimoUsuarioId: String = "",
    val ultimoUsuarioNombre: String = "",
    val ultimaOperationId: String = "",
    val creadoMs: Long = 0L,
    val ultimaConsultaMs: Long = 0L,
    val resueltoMs: Long = 0L,
    val resueltoPorNombre: String = "",
    val farmaciaId: String = "",
    val sucursalId: String = "",
    val version: Long = 1L
) {
    val esProductoAgotado: Boolean
        get() = tipo == TipoDemandaPerdida.PRODUCTO_AGOTADO.name && productoId.isNotBlank()

    val esPendiente: Boolean
        get() = estado == EstadoDemandaPerdida.PENDIENTE.name
}
