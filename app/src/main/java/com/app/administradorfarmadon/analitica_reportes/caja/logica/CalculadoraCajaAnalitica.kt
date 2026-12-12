package com.app.administradorfarmadon.analitica_reportes.caja.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.CajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.ConciliacionCaja
import com.app.administradorfarmadon.analitica_reportes.modelo.DineroYCajaAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.MetricasVentas
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.logica.esEgresoContable
import com.app.administradorfarmadon.ventas.compartido.logica.esIngresoContable
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta

/**
 * Opción de filtro por cajero en la auditoría de turnos de caja.
 */
data class CajeroTurnoOpcion(
    val clave: String,
    val nombre: String,
    val cantidadTurnos: Int
)

/**
 * Desglose operativo completo de un turno derivado en memoria desde ventas,
 * devoluciones y movimientos manuales ya cargados (SSOT R25).
 */
data class DetalleOperativoTurnoAnalitica(
    val ventas: List<Venta> = emptyList(),
    val ventasValidas: List<Venta> = emptyList(),
    val devoluciones: List<DevolucionVenta> = emptyList(),
    val ingresos: List<MovimientoCaja> = emptyList(),
    val retiros: List<MovimientoCaja> = emptyList(),
    val ajustesCierre: List<MovimientoCaja> = emptyList()
) {
    val totalMovimientosGaveta: Int
        get() = ingresos.size + retiros.size + ajustesCierre.size

    val ventasAnuladasSinDevolucion: List<Venta>
        get() = ventas.filter { v ->
            v.estado == Venta.ESTADO_ANULADA &&
                devoluciones.none { d -> d.ventaId.isNotBlank() && d.ventaId == v.id }
        }

    val totalIncidenciasCount: Int
        get() = devoluciones.size + ventasAnuladasSinDevolucion.size
}

/**
 * Calculadora pura y determinista para el módulo de Caja, Dinero y Arqueo (R4, R8, R12).
 */
object CalculadoraCajaAnalitica {

    fun calcularCaja(
        estadoCaja: EstadoCaja,
        movimientos: List<MovimientoCaja>,
        metricasVentas: MetricasVentas
    ): CajaAnalytics {
        val cobrosNetos = metricasVentas.ventasPorMetodo
        val ventasEfecPos = cobrosNetos["EFECTIVO"] ?: 0.0
        val difCuadre = AnaliticaCalculadora.redondear2(ventasEfecPos - estadoCaja.ventasEfectivo)

        return CajaAnalytics(
            estadoTurno = estadoCaja.estado,
            sesionId = estadoCaja.sesionId,
            abiertoPorNombre = estadoCaja.abiertoPorNombre,
            fondoInicial = estadoCaja.fondoInicial,
            ventasEfectivoNetas = estadoCaja.ventasEfectivo,
            ingresosManuales = estadoCaja.ingresos,
            retirosManuales = estadoCaja.retiros,
            efectivoEsperadoEnCajon = estadoCaja.efectivoEsperado,
            cobrosPorMetodo = cobrosNetos,
            diferenciaCuadre = difCuadre,
            hayDescuadre = kotlin.math.abs(difCuadre) > 0.01
        )
    }

    fun calcularDineroYCaja(
        sesiones: List<CajaSesion>,
        movimientos: List<MovimientoCaja>,
        estadoCajaActual: EstadoCaja,
        metricasVentas: MetricasVentas,
        esPeriodoHoy: Boolean
    ): DineroYCajaAnalytics {
        val sesionesValidas = sesiones.filter { it.id != "actual" }
        val sesionesCerradas = sesionesValidas.filter { it.estado == CajaSesion.ESTADO_CERRADA }

        // Aperturas: suma de fondos iniciales de sesiones cerradas (+ turno vivo si hoy está abierto)
        var aperturas = sesionesCerradas.sumOf { it.fondoInicial }
        if (esPeriodoHoy && estadoCajaActual.estado == CajaSesion.ESTADO_ABIERTA) {
            aperturas += estadoCajaActual.fondoInicial
        }

        // Cobros: total de ventas netas por todos los métodos en el período
        val cobros = metricasVentas.ventasNetas

        // Otros ingresos: ingresos manuales a caja (desde movimientos o sesiones).
        val ingresosMovs = movimientos.filter { it.esIngresoContable() }.sumOf { kotlin.math.abs(it.monto) }
        val ingresosCerradas = sesionesCerradas.sumOf { it.ingresos }
        val ingresosAbierta = if (esPeriodoHoy && estadoCajaActual.estado == CajaSesion.ESTADO_ABIERTA) estadoCajaActual.ingresos else 0.0
        val otrosIngresos = if (ingresosMovs > 0.0) AnaliticaCalculadora.redondear2(ingresosMovs) else AnaliticaCalculadora.redondear2(ingresosCerradas + ingresosAbierta)

        // Egresos: retiros manuales / gastos en efectivo de caja (+ ajustes que restan).
        val retirosMovs = movimientos.filter { it.esEgresoContable() }.sumOf { kotlin.math.abs(it.monto) }
        val retirosCerradas = sesionesCerradas.sumOf { it.retiros }
        val retirosAbierta = if (esPeriodoHoy && estadoCajaActual.estado == CajaSesion.ESTADO_ABIERTA) estadoCajaActual.retiros else 0.0
        val egresos = if (retirosMovs > 0.0) AnaliticaCalculadora.redondear2(retirosMovs) else AnaliticaCalculadora.redondear2(retirosCerradas + retirosAbierta)

        // Flujo neto: (Cobros + Otros Ingresos) - Egresos
        val flujoNeto = AnaliticaCalculadora.redondear2((cobros + otrosIngresos) - egresos)

        // Control físico de caja:
        var esperado = sesionesCerradas.sumOf { it.efectivoEsperado }
        val contado = sesionesCerradas.sumOf { it.efectivoContado }
        if (esPeriodoHoy && estadoCajaActual.estado == CajaSesion.ESTADO_ABIERTA) {
            esperado += estadoCajaActual.efectivoEsperado
        }

        val diferenciaTotal = AnaliticaCalculadora.redondear2(sesionesCerradas.sumOf { it.diferenciaEfectivo })

        val cantFaltantes = sesionesCerradas.count { it.diferenciaEfectivo < -0.01 }
        val cantSobrantes = sesionesCerradas.count { it.diferenciaEfectivo > 0.01 }

        val esAnteriorAbierta = estadoCajaActual.esDeJornadaAnterior(HoraServidor.ahoraMs())

        return DineroYCajaAnalytics(
            aperturasTotal = AnaliticaCalculadora.redondear2(aperturas),
            cobrosTotales = AnaliticaCalculadora.redondear2(cobros),
            otrosIngresos = AnaliticaCalculadora.redondear2(otrosIngresos),
            egresosTotales = AnaliticaCalculadora.redondear2(egresos),
            flujoNetoDinero = flujoNeto,
            cajaEsperadaTotal = AnaliticaCalculadora.redondear2(esperado),
            cajaContadaTotal = AnaliticaCalculadora.redondear2(contado),
            diferenciaCajaTotal = diferenciaTotal,
            cantidadTurnosCerrados = sesionesCerradas.size,
            cantidadCajasConFaltante = cantFaltantes,
            cantidadCajasConSobrante = cantSobrantes,
            turnosPendientesDeCierre = if (esAnteriorAbierta) 1 else 0,
            fechaCajaPendiente = if (esAnteriorAbierta) estadoCajaActual.fechaAperturaLegible() else ""
        )
    }

    fun construirConciliacionCaja(
        metricas: MetricasVentas,
        movimientos: Collection<MovimientoCaja>,
        ventasSegunPuntero: Map<String, Double> = emptyMap()
    ): ConciliacionCaja {
        val cobrosCaja = mutableMapOf<String, Double>()
        for (m in movimientos) {
            if (m.tipo != MovimientoCaja.TIPO_VENTA && m.tipo != MovimientoCaja.TIPO_DEVOLUCION && m.tipo != MovimientoCaja.TIPO_ANULACION) continue
            val clave = m.metodoTipo.trim().ifBlank { "SIN_ESPECIFICAR" }
            cobrosCaja[clave] = AnaliticaCalculadora.redondear2((cobrosCaja[clave] ?: 0.0) + m.monto)
        }
        val pos = metricas.ventasPorMetodo.mapValues { AnaliticaCalculadora.redondear2(it.value) }
        val todasClaves = (pos.keys + cobrosCaja.keys).distinct()
        val difs = mutableMapOf<String, Double>()
        for (k in todasClaves) {
            difs[k] = AnaliticaCalculadora.redondear2((pos[k] ?: 0.0) - (cobrosCaja[k] ?: 0.0))
        }
        val difTotal = AnaliticaCalculadora.redondear2(difs.values.sum())
        val hayDif = difs.values.any { kotlin.math.abs(it) > 0.01 }
        val haySinMetodo = todasClaves.any { it == "SIN_ESPECIFICAR" || it == "SIN_METODO" || it.isBlank() } &&
            todasClaves.filter { it == "SIN_ESPECIFICAR" || it == "SIN_METODO" || it.isBlank() }.sumOf { kotlin.math.abs(pos[it] ?: 0.0) + kotlin.math.abs(cobrosCaja[it] ?: 0.0) } > 0.01
        return ConciliacionCaja(
            hayDiferencia = hayDif,
            diferenciaTotal = difTotal,
            hayMovimientosSinMetodo = haySinMetodo,
            sumCajaMovimientos = cobrosCaja.mapValues { AnaliticaCalculadora.redondear2(it.value) },
            ventasSegunPOS = pos,
            ventasSegunPunteroCaja = ventasSegunPuntero.mapValues { AnaliticaCalculadora.redondear2(it.value) },
            diferenciasPorMetodo = difs
        )
    }

    fun sumarVentasPorMetodoSesiones(
        sesiones: Collection<CajaSesion>,
        estadoActual: EstadoCaja? = null,
        incluirAbiertaHoy: Boolean = false
    ): Map<String, Double> {
        val acc = mutableMapOf<String, Double>()
        for (s in sesiones) {
            if (s.id == "actual") continue
            for ((k, v) in s.ventasPorMetodo) {
                acc[k] = AnaliticaCalculadora.redondear2((acc[k] ?: 0.0) + v)
            }
        }
        if (incluirAbiertaHoy && estadoActual != null && estadoActual.estado == CajaSesion.ESTADO_ABIERTA) {
            for ((k, v) in estadoActual.ventasPorMetodo) {
                acc[k] = AnaliticaCalculadora.redondear2((acc[k] ?: 0.0) + v)
            }
        }
        return acc
    }

    fun combinarEstadosCaja(estados: Collection<EstadoCaja>): EstadoCaja {
        val abiertas = estados.filter { it.estado == CajaSesion.ESTADO_ABIERTA && it.aperturaMs > 0L }
        if (abiertas.isEmpty()) return EstadoCaja()

        val metodos = mutableMapOf<String, Double>()
        for (e in abiertas) {
            for ((k, v) in e.ventasPorMetodo) {
                metodos[k] = AnaliticaCalculadora.redondear2((metodos[k] ?: 0.0) + v)
            }
        }
        val nombres = abiertas.map { it.abiertoPorNombre.trim() }.filter { it.isNotBlank() }.distinct()

        return EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = abiertas.firstOrNull { it.sesionId.isNotBlank() }?.sesionId ?: "",
            fondoInicial = AnaliticaCalculadora.redondear2(abiertas.sumOf { it.fondoInicial }),
            aperturaMs = abiertas.minOf { it.aperturaMs },
            abiertoPorNombre = when (nombres.size) {
                1 -> nombres.first()
                else -> if (nombres.isEmpty()) "" else "${nombres.size} cajeros con turno abierto"
            },
            ventasPorMetodo = metodos,
            ingresos = AnaliticaCalculadora.redondear2(abiertas.sumOf { it.ingresos }),
            retiros = AnaliticaCalculadora.redondear2(abiertas.sumOf { it.retiros }),
            devolucionesEfectivo = AnaliticaCalculadora.redondear2(abiertas.sumOf { it.devolucionesEfectivo }),
            cantidadVentas = abiertas.sumOf { it.cantidadVentas },
            cantidadDevoluciones = abiertas.sumOf { it.cantidadDevoluciones }
        )
    }

    fun claveCajeroTurno(sesion: CajaSesion): String =
        sesion.abiertoPorId.trim().ifBlank { sesion.abiertoPorNombre.trim() }

    fun extraerCajerosTurnos(sesiones: List<CajaSesion>): List<CajeroTurnoOpcion> =
        sesiones
            .mapNotNull { sesion ->
                val clave = claveCajeroTurno(sesion)
                val nombre = sesion.abiertoPorNombre.trim().ifBlank { "Cajero" }
                if (clave.isBlank()) null else clave to nombre
            }
            .groupBy { it.first }
            .map { (clave, grupo) ->
                CajeroTurnoOpcion(
                    clave = clave,
                    nombre = grupo.first().second,
                    cantidadTurnos = grupo.size
                )
            }
            .sortedBy { it.nombre.lowercase() }

    fun filtrarTurnosCaja(
        sesiones: List<CajaSesion>,
        filtroEstado: String,
        cajeroClave: String?
    ): List<CajaSesion> {
        val claveNormalizada = cajeroClave?.trim()?.takeIf { it.isNotBlank() }
        val porCajero = if (claveNormalizada == null) {
            sesiones
        } else {
            sesiones.filter { claveCajeroTurno(it) == claveNormalizada }
        }
        return when (filtroEstado) {
            "ABIERTOS" -> porCajero.filter { it.estado == CajaSesion.ESTADO_ABIERTA }
            "CERRADOS" -> porCajero.filter { it.estado != CajaSesion.ESTADO_ABIERTA }
            else -> porCajero
        }
    }

    fun perteneceATurno(
        registroSesionId: String,
        fechaRegistroMs: Long,
        sesion: CajaSesion
    ): Boolean {
        val regId = registroSesionId.trim()
        val sesionId = sesion.id.trim()
        if (regId.isNotBlank() && sesionId.isNotBlank()) {
            return regId == sesionId
        }
        if (sesion.aperturaMs <= 0L) return false
        val finMs = if (sesion.cierreMs > 0L) sesion.cierreMs else Long.MAX_VALUE
        return fechaRegistroMs in sesion.aperturaMs..finMs
    }

    fun extraerDetalleOperativoTurno(
        sesion: CajaSesion,
        ventas: List<Venta>,
        devoluciones: List<DevolucionVenta>,
        movimientos: List<MovimientoCaja>
    ): DetalleOperativoTurnoAnalitica {
        val ventasTurno = ventas
            .filter { perteneceATurno(it.cajaSesionId, it.fechaHoraMs, sesion) }
            .sortedByDescending { it.fechaHoraMs }

        val ventasValidas = ventasTurno.filter {
            it.estado != Venta.ESTADO_ANULADA && it.estado != Venta.ESTADO_DEVOLUCION_TOTAL
        }

        val devolucionesTurno = devoluciones
            .filter { perteneceATurno(it.cajaSesionId, it.fechaMs, sesion) }
            .sortedByDescending { it.fechaMs }

        val movsTurno = movimientos
            .filter { perteneceATurno(it.cajaSesionId, it.fechaMs, sesion) }
            .sortedByDescending { it.fechaMs }

        return DetalleOperativoTurnoAnalitica(
            ventas = ventasTurno,
            ventasValidas = ventasValidas,
            devoluciones = devolucionesTurno,
            ingresos = movsTurno.filter { it.tipo == MovimientoCaja.TIPO_INGRESO },
            retiros = movsTurno.filter { it.tipo == MovimientoCaja.TIPO_RETIRO },
            ajustesCierre = movsTurno.filter { it.tipo == MovimientoCaja.TIPO_AJUSTE_CIERRE }
        )
    }
}
