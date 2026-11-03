package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.handlers.SaldoProveedorHandler
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.OperacionComprasContexto
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore

/**
 * PUERTA CANÓNICA: AplicarSaldoProveedor (R1, R3, R5.1, R14).
 * Única entrada pública autorizada para gestionar saldo y créditos a favor del proveedor:
 * 1. Aplicar crédito por nota a otra factura del mismo proveedor.
 * 2. Registrar reembolso con comprobante respaldatorio.
 * 3. Declarar pérdida con justificación documentada.
 */
class AplicarSaldoProveedor(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    suspend fun aplicarCreditoFactura(
        comando: ComandoOperacionCompras.AplicarCreditoFactura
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
            val err = SecurityException("Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return SaldoProveedorHandler.ejecutarAplicarCredito(db, comando, huella)
    }

    suspend fun registrarReembolso(
        comando: ComandoOperacionCompras.RegistrarReembolsoSaldo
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
            val err = SecurityException("Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return SaldoProveedorHandler.ejecutarReembolso(db, comando, huella)
    }

    suspend fun declararPerdida(
        comando: ComandoOperacionCompras.DeclararPerdidaSaldo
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
            val err = SecurityException("Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
            return ResultadoOperacionFinanciera.ErrorPermanente(err, "Solo el dueño o administración puede gestionar saldos o créditos de proveedores.")
        }

        val huella = HuellaOperacionCompras.calcular(comando.calcularPayloadHuella())
        return SaldoProveedorHandler.ejecutarPerdida(db, comando, huella)
    }
}
