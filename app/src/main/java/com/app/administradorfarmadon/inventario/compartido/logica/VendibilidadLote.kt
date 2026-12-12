package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto

/**
 * Regla única de "este lote se puede vender en mostrador".
 *
 * Vive en un solo lugar porque la usan tres caminos que deben decir lo mismo:
 * la caja (POS), la ficha del producto y el permiso para fijar un lote
 * prioritario. Cuando cada camino decidía por su cuenta, la ficha podía
 * anunciar como "sale primero" un lote que la caja rechazaba por ser muestra.
 *
 * Un lote es vendible cuando cumple las cuatro condiciones físicas y de negocio:
 * 1. tiene existencia (`cantidad` mayor que polvo de inventario);
 * 2. está vigente o por vencer (nunca vencido ni con fecha ilegible);
 * 3. no es muestra ni donación (`noValorizado`);
 * 4. tiene costo real o el producto tiene un costo de compra de referencia.
 */
object VendibilidadLote {

    /** Cantidad mínima con significado físico; por debajo es polvo de redondeo. */
    private const val CANTIDAD_MINIMA = 0.001

    /** Motivo visible cuando el lote es una muestra o donación sin valorizar. */
    const val MOTIVO_MUESTRA = "Muestra · no se vende"

    /** Motivo visible cuando el lote no tiene costo y el producto tampoco uno de referencia. */
    const val MOTIVO_SIN_COSTO = "Sin costo · no se vende"

    /** Motivo visible cuando el lote fue retirado por el laboratorio o la autoridad. */
    const val MOTIVO_RETIRADO = "Retirado por laboratorio"

    /**
     * Indica si el lote sigue dentro de su vida útil vendible.
     *
     * @param lote Lote físico con su fecha de vencimiento.
     * @param diasAlerta Ventana de aviso configurada en la ficha del producto.
     * @return true si está vigente o por vencer.
     */
    fun estaVigente(
        lote: LoteProducto,
        diasAlerta: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO
    ): Boolean {
        val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, diasAlerta)
        return estado == EstadoVencimientoLote.VIGENTE || estado == EstadoVencimientoLote.POR_VENCER
    }

    /**
     * Decide si el lote puede descontarse en una venta.
     *
     * @param lote Lote físico evaluado.
     * @param precioCompraReferencia Costo de compra del producto, usado cuando el
     *   lote no trae costo propio (contrato: la venta hereda ese costo).
     * @param diasAlerta Ventana de aviso configurada en la ficha del producto.
     * @return true solo si el lote se puede vender.
     */
    fun esVendible(
        lote: LoteProducto,
        precioCompraReferencia: Double = 0.0,
        diasAlerta: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO
    ): Boolean {
        if (lote.retiroLoteActivo) return false
        if (lote.cantidad <= CANTIDAD_MINIMA) return false
        if (!estaVigente(lote, diasAlerta)) return false
        if (lote.noValorizado) return false
        if (lote.origen.equals("SOBRANTE", ignoreCase = true)) return true
        return CostoRealLote.costoUnitario(lote) > 0.0 || precioCompraReferencia > 0.0
    }

    /**
     * Explica en palabras cortas por qué el lote no se vende.
     *
     * La ficha y el inspector muestran este motivo en lugar de prometer una
     * salida que la caja no va a ejecutar.
     *
     * @param lote Lote físico evaluado.
     * @param precioCompraReferencia Costo de compra del producto.
     * @return Motivo legible, o null cuando el lote sí se vende.
     */
    fun motivoNoVendible(
        lote: LoteProducto,
        precioCompraReferencia: Double = 0.0
    ): String? {
        if (esVendible(lote, precioCompraReferencia)) return null
        if (lote.retiroLoteActivo) return MOTIVO_RETIRADO
        if (lote.cantidad <= CANTIDAD_MINIMA) {
            return if (lote.cantidadBloqueada > CANTIDAD_MINIMA) "En cuarentena" else "Sin stock"
        }
        if (!estaVigente(lote)) return "Vencido"
        if (lote.noValorizado) return MOTIVO_MUESTRA
        return MOTIVO_SIN_COSTO
    }
}
