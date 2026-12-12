package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.datos.AnulacionFacturaRepository
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para AnularFactura (R1, R3, R14).
 * Canaliza la anulación de facturas formales con registro durable en operaciones_compras.
 */
internal object AnulacionFacturaHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.AnularFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID de la factura es obligatorio."),
                "El ID de la factura es obligatorio."
            )
        }
        if (cmd.motivo.trim().length < 5) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El motivo de anulación debe tener al menos 5 caracteres."),
                "El motivo de anulación debe tener al menos 5 caracteres."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "ANULAR_FACTURA",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "facturaId" to cmd.facturaId,
                "motivo" to cmd.motivo.trim(),
                "conDevolucion" to cmd.conDevolucion,
                "respuestaPlata" to cmd.respuestaPlata,
                "metodoDevolucion" to cmd.metodoDevolucion,
                "referenciaDevolucion" to cmd.referenciaDevolucion
            )
        )

        // Ejecutar anulación atómica mediante IngresoMercaderiaRepository
        val res = AnulacionFacturaRepository(db).anularFactura(
            facturaId = cmd.facturaId,
            motivo = cmd.motivo.trim(),
            conDevolucion = cmd.conDevolucion,
            devolverRetenidas = cmd.devolverRetenidas,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            respuestaPlata = cmd.respuestaPlata,
            metodoDevolucion = cmd.metodoDevolucion,
            referenciaDevolucion = cmd.referenciaDevolucion,
            farmaciaIdParam = cmd.farmaciaId,
            sucursalIdParam = cmd.sucursalId,
            opRef = opRef,
            journalData = journalData,
            huellaEsperada = huella
        )

        return res.fold(
            onSuccess = { resAnul ->
                if (resAnul.yaAplicada) {
                    return@fold ResultadoOperacionFinanciera.YaAplicada("La factura ya estaba anulada; no se anuló de nuevo.")
                }

                val recordatorioCaja = if (cmd.respuestaPlata == "DEVOLUCION_RECIBIDA" &&
                    cmd.metodoDevolucion.equals("Efectivo", ignoreCase = true)
                ) {
                    " Registra el INGRESO en Caja para que el arqueo cuadre."
                } else ""

                // Sin devolución física, la mercadería sigue en estante y la orden vuelve a
                // estar pendiente del papel: se dice el siguiente paso, no se deja en el aire.
                val pasoComprobante = if (resAnul.ordenEsperaComprobante) {
                    " La orden quedó esperando el comprobante correcto: regístralo desde Historial, en esa orden, con «Registrar comprobante»."
                } else ""

                val mensajeDevolucion = if (cmd.conDevolucion) {
                    if (resAnul.totalDevueltoFisico <= 0.001 && resAnul.totalYaVendido > 0.001) {
                        "Se anuló la factura pero no se devolvió stock al proveedor porque las ${resAnul.totalYaVendido.toInt()} unidades ya fueron vendidas.$recordatorioCaja"
                    } else if (resAnul.totalYaVendido > 0.001) {
                        "Factura anulada. Se devolvieron ${resAnul.totalDevueltoFisico.toInt()} unidades al proveedor (${resAnul.totalYaVendido.toInt()} ya vendidas en mostrador se quedaron).$recordatorioCaja"
                    } else {
                        "Factura anulada. El papel, el estante y la plata quedaron escritos.$recordatorioCaja"
                    }
                } else {
                    "Factura anulada. El papel y la plata quedaron escritos (sin devolución física).$recordatorioCaja$pasoComprobante"
                }

                ResultadoOperacionFinanciera.Aplicada(mensajeDevolucion.trim())
            },
            onFailure = { e ->
                val msg = e.message.orEmpty()
                if (msg.contains("mismo ID pero distinto contenido", ignoreCase = true)) {
                    ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                } else if (msg.contains("ya está anulada", ignoreCase = true)) {
                    ResultadoOperacionFinanciera.YaAplicada("La factura ya había sido anulada (por esta operación o por otro usuario). Nada cambió.")
                } else {
                    ClasificadorErrorFirestore.clasificar(
                        e = (e as? Exception) ?: Exception(e),
                        mensajeFallbackPermanente = "Error al anular la factura.",
                        mensajeFallbackReintentable = "Error de conexión al anular la factura."
                    )
                }
            }
        )
    }
}
