package com.app.administradorfarmadon.compras.saldoafavor.datos

import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.google.firebase.firestore.FieldValue

/**
 * Contrato canónico e inmutable para las operaciones y movimientos de saldo a favor
 * de proveedores (R25 - Modelo Padre-Hijos / SSOT / Cero Huérfanos).
 *
 * Centraliza la creación de mapas Firestore para:
 * 1. Movimientos en el sub-árbol `historialSaldoAFavor` del proveedor, estandarizando
 *    las claves de trazabilidad (`facturaId`, `facturaNumero`, `facturaOrigen`, `creditoId`,
 *    `notaCreditoId`, `numeroDocumento`, `documento`, `origenNota`) para eliminar discrepancias.
 * 2. Abonos de facturas pagados con crédito/saldo a favor del proveedor.
 * 3. Registros de auditoría / journals en `operaciones_compras`.
 */
object ContratoSaldoProveedor {

    /**
     * Construye de manera canónica el mapa inmutable para un movimiento dentro de
     * `historialSaldoAFavor` del proveedor en Firestore.
     *
     * Garantiza que todas las claves esperadas por la capa de lectura contable
     * (`mapearMovimientoHistorial`) estén siempre presentes con valores coherentes.
     *
     * @param id Identificador único del movimiento (idempotente o uuid).
     * @param tipo Tipo contable del movimiento (ej. SALDO_A_FAVOR_NOTA_CREDITO, USO_CREDITO_FACTURA,
     *             SALDO_USADO_RECEPCION, REEMBOLSO_CREDITO, SALDO_COBRADO_EFECTIVO, SALDO_DECLARADO_PERDIDO).
     * @param monto Importe del movimiento en moneda local.
     * @param facturaId ID del documento de factura en Firestore (o vacío si no aplica).
     * @param facturaNumero Número impreso o fiscal de la factura (o vacío).
     * @param facturaOrigen Referencia o número de factura de origen para trazabilidad.
     * @param creditoId ID de la nota o evento que originó el crédito disponible.
     * @param notaCreditoId Identificador único del registro de la nota de crédito.
     * @param numeroDocumento Número de comprobante / documento de la nota o soporte.
     * @param documento Documento de respaldo general (nota o factura).
     * @param origenNota Descripción o número de origen de la nota.
     * @param motivo Justificación o detalle de la operación.
     * @param fechaLegible Fecha en formato legible para auditoría (dd/MM/yyyy HH:mm).
     * @param fechaMs Timestamp unix en milisegundos del momento de la operación.
     * @param usuarioNombre Nombre del usuario que ejecutó la acción.
     * @param usuarioEmail Correo electrónico del usuario para trazabilidad.
     * @param creditoAnterior Saldo a favor previo al movimiento (si aplica).
     * @param creditoNuevo Saldo a favor resultante tras el movimiento (si aplica).
     * @return Mapa inmutable listo para añadirse a `historialSaldoAFavor`.
     */
    fun crearMovimientoHistorialSaldo(
        id: String,
        tipo: String,
        monto: Double,
        facturaId: String = "",
        facturaNumero: String = "",
        facturaOrigen: String = facturaNumero,
        creditoId: String = "",
        notaCreditoId: String = "",
        numeroDocumento: String = "",
        documento: String = numeroDocumento.ifBlank { facturaNumero },
        origenNota: String = numeroDocumento,
        motivo: String = "",
        fechaLegible: String,
        fechaMs: Long,
        usuarioNombre: String,
        usuarioEmail: String,
        creditoAnterior: Double? = null,
        creditoNuevo: Double? = null
    ): Map<String, Any> {
        val mapa = mutableMapOf<String, Any>(
            "id" to id,
            "tipo" to tipo,
            "monto" to Math.round(monto * 100.0) / 100.0,
            "facturaId" to facturaId,
            "facturaNumero" to facturaNumero,
            "facturaOrigen" to facturaOrigen,
            "creditoId" to creditoId,
            "notaCreditoId" to notaCreditoId,
            "numeroDocumento" to numeroDocumento,
            "documento" to documento,
            "origenNota" to origenNota,
            "motivo" to motivo.trim(),
            "fechaLegible" to fechaLegible,
            "fechaMs" to fechaMs,
            "usuarioNombre" to usuarioNombre.ifBlank { "Administración" },
            "usuarioEmail" to usuarioEmail
        )
        if (creditoAnterior != null) {
            mapa["creditoAnterior"] = creditoAnterior
        }
        if (creditoNuevo != null) {
            mapa["creditoNuevo"] = creditoNuevo
        }
        return mapa.toMap()
    }

    /**
     * Construye de manera canónica el mapa de un abono dentro de la factura (`abonos`)
     * cuando se utiliza crédito o saldo a favor del proveedor como medio de pago.
     *
     * @param id Identificador único del abono (ej. "abono-credito-$opId" o "saldo-$id").
     * @param monto Importe cubierto con crédito del proveedor.
     * @param facturaNumero Número de la factura destino para auditoría.
     * @param numeroOperacion Referencia a las notas o soportes que financian el abono.
     * @param motivo Justificación contable del abono.
     * @param notas Comentarios adicionales de la operación.
     * @param usuarioNombre Nombre del operador.
     * @param usuarioEmail Correo del operador.
     * @param ahoraMs Timestamp en milisegundos.
     * @param fechaLegible Fecha en formato legible.
     * @return Mapa de abono listo para Firestore con huella de integridad generada.
     */
    fun crearAbonoCreditoFactura(
        id: String,
        monto: Double,
        facturaNumero: String,
        numeroOperacion: String = "",
        motivo: String = "Crédito de proveedor aplicado",
        notas: String = motivo,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> {
        val metodoPago = CalculoFinancieroFactura.METODO_CREDITO_PROVEEDOR
        val usuarioFinal = usuarioNombre.ifBlank { "Administración" }
        val montoRedondeado = Math.round(monto * 100.0) / 100.0

        return mapOf(
            "id" to id,
            "fechaLegible" to fechaLegible,
            "fechaMs" to ahoraMs,
            "monto" to montoRedondeado,
            "metodoPago" to metodoPago,
            "numeroOperacion" to numeroOperacion,
            "pagos" to listOf(
                mapOf(
                    "metodoPago" to metodoPago,
                    "monto" to montoRedondeado,
                    "numeroOperacion" to numeroOperacion
                )
            ),
            "usuarioNombre" to usuarioFinal,
            "usuarioEmail" to usuarioEmail,
            "motivo" to motivo,
            "facturaNumero" to facturaNumero,
            "notas" to notas,
            "anulado" to false,
            "huella" to CalculoFinancieroFactura.generarHuellaAbono(
                monto = montoRedondeado,
                metodoPago = metodoPago,
                numeroOperacion = numeroOperacion,
                pagos = listOf(PagoDetalle(metodoPago = metodoPago, monto = montoRedondeado)),
                usuarioEmail = usuarioEmail,
                notas = notas
            )
        )
    }

    /**
     * Construye el mapa durable de auditoría (journal) en `operaciones_compras`
     * para la aplicación de crédito a una factura.
     */
    fun crearJournalAplicarCredito(
        cmd: ComandoOperacionCompras.AplicarCreditoFactura,
        huella: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to cmd.operacionId,
        "tipo" to "APLICAR_CREDITO_FACTURA",
        "farmaciaId" to cmd.farmaciaId,
        "sucursalId" to cmd.sucursalId,
        "proveedorId" to cmd.proveedorId,
        "facturaDestinoId" to cmd.facturaDestinoId,
        "montoTotal" to cmd.montoTotal,
        "consumosNotas" to cmd.consumosNotas.map {
            mapOf(
                "creditoId" to it.creditoId,
                "notaCreditoId" to it.notaCreditoId,
                "numeroDocumento" to it.numeroDocumento,
                "monto" to it.monto
            )
        },
        "notas" to cmd.notas.trim(),
        "huella" to huella,
        "usuarioEmail" to cmd.usuarioEmail,
        "usuarioNombre" to cmd.usuarioNombre,
        "creadoEl" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "fechaLegible" to fechaLegible
    )

    /**
     * Construye el mapa durable de auditoría (journal) en `operaciones_compras`
     * para el registro de reembolso de crédito.
     */
    fun crearJournalReembolso(
        cmd: ComandoOperacionCompras.RegistrarReembolsoSaldo,
        huella: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to cmd.operacionId,
        "tipo" to "REGISTRAR_REEMBOLSO",
        "farmaciaId" to cmd.farmaciaId,
        "sucursalId" to cmd.sucursalId,
        "proveedorId" to cmd.proveedorId,
        "monto" to cmd.montoTotal,
        "comprobante" to cmd.comprobante.trim().uppercase(),
        "motivo" to cmd.motivo.trim(),
        "consumosNotas" to cmd.consumosNotas.map {
            mapOf(
                "creditoId" to it.creditoId,
                "notaCreditoId" to it.notaCreditoId,
                "numeroDocumento" to it.numeroDocumento,
                "monto" to it.monto
            )
        },
        "huella" to huella,
        "usuarioEmail" to cmd.usuarioEmail,
        "usuarioNombre" to cmd.usuarioNombre,
        "notaCaja" to "Registro administrativo de reembolso. No ingresa automáticamente a Caja.",
        "creadoEl" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "fechaLegible" to fechaLegible
    )

    /**
     * Construye el mapa durable de auditoría (journal) en `operaciones_compras`
     * para la declaración de pérdida de saldo.
     */
    fun crearJournalDeclararPerdida(
        cmd: ComandoOperacionCompras.DeclararPerdidaSaldo,
        huella: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = mapOf(
        "id" to cmd.operacionId,
        "tipo" to "DECLARAR_PERDIDA_SALDO",
        "farmaciaId" to cmd.farmaciaId,
        "sucursalId" to cmd.sucursalId,
        "proveedorId" to cmd.proveedorId,
        "monto" to cmd.montoTotal,
        "motivo" to cmd.motivo.trim(),
        "consumosNotas" to cmd.consumosNotas.map {
            mapOf(
                "creditoId" to it.creditoId,
                "notaCreditoId" to it.notaCreditoId,
                "numeroDocumento" to it.numeroDocumento,
                "monto" to it.monto
            )
        },
        "huella" to huella,
        "usuarioEmail" to cmd.usuarioEmail,
        "usuarioNombre" to cmd.usuarioNombre,
        "creadoEl" to FieldValue.serverTimestamp(),
        "fechaMs" to ahoraMs,
        "fechaLegible" to fechaLegible
    )
}
