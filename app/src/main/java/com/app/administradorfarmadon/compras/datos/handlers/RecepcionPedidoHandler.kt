package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.datos.IngresoMercaderiaRepository
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para RecepcionPedido (R1, R3, R14).
 * Asienta la recepción de mercadería contra un pedido de compra en una transacción atómica
 * multidocumento y deja constancia en operaciones_compras.
 */
internal object RecepcionPedidoHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.RecepcionPedido,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.pedidoId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("El ID del pedido es obligatorio."),
                "El ID del pedido es obligatorio."
            )
        }
        if (cmd.items.none { it.cantidadTotal > 0 }) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("No llegaron unidades en esta recepción."),
                "No llegaron unidades en esta recepción."
            )
        }

        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val fechaLegible = sdf.format(Date(ahoraMs))

        // 1. Verificación previa en operaciones_compras
        try {
            val opSnap = opRef.get().await()
            if (opSnap.exists()) {
                val huellaOp = opSnap.getString("huella").orEmpty()
                return if (huellaOp == huella) {
                    ResultadoOperacionFinanciera.YaAplicada("La recepción ya estaba asentada; no se duplicó.")
                } else {
                    ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                }
            }
        } catch (e: Exception) {
            return ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al verificar el estado de la recepción.",
                mensajeFallbackReintentable = "Error de conexión al verificar el estado de la recepción."
            )
        }

        // 2. Ejecutar ingreso de mercadería en IngresoMercaderiaRepository (atómico junto con journal)
        val res = IngresoMercaderiaRepository(db).ingresar(
            pedidoId = cmd.pedidoId,
            numeroFactura = cmd.numeroFactura,
            condicionPago = cmd.condicionPago,
            fechaVencimientoPago = cmd.fechaVencimientoPago,
            fechaEmisionPapel = cmd.fechaEmisionPapel,
            montoFactura = cmd.montoFactura,
            montoPagadoEnRecepcion = cmd.montoPagadoEnRecepcion,
            metodoPago = cmd.metodoPago,
            pagosRecepcion = cmd.pagosRecepcion,
            saldoAFavorUsado = cmd.saldoAFavorUsado,
            items = cmd.items,
            cerrarConAjuste = cmd.cerrarConAjuste,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            terminalIdParam = cmd.posTerminalId,
            idempotenciaId = cmd.operacionId,
            notasActa = cmd.notasActa,
            causaDiferencia = cmd.causaDiferencia,
            detalleDiferencia = cmd.detalleDiferencia,
            faltantesDescartados = cmd.faltantesDescartados,
            versionPedidoAlAbrir = cmd.versionPedidoAlAbrir,
            farmaciaIdParam = cmd.farmaciaId,
            sucursalIdParam = cmd.sucursalId,
            huella = huella
        )

        return res.fold(
            onSuccess = { ingresoRes ->
                if (!ingresoRes.fueNuevo) {
                    ResultadoOperacionFinanciera.YaAplicada("La recepción ya estaba asentada; no se duplicó.")
                } else {
                    ResultadoOperacionFinanciera.Aplicada("Recepción de mercadería asentada con éxito. Comprobante: ${ingresoRes.numeroComprobanteFinal}")
                }
            },
            onFailure = { e ->
                val msg = e.message.orEmpty()
                if (msg.contains("distinto contenido", ignoreCase = true) || msg.contains("Conflicto", ignoreCase = true)) {
                    ResultadoOperacionFinanciera.Conflicto(msg)
                } else {
                    ClasificadorErrorFirestore.clasificar(
                        e = (e as? Exception) ?: Exception(e),
                        mensajeFallbackPermanente = "Error al asentar la recepción.",
                        mensajeFallbackReintentable = "Error de conexión al asentar la recepción."
                    )
                }
            }
        )
    }
}
