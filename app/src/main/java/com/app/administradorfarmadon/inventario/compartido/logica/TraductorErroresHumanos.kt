package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Dueño único que traduce fallas técnicas a palabras de persona (R25).
 *
 * Toda falla de la lista de inventario (red caída, permiso negado, nube
 * ocupada, sesión vencida) pasa por aquí antes de llegar a la pantalla.
 * Cada error técnico sale como causa en palabras simples más su siguiente
 * paso. Nada crudo en inglés llega a la persona: lo desconocido cae a un
 * aviso genérico con la acción que se intentaba.
 *
 * Es puro: 100% testeable.
 */
object TraductorErroresHumanos {

    /**
     * Aviso listo para mostrar: causa en palabras simples + siguiente paso.
     *
     * @param causa Qué pasó, en lenguaje de persona ("Se perdió la conexión con la nube.").
     * @param siguientePaso Qué hace la persona ahora ("Revisa tu internet y toca Reintentar.").
     */
    data class AvisoHumano(
        val causa: String,
        val siguientePaso: String
    ) {
        /**
         * Une causa y paso en un solo texto para avisos de una línea.
         *
         * @return Causa seguida del siguiente paso.
         */
        fun texto(): String = "$causa $siguientePaso"
    }

    /**
     * Traduce una falla técnica a causa simple + siguiente paso.
     *
     * Reconoce las fallas típicas de la nube (conexión, permisos, contienda
     * entre terminales, dato borrado, nube ocupada, sesión). Los mensajes de
     * negocio en español (IllegalArgument/IllegalState/SecurityException con
     * texto) pasan tal cual con su siguiente paso: la causa real jamás se
     * tapa con un genérico. Cualquier otro mensaje —incluido uno técnico desconocido—
     * cae al aviso genérico con la acción: nunca se devuelve texto crudo.
     *
     * @param error Falla tal como llegó (puede ser nula).
     * @param accion Qué se intentaba, en infinitivo ("cargar tu inventario").
     * @return Aviso listo para mostrar.
     */
    fun traducir(error: Throwable?, accion: String): AvisoHumano {
        // Las fallas de red llegan con el tipo (el mensaje trae solo el servidor).
        if (error is java.net.UnknownHostException ||
            error is java.net.ConnectException ||
            error is java.net.SocketTimeoutException
        ) {
            return AvisoHumano(
                causa = "Se perdió la conexión con la nube.",
                siguientePaso = "Revisa tu internet y toca Reintentar."
            )
        }
        val msg = error?.message.orEmpty()
        return when {
            msg.contains("PERMISSION_DENIED", ignoreCase = true) -> AvisoHumano(
                causa = "No tienes permiso para $accion.",
                siguientePaso = "Pide a tu administrador que revise tu acceso."
            )
            msg.contains("UNAUTHENTICATED", ignoreCase = true) -> sesionNoValida()
            msg.contains("UNAVAILABLE", ignoreCase = true) ||
                msg.contains("offline", ignoreCase = true) ||
                msg.contains("Unable to resolve host", ignoreCase = true) ||
                msg.contains("UnknownHost", ignoreCase = true) ||
                msg.contains("ConnectException", ignoreCase = true) ||
                msg.contains("SocketTimeout", ignoreCase = true) ||
                msg.contains("Network", ignoreCase = true) -> AvisoHumano(
                causa = "Se perdió la conexión con la nube.",
                siguientePaso = "Revisa tu internet y toca Reintentar."
            )
            // La contienda no nombra el botón "Reintentar": esa causa no siempre
            // lo habilita (solo internet/sesión/permiso lo hacen dominante) y el
            // aviso no puede prometer un botón que la pantalla puede ocultar.
            msg.contains("ABORTED", ignoreCase = true) ||
                msg.contains("DEADLINE_EXCEEDED", ignoreCase = true) -> AvisoHumano(
                causa = "Otra persona tocó lo mismo al mismo tiempo.",
                siguientePaso = "Espera unos segundos y vuelve a intentarlo."
            )
            msg.contains("NOT_FOUND", ignoreCase = true) -> AvisoHumano(
                causa = "Ese dato ya no existe en la nube.",
                siguientePaso = "Vuelve a cargar la lista."
            )
            // "Nube ocupada" tampoco habilita el botón dominante: se pide esperar
            // sin nombrar una acción que quizás no esté visible en pantalla.
            msg.contains("RESOURCE_EXHAUSTED", ignoreCase = true) -> AvisoHumano(
                causa = "La nube está ocupada en este momento.",
                siguientePaso = "Espera un momento y vuelve a intentarlo."
            )
            (error is IllegalArgumentException || error is IllegalStateException || error is SecurityException) && msg.isNotBlank() -> AvisoHumano(
                causa = msg,
                siguientePaso = "Revisa el dato e inténtalo de nuevo."
            )
            // Defecto con causa desconocida (R28): nunca se viste de "sin
            // conexión" (eso solo corresponde a fallas reales de red) ni promete
            // un "Reintentar" que la pantalla oculta cuando no es reintentable.
            else -> AvisoHumano(
                causa = "No se pudo $accion.",
                siguientePaso = "No fue tu conexión ni un dato tuyo: nada se perdió."
            )
        }
    }

    /**
     * Aviso fijo para sesión vencida o sede sin resolver.
     *
     * Dice qué hacer: volver a entrar a la aplicación y reintentar.
     *
     * @return Aviso listo para mostrar.
     */
    fun sesionNoValida(): AvisoHumano = AvisoHumano(
        causa = "Tu sesión se venció.",
        siguientePaso = "Vuelve a entrar a la aplicación y toca Reintentar."
    )

    /**
     * Aviso para un resultado sin confirmar: la nube no respondió a tiempo.
     *
     * No dice que falló ni que se guardó: dice la verdad (no se sabe) con su
     * siguiente paso (reintentar con la misma operación). Si la nube ya lo
     * había guardado, el reintento lo reconoce por su identidad y no lo repite.
     *
     * @param motivo Lo que informó el servidor, si informó algo (puede venir vacío).
     * @param accion Qué se guardaba, con artículo ("el ajuste", "la devolución").
     * @return Aviso listo para mostrar.
     */
    fun pendienteSinConfirmar(motivo: String, accion: String): AvisoHumano = AvisoHumano(
        causa = motivo.trim().ifBlank { "No se pudo confirmar si se guardó $accion." },
        siguientePaso = "Revisa tu conexión y toca Reintentar. Si ya se guardó, no se repetirá."
    )
}
