package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.google.firebase.firestore.FieldValue

/**
 * Padre canónico del contrato de pedidos de reposición (R25).
 *
 * Centraliza la forma y llaves inmutables para documentos de pedidos en Firestore:
 * ítems de pedido, entradas de bitácora y creación canónica de la orden de compra.
 * Cualquier cambio en la estructura de persistencia se realiza en esta única pieza.
 */
object PedidoContrato {

    /** Llaves canónicas de una línea de pedido en Firestore. */
    val LLAVES_ITEM: List<String> = listOf(
        "productoId",
        "productoNombre",
        "presentacion",
        "presentacionId",
        "factorContenido",
        "unidadContenido",
        "contenidoPresentaciones",
        "categoria",
        "codigo",
        "precioCompra",
        "cantidad",
        "cantidadRecibida",
        "cantidadRegalada",
        "totalCostoRecibido"
    )

    /** Llaves canónicas de una entrada de bitácora en Firestore. */
    val LLAVES_BITACORA: List<String> = listOf(
        "tipo",
        "usuario",
        "fecha",
        "fechaMs",
        "detalle"
    )

    /** Llaves canónicas de una entrada de devolución a proveedor en el pedido. */
    val LLAVES_DEVOLUCION: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "loteNumero",
        "cantidadDevuelta",
        "guiaRetiro",
        "motivo",
        "fechaLegible",
        "fechaMs",
        "usuarioEmail"
    )

    /** Llaves canónicas de la orden de pedido al crearla en Firestore. */
    val LLAVES_PEDIDO_CREACION: List<String> = listOf(
        "id",
        "version",
        "recepcionEditandoPor",
        "recepcionEditandoMs",
        "numeroOrden",
        "farmaciaId",
        "sucursalId",
        "proveedorId",
        "proveedorNombre",
        "proveedorRuc",
        "proveedorTelefono",
        "items",
        "recepciones",
        "devoluciones",
        "totalProductos",
        "totalUnidades",
        "totalInversion",
        "montoFacturadoReal",
        "estado",
        "fechaEmision",
        "fechaEmisionMs",
        "fechaRecepcion",
        "notas",
        "usuarioEmisor",
        "bitacora",
        "ticketsConsolidacion",
        "creadoEl",
        "actualizadoEl"
    )

    /**
     * Construye el mapa canónico de una línea de pedido para Firestore a partir de sus campos.
     */
    fun itemPedido(
        productoId: String,
        productoNombre: String,
        presentacion: String,
        categoria: String,
        codigo: String,
        precioCompra: Double,
        cantidad: Int,
        cantidadRecibida: Int = 0,
        cantidadRegalada: Int = 0,
        totalCostoRecibido: Double = 0.0,
        presentacionId: String = "",
        factorContenido: Double = 0.0,
        unidadContenido: String = "",
        contenidoPresentaciones: Map<String, Double> = emptyMap()
    ): Map<String, Any> = mapOf(
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "presentacion" to presentacion,
        "presentacionId" to presentacionId,
        "factorContenido" to factorContenido,
        "unidadContenido" to unidadContenido,
        "contenidoPresentaciones" to contenidoPresentaciones,
        "categoria" to categoria,
        "codigo" to codigo,
        "precioCompra" to precioCompra,
        "cantidad" to cantidad,
        "cantidadRecibida" to cantidadRecibida,
        "cantidadRegalada" to cantidadRegalada,
        "totalCostoRecibido" to totalCostoRecibido
    )

    /**
     * Construye el mapa canónico de una línea de pedido a partir del modelo [ItemPedidoCompra].
     */
    fun itemPedido(item: ItemPedidoCompra): Map<String, Any> = itemPedido(
        productoId = item.productoId,
        productoNombre = item.productoNombre,
        presentacion = item.presentacion,
        categoria = item.categoria,
        codigo = item.codigo,
        precioCompra = item.precioCompra,
        cantidad = item.cantidad,
        cantidadRecibida = item.cantidadRecibida,
        cantidadRegalada = item.cantidadRegalada,
        totalCostoRecibido = item.totalCostoRecibido,
        presentacionId = item.presentacionId,
        factorContenido = item.factorContenido,
        unidadContenido = item.unidadContenido,
        contenidoPresentaciones = item.contenidoPresentaciones
    )

    /**
     * Construye una entrada inmutable de bitácora para la historia del pedido (R25).
     *
     * @param tipo Tipo de evento ("CREACION", "EDICION", "CANCELACION").
     * @param usuario Nombre del usuario que ejecutó la acción.
     * @param fechaLegible Fecha formateada para visualización humana.
     * @param ahoraMs Marca de tiempo en milisegundos de la acción.
     * @param detalle Descripción explicativa del cambio ocurrido.
     * @return Mapa canónico inmutable para persistencia en Firestore.
     */
    fun entradaBitacora(
        tipo: String,
        usuario: String,
        fechaLegible: String,
        ahoraMs: Long,
        detalle: String
    ): Map<String, Any> = mapOf(
        "tipo" to tipo,
        "usuario" to usuario,
        "fecha" to fechaLegible,
        "fechaMs" to ahoraMs,
        "detalle" to detalle
    )

    /**
     * Construye una entrada inmutable para el historial de devoluciones físicas a proveedor
     * asociadas a una orden de pedido (R25).
     *
     * @param id Identificador único de la operación de devolución.
     * @param tipo Tipo de devolución (por defecto "DEVOLUCION_FISICA").
     * @param productoId Identificador del producto devuelto.
     * @param productoNombre Nombre comercial del producto.
     * @param loteNumero Número de lote del producto devuelto.
     * @param cantidadDevuelta Unidades físicas devueltas al proveedor.
     * @param guiaRetiro Número o identificador de la guía física de retiro.
     * @param motivo Causa o justificación de la devolución física.
     * @param fechaLegible Fecha formateada de la devolución.
     * @param fechaMs Marca de tiempo en milisegundos de la devolución.
     * @param usuarioEmail Correo electrónico del operador que registró la devolución.
     * @return Mapa canónico inmutable con llaves tipadas para persistencia en Firestore.
     */
    @Suppress("LongParameterList")
    fun devolucionProveedor(
        id: String,
        tipo: String = "DEVOLUCION_FISICA",
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        cantidadDevuelta: Double,
        guiaRetiro: String,
        motivo: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioEmail: String
    ): Map<String, Any> = mapOf(
        "id" to id,
        "tipo" to tipo,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "loteNumero" to loteNumero.trim().uppercase(),
        "cantidadDevuelta" to cantidadDevuelta,
        "guiaRetiro" to guiaRetiro.trim().uppercase(),
        "motivo" to motivo.trim(),
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "usuarioEmail" to usuarioEmail
    )

    /**
     * Construye el mapa completo para la creación de un nuevo pedido en Firestore.
     */
    @Suppress("LongParameterList")
    fun pedidoCreacion(
        id: String,
        numeroOrden: String,
        farmaciaId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String,
        proveedorRuc: String,
        proveedorTelefono: String,
        items: List<Map<String, Any>>,
        totalProductos: Int,
        totalUnidades: Int,
        totalInversion: Double,
        fechaEmision: String,
        fechaEmisionMs: Long,
        usuarioEmisor: String,
        bitacora: List<Map<String, Any>>,
        ticketsConsolidacion: List<String> = emptyList(),
        estado: String = "ENVIADO",
        version: Long = 1L
    ): Map<String, Any> = mapOf(
        "id" to id,
        "version" to version,
        "recepcionEditandoPor" to "",
        "recepcionEditandoMs" to 0L,
        "numeroOrden" to numeroOrden,
        "farmaciaId" to farmaciaId,
        "sucursalId" to sucursalId,
        "proveedorId" to proveedorId,
        "proveedorNombre" to proveedorNombre,
        "proveedorRuc" to proveedorRuc,
        "proveedorTelefono" to proveedorTelefono,
        "items" to items,
        "recepciones" to emptyList<Map<String, Any>>(),
        "devoluciones" to emptyList<Map<String, Any>>(),
        "totalProductos" to totalProductos,
        "totalUnidades" to totalUnidades,
        "totalInversion" to totalInversion,
        "montoFacturadoReal" to 0.0,
        "estado" to estado,
        "fechaEmision" to fechaEmision,
        "fechaEmisionMs" to fechaEmisionMs,
        "fechaRecepcion" to "",
        "notas" to "",
        "usuarioEmisor" to usuarioEmisor,
        "bitacora" to bitacora,
        "ticketsConsolidacion" to ticketsConsolidacion,
        "creadoEl" to FieldValue.serverTimestamp(),
        "actualizadoEl" to FieldValue.serverTimestamp()
    )
}
