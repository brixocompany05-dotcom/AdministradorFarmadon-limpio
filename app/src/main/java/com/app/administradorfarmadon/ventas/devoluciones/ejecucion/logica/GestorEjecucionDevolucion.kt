package com.app.administradorfarmadon.ventas.devoluciones.ejecucion.logica

import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CambioRegistrado
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemDevolucionParam
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.PagoVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.cambio.logica.OrquestadorCambio

/**
 * Gestor de ejecución atómica para mutaciones de devoluciones y cambios (R1, R3, R10, R14).
 * Aísla la orquestación de operaciones de devoluciones y cambios del ViewModel.
 */
class GestorEjecucionDevolucion(
    private val ventasRepository: VentasRepository = VentasRepository(),
    private val orquestadorCambio: OrquestadorCambio = OrquestadorCambio(ventasRepository)
) {

    suspend fun ejecutarDevolucion(
        ventaId: String,
        params: List<ItemDevolucionParam>,
        motivo: String,
        tipoReembolso: String,
        idempotenciaId: String
    ): Result<DevolucionVenta> {
        return ventasRepository.registrarDevolucion(
            ventaId = ventaId,
            itemsADevolver = params,
            motivo = motivo.trim(),
            metodoReembolso = tipoReembolso,
            idempotenciaId = idempotenciaId
        )
    }

    suspend fun ejecutarCambio(
        venta: Venta,
        itemsADevolver: List<ItemDevolucionParam>,
        motivo: String,
        tipoReembolso: String,
        idemDevolucion: String,
        itemsNuevos: List<ItemVenta>,
        pagosNuevos: List<PagoVenta>,
        idemVentaNueva: String,
        confirmoRecetaNueva: Boolean,
        recetaVerificadaPor: String,
        recetaVerificadaEnMs: Long
    ): Result<CambioRegistrado> {
        return orquestadorCambio.ejecutar(
            ventaId = venta.id,
            itemsADevolver = itemsADevolver,
            motivoDevolucion = motivo.trim(),
            metodoReembolso = tipoReembolso,
            idemDevolucion = idemDevolucion,
            itemsNuevos = itemsNuevos,
            clienteNuevo = venta.cliente,
            pagosNuevos = pagosNuevos,
            idemVentaNueva = idemVentaNueva,
            confirmoRecetaNueva = confirmoRecetaNueva,
            recetaVerificadaPorNueva = recetaVerificadaPor,
            recetaVerificadaEnMsNueva = recetaVerificadaEnMs
        )
    }

    suspend fun completarVentaPendiente(
        devolucionId: String,
        devolucionNumero: String,
        itemsNuevos: List<ItemVenta>,
        clienteNuevo: ClienteDeVenta,
        pagosNuevos: List<PagoVenta>,
        idemVentaNueva: String,
        confirmoRecetaNueva: Boolean
    ): Result<Venta> {
        return orquestadorCambio.completarVenta(
            devolucionId = devolucionId,
            devolucionNumero = devolucionNumero,
            itemsNuevos = itemsNuevos,
            clienteNuevo = clienteNuevo,
            pagosNuevos = pagosNuevos,
            idemVentaNueva = idemVentaNueva,
            confirmoRecetaNueva = confirmoRecetaNueva
        )
    }

    suspend fun desvincularCambio(devolucionId: String): Result<Unit> {
        return ventasRepository.desvincularCambio(devolucionId)
    }

    suspend fun consultarCambiosPendientes(): Result<List<DevolucionVenta>> {
        return ventasRepository.consultarCambiosPendientes()
    }
}
