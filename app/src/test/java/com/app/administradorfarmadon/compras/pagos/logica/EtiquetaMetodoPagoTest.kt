package com.app.administradorfarmadon.compras.pagos.logica

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Contrato del clasificador de egresos de caja: solo el tipo EFECTIVO sale del
 * cajón físico del mostrador; todo método digital o bancario no mueve la caja,
 * así el abono genera egreso de caja exactamente cuando el dinero sale del cajón.
 */
class EtiquetaMetodoPagoTest {

    @Test
    fun efectivoPlano_saleDelCajon() {
        assertTrue(EtiquetaMetodoPago.saleDelCajonFisico("Efectivo"))
    }

    @Test
    fun efectivoMayusculas_saleDelCajon() {
        assertTrue(EtiquetaMetodoPago.saleDelCajonFisico("EFECTIVO"))
    }

    @Test
    fun efectivoConDetalleDeInstancia_saleDelCajon() {
        assertTrue(EtiquetaMetodoPago.saleDelCajonFisico("Efectivo · Sencillo"))
    }

    @Test
    fun metodoDigitalOBancario_noSaleDelCajon() {
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Yape · 987-111-222"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Yape"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Plin"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Transferencia"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Tarjeta (POS)"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Cheque"))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("Billetera digital"))
    }

    @Test
    fun metodoVacioONuloDeTexto_noSaleDelCajon() {
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico(""))
        assertFalse(EtiquetaMetodoPago.saleDelCajonFisico("   "))
    }
}
