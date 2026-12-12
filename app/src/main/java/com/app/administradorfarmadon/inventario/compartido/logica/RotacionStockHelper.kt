package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Inteligencia de rotación de 30 días, persistida en la propia ficha (R25/F1).
 *
 * El detalle ya calculaba la autonomía del stock leyendo TODO el Kardex (30
 * días) cada vez. Eso no sirve para la tabla, que necesita el dato de cientos
 * de productos sin abrir sus fichas.
 *
 * Aquí vive la única forma de guardarlo y leerlo:
 * - La caja, al vender, suma el consumo físico del día en el mapa
 *   [CAMPO_CONSUMO_POR_DIA] de la ficha (`{"2026-10-25": 6.0}`), en la MISMA
 *   transacción que descuenta el stock.
 * - Al escribir, el mapa se poda a [DIAS_VENTANA_CONSUMO] días: nunca crece.
 * - La pantalla principal lee ese mapa y deriva velocidad, autonomía y cantidad
 *   sugerida con las funciones de aquí (una sola regla para todos).
 *
 * Solo cuenta VENTAS (demanda real), no entradas, mermas ni ajustes de conteo:
 * una corrección de inventario no es demanda.
 */
object RotacionStockHelper {

    /** Campo de la ficha que guarda el consumo físico por día. */
    const val CAMPO_CONSUMO_POR_DIA = "consumoPorDia"

    /** Días de historia con los que se mide la velocidad de salida. */
    const val DIAS_VENTANA_CONSUMO = 30

    /** Autonomía por debajo de la cual el producto entra en "Por reponer". */
    const val DIAS_AUTONOMIA_ALERTA = 7

    /**
     * Horizonte con el que se sugiere la compra: una semana de demanda.
     *
     * Es el mismo plazo con el que se avisa la autonomía, para que el aviso y
     * la sugerencia hablen del mismo trabajo ("lo que falta para la semana").
     */
    const val DIAS_COBERTURA_SUGERIDA = 7

    private const val DIA_MS = 86_400_000L
    private const val TOLERANCIA = 0.0001

    /**
     * Clave del día comercial (`yyyy-MM-dd`) de un instante.
     *
     * El día es el de la farmacia ([ZonaComercial]), no el de UTC: una venta de
     * las 21:00 cuenta en su día real de mostrador.
     *
     * @param ahoraMs Instante en milisegundos.
     * @return Fecha del día en formato ISO corto.
     */
    fun claveDia(ahoraMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
            .apply { timeZone = ZonaComercial.horaria() }
            .format(java.util.Date(ahoraMs))

    /**
     * Arranque del mes móvil que termina en [ahoraMs], en milisegundos.
     *
     * Es la única definición de la ventana de [DIAS_VENTANA_CONSUMO] días: la
     * usan el mapa de consumo de la ficha y la consulta del Kardex por fecha
     * (Analítica y Mermas), para que las dos miren el mismo mes y no dos
     * periodos parecidos.
     *
     * @param ahoraMs Instante de corte (reloj del servidor).
     * @return Milisegundos del inicio de la ventana.
     */
    fun inicioVentanaMs(ahoraMs: Long): Long = ahoraMs - DIAS_VENTANA_CONSUMO * DIA_MS

    /**
     * Consumo físico de la ventana vigente (últimos [DIAS_VENTANA_CONSUMO] días).
     *
     * Ignora claves viejas o con formato desconocido: nunca inventa consumo.
     * Función pura: la usan la tabla, las pruebas y cualquier lectura del mapa.
     *
     * @param mapaConsumo Mapa guardado en la ficha (puede ser null).
     * @param ahoraMs Instante de corte (reloj del servidor).
     * @return Unidades físicas consumidas en la ventana (0.0 si no hay datos).
     */
    fun sumarConsumoVentana(mapaConsumo: Map<*, *>?, ahoraMs: Long): Double =
        normalizarMapaConsumo(mapaConsumo, ahoraMs).values.sum().coerceAtLeast(0.0)

    /**
     * Deja solo las claves vigentes y los valores positivos del mapa.
     *
     * Es la única normalización del consumo: la usan la lectura de la tabla,
     * la suma de la venta, el descuento por devolución y la reparación del
     * barrido. Así no quedan tres formas distintas de interpretar el mapa.
     *
     * @param mapaConsumo Mapa guardado en la ficha.
     * @param ahoraMs Corte de la ventana.
     * @return Mapa normalizado, en orden de lectura.
     */
    fun normalizarMapaConsumo(mapaConsumo: Map<*, *>?, ahoraMs: Long): Map<String, Double> {
        if (mapaConsumo.isNullOrEmpty()) return emptyMap()
        val (inicio, hoy) = rangoVentana(ahoraMs)
        val nuevo = LinkedHashMap<String, Double>()
        mapaConsumo.forEach { (clave, valor) ->
            val llave = clave?.toString()?.trim().orEmpty()
            if (llave in inicio..hoy) {
                val cantidad = (valor as? Number)?.toDouble() ?: 0.0
                if (cantidad > 0.0) nuevo[llave] = cantidad
            }
        }
        return nuevo
    }

    /**
     * Suma una venta al consumo del día y poda lo que quedó fuera de la ventana.
     *
     * La usa la caja dentro de la transacción de la venta: recibe el mapa tal
     * como está en el servidor y devuelve el mapa nuevo listo para escribir.
     *
     * @param mapaConsumo Mapa vigente en la ficha (puede ser null).
     * @param ahoraMs Instante de la venta (reloj del servidor).
     * @param cantidadFisica Unidades físicas que salieron (envases).
     * @return Mapa podado y actualizado, o null si no hubo consumo que sumar.
     */
    fun registrarConsumo(
        mapaConsumo: Map<*, *>?,
        ahoraMs: Long,
        cantidadFisica: Double
    ): Map<String, Double>? {
        if (!cantidadFisica.isFinite() || cantidadFisica <= TOLERANCIA) return null
        val hoyKey = claveDia(ahoraMs)
        val nuevo = normalizarMapaConsumo(mapaConsumo, ahoraMs).toMutableMap()
        nuevo[hoyKey] = (nuevo[hoyKey] ?: 0.0) + cantidadFisica
        return nuevo
    }

    /**
     * Descuenta una devolución o anulación del consumo del día en que se vendió.
     *
     * La venta sumó su consumo físico al mapa. Si el cliente devuelve total o
     * parcialmente esa venta, el consumo neto debe bajar en la misma medida;
     * de lo contrario la tabla seguiría creyendo que hubo demanda que ya no
     * existe y sugeriría reponer de más.
     *
     * Solo ajusta si el día original todavía está dentro de la ventana vigente.
     * Una devolución de una venta vieja no cambia la demanda actual.
     *
     * @param mapaConsumo Mapa vigente en la ficha.
     * @param fechaVentaMs Momento original de la venta.
     * @param ahoraMs Instante actual (corte de la ventana).
     * @param cantidadFisica Unidades físicas devueltas o anuladas.
     * @return Mapa podado y ajustado, o null si no corresponde escribir.
     */
    fun descontarConsumo(
        mapaConsumo: Map<*, *>?,
        fechaVentaMs: Long,
        ahoraMs: Long,
        cantidadFisica: Double
    ): Map<String, Double>? {
        if (!cantidadFisica.isFinite() || cantidadFisica <= TOLERANCIA) return null
        if (fechaVentaMs <= 0L) return null

        val (inicio, hoy) = rangoVentana(ahoraMs)
        val claveVenta = claveDia(fechaVentaMs)
        if (claveVenta !in inicio..hoy) return null

        val nuevo = normalizarMapaConsumo(mapaConsumo, ahoraMs).toMutableMap()
        val actual = nuevo[claveVenta] ?: 0.0
        val restante = (actual - cantidadFisica).coerceAtLeast(0.0)
        if (restante <= TOLERANCIA) nuevo.remove(claveVenta) else nuevo[claveVenta] = restante
        return nuevo
    }

    /**
     * Velocidad real de salida en envases por día.
     *
     * @param consumoVentana Unidades físicas de la ventana (ver [sumarConsumoVentana]).
     * @return Envases por día (0.0 sin demanda).
     */
    fun velocidadDiaria(consumoVentana: Double): Double =
        if (consumoVentana.isFinite() && consumoVentana > TOLERANCIA) {
            consumoVentana / DIAS_VENTANA_CONSUMO
        } else {
            0.0
        }

    /**
     * Días que aguanta el stock al ritmo actual.
     *
     * @param stockFisico Existencia vendible (envases).
     * @param consumoVentana Unidades físicas de la ventana.
     * @return Días de autonomía, o null cuando no hay demanda medida.
     */
    fun diasAutonomia(stockFisico: Double, consumoVentana: Double): Int? {
        val velocidad = velocidadDiaria(consumoVentana)
        if (velocidad <= TOLERANCIA) return null
        return (stockFisico.coerceAtLeast(0.0) / velocidad).roundToInt().coerceAtLeast(0)
    }

    /**
     * Cuánto comprar para volver a tener [DIAS_COBERTURA_SUGERIDA] días de stock.
     *
     * @param stockFisico Existencia vendible (envases).
     * @param consumoVentana Unidades físicas de la ventana.
     * @return Envases a comprar, o null cuando no hay demanda o ya alcanza.
     */
    fun cantidadSugerida(stockFisico: Double, consumoVentana: Double): Int? {
        val velocidad = velocidadDiaria(consumoVentana)
        if (velocidad <= TOLERANCIA) return null
        val objetivo = velocidad * DIAS_COBERTURA_SUGERIDA
        val falta = objetivo - stockFisico.coerceAtLeast(0.0)
        if (falta <= TOLERANCIA) return null
        return ceil(falta).toInt().coerceAtLeast(1)
    }

    /**
     * Primera y última clave de la ventana vigente (formato ISO corto).
     *
     * Las claves ISO comparan igual que las fechas, así que la ventana se
     * resuelve con dos comparaciones de texto en vez de armar 30 fechas por
     * cada ficha leída (la tabla lee cientos de golpe).
     */
    private fun rangoVentana(ahoraMs: Long): Pair<String, String> =
        claveDia(ahoraMs - (DIAS_VENTANA_CONSUMO - 1) * DIA_MS) to claveDia(ahoraMs)
}
