package com.app.administradorfarmadon.compras.saldoafavor.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import java.util.Locale

/**
 * Firebase del saldo a favor: leerlo y aplicarlo SIEMPRE dentro de la misma
 * transacción de la recepción (todo-o-nada, jamás duplicado).
 */
object SaldoAFavorFirestore {

    fun refSaldo(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        proveedorId: String
    ): DocumentReference =
        FarmadonPaths.sucursal(db, clienteId, sucursalId)
            .collection("proveedores")
            .document(proveedorId)

    /** Abono registrado en la factura cuando el saldo a favor se usa como pago. */
    fun crearAbonoSaldoAFavor(
        id: String,
        monto: Double,
        facturaNumero: String,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String
    ): Map<String, Any> = ContratoSaldoProveedor.crearAbonoCreditoFactura(
        id = "saldo-$id",
        monto = monto,
        facturaNumero = facturaNumero,
        numeroOperacion = "",
        motivo = motivo,
        notas = motivo,
        usuarioNombre = usuarioNombre,
        usuarioEmail = usuarioEmail,
        ahoraMs = ahoraMs,
        fechaLegible = fechaLegible
    )

    /**
     * Aplica el descuento dentro de la transacción: usa el saldo FRESCO leído en la
     * zona de lecturas de la operación (Firestore exige leer todo antes de escribir).
     * Si el llamador ya tiene la foto ([saldoSnapshot]), se valida contra ella; si no,
     * se lee aquí (válido solo si aún no hubo escrituras en la transacción).
     */
    fun aplicarEnTransaccion(
        tx: Transaction,
        refSaldo: DocumentReference,
        saldoAUsar: Double,
        facturaId: String,
        facturaNumero: String,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String,
        saldoSnapshot: com.google.firebase.firestore.DocumentSnapshot? = null,
        operacionId: String = ""
    ) {
        val snap = saldoSnapshot ?: tx.get(refSaldo)
        val saldoActual = snap.getDouble("saldoAFavor") ?: 0.0
        if (saldoAUsar > saldoActual + CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
            throw IllegalStateException(
                "El proveedor solo tiene " + String.format(Locale.US, "%.2f", saldoActual) +
                    " a favor; no puedes descontar " + String.format(Locale.US, "%.2f", saldoAUsar) +
                    ". Actualiza y vuelve a intentar."
            )
        }
        @Suppress("UNCHECKED_CAST")
        val historial = (snap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
        val idPrefix = if (operacionId.isNotBlank()) "uso-$operacionId" else "uso-" + java.util.UUID.randomUUID().toString()
        if (historial.any { ((it["id"] as? String) ?: "").startsWith(idPrefix) }) {
            // Ya aplicado previamente (idempotente)
            return
        }

        // Cálculo interno de crédito por nota para mantener trazabilidad (Fase 5)
        val creditosDisponibles = com.app.administradorfarmadon.compras.datos.handlers.SaldoProveedorHandler.obtenerCreditosDisponibles(historial)
        var saldoRestante = saldoAUsar
        val nuevosMovimientos = mutableListOf<Map<String, Any>>()

        for (nota in creditosDisponibles) {
            if (saldoRestante <= CalculoFinancieroFactura.TOLERANCIA_RESIDUO) break
            val aConsumir = minOf(saldoRestante, nota.montoDisponible)
            if (aConsumir > CalculoFinancieroFactura.TOLERANCIA_RESIDUO) {
                nuevosMovimientos.add(
                    ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                        id = "$idPrefix-${nota.creditoId}",
                        tipo = "SALDO_USADO_RECEPCION",
                        monto = aConsumir,
                        facturaId = facturaId,
                        facturaNumero = facturaNumero,
                        facturaOrigen = facturaNumero,
                        creditoId = nota.creditoId,
                        notaCreditoId = nota.notaCreditoId,
                        numeroDocumento = nota.numeroDocumento,
                        documento = nota.numeroDocumento.ifBlank { facturaNumero },
                        origenNota = nota.numeroDocumento,
                        motivo = motivo,
                        fechaLegible = fechaLegible,
                        fechaMs = ahoraMs,
                        usuarioNombre = usuarioNombre,
                        usuarioEmail = usuarioEmail
                    )
                )
                saldoRestante -= aConsumir
            }
        }

        if (saldoRestante > CalculoFinancieroFactura.TOLERANCIA_RESIDUO || nuevosMovimientos.isEmpty()) {
            val montoFinal = if (nuevosMovimientos.isEmpty()) saldoAUsar else Math.round(saldoRestante * 100.0) / 100.0
            nuevosMovimientos.add(
                ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                    id = if (nuevosMovimientos.isEmpty()) idPrefix else "$idPrefix-historico",
                    tipo = "SALDO_USADO_RECEPCION",
                    monto = montoFinal,
                    facturaId = facturaId,
                    facturaNumero = facturaNumero,
                    facturaOrigen = facturaNumero,
                    creditoId = "CREDITO_ANTERIOR",
                    notaCreditoId = "",
                    numeroDocumento = "Crédito anterior",
                    documento = "Crédito anterior",
                    origenNota = "Crédito anterior",
                    motivo = motivo,
                    fechaLegible = fechaLegible,
                    fechaMs = ahoraMs,
                    usuarioNombre = usuarioNombre,
                    usuarioEmail = usuarioEmail
                )
            )
        }

        historial.addAll(nuevosMovimientos)
        tx.update(
            refSaldo,
            mapOf(
                "saldoAFavor" to (saldoActual - saldoAUsar).coerceAtLeast(0.0),
                "historialSaldoAFavor" to historial,
                "actualizadoEl" to FieldValue.serverTimestamp()
            )
        )
    }


    /**
     * Registra un INGRESO al saldo a favor (ej: anulación de factura ya pagada donde
     * el proveedor queda debiendo): relee el saldo fresco dentro de la transacción,
     * suma el monto y deja historial con justificación (factura, quién, cuándo, motivo).
     *
     * @param facturaId Documento de la factura que originó el ingreso, para que el
     *   movimiento se pueda abrir desde el historial del proveedor (trazabilidad R3, R25).
     */
    fun registrarIngresoEnTransaccion(
        tx: Transaction,
        refSaldo: DocumentReference,
        monto: Double,
        tipo: String,
        documento: String,
        motivo: String,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        fechaLegible: String,
        facturaId: String = "",
        saldoSnapshot: com.google.firebase.firestore.DocumentSnapshot? = null
    ) {
        if (monto <= 0.0) return
        val snap = saldoSnapshot ?: tx.get(refSaldo)
        val saldoActual = snap.getDouble("saldoAFavor") ?: 0.0
        @Suppress("UNCHECKED_CAST")
        val historial = (snap.get("historialSaldoAFavor") as? List<Map<String, Any>>)?.toMutableList() ?: mutableListOf()
        val cId = if (documento.isNotBlank()) "ANULACION-${documento.trim().uppercase()}" else "ingreso-" + java.util.UUID.randomUUID().toString()
        val numDoc = if (documento.isNotBlank()) "Anulación $documento" else "Ingreso saldo"
        val docLimpio = documento.trim().uppercase()
        historial.add(
            ContratoSaldoProveedor.crearMovimientoHistorialSaldo(
                id = "ingreso-" + java.util.UUID.randomUUID().toString(),
                tipo = tipo,
                monto = monto,
                facturaId = facturaId,
                facturaNumero = docLimpio,
                facturaOrigen = docLimpio,
                creditoId = cId,
                notaCreditoId = "",
                numeroDocumento = numDoc,
                documento = docLimpio,
                origenNota = numDoc,
                motivo = motivo.trim(),
                fechaLegible = fechaLegible,
                fechaMs = ahoraMs,
                usuarioNombre = usuarioNombre,
                usuarioEmail = usuarioEmail
            )
        )
        tx.update(
            refSaldo,
            mapOf(
                "saldoAFavor" to saldoActual + monto,
                "historialSaldoAFavor" to historial,
                "actualizadoEl" to FieldValue.serverTimestamp()
            )
        )
    }
}
