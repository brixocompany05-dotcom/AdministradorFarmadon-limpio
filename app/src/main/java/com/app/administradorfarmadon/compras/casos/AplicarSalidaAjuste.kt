package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.SalidaAjusteHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarSalidaAjuste (R1, R3, R5.1, R14).
 * Única entrada pública autorizada para registrar salidas por ajuste de inventario:
 * merma, vencimiento, daño o error de inventario.
 */
class AplicarSalidaAjuste(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun ejecutar(
        comando: ComandoOperacionCompras.SalidaAjuste
    ): ResultadoOperacionFinanciera {
        val contextoRes = OperacionComprasContexto.validar(comando)
        if (contextoRes.isFailure) {
            val err = contextoRes.exceptionOrNull() ?: IllegalStateException("Contexto inválido.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, err.message ?: "Contexto de operación inválido.")
        }

        val tipoLimpio = comando.tipo.trim().uppercase()
        // El rol se resuelve UNA vez: sirve para autorizar y para auditar.
        val rolUsuario = comando.usuarioRol.ifBlank {
            try { SessionManager.rol } catch (_: Exception) { "" }
        }
        if (tipoLimpio == "ERROR_INVENTARIO" && !PuertaDueno.puedeOperarDinero(rolUsuario)) {
            val err = SecurityException("Solo el dueño, administración o supervisión puede registrar salidas por error de conteo de inventario.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño, administración o supervisión puede registrar salidas por error de conteo de inventario.")
        }

        // El rol con el que se autorizó viaja también en el asiento y en la
        // merma: la autorización queda auditada (R4).
        val comandoAuditado = comando.copy(usuarioRol = rolUsuario)
        val huella = HuellaOperacionCompras.calcular(comandoAuditado.calcularPayloadHuella())
        return SalidaAjusteHandler.ejecutar(db, comandoAuditado, huella)
    }
}
