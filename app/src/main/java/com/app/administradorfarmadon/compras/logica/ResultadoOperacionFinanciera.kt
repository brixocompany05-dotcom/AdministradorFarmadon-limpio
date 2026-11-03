package com.app.administradorfarmadon.compras.logica

/**
 * Contrato de resultado unificado e idempotente para operaciones financieras (R1, R3, R14).
 * Permite distinguir si una acción se aplicó por primera vez, si ya existía sin duplicar,
 * si colisionó por datos conflictivos o si falló de forma reintentable/permanente.
 */
sealed class ResultadoOperacionFinanciera {

    /** La operación se aplicó exitosamente por primera vez en el servidor. */
    data class Aplicada(val mensaje: String = "") : ResultadoOperacionFinanciera()

    /** La operación ya había sido aplicada previamente con el mismo ID y contenido idéntico. */
    data class YaAplicada(val mensaje: String = "") : ResultadoOperacionFinanciera()

    /** Mismo ID pero los datos enviados difieren de lo ya registrado en el servidor (conflicto/corrupción). */
    data class Conflicto(val motivo: String) : ResultadoOperacionFinanciera()

    /** Error recuperable o de red donde el cliente debe conservar el ID de intento para reintentar. */
    data class ErrorReintentable(val error: Throwable, val causa: String) : ResultadoOperacionFinanciera()

    /** Error definitivo o de validación de negocio donde reintentar a ciegas es un error. */
    data class ErrorPermanente(val error: Throwable, val causa: String) : ResultadoOperacionFinanciera()

    /** La operación se encuentra en proceso o encolada esperando confirmación. */
    data class Pendiente(val mensaje: String = "") : ResultadoOperacionFinanciera()

    /** Estado incierto tras pérdida de conexión o falta de respuesta del journal antes de confirmar. */
    data class Desconocido(val motivo: String = "") : ResultadoOperacionFinanciera()

    /** La operación fue cancelada conscientemente por el usuario o revocada por el sistema. */
    data class Cancelada(val motivo: String = "") : ResultadoOperacionFinanciera()

    val esExitosaOYaAplicada: Boolean
        get() = this is Aplicada || this is YaAplicada

    val esAplicada: Boolean
        get() = this is Aplicada

    val esYaAplicada: Boolean
        get() = this is YaAplicada
}
