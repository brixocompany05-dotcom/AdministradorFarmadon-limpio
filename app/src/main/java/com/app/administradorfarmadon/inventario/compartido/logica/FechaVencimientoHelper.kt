package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.time.temporal.ChronoUnit

enum class EstadoVencimientoLote {
    VIGENTE,
    POR_VENCER,
    VENCIDO,
    FECHA_ILEGIBLE,
    SIN_FECHA
}

object FechaVencimientoHelper {

    fun clasificarLote(vencimiento: String, diasAlerta: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO): EstadoVencimientoLote {
        val v = vencimiento.trim()
        if (v.isBlank() || v == "—" || v == "—”") return EstadoVencimientoLote.SIN_FECHA
        val dias = diasHastaVencer(v) ?: return EstadoVencimientoLote.FECHA_ILEGIBLE
        return when {
            dias < 0 -> EstadoVencimientoLote.VENCIDO
            dias <= diasAlerta -> EstadoVencimientoLote.POR_VENCER
            else -> EstadoVencimientoLote.VIGENTE
        }
    }

    fun formatear(mes: Int, anio: Int): String = String.format("%02d/%d", mes.coerceIn(1, 12), anio)

    /**
     * Normaliza cualquier fecha escrita a «MM/AAAA» (la forma de la ficha).
     *
     * Algoritmo único para todo ingreso de lote y mercadería: recibe la
     * fecha en cualquier formato conocido y la convierte. Prueba en cascada
     * los formatos numéricos (día/mes y mes/día, años de 2 y 4 dígitos,
     * separadores «/», «-» y «.», órdenes AAAA-MM-DD y AAAA/MM/DD), los
     * meses con nombre en español e inglés, y el serial de fecha de Excel
     * (días desde 1899-12-30, entero o con fracción de hora). La validación
     * estricta desambigua sola: «03/15/2028» solo puede ser mes/día porque
     * el 15 no es mes; si ambos números sirven como mes, manda el día
     * primero (uso peruano). Una fecha imposible (31/02) no se convierte:
     * devuelve null para que el flujo lo marque en el campo, sin inventar.
     *
     * @return «MM/AAAA», o null si no se entiende como fecha válida.
     */
    fun normalizar(raw: String): String? {
        val limpio = raw.trim()
        if (limpio.isBlank()) return null
        fun mesAnio(mes: Int, anio: Int): String? =
            if (mes in 1..12 && anio in 2000..2100) formatear(mes, anio) else null
        // Sin la hora cuando viene pegada (2028-03-15T00:00:00 o «… 10:30»).
        val sinHora = when {
            limpio.contains('T') -> limpio.substringBefore('T').trim()
            else -> {
                val partes = limpio.split(' ')
                if (partes.size == 2 && Regex("""^\d{1,2}:\d{2}.*""").matches(partes[1])) {
                    partes[0]
                } else {
                    limpio
                }
            }
        }
        // Serial de fecha de Excel (con o sin fracción): primero, porque
        // «46827» también podría leerse como un año raro y no lo es.
        (sinHora.toDoubleOrNull()?.takeIf { it in 20_000.0..80_000.0 })?.let { serial ->
            val fecha = LocalDate.of(1899, 12, 30).plusDays(serial.toLong())
            mesAnio(fecha.monthValue, fecha.year)?.let { return it }
        }
        // Fechas completas numéricas: primero año adelante, luego día/mes
        // (Perú) y por último mes/día (EE. UU.); la estricta descarta la
        // lectura imposible en vez de adivinarla.
        val formatosFecha = listOf(
            "uuuu-M-d", "uuuu/M/d", "uuuu.M.d",
            "d/M/uuuu", "d-M-uuuu", "d.M.uuuu",
            "M/d/uuuu", "M-d-uuuu", "M.d.uuuu",
            "d/M/uu", "d-M-uu", "M/d/uu"
        )
        for (patron in formatosFecha) {
            val formato = DateTimeFormatter.ofPattern(patron)
                .withResolverStyle(ResolverStyle.STRICT)
            val fecha = runCatching { LocalDate.parse(sinHora, formato) }
                .getOrNull() ?: continue
            mesAnio(fecha.monthValue, fecha.year)?.let { return it }
        }
        // Solo mes y año, en cualquier orden o separador.
        val formatosMesAnio = listOf(
            "uuuu-M", "uuuu/M", "M/uuuu", "M-uuuu", "M.uuuu", "M/uu"
        )
        for (patron in formatosMesAnio) {
            val formato = DateTimeFormatter.ofPattern(patron)
                .withResolverStyle(ResolverStyle.STRICT)
            val mesAnioTxt = runCatching { YearMonth.parse(sinHora, formato) }
                .getOrNull() ?: continue
            mesAnio(mesAnioTxt.monthValue, mesAnioTxt.year)?.let { return it }
        }
        // Meses con nombre en español o inglés, completos o abreviados.
        val formatosNombre = listOf(
            "d 'de' MMMM 'de' uuuu", "MMMM 'de' uuuu",
            "d-MMMM-uuuu", "d MMMM uuuu", "MMMM uuuu",
            "d-MMM-uuuu", "d MMM uuuu", "MMM-uuuu", "MMM uuuu"
        )
        for (locale in listOf(java.util.Locale("es"), java.util.Locale.ENGLISH)) {
            for (patron in formatosNombre) {
                val formato = DateTimeFormatterBuilder()
                    .parseCaseInsensitive()
                    .appendPattern(patron)
                    .toFormatter(locale)
                    .withResolverStyle(ResolverStyle.STRICT)
                runCatching { LocalDate.parse(sinHora, formato) }
                    .getOrNull()?.let { fecha ->
                        mesAnio(fecha.monthValue, fecha.year)?.let { return it }
                    }
                runCatching { YearMonth.parse(sinHora, formato) }
                    .getOrNull()?.let { mesAnioTxt ->
                        mesAnio(mesAnioTxt.monthValue, mesAnioTxt.year)?.let { return it }
                    }
            }
        }
        return null
    }

    /**
     * Día de HOY según el reloj blindado del servidor, jamás el de la tablet.
     *
     * Dueño único de "qué día es hoy" para todo el vencimiento del inventario:
     * los días que faltan para vencer, la fecha en que se activa una alerta y
     * las validaciones de fecha deben salir del MISMO reloj, o una tablet
     * desajustada pinta un lote vigente como vencido (o al revés).
     *
     * @return Fecha de hoy del servidor en la zona horaria del negocio.
     */
    fun hoyServidor(): LocalDate =
        java.time.Instant.ofEpochMilli(HoraServidor.ahoraMs())
            .atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    fun diasHastaVencer(vencimiento: String): Int? {
        if (vencimiento.isBlank()) return null
        return try {
            // Hora blindada del servidor (nunca el reloj de la tablet)
            val hoy = hoyServidor()
            val v = vencimiento.trim()
            if (v.contains("-")) {
                val parts = v.split("-")
                val fechaVence = when (parts.size) {
                    3 -> {
                        if (parts[0].length == 4) {
                            LocalDate.of(parts[0].toInt(), parts[1].toInt(), parts[2].toInt())
                        } else {
                            val anio = if (parts[2].length == 2) 2000 + parts[2].toInt() else parts[2].toInt()
                            LocalDate.of(anio, parts[1].toInt(), parts[0].toInt())
                        }
                    }

                    2 -> {
                        if (parts[0].length == 4) {
                            YearMonth.of(parts[0].toInt(), parts[1].toInt()).atEndOfMonth()
                        } else {
                            val anio = if (parts[1].length == 2) 2000 + parts[1].toInt() else parts[1].toInt()
                            YearMonth.of(anio, parts[0].toInt()).atEndOfMonth()
                        }
                    }

                    else -> return null
                }
                ChronoUnit.DAYS.between(hoy, fechaVence).toInt()
            } else if (v.contains("/")) {
                val parts = v.split("/")
                val fechaVence = when (parts.size) {
                    3 -> {
                        val anio =
                            if (parts[2].length == 2) 2000 + parts[2].toInt() else parts[2].toInt()
                        LocalDate.of(anio, parts[1].toInt(), parts[0].toInt())
                    }

                    2 -> {
                        val mes = parts[0].toInt()
                        val anio =
                            if (parts[1].length == 2) 2000 + parts[1].toInt() else parts[1].toInt()
                        YearMonth.of(anio, mes).atEndOfMonth()
                    }

                    else -> return null
                }
                ChronoUnit.DAYS.between(hoy, fechaVence).toInt()
            } else null
        } catch (e: Exception) {
            android.util.Log.w("FechaVencimiento", "parse vencimiento falló", e)
            null
        }
    }

    fun llaveLote(numero: String): String {
        return numero.trim().uppercase().replace(".", "__DOT__").replace("#", "__HASH__")
            .replace("$", "__DOLLAR__").replace("[", "__LB__").replace("]", "__RB__")
            .replace("/", "__SLASH__").replace(" ", "__SPACE__")
    }

    fun llaveLoteLegada(numero: String): String {
        return numero.trim().uppercase().replace("/", "-").replace(" ", "_")
    }


    /**
     * Fuente única para resolver un lote por su número.
     * Busca en orden: llave actual → llave legada → scan por campo numero (ignora mayúsculas/espacios).
     * Retorna Pair(claveReal, dataMutable) o null si no existe. Robusto y sin repetición.
     */
    fun resolverLote(
        lotesMap: Map<*, *>, numero: String
    ): Pair<String, MutableMap<String, Any>>? {
        if (numero.isBlank()) return null
        val cleanKey = llaveLote(numero)
        val legacyKey = llaveLoteLegada(numero)

        val data0 = lotesMap[cleanKey] as? Map<*, *>
        if (data0 != null) {
            @Suppress("UNCHECKED_CAST") return Pair(
                cleanKey,
                (data0 as Map<String, Any>).toMutableMap()
            )
        }
        val data1 = lotesMap[legacyKey] as? Map<*, *>
        if (data1 != null) {
            @Suppress("UNCHECKED_CAST") return Pair(
                legacyKey,
                (data1 as Map<String, Any>).toMutableMap()
            )
        }
        val entry = lotesMap.entries.firstOrNull { e ->
            val m = e.value as? Map<*, *>
            val num = (m?.get("numero") as? String) ?: e.key.toString()
            num.trim().equals(numero.trim(), ignoreCase = true)
        }
        if (entry != null) {
            val k = entry.key.toString()
            val m = entry.value as? Map<*, *> ?: return null
            @Suppress("UNCHECKED_CAST") return Pair(k, (m as Map<String, Any>).toMutableMap())
        }
        return null
    }

    fun claveRealLote(lotesMap: Map<*, *>, numero: String, cleanKey: String): String {
        if (lotesMap.containsKey(cleanKey)) return cleanKey
        val legacy = llaveLoteLegada(numero)
        if (lotesMap.containsKey(legacy)) return legacy
        val found = lotesMap.entries.firstOrNull { e ->
            val m = e.value as? Map<*, *>
            val num = (m?.get("numero") as? String) ?: e.key.toString()
            num.trim().equals(numero.trim(), ignoreCase = true)
        }
        return found?.key?.toString() ?: cleanKey
    }

    fun vencimientoMasCercano(lotesMap: Map<*, *>): String {
        return lotesMap.values.mapNotNull { it as? Map<*, *> }.filter {
                val cDisp = (it["cantidad"] as? Number)?.toDouble() ?: 0.0
                val retirado = it["retiroLoteActivo"] == true
                cDisp > 0 && !retirado && (it["vencimiento"] as? String)?.isNotBlank() == true
            }.minByOrNull { diasHastaVencer(it["vencimiento"] as? String ?: "") ?: Int.MAX_VALUE }
            ?.get("vencimiento") as? String ?: ""
    }

    /**
     * Resumen canónico tras mutar lotes: (stockDisponible, stockTotal, vencimientoMásCercano).
     * Fuente única: lo usan bloqueo, devolución, canje, retiro y anulación — una sola regla,
     * imposible que dos caminos calculen distinto el mismo estante.
     */
    fun resumenStockYFefo(lotesMap: Map<*, *>): Triple<Double, Double, String> {
        val stockDisponible = lotesMap.values.sumOf {
            val d = it as? Map<*, *>
            if (d?.get("retiroLoteActivo") == true) 0.0
            else ((d?.get("cantidad") as? Number)?.toDouble() ?: 0.0).coerceAtLeast(0.0)
        }
        val stockTotal = lotesMap.values.sumOf {
            val d = it as? Map<*, *>
            val cDisp = (d?.get("cantidad") as? Number)?.toDouble() ?: 0.0
            val cBloq = (d?.get("cantidadBloqueada") as? Number)?.toDouble() ?: 0.0
            cDisp + cBloq
        }
        val vencMasCercano = lotesMap.values
            .mapNotNull { it as? Map<*, *> }
            .filter {
                val cDisp = (it["cantidad"] as? Number)?.toDouble() ?: 0.0
                val retirado = it["retiroLoteActivo"] == true
                cDisp > 0.0 && !retirado && (it["vencimiento"] as? String)?.isNotBlank() == true
            }
            .minByOrNull { diasHastaVencer(it["vencimiento"] as? String ?: "") ?: Int.MAX_VALUE }
            ?.get("vencimiento") as? String ?: ""
        return Triple(stockDisponible, stockTotal, vencMasCercano)
    }

    fun timestampDeVencimiento(vencimiento: String): Long {
        if (vencimiento.isBlank() || vencimiento == "—" || vencimiento == "—”") return 0L
        return try {
            val v = vencimiento.trim()
            val yearMonth = when {
                v.contains("-") -> {
                    val parts = v.split("-")
                    when (parts.size) {
                        2 -> if (parts[0].length == 4) java.time.YearMonth.of(
                            parts[0].toInt(), parts[1].toInt()
                        ) else java.time.YearMonth.of(parts[1].toInt(), parts[0].toInt())

                        else -> return 0L
                    }
                }

                v.contains("/") -> {
                    val parts = v.split("/")
                    when (parts.size) {
                        2 -> {
                            val mes = parts[0].toInt()
                            val anioRaw = parts[1]
                            val anio =
                                if (anioRaw.length == 2) 2000 + anioRaw.toInt() else anioRaw.toInt()
                            java.time.YearMonth.of(anio, mes)
                        }

                        else -> return 0L
                    }
                }

                else -> return 0L
            }
            yearMonth.atEndOfMonth().atTime(23, 59, 59).atZone(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
        } catch (e: Exception) {
            android.util.Log.w("FechaVencimiento", "timestamp vencimiento falló", e)
            0L
        }
    }

    /**
     * Valida de raíz una fecha para corrección de lote según reglas farmacéuticas SaaS:
     * 1. Formato válido y normalizable (MM/yyyy o AAAA-MM-DD).
     * 2. No se permiten fechas ya vencidas (debe ser mayor o igual al mes en curso con reloj del servidor).
     * 3. No se permiten fechas incoherentes (> 5 años en el futuro o años absurdos).
     * 4. No se permite la misma fecha que ya tiene actualmente el lote.
     *
     * @return Result.success con la fecha normalizada MM/yyyy o Result.failure con causa en lenguaje humano.
     */
    fun validarFechaVencimientoCorreccion(
        fechaNuevaRaw: String,
        fechaActualRaw: String,
        ahoraMs: Long = HoraServidor.ahoraMs()
    ): Result<String> {
        val vtoNorm = normalizar(fechaNuevaRaw.trim())
            ?: return Result.failure(IllegalArgumentException("Fecha no válida. Selecciona un mes y año válidos."))

        val parts = vtoNorm.split("/")
        if (parts.size != 2) {
            return Result.failure(IllegalArgumentException("Formato no reconocido. Se requiere mes y año (MM/AAAA)."))
        }

        val mesNueva = parts[0].toIntOrNull()
        val anioNueva = parts[1].toIntOrNull()
        if (mesNueva == null || anioNueva == null || mesNueva !in 1..12) {
            return Result.failure(IllegalArgumentException("El mes o año seleccionado es incoherente."))
        }

        val hoyYM = YearMonth.from(
            java.time.Instant.ofEpochMilli(ahoraMs).atZone(java.time.ZoneId.systemDefault())
        )
        val targetYM = YearMonth.of(anioNueva, mesNueva)

        if (targetYM.isBefore(hoyYM)) {
            return Result.failure(IllegalArgumentException("No se permite registrar una fecha ya vencida ($vtoNorm). Si el lote caducó físicamente, debe registrarse como baja por vencimiento o merma."))
        }

        val mesesFuturo = ChronoUnit.MONTHS.between(hoyYM, targetYM)
        if (mesesFuturo > 60) {
            return Result.failure(IllegalArgumentException("La fecha de vencimiento no puede ser mayor a 5 años en el futuro ($vtoNorm)."))
        }

        val vtoActualNorm = normalizar(fechaActualRaw.trim()) ?: fechaActualRaw.trim()
        if (vtoNorm.equals(vtoActualNorm, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("La fecha seleccionada ($vtoNorm) ya es la que tiene registrada el lote."))
        }

        return Result.success(vtoNorm)
    }
}

