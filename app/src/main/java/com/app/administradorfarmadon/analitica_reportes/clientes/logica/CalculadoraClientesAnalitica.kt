package com.app.administradorfarmadon.analitica_reportes.clientes.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.ClientesAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.ResumenClienteKpi
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale

/**
 * Calculadora pura y determinista para el módulo de Clientes y Recurrencia (R4, R8, R12).
 */
object CalculadoraClientesAnalitica {

    fun calcularClientes(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>
    ): ClientesAnalytics {
        val noAnuladas = ventas.filter { it.estado != Venta.ESTADO_ANULADA }
        val devsByVentaId = devoluciones.groupBy { it.ventaId }

        val clientesMap = mutableMapOf<String, ResumenClienteKpi>()
        var cantIdentificados = 0
        var cantAnonimos = 0

        for (v in noAnuladas) {
            val montoDev = devsByVentaId[v.id]?.sumOf { it.montoReembolso } ?: 0.0
            val netoVenta = (v.total - montoDev).coerceAtLeast(0.0)
            if (netoVenta <= 0.0) continue

            val doc = v.cliente.numeroDocumento.trim()
            val nom = v.cliente.nombre.trim()
            val esAnonimo = doc.isBlank() && (nom.isBlank() || nom.equals("Consumidor Final", ignoreCase = true))

            if (esAnonimo) {
                cantAnonimos++
            } else {
                cantIdentificados++
            }

            val cid = when {
                v.cliente.clienteId.isNotBlank() && v.cliente.clienteId != "CONSUMIDOR_FINAL" -> v.cliente.clienteId.trim()
                doc.isNotBlank() -> doc
                nom.isNotBlank() && !nom.equals("Consumidor Final", ignoreCase = true) -> nom.uppercase(Locale.ROOT)
                else -> "CONSUMIDOR_FINAL"
            }
            val cNom = when {
                nom.isNotBlank() && !nom.equals("Consumidor Final", ignoreCase = true) -> nom
                doc.isNotBlank() -> "Cliente $doc"
                else -> "Consumidor Final"
            }

            val previo = clientesMap[cid]
            if (previo == null) {
                clientesMap[cid] = ResumenClienteKpi(
                    clienteId = cid,
                    documento = doc,
                    nombre = cNom,
                    totalCompradoNeto = AnaliticaCalculadora.redondear2(netoVenta),
                    cantidadCompras = if (netoVenta > 0.0) 1 else 0,
                    ultimaCompraMs = v.fechaHoraMs
                )
            } else {
                val mejorNombre = when {
                    nom.isNotBlank() && !nom.equals("Consumidor Final", ignoreCase = true) && !nom.startsWith("Cliente ") -> nom
                    previo.nombre.isNotBlank() && !previo.nombre.equals("Consumidor Final", ignoreCase = true) && !previo.nombre.startsWith("Cliente ") -> previo.nombre
                    cNom.isNotBlank() -> cNom
                    else -> previo.nombre
                }
                val mejorDoc = if (doc.isNotBlank()) doc else previo.documento
                clientesMap[cid] = previo.copy(
                    documento = mejorDoc,
                    nombre = mejorNombre,
                    totalCompradoNeto = AnaliticaCalculadora.redondear2(previo.totalCompradoNeto + netoVenta),
                    cantidadCompras = previo.cantidadCompras + (if (netoVenta > 0.0) 1 else 0),
                    ultimaCompraMs = maxOf(previo.ultimaCompraMs, v.fechaHoraMs)
                )
            }
        }

        val clientesReales = clientesMap.values.filter { it.clienteId != "CONSUMIDOR_FINAL" }
        val totalClientes = clientesReales.size + cantAnonimos
        val nuevos = clientesReales.count { it.cantidadCompras == 1 }
        val recurrentes = clientesReales.count { it.cantidadCompras > 1 }

        val central = AnaliticaCalculadora.calcular(ventas, devoluciones)
        val ticketPromedio = central.ticketPromedio

        val rankingIdentificados = clientesReales
            .filter { (it.documento.isNotBlank() || !it.nombre.equals("Consumidor Final", ignoreCase = true)) && it.totalCompradoNeto > 0.0 }
            .sortedByDescending { it.totalCompradoNeto }
            .take(10)

        return ClientesAnalytics(
            totalClientesAtendidos = totalClientes,
            clientesIdentificados = cantIdentificados,
            clientesAnonimos = cantAnonimos,
            clientesNuevos = nuevos,
            clientesRecurrentes = recurrentes,
            ticketPromedioCliente = ticketPromedio,
            rankingClientes = rankingIdentificados
        )
    }
}
