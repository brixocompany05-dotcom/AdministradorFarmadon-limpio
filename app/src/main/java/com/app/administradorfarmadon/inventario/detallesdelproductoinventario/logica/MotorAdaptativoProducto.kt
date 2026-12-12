package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import kotlin.math.roundToInt

/**
 * Perfil adaptativo calculado con datos reales de rotación, quiebres, lotes FEFO y tendencia.
 *
 * No usa reglas rígidas aisladas: combina señales continuas normalizadas [0.0..1.0]
 * para ajustar el nivel de servicio (Z) y la anticipación de vencimiento.
 */
data class PerfilAdaptativoProducto(
    val velocidadAdaptativaDiaria: Double,
    val factorServicioZ: Double,
    val riesgoQuiebre: Double,
    val riesgoVencimiento: Double,
    val riesgoInmovilizado: Double,
    val indiceSalud: Int,
    val adelantarDiasVencimiento: Int,
    val resumenEjecutivo: String
)

/**
 * Motor adaptativo basado en datos reales del producto (EWMA + retroalimentación de riesgo).
 *
 * - Si el producto sufre quiebres o acelera ventas, eleva el factor de servicio (hasta 99%)
 *   para no perder ventas.
 * - Si el producto acumula unidades en riesgo de vencer antes de venderse, reduce el exceso
 *   de colchón (hasta 90%) y adelanta la ventana de alerta para evitar pérdidas por caducidad.
 * - Si un producto activo tiene stock pero cero ventas recientes, marca riesgo de inmovilizado
 *   ("stock escondido") y fuerza vigilancia temprana de vencimiento.
 */
object MotorAdaptativoProducto {

    const val Z_MINIMO = 1.28 // ~90% servicio (prioriza no vencer)
    const val Z_BASE = 1.65   // ~95% servicio estándar
    const val Z_MAXIMO = 2.33 // ~99% servicio (protección alta contra quiebres)

    fun evaluar(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        leadDias: Int
    ): PerfilAdaptativoProducto {
        val stockVendible = producto.stockVendible.coerceAtLeast(0.0)
        val stockTotal = producto.stockDisponibleFisico.coerceAtLeast(stockVendible)
        val promedioPlano = (resumen.totalConsumoFisico30Dias / 30.0).coerceAtLeast(0.0)
        val velocidadEwma = resumen.demandaDiariaAdaptativa.coerceAtLeast(0.0)

        // Si estuvo agotado o acelerando, protegemos contra el sesgo de ventas perdidas.
        val velocidadReal = when {
            stockVendible <= 0.001 && promedioPlano > 0.0 -> maxOf(velocidadEwma, promedioPlano)
            velocidadEwma > 0.0 -> velocidadEwma
            else -> promedioPlano
        }

        // 1. Señal continua de riesgo de quiebre [0..1]
        val coberturaDias = if (velocidadReal > 0.001) stockVendible / velocidadReal else Double.POSITIVE_INFINITY
        val riesgoQuiebre = when {
            !producto.activo -> 0.0
            stockVendible <= 0.001 && resumen.ventasNetas30Dias > 0 -> 1.0
            leadDias > 0 && coberturaDias < leadDias ->
                ((leadDias - coberturaDias) / leadDias.toDouble()).coerceIn(0.15, 0.95)
            producto.stockMinimoBase > 0.0 && stockVendible <= producto.stockMinimoBase -> 0.55
            else -> 0.0
        }

        // 2. Señal continua de riesgo de vencimiento FEFO [0..1]
        val riesgoVencimiento = if (stockTotal > 0.001 && resumen.totalUnidadesRiesgoVencimiento > 0.0) {
            (resumen.totalUnidadesRiesgoVencimiento / stockTotal).coerceIn(0.0, 1.0)
        } else if (resumen.hayLotesEnRiesgo) {
            0.35
        } else {
            0.0
        }

        // 3. Señal de stock inmovilizado ("escondido" en estantería sin rotación) [0..1]
        val riesgoInmovilizado = when {
            !producto.activo -> 0.0
            stockVendible > 0.001 && resumen.ventasNetas30Dias == 0 -> 0.75
            stockVendible > 0.001 && velocidadReal > 0.001 && (stockVendible / velocidadReal) > 120.0 -> 0.50
            else -> 0.0
        }

        // 4. Factor Z adaptativo por balance de riesgos (quiebre sube Z, vencimiento/inmovilizado baja Z)
        val ajusteZ = (riesgoQuiebre * 0.68) - (maxOf(riesgoVencimiento, riesgoInmovilizado * 0.6) * 0.45)
        val zAdaptativo = (Z_BASE + ajusteZ).coerceIn(Z_MINIMO, Z_MAXIMO)

        // 5. Adelanto de alerta de vencimiento cuando hay riesgo real o stock detenido
        val adelantoDias = when {
            riesgoVencimiento >= 0.30 || riesgoInmovilizado >= 0.70 -> 30
            riesgoVencimiento > 0.0 -> 30
            else -> 0
        }

        // 6. Índice de salud [0..100]
        val pausadoConStock = !producto.activo && stockTotal > 0.001
        val penalizacionPausado = if (pausadoConStock) 35.0 else 0.0
        val penalizacion = (riesgoQuiebre * 42.0) + (riesgoVencimiento * 40.0) + (riesgoInmovilizado * 22.0) + penalizacionPausado
        val indiceSalud = (100.0 - penalizacion).roundToInt().coerceIn(0, 100)

        val resumenTexto = when {
            pausadoConStock -> "Está oculto en caja pero aún tiene stock: actívalo o retira las existencias."
            riesgoVencimiento >= 0.30 -> "Hay unidades en riesgo de vencer: conviene adelantar alertas y no sobre-comprar."
            stockVendible <= 0.001 && resumen.ventasNetas30Dias > 0 -> "Producto agotado con ventas recientes: conviene reponer y proteger el mínimo."
            riesgoQuiebre >= 0.60 -> "Stock bajo frente a su ritmo de venta: conviene reforzar el mínimo."
            riesgoInmovilizado >= 0.70 -> "Stock sin movimiento reciente: conviene vigilar su fecha de vencimiento."
            else -> "Equilibrio saludable entre rotación, entrega y vencimiento."
        }

        return PerfilAdaptativoProducto(
            velocidadAdaptativaDiaria = velocidadReal,
            factorServicioZ = zAdaptativo,
            riesgoQuiebre = riesgoQuiebre,
            riesgoVencimiento = riesgoVencimiento,
            riesgoInmovilizado = riesgoInmovilizado,
            indiceSalud = indiceSalud,
            adelantarDiasVencimiento = adelantoDias,
            resumenEjecutivo = resumenTexto
        )
    }
}
