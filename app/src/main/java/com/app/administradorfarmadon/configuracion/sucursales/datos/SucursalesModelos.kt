package com.app.administradorfarmadon.configuracion.sucursales.datos

import java.util.Locale

/**
 * Series fiscales únicas por sucursal derivadas de forma determinista.
 * SUNAT UBL 2.1: Boletas inician con 'B' (B001), Facturas con 'F' (F001),
 * Notas de Crédito de Boleta inician con 'B' (BC01) y de Factura con 'F' (FC01).
 */
data class SeriesFiscalesSede(
    val serieBoleta: String,
    val serieFactura: String,
    val serieNotaCreditoBoleta: String,
    val serieNotaCreditoFactura: String
)

/**
 * Regla de derivación determinista (única fuente de verdad para toda la app):
 * indice 1 -> B001 / F001 / BC01 / FC01
 * indice 2 -> B002 / F002 / BC02 / FC02
 */
fun derivarSeriesPorIndice(indice: Long): SeriesFiscalesSede {
    val idx = indice.coerceAtLeast(1L)
    val num3 = String.format(Locale.US, "%03d", idx)
    val num2 = String.format(Locale.US, "%02d", idx)
    return SeriesFiscalesSede(
        serieBoleta = "B$num3",
        serieFactura = "F$num3",
        serieNotaCreditoBoleta = "BC$num2",
        serieNotaCreditoFactura = "FC$num2"
    )
}

/**
 * Índice de series fiscales reservado para la Sede Principal (B001 / F001).
 *
 * Ninguna sede adicional recibe jamás este índice: las nuevas nacen desde
 * [INDICE_MINIMO_SERIE_SEDE_NUEVA] en adelante. Así la Principal y las
 * sucursales nunca comparten talonario ante SUNAT.
 */
const val INDICE_SERIE_SEDE_PRINCIPAL = 1L

/**
 * Índice mínimo de series fiscales para una sede adicional (B002 / F002).
 *
 * Aunque el contador de la farmacia falte o valga 1, la sede nueva siempre
 * parte desde aquí y salta los índices que otra sede ya tenga ocupados.
 */
const val INDICE_MINIMO_SERIE_SEDE_NUEVA = 2L

/**
 * Recupera el índice numérico que dio origen a una serie de boleta guardada.
 *
 * La boleta es la portadora del índice (la factura espeja el mismo número),
 * por eso basta con leerla para saber qué índices ya están ocupados.
 *
 * @param serie Serie guardada en la sede (ej. "B001"). Acepta minúsculas y espacios.
 * @return El índice (1 para "B001") o null si está vacía o no tiene formato válido.
 */
fun indiceDesdeSerieBoleta(serie: String): Long? {
    val limpia = serie.trim().uppercase(Locale.US)
    val numero = Regex("^B(\\d+)$").find(limpia)?.groupValues?.getOrNull(1)?.toLongOrNull()
    return numero?.takeIf { it > 0L }
}

/**
 * Busca el primer índice libre desde un punto de partida, saltando los ocupados.
 *
 * @param desde Índice donde se empieza a buscar (se respeta mínimo 1).
 * @param usados Índices que otra sede ya tiene en su serie de boleta.
 * @return El primer índice libre mayor o igual a [desde].
 */
fun siguienteIndiceLibre(desde: Long, usados: Set<Long>): Long {
    var candidato = desde.coerceAtLeast(1L)
    while (usados.contains(candidato)) {
        candidato++
    }
    return candidato
}

/**
 * Siguiente código interno de sede (SEDE-02, SEDE-03...).
 *
 * Única regla de numeración para cliente y servidor: máximo sufijo numérico
 * en uso + 1, calculado sobre documentos/códigos reales (jamás size+1, que
 * colisiona tras borrados). El SEDE-01 está reservado a la Sede Principal:
 * una sede adicional jamás lo recibe aunque no haya códigos previos.
 *
 * @param codigosEnUso Códigos actuales (se ignoran vacíos y malformados).
 * @return El siguiente código libre, como mínimo SEDE-02.
 */
fun siguienteCodigoSede(codigosEnUso: List<String?>): String {
    val maxNum = codigosEnUso.mapNotNull { codigo ->
        codigo?.let { Regex("""SEDE-0*(\d+)""").find(it)?.groupValues?.getOrNull(1)?.toIntOrNull() }
    }.maxOrNull() ?: 0
    val siguiente = maxOf(maxNum + 1, 2)
    return "SEDE-0$siguiente"
}

data class InfoPlanCliente(
    val planId: String = "",
    val planNombre: String = "Plan Estándar",
    val maxSucursales: Int = 1,
    // Verdad honesta: la suscripción existe pero BRIXO no escribió el límite.
    // La app no inventa un "1/1": muestra que falta configuración del panel central.
    val limiteNoConfigurado: Boolean = false
)

sealed class ManejoPersonalEliminacion {
    object EliminarTodos : ManejoPersonalEliminacion()
    data class ReubicarTodos(val nuevaSucursalId: String, val nuevaSucursalNombre: String) : ManejoPersonalEliminacion()
    data class ReubicarIndividual(val destinos: Map<String, Pair<String, String>>) : ManejoPersonalEliminacion()
}
