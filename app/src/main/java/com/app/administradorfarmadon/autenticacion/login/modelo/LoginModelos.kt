package com.app.administradorfarmadon.autenticacion.login.modelo

/**
 * Resultado de cruzar la puerta de entrada canónica de una farmacia.
 *
 * `ACCESO_DENEGADO` es una respuesta DEFINITIVA del servidor: no se puede entrar.
 * `NO_VERIFICABLE` es una duda (red, permiso, tiempo agotado): la sesión no se
 * destruye, se informa la causa real y se reintenta.
 */
enum class PuertaResultado {
    ENTRO,
    ACCESO_DENEGADO,
    NO_VERIFICABLE,
    PERFIL_EN_PROCESO
}
