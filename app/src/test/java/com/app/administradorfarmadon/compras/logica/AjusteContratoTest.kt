package com.app.administradorfarmadon.compras.logica

import org.junit.Assert.*
import org.junit.Test

/**
 * Padre de ajustes: bitácora, lote, merma y kardex con forma fija.
 */
class AjusteContratoTest {

    @Test
    fun `bitacoras con llaves fijas`() {
        val ingreso = AjusteContrato.journalIngreso(
            operacionId = "op1",
            tipoLimpio = "MUESTRA",
            farmaciaId = "f1",
            sucursalId = "s1",
            productoId = "p1",
            productoNombre = "Paracetamol",
            loteNumero = "L1",
            cantidad = 10.0,
            costoUnitario = 0.0,
            proveedorNombre = "Lab X",
            motivo = "Motivo amplio",
            huella = "h1",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            usuarioRol = "Administrador",
            ahoraMs = 1L
        )
        assertEquals(AjusteContrato.LLAVES_JOURNAL_INGRESO, ingreso.keys.toList())
        assertEquals("INGRESO_NO_COMPRA", ingreso["tipo"])
        assertEquals("Administrador", ingreso["usuarioRol"])

        val salida = AjusteContrato.journalSalida(
            operacionId = "op2",
            tipoAjuste = "MERMA",
            farmaciaId = "f1",
            sucursalId = "s1",
            productoId = "p1",
            productoNombre = "Paracetamol",
            loteNumero = "L1",
            cantidad = 2.0,
            motivo = "Motivo amplio",
            huella = "h2",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            usuarioRol = "Administrador",
            ahoraMs = 1L,
            fechaLegible = "14/10/2026 10:00"
        )
        assertEquals(AjusteContrato.LLAVES_JOURNAL_SALIDA, salida.keys.toList())
        assertEquals("SALIDA_AJUSTE", salida["tipo"])
        assertEquals("Administrador", salida["usuarioRol"])
    }

    @Test
    fun `lote nuevo sella ingreso y base fija`() {
        val lote = AjusteContrato.loteIngreso(
            loteNumero = "L1",
            vencimiento = "12/2027",
            cantidad = 10.0,
            proveedor = "Lab X",
            proveedorId = "",
            entradas = emptyList(),
            costoUnitario = 0.0,
            noValorizado = true,
            origen = "MUESTRA",
            ahoraMs = 1L,
            preservados = emptyMap(),
            esNuevo = true
        )
        assertEquals(AjusteContrato.LLAVES_LOTE + "fechaIngreso", lote.keys.toList())
        assertEquals("L1", lote["loteId"])
        assertEquals(lote["ultimaEntrada"], lote["fechaIngreso"])
        assertEquals("AJUSTE", lote["factura"])
    }

    @Test
    fun `lote existente conserva valores y rechaza llaves ajenas`() {
        val lote = AjusteContrato.loteIngreso(
            loteNumero = "L1",
            vencimiento = "12/2027",
            cantidad = 15.0,
            proveedor = "Lab X",
            proveedorId = "",
            entradas = emptyList(),
            costoUnitario = 0.0,
            noValorizado = true,
            origen = "MUESTRA",
            ahoraMs = 1L,
            preservados = mapOf(
                "cantidadBloqueada" to 3.0,
                "estadoSanitario" to "CUARENTENA",
                "llaveAjena" to "no pasa"
            ),
            esNuevo = false
        )
        assertEquals(AjusteContrato.LLAVES_LOTE + listOf("cantidadBloqueada", "estadoSanitario"), lote.keys.toList())
        assertEquals(3.0, lote["cantidadBloqueada"])
        assertFalse(lote.containsKey("llaveAjena"))
        assertFalse(lote.containsKey("fechaIngreso"))
    }

    @Test
    fun `retiro en cero sella las 5 llaves`() {
        val lote = mutableMapOf<String, Any>("cantidad" to 2.0, "loteId" to "L1")
        AjusteContrato.aplicarRetiro(
            lote = lote,
            nuevaCantidad = 0.0,
            nuevaBloqueada = 0.0,
            esCeroTotal = true,
            mermaNumero = "MERMA-CENTRAL-0001",
            ahoraMs = 1L,
            fechaLegible = "14/10/2026 10:00",
            motivo = "Vencido total"
        )
        for (llave in AjusteContrato.LLAVES_RETIRO) {
            assertTrue("falta $llave", lote.containsKey(llave))
        }
        assertEquals("RETIRADO", lote["estadoSanitario"])
        assertEquals("MERMA-CENTRAL-0001", lote["mermaNumero"])
        assertEquals(0.0, lote["cantidad"])
    }

    @Test
    fun `retiro parcial no sella nada`() {
        val lote = mutableMapOf<String, Any>("cantidad" to 10.0, "loteId" to "L1")
        AjusteContrato.aplicarRetiro(
            lote = lote,
            nuevaCantidad = 8.0,
            nuevaBloqueada = 0.0,
            esCeroTotal = false,
            mermaNumero = "MERMA-CENTRAL-0001",
            ahoraMs = 1L,
            fechaLegible = "14/10/2026 10:00",
            motivo = "Vencido parcial"
        )
        assertEquals(8.0, lote["cantidad"])
        for (llave in AjusteContrato.LLAVES_RETIRO) {
            assertFalse("sobra $llave", lote.containsKey(llave))
        }
    }

    @Test
    fun `merma y contador con llaves fijas`() {
        val merma = AjusteContrato.documentoMerma(
            mermaNumero = "MERMA-CENTRAL-0001",
            farmaciaId = "f1",
            sucursalId = "s1",
            productoId = "p1",
            productoNombre = "Paracetamol",
            loteNumero = "L1",
            fechaVencimientoLote = "12/2027",
            cantidad = 2.0,
            costoUnitario = 5.0,
            costoTotal = 10.0,
            motivo = "Motivo amplio",
            subtipo = "MERMA",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            usuarioRol = "Administrador",
            operacionId = "op2",
            huella = "h2",
            ahoraMs = 1L,
            fechaLegible = "14/10/2026 10:00"
        )
        assertEquals(AjusteContrato.LLAVES_MERMA, merma.keys.toList())
        assertEquals("MERMA-CENTRAL-0001", merma["id"])
        assertEquals("MERMA-CENTRAL-0001", merma["numero"])
        assertEquals("Administrador", merma["usuarioRol"])

        val contador = AjusteContrato.contadorMerma(7L)
        assertEquals(AjusteContrato.LLAVES_CONTADOR, contador.keys.toList())
        assertEquals(7L, contador["ultimoCorrelativo"])
    }

    @Test
    fun `kardex con llaves fijas y valores compartidos`() {
        val ingreso = AjusteContrato.kardexIngreso(
            movId = "m1",
            tipoLimpio = "MUESTRA",
            productoId = "p1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            cantidad = 10.0,
            costoTotal = 0.0,
            costoUnitario = 0.0,
            loteNumero = "L1",
            vencimiento = "12/2027",
            esLoteExistente = false,
            proveedorNombre = "Lab X",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            motivo = "Motivo amplio",
            ahoraMs = 1L
        )
        assertEquals(AjusteContrato.LLAVES_KARDEX_INGRESO, ingreso.keys.toList())
        assertEquals("ENTRADA_AJUSTE_MUESTRA", ingreso["tipo"])
        assertEquals("Ajuste (+)", ingreso["referenciaNumero"])
        assertEquals(0.0, ingreso["cantidadComprada"])

        val salida = AjusteContrato.kardexSalida(
            movId = "m2",
            tipoKardex = "SALIDA_AJUSTE_MERMA",
            tipoAjuste = "MERMA",
            productoId = "p1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            cantidad = 2.0,
            costoUnitario = 5.0,
            costoTotal = 10.0,
            loteNumero = "L1",
            vencimiento = "12/2027",
            mermaNumero = "MERMA-CENTRAL-0001",
            usuarioEmail = "a@f.pe",
            usuarioNombre = "Ana",
            motivo = "Motivo amplio",
            ahoraMs = 1L,
            stockAnterior = 20.0,
            stockResultante = 18.0
        )
        assertEquals(AjusteContrato.LLAVES_KARDEX_SALIDA, salida.keys.toList())
        assertEquals(-2.0, salida["cantidad"])
        assertEquals(-2.0, salida["cantidadTotal"])
        assertEquals(-2.0, salida["cantidadComercial"])
        assertEquals(20.0, salida["stockAnterior"])
        assertEquals(18.0, salida["stockResultante"])
        assertEquals("MERMA-CENTRAL-0001", salida["referenciaNumero"])
        assertEquals("MERMA-CENTRAL-0001", salida["referenciaId"])
    }
}
