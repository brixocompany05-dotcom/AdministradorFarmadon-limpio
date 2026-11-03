package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.HuellaOperacionCompras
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarAnexarFacturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockPedidoRef = mockk<DocumentReference>("pedidoRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentPedidoSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"
        SessionManager.testImpuestoTasa = 18.0

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockPedidosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockPedidoRef
        }
        val mockFacturasCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockFacturaRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("pedidosAbiertos") } returns mockPedidosCol
            every { collection("pedidosHistorial") } returns mockPedidosCol
            every { collection("compras_facturas") } returns mockFacturasCol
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
        every { mockTx.get(mockPedidoRef) } answers { currentPedidoSnap }
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }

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
        SessionManager.testImpuestoTasa = null
    }

    private fun configurarPedidoBase(
        estado: String = "RECIBIDO",
        conRecepcionSinComprobante: Boolean = true
    ) {
        val recepciones = if (conRecepcionSinComprobante) {
            listOf(
                mapOf(
                    "id" to "REC-001",
                    "numeroFactura" to "S/C",
                    "tipo" to "RECEPCION",
                    "items" to listOf(
                        mapOf(
                            "productoId" to "PROD-1",
                            "productoNombre" to "Paracetamol 500mg",
                            "cantidadTotal" to 10.0,
                            "costoTotalReal" to 100.0,
                            "loteNumero" to "LOT-100",
                            "vencimiento" to "05/2028"
                        )
                    )
                )
            )
        } else {
            emptyList<Map<String, Any>>()
        }

        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns "PED-001"
        every { snap.reference } returns mockPedidoRef
        every { snap.getString("estado") } returns estado
        every { snap.getString("proveedorId") } returns "PROV-001"
        every { snap.getString("proveedorNombre") } returns "Distribuidora Médica"
        every { snap.getString("proveedorRuc") } returns "20123456789"
        every { snap.getString("numeroOrden") } returns "OC-2026-001"
        every { snap.getDouble("montoFacturadoReal") } returns 0.0
        every { snap.get("recepciones") } returns recepciones
        every { snap.get("bitacora") } returns emptyList<Map<String, Any>>()
        currentPedidoSnap = snap
        currentFacturaSnap = mockk(relaxed = true) { every { exists() } returns false }
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }
    }

    @Test
    fun aislarContexto_rechazaOperacionDeOtraFarmacia() = runBlocking {
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-001",
            farmaciaId = "OTRA_FARMACIA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 150.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun anexar_rechazaNumeroComprobanteSinComprobante() = runBlocking {
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-002",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "S/C",
            montoTotal = 150.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("número real del comprobante", ignoreCase = true))
    }

    @Test
    fun anexar_rechazaMontoCeroONegativo() = runBlocking {
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 0.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("mayor a 0", ignoreCase = true))
    }

    @Test
    fun anexar_rechazaOrdenCancelada() = runBlocking {
        configurarPedidoBase(estado = "CANCELADO")
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-004",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 150.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("CANCELADA", ignoreCase = true))
    }

    @Test
    fun anexar_rechazaSiOrdenNoTieneRecepcionesSinComprobante() = runBlocking {
        configurarPedidoBase(conRecepcionSinComprobante = false)
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-005",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 150.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("aún no recibe mercadería", ignoreCase = true))
    }

    @Test
    fun anexar_rechazaSiFacturaYaExiste() = runBlocking {
        configurarPedidoBase()
        currentFacturaSnap = mockk(relaxed = true) { every { exists() } returns true }

        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-006",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 150.0
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("ya está registrada", ignoreCase = true))
    }

    @Test
    fun anexar_guardaFacturaOrdenYJournalAtomicamente() = runBlocking {
        configurarPedidoBase()

        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-007",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            usuarioRol = "DUENO",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 100.0,
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/11/2026"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.set(
                mockFacturaRef,
                match<Map<String, Any>> {
                    it["numeroFactura"] == "F001-9999" &&
                    it["montoTotal"] == 100.0 &&
                    it["pedidoId"] == "PED-001"
                }
            )
            mockTx.update(
                mockPedidoRef,
                match<Map<String, Any>> {
                    it["montoFacturadoReal"] == 100.0
                }
            )
            mockTx.set(
                mockOpRef,
                match<Map<String, Any>> {
                    it["tipo"] == "ANEXAR_FACTURA" &&
                    it["numeroFactura"] == "F001-9999" &&
                    it["pedidoId"] == "PED-001"
                }
            )
        }
    }

    @Test
    fun anexar_mismoIdMismaHuellaDevuelveYaAplicada() = runBlocking {
        configurarPedidoBase()
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-008",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 100.0
        )
        val huella = HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }

        val caso = AplicarAnexarFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun anexar_mismoIdDistintaHuellaDevuelveConflicto() = runBlocking {
        configurarPedidoBase()
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-009",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 100.0
        )

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns "HUELLA_DIFERENTE"
        }

        val caso = AplicarAnexarFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Conflicto)
    }

    @Test
    fun anexar_rechazaUsuarioSinAutorizacion() = runBlocking {
        SessionManager.testRol = "Cajero"
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-AUTH",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmadon.pe",
            usuarioNombre = "Cajero",
            usuarioRol = "Cajero",
            pedidoId = "PED-001",
            numeroFactura = "F001-9999",
            montoTotal = 100.0
        )
        val caso = AplicarAnexarFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun anexar_huellaCambiaConCondicionOFecha() {
        val base = ComandoOperacionCompras.AnexarFactura(
            operacionId = "OP-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-0001",
            montoTotal = 100.0,
            condicionPago = "Contado",
            fechaEmisionPapel = "01/10/2026",
            fechaVencimientoPago = "15/10/2026"
        )
        val conOtraCondicion = base.copy(condicionPago = "Crédito 30 días")
        val conOtraFecha = base.copy(fechaVencimientoPago = "30/10/2026")

        val huellaBase = HuellaOperacionCompras.calcular(base.calcularPayloadHuella())
        val huellaCond = HuellaOperacionCompras.calcular(conOtraCondicion.calcularPayloadHuella())
        val huellaFecha = HuellaOperacionCompras.calcular(conOtraFecha.calcularPayloadHuella())

        org.junit.Assert.assertNotEquals(huellaBase, huellaCond)
        org.junit.Assert.assertNotEquals(huellaBase, huellaFecha)
    }

    @Test
    fun anexar_rechazaCodigosProvisionalesComoFacturaReal() = runBlocking {
        val codigosProvisionales = listOf("SC-0001", "SIN-FACT-7", "S/C", "s/c", "SIN-COMPROBANTE-12")
        val caso = AplicarAnexarFactura(mockDb)

        for (codigo in codigosProvisionales) {
            val cmd = ComandoOperacionCompras.AnexarFactura(
                operacionId = "ANEXAR-PROV-$codigo",
                farmaciaId = "FARMACIA_TEST",
                sucursalId = "SUCURSAL_CENTRAL",
                usuarioEmail = "user@farmadon.pe",
                usuarioNombre = "User",
                pedidoId = "PED-001",
                numeroFactura = codigo,
                montoTotal = 100.0
            )
            val res = caso.ejecutar(cmd)
            assertTrue("Debe rechazar $codigo", res is ResultadoOperacionFinanciera.ErrorPermanente)
            val err = res as ResultadoOperacionFinanciera.ErrorPermanente
            assertTrue(err.causa.contains("número real del comprobante", ignoreCase = true))
        }
    }

    @Test
    fun anexar_rechazaDescuadreSinCausaDiferencia() = runBlocking {
        configurarPedidoBase() // 100.0 recibido
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-DESCUADRE-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            pedidoId = "PED-001",
            numeroFactura = "F001-5555",
            montoTotal = 150.0, // Descuadre de 50.0
            causaDiferencia = "" // Sin justificación
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("no coincide", ignoreCase = true))
        assertTrue(err.causa.contains("causa del descuadre", ignoreCase = true))
    }

    @Test
    fun anexar_aceptaDescuadreConCausaValida() = runBlocking {
        configurarPedidoBase() // 100.0 recibido
        val caso = AplicarAnexarFactura(mockDb)
        val cmd = ComandoOperacionCompras.AnexarFactura(
            operacionId = "ANEXAR-DESCUADRE-OK",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            usuarioRol = "DUENO",
            pedidoId = "PED-001",
            numeroFactura = "F001-5555",
            montoTotal = 150.0,
            causaDiferencia = com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.set(
                mockFacturaRef,
                match<Map<String, Any>> {
                    it["numeroFactura"] == "F001-5555" &&
                    it["montoTotal"] == 150.0 &&
                    it["pedidoId"] == "PED-001"
                }
            )
            mockTx.update(
                mockPedidoRef,
                match<Map<String, Any>> {
                    it["montoFacturadoReal"] == 150.0
                }
            )
        }
    }
}
