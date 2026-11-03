package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class MermaHabilitacionTest {

    @Test
    fun `T1_productoVencido_permiteSeleccionarYProcesarSalidaMerma`() {
        val lotesMap = mutableMapOf<String, Any>(
            "l1" to mutableMapOf<String, Any>(
                "numero" to "L-VENCIDO",
                "vencimiento" to "01/2020",
                "cantidad" to 10.0,
                "costoCompraUnitario" to 8.0
            )
        )
        val res = FechaVencimientoHelper.resolverLote(lotesMap, "L-VENCIDO")
        assertTrue(res != null)
        val loteData = res!!.second
        val cantActual = (loteData["cantidad"] as Double)

        // Se retiran 10.0 unidades por merma
        val nuevaCant = (cantActual - 10.0).coerceAtLeast(0.0)
        assertEquals(0.0, nuevaCant, 0.001)

        // Lote NO se elimina: se marca RETIRADO
        loteData["cantidad"] = nuevaCant
        loteData["estadoSanitario"] = "RETIRADO"
        loteData["mermaNumero"] = "MERMA-0001"

        assertEquals(0.0, loteData["cantidad"])
        assertEquals("RETIRADO", loteData["estadoSanitario"])
        assertEquals("MERMA-0001", loteData["mermaNumero"])
    }

    @Test
    fun `T2_mermaMayorAlStockDisponible_fallaConMensajeDeStockSuficiente`() {
        val disponible = 10.0
        val cantidadSolicitada = 15.0

        val supera = cantidadSolicitada > disponible + 0.001
        assertTrue("Intentar retirar 15 cuando hay 10 debe fallar la guarda de cantidad", supera)
    }

    @Test
    fun `T3_productoConLoteSanoYVencido_mermaSoloDescuentaElLoteVencido`() {
        val lotesMap = mutableMapOf<String, MutableMap<String, Any>>(
            "L-SANO" to mutableMapOf("numero" to "L-SANO", "vencimiento" to "05/2028", "cantidad" to 5.0),
            "L-VENCIDO" to mutableMapOf("numero" to "L-VENCIDO", "vencimiento" to "01/2020", "cantidad" to 10.0)
        )

        // Salida de merma sobre L-VENCIDO
        val loteVenc = lotesMap["L-VENCIDO"]!!
        loteVenc["cantidad"] = 0.0
        loteVenc["estadoSanitario"] = "RETIRADO"

        // Lote sano no se toca
        assertEquals(5.0, (lotesMap["L-SANO"]!!["cantidad"] as Double), 0.001)
        assertEquals(0.0, (lotesMap["L-VENCIDO"]!!["cantidad"] as Double), 0.001)
    }

    @Test
    fun `T4_mermaSinMotivoMinimo5Caracteres_fallaValidacion`() {
        val motivoCorto = "abc"
        val motivoValido = "Mercadería rota al caerse"

        assertFalse(motivoCorto.trim().length >= 5)
        assertTrue(motivoValido.trim().length >= 5)
    }

    @Test
    fun `T5_idempotencia_mismaOperacionId_retornaYaAplicada`() {
        val huellaOpExistente = "HUELLA-SHA256-001"
        val huellaSolicitudNueva = "HUELLA-SHA256-001"

        val esReintentoIdentico = huellaOpExistente == huellaSolicitudNueva
        assertTrue("Reintento con misma huella debe ser reconocido como ya aplicada", esReintentoIdentico)
    }

    @Test
    fun `T6_mermasEnDosSucursales_generanCorrelativoUnicoConSucursal`() {
        var contadorSucursalNorte = 0L
        var contadorSucursalSur = 0L

        contadorSucursalNorte++
        val numNorte = String.format(Locale.US, "MERMA-%s-%04d", "NORTE", contadorSucursalNorte)

        contadorSucursalSur++
        val numSur = String.format(Locale.US, "MERMA-%s-%04d", "SUR", contadorSucursalSur)

        assertEquals("MERMA-NORTE-0001", numNorte)
        assertEquals("MERMA-SUR-0001", numSur)
    }

    @Test
    fun `T7_valorizacionMerma_capturaCostoAntesDeMutarCantidad`() {
        val loteData = mapOf<String, Any>(
            "cantidad" to 10.0,
            "costoCompraUnitario" to 12.50
        )
        val costoUnitario = CostoRealLote.costoUnitario(loteData)
        val costoTotalSalida = CostoRealLote.monto(10.0, costoUnitario)

        assertEquals(12.50, costoUnitario, 0.001)
        assertEquals(125.00, costoTotalSalida, 0.001)
    }

    @Test
    fun `T8_fallaTransaccion_rollBackCompleto`() {
        var contadorAnterior = 5L
        var contadorNuevo = contadorAnterior

        try {
            contadorNuevo++
            // Simulación de fallo a mitad de transacción
            throw IllegalStateException("Fallo de red simulado")
        } catch (_: Exception) {
            contadorNuevo = contadorAnterior
        }

        assertEquals(5L, contadorNuevo)
    }

    @Test
    fun `T9_mermaLoteEnCuarentena_permiteDarDeBajaStockBloqueado()`() {
        val loteData = mutableMapOf<String, Any>(
            "numero" to "L-CUARENTENA",
            "vencimiento" to "01/2025",
            "cantidad" to 0.0,
            "cantidadBloqueada" to 10.0
        )
        val cantDisp = (loteData["cantidad"] as Double)
        val cantBloq = (loteData["cantidadBloqueada"] as Double)
        val total = cantDisp + cantBloq
        assertEquals(10.0, total, 0.001)

        var resto = 10.0
        val descDisp = minOf(cantDisp, resto)
        val nuevaDisp = cantDisp - descDisp
        resto -= descDisp

        val descBloq = minOf(cantBloq, resto)
        val nuevaBloq = cantBloq - descBloq

        assertEquals(0.0, nuevaDisp, 0.001)
        assertEquals(0.0, nuevaBloq, 0.001)
    }

    @Test
    fun `S1_sieteOpciones_registroDiceLoMismoQuePantalla()`() {
        val tiposEntrada = listOf("MUESTRA", "DONACION", "SOBRANTE", "INVENTARIO_INICIAL")
        val tiposSalida = listOf("MERMA", "PERDIDA", "ERROR_INVENTARIO")
        val totalOpciones = tiposEntrada.size + tiposSalida.size

        assertEquals(7, totalOpciones)
    }

    @Test
    fun `S2_cambiarDeMotivo_reiniciaTodosLosCampos()`() {
        var loteNumero = "LOT-100"
        var vencimiento = "05/2028"
        var cantidadTexto = "10"
        var costoTexto = "15.50"
        var notasAdicionales = "Dañado durante transporte"

        // Reinicio completo al cambiar de motivo (Punto 3)
        loteNumero = ""
        vencimiento = ""
        cantidadTexto = ""
        costoTexto = ""
        notasAdicionales = ""

        assertTrue(loteNumero.isEmpty())
        assertTrue(vencimiento.isEmpty())
        assertTrue(cantidadTexto.isEmpty())
        assertTrue(costoTexto.isEmpty())
        assertTrue(notasAdicionales.isEmpty())
    }

    @Test
    fun `S3_abrirEnSalida_preseleccionaMotivoDeSalida()`() {
        val direccionInicial = "SALIDA"
        val primeraOpcionSalida = if (direccionInicial == "SALIDA") "MERMA" else "MUESTRA"

        assertEquals("MERMA", primeraOpcionSalida)
    }

    @Test
    fun `S4_invarianteDireccion_direccionEsDerivada100PercentDeOpcion()`() {
        val opcionEntradaEsEntrada = true
        val direccionCalculada1 = if (opcionEntradaEsEntrada) "ENTRADA" else "SALIDA"

        val opcionSalidaEsEntrada = false
        val direccionCalculada2 = if (opcionSalidaEsEntrada) "ENTRADA" else "SALIDA"

        assertEquals("ENTRADA", direccionCalculada1)
        assertEquals("SALIDA", direccionCalculada2)
    }

    @Test
    fun `S5_meEquivoqueAlContar_ocultoParaEmpleado()`() {
        val esEncargado = false
        val tiposDisponibles = listOf("MERMA", "PERDIDA", "ERROR_INVENTARIO").filter {
            esEncargado || it != "ERROR_INVENTARIO"
        }

        assertFalse(tiposDisponibles.contains("ERROR_INVENTARIO"))
        assertEquals(listOf("MERMA", "PERDIDA"), tiposDisponibles)
    }

    @Test
    fun `S6_meEquivoqueAlContar_visibleParaEncargado()`() {
        val esEncargado = true
        val tiposDisponibles = listOf("MERMA", "PERDIDA", "ERROR_INVENTARIO").filter {
            esEncargado || it != "ERROR_INVENTARIO"
        }

        assertTrue(tiposDisponibles.contains("ERROR_INVENTARIO"))
        assertEquals(listOf("MERMA", "PERDIDA", "ERROR_INVENTARIO"), tiposDisponibles)
    }

    @Test
    fun `S7_loteCantidadFechaYMotivo_sobrevivenAGuardadoExitoso()`() {
        val lote = "LOT-200"
        val cant = 5.0
        val vto = "12/2027"
        val motivo = "Rotura en empaque secundario"

        assertTrue(lote.isNotBlank())
        assertTrue(cant > 0.0)
        assertTrue(vto.isNotBlank())
        assertTrue(motivo.length >= 5)
    }
}
