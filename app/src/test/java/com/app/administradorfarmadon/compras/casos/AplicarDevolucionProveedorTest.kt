package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarDevolucionProveedorTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockProductoRef = mockk<DocumentReference>("productoRef", relaxed = true)
    private val mockReclamoRef = mockk<DocumentReference>("reclamoRef", relaxed = true)
    private val mockMovimientoRef = mockk<DocumentReference>("movimientoRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)
    private val mockPedidoRef = mockk<DocumentReference>("pedidoRef", relaxed = true)
    private val mockSaldoRef = mockk<DocumentReference>("saldoRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProductoSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentPedidoSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockInventarioCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProductoRef
        }
        val mockReclamosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockReclamoRef
        }
        val mockMovimientosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockMovimientoRef
        }
        val mockFacturasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFacturaRef
        }
        val mockPedidosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockPedidoRef
        }
        val mockProveedoresCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockSaldoRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("inventario") } returns mockInventarioCol
            every { collection("reclamos_proveedores") } returns mockReclamosCol
            every { collection("reclamos_proveedor") } returns mockReclamosCol
            every { collection("movimientos") } returns mockMovimientosCol
            every { collection("compras_facturas") } returns mockFacturasCol
            every { collection("pedidosAbiertos") } returns mockPedidosCol
            every { collection("pedidosHistorial") } returns mockPedidosCol
            every { collection("proveedores") } returns mockProveedoresCol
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
        every { mockTx.get(mockProductoRef) } answers { currentProductoSnap }
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockPedidoRef) } answers { currentPedidoSnap }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    private fun buildCmd(
        operacionId: String = "DEV-001",
        farmaciaId: String = "FARMACIA_TEST",
        sucursalId: String = "SUCURSAL_CENTRAL",
        productId: String = "PROD-123",
        loteNumero: String = "LOT-01",
        cantidadDevuelta: Double = 5.0,
        guiaRetiro: String = "GUIA-123",
        motivo: String = "Producto vencido"
    ) = ComandoOperacionCompras.RegistrarDevolucionProveedor(
        operacionId = operacionId,
        farmaciaId = farmaciaId,
        sucursalId = sucursalId,
        usuarioEmail = "farmaceutico@farmadon.pe",
        usuarioNombre = "Juan Perez",
        productId = productId,
        loteNumero = loteNumero,
        cantidadDevuelta = cantidadDevuelta,
        guiaRetiro = guiaRetiro,
        motivo = motivo,
        modalidadCompensacion = "NOTA_CREDITO_DINERO"
    )

    private fun configurarProducto(
        loteNumero: String = "LOT-01",
        cantidad: Double = 10.0,
        factura: String = "F001-100",
        proveedorId: String = "PROV-1"
    ) {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.getString("nombre") } returns "Paracetamol 500mg"
        every { snap.getDouble("stockTotal") } returns cantidad
        val lotesMap = mapOf(
            loteNumero to mapOf(
                "numero" to loteNumero,
                "cantidad" to cantidad,
                "cantidadBloqueada" to 0.0,
                "factura" to factura,
                "proveedorId" to proveedorId,
                "proveedor" to "Bayer"
            )
        )
        every { snap.get("lotes") } returns lotesMap
        currentProductoSnap = snap
    }

    @Test
    fun `devolucion formal exitosa descuenta stock, crea reclamo pendiente de NC y no toca dinero`() = runBlocking {
        configurarProducto(cantidad = 10.0, factura = "F001-100")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }
        currentFacturaSnap = mockk(relaxed = true) { every { exists() } returns true; every { getString("pedidoId") } returns "" }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(buildCmd(cantidadDevuelta = 5.0))

        assertTrue("Debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
        val aplicada = res as ResultadoOperacionFinanciera.Aplicada
        assertTrue(aplicada.mensaje.contains("stock actualizado"))
        assertTrue(aplicada.mensaje.contains("Nota de crédito pendiente"))

        // Verificar que se actualizó el producto
        verify(atLeast = 1) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
        // Verificar que se registró el Kardex
        verify(atLeast = 1) { mockTx.set(mockMovimientoRef, any()) }
        // Verificar que se registró el reclamo
        verify(atLeast = 1) { mockTx.set(mockReclamoRef, any()) }
        // Verificar que NO se tocó la factura (inventario nunca toca finanzas)
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { mockTx.set(mockFacturaRef, any()) }
        // Verificar que NO se tocó el saldo a favor
        verify(exactly = 0) { mockTx.update(mockSaldoRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { mockTx.set(mockSaldoRef, any()) }
    }

    @Test
    fun `devolucion repetida con misma huella retorna YaAplicada`() = runBlocking {
        val cmd = buildCmd()
        val huella = com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())
        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(cmd)

        assertTrue("Debe ser YaAplicada", res is ResultadoOperacionFinanciera.YaAplicada)
        verify(exactly = 0) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `mas unidades que las disponibles es rechazado sin modificar inventario`() = runBlocking {
        configurarProducto(cantidad = 3.0, factura = "F001-100")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(buildCmd(cantidadDevuelta = 5.0))

        assertTrue("Debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("disponibles"))
        verify(exactly = 0) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `lote formal sin factura es rechazado antes de descontar stock`() = runBlocking {
        // Lote sin factura y que no es S/C
        configurarProducto(cantidad = 10.0, factura = "")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(buildCmd())

        assertTrue("Debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("factura válido"))
        verify(exactly = 0) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `lote SC permite devolucion fisica sin requerir factura formal`() = runBlocking {
        configurarProducto(cantidad = 10.0, factura = "S/C")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(buildCmd(cantidadDevuelta = 2.0))

        assertTrue("Debe ser Aplicada para lote S/C", res is ResultadoOperacionFinanciera.Aplicada)
        verify(atLeast = 1) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { mockTx.update(mockFacturaRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `lote que no existe o cambio durante el guardado es rechazado`() = runBlocking {
        // El producto en Firestore no tiene el lote LOT-01
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.get("lotes") } returns emptyMap<String, Any>()
        currentProductoSnap = snap
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(buildCmd(loteNumero = "LOT-01"))

        assertTrue("Debe ser ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("no existe en inventario"))
        verify(exactly = 0) { mockTx.update(mockProductoRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `aislamiento entre sucursales rechaza devolucion si contexto no coincide`() = runBlocking {
        // El comando pide SUCURSAL_NORTE pero la sesión está en SUCURSAL_CENTRAL
        val cmd = buildCmd(sucursalId = "SUCURSAL_NORTE")

        val puerta = AplicarDevolucionProveedor(mockDb)
        val res = puerta.ejecutar(cmd)

        assertTrue("Debe ser ErrorPermanente por contexto inválido", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("sucursal"))
        verify(exactly = 0) { mockDb.runTransaction<ResultadoOperacionFinanciera>(any()) }
    }
}
