package com.app.administradorfarmadon.inventario.ajustesinventario.logica

import kotlin.math.abs

/**
 * Qué hacer con el estante después de contarlo (R25, F1).
 *
 * Es la única regla que decide si un conteo cuadra, falta o sobra. La usan el
 * panel de Ajustar y sus pruebas: el panel solo dibuja y enruta, jamás hace su
 * propia resta.
 */
enum class AccionAjusteConteo {
    /** Lo contado coincide con el sistema: no se escribe nada. */
    CUADRA,

    /** Hay menos en la repisa: sale la diferencia como error de inventario. */
    DESCONTAR,

    /** Hay más en la repisa: entra la diferencia como sobrante. */
    INGRESAR
}

/**
 * Resultado del conteo físico de un lote contra su cantidad en el sistema.
 *
 * @param contado Unidades reales que la persona vio en la repisa.
 * @param sistema Unidades que el sistema tiene registradas para ese lote.
 * @param diferencia Contado menos sistema (negativa = faltante).
 * @param faltante Unidades que faltan (0 si no falta nada).
 * @param sobrante Unidades que sobran (0 si no sobra nada).
 * @param accion Qué debe hacer la app con esta diferencia.
 */
data class DiferenciaConteo(
    val contado: Double,
    val sistema: Double,
    val diferencia: Double,
    val faltante: Double,
    val sobrante: Double,
    val accion: AccionAjusteConteo
) {
    /** Verdadero cuando el estante coincide con el sistema. */
    val cuadra: Boolean
        get() = accion == AccionAjusteConteo.CUADRA
}

/**
 * Regla del conteo físico: compara lo contado con el sistema.
 *
 * El margen de comparación es el mismo que usa Toda la app para cantidades
 * fraccionadas: por debajo de una milésima se considera que cuadra, para no
 * inventar ajustes de 0.0000001 por un redondeo de coma flotante.
 */
object AjusteConteoRegla {

    /** Margen por debajo del cual dos cantidades se consideran iguales. */
    const val MARGEN = 0.0001

    /**
     * Calcula la diferencia y la acción que corresponde.
     *
     * @param contado Lo que la persona contó (nulo = todavía no contó).
     * @param sistema Lo que dice el sistema para ese lote.
     * @return La decisión, o nulo si el conteo no es un número válido (R3:
     *   nunca se convierte un dato inválido en un ajuste de cero).
     */
    fun diferencia(contado: Double?, sistema: Double): DiferenciaConteo? {
        if (contado == null || contado.isNaN() || contado.isInfinite() || contado < 0.0) return null
        val enSistema = if (sistema.isNaN() || sistema < 0.0) 0.0 else sistema
        val resta = contado - enSistema
        val accion = when {
            abs(resta) <= MARGEN -> AccionAjusteConteo.CUADRA
            resta < 0.0 -> AccionAjusteConteo.DESCONTAR
            else -> AccionAjusteConteo.INGRESAR
        }
        return DiferenciaConteo(
            contado = contado,
            sistema = enSistema,
            diferencia = if (accion == AccionAjusteConteo.CUADRA) 0.0 else resta,
            faltante = if (resta < 0.0) -resta else 0.0,
            sobrante = if (resta > 0.0) resta else 0.0,
            accion = accion
        )
    }
}
