package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import com.google.android.gms.tasks.Tasks
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AplicarAbonoFacturaTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockDocRef = mockk<DocumentReference>("docRef", relaxed = true)
    private val mockMetodosRef = mockk<DocumentReference>("metodosRef", relaxed = true)

    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentMetodosSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.rol = "Administrador"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockDocCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockDocRef
        }
        val mockCatalogosCol = mockk<CollectionReference>(relaxed = true) {
            every { document("metodosPago") } returns mockMetodosRef
            every { document(any()) } returns mockMetodosRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("compras_facturas") } returns mockDocCol
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("catalogos") } returns mockCatalogosCol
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
        every { mockTx.get(mockDocRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockMetodosRef) } answers { currentMetodosSnap }

        every { mockDb.runTransaction<ResultadoOperacionFinanciera>(any()) } answers {
            val fn = firstArg<Transaction.Function<ResultadoOperacionFinanciera>>()
            try {
                val res = fn.apply(mockTx)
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
        SessionManager.rol = "Administrador"
    }

    private fun mockFacturaSnap(
        id: String = "FAC-100",
        farmaciaId: String = "FARMACIA_TEST",
        sucursalId: String = "SUCURSAL_CENTRAL",
        total: Double = 200.0,
        montoPagado: Double = 0.0,
        estadoPago: String = "PENDIENTE",
        esAnulada: Boolean = false,
        abonos: List<Map<String, Any>> = emptyList()
    ): DocumentSnapshot {
        val estadoFinal = if (esAnulada) "ANULADA" else estadoPago
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns id
        every { snap.getString("id") } returns id
        every { snap.getString("farmaciaId") } returns farmaciaId
        every { snap.getString("sucursalId") } returns sucursalId
        every { snap.getDouble("total") } returns total
        every { snap.getDouble("montoTotal") } returns total
        every { snap.getDouble("montoPagado") } returns montoPagado
        every { snap.getString("estadoPago") } returns estadoFinal
        every { snap.getBoolean("esAnulada") } returns esAnulada
        every { snap.getString("fechaRegistro") } returns "25/09/2026 10:00"
        every { snap.getString("usuarioRegistroEmail") } returns "admin@farmadon.pe"
        every { snap.get("abonos") } returns abonos
        every { snap.get("productos") } returns emptyList<Any>()
        every { snap.get("ajustesFactura") } returns emptyList<Any>()
        return snap
    }

    private fun mockOpSnap(
        exists: Boolean = false,
        huella: String = ""
    ): DocumentSnapshot {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns exists
        if (exists) {
            every { snap.getString("huella") } returns huella
        }
        return snap
    }

    private fun mockMetodosSnap(
        instancias: Map<String, Any> = emptyMap()
    ): DocumentSnapshot {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns instancias.isNotEmpty()
        every { snap.get("instancias") } returns instancias
        return snap
    }

    private fun configurarMockFirestore(
        facturaSnap: DocumentSnapshot,
        opSnap: DocumentSnapshot = mockOpSnap(exists = false),
        metodosSnap: DocumentSnapshot = mockMetodosSnap()
    ) {
        currentFacturaSnap = facturaSnap
        currentOpSnap = opSnap
        currentMetodosSnap = metodosSnap
    }

    @Test
    fun contexto_rechazaComandoConContextoVacio() = runBlocking {
        val caso = AplicarAbonoFactura(mockDb)
        val cmdInvalido = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-1",
            monto = 100.0,
            metodoPago = "Efectivo",
            numeroOperacion = ""
        )

        val resultado = caso.ejecutar(cmdInvalido)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("sede o farmacia", ignoreCase = true))
    }

    @Test
    fun aislamiento_rechazaComandoConFarmaciaDistintaALaSesion_R1() = runBlocking {
        val caso = AplicarAbonoFactura(mockDb)
        val cmdOtraFarmacia = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-002",
            farmaciaId = "OTRA_FARMACIA_INTRUSIVA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-1",
            monto = 100.0,
            metodoPago = "Efectivo",
            numeroOperacion = ""
        )

        val resultado = caso.ejecutar(cmdOtraFarmacia)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("Aislamiento de farmacia", ignoreCase = true))
    }

    @Test
    fun aislamiento_rechazaComandoConSucursalDistintaALaSesion_R1() = runBlocking {
        val caso = AplicarAbonoFactura(mockDb)
        val cmdOtraSucursal = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_AJENA",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-1",
            monto = 100.0,
            metodoPago = "Efectivo",
            numeroOperacion = ""
        )

        val resultado = caso.ejecutar(cmdOtraSucursal)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("Aislamiento de sede", ignoreCase = true))
    }

    @Test
    fun autorizacion_rechazaUsuarioSinPermisoDeDinero() = runBlocking {
        SessionManager.rol = "Cajero"
        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-004",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmadon.pe",
            usuarioNombre = "Cajero",
            facturaId = "FAC-1",
            monto = 50.0,
            metodoPago = "Efectivo"
        )

        val resultado = caso.ejecutar(cmd)
        assertTrue(resultado is ResultadoOperacionFinanciera.ErrorPermanente)
        val error = resultado as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(error.causa.contains("Solo el dueño o administración", ignoreCase = true))
    }

    @Test
    fun pagoParcial_aplicaExitosamente() = runBlocking {
        val factSnap = mockFacturaSnap(total = 200.0, montoPagado = 0.0)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-PAGO-PARCIAL",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 80.0,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-111"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun pagoTotal_aplicaExitosamente() = runBlocking {
        val factSnap = mockFacturaSnap(total = 200.0, montoPagado = 0.0)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-PAGO-TOTAL",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 200.0,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-222"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun pagoMixto_aplicaExitosamente() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, montoPagado = 0.0)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-PAGO-MIXTO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 100.0,
            metodoPago = "Mixto",
            pagos = listOf(
                PagoDetalle("Efectivo", 60.0, ""),
                PagoDetalle("Yape", 40.0, "YAPE-9988")
            )
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun numeroOperacionVacio_esAceptado() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, montoPagado = 0.0)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-SIN-NUM",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 50.0,
            metodoPago = "Efectivo",
            numeroOperacion = ""
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun metodoDesactivado_rechazaOperacion() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, montoPagado = 0.0)
        val metodosSnap = mockMetodosSnap(
            instancias = mapOf(
                "inst-transf" to mapOf(
                    "tipoId" to "TRANSFERENCIA",
                    "activa" to false,
                    "farmaciaId" to "FARMACIA_TEST",
                    "sucursalId" to "SUCURSAL_CENTRAL"
                )
            )
        )
        configurarMockFirestore(facturaSnap = factSnap, metodosSnap = metodosSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-METODO-OFF",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 50.0,
            metodoPago = "Transferencia",
            numeroOperacion = "OP-TR-001"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("desactivado", ignoreCase = true))
    }

    @Test
    fun saldoInsuficiente_rechazaOperacion() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, montoPagado = 50.0)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-EXCESO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 60.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("supera el saldo pendiente", ignoreCase = true))
    }

    @Test
    fun facturaAnulada_rechazaOperacion() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, esAnulada = true)
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-ANULADA",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 50.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("anulada", ignoreCase = true))
    }

    @Test
    fun facturaTotalmentePagada_rechazaOperacion() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0, montoPagado = 100.0, estadoPago = "PAGADO")
        configurarMockFirestore(facturaSnap = factSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-YA-PAGADA",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 20.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("totalmente pagada", ignoreCase = true))
    }

    @Test
    fun dobleToque_mismaOperacionDevuelveYaAplicada() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-DOBLE-TOQUE",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 40.0,
            metodoPago = "Efectivo"
        )
        val opSnap = mockOpSnap(exists = true, huella = cmd.calcularHuella())
        configurarMockFirestore(facturaSnap = factSnap, opSnap = opSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun conflicto_mismoIdDistintaHuellaDevuelveConflicto() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0)
        val opSnap = mockOpSnap(exists = true, huella = "HUELLA_TOTALMENTE_DISTINTA")
        configurarMockFirestore(facturaSnap = factSnap, opSnap = opSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-CONFLICTO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 40.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Conflicto)
    }

    @Test
    fun reintentoDespuesDeRespuestaPerdida_mismaHuellaDevuelveYaAplicada() = runBlocking {
        val factSnap = mockFacturaSnap(total = 100.0)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-REINTENTO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 50.0,
            metodoPago = "Efectivo"
        )
        val opSnap = mockOpSnap(exists = true, huella = cmd.calcularHuella())
        configurarMockFirestore(facturaSnap = factSnap, opSnap = opSnap)

        val caso = AplicarAbonoFactura(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun dosTabletsPagandoSimultaneamente_segundaDetectaSaldoInsuficiente() = runBlocking {
        val factSnapActualizado = mockFacturaSnap(total = 100.0, montoPagado = 80.0)
        configurarMockFirestore(facturaSnap = factSnapActualizado)

        val caso = AplicarAbonoFactura(mockDb)
        val cmdTablet2 = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-TABLET-2",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja2@farmadon.pe",
            usuarioNombre = "Caja 2",
            facturaId = "FAC-100",
            monto = 50.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmdTablet2)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("supera el saldo pendiente", ignoreCase = true))
    }

    @Test
    fun cambioDeFarmaciaOSucursal_rechazaPorAislamiento() = runBlocking {
        SessionManager.testSucursalId = "SUCURSAL_SUR"

        val caso = AplicarAbonoFactura(mockDb)
        val cmd = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-CAMBIO-SUCURSAL",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-100",
            monto = 20.0,
            metodoPago = "Efectivo"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("Aislamiento de sede", ignoreCase = true))
    }
}
