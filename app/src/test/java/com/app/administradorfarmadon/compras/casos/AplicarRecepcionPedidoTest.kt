package com.app.administradorfarmadon.compras.casos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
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

class AplicarRecepcionPedidoTest {

    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)
    private val mockTx = mockk<Transaction>(relaxed = true)

    private val mockOpRef = mockk<DocumentReference>("opRef", relaxed = true)
    private val mockPedidoRef = mockk<DocumentReference>("pedidoRef", relaxed = true)
    private val mockPunteroRef = mockk<DocumentReference>("punteroRef", relaxed = true)
    private val mockFacturaRef = mockk<DocumentReference>("facturaRef", relaxed = true)
    private val mockProductoRef = mockk<DocumentReference>("productoRef", relaxed = true)
    private val mockSaldoRef = mockk<DocumentReference>("saldoRef", relaxed = true)
    private val mockMovimientoRef = mockk<DocumentReference>("movimientoRef", relaxed = true)
    private val mockContadorRef = mockk<DocumentReference>("contadorRef", relaxed = true)

    private var currentOpSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentPedidoSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentPunteroSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentFacturaSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentProductoSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentSaldoSnap: DocumentSnapshot = mockk(relaxed = true)
    private var currentContadorSnap: DocumentSnapshot = mockk(relaxed = true)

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
        val mockInventarioCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockProductoRef
        }
        val mockSaldoCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockSaldoRef
        }
        val mockMovimientosCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockMovimientoRef
        }
        val mockPunteroCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockPunteroRef
        }
        val mockContadoresCol = mockk<CollectionReference>(relaxed = true) {
            every { document(any()) } returns mockContadorRef
        }

        val mockSucursalDoc = mockk<DocumentReference>(relaxed = true) {
            every { collection("operaciones_compras") } returns mockOpCol
            every { collection("pedidosAbiertos") } returns mockPedidosCol
            every { collection("pedidosHistorial") } returns mockPedidosCol
            every { collection("compras_facturas") } returns mockFacturasCol
            every { collection("inventario") } returns mockInventarioCol
            every { collection("proveedores") } returns mockSaldoCol
            every { collection("movimientos") } returns mockMovimientosCol
            every { collection("ordenes_vivas") } returns mockPunteroCol
            every { collection("contadores") } returns mockContadoresCol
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

        currentContadorSnap = mockk(relaxed = true) {
            every { exists() } returns true
            every { getLong("valor") } returns 41L
        }

        every { mockOpRef.get() } answers { Tasks.forResult(currentOpSnap) }
        every { mockTx.get(mockOpRef) } answers { currentOpSnap }
        every { mockTx.get(mockPedidoRef) } answers { currentPedidoSnap }
        every { mockTx.get(mockPunteroRef) } answers { currentPunteroSnap }
        every { mockTx.get(mockFacturaRef) } answers { currentFacturaSnap }
        every { mockTx.get(mockProductoRef) } answers { currentProductoSnap }
        every { mockTx.get(mockSaldoRef) } answers { currentSaldoSnap }
        every { mockTx.get(mockContadorRef) } answers { currentContadorSnap }

        every { mockDb.runTransaction<Any>(any()) } answers {
            val fn = firstArg<Transaction.Function<Any>>()
            try {
                val res = fn.apply(mockTx)
                Tasks.forResult(res)
            } catch (e: Exception) {
                Tasks.forException(e)
            }
        }

        setupDefaultSnapshots()
    }

    private fun setupDefaultSnapshots() {
        val snapOp = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOp.exists() } returns false
        currentOpSnap = snapOp

        val itemPedido = mapOf(
            "productoId" to "PROD-1",
            "productoNombre" to "Paracetamol 500mg",
            "cantidad" to 10,
            "cantidadRecibida" to 0,
            "precioCompra" to 2.50
        )
        val snapPed = mockk<DocumentSnapshot>(relaxed = true)
        every { snapPed.exists() } returns true
        every { snapPed.getString("estado") } returns "ENVIADO"
        every { snapPed.getString("proveedorId") } returns "PROV-1"
        every { snapPed.getString("proveedorNombre") } returns "Distribuidora Lima"
        every { snapPed.getString("proveedorRuc") } returns "20123456789"
        every { snapPed.get("items") } returns listOf(itemPedido)
        every { snapPed.get("recepciones") } returns emptyList<Map<String, Any>>()
        every { snapPed.getDouble("montoFacturadoReal") } returns 0.0
        currentPedidoSnap = snapPed

        val snapPuntero = mockk<DocumentSnapshot>(relaxed = true)
        every { snapPuntero.exists() } returns false
        currentPunteroSnap = snapPuntero

        val snapFactura = mockk<DocumentSnapshot>(relaxed = true)
        every { snapFactura.exists() } returns false
        currentFacturaSnap = snapFactura

        val snapProd = mockk<DocumentSnapshot>(relaxed = true)
        every { snapProd.exists() } returns true
        every { snapProd.id } returns "PROD-1"
        every { snapProd.get("lotes") } returns emptyMap<String, Any>()
        every { snapProd.getDouble("stock") } returns 0.0
        every { snapProd.getDouble("stockTotal") } returns 0.0
        every { snapProd.getString("proveedor") } returns "Distribuidora Lima"
        currentProductoSnap = snapProd

        val snapSaldo = mockk<DocumentSnapshot>(relaxed = true)
        every { snapSaldo.exists() } returns true
        every { snapSaldo.getDouble("saldoAFavor") } returns 100.0
        every { snapSaldo.get("historialSaldoAFavor") } returns emptyList<Map<String, Any>>()
        currentSaldoSnap = snapSaldo
    }

    @After
    fun tearDown() {
        SessionManager.testClienteId = null
        SessionManager.testSucursalId = null
        SessionManager.testRol = null
        SessionManager.testImpuestoTasa = null
    }

    private fun defaultItemEntrega(
        productoId: String = "PROD-1",
        cantComprada: Int = 10,
        costoUnitario: Double = 2.50
    ) = ItemRecepcionEntrega(
        productoId = productoId,
        productoNombre = "Paracetamol 500mg",
        presentacion = "Caja",
        loteNumero = "LOTE-001",
        vencimiento = "12/2028",
        cantidadComprada = cantComprada,
        bonificacionGratis = 0,
        cantidadTotal = cantComprada.toDouble(),
        costoUnitarioReal = costoUnitario,
        costoTotalReal = cantComprada * costoUnitario
    )

    @Test
    fun test_recepcion_contado_completa_exitosa() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00001",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 25.0,
            metodoPago = "Efectivo",
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("La recepción al contado completa debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_credito_nace_pendiente_sin_pago() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-002",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00002",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("La recepción a crédito sin pago debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_credito_con_pago_inicial_es_rechazada() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-003",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00003",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 10.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Una recepción a crédito con pago debe ser rechazada permanentemente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue("El mensaje debe explicar que crédito no admite pago inicial", err.causa.contains("crédito", ignoreCase = true))
    }

    @Test
    fun test_recepcion_sc_sin_pago_exitosa() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-004",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "S/C",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción S/C sin pago debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_sc_con_pago_o_saldo_es_rechazada() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-005",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "S/C",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 10.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción S/C con pago debe ser rechazada", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue("Mensaje debe advertir sobre S/C", err.causa.contains("S/C", ignoreCase = true))
    }

    @Test
    fun test_recepcion_contado_pago_mixto_exitoso() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-006",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00006",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 25.0,
            pagosRecepcion = listOf(
                PagoDetalle("Efectivo", 15.0, "OP-1"),
                PagoDetalle("Yape", 10.0, "OP-2")
            ),
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción con pago mixto que cubre el total debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_con_aplicacion_saldo_a_favor() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-007",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00007",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 5.0,
            saldoAFavorUsado = 20.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción cubierta con saldo a favor + dinero debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_entrega_parcial_actualiza_estado() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-008",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00008",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 12.50,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 5, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Entrega parcial debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_cierre_completo_con_ajuste() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-009",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00009",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 12.50,
            montoPagadoEnRecepcion = 0.0,
            cerrarConAjuste = true,
            items = listOf(defaultItemEntrega(cantComprada = 5, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción con ajuste debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_idempotencia_duplicado_y_conflicto() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-010",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00010",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        // 1. Simular que opRef ya existe con la misma huella
        val huellaExacta = cmd.calcularHuella()
        val snapOpDuplicado = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOpDuplicado.exists() } returns true
        every { snapOpDuplicado.getString("huella") } returns huellaExacta
        currentOpSnap = snapOpDuplicado

        val resDuplicado = caso.ejecutar(cmd)
        assertTrue("Misma operación y misma huella debe ser YaAplicada", resDuplicado is ResultadoOperacionFinanciera.YaAplicada)

        // 2. Simular que opRef ya existe con distinta huella (conflicto)
        val snapOpConflicto = mockk<DocumentSnapshot>(relaxed = true)
        every { snapOpConflicto.exists() } returns true
        every { snapOpConflicto.getString("huella") } returns "HUELLA_DISTINTA_ANTERIOR"
        currentOpSnap = snapOpConflicto

        val resConflicto = caso.ejecutar(cmd)
        assertTrue("Misma operación con distinto contenido debe ser Conflicto", resConflicto is ResultadoOperacionFinanciera.Conflicto)
    }

    @Test
    fun test_fallo_transaccional_rollback_completo() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-011",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00011",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        // Forzar error en la transacción
        every { mockDb.runTransaction<Any>(any()) } answers {
            Tasks.forException(IllegalStateException("Simulated transaction failure"))
        }

        val res = caso.ejecutar(cmd)
        assertTrue("Error en transacción debe resultar en ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
    }

    @Test
    fun test_error_red_reintentable() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-012",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00012",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        // Forzar error de red UNAVAILABLE
        every { mockDb.runTransaction<Any>(any()) } answers {
            Tasks.forException(RuntimeException("UNAVAILABLE: The service is currently unavailable."))
        }

        val res = caso.ejecutar(cmd)
        assertTrue("Fallo de red debe resultar en ErrorReintentable", res is ResultadoOperacionFinanciera.ErrorReintentable)
    }

    @Test
    fun test_cambio_sucursal_o_contexto_invalido() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-013",
            farmaciaId = "OTRA_FARMACIA",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00013",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Contexto no coincidente debe retornar ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue("Debe mencionar contexto de farmacia", err.causa.contains("farmacia", ignoreCase = true))
    }

    @Test
    fun test_factura_existente_perteneciente_a_otro_pedido_es_rechazada() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-014",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00014",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        // Simular que la factura ya existe y pertenece a OTRO pedido
        val snapFact = mockk<DocumentSnapshot>(relaxed = true)
        every { snapFact.exists() } returns true
        every { snapFact.getString("pedidoId") } returns "OTRO-PEDIDO-999"
        currentFacturaSnap = snapFact

        val res = caso.ejecutar(cmd)
        assertTrue("Factura existente de otro pedido debe ser rechazada", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue("Debe avisar que la factura ya fue registrada", err.causa.contains("ya fue registrada", ignoreCase = true))
    }

    @Test
    fun test_recepcion_sin_autorizacion_para_dinero_es_rechazada() = runBlocking {
        SessionManager.testRol = "Cajero" // Rol sin permisos de dinero/administración

        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-015",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "cajero@farmacia.com",
            usuarioNombre = "Cajero",
            pedidoId = "PED-001",
            numeroFactura = "F001-00015",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 25.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Sin autorización de dinero debe resultar en ErrorPermanente", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue("Mensaje debe avisar falta de autorización", err.causa.contains("autorización", ignoreCase = true))
    }

    @Test
    fun test_reuso_con_exceso_sin_causa_es_rechazado_con_cifras() = runBlocking {
        // Factura viva: papel 1000, recibido previo 600 (vía productos).
        // Hoy entran 550 → 1150 > 1000 (exceso) sin causa: la puerta real frena.
        val snapFact = mockk<DocumentSnapshot>(relaxed = true)
        every { snapFact.exists() } returns true
        every { snapFact.getString("pedidoId") } returns "PED-001"
        every { snapFact.getString("estadoPago") } returns "PENDIENTE"
        every { snapFact.getDouble("montoTotal") } returns 1000.0
        every { snapFact.getDouble("montoAcumulado") } returns 600.0
        every { snapFact.getDouble("montoPagado") } returns 0.0
        every { snapFact.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snapFact.get("items") } returns listOf(
            mapOf(
                "productoId" to "PROD-1",
                "productoNombre" to "Paracetamol 500mg",
                "loteNumero" to "LOTE-000",
                "vencimiento" to "11/2028",
                "cantidadTotal" to 6.0,
                "cantidadComprada" to 6.0,
                "bonificacionGratis" to 0.0,
                "costoTotal" to 600.0,
                "costoUnitario" to 100.0
            )
        )
        currentFacturaSnap = snapFact

        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-020",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00020",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 0.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 5, costoUnitario = 110.0))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Reuso con exceso y sin causa debe ser rechazado", res is ResultadoOperacionFinanciera.ErrorPermanente)
        val err = res as ResultadoOperacionFinanciera.ErrorPermanente
        assertTrue(
            "El mensaje debe decir que SOBRÓ mercadería: ${err.causa}",
            err.causa.contains("más de lo que dice el comprobante", ignoreCase = true)
        )
        assertTrue(
            "El mensaje debe traer la cifra del exceso (150.00): ${err.causa}",
            err.causa.contains("150.00")
        )
    }

    @Test
    fun test_reuso_con_exceso_y_causa_es_aplicado() = runBlocking {
        val snapFact = mockk<DocumentSnapshot>(relaxed = true)
        every { snapFact.exists() } returns true
        every { snapFact.getString("pedidoId") } returns "PED-001"
        every { snapFact.getString("estadoPago") } returns "PENDIENTE"
        every { snapFact.getDouble("montoTotal") } returns 1000.0
        every { snapFact.getDouble("montoAcumulado") } returns 600.0
        every { snapFact.getDouble("montoPagado") } returns 0.0
        every { snapFact.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snapFact.get("items") } returns listOf(
            mapOf(
                "productoId" to "PROD-1",
                "productoNombre" to "Paracetamol 500mg",
                "loteNumero" to "LOTE-000",
                "vencimiento" to "11/2028",
                "cantidadTotal" to 6.0,
                "cantidadComprada" to 6.0,
                "bonificacionGratis" to 0.0,
                "costoTotal" to 600.0,
                "costoUnitario" to 100.0
            )
        )
        currentFacturaSnap = snapFact

        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-021",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00021",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 0.0,
            montoPagadoEnRecepcion = 0.0,
            causaDiferencia = com.app.administradorfarmadon.compras.modelo.CausaDiferenciaPapel.PROVEEDOR_ENTREGO_DE_MAS,
            detalleDiferencia = "El proveedor mandó 2 cajas de más",
            items = listOf(defaultItemEntrega(cantComprada = 5, costoUnitario = 110.0))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Reuso con exceso y causa válida debe ser Aplicada", res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_pedido_incompleto_se_aplica_sin_causa() = runBlocking {
        // Misma factura viva (papel 1000, previo 600), pero hoy entra 1×110 = 110:
        // 600 + 110 = 710 contra papel 1000 → FALTA, no es exceso.
        // Con la regla vieja, abs(710 − 1000) = 290 > 0.01 la rechazaba.
        val snapFact = mockk<DocumentSnapshot>(relaxed = true)
        every { snapFact.exists() } returns true
        every { snapFact.getString("pedidoId") } returns "PED-001"
        every { snapFact.getString("estadoPago") } returns "PENDIENTE"
        every { snapFact.getDouble("montoTotal") } returns 1000.0
        every { snapFact.getDouble("montoAcumulado") } returns 600.0
        every { snapFact.getDouble("montoPagado") } returns 0.0
        every { snapFact.get("abonos") } returns emptyList<Map<String, Any>>()
        every { snapFact.get("items") } returns listOf(
            mapOf(
                "productoId" to "PROD-1",
                "productoNombre" to "Paracetamol 500mg",
                "loteNumero" to "LOTE-000",
                "vencimiento" to "11/2028",
                "cantidadTotal" to 6.0,
                "cantidadComprada" to 6.0,
                "bonificacionGratis" to 0.0,
                "costoTotal" to 600.0,
                "costoUnitario" to 100.0
            )
        )
        currentFacturaSnap = snapFact

        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-INCOMPLETO-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "F001-00098",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/10/2026",
            montoFactura = 0.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 1, costoUnitario = 110.0))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Un pedido incompleto es normal y debe aplicarse, fue: $res",
            res is ResultadoOperacionFinanciera.Aplicada)
    }

    @Test
    fun test_recepcion_sin_factura_genera_comprobante_automatico_sin_fact() = runBlocking {
        val caso = AplicarRecepcionPedido(mockDb)
        val cmd = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "OP-REC-SIN-FACT-1",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmacia.com",
            usuarioNombre = "Admin",
            pedidoId = "PED-001",
            numeroFactura = "",
            condicionPago = "Contado",
            fechaVencimientoPago = "",
            montoFactura = 25.0,
            montoPagadoEnRecepcion = 0.0,
            items = listOf(defaultItemEntrega(cantComprada = 10, costoUnitario = 2.50))
        )

        val res = caso.ejecutar(cmd)
        assertTrue("Recepción con número de factura vacío debe ser Aplicada exitosamente, fue: $res",
            res is ResultadoOperacionFinanciera.Aplicada)
        val aplicada = res as ResultadoOperacionFinanciera.Aplicada
        assertTrue("El comprobante generado debe comenzar con SIN-FACT, mensaje: ${aplicada.mensaje}",
            aplicada.mensaje.contains("SIN-FACT-"))
    }
}
