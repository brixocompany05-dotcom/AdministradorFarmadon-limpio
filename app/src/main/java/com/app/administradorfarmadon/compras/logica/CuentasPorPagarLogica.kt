package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Lógica pura del módulo de Cuentas por Pagar.
 *
 * Centraliza cálculos contables, reglas de vencimiento, filtros de período
 * y generación de resúmenes de conciliación para evitar duplicación y
 * mantener la interfaz gráfica completamente desacoplada de la matemática de negocio.
 */

object FiltroEstadoFactura {
    const val TODAS = "TODAS"
    const val PENDIENTES = "PENDIENTES"
    const val VENCIDAS = "VENCIDAS"
    const val PAGADAS = "PAGADAS"
}

enum class SubpestanaFactura(val titulo: String) {
    INFORMACION("RESUMEN"),
    PRODUCTOS("PRODUCTOS"),
    HISTORIAL_PAGOS("MOVIMIENTOS")
}

data class InfoVencimientoHumano(
    val esContado: Boolean,
    val textoTarjeta: String,
    val textoDetalle: String,
    val esVencido: Boolean,
    val esAlertaPronta: Boolean
)

data class ResumenFinancieroCuentas(
    /** Deuda viva de las facturas del mes elegido (o de todo el historial). */
    val montoPendientePeriodo: Double,
    /** Abonos (efectivo/cuenta o crédito aplicado) de esas facturas. */
    val montoPagadoPeriodo: Double,
    /** Parte de esa deuda que ya pasó su fecha límite. */
    val montoVencidoPeriodo: Double,
    val totalDelPeriodo: Int,
    val pendientesDelPeriodo: Int,
    val vencidasDelPeriodo: Int,
    val pagadasDelPeriodo: Int
)

/**
 * Parsea una fecha a milisegundos usando un análisis numérico directo sin
 * asignaciones de SimpleDateFormat ni excepciones (R34). Devuelve 0L si no es legible.
 */
fun parsearFechaFlexibleMs(fechaStr: String, zona: TimeZone = ZonaComercial.horaria()): Long {
    val limpia = fechaStr.trim()
    if (limpia.isBlank()) return 0L
    try {
        val partes = limpia.split(" ")
        val parteFecha = partes[0]
        val sep = if (parteFecha.contains("/")) "/" else if (parteFecha.contains("-")) "-" else null
        if (sep != null) {
            val tokens = parteFecha.split(sep)
            if (tokens.size == 3) {
                val p0 = tokens[0].toIntOrNull()
                val p1 = tokens[1].toIntOrNull()
                val p2 = tokens[2].toIntOrNull()
                val (anio, mes, dia) = if (p0 != null && p0 >= 1000) Triple(p0, p1, p2) else Triple(p2, p1, p0)
                if (anio != null && mes != null && dia != null && mes in 1..12 && dia in 1..31) {
                    var hora = 0
                    var min = 0
                    var seg = 0
                    if (partes.size > 1) {
                        val partesHora = partes[1].split(":")
                        if (partesHora.isNotEmpty()) hora = partesHora[0].toIntOrNull() ?: 0
                        if (partesHora.size > 1) min = partesHora[1].toIntOrNull() ?: 0
                        if (partesHora.size > 2) seg = partesHora[2].toIntOrNull() ?: 0
                    }
                    val cal = Calendar.getInstance(zona)
                    cal.clear()
                    cal.set(anio, mes - 1, dia, hora, min, seg)
                    cal.set(Calendar.MILLISECOND, 0)
                    return cal.timeInMillis
                }
            }
        }
    } catch (_: Exception) {}

    // Fallback tolerante si el formato no fuera estándar
    val formatos = listOf(
        "dd/MM/yyyy",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy HH:mm:ss",
        "yyyy-MM-dd",
        "yyyy-MM-dd HH:mm:ss",
        "dd-MM-yyyy"
    )
    for (formato in formatos) {
        try {
            val sdf = SimpleDateFormat(formato, Locale.getDefault())
            sdf.isLenient = false
            val d = sdf.parse(limpia)
            if (d != null) return d.time
        } catch (_: Exception) {}
    }
    return 0L
}

/**
 * Parsea una fecha en diversos formatos tolerantes. Devuelve null si la fecha no es legible.
 */
fun parsearFechaFlexible(fechaStr: String): Date? {
    val ms = parsearFechaFlexibleMs(fechaStr)
    return if (ms > 0L) Date(ms) else null
}

/**
 * Fecha real en milisegundos de una factura para filtrar y ordenar (R34).
 */
fun fechaRealFacturaMs(factura: FacturaCompra, zona: TimeZone = ZonaComercial.horaria()): Long {
    val regMs = parsearFechaFlexibleMs(factura.fechaRegistro, zona)
    if (regMs > 0L) return regMs
    val emisionMs = parsearFechaFlexibleMs(factura.fechaEmision, zona)
    if (emisionMs > 0L) return emisionMs
    return factura.creadoElTimestamp?.toDate()?.time ?: 0L
}

/**
 * Fecha real de una factura para filtrar y mostrar: registro, emisión del papel
 * o creación en el servidor (todas reales). null solo si no hay ninguna.
 */
fun fechaRealFactura(factura: FacturaCompra): java.util.Date? {
    val ms = fechaRealFacturaMs(factura)
    return if (ms > 0L) Date(ms) else null
}

/**
 * ¿La factura cae dentro del mes y año elegidos evaluada contra un rango en ms [inicioMesMs, finMesMs)?
 * Evita instanciaciones repetidas de Calendar en Compose (R34).
 */
fun perteneceAlMes(
    factura: FacturaCompra,
    inicioMesMs: Long,
    finMesMs: Long,
    zona: TimeZone = ZonaComercial.horaria()
): Boolean {
    val ms = fechaRealFacturaMs(factura, zona)
    return ms in inicioMesMs until finMesMs
}

/**
 * ¿La factura fue registrada (recepción) en el mes y año elegidos?
 *
 * La pantalla de Facturas navega por mes igual que el Historial de pedidos:
 * el eje es la fecha de recepción del comprobante, no la de emisión del papel.
 * Una fecha ilegible solo aparece en "Todo el historial"; no se inventa un mes.
 *
 * @param anio Año comercial.
 * @param mes0 Mes con base Calendar (0 = enero).
 */
fun perteneceAlMes(factura: FacturaCompra, anio: Int, mes0: Int): Boolean {
    val (inicio, fin) = rangoMesMs(anio, mes0, ZonaComercial.horaria())
    return perteneceAlMes(factura, inicio, fin, ZonaComercial.horaria())
}

/**
 * Calcula el estado de vencimiento humano de una factura.
 * - Anuladas: no deben nada ni vencen.
 * - Contado pagado: cancelado al recibir mercadería.
 * - Contado con saldo pendiente: vencido de forma inmediata (debió cancelarse al recibir).
 * - Crédito: calcula días exactos respecto a la hora del servidor.
 */
fun calcularVencimientoHumano(factura: FacturaCompra): InfoVencimientoHumano {
    if (factura.esAnulada) {
        return InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Anulada" + (if (factura.motivoAnulacion.isNotBlank()) " · ${factura.motivoAnulacion}" else ""),
            textoDetalle = "Factura anulada · No se debe nada",
            esVencido = false,
            esAlertaPronta = false
        )
    }
    if (factura.totalPapel <= 0.01 && factura.totalAbonadoReal <= 0.01) {
        return InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Sin monto",
            textoDetalle = "Sin total de papel registrado",
            esVencido = false,
            esAlertaPronta = false
        )
    }
    if (factura.esSinTotalFijo) {
        val simbolo = SessionManager.monedaSimboloEfectivo
        return InfoVencimientoHumano(
            esContado = factura.esContado,
            textoTarjeta = "Entrega parcial · Recibido $simbolo " +
                String.format(Locale.US, "%.2f", factura.totalEfectivo),
            textoDetalle = "Orden en recepción parcial: el total final se completa al llegar lo faltante",
            esVencido = false,
            esAlertaPronta = false
        )
    }
    // Una factura cubierta o pagada solo deja de vencer si el dinero registrado
    // lo respalda (abonos, crédito o NC). Un estado que lo declara sin respaldo
    // se sigue mostrando con su fecha real para que la inconsistencia se vea.
    if (facturaSaldada(factura)) {
        if (factura.esCubiertaPorNotaCredito) {
            return InfoVencimientoHumano(
                esContado = false,
                textoTarjeta = "Cubierta por NC",
                textoDetalle = "Sin saldo: cubierta por nota de crédito",
                esVencido = false,
                esAlertaPronta = false
            )
        }
        if (factura.esCubiertaPorCredito) {
            return InfoVencimientoHumano(
                esContado = false,
                textoTarjeta = "Cubierta por crédito",
                textoDetalle = "Sin saldo: aplicada al saldo a favor del proveedor",
                esVencido = false,
                esAlertaPronta = false
            )
        }
        if (!factura.esContado) {
            return InfoVencimientoHumano(
                esContado = false,
                textoTarjeta = "Pagada",
                textoDetalle = "Factura pagada · Sin saldo pendiente",
                esVencido = false,
                esAlertaPronta = false
            )
        }
    }
    if (factura.esContado) {
        val fechaEmision = factura.fechaEmision.ifBlank { factura.fechaRegistro.ifBlank { "Reciente" } }
        if (factura.esTotalmentePagada) {
            return InfoVencimientoHumano(
                esContado = true,
                textoTarjeta = "Emitida: $fechaEmision · Contado",
                textoDetalle = "Cancelado al contado al recibir mercadería",
                esVencido = false,
                esAlertaPronta = false
            )
        }
        val simbolo = SessionManager.monedaSimboloEfectivo
        val saldo = factura.saldoPendienteReal
        if (factura.totalAbonadoReal > 0.01) {
            // Pago parcial: el saldo existe, pero no se declara vencido. Puede
            // corresponder a mercadería que aún no llegó o a un abono legítimo.
            return InfoVencimientoHumano(
                esContado = true,
                textoTarjeta = "Abono parcial · Falta $simbolo " + String.format(Locale.US, "%.2f", saldo),
                textoDetalle = "Pago parcial registrado; saldo pendiente: $simbolo " + String.format(Locale.US, "%.2f", saldo),
                esVencido = false,
                esAlertaPronta = false
            )
        }
        return InfoVencimientoHumano(
            esContado = true,
            textoTarjeta = "Contado vencido · Falta $simbolo " + String.format(Locale.US, "%.2f", saldo),
            textoDetalle = "Contado sin pagar (debió cancelarse al recibir): $simbolo " + String.format(Locale.US, "%.2f", saldo),
            esVencido = true,
            esAlertaPronta = false
        )
    }

    val fechaVencMs = parsearFechaFlexibleMs(factura.fechaVencimientoPago)

    if (fechaVencMs <= 0L) {
        val estaEnBlanco = factura.fechaVencimientoPago.isBlank()
        return InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = if (estaEnBlanco) "Sin fecha" else "Vence: ${factura.fechaVencimientoPago}",
            textoDetalle = if (estaEnBlanco) "Fecha límite de pago: Sin fecha fijada" else "Fecha límite de pago no legible: ${factura.fechaVencimientoPago}",
            esVencido = !estaEnBlanco,
            esAlertaPronta = false
        )
    }

    val zona = ZonaComercial.horaria()
    val calHoy = Calendar.getInstance(zona).apply {
        timeInMillis = HoraServidor.ahoraMs()
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val calVenc = Calendar.getInstance(zona).apply {
        timeInMillis = fechaVencMs
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val diferenciaMilisegundos = calVenc.timeInMillis - calHoy.timeInMillis
    val diferenciaDias = (diferenciaMilisegundos / 86400000L).toInt()

    return when {
        diferenciaDias < 0 -> {
            val diasPasados = -diferenciaDias
            val textoTarjeta = if (diasPasados == 1) "Venció ayer (${factura.fechaVencimientoPago})" else "Venció hace $diasPasados días (${factura.fechaVencimientoPago})"
            InfoVencimientoHumano(
                esContado = false,
                textoTarjeta = textoTarjeta,
                textoDetalle = "⚠️ Factura vencida hace $diasPasados días (${factura.fechaVencimientoPago})",
                esVencido = true,
                esAlertaPronta = false
            )
        }
        diferenciaDias == 0 -> InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Vence hoy (${factura.fechaVencimientoPago})",
            textoDetalle = "⚠️ Vence hoy (${factura.fechaVencimientoPago})",
            esVencido = false,
            esAlertaPronta = true
        )
        diferenciaDias == 1 -> InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Vence mañana (${factura.fechaVencimientoPago})",
            textoDetalle = "⏱️ Te falta 1 día para saldar (${factura.fechaVencimientoPago})",
            esVencido = false,
            esAlertaPronta = true
        )
        diferenciaDias in 2..7 -> InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Vence en $diferenciaDias días (${factura.fechaVencimientoPago})",
            textoDetalle = "⏱️ Te faltan $diferenciaDias días para saldar (${factura.fechaVencimientoPago})",
            esVencido = false,
            esAlertaPronta = true
        )
        else -> InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = "Vence en $diferenciaDias días (${factura.fechaVencimientoPago})",
            textoDetalle = "Te faltan $diferenciaDias días para saldar (${factura.fechaVencimientoPago})",
            esVencido = false,
            esAlertaPronta = false
        )
    }
}

/**
 * ¿La factura está realmente saldada según el dinero registrado?
 *
 * R3: no basta con que el estado diga "PAGADA": los abonos (o el crédito/NC)
 * deben cubrir el total efectivo. Una factura marcada pagada sin respaldo
 * financiero se trata como pendiente para que la pantalla no oculte deuda.
 */
fun facturaSaldada(factura: FacturaCompra): Boolean {
    if (factura.esAnulada) return false
    // Un comprobante sin total fijo no está saldado mientras la orden siga abierta:
    // el importe se completa con cada entrega.
    if (factura.esSinTotalFijo) return false
    val saldo = factura.saldoPendienteReal
    val hayMonto = factura.totalPapel > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS ||
        factura.totalAbonadoReal > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
    return hayMonto && saldo <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
}

/**
 * ¿El estado declara pagada/cubierta pero el saldo registrado no lo respalda?
 * Es una inconsistencia de datos que la pantalla debe señalar, no esconder.
 */
fun facturaConEstadoSinRespaldo(factura: FacturaCompra): Boolean {
    if (factura.esAnulada) return false
    if (factura.esSinTotalFijo) return false
    // Un documento sin monto no tiene deuda que respaldar: su estado es "Sin monto",
    // no una inconsistencia de pago.
    if (factura.totalPapel <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS &&
        factura.totalAbonadoReal <= CalculoFinancieroFactura.TOLERANCIA_CENTIMOS
    ) {
        return false
    }
    val declaraSaldada = factura.estadoPago.equals("PAGADA", ignoreCase = true) ||
        factura.estadoPago.equals("CUBIERTA POR NC", ignoreCase = true) ||
        factura.estadoPago.equals("CUBIERTA POR CRÉDITO", ignoreCase = true)
    return declaraSaldada && !facturaSaldada(factura)
}

/**
 * Calcula los totales y conteos contables de las facturas visibles (mes o
 * historial completo) para el tablero y los filtros.
 */
fun calcularResumenFinanciero(
    facturasDelPeriodo: List<FacturaCompra>
): ResumenFinancieroCuentas {
    val facturasVivasPeriodo = facturasDelPeriodo.filter { !it.esAnulada }

    var montoPendientePeriodo = 0.0
    var montoPagadoPeriodo = 0.0
    var montoVencidoPeriodo = 0.0
    var conteoPendientes = 0
    var conteoVencidas = 0
    var conteoPagadas = 0

    for (f in facturasVivasPeriodo) {
        val saldo = f.saldoPendienteReal
        val pagado = f.totalAbonadoReal
        montoPendientePeriodo += saldo
        montoPagadoPeriodo += pagado
        val saldada = facturaSaldada(f)
        if (saldada) {
            conteoPagadas++
        } else {
            conteoPendientes++
            val v = calcularVencimientoHumano(f)
            if (v.esVencido) {
                conteoVencidas++
                montoVencidoPeriodo += saldo
            }
        }
    }

    return ResumenFinancieroCuentas(
        montoPendientePeriodo = montoPendientePeriodo,
        montoPagadoPeriodo = montoPagadoPeriodo,
        montoVencidoPeriodo = montoVencidoPeriodo,
        totalDelPeriodo = facturasDelPeriodo.size,
        pendientesDelPeriodo = conteoPendientes,
        vencidasDelPeriodo = conteoVencidas,
        pagadasDelPeriodo = conteoPagadas
    )
}

/** Claves y modos del filtro moderno por proveedor en Facturas / Cuentas por Pagar. */
object FiltroProveedorFactura {
    const val TODOS = "TODOS"
    const val CON_PROVEEDOR = "CON_PROVEEDOR"
    const val SIN_PROVEEDOR = "SIN_PROVEEDOR"
    const val PREFIJO_PROVEEDOR = "PROV:"
}

/** Opción resumida de proveedor dentro del filtro M3E de Facturas. */
data class OpcionProveedorFactura(
    val clave: String,
    val nombre: String,
    val cantidadFacturas: Int,
    val esSinProveedor: Boolean = false
)

/** Indica si una factura carece de proveedor real vinculado. */
fun facturaEsSinProveedor(factura: FacturaCompra): Boolean =
    factura.proveedorId.isBlank() || esPlaceholderProveedor(factura.proveedorNombre)

/**
 * Construye el catálogo limpio de proveedores presentes en el período actual,
 * separado entre proveedores reales ordenados alfabéticamente y facturas sin proveedor.
 */
fun extraerOpcionesProveedorFacturas(
    facturasDelPeriodo: List<FacturaCompra>
): List<OpcionProveedorFactura> {
    val mapaProveedores = linkedMapOf<String, MutableList<FacturaCompra>>()
    var conteoSinProveedor = 0

    for (factura in facturasDelPeriodo) {
        if (facturaEsSinProveedor(factura)) {
            conteoSinProveedor++
        } else {
            val provId = factura.proveedorId.trim()
            val nombre = factura.proveedorNombre.trim().ifBlank { "Proveedor" }
            val clave = "${FiltroProveedorFactura.PREFIJO_PROVEEDOR}$provId|$nombre"
            mapaProveedores.getOrPut(clave) { mutableListOf() }.add(factura)
        }
    }

    val reales = mapaProveedores.entries
        .map { (clave, lista) ->
            OpcionProveedorFactura(
                clave = clave,
                nombre = lista.first().proveedorNombre.trim().ifBlank { "Proveedor" },
                cantidadFacturas = lista.size,
                esSinProveedor = false
            )
        }
        .sortedBy { it.nombre.lowercase(Locale.ROOT) }

    return if (conteoSinProveedor > 0) {
        reales + OpcionProveedorFactura(
            clave = FiltroProveedorFactura.SIN_PROVEEDOR,
            nombre = "Sin proveedor",
            cantidadFacturas = conteoSinProveedor,
            esSinProveedor = true
        )
    } else {
        reales
    }
}

/** Filtra facturas por proveedor específico, con proveedor o sin proveedor. */
fun filtrarFacturasPorProveedor(
    facturas: List<FacturaCompra>,
    filtroProveedor: String
): List<FacturaCompra> = when {
    filtroProveedor == FiltroProveedorFactura.TODOS || filtroProveedor.isBlank() -> facturas
    filtroProveedor == FiltroProveedorFactura.SIN_PROVEEDOR -> facturas.filter { facturaEsSinProveedor(it) }
    filtroProveedor == FiltroProveedorFactura.CON_PROVEEDOR -> facturas.filter { !facturaEsSinProveedor(it) }
    filtroProveedor.startsWith(FiltroProveedorFactura.PREFIJO_PROVEEDOR) -> {
        val payload = filtroProveedor.removePrefix(FiltroProveedorFactura.PREFIJO_PROVEEDOR)
        val provIdObjetivo = payload.substringBefore("|").trim()
        facturas.filter { !facturaEsSinProveedor(it) && it.proveedorId.trim() == provIdObjetivo }
    }
    else -> facturas
}

/**
 * Filtra las facturas según el estado seleccionado (TODAS, PENDIENTES, VENCIDAS, PAGADAS).
 */
fun filtrarFacturasPorEstado(
    facturasDelPeriodo: List<FacturaCompra>,
    filtroEstado: String
): List<FacturaCompra> {
    val facturasVivasPeriodo = facturasDelPeriodo.filter { !it.esAnulada }
    return when (filtroEstado) {
        FiltroEstadoFactura.PENDIENTES -> facturasVivasPeriodo.filter { !facturaSaldada(it) }
        FiltroEstadoFactura.VENCIDAS -> facturasVivasPeriodo.filter {
            val v = calcularVencimientoHumano(it)
            !facturaSaldada(it) && v.esVencido
        }
        FiltroEstadoFactura.PAGADAS -> facturasVivasPeriodo.filter { facturaSaldada(it) }
        else -> facturasDelPeriodo
    }
}

/**
 * Filtra facturas por el N° de comprobante EXACTO que escribe la persona.
 *
 * Decisión del dueño: el buscador de Facturas no busca por proveedor ni por
 * nombre; solo por número de factura/comprobante (número completo, serie con
 * correlativo o correlativo), ignorando espacios, guiones y mayúsculas.
 * Una coincidencia parcial no muestra nada: es exacta o no es.
 */
fun filtrarFacturasPorBusqueda(
    facturas: List<FacturaCompra>,
    busqueda: String
): List<FacturaCompra> {
    val q = normalizarNumeroComprobante(busqueda)
    if (q.isEmpty()) return facturas
    return facturas.filter { factura ->
        val candidatos = listOf(
            factura.numeroFactura,
            listOf(factura.serie, factura.correlativo).joinToString("-"),
            factura.correlativo
        )
        candidatos.any { normalizarNumeroComprobante(it) == q }
    }
}

/** Clave de comparación del N° de comprobante: solo letras y dígitos, en mayúsculas. */
private fun normalizarNumeroComprobante(valor: String): String =
    valor.uppercase().filter { it.isLetterOrDigit() }

/**
 * Formatea una cantidad de factura sin truncar fracciones (R3).
 *
 * Un producto por peso (1.5 kg) no puede mostrarse como 1. Las unidades
 * enteras se muestran sin decimales; las fraccionarias, con dos decimales.
 */
fun formatearCantidadFactura(cantidad: Double): String {
    if (!cantidad.isFinite()) return "0"
    val redondeada = Math.round(cantidad * 100.0) / 100.0
    val entera = redondeada.toLong()
    return if (kotlin.math.abs(redondeada - entera) < 0.005) {
        entera.toString()
    } else {
        String.format(Locale.US, "%.2f", redondeada)
    }
}

/**
 * Construye el mensaje formal del estado de cuenta de una factura para compartir vía WhatsApp.
 */
fun generarMensajeWhatsAppEstadoCuenta(
    factura: FacturaCompra,
    sucursalNombre: String,
    simboloMoneda: String
): String {
    val esContado = factura.esContado
    val esPagada = facturaSaldada(factura)
    val saldoRestante = factura.saldoPendienteReal

    val estadoVisual = clasificarEstadoVisualFactura(factura)
    val etiquetaEstado = if (facturaConEstadoSinRespaldo(factura)) {
        "Revisar pago"
    } else {
        estadoVisual.rotulo
    }

    val fechaPagoTexto = when {
        factura.esAnulada -> "Anulada"
        estadoVisual == EstadoFacturaVisual.SIN_MONTO -> "Sin monto registrado"
        estadoVisual == EstadoFacturaVisual.CUBIERTA_POR_NC && esPagada -> estadoVisual.rotulo
        estadoVisual == EstadoFacturaVisual.CUBIERTA_POR_CREDITO && esPagada -> estadoVisual.rotulo
        esContado && esPagada -> "Cancelado al contado"
        factura.fechaVencimientoPago.isNotBlank() -> factura.fechaVencimientoPago
        esPagada -> "Totalmente pagada"
        else -> "Sin fecha · pago pendiente"
    }

    return buildString {
        appendLine("*ESTADO DE CUENTA DE FACTURA*")
        appendLine("🏪 *Farmacia:* ${sucursalNombre.ifBlank { "Sede Viora" }}")
        appendLine("📦 *Proveedor:* ${factura.proveedorNombre}")
        appendLine("📄 *Factura N°:* ${factura.numeroFactura}")
        if (factura.fechaEmision.isNotBlank()) appendLine("📅 *Emisión:* ${factura.fechaEmision}")
        appendLine("📅 *Recepción:* ${factura.fechaRegistro}")
        appendLine("⏰ *Vencimiento:* $fechaPagoTexto")
        appendLine("📋 *Estado:* $etiquetaEstado")
        appendLine("----------------------------------------")
        appendLine("💵 *Total Documento:* $simboloMoneda ${String.format(Locale.US, "%.2f", factura.totalPapel)}")
        if (factura.totalAjustes > 0.01) {
            appendLine("🔖 *Notas de Crédito:* - $simboloMoneda ${String.format(Locale.US, "%.2f", factura.totalAjustes)}")
            appendLine("💰 *Total Efectivo:* $simboloMoneda ${String.format(Locale.US, "%.2f", factura.totalEfectivo)}")
        }
        appendLine("✅ *Total Abonado:* $simboloMoneda ${String.format(Locale.US, "%.2f", factura.totalAbonadoReal)}")
        if (factura.esAnulada) {
            appendLine("❌ *Estado:* ANULADA (Sin deuda)")
        } else if (estadoVisual == EstadoFacturaVisual.SIN_MONTO) {
            appendLine("⚠️ *Estado:* SIN MONTO DE PAPEL REGISTRADO")
        } else if (saldoRestante <= 0.01 || esPagada) {
            appendLine(if (esContado) "✅ *Estado de Pago:* TOTALMENTE PAGADO AL CONTADO" else "✅ *Estado de Pago:* TOTALMENTE PAGADA")
        } else {
            appendLine("⚠️ *Saldo Pendiente:* $simboloMoneda ${String.format(Locale.US, "%.2f", saldoRestante)}")
        }
        appendLine("----------------------------------------")
        appendLine("_Generado desde Sistema Viora_")
    }
}

/**
 * Estados visuales honestos del directorio cuando no hay facturas que mostrar (R3, R11).
 */
enum class EstadoDirectorioFacturasVacio {
    CARGANDO,
    ERROR,
    SIN_RESULTADOS
}

/**
 * Resuelve el estado prioritario para la vista vacía del directorio de Cuentas por Pagar.
 * Evita engañar mostrando "Sin resultados" mientras la carga remota sigue en progreso.
 */
fun clasificarEstadoVacioDirectorioFacturas(
    cargando: Boolean,
    errorEscucha: String?
): EstadoDirectorioFacturasVacio {
    return when {
        cargando && errorEscucha == null -> EstadoDirectorioFacturasVacio.CARGANDO
        errorEscucha != null -> EstadoDirectorioFacturasVacio.ERROR
        else -> EstadoDirectorioFacturasVacio.SIN_RESULTADOS
    }
}

