package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Identidad única de un laboratorio o fabricante del catálogo global.
 *
 * Decide si dos textos son el mismo laboratorio. Es pura: no escribe en
 * Firebase ni conoce la pantalla, solo devuelve una resolución para que el
 * llamador decida (R25).
 *
 * Reglas:
 * - Mayúsculas, tildes, signos y espacios no crean un laboratorio nuevo.
 * - Las marcas societarias y palabras de relleno ("S.A.", "Laboratorios",
 *   "Lab", "Ltda"...) no cuentan: "Genfar S.A." y "Laboratorios Genfar" son
 *   el mismo.
 * - Un nombre a 1 o 2 letras de distancia de otro NO se fusiona solo: se
 *   devuelve como [Resolucion.Similar] y la persona decide.
 */
object IdentidadLaboratorio {

    /** Largo mínimo de la clave para comparar por parecido (evita falsos avisos en nombres cortos). */
    private const val LARGO_MINIMO_PARECIDO = 5

    /** Palabras que no distinguen a un laboratorio de otro. */
    private val RELLENO = setOf(
        "sa", "sac", "saa", "srl", "eirl", "ltda", "ltd", "inc", "cia", "co",
        "laboratorios", "laboratorio", "lab", "labs", "de", "del", "la", "los", "las", "y"
    )

    /** Lo que el catálogo debe hacer con un texto. */
    sealed interface Resolucion {
        /** Ya existe: se usa el nombre tal como lo tiene el catálogo. */
        data class Existente(val nombre: String) : Resolucion

        /** Se parece a uno existente: la persona confirma si es distinto. */
        data class Similar(val nombre: String) : Resolucion

        /** Es nuevo y puede darse de alta tal como se escribió (ya limpio). */
        data class Nuevo(val nombre: String) : Resolucion

        /** No es un nombre de laboratorio. */
        data class Invalido(val mensaje: String) : Resolucion
    }

    /**
     * Dice si un texto es un nombre real y no un resto de teclas.
     *
     * Pide al menos 2 caracteres y alguna letra o número.
     *
     * @param texto Nombre escrito o elegido.
     * @return true si puede entrar a la ficha y al catálogo.
     */
    fun esNombreValido(texto: String): Boolean {
        val limpio = texto.trim()
        return limpio.length >= 2 && limpio.any { it.isLetterOrDigit() }
    }

    /**
     * Clave canónica de un nombre: sin tildes, mayúsculas, signos ni relleno societario.
     *
     * @param texto Nombre del laboratorio.
     * @return Clave comparable; vacía si no queda ninguna palabra distintiva.
     */
    fun clave(texto: String): String {
        val palabras = IdentidadProductoHelper.sinTildes(texto.trim().lowercase().replace(".", ""))
            .replace(Regex("[^a-z0-9 ]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }
        val distintivas = palabras.filter { it !in RELLENO }
        return (distintivas.ifEmpty { palabras }).joinToString(" ")
    }

    /**
     * Resuelve un texto contra los laboratorios que ya existen.
     *
     * @param texto Nombre escrito o elegido por la persona.
     * @param catalogo Nombres de laboratorio ya confirmados en el catálogo.
     * @return Existente, parecido, nuevo o inválido.
     */
    fun resolver(texto: String, catalogo: List<String>): Resolucion {
        val limpio = texto.trim().replace(Regex("\\s+"), " ")
        if (!esNombreValido(limpio)) {
            return Resolucion.Invalido("Escribe el nombre completo del laboratorio")
        }
        val clave = clave(limpio)
        if (clave.isBlank()) return Resolucion.Invalido("Escribe el nombre completo del laboratorio")
        catalogo.firstOrNull { clave(it) == clave }?.let { return Resolucion.Existente(it) }
        if (clave.length >= LARGO_MINIMO_PARECIDO) {
            val parecido = catalogo.asSequence()
                .map { it to clave(it) }
                .filter { (_, claveCatalogo) -> claveCatalogo.length >= LARGO_MINIMO_PARECIDO }
                .map { (nombre, claveCatalogo) ->
                    nombre to IdentidadProductoHelper.distanciaDamerau(clave, claveCatalogo)
                }
                .filter { (_, distancia) -> distancia in 1..2 }
                .minByOrNull { (_, distancia) -> distancia }
            if (parecido != null) return Resolucion.Similar(parecido.first)
        }
        return Resolucion.Nuevo(limpio)
    }
}
