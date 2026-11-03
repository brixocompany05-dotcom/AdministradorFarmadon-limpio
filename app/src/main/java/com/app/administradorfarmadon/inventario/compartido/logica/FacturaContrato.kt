package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.google.firebase.firestore.FieldValue

/**
 * Padre de la factura de ingreso (R25).
 *
 * La factura nace y se reusa con la misma forma: creación completa o retoque
 * de deuda, sin llaves inventadas por camino. Puro JVM: se prueba con tests.
 */
object FacturaContrato {

    /** Llaves de la factura al crearla, en orden. */
    val LLAVES_CREACION: List<String> = listOf(
        "id",
        "numeroFactura",
        "tipoDoc",
        "serie",
        "correlativo",
        "fechaEmision",
        "fechaRecepcion",
        "proveedorId",
        "proveedorNombre",
        "rucProveedor",
        "pedidoId",
        "pedidoNumeroOrden",
        "condicionPago",
        "fechaVencimientoPago",
        "estadoPago",
        "montoTotal",
        "montoAcumulado",
        "montoPagado",
        "abonos",
        "items",
        "usuarioRegistroEmail",
        "creadoEl",
        "actualizadoEl"
    )

    /** Llaves del retoque al reusar factura, en orden. */
    val LLAVES_REUSO: List<String> = listOf(
        "abonos",
        "montoPagado",
        "estadoPago",
        "items",
        "montoAcumulado",
        "actualizadoEl"
    )

    /** Llaves canónicas de una línea de ítem dentro de la factura. */
    val LLAVES_ITEM_FACTURA: List<String> = listOf(
        "productoId",
        "productoNombre",
        "empaque",
        "loteNumero",
        "vencimiento",
        "cantidadTotal",
        "cantidadComprada",
        "bonificacionGratis",
        "costoTotal",
        "costoUnitario"
    )

    /** Llaves canónicas de un ajuste o nota de crédito vinculado a la factura. */
    val LLAVES_AJUSTE_FACTURA: List<String> = listOf(
        "id",
        "tipo",
        "numeroDocumento",
        "monto",
        "motivo",
        "fechaLegible",
        "fechaMs",
        "usuarioNombre",
        "usuarioEmail",
        "productoId",
        "productoNombre",
        "loteNumero",
        "cantidad",
        "facturaId",
        "huella"
    )

    /** Llaves canónicas del mapa de anulación de factura en Firestore. */
    val LLAVES_ANULACION_FACTURA: List<String> = listOf(
        "estadoPago",
        "motivoAnulacion",
        "anuladoPorEmail",
        "anuladoPorNombre",
        "anuladoEl",
        "actualizadoEl"
    )

    /** Llaves canónicas del submapa de resolución de plata al anular una factura. */
    val LLAVES_ANULACION_PLATA: List<String> = listOf(
        "decision",
        "monto",
        "montoTotalPagado",
        "yaAcreditadoPorNotas",
        "metodoDevolucion",
        "referenciaDevolucion",
        "fechaLegible",
        "fechaMs",
        "usuarioNombre",
        "usuarioEmail"
    )

    /** Llaves canónicas de la marca de revisión de diferencia en una factura. */
    val LLAVES_REVISION_FACTURA: List<String> = listOf(
        "revisadoPorNombre",
        "revisadoPorEmail",
        "fechaLegible",
        "fechaMs"
    )

    /**
     * Factura nueva completa.
     *
     * @return Mapa listo para set.
     */
    @Suppress("LongParameterList")
    fun facturaCreacion(
        id: String,
        numeroFactura: String,
        tipoDoc: String,
        serie: String,
        correlativo: String,
        fechaEmision: String,
        fechaRecepcion: String,
        proveedorId: String,
        proveedorNombre: String,
        rucProveedor: String,
        pedidoId: String,
        pedidoNumeroOrden: String = "",
        condicionPago: String,
        fechaVencimientoPago: String,
        estadoPago: String,
        montoTotal: Double,
        montoAcumulado: Double,
        montoPagado: Double,
        abonos: List<Map<String, Any>>,
        items: List<Map<String, Any>>,
        usuarioRegistroEmail: String
    ): Map<String, Any> = mapOf(
        "id" to id,
        "numeroFactura" to numeroFactura,
        "tipoDoc" to tipoDoc,
        "serie" to serie,
        "correlativo" to correlativo,
        "fechaEmision" to fechaEmision,
        "fechaRecepcion" to fechaRecepcion,
        "proveedorId" to proveedorId,
        "proveedorNombre" to proveedorNombre,
        "rucProveedor" to rucProveedor,
        "pedidoId" to pedidoId,
        "pedidoNumeroOrden" to pedidoNumeroOrden,
        "condicionPago" to condicionPago,
        "fechaVencimientoPago" to fechaVencimientoPago,
        "estadoPago" to estadoPago,
        "montoTotal" to montoTotal,
        "montoAcumulado" to montoAcumulado,
        "montoPagado" to montoPagado,
        "abonos" to abonos,
        "items" to items,
        "usuarioRegistroEmail" to usuarioRegistroEmail,
        "creadoEl" to FieldValue.serverTimestamp(),
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Retoque al reusar factura: solo deuda y respaldos.
     *
     * @return Mapa listo para update.
     */
    fun facturaReuso(
        abonos: List<Map<String, Any>>,
        montoPagado: Double,
        estadoPago: String,
        items: List<Map<String, Any>>,
        montoAcumulado: Double
    ): Map<String, Any> = mapOf(
        "abonos" to abonos,
        "montoPagado" to montoPagado,
        "estadoPago" to estadoPago,
        "items" to items,
        "montoAcumulado" to montoAcumulado,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Construye el mapa canónico inmutable de un ítem de factura para Firestore (R25).
     *
     * @param productoId Identificador del producto en inventario.
     * @param productoNombre Nombre descriptivo del producto.
     * @param empaque Unidad de presentación o empaque (ej. "Und", "Caja").
     * @param loteNumero Identificador del lote comercial.
     * @param vencimiento Fecha de vencimiento normalizada ("MM/YYYY").
     * @param cantidadTotal Unidades físicas totales ingresadas (compradas + gratis).
     * @param cantidadComprada Unidades que fueron facturadas con costo.
     * @param bonificacionGratis Unidades bonificadas o regaladas sin costo.
     * @param costoTotal Monto económico total del ítem en la factura.
     * @param costoUnitario Costo unitario ponderado o real por unidad.
     * @return Mapa canónico inmutable de 10 llaves listo para persistir en Firestore.
     */
    @Suppress("LongParameterList")
    fun itemFactura(
        productoId: String,
        productoNombre: String,
        empaque: String,
        loteNumero: String,
        vencimiento: String,
        cantidadTotal: Double,
        cantidadComprada: Double,
        bonificacionGratis: Double,
        costoTotal: Double,
        costoUnitario: Double
    ): Map<String, Any> = mapOf(
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "loteNumero" to loteNumero.trim().uppercase(),
        "vencimiento" to vencimiento.trim(),
        "cantidadTotal" to cantidadTotal,
        "cantidadComprada" to cantidadComprada,
        "bonificacionGratis" to bonificacionGratis,
        "costoTotal" to costoTotal,
        "costoUnitario" to costoUnitario
    )

    /**
     * Construye el mapa canónico inmutable de un ajuste o nota de crédito contra una factura (R25).
     * Asegura la inclusión obligatoria de [usuarioEmail] para trazabilidad y auditoría.
     *
     * @param id Identificador de la operación de ajuste.
     * @param tipo Tipo de ajuste (por defecto "NOTA_CREDITO").
     * @param numeroDocumento Comprobante formal o identificador de nota de crédito.
     * @param monto Monto monetario a deducir del saldo facturado.
     * @param motivo Explicación del ajuste.
     * @param fechaLegible Fecha formateada para visualización humana.
     * @param fechaMs Marca de tiempo exacta en milisegundos.
     * @param usuarioNombre Nombre del operador que ejecutó el ajuste.
     * @param usuarioEmail Correo electrónico del operador responsable (obligatorio).
     * @param productoId Identificador del producto si el ajuste es por ítem específico.
     * @param productoNombre Nombre del producto si aplica.
     * @param loteNumero Lote del producto si aplica.
     * @param cantidad Cantidad física ajustada si aplica.
     * @param facturaId Documento ID de la factura afectada.
     * @param huella Huella digital criptográfica / idempotencia de la operación.
     * @return Mapa canónico inmutable para persistirse en `ajustesFactura`.
     */
    @Suppress("LongParameterList")
    fun ajusteFactura(
        id: String,
        tipo: String = "NOTA_CREDITO",
        numeroDocumento: String,
        monto: Double,
        motivo: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String,
        productoId: String = "",
        productoNombre: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0,
        facturaId: String = "",
        huella: String = ""
    ): Map<String, Any> = mapOf(
        "id" to id,
        "tipo" to tipo,
        "numeroDocumento" to numeroDocumento,
        "monto" to monto,
        "motivo" to motivo,
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "usuarioNombre" to usuarioNombre,
        "usuarioEmail" to usuarioEmail,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "loteNumero" to loteNumero,
        "cantidad" to cantidad,
        "facturaId" to facturaId,
        "huella" to huella
    )

    /**
     * Construye el mapa canónico inmutable de un ajuste a partir del modelo [AjusteFactura] (R25).
     */
    fun ajusteFactura(
        ajuste: AjusteFactura,
        productoNombre: String = "",
        facturaId: String = ""
    ): Map<String, Any> = ajusteFactura(
        id = ajuste.id,
        tipo = ajuste.tipo,
        numeroDocumento = ajuste.numeroDocumento,
        monto = ajuste.monto,
        motivo = ajuste.motivo,
        fechaLegible = ajuste.fechaLegible,
        fechaMs = ajuste.fechaMs,
        usuarioNombre = ajuste.usuarioNombre,
        usuarioEmail = ajuste.usuarioEmail,
        productoId = ajuste.productoId,
        productoNombre = productoNombre.ifBlank { ajuste.productoNombre },
        loteNumero = ajuste.loteNumero,
        cantidad = ajuste.cantidad,
        facturaId = facturaId,
        huella = ajuste.huella
    )

    /**
     * Construye el mapa canónico inmutable para anulación de factura en Firestore (R25).
     *
     * @param motivoAnulacion Justificación formal o motivo descriptivo de la anulación.
     * @param anuladoPorEmail Correo del usuario autenticado responsable de la anulación.
     * @param anuladoPorNombre Nombre legible del usuario responsable.
     * @param abonos Lista opcional de abonos recalculados/anulados en cascada atómica.
     * @param anulacionPlata Submapa canónico opcional con la resolución monetaria de la anulación.
     * @return Mapa inmutable listo para update en el documento de la factura.
     */
    fun facturaAnulacion(
        motivoAnulacion: String,
        anuladoPorEmail: String,
        anuladoPorNombre: String,
        abonos: List<Map<String, Any>> = emptyList(),
        anulacionPlata: Map<String, Any>? = null
    ): Map<String, Any> {
        val mapa = mutableMapOf<String, Any>(
            "estadoPago" to "ANULADA",
            "motivoAnulacion" to motivoAnulacion.trim(),
            "anuladoPorEmail" to anuladoPorEmail.trim(),
            "anuladoPorNombre" to anuladoPorNombre.trim(),
            "anuladoEl" to FieldValue.serverTimestamp(),
            "actualizadoEl" to FieldValue.serverTimestamp()
        )
        if (abonos.isNotEmpty()) {
            mapa["abonos"] = abonos
        }
        if (anulacionPlata != null) {
            mapa["anulacionPlata"] = anulacionPlata
        }
        return mapa
    }

    /**
     * Construye el submapa canónico inmutable para el campo `anulacionPlata` (R25).
     *
     * @param decision Resolución monetaria ("DEVOLUCION_RECIBIDA", "SALDO_A_FAVOR", etc.).
     * @param monto Monto financiero devuelto o resuelto en la anulación.
     * @param montoTotalPagado Total histórico acumulado que se había abonado a la factura.
     * @param yaAcreditadoPorNotas Monto que ya había sido compensado previamente vía notas de crédito.
     * @param metodoDevolucion Método de devolución de dinero si aplica (ej. "Efectivo", "Transferencia").
     * @param referenciaDevolucion Número de comprobante o referencia bancaria de la devolución.
     * @param fechaLegible Marca de fecha legible para auditoría humana (dd/MM/yyyy HH:mm).
     * @param fechaMs Marca de tiempo exacta en milisegundos.
     * @param usuarioNombre Nombre del operador responsable.
     * @param usuarioEmail Correo electrónico del operador responsable.
     * @return Mapa canónico inmutable listo para asignarse en el subcampo `anulacionPlata`.
     */
    @Suppress("LongParameterList")
    fun anulacionPlata(
        decision: String,
        monto: Double,
        montoTotalPagado: Double,
        yaAcreditadoPorNotas: Double,
        metodoDevolucion: String,
        referenciaDevolucion: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String
    ): Map<String, Any> = mapOf(
        "decision" to decision.trim().uppercase(),
        "monto" to monto,
        "montoTotalPagado" to montoTotalPagado,
        "yaAcreditadoPorNotas" to yaAcreditadoPorNotas,
        "metodoDevolucion" to metodoDevolucion.trim(),
        "referenciaDevolucion" to referenciaDevolucion.trim(),
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "usuarioNombre" to usuarioNombre.trim(),
        "usuarioEmail" to usuarioEmail.trim()
    )

    /**
     * Construye el mapa canónico inmutable para el registro de revisión de diferencias en factura (R25).
     *
     * @param revisadoPorNombre Nombre del usuario que revisó la discrepancia.
     * @param revisadoPorEmail Correo electrónico del usuario que revisó la discrepancia.
     * @param fechaLegible Fecha formateada de la revisión.
     * @param fechaMs Marca de tiempo exacta en milisegundos.
     * @return Mapa canónico inmutable para el campo `revision`.
     */
    fun revisionFactura(
        revisadoPorNombre: String,
        revisadoPorEmail: String,
        fechaLegible: String,
        fechaMs: Long
    ): Map<String, Any> = mapOf(
        "revisadoPorNombre" to revisadoPorNombre.trim(),
        "revisadoPorEmail" to revisadoPorEmail.trim(),
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs
    )
}
