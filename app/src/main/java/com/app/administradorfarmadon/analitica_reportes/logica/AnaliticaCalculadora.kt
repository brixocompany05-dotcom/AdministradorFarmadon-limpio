package com.app.administradorfarmadon.analitica_reportes.logica

import com.app.administradorfarmadon.analitica_reportes.caja.logica.CalculadoraCajaAnalitica
import com.app.administradorfarmadon.analitica_reportes.clientes.logica.CalculadoraClientesAnalitica
import com.app.administradorfarmadon.analitica_reportes.compras.logica.CalculadoraComprasAnalitica
import com.app.administradorfarmadon.analitica_reportes.inventario.logica.CalculadoraInventarioAnalitica
import com.app.administradorfarmadon.analitica_reportes.modelo.*
import com.app.administradorfarmadon.analitica_reportes.rentabilidad.logica.CalculadoraRentabilidadAnalitica
import com.app.administradorfarmadon.analitica_reportes.resumen.logica.CalculadoraResumenAnalitica
import com.app.administradorfarmadon.analitica_reportes.ventas.logica.CalculadoraVentasAnalitica
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.util.Locale
import java.util.TimeZone

/**
 * Calculadora pura y determinista para Analítica (R4 - Arquitectura Mínima y Testeable).
 * Actúa como motor central financiero y fachada unificada para los submódulos.
 */
object AnaliticaCalculadora {

    val TIMEZONE_LIMA: TimeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()

    fun redondear2(valor: Double): Double = kotlin.math.round(valor * 100.0) / 100.0

    /**
     * Motor central de cálculo de métricas financieras.
     * Reutilizado por todos los módulos para garantizar consistencia absoluta.
     * Desacoplado de SessionManager: recibe la tasa impositiva y regla fiscal de forma explícita (F3 / R5).
     */
    fun calcular(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>,
        impuestoTasa: Double = 0.18,
        impuestoIncluido: Boolean = true
    ): MetricasVentas {
        val ventasById = ventas.associateBy { it.id }
        val devolucionesById = devoluciones.associateBy { it.id }

        if (ventasById.isEmpty() && devolucionesById.isEmpty()) {
            return MetricasVentas()
        }

        val noAnuladas = ventasById.values.filter { it.estado != Venta.ESTADO_ANULADA }

        val brutas = redondear2(noAnuladas.sumOf { it.total })
        val devTotal = redondear2(devolucionesById.values.sumOf { it.montoReembolso })
        val netas = redondear2(brutas - devTotal)

        val costoBruto = redondear2(noAnuladas.sumOf { it.costoTotalReal })
        // Solo el producto APTO vuelve al inventario y, por tanto, su costo
        // sale del COGS. La merma NO vuelve: su costo sigue siendo costo de
        // mercadería vendida. Restarlo aquí inflaría la ganancia y haría que
        // el reporte de mermas pareciera una pérdida adicional inexistente.
        val costoDev = redondear2(
            devolucionesById.values.sumOf { dev ->
                dev.items
                    .filter { CondicionDevolucion.esAptaParaReventa(it.condicion) }
                    .sumOf { it.montoCosto }
            }
        )
        val costoNeto = redondear2(costoBruto - costoDev)

        val util = redondear2(netas - costoNeto)
        val margen = if (netas > 0.0) redondear2((util / netas) * 100.0) else 0.0

        // Desglose de impuesto desacoplado de la sesión (F3 / R5).
        // Si la tasa viene en formato decimal (ej: 0.18), se normaliza a porcentaje (18.0) para el cálculo.
        val tasaPorcentaje = if (impuestoTasa > 0.0 && impuestoTasa <= 1.0) impuestoTasa * 100.0 else if (impuestoTasa > 1.0) impuestoTasa else 18.0
        val igvBruto = noAnuladas.sumOf { v ->
            val tRaw = v.impuestoTasa.takeIf { it >= 0 } ?: tasaPorcentaje
            val t = if (tRaw > 0.0 && tRaw <= 1.0) tRaw * 100.0 else tRaw
            FacturacionPayloadBuilder.calcularDesgloseIgv(v.total, t, v.impuestoIncluido).igv
        }
        val igvDevuelto = devolucionesById.values.sumOf {
            FacturacionPayloadBuilder.calcularDesgloseIgv(it.montoReembolso, tasaPorcentaje, impuestoIncluido).igv
        }
        val igvTotal = redondear2((igvBruto - igvDevuelto).coerceAtLeast(0.0))

        val cantidadTx = noAnuladas.count { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL }
        val ticketPromedio = if (cantidadTx > 0 && netas > 0.0) redondear2(netas / cantidadTx) else 0.0

        val ventasConMonto = noAnuladas.filter { it.total > 0.0 }
        val ventasSinCosto = ventasConMonto.filter { it.costoTotalReal <= 0.0 }
        val tieneCostosEstimados = ventasSinCosto.isNotEmpty()
        val pctSinCosto = if (ventasConMonto.isNotEmpty()) {
            redondear2((ventasSinCosto.size.toDouble() / ventasConMonto.size) * 100.0)
        } else 0.0

        val metodosMap = mutableMapOf<String, Double>()
        val ticketsMetodoMap = mutableMapOf<String, Int>()
        for (v in noAnuladas) {
            var vueltoRestante = redondear2(v.vuelto.coerceAtLeast(0.0))
            if (v.pagos.isEmpty() && v.total > 0.0) {
                val metodo = "EFECTIVO"
                metodosMap[metodo] = redondear2((metodosMap[metodo] ?: 0.0) + v.total)
                ticketsMetodoMap[metodo] = (ticketsMetodoMap[metodo] ?: 0) + 1
            } else {
                for (p in v.pagos) {
                    val metodo = p.tipoId.trim().ifBlank { p.nombreMetodo.trim().ifBlank { "SIN_ESPECIFICAR" } }
                    val netoLinea = if (p.tipoId == "EFECTIVO" && vueltoRestante > 0.0) {
                        val asignado = minOf(vueltoRestante, p.monto)
                        vueltoRestante = redondear2(vueltoRestante - asignado)
                        redondear2(p.monto - asignado)
                    } else redondear2(p.monto)
                    metodosMap[metodo] = redondear2((metodosMap[metodo] ?: 0.0) + netoLinea)
                    ticketsMetodoMap[metodo] = (ticketsMetodoMap[metodo] ?: 0) + 1
                }
            }
        }
        for (d in devolucionesById.values) {
            val metodo = d.metodoReembolso.trim().ifBlank { "SIN_ESPECIFICAR" }
            metodosMap[metodo] = redondear2((metodosMap[metodo] ?: 0.0) - d.montoReembolso)
        }
        val metodosNetos = metodosMap.mapValues { redondear2(it.value) }

        return MetricasVentas(
            ventasBrutas = brutas,
            devoluciones = devTotal,
            ventasNetas = netas,
            costoBruto = costoBruto,
            costoDevuelto = costoDev,
            costoNeto = costoNeto,
            utilidadBruta = util,
            margenBruto = margen,
            igvTotal = igvTotal,
            cantidadTransacciones = cantidadTx,
            ticketPromedio = ticketPromedio,
            tieneCostosEstimados = tieneCostosEstimados,
            porcentajeSinCostoCongelado = pctSinCosto,
            cantidadVentasSinCosto = ventasSinCosto.size,
            ventasPorMetodo = metodosNetos,
            ticketsPorMetodo = ticketsMetodoMap
        )
    }

    /**
     * Control de fiado del período + deuda viva actual (puro, determinista).
     *
     * - Vendido fiado: sale de [MetricasVentas.fiadoOtorgado] (método CUENTA_CORRIENTE neto).
     * - Abonos cobrados: movimientos INGRESO de caja del período cuyo nombre es el
     *   del fiado ("Fiar a cuenta"); se agrupan por su método REAL de pago
     *   (efectivo/Yape/…), jamás como venta nueva.
     * - Saldo actual: suma de saldos vivos en céntimos; vencida = vence hoy o antes.
     */
    fun calcularFiado(
        metricas: MetricasVentas,
        movimientosCajaPeriodo: Collection<MovimientoCaja>,
        cuentasConDeuda: List<CuentaCorriente>,
        ahoraMs: Long,
        saldoActualLegible: Boolean = true,
        abonosLegibles: Boolean = true
    ): FiadoAnalytics {
        val abonos = movimientosCajaPeriodo.filter { mov ->
            mov.tipo == MovimientoCaja.TIPO_INGRESO &&
                mov.metodoNombre.equals(CuentaCorrienteContrato.NOMBRE_VISIBLE, ignoreCase = true)
        }
        val abonosPorMetodo = abonos
            .groupBy { mov -> mov.metodoTipo.trim().uppercase(Locale.US).ifBlank { "SIN_ESPECIFICAR" } }
            .mapValues { (_, grupo) -> redondear2(grupo.sumOf { kotlin.math.abs(it.monto) }) }

        val deudores = cuentasConDeuda
            .filter { it.saldoCentimos > 0L }
            .sortedWith(
                compareByDescending<CuentaCorriente> { it.saldoCentimos }
            )
            .map { cta ->
                val vencida = cta.proximoVencimientoMs in 1..ahoraMs
                DeudorFiado(
                    nombre = cta.nombreCliente.ifBlank { "Cliente sin nombre" },
                    documento = cta.numeroDocumento,
                    saldo = redondear2(cta.saldoCentimos / 100.0),
                    venceMs = cta.proximoVencimientoMs,
                    estaVencida = vencida
                )
            }

        return FiadoAnalytics(
            vendidoFiadoPeriodo = redondear2(metricas.fiadoOtorgado),
            ticketsFiadoPeriodo = metricas.ticketsPorMetodo[CuentaCorrienteContrato.TIPO_PAGO] ?: 0,
            abonosCobradosPeriodo = redondear2(abonosPorMetodo.values.sum()),
            abonosPorMetodoPeriodo = abonosPorMetodo,
            cantidadAbonosPeriodo = abonos.size,
            saldoPorCobrarActual = if (saldoActualLegible) redondear2(deudores.sumOf { it.saldo }) else 0.0,
            clientesConDeuda = if (saldoActualLegible) deudores.size else 0,
            cantidadVencidas = if (saldoActualLegible) deudores.count { it.estaVencida } else 0,
            montoVencido = if (saldoActualLegible) redondear2(deudores.filter { it.estaVencida }.sumOf { it.saldo }) else 0.0,
            deudores = if (saldoActualLegible) deudores else emptyList(),
            saldoActualLegible = saldoActualLegible,
            abonosLegibles = abonosLegibles
        )
    }

    // ── DELEGACIONES A SUB-CALCULADORAS DE DOMINIO ─────────────────────────────

    /** @deprecated Usar [calcular] que produce [MetricasVentas] canónico (SSOT R25). */
    @Deprecated("Usar calcular(ventas, devoluciones) para obtener MetricasVentas canónico")
    fun calcularResumen(ventas: Collection<Venta>, devoluciones: Collection<DevolucionVenta>): ResumenAnalytics =
        CalculadoraResumenAnalitica.calcularResumen(ventas, devoluciones)

    fun calcularVentas(ventas: Collection<Venta>, devoluciones: Collection<DevolucionVenta>): VentasAnalytics =
        CalculadoraVentasAnalitica.calcularVentas(ventas, devoluciones)

    fun calcularRentabilidad(ventas: Collection<Venta>, devoluciones: Collection<DevolucionVenta>): RentabilidadAnalytics =
        CalculadoraRentabilidadAnalitica.calcularRentabilidad(ventas, devoluciones)

    fun calcularEstadoResultadoNegocio(metricas: MetricasVentas, gastosOperativos: Double, diferenciaCaja: Double = 0.0): EstadoResultadoNegocio =
        CalculadoraRentabilidadAnalitica.calcularEstadoResultadoNegocio(metricas, gastosOperativos, diferenciaCaja)

    fun calcularInventario(
        productos: List<MoldeProductos>,
        ventasPeriodo: Collection<Venta>,
        ventas30d: Collection<Venta> = ventasPeriodo,
        ahoraMs: Long = 0L,
        inicioPeriodoMs: Long = 0L,
        finPeriodoMs: Long = 0L
    ): InventarioAnalytics = CalculadoraInventarioAnalitica.calcularInventario(
        productos, ventasPeriodo, ventas30d, ahoraMs, inicioPeriodoMs, finPeriodoMs
    )

    fun obtenerRepresentacionUnidad(p: MoldeProductos, plural: Boolean = false): String =
        CalculadoraInventarioAnalitica.obtenerRepresentacionUnidad(p, plural)

    fun calcularCompras(facturasCompra: List<FacturaCompra>): ComprasAnalytics =
        CalculadoraComprasAnalitica.calcularCompras(facturasCompra)

    fun calcularClientes(ventas: Collection<Venta>, devoluciones: Collection<DevolucionVenta>): ClientesAnalytics =
        CalculadoraClientesAnalitica.calcularClientes(ventas, devoluciones)

    /** @deprecated Usar [calcularDineroYCaja] que produce [DineroYCajaAnalytics] canónico (SSOT R25). */
    @Deprecated("Usar calcularDineroYCaja para obtener DineroYCajaAnalytics canónico")
    fun calcularCaja(estadoCaja: EstadoCaja, movimientos: List<MovimientoCaja>, metricasVentas: MetricasVentas): CajaAnalytics =
        CalculadoraCajaAnalitica.calcularCaja(estadoCaja, movimientos, metricasVentas)

    fun calcularDineroYCaja(
        sesiones: List<CajaSesion>,
        movimientos: List<MovimientoCaja>,
        estadoCajaActual: EstadoCaja,
        metricasVentas: MetricasVentas,
        esPeriodoHoy: Boolean
    ): DineroYCajaAnalytics = CalculadoraCajaAnalitica.calcularDineroYCaja(
        sesiones, movimientos, estadoCajaActual, metricasVentas, esPeriodoHoy
    )

    fun construirConciliacionCaja(
        metricas: MetricasVentas,
        movimientos: Collection<MovimientoCaja>,
        ventasSegunPuntero: Map<String, Double> = emptyMap()
    ): ConciliacionCaja = CalculadoraCajaAnalitica.construirConciliacionCaja(metricas, movimientos, ventasSegunPuntero)

    fun sumarVentasPorMetodoSesiones(
        sesiones: Collection<CajaSesion>,
        estadoActual: EstadoCaja? = null,
        incluirAbiertaHoy: Boolean = false
    ): Map<String, Double> = CalculadoraCajaAnalitica.sumarVentasPorMetodoSesiones(sesiones, estadoActual, incluirAbiertaHoy)

    fun combinarEstadosCaja(estados: Collection<EstadoCaja>): EstadoCaja =
        CalculadoraCajaAnalitica.combinarEstadosCaja(estados)

    // ── ALERTAS DE LA VERDAD DEL NEGOCIO ───────────────────────────────────────

    fun generarAlertasVerdad(
        dineroYCaja: DineroYCajaAnalytics,
        rentabilidad: RentabilidadAnalytics,
        sesiones: List<CajaSesion>,
        estadoCajaActual: EstadoCaja,
        monedaSimbolo: String = "S/"
    ): List<AlertaVerdadNegocio> {
        val alertas = mutableListOf<AlertaVerdadNegocio>()

        if (estadoCajaActual.esDeJornadaAnterior(HoraServidor.ahoraMs())) {
            alertas.add(
                AlertaVerdadNegocio(
                    clave = "CAJA_ANTERIOR_ABIERTA",
                    titulo = "Caja pendiente de cierre del ${estadoCajaActual.fechaAperturaLegible()}",
                    descripcion = "Existe una caja abierta de una fecha anterior sin arqueo formal (abierta por ${estadoCajaActual.abiertoPorNombre.ifBlank { "usuario" }}). Debe cerrarse para no mezclar dinero.",
                    severidad = "ERROR"
                )
            )
        }

        val sesionesConFaltante = sesiones.filter { it.diferenciaEfectivo < -0.01 }
        for (s in sesionesConFaltante) {
            val fechaTurno = if (s.cierreLegible.isNotBlank()) s.cierreLegible else s.aperturaLegible
            val responsable = s.cerradoPorNombre.ifBlank { s.abiertoPorNombre.ifBlank { "Cajero" } }
            alertas.add(
                AlertaVerdadNegocio(
                    clave = "FALTANTE_${s.id}",
                    titulo = "Faltante de caja: 🔴 -$monedaSimbolo %.2f".format(Locale.US, kotlin.math.abs(s.diferenciaEfectivo)),
                    descripcion = "Turno cerrado el $fechaTurno por $responsable. Esperado: $monedaSimbolo %.2f, Contado físico: $monedaSimbolo %.2f.".format(
                        Locale.US, s.efectivoEsperado, s.efectivoContado
                    ),
                    severidad = "ERROR",
                    monto = s.diferenciaEfectivo
                )
            )
        }

        val sesionesConSobrante = sesiones.filter { it.diferenciaEfectivo > 0.01 }
        for (s in sesionesConSobrante) {
            val fechaTurno = if (s.cierreLegible.isNotBlank()) s.cierreLegible else s.aperturaLegible
            alertas.add(
                AlertaVerdadNegocio(
                    clave = "SOBRANTE_${s.id}",
                    titulo = "Sobrante de caja: +$monedaSimbolo %.2f".format(Locale.US, s.diferenciaEfectivo),
                    descripcion = "Turno cerrado el $fechaTurno. Se contó más dinero que el esperado teórico.",
                    severidad = "INFO",
                    monto = s.diferenciaEfectivo
                )
            )
        }

        if (dineroYCaja.egresosTotales > 0.0) {
            alertas.add(
                AlertaVerdadNegocio(
                    clave = "EGRESOS_REGISTRADOS",
                    titulo = "Egresos / Retiros de caja: $monedaSimbolo %.2f".format(Locale.US, dineroYCaja.egresosTotales),
                    descripcion = "Salidas de efectivo registradas durante el período que reducen la utilidad neta.",
                    severidad = "WARNING",
                    monto = dineroYCaja.egresosTotales
                )
            )
        }

        for (p in rentabilidad.productosMenorMargen.take(3)) {
            if (!p.esEstimado && p.margenPorcentaje < 15.0 && p.ventasNetas > 0.0) {
                alertas.add(
                    AlertaVerdadNegocio(
                        clave = "MARGEN_BAJO_${p.productoId}",
                        titulo = "Margen bajo en '${p.nombre}': %.1f%%".format(Locale.US, p.margenPorcentaje),
                        descripcion = "Costo congelado $monedaSimbolo %.2f sobre venta $monedaSimbolo %.2f.".format(Locale.US, p.costoNeto, p.ventasNetas),
                        severidad = "WARNING"
                    )
                )
            }
        }

        return alertas
    }

    // ── CONCILIACIÓN FISCAL POS ↔ SUNAT ────────────────────────────────────────

    fun construirConciliacionFiscal(
        ventas: Collection<Venta>,
        devoluciones: Collection<DevolucionVenta>,
        documentos: Collection<com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento>
    ): ConciliacionFiscal {
        val totalNoAnuladas = ventas.count { it.estado != Venta.ESTADO_ANULADA }
        val totalAnuladas = ventas.count { it.estado == Venta.ESTADO_ANULADA }
        val aceptados = documentos.count { it.estadoEnvio == com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento.ESTADO_ACEPTADO }
        val pendientes = documentos.count { it.estadoEnvio == com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento.ESTADO_PENDIENTE && !it.numeroQuemado }
        val enviados = documentos.count { it.estadoEnvio == com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento.ESTADO_ENVIADO && !it.numeroQuemado }
        val rechazados = documentos.count { it.numeroQuemado || it.estadoEnvio == com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento.ESTADO_RECHAZADO }
        val anulados = documentos.count { it.estadoEnvio == com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento.ESTADO_ANULADO }
        val posEmitidos = ventas.size + devoluciones.size + totalAnuladas
        val diferencia = posEmitidos - documentos.size
        return ConciliacionFiscal(
            totalVentasNoAnuladas = totalNoAnuladas,
            totalDocumentosFiscales = documentos.size,
            aceptados = aceptados,
            pendientes = pendientes,
            rechazados = rechazados,
            enviados = enviados,
            anulados = anulados,
            diferenciaEmitidosVsFiscal = diferencia
        )
    }

    // ── MULTISEDE ──────────────────────────────────────────────────────────────

    fun calcularSucursales(
        ventasPorSede: Map<String, List<Venta>>,
        devsPorSede: Map<String, List<DevolucionVenta>>,
        nombresSedes: Map<String, String>,
        impuestoTasa: Double = 0.18,
        impuestoIncluido: Boolean = true
    ): SucursalesAnalytics {
        val items = mutableListOf<ItemSucursalAnalytics>()
        var totalCadena = 0.0
        var utilidadCadena = 0.0
        val todasSedesIds = (ventasPorSede.keys + devsPorSede.keys + nombresSedes.keys).distinct().sorted()
        for (sId in todasSedesIds) {
            val vs = ventasPorSede[sId] ?: emptyList()
            val ds = devsPorSede[sId] ?: emptyList()
            if (vs.isEmpty() && ds.isEmpty() && !nombresSedes.containsKey(sId)) continue
            val m = calcular(vs, ds, impuestoTasa, impuestoIncluido)
            totalCadena = redondear2(totalCadena + m.ventasNetas)
            utilidadCadena = redondear2(utilidadCadena + m.utilidadBruta)
            items.add(
                ItemSucursalAnalytics(
                    sucursalId = sId,
                    nombreSede = nombresSedes[sId] ?: sId.ifBlank { "Sin sede" },
                    ventasNetas = m.ventasNetas,
                    utilidad = m.utilidadBruta,
                    cantidadTransacciones = m.cantidadTransacciones
                )
            )
        }
        return SucursalesAnalytics(
            ventasTotalesCadena = totalCadena,
            utilidadCadena = utilidadCadena,
            ventasPorSede = items.sortedByDescending { it.ventasNetas }
        )
    }

    // ── INSIGHTS DE NEGOCIO ───────────────────────────────────────────────────

    fun calcularInsights(
        inventario: InventarioAnalytics,
        rentabilidad: RentabilidadAnalytics,
        conciliacionFiscal: ConciliacionFiscal,
        conciliacionCaja: ConciliacionCaja,
        monedaSimbolo: String = "S/"
    ): InsightsAnalytics {
        val stockMin = inventario.productosEnQuiebre.take(5)
        val porVencer = if (inventario.cantidadPorVencer30Dias > 0) listOf("${inventario.cantidadPorVencer30Dias} lotes por vencer en 30 días") else emptyList()
        val inmov = inventario.productosInmovilizados.take(5)
        val margenBajo = rentabilidad.productosMenorMargen.filter { !it.esEstimado && it.ventasNetas > 0 && it.margenPorcentaje < 15.0 }.take(3).map { "${it.nombre}: ${String.format(Locale.US, "%.1f%%", it.margenPorcentaje)}" }
        val descuadres = mutableListOf<String>()
        if (conciliacionFiscal.rechazados > 0) descuadres.add("${conciliacionFiscal.rechazados} comprobantes rechazados por SUNAT")
        if (conciliacionCaja.hayDiferencia) descuadres.add("Caja descuadrada por $monedaSimbolo ${String.format(Locale.US, "%.2f", conciliacionCaja.diferenciaTotal)}")
        return InsightsAnalytics(
            alertasStockMinimo = stockMin,
            alertasPorVencer = porVencer,
            alertasInmovilizados = inmov,
            alertasMargenBajoCostoCongelado = margenBajo,
            alertasDescuadreFiscalCaja = descuadres
        )
    }
}
