package com.app.administradorfarmadon.compartido.logica

import com.google.firebase.firestore.DocumentSnapshot

/**
 * REGLA ÚNICA del plan (F1): cuántas sedes permite el contrato de la farmacia.
 *
 * UNA sola verdad para toda la app (login, sesión, menú lateral y pantalla de
 * Personal leen de acá). La fuente es el tope contratado que escribe BrixoPanel
 * (`maxSucursalesAlContratar`, con `maxSucursales` y `max_sucursales` como
 * equivalentes históricos). El NOMBRE del plan no decide nada: un plan de tres
 * sedes no tiene por qué llamarse de una forma especial, así que leer el nombre
 * era una segunda regla que se peleaba con la real.
 *
 * Fail-closed: sin documento o con dato ilegible, el plan NO permite varias
 * sedes (se opera en la sede propia). Nunca se asume multisede por defecto.
 */
object PermisoSede {

    /** Topes de sedes leídos del documento de suscripción, en orden de preferencia. */
    fun topesDesde(doc: Map<String, Any?>): List<Long> =
        listOf("maxSucursalesAlContratar", "maxSucursales", "max_sucursales")
            .mapNotNull { clave -> numero(doc[clave]) }

    /**
     * Lee un tope escrito como número o como texto.
     *
     * BrixoPanel y las fichas antiguas pueden guardar "3" en texto; un tope
     * legible no puede degradar el plan a una sola sede (F1, fail-closed solo
     * cuando el dato no existe o no es numérico).
     */
    private fun numero(valor: Any?): Long? = when (valor) {
        is Number -> valor.toLong()
        is String -> valor.trim().toLongOrNull()
        else -> null
    }

    /** El tope real del contrato (1 si no hay dato legible). */
    fun topeContratado(doc: Map<String, Any?>?): Long =
        doc?.let { topesDesde(it).firstOrNull() } ?: 1L

    /**
     * Tope ESCRITO y válido (> 0), o null si falta o es ilegible. No inventa valores.
     *
     * Solo para DETECTAR ausencia (pantallas que avisan "no configurado"). La
     * aplicación de permisos sigue usando [topeContratado] (fail-closed).
     */
    fun topeEscrito(doc: Map<String, Any?>?): Long? =
        doc?.let { topesDesde(it).firstOrNull() }?.takeIf { it > 0L }

    /** ¿El plan permite más de una sede? Única respuesta para toda la app. */
    fun permiteMultiSede(doc: Map<String, Any?>?): Boolean = topeContratado(doc) > 1L

    /**
     * Elige la suscripción VIGENTE de una lista de documentos (F1/F5).
     *
     * Una farmacia puede tener más de un documento de suscripción (el alta y una
     * renovación fallida, un plan cambiado y vuelto a cambiar). "El primero que
     * aparece" no es confiable: el orden de Firestore no promete nada y podía
     * ganar la vieja. Regla única para las pantallas que leen el plan:
     *
     * 1. La que está vigente: estados en que el panel deja operar (`activa` /
     *    `vigente` / `pagada` / `prueba` / `cortesia` / `por_vencer`, espejo del
     *    vocabulario que escribe BrixoPanel). `pendiente` y los terminales
     *    (`vencida`, `expirada`, `cancelada`, `inhabilitada`) jamás ganan.
     * 2. A igualdad, la que vence más tarde (la renovación extiende la fecha).
     * 3. Sin ninguna vigente, la más reciente por fecha de alta.
     */
    fun elegirVigente(documentos: List<DocumentSnapshot>): DocumentSnapshot? {
        if (documentos.isEmpty()) return null

        fun ms(doc: DocumentSnapshot, claves: List<String>): Long {
            for (clave in claves) {
                val v = doc.get(clave) ?: continue
                val n = when (v) {
                    is Number -> v.toLong()
                    is com.google.firebase.Timestamp -> v.toDate().time
                    is java.util.Date -> v.time
                    else -> null
                }
                if (n != null) return n
            }
            return 0L
        }

        val fechasFin = listOf("fechaFin", "fechaVencimiento", "venceEn", "finVigencia")
        val fechasAlta = listOf("actualizadoEn", "updatedAt", "creadoEn", "fechaCreacion")

        val vigentes = documentos.filter { doc ->
            val st = doc.getString("estado")?.lowercase() ?: ""
            st == "activa" || st == "vigente" || st == "pagada" ||
                st == "prueba" || st == "cortesia" || st == "por_vencer"
        }

        vigentes.maxByOrNull { ms(it, fechasFin) }?.let { return it }
        return documentos.maxByOrNull { ms(it, fechasAlta) }
    }
}
