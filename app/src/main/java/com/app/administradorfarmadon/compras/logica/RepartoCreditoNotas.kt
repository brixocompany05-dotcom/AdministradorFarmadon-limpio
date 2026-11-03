package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.CreditoDisponibleNota

/**
 * Reparte el consumo de las notas de crédito seleccionadas respetando un tope.
 *
 * Regla de negocio (R25, F1): al aplicar crédito a una factura, el consumo total nunca
 * puede superar el saldo pendiente de esa factura. Este reparto consume las notas en el
 * mismo orden en que se muestran (primero la más antigua), toma lo máximo posible de cada
 * una hasta cubrir el tope y deja el resto disponible para la próxima compra, sin obligar
 * a la persona a hacer cuentas ni bloquear operaciones contables válidas.
 *
 * @param creditosDisponibles Notas disponibles del proveedor en su orden de presentación.
 * @param seleccionadas Mapa creditoId -> monto marcado por la persona a consumir.
 * @param tope Límite máximo a consumir (saldo pendiente de la factura) o null sin tope.
 * @return Mapa creditoId -> monto efectivo a consumir (menor o igual al tope y a lo disponible).
 */
fun repartirConsumoNotas(
    creditosDisponibles: List<CreditoDisponibleNota>,
    seleccionadas: Map<String, Double>,
    tope: Double?
): Map<String, Double> {
    val salida = LinkedHashMap<String, Double>()
    var restante = tope ?: Double.MAX_VALUE
    for (credito in creditosDisponibles) {
        val marcado = seleccionadas[credito.creditoId] ?: continue
        if (marcado <= 0.0 || restante <= 0.0001) continue
        val consumo = minOf(marcado, credito.montoDisponible, restante)
        if (consumo <= 0.0001) continue
        restante -= consumo
        salida[credito.creditoId] = MonedaHelper.redondearMoneda(consumo)
    }
    return salida
}
