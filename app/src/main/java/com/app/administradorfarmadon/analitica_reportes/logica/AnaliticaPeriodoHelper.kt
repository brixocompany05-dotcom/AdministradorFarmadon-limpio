package com.app.administradorfarmadon.analitica_reportes.logica

import com.app.administradorfarmadon.analitica_reportes.modelo.PeriodoAnalitica
import com.app.administradorfarmadon.analitica_reportes.modelo.SucursalInfo
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Helper especializado en cálculo de rangos temporales, fechas y etiquetas de períodos
 * para el motor de Analítica y Reportes de Farmadon (R4/R6).
 */
object AnaliticaPeriodoHelper {

    val TIMEZONE_LIMA: TimeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria()

    fun formatoDia(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TIMEZONE_LIMA }

    fun calcularInicioFinDia(date: Date): Pair<Long, Long> {
        val cal = Calendar.getInstance(TIMEZONE_LIMA).apply {
            time = date
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val ini = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val fin = cal.timeInMillis
        return ini to fin
    }

    fun generarDiasAtras(diasCount: Int): Triple<List<String>, Long, Long> {
        val ahora = HoraServidor.ahoraMs()
        val cal = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = ahora }
        val (_, fin) = calcularInicioFinDia(cal.time)

        val dias = mutableListOf<String>()
        val calIni = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = ahora }
        calIni.add(Calendar.DAY_OF_YEAR, -(diasCount - 1))
        val (ini, _) = calcularInicioFinDia(calIni.time)

        val cursor = calIni.clone() as Calendar
        while (!cursor.after(cal)) {
            dias.add(formatoDia().format(cursor.time))
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        return Triple(dias, ini, fin)
    }

    fun generarListaDiasEntre(inicio: Calendar, fin: Calendar): List<String> {
        val dias = mutableListOf<String>()
        val cursor = inicio.clone() as Calendar
        while (!cursor.after(fin)) {
            dias.add(formatoDia().format(cursor.time))
            cursor.add(Calendar.DAY_OF_YEAR, 1)
        }
        return dias
    }

    fun resolverRango(
        periodo: PeriodoAnalitica,
        customInicioMs: Long = 0L,
        customFinMs: Long = 0L,
        customAnio: Int = 0,
        customMes: Int = 0
    ): Triple<List<String>, Long, Long> {
        val ahora = HoraServidor.ahoraMs()
        val cal = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = ahora }

        return when (periodo) {
            PeriodoAnalitica.HOY -> {
                val hoyStr = formatoDia().format(cal.time)
                val (ini, fin) = calcularInicioFinDia(cal.time)
                Triple(listOf(hoyStr), ini, fin)
            }
            PeriodoAnalitica.AYER -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                val ayerStr = formatoDia().format(cal.time)
                val (ini, fin) = calcularInicioFinDia(cal.time)
                Triple(listOf(ayerStr), ini, fin)
            }
            PeriodoAnalitica.ULTIMOS_7_DIAS -> {
                generarDiasAtras(7)
            }
            PeriodoAnalitica.ULTIMOS_15_DIAS -> {
                generarDiasAtras(15)
            }
            PeriodoAnalitica.ULTIMOS_30_DIAS -> {
                generarDiasAtras(30)
            }
            PeriodoAnalitica.ESTE_MES -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val (ini, _) = calcularInicioFinDia(cal.time)
                val calFin = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = ahora }
                val (_, fin) = calcularInicioFinDia(calFin.time)
                val dias = generarListaDiasEntre(cal, calFin)
                Triple(dias, ini, fin)
            }
            PeriodoAnalitica.MES_ANTERIOR -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val (ini, _) = calcularInicioFinDia(cal.time)
                val maxDia = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val calFin = cal.clone() as Calendar
                calFin.set(Calendar.DAY_OF_MONTH, maxDia)
                val (_, fin) = calcularInicioFinDia(calFin.time)
                val dias = generarListaDiasEntre(cal, calFin)
                Triple(dias, ini, fin)
            }
            PeriodoAnalitica.MES -> {
                val anio = if (customAnio > 0) customAnio else cal.get(Calendar.YEAR)
                val mes = if (customMes in 1..12) customMes - 1 else cal.get(Calendar.MONTH)
                val calIni = Calendar.getInstance(TIMEZONE_LIMA).apply {
                    clear()
                    set(Calendar.YEAR, anio)
                    set(Calendar.MONTH, mes)
                    set(Calendar.DAY_OF_MONTH, 1)
                }
                val (ini, _) = calcularInicioFinDia(calIni.time)
                val maxDia = calIni.getActualMaximum(Calendar.DAY_OF_MONTH)
                val calFin = (calIni.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, maxDia)
                }
                val (_, fin) = calcularInicioFinDia(calFin.time)
                val dias = generarListaDiasEntre(calIni, calFin)
                Triple(dias, ini, fin)
            }
            PeriodoAnalitica.PERSONALIZADO -> {
                val ini = if (customInicioMs > 0) customInicioMs else ahora
                val fin = if (customFinMs > 0) customFinMs else ahora
                val calIni = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = ini }
                val calFin = Calendar.getInstance(TIMEZONE_LIMA).apply { timeInMillis = fin }
                val (iniMs, _) = calcularInicioFinDia(calIni.time)
                val (_, finMs) = calcularInicioFinDia(calFin.time)
                val dias = generarListaDiasEntre(calIni, calFin)
                Triple(dias, iniMs, finMs)
            }
        }
    }

    fun resolverEtiquetaPeriodo(
        periodo: PeriodoAnalitica,
        mesSeleccionado: Pair<Int, Int>?,
        customInicioMs: Long,
        customFinMs: Long
    ): String {
        return when (periodo) {
            PeriodoAnalitica.MES -> {
                if (mesSeleccionado != null) {
                    val nombres = listOf("Ene", "Feb", "Mar", "Abr", "May", "Jun", "Jul", "Ago", "Set", "Oct", "Nov", "Dic")
                    "Mes: ${nombres.getOrElse(mesSeleccionado.second - 1) { "${mesSeleccionado.second}" }} ${mesSeleccionado.first}"
                } else "Mes Específico"
            }
            PeriodoAnalitica.PERSONALIZADO -> {
                val ini = customInicioMs
                val fin = customFinMs
                if (ini > 0 && fin > 0) {
                    val sdf = SimpleDateFormat("dd/MM/yy", Locale.US).apply { timeZone = TIMEZONE_LIMA }
                    "${sdf.format(Date(ini))} - ${sdf.format(Date(fin))}"
                } else "Personalizado"
            }
            else -> periodo.label
        }
    }

    fun resolverEtiquetaSede(sedeSel: String, sucursales: List<SucursalInfo>): String {
        // Sin "TODAS": la etiqueta nombra la sede en vista o la actual.
        return sucursales.firstOrNull { it.id == sedeSel }?.nombre ?: "Sede Actual"
    }
}
