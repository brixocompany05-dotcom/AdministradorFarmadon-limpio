package com.app.administradorfarmadon.compras.recepcion.datos

import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega

/**
 * Padre canónico del contrato de recepciones y entregas de mercadería (R25).
 *
 * Centraliza la forma y llaves inmutables para el acta de recepción física
 * y los ítems de recepción persistidos dentro del arreglo [recepciones] de la orden.
 * Si cambia una llave, cambia aquí y se refleja de manera uniforme en todo el sistema.
 */
object RecepcionContrato {

    /** Llaves canónicas del mapa de una entrega / recepción física en Firestore. */
    val LLAVES_RECEPCION: List<String> = listOf(
        "id",
        "fechaLegible",
        "fechaMs",
        "usuarioNombre",
        "usuarioEmail",
        "numeroFactura",
        "facturaId",
        "fechaEmisionPapel",
        "condicionPago",
        "fechaVencimientoPago",
        "montoFactura",
        "montoPagado",
        "cierreConAjuste",
        "origen",
        "tipo",
        "motivo",
        "conDevolucion",
        "unidadesDevueltas",
        "unidadesYaVendidas",
        "notas",
        "papelMonto",
        "recibidoAcumulado",
        "diferenciaPapel",
        "causaDiferencia",
        "detalleDiferencia",
        "items"
    )

    /** Llaves canónicas del mapa de un acta de anulación de factura en el arreglo de recepciones. */
    val LLAVES_ACTA_ANULACION: List<String> = listOf(
        "id",
        "fechaLegible",
        "fechaMs",
        "usuarioNombre",
        "usuarioEmail",
        "numeroFactura",
        "tipo",
        "motivo",
        "conDevolucion",
        "unidadesDevueltas",
        "unidadesYaVendidas"
    )

    /** Llaves canónicas de una línea de producto dentro del acta de recepción. */
    val LLAVES_ITEM_RECEPCION: List<String> = listOf(
        "productoId",
        "productoNombre",
        "presentacion",
        "loteNumero",
        "vencimiento",
        "codigoBarras",
        "cantidadComprada",
        "bonificacionGratis",
        "cantidadTotal",
        "costoUnitarioReal",
        "costoTotalReal",
        "esAdicional",
        "factorContenido",
        "unidadContenido",
        "contenidoPresentaciones"
    )

    /**
     * Construye el mapa canónico de un ítem recibido a partir de sus campos individuales.
     */
    @Suppress("LongParameterList")
    fun itemRecepcion(
        productoId: String,
        productoNombre: String,
        presentacion: String,
        loteNumero: String,
        vencimiento: String,
        codigoBarras: String = "",
        cantidadComprada: Int,
        bonificacionGratis: Int,
        cantidadTotal: Double,
        costoUnitarioReal: Double,
        costoTotalReal: Double,
        presentacionId: String = "",
        presentacionPedida: String = "",
        factorPedido: Double = 0.0,
        presentacionCambiada: Boolean = false,
        cantidadPedidoEquivalente: Int = 0,
        esAdicional: Boolean = false,
        factorContenido: Double = 1.0,
        unidadContenido: String = "",
        contenidoPresentaciones: Map<String, Double> = emptyMap()
    ): Map<String, Any> = mapOf(
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "presentacion" to presentacion,
        "presentacionId" to presentacionId,
        "presentacionPedida" to presentacionPedida,
        "factorPedido" to factorPedido,
        "presentacionCambiada" to presentacionCambiada,
        "cantidadPedidoEquivalente" to cantidadPedidoEquivalente,
        "loteNumero" to loteNumero.trim().uppercase(),
        "vencimiento" to vencimiento.trim(),
        "codigoBarras" to codigoBarras.trim().uppercase(),
        "cantidadComprada" to cantidadComprada,
        "bonificacionGratis" to bonificacionGratis,
        "cantidadTotal" to cantidadTotal,
        "costoUnitarioReal" to costoUnitarioReal,
        "costoTotalReal" to costoTotalReal,
        "esAdicional" to esAdicional,
        "factorContenido" to factorContenido,
        "unidadContenido" to unidadContenido.trim(),
        "contenidoPresentaciones" to contenidoPresentaciones
    )

    /**
     * Construye el mapa canónico de un ítem recibido a partir del modelo [ItemRecepcionEntrega].
     */
    fun itemRecepcion(item: ItemRecepcionEntrega): Map<String, Any> = itemRecepcion(
        productoId = item.productoId,
        productoNombre = item.productoNombre,
        presentacion = item.presentacion,
        loteNumero = item.loteNumero,
        vencimiento = item.vencimiento,
        codigoBarras = item.codigoBarras,
        cantidadComprada = item.cantidadComprada,
        bonificacionGratis = item.bonificacionGratis,
        cantidadTotal = item.cantidadTotal,
        costoUnitarioReal = item.costoUnitarioReal,
        costoTotalReal = item.costoTotalReal,
        presentacionId = item.presentacionId,
        presentacionPedida = item.presentacionPedida,
        factorPedido = item.factorPedido,
        presentacionCambiada = item.presentacionCambiada,
        cantidadPedidoEquivalente = item.cantidadPedidoEquivalente,
        esAdicional = item.esAdicional,
        factorContenido = item.factorContenido,
        unidadContenido = item.unidadContenido,
        contenidoPresentaciones = item.contenidoPresentaciones
    )

    /**
     * Construye el mapa canónico completo de un acta de entrega / recepción física para la orden.
     */
    @Suppress("LongParameterList")
    fun recepcionEntrega(
        id: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String,
        numeroFactura: String,
        facturaId: String = "",
        fechaEmisionPapel: String = "",
        condicionPago: String = "Contado",
        fechaVencimientoPago: String = "",
        montoFactura: Double,
        montoPagado: Double = 0.0,
        cierreConAjuste: Boolean = false,
        origen: String = "RECEPCION_PEDIDO",
        tipo: String = "RECEPCION",
        motivo: String = "",
        conDevolucion: Boolean = false,
        unidadesDevueltas: Int = 0,
        notas: String = "",
        papelMonto: Double = 0.0,
        recibidoAcumulado: Double = 0.0,
        diferenciaPapel: Double = 0.0,
        causaDiferencia: String = "",
        detalleDiferencia: String = "",
        items: List<Map<String, Any>>
    ): Map<String, Any> = mapOf(
        "id" to id,
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "usuarioNombre" to usuarioNombre,
        "usuarioEmail" to usuarioEmail,
        "numeroFactura" to numeroFactura,
        "facturaId" to facturaId,
        "fechaEmisionPapel" to fechaEmisionPapel,
        "condicionPago" to condicionPago,
        "fechaVencimientoPago" to fechaVencimientoPago,
        "montoFactura" to montoFactura,
        "montoPagado" to montoPagado,
        "cierreConAjuste" to cierreConAjuste,
        "origen" to origen,
        "tipo" to tipo,
        "motivo" to motivo,
        "conDevolucion" to conDevolucion,
        "unidadesDevueltas" to unidadesDevueltas,
        "notas" to notas,
        "papelMonto" to papelMonto,
        "recibidoAcumulado" to recibidoAcumulado,
        "diferenciaPapel" to diferenciaPapel,
        "causaDiferencia" to causaDiferencia,
        "detalleDiferencia" to detalleDiferencia,
        "items" to items
    )

    /**
     * Construye el mapa canónico inmutable de un acta de anulación de factura (con o sin devolución) (R25).
     *
     * Registra en el historial de recepciones del pedido la constancia inalterable de la anulación,
     * permitiendo distinguir si hubo mercadería devuelta físicamente o si solo se ajustó la deuda.
     *
     * @param id Identificador único del acta.
     * @param fechaLegible Fecha legible para despliegue humano.
     * @param fechaMs Marca de tiempo exacta en milisegundos.
     * @param usuarioNombre Nombre del usuario responsable.
     * @param usuarioEmail Correo electrónico del usuario responsable.
     * @param numeroFactura Número comercial de la factura anulada.
     * @param tipo Tipo de anulación ("ANULACION" o "ANULACION_SIN_DEVOLUCION").
     * @param motivo Justificación o detalle explicativo de la anulación.
     * @param conDevolucion Indica si hubo reversión de inventario físico.
     * @param unidadesDevueltas Cantidad de unidades físicas devueltas al proveedor.
     * @param unidadesYaVendidas Cantidad de unidades que no pudieron devolverse por haber sido vendidas.
     * @return Mapa inmutable listo para persistirse en el arreglo `recepciones` de Firestore.
     */
    @Suppress("LongParameterList")
    fun actaAnulacion(
        id: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String,
        numeroFactura: String,
        tipo: String,
        motivo: String,
        conDevolucion: Boolean = false,
        unidadesDevueltas: Int = 0,
        unidadesYaVendidas: Int = 0
    ): Map<String, Any> = mapOf(
        "id" to id,
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "usuarioNombre" to usuarioNombre,
        "usuarioEmail" to usuarioEmail,
        "numeroFactura" to numeroFactura,
        "tipo" to tipo,
        "motivo" to motivo,
        "conDevolucion" to conDevolucion,
        "unidadesDevueltas" to unidadesDevueltas,
        "unidadesYaVendidas" to unidadesYaVendidas
    )

    /**
     * Construye el mapa canónico inmutable de un acta de nota de crédito para la orden de compra (R25).
     *
     * Registra en el arreglo `recepciones` de la orden la constancia inalterable de la nota de crédito,
     * detallando el número de documento de la nota, la factura ajustada, el monto acreditado y
     * el producto/unidades afectadas si corresponde.
     */
    @Suppress("LongParameterList")
    fun actaNotaCredito(
        id: String,
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String,
        numeroNotaCredito: String,
        numeroFactura: String,
        facturaId: String,
        monto: Double,
        motivo: String,
        productoId: String = "",
        productoNombre: String = "",
        loteNumero: String = "",
        cantidad: Double = 0.0
    ): Map<String, Any> {
        val itemsMap = if (productoId.isNotBlank() && cantidad > 0.0) {
            listOf(
                itemRecepcion(
                    productoId = productoId,
                    productoNombre = productoNombre,
                    presentacion = "Und",
                    loteNumero = loteNumero,
                    vencimiento = "",
                    cantidadComprada = cantidad.toInt(),
                    bonificacionGratis = 0,
                    cantidadTotal = cantidad,
                    costoUnitarioReal = if (cantidad > 0) monto / cantidad else monto,
                    costoTotalReal = monto
                )
            )
        } else {
            emptyList()
        }

        return mapOf(
            "id" to id,
            "fechaLegible" to fechaLegible,
            "fechaMs" to fechaMs,
            "usuarioNombre" to usuarioNombre,
            "usuarioEmail" to usuarioEmail,
            "numeroFactura" to numeroFactura,
            "facturaId" to facturaId,
            "montoFactura" to monto,
            "tipo" to "NOTA_CREDITO",
            "motivo" to motivo,
            "notas" to "Nota de crédito $numeroNotaCredito",
            "conDevolucion" to (cantidad > 0.0),
            "unidadesDevueltas" to cantidad.toInt(),
            "items" to itemsMap
        )
    }

    /**
     * Construye un nuevo mapa de recepción derivado actualizando los datos de la factura/comprobante comercial anexado (R25).
     *
     * Permite asociar una factura que llegó con posterioridad a una recepción física de mercadería,
     * vinculando el número de factura, su ID, términos de crédito y monto pagado sin alterar
     * los datos físicos de la recepción original.
     *
     * @param mapaPrevio Mapa de la recepción original almacenada en Firestore.
     * @param numeroFactura Número comercial limpio de la factura anexada.
     * @param facturaId Identificador único del documento de factura en Firestore.
     * @param condicionPago Condición de pago comercial (ej. "Contado", "Crédito").
     * @param fechaVencimientoPago Fecha límite o de vencimiento pactada para el pago.
     * @param tieneComprobante Indica si la factura fue registrada con comprobante de pago inmediato.
     * @param montoPagado Monto total abonado en caso de existir comprobante de pago.
     * @return Nuevo mapa canónico inmutable con los campos de comprobante actualizados.
     */
    @Suppress("LongParameterList")
    fun anexarComprobante(
        mapaPrevio: Map<String, Any>,
        numeroFactura: String,
        facturaId: String,
        condicionPago: String,
        fechaVencimientoPago: String,
        tieneComprobante: Boolean,
        montoPagado: Double,
        papelMonto: Double = 0.0,
        diferenciaPapel: Double = 0.0,
        causaDiferencia: String = ""
    ): Map<String, Any> {
        val copia = mapaPrevio.toMutableMap()
        copia["numeroFactura"] = numeroFactura
        copia["facturaId"] = facturaId
        // Llega el comprobante correcto: la recepción deja de estar "sin papel".
        copia.remove("comprobanteAnulado")
        copia["condicionPago"] = condicionPago.trim().ifBlank { "Crédito" }
        copia["fechaVencimientoPago"] = fechaVencimientoPago.trim()
        if (tieneComprobante) {
            copia["montoPagado"] = montoPagado
        }
        if (papelMonto > 0.0) {
            copia["papelMonto"] = papelMonto
        }
        if (kotlin.math.abs(diferenciaPapel) > 0.01) {
            copia["diferenciaPapel"] = diferenciaPapel
            if (causaDiferencia.isNotBlank()) {
                copia["causaDiferencia"] = causaDiferencia.trim()
            }
        }
        return copia
    }

    /**
     * Sincroniza de forma canónica el `montoPagado` de una factura dentro de la lista `recepciones`
     * del pedido vinculado cuando se registra un abono o aplicación de crédito en Cuentas por Pagar (R25, R14).
     *
     * Si la misma factura ampara múltiples entregas parciales de la orden, asigna `nuevoMontoPagado`
     * a la primera recepción física de esa factura y `0.0` a las entregas físicas subsiguientes del mismo
     * comprobante para evitar duplicar el total abonado al sumar las recepciones del pedido.
     */
    fun sincronizarMontoPagadoFactura(
        recepcionesPrevias: List<Map<String, Any>>,
        facturaId: String,
        numeroFactura: String,
        nuevoMontoPagado: Double
    ): List<Map<String, Any>>? {
        val fidLimpio = facturaId.trim()
        val numLimpio = numeroFactura.trim()
        if (fidLimpio.isBlank() && numLimpio.isBlank()) return null

        var asignadoEnPrimera = false
        var huboCambio = false
        val actualizadas = recepcionesPrevias.map { rec ->
            val tipo = (rec["tipo"] as? String ?: "RECEPCION").trim().uppercase()
            val esActaNoFisica = tipo.startsWith("ANULACION") || tipo.startsWith("DEVOLUCION") || tipo.startsWith("NOTA_CREDITO")
            if (esActaNoFisica) {
                rec
            } else {
                val recFid = (rec["facturaId"] as? String).orEmpty().trim()
                val recNum = (rec["numeroFactura"] as? String).orEmpty().trim()
                val coincide = (fidLimpio.isNotBlank() && recFid.equals(fidLimpio, ignoreCase = true)) ||
                    (numLimpio.isNotBlank() && recNum.equals(numLimpio, ignoreCase = true))
                if (!coincide) {
                    rec
                } else {
                    huboCambio = true
                    val montoAsignar = if (!asignadoEnPrimera) {
                        asignadoEnPrimera = true
                        nuevoMontoPagado.coerceAtLeast(0.0)
                    } else {
                        0.0
                    }
                    rec.toMutableMap().apply {
                        put("montoPagado", montoAsignar)
                    }
                }
            }
        }
        return if (huboCambio) actualizadas else null
    }
}

