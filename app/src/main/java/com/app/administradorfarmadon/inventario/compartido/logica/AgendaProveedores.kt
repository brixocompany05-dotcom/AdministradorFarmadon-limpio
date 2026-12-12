package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor

/**
 * Reglas puras de la agenda global de proveedores (R25, R1).
 *
 * La identidad vive UNA sola vez por farmacia; cada sede conserva su estado
 * operativo (mínimo de pedido, saldo a favor, facturas e historial). Este
 * archivo decide cómo se combinan ambas capas para la pantalla sin tocar
 * Firebase ni dinero: es puro y se prueba con tests unitarios.
 */
object AgendaProveedores {

    /**
     * Combina la agenda maestra con la ficha local de la sede activa.
     *
     * Reglas:
     * - La identidad (nombre, RUC, contacto, teléfono, email, dirección) sale
     *   SIEMPRE de la ficha maestra cuando existe.
     * - El dinero y la operación (mínimo de pedido, saldo, historial) salen
     *   SIEMPRE de la ficha local. Una sede nunca ve el saldo de otra.
     * - Un proveedor que existe solo en la agenda aparece igual para poder
     *   usarlo aquí; nace con saldo 0 y mínimo 0 hasta su primer pedido.
     * - Un proveedor local sin ficha maestra (dato legado) se muestra con su
     *   propia identidad y cuenta como una sola sede.
     *
     * @param maestros Identidades de la agenda global de la farmacia.
     * @param locales Fichas operativas de la sede activa.
     * @return Lista lista para la pantalla, ordenada por nombre.
     */
    fun combinar(maestros: List<Proveedor>, locales: List<Proveedor>): List<Proveedor> {
        val maestroPorId = maestros.associateBy { it.id.trim() }
        val localPorId = locales.associateBy { it.id.trim() }
        val ids = LinkedHashSet<String>(maestroPorId.keys + localPorId.keys)

        val combinados = ArrayList<Proveedor>(ids.size)
        for (id in ids) {
            if (id.isBlank()) continue
            val maestro = maestroPorId[id]
            val local = localPorId[id]
            combinados += if (maestro != null) {
                combinarFicha(maestro, local)
            } else {
                // Sin ficha maestra no hay identidad que mostrar. La migración
                // crea la maestra de toda ficha existente; una hija suelta no se
                // inventa ni se muestra a medias.
                continue
            }
        }
        return combinados.sortedBy { it.nombre.trim().lowercase() }
    }

    /**
     * Aplica la identidad maestra sobre el estado local de una sede.
     *
     * @param maestro Ficha maestra con la identidad compartida.
     * @param local Ficha de la sede activa, o null si aún no se usa aquí.
     * @return Ficha combinada para la pantalla.
     */
    private fun combinarFicha(maestro: Proveedor, local: Proveedor?): Proveedor {
        val localActivo = local?.activo ?: true
        return maestro.copy(
            montoMinimoPedido = local?.montoMinimoPedido ?: 0.0,
            saldoAFavor = local?.saldoAFavor ?: 0.0,
            historialSaldoAFavor = local?.historialSaldoAFavor ?: emptyList(),
            historialEstado = local?.historialEstado ?: emptyList(),
            activo = maestro.activo && localActivo,
            desactivadoElMs = local?.desactivadoElMs ?: 0L,
            desactivadoPorEmail = local?.desactivadoPorEmail.orEmpty(),
            soloEnAgenda = local == null,
            archivadoGlobal = !maestro.activo,
            sedesCompartidas = maestro.sedesCompartidas.coerceAtLeast(0)
        )
    }

    /**
     * Cuenta las sedes donde la identidad está activa.
     *
     * Una entrada sin el campo `activo` cuenta como activa: son fichas viejas
     * que nunca se pausaron y ocultarlas sería mentir sobre su uso real.
     *
     * @param sedes Mapa crudo `sedes` de la ficha maestra.
     * @return Cantidad de sedes activas.
     */
    fun contarSedesActivas(sedes: Any?): Int {
        val mapa = sedes as? Map<*, *> ?: return 0
        return mapa.values.count { valor ->
            (valor as? Map<*, *>)?.get("activo") != false
        }
    }

    /**
     * ¿Queda alguna otra sede con la identidad activa?
     *
     * Se usa al archivar en una sede para decidir si la identidad completa debe
     * quedar archivada para toda la farmacia o solo pausada aquí.
     *
     * @param sedes Mapa crudo `sedes` de la ficha maestra.
     * @param sedeActualId Sede que se está archivando.
     * @return true si otra sede sigue activa.
     */
    fun algunaOtraSedeActiva(sedes: Any?, sedeActualId: String): Boolean {
        val mapa = sedes as? Map<*, *> ?: return false
        val actual = sedeActualId.trim()
        return mapa.any { (clave, valor) ->
            clave.toString().trim() != actual &&
                (valor as? Map<*, *>)?.get("activo") != false
        }
    }
}

/**
 * Resultado honesto de una sincronización de la agenda maestra.
 *
 * @param sedesLeidas Sedes de la farmacia revisadas.
 * @param revisados Fichas locales revisadas.
 * @param creados Identidades maestras nuevas.
 * @param actualizados Identidades existentes a las que se sumó una sede.
 * @param sinCambios Fichas que ya estaban completas.
 * @param conflictos Fichas que no se tocaron por una contradicción real.
 */
data class InformeAgendaProveedores(
    val sedesLeidas: Int = 0,
    val revisados: Int = 0,
    val creados: Int = 0,
    val actualizados: Int = 0,
    val sinCambios: Int = 0,
    val fichasLimpiadas: Int = 0,
    val candadosViejosEliminados: Int = 0,
    val conflictos: List<ConflictoAgendaProveedor> = emptyList()
) {
    /** true cuando no hubo ninguna contradicción que impida mostrar la agenda. */
    val sinConflictos: Boolean get() = conflictos.isEmpty()
}

/**
 * Contradicción detectada al unir fichas de varias sedes.
 *
 * No se resuelve sola: dos fichas con el mismo ID y RUC distinto, o el mismo
 * RUC con IDs distintos, se reportan para que una persona decida. Fusionar
 * dinero o historia sin permiso sería peor que dejarlo visible.
 *
 * @param proveedorId Identificador de la ficha involucrada.
 * @param nombre Nombre visible para la persona.
 * @param motivo Explicación en palabras simples.
 */
data class ConflictoAgendaProveedor(
    val proveedorId: String,
    val nombre: String,
    val motivo: String
)
