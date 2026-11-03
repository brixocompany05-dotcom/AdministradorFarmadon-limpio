package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.datos.ResultadoAnulacionFactura
import com.app.administradorfarmadon.inventario.compartido.logica.ActividadProductoHelper
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarAnulacionFacturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)
    private val mockProductoRef = mockk<DocumentReference>("productoRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProductoSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockFacturasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFacturaRef
        }
        val mockInventarioCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProductoRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("compras_facturas") } returns mockFacturasCol
            every { collection("inventario") } returns mockInventarioCol
            every { collection("movimientos") } returns mockk(relaxed = true)
            every { collection("pedidosAbiertos") } returns mockk(relaxed = true)
            every { collection("pedidosHistorial") } returns mockk(relaxed = true)
        }
        val mockSucursalesCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockSucursalDoc
        }
        val mockFarmaciaDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("sucursales") } returns mockSucursalesCol
        }
        val mockFarmaciasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFarmaciaDoc
        }
        val mockAppDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("farmacias") } returns mockFarmaciasCol
        }
        val mockFarmaciappCol = mockk<CollectionReference>(relaxed = true) {
            every { document("app") } returns mockAppDoc
        }
        every { mockDb.collection("farmaciapp") } returns mockFarmaciappCol

        every { mockTx.get(mockOpRef) } answers { currentOpSnap }
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockProductoRef) } answers { currentProductoSnap }

        every { mockDb.runTransaction<Any>(any()) } answers {
            val func = firstArg<Transaction.Function<Any>>()
            try {
                val res = func.apply(mockTx)
                Tasks.forResult(res)
            } catch (e: Exception) {
                Tasks.forException(e)
            }
        }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    private fun configurarFacturaBase(
        estadoPago: String = "PENDIENTE",
        conItems: Boolean = false
    ) {
        val items = if (conItems) {
            listOf(
                mapOf(
                    "productoId" to "PROD-1",
                    "productoNombre" to "Amoxicilina",
                    "cantidadTotal" to 10.0,
                    "loteNumero" to "LOT-10"
                )
            )
        } else {
            emptyList<Map<String, Any>>()
        }

        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns "FACT-001"
        every { snap.getString("id") } returns "FACT-001"
        every { snap.getString("numeroFactura") } returns "F001-1234"
        every { snap.getString("estadoPago") } returns estadoPago
        every { snap.getString("pedidoId") } returns ""
        every { snap.getString("proveedorId") } returns "PROV-1"
        every { snap.getDouble("montoPagado") } returns 0.0
        every { snap.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snap.get("items") } returns items
        currentFacturaSnap = snap
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }
    }

    @Test
    fun aislarContexto_rechazaOperacionDeOtraFarmacia() = runBlocking {
        val caso = AplicarAnulacionFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-001",
            farmaciaId = "OTRA_FARMACIA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura digitada por error"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun anular_rechazaMotivoCorto() = runBlocking {
        val caso = AplicarAnulacionFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-002",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "err" // Menos de 5 caracteres
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("5 caracteres", ignoreCase = true))
    }

    @Test
    fun anular_rechazaFacturaYaAnulada() = runBlocking {
        configurarFacturaBase(estadoPago = "ANULADA")

        val caso = AplicarAnulacionFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura anulada previamente",
            conDevolucion = false
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun anular_aplicaCorrectamenteYGuardaJournalAtomicamente() = runBlocking {
        configurarFacturaBase(conItems = false)

        val caso = AplicarAnulacionFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-004",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura duplicada en el sistema",
            conDevolucion = false
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockFacturaRef,
                match<Map<String, Any>> {
                    it["estadoPago"] == "ANULADA" &&
                    it["motivoAnulacion"] == "Factura duplicada en el sistema"
                }
            )
            mockTx.set(
                mockOpRef,
                match<Map<String, Any>> {
                    it["tipo"] == "ANULAR_FACTURA" &&
                    it["facturaId"] == "FACT-001" &&
                    it["motivo"] == "Factura duplicada en el sistema"
                }
            )
        }
    }

    /**
     * Con devolución, la ficha se escribe con forma de Padre: totales en
     * cero al vaciarse el lote único, ambos sellos de hora y marca de
     * actividad. Antes del Padre, este camino omitía `actualizadoEn`.
     */
    @Test
    fun anular_conDevolucion_escribePaquetePadreConAmbosSellos() = runBlocking {
        configurarFacturaBase(conItems = true)
        val snapProd = mockk<DocumentSnapshot>(relaxed = true)
        every { snapProd.exists() } returns true
        every { snapProd.get("lotes") } returns mapOf(
            "LOT-10" to mapOf(
                "numero" to "LOT-10",
                "cantidad" to 10.0,
                "costoUnitario" to 5.0,
                "entradas" to listOf(
                    mapOf("factura" to "F001-1234", "cantidad" to 10.0, "costoUnitario" to 5.0)
                )
            )
        )
        currentProductoSnap = snapProd

        val caso = AplicarAnulacionFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-007",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura duplicada en el sistema",
            conDevolucion = true
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductoRef,
                match<Map<String, Any>> {
                    it["stock"] == 0.0 &&
                    it["stockTotal"] == 0.0 &&
                    it["vencimientoMasCercano"] == "" &&
                    it.containsKey("actualizadoEl") &&
                    it.containsKey("actualizadoEn") &&
                    it[ActividadProductoHelper.CAMPO_TUVO_ACTIVIDAD] == true
                }
            )
        }
    }

    @Test
    fun anular_mismoIdMismaHuellaDevuelveYaAplicada() = runBlocking {
        configurarFacturaBase()
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-005",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura digitada con RUC incorrecto",
            conDevolucion = false
        )
        val huella = HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }

        val caso = AplicarAnulacionFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun anular_mismoIdDistintaHuellaDevuelveConflicto() = runBlocking {
        configurarFacturaBase()
        val cmd = ComandoOperacionCompras.AnularFactura(
            operacionId = "ANULAR-006",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            motivo = "Factura digitada con RUC incorrecto",
            conDevolucion = false
        )

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns "HUELLA_TOTALMENTE_DIFERENTE"
        }

        val caso = AplicarAnulacionFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Conflicto)
    }
}
