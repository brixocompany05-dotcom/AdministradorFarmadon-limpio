package com.app.administradorfarmadon.ventas.ventasdia.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.logica.esTurnoVencido
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.ventasdia.listado.logica.FiltradorVentasDia

data class EventoGloboImpresion(
    val id: Long = System.nanoTime(),
    val exito: Boolean,
    val mensaje: String
)

/**
 * Estado UI de Ventas del Día (R8 Verdad Vigente).
 * Cuadre contable del día: neto = brutas de hoy − reembolsos de hoy.
 * Los reembolsos de hoy incluyen devoluciones de ventas de ayer cobradas hoy en caja,
 * por eso se observan las devoluciones del día y no solo lo devuelto dentro de cada venta.
 * Así coincide con Caja (puntero neto) y con Analítica HOY.
 */
data class VentasDiaUiState(
    val ventas: List<Venta> = emptyList(),
    val devolucionesDia: List<DevolucionVenta> = emptyList(),
    val estadoCaja: EstadoCaja = EstadoCaja(),
    val cargando: Boolean = true,
    val error: String? = null,
    val mensajeExito: String? = null,
    val filtroTexto: String = "",
    val filtroEstado: String = "TODOS", // "TODOS", "COMPLETADA", "DEVOLUCION_PARCIAL", "DEVOLUCION_TOTAL", "ANULADA"
    val filtroMetodo: String = "TODOS",
    val ventaSeleccionada: Venta? = null,
    val mostrarDialogoAnular: Boolean = false,
    val procesandoAnulacion: Boolean = false,
    val ventaAAnular: Venta? = null,
    /** Modo de la hoja: 0 = anular (devuelve stock y caja), 1 = corregir (reemite sin tocarlos). */
    val modoAnulacion: Int = 0,
    val motivoAnulacionPendiente: String = "",
    // Reimpresión Bluetooth anti doble-clic: id de la venta saliendo por papel.
    val imprimiendoVentaId: String? = null,
    val eventoGloboImpresion: EventoGloboImpresion? = null,
    // Cambio 1 a 1 por el mismo producto
    val disponibilidadCambioMismoProducto: Map<String, Int> = emptyMap(),
    val cargandoDisponibilidadCambio: Boolean = false,
    val procesandoCambioMismoProducto: Boolean = false,
    val errorCambioMismoProducto: String? = null,
    val loteSalidaCambioMismoProducto: String? = null,
    // Cambio por producto diferente
    val catalogoCambioDiferente: List<MoldeProductos> = emptyList(),
    val cargandoCatalogoCambioDiferente: Boolean = false,
    val permitirCambioMenorValorCambioDiferente: Boolean = true,
    val procesandoCambioDiferente: Boolean = false,
    val errorCambioDiferente: String? = null,
    val diferenciaExitoCambioDiferente: com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository.ResultadoCambioProductoDiferente? = null,
    // Devolución por dinero (Reembolso)
    val procesandoReembolso: Boolean = false,
    val errorReembolso: String? = null,
    val devolucionExitoReembolso: com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta? = null
) {
    /**
     * Determina si una venta pertenece a un turno de caja ya cerrado o distinto al activo.
     * En esos casos, no se puede anular directamente contra el saldo del turno actual;
     * debe procesarse vía Devolución (Nota de Crédito).
     */
    fun ventaPerteneceATurnoCerrado(v: Venta): Boolean {
        if (estadoCaja.esTurnoVencido) return true
        if (estadoCaja.estado != CajaSesion.ESTADO_ABIERTA || estadoCaja.sesionId.isBlank()) return true
        return v.cajaSesionId.isNotBlank() && v.cajaSesionId != estadoCaja.sesionId
    }

    // Brutas del día: suma de totales no anulados (con descuento ya aplicado).
    val totalVentasBrutas: Double
        get() = kotlin.math.round(
            ventas.filter { it.estado != Venta.ESTADO_ANULADA }.sumOf { it.total } * 100.0
        ) / 100.0

    // Reembolsos efectuados HOY (notas de crédito del día, aunque sean de ventas de ayer).
    val totalDevolucionesDia: Double
        get() = kotlin.math.round(devolucionesDia.sumOf { it.montoReembolso } * 100.0) / 100.0

    // Neto del día que cuadra con caja y con Analítica HOY (sin piso artificial para auditar días con más reembolsos que ventas).
    val totalVentasNeto: Double
        get() = kotlin.math.round((totalVentasBrutas - totalDevolucionesDia) * 100.0) / 100.0

    // 2. Nº Operaciones registradas válidas (no anuladas)
    val totalOperaciones: Int
        get() = ventas.count { it.estado != Venta.ESTADO_ANULADA }

    val totalOperacionesValidas: Int
        get() = ventas.count { it.estado != Venta.ESTADO_DEVOLUCION_TOTAL && it.estado != Venta.ESTADO_ANULADA }

    // 3. Ticket Promedio neto del día (si el neto es negativo o cero por reembolsos cruzados, muestra 0 para no confundir).
    val ticketPromedio: Double
        get() = if (totalOperacionesValidas > 0 && totalVentasNeto > 0.0) kotlin.math.round((totalVentasNeto / totalOperacionesValidas) * 100.0) / 100.0 else 0.0

    // 4. Descuentos sumados
    val totalDescuentos: Double
        get() = kotlin.math.round(ventas.filter { it.estado != Venta.ESTADO_ANULADA }.sumOf { it.descuento } * 100.0) / 100.0

    // 5. Devoluciones del día (reembolsos hoy). Coincide con Caja y Analítica.
    val totalDevoluciones: Double
        get() = totalDevolucionesDia

    // 6. Reembolsos emitidos hoy (notas de crédito del día).
    val totalConDevolucion: Int
        get() = devolucionesDia.size

    // Ventas de hoy que tienen alguna devolución acumulada (informativo por comprobante).
    val ventasConDevolucionAcumulada: Int
        get() = ventas.count { it.estado == Venta.ESTADO_DEVOLUCION_PARCIAL || it.estado == Venta.ESTADO_DEVOLUCION_TOTAL }

    // 7. Total anuladas
    val totalAnuladas: Int
        get() = ventas.count { it.estado == Venta.ESTADO_ANULADA }

    /** Conteos por filtro de estado para los chips (en memoria, sin queries). */
    val conteosEstado: Map<String, Int>
        get() = mapOf(
            "TODOS" to ventas.size,
            "COMPLETADA" to ventas.count { it.estado == Venta.ESTADO_COMPLETADA },
            "DEVOLUCIONES" to ventasConDevolucionAcumulada,
            "ANULADA" to totalAnuladas
        )

    // 8. Recaudado NETO por método: cobros netos (vuelto descontado del efectivo) − reembolsos de hoy. Coincide con Caja y Analítica.
    val ventasPorMetodo: Map<String, Double>
        get() {
            val mapa = mutableMapOf<String, Double>()
            fun red2(x: Double) = kotlin.math.round(x * 100.0) / 100.0
            ventas.filter { it.estado != Venta.ESTADO_ANULADA }.forEach { v ->
                var vueltoRestante = red2(v.vuelto.coerceAtLeast(0.0))
                v.pagos.forEach { p ->
                    val clave = p.tipoId.trim().ifBlank { "SIN_ESPECIFICAR" }
                    val netoLinea = if (p.tipoId == "EFECTIVO" && vueltoRestante > 0.0) {
                        val asignado = minOf(vueltoRestante, p.monto)
                        vueltoRestante = red2(vueltoRestante - asignado)
                        red2(p.monto - asignado)
                    } else red2(p.monto)
                    mapa[clave] = red2((mapa[clave] ?: 0.0) + netoLinea)
                }
            }
            devolucionesDia.forEach { d ->
                val clave = d.metodoReembolso.trim().ifBlank { "SIN_ESPECIFICAR" }
                val actual = mapa[clave] ?: 0.0
                mapa[clave] = kotlin.math.round((actual - d.montoReembolso) * 100.0) / 100.0
            }
            return mapa
        }

    /** Métodos con movimiento hoy para el filtro (brutos + reembolsos). */
    val metodosDisponibles: List<String>
        get() = FiltradorVentasDia.metodosDisponibles(ventas, devolucionesDia)

    // 9. Lista de ventas filtradas en memoria (Cero queries complejas).
    // Delega en el Filtrador: una sola verdad, cero duplicados.
    val ventasFiltradas: List<Venta>
        get() = FiltradorVentasDia.filtrarVentas(ventas, filtroTexto, filtroEstado, filtroMetodo)
}
