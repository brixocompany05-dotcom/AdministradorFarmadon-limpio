package com.app.administradorfarmadon.analitica_reportes.logica

import com.app.administradorfarmadon.analitica_reportes.datos.AnaliticaRepository
import com.app.administradorfarmadon.analitica_reportes.modelo.*
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.roundToInt

/**
 * Motor de consolidación y procesamiento de datos para Analítica y Reportes (R1, R3, R8, R12).
 *
 * Responsabilidad exclusiva: Ensamblar los datos de Firestore desde [AnaliticaRepository],
 * ejecutar las calculadoras por subdominio y construir el [AnaliticaUiState.Exito] inmutable.
 */
object AnaliticaConsolidador {

    suspend fun procesarSedeUnica(
        repository: AnaliticaRepository,
        farmaciaId: String,
        sucursalId: String,
        ventas: List<Venta>,
        devoluciones: List<DevolucionVenta>,
        estadoCaja: EstadoCaja,
        inicioMs: Long,
        finMs: Long,
        periodoActivo: PeriodoAnalitica,
        periodoEtiqueta: String,
        sucursalesDisponibles: List<SucursalInfo>,
        // Ventas ya leídas para velocidad de rotación: si vienen, no se releen.
        ventas30d: List<Venta>? = null
    ): AnaliticaUiState.Exito {
        return coroutineScope {
        val fuentesOK = mutableSetOf(FuenteDatos.VENTAS)
        val fuentesFallidas = mutableMapOf<FuenteDatos, String>()

        // 1-3. Cálculos puros inmediatos (sin red).
        val metricas = AnaliticaCalculadora.calcular(ventas, devoluciones)
        val rentabilidad = AnaliticaCalculadora.calcularRentabilidad(ventas, devoluciones)
        val clientes = AnaliticaCalculadora.calcularClientes(ventas, devoluciones)

        // 4-9. Lecturas independientes EN PARALELO (misma verdad, tiempo del más
        // lento). Cada una falla por su cuenta como antes (fuentesFallidas).
        val cantidadDiasPeriodo = ((finMs - inicioMs) / (24 * 3600 * 1000.0)).roundToInt()
        val necesitaLeer30d = ventas30d == null && cantidadDiasPeriodo < 30
        val ventas30dDef = async {
            when {
                ventas30d != null -> Result.success(ventas30d)
                !necesitaLeer30d -> Result.success(ventas)
                else -> runCatching {
                    val (dias30d, _, _) = AnaliticaPeriodoHelper.generarDiasAtras(30)
                    repository.obtenerVentasPeriodo(farmaciaId, sucursalId, dias30d)
                }
            }
        }
        val inventarioDef = async { runCatching { repository.obtenerInventarioSede(farmaciaId, sucursalId) } }
        val comprasDef = async { runCatching { repository.obtenerComprasPeriodo(farmaciaId, sucursalId, inicioMs, finMs) } }
        val metodosDef = async { runCatching { repository.obtenerMetodosPagoConfigurados(farmaciaId, sucursalId) } }
        val sesionesDef = async { runCatching { repository.obtenerSesionesCajaPeriodo(farmaciaId, sucursalId, inicioMs, finMs) } }
        val movsDef = async { runCatching { repository.obtenerMovimientosCajaPeriodo(farmaciaId, sucursalId, inicioMs, finMs) } }
        val estadoPuntualDef = async {
            if (periodoActivo == PeriodoAnalitica.HOY) Result.success(estadoCaja)
            else runCatching { repository.obtenerEstadoCajaPuntual(farmaciaId, sucursalId) }
        }
        val fiscalesDef = async { runCatching { repository.obtenerFacturacionDocumentos(farmaciaId, sucursalId, inicioMs, finMs) } }
        val fiadoDef = async { runCatching { repository.obtenerCuentasConDeuda(farmaciaId, sucursalId) } }

        // 4. Módulo Inventario (sede efectiva). Si falla CUALQUIERA de sus dos
        // lecturas, el módulo queda vacío declarado (igual que antes, sin medias verdades).
        val resV30 = ventas30dDef.await()
        val resInv = inventarioDef.await()
        val inventario = if (resV30.isSuccess && resInv.isSuccess) {
            fuentesOK.add(FuenteDatos.INVENTARIO)
            AnaliticaCalculadora.calcularInventario(
                resInv.getOrThrow(), ventas, resV30.getOrThrow(),
                HoraServidor.ahoraMs(), inicioMs, finMs
            )
        } else {
            val causa = resV30.exceptionOrNull() ?: resInv.exceptionOrNull()
            fuentesFallidas[FuenteDatos.INVENTARIO] = causa?.message ?: "No se pudo sincronizar inventario"
            InventarioAnalytics()
        }

        // 5. Módulo Compras (sede efectiva)
        val compras = comprasDef.await().fold(
            onSuccess = { facturasCompra ->
                fuentesOK.add(FuenteDatos.COMPRAS)
                AnaliticaCalculadora.calcularCompras(facturasCompra)
            },
            onFailure = { e ->
                fuentesFallidas[FuenteDatos.COMPRAS] = e.message ?: "No se pudo sincronizar facturas de proveedores"
                ComprasAnalytics()
            }
        )

        var cajaLegible = true

        val metodosConfig = metodosDef.await().getOrElse { e ->
            fuentesFallidas[FuenteDatos.CAJA] = e.message ?: "No se pudo sincronizar los métodos de pago"
            emptyList()
        }

        val sesionesPeriodo = sesionesDef.await().getOrElse { e ->
            cajaLegible = false
            fuentesFallidas[FuenteDatos.CAJA] = e.message ?: "No se pudo sincronizar los turnos de caja"
            emptyList()
        }

        val movsCajaPeriodo = movsDef.await().getOrElse { e ->
            cajaLegible = false
            fuentesFallidas[FuenteDatos.CAJA] = e.message ?: "No se pudo sincronizar los movimientos de caja"
            emptyList()
        }

        val estadoCajaPuntual = estadoPuntualDef.await().getOrElse { e ->
            fuentesFallidas[FuenteDatos.CAJA] = e.message ?: "No se pudo sincronizar el estado de caja"
            estadoCaja
        }

        if (cajaLegible && fuentesFallidas[FuenteDatos.CAJA] == null) fuentesOK.add(FuenteDatos.CAJA)

        val esPeriodoHoy = periodoActivo == PeriodoAnalitica.HOY

        val dineroYCaja = AnaliticaCalculadora.calcularDineroYCaja(
            sesiones = sesionesPeriodo,
            movimientos = movsCajaPeriodo,
            estadoCajaActual = estadoCajaPuntual,
            metricasVentas = metricas,
            esPeriodoHoy = esPeriodoHoy
        )

        val estadoResultado = AnaliticaCalculadora.calcularEstadoResultadoNegocio(
            metricas = metricas,
            gastosOperativos = dineroYCaja.egresosTotales,
            diferenciaCaja = dineroYCaja.diferenciaCajaTotal
        )

        val alertasVerdad = AnaliticaCalculadora.generarAlertasVerdad(
            dineroYCaja = dineroYCaja,
            rentabilidad = rentabilidad,
            sesiones = sesionesPeriodo,
            estadoCajaActual = estadoCajaPuntual
        )

        val hayActividadCaja = sesionesPeriodo.isNotEmpty() || movsCajaPeriodo.isNotEmpty() || (esPeriodoHoy && estadoCajaPuntual.estado == CajaSesion.ESTADO_ABIERTA)
        val esVacioBase = ventas.isEmpty() && devoluciones.isEmpty() && !hayActividadCaja

        var docsLegibles = true
        val docsFiscales = fiscalesDef.await().getOrElse { e ->
            docsLegibles = false
            fuentesFallidas[FuenteDatos.FACTURACION] = e.message ?: "No se pudo sincronizar la facturación electrónica"
            emptyList()
        }

        // Control de fiado: abonos del período (movimientos ya leídos) + deuda viva.
        // Si la lectura de cuentas falla, el saldo NO se disfraza de cero (R8).
        val cuentasFiado = fiadoDef.await()
        val saldoFiadoLegible = cuentasFiado.isSuccess
        if (saldoFiadoLegible) {
            fuentesOK.add(FuenteDatos.FIADO)
        } else {
            fuentesFallidas[FuenteDatos.FIADO] =
                cuentasFiado.exceptionOrNull()?.message ?: "No se pudo sincronizar el fiado"
        }
        val fiadoUi = AnaliticaCalculadora.calcularFiado(
            metricas = metricas,
            movimientosCajaPeriodo = movsCajaPeriodo,
            cuentasConDeuda = cuentasFiado.getOrDefault(emptyList()),
            ahoraMs = HoraServidor.ahoraMs(),
            saldoActualLegible = saldoFiadoLegible,
            abonosLegibles = cajaLegible
        )
        // Una deuda viva basta para que el tablero no se declare vacío.
        val esVacio = esVacioBase && !fiadoUi.hayDatosFiado

        val conciliacionFiscal = if (docsLegibles) {
            AnaliticaCalculadora.construirConciliacionFiscal(ventas, devoluciones, docsFiscales)
        } else ConciliacionFiscal()

        val punteroPeriodo = if (cajaLegible) {
            AnaliticaCalculadora.sumarVentasPorMetodoSesiones(sesionesPeriodo, estadoCajaPuntual, esPeriodoHoy)
        } else emptyMap()

        val conciliacionCaja = if (cajaLegible) {
            AnaliticaCalculadora.construirConciliacionCaja(metricas, movsCajaPeriodo, punteroPeriodo)
        } else ConciliacionCaja()

        val sedeNombreUnica = AnaliticaPeriodoHelper.resolverEtiquetaSede(sucursalId, sucursalesDisponibles)
        val sucursalesUi = AnaliticaCalculadora.calcularSucursales(
            mapOf(sucursalId to ventas),
            mapOf(sucursalId to devoluciones),
            mapOf(sucursalId to sedeNombreUnica)
        )
        val insightsUi = AnaliticaCalculadora.calcularInsights(inventario, rentabilidad, conciliacionFiscal, conciliacionCaja)

        val ventasLimpias = ventas
            .distinctBy { it.id.ifBlank { "${it.numeroCompleto}_${it.fechaHoraMs}" } }
            .sortedByDescending { it.fechaHoraMs }

        val sesionEnCurso = if (estadoCajaPuntual.estado == CajaSesion.ESTADO_ABIERTA && estadoCajaPuntual.aperturaMs > 0L) {
            CajaSesion.sintetizarTurnoEnCurso(estadoCajaPuntual)
        } else null

        val sesionesLimpias = sesionesPeriodo
            .filter { it.id != "actual" }
            .distinctBy { it.id.ifBlank { "${it.aperturaMs}_${it.abiertoPorId}" } }
            .map { s ->
                if (sesionEnCurso != null && s.id.isNotBlank() && s.id == sesionEnCurso.id) sesionEnCurso else s
            }
            .let { lista ->
                if (esPeriodoHoy && sesionEnCurso != null && lista.none { it.id == sesionEnCurso.id }) {
                    listOf(sesionEnCurso) + lista
                } else lista
            }
            .sortedByDescending { it.aperturaMs }

        AnaliticaUiState.Exito(
            metricas = metricas,
            estadoCaja = estadoCajaPuntual,
            rentabilidad = rentabilidad,
            inventario = inventario,
            compras = compras,
            clientes = clientes,
            listaVentas = ventasLimpias,
            listaDevoluciones = devoluciones,
            listaMovimientosCaja = movsCajaPeriodo,
            metodosConfigurados = metodosConfig,
            esVacio = esVacio,
            estaActualizando = false,
            leidoEnMs = HoraServidor.ahoraMs(),
            fuentesOK = fuentesOK,
            fuentesFallidas = fuentesFallidas,
            periodoEtiqueta = periodoEtiqueta,
            sedeEtiqueta = sedeNombreUnica,
            historialSesionesCaja = sesionesLimpias,
            estadoResultado = estadoResultado,
            dineroYCaja = dineroYCaja,
            fiado = fiadoUi,
            alertasVerdad = alertasVerdad,
            conciliacionFiscal = conciliacionFiscal,
            conciliacionCaja = conciliacionCaja,
            sucursales = sucursalesUi,
            insights = insightsUi
        )
        }
    }

}
