package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Lógica pura del Historial de Pedidos: fechas, filtros y conteos.
 * Vive aquí (no en la pantalla) para poder probarla sin UI y para que
 * haya UN solo parseador de fechas del módulo.
 */

/**
 * ¿La fecha dd/mm/aaaa es una fecha real del calendario?
 * No basta la forma: 32/13/2020 tiene forma de fecha y no existe.
 */
fun fechaEsValida(texto: String): Boolean {
    val t = texto.trim()
    if (!Regex("^\\d{2}/\\d{2}/\\d{4}$").matches(t)) return false
    val partes = t.split("/")
    val dia = partes[0].toIntOrNull() ?: return false
    val mes = partes[1].toIntOrNull() ?: return false
    val anio = partes[2].toIntOrNull() ?: return false
    if (mes < 1 || mes > 12) return false
    if (dia < 1) return false
    val cal = Calendar.getInstance().apply {
        isLenient = false
        clear()
        set(anio, mes - 1, dia)
    }
    return try {
        cal.time
        true
    } catch (_: Exception) {
        false
    }
}

/**
 * Parsea una fecha escrita (con o sin hora). Si no se puede leer, devuelve 0
 * y registra el fallo en [fallos] (nada se traga en silencio).
 */
fun parsearFechaPedido(texto: String, zona: TimeZone, fallos: MutableList<String>? = null): Long {
    if (texto.isBlank()) return 0L
    val formatos = listOf(
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd"
    )
    for (f in formatos) {
        try {
            val sdf = SimpleDateFormat(f, Locale.getDefault()).apply {
                timeZone = zona
                isLenient = false
            }
            val d = sdf.parse(texto.trim())
            if (d != null) return d.time
        } catch (_: Exception) {
            // se prueba el siguiente formato
        }
    }
    // Fallback con partes numéricas (sin toInt() a ciegas).
    try {
        val limpia = texto.trim().take(10)
        val partes = if (limpia.contains("/")) limpia.split("/") else limpia.split("-")
        if (partes.size == 3) {
            val anio = partes[0].toIntOrNull()
            val mes = partes[1].toIntOrNull()
            val dia = partes[2].toIntOrNull()
            val (a, m, d) = if (anio != null && anio >= 1000) {
                Triple(anio, mes, dia)
            } else {
                Triple(partes[2].toIntOrNull(), partes[1].toIntOrNull(), partes[0].toIntOrNull())
            }
            if (a != null && m != null && d != null && m in 1..12 && d in 1..31) {
                val cal = Calendar.getInstance(zona).apply {
                    isLenient = false
                    clear()
                    set(a, m - 1, d, 12, 0, 0)
                }
                return cal.timeInMillis
            }
        }
    } catch (_: Exception) {
        // cae al fallo
    }
    fallos?.add(texto)
    return 0L
}

/**
 * Fechas que cuentan para el filtro del historial: emisión y recepción.
 * NO la bitácora: una anulación de hoy no debe meter un pedido de hace 8 meses
 * en el mes elegido.
 */
fun fechasParaFiltroPedido(pedido: PedidoCompra, zona: TimeZone): List<Long> {
    val timestamps = mutableListOf<Long>()
    if (pedido.fechaEmisionMs > 0L) timestamps.add(pedido.fechaEmisionMs)
    pedido.recepciones.forEach { r ->
        if (r.fechaMs > 0L) timestamps.add(r.fechaMs)
        val ms = parsearFechaPedido(r.fechaLegible, zona)
        if (ms > 0L) timestamps.add(ms)
    }
    val msRec = parsearFechaPedido(pedido.fechaRecepcion, zona)
    if (msRec > 0L) timestamps.add(msRec)
    val msEmision = parsearFechaPedido(pedido.fechaEmision, zona)
    if (msEmision > 0L) timestamps.add(msEmision)
    return timestamps
}

/**
 * Fecha de referencia para ORDENAR (actividad más reciente, incluida la bitácora).
 * Para FILTRAR por mes se usa [fechasParaFiltroPedido], no esta.
 */
fun fechaReferenciaPedido(pedido: PedidoCompra, zona: TimeZone): Long {
    val filtro = fechasParaFiltroPedido(pedido, zona)
    val bitacora = pedido.bitacora.map { it.fechaMs }.filter { it > 0L }
    return (filtro + bitacora).maxOrNull() ?: 0L
}

/** ¿La orden coincide con el filtro de estado del historial? */
fun coincideEstadoHistorial(estadoPedido: String, filtro: String): Boolean = when (filtro) {
    "RECIBIDOS" -> estadoPedido == "RECIBIDO"
    "CON_AJUSTE" -> estadoPedido == "COMPLETADA_AJUSTE"
    "CANCELADOS" -> estadoPedido == "CANCELADO"
    "DESCONOCIDOS" -> MaquinaEstadosPedido.desdeString(estadoPedido) == EstadoPedidoCompra.DESCONOCIDO
    else -> true
}

/**
 * ¿La orden cae dentro del mes y año elegidos?
 * [timestamps] son los de emisión/recepción (sin bitácora).
 * mes0 sigue Calendar (0 = enero) y se compara en la zona comercial.
 */
fun coincideFechaHistorial(
    timestamps: List<Long>,
    anioSel: Int,
    mesSel: Int,
    zona: TimeZone
): Boolean = timestamps.any { ts ->
    val c = Calendar.getInstance(zona).apply { timeInMillis = ts }
    c.get(Calendar.YEAR) == anioSel && c.get(Calendar.MONTH) == mesSel
}

/**
 * ¿Un mes del historial es futuro respecto al "ahora" dado?
 * Un futuro no es una opción de la pantalla: es un error de la pantalla.
 * Por eso la regla vive aquí y no dentro del diálogo, y se prueba.
 * mes0 sigue Calendar (0 = enero).
 */
fun esMesFuturo(anioSel: Int, mesSel: Int, anioAhora: Int, mesAhora: Int): Boolean =
    anioSel > anioAhora || (anioSel == anioAhora && mesSel > mesAhora)

/** Año mínimo aprobado para consultar el historial de órdenes (regla del dueño). */
const val ANIO_MINIMO_HISTORIAL = 2026

/**
 * Recorta una elección guardada al rango que el historial sí ofrece:
 * de [ANIO_MINIMO_HISTORIAL] hasta el mes en curso. Un mes o año futuro
 * nunca sale de aquí como elegible.
 */
fun mesAnioDisponible(anioSel: Int, mesSel: Int, anioAhora: Int, mesAhora: Int): Pair<Int, Int> {
    // Si el "ahora" corregido bajara de 2026, el rango sigue bien formado (no se rompe).
    val anioTope = maxOf(anioAhora, ANIO_MINIMO_HISTORIAL)
    val anio = anioSel.coerceIn(ANIO_MINIMO_HISTORIAL, anioTope)
    val mes = if (anio == anioAhora) mesSel.coerceIn(0, mesAhora) else mesSel.coerceIn(0, 11)
    return anio to mes
}

/**
 * Rango [inicio, fin) en ms para un mes puntual en la zona comercial.
 * mes0 sigue Calendar (0 = enero). Puro y testeable: el repositorio lo usa
 * para filtrar por fecha directamente en Firestore.
 */
fun rangoMesMs(anio: Int, mes0: Int, zona: TimeZone): Pair<Long, Long> {
    val inicio = Calendar.getInstance(zona).apply {
        clear()
        set(anio, mes0, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val finCal = Calendar.getInstance(zona).apply {
        clear()
        set(anio, mes0, 1, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
        add(Calendar.MONTH, 1)
    }
    return inicio to finCal.timeInMillis
}

/**
 * ¿La orden coincide con el texto buscado?
 *
 * Búsqueda humana del historial, en un solo lugar (R5.1):
 * - N° de orden (lo que se muestra como ORDEN en la tarjeta)
 * - Nombre del proveedor y RUC
 * - N° de comprobante, factura o guía anotado en cada recepción
 *
 * Ignora mayúsculas y tildes, y acepta las palabras en cualquier orden:
 * "sur farmaceutica" encuentra "Farmacéutica del Sur". No mira lotes ni
 * productos: buscar un lote aquí daría una falsa sensación de alcance.
 */
fun coincideBusquedaHistorialPorComprobanteYProveedor(pedido: PedidoCompra, q: String): Boolean {
    if (q.isBlank()) return true
    val texto = buildString {
        append(pedido.numeroOrden).append(' ')
        append(pedido.proveedorNombre).append(' ')
        append(pedido.proveedorRuc).append(' ')
        pedido.recepciones.forEach { recep ->
            append(recep.numeroFactura).append(' ')
            append(recep.facturaId).append(' ')
        }
    }
    return coincideBusquedaHumana(texto, q)
}

/**
 * Normaliza la consulta para búsqueda por prefijo de proveedor.
 * Si empieza con minúscula, capitaliza la primera letra para coincidir con la convención de proveedores en Firestore.
 */
fun normalizarQueryProveedor(q: String): String {
    val t = q.trim()
    return if (t.firstOrNull()?.isLowerCase() == true) t.replaceFirstChar { it.uppercase() } else t
}

/**
 * Combina resultados de consultas de búsqueda, filtrando en memoria por comprobante o proveedor,
 * eliminando duplicados por ID, ordenando por fecha de emisión descendente y acotando a [limite].
 */
fun combinarResultadosBusquedaHistorial(
    ordenes: List<PedidoCompra>,
    query: String,
    limite: Int = 50
): List<PedidoCompra> {
    if (limite <= 0) return emptyList()
    return ordenes
        .filter { coincideBusquedaHistorialPorComprobanteYProveedor(it, query) }
        .distinctBy { it.id }
        .sortedWith(compareByDescending<PedidoCompra> { it.fechaEmisionMs }.thenBy { it.id })
        .take(limite)
}

/**
 * Conteo por filtro de estado sobre un conjunto YA filtrado por fecha y búsqueda,
 * para que los badges cuadren con lo que la pantalla lista.
 */
fun conteosEstadoHistorial(pedidos: List<PedidoCompra>): Map<String, Int> = mapOf(
    "TODOS" to pedidos.size,
    "RECIBIDOS" to pedidos.count { it.estado == "RECIBIDO" },
    "CON_AJUSTE" to pedidos.count { it.estado == "COMPLETADA_AJUSTE" },
    "CANCELADOS" to pedidos.count { it.estado == "CANCELADO" },
    "DESCONOCIDOS" to pedidos.count { MaquinaEstadosPedido.desdeString(it.estado) == EstadoPedidoCompra.DESCONOCIDO }
)

/**
 * Recorta una página pedida con documento centinela (límite + 1).
 * Si llegaron más de [limite], hay más documentos: se muestra solo el límite
 * y [hayMas] queda en true. Con exactamente [limite] NO se promete más.
 * Puro y testeable: el repositorio pide limite+1 y recorta aquí.
 */
fun <T> aplicarCentinela(lista: List<T>, limite: Int): Pair<List<T>, Boolean> {
    if (limite <= 0) return emptyList<T>() to false
    return if (lista.size > limite) lista.take(limite) to true else lista to false
}

/**
 * Cursor real de paginación sobre fechaEmisionMs.
 * [fechaMs] es el borde (último ms visible) e [idsVistosEnBorde] los ids ya
 * traídos con ese ms: los empates de milisegundo no se saltean ni se duplican.
 */
data class CursorPedidos(
    val fechaMs: Long,
    val idsVistosEnBorde: Set<String> = emptySet()
)

/**
 * Orden determinista para paginar: fecha descendente y, ante empate,
 * id ascendente. Sin índice compuesto en el servidor, el determinismo se
 * garantiza aquí (el repositorio filtra por id en el borde).
 */
fun ordenDeterminista(pedidos: List<PedidoCompra>): List<PedidoCompra> =
    pedidos.sortedWith(compareByDescending<PedidoCompra> { it.fechaEmisionMs }.thenBy { it.id })

/**
 * Avanza el cursor con una página nueva. null = página vacía, no hay más.
 * Si el borde no cambió, se acumulan los ids del borde (el empate continúa).
 */
fun avanzarCursor(cursor: CursorPedidos, paginaNueva: List<PedidoCompra>): CursorPedidos? {
    if (paginaNueva.isEmpty()) return null
    val borde = paginaNueva.last().fechaEmisionMs
    val idsBorde = paginaNueva.filter { it.fechaEmisionMs == borde }.map { it.id }.toSet()
    return if (borde == cursor.fechaMs) {
        cursor.copy(idsVistosEnBorde = cursor.idsVistosEnBorde + idsBorde)
    } else {
        CursorPedidos(fechaMs = borde, idsVistosEnBorde = idsBorde)
    }
}

/** Clasificación de un documento para el backfill de fechaEmisionMs. */
enum class EstadoFechaDoc {
    /** Ya tiene fecha válida: no se toca. */
    OK,
    /** Sin campo y con fecha legible: se corrige. */
    AUSENTE_CORREGIBLE,
    /** Campo en cero y con fecha legible: se corrige. */
    CERO_CORREGIBLE,
    /** Tiene texto de fecha pero ilegible: requiere revisión manual, no se inventa. */
    ILEGIBLE,
    /** Sin campo ni texto: nada que corregir. */
    SIN_FECHA
}

/**
 * Clasifica un documento para el backfill sin escribir nada.
 * Puro y testeable: el repositorio inventaría por __name__ y clasifica aquí.
 */
fun clasificarFechaDoc(
    tieneCampo: Boolean,
    ms: Long,
    textoFecha: String,
    zona: TimeZone
): EstadoFechaDoc {
    if (tieneCampo && ms != 0L) return EstadoFechaDoc.OK
    if (textoFecha.isBlank()) return EstadoFechaDoc.SIN_FECHA
    val parsed = parsearFechaPedido(textoFecha, zona)
    if (parsed <= 0L) return EstadoFechaDoc.ILEGIBLE
    return if (tieneCampo) EstadoFechaDoc.CERO_CORREGIBLE else EstadoFechaDoc.AUSENTE_CORREGIBLE
}

/**
 * Estado financiero de una orden de compra para la sección de totales del detalle y tarjetas.
 *
 * R5.1: Única puerta canónica de cálculo financiero de la orden para la UI.
 * R3: Verdad visible y honesta: tres filas exactas, sin dobles totales confusos.
 * R18: Sin estados imposibles en pantalla.
 * Regla de negocio: Sin comprobante formal (S/C), no nace deuda en caja/cuentas por pagar.
 */
data class TotalesDetalleOrden(
    val papelComprobante: Double,
    val recibidoFisico: Double,
    val pagadoAbonado: Double,
    val esSinComprobanteActual: Boolean,
    val tieneDeuda: Boolean,
    val deudaPendiente: Double
) {
    val recibidoAcumulado: Double get() = recibidoFisico
}

data class EstadoVisualDetalleOrden(
    val etiquetaBadge: String,
    val textoExplicativo: String,
    val tieneDeuda: Boolean
)

/**
 * Determina si la orden tiene mercadería recibida físicamente sin comprobante fiscal pendiente.
 */
fun esSinComprobanteActualPedido(pedido: PedidoCompra): Boolean {
    if (pedido.estado.equals("CANCELADO", ignoreCase = true) || pedido.estado.equals("ANULADO", ignoreCase = true)) {
        return false
    }
    return pedido.tieneRecepcionSinFactura || pedido.recepcionesFisicas.any { r ->
        r.comprobanteAnulado ||
            (r.facturaId.trim().isBlank() && (r.numeroFactura.isBlank() || RecepcionMercaderiaEstado.esSinComprobante(r.numeroFactura)))
    }
}

/**
 * Obtiene el conjunto de números de comprobante anulados dentro de la orden.
 */
private fun facturasAnuladasEnPedido(pedido: PedidoCompra): Set<String> =
    pedido.recepciones
        .filter { it.esAnulacion && it.numeroFactura.isNotBlank() }
        .map { it.numeroFactura.trim().uppercase() }
        .toSet()

/**
 * Papel del comprobante: el monto formal que figura en el documento físico del proveedor.
 * 0.00 si fue cancelado, si fue anulado, si una nota de crédito absorbió el 100%, o si la mercadería entró S/C sin documento anexado aún.
 */
fun calcularPapelComprobante(pedido: PedidoCompra): Double {
    if (pedido.estado.equals("CANCELADO", ignoreCase = true)) return 0.0
    if (pedido.montoFacturadoReal > 0.0) return CalculoFinancieroFactura.redondear2(pedido.montoFacturadoReal)
    if (pedido.bitacora.any { it.detalle.contains("Nota de crédito", ignoreCase = true) }) return 0.0
    val anuladas = facturasAnuladasEnPedido(pedido)
    val recepcionesActivas = pedido.recepcionesFisicas
        .filter { !RecepcionMercaderiaEstado.esSinComprobante(it.numeroFactura) && it.numeroFactura.trim().uppercase() !in anuladas }
    var papelVistoPorFactura = mutableSetOf<String>()
    val sumaRecepciones = recepcionesActivas.sumOf { rec ->
        val numKey = rec.numeroFactura.trim().uppercase()
        if (rec.papelMonto > 0.0) {
            if (numKey.isNotBlank() && !papelVistoPorFactura.add(numKey)) 0.0 else rec.papelMonto
        } else {
            rec.montoFactura
        }
    }
    return CalculoFinancieroFactura.redondear2(sumaRecepciones)
}

/**
 * Recibido acumulado: costo real de la mercadería que efectivamente ingresó al estante.
 */
fun calcularRecibidoAcumulado(pedido: PedidoCompra): Double {
    if (pedido.estado.equals("CANCELADO", ignoreCase = true)) return 0.0
    val porItems = pedido.items.sumOf { it.costoDeLoRecibido }
    val resultado = if (porItems > 0.0) porItems else pedido.recepcionesFisicas.sumOf { r -> r.items.sumOf { it.costoTotalReal } }
    return CalculoFinancieroFactura.redondear2(resultado)
}

/**
 * Pagado / abonado: monto real cancelado al proveedor en la recepción o asentado en Cuentas por Pagar (R3, R14).
 * Suma únicamente el dinero real pagado ([RecepcionEntrega.montoPagado]), sin asumir pagos ficticios por el solo texto "Contado".
 */
fun calcularPagadoAbonado(pedido: PedidoCompra): Double {
    if (pedido.estado.equals("CANCELADO", ignoreCase = true)) return 0.0
    val anuladas = facturasAnuladasEnPedido(pedido)
    val recepcionesActivas = pedido.recepcionesFisicas
        .filter { it.numeroFactura.trim().uppercase() !in anuladas }
    val total = recepcionesActivas.sumOf { rec ->
        rec.montoPagado.coerceAtLeast(0.0)
    }
    return CalculoFinancieroFactura.redondear2(total)
}

/**
 * Calcula los totales honestos del detalle de la orden.
 * Regla: No deudas sin factura (si es S/C, no hay deuda exigible registrada hasta anexar comprobante).
 */
fun calcularTotalesDetalleOrden(pedido: PedidoCompra): TotalesDetalleOrden {
    val sinComp = esSinComprobanteActualPedido(pedido)
    val papel = calcularPapelComprobante(pedido)
    val recibido = calcularRecibidoAcumulado(pedido)
    val pagado = calcularPagadoAbonado(pedido)
    // No deudas sin factura: sin papel formal, deuda = 0.0
    val deuda = if (sinComp || papel <= 0.0) 0.0 else CalculoFinancieroFactura.redondear2((papel - pagado).coerceAtLeast(0.0))
    return TotalesDetalleOrden(
        papelComprobante = papel,
        recibidoFisico = recibido,
        pagadoAbonado = pagado,
        esSinComprobanteActual = sinComp,
        tieneDeuda = deuda > 0.01,
        deudaPendiente = deuda
    )
}

/**
 * Fecha visible de una orden para la tarjeta y el detalle (R25: una sola frase
 * en ambos lados). Prioriza la recepción; si el campo principal está vacío,
 * usa la última entrega física registrada. Solo dice "Sin fecha registrada"
 * cuando de verdad no hay ninguna fecha legible.
 */
fun fechaVisiblePedido(pedido: PedidoCompra): String {
    if (pedido.fechaRecepcion.isNotBlank()) return "Recibido ${pedido.fechaRecepcion}"
    if (pedido.fechaEmision.isNotBlank()) return "Emitido ${pedido.fechaEmision}"
    val ultimaEntrega = pedido.recepcionesFisicas.lastOrNull { it.fechaLegible.isNotBlank() }
    return ultimaEntrega?.let { "Recibido ${it.fechaLegible}" } ?: "Sin fecha registrada"
}

/**
 * Monto que la tarjeta del historial muestra y su concepto.
 *
 * R25: la tarjeta no calcula dinero por su cuenta; usa exactamente las cifras
 * de [calcularTotalesDetalleOrden], las mismas del detalle. Así una orden
 * recibida con comprobante muestra el papel en ambos lados, y una S/C muestra
 * lo recibido, nunca un estimado viejo.
 *
 * @property monto null cuando no hay cifra honesta que mostrar (cancelada o sin datos).
 * @property concepto Palabra corta que explica la cifra ("comprobante", "recibido").
 */
data class MontoListaHistorial(
    val monto: Double?,
    val concepto: String
)

/**
 * Resuelve el monto visible de una orden concluida con su concepto.
 * Cancelada = sin monto (no se compró). Con papel = papel. Sin papel pero con
 * mercadería recibida = recibido. Sin ambas cosas = sin monto.
 */
fun montoPrincipalHistorial(
    pedido: PedidoCompra,
    totales: TotalesDetalleOrden = calcularTotalesDetalleOrden(pedido)
): MontoListaHistorial {
    if (pedido.estado.equals("CANCELADO", ignoreCase = true)) {
        return MontoListaHistorial(monto = null, concepto = "No se compró")
    }
    if (totales.papelComprobante > 0.0) {
        return MontoListaHistorial(monto = totales.papelComprobante, concepto = "comprobante")
    }
    if (totales.recibidoFisico > 0.0) {
        return MontoListaHistorial(monto = totales.recibidoFisico, concepto = "recibido")
    }
    return MontoListaHistorial(monto = null, concepto = "Sin monto")
}

/**
 * Clasifica los estados visuales para tarjeta y detalle respetando mensajes honestos y colores:
 * - RECIBIDO sin saldo = "Conforme, orden cerrada" (Verde)
 * - RECIBIDO con deuda = "Conforme, orden cerrada (saldo pendiente)" (Amarillo)
 * - COMPLETADA_AJUSTE = "Cerrada con ajuste, faltantes descontados" (Verde / Amarillo si con deuda)
 * - CANCELADO = "Cancelada, sin cargo" (Rojo)
 */
fun clasificarEstadoVisualDetalle(
    pedido: PedidoCompra,
    totales: TotalesDetalleOrden = calcularTotalesDetalleOrden(pedido)
): EstadoVisualDetalleOrden {
    return when (pedido.estado) {
        "RECIBIDO" -> {
            if (totales.tieneDeuda) {
                EstadoVisualDetalleOrden(
                    etiquetaBadge = "CON DEUDA",
                    textoExplicativo = "Conforme, orden cerrada (saldo pendiente)",
                    tieneDeuda = true
                )
            } else {
                EstadoVisualDetalleOrden(
                    etiquetaBadge = "CONFORME",
                    textoExplicativo = "Conforme, orden cerrada",
                    tieneDeuda = false
                )
            }
        }
        "COMPLETADA_AJUSTE" -> {
            if (totales.tieneDeuda) {
                EstadoVisualDetalleOrden(
                    etiquetaBadge = "AJUSTE CON DEUDA",
                    textoExplicativo = "Cerrada con ajuste, faltantes descontados (saldo pendiente)",
                    tieneDeuda = true
                )
            } else {
                EstadoVisualDetalleOrden(
                    etiquetaBadge = "CERRADA CON AJUSTE",
                    textoExplicativo = "Cerrada con ajuste, faltantes descontados",
                    tieneDeuda = false
                )
            }
        }
        "CANCELADO" -> {
            EstadoVisualDetalleOrden(
                etiquetaBadge = "CANCELADA",
                textoExplicativo = "Cancelada, sin cargo",
                tieneDeuda = false
            )
        }
        "ENTREGA_PARCIAL" -> {
            EstadoVisualDetalleOrden(
                etiquetaBadge = "ENTREGA PARCIAL",
                textoExplicativo = "Aún en camino · falta el resto",
                tieneDeuda = totales.tieneDeuda
            )
        }
        "ENVIADO" -> {
            EstadoVisualDetalleOrden(
                etiquetaBadge = "EN CAMINO",
                textoExplicativo = "En camino al local",
                tieneDeuda = false
            )
        }
        else -> {
            EstadoVisualDetalleOrden(
                etiquetaBadge = "REVISAR ESTADO",
                textoExplicativo = "ESTADO NO RECONOCIDO — REVISAR",
                tieneDeuda = false
            )
        }
    }
}

