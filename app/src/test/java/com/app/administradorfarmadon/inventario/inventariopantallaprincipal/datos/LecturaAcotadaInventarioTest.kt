package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pruebas de las lecturas acotadas del inventario (lote 8, datos pesados):
 * tope de la escucha vieja, reglas de stock bajo y por vencer usadas por las
 * métricas por páginas, y conteo honesto de fichas que no se pudieron leer.
 */
class LecturaAcotadaInventarioTest {

    private fun ficha(
        estado: String = "Disponible",
        existencia: Int = 10,
        existenciaFisica: Double = 10.0,
        bloqueados: Int = 0,
        minimo: Int = 5,
        fechaVence: String = "01/01/2030",
        venceMs: Long = 0L,
        diasAviso: Int = 90,
        activa: Boolean = true
    ): PharmProduct = PharmProduct(
        id = "PROD-1",
        name = "Paracetamol",
        presentation = "Caja",
        code = "FMD-1",
        category = "Analgésicos",
        stock = existencia,
        minStock = minimo,
        expiryDate = fechaVence,
        status = estado,
        stockFisico = existenciaFisica,
        stockBloqueado = bloqueados,
        expiryTimestamp = venceMs,
        diasAlertaVencimiento = diasAviso,
        activo = activa
    )

    @Test
    fun `el tope de la escucha vieja nunca baja de uno ni pasa de doscientos`() {
        assertEquals(200, InventarioFirestoreRepository.LIMITE_ESCUCHA_LEGACY)
        assertEquals(1, InventarioFirestoreRepository.normalizarLimiteEscucha(0))
        assertEquals(1, InventarioFirestoreRepository.normalizarLimiteEscucha(-50))
        assertEquals(50, InventarioFirestoreRepository.normalizarLimiteEscucha(50))
        assertEquals(200, InventarioFirestoreRepository.normalizarLimiteEscucha(200))
        assertEquals(200, InventarioFirestoreRepository.normalizarLimiteEscucha(9999))
    }

    @Test
    fun `el estado manda en stock bajo aunque haya existencia`() {
        assertTrue(InventarioFirestoreRepository.esStockBajo(ficha(estado = "Stock bajo")))
        assertTrue(InventarioFirestoreRepository.esStockBajo(ficha(estado = "Agotado")))
    }

    @Test
    fun `la existencia bajo el minimo marca stock bajo`() {
        assertTrue(InventarioFirestoreRepository.esStockBajo(ficha(existenciaFisica = 4.0, minimo = 5)))
        assertTrue(InventarioFirestoreRepository.esStockBajo(ficha(existencia = 5, existenciaFisica = 99.0, minimo = 5)))
    }

    @Test
    fun `el producto sano y el minimo en cero no marcan stock bajo`() {
        assertFalse(InventarioFirestoreRepository.esStockBajo(ficha()))
        assertFalse(InventarioFirestoreRepository.esStockBajo(ficha(existencia = 0, existenciaFisica = 0.0, minimo = 0)))
    }

    @Test
    fun `el vencimiento dentro de la ventana marca por vencer`() {
        val hoy = 1_700_000_000_000L
        val dentro = hoy + 10L * 86_400_000L
        assertTrue(InventarioFirestoreRepository.esPorVencer(ficha(venceMs = dentro), hoy))
    }

    @Test
    fun `el estado por vencer manda aunque falte mucho`() {
        val hoy = 1_700_000_000_000L
        val lejos = hoy + 300L * 86_400_000L
        assertTrue(InventarioFirestoreRepository.esPorVencer(ficha(estado = "Por vencer", venceMs = lejos), hoy))
    }

    @Test
    fun `fuera de la ventana sin fecha o ya vencido no marca por vencer`() {
        val hoy = 1_700_000_000_000L
        val lejos = hoy + 300L * 86_400_000L
        assertFalse(InventarioFirestoreRepository.esPorVencer(ficha(venceMs = lejos), hoy))
        assertFalse(InventarioFirestoreRepository.esPorVencer(ficha(fechaVence = "—", estado = "Por vencer", venceMs = lejos), hoy))
        assertFalse(InventarioFirestoreRepository.esPorVencer(ficha(venceMs = hoy - 1_000L), hoy))
    }

    @Test
    fun `sin omitidos no hay aviso de lectura`() {
        assertNull(InventarioFirestoreRepository.mensajeMoldesOmitidos(0))
        assertNull(InventarioFirestoreRepository.mensajeMoldesOmitidos(-2))
    }

    @Test
    fun `el aviso de omitidos habla en singular y plural`() {
        assertEquals(
            "1 producto no se pudo leer; se muestran los demás.",
            InventarioFirestoreRepository.mensajeMoldesOmitidos(1)
        )
        assertEquals(
            "4 productos no se pudieron leer; se muestran los demás.",
            InventarioFirestoreRepository.mensajeMoldesOmitidos(4)
        )
    }

    @Test
    fun `cada ficha no entendida se cuenta aunque se suelte`() {
        val omitidos = java.util.concurrent.atomic.AtomicInteger(0)
        assertNull(InventarioFirestoreRepository.contarMoldeOmitido(omitidos))
        assertNull(InventarioFirestoreRepository.contarMoldeOmitido(omitidos))
        assertEquals(2, omitidos.get())
    }

    @Test
    fun `el aviso de omitidos solo suena cuando hay conteo`() {
        var avisados = -1
        InventarioFirestoreRepository.avisarMoldesOmitidos(0) { avisados = it }
        assertEquals(-1, avisados)
        InventarioFirestoreRepository.avisarMoldesOmitidos(3) { avisados = it }
        assertEquals(3, avisados)
    }
}
