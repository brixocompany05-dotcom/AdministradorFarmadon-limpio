package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.AbonoFacturaHandler
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarAbonoFactura (R1, R3, R5.1, R14).
 * Única entrada pública autorizada para registrar pagos y abonos sobre facturas de compras.
 */
class AplicarAbonoFactura(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.RegistrarAbonoFactura
    ): ResultadoOperacionFinanciera {
        // 1. Validar contexto
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Contexto de operación inválido.")
        }

        // 2. Comprobar la autorización existente
        if (!PuertaDueno.puedeOperarDinero(SessionManager.rol)) {
            val err = SecurityException("Solo el dueño o administración puede registrar pagos de facturas.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede registrar pagos de facturas.")
        }

        // 3. Calcular una sola huella
        val huella = comando.calcularHuella()

        // 4. Delegar el trabajo transaccional
        // 5. Devolver el resultado honesto
        return AbonoFacturaHandler.ejecutar(db, comando, huella)
    }
}
