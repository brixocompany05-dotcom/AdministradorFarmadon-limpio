package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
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

class AplicarSaldoProveedorTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)
    private val mockProveedorRef = mockk<DocumentReference>("proveedorRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProveedorSnap: DocumentSnapshot = mockk(relaxed = true)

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

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("compras_facturas") } returns mockFacturasCol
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
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockProveedorRef) } answers { currentProveedorSnap }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    @Test
    fun `aplicar credito parcial a otra factura reduce saldo pendiente y registra abono de credito`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 100.0
        val historialProv = listOf(
            mapOf(
                "id" to "nc-mov-1",
                "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
                "monto" to 100.0,
                "creditoId" to "NC-001",
                "notaCreditoId" to "NC-001",
                "numeroDocumento" to "NC-001"
            )
        )
        every { provSnap.get("historialSaldoAFavor") } returns historialProv
        currentProveedorSnap = provSnap

        val facSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap.exists() } returns true
        every { facSnap.getString("proveedorId") } returns "PROV_1"
        every { facSnap.getString("estadoPago") } returns "PENDIENTE"
        every { facSnap.getDouble("montoTotal") } returns 80.0
        every { facSnap.getDouble("montoPagado") } returns 0.0
        every { facSnap.get("abonos") } returns emptyList<Map<String, Any>>()
        currentFacturaSnap = facSnap

        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_APLICAR_1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    notaCreditoId = "NC-001",
                    numeroDocumento = "NC-001",
                    monto = 40.0
                )
            ),
            notas = "Aplicación parcial de crédito"
        )

        val resultado = caso.aplicarCreditoFactura(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.Aplicada)

        // Verifica que se actualizó el proveedor reduciendo saldo a 60.0
        verify {
            mockTx.update(
                mockProveedorRef,
                match<Map<String, Any>> { map ->
                    val saldo = map["saldoAFavor"] as? Double
                    saldo != null && Math.abs(saldo - 60.0) < 0.01
                }
            )
        }

        // Verifica que se actualizó la factura con abono de 40.0 y estado ABONO PARCIAL
        verify {
            mockTx.update(
                mockFacturaRef,
                match<Map<String, Any>> { map ->
                    val pagado = map["montoPagado"] as? Double
                    val estado = map["estadoPago"] as? String
                    pagado == 40.0 && estado == "ABONO PARCIAL"
                }
            )
        }
    }

    @Test
    fun `aplicar credito total a otra factura cubre la factura y cambia estado a CUBIERTA POR CREDITO`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 80.0
        val historialProv = listOf(
            mapOf(
                "id" to "nc-mov-1",
                "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
                "monto" to 80.0,
                "creditoId" to "NC-001",
                "notaCreditoId" to "NC-001",
                "numeroDocumento" to "NC-001"
            )
        )
        every { provSnap.get("historialSaldoAFavor") } returns historialProv
        currentProveedorSnap = provSnap

        val facSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap.exists() } returns true
        every { facSnap.getString("proveedorId") } returns "PROV_1"
        every { facSnap.getString("estadoPago") } returns "PENDIENTE"
        every { facSnap.getDouble("montoTotal") } returns 50.0
        every { facSnap.getDouble("montoPagado") } returns 0.0
        every { facSnap.get("abonos") } returns emptyList<Map<String, Any>>()
        currentFacturaSnap = facSnap

        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_APLICAR_TOTAL",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    notaCreditoId = "NC-001",
                    numeroDocumento = "NC-001",
                    monto = 50.0
                )
            )
        )

        val resultado = caso.aplicarCreditoFactura(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.Aplicada)

        // Estado contable honesto: CUBIERTA POR CRÉDITO
        verify {
            mockTx.update(
                mockFacturaRef,
                match<Map<String, Any>> { map ->
                    val pagado = map["montoPagado"] as? Double
                    val estado = map["estadoPago"] as? String
                    pagado == 50.0 && estado == "CUBIERTA POR CRÉDITO"
                }
            )
        }
    }

    @Test
    fun `utilizar la misma nota dos veces descuenta ordenadamente su saldo disponible`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        // Proveedor donde la nota NC-001 de 100 ya tuvo un consumo previo de 60
        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 40.0
        val historialProv = listOf(
            mapOf(
                "id" to "nc-mov-1",
                "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
                "monto" to 100.0,
                "creditoId" to "NC-001",
                "notaCreditoId" to "NC-001",
                "numeroDocumento" to "NC-001"
            ),
            mapOf(
                "id" to "uso-previo-1",
                "tipo" to "USO_CREDITO_FACTURA",
                "monto" to 60.0,
                "creditoId" to "NC-001"
            )
        )
        every { provSnap.get("historialSaldoAFavor") } returns historialProv
        currentProveedorSnap = provSnap

        val facSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap.exists() } returns true
        every { facSnap.getString("proveedorId") } returns "PROV_1"
        every { facSnap.getDouble("montoTotal") } returns 100.0
        every { facSnap.getDouble("montoPagado") } returns 0.0
        currentFacturaSnap = facSnap

        val caso = AplicarSaldoProveedor(mockDb)

        // Intento 1: consumir los 40 restantes -> debe ser exitoso
        val cmdValido = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_APLICAR_SEGUNDA_VEZ",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    monto = 40.0
                )
            )
        )
        val res1 = caso.aplicarCreditoFactura(cmdValido)
        assertTrue(res1 is ResultadoOperacionFinanciera.Aplicada)

        // Intento 2: intentar consumir 50 cuando solo quedan 40 -> debe fallar
        val cmdInvalido = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_APLICAR_EXCESO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    monto = 50.0
                )
            )
        )
        val res2 = caso.aplicarCreditoFactura(cmdInvalido)
        assertTrue(res2 is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun `intentar superar el disponible de una nota es rechazado honestamente`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 50.0
        every { provSnap.get("historialSaldoAFavor") } returns listOf(
            mapOf(
                "id" to "nc-1",
                "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO",
                "monto" to 50.0,
                "creditoId" to "NC-001"
            )
        )
        currentProveedorSnap = provSnap

        val facSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap.exists() } returns true
        every { facSnap.getString("proveedorId") } returns "PROV_1"
        every { facSnap.getDouble("montoTotal") } returns 100.0
        currentFacturaSnap = facSnap

        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_SUPERAR_DISP",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    monto = 60.0
                )
            )
        )

        val res = caso.aplicarCreditoFactura(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("no puedes aplicar"))
    }

    @Test
    fun `aplicar credito a factura de otro proveedor es rechazado`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 100.0
        every { provSnap.get("historialSaldoAFavor") } returns listOf(
            mapOf("id" to "nc-1", "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO", "monto" to 100.0, "creditoId" to "NC-001")
        )
        currentProveedorSnap = provSnap

        // Factura pertenece a PROV_OTRO
        val facSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap.exists() } returns true
        every { facSnap.getString("proveedorId") } returns "PROV_OTRO"
        every { facSnap.getDouble("montoTotal") } returns 80.0
        currentFacturaSnap = facSnap

        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_OTRO_PROV",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_MIO",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    monto = 30.0
                )
            )
        )

        val res = caso.aplicarCreditoFactura(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("mismo proveedor"))
    }

    @Test
    fun `reembolso parcial o total con comprobante reduce el credito del proveedor`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 150.0
        val historialProv = listOf(
            mapOf("id" to "nc-1", "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO", "monto" to 150.0, "creditoId" to "NC-001", "numeroDocumento" to "NC-001")
        )
        every { provSnap.get("historialSaldoAFavor") } returns historialProv
        currentProveedorSnap = provSnap

        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarReembolsoSaldo(
            operacionId = "OP_REEMBOLSO_1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            comprobante = "TRANSF-9988",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    monto = 50.0
                )
            ),
            motivo = "Reembolso bancario recibido del proveedor"
        )

        val res = caso.registrarReembolso(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        // Verifica que se redujo a 100.0
        verify {
            mockTx.update(
                mockProveedorRef,
                match<Map<String, Any>> { map ->
                    val saldo = map["saldoAFavor"] as? Double
                    saldo != null && Math.abs(saldo - 100.0) < 0.01
                }
            )
        }

        // Verifica journal con aclaración honesta de caja
        verify {
            mockTx.set(
                mockOpRef,
                match<Map<String, Any>> { map ->
                    val tipo = map["tipo"] as? String
                    val notaCaja = map["notaCaja"] as? String
                    tipo == "REGISTRAR_REEMBOLSO" && notaCaja?.contains("No ingresa automáticamente a Caja") == true
                }
            )
        }
    }

    @Test
    fun `reembolso sin comprobante es rechazado honestamente`() = runBlocking {
        val caso = AplicarSaldoProveedor(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarReembolsoSaldo(
            operacionId = "OP_REEMBOLSO_VACIO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Administrador",
            proveedorId = "PROV_1",
            comprobante = "   ",
            monto = 50.0
        )

        val res = caso.registrarReembolso(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("comprobante"))
    }

    @Test
    fun `dos tablets usando notas diferentes no generan conflicto de datos`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val provSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { provSnap.exists() } returns true
        every { provSnap.getDouble("saldoAFavor") } returns 150.0
        val historialProv = listOf(
            mapOf("id" to "nc-1", "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO", "monto" to 100.0, "creditoId" to "NC-001", "numeroDocumento" to "NC-001"),
            mapOf("id" to "nc-2", "tipo" to "SALDO_A_FAVOR_NOTA_CREDITO", "monto" to 50.0, "creditoId" to "NC-002", "numeroDocumento" to "NC-002")
        )
        every { provSnap.get("historialSaldoAFavor") } returns historialProv
        currentProveedorSnap = provSnap

        val facSnap1 = mockk<DocumentSnapshot>(relaxed = true)
        every { facSnap1.exists() } returns true
        every { facSnap1.getString("proveedorId") } returns "PROV_1"
        every { facSnap1.getDouble("montoTotal") } returns 100.0
        currentFacturaSnap = facSnap1

        val caso = AplicarSaldoProveedor(mockDb)

        // Tablet 1 usa NC-001 (100.0)
        val cmdTablet1 = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_TAB1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "tablet1@farmacia.com",
            usuarioNombre = "Tablet 1",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(creditoId = "NC-001", monto = 100.0)
            )
        )
        val res1 = caso.aplicarCreditoFactura(cmdTablet1)
        assertTrue(res1 is ResultadoOperacionFinanciera.Aplicada)

        // Tablet 2 usa NC-002 (50.0)
        val cmdTablet2 = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "OP_TAB2",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "tablet2@farmacia.com",
            usuarioNombre = "Tablet 2",
            proveedorId = "PROV_1",
            facturaDestinoId = "FAC_DESTINO_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(creditoId = "NC-002", monto = 50.0)
            )
        )
        val res2 = caso.aplicarCreditoFactura(cmdTablet2)
        assertTrue(res2 is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun `historial siempre coincide con el saldo disponible calculado`() {
        val historial = listOf(
            MovimientoSaldoProveedor(
                id = "nc-1",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 100.0,
                creditoId = "NC-001",
                numeroDocumento = "NC-001"
            ),
            MovimientoSaldoProveedor(
                id = "nc-2",
                tipo = "SALDO_A_FAVOR_NOTA_CREDITO",
                monto = 80.0,
                creditoId = "NC-002",
                numeroDocumento = "NC-002"
            ),
            MovimientoSaldoProveedor(
                id = "uso-1",
                tipo = "USO_CREDITO_FACTURA",
                monto = 30.0,
                creditoId = "NC-001"
            ),
            MovimientoSaldoProveedor(
                id = "reembolso-1",
                tipo = "REEMBOLSO_CREDITO",
                monto = 50.0,
                creditoId = "NC-002"
            )
        )
        val proveedor = Proveedor(
            id = "PROV_1",
            saldoAFavor = 100.0, // (100 - 30) + (80 - 50) = 70 + 30 = 100
            historialSaldoAFavor = historial
        )

        val disponibles = proveedor.calcularCreditosDisponibles()
        assertEquals(2, disponibles.size)

        val nc1 = disponibles.first { it.creditoId == "NC-001" }
        assertEquals(70.0, nc1.montoDisponible, 0.001)

        val nc2 = disponibles.first { it.creditoId == "NC-002" }
        assertEquals(30.0, nc2.montoDisponible, 0.001)

        val sumaDisponibles = disponibles.sumOf { it.montoDisponible }
        assertEquals(proveedor.saldoAFavor, sumaDisponibles, 0.001)
    }

    @Test
    fun `R1 aislamiento entre farmacias y sucursales rechaza aplicacion con tenant ajeno`() = runBlocking {
        val caso = AplicarSaldoProveedor(mockDb)

        val cmdFarmaciaAjena = ComandoOperacionCompras.AplicarCreditoFactura(
            operacionId = "op-aislamiento-1",
            farmaciaId = "FARMACIA_AJENA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "dueno@farmadon.com",
            usuarioNombre = "Dueño",
            proveedorId = "PROV_1",
            facturaDestinoId = "FACT_1",
            consumosNotas = listOf(
                ComandoOperacionCompras.ConsumoCreditoNota(
                    creditoId = "NC-001",
                    numeroDocumento = "NC-001",
                    monto = 50.0
                )
            ),
            usuarioRol = "Administrador"
        )

        val resFarmaciaAjena = caso.aplicarCreditoFactura(cmdFarmaciaAjena)
        assertTrue(resFarmaciaAjena is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((resFarmaciaAjena as ResultadoOperacionFinanciera.ErrorPermanente).error is SecurityException)

        val cmdSucursalAjena = cmdFarmaciaAjena.copy(
            operacionId = "op-aislamiento-2",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_AJENA"
        )
        val resSucursalAjena = caso.aplicarCreditoFactura(cmdSucursalAjena)
        assertTrue(resSucursalAjena is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((resSucursalAjena as ResultadoOperacionFinanciera.ErrorPermanente).error is SecurityException)
    }
}
