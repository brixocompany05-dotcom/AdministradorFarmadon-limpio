package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.AnexarFacturaHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarAnexarFactura (R1, R3, R5.1, R14).
 * Única entrada pública autorizada para asociar un comprobante fiscal formal a un pedido recibido previamente sin comprobante.
 */
class AplicarAnexarFactura(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.AnexarFactura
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
            val err = SecurityException("Solo el dueño o administración puede anexar facturas a pedidos.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede anexar facturas a pedidos.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return AnexarFacturaHandler.ejecutar(db, comando, huella)
    }
}
