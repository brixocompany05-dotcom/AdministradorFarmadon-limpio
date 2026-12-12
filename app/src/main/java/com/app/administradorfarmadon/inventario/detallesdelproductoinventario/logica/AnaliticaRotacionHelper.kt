package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class VentaSemanal(
    val etiqueta: String,
    val rangoTexto: String,
    val unidadesVendidas: Double,
    val porcentajeSobreMax: Float,
    val unidadesTexto: String = "",
    val unidadesBaseTexto: String = ""
)

data class VentaPorPresentacion(
    val presentacionNombre: String,
    val unidadesVendidas: Double,
    val porcentajeTotal: Double,
    val cantidadBaseTexto: String = ""
)

data class MetricasFinancierasProducto(
    val precioCompra: Double,
    val precioVenta: Double,
    val margenUnitarioDinero: Double,
    val margenPorcentaje: Double,
    val gananciaGenerada30Dias: Double,
    val capitalInmovilizadoStock: Double,
    val costoPorDefinir: Boolean = false
)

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
    val ritmoDetalle: String,
    val totalVendidoTexto: String = "",
    val totalUnidadesRiesgoVencimientoTexto: String = "",
    val totalUnidadesBloqueadasTexto: String = "",
    // Ventas netas = comprobantes que conservaron al menos una unidad vendida
    // después de descontar sus devoluciones. No cuenta líneas ni movimientos.
    val ventasNetas30Dias: Int = 0,
    val ticketsVenta30Dias: Int = 0,
    val ticketsDevueltos30Dias: Int = 0,
    val desviacionDiariaFisica: Double = 0.0,
    /**
     * Velocidad diaria adaptativa que pondera más las últimas semanas (7-14 días)
     * y evita castigar productos que quedaron agotados al final del mes.
     */
    val demandaDiariaAdaptativa: Double = promedioVentaDiaria
)

data class VentaConsolidadaLinea(
    val ventaId: String,
    val referenciaNumero: String,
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
        val lenguaje = LenguajeProducto(producto)
        // El mes móvil se define en un solo lugar (R25/F1): la consulta del
        // Kardex por fecha y este cálculo miran exactamente la misma ventana.
        val limiteInferior30Dias = RotacionStockHelper.inicioVentanaMs(ahoraMs)

        // 1. Consolidación de línea concreta: Vinculación exacta Venta ↔ Devolución/Anulación
        val lineasConsolidadas = consolidarLineasVenta(movimientos, producto, limiteInferior30Dias, ahoraMs)
        val ventas30Dias = lineasConsolidadas.filter { it.fechaMs in limiteInferior30Dias..ahoraMs }

        // Consumo físico verdadero (cajas, frascos, unidades de inventario de almacén)
        val totalConsumoFisico30Dias = ventas30Dias.sumOf { it.consumoFisicoNeto }
        val promedioFisicoDiario = totalConsumoFisico30Dias / 30.0
        // La demanda se muestra en la unidad de compra real (cajas + tabletas):
        // "2 cajas + 10 tabletas" es más claro que "210 tabletas" para comprar.
        val totalVendidoTexto = lenguaje.formatear(totalConsumoFisico30Dias)

        // Desviación diaria real: base del colchón estadístico del proveedor.
        // Se incluyen los días sin venta; si no, la variabilidad se subestima.
        val consumosDiarios = (0 until 30).map { indice ->
            val desde = limiteInferior30Dias + indice.toLong() * diaMs
            val hasta = desde + diaMs
            ventas30Dias
                .filter { it.fechaMs >= desde && it.fechaMs < hasta }
                .sumOf { it.consumoFisicoNeto }
        }
        val mediaDiaria = totalConsumoFisico30Dias / 30.0
        val desviacionDiaria = sqrt(
            consumosDiarios.sumOf { consumo ->
                val delta = consumo - mediaDiaria
                delta * delta
            } / 30.0
        )

        val stockActualFisico = producto.stockVendible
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
        val demandaAdaptativa = calcularDemandaDiariaAdaptativa(
            uSem1 = uSem1,
            uSem2 = uSem2,
            uSem3 = uSem3,
            uSem4 = uSem4,
            promedio30Dias = promedioFisicoDiario,
            stockVendible = stockActualFisico
        )
        val uSem1Texto = if (uSem1 <= 0.001) "0" else lenguaje.formatear(uSem1)
        val uSem2Texto = if (uSem2 <= 0.001) "0" else lenguaje.formatear(uSem2)
        val uSem3Texto = if (uSem3 <= 0.001) "0" else lenguaje.formatear(uSem3)
        val uSem4Texto = if (uSem4 <= 0.001) "0" else lenguaje.formatear(uSem4)

        val maxSemanal = maxOf(uSem1, uSem2, uSem3, uSem4, 0.001)

        val tendenciaSemanas = listOf(
            VentaSemanal("Hace 3 sem", "${sdfDiaMes.format(Date(sem1Ms))} - ${sdfDiaMes.format(Date(sem2Ms))}", uSem1, (uSem1 / maxSemanal).toFloat(), uSem1Texto, uSem1Texto),
            VentaSemanal("Hace 2 sem", "${sdfDiaMes.format(Date(sem2Ms))} - ${sdfDiaMes.format(Date(sem3Ms))}", uSem2, (uSem2 / maxSemanal).toFloat(), uSem2Texto, uSem2Texto),
            VentaSemanal("Sem. pasada", "${sdfDiaMes.format(Date(sem3Ms))} - ${sdfDiaMes.format(Date(sem4Ms))}", uSem3, (uSem3 / maxSemanal).toFloat(), uSem3Texto, uSem3Texto),
            VentaSemanal("Esta semana", "${sdfDiaMes.format(Date(sem4Ms))} - Hoy", uSem4, (uSem4 / maxSemanal).toFloat(), uSem4Texto, uSem4Texto)
        )

        val tendenciaGeneral = when {
            totalConsumoFisico30Dias <= 0.001 -> "Sin ventas este mes"
            uSem4 > 0.001 && uSem3 <= 0.001 -> "Primeras ventas de la semana"
            uSem4 > (uSem3 * 1.3) && uSem4 >= 1.0 -> "Sube +${((uSem4 - uSem3) / maxOf(uSem3, 1.0) * 100).roundToInt()}% frente a la semana anterior"
            uSem4 < (uSem3 * 0.7) && uSem3 >= 1.0 -> "Baja -${((uSem3 - uSem4) / uSem3 * 100).roundToInt()}% frente a la semana anterior"
            else -> "Ventas estables"
        }

        // 3. Desglose Neto por Presentación / Formato de salida (Identidad Canónica por presentacionId)
        val desglosePresentaciones = ventas30Dias
            .groupBy { it.clavePresentacion }
            .map { (_, lineas) ->
                val primerFormato = lineas.first().formatoComercial
                val cant = lineas.sumOf { it.cantidadNeta }
                val consumoFisico = lineas.sumOf { it.consumoFisicoNeto }
                val pct = if (totalConsumoFisico30Dias > 0.001) {
                    (consumoFisico / totalConsumoFisico30Dias) * 100.0
                } else {
                    0.0
                }
                // La cantidad se muestra en la presentación que se vendió:
                // "2 cajas" o "1 blíster", no siempre en tabletas.
                val formatoNorm = normalizarFormatoParaMatch(primerFormato)
                val presentacion = lenguaje.presentaciones.firstOrNull { pres ->
                    val corto = normalizarFormatoParaMatch(pres.nombreCorto)
                    val largo = normalizarFormatoParaMatch(pres.nombreLargo)
                    formatoNorm.isNotBlank() && (
                        (corto.isNotBlank() &&
                            (formatoNorm == corto || formatoNorm.contains(corto) || corto.contains(formatoNorm))) ||
                            (largo.isNotBlank() &&
                                (formatoNorm == largo || formatoNorm.contains(largo) || largo.contains(formatoNorm)))
                        )
                }
                val cantidadTexto = if (presentacion != null && cant % 1.0 == 0.0 && cant > 0.0) {
                    lenguaje.formatearEn(cant.toInt(), presentacion)
                } else {
                    lenguaje.formatear(consumoFisico)
                }
                VentaPorPresentacion(
                    presentacionNombre = primerFormato,
                    unidadesVendidas = cant,
                    porcentajeTotal = pct,
                    cantidadBaseTexto = cantidadTexto
                )
            }
            .filter { it.unidadesVendidas > 0.001 && it.porcentajeTotal > 0.001 }
            .sortedByDescending { it.porcentajeTotal }

        // 4. Métricas Financieras y Rentabilidad (solo mercancía comprada aporta al costo)
        val costoLotesComprados = CostoRealLote.calcularCostoReferenciaProducto(producto.lotes.values)
        val haySobranteSinCosto = costoLotesComprados <= 0.0 && producto.lotes.values.any {
            it.cantidad > 0.001 &&
                it.origen.equals("SOBRANTE", ignoreCase = true) &&
                CostoRealLote.costoUnitario(it) <= 0.0
        }
        val precioCompra = when {
            costoLotesComprados > 0.0 -> costoLotesComprados
            haySobranteSinCosto && producto.precioCompra > 0.0 -> producto.precioCompra
            producto.lotes.isNotEmpty() -> 0.0 // Si hay lotes pero ninguno comprado (ej. muestras o bonificados), costo real es 0.0
            producto.precioCompra > 0.0 -> producto.precioCompra
            else -> 0.0
        }
        val precioVenta = producto.precioVenta
        val costoPorDefinir = precioCompra <= 0.0 && haySobranteSinCosto
        val esBonificadoOCostoCero = precioCompra <= 0.0 && producto.lotes.isNotEmpty() && !costoPorDefinir

        val margenUnitario = when {
            // La venta puede ser a pérdida: conservar el signo es la única
            // forma de que la ficha no disfrace un margen negativo como 0 %.
            precioCompra > 0.0 -> precioVenta - precioCompra
            costoPorDefinir -> 0.0
            esBonificadoOCostoCero && precioVenta > 0.0 -> precioVenta
            else -> 0.0
        }
        val margenPct = when {
            precioCompra > 0.0 && precioVenta > 0.0 -> (margenUnitario / precioVenta) * 100.0
            costoPorDefinir -> 0.0
            esBonificadoOCostoCero && precioVenta > 0.0 -> 100.0
            else -> 0.0
        }
        val ganancia30Dias = if (costoPorDefinir) 0.0 else totalConsumoFisico30Dias * margenUnitario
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
            capitalInmovilizadoStock = capitalInmovilizado,
            costoPorDefinir = costoPorDefinir
        )

        // 5. Ventas netas reales: comprobantes, no líneas de movimiento.
        // Una venta con dos presentaciones es UNA venta; una venta devuelta
        // por completo no cuenta como venta neta.
        val lineasConVentaNeta = ventas30Dias.filter { it.consumoFisicoNeto > 0.001 }
        fun claveVenta(linea: VentaConsolidadaLinea): String =
            linea.ventaId.ifBlank { linea.referenciaNumero }
        val ticketsNetos = lineasConVentaNeta
            .map(::claveVenta)
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val ticketsTotales = ventas30Dias
            .map(::claveVenta)
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val ticketsDevueltos = ventas30Dias
            .filter { it.cantidadRetornada > 0.001 }
            .map(::claveVenta)
            .filter { it.isNotBlank() }
            .distinct()
            .size
        val ritmoDetalle = when {
            totalConsumoFisico30Dias <= 0.001 -> "Sin ventas en los últimos 30 días"
            ticketsTotales <= 0 -> "Vendiste $totalVendidoTexto en 30 días"
            else -> "Vendiste $totalVendidoTexto en 30 días · " +
                "$ticketsNetos de $ticketsTotales ventas quedaron con venta neta"
        }

        // 6. Proyección Secuencial de Lotes por FEFO (Event-Driven Timeline)
        // Una muestra o donación no se vende: no puede "consumir" días de la
        // línea de tiempo ni robarle riesgo a los lotes que sí salen en caja.
        val lotesActivos = producto.lotes.values
            .filter { (it.cantidad > 0.001 || it.cantidadBloqueada > 0.001) && !it.noValorizado }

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
            it.dineroEnRiesgo > 0.01 ||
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
            ritmoDetalle = ritmoDetalle,
            totalVendidoTexto = totalVendidoTexto,
            totalUnidadesRiesgoVencimientoTexto = lenguaje.formatear(totalUnidadesRiesgoVencimiento),
            totalUnidadesBloqueadasTexto = lenguaje.formatear(totalUnidadesBloqueadas),
            ventasNetas30Dias = ticketsNetos,
            ticketsVenta30Dias = ticketsTotales,
            ticketsDevueltos30Dias = ticketsDevueltos,
            desviacionDiariaFisica = desviacionDiaria,
            demandaDiariaAdaptativa = demandaAdaptativa
        )
    }

    /**
     * Calcula la demanda diaria adaptativa dando mayor peso a las semanas
     * recientes (40% semana actual, 30% pasada, 20% hace 2 sem, 10% hace 3 sem).
     *
     * Si el producto está actualmente agotado y la última semana cayó a cero
     * por quiebre de stock (demanda censurada), conserva el ritmo de las semanas
     * activas para no subestimar la reposición.
     */
    private fun calcularDemandaDiariaAdaptativa(
        uSem1: Double,
        uSem2: Double,
        uSem3: Double,
        uSem4: Double,
        promedio30Dias: Double,
        stockVendible: Double
    ): Double {
        if (promedio30Dias <= 0.0001) return 0.0
        val ponderada = (0.40 * (uSem4 / 7.0)) +
            (0.30 * (uSem3 / 7.0)) +
            (0.20 * (uSem2 / 7.0)) +
            (0.10 * (uSem1 / 7.0))

        // Si las semanas semanales suman 0 (ej. ventas entre día 29-30 fuera de 28d),
        // se respeta el promedio de 30 días.
        val basePonderada = if (ponderada > 0.0001) ponderada else promedio30Dias

        // Demanda censurada: producto actualmente agotado cuya última semana quedó en 0.
        if (stockVendible <= 0.001 && uSem4 <= 0.001) {
            val semanasActivas = listOf(uSem1, uSem2, uSem3).filter { it > 0.001 }
            if (semanasActivas.isNotEmpty()) {
                val promedioSemanasActivas = semanasActivas.average() / 7.0
                return maxOf(basePonderada, promedioSemanasActivas)
            }
        }
        return basePonderada
    }

    /**
     * Reconstruye el mapa diario de consumo neto a partir del Kardex.
     *
     * Es la reparación de la caché `consumoPorDia` de la ficha: la venta la
     * alimenta en vivo y las devoluciones/anulaciones la descuentan; si una
     * operación vieja quedó desfasada, esta lectura de la verdad la corrige.
     *
     * @param producto Ficha con presentaciones y formatos.
     * @param movimientos Ventana de movimientos ya leída.
     * @param ahoraMs Corte de la ventana.
     * @return Mapa `yyyy-MM-dd` → unidades físicas netas, solo días con consumo.
     */
    fun construirMapaConsumo(
        producto: MoldeProductos,
        movimientos: List<MovimientoInventario>,
        ahoraMs: Long
    ): Map<String, Double> {
        val desde = RotacionStockHelper.inicioVentanaMs(ahoraMs)
        val lineas = consolidarLineasVenta(movimientos, producto, desde, ahoraMs)
        val mapa = LinkedHashMap<String, Double>()
        lineas.forEach { linea ->
            if (linea.fechaMs !in desde..ahoraMs) return@forEach
            if (linea.consumoFisicoNeto <= 0.001) return@forEach
            val clave = RotacionStockHelper.claveDia(linea.fechaMs)
            mapa[clave] = (mapa[clave] ?: 0.0) + linea.consumoFisicoNeto
        }
        return mapa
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
        // Solo ventas de mostrador y solo devoluciones/anulaciones de CLIENTE.
        // Una devolución a proveedor o una anulación de factura de compra
        // mueven stock, pero no son demanda del cliente y jamás deben restar
        // ventas del mostrador.
        val salidasVenta = movimientos.filter { mov ->
            val tipo = mov.tipo.trim().uppercase()
            tipo == "SALIDA_VENTA" ||
                tipo == "VENTA" ||
                tipo == "VENTA_POS" ||
                tipo.startsWith("DISPENSACION")
        }

        val retornos = movimientos.filter { mov ->
            val tipo = mov.tipo.trim().uppercase()
            tipo == "ENTRADA_DEVOLUCION" ||
                tipo == "DEVOLUCION_CLIENTE" ||
                tipo == "ANULACION_VENTA" ||
                tipo == "ENTRADA_ANULACION" ||
                tipo == "ENTRADA_ANULACION_VENTA" ||
                tipo == "ANULACION"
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
                referenciaNumero = mov.referenciaNumero.trim(),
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
            val ticketRet = extraerTicketVenta(ret)
            val (clavePresRet, nomPresRet) = resolverIdentidadFormatoComercial(ret, producto)
            val formatoRetNorm = normalizarFormatoParaMatch(nomPresRet)

            /**
             * Dos textos como "Caja x 100" y "Caja x 100 Tab" son el mismo
             * formato físico: la unidad "Tab" describe el contenido, no el
             * envase. Se comparan normalizados para no perder la devolución.
             */
            fun mismoFormato(linea: VentaConsolidadaLinea): Boolean =
                linea.clavePresentacion == clavePresRet ||
                    linea.formatoComercial.equals(nomPresRet, ignoreCase = true) ||
                    normalizarFormatoParaMatch(linea.formatoComercial) == formatoRetNorm

            // 1. Se aplica el retorno a TODAS las líneas de la venta vinculada
            // que tengan el mismo formato y cantidad disponible. Una venta de
            // dos cajas desde dos lotes recibe la devolución completa; antes
            // solo se descontaba la primera línea.
            val candidatas = lineasVenta.filter { linea ->
                val mismaVenta = idVentaRef.isNotBlank() &&
                    (linea.ventaId.equals(idVentaRef, ignoreCase = true) ||
                        idVentaRef.contains(linea.ventaId, ignoreCase = true) ||
                        linea.ventaId.contains(idVentaRef, ignoreCase = true))
                val mismaBoleta = ticketRet.isNotBlank() &&
                    linea.referenciaNumero.equals(ticketRet, ignoreCase = true)
                (mismaVenta || mismaBoleta) &&
                    linea.fechaMs in limiteInferior30Dias..ahoraMs &&
                    mismoFormato(linea) &&
                    (linea.cantidadBruta - linea.cantidadRetornada) > 0.0001
            }

            if (candidatas.isNotEmpty()) {
                var restanteComercial = cantRetorno
                var restanteFisico = consumoFisicoRet
                for (linea in candidatas) {
                    if (restanteComercial <= 0.0001 && restanteFisico <= 0.0001) break
                    val comercialAntes = linea.cantidadRetornada
                    val fisicoAntes = linea.consumoFisicoRetornado
                    aplicarRetorno(linea, restanteComercial, restanteFisico)
                    restanteComercial -= (linea.cantidadRetornada - comercialAntes)
                    restanteFisico -= (linea.consumoFisicoRetornado - fisicoAntes)
                }
                continue
            }

            // Sin vínculo explícito: solo se aplica si la devolución NO trae
            // ninguna referencia y existe UNA única venta posible del mismo
            // formato dentro de la ventana. Si trae referencia (aunque sea de
            // una venta antigua), no se adivina ni se resta la venta equivocada.
            val tieneReferencia = ret.ventaId.isNotBlank() ||
                ret.ventaNumero.isNotBlank() ||
                ret.referenciaId.isNotBlank() ||
                ret.referenciaNumero.isNotBlank()
            if (!tieneReferencia) {
                val unicaCandidata = lineasVenta.filter { linea ->
                    linea.fechaMs in limiteInferior30Dias..ahoraMs &&
                        mismoFormato(linea) &&
                        (linea.cantidadBruta - linea.cantidadRetornada) > 0.0001
                }
                if (unicaCandidata.size == 1) {
                    aplicarRetorno(unicaCandidata.first(), cantRetorno, consumoFisicoRet)
                }
            }
        }

        return lineasVenta
    }

    private fun extraerIdVenta(mov: MovimientoInventario): String {
        // La devolución guarda el id exacto de la venta original en `ventaId`.
        // Ese vínculo manda sobre `referenciaId`, que en una devolución es el
        // id de la propia devolución y hacía que se perdiera la venta.
        if (mov.ventaId.isNotBlank()) return mov.ventaId.trim()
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
     * Número de comprobante que originó una devolución.
     *
     * Se prefiere `ventaNumero`; si el documento es antiguo, se toma el
     * comprobante que aparece entre paréntesis en la referencia
     * ("BC01-000002 (B001-000001)") o en el texto de la referencia.
     *
     * @param mov Movimiento de devolución.
     * @return Número de la venta original, o la referencia tal cual si no se
     *   puede aislar.
     */
    private fun extraerTicketVenta(mov: MovimientoInventario): String {
        if (mov.ventaNumero.isNotBlank()) return mov.ventaNumero.trim()
        val ref = mov.referenciaNumero.trim()
        val entreParentesis = ref.substringAfter("(", "").substringBefore(")", "").trim()
        if (entreParentesis.isNotBlank()) return entreParentesis
        val enTexto = Regex("""\(([A-Za-z]{1,5}\d{1,6}-\d{1,10})\)""")
            .find(mov.referencia)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()
        if (!enTexto.isNullOrBlank()) return enTexto
        return ref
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
                    // Sin historial de ventas NO se puede afirmar que todo el
                    // stock se perderá. El riesgo monetario solo es real cuando
                    // el vencimiento ya está dentro de la ventana de alerta. Si
                    // falta medio año, lo honesto es decir "sin rotación" y no
                    // inventar una pérdida que nadie midió (R3/R11).
                    val dentroDeLaVentana = dias <= diasAlerta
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
                            unidadesSobrantesPorVencimiento = if (dentroDeLaVentana) stockVendible else 0.0,
                            unidadesSobrantesEstimadas = if (dentroDeLaVentana) stockTotalLote else 0.0,
                            dineroEnRiesgo = if (dentroDeLaVentana) stockTotalLote * costo else 0.0,
                            estado = EstadoProyeccionLote.SIN_ROTACION_ESTANCADO,
                            explicacionSincera = if (dentroDeLaVentana) {
                                "Sin ventas en los últimos 30 días y vence en $dias días. " +
                                    "Las ${formatearDecimal(stockVendible)} unidades vendibles sí corren riesgo de caducar." +
                                    (if (stockBloqueado > 0.001) " Hay ${formatearDecimal(stockBloqueado)} unid. adicionales en cuarentena." else "")
                            } else {
                                "Sin ventas registradas en los últimos 30 días. Vence en $dias días: " +
                                    "todavía no hay una pérdida proyectada, falta historial para medir el consumo." +
                                    (if (stockBloqueado > 0.001) " Hay ${formatearDecimal(stockBloqueado)} unid. en cuarentena." else "")
                            },
                            accionSugerida = if (dentroDeLaVentana) {
                                "Evalúa colocarlo en rotación rápida o solicitar canje con el proveedor antes del $fechaCanjeLimite."
                            } else {
                                "Revisa precio y ubicación, y registra ventas para proyectar el consumo. No hay canje urgente."
                            },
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
                                    accionSugerida = if (sobranteTotal > 0.001) "El stock rota bien. Revisa las ${formatearDecimal(stockBloqueado)} unidades bloqueadas." else "Se vende antes de vencer. Mantenlo al frente y despáchalo por vencimiento.",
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
     * Normaliza el nombre de un formato para comparar venta y devolución.
     *
     * "Caja x 100" y "Caja x 100 Tab" son el mismo envase: "Tab" describe el
     * contenido. También ignora acentos, mayúsculas, espacios y signos.
     *
     * @param texto Nombre comercial del formato.
     * @return Clave estable para comparar.
     */
    private fun normalizarFormatoParaMatch(texto: String): String {
        val sinAcentos = java.text.Normalizer
            .normalize(texto, java.text.Normalizer.Form.NFD)
            .replace("\\p{M}+".toRegex(), "")
        return sinAcentos
            .lowercase()
            .replace("tabletas", "")
            .replace("tableta", "")
            .replace("tab", "")
            .replace("unidades", "")
            .replace("unidad", "")
            .replace("und", "")
            .replace("[^a-z0-9]".toRegex(), "")
    }

    /**
     * Helper de conveniencia para recuperar el nombre del formato comercial.
     */
    fun resolverNombreFormatoComercial(
        mov: MovimientoInventario,
        producto: MoldeProductos
    ): String = resolverIdentidadFormatoComercial(mov, producto).second
}
