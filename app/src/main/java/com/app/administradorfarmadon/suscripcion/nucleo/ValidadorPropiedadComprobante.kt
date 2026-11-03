package com.app.administradorfarmadon.suscripcion.nucleo

/**
 * Dueño único de la pregunta "¿este comprobante lo subió la persona en sesión?".
 *
 * Compara el correo registrado al reportar con el de la sesión actual. Si alguno
 * falta (documentos viejos), responde que no: la celebración de una aprobación
 * solo sale cuando hay certeza de que el comprobante es tuyo. Vive aquí, en el
 * núcleo compartido, para que el aviso flotante y el cuadro de reporte usen la
 * misma regla y nunca se desincronicen.
 */
object ValidadorPropiedadComprobante {

    /**
     * Dice si un comprobante lo reportó quien está en sesión.
     *
     * La comparación ignora mayúsculas y espacios de sobra.
     *
     * @param correoDocumento correo guardado en la constancia al reportarla.
     * @param correoSesion correo de la sesión actual.
     * @return true solo si ambos existen y coinciden.
     */
    fun esMio(correoDocumento: String, correoSesion: String): Boolean =
        correoDocumento.isNotBlank() && correoSesion.isNotBlank() &&
            correoDocumento.trim().equals(correoSesion.trim(), ignoreCase = true)
}
