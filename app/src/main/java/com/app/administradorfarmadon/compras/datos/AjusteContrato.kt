package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import java.util.Date

/**
 * Contrato Padre Canónico de Ajustes de Inventario No Comerciales (R25 - SSOT).
 *
 * La entrada (muestras, donaciones, sobrantes, inventario inicial) y la
 * salida (merma, pérdida, error de inventario) tocan bitácora, lote, ficha,
 * kardex y documento de merma: cada mapa nace aquí con forma fija. El
 * paquete de stock de la ficha sale del Padre de stock
 * (StockLotesContrato.paqueteStock), no se arma a mano.
 * Centralizado en la capa de datos bajo R25 y R5.1.
 */
object AjusteContrato {

    /** Llaves de la bitácora de entrada, en orden. */
    val LLAVES_JOURNAL_INGRESO: List<String> = listOf(
        "id",
        "tipo",
        "subtipo",
        "farmaciaId",
        "sucursalId",
        "productoId",
        "productoNombre",
        "loteNumero",
        "cantidad",
        "costoUnitario",
        "proveedorNombre",
        "motivo",
        "huella",
        "usuarioEmail",
        "usuarioNombre",
        "usuarioRol",
        "creadoEl",
        "fechaMs"
    )

    /** Llaves de la bitácora de salida, en orden. */
    val LLAVES_JOURNAL_SALIDA: List<String> = listOf(
        "id",
        "tipo",
        "subtipo",
        "farmaciaId",
        "sucursalId",
        "productoId",
        "productoNombre",
        "loteNumero",
        "cantidad",
        "motivo",
        "huella",
        "usuarioEmail",
        "usuarioNombre",
        "usuarioRol",
        "creadoEl",
        "fechaMs",
        "fechaLegible"
    )

    /** Llaves de una entrada en el historial del lote, en orden. */
    val LLAVES_ENTRADA: List<String> = listOf(
        "fechaLegible",
        "fechaMs",
        "tipo",
        "motivo",
        "cantidad",
        "costoUnitario",
        "proveedorNombre",
        "factura"
    )

    /** Llaves base del lote en un ingreso, en orden. */
    val LLAVES_LOTE: List<String> = listOf(
        "numero",
        "loteId",
        "vencimiento",
        "cantidad",
        "proveedor",
        "proveedorId",
        "factura",
        "entradas",
        "costoCompra",
        "costoUnitario",
        "noValorizado",
        "origen",
        "ultimaEntrada"
    )

    /** Llaves que se conservan del lote anterior cuando existen. */
    val LLAVES_LOTE_PRESERVADAS: List<String> = listOf(
        "cantidadBloqueada",
        "ventasRegistradas",
        "estadoSanitario",
        "motivoBloqueo",
        "fechaIngreso",
        "createdAt"
    )

    /**
     * Identidad comercial de un lote que un SOBRANTE jamás reescribe.
     *
     * Cuando el conteo físico encuentra más unidades de las que el sistema dice
     * en un lote comprado, esas unidades se suman al MISMO lote (es el mismo
     * lote físico), pero su factura, sus costos, su origen y su valorización
     * quedan intactos: el sobrante entra a costo $0 y no altera deudas ni
     * márgenes. Sin esta lista, sumar unidades "limpiaría" la compra.
     */
    val LLAVES_LOTE_COMERCIAL: List<String> = listOf(
        "factura",
        "nroFactura",
        "costoCompra",
        "costoUnitario",
        "costoCompraUnitario",
        "costoUnitarioReal",
        "noValorizado",
        "origen"
    )

    /** Llaves del retiro cuando el lote queda en cero, en orden. */
    val LLAVES_RETIRO: List<String> = listOf(
        "estadoSanitario",
        "mermaNumero",
        "fechaRetiroMs",
        "fechaRetiroLegible",
        "motivoRetiro"
    )

    /** Llaves del contador de mermas, en orden. */
    val LLAVES_CONTADOR: List<String> = listOf(
        "ultimoCorrelativo",
        "actualizadoEl"
    )

    /** Llaves del documento de merma, en orden. */
    val LLAVES_MERMA: List<String> = listOf(
        "id",
        "numero",
        "farmaciaId",
        "sucursalId",
        "productoId",
        "productoNombre",
        "loteNumero",
        "fechaVencimientoLote",
        "cantidad",
        "costoUnitario",
        "costoTotal",
        "motivo",
        "subtipo",
        "usuarioEmail",
        "usuarioNombre",
        "usuarioRol",
        "operacionId",
        "huella",
        "fechaMs",
        "fechaLegible",
        "creadoEl"
    )

    /** Llaves del kardex de entrada, en orden. */
    val LLAVES_KARDEX_INGRESO: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "empaque",
        "empaqueComercial",
        "cantidad",
        "cantidadTotal",
        "cantidadComercial",
        "cantidadComprada",
        "bonificacionGratis",
        "costoTotal",
        "costoUnitario",
        "loteNumero",
        "vencimiento",
        "esLoteExistente",
        "proveedorNombre",
        "facturaNumero",
        "referenciaNumero",
        "condicionPago",
        "usuarioEmail",
        "usuarioNombre",
        "pedidoId",
        "origen",
        "motivo",
        "notas",
        "fecha",
        "fechaMs"
    )

    /** Llaves del kardex de salida, en orden. */
    val LLAVES_KARDEX_SALIDA: List<String> = listOf(
        "id",
        "tipo",
        "productoId",
        "productoNombre",
        "empaque",
        "empaqueComercial",
        "cantidad",
        "cantidadTotal",
        "cantidadComercial",
        "costoUnitario",
        "costoTotal",
        "loteNumero",
        "vencimiento",
        "referenciaNumero",
        "referenciaId",
        "usuarioEmail",
        "usuarioNombre",
        "pedidoId",
        "origen",
        "motivo",
        "notas",
        "fecha",
        "fechaMs",
        "stockAnterior",
        "stockResultante"
    )

    /**
     * Arma la bitácora de una entrada no comercial.
     *
     * Los valores llegan ya resueltos desde la puerta; aquí solo se garantiza
     * la forma: mismas llaves, mismo orden, siempre.
     *
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun journalIngreso(
        operacionId: String,
        tipoLimpio: String,
        farmaciaId: String,
        sucursalId: String,
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        cantidad: Double,
        costoUnitario: Double,
        proveedorNombre: String,
        motivo: String,
        huella: String,
        usuarioEmail: String,
        usuarioNombre: String,
        usuarioRol: String = "",
        ahoraMs: Long
    ): Map<String, Any> = mapOf(
        "id" to operacionId,
        "tipo" to "INGRESO_NO_COMPRA",
        "subtipo" to tipoLimpio,
        "farmaciaId" to farmaciaId,
        "sucursalId" to sucursalId,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "loteNumero" to loteNumero,
        "cantidad" to cantidad,
        "costoUnitario" to costoUnitario,
        "proveedorNombre" to proveedorNombre,
        "motivo" to motivo,
        "huella" to huella,
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "usuarioRol" to usuarioRol.trim(),
        "creadoEl" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs
    )

    /**
     * Arma la bitácora de una salida por ajuste.
     *
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun journalSalida(
        operacionId: String,
        tipoAjuste: String,
        farmaciaId: String,
        sucursalId: String,
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        huella: String,
        usuarioEmail: String,
        usuarioNombre: String,
        usuarioRol: String = "",
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to operacionId,
        "tipo" to "SALIDA_AJUSTE",
        "subtipo" to tipoAjuste,
        "farmaciaId" to farmaciaId,
        "sucursalId" to sucursalId,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "loteNumero" to loteNumero,
        "cantidad" to cantidad,
        "motivo" to motivo,
        "huella" to huella,
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "usuarioRol" to usuarioRol.trim(),
        "creadoEl" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "fechaLegible" to fechaLegible
    )

    /**
     * Arma una entrada en el historial del lote.
     *
     * @return Mapa listo para agregar a la lista de entradas.
     */
    @Suppress("LongParameterList")
    fun entradaLote(
        fechaLegible: String,
        fechaMs: Long,
        tipo: String,
        motivo: String,
        cantidad: Double,
        costoUnitario: Double,
        proveedorNombre: String
    ): Map<String, Any> = mapOf(
        "fechaLegible" to fechaLegible,
        "fechaMs" to fechaMs,
        "tipo" to tipo,
        "motivo" to motivo,
        "cantidad" to cantidad,
        "costoUnitario" to costoUnitario,
        "proveedorNombre" to proveedorNombre,
        "factura" to "AJUSTE"
    )

    /**
     * Arma el lote tal como queda tras una entrada.
     *
     * @param preservados Valores conservados del lote anterior (solo llaves de
     * [LLAVES_LOTE_PRESERVADAS]); llega vacío si el lote es nuevo.
     * @param esNuevo Verdadero si el lote no existía (se sella su fecha de ingreso).
     * @param comerciales Identidad comercial intacta del lote existente (solo
     * llaves de [LLAVES_LOTE_COMERCIAL]); un sobrante suma unidades sin
     * reescribir factura, costos, origen ni valorización.
     * @return Mapa listo para guardar en la ficha.
     */
    @Suppress("LongParameterList")
    fun loteIngreso(
        loteNumero: String,
        vencimiento: String,
        cantidad: Double,
        proveedor: String,
        proveedorId: String,
        entradas: List<Map<String, Any>>,
        costoUnitario: Double,
        noValorizado: Boolean,
        origen: String,
        ahoraMs: Long,
        preservados: Map<String, Any>,
        esNuevo: Boolean,
        comerciales: Map<String, Any> = emptyMap()
    ): Map<String, Any> {
        val ahora = Timestamp(Date(ahoraMs))
        val lote = linkedMapOf<String, Any>(
            "numero" to loteNumero,
            "loteId" to FechaVencimientoHelper.llaveLote(loteNumero),
            "vencimiento" to vencimiento,
            "cantidad" to cantidad,
            "proveedor" to proveedor,
            "proveedorId" to proveedorId,
            "factura" to "AJUSTE",
            "entradas" to entradas,
            "costoCompra" to costoUnitario,
            "costoUnitario" to costoUnitario,
            "noValorizado" to noValorizado,
            "origen" to origen,
            "ultimaEntrada" to ahora
        )
        for ((llave, valor) in preservados) {
            if (llave in LLAVES_LOTE_PRESERVADAS) lote[llave] = valor
        }
        // El sobrante de un lote existente conserva su compra: solo suma
        // unidades. Las llaves comerciales mandan sobre las de base.
        if (!esNuevo) {
            for ((llave, valor) in comerciales) {
                if (llave in LLAVES_LOTE_COMERCIAL) lote[llave] = valor
            }
        }
        if (esNuevo) lote["fechaIngreso"] = ahora
        return lote
    }

    /**
     * Aplica el descuento y el retiro sobre el lote en una salida.
     *
     * Si el lote queda en cero total se conserva con estado retirado (no se
     * borra del mapa) y se sellan los datos del retiro.
     *
     * @param lote Mapa mutable del lote tal como está guardado.
     * @param nuevaCantidad Disponible restante tras descontar.
     * @param nuevaBloqueada En cuarentena restante tras descontar.
     * @param esCeroTotal Verdadero si ambas quedaron en cero.
     * @param mermaNumero Correlativo oficial del documento de merma.
     * @param motivo Motivo ya recortado.
     */
    @Suppress("LongParameterList")
    fun aplicarRetiro(
        lote: MutableMap<String, Any>,
        nuevaCantidad: Double,
        nuevaBloqueada: Double,
        esCeroTotal: Boolean,
        mermaNumero: String,
        ahoraMs: Long,
        fechaLegible: String,
        motivo: String
    ) {
        lote["cantidad"] = nuevaCantidad
        lote["cantidadBloqueada"] = nuevaBloqueada
        if (esCeroTotal) {
            lote["estadoSanitario"] = "RETIRADO"
            lote["mermaNumero"] = mermaNumero
            lote["fechaRetiroMs"] = ahoraMs
            lote["fechaRetiroLegible"] = fechaLegible
            lote["motivoRetiro"] = motivo
        }
    }

    /**
     * Arma el contador de mermas tras avanzar el correlativo.
     *
     * @param nuevoCorrelativo Correlativo ya avanzado en la transacción.
     * @return Mapa listo para guardar.
     */
    fun contadorMerma(nuevoCorrelativo: Long): Map<String, Any> = mapOf(
        "ultimoCorrelativo" to nuevoCorrelativo,
        "actualizadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Arma el documento oficial de merma por sucursal.
     *
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun documentoMerma(
        mermaNumero: String,
        farmaciaId: String,
        sucursalId: String,
        productoId: String,
        productoNombre: String,
        loteNumero: String,
        fechaVencimientoLote: String,
        cantidad: Double,
        costoUnitario: Double,
        costoTotal: Double,
        motivo: String,
        subtipo: String,
        usuarioEmail: String,
        usuarioNombre: String,
        usuarioRol: String = "",
        operacionId: String,
        huella: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to mermaNumero,
        "numero" to mermaNumero,
        "farmaciaId" to farmaciaId,
        "sucursalId" to sucursalId,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "loteNumero" to loteNumero,
        "fechaVencimientoLote" to fechaVencimientoLote,
        "cantidad" to cantidad,
        "costoUnitario" to costoUnitario,
        "costoTotal" to costoTotal,
        "motivo" to motivo,
        "subtipo" to subtipo,
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "usuarioRol" to usuarioRol.trim(),
        "operacionId" to operacionId,
        "huella" to huella,
        "fechaMs" to ahoraMs,
        "fechaLegible" to fechaLegible,
        "creadoEl" to FieldValue.serverTimestamp()
    )

    /**
     * Arma el kardex de una entrada no comercial.
     *
     * @param costoTotal Costo ya resuelto (unitario por cantidad).
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun kardexIngreso(
        movId: String,
        tipoLimpio: String,
        productoId: String,
        productoNombre: String,
        empaque: String,
        cantidad: Double,
        costoTotal: Double,
        costoUnitario: Double,
        loteNumero: String,
        vencimiento: String,
        esLoteExistente: Boolean,
        proveedorNombre: String,
        usuarioEmail: String,
        usuarioNombre: String,
        motivo: String,
        ahoraMs: Long,
        stockAnterior: Double = 0.0,
        stockResultante: Double = 0.0
    ): Map<String, Any> = mapOf(
        "id" to movId,
        "tipo" to "ENTRADA_AJUSTE_$tipoLimpio",
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "cantidad" to cantidad,
        "cantidadTotal" to cantidad,
        "cantidadComercial" to cantidad,
        "cantidadComprada" to 0.0,
        "bonificacionGratis" to 0.0,
        "costoTotal" to costoTotal,
        "costoUnitario" to costoUnitario,
        "loteNumero" to loteNumero,
        "vencimiento" to vencimiento,
        "esLoteExistente" to esLoteExistente,
        "proveedorNombre" to proveedorNombre,
        "facturaNumero" to "AJUSTE",
        "referenciaNumero" to when (tipoLimpio) {
            "INVENTARIO_INICIAL" -> "Inventario Inicial (+)"
            "CANJE" -> "Reposición de proveedor (+)"
            else -> "Ajuste (+)"
        },
        "condicionPago" to "",
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "pedidoId" to "",
        "origen" to "AJUSTE_INVENTARIO",
        "motivo" to motivo,
        "notas" to "Entrada no comercial ($tipoLimpio): $motivo",
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "stockAnterior" to stockAnterior,
        "stockResultante" to stockResultante
    )

    /**
     * Arma el kardex de una salida por ajuste.
     *
     * Las tres cantidades se guardan en negativo desde la cantidad positiva.
     *
     * @param tipoKardex Tipo ya resuelto según el ajuste.
     * @return Mapa listo para guardar.
     */
    @Suppress("LongParameterList")
    fun kardexSalida(
        movId: String,
        tipoKardex: String,
        tipoAjuste: String,
        productoId: String,
        productoNombre: String,
        empaque: String,
        cantidad: Double,
        costoUnitario: Double,
        costoTotal: Double,
        loteNumero: String,
        vencimiento: String,
        mermaNumero: String,
        usuarioEmail: String,
        usuarioNombre: String,
        motivo: String,
        ahoraMs: Long,
        stockAnterior: Double = 0.0,
        stockResultante: Double = 0.0
    ): Map<String, Any> = mapOf(
        "id" to movId,
        "tipo" to tipoKardex,
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "empaque" to empaque,
        "empaqueComercial" to empaque,
        "cantidad" to -cantidad,
        "cantidadTotal" to -cantidad,
        "cantidadComercial" to -cantidad,
        "costoUnitario" to costoUnitario,
        "costoTotal" to costoTotal,
        "loteNumero" to loteNumero,
        "vencimiento" to vencimiento,
        "referenciaNumero" to mermaNumero,
        "referenciaId" to mermaNumero,
        "usuarioEmail" to usuarioEmail,
        "usuarioNombre" to usuarioNombre,
        "pedidoId" to "",
        "origen" to "AJUSTE_INVENTARIO",
        "motivo" to motivo,
        "notas" to "Ajuste de salida ($tipoAjuste) $mermaNumero: $motivo",
        "fecha" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "stockAnterior" to stockAnterior,
        "stockResultante" to stockResultante
    )
}
