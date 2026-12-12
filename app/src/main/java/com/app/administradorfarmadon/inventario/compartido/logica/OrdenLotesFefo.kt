package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Dueña única del orden FEFO de los lotes.
 *
 * Regla:
 * 1. Vence antes, sale antes.
 * 2. Si dos lotes vencen el mismo mes, sale primero el que ingresó antes.
 * 3. Si también ingresaron el mismo día, sale el número de lote menor.
 * 4. Un lote sin fecha válida de ingreso queda después de los que sí la tienen.
 *
 * La usan la ficha, la caja, la tabla de lotes y los selectores de stock para
 * que nunca haya dos órdenes distintos del mismo inventario.
 */
object OrdenLotesFefo {

    private val formatosFecha = listOf(
        DateTimeFormatter.ofPattern("dd/MM/yyyy"),
        DateTimeFormatter.ofPattern("yyyy-MM-dd"),
        DateTimeFormatter.ofPattern("dd-MM-yyyy"),
        DateTimeFormatter.ofPattern("yyyy/MM/dd")
    )

    /**
     * Comparador canónico de consumo y presentación de lotes.
     *
     * @return Comparador ascendente por vencimiento, ingreso y número.
     */
    fun comparador(): Comparator<LoteProducto> =
        compareBy<LoteProducto> {
            FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE
        }
            .thenBy { fechaIngresoMs(it) }
            .thenBy { it.numero.trim().lowercase() }
            .thenBy { it.loteId.trim().lowercase() }

    /**
     * Ordena una colección de lotes con la regla FEFO canónica.
     *
     * @param lotes Lotes a ordenar.
     * @return Lista ordenada sin modificar la original.
     */
    fun ordenar(lotes: Collection<LoteProducto>): List<LoteProducto> =
        lotes.sortedWith(comparador())

    /**
     * Fecha de ingreso del lote en milisegundos.
     *
     * Usa la fecha real de nacimiento del lote (`fecha`) y, si no se puede
     * leer, `createdAt`. Nunca inventa una fecha: si no hay dato válido,
     * devuelve [Long.MAX_VALUE] para que el lote quede al final del empate.
     *
     * @param lote Lote evaluado.
     * @return Milisegundos de ingreso o [Long.MAX_VALUE] si no es legible.
     */
    fun fechaIngresoMs(lote: LoteProducto): Long {
        val texto = lote.fecha.trim().ifBlank { lote.createdAt.trim() }
        if (texto.isBlank()) return Long.MAX_VALUE
        val fechaCorta = texto.take(10)
        formatosFecha.forEach { formato ->
            val fecha = runCatching { LocalDate.parse(fechaCorta, formato) }.getOrNull()
            if (fecha != null) {
                return fecha.atStartOfDay(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
            }
        }
        return Long.MAX_VALUE
    }
}
