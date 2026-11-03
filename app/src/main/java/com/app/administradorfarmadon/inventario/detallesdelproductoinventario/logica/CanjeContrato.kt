package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.StockLotesContrato
import com.google.firebase.firestore.FieldValue

/**
 * Padre del canje con proveedor (R25).
 *
 * El canje toca cinco ramas (ficha, dos asientos, expediente y diario) y las
 * cinco nacen aquí desde los mismos valores: imposible que discrepen. Puro
 * JVM: se prueba con tests unitarios.
 */
object CanjeContrato {

    /** Paquete completo del canje, listo para escribir. */
    data class PaqueteCanje(
        val ficha: MutableMap<String, Any>,
        val kardexSalida: Map<String, Any>,
        val kardexEntrada: Map<String, Any>,
        val canje: Map<String, Any>,
        val journal: Map<String, Any>
    )

    /**
     * Arma el paquete completo del canje.
     *
     * @param lotes Mapa de lotes tal como debe quedar guardado.
     * @param movimientoSalidaId Identidad del asiento de salida.
     * @param movimientoEntradaId Identidad del asiento de entrada.
     * @param canjeId Identidad del expediente.
     * @param clienteId Farmacia.
     * @param sucursalId Sucursal.
     * @param productId Id del producto.
     * @param productoNombre Nombre del producto.
     * @param empaque Envase para los asientos.
     * @param loteOrigenNumero Lote que sale.
     * @param nuevoLoteNumero Lote que entra.
     * @param nuevoVencimiento Vencimiento del lote que entra.
     * @param cantidadCanjeada Cantidad canjeada.
     * @param costoUnitarioHistorico Costo heredado del lote origen.
     * @param proveedorNombre Proveedor del lote origen.
     * @param facturaOrigen Factura del lote origen.
     * @param guiaCanje Guía del canje.
     * @param motivo Motivo en palabras de farmacia.
     * @param usuarioEmail Quien opera.
     * @param usuarioNombre Nombre de quien opera.
     * @param operacionId Identidad idempotente (o vacío).
     * @param huella Huella de la operación.
     * @param fechaLegible Fecha en palabras.
     * @param ahoraMs Fecha en milisegundos.
     * @return Paquete listo para escribir.
     */
    @Suppress("LongParameterList")
    fun paqueteCanje(
        lotes: Map<*, *>,
        movimientoSalidaId: String,
        movimientoEntradaId: String,
        canjeId: String,
        clienteId: String,
        sucursalId: String,
        productId: String,
        productoNombre: String,
        empaque: String,
        loteOrigenNumero: String,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        cantidadCanjeada: Double,
        costoUnitarioHistorico: Double,
        proveedorNombre: String,
        facturaOrigen: String,
        guiaCanje: String,
        motivo: String,
        usuarioEmail: String,
        usuarioNombre: String,
        operacionId: String,
        huella: String,
        fechaLegible: String,
        ahoraMs: Long
    ): PaqueteCanje {
        val refGuia = guiaCanje.trim().uppercase()
        val loteNuevoNorm = nuevoLoteNumero.trim().uppercase()
        val costoTotal = cantidadCanjeada * costoUnitarioHistorico
        val kardexSalida = mapOf(
            "id" to movimientoSalidaId,
            "tipo" to "SALIDA_CANJE_PROVEEDOR",
            "productoId" to productId,
            "productoNombre" to productoNombre,
            "empaque" to empaque,
            "empaqueComercial" to empaque,
            "cantidadComercial" to -cantidadCanjeada,
            "cantidadTotal" to -cantidadCanjeada,
            "cantidad" to -cantidadCanjeada,
            "loteNumero" to loteOrigenNumero,
            "referenciaNumero" to refGuia,
            "costoTotal" to costoTotal,
            "proveedorNombre" to proveedorNombre,
            "facturaNumero" to facturaOrigen,
            "guiaCanje" to refGuia,
            "motivo" to motivo,
            "notas" to "Salida por canje con proveedor · $motivo",
            "usuarioEmail" to usuarioEmail,
            "usuarioNombre" to usuarioNombre,
            "fecha" to FieldValue.serverTimestamp(),
            "fechaMs" to ahoraMs
        )
        val kardexEntrada = mapOf(
            "id" to movimientoEntradaId,
            "tipo" to "ENTRADA_CANJE_PROVEEDOR",
            "productoId" to productId,
            "productoNombre" to productoNombre,
            "empaque" to empaque,
            "empaqueComercial" to empaque,
            "cantidadComercial" to cantidadCanjeada,
            "cantidadTotal" to cantidadCanjeada,
            "cantidad" to cantidadCanjeada,
            "loteNumero" to loteNuevoNorm,
            "loteVencimiento" to nuevoVencimiento.trim(),
            "referenciaNumero" to refGuia,
            "costoTotal" to costoTotal,
            "costoUnitario" to costoUnitarioHistorico,
            "proveedorNombre" to proveedorNombre,
            "guiaCanje" to refGuia,
            "motivo" to "Reposición física por canje ($motivo)",
            "notas" to "Ingreso por canje con proveedor ($motivo)",
            "usuarioEmail" to usuarioEmail,
            "usuarioNombre" to usuarioNombre,
            "fecha" to FieldValue.serverTimestamp(),
            "fechaMs" to ahoraMs
        )
        val canje = mapOf(
            "id" to canjeId,
            "clienteId" to clienteId,
            "productoId" to productId,
            "productoNombre" to productoNombre,
            "loteOrigen" to loteOrigenNumero,
            "loteNuevo" to loteNuevoNorm,
            "vencimientoNuevo" to nuevoVencimiento.trim(),
            "cantidad" to cantidadCanjeada,
            "proveedorNombre" to proveedorNombre,
            "guiaCanje" to refGuia,
            "motivo" to motivo,
            "estado" to "CANJE_COMPLETADO_MANO_A_MANO",
            "usuarioEmail" to usuarioEmail,
            "fecha" to FieldValue.serverTimestamp()
        )
        val journal = mapOf(
            "id" to operacionId,
            "tipo" to "CANJE_PRODUCTO",
            "farmaciaId" to clienteId,
            "sucursalId" to sucursalId,
            "productId" to productId,
            "loteOrigenNumero" to loteOrigenNumero.trim().uppercase(),
            "cantidadCanjeada" to cantidadCanjeada,
            "nuevoLoteNumero" to loteNuevoNorm,
            "nuevoVencimiento" to nuevoVencimiento.trim(),
            "guiaCanje" to refGuia,
            "motivo" to motivo.trim(),
            "huella" to huella,
            "usuarioEmail" to usuarioEmail,
            "usuarioNombre" to usuarioNombre,
            "creadoEl" to FieldValue.serverTimestamp(),
            "fechaMs" to ahoraMs,
            "fechaLegible" to fechaLegible
        )
        return PaqueteCanje(StockLotesContrato.paqueteStock(lotes), kardexSalida, kardexEntrada, canje, journal)
    }
}
