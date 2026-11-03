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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AplicarProrrogaVencimientoTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)

    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    private fun fechaFutura(diasAdelante: Int): String {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, diasAdelante)
        }.let { sdf.format(it.time) }
    }

    private fun fechaPasada(diasAtras: Int): String {
        return Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, -diasAtras)
        }.let { sdf.format(it.time) }
    }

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

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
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
    }

    private fun configurarFacturaBase(
        estadoPago: String = "PENDIENTE",
        fechaVencimiento: String = fechaFutura(5),
        montoTotal: Double = 500.0,
        montoPagado: Double = 0.0,
        condicionPago: String = "Crédito"
    ) {
        val snap = mockk<DocumentSnapshot>(relaxed = true)
        every { snap.exists() } returns true
        every { snap.id } returns "FACT-001"
        every { snap.getString("id") } returns "FACT-001"
        every { snap.getString("numeroFactura") } returns "F001-1234"
        every { snap.getString("estadoPago") } returns estadoPago
        every { snap.getString("fechaVencimientoPago") } returns fechaVencimiento
        every { snap.getString("condicionPago") } returns condicionPago
        every { snap.getDouble("montoTotal") } returns montoTotal
        every { snap.getDouble("montoPagado") } returns montoPagado
        every { snap.getDouble("montoAcumulado") } returns montoTotal
        every { snap.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snap.get("items") } returns emptyList<Map<String, Any>>()
        currentFacturaSnap = snap
    }

    @Test
    fun aislarContexto_rechazaOperacionDeOtraFarmacia() = runBlocking {
        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-001",
            farmaciaId = "OTRA_FARMACIA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(15)
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaMotivoVacio() = runBlocking {
        configurarFacturaBase()
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-MOT-VACIO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(20),
            motivo = "   "
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("motivo", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaVencimientoExistenteCorrupto() = runBlocking {
        configurarFacturaBase(fechaVencimiento = "FECHA_CORRUPTA_NO_PARSEABLE")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-VENC-CORRUPTO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(20),
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("ilegible", ignoreCase = true) || err.causa.contains("corrupta", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaFormatoFechaInvalido() = runBlocking {
        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-002",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = "2026-10-31", // Formato incorrecto, debe ser dd/MM/yyyy
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("día/mes/año", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaFacturaAnulada() = runBlocking {
        configurarFacturaBase(estadoPago = "ANULADA")
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(20),
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("anulada", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaFacturaTotalmentePagada() = runBlocking {
        configurarFacturaBase(estadoPago = "PAGADA", montoPagado = 500.0)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-004",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(20),
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("ya está pagada", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaFechaAnteriorOIgualAlVencimientoActual() = runBlocking {
        val actualVenc = fechaFutura(10)
        configurarFacturaBase(fechaVencimiento = actualVenc)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        // Intentar prorrogar a una fecha menor al vencimiento actual
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-005",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaFutura(5),
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("posterior al vencimiento actual", ignoreCase = true))
    }

    @Test
    fun prorroga_rechazaFechaPasadaCuandoFacturaYaEstabaVencida() = runBlocking {
        val actualVenc = fechaPasada(5)
        configurarFacturaBase(fechaVencimiento = actualVenc)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        // Intentar prorrogar a una fecha que sigue siendo del pasado
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-006",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = fechaPasada(2),
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("fecha futura", ignoreCase = true))
    }

    @Test
    fun prorroga_aplicaCorrectamenteFechaFuturaValida() = runBlocking {
        val actualVenc = fechaFutura(5)
        val nuevaFecha = fechaFutura(25)
        configurarFacturaBase(fechaVencimiento = actualVenc)
        currentOpSnap = mockk(relaxed = true) { every { exists() } returns false }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-007",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = nuevaFecha,
            motivo = "Acuerdo con proveedor"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
        val exito = res as ResultadoOperacionFinanciera.Aplicada
        assertTrue(exito.mensaje.contains(nuevaFecha))

        verify {
            mockTx.update(
                mockFacturaRef,
                match<Map<String, Any>> {
                    it["fechaVencimientoPago"] == nuevaFecha
                }
            )
            mockTx.set(
                mockOpRef,
                match<Map<String, Any>> {
                    it["tipo"] == "PRORROGAR_VENCIMIENTO" &&
                    it["nuevaFechaVencimiento"] == nuevaFecha &&
                    it["motivo"] == "Acuerdo con proveedor"
                }
            )
        }
    }

    @Test
    fun prorroga_mismoIdMismaHuellaDevuelveYaAplicada() = runBlocking {
        val nuevaFecha = fechaFutura(20)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-008",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = nuevaFecha,
            motivo = "Acuerdo con proveedor"
        )
        val huella = HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
    }

    @Test
    fun prorroga_mismoIdDistintaHuellaDevuelveConflicto() = runBlocking {
        val nuevaFecha = fechaFutura(20)
        val cmd = ComandoOperacionCompras.ProrrogarVencimiento(
            operacionId = "PRORROGA-009",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "user@farmadon.pe",
            usuarioNombre = "User",
            facturaId = "FACT-001",
            nuevaFechaVencimiento = nuevaFecha,
            motivo = "Acuerdo con proveedor"
        )

        currentOpSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns "HUELLA_TOTALMENTE_DISTINTA"
        }

        val caso = AplicarProrrogaVencimiento(mockDb)
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Conflicto)
    }
}
