package com.app.administradorfarmadon.appconexioninternet

/**
 * Única fuente de los mensajes de conectividad al usuario.
 * Sin marca del sistema: hablan de la situación y la acción, no del software.
 * Tres verdades distintas: sin conexión ≠ lento ≠ fallo puntual.
 */
object MensajesConexion {

    const val TITULO_SIN_CONEXION = "Sin conexión"

    const val COLA_RESTABLECER = "estarán disponibles cuando se restablezca la conexión"

    const val COLA_VENTAS = "Las nuevas ventas estarán disponibles cuando se restablezca la conexión"

    fun ventas(): String = "$TITULO_SIN_CONEXION. $COLA_VENTAS"

    fun anulaciones(): String = "$TITULO_SIN_CONEXION. Las anulaciones $COLA_RESTABLECER."

    fun devoluciones(): String = "$TITULO_SIN_CONEXION. Las devoluciones $COLA_RESTABLECER."

    fun cambioLoNuevo(): String =
        "$TITULO_SIN_CONEXION. Lo nuevo del cambio estará disponible cuando se restablezca la conexión. La nota de crédito queda válida."

    const val TITULO_LENTA = "Conexión lenta"

    const val MENSAJE_LENTA =
        "La conexión está tardando más de lo habitual. Espera un momento antes de intentar nuevamente."
}
