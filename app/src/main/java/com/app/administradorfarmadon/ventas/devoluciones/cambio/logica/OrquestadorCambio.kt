package com.app.administradorfarmadon.ventas.devoluciones.cambio.logica

import android.util.Log
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.logica.IdsVentas
import com.app.administradorfarmadon.ventas.compartido.modelo.CambioRegistrado
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.nuevaventa.cobro.logica.GestorCobroPos

/**
 * ORQUESTADOR DEL ACTO DE CAMBIO — capa lógica.
 * Coordina Nota de Crédito + Boleta nueva vinculadas en ese orden.
 */
class OrquestadorCambio(
    private val ventasRepository: VentasRepository
) {

    companion object {
        private const val TAG = "OrquestadorCambio"
    }

    suspend fun ejecutar(
        ventaId: String,
        itemsADevolver: List<ItemDevolucionParam>,
        motivoDevolucion: String,
        metodoReembolso: String,
        idemDevolucion: String,
        itemsNuevos: List<ItemVenta>,
        clienteNuevo: ClienteDeVenta = ClienteDeVenta(),
        pagosNuevos: List<PagoVenta>,
        idemVentaNueva: String,
        confirmoRecetaNueva: Boolean = false,
        recetaVerificadaPorNueva: String = "",
        recetaVerificadaEnMsNueva: Long = 0L
    ): Result<CambioRegistrado> {
        val ventaNuevaIdPrevisto = IdsVentas.normalizarIdVenta(idemVentaNueva)

        val resDev = ventasRepository.registrarDevolucion(
            ventaId = ventaId,
            itemsADevolver = itemsADevolver,
            motivo = motivoDevolucion,
            metodoReembolso = metodoReembolso,
            idempotenciaId = idemDevolucion,
            ventaNuevaId = ventaNuevaIdPrevisto
        )
        val devolucion = resDev.getOrNull()
            ?: return Result.failure(resDev.exceptionOrNull() ?: IllegalStateException("No se pudo emitir la nota de crédito del cambio."))

        val resVenta = GestorCobroPos.procesarCobro(
            ventasRepository = ventasRepository,
            items = itemsNuevos,
            cliente = clienteNuevo,
            pagos = pagosNuevos,
            descuento = 0.0,
            confirmoReceta = confirmoRecetaNueva,
            recetaVerificadaPor = recetaVerificadaPorNueva,
            recetaVerificadaEnMs = recetaVerificadaEnMsNueva,
            idempotenciaId = idemVentaNueva,
            origenCambioId = devolucion.id,
            origenCambioNumero = devolucion.numeroCompleto
        )
        val ventaNueva = resVenta.getOrNull()?.venta
        return if (ventaNueva != null) {
            Result.success(CambioRegistrado(devolucion = devolucion, ventaNueva = ventaNueva))
        } else {
            val msg = resVenta.exceptionOrNull()?.message ?: "No se pudo registrar la venta nueva del cambio."
            Log.w(TAG, "Cambio parcial: NC ${devolucion.numeroCompleto} emitida, venta pendiente: $msg")
            Result.success(
                CambioRegistrado(
                    devolucion = devolucion,
                    ventaNueva = null,
                    errorVentaPendiente = msg
                )
            )
        }
    }

    suspend fun completarVenta(
        devolucionId: String,
        devolucionNumero: String,
        itemsNuevos: List<ItemVenta>,
        clienteNuevo: ClienteDeVenta = ClienteDeVenta(),
        pagosNuevos: List<PagoVenta>,
        idemVentaNueva: String,
        confirmoRecetaNueva: Boolean = false,
        recetaVerificadaPorNueva: String = "",
        recetaVerificadaEnMsNueva: Long = 0L
    ): Result<Venta> {
        return GestorCobroPos.procesarCobro(
            ventasRepository = ventasRepository,
            items = itemsNuevos,
            cliente = clienteNuevo,
            pagos = pagosNuevos,
            descuento = 0.0,
            confirmoReceta = confirmoRecetaNueva,
            recetaVerificadaPor = recetaVerificadaPorNueva,
            recetaVerificadaEnMs = recetaVerificadaEnMsNueva,
            idempotenciaId = idemVentaNueva,
            origenCambioId = devolucionId,
            origenCambioNumero = devolucionNumero
        ).map { it.venta }
    }
}
