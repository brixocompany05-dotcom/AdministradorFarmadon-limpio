package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras

/**
 * Validador único de contexto y aislamiento para operaciones de compras (R1, R2, R5.1).
 * Garantiza que ninguna operación proceda sin farmacia, sucursal, sesión activa ni identidad única.
 */
object OperacionComprasContexto {

    data class ContextoValidado(
        val farmaciaId: String,
        val sucursalId: String,
        val operacionId: String,
        val usuarioEmail: String,
        val usuarioNombre: String
    )

    fun validar(comando: ComandoOperacionCompras): Result<ContextoValidado> {
        // 1. Validar campos obligatorios no vacíos (R1)
        if (comando.farmaciaId.isBlank() || comando.sucursalId.isBlank()) {
            return Result.failure(
                IllegalStateException("No se especificó la sede o farmacia de la operación.")
            )
        }

        if (comando.operacionId.trim().isBlank()) {
            return Result.failure(
                IllegalArgumentException("El identificador único de operación (operacionId) es obligatorio para garantizar idempotencia.")
            )
        }

        // 2. Aislamiento multi-tenant y multi-sucursal contra la sesión activa (R1)
        val farmaciaActual = SessionManager.clienteIdGarantizado
        val sucursalActual = SessionManager.sucursalIdEfectiva

        if (farmaciaActual.isBlank() || farmaciaActual != comando.farmaciaId) {
            return Result.failure(
                SecurityException("Aislamiento de farmacia: no hay sesión activa o el contexto no coincide con la farmacia autorizada.")
            )
        }

        if (sucursalActual.isBlank() || sucursalActual != comando.sucursalId) {
            return Result.failure(
                SecurityException("Aislamiento de sede: no hay sesión activa o el contexto no coincide con la sucursal autorizada.")
            )
        }

        return Result.success(
            ContextoValidado(
                farmaciaId = comando.farmaciaId,
                sucursalId = comando.sucursalId,
                operacionId = comando.operacionId.trim(),
                usuarioEmail = comando.usuarioEmail.trim(),
                usuarioNombre = comando.usuarioNombre.trim().ifBlank { "Administración" }
            )
        )
    }
}
