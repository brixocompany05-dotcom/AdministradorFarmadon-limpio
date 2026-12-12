package com.app.administradorfarmadon.ventas.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Escribe el resumen operativo que lee BrixoPanel después de cada venta.
 *
 * La fuente de verdad son las ventas reales de cada sede. El escritor recalcula
 * los períodos (hoy, semana, mes, trimestre), el top de productos del día y el
 * desglose fiscal, y deja el resultado en:
 * - `farmacias/{id}/metricas_operativas/resumen_actual`
 * - `farmacias/{id}/sucursales/{sede}` (ventasHoy, ticketsHoy, ticketPromedio)
 *
 * Corre fuera del hilo de la venta: el cliente cobra sin esperar este cálculo.
 * Si falla, se registra y la venta ya quedó asentada; el próximo cobro reintenta.
 */
object MetricasOperativasWriter {

    private const val TAG = "MetricasOperativas"
    private const val LIMITE_VENTAS = 5000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val db: FirebaseFirestore get() = FarmadonFirestore.db

    /** Dispara el recálculo en segundo plano; nunca bloquea el cobro. */
    fun actualizar(farmaciaId: String) {
        if (farmaciaId.isBlank()) return
        scope.launch {
            try {
                recalcular(farmaciaId)
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo recalcular el resumen operativo: ${e.message}", e)
            }
        }
    }

    private suspend fun recalcular(farmaciaId: String) {
        val farmRef = db.collection("farmaciapp").document("app")
            .collection("farmacias").document(farmaciaId)

        val hoy = diaClave(Date())
        val inicioSemana = inicioSemana()
        val inicioMes = inicioMes()
        val inicioTrimestre = inicioTrimestre()

        val sedesSnap = farmRef.collection("sucursales").get().await()
        var totalHoy = 0.0
        var ticketsHoy = 0
        var totalSemana = 0.0
        var ticketsSemana = 0
        var totalMes = 0.0
        var ticketsMes = 0
        var totalTrimestre = 0.0
        val topProductos = mutableMapOf<String, ProductoAcumulado>()
        val boletas = mutableListOf<Map<String, Any?>>()
        val facturas = mutableListOf<Map<String, Any?>>()

        for (sede in sedesSnap.documents) {
            val ventasSnap = farmRef.collection("sucursales").document(sede.id)
                .collection("ventas")
                .whereGreaterThanOrEqualTo("diaClave", inicioTrimestre)
                .limit(LIMITE_VENTAS.toLong())
                .get()
                .await()

            val ventas = ventasSnap.documents
                .mapNotNull { it.data }
                .filter { (it["estado"] as? String) != "ANULADA" }

            val deHoy = ventas.filter { (it["diaClave"] as? String) == hoy }
            val deSemana = ventas.filter { (it["diaClave"] as? String)?.let { d -> d >= inicioSemana } == true }
            val deMes = ventas.filter { (it["diaClave"] as? String)?.let { d -> d >= inicioMes } == true }

            val sedeHoyTotal = deHoy.sumOf { totalDe(it) }
            val sedeHoyTickets = deHoy.size
            val sedeSemanaTotal = deSemana.sumOf { totalDe(it) }
            val sedeSemanaTickets = deSemana.size
            val sedeMesTotal = deMes.sumOf { totalDe(it) }
            val sedeMesTickets = deMes.size
            val sedeTrimestreTotal = ventas.sumOf { totalDe(it) }
            val sedeTrimestreTickets = ventas.size

            totalHoy += sedeHoyTotal
            ticketsHoy += sedeHoyTickets
            totalSemana += sedeSemanaTotal
            ticketsSemana += sedeSemanaTickets
            totalMes += sedeMesTotal
            ticketsMes += sedeMesTickets
            totalTrimestre += sedeTrimestreTotal

            val topSede = mutableMapOf<String, ProductoAcumulado>()
            deHoy.forEach { venta ->
                acumularProductos(venta, topProductos)
                when ((venta["tipoComprobante"] as? String)?.uppercase(Locale.US)) {
                    "FACTURA" -> facturas.add(venta)
                    else -> boletas.add(venta)
                }
            }
            deMes.forEach { venta -> acumularProductos(venta, topSede) }

            val sedeData = mutableMapOf<String, Any>()
            sedeData["ventasHoy"] = redondear2(sedeHoyTotal)
            sedeData["ticketsHoy"] = sedeHoyTickets.toLong()
            sedeData["ticketPromedio"] =
                if (sedeHoyTickets > 0) redondear2(sedeHoyTotal / sedeHoyTickets) else 0.0
            sedeData["ventasSemana"] = redondear2(sedeSemanaTotal)
            sedeData["ticketsSemana"] = sedeSemanaTickets.toLong()
            sedeData["ventasMes"] = redondear2(sedeMesTotal)
            sedeData["ticketsMes"] = sedeMesTickets.toLong()
            sedeData["proyeccionCierreMes"] = proyeccionMes(sedeMesTotal)
            sedeData["ventasTrimestre"] = redondear2(sedeTrimestreTotal)
            sedeData["ticketsTrimestre"] = sedeTrimestreTickets.toLong()
            sedeData["topProductos"] = construirTopProductos(topSede, sedeMesTotal)
            sedeData["facturacionSunat"] = construirFacturacion(deMes, sedeMesTotal)
            sedeData["ultimaVentaMs"] =
                deHoy.maxOfOrNull { (it["fechaHoraMs"] as? Number)?.toLong() ?: 0L } ?: 0L
            sede.reference.set(sedeData, SetOptions.merge()).await()
        }

        val productos = topProductos.entries
            .sortedByDescending { it.value.total }
            .take(5)
            .mapIndexed { index, entry ->
                mapOf(
                    "posicion" to index + 1,
                    "nombre" to entry.key,
                    "categoria" to "",
                    "unidadesVendidas" to entry.value.unidades,
                    "totalSoles" to redondear2(entry.value.total),
                    "porcentajeTotal" to if (totalHoy > 0) (entry.value.total / totalHoy * 100.0).toFloat() else 0f,
                    "tendencia" to "ESTABLE"
                )
            }

        val facturacion = mapOf(
            "boletasEmitidas" to boletas.size,
            "boletasMonto" to redondear2(boletas.sumOf { totalDe(it) }),
            "facturasEmitidas" to facturas.size,
            "facturasMonto" to redondear2(facturas.sumOf { totalDe(it) }),
            "notasCredito" to 0,
            "notasCreditoMonto" to 0.0,
            "totalOperaciones" to ticketsHoy,
            "totalFacturado" to redondear2(totalHoy)
        )

        val hoyCal = Calendar.getInstance(VentasRepository.TIMEZONE_LIMA).apply { time = Date() }
        val diaDelMes = hoyCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val diasDelMes = hoyCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val proyeccion = if (totalMes > 0) redondear2(totalMes / diaDelMes * diasDelMes) else 0.0

        farmRef.collection("metricas_operativas").document("resumen_actual").set(
            mapOf(
                "clienteId" to farmaciaId,
                "ventasHoy" to redondear2(totalHoy),
                "ticketsHoy" to ticketsHoy.toLong(),
                "ticketPromedioHoy" to if (ticketsHoy > 0) redondear2(totalHoy / ticketsHoy) else 0.0,
                "comparativaHoyPct" to 0.0,
                "ventasSemana" to redondear2(totalSemana),
                "ticketsSemana" to ticketsSemana.toLong(),
                "comparativaSemanaPct" to 0.0,
                "ventasMes" to redondear2(totalMes),
                "ticketsMes" to ticketsMes.toLong(),
                "proyeccionCierreMes" to proyeccion,
                "crecimientoMesPct" to 0.0,
                "ventasTrimestre" to redondear2(totalTrimestre),
                "demandaHoraria" to emptyList<Map<String, Any?>>(),
                "horaMayorDemanda" to "",
                "topProductos" to productos,
                "facturacionSunat" to facturacion,
                "updatedAt" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        ).await()
    }

    private fun diaClave(fecha: Date): String =
        VentasRepository.formatoDiaClave().format(fecha)

    private fun inicioSemana(): String {
        val cal = Calendar.getInstance(VentasRepository.TIMEZONE_LIMA).apply {
            time = Date()
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            firstDayOfWeek = Calendar.MONDAY
        }
        while (cal.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return diaClave(cal.time)
    }

    private fun inicioMes(): String {
        val cal = Calendar.getInstance(VentasRepository.TIMEZONE_LIMA).apply {
            time = Date()
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return diaClave(cal.time)
    }

    private fun inicioTrimestre(): String {
        val cal = Calendar.getInstance(VentasRepository.TIMEZONE_LIMA).apply {
            time = Date()
            val mes = get(Calendar.MONTH)
            set(Calendar.MONTH, (mes / 3) * 3)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return diaClave(cal.time)
    }

    private fun totalDe(venta: Map<String, Any?>): Double =
        (venta["total"] as? Number)?.toDouble() ?: 0.0

    private fun acumularProductos(
        venta: Map<String, Any?>,
        acumulado: MutableMap<String, ProductoAcumulado>
    ) {
        val items = venta["items"] as? List<*> ?: return
        items.forEach { raw ->
            val item = raw as? Map<*, *> ?: return@forEach
            val nombre = (item["nombreProducto"] as? String)?.trim().orEmpty()
            if (nombre.isBlank()) return@forEach
            val cantidad = (item["cantidad"] as? Number)?.toInt() ?: 0
            val subtotal = (item["subtotal"] as? Number)?.toDouble() ?: 0.0
            val actual = acumulado[nombre] ?: ProductoAcumulado()
            acumulado[nombre] = ProductoAcumulado(
                unidades = actual.unidades + cantidad,
                total = actual.total + subtotal
            )
        }
    }

    private fun proyeccionMes(totalMes: Double): Double {
        if (totalMes <= 0.0) return 0.0
        val cal = Calendar.getInstance(VentasRepository.TIMEZONE_LIMA).apply { time = Date() }
        val dia = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val dias = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        return redondear2(totalMes / dia * dias)
    }

    private fun construirTopProductos(
        acumulado: Map<String, ProductoAcumulado>,
        total: Double
    ): List<Map<String, Any>> {
        return acumulado.entries
            .sortedByDescending { it.value.total }
            .take(5)
            .mapIndexed { index, entry ->
                mapOf(
                    "posicion" to index + 1,
                    "nombre" to entry.key,
                    "categoria" to "",
                    "unidadesVendidas" to entry.value.unidades,
                    "totalSoles" to redondear2(entry.value.total),
                    "porcentajeTotal" to if (total > 0) (entry.value.total / total * 100.0).toFloat() else 0f,
                    "tendencia" to "ESTABLE"
                )
            }
    }

    private fun construirFacturacion(
        ventas: List<Map<String, Any?>>,
        total: Double
    ): Map<String, Any> {
        val boletas = ventas.filter {
            (it["tipoComprobante"] as? String)?.uppercase(Locale.US) != "FACTURA"
        }
        val facturas = ventas.filter {
            (it["tipoComprobante"] as? String)?.uppercase(Locale.US) == "FACTURA"
        }
        return mapOf(
            "boletasEmitidas" to boletas.size,
            "boletasMonto" to redondear2(boletas.sumOf { totalDe(it) }),
            "facturasEmitidas" to facturas.size,
            "facturasMonto" to redondear2(facturas.sumOf { totalDe(it) }),
            "notasCredito" to 0,
            "notasCreditoMonto" to 0.0,
            "totalOperaciones" to ventas.size,
            "totalFacturado" to redondear2(total)
        )
    }

    private fun redondear2(valor: Double): Double =
        kotlin.math.round(valor * 100.0) / 100.0

    private data class ProductoAcumulado(
        val unidades: Int = 0,
        val total: Double = 0.0
    )
}
