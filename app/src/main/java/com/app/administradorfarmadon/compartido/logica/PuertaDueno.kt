package com.app.administradorfarmadon.compartido.logica

/**
 * Puerta "quién manda" (RAÍZ): UNA sola verdad para toda la app.
 *
 * Regla única, sin excepciones regadas por pantallas:
 * - El DUEÑO ve todo y decide todo. Se reconoce por el sello `esDueno`
 *   (lo escribe BRIXO al aprobar el alta) o por el nombre Dueño
 *   (fichas antiguas). Nada más otorga poder de dueño.
 * - Cada COLABORADOR opera solo lo que el dueño le marcó: sus switches
 *   por herramienta de su plan (al crearle su usuario). El nombre del rol es
 *   solo etiqueta: por sí solo no abre nada.
 * - Los ENCARGADOS (administrador, supervisor) son la mano operativa que
 *   el dueño nombra con la etiqueta: operan dinero/costos para que
 *   la caja no se frene. El dueño los nombra y los quita cuando quiere.
 *
 * Fail-closed: identidad vacía o desconocida = sin poder. Ningún camino
 * convierte "no sé quién eres" en un permiso.
 */
object PuertaDueno {

    /** ¿Es el dueño de la farmacia? Única raíz de poder total. */
    fun esDueno(esDueno: Boolean = false, rolNombre: String = ""): Boolean {
        if (esDueno) return true
        val r = rolNombre.trim().lowercase()
        return r == "dueño" || r == "dueno"
    }

    /**
     * ¿Puede operar dinero (anular, devolver, ver costos, ajustar stock)?
     *
     * Primero manda el permiso granular de la sesión (`operar_dinero`), que el
     * dueño puede encender o apagar por persona. Si la sesión aún no publicó
     * sus permisos, se conserva el respaldo histórico por rol.
     *
     * @param rolNombre Rol de la persona consultada.
     */
    fun puedeOperarDinero(rolNombre: String = ""): Boolean {
        if (PermisosSesion.estaInicializado() &&
            (rolNombre.isBlank() || PermisosSesion.rolCoincide(rolNombre))
        ) {
            return PermisosSesion.operarDinero
        }
        if (esDueno(rolNombre = rolNombre)) return true
        val r = rolNombre.trim().lowercase()
        return r == "administrador" || r == "supervisor"
    }

    /**
     * Frena cualquier edición, suspensión o baja sobre la cuenta del dueño.
     *
     * Única definición del freno y de su mensaje: los manejadores de personal
     * leen los dos datos de la ficha y delegan aquí, sin copiar la regla.
     *
     * @param esDueno Sello de dueño de la ficha.
     * @param rolNombre Nombre de rol de la ficha.
     */
    fun exigirNoEsDueno(esDueno: Boolean, rolNombre: String) {
        if (esDueno(esDueno = esDueno, rolNombre = rolNombre)) {
            throw IllegalArgumentException(
                "La cuenta del dueño es intocable: no se puede editar, suspender ni dar de baja."
            )
        }
    }
}
