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

class AplicarIngresoNoCompraTest {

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

    @Test
    fun `rechaza usuario sin autorizacion para operar dinero`() = runBlocking {
        SessionManager.testRol = "Cajero"
        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmacia.com",
            usuarioNombre = "Cajero",
            productId = "PROD-1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "LOTE-MUESTRA",
            vencimiento = "12/2030",
            cantidad = 10.0,
            tipo = "MUESTRA",
            motivo = "Muestra médica de laboratorio",
            usuarioRol = "Cajero"
        )
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("administración", ignoreCase = true))
    }

    @Test
    fun `rechaza motivo menor a 5 caracteres`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-MOT-CORTO",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "LOTE-MUESTRA",
            vencimiento = "12/2030",
            cantidad = 10.0,
            tipo = "MUESTRA",
            motivo = "abc",
            usuarioRol = "Administrador"
        )
        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("motivo", ignoreCase = true))
    }

    @Test
    fun `ingreso de muestra exitoso registra lote con costo cero y noValorizado true`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Paracetamol 500mg"
        every { prodSnap.getString("empaque") } returns "Caja"
        every { prodSnap.get("lotes") } returns emptyMap<String, Any>()
        currentProductSnap = prodSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-MUESTRA-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol 500mg",
            empaque = "Caja",
            loteNumero = "MUESTRA-001",
            vencimiento = "12/2030",
            cantidad = 5.0,
            tipo = "MUESTRA",
            motivo = "Muestras médicas recibidas de visitador",
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    val lotes = map["lotes"] as? Map<*, *> ?: return@match false
                    @Suppress("UNCHECKED_CAST")
                    val loteData = lotes.values.firstOrNull() as? Map<String, Any?> ?: return@match false
                    val costoU = (loteData["costoUnitario"] as? Number)?.toDouble()
                    val costoC = (loteData["costoCompra"] as? Number)?.toDouble()
                    val noVal = loteData["noValorizado"] as? Boolean
                    val cant = (loteData["cantidad"] as? Number)?.toDouble()

                    costoU == 0.0 && costoC == 0.0 && noVal == true && cant == 5.0
                }
            )
        }
    }

    @Test
    fun `intento de mezclar muestra en lote comercial existente con costo es bloqueado`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Paracetamol 500mg"
        every { prodSnap.getString("empaque") } returns "Caja"

        // Lote existente de compra formal con costo 25.0
        val loteComercial = mapOf(
            "numero" to "LOT-COMERCIAL",
            "vencimiento" to "12/2030",
            "cantidad" to 20.0,
            "costoCompra" to 25.0,
            "costoUnitario" to 25.0,
            "factura" to "F001-1234",
            "origen" to "COMPRA"
        )
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_comercial" to loteComercial)
        currentProductSnap = prodSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-MEZCLA-PROHIBIDA",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol 500mg",
            empaque = "Caja",
            loteNumero = "LOT-COMERCIAL",
            vencimiento = "12/2030",
            cantidad = 5.0,
            tipo = "MUESTRA",
            motivo = "Intento de meter muestra en lote comprado",
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("lote comercial", ignoreCase = true) || err.causa.contains("distinto", ignoreCase = true))
    }

    @Test
    fun `sobrante de conteo suma unidades al lote comprado sin reescribir su compra`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Paracetamol 500mg"
        every { prodSnap.getString("empaque") } returns "Caja"

        val loteComercial = mapOf(
            "numero" to "LOT-COMERCIAL",
            "vencimiento" to "12/2030",
            "cantidad" to 20.0,
            "costoCompra" to 500.0,
            "costoUnitario" to 25.0,
            "factura" to "F001-1234",
            "origen" to "COMPRA",
            "noValorizado" to false
        )
        every { prodSnap.get("lotes") } returns mapOf("lote_lot_comercial" to loteComercial)
        currentProductSnap = prodSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val res = caso.ejecutar(
            comandoEntrada(
                operacionId = "OP-SOBRANTE-CONTEO",
                loteNumero = "LOT-COMERCIAL",
                tipo = "SOBRANTE",
                cantidad = 2.0
            )
        )
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    val lotes = map["lotes"] as? Map<*, *> ?: return@match false
                    @Suppress("UNCHECKED_CAST")
                    val lote = lotes.values.firstOrNull() as? Map<String, Any?> ?: return@match false
                    val cantidad = (lote["cantidad"] as? Number)?.toDouble()
                    cantidad == 22.0 &&
                        lote["factura"] == "F001-1234" &&
                        (lote["costoCompra"] as? Number)?.toDouble() == 500.0 &&
                        (lote["costoUnitario"] as? Number)?.toDouble() == 25.0 &&
                        lote["origen"] == "COMPRA" &&
                        lote["noValorizado"] == false
                }
            )
        }
    }

    @Test
    fun `inventario inicial permite registrar costo unitario real conocido`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Amoxicilina 500mg"
        every { prodSnap.getString("empaque") } returns "Frasco"
        every { prodSnap.get("lotes") } returns emptyMap<String, Any>()
        currentProductSnap = prodSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-INVENTARIO-INICIAL-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-AMOX",
            productoNombre = "Amoxicilina 500mg",
            empaque = "Frasco",
            loteNumero = "INI-9988",
            vencimiento = "05/2031",
            cantidad = 50.0,
            tipo = "INVENTARIO_INICIAL",
            motivo = "Carga de stock inicial de apertura",
            costoUnitario = 12.50,
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    val lotes = map["lotes"] as? Map<*, *> ?: return@match false
                    @Suppress("UNCHECKED_CAST")
                    val loteData = lotes.values.firstOrNull() as? Map<String, Any?> ?: return@match false
                    val costoU = (loteData["costoUnitario"] as? Number)?.toDouble()
                    val cant = (loteData["cantidad"] as? Number)?.toDouble()

                    costoU == 12.50 && cant == 50.0
                }
            )
        }
    }

    @Test
    fun `reintento tras respuesta perdida devuelve YaAplicada sin segundo ingreso de stock`() = runBlocking {
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-REINTENTO-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol 500mg",
            empaque = "Caja",
            loteNumero = "LOT-REINTENTO",
            vencimiento = "12/2030",
            cantidad = 10.0,
            tipo = "MUESTRA",
            motivo = "Muestra medica para consultorio",
            usuarioRol = "Administrador"
        )
        val huella = HuellaOperacionCompras.calcular(cmd.calcularPayloadHuella())

        val opSnap = mockk<DocumentSnapshot>(relaxed = true) {
            every { exists() } returns true
            every { getString("huella") } returns huella
        }
        currentOpSnap = opSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val res = caso.ejecutar(cmd)

        assertTrue(res is ResultadoOperacionFinanciera.YaAplicada)
        // No debe tocar el inventario
        verify(exactly = 0) { mockTx.update(mockProductRef, any<Map<String, Any>>()) }
    }

    // ── AISLAMIENTO R1 ──

    @Test
    fun `aislamiento R1 rechaza AplicarIngresoNoCompra con farmacia ajena`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-R1-FARM",
            farmaciaId = "OTRA_FARMACIA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "LOT-1",
            vencimiento = "12/2030",
            cantidad = 5.0,
            tipo = "MUESTRA",
            motivo = "Muestra de prueba",
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun `aislamiento R1 rechaza AplicarIngresoNoCompra con sucursal ajena`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-R1-SUC",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "OTRA_SUCURSAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "LOT-1",
            vencimiento = "12/2030",
            cantidad = 5.0,
            tipo = "MUESTRA",
            motivo = "Muestra de prueba",
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("sucursal", ignoreCase = true))
    }

    @Test
    fun `aislamiento R1 rechaza comando sin farmaciaId especificado`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val cmd = ComandoOperacionCompras.IngresoNoCompra(
            operacionId = "OP-R1-NOFARM",
            farmaciaId = "",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol",
            empaque = "Caja",
            loteNumero = "LOT-1",
            vencimiento = "12/2030",
            cantidad = 5.0,
            tipo = "MUESTRA",
            motivo = "Muestra de prueba",
            usuarioRol = "Administrador"
        )

        val res = caso.ejecutar(cmd)
        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(err.causa.contains("farmacia", ignoreCase = true) || err.causa.contains("sede", ignoreCase = true))
    }

    @Test
    fun `rechaza cantidad no finita sin tocar la nube`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val res = caso.ejecutar(
            comandoEntrada(operacionId = "OP-NAN-CANTIDAD", cantidad = Double.NaN)
        )

        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("cantidad", ignoreCase = true))
        verify(exactly = 0) { mockDb.runTransaction<Any>(any()) }
    }

    @Test
    fun `rechaza costo no finito sin tocar la nube`() = runBlocking {
        val caso = AplicarIngresoNoCompra(mockDb)
        val res = caso.ejecutar(
            comandoEntrada(
                operacionId = "OP-NAN-COSTO",
                tipo = "INVENTARIO_INICIAL",
                costoUnitario = Double.NaN
            )
        )

        assertTrue(res is ResultadoOperacionFinanciera.ErrorPermanente)
        assertTrue((res as ResultadoOperacionFinanciera.ErrorPermanente).causa.contains("costo", ignoreCase = true))
        verify(exactly = 0) { mockDb.runTransaction<Any>(any()) }
    }

    @Test
    fun `ingreso a lote retirado lo reactiva y suma stock`() = runBlocking {
        val opSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { opSnap.exists() } returns false
        currentOpSnap = opSnap

        val prodSnap = mockk<DocumentSnapshot>(relaxed = true)
        every { prodSnap.exists() } returns true
        every { prodSnap.getString("nombre") } returns "Paracetamol 500mg"
        every { prodSnap.getString("empaque") } returns "Caja"
        val loteRetirado = mapOf(
            "numero" to "LOTE-RETIRADO",
            "vencimiento" to "12/2030",
            "cantidad" to 0.0,
            "estadoSanitario" to "RETIRADO",
            "mermaNumero" to "M-001",
            "factura" to "AJUSTE",
            "origen" to "MUESTRA"
        )
        every { prodSnap.get("lotes") } returns mapOf("lote_retirado" to loteRetirado)
        currentProductSnap = prodSnap

        val caso = AplicarIngresoNoCompra(mockDb)
        val res = caso.ejecutar(
            comandoEntrada(
                operacionId = "OP-LOTE-RETIRADO",
                loteNumero = "LOTE-RETIRADO",
                tipo = "SOBRANTE",
                cantidad = 3.0
            )
        )
        assertTrue(res is ResultadoOperacionFinanciera.Aplicada)

        verify {
            mockTx.update(
                mockProductRef,
                match<Map<String, Any>> { map ->
                    val lotes = map["lotes"] as? Map<*, *> ?: return@match false
                    @Suppress("UNCHECKED_CAST")
                    val loteData = lotes.values.firstOrNull() as? Map<String, Any?> ?: return@match false
                    val cantidad = (loteData["cantidad"] as? Number)?.toDouble()
                    val estado = loteData["estadoSanitario"] as? String
                    cantidad == 3.0 && estado != "RETIRADO"
                }
            )
        }
    }

    private fun comandoEntrada(
        operacionId: String,
        loteNumero: String = "LOTE-MUESTRA",
        vencimiento: String = "12/2030",
        cantidad: Double = 10.0,
        tipo: String = "MUESTRA",
        costoUnitario: Double = 0.0
    ): ComandoOperacionCompras.IngresoNoCompra =
        ComandoOperacionCompras.IngresoNoCompra(
            operacionId = operacionId,
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            productoNombre = "Paracetamol 500mg",
            empaque = "Caja",
            loteNumero = loteNumero,
            vencimiento = vencimiento,
            cantidad = cantidad,
            tipo = tipo,
            motivo = "Muestra médica recibida de visitador",
            costoUnitario = costoUnitario,
            usuarioRol = "Administrador"
        )
}
