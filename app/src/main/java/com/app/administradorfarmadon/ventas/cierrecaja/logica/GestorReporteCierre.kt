package com.app.administradorfarmadon.ventas.cierrecaja.logica

import android.content.Context
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionBluetoothGateway
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Gestor de impresión del Reporte de Cierre de Turno (R4, R6).
 * Encapsula la obtención de datos de emisor y delegación a ImpresionBluetoothGateway.
 * Retorna mensajes humanos exactos según la especificación aprobada.
 */
class GestorReporteCierre(
    private val ventasRepository: VentasRepository = VentasRepository()
) {

    suspend fun imprimir(context: Context, sesion: CajaSesion): Result<String> {
        val emisor = withContext(Dispatchers.IO) {
            ventasRepository.obtenerEmisor().getOrNull()
        } ?: EmisorComprobante(
            nombreFarmacia = SessionManager.farmaciaNombre.ifBlank { "FARMACIA" },
            ruc = SessionManager.farmaciaRuc,
            direccion = "",
            sucursalNombre = SessionManager.sucursalNombre.ifBlank { "Sede Principal" }
        )

        return when (val destino = ImpresionBluetoothGateway.imprimirReporteCierre(context, sesion, emisor)) {
            is ImpresionBluetoothGateway.Destino.Bluetooth -> {
                if (destino.ok) {
                    Result.success("Reporte de cierre enviado a la impresora.")
                } else {
                    Result.failure(Exception(destino.mensaje))
                }
            }
            is ImpresionBluetoothGateway.Destino.Sistema -> {
                Result.failure(
                    Exception("Esta caja aún no tiene impresora. El cierre quedó guardado. Conecta una en Configuración.")
                )
            }
        }
    }
}
