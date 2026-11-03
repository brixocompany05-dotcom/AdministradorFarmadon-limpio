package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.google.firebase.Timestamp

/**
 * Representa un abono parcial o pago registrado contra una factura comercial de compra.
 */
data class AbonoFactura(
    val id: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val monto: Double = 0.0,
    val metodoPago: String = "", // Método REAL con el que se pagó; vacío = aún no se pagó (jamás un valor decorativo)
    val numeroOperacion: String = "",
    // PAGO MIXTO: un abono puede dividirse en varios métodos reales.
    // Ej: S/400 en Efectivo + S/400 por Yape. La suma de pagos SIEMPRE == monto.
    val pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle> = emptyList(),
    val usuarioNombre: String = "",
    val usuarioEmail: String = "",
    val notas: String = "",
    // ANULACIÓN CONSERVADORA: un abono jamás se borra; si se anula queda marcado
    // con quién, cuándo y motivo, y deja de contar para el saldo. El rastro permanece.
    val anulado: Boolean = false,
    val anuladoPorNombre: String = "",
    val anuladoPorEmail: String = "",
    val anuladoElLegible: String = "",
    val motivoAnulacion: String = "",
    val huella: String = ""
)

/**
 * Respuesta del dueño sobre la plata ya pagada de una factura anulada (R1/R3: la plata
 * jamás queda a medias). Se escribe SIEMPRE en la factura anulada cuando hubo pagos.
 */
data class RespuestaPlataAnulacion(
    val decision: String = "", // "SALDO_A_FAVOR" | "DEVOLUCION_RECIBIDA" | "PERDIDA"
    val monto: Double = 0.0,
    val metodoDevolucion: String = "",
    val referenciaDevolucion: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val usuarioNombre: String = "",
    val usuarioEmail: String = ""
)

/**
 * Nota de crédito / ajuste del total de una factura (mercadería facturada que nunca llegó,
 * o que llegó incompleta). Historial append-only: se reduce el total del papel SOLO con
 * un documento real del proveedor (número, motivo, quién, cuándo). Jamás en silencio.
 */
data class AjusteFactura(
    val id: String = "",
    val tipo: String = "NOTA_CREDITO",
    val numeroDocumento: String = "",
    val monto: Double = 0.0,
    val motivo: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L,
    val usuarioNombre: String = "",
    val usuarioEmail: String = "",
    val productoId: String = "",
    val productoNombre: String = "",
    val loteNumero: String = "",
    val cantidad: Double = 0.0,
    val huella: String = ""
)


/**
 * Marca de conciliación: alguien con autorización vio la diferencia de esta
 * factura y se hizo responsable (nombre y fecha). Un solo slot: la última
 * revisión vigente es la que vale; el historial vive en operaciones_compras.
 */
data class RevisionConciliacion(
    val revisadoPorNombre: String = "",
    val revisadoPorEmail: String = "",
    val fechaLegible: String = "",
    val fechaMs: Long = 0L
)


/**
 * Modelo Contable de Factura General de Compra Multi-Producto (Cuentas por Pagar).
 * Representa el documento comercial de compra emitido por un proveedor o distribuidor.
 */
data class FacturaCompra(
    val id: String = "",
    val numeroFactura: String = "",
    val proveedorId: String = "",
    val proveedorNombre: String = "",
    val rucProveedor: String = "",
    val condicionPago: String = "Contado",
    val fechaVencimientoPago: String = "",
    val estadoPago: String = "PENDIENTE", // "PENDIENTE" | "ABONO PARCIAL" | "PAGADA" | "CUBIERTA POR CRÉDITO" | "CUBIERTA POR NC" | "ANULADA"
    val montoTotal: Double = 0.0,
    val montoAcumulado: Double = 0.0,
    val montoPagado: Double = 0.0,
    val abonos: List<AbonoFactura> = emptyList(),
    val items: List<ItemFacturaCompra> = emptyList(),
    val usuarioRegistroEmail: String = "",
    val notas: String = "",
    val fechaRegistro: String = "",
    // ── ESTRUCTURA DE COMPROBANTE DE COMPRA (SUNAT / CONTABILIDAD DE PAPEL) ──
    val tipoDoc: String = "FACTURA", // "FACTURA" | "BOLETA" | "GUIA" | "S/C"
    val serie: String = "",
    val correlativo: String = "",
    val montoBase: Double = 0.0,
    val montoIgv: Double = 0.0,
    val fechaEmision: String = "",
    // ── AJUSTES POR NOTA DE CRÉDITO: el papel se reduce con documento, jamás en silencio ──
    val ajustesFactura: List<AjusteFactura> = emptyList(),
    // ── ANULACIÓN (el papel jamás se borra: se anula con quién, cuándo y por qué) ──
    val motivoAnulacion: String = "",
    val anuladoPorEmail: String = "",
    val anuladoPorNombre: String = "",
    val anuladoElLegible: String = "",
    val anulacionPlata: RespuestaPlataAnulacion? = null,
    val sucursalId: String = "",
    val farmaciaId: String = "",
    val pedidoId: String = "",
    val pedidoNumeroOrden: String = "",
    // Conciliación de diferencias (Fase 3): null = pendiente de mirar.
    val revision: RevisionConciliacion? = null,
    val creadoElTimestamp: Timestamp? = null
) {
    companion object {
        /** Tasa estimada solo cuando el papel del proveedor no trae base desglosada. Ver getter. */
        const val TASA_ESTIMADA_LEGADO: Double = 18.0
    }

    val esContado: Boolean
        get() = condicionPago.contains("Contado", ignoreCase = true)

    /** Una sola verdad: anulada se consulta aquí, jamás comparando strings sueltos. */
    val esAnulada: Boolean
        get() = estadoPago.equals("ANULADA", ignoreCase = true)

    /** El total que dice el PAPEL (inmutable por sí solo; solo baja con nota de crédito documentada). */
    val totalPapel: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularTotalPapel(
            montoTotal = montoTotal,
            montoAcumulado = montoAcumulado,
            itemsCostoTotal = items.sumOf { it.costoTotal }
        )

    /** Suma de notas de crédito registradas contra esta factura. */
    val totalAjustes: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularTotalAjustes(
            ajustesMontos = ajustesFactura.map { it.monto }
        )

    /** Lo que realmente se debe: total del papel menos notas de crédito. */
    val totalEfectivo: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularTotalEfectivo(
            totalPapel = totalPapel,
            totalAjustes = totalAjustes
        )

    val totalAbonadoReal: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularTotalAbonadoVigente(
            abonos = abonos,
            montoPagadoFallback = montoPagado
        )

    val saldoPendienteReal: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularSaldoPendiente(
            totalEfectivo = totalEfectivo,
            totalAbonadoVigente = totalAbonadoReal,
            esAnulada = esAnulada
        )

    val excesoPagadoReal: Double
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.calcularExcesoPagado(
            totalEfectivo = totalEfectivo,
            totalAbonadoVigente = totalAbonadoReal
        )

    val desglosePagos: com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.DesglosePagosFactura
        get() = com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura.desglosarPagos(abonos, montoPagado)

    val dineroRealPagado: Double
        get() = desglosePagos.dineroReal

    val creditoProveedorAplicado: Double
        get() = desglosePagos.creditoAplicado

    val esCubiertaPorNotaCredito: Boolean
        get() = estadoPago.equals("CUBIERTA POR NC", ignoreCase = true) ||
                (!esAnulada && totalPapel > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS && totalAjustes >= (totalPapel - CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) && totalAbonadoReal <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS)

    val esCubiertaPorCredito: Boolean
        get() = estadoPago.equals("CUBIERTA POR CRÉDITO", ignoreCase = true) ||
                (!esAnulada && saldoPendienteReal <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS && creditoProveedorAplicado >= (totalEfectivo - CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) && dineroRealPagado <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS && totalEfectivo > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS)

    val esTotalmentePagada: Boolean
        get() = !esAnulada && (estadoPago.equals("PAGADA", ignoreCase = true) || ((totalPapel > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS || totalAbonadoReal > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) && saldoPendienteReal <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS))

    /**
     * Estimación de base cuando el papel del proveedor no la trae desglosada.
     * LEGADO explícito (no silencioso): el comprobante del proveedor es de un tercero
     * y aún no captura su tasa al recepcionar. TODO(Pais): usar la tasa del documento
     * proveedor cuando la recepción la registre; hoy equivale a la tasa PE vigente.
     */
    val montoBaseCalculado: Double
        get() = if (montoBase > 0) montoBase else MonedaHelper.redondearMoneda(totalEfectivo / (1.0 + TASA_ESTIMADA_LEGADO / 100.0))

    val montoIgvCalculado: Double
        get() = if (montoIgv > 0) montoIgv else MonedaHelper.redondearMoneda(totalEfectivo - montoBaseCalculado)

    /** Plata real ya pagada al proveedor por esta factura (contado invertido o abonos de crédito). */
    val plataPagadaEnFactura: Double
        get() = totalAbonadoReal.coerceAtLeast(0.0)
}

data class ItemFacturaCompra(
    val productoId: String = "",
    val productoNombre: String = "",
    val empaque: String = "Caja",
    val loteNumero: String = "",
    val vencimiento: String = "",
    val cantidadTotal: Double = 0.0,
    val cantidadComprada: Double = 0.0,
    val bonificacionGratis: Double = 0.0,
    val costoTotal: Double = 0.0,
    val costoUnitario: Double = 0.0
)

/**
 * Representa un documento de factura que no se pudo parsear correctamente por datos corruptos o inesperados.
 * Se mantiene en memoria para visibilidad del usuario ("Revisar (N)").
 */
data class DocumentoConError(
    val id: String = "",
    val motivo: String = "",
    val fecha: String = ""
)

