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

class AplicarCorreccionIngresoDirectoTest {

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
    fun aplicarCorreccionIngresoDirecto_rechazaUsuarioSinAutorizacion() = runBlocking {
        SessionManager.testRol = "Cajero"
        val caso = AplicarCorreccionIngresoDirecto(mockDb)
        val cmd = ComandoOperacionCompras.CorregirIngresoDirecto(
            operacionId = "CORR-AUTH",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmadon.pe",
            usuarioNombre = "Cajero",
            usuarioRol = "Cajero",
            productId = "PROD-1",
            loteNumero = "LOT-1",
            motivo = "Ajuste de inventario"
        )

        val resultado = caso.ejecutar(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("administración", ignoreCase = true) || error.causa.contains("dueño", ignoreCase = true))
    }

    @Test
    fun aplicarCorreccionIngresoDirecto_rechazaMotivoVacio() = runBlocking {
        val caso = AplicarCorreccionIngresoDirecto(mockDb)
        val cmdSinMotivo = ComandoOperacionCompras.CorregirIngresoDirecto(
            operacionId = "CORR-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            loteNumero = "LOT-ADJ",
            motivo = "    "
        )

        val resultado = caso.ejecutar(cmdSinMotivo)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("motivo", ignoreCase = true))
    }

    @Test
    fun `bloquea borrado de lote no comercial con varios origenes`() = runBlocking {
        val mockTx = mockk<com.google.firebase.firestore.Transaction>(relaxed = true)
        val mockOpRef = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true)
        val mockProdRef = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true)
        val mockMovRef = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true)

        val mockOpCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document(any()) } returns mockOpRef
        }
        val mockProdCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document(any()) } returns mockProdRef
        }
        val mockMovCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document(any()) } returns mockMovRef
        }

        val mockSucursalDoc = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true) {
            io.mockk.every { collection("operaciones_compras") } returns mockOpCol
            io.mockk.every { collection("inventario") } returns mockProdCol
            io.mockk.every { collection("movimientos") } returns mockMovCol
        }
        val mockSucursalesCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document(any()) } returns mockSucursalDoc
        }
        val mockFarmaciaDoc = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true) {
            io.mockk.every { collection("sucursales") } returns mockSucursalesCol
        }
        val mockFarmaciasCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document(any()) } returns mockFarmaciaDoc
        }
        val mockAppDoc = mockk<com.google.firebase.firestore.DocumentReference>(relaxed = true) {
            io.mockk.every { collection("farmacias") } returns mockFarmaciasCol
        }
        val mockFarmaciappCol = mockk<com.google.firebase.firestore.CollectionReference>(relaxed = true) {
            io.mockk.every { document("app") } returns mockAppDoc
        }
        io.mockk.every { mockDb.collection("farmaciapp") } returns mockFarmaciappCol

        io.mockk.every { mockDb.runTransaction<Any>(any()) } answers {
            val fn = firstArg<com.google.firebase.firestore.Transaction.Function<Any>>()
            try {
                val res = fn.apply(mockTx)
                com.google.android.gms.tasks.Tasks.forResult(res)
            } catch (e: Exception) {
                com.google.android.gms.tasks.Tasks.forException(e)
            }
        }

        val opSnap = mockk<com.google.firebase.firestore.DocumentSnapshot>(relaxed = true) {
            io.mockk.every { exists() } returns false
        }
        io.mockk.every { mockTx.get(mockOpRef) } returns opSnap

        // Lote no comercial con entradas de MUESTRA y DONACION
        val loteData = mutableMapOf<String, Any>(
            "numero" to "LOT-MULTI",
            "vencimiento" to "12/2028",
            "cantidad" to 20.0,
            "cantidadBloqueada" to 0.0,
            "ventasRegistradas" to 0.0,
            "entradas" to listOf(
                mapOf("factura" to "AJUSTE", "tipo" to "MUESTRA"),
                mapOf("factura" to "AJUSTE", "tipo" to "DONACION")
            )
        )
        val prodSnap = mockk<com.google.firebase.firestore.DocumentSnapshot>(relaxed = true)
        io.mockk.every { prodSnap.exists() } returns true
        io.mockk.every { prodSnap.getString("nombre") } returns "Ibuprofeno"
        io.mockk.every { prodSnap.get("lotes") } returns mapOf("lote_lot_multi" to loteData)
        io.mockk.every { mockTx.get(mockProdRef) } returns prodSnap

        val caso = AplicarCorreccionIngresoDirecto(mockDb)
        val cmd = ComandoOperacionCompras.CorregirIngresoDirecto(
            operacionId = "CORR-MULTI",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            usuarioRol = "Administrador",
            productId = "PROD-1",
            loteNumero = "LOT-MULTI",
            motivo = "Anular ingreso de muestra erróneo"
        )

        val resultado = caso.ejecutar(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("junta mercadería de 2 ingresos distintos", ignoreCase = true))
    }
}
