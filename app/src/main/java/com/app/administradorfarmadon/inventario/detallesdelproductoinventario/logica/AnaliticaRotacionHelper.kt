package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

data class VentaSemanal(
    val etiqueta: String,
    val rangoTexto: String,
    val unidadesVendidas: Double,
    val porcentajeSobreMax: Float
)

data class VentaPorPresentacion(
    val presentacionNombre: String,
    val unidadesVendidas: Double,
    val porcentajeTotal: Double
)

data class MetricasFinancierasProducto(
    val precioCompra: Double,
    val precioVenta: Double,
    val margenUnitarioDinero: Double,
    val margenPorcentaje: Double,
    val gananciaGenerada30Dias: Double,
    val capitalInmovilizadoStock: Double
)

enum class FrecuenciaDemanda(val etiqueta: String, val descripcion: String) {
    VENTA_DIARIA("VENTA DIARIA", "Demanda diaria continua"),
    VENTA_SEMANAL("VENTA SEMANAL", "Salida regular semanal"),
    BAJA_DEMANDA("BAJA FRECUENCIA", "Salidas esporádicas"),
    SIN_SALIDAS("SIN SALIDAS", "Sin ventas en 30 días")
}

data class ProyeccionLote(
    val loteId: String,
    val numeroLote: String,
    val vencimiento: String,
    val diasRestantes: Int?,
    val stockDisponible: Double, // stock físico total del lote (vendible + bloqueado)
    val stockVendible: Double,   // stock físico disponible para despacho
    val unidadesBloqueadas: Double, // unidades en cuarentena o retenidas operativamente
    val costoUnitario: Double,
    val unidadesEstimadasVenta: Double,
    val unidadesSobrantesPorVencimiento: Double, // sobrante estimado por caducidad/falta de demanda
    val unidadesSobrantesEstimadas: Double, // riesgo físico total = por vencimiento + bloqueadas
    val dineroEnRiesgo: Double,
    val estado: EstadoProyeccionLote,
    val explicacionSincera: String,
    val accionSugerida: String,
    val porcentajeVidaRestante: Float, // 0f a 1f para barra de vida útil del lote
    val fechaLimiteCanje: String // fecha sugerida antes de caducidad
)

enum class EstadoProyeccionLote {
    ROTACION_SEGURA,        // Se vende solo mucho antes de vencer
    ROTACION_AJUSTADA,      // Se terminará casi al límite de fecha
    RIESGO_SOBRANTE,        // Sobrarán unidades sin vender según ritmo actual
    SIN_ROTACION_ESTANCADO, // 0 ventas en el mes, riesgo de pérdida total
    VENCE_HOY_O_VENCIDO,    // Ya venció o vence hoy
    STOCK_EN_CUARENTENA     // Lote retenido o bloqueado operativamente
}

data class ResumenAnaliticaProducto(
    val totalVendidoUltimos30Dias: Double,
    val totalConsumoFisico30Dias: Double = totalVendidoUltimos30Dias,
    val promedioVentaDiaria: Double,
    val diasStockAutonomia: Int?,
    val tieneHistorialSuficiente: Boolean,
    val lotesAnalizados: List<ProyeccionLote>,
    val totalDineroEnRiesgo: Double,
    val totalDineroRiesgoInmediato: Double = 0.0,
    val totalDineroRiesgoProyectado: Double = 0.0,
    val totalUnidadesEnRiesgo: Double,
    val totalUnidadesRiesgoVencimiento: Double,
    val totalUnidadesBloqueadas: Double,
    val hayLotesEnRiesgo: Boolean,
    val tendenciaSemanas: List<VentaSemanal>,
    val tendenciaGeneral: String,
    val desglosePresentaciones: List<VentaPorPresentacion>,
    val metricasFinancieras: MetricasFinancierasProducto,
    val frecuenciaDemanda: FrecuenciaDemanda,
    val ritmoDetalle: String
)

data class VentaConsolidadaLinea(
    val ventaId: String,
    val fechaMs: Long,
    val presentacionId: String,
    val formatoComercial: String,
    val clavePresentacion: String,
    val cantidadBruta: Double,
    var cantidadRetornada: Double = 0.0,
    val consumoFisicoBruto: Double = cantidadBruta,
    var consumoFisicoRetornado: Double = 0.0
) {
    val cantidadNeta: Double
        get() = (cantidadBruta - cantidadRetornada).coerceAtLeast(0.0)

    val consumoFisicoNeto: Double
        get() = (consumoFisicoBruto - consumoFisicoRetornado).coerceAtLeast(0.0)
}

/**
 * Calculador puro y transparente del ritmo de ventas y riesgo de vencimiento.
 * Cero predicciones mágicas o tecnicismos inventados: se basa estrictamente
 * en lo que la farmacia vendió en su caja en los últimos 30 días.
 */
object AnaliticaRotacionHelper {

    private val sdfDiaMes = SimpleDateFormat("dd MMM", Locale.forLanguageTag("es-PE"))
    private val sdfDiaMesAnio = SimpleDateFormat("dd/MM/yyyy", Locale.US)

    fun calcular(
        producto: MoldeProductos,
        movimientos: List<MovimientoInventario>,
        ahoraMs: Long = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
    ): ResumenAnaliticaProducto {
        val diaMs = 86_400_000L
        // El mes móvil se define en un solo lugar (R25/F1): la consulta del
        // Kardex por fecha y este cálculo miran exactamente la misma ventana.
        val limiteInferior30Dias = RotacionStockHelper.inicioVentanaMs(ahoraMs)

        // 1. Consolidación de línea concreta: Vinculación exacta Venta ↔ Devolución/Anulación
        val lineasConsolidadas = consolidarLineasVenta(movimientos, producto, limiteInferior30Dias, ahoraMs)
        val ventas30Dias = lineasConsolidadas.filter { it.fechaMs in limiteInferior30Dias..ahoraMs }

        // Consumo físico verdadero (cajas, frascos, unidades de inventario de almacén)
        val totalConsumoFisico30Dias = ventas30Dias.sumOf { it.consumoFisicoNeto }
        // Despachos comerciales brutos (empaques, tabletas, blísteres)
        val totalVendidoComercial30Dias = ventas30Dias.sumOf { it.cantidadNeta }
        val promedioFisicoDiario = totalConsumoFisico30Dias / 30.0

        val stockActualFisico = producto.stockDisponibleFisico
        val diasAutonomia = when {
            stockActualFisico <= 0.001 && promedioFisicoDiario > 0.0001 -> 0
            promedioFisicoDiario > 0.0001 -> (stockActualFisico / promedioFisicoDiario).roundToInt()
            else -> null
        }

        // 2. Desglose en 4 Semanas Reales (Consumo físico neto por ventana semanal)
        val sem4Ms = ahoraMs - (7L * diaMs)
        val sem3Ms = ahoraMs - (14L * diaMs)
        val sem2Ms = ahoraMs - (21L * diaMs)
        val sem1Ms = ahoraMs - (28L * diaMs)

        fun consumoFisicoEnRango(desde: Long, hasta: Long): Double = ventas30Dias
            .filter { it.fechaMs in desde until hasta }
            .sumOf { it.consumoFisicoNeto }

        val uSem1 = consumoFisicoEnRango(sem1Ms, sem2Ms)
        val uSem2 = consumoFisicoEnRango(sem2Ms, sem3Ms)
        val uSem3 = consumoFisicoEnRango(sem3Ms, sem4Ms)
        val uSem4 = consumoFisicoEnRango(sem4Ms, ahoraMs + 1000L)

        val maxSemanal = maxOf(uSem1, uSem2, uSem3, uSem4, 0.001)

        val tendenciaSemanas = listOf(
            VentaSemanal("Hace 3 sem", "${sdfDiaMes.format(Date(sem1Ms))} - ${sdfDiaMes.format(Date(sem2Ms))}", uSem1, (uSem1 / maxSemanal).toFloat()),
            VentaSemanal("Hace 2 sem", "${sdfDiaMes.format(Date(sem2Ms))} - ${sdfDiaMes.format(Date(sem3Ms))}", uSem2, (uSem2 / maxSemanal).toFloat()),
            VentaSemanal("Sem. pasada", "${sdfDiaMes.format(Date(sem3Ms))} - ${sdfDiaMes.format(Date(sem4Ms))}", uSem3, (uSem3 / maxSemanal).toFloat()),
            VentaSemanal("Esta semana", "${sdfDiaMes.format(Date(sem4Ms))} - Hoy", uSem4, (uSem4 / maxSemanal).toFloat())
        )

        val tendenciaGeneral = when {
            totalConsumoFisico30Dias <= 0.001 -> "Sin ventas registradas en el mes"
            uSem4 > (uSem3 * 1.3) && uSem4 >= 1.0 -> "Demanda en aumento (+${((uSem4 - uSem3) / maxOf(uSem3, 1.0) * 100).roundToInt()}%)"
            uSem4 < (uSem3 * 0.7) && uSem3 >= 1.0 -> "Demanda a la baja (-${((uSem3 - uSem4) / uSem3 * 100).roundToInt()}%)"
            else -> "Rotación comercial estable"
        }

        // 3. Desglose Neto por Presentación / Formato de salida (Identidad Canónica por presentacionId)
        val desglosePresentaciones = ventas30Dias
            .groupBy { it.clavePresentacion }
            .map { (_, lineas) ->
                val primerFormato = lineas.first().formatoComercial
                val cant = lineas.sumOf { it.cantidadNeta }
                val pct = if (totalVendidoComercial30Dias > 0.001) (cant / totalVendidoComercial30Dias) * 100.0 else 0.0
                VentaPorPresentacion(primerFormato, cant, pct)
            }
            .filter { it.unidadesVendidas > 0.001 }
            .sortedByDescending { it.unidadesVendidas }

        // 4. Métricas Financieras y Rentabilidad (solo mercancía comprada aporta al costo)
        val costoLotesComprados = CostoRealLote.calcularCostoReferenciaProducto(producto.lotes.values)
        val precioCompra = when {
            costoLotesComprados > 0.0 -> costoLotesComprados
            producto.lotes.isNotEmpty() -> 0.0 // Si hay lotes pero ninguno comprado (ej. muestras o bonificados), costo real es 0.0
            producto.precioCompra > 0.0 -> producto.precioCompra
            else -> 0.0
        }
        val precioVenta = producto.precioVenta
        val esBonificadoOCostoCero = precioCompra <= 0.0 && producto.lotes.isNotEmpty()

        val margenUnitario = when {
            precioCompra > 0.0 -> (precioVenta - precioCompra).coerceAtLeast(0.0)
            esBonificadoOCostoCero && precioVenta > 0.0 -> precioVenta
            else -> 0.0
        }
        val margenPct = when {
            precioCompra > 0.0 && precioVenta > 0.0 -> (margenUnitario / precioVenta) * 100.0
            esBonificadoOCostoCero && precioVenta > 0.0 -> 100.0
            else -> 0.0
        }
        val ganancia30Dias = totalConsumoFisico30Dias * margenUnitario
        val capitalInmovilizado = producto.lotes.values.sumOf { lote ->
            val cantTotal = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
            val costoUnitario = CostoRealLote.costoUnitario(lote)
            cantTotal * costoUnitario
        }

        val metricasFinancieras = MetricasFinancierasProducto(
            precioCompra = precioCompra,
            precioVenta = precioVenta,
            margenUnitarioDinero = margenUnitario,
            margenPorcentaje = margenPct,
            gananciaGenerada30Dias = ganancia30Dias,
            capitalInmovilizadoStock = capitalInmovilizado
        )

        // 5. Ritmo y Frecuencia Real de Demanda (Matemáticamente exacto en unidades físicas)
        val (frecuenciaDemanda, ritmoDetalle) = when {
            totalConsumoFisico30Dias <= 0.001 -> {
                FrecuenciaDemanda.SIN_SALIDAS to "Sin salidas registradas en los últimos 30 días"
            }
            totalConsumoFisico30Dias >= 30.0 -> {
                val uDia = String.format(Locale.US, "%.1f", promedioFisicoDiario)
                FrecuenciaDemanda.VENTA_DIARIA to "$uDia unid/día · Salida diaria en mostrador"
            }
            totalConsumoFisico30Dias >= 4.0 -> {
                val semanasEnMes = 30.0 / 7.0 // ~4.28 semanas
                val uSem = totalConsumoFisico30Dias / semanasEnMes
                val diasEntreVentas = (30.0 / totalConsumoFisico30Dias).roundToInt()
                val uSemStr = if (abs(uSem - uSem.roundToInt()) < 0.25) {
                    "${uSem.roundToInt()}"
                } else {
                    String.format(Locale.US, "%.1f", uSem)
                }
                val intervaloTxt = if (diasEntreVentas <= 1) "cada día" else "cada $diasEntreVentas días"
                FrecuenciaDemanda.VENTA_SEMANAL to "~$uSemStr unid/semana (aprox. 1 $intervaloTxt)"
            }
            else -> {
                val cantInt = totalConsumoFisico30Dias.roundToInt()
                val diasEntreVentas = (30.0 / totalConsumoFisico30Dias).roundToInt()
                val textoVentas = if (cantInt == 1) "1 unidad en el mes" else "$cantInt unidades en el mes"
                FrecuenciaDemanda.BAJA_DEMANDA to "$textoVentas (cada ~$diasEntreVentas días)"
            }
        }

        // 6. Proyección Secuencial de Lotes por FEFO (Event-Driven Timeline)
        val lotesActivos = producto.lotes.values
            .filter { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }

        val proyeccionesLote = proyectarLotesSecuencialFefo(
            lotesActivos = lotesActivos,
            diasAlertaVencimiento = producto.diasAlertaVencimiento,
            promedioDiario = promedioFisicoDiario,
            totalVendido30Dias = totalConsumoFisico30Dias,
            ahoraMs = ahoraMs
        )

        val totalDineroEnRiesgo = proyeccionesLote.sumOf { it.dineroEnRiesgo }
        val totalDineroRiesgoInmediato = proyeccionesLote
            .filter { it.estado == EstadoProyeccionLote.VENCE_HOY_O_VENCIDO || it.estado == EstadoProyeccionLote.STOCK_EN_CUARENTENA }
            .sumOf { it.dineroEnRiesgo }
        val totalDineroRiesgoProyectado = proyeccionesLote
            .filter { it.estado == EstadoProyeccionLote.RIESGO_SOBRANTE || it.estado == EstadoProyeccionLote.SIN_ROTACION_ESTANCADO }
            .sumOf { it.dineroEnRiesgo }

        val totalUnidadesEnRiesgo = proyeccionesLote.sumOf { it.unidadesSobrantesEstimadas }
        val totalUnidadesRiesgoVencimiento = proyeccionesLote.sumOf { it.unidadesSobrantesPorVencimiento }
        val totalUnidadesBloqueadas = proyeccionesLote.sumOf { it.unidadesBloqueadas }
        val hayLotesEnRiesgo = proyeccionesLote.any {
            it.estado == EstadoProyeccionLote.RIESGO_SOBRANTE ||
            it.estado == EstadoProyeccionLote.SIN_ROTACION_ESTANCADO ||
            it.estado == EstadoProyeccionLote.VENCE_HOY_O_VENCIDO ||
            it.estado == EstadoProyeccionLote.STOCK_EN_CUARENTENA
        }

        return ResumenAnaliticaProducto(
            totalVendidoUltimos30Dias = totalConsumoFisico30Dias,
            totalConsumoFisico30Dias = totalConsumoFisico30Dias,
            promedioVentaDiaria = promedioFisicoDiario,
            diasStockAutonomia = diasAutonomia,
            tieneHistorialSuficiente = movimientos.isNotEmpty(),
            lotesAnalizados = proyeccionesLote,
            totalDineroEnRiesgo = totalDineroEnRiesgo,
            totalDineroRiesgoInmediato = totalDineroRiesgoInmediato,
            totalDineroRiesgoProyectado = totalDineroRiesgoProyectado,
            totalUnidadesEnRiesgo = totalUnidadesEnRiesgo,
            totalUnidadesRiesgoVencimiento = totalUnidadesRiesgoVencimiento,
            totalUnidadesBloqueadas = totalUnidadesBloqueadas,
            hayLotesEnRiesgo = hayLotesEnRiesgo,
            tendenciaSemanas = tendenciaSemanas,
            tendenciaGeneral = tendenciaGeneral,
            desglosePresentaciones = desglosePresentaciones,
            metricasFinancieras = metricasFinancieras,
            frecuenciaDemanda = frecuenciaDemanda,
            ritmoDetalle = ritmoDetalle
        )
    }

    /**
     * Consolidación de línea concreta: vincula retornos (devoluciones / anulaciones)
     * a su correspondiente venta original para calcular demanda neta verdadera.
     * Evita penalizar las ventas de los últimos 30 días con devoluciones de ventas antiguas.
     */
    fun consolidarLineasVenta(
        movimientos: List<MovimientoInventario>,
        producto: MoldeProductos,
        limiteInferior30Dias: Long,
        ahoraMs: Long
    ): List<VentaConsolidadaLinea> {
        val salidasVenta = movimientos.filter { mov ->
            val tipoUpper = mov.tipo.uppercase()
            val esVenta = (tipoUpper.contains("VENTA") || tipoUpper.contains("DISPENS")) &&
                    !tipoUpper.contains("ANULACION") &&
                    !tipoUpper.contains("DEVOLUCION")
            esVenta
        }

        val retornos = movimientos.filter { mov ->
            val tipoUpper = mov.tipo.uppercase()
            tipoUpper.contains("DEVOLUCION") || tipoUpper.contains("ANULACION")
        }

        val factorContenido = com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
            .factorContenido(producto.contenido, producto.presentaciones)

        fun calcularConsumoFisico(cantComercial: Double, cantTotalFisica: Double, presId: String): Double {
            val cantComAbs = abs(cantComercial)
            val cantTotAbs = abs(cantTotalFisica)
            return when {
                cantTotAbs > 0.000001 && abs(cantTotAbs - cantComAbs) > 0.000001 -> cantTotAbs
                presId.isNotBlank() && factorContenido > 1.0 -> {
                    val pres = producto.presentaciones.firstOrNull { it.presentacionId == presId }
                    if (pres != null && pres.cantidad > 0) {
                        val cantInterna = cantComAbs * pres.cantidad
                        com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper.stockFisicoParaVender(cantInterna, factorContenido)
                    } else if (cantTotAbs > 0.000001) cantTotAbs else cantComAbs
                }
                cantTotAbs > 0.000001 -> cantTotAbs
                else -> cantComAbs
            }
        }

        val lineasVenta = salidasVenta.map { mov ->
            val ms = if (mov.fechaMs > 0L) mov.fechaMs else parseFechaOEpoch(mov.fecha)
            val (clavePres, nomPres) = resolverIdentidadFormatoComercial(mov, producto)
            val idVenta = extraerIdVenta(mov)
            val cantBruta = abs(mov.cantidad)
            val consumoFisico = calcularConsumoFisico(mov.cantidad, mov.cantidadTotal, mov.presentacionId)

            VentaConsolidadaLinea(
                ventaId = idVenta,
                fechaMs = ms,
                presentacionId = mov.presentacionId,
                formatoComercial = nomPres,
                clavePresentacion = clavePres,
                cantidadBruta = cantBruta,
                consumoFisicoBruto = consumoFisico
            )
        }

        fun aplicarRetorno(linea: VentaConsolidadaLinea, cantComercial: Double, consumoFisico: Double) {
            val dispCom = linea.cantidadBruta - linea.cantidadRetornada
            val dispFis = linea.consumoFisicoBruto - linea.consumoFisicoRetornado
            linea.cantidadRetornada += minOf(cantComercial, dispCom)
            linea.consumoFisicoRetornado += minOf(consumoFisico, dispFis)
        }

        for (ret in retornos) {
            val cantRetorno = abs(ret.cantidad)
            if (cantRetorno <= 0.0001) continue
            val consumoFisicoRet = calcularConsumoFisico(ret.cantidad, ret.cantidadTotal, ret.presentacionId)

            val idVentaRef = extraerIdVenta(ret)
            val (clavePresRet, nomPresRet) = resolverIdentidadFormatoComercial(ret, producto)

            // 1. Vinculación directa con la línea exacta de venta (por id/ticket y formato)
            val lineaExacta = lineasVenta.firstOrNull { linea ->
                idVentaRef.isNotBlank() &&
                (linea.ventaId.equals(idVentaRef, ignoreCase = true) ||
                 idVentaRef.contains(linea.ventaId, ignoreCase = true) ||
                 linea.ventaId.contains(idVentaRef, ignoreCase = true)) &&
                (linea.clavePresentacion == clavePresRet || linea.formatoComercial.equals(nomPresRet, ignoreCase = true)) &&
                (linea.cantidadBruta - linea.cantidadRetornada) > 0.0001
            }

            if (lineaExacta != null) {
                aplicarRetorno(lineaExacta, cantRetorno, consumoFisicoRet)
                continue
            }

            // 2. Vinculación por comprobante en referencia
            val lineaPorRef = lineasVenta.firstOrNull { linea ->
                (ret.referenciaNumero.isNotBlank() && ret.referenciaNumero.contains(linea.ventaId, ignoreCase = true) ||
                 ret.referencia.isNotBlank() && ret.referencia.contains(linea.ventaId, ignoreCase = true)) &&
                (linea.clavePresentacion == clavePresRet || linea.formatoComercial.equals(nomPresRet, ignoreCase = true)) &&
                (linea.cantidadBruta - linea.cantidadRetornada) > 0.0001
            }

            if (lineaPorRef != null) {
                aplicarRetorno(lineaPorRef, cantRetorno, consumoFisicoRet)
                continue
            }

            // 3. Fallback solo si el retorno ocurrió en los últimos 30 días y no tiene venta vinculada explícita:
            val retMs = if (ret.fechaMs > 0L) ret.fechaMs else parseFechaOEpoch(ret.fecha)
            if (retMs in limiteInferior30Dias..ahoraMs) {
                val candidata = lineasVenta.filter {
                    it.fechaMs in limiteInferior30Dias..ahoraMs &&
                    (it.clavePresentacion == clavePresRet || it.formatoComercial.equals(nomPresRet, ignoreCase = true)) &&
                    (it.cantidadBruta - it.cantidadRetornada) > 0.0001
                }.maxByOrNull { it.fechaMs }

                if (candidata != null) {
                    aplicarRetorno(candidata, cantRetorno, consumoFisicoRet)
                }
            }
        }

        return lineasVenta
    }

    private fun extraerIdVenta(mov: MovimientoInventario): String {
        if (mov.referenciaId.isNotBlank()) return mov.referenciaId.trim()
        if (mov.referenciaNumero.isNotBlank()) {
            val entreParentesis = mov.referenciaNumero.substringAfter("(", "").substringBefore(")", "").trim()
            if (entreParentesis.isNotBlank()) return entreParentesis
            return mov.referenciaNumero.trim()
        }
        if (mov.id.startsWith("venta_")) return mov.id.removePrefix("venta_").substringBefore("_").trim()
        if (mov.id.startsWith("anulacion_")) return mov.id.removePrefix("anulacion_").substringBefore("_").trim()
        if (mov.id.startsWith("dev_")) return mov.id.removePrefix("dev_").substringBefore("_").trim()
        val matchVenta = Regex("""Venta\s+([A-Za-z0-9_-]+)""").find(mov.referencia)
        if (matchVenta != null) return matchVenta.groupValues[1].trim()
        return mov.id.trim()
    }

    /**
     * Simulación determinista por orden de caducidad (FEFO).
     * Modela una línea de tiempo continua para evitar multiplicación artificial de demanda
     * cuando coexisten múltiples lotes con vencimientos similares.
     * Separa estrictamente el riesgo por vencimiento del stock bloqueado en cuarentena.
     *
     * @param lotesActivos Lotes que participan en la proyección.
     * @param producto Ficha cuya ventana de aviso se aplica.
     * @param promedioDiario Consumo físico diario.
     * @param totalVendido30Dias Consumo físico de los últimos 30 días.
     * @param ahoraMs Hora vigente de la proyección.
     * @return Proyección FEFO de cada lote.
     */
    fun proyectarLotesSecuencialFefo(
        lotesActivos: List<LoteProducto>,
        producto: MoldeProductos,
        promedioDiario: Double,
        totalVendido30Dias: Double,
        ahoraMs: Long
    ): List<ProyeccionLote> = proyectarLotesSecuencialFefo(
        lotesActivos = lotesActivos,
        diasAlertaVencimiento = producto.diasAlertaVencimiento,
        promedioDiario = promedioDiario,
        totalVendido30Dias = totalVendido30Dias,
        ahoraMs = ahoraMs
    )

    /**
     * Proyecta el riesgo de vencimiento siguiendo el mismo consumo FEFO que la analítica.
     *
     * El orden se resuelve aquí para que la alerta y la ficha de analítica asignen
     * la demanda a los lotes en la misma secuencia, sin contar las mismas ventas
     * varias veces.
     *
     * @param lotesActivos Lotes con stock vendible o bloqueado.
     * @param diasAlertaVencimiento Plazo de aviso definido en la ficha.
     * @param promedioDiario Consumo físico diario derivado de los últimos 30 días.
     * @param totalVendido30Dias Consumo físico registrado en los últimos 30 días.
     * @param ahoraMs Hora vigente para estimar la ventana y el canje.
     * @return Proyección de venta y sobrante por lote.
     */
    fun proyectarLotesSecuencialFefo(
        lotesActivos: List<LoteProducto>,
        diasAlertaVencimiento: Int,
        promedioDiario: Double,
        totalVendido30Dias: Double,
        ahoraMs: Long
    ): List<ProyeccionLote> {
        val diasAlerta = if (diasAlertaVencimiento > 0) diasAlertaVencimiento else 60
        val diasVidaUtilTotal = 720f
        val proyecciones = mutableListOf<ProyeccionLote>()
        var tiempoAcumuladoDias = 0.0
        val lotesOrdenados = lotesActivos.sortedWith(
            compareBy<LoteProducto> {
                FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE
            }.thenBy { it.numero }.thenBy { it.loteId }
        )

        for (lote in lotesOrdenados) {
            val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
            val stockVendible = lote.cantidad.coerceAtLeast(0.0)
            val stockBloqueado = lote.cantidadBloqueada.coerceAtLeast(0.0)
            val stockTotalLote = stockVendible + stockBloqueado
            val costo = CostoRealLote.costoUnitario(lote)
            val pctVidaRestante = if (dias != null && dias > 0) (dias.toFloat() / diasVidaUtilTotal).coerceIn(0f, 1f) else 0f

            val fechaCanjeLimite = if (dias != null && dias > diasAlerta) {
                val fechaLimiteMs = ahoraMs + ((dias - diasAlerta.toLong()) * 86_400_000L)
                sdfDiaMesAnio.format(Date(fechaLimiteMs))
            } else if (dias != null && dias > 0) {
                "Plazo de canje cerrado (Alerta ${diasAlerta}d)"
            } else {
                "Vencido"
            }

            when {
                // Caso A: Lote ya vencido en fecha anterior
                dias == null || dias < 0 -> {
                    val diasPasados = if (dias != null) -dias else 0
                    proyecciones.add(
                        ProyeccionLote(
                            loteId = lote.loteId,
                            numeroLote = lote.numero,
                            vencimiento = lote.vencimiento,
                            diasRestantes = dias,
                            stockDisponible = stockTotalLote,
                            stockVendible = stockVendible,
                            unidadesBloqueadas = stockBloqueado,
                            costoUnitario = costo,
                            unidadesEstimadasVenta = 0.0,
                            unidadesSobrantesPorVencimiento = stockVendible,
                            unidadesSobrantesEstimadas = stockTotalLote,
                            dineroEnRiesgo = stockTotalLote * costo,
                            estado = EstadoProyeccionLote.VENCE_HOY_O_VENCIDO,
                            explicacionSincera = if (dias != null) "Vencido hace $diasPasados días (${lote.vencimiento}). Mercadería no apta para dispensación." else "Sin fecha de vencimiento válida registrada.",
                            accionSugerida = "Retirar del anaquel de inmediato y asentar merma sanitaria.",
                            porcentajeVidaRestante = 0f,
                            fechaLimiteCanje = "Vencido"
                        )
                    )
                }

                // Caso B: Vence hoy
                dias == 0 -> {
                    proyecciones.add(
                        ProyeccionLote(
                            loteId = lote.loteId,
                            numeroLote = lote.numero,
                            vencimiento = lote.vencimiento,
                            diasRestantes = 0,
                            stockDisponible = stockTotalLote,
                            stockVendible = stockVendible,
                            unidadesBloqueadas = stockBloqueado,
                            costoUnitario = costo,
                            unidadesEstimadasVenta = 0.0,
                            unidadesSobrantesPorVencimiento = stockVendible,
                            unidadesSobrantesEstimadas = stockTotalLote,
                            dineroEnRiesgo = stockTotalLote * costo,
                            estado = EstadoProyeccionLote.VENCE_HOY_O_VENCIDO,
                            explicacionSincera = "Vence hoy (${lote.vencimiento}). Último día de validez comercial.",
                            accionSugerida = "Retirar de vitrina al cierre del turno para prevenir multas en inspecciones.",
                            porcentajeVidaRestante = 0f,
                            fechaLimiteCanje = "Cerrado"
                        )
                    )
                }

                // Caso C: Todo el lote está retenido/bloqueado operativamente (0 stock vendible)
                stockVendible <= 0.001 && stockBloqueado > 0.001 -> {
                    proyecciones.add(
                        ProyeccionLote(
                            loteId = lote.loteId,
                            numeroLote = lote.numero,
                            vencimiento = lote.vencimiento,
                            diasRestantes = dias,
                            stockDisponible = stockTotalLote,
                            stockVendible = 0.0,
                            unidadesBloqueadas = stockBloqueado,
                            costoUnitario = costo,
                            unidadesEstimadasVenta = 0.0,
                            unidadesSobrantesPorVencimiento = 0.0,
                            unidadesSobrantesEstimadas = stockBloqueado,
                            dineroEnRiesgo = stockBloqueado * costo,
                            estado = EstadoProyeccionLote.STOCK_EN_CUARENTENA,
                            explicacionSincera = "Las ${formatearDecimal(stockBloqueado)} unidades están retenidas en cuarentena (no disponibles para venta).",
                            accionSugerida = "Revisar motivo de retención operativa o gestionar devolución con proveedor.",
                            porcentajeVidaRestante = pctVidaRestante,
                            fechaLimiteCanje = fechaCanjeLimite
                        )
                    )
                }

                // Caso D: Sin salidas en 30 días
                totalVendido30Dias <= 0.001 || promedioDiario <= 0.0001 -> {
                    proyecciones.add(
                        ProyeccionLote(
                            loteId = lote.loteId,
                            numeroLote = lote.numero,
                            vencimiento = lote.vencimiento,
                            diasRestantes = dias,
                            stockDisponible = stockTotalLote,
                            stockVendible = stockVendible,
                            unidadesBloqueadas = stockBloqueado,
                            costoUnitario = costo,
                            unidadesEstimadasVenta = 0.0,
                            unidadesSobrantesPorVencimiento = stockVendible,
                            unidadesSobrantesEstimadas = stockTotalLote,
                            dineroEnRiesgo = stockTotalLote * costo,
                            estado = EstadoProyeccionLote.SIN_ROTACION_ESTANCADO,
                            explicacionSincera = "En los últimos 30 días no se registraron ventas en el mostrador. Las ${formatearDecimal(stockVendible)} unidades vendibles corren riesgo de caducar íntegras en $dias días." + (if (stockBloqueado > 0.001) " Hay ${formatearDecimal(stockBloqueado)} unid. adicionales en cuarentena." else ""),
                            accionSugerida = "Evalúa colocarlo en rotación rápida o solicitar canje con el proveedor antes del $fechaCanjeLimite.",
                            porcentajeVidaRestante = pctVidaRestante,
                            fechaLimiteCanje = fechaCanjeLimite
                        )
                    )
                }

                // Caso E: Simulación FEFO activa en línea de tiempo
                else -> {
                    if (tiempoAcumuladoDias >= dias) {
                        // Los lotes prioritarios consumieron todo el tiempo disponible antes de llegar a este lote
                        proyecciones.add(
                            ProyeccionLote(
                                loteId = lote.loteId,
                                numeroLote = lote.numero,
                                vencimiento = lote.vencimiento,
                                diasRestantes = dias,
                                stockDisponible = stockTotalLote,
                                stockVendible = stockVendible,
                                unidadesBloqueadas = stockBloqueado,
                                costoUnitario = costo,
                                unidadesEstimadasVenta = 0.0,
                                unidadesSobrantesPorVencimiento = stockVendible,
                                unidadesSobrantesEstimadas = stockTotalLote,
                                dineroEnRiesgo = stockTotalLote * costo,
                                estado = EstadoProyeccionLote.RIESGO_SOBRANTE,
                                explicacionSincera = "La demanda previa consumirá el tiempo disponible antes de alcanzar este lote. Sus ${formatearDecimal(stockVendible)} unidades vendibles vencerán en $dias días sin llegar a venderse." + (if (stockBloqueado > 0.001) " (${formatearDecimal(stockBloqueado)} unid. en cuarentena)." else ""),
                                accionSugerida = "Iniciar trámite de canje prioritario con el proveedor por las ${formatearDecimal(stockVendible)} unidades antes del $fechaCanjeLimite.",
                                porcentajeVidaRestante = pctVidaRestante,
                                fechaLimiteCanje = fechaCanjeLimite
                            )
                        )
                    } else {
                        val diasVentana = dias - tiempoAcumuladoDias
                        val capacidadDemanda = diasVentana * promedioDiario

                        if (stockVendible <= capacidadDemanda + 0.0001) {
                            // El stock vendible se agota completamente antes de vencer
                            val tiempoConsumido = stockVendible / promedioDiario
                            tiempoAcumuladoDias += tiempoConsumido
                            val diaAgotamiento = tiempoAcumuladoDias.roundToInt().coerceAtLeast(1)

                            val estado = when {
                                stockBloqueado > 0.001 && stockVendible <= 0.001 -> EstadoProyeccionLote.STOCK_EN_CUARENTENA
                                tiempoAcumuladoDias >= (dias * 0.85) -> EstadoProyeccionLote.ROTACION_AJUSTADA
                                else -> EstadoProyeccionLote.ROTACION_SEGURA
                            }

                            val sobrantePorVencimiento = 0.0
                            val sobranteTotal = stockBloqueado
                            proyecciones.add(
                                ProyeccionLote(
                                    loteId = lote.loteId,
                                    numeroLote = lote.numero,
                                    vencimiento = lote.vencimiento,
                                    diasRestantes = dias,
                                    stockDisponible = stockTotalLote,
                                    stockVendible = stockVendible,
                                    unidadesBloqueadas = stockBloqueado,
                                    costoUnitario = costo,
                                    unidadesEstimadasVenta = stockVendible,
                                    unidadesSobrantesPorVencimiento = sobrantePorVencimiento,
                                    unidadesSobrantesEstimadas = sobranteTotal,
                                    dineroEnRiesgo = sobranteTotal * costo,
                                    estado = if (sobranteTotal > 0.001) EstadoProyeccionLote.RIESGO_SOBRANTE else estado,
                                    explicacionSincera = "A tu ritmo actual (${formatearDecimal(totalVendido30Dias)} unid/mes), el stock vendible (${formatearDecimal(stockVendible)} unid.) se agotará en el día ~$diaAgotamiento por orden FEFO, antes de vencer en $dias días." + (if (stockBloqueado > 0.001) " Cuenta con ${formatearDecimal(stockBloqueado)} unid. retenidas/cuarentena." else ""),
                                    accionSugerida = if (sobranteTotal > 0.001) "El stock vendible rota bien. Gestionar las ${formatearDecimal(stockBloqueado)} unid. bloqueadas." else "Rotación garantizada. Mantener al frente del mostrador para despacharlo según orden de caducidad.",
                                    porcentajeVidaRestante = pctVidaRestante,
                                    fechaLimiteCanje = if (sobranteTotal > 0.001) fechaCanjeLimite else "No requiere canje"
                                )
                            )
                        } else {
                            // El stock vendible supera la demanda disponible en la ventana
                            val unidadesVendidas = capacidadDemanda
                            val sobrantePorVencimiento = stockVendible - capacidadDemanda
                            val sobranteTotal = sobrantePorVencimiento + stockBloqueado
                            tiempoAcumuladoDias = dias.toDouble()

                            proyecciones.add(
                                ProyeccionLote(
                                    loteId = lote.loteId,
                                    numeroLote = lote.numero,
                                    vencimiento = lote.vencimiento,
                                    diasRestantes = dias,
                                    stockDisponible = stockTotalLote,
                                    stockVendible = stockVendible,
                                    unidadesBloqueadas = stockBloqueado,
                                    costoUnitario = costo,
                                    unidadesEstimadasVenta = unidadesVendidas,
                                    unidadesSobrantesPorVencimiento = sobrantePorVencimiento,
                                    unidadesSobrantesEstimadas = sobranteTotal,
                                    dineroEnRiesgo = sobranteTotal * costo,
                                    estado = EstadoProyeccionLote.RIESGO_SOBRANTE,
                                    explicacionSincera = "A tu ritmo actual (${formatearDecimal(totalVendido30Dias)} unid/mes), en los $dias días antes de vencer solo se alcanzarán a despachar aprox. ${formatearDecimal(unidadesVendidas)} unidades. Te sobrarían aprox. ${formatearDecimal(sobrantePorVencimiento)} unidades por caducidad." + (if (stockBloqueado > 0.001) " (${formatearDecimal(stockBloqueado)} unid. adicionales en cuarentena)." else ""),
                                    accionSugerida = "Inicia trámite de canje o devolución con el proveedor por las ${formatearDecimal(sobrantePorVencimiento)} unidades sobrantes antes del $fechaCanjeLimite.",
                                    porcentajeVidaRestante = pctVidaRestante,
                                    fechaLimiteCanje = fechaCanjeLimite
                                )
                            )
                        }
                    }
                }
            }
        }
        return proyecciones
    }

    /**
     * Formatea unidades proyectadas con un decimal y sin ceros innecesarios.
     *
     * @param valor Cantidad de unidades que se mostrará.
     * @return Cantidad formateada para lectura breve.
     */
    fun formatearDecimal(valor: Double): String {
        return if (abs(valor - valor.roundToInt()) < 0.01) {
            valor.roundToInt().toString()
        } else {
            String.format(Locale.US, "%.1f", valor)
        }
    }

    private fun parseFechaOEpoch(fechaStr: String): Long {
        if (fechaStr.isBlank()) return 0L
        val formatos = listOf(
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
            SimpleDateFormat("yyyy-MM-dd", Locale.US),
            SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US),
            SimpleDateFormat("dd/MM/yyyy", Locale.US)
        )
        for (sdf in formatos) {
            try {
                val date = sdf.parse(fechaStr)
                if (date != null) return date.time
            } catch (_: Exception) {}
        }
        return 0L
    }

    /**
     * Resuelve la clave canónica y el nombre legible del formato de dispensación.
     * Prioriza estrictamente presentacionId sobre heurísticas de texto.
     */
    fun resolverIdentidadFormatoComercial(
        mov: MovimientoInventario,
        producto: MoldeProductos
    ): Pair<String, String> {
        val nombreProductoLimpio = producto.nombre.trim()
        val empaqueMaestro = producto.empaque.trim()

        // 1. Identidad Canónica Primaria: presentacionId
        if (mov.presentacionId.isNotBlank()) {
            val pres = producto.presentaciones.firstOrNull { it.presentacionId == mov.presentacionId }
            if (pres != null) {
                val presNom = pres.nombre.trim()
                val presEsNombreProd = presNom.isBlank() ||
                        (nombreProductoLimpio.isNotBlank() && presNom.equals(nombreProductoLimpio, ignoreCase = true)) ||
                        (nombreProductoLimpio.isNotBlank() && presNom.contains(nombreProductoLimpio, ignoreCase = true) && presNom.length <= nombreProductoLimpio.length + 5)

                val nombreVisible = if (!presEsNombreProd && presNom.isNotBlank()) {
                    presNom
                } else {
                    val emp = pres.empaque.trim().ifBlank { empaqueMaestro }.ifBlank { "Unidad" }
                    if (pres.cantidad > 1) "$emp x ${pres.cantidad}" else emp
                }
                return Pair("pres_${pres.presentacionId}", nombreVisible)
            } else {
                val presNom = mov.presentacionNombre.trim()
                val esNombreProd = presNom.isBlank() || (nombreProductoLimpio.isNotBlank() && presNom.equals(nombreProductoLimpio, ignoreCase = true))
                val nombreVisible = if (!esNombreProd && presNom.isNotBlank()) presNom else mov.unidadVisual.ifBlank { empaqueMaestro }.ifBlank { "Unidad" }
                return Pair("pres_${mov.presentacionId}", nombreVisible)
            }
        }

        // 2. Compatibilidad con datos históricos sin presentacionId (Fallback)
        val presNombreRaw = mov.presentacionNombre.trim()
        val esNombreProducto = presNombreRaw.isBlank() ||
                (nombreProductoLimpio.isNotBlank() && presNombreRaw.equals(nombreProductoLimpio, ignoreCase = true)) ||
                (nombreProductoLimpio.isNotBlank() && presNombreRaw.contains(nombreProductoLimpio, ignoreCase = true) && presNombreRaw.length <= nombreProductoLimpio.length + 5)

        if (!esNombreProducto && presNombreRaw.isNotBlank()) {
            return Pair("legacy_${presNombreRaw.lowercase()}", presNombreRaw)
        }

        val unidadVisual = mov.unidadVisual.trim()
        if (unidadVisual.isNotBlank() && !unidadVisual.equals(nombreProductoLimpio, ignoreCase = true)) {
            return Pair("legacy_${unidadVisual.lowercase()}", unidadVisual)
        }

        if (empaqueMaestro.isNotBlank()) {
            return Pair("legacy_${empaqueMaestro.lowercase()}", empaqueMaestro)
        }

        val unidadContenido = producto.contenidoUnidad.trim()
        val finalName = if (unidadContenido.isNotBlank()) unidadContenido else "Unidad"
        return Pair("legacy_${finalName.lowercase()}", finalName)
    }

    /**
     * Helper de conveniencia para recuperar el nombre del formato comercial.
     */
    fun resolverNombreFormatoComercial(
        mov: MovimientoInventario,
        producto: MoldeProductos
    ): String = resolverIdentidadFormatoComercial(mov, producto).second
}
