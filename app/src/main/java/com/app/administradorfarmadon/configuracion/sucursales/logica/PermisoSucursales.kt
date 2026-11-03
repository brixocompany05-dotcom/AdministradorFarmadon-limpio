package com.app.administradorfarmadon.configuracion.sucursales.logica

/**
 * Regla única de permiso del módulo Sedes y Sucursales (R25/F1).
 *
 * Solo el dueño parado en la Sede Principal puede crear, editar, suspender
 * o borrar sucursales. Esta tabla vive una sola vez y la usan las cuatro
 * puertas del módulo: tarjeta de Configuración, rutas de navegación,
 * guardián del ViewModel y validador del repositorio. Así ninguna puerta
 * puede quedarse con una versión vieja del permiso.
 *
 * Orden de revisión (dueño primero): si la persona no es dueña, el motivo
 * siempre es el rol, aunque también esté parada en otra sede. De ese modo
 * un cajero de la Principal lee "Solo Dueño" y no un cartel de sede que
 * lo confunde.
 *
 * Funciones puras en Kotlin, sin Android ni Firebase, para que la prueba
 * unitaria fije la tabla sin prender la app.
 */
object PermisoSucursales {

    /** ¿Puede esta sesión gestionar sucursales? Dueño y Sede Principal. */
    fun puedeGestionar(esDueno: Boolean, esSedePrincipal: Boolean): Boolean =
        esDueno && esSedePrincipal

    /**
     * Etiqueta corta para la tarjeta bloqueada en Configuración.
     *
     * @return "Solo Dueño", "Solo Sede Principal", o null si hay permiso.
     */
    fun etiquetaBloqueo(esDueno: Boolean, esSedePrincipal: Boolean): String? = when {
        !esDueno -> "Solo Dueño"
        !esSedePrincipal -> "Solo Sede Principal"
        else -> null
    }

    /**
     * Mensaje honesto para la pantalla de acceso restringido.
     *
     * @return causa real en palabras simples, o null si hay permiso.
     */
    fun mensajeBloqueo(esDueno: Boolean, esSedePrincipal: Boolean): String? = when {
        !esDueno -> "Solo el dueño puede gestionar sucursales. Si necesitas un cambio, pídelo a tu administrador."
        !esSedePrincipal -> "Solo la sede principal puede gestionar sucursales. Desde otra sede el módulo queda oculto."
        else -> null
    }

    /**
     * Motivo de rechazo para un guardado o borrado forzado (puerta canónica).
     *
     * @param accion lo que se intentó, ej. "registrar o editar sucursales".
     * @return motivo listo para lanzar, o null si hay permiso.
     */
    fun mensajeDenegacion(accion: String, esDueno: Boolean, esSedePrincipal: Boolean): String? = when {
        !esDueno -> "Acceso denegado: solo el dueño puede $accion."
        !esSedePrincipal -> "Solo la sede principal puede $accion."
        else -> null
    }
}
