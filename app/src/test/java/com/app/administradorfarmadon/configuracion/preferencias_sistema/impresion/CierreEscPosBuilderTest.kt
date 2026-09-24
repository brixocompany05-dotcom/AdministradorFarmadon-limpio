package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion

import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CierreEscPosBuilder
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EmisorComprobante
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CierreEscPosBuilderTest {

    private val emisorEjemplo = EmisorComprobante(
        nombreFarmacia = "Farmacia San Juan",
        ruc = "20123456789",
        direccion = "Av. Principal 123",
        sucursalNombre = "Sede Principal"
    )

    private val sesionCompleta = CajaSesion(
        id = "turno_001",
        fondoInicial = 100.0,
        aperturaMs = 1726488000000L, // 16/09/2026
        aperturaLegible = "16/09/2026 08:00",
        abiertoPorNombre = "María López",
        cierreMs = 1726535640000L,
        cierreLegible = "16/09/2026 21:14",
        cerradoPorNombre = "María López",
        efectivoEsperado = 800.0,
        efectivoContado = 798.50,
        diferenciaEfectivo = -1.50,
        ventasPorMetodo = linkedMapOf(
            "EFECTIVO" to 850.0,
            "YAPE" to 320.0,
            "TARJETA" to 180.0
        ),
        totalVentas = 1350.0,
        ingresos = 50.0,
        retiros = 200.0,
        cantidadVentas = 15,
        cantidadDevoluciones = 0,
        conteoDenominaciones = mapOf(
            "200" to 2,
            "100" to 3,
            "50" to 1,
            "20" to 4,
            "10" to 3,
            "5" to 0
        ),
        observaciones = "Faltante por descuadre de sencillo."
    )

    private fun contarCortes(bytes: ByteArray): Int {
        val cutCommand = byteArrayOf(0x1D.toByte(), 0x56.toByte(), 0x00.toByte())
        var count = 0
        for (i in 0..bytes.size - cutCommand.size) {
            if (bytes[i] == cutCommand[0] &&
                bytes[i + 1] == cutCommand[1] &&
                bytes[i + 2] == cutCommand[2]
            ) {
                count++
            }
        }
        return count
    }

    @Test
    fun `reporte completo contiene todos los bloques requeridos y corte final`() {
        val bytes = CierreEscPosBuilder.construir(
            sesion = sesionCompleta,
            emisor = emisorEjemplo,
            anchoMm = 80,
            simboloMoneda = "S/"
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)

        // Cabecera
        assertTrue(contenido.contains("FARMACIA SAN JUAN"))
        assertTrue(contenido.contains("20123456789"))
        assertTrue(contenido.contains("Sede Principal"))

        // Título
        assertTrue(contenido.contains("REPORTE DE CIERRE DE TURNO"))
        assertTrue(contenido.contains("María López"))

        // Fondo y ventas
        assertTrue(contenido.contains("FONDO INICIAL:"))
        assertTrue(contenido.contains("100.00"))
        assertTrue(contenido.contains("VENTAS POR MEDIO:"))
        assertTrue(contenido.contains("Efectivo"))
        assertTrue(contenido.contains("850.00"))
        assertTrue(contenido.contains("Yape"))
        assertTrue(contenido.contains("320.00"))
        assertTrue(contenido.contains("Tarjeta"))
        assertTrue(contenido.contains("180.00"))
        assertTrue(contenido.contains("TOTAL VENTAS:"))
        assertTrue(contenido.contains("1350.00"))
        assertTrue(contenido.contains("15 ventas"))

        // Ingresos y retiros
        assertTrue(contenido.contains("Ingresos de caja:"))
        assertTrue(contenido.contains("50.00"))
        assertTrue(contenido.contains("Retiros de caja:"))
        assertTrue(contenido.contains("200.00"))

        // Arqueo y diferencia
        assertTrue(contenido.contains("ESPERADO EN CAJA:"))
        assertTrue(contenido.contains("800.00"))
        assertTrue(contenido.contains("CONTADO FÍSICO:"))
        assertTrue(contenido.contains("798.50"))
        assertTrue(contenido.contains("DIFERENCIA:"))
        assertTrue(contenido.contains("- S/ 1.50"))

        // Desglose de gaveta
        assertTrue(contenido.contains("DESGLOSE DE GAVETA:"))
        assertTrue(contenido.contains("200x2"))
        assertTrue(contenido.contains("100x3"))
        assertTrue(contenido.contains("50x1"))
        assertTrue(contenido.contains("20x4"))
        assertTrue(contenido.contains("10x3"))
        // No debe incluir denominaciones con conteo 0
        assertTrue(!contenido.contains("5x0"))

        // Observaciones y firma
        assertTrue(contenido.contains("Observaciones:"))
        assertTrue(contenido.contains("Faltante por descuadre de sencillo."))
        assertTrue(contenido.contains("Firma: __________________________"))

        // Corte total único
        assertEquals(1, contarCortes(bytes))
    }

    @Test
    fun `reporte omite secciones sin datos`() {
        val sesionVacia = CajaSesion(
            id = "turno_antiguo",
            fondoInicial = 50.0,
            aperturaLegible = "10/01/2026 08:00",
            cierreLegible = "10/01/2026 14:00",
            cerradoPorNombre = "Carlos",
            efectivoEsperado = 50.0,
            efectivoContado = 50.0,
            diferenciaEfectivo = 0.0,
            ventasPorMetodo = emptyMap(),
            totalVentas = 0.0,
            ingresos = 0.0,
            retiros = 0.0,
            conteoDenominaciones = emptyMap(),
            observaciones = ""
        )
        val bytes = CierreEscPosBuilder.construir(
            sesion = sesionVacia,
            emisor = emisorEjemplo,
            anchoMm = 58,
            simboloMoneda = "S/"
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)

        assertTrue(contenido.contains("Carlos"))
        assertTrue(contenido.contains("FONDO INICIAL:"))
        assertTrue(!contenido.contains("VENTAS POR MEDIO:"))
        assertTrue(!contenido.contains("Ingresos de caja:"))
        assertTrue(!contenido.contains("Retiros de caja:"))
        assertTrue(!contenido.contains("DESGLOSE DE GAVETA:"))
        assertTrue(!contenido.contains("Observaciones:"))
        assertTrue(contenido.contains("DIFERENCIA:"))
        assertTrue(contenido.contains("S/ 0.00"))
        assertEquals(1, contarCortes(bytes))
    }

    @Test
    fun `diferencia positiva muestra signo mas`() {
        val sesionSobrante = CajaSesion(
            id = "turno_sobrante",
            efectivoEsperado = 100.0,
            efectivoContado = 105.50,
            diferenciaEfectivo = 5.50
        )
        val bytes = CierreEscPosBuilder.construir(
            sesion = sesionSobrante,
            emisor = emisorEjemplo,
            anchoMm = 80,
            simboloMoneda = "$"
        )
        val contenido = String(bytes, Charsets.ISO_8859_1)

        assertTrue(contenido.contains("DIFERENCIA:"))
        assertTrue(contenido.contains("+ $ 5.50"))
    }

    @Test
    fun `ancho 58mm ajusta las columnas sin error`() {
        val bytes58 = CierreEscPosBuilder.construir(
            sesion = sesionCompleta,
            emisor = emisorEjemplo,
            anchoMm = 58,
            simboloMoneda = "S/"
        )
        assertTrue(bytes58.isNotEmpty())
        assertEquals(1, contarCortes(bytes58))
    }
}
