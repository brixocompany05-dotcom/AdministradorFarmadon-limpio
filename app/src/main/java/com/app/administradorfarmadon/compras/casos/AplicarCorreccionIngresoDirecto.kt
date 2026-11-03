package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.IngresoDirectoHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarCorreccionIngresoDirecto (R1, R3, R5.1, R14).
 * Única entrada pública autorizada para anular o corregir lotes nacidos de ingresos directos,
 * S/C o AJUSTES de inventario.
 * Bloquea estrictamente cualquier intento de anular directamente lotes originados por facturas formales.
 */
class AplicarCorreccionIngresoDirecto(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.CorregirIngresoDirecto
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
            val err = SecurityException("Solo el dueño o administración puede corregir o anular ingresos directos.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede corregir o anular ingresos directos.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return IngresoDirectoHandler.ejecutar(db, comando, huella)
    }
}
