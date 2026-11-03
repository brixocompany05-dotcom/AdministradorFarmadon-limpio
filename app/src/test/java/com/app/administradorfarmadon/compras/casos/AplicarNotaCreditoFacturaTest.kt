package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarNotaCreditoFacturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)
    private val mockProveedorRef = mockk<DocumentReference>("proveedorRef", relaxed = true)
    private val mockPedidoRef = mockk<DocumentReference>("pedidoRef", relaxed = true)
    private val mockInventarioRef = mockk<DocumentReference>("inventarioRef", relaxed = true)
    private val mockMovimientoRef = mockk<DocumentReference>("movimientoRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProveedorSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentPedidoSnap: DocumentSnapshot = mockk(relaxed = true)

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
        val mockProveedoresCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProveedorRef
        }
        val mockPedidosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockPedidoRef
        }
        val mockInventarioCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockInventarioRef
        }
        val mockMovimientosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockMovimientoRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("compras_facturas") } returns mockFacturasCol
            every { collection("proveedores") } returns mockProveedoresCol
            every { collection("pedidosAbiertos") } returns mockPedidosCol
            every { collection("pedidosHistorial") } returns mockPedidosCol
            every { collection("inventario") } returns mockInventarioCol
            every { collection("movimientos") } returns mockMovimientosCol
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

        every { mockDb.runTransaction<Any>(any()) } answers {
            val fn = firstArg<Transaction.Function<Any>>()
            try {
                val result = fn.apply(mockTx)
                Tasks.forResult(result)
            } catch (e: Exception) {
                Tasks.forException(e)
            }
        }

        every { mockTx.get(mockOpRef) } answers { currentOpSnap }
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockProveedorRef) } answers { currentProveedorSnap }
        every { mockTx.get(mockPedidoRef) } answers { currentPedidoSnap }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    private fun buildCmd(
        operacionId: String = "NC-001",
        farmaciaId: String = "FARMACIA_TEST",
        sucursalId: String = "SUCURSAL_CENTRAL",
        facturaId: String = "FACT-001",
        numeroDocumento: String = "NC-F001-12",
        monto: Double = 50.0,
        motivo: String = "Descuento comercial por pronto pago o merma"
    ) = ComandoOperacionCompras.RegistrarNotaCreditoFactura(
        operacionId = operacionId,
        farmaciaId = farmaciaId,
        sucursalId = sucursalId,
        usuarioEmail = "administrador@farmadon.pe",
        usuarioNombre = "Admin",
        facturaId = facturaId,
        numeroDocumento = numeroDocumento,
        monto = monto,
        motivo = motivo
    )

    private fun configurarFactura(
        total: Double = 100.0,
        montoPagado: Double = 0.0,
        abonos: List<Map<String, Any>> = emptyList(),
        ajustes: List<Map<String, Any>> = emptyList(),
        proveedorId: String = "PROV-1",
        proveedorNombre: String = "Distribuidora Lima",
        esAnulada: Boolean = false
    ) {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.getString("id") } returns "FACT-001"
        every { snap.getString("numeroFactura") } returns "F001-100"
        every { snap.getString("proveedorId") } returns proveedorId
        every { snap.getString("proveedorNombre") } returns proveedorNombre
        every { snap.getString("estadoPago") } returns if (esAnulada) "ANULADA" else if (montoPagado >= total) "PAGADA" else if (montoPagado > 0) "ABONO PARCIAL" else "PENDIENTE"
        every { snap.getDouble("montoTotal") } returns total
        every { snap.getDouble("montoAcumulado") } returns total
        every { snap.getDouble("montoPagado") } returns montoPagado
        every { snap.get("abonos") } returns abonos
        every { snap.get("ajustesFactura") } returns ajustes
        every { snap.get("items") } returns emptyList<Map<String, Any>>()
        every { snap.getString("pedidoId") } returns ""
        currentFacturaSnap = snap
    }

    private fun configurarProveedor(saldoAFavor: Double = 0.0, exists: Boolean = true) {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns exists
        every { snap.getDouble("saldoAFavor") } returns saldoAFavor
        every { snap.get("historialSaldoAFavor") } returns emptyList<Map<String, Any>>()
        currentProveedorSnap = snap
    }

    @Test
    fun `NC sobre factura pendiente reduce lo adeudado sin generar credito`() = runBlocking {
        configurarFactura(total = 100.0, montoPagado = 0.0)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd(monto = 40.0))

        assertTrue("Debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        // Se actualiza la factura con el ajuste
        verify(atLeast = 1) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
        // No genera crédito nuevo, así que no actualiza proveedores
        verify(exactly = 0) { mockTx.update(mockProveedorRef, any<Map<String, Any>>()) }
        // Se guarda en operaciones_compras
        verify(atLeast = 1) { mockTx.set(mockOpRef, any()) }
    }

    @Test
    fun `NC sobre factura pagada genera credito disponible identificado para el proveedor`() = runBlocking {
        // Factura totalmente pagada (100.0 de 100.0)
        configurarFactura(total = 100.0, montoPagado = 100.0)
        configurarProveedor(saldoAFavor = 10.0, exists = true)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd(monto = 30.0))

        assertTrue("Debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        // Se actualiza la factura
        verify(atLeast = 1) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
        // Se actualiza el proveedor con el nuevo saldo a favor (+30.0)
        verify(atLeast = 1) { mockTx.update(mockProveedorRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `NC mayor que el saldo pendiente cubre la deuda y genera credito por el exceso`() = runBlocking {
        // Total 100, pagado 80, deuda 20
        configurarFactura(total = 100.0, montoPagado = 80.0)
        configurarProveedor(saldoAFavor = 0.0, exists = true)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        // NC por 50: cubre los 20 pendientes y deja 30 a favor
        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd(monto = 50.0))

        assertTrue("Debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        verify(atLeast = 1) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
        verify(atLeast = 1) { mockTx.update(mockProveedorRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `proveedor inexistente al generar credito detiene la operacion honestamente`() = runBlocking {
        // Factura pagada por 100, la NC de 40 generaría crédito
        configurarFactura(total = 100.0, montoPagado = 100.0)
        configurarProveedor(exists = false) // Proveedor no existe
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd(monto = 40.0))

        assertTrue("Debe ser ErrorPermanente porque no existe el proveedor", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("no existe en el sistema"))
        // No debe haberse escrito ninguna actualización
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { mockTx.set(mockOpRef, any()) }
    }

    @Test
    fun `NC duplicada con misma huella retorna YaAplicada`() = runBlocking {
        val cmd = buildCmd()
        val huella = com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())
        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(cmd)

        assertTrue("Debe ser YaAplicada", res is ResultadoOperacionFinanciera.YaAplicada)
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `conflicto por monto distinto bajo el mismo operacionId retorna Conflicto`() = runBlocking {
        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns "OTRA_HUELLA_DIFERENTE"
        }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd())

        assertTrue("Debe ser Conflicto", res is ResultadoOperacionFinanciera.Conflicto)
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `reintento con ID existente en la factura retorna YaAplicada`() = runBlocking {
        val cmd = buildCmd(operacionId = "OP-RETRY-123")
        val huella = com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }
        val ajusteExistente = mapOf(
            "id" to "OP-RETRY-123",
            "numeroDocumento" to cmd.numeroDocumento,
            "monto" to cmd.monto,
            "huella" to huella
        )
        configurarFactura(total = 100.0, ajustes = listOf(ajusteExistente))

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(cmd)

        assertTrue("Debe ser YaAplicada por ajuste existente", res is ResultadoOperacionFinanciera.YaAplicada)
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `aislamiento entre sucursales rechaza operacion si no coincide contexto`() = runBlocking {
        val cmd = buildCmd(sucursalId = "SUCURSAL_SUR")

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(cmd)

        assertTrue("Debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("sucursal"))
        verify(exactly = 0) { mockDb.runTransaction<Any>(any()) }
    }

    @Test
    fun `confirmacion de que el stock no se modifica durante la nota de credito`() = runBlocking {
        configurarFactura(total = 100.0, montoPagado = 0.0)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarNotaCreditoFactura(mockDb)
        val res = puerta.ejecutar(buildCmd(monto = 50.0))

        assertTrue("Debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        // R13 / Criterio de cierre: inventario y movimientos NUNCA se tocan en nota de crédito
        verify(exactly = 0) { mockTx.update(mockInventarioRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { mockTx.set(mockInventarioRef, any()) }
        verify(exactly = 0) { mockTx.set(mockMovimientoRef, any()) }
        verify(exactly = 0) { mockTx.update(mockMovimientoRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `visualizacion de Cubierta por nota de credito cuando la NC cubre el total`() {
        val estado = CalculoFinancieroFactura.clasificarEstadoPago(
            saldoPendiente = 0.0,
            totalAbonadoVigente = 0.0,
            esAnulada = false,
            totalPapel = 100.0,
            totalAjustes = 100.0,
            dineroReal = 0.0,
            creditoAplicado = 0.0
        )
        assertEquals("CUBIERTA POR NC", estado)

        val fact = FacturaCompra(
            id = "F1",
            montoTotal = 100.0,
            estadoPago = "CUBIERTA POR NC",
            ajustesFactura = listOf(
                com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura(monto = 100.0)
            )
        )
        assertTrue("Debe identificarse como cubierta por nota de crédito", fact.esCubiertaPorNotaCredito)
        assertFalse("No debe marcarse como cubierta por crédito", fact.esCubiertaPorCredito)
    }
}
