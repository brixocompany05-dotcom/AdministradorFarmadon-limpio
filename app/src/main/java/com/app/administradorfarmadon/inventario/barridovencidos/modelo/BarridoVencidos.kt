package com.app.administradorfarmadon.inventario.barridovencidos.modelo

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import java.util.UUID

/** Qué se hace con las cajas vencidas seleccionadas. */
enum class DestinoBarrido {
    /** Sale al proveedor con guía; queda reclamo pendiente según compensación. */
    DEVOLVER_PROVEEDOR,

    /** Sale de inventario como pérdida por vencimiento (merma con costo). */
    DAR_DE_BAJA,

    /** Se congela: pasa de disponible a bloqueado y queda pendiente de resolver. */
    CUARENTENA,

    /** No se ejecuta en masa: se abre el lote en su ficha como hoy. */
    UNO_POR_UNO
}

/** Estado de aplicación de una línea tras confirmar. */
enum class EstadoLineaBarrido { PENDIENTE, APLICADA, ERROR }

/**
 * Un lote vencido con existencia, listo para resolver en el barrido.
 *
 * El barrido no inventa stock: cada línea conserva el [LoteProducto] vivo
 * para pasarle la misma cantidad a las puertas canónicas actuales
 * (salida por ajuste, devolución al proveedor, cambio de bloqueo).
 */
data class LineaBarridoVencido(
    val idUnica: String,
    val productoId: String,
    val productoNombre: String,
    val empaque: String = "",
    val loteNumero: String,
    val vencimiento: String,
    val cantidadDisponible: Double,
    val cantidadBloqueada: Double,
    val costoUnitario: Double,
    val proveedorNombre: String = "",
    val proveedorId: String = "",
    val nroFactura: String = "",
    val condicionPago: String = "",
    val fechaVencimientoPago: String = "",
    val esMuestra: Boolean = false,
    val lote: LoteProducto,
    val seleccionada: Boolean = false,
    val estado: EstadoLineaBarrido = EstadoLineaBarrido.PENDIENTE,
    val destinoAplicado: DestinoBarrido? = null,
    val errorLinea: String? = null,
    // Un ticket por línea y destino: reintentar el mismo destino reusa el
    // mismo id (la puerta responde YaAplicada); cambiar de destino usa el suyo.
    val operacionBaja: String = UUID.randomUUID().toString(),
    val operacionDevolucion: String = UUID.randomUUID().toString(),
    val operacionCuarentena: String = UUID.randomUUID().toString()
) {
    val cantidadTotal: Double get() = cantidadDisponible + cantidadBloqueada
    val valorTotal: Double get() = costoUnitario * cantidadTotal
    val proveedorEtiqueta: String
        get() = proveedorNombre.trim().ifBlank { "Sin proveedor" }
}

/** Grupo de lotes por proveedor en la ficha, para filtrar y seleccionar en bloque. */
data class GrupoBarrido(
    val proveedor: String,
    val cantidadLotes: Int,
    val valorTotal: Double
)
