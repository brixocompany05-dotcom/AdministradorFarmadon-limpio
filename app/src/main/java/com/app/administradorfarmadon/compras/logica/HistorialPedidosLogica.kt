package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.PedidoCompra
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
 * NO la bitácora: una anulación de hoy no debe meter un pedido de hace 8 meses en "Hoy".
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
 * Para FILTRAR por "Hoy/Mes" se usa [fechasParaFiltroPedido], no esta.
 */
fun fechaReferenciaPedido(pedido: PedidoCompra, zona: TimeZone): Long {
    val filtro = fechasParaFiltroPedido(pedido, zona)
    val bitacora = pedido.bitacora.map { it.fechaMs }.filter { it > 0L }
    return (filtro + bitacora).maxOrNull() ?: 0L
}

/** ¿La orden coincide con el filtro de estado del historial? */
fun coincideEstadoHistorial(estadoPedido: String, filtro: String): Boolean = when (filtro) {
    "PARCIALES" -> estadoPedido == "ENTREGA_PARCIAL"
    "RECIBIDOS" -> estadoPedido == "RECIBIDO"
    "CON_AJUSTE" -> estadoPedido == "COMPLETADA_AJUSTE"
    "CANCELADOS" -> estadoPedido == "CANCELADO"
    else -> true
}

/**
 * ¿La orden entra en la ventana de fecha pedida?
 * [timestamps] son los de emisión/recepción (sin bitácora).
 */
fun coincideFechaHistorial(
    timestamps: List<Long>,
    filtro: String,
    hoyInicioMs: Long,
    hoyFinMs: Long,
    semanaInicioMs: Long,
    anioActual: Int,
    mesActual: Int,
    anioSel: Int?,
    mesSel: Int?,
    zona: TimeZone
): Boolean {
    return when (filtro) {
        "HOY" -> timestamps.any { it in hoyInicioMs..hoyFinMs }
        "SEMANA" -> timestamps.any { it in semanaInicioMs..hoyFinMs }
        "MES" -> timestamps.any { ts ->
            val c = Calendar.getInstance(zona).apply { timeInMillis = ts }
            c.get(Calendar.YEAR) == anioActual && c.get(Calendar.MONTH) == mesActual
        }
        "MES_PUNTUAL" -> {
            if (mesSel == null || anioSel == null) true
            else timestamps.any { ts ->
                val c = Calendar.getInstance(zona).apply { timeInMillis = ts }
                c.get(Calendar.YEAR) == anioSel && c.get(Calendar.MONTH) == mesSel
            }
        }
        else -> true
    }
}

/** ¿La orden coincide con el texto buscado (orden, proveedor, producto)? */
fun coincideBusquedaHistorial(pedido: PedidoCompra, q: String): Boolean {
    if (q.isBlank()) return true
    val t = q.trim()
    return pedido.numeroOrden.contains(t, ignoreCase = true) ||
        pedido.proveedorNombre.contains(t, ignoreCase = true) ||
        pedido.items.any { it.productoNombre.contains(t, ignoreCase = true) }
}

/**
 * Conteo por filtro de estado sobre un conjunto YA filtrado por fecha y búsqueda,
 * para que los badges cuadren con lo que la pantalla lista.
 */
fun conteosEstadoHistorial(pedidos: List<PedidoCompra>): Map<String, Int> = mapOf(
    "TODOS" to pedidos.size,
    "PARCIALES" to pedidos.count { it.estado == "ENTREGA_PARCIAL" },
    "RECIBIDOS" to pedidos.count { it.estado == "RECIBIDO" },
    "CON_AJUSTE" to pedidos.count { it.estado == "COMPLETADA_AJUSTE" },
    "CANCELADOS" to pedidos.count { it.estado == "CANCELADO" }
)
