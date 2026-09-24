package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoOperativoTurno
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ReglaBloqueoTurnoCajaTest {

    private fun obtenerTimestampHoy(): Long = System.currentTimeMillis()

    private fun obtenerTimestampAyer(): Long {
        val cal = Calendar.getInstance(zonaLima())
        cal.add(Calendar.DAY_OF_YEAR, -1)
        return cal.timeInMillis
    }

    private fun obtenerTimestampHaceTresDias(): Long {
        val cal = Calendar.getInstance(zonaLima())
        cal.add(Calendar.DAY_OF_YEAR, -3)
        return cal.timeInMillis
    }

    @Test
    fun `caja cerrada se clasifica como CAJA_CERRADA y no como vencida`() {
        val caja = EstadoCaja(estado = CajaSesion.ESTADO_CERRADA, aperturaMs = obtenerTimestampAyer())
        val estadoOp = estadoOperativoDe(caja)
        assertEquals(EstadoOperativoTurno.CAJA_CERRADA, estadoOp)
        assertFalse(caja.esTurnoVencido)
        assertFalse(ReglaBloqueoTurnoCaja.esOperativo(caja))
    }

    @Test
    fun `turno abierto hoy se clasifica como OPERATIVO`() {
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_hoy",
            aperturaMs = obtenerTimestampHoy()
        )
        val estadoOp = estadoOperativoDe(caja)
        assertEquals(EstadoOperativoTurno.OPERATIVO, estadoOp)
        assertFalse(caja.esTurnoVencido)
        assertTrue(ReglaBloqueoTurnoCaja.esOperativo(caja))
    }

    @Test
    fun `turno abierto de ayer se clasifica como TURNO_VENCIDO`() {
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_ayer",
            aperturaMs = obtenerTimestampAyer()
        )
        val estadoOp = estadoOperativoDe(caja)
        assertEquals(EstadoOperativoTurno.TURNO_VENCIDO, estadoOp)
        assertTrue(caja.esTurnoVencido)
        assertFalse(ReglaBloqueoTurnoCaja.esOperativo(caja))
    }

    @Test
    fun `turno abierto de hace tres dias se clasifica como TURNO_VENCIDO`() {
        val caja = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_antigua",
            aperturaMs = obtenerTimestampHaceTresDias()
        )
        val estadoOp = estadoOperativoDe(caja)
        assertEquals(EstadoOperativoTurno.TURNO_VENCIDO, estadoOp)
        assertTrue(caja.esTurnoVencido)
        assertFalse(ReglaBloqueoTurnoCaja.esOperativo(caja))
    }

    @Test
    fun `turno vencido bloquea terminantemente TODAS las operaciones mutantes de POS y Caja`() {
        val cajaVencida = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_ayer",
            aperturaMs = obtenerTimestampAyer()
        )

        val acciones = listOf(
            "cobrar o registrar ventas",
            "agregar productos al carrito",
            "modificar el carrito de venta",
            "procesar devoluciones o reembolsos",
            "anular comprobantes de venta",
            "suspender ventas en curso",
            "recuperar ventas suspendidas",
            "registrar ingresos o retiros de caja"
        )
        acciones.forEach { accion ->
            val res = ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaVencida, accion)
            assertTrue("Acción '$accion' debe bloquearse en turno vencido", res.isFailure)
            assertTrue(res.exceptionOrNull()?.message?.contains("vencido", ignoreCase = true) == true ||
                res.exceptionOrNull()?.message?.contains("BLOQUEO", ignoreCase = true) == true)
        }
        // El ajuste de cierre SÍ permite vencido (acto del cierre).
        val ajuste = ReglaBloqueoTurnoCaja.validarOperacionMutante(
            cajaVencida, "registrar ajustes de cierre", permiteVencido = true
        )
        assertTrue(ajuste.isSuccess)
    }

    @Test
    fun `exigirTurnoOperativo lanza excepcion con mensaje claro si turno esta vencido o caja cerrada`() {
        val cajaVencida = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_ayer",
            aperturaMs = obtenerTimestampAyer()
        )

        val exVencido = assertThrows(IllegalStateException::class.java) {
            ReglaBloqueoTurnoCaja.exigirTurnoOperativo(cajaVencida, "cobrar la venta")
        }
        assertTrue(exVencido.message!!.contains("vencido"))

        val cajaCerrada = EstadoCaja(estado = CajaSesion.ESTADO_CERRADA)
        val exCerrada = assertThrows(IllegalStateException::class.java) {
            ReglaBloqueoTurnoCaja.exigirTurnoOperativo(cajaCerrada, "cobrar la venta")
        }
        assertTrue(exCerrada.message!!.contains("cerrada"))
    }

    @Test
    fun `turno operativo hoy permite todas las operaciones mutantes`() {
        val cajaOperativa = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_hoy_123",
            aperturaMs = obtenerTimestampHoy()
        )

        listOf(
            "cobrar o registrar ventas",
            "agregar productos al carrito",
            "modificar el carrito de venta",
            "procesar devoluciones o reembolsos",
            "anular comprobantes de venta",
            "suspender ventas en curso",
            "recuperar ventas suspendidas",
            "registrar ingresos o retiros de caja"
        ).forEach { accion ->
            assertTrue(ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaOperativa, accion).isSuccess)
        }

        // exigirTurnoOperativo no debe lanzar excepción
        ReglaBloqueoTurnoCaja.exigirTurnoOperativo(cajaOperativa, "cobrar la venta")
    }

    @Test
    fun `cajero A no puede operar en la caja o turno de cajero B`() {
        // Caja perteneciente al cajero B
        val cajaDeB = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_b_123",
            cajeroId = "cajero_B",
            abiertoPorId = "cajero_B",
            abiertoPorNombre = "Cajero Beta",
            cajaId = "caja_cajero_B",
            aperturaMs = obtenerTimestampHoy()
        )

        // El cajero A intenta operar en la caja de B
        val exAislamiento = assertThrows(IllegalStateException::class.java) {
            ReglaBloqueoTurnoCaja.exigirTurnoOperativo(
                estadoCaja = cajaDeB,
                accion = "cobrar una venta",
                cajeroIdEsperado = "cajero_A"
            )
        }
        assertTrue(exAislamiento.message!!.contains("AISLAMIENTO DE CAJA"))
        assertTrue(exAislamiento.message!!.contains("Cajero Beta"))

        // Todas las validaciones de mutación deben fallar para cajero A (una sola puerta).
        listOf("cobrar o registrar ventas", "agregar productos al carrito", "procesar devoluciones o reembolsos", "anular comprobantes de venta", "registrar ingresos o retiros de caja").forEach { accion ->
            val res = ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaDeB, accion, cajeroIdEsperado = "cajero_A")
            assertTrue(res.isFailure)
            assertTrue(res.exceptionOrNull()?.message?.contains("AISLAMIENTO DE CAJA") == true)
        }

        // esOperativo debe retornar false para el cajero A
        assertFalse(ReglaBloqueoTurnoCaja.esOperativo(cajaDeB, cajeroIdEsperado = "cajero_A"))

        // Pero para el cajero B legítimo, debe ser totalmente operativo
        assertTrue(ReglaBloqueoTurnoCaja.esOperativo(cajaDeB, cajeroIdEsperado = "cajero_B"))
        assertTrue(ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaDeB, "cobrar o registrar ventas", cajeroIdEsperado = "cajero_B").isSuccess)
    }

    @Test
    fun `turno vencido de cajero A no bloquea ni afecta al cajero B que opera hoy`() {
        // Turno vencido de ayer de cajero A
        val cajaVencidaA = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_ayer_A",
            cajeroId = "cajero_A",
            abiertoPorId = "cajero_A",
            abiertoPorNombre = "Cajero Alpha",
            aperturaMs = obtenerTimestampAyer()
        )

        // Turno vigente de hoy de cajero B
        val cajaOperativaB = EstadoCaja(
            estado = CajaSesion.ESTADO_ABIERTA,
            sesionId = "sesion_hoy_B",
            cajeroId = "cajero_B",
            abiertoPorId = "cajero_B",
            abiertoPorNombre = "Cajero Beta",
            aperturaMs = obtenerTimestampHoy()
        )

        // Cajero A está completamente bloqueado en su propio turno vencido
        assertTrue(cajaVencidaA.esTurnoVencido)
        assertFalse(ReglaBloqueoTurnoCaja.esOperativo(cajaVencidaA, cajeroIdEsperado = "cajero_A"))
        val exA = assertThrows(IllegalStateException::class.java) {
            ReglaBloqueoTurnoCaja.exigirTurnoOperativo(cajaVencidaA, "cobrar", cajeroIdEsperado = "cajero_A")
        }
        assertTrue(exA.message!!.contains("BLOQUEO OPERATIVO"))

        // Cajero B está 100% operativo en su caja, sin ninguna interferencia
        assertFalse(cajaOperativaB.esTurnoVencido)
        assertTrue(ReglaBloqueoTurnoCaja.esOperativo(cajaOperativaB, cajeroIdEsperado = "cajero_B"))
        assertTrue(ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaOperativaB, "cobrar o registrar ventas", cajeroIdEsperado = "cajero_B").isSuccess)
        assertTrue(ReglaBloqueoTurnoCaja.validarOperacionMutante(cajaOperativaB, "agregar productos al carrito", cajeroIdEsperado = "cajero_B").isSuccess)
        // No lanza excepción
        ReglaBloqueoTurnoCaja.exigirTurnoOperativo(cajaOperativaB, "cobrar", cajeroIdEsperado = "cajero_B")
    }
}
