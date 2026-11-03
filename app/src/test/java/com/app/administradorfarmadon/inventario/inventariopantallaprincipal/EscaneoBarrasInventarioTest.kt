package com.app.administradorfarmadon.inventario.inventariopantallaprincipal

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.codigoEscaneableParaCrear
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.productoUnicoPorCodigo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Regla única de la pistola lectora en la pantalla principal.
 *
 * Pistolear debe abrir la ficha sola cuando el código es de UN producto (por su
 * código principal o cualquiera de sus alias) y, cuando el código no es de
 * nadie, ofrecer crear la ficha con ese mismo código. Nunca adivina: si dos
 * fichas comparten el código, no abre ninguna.
 */
class EscaneoBarrasInventarioTest {

    private fun producto(
        id: String,
        codigo: String,
        alias: List<String> = emptyList()
    ) = PharmProduct(
        id = id,
        name = "Producto $id",
        presentation = "Caja x 10",
        code = codigo,
        category = "Analgésicos",
        stock = 10,
        stockFisico = 10.0,
        minStock = 0,
        expiryDate = "—",
        status = "Disponible",
        secondaryCodes = alias
    )

    @Test
    fun pistolearCodigoPrincipal_abreEsaFicha() {
        val universo = listOf(producto("p1", "7751234"), producto("p2", "7759999"))

        assertEquals("p1", productoUnicoPorCodigo(universo, "7751234")?.id)
    }

    @Test
    fun pistolearAliasSecundario_abreLaMismaFicha() {
        val universo = listOf(producto("p1", "7751234", listOf("7591111", "7592222")))

        assertEquals("p1", productoUnicoPorCodigo(universo, "7592222")?.id)
    }

    @Test
    fun lectorConEspaciosYMinusculas_encuentraIgual() {
        val universo = listOf(producto("p1", "7751234"), producto("p2", "fmd-778899"))

        assertEquals("p1", productoUnicoPorCodigo(universo, " 7751234 ")?.id)
        assertEquals("p2", productoUnicoPorCodigo(universo, "fmd-778899")?.id)
    }

    @Test
    fun codigoDeNadie_noAbreNada() {
        val universo = listOf(producto("p1", "7751234"))

        assertNull(productoUnicoPorCodigo(universo, "0000000"))
    }

    @Test
    fun dosFichasConElMismoCodigo_noSeAdivina() {
        val universo = listOf(producto("p1", "7751234"), producto("p2", "7751234"))

        assertNull(productoUnicoPorCodigo(universo, "7751234"))
    }

    @Test
    fun laMismaFichaRepetidaEnLaFusion_cuentaComoUna() {
        val ficha = producto("p1", "7751234")

        assertEquals("p1", productoUnicoPorCodigo(listOf(ficha, ficha), "7751234")?.id)
    }

    @Test
    fun codigoNumericoDesconocido_ofreceCrearlo() {
        assertEquals("77512345", codigoEscaneableParaCrear(" 77512345 "))
    }

    @Test
    fun codigoInternoDesconocido_ofreceCrearlo() {
        assertEquals("FMD-123456", codigoEscaneableParaCrear("fmd-123456"))
    }

    @Test
    fun busquedaConNumeros_noOfreceCrear() {
        // Un texto de búsqueda no es un código: no se propone crear una ficha con él.
        assertNull(codigoEscaneableParaCrear("vitamina b12"))
        assertNull(codigoEscaneableParaCrear("jarabe 250 ml"))
    }

    @Test
    fun codigoDemasiadoCorto_noOfreceCrear() {
        assertNull(codigoEscaneableParaCrear("77"))
        assertNull(codigoEscaneableParaCrear(""))
    }
}
