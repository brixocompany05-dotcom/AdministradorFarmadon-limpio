package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarCanjeProductoTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    @Test
    fun aplicarCanjeProducto_rechazaUsuarioSinAutorizacion() = runBlocking {
        SessionManager.testRol = "Cajero"
        val caso = AplicarCanjeProducto(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarCanjeProducto(
            operacionId = "CANJE-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmadon.pe",
            usuarioNombre = "Cajero",
            usuarioRol = "Cajero",
            productId = "PROD-1",
            loteOrigenNumero = "LOT-OLD",
            cantidadCanjeada = 2.0,
            nuevoLoteNumero = "LOT-NEW",
            nuevoVencimiento = "2027-12-31",
            guiaCanje = "GC-001",
            motivo = "Vencimiento próximo"
        )

        val resultado = caso.ejecutar(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("administración", ignoreCase = true) || error.causa.contains("dueño", ignoreCase = true))
    }

    @Test
    fun aplicarCanjeProducto_rechazaCantidadesFraccionadas() = runBlocking {
        val caso = AplicarCanjeProducto(mockDb)
        val cmdFraccion = ComandoOperacionCompras.RegistrarCanjeProducto(
            operacionId = "CANJE-002",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            loteOrigenNumero = "LOT-OLD",
            cantidadCanjeada = 2.5,
            nuevoLoteNumero = "LOT-NEW",
            nuevoVencimiento = "2027-12-31",
            guiaCanje = "GC-001",
            motivo = "Vencimiento próximo"
        )

        val resultado = caso.ejecutar(cmdFraccion)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("número entero", ignoreCase = true))
    }

    @Test
    fun aplicarCanjeProducto_rechazaLoteNuevoVacio() = runBlocking {
        val caso = AplicarCanjeProducto(mockDb)
        val cmdSinLote = ComandoOperacionCompras.RegistrarCanjeProducto(
            operacionId = "CANJE-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            loteOrigenNumero = "LOT-OLD",
            cantidadCanjeada = 2.0,
            nuevoLoteNumero = "   ",
            nuevoVencimiento = "2027-12-31",
            guiaCanje = "",
            motivo = "Vencimiento próximo"
        )

        val resultado = caso.ejecutar(cmdSinLote)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("nuevo lote", ignoreCase = true))
    }
}
