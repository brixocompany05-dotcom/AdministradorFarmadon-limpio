package com.app.administradorfarmadon.suscripcion.nucleo

/**
 * Resultado inmutable del cálculo de compensación por pausa comercial (Clean Architecture R5).
 * 100% JVM puro, testeable e independiente de Android/Firebase.
 */
data class ResultadoCompensacionPausa(
    val diasCompensados: Int,
    val fechaFinEfectivaMs: Long,
    val fechaFinOriginalFijadaMs: Long,
    val diasPausaCompensadosTotal: Int
)

/**
 * CEREBRO DE COMPENSACIÓN POR PAUSA COMERCIAL EN FARMADON.
 * Espejo de las reglas de compensación de BrixoPanel:
 * 1. Techo de justicia: si pausadoHasta ya expiró antes de 'ahoraMs',
 *    la compensación corta exactamente en (pausadoHasta - pausadoEn), sin regalar días extra.
 * 2. Inmutabilidad de contrato: La fecha de vigencia final siempre está anclada a la fecha original
 *    del contrato (fechaFinOriginal) más la totalidad de días acumulados (totalAcumulado * MS_POR_DIA),
 *    eliminando derivas matemáticas o duplicaciones en pausas sucesivas.
 * 3. Idempotente y libre de efectos colaterales (Clean Architecture R5).
 */
object CalculadorCompensacionPausa {

    const val MS_POR_DIA = 1000L * 60 * 60 * 24

    fun calcular(
        pausadoEnMs: Long?,
        pausadoHastaMs: Long?,
        ahoraMs: Long,
        fechaFinActualMs: Long,
        fechaFinOriginalMs: Long? = null,
        diasPausaCompensadosPrevios: Int = 0
    ): ResultadoCompensacionPausa {
        val fOriginalMs = if (fechaFinOriginalMs != null && fechaFinOriginalMs > 0L) {
            fechaFinOriginalMs
        } else if (fechaFinActualMs > 0L && diasPausaCompensadosPrevios > 0) {
            fechaFinActualMs - (diasPausaCompensadosPrevios.toLong() * MS_POR_DIA)
        } else {
            fechaFinActualMs
        }

        if (pausadoEnMs == null || pausadoEnMs <= 0L) {
            return ResultadoCompensacionPausa(
                diasCompensados = 0,
                fechaFinEfectivaMs = fechaFinActualMs,
                fechaFinOriginalFijadaMs = fOriginalMs,
                diasPausaCompensadosTotal = diasPausaCompensadosPrevios
            )
        }

        // Techo de justicia: si pausadoHasta ya expiró antes de ahoraMs,
        // no se exceden los días acordados de la pausa programada.
        val finEfectivoMs = if (pausadoHastaMs != null && pausadoHastaMs > 0L && pausadoHastaMs < ahoraMs) {
            pausadoHastaMs
        } else {
            ahoraMs
        }

        val diasCompensados = if (finEfectivoMs > pausadoEnMs) {
            ((finEfectivoMs - pausadoEnMs) / MS_POR_DIA).coerceAtLeast(0L).toInt()
        } else {
            0
        }

        val totalAcumulado = diasPausaCompensadosPrevios + diasCompensados

        // VERDAD ABSOLUTA ANCLADA A LA ORIGINAL (Espejo de BrixoPanel):
        // fechaFinCompensada = fOriginalMs + totalAcumulado
        val fechaFinCompensadaMs = if (fOriginalMs > 0L && totalAcumulado > 0) {
            fOriginalMs + (totalAcumulado.toLong() * MS_POR_DIA)
        } else if (fechaFinActualMs > 0L) {
            fechaFinActualMs
        } else {
            0L
        }

        return ResultadoCompensacionPausa(
            diasCompensados = diasCompensados,
            fechaFinEfectivaMs = fechaFinCompensadaMs,
            fechaFinOriginalFijadaMs = fOriginalMs,
            diasPausaCompensadosTotal = totalAcumulado
        )
    }
}
