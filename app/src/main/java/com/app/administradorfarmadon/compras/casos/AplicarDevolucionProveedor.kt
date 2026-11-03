package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.DevolucionProveedorHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarDevolucionProveedor (R1, R3, R5.1, R13, R14).
 * Única entrada pública autorizada para procesar devoluciones físicas al proveedor
 * desde detalle de producto, pantalla de inventario o cuentas por pagar.
 */
class AplicarDevolucionProveedor(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.RegistrarDevolucionProveedor
    ): ResultadoOperacionFinanciera {
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Contexto de operación inválido.")
        }

        val rolUsuario = comando.usuarioRol.ifBlank {
            try { com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.rol } catch (_: Exception) { "" }
        }
        if (!PuertaDueno.puedeOperarDinero(rolUsuario)) {
            val err = SecurityException("Solo el dueño o administración puede registrar devoluciones a proveedores.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede registrar devoluciones a proveedores.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return DevolucionProveedorHandler.ejecutar(db, comando, huella)
    }
}
