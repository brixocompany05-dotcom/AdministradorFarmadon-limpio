package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Un pedido real con su emisión y su primera recepción física.
 *
 * @param emisionMs Momento en que se emitió la orden.
 * @param primeraRecepcionMs Momento de la primera entrega física.
 */
data class PedidoRitmo(
    val emisionMs: Long,
    val primeraRecepcionMs: Long
)

/**
 * Ritmo real medido de un proveedor. No hay ningún campo que la persona rellene.
 *
 * @param tiempoReposicionDias Días enteros desde el pedido hasta la primera
 *   recepción. Es el valor que usa el punto de pedido.
 * @param muestrasReposicion Cuántos pedidos respaldan ese tiempo.
 * @param variabilidadReposicionDias Desviación estándar de esos días.
 * @param cicloCompraDias Días enteros entre pedidos consecutivos.
 * @param muestrasCiclo Cuántos intervalos respaldan el ciclo.
 */
data class RitmoReposicion(
    val tiempoReposicionDias: Int?,
    val muestrasReposicion: Int,
    val variabilidadReposicionDias: Double,
    val cicloCompraDias: Int?,
    val muestrasCiclo: Int
)

/**
 * Calculadora pura del ritmo de reposición de un proveedor.
 *
 * Reglas:
 * - Mediana, no promedio: una entrega tardía no arruina el cálculo.
 * - Se descartan tiempos negativos o mayores a 90 días (dato roto).
 * - El ciclo se mide entre pedidos consecutivos con recepción física.
 * - Sin muestras suficientes se devuelve null; jamás se inventa un tiempo.
 */
object CalculadoraRitmoReposicion {

    private const val DIA_MS = 86_400_000.0
    private const val MAX_DIAS_REPOSICION = 90.0
    private const val MAX_DIAS_CICLO = 180.0

    /**
     * Calcula el ritmo del proveedor a partir de sus pedidos reales.
     *
     * @param pedidos Pedidos con emisión y primera recepción.
     * @return Ritmo medido; los valores sin muestra quedan en null.
     */
    fun calcular(pedidos: List<PedidoRitmo>): RitmoReposicion {
        val diasReposicion = pedidos.mapNotNull { pedido ->
            val emision = pedido.emisionMs
            val recepcion = pedido.primeraRecepcionMs
            if (emision <= 0L || recepcion <= 0L || recepcion < emision) return@mapNotNull null
            val dias = (recepcion - emision) / DIA_MS
            if (dias > MAX_DIAS_REPOSICION) null else dias
        }

        val medianaReposicion = mediana(diasReposicion)
        val tiempoReposicion = medianaReposicion?.let { ceil(it).toInt().coerceAtLeast(1) }
        val variabilidad = if (diasReposicion.size >= 2) desviacion(diasReposicion) else 0.0

        val pedidosValidos = pedidos
            .filter { pedido ->
                pedido.emisionMs > 0L &&
                    pedido.primeraRecepcionMs >= pedido.emisionMs &&
                    (pedido.primeraRecepcionMs - pedido.emisionMs) / DIA_MS <= MAX_DIAS_REPOSICION
            }
            .sortedBy { it.emisionMs }

        val intervalosCiclo = pedidosValidos
            .zipWithNext { anterior, siguiente ->
                (siguiente.emisionMs - anterior.emisionMs) / DIA_MS
            }
            .filter { it in 1.0..MAX_DIAS_CICLO }

        val medianaCiclo = mediana(intervalosCiclo)
        val ciclo = medianaCiclo?.let { ceil(it).toInt().coerceAtLeast(1) }

        return RitmoReposicion(
            tiempoReposicionDias = tiempoReposicion,
            muestrasReposicion = diasReposicion.size,
            variabilidadReposicionDias = variabilidad,
            cicloCompraDias = ciclo,
            muestrasCiclo = intervalosCiclo.size
        )
    }

    /**
     * Mediana de una lista; null si está vacía.
     *
     * @param valores Números reales.
     * @return Mediana o null.
     */
    private fun mediana(valores: List<Double>): Double? {
        if (valores.isEmpty()) return null
        val ordenados = valores.sorted()
        val medio = ordenados.size / 2
        return if (ordenados.size % 2 == 0) {
            (ordenados[medio - 1] + ordenados[medio]) / 2.0
        } else {
            ordenados[medio]
        }
    }

    /**
     * Desviación estándar poblacional de una lista no vacía.
     *
     * @param valores Números reales.
     * @return Desviación estándar.
     */
    private fun desviacion(valores: List<Double>): Double {
        val media = valores.average()
        val varianza = valores.sumOf { valor ->
            val delta = valor - media
            delta * delta
        } / valores.size
        return sqrt(varianza)
    }
}
