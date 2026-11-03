package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import com.app.administradorfarmadon.compras.recepcion.logica.VerdadFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.RevisionConciliacion
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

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
 * Parsea una fecha en diversos formatos tolerantes. Devuelve null si la fecha no es legible.
 */
fun parsearFechaFlexible(fechaStr: String): Date? {
    if (fechaStr.isBlank()) return null
    val formatos = listOf(
        "dd/MM/yyyy",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy HH:mm:ss",
        "yyyy-MM-dd",
        "yyyy-MM-dd HH:mm:ss",
        "dd-MM-yyyy"
    )
    val limpia = fechaStr.trim()
    for (formato in formatos) {
        try {
            val sdf = SimpleDateFormat(formato, Locale.getDefault())
            sdf.isLenient = false
            val d = sdf.parse(limpia)
            if (d != null) return d
        } catch (_: Exception) {}
    }
    return null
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
    // Fecha real en orden de confianza. Ninguna factura se queda sin mes:
    // si el registro viniera ilegible, se usa la emisión del papel y, como
    // último respaldo real, la creación en el servidor (nunca una fecha inventada).
    val fechaFact = fechaRealFactura(factura) ?: return false
    val calFact = Calendar.getInstance(ZonaComercial.horaria()).apply { time = fechaFact }
    return calFact.get(Calendar.YEAR) == anio && calFact.get(Calendar.MONTH) == mes0
}

/**
 * Fecha real de una factura para filtrar y mostrar: registro, emisión del papel
 * o creación en el servidor (todas reales). null solo si no hay ninguna.
 */
fun fechaRealFactura(factura: FacturaCompra): java.util.Date? =
    parsearFechaFlexible(factura.fechaRegistro)
        ?: parsearFechaFlexible(factura.fechaEmision)
        ?: factura.creadoElTimestamp?.toDate()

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
        return InfoVencimientoHumano(
            esContado = true,
            textoTarjeta = "Contado vencido · Falta $simbolo " + String.format(Locale.US, "%.2f", saldo),
            textoDetalle = "Contado sin pagar (debió cancelarse al recibir): $simbolo " + String.format(Locale.US, "%.2f", saldo),
            esVencido = true,
            esAlertaPronta = false
        )
    }

    val fechaVenc = parsearFechaFlexible(factura.fechaVencimientoPago)

    if (fechaVenc == null) {
        val estaEnBlanco = factura.fechaVencimientoPago.isBlank()
        return InfoVencimientoHumano(
            esContado = false,
            textoTarjeta = if (estaEnBlanco) "Sin fecha" else "Vence: ${factura.fechaVencimientoPago}",
            textoDetalle = if (estaEnBlanco) "Fecha límite de pago: Sin fecha fijada" else "Fecha límite de pago no legible: ${factura.fechaVencimientoPago}",
            esVencido = !estaEnBlanco,
            esAlertaPronta = false
        )
    }

    val calHoy = Calendar.getInstance().apply {
        timeInMillis = HoraServidor.ahoraMs()
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val calVenc = Calendar.getInstance().apply {
        time = fechaVenc
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    val diferenciaMilisegundos = calVenc.timeInMillis - calHoy.timeInMillis
    val diferenciaDias = (diferenciaMilisegundos / (1000 * 60 * 60 * 24)).toInt()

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

    val montoPendientePeriodo = facturasVivasPeriodo.sumOf { it.saldoPendienteReal }
    val montoPagadoPeriodo = facturasVivasPeriodo.sumOf { it.totalAbonadoReal }
    val montoVencidoPeriodo = facturasVivasPeriodo
        .filter { !facturaSaldada(it) && calcularVencimientoHumano(it).esVencido }
        .sumOf { it.saldoPendienteReal }

    val conteoPendientes = facturasVivasPeriodo.count { !facturaSaldada(it) }
    val conteoVencidas = facturasVivasPeriodo.count {
        val v = calcularVencimientoHumano(it)
        !facturaSaldada(it) && v.esVencido
    }
    val conteoPagadas = facturasVivasPeriodo.count { facturaSaldada(it) }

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
        appendLine("🏪 *Farmacia:* ${sucursalNombre.ifBlank { "Sede Farmadon" }}")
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
        appendLine("_Generado desde Sistema Farmadon_")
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

/**
 * Una factura con diferencia abierta (Fase 3, R3).
 * Sale de la lista cuando se marca revisada o cuando los números cuadran;
 * nunca por no mirarla.
 */
data class PendienteConciliacion(
    val factura: FacturaCompra,
    val recibido: Double,
    /** > 0 solo si entró más de lo facturado. El caso que pide decisión. */
    val exceso: Double,
    /** > 0 solo si el papel supera lo recibido. El pedido sigue a medias. */
    val faltaPorRecibir: Double,
    /** Sin total de papel: no hay descuadre medible, es otro pendiente. */
    val sinTotalPapel: Boolean,
    /** Causa de la última entrega con causa (vacía si nadie la registró). */
    val causa: String,
    val detalle: String,
    val anotadoPor: String,
    val fechaAnotado: String
)

/**
 * Facturas con diferencia abierta para conciliar (lógica pura, sin UI).
 * Fuentes: el documento de la factura (papel y productos) y las recepciones
 * del pedido (causa y atribución). Cubre solo pedidos cargados: una factura
 * vieja cuyo pedido no está en memoria no lista, y eso se declara.
 */
fun listarPendientesConciliacion(
    facturas: List<FacturaCompra>,
    pedidos: List<PedidoCompra>
): List<PendienteConciliacion> {
    val recepcionesPorFactura = HashMap<String, MutableList<RecepcionEntrega>>()
    for (pedido in pedidos) {
        for (rec in pedido.recepciones) {
            if (!rec.esEntregaFisica) continue
            val clave = (rec.facturaId.trim().ifBlank { null }
                ?: (rec.numeroFactura.trim().uppercase() + "|" + pedido.proveedorId.trim()))
                .takeIf { it.isNotBlank() } ?: continue
            recepcionesPorFactura.getOrPut(clave) { mutableListOf() }.add(rec)
        }
    }
    fun recepcionesDe(factura: FacturaCompra): List<RecepcionEntrega> {
        recepcionesPorFactura[factura.id.trim()]?.let { return it }
        val claveNumero = factura.numeroFactura.trim().uppercase() + "|" + factura.proveedorId.trim()
        return recepcionesPorFactura[claveNumero].orEmpty()
    }

    val resultado = mutableListOf<PendienteConciliacion>()
    for (factura in facturas) {
        if (factura.esAnulada) continue
        val recepciones = recepcionesDe(factura)
        // La revisión solo tapa la diferencia que existía cuando se marcó.
        // Si entró mercadería después, la diferencia es nueva y vuelve a la lista.
        val revision = factura.revision
        if (revision != null) {
            val ultimaEntregaMs = recepciones.maxOfOrNull { it.fechaMs } ?: 0L
            if (revision.cubreLaUltimaEntrega(ultimaEntregaMs)) continue
        }
        val sinTotal = factura.montoTotal <= 0.01
        val verdad = VerdadFactura.calcular(
            papel = factura.montoTotal.takeIf { it > 0.01 },
            recibidoPrevio = VerdadFactura.recibidoPrevio(
                factura.items.map { it.costoTotal },
                factura.montoAcumulado
            ),
            recibidoHoy = 0.0
        )
        val descuadreMedible = !sinTotal && kotlin.math.abs(verdad.diferencia) > 0.01
        if (!sinTotal && !descuadreMedible) continue
        val ultimaConCausa = recepciones
            .filter { it.causaDiferencia.isNotBlank() }
            .maxByOrNull { it.fechaMs }
        resultado.add(
            PendienteConciliacion(
                factura = factura,
                recibido = verdad.recibido,
                exceso = if (!sinTotal) (-verdad.diferencia).coerceAtLeast(0.0) else 0.0,
                faltaPorRecibir = if (!sinTotal) verdad.diferencia.coerceAtLeast(0.0) else 0.0,
                sinTotalPapel = sinTotal,
                causa = ultimaConCausa?.causaDiferencia.orEmpty(),
                detalle = ultimaConCausa?.detalleDiferencia.orEmpty(),
                anotadoPor = ultimaConCausa?.usuarioNombre.orEmpty(),
                fechaAnotado = ultimaConCausa?.fechaLegible.orEmpty()
            )
        )
    }
    // El exceso primero (pide decisión), luego lo que falta, luego sin total.
    return resultado.sortedWith(
        compareByDescending<PendienteConciliacion> { it.exceso > 0.01 }
            .thenByDescending { it.faltaPorRecibir > 0.01 }
            .thenBy { it.factura.numeroFactura }
    )
}

/**
 * La revisión cubre la última entrega si se marcó en ese momento o después.
 * Sin fecha de entrega con qué comparar, la revisión vale (caso normal de
 * una factura de una sola entrega ya asentada).
 */
private fun RevisionConciliacion.cubreLaUltimaEntrega(
    ultimaEntregaMs: Long
): Boolean = ultimaEntregaMs <= 0L || fechaMs >= ultimaEntregaMs

