package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Una sede afectada por un retiro de lote.
 *
 * @param sedeId Sede que tiene una ficha del lote.
 * @param sedeNombre Nombre visible de la sede.
 * @param productoId Ficha hija de esa sede.
 * @param cantidad Unidades físicas del lote en esa sede al momento del retiro.
 */
data class RetiroLoteSede(
    val sedeId: String = "",
    val sedeNombre: String = "",
    val productoId: String = "",
    val cantidad: Double = 0.0
)

/**
 * Retiro de lote compartido por toda la farmacia (R25).
 *
 * Es el Padre: una sola verdad por producto maestro + lote + vencimiento.
 * Las fichas locales de cada sede son las Hijas: llevan la marca
 * `retiroLoteActivo` para que la venta y la pantalla lo vean al instante.
 *
 * El stock no se borra: el lote queda bloqueado para venta, transferencia y
 * recepción, y puede devolverse al proveedor. La liberación no borra el
 * historial: cambia el estado a LIBERADO y deja quién, cuándo y por qué.
 *
 * @param id Clave determinista del retiro (producto maestro + lote + vencimiento).
 * @param productoMaestroId Cédula que gobierna el producto.
 * @param productoNombre Nombre del producto al momento del retiro.
 * @param lote Número de lote visible.
 * @param vencimiento Vencimiento visible del lote.
 * @param estado ACTIVO o LIBERADO.
 * @param motivo Motivo humano del retiro.
 * @param fuente Quién lo ordenó: laboratorio, DIGEMID, proveedor o calidad interna.
 * @param creadoPor Nombre de quien marcó el retiro.
 * @param creadoPorEmail Correo de quien marcó el retiro.
 * @param creadoEnMs Momento real del retiro (reloj del servidor).
 * @param sedeOrigenId Sede desde la que se marcó.
 * @param sedeOrigenNombre Nombre de esa sede.
 * @param liberadoPor Nombre de quien lo liberó.
 * @param liberadoEnMs Momento de la liberación.
 * @param motivoLiberacion Motivo humano de la liberación.
 * @param sedes Sedes que tenían el lote al momento del retiro.
 */
data class RetiroLote(
    val id: String = "",
    val productoMaestroId: String = "",
    val productoNombre: String = "",
    val lote: String = "",
    val vencimiento: String = "",
    val estado: String = ESTADO_ACTIVO,
    val motivo: String = "",
    val fuente: String = "",
    val creadoPor: String = "",
    val creadoPorEmail: String = "",
    val creadoEnMs: Long = 0L,
    val sedeOrigenId: String = "",
    val sedeOrigenNombre: String = "",
    val liberadoPor: String = "",
    val liberadoEnMs: Long = 0L,
    val motivoLiberacion: String = "",
    val sedes: List<RetiroLoteSede> = emptyList()
) {
    /** Verdadero mientras el retiro bloquea el lote. */
    val activo: Boolean get() = estado == ESTADO_ACTIVO

    companion object {
        const val ESTADO_ACTIVO = "ACTIVO"
        const val ESTADO_LIBERADO = "LIBERADO"
    }
}

/**
 * Una venta ya realizada que entregó unidades de este lote a un cliente.
 *
 * @param nombre Cliente de la venta (puede ser Consumidor Final).
 * @param documento Documento del comprobante, si es nominativo.
 * @param comprobante Número visible (B001-000042).
 * @param cantidadFisica Unidades físicas de este lote en esa venta.
 * @param sedeNombre Sede que vendió.
 */
data class ClienteAfectadoLote(
    val nombre: String = "",
    val documento: String = "",
    val comprobante: String = "",
    val fechaMs: Long = 0L,
    val cantidadFisica: Double = 0.0,
    val sedeNombre: String = ""
)

/**
 * Vista previa del impacto de un retiro antes de confirmarlo.
 *
 * @param productoMaestroId Cédula que gobierna el producto.
 * @param productoNombre Nombre visible del producto.
 * @param lote Lote seleccionado.
 * @param vencimiento Vencimiento seleccionado.
 * @param sedes Sedes que hoy tienen una ficha de ese lote.
 * @param retiroExistente Retiro activo si el lote ya estaba retirado.
 */
data class PreviewRetiroLote(
    val productoMaestroId: String = "",
    val productoNombre: String = "",
    val lote: String = "",
    val vencimiento: String = "",
    val sedes: List<RetiroLoteSede> = emptyList(),
    val retiroExistente: RetiroLote? = null,
    /** Clientes que ya recibieron este lote (una fila por comprobante). */
    val clientesAfectados: List<ClienteAfectadoLote> = emptyList(),
    /** Ventas efectivamente revisadas al buscar afectados (honestidad del barrido). */
    val ventasRevisadas: Int = 0,
    /** Falso si el historial de ventas no se pudo leer: no es "cero clientes". */
    val clientesAfectadosLegible: Boolean = true,
    /** Verdadero mientras se consulta en segundo plano el historial de ventas. */
    val clientesAfectadosCargando: Boolean = false
) {
    /** Verdadero cuando el lote ya está retirado y no se puede volver a marcar. */
    val yaRetirado: Boolean get() = retiroExistente?.activo == true
}
