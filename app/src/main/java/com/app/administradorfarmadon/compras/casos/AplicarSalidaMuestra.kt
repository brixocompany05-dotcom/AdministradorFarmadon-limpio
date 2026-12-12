package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.SalidaMuestraHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarSalidaMuestra (R1, R3, R5.1, R14).
 *
 * Única entrada autorizada para registrar la salida de una muestra. No pasa
 * por la puerta de mermas porque una entrega no es una pérdida: tiene su
 * propio destino, su propio movimiento y su propio valor de referencia.
 *
 * La puede ejecutar cualquier persona de mostrador; el asiento guarda quién
 * la entregó y con qué rol, para que la decisión nunca sea anónima.
 */
class AplicarSalidaMuestra(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    /**
     * Registra la entrega de una muestra.
     *
     * @param comando Datos completos de la entrega.
     * @return Resultado aplicado, ya aplicado, en conflicto o con error.
     */
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.SalidaMuestra
    ): ResultadoOperacionFinanciera {
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(
                err,
                err.message ?: "Contexto de operación inválido."
            )
        }

        val rolUsuario = comando.usuarioRol.ifBlank {
            try { SessionManager.rol } catch (_: Exception) { "" }
        }
        val comandoAuditado = comando.copy(usuarioRol = rolUsuario)
        val huella = HuellaOperacionCompras.calcular(comandoAuditado.calcularPayloadHuella())
        return SalidaMuestraHandler.ejecutar(db, comandoAuditado, huella)
    }
}
