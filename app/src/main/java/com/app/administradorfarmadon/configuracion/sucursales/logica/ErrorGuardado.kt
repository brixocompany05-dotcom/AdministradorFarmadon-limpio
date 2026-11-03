package com.app.administradorfarmadon.configuracion.sucursales.logica

/**
 * Causa real de un fallo al guardar la sede (R28).
 *
 * Solo hay tres fallos que llegan a la persona como error operativo: internet
 * caída, sesión cerrada o vencida y permiso denegado. Cualquier otra causa es
 * un defecto del sistema y se corrige en la raíz, no se disfraza de un
 * "intenta de nuevo".
 *
 * @param mensaje Texto con la causa concreta y la salida real.
 * @param tipo Categoría de la causa.
 */
data class ErrorGuardado(
    val mensaje: String,
    val tipo: TipoErrorGuardado
) {
    /**
     * ¿Vale la pena ofrecer "guardar de nuevo"? Solo cuando la causa es
     * temporal y el mismo intento puede funcionar: internet caída.
     *
     * Una sesión vencida o un permiso denegado no se arreglan reintentando:
     * hay que volver a entrar o pedir el acceso.
     */
    val permiteReintentar: Boolean get() = tipo == TipoErrorGuardado.SIN_CONEXION
}

/**
 * Categorías de fallo que el módulo sabe distinguir. Una sola verdad para
 * que la pantalla no tenga que adivinar el motivo leyendo el texto (R25/F1).
 */
enum class TipoErrorGuardado {
    /** No hay conexión con la nube: se reintenta cuando vuelva la internet. */
    SIN_CONEXION,

    /** La sesión se cerró, venció o fue revocada: hay que volver a entrar. */
    SESION,

    /** El usuario no tiene permiso: hay que pedir el acceso al administrador. */
    PERMISO,

    /** Regla del negocio (nombre repetido, límite del plan): no es un fallo. */
    REGLA_NEGOCIO,

    /** Causa del sistema no prevista: se corrige en la raíz, no se reintenta a ciegas. */
    DEFECTO
}
