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
import com.google.firebase.firestore.FirebaseFirestoreException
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
import java.io.IOException

class AplicarSalidaAjusteTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockProductRef = mockk<DocumentReference>("productRef", relaxed = true)
    private val mockMovRef = mockk<DocumentReference>("movRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProductSnap: DocumentSnapshot = mockk(relaxed = true)

    @Before
    fun setUp() {
        SessionManager.testClienteId = "FARMACIA_TEST"
        SessionManager.testSucursalId = "SUCURSAL_CENTRAL"
        SessionManager.testRol = "Administrador"

        val mockOpCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockOpRef
        }
        val mockProductCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProductRef
        }
        val mockMovCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockMovRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("inventario") } returns mockProductCol
            every { collection("movimientos") } returns mockMovCol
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
        every { mockTx.get(mockProductRef) } answers { currentProductSnap }
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
    }

    private fun comandoBase(
        operacionId: String = "OP-AJUSTE-1",
        farmaciaId: String = "FARMACIA_TEST",
        sucursalId: String = "SUCURSAL_CENTRAL",
        tipo: String = "MERMA",
        cantidad: Double = 2.0,
        motivo: String = "Frascos rotos durante descarga",
        loteNumero: String = "LOT-100",
        usuarioRol: String = "Administrador"
    ) = ComandoOperacionCompras.SalidaAjuste(
        operacionId = operacionId,
        farmaciaId = farmaciaId,
        sucursalId = sucursalId,
        usuarioEmail = "admin@farmacia.com",
        usuarioNombre = "Admin",
        productId = "PROD-1",
        productoNombre = "Jarabe Tos 120ml",
        loteNumero = loteNumero,
        cantidad = cantidad,
        tipo = tipo,
        motivo = motivo,
        usuarioRol = usuarioRol
    )

    @Test
    fun `permite usuario autenticado de tienda registrar salida por ajuste`() = runBlocking {
        SessionManager.testRol = "Cajero"
        val opSnap = mockk<DocumentSnapshot>(relaxed = true) { every { exists() } returns false }
        currentOpSnap = opSnap
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Jarabe Tos 120ml"
        every { prodSnap.getString("empaque") } returns "Frasco"
        every { prodSnap.get("lotes") } returns mapOf(
            "lote_lot_100" to mutableMapOf<String, Any?>(
                "numero" to "LOT-100",
                "vencimiento" to "12/2027",
                "cantidad" to 5.0,
                "cantidadBloqueada" to 0.0,
                "costoUnitario" to 10.0
            )
        )
        currentProductSnap = prodSnap

        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(usuarioRol = "Cajero", cantidad = 1.0)

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun `rechaza motivo menor a 5 caracteres`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(motivo = "roto")

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("motivo", ignoreCase = true))
    }

    @Test
    fun `rechaza cantidad cero o negativa`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)

        val resCero = caso.ejecutar(comandoBase(cantidad = 0.0))
        assertTrue(resCero is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((resCero as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("mayor a 0", ignoreCase = true))

        val resNegativo = caso.ejecutar(comandoBase(cantidad = -3.0))
        assertTrue(resNegativo is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((resNegativo as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("mayor a 0", ignoreCase = true))
    }

    @Test
    fun `rechaza tipo de salida no soportado como DEVOLUCION`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(tipo = "DEVOLUCION")

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("no permitido", ignoreCase = true) || err.causa.contains("DEVOLUCION", ignoreCase = true))
    }

    @Test
    fun `exito descuenta stock y crea movimiento en kardex con costo real del lote y asiento contable`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true) { every { exists() } returns false }
        currentOpSnap = opSnap

        val loteTarget = mutableMapOf<String, Any?>(
            "numero" to "LOT-100",
            "vencimiento" to "12/2027",
            "cantidad" to 10.0,
            "cantidadBloqueada" to 0.0,
            "costoCompra" to 15.50,
            "costoUnitario" to 15.50
        )
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Jarabe Tos 120ml"
        every { prodSnap.getString("empaque") } returns "Frasco"
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_100" to loteTarget)
        every { prodSnap.getString("lotePrioritarioId") } returns ""
        currentProductSnap = prodSnap

        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(cantidad = 2.0)

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        // Verifica que se descuente el producto
        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    val stock = (map["stock"] as? Number)?.toDouble()
                    val stockTotal = (map["stockTotal"] as? Number)?.toDouble()
                    val lotes = map["lotes"] as? Map<*, *>
                    stock == 8.0 && stockTotal == 8.0 && lotes?.containsKey("lote_lot_100") == true
                }
            )
        }

        // Verifica creación de movimiento kardex con costo real
        verify {
            mockTx.set(
                mockMovRef,
                match<Map<String, Any>> { map ->
                    val tipo = map["tipo"] as? String
                    val cant = (map["cantidad"] as? Number)?.toDouble()
                    val costoU = (map["costoUnitario"] as? Number)?.toDouble()
                    val costoT = (map["costoTotal"] as? Number)?.toDouble()
                    tipo == "SALIDA_AJUSTE_MERMA" && cant == -2.0 && costoU == 15.50 && costoT == 31.0
                }
            )
        }

        // Verifica registro de journal en operaciones_compras
        verify {
            mockTx.set(
                mockOpRef,
                match<Map<String, Any>> { map ->
                    val tipo = map["tipo"] as? String
                    val subtipo = map["subtipo"] as? String
                    val cant = (map["cantidad"] as? Number)?.toDouble()
                    tipo == "SALIDA_AJUSTE" && subtipo == "MERMA" && cant == 2.0
                }
            )
        }
    }

    @Test
    fun `exito marca el lote como RETIRADO cuando queda en cero sin borrar lotes ajenos`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true) { every { exists() } returns false }
        currentOpSnap = opSnap

        val loteTarget = mutableMapOf<String, Any?>(
            "numero" to "LOT-100",
            "vencimiento" to "12/2027",
            "cantidad" to 2.0,
            "cantidadBloqueada" to 0.0,
            "costoUnitario" to 10.0
        )
        val loteAjeno = mutableMapOf<String, Any?>(
            "numero" to "LOT-AJENO-200",
            "vencimiento" to "06/2028",
            "cantidad" to 5.0,
            "cantidadBloqueada" to 0.0,
            "costoUnitario" to 12.0
        )
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Jarabe Tos 120ml"
        every { prodSnap.getString("empaque") } returns "Frasco"
        every { prodSnap.get(eq("lotes")) } returns mapOf("lote_lot_100" to loteTarget, "lote_lot_ajeno_200" to loteAjeno)
        every { prodSnap.getString("lotePrioritarioId") } returns ""
        currentProductSnap = prodSnap

        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(cantidad = 2.0)

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    @Suppress("UNCHECKED_CAST")
                    val lotes = map["lotes"] as? Map<String, Any?> ?: return@match false
                    @Suppress("UNCHECKED_CAST")
                    val lote100 = lotes["lote_lot_100"] as? Map<String, Any?> ?: return@match false
                    val cant100 = (lote100["cantidad"] as? Number)?.toDouble()
                    val estadoSan = lote100["estadoSanitario"] as? String
                    val esRetirado = cant100 == 0.0 && estadoSan == "RETIRADO"
                    val tieneAjeno = lotes.containsKey("lote_lot_ajeno_200")
                    val stockTotal = (map["stockTotal"] as? Number)?.toDouble()
                    esRetirado && tieneAjeno && stockTotal == 5.0
                }
            )
        }
    }

    @Test
    fun `exito limpia lotePrioritarioId cuando apunta al lote agotado`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true) { every { exists() } returns false }
        currentOpSnap = opSnap

        val loteTarget = mutableMapOf<String, Any?>(
            "numero" to "LOT-100",
            "vencimiento" to "12/2027",
            "cantidad" to 3.0,
            "cantidadBloqueada" to 0.0,
            "costoUnitario" to 10.0
        )
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Jarabe Tos 120ml"
        every { prodSnap.getString("empaque") } returns "Frasco"
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_100" to loteTarget)
        every { prodSnap.getString("lotePrioritarioId") } returns "LOT-100"
        currentProductSnap = prodSnap

        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(cantidad = 3.0)

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    // Debe limpiar el puntero de lote prioritario
                    map["lotePrioritarioId"] == ""
                }
            )
        }
    }

    @Test
    fun `reintento con misma huella retorna YaAplicada sin descontar dos veces`() = runBlocking {
        val cmd = comandoBase(operacionId = "OP-AJUSTE-REINTENTO")
        val huella = HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())

        val opSnap = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }
        currentOpSnap = opSnap

        val caso = AplicarSalidaAjuste(mockDb)
        val res = caso.ejecutar(cmd)

        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
        // No se debe llamar a update sobre el producto
        verify(exactly = 0) { mockTx.update(mockProductRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `error de red en transaccion retorna ErrorReintentable sin descontar nada`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true) { every { exists() } returns false }
        currentOpSnap = opSnap

        val loteTarget = mutableMapOf<String, Any?>(
            "numero" to "LOT-100",
            "vencimiento" to "12/2027",
            "cantidad" to 10.0,
            "costoUnitario" to 15.0
        )
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Jarabe Tos 120ml"
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_100" to loteTarget)
        currentProductSnap = prodSnap

        // Simula fallo de red en Firestore runTransaction
        every { mockDb.runTransaction<Any>(any()) } returns Tasks.forException(
            FirebaseFirestoreException("Conexión perdida", FirebaseFirestoreException.Code.UNAVAILABLE)
        )

        val caso = AplicarSalidaAjuste(mockDb)
        val res = caso.ejecutar(comandoBase())

        assertTrue(res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    // ── AISLAMIENTO R1 ──

    @Test
    fun `aislamiento R1 rechaza AplicarSalidaAjuste con sucursal ajena`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(sucursalId = "SUCURSAL_OTRA")

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("sucursal", ignoreCase = true))
    }

    @Test
    fun `aislamiento R1 rechaza AplicarSalidaAjuste con farmacia ajena`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(farmaciaId = "OTRA_FARMACIA")

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun `aislamiento R1 rechaza comando sin farmaciaId especificado`() = runBlocking {
        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(farmaciaId = "")

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true) || err.causa.contains("sede", ignoreCase = true))
    }

    @Test
    fun `merma sobre lote con solo costo total captura costo real sin inflarlo`() = runBlocking {
        every { currentOpSnap.exists() } returns false

        // Lote con 10 unidades y solo costoTotal = 100.0 (costo unitario real = 10.0)
        val loteLegado = mutableMapOf<String, Any>(
            "numero" to "LOT-LEGADO",
            "vencimiento" to "12/2028",
            "cantidad" to 10.0,
            "costoTotal" to 100.0
        )
        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Paracetamol 500mg"
        every { prodSnap.getString("empaque") } returns "Caja"
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_legado" to loteLegado)
        currentProductSnap = prodSnap

        val movCaptor = io.mockk.slot<Map<String, Any>>()
        every { mockTx.set(mockMovRef, capture(movCaptor)) } returns mockTx

        val caso = AplicarSalidaAjuste(mockDb)
        val cmd = comandoBase(
            loteNumero = "LOT-LEGADO",
            cantidad = 2.0,
            tipo = "MERMA",
            motivo = "Frascos rotos por caída"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        // Verificamos que el kardex registró el costo real (2 * 10.0 = 20.0), no el inflado (2 * 12.5 = 25.0)
        val movData = movCaptor.captured
        val costoTotalKardex = (movData["costoTotal"] as? Number)?.toDouble() ?: 0.0
        assertEquals(20.0, costoTotalKardex, 0.001)
    }
}
