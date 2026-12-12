package com.app.administradorfarmadon.compartido.escaneo

import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

/**
 * Motivos que puede dar un escaneo de código de barras en el mostrador.
 *
 * Son los cuatro hechos posibles y ninguno más: el cajero siempre sabe qué
 * pasó con el código que acaba de disparar.
 */
enum class MotivoEscaneoPos {
    /** El producto existe y tiene stock vendible: entró al carrito. */
    AGREGADO,

    /** El producto existe pero no queda stock vendible en esta sede. */
    SIN_STOCK,

    /** El producto existe pero su único stock está vencido. */
    LOTE_VENCIDO,

    /** Ningún producto de la sede tiene ese código. */
    NO_ENCONTRADO
}

/**
 * Veredicto de un escaneo en el mostrador.
 *
 * @param motivo Hecho comprobado, nunca un texto de error genérico.
 * @param codigo Código escaneado tal como llegó de la pistola.
 * @param nombreProducto Nombre del producto cuando se pudo resolver.
 * @param presentacionId Presentación resuelta del producto escaneado.
 */
data class ResultadoEscaneoPos(
    val motivo: MotivoEscaneoPos,
    val codigo: String,
    val nombreProducto: String = "",
    val presentacionId: String = ""
)

/**
 * Regla pura de la carga directa por escaneo en el Punto de Venta.
 *
 * No lee Firebase ni Compose: recibe los hechos ya comprobados y devuelve el
 * veredicto. Así la pantalla y las pruebas usan exactamente la misma regla, y
 * el cajero nunca ve un "no se pudo procesar" genérico.
 */
object ReglaEscaneoPos {

    /**
     * Decide qué pasa con un código escaneado.
     *
     * @param codigo Código escaneado (solo informativo en el veredicto).
     * @param encontrado Si el código pertenece a un producto de la sede.
     * @param nombreProducto Nombre del producto, para el aviso.
     * @param presentacionId Presentación resuelta del producto.
     * @param stockVendible Unidades vendibles (FEFO, lotes vigentes) de esa presentación.
     * @param hayLotesVencidos Si el producto tiene existencias pero todas vencidas.
     */
    fun decidir(
        codigo: String,
        encontrado: Boolean,
        nombreProducto: String = "",
        presentacionId: String = "",
        stockVendible: Int = 0,
        hayLotesVencidos: Boolean = false
    ): ResultadoEscaneoPos {
        if (!encontrado) {
            return ResultadoEscaneoPos(
                motivo = MotivoEscaneoPos.NO_ENCONTRADO,
                codigo = codigo
            )
        }
        if (stockVendible > 0) {
            return ResultadoEscaneoPos(
                motivo = MotivoEscaneoPos.AGREGADO,
                codigo = codigo,
                nombreProducto = nombreProducto,
                presentacionId = presentacionId
            )
        }
        return ResultadoEscaneoPos(
            motivo = if (hayLotesVencidos) MotivoEscaneoPos.LOTE_VENCIDO else MotivoEscaneoPos.SIN_STOCK,
            codigo = codigo,
            nombreProducto = nombreProducto,
            presentacionId = presentacionId
        )
    }

    /**
     * Motivo visible para la persona: corto, exacto y sin tecnicismos.
     *
     * El cajero debe leer en una línea qué pasó con el código que disparó.
     */
    fun motivoVisible(motivo: MotivoEscaneoPos): String = when (motivo) {
        MotivoEscaneoPos.AGREGADO -> "Agregado al carrito"
        MotivoEscaneoPos.SIN_STOCK -> "Sin stock disponible"
        MotivoEscaneoPos.LOTE_VENCIDO -> "Lote vencido"
        MotivoEscaneoPos.NO_ENCONTRADO -> "Este código no existe en esta sede"
    }

    /**
     * ¿El producto tiene existencias en el estante pero todas están vencidas?
     *
     * Distingue "no hay nada" de "lo que hay no se puede vender": el cajero
     * necesita saber cuál de los dos es para recibir el motivo exacto.
     */
    fun tieneLotesVencidos(producto: MoldeProductos): Boolean =
        producto.lotes.values.any { lote ->
            lote.cantidad > 0.0 && !VendibilidadLote.estaVigente(lote)
        }
}
