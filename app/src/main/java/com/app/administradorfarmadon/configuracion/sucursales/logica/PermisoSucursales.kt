package com.app.administradorfarmadon.configuracion.sucursales.logica

/**
 * Regla única de permiso del módulo Sedes y Sucursales (R25/F1).
 *
 * Solo la persona con el permiso especial `gestionar_sedes`, parada en la
 * Sede Principal, puede crear, editar, suspender o borrar sucursales. Esta
 * tabla vive una sola vez y la usan las cuatro puertas del módulo: tarjeta de
 * Configuración, rutas de navegación, guardián del ViewModel y validador del
 * repositorio. Así ninguna puerta puede quedarse con una versión vieja.
 *
 * Orden de revisión (permiso primero): si la persona no tiene el permiso, el
 * motivo siempre es ese, aunque también esté parada en otra sede. De ese modo
 * un cajero de la Principal lee "Sin permiso" y no un cartel de sede que lo
 * confunde.
 *
 * Funciones puras en Kotlin, sin Android ni Firebase, para que la prueba
 * unitaria fije la tabla sin prender la app.
 */
object PermisoSucursales {

    /** ¿Puede esta sesión gestionar sucursales? Permiso especial + Sede Principal. */
    fun puedeGestionar(esDueno: Boolean, esSedePrincipal: Boolean): Boolean =
        esDueno && esSedePrincipal

    /**
     * Etiqueta corta para la tarjeta bloqueada en Configuración.
     *
     * @return "Sin permiso", "Solo Sede Principal", o null si hay permiso.
     */
    fun etiquetaBloqueo(esDueno: Boolean, esSedePrincipal: Boolean): String? = when {
        !esDueno -> "Sin permiso"
        !esSedePrincipal -> "Solo Sede Principal"
        else -> null
    }

    /**
     * Mensaje honesto para la pantalla de acceso restringido.
     *
     * @return causa real en palabras simples, o null si hay permiso.
     */
    fun mensajeBloqueo(esDueno: Boolean, esSedePrincipal: Boolean): String? = when {
        !esDueno -> "El dueño de la farmacia no te habilitó la gestión de sucursales. " +
            "Pídele que active «Sedes y sucursales» en tu perfil."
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
        !esDueno -> "Acceso denegado: no tienes permiso para $accion."
        !esSedePrincipal -> "Solo la sede principal puede $accion."
        else -> null
    }
}
