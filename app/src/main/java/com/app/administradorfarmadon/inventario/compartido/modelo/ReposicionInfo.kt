package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Datos medidos para calcular una reposición real.
 *
 * No son configuración del producto: son una foto derivada de las ventas y
 * de los pedidos, escrita por la revisión automática. La pantalla de Compras
 * la usa para proponer cuánto pedir sin volver a leer el Kardex.
 *
 * @param demandaDiariaFisica Consumo neto diario en cajas/unidades maestras.
 * @param tiempoReposicionDias Días medidos desde el pedido hasta la entrega.
 * @param cicloCompraDias Días medidos entre pedidos consecutivos.
 * @param actualizadoMs Momento del servidor en que se midió esta foto.
 */
data class ReposicionInfo(
    var demandaDiariaFisica: Double = 0.0,
    var tiempoReposicionDias: Int = 0,
    var cicloCompraDias: Int = 0,
    var actualizadoMs: Long = 0L
)
