package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.AnularAbonoFacturaHandler
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarAnulacionAbonoFactura (R1, R3, R5.1, R9).
 *
 * Única entrada pública autorizada para anular un pago registrado por error.
 * Conserva el abono original auditado y devuelve la factura y la recepción a la
 * misma verdad contable.
 */
class AplicarAnulacionAbonoFactura(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.AnularAbonoFactura
    ): ResultadoOperacionFinanciera {
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(
                err,
                err.message ?: "Contexto de operación inválido."
            )
        }

        if (!PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            val err = SecurityException("Solo el dueño o administración puede anular pagos de facturas.")
            return ResultadoOperacionFinanciera.ErrorPermanente(
                err,
                "Solo el dueño o administración puede anular pagos de facturas."
            )
        }

        return AnularAbonoFacturaHandler.ejecutar(db, comando, comando.calcularHuella())
    }
}
