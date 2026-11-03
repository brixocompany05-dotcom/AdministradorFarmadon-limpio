package com.app.administradorfarmadon.compartido

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/**
 * Utilidades para operaciones de persistencia resilientes.
 */
object PersistenceResilience {

    /**
     * Ejecuta una lectura suspendida con reintentos y devuelve el dato, o lanza
     * la causa real. Un parpadeo de red se cura solo y nunca llega a la pantalla;
     * solo un fallo real se hace visible (R10). La cancelación jamás se traga:
     * si la persona se va, el trabajo se detiene como corresponde.
     *
     * @param maxAttempts   cantidad total de intentos (incluye el primero).
     * @param initialDelay  espera antes del segundo intento; se duplica en cada uno.
     * @param isRecoverable decide si el fallo es pasajero y vale la pena reintentar.
     * @param block         lectura a intentar.
     * @return el dato leído.
     * @throws Exception la causa real del último intento si ninguno prosperó.
     */
    suspend fun <T> conReintentos(
        maxAttempts: Int = 3,
        initialDelay: Long = 1000L,
        isRecoverable: (Throwable) -> Boolean = ::defaultIsRecoverable,
        block: suspend () -> T
    ): T = withRetry(maxAttempts, initialDelay, isRecoverable) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }.getOrThrow()

    /**
     * Ejecuta una operacion suspendida con reintentos exponenciales.
     * Ideal para combatir fallos de red momentaneos en Firebase.
     *
     * Si todos los intentos fallan, se devuelve la causa real del último
     * intento: un error nunca se viste de texto genérico (F6).
     *
     * @param maxAttempts   cantidad total de intentos (incluye el primero).
     * @param initialDelay  espera antes del segundo intento; se duplica en cada uno.
     * @param isRecoverable Predicado configurable para determinar si un error es recuperable.
     *                      Permite a diferentes callers inyectar lógica de recuperación específica.
     * @param block         operación a intentar; se envuelve en Result para no tragar la cancelación.
     */
    suspend fun <T> withRetry(
        maxAttempts: Int = 3,
        initialDelay: Long = 1000L,
        isRecoverable: (Throwable) -> Boolean = ::defaultIsRecoverable,
        block: suspend () -> Result<T>
    ): Result<T> {
        var currentDelay = initialDelay
        var resultado: Result<T> =
            Result.failure(Exception("Operación no intentada: se requiere al menos un intento."))

        for (intento in 0 until maxAttempts) {
            resultado = block()
            if (resultado.isSuccess) return resultado

            val error = resultado.exceptionOrNull()

            // BUG FIX #4: Predicado configurable — cubre conflictos de transacción por defecto.
            if (error == null || !isRecoverable(error)) {
                return resultado
            }

            if (intento < maxAttempts - 1) {
                delay(currentDelay)
                currentDelay *= 2
            }
        }

        return resultado
    }

    /**
     * Predicado de recuperación por defecto.
     * Cubre fallos de red, timeouts, y conflictos de transacción de Firebase.
     */
    private fun defaultIsRecoverable(error: Throwable): Boolean {
        val msg = error.message?.lowercase() ?: ""
        return msg.contains("network") ||
               msg.contains("timeout") ||
               msg.contains("unavailable") ||
               msg.contains("deadline") ||
               msg.contains("conflict") ||
               msg.contains("transaction") ||
               msg.contains("overridden") ||
               msg.contains("operation_failed") ||
               error.javaClass.simpleName.contains("TransaccionConflict", ignoreCase = true)
    }
}
