package com.app.administradorfarmadon.analitica_reportes.datos

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaUiState
import com.app.administradorfarmadon.analitica_reportes.ui.componentes.SeccionReporteMensual
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorrienteContrato
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Catálogo de reportes descargables desde la pantalla única de Analítica y Reportes.
 */
enum class TipoReporteAnalitica(val titulo: String, val subtitulo: String, val archivoBase: String) {
    VENTAS_COMPROBANTES(
        titulo = "Ventas y comprobantes",
        subtitulo = "Detalle de boletas, facturas, métodos y totales",
        archivoBase = "Reporte_Ventas"
    ),
    RENTABILIDAD_PRODUCTOS(
        titulo = "Rentabilidad por producto",
        subtitulo = "Unidades, costo, utilidad y margen real",
        archivoBase = "Reporte_Rentabilidad"
    ),
    CIERRES_CAJA(
        titulo = "Cierres de caja",
        subtitulo = "Aperturas, esperado vs contado y diferencias",
        archivoBase = "Reporte_Cajas"
    ),
    COMPRAS_PROVEEDORES(
        titulo = "Compras a proveedores",
        subtitulo = "Facturas registradas, pagos y saldos pendientes",
        archivoBase = "Reporte_Compras"
    ),
    INVENTARIO_RIESGO(
        titulo = "Inventario en riesgo",
        subtitulo = "Quiebres de stock, próximos a vencer y sin rotación",
        archivoBase = "Reporte_Inventario_Riesgo"
    ),
    FIADOS(
        titulo = "Fiados y cuentas por cobrar",
        subtitulo = "Cargos a crédito y abonos cobrados del período",
        archivoBase = "Reporte_Fiados"
    )
}

/**
 * Genera y comparte libros reales de Excel (`.xlsx`) ordenados por pestañas y con anchos
 * calculados para tablet y escritorio, a partir del estado vigente de [AnaliticaUiState.Exito].
 */
object ExportadorAnaliticaCsv {

    private const val MIME_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

    /**
     * Exporta según la pantalla abierta:
     * - `null` (portada): libro consolidado de 4 pestañas.
     * - `RESUMEN` / `CAJAS` / `VENTAS` / `COMPRAS`: únicamente la hoja de esa pantalla.
     */
    fun exportarSeccionReporte(
        context: Context,
        seccion: SeccionReporteMensual?,
        estado: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): Result<String> = when (seccion) {
        null -> exportarReporteMensual(context, estado, sedeNombre, periodoEtiqueta)
        SeccionReporteMensual.RESUMEN -> exportarResumenContable(context, estado, sedeNombre, periodoEtiqueta)
        SeccionReporteMensual.CAJAS -> exportarYCompartir(context, TipoReporteAnalitica.CIERRES_CAJA, estado, sedeNombre, periodoEtiqueta)
        SeccionReporteMensual.VENTAS -> exportarYCompartir(context, TipoReporteAnalitica.VENTAS_COMPROBANTES, estado, sedeNombre, periodoEtiqueta)
        SeccionReporteMensual.COMPRAS -> exportarYCompartir(context, TipoReporteAnalitica.COMPRAS_PROVEEDORES, estado, sedeNombre, periodoEtiqueta)
        SeccionReporteMensual.FIADOS -> exportarYCompartir(context, TipoReporteAnalitica.FIADOS, estado, sedeNombre, periodoEtiqueta)
    }

    /**
     * Genera un libro Excel (`.xlsx`) únicamente con el Resumen Contable del mes.
     */
    fun exportarResumenContable(
        context: Context,
        estado: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): Result<String> = runCatching {
        val hoja = construirHojaResumen(estado, sedeNombre, periodoEtiqueta)
        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val sedeLimpia = sedeNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Sede" }
        val nombreArchivo = "Resumen_Contable_${sedeLimpia}_$sello.xlsx"
        val archivo = File(context.cacheDir, nombreArchivo)
        GeneradorExcelXlsx.escribirLibro(archivo, listOf(hoja))

        compartirArchivoExcel(
            context = context,
            archivo = archivo,
            asunto = "Resumen Contable - $sedeNombre ($periodoEtiqueta)",
            tituloChooser = "Compartir Resumen Contable"
        )
        nombreArchivo
    }

    /**
     * Genera un libro Excel (`.xlsx`) con 4 pestañas independientes y ordenadas:
     * `Resumen Contable`, `Turnos de Caja`, `Ventas` y `Compras`.
     */
    fun exportarReporteMensual(
        context: Context,
        estado: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): Result<String> = runCatching {
        val hojas = mutableListOf(
            construirHojaResumen(estado, sedeNombre, periodoEtiqueta),
            construirHoja(TipoReporteAnalitica.CIERRES_CAJA, estado, sedeNombre, periodoEtiqueta),
            construirHoja(TipoReporteAnalitica.VENTAS_COMPROBANTES, estado, sedeNombre, periodoEtiqueta),
            construirHoja(TipoReporteAnalitica.COMPRAS_PROVEEDORES, estado, sedeNombre, periodoEtiqueta)
        ).apply {
            // La hoja de fiados solo nace si hubo fiado real: sin crédito activado, no estorba.
            if (estado.fiado.hayDatosFiado) {
                add(construirHoja(TipoReporteAnalitica.FIADOS, estado, sedeNombre, periodoEtiqueta))
            }
        }

        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val sedeLimpia = sedeNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Sede" }
        val nombreArchivo = "Reporte_Mensual_${sedeLimpia}_$sello.xlsx"
        val archivo = File(context.cacheDir, nombreArchivo)
        GeneradorExcelXlsx.escribirLibro(archivo, hojas)

        compartirArchivoExcel(
            context = context,
            archivo = archivo,
            asunto = "Reporte Mensual - $sedeNombre ($periodoEtiqueta)",
            tituloChooser = "Compartir Reporte Mensual"
        )
        nombreArchivo
    }

    /**
     * Genera un libro Excel (`.xlsx`) de una sola pestaña para el [tipo] solicitado.
     */
    fun exportarYCompartir(
        context: Context,
        tipo: TipoReporteAnalitica,
        estado: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): Result<String> = runCatching {
        val hoja = construirHoja(tipo, estado, sedeNombre, periodoEtiqueta)
        val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val sedeLimpia = sedeNombre.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "Sede" }
        val nombreArchivo = "${tipo.archivoBase}_${sedeLimpia}_$sello.xlsx"
        val archivo = File(context.cacheDir, nombreArchivo)
        GeneradorExcelXlsx.escribirLibro(archivo, listOf(hoja))

        compartirArchivoExcel(
            context = context,
            archivo = archivo,
            asunto = "${tipo.titulo} - $sedeNombre ($periodoEtiqueta)",
            tituloChooser = "Compartir ${tipo.titulo}"
        )
        nombreArchivo
    }

    private fun compartirArchivoExcel(
        context: Context,
        archivo: File,
        asunto: String,
        tituloChooser: String
    ) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", archivo)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = MIME_XLSX
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, asunto)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, tituloChooser).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun construirHojaResumen(
        e: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): HojaExcel {
        val r = e.estadoResultado
        val c = e.dineroYCaja
        val mon = e.monedaSimbolo
        return HojaExcel(
            nombre = "Resumen Contable",
            titulo = "Resumen Contable del Mes",
            subtitulo = "Sede: $sedeNombre  |  Período: $periodoEtiqueta",
            encabezados = listOf("Concepto", "Monto ($mon)", "Referencia"),
            filas = buildList {
                add(listOf(CeldaExcel.Texto("Ventas netas"), CeldaExcel.Moneda(r.ventasNetas), CeldaExcel.Texto("${e.metricas.cantidadTransacciones} comprobantes efectivos")))
                add(listOf(CeldaExcel.Texto("Costo de mercadería vendida"), CeldaExcel.Moneda(r.costoVentasCogs), CeldaExcel.Texto(if (r.tieneCostosEstimados) "Incluye costos estimados" else "Costo congelado")))
                add(listOf(CeldaExcel.Texto("Utilidad bruta"), CeldaExcel.Moneda(r.utilidadBruta), CeldaExcel.Texto("Margen bruto ${String.format(Locale.US, "%.1f", r.margenBruto)}%")))
                add(listOf(CeldaExcel.Texto("Gastos operativos"), CeldaExcel.Moneda(r.gastosOperativos), CeldaExcel.Texto("Egresos de caja")))
                add(listOf(CeldaExcel.Texto("Faltante de caja"), CeldaExcel.Moneda(r.faltanteCaja), CeldaExcel.Texto("${c.cantidadCajasConFaltante} turnos con faltante")))
                add(listOf(CeldaExcel.Texto("Ganancia neta real", esTotal = true), CeldaExcel.Moneda(r.utilidadNeta, esTotal = true), CeldaExcel.Texto("Margen neto ${String.format(Locale.US, "%.1f", r.margenNeto)}%", esTotal = true)))
                add(listOf(CeldaExcel.Texto("Flujo neto en caja"), CeldaExcel.Moneda(c.flujoNetoDinero), CeldaExcel.Texto("${c.cantidadTurnosCerrados} turnos cerrados")))
                if (e.fiado.hayDatosFiado) {
                    add(listOf(CeldaExcel.Texto("Fiado vendido en el período (por cobrar)"), CeldaExcel.Moneda(e.fiado.vendidoFiadoPeriodo), CeldaExcel.Texto("${e.fiado.ticketsFiadoPeriodo} ventas a crédito")))
                    add(listOf(CeldaExcel.Texto("Abonos de fiados cobrados"), CeldaExcel.Moneda(e.fiado.abonosCobradosPeriodo), CeldaExcel.Texto("Ya entró a caja · no es venta nueva")))
                    add(listOf(CeldaExcel.Texto("Por cobrar hoy"), CeldaExcel.Moneda(e.fiado.saldoPorCobrarActual), CeldaExcel.Texto("${e.fiado.clientesConDeuda} clientes con deuda")))
                }
                add(listOf(CeldaExcel.Texto("Compras netas a proveedores"), CeldaExcel.Moneda(e.compras.comprasNetas), CeldaExcel.Texto("${e.compras.cantidadFacturasCompra} facturas")))
                add(listOf(CeldaExcel.Texto("Saldo por pagar a proveedores"), CeldaExcel.Moneda(e.compras.deudaPendienteProveedores), CeldaExcel.Texto("Cuentas pendientes")))
            }
        )
    }

    private fun construirHoja(
        tipo: TipoReporteAnalitica,
        e: AnaliticaUiState.Exito,
        sedeNombre: String,
        periodoEtiqueta: String
    ): HojaExcel {
        val fmtFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
        val mon = e.monedaSimbolo
        val sub = "Sede: $sedeNombre  |  Período: $periodoEtiqueta"

        return when (tipo) {
            TipoReporteAnalitica.CIERRES_CAJA -> HojaExcel(
                nombre = "Turnos de Caja",
                titulo = "Turnos y Cierres de Caja",
                subtitulo = sub,
                encabezados = listOf("Apertura", "Cierre", "Cajero", "Fondo Inicial ($mon)", "Esperado ($mon)", "Contado ($mon)", "Diferencia ($mon)", "Estado"),
                filas = e.historialSesionesCaja
                    .filter { it.id != "actual" }
                    .distinctBy { it.id.ifBlank { "${it.aperturaMs}_${it.abiertoPorId}" } }
                    .sortedByDescending { it.aperturaMs }
                    .map { c ->
                        val ap = if (c.aperturaMs > 0L) fmtFecha.format(Date(c.aperturaMs)) else "—"
                        val ci = if (c.cierreMs > 0L) fmtFecha.format(Date(c.cierreMs)) else "En curso"
                        listOf(
                            CeldaExcel.Texto(ap),
                            CeldaExcel.Texto(ci),
                            CeldaExcel.Texto(c.abiertoPorNombre.ifBlank { "Cajero" }),
                            CeldaExcel.Moneda(c.fondoInicial),
                            CeldaExcel.Moneda(c.efectivoEsperado),
                            CeldaExcel.Moneda(c.efectivoContado),
                            CeldaExcel.Moneda(c.diferenciaEfectivo),
                            CeldaExcel.Texto(c.estado)
                        )
                    }
            )

            TipoReporteAnalitica.VENTAS_COMPROBANTES -> HojaExcel(
                nombre = "Ventas",
                titulo = "Ventas y Comprobantes",
                subtitulo = sub,
                encabezados = listOf("Fecha y Hora", "Comprobante", "Cliente", "Documento", "Método de Pago", "Subtotal ($mon)", "Descuento ($mon)", "Devuelto ($mon)", "Total ($mon)", "Estado"),
                filas = e.listaVentas
                    .distinctBy { it.id.ifBlank { "${it.numeroCompleto}_${it.fechaHoraMs}" } }
                    .sortedByDescending { it.fechaHoraMs }
                    .map { v ->
                        val fecha = if (v.fechaHoraMs > 0L) fmtFecha.format(Date(v.fechaHoraMs)) else "—"
                        val comp = v.numeroCompleto.ifBlank { v.id }
                        val metodo = v.pagos.joinToString(" + ") { it.nombreMetodo.ifBlank { it.tipoId } }.ifBlank { "—" }
                        listOf(
                            CeldaExcel.Texto(fecha),
                            CeldaExcel.Texto(comp),
                            CeldaExcel.Texto(v.cliente.nombre.ifBlank { "Público general" }),
                            CeldaExcel.Texto(v.cliente.numeroDocumento.ifBlank { "—" }),
                            CeldaExcel.Texto(metodo),
                            CeldaExcel.Moneda(v.subtotal),
                            CeldaExcel.Moneda(v.descuento),
                            CeldaExcel.Moneda(v.totalDevueltoProrrateado),
                            CeldaExcel.Moneda(v.total),
                            CeldaExcel.Texto(v.estado)
                        )
                    }
            )

            TipoReporteAnalitica.COMPRAS_PROVEEDORES -> HojaExcel(
                nombre = "Compras",
                titulo = "Compras a Proveedores",
                subtitulo = sub,
                encabezados = listOf("Fecha", "Comprobante", "Proveedor", "RUC", "Condición", "Total Efectivo ($mon)", "Pagado ($mon)", "Saldo Pendiente ($mon)", "Estado"),
                filas = e.compras.facturas.map { f ->
                    listOf(
                        CeldaExcel.Texto(f.fechaRegistro.ifBlank { "—" }),
                        CeldaExcel.Texto(f.numeroFactura.ifBlank { "S/N" }),
                        CeldaExcel.Texto(f.proveedorNombre.ifBlank { "Proveedor" }),
                        CeldaExcel.Texto(f.rucProveedor.ifBlank { "—" }),
                        CeldaExcel.Texto(f.condicionPago),
                        CeldaExcel.Moneda(f.totalEfectivo),
                        CeldaExcel.Moneda(f.totalAbonadoReal),
                        CeldaExcel.Moneda(f.saldoPendienteReal),
                        CeldaExcel.Texto(f.estadoPago)
                    )
                }
            )

            TipoReporteAnalitica.RENTABILIDAD_PRODUCTOS -> HojaExcel(
                nombre = "Rentabilidad",
                titulo = "Rentabilidad por Producto",
                subtitulo = sub,
                encabezados = listOf("Producto", "Presentación", "Vendidas", "Devueltas", "Ventas Netas ($mon)", "Costo Neto ($mon)", "Utilidad ($mon)", "Margen %"),
                filas = e.rentabilidad.todosLosProductos.map { p ->
                    listOf(
                        CeldaExcel.Texto(p.nombre),
                        CeldaExcel.Texto(p.presentacion.ifBlank { "—" }),
                        CeldaExcel.Entero(p.unidadesVendidas),
                        CeldaExcel.Entero(p.unidadesDevueltas),
                        CeldaExcel.Moneda(p.ventasNetas),
                        CeldaExcel.Moneda(p.costoNeto),
                        CeldaExcel.Moneda(p.utilidad),
                        CeldaExcel.Moneda(p.margenPorcentaje)
                    )
                }
            )

            TipoReporteAnalitica.INVENTARIO_RIESGO -> HojaExcel(
                nombre = "Inventario Riesgo",
                titulo = "Inventario en Riesgo",
                subtitulo = sub,
                encabezados = listOf("Tipo de Riesgo", "Producto", "Detalle", "Capital en Riesgo ($mon)"),
                filas = buildList {
                    e.inventario.detalleQuiebres.forEach { q ->
                        add(
                            listOf(
                                CeldaExcel.Texto("Stock bajo / Quiebre"),
                                CeldaExcel.Texto(q.nombre),
                                CeldaExcel.Texto("Stock ${String.format(Locale.US, "%.2f", q.stockActual)} / Mín ${String.format(Locale.US, "%.2f", q.stockMinimo)}"),
                                CeldaExcel.Moneda(q.costoReposicionFaltante)
                            )
                        )
                    }
                    e.inventario.detalleVencimientos30d.forEach { v ->
                        add(
                            listOf(
                                CeldaExcel.Texto("Por vencer (30 días)"),
                                CeldaExcel.Texto(v.productoNombre),
                                CeldaExcel.Texto("Lote ${v.loteCodigo} · Vence ${v.vencimientoStr}"),
                                CeldaExcel.Moneda(v.dineroEnRiesgo)
                            )
                        )
                    }
                    e.inventario.detalleInmovilizados.forEach { i ->
                        add(
                            listOf(
                                CeldaExcel.Texto("Sin rotación"),
                                CeldaExcel.Texto(i.nombre),
                                CeldaExcel.Texto("Stock ${String.format(Locale.US, "%.2f", i.stockActual)}"),
                                CeldaExcel.Moneda(i.valorEstancado)
                            )
                        )
                    }
                }
            )

            TipoReporteAnalitica.FIADOS -> {
                val f = e.fiado
                val subFiados = "$sub  |  Fiado del período ${String.format(Locale.US, "%.2f", f.vendidoFiadoPeriodo)}" +
                    "  |  Abonos ${String.format(Locale.US, "%.2f", f.abonosCobradosPeriodo)}" +
                    "  |  Por cobrar hoy ${String.format(Locale.US, "%.2f", f.saldoPorCobrarActual)} ($mon)"
                HojaExcel(
                    nombre = "Fiados",
                    titulo = "Fiados y Cuentas por Cobrar",
                    subtitulo = subFiados,
                    encabezados = listOf("Fecha y Hora", "Tipo", "Cliente / Comprobante", "Método", "Monto ($mon)"),
                    filas = mutableListOf<Pair<Long, List<CeldaExcel>>>().apply {
                        e.listaVentas
                            .filter { venta ->
                                venta.estado != Venta.ESTADO_ANULADA &&
                                    venta.pagos.any { it.tipoId.equals(CuentaCorrienteContrato.TIPO_PAGO, ignoreCase = true) }
                            }
                            .forEach { venta ->
                                val montoFiado = venta.pagos
                                    .filter { it.tipoId.equals(CuentaCorrienteContrato.TIPO_PAGO, ignoreCase = true) }
                                    .sumOf { it.monto }
                                add(
                                    venta.fechaHoraMs to listOf(
                                        CeldaExcel.Texto(if (venta.fechaHoraMs > 0L) fmtFecha.format(Date(venta.fechaHoraMs)) else "—"),
                                        CeldaExcel.Texto("Cargo (venta fiada)"),
                                        CeldaExcel.Texto(
                                            "${venta.cliente.nombre.ifBlank { "Cliente" }} · ${
                                                venta.numeroCompleto.ifBlank { "Venta" }
                                            }"
                                        ),
                                        CeldaExcel.Texto(CuentaCorrienteContrato.NOMBRE_VISIBLE),
                                        CeldaExcel.Moneda(montoFiado)
                                    )
                                )
                            }
                        e.listaMovimientosCaja
                            .filter { mov ->
                                mov.tipo == MovimientoCaja.TIPO_INGRESO &&
                                    mov.metodoNombre.equals(CuentaCorrienteContrato.NOMBRE_VISIBLE, ignoreCase = true)
                            }
                            .forEach { mov ->
                                add(
                                    mov.fechaMs to listOf(
                                        CeldaExcel.Texto(if (mov.fechaMs > 0L) fmtFecha.format(Date(mov.fechaMs)) else "—"),
                                        CeldaExcel.Texto("Abono cobrado"),
                                        CeldaExcel.Texto(mov.motivo.ifBlank { "Cuenta corriente" }),
                                        CeldaExcel.Texto(mov.metodoTipo.ifBlank { "—" }),
                                        CeldaExcel.Moneda(kotlin.math.abs(mov.monto))
                                    )
                                )
                            }
                    }.sortedByDescending { it.first }.map { it.second }
                )
            }
        }
    }
}
