package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.datos.AnexarFacturaPedidoRepository
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para AnexarFactura (R1, R3, R14).
 * Asocia un comprobante fiscal formal a una orden de compra previamente recibida sin factura,
 * garantizando persistencia atómica y registro durable.
 */
internal object AnexarFacturaHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.AnexarFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.pedidoId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del pedido es obligatorio."),
                "El ID del pedido es obligatorio."
            )
        }
        val numLimpio = cmd.numeroFactura.trim().uppercase()
        if (numLimpio.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(numLimpio)) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("Escribe el número real del comprobante."),
                "Escribe el número real del comprobante que llegó."
            )
        }
        if (cmd.montoTotal <= 0.0) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El total del comprobante debe ser mayor a 0."),
                "El total del comprobante debe ser mayor a 0."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "ANEXAR_FACTURA",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "pedidoId" to cmd.pedidoId,
                "numeroFactura" to numLimpio,
                "montoTotal" to cmd.montoTotal,
                "causaDiferencia" to cmd.causaDiferencia,
                "condicionPago" to cmd.condicionPago,
                "fechaVencimientoPago" to cmd.fechaVencimientoPago,
                "fechaEmisionPapel" to cmd.fechaEmisionPapel,
                "metodoPago" to cmd.metodoPago,
                "numeroComprobantePago" to cmd.numeroComprobantePago
            )
        )

        val res = AnexarFacturaPedidoRepository(db).anexarFacturaAOrden(
            pedidoId = cmd.pedidoId,
            numeroFactura = cmd.numeroFactura,
            montoTotal = cmd.montoTotal,
            causaDiferencia = cmd.causaDiferencia,
            condicionPago = cmd.condicionPago,
            fechaVencimientoPago = cmd.fechaVencimientoPago,
            fechaEmisionPapel = cmd.fechaEmisionPapel,
            metodoPago = cmd.metodoPago,
            numeroOperacionPago = cmd.numeroComprobantePago,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            farmaciaIdParam = cmd.farmaciaId,
            sucursalIdParam = cmd.sucursalId,
            opRef = opRef,
            journalData = journalData,
            huellaEsperada = huella
        )

        return res.fold(
            onSuccess = { it },
            onFailure = { e ->
                val msg = e.message.orEmpty()
                if (msg.contains("mismo ID pero distinto contenido", ignoreCase = true)) {
                    ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                } else {
                    ClasificadorErrorFirestore.clasificar(
                        e = (e as? Exception) ?: Exception(e),
                        mensajeFallbackPermanente = "Error al anexar factura.",
                        mensajeFallbackReintentable = "Error de conexión al anexar factura."
                    )
                }
            }
        )
    }
}
