package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vendibilidad.logica.DetectorVendibilidad
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * La moneda sale de una sola dueña (R25/F3): símbolo, formato y redondeo.
 *
 * Sin moneda configurada se muestra "—": jamás se inventa "S/" ni "$".
 * El redondeo no se hace a mano con Double (miente en 2.675) sino en la dueña.
 */
class MonedaPadreUnicoTest {

    /**
     * Corre [bloque] con la moneda indicada y restaura la anterior al salir.
     *
     * La moneda vive en memoria estática: sin restaurar, una prueba le
     * heredaría su moneda a la siguiente y la haría mentir.
     *
     * @param simbolo Símbolo vigente durante el bloque ("" = sin configurar).
     * @param codigo Código vigente durante el bloque ("" = sin configurar).
     * @param bloque Prueba a correr con esa moneda.
     */
    private fun conMoneda(simbolo: String, codigo: String, bloque: () -> Unit) {
        val simboloPrevio = SessionManager.testMonedaSimbolo
        val codigoPrevio = SessionManager.testMonedaCodigo
        SessionManager.testMonedaSimbolo = simbolo
        SessionManager.testMonedaCodigo = codigo
        try {
            bloque()
        } finally {
            SessionManager.testMonedaSimbolo = simboloPrevio
            SessionManager.testMonedaCodigo = codigoPrevio
        }
    }

    /**
     * Ficha con stock y una presentación sin precio (caso del detector).
     *
     * @return Producto activo con 10 unidades y presentación a precio cero.
     */
    private fun fichaSinPrecio(): PharmProduct = PharmProduct(
        id = "P-1",
        name = "Amoxicilina",
        presentation = "Caja",
        code = "AMX-1",
        category = "Antibióticos",
        stock = 10,
        minStock = 2,
        expiryDate = "01/01/2030",
        status = "Disponible",
        presentaciones = listOf(
            PresentacionResumen(id = "PR-1", nombre = "Caja x 10", precio = 0.0, unidades = 10)
        )
    )

    /**
     * Presentación válida salvo el precio (caso del validador).
     *
     * @return Presentación con nombre y contenido, a precio cero.
     */
    private fun presentacionSinPrecio(): PresentacionProducto = PresentacionProducto(
        presentacionId = "p-1",
        nombre = "Caja x 30",
        empaque = "Caja",
        cantidad = 30.0,
        unidadMedida = "Tab",
        precioventa = 0.0
    )

    /**
     * Primer mensaje de error de una validación de precios.
     *
     * @param resultado Validación que falló.
     * @return Mensaje del primer error.
     */
    private fun mensajePrecio(resultado: PreciosYFraccionamientoValidator.ResultadoValidacion): String =
        resultado.erroresPorId.values.first().first().mensaje

    @Test
    fun `redondeo Padre no miente en el borde 2_675`() {
        // El Double a mano (round(2.675 * 100) / 100) da 2.67 porque 2.675 * 100
        // nace 267.49999… en binario. La dueña lee "2.675" y da 2.68.
        assertEquals(2.68, MonedaHelper.redondearMoneda(2.675), 0.0000001)
        assertEquals(-2.68, MonedaHelper.redondearMoneda(-2.675), 0.0000001)
        assertEquals(10.0, MonedaHelper.redondearMoneda(10.0), 0.0000001)
    }

    @Test
    fun `CostoRealLote delega el redondeo al mismo Padre`() {
        assertEquals(2.68, CostoRealLote.redondearMoneda(2.675), 0.0000001)
        assertEquals(123.46, CostoRealLote.redondearMoneda(123.455), 0.0000001)
    }

    @Test
    fun `sin moneda configurada el simbolo es guion y nunca S barra`() {
        conMoneda(simbolo = "", codigo = "") {
            assertEquals("—", MonedaHelper.simboloMoneda())
            assertEquals("— 0.00", MonedaHelper.formatearSimple(0.0))
            assertFalse(MonedaHelper.formatearSimple(0.0).contains("S/"))
        }
    }

    @Test
    fun `numero del Padre agrupa miles a dos decimales`() {
        assertEquals("1,250.50", MonedaHelper.formatearNumero(1250.5))
    }

    @Test
    fun `detector de vendibilidad usa al Padre y no inventa S barra`() {
        conMoneda(simbolo = "", codigo = "") {
            val alertas = DetectorVendibilidad.detectar(fichaSinPrecio())
            assertEquals(1, alertas.size)
            assertEquals(MonedaHelper.formatearSimple(0.0), alertas[0].valorActual)
            assertFalse(alertas[0].valorActual.contains("S/"))
        }
    }

    @Test
    fun `detector respeta la moneda configurada del cliente`() {
        conMoneda(simbolo = "Q", codigo = "GTQ") {
            val alertas = DetectorVendibilidad.detectar(fichaSinPrecio())
            assertEquals("Q 0.00", alertas[0].valorActual)
        }
    }

    @Test
    fun `validador de precios usa al Padre y no inventa S barra`() {
        conMoneda(simbolo = "", codigo = "") {
            val resultado = PreciosYFraccionamientoValidator.validar(
                presentaciones = listOf(presentacionSinPrecio()),
                costoBaseUnitario = 0.0
            )
            assertFalse(resultado.esValidoParaGuardar)
            val mensaje = mensajePrecio(resultado)
            assertTrue(mensaje.contains("—"))
            assertFalse(mensaje.contains("S/"))
        }
    }

    @Test
    fun `validador respeta la moneda configurada del cliente`() {
        conMoneda(simbolo = "$", codigo = "USD") {
            val resultado = PreciosYFraccionamientoValidator.validar(
                presentaciones = listOf(presentacionSinPrecio()),
                costoBaseUnitario = 0.0
            )
            assertEquals(
                "Debes asignar un precio de venta mayor a $ 0.00",
                mensajePrecio(resultado)
            )
        }
    }
}
