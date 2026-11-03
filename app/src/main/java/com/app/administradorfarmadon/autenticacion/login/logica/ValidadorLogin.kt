package com.app.administradorfarmadon.autenticacion.login.logica

/**
 * Resultado de la validación de campos del formulario de login.
 */
sealed class ResultadoValidacionLogin {
    data object Valido : ResultadoValidacionLogin()
    data class Error(val motivo: String) : ResultadoValidacionLogin()
}

/**
 * Validador puro 100% JVM sin dependencias de Android ni Compose (Clean Architecture R5).
 *
 * Actúa como Fuente Única de la Verdad (R25) para las reglas de completitud y formato
 * del formulario de inicio de sesión.
 */
object ValidadorLogin {

    /**
     * Valida que los campos obligatorios de usuario y contraseña contengan datos no vacíos.
     *
     * @param usuario Texto ingresado en el campo de usuario o correo.
     * @param contrasena Clave ingresada en el campo de contraseña.
     * @return [ResultadoValidacionLogin.Valido] si ambos tienen contenido; [ResultadoValidacionLogin.Error] en caso contrario.
     */
    fun validarCampos(usuario: String, contrasena: String): ResultadoValidacionLogin {
        val usuarioLimpio = usuario.trim()
        if (usuarioLimpio.isBlank() || contrasena.isBlank()) {
            return ResultadoValidacionLogin.Error("Campos vacíos")
        }
        return ResultadoValidacionLogin.Valido
    }

    /**
     * Valida la estructura básica del correo para el envío del enlace de recuperación.
     *
     * @param emailInput Correo ingresado por el usuario.
     * @return Par donde el primer elemento indica si es válido y el segundo contiene el correo normalizado o mensaje de error.
     */
    fun validarEmailRecuperacion(emailInput: String): Pair<Boolean, String> {
        val email = emailInput.trim().lowercase()
        if (email.isBlank() || !email.contains("@")) {
            return false to "Ingresa tu correo electrónico en el campo superior para enviarte el enlace de restablecimiento."
        }
        return true to email
    }
}
