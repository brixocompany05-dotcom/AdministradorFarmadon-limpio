package com.app.administradorfarmadon.analitica_reportes.caja.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Verifica extracción de cajeros, filtrado combinado y desglose operativo
 * completo del turno en Analítica y Reportes → Cajas.
 */
class AnaliticaCajaTurnosFiltroTest {

    private fun sesion(
        id: String,
        cajeroId: String,
        cajeroNombre: String,
        estado: String = CajaSesion.ESTADO_CERRADA
    ) = CajaSesion(
        id = id,
        abiertoPorId = cajeroId,
        abiertoPorNombre = cajeroNombre,
        estado = estado
    )

    @Test
    fun `extrae cajeros unicos ordenados por nombre con su cantidad de turnos`() {
        val sesiones = listOf(
            sesion("s1", "u2", "Lucía Pérez"),
            sesion("s2", "u1", "Carlos Gómez", CajaSesion.ESTADO_ABIERTA),
            sesion("s3", "u2", "Lucía Pérez")
        )

        val opciones = CalculadoraCajaAnalitica.extraerCajerosTurnos(sesiones)

        assertEquals(2, opciones.size)
        assertEquals("Carlos Gómez", opciones[0].nombre)
        assertEquals(1, opciones[0].cantidadTurnos)
        assertEquals("Lucía Pérez", opciones[1].nombre)
        assertEquals(2, opciones[1].cantidadTurnos)
    }

    @Test
    fun `filtra turnos por cajero y estado sin mezclar cajeros`() {
        val sesiones = listOf(
            sesion("s1", "u1", "Carlos", CajaSesion.ESTADO_ABIERTA),
            sesion("s2", "u1", "Carlos", CajaSesion.ESTADO_CERRADA),
            sesion("s3", "u2", "Lucía", CajaSesion.ESTADO_ABIERTA),
            sesion("s4", "", "Invitado", CajaSesion.ESTADO_CERRADA)
        )

        val soloCarlos = CalculadoraCajaAnalitica.filtrarTurnosCaja(sesiones, "TODOS", "u1")
        assertEquals(listOf("s1", "s2"), soloCarlos.map { it.id })

        val carlosCerrados = CalculadoraCajaAnalitica.filtrarTurnosCaja(sesiones, "CERRADOS", "u1")
        assertEquals(listOf("s2"), carlosCerrados.map { it.id })

        val soloInvitadoPorNombre = CalculadoraCajaAnalitica.filtrarTurnosCaja(sesiones, "TODOS", "Invitado")
        assertEquals(listOf("s4"), soloInvitadoPorNombre.map { it.id })
    }

    @Test
    fun `extrae ventas devoluciones anuladas ingresos retiros y ajustes por sesion y horario`() {
        val sesion = CajaSesion(
            id = "turn_10",
            aperturaMs = 1_000L,
            cierreMs = 5_000L,
            estado = CajaSesion.ESTADO_CERRADA
        )
        val ventas = listOf(
            Venta(id = "v1", cajaSesionId = "turn_10", fechaHoraMs = 1_500L, estado = Venta.ESTADO_COMPLETADA, total = 40.0),
            Venta(id = "v2", cajaSesionId = "turn_10", fechaHoraMs = 2_000L, estado = Venta.ESTADO_ANULADA, total = 25.0),
            Venta(id = "v3", cajaSesionId = "turn_10", fechaHoraMs = 3_000L, estado = Venta.ESTADO_DEVOLUCION_TOTAL, total = 15.0),
            Venta(id = "v_otro", cajaSesionId = "turn_99", fechaHoraMs = 2_500L, estado = Venta.ESTADO_COMPLETADA, total = 90.0),
            Venta(id = "v_legacy", cajaSesionId = "", fechaHoraMs = 4_000L, estado = Venta.ESTADO_COMPLETADA, total = 12.0)
        )
        val devoluciones = listOf(
            DevolucionVenta(id = "d1", ventaId = "v3", cajaSesionId = "turn_10", fechaMs = 3_500L, montoReembolso = 15.0),
            DevolucionVenta(id = "d_otro", ventaId = "v_otro", cajaSesionId = "turn_99", fechaMs = 3_600L, montoReembolso = 10.0)
        )
        val movimientos = listOf(
            MovimientoCaja(id = "m1", tipo = MovimientoCaja.TIPO_INGRESO, cajaSesionId = "turn_10", fechaMs = 1_200L, monto = 50.0),
            MovimientoCaja(id = "m2", tipo = MovimientoCaja.TIPO_RETIRO, cajaSesionId = "turn_10", fechaMs = 2_200L, monto = 30.0),
            MovimientoCaja(id = "m3", tipo = MovimientoCaja.TIPO_AJUSTE_CIERRE, cajaSesionId = "turn_10", fechaMs = 4_900L, monto = 5.0),
            MovimientoCaja(id = "m_otro", tipo = MovimientoCaja.TIPO_RETIRO, cajaSesionId = "turn_99", fechaMs = 2_200L, monto = 100.0)
        )

        val detalle = CalculadoraCajaAnalitica.extraerDetalleOperativoTurno(sesion, ventas, devoluciones, movimientos)

        assertEquals(listOf("v_legacy", "v3", "v2", "v1"), detalle.ventas.map { it.id })
        assertEquals(listOf("v_legacy", "v1"), detalle.ventasValidas.map { it.id })
        assertEquals(listOf("d1"), detalle.devoluciones.map { it.id })
        assertEquals(listOf("v2"), detalle.ventasAnuladasSinDevolucion.map { it.id })
        assertEquals(2, detalle.totalIncidenciasCount)
        assertEquals(listOf("m1"), detalle.ingresos.map { it.id })
        assertEquals(listOf("m2"), detalle.retiros.map { it.id })
        assertEquals(listOf("m3"), detalle.ajustesCierre.map { it.id })
        assertEquals(3, detalle.totalMovimientosGaveta)
    }
}
