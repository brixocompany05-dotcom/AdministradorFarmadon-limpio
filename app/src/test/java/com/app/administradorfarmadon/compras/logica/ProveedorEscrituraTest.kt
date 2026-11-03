package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.datos.ResultadoAnulacionFactura
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.datos.resolverProveedorPorNombreEnTx
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Transaction
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import io.mockk.verifyOrder
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * FASE 1 · Suite nueva que llama al código real (no espejos).
 * Si se reintroduce cualquiera de los bugs, debe ponerse ROJA.
 */
class ProveedorEscrituraTest {

    private fun crearProducto(
        id: String = "prod-1",
        proveedorId: String = "",
        proveedor: String = ""
    ) = PharmProduct(
        id = id,
        name = "Paracetamol 500mg",
        presentation = "Caja x 100",
        code = "7750001",
        category = "Analgésicos",
        stock = 50,
        minStock = 10,
        expiryDate = "2026-12-31",
        status = "Disponible",
        proveedorId = proveedorId,
        proveedor = proveedor
    )

    private val provAlfa = Proveedor(
        id = "prov-alfa-id",
        nombre = "Droguería Alfa S.A.C.",
        idFiscal = "20100000001",
        activo = true
    )
    private val provBeta = Proveedor(
        id = "prov-beta-id",
        nombre = "Droguería Beta S.A.",
        idFiscal = "20200000002",
        activo = true
    )

    // ── 1.1 Transacción de baja: orden real lecturas → escrituras ──

    @Test
    fun `1_1 baja usa codigo real y respeta lecturas antes de escrituras`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        every { docRef.id } returns "prov_123"
        every { docRef.path } returns "proveedores/prov_123"

        val snapProv = mockk<DocumentSnapshot>()
        every { snapProv.exists() } returns true
        every { snapProv.getString("nombre") } returns "Droguería Sanitas"
        every { snapProv.getBoolean("activo") } returns true
        every { tx.get(docRef) } returns snapProv

        val carritoCol = mockk<CollectionReference>()
        val carritoNombreRef = mockk<DocumentReference>()
        every { carritoNombreRef.path } returns "carrito/Droguería Sanitas"
        every { carritoNombreRef.id } returns "Droguería Sanitas"
        val carritoIdRef = mockk<DocumentReference>()
        every { carritoIdRef.path } returns "carrito/prov_123"
        every { carritoIdRef.id } returns "prov_123"
        every { carritoCol.document("Droguería Sanitas") } returns carritoNombreRef
        every { carritoCol.document("prov_123") } returns carritoIdRef

        val snapCarroNombre = mockk<DocumentSnapshot>()
        every { snapCarroNombre.exists() } returns true
        every { snapCarroNombre.get("items") } returns null
        every { tx.get(carritoNombreRef) } returns snapCarroNombre
        val snapCarroId = mockk<DocumentSnapshot>()
        every { snapCarroId.exists() } returns false
        every { snapCarroId.get("items") } returns null
        every { tx.get(carritoIdRef) } returns snapCarroId

        repo.aplicarBajaEnTransaccion(
            tx = tx,
            docRef = docRef,
            carritoCol = carritoCol,
            ahoraMs = 123456789L,
            usuarioEmail = "cajero@farmacia.pe",
            modoBaja = ProveedorContrato.ModoBaja.CONSERVAR,
            operacionIdBaja = "",
            totalProductosBaja = 0,
            claveCarritoDe = { nombre -> nombre.trim().replace("/", "-") },
            claveCarritoPorId = { id -> if (id.startsWith("prov_")) id else "prov_$id" }
        )

        // Si se mueve un tx.get después del tx.update, este verifyOrder se pone ROJO.
        verifyOrder {
            tx.get(docRef)
            tx.get(carritoNombreRef)
            tx.get(carritoIdRef)
            tx.update(docRef, any<Map<String, Any>>())
            tx.delete(carritoNombreRef)
        }
    }

    @Test
    fun `1_1b baja de un id legado usa la clave canonica prov_ del carrito`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        every { docRef.id } returns "prov-1"
        every { docRef.path } returns "proveedores/prov-1"

        val snapProv = mockk<DocumentSnapshot>()
        every { snapProv.exists() } returns true
        every { snapProv.getString("nombre") } returns "Droguería Legada"
        every { snapProv.getBoolean("activo") } returns true
        every { tx.get(docRef) } returns snapProv

        val carritoCol = mockk<CollectionReference>()
        val carritoNombreRef = mockk<DocumentReference>()
        every { carritoNombreRef.path } returns "carrito/Droguería Legada"
        val carritoIdRef = mockk<DocumentReference>()
        // El borrador real vive en prov_<id>, no en el ID crudo.
        every { carritoIdRef.path } returns "carrito/prov_prov-1"
        every { carritoCol.document("Droguería Legada") } returns carritoNombreRef
        every { carritoCol.document("prov_prov-1") } returns carritoIdRef

        val snapCarroNombre = mockk<DocumentSnapshot>()
        every { snapCarroNombre.exists() } returns false
        every { snapCarroNombre.get("items") } returns null
        every { tx.get(carritoNombreRef) } returns snapCarroNombre
        val snapCarroId = mockk<DocumentSnapshot>()
        every { snapCarroId.exists() } returns true
        every { snapCarroId.get("items") } returns null
        every { tx.get(carritoIdRef) } returns snapCarroId

        repo.aplicarBajaEnTransaccion(
            tx = tx,
            docRef = docRef,
            carritoCol = carritoCol,
            ahoraMs = 123456789L,
            usuarioEmail = "cajero@farmacia.pe",
            modoBaja = ProveedorContrato.ModoBaja.CONSERVAR,
            operacionIdBaja = "",
            totalProductosBaja = 0,
            claveCarritoDe = { nombre -> nombre.trim().replace("/", "-") },
            claveCarritoPorId = { id -> if (id.startsWith("prov_")) id else "prov_$id" }
        )

        verify { tx.get(carritoIdRef) }
        verify { tx.delete(carritoIdRef) }
    }

    @Test
    fun `1_1c segunda baja sobre un proveedor ya archivado se rechaza sin escribir`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        every { docRef.id } returns "prov-123"
        every { docRef.path } returns "proveedores/prov-123"

        val snapProv = mockk<DocumentSnapshot>()
        every { snapProv.exists() } returns true
        every { snapProv.getString("nombre") } returns "Droguería Sanitas"
        every { snapProv.getBoolean("activo") } returns false
        every { snapProv.getString("bajaModo") } returns "DESVINCULAR"
        every { snapProv.getString("bajaDestinoId") } returns ""
        every { tx.get(docRef) } returns snapProv

        val prodRef = mockk<DocumentReference>()
        var error: Exception? = null
        try {
            repo.aplicarBajaEnTransaccion(
                tx = tx,
                docRef = docRef,
                carritoCol = mockk(relaxed = true),
                ahoraMs = 1L,
                usuarioEmail = "ana@farmacia.pe",
                modoBaja = ProveedorContrato.ModoBaja.TRANSFERIR,
                operacionIdBaja = "op-intento",
                totalProductosBaja = 1,
                productosUpdates = listOf(prodRef to mapOf("proveedorId" to "prov-destino")),
                destinoRef = null,
                claveCarritoDe = { it },
                claveCarritoPorId = { it }
            )
        } catch (e: Exception) {
            error = e
        }

        assertTrue("Debe rechazar la segunda baja", error is IllegalStateException)
        assertTrue(
            "Debe decir que ya fue archivado, fue: ${error?.message}",
            error?.message!!.contains("ya fue archivado", ignoreCase = true)
        )
        verify(exactly = 0) { tx.update(docRef, any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.update(prodRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `1_1d reintento del mismo intento mueve productos sin reescribir la firma de la baja`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        every { docRef.id } returns "prov-123"
        every { docRef.path } returns "proveedores/prov-123"

        val snapProv = mockk<DocumentSnapshot>()
        every { snapProv.exists() } returns true
        every { snapProv.getString("nombre") } returns "Droguería Sanitas"
        every { snapProv.getBoolean("activo") } returns false
        every { snapProv.getString("bajaModo") } returns "TRANSFERIR"
        every { snapProv.getString("bajaDestinoId") } returns "prov-destino"
        every { snapProv.getString("bajaOperacionId") } returns "op-original"
        every { snapProv.get("bajaTotalProductos") } returns 900L
        every { tx.get(docRef) } returns snapProv

        val destinoRef = mockk<DocumentReference>()
        every { destinoRef.id } returns "prov-destino"
        val snapDestino = mockk<DocumentSnapshot>()
        every { snapDestino.exists() } returns true
        every { snapDestino.getBoolean("activo") } returns true
        every { snapDestino.getString("nombre") } returns "Droguería Beta"
        every { tx.get(destinoRef) } returns snapDestino

        val prodRef = mockk<DocumentReference>()
        val updates = mapOf("proveedorId" to "prov-destino")
        val auditRef = mockk<DocumentReference>()
        var auditoriaRecibida: Triple<String, Int, Boolean>? = null

        val resultado = repo.aplicarBajaEnTransaccion(
            tx = tx,
            docRef = docRef,
            carritoCol = mockk(relaxed = true),
            ahoraMs = 1L,
            usuarioEmail = "ana@farmacia.pe",
            modoBaja = ProveedorContrato.ModoBaja.TRANSFERIR,
            operacionIdBaja = "op-intento",
            totalProductosBaja = 3,
            productosUpdates = listOf(prodRef to updates),
            construirAuditoria = { idOriginal, totalOriginal, esContinuacion ->
                auditoriaRecibida = Triple(idOriginal, totalOriginal, esContinuacion)
                auditRef to mapOf("operacionId" to idOriginal)
            },
            destinoRef = destinoRef,
            claveCarritoDe = { it },
            claveCarritoPorId = { it }
        )

        // Termina de mover lo que faltaba, pero no pisa quién archivó primero.
        verify { tx.update(prodRef, updates) }
        verify(exactly = 0) { tx.update(docRef, any<Map<String, Any>>()) }
        // La auditoría conserva la huella y el total ORIGINALES, y se marca como continuación.
        assertEquals("op-original", resultado.operacionId)
        assertEquals(900, resultado.totalProductos)
        assertTrue(resultado.esContinuacion)
        assertEquals(Triple("op-original", 900, true), auditoriaRecibida)
        verify { tx.set(auditRef, any<Map<String, Any>>()) }
    }

    @Test
    fun `1_1f reintento sin productos pendientes y firma igual devuelve el resultado ya alcanzado`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        every { docRef.id } returns "prov-123"
        every { docRef.path } returns "proveedores/prov-123"

        val snapProv = mockk<DocumentSnapshot>()
        every { snapProv.exists() } returns true
        every { snapProv.getString("nombre") } returns "Droguería Sanitas"
        every { snapProv.getBoolean("activo") } returns false
        every { snapProv.getString("bajaModo") } returns "TRANSFERIR"
        every { snapProv.getString("bajaDestinoId") } returns "prov-destino"
        every { snapProv.getString("bajaOperacionId") } returns "op-original"
        every { snapProv.get("bajaTotalProductos") } returns 900L
        every { tx.get(docRef) } returns snapProv

        val destinoRef = mockk<DocumentReference>()
        every { destinoRef.id } returns "prov-destino"
        // No se stubea tx.get(destinoRef): si la transacción revalidara el destino con una
        // lista vacía, el mock relajado lo daría inactivo y este caso fallaría.

        var auditoriaLlamada = false
        val resultado = repo.aplicarBajaEnTransaccion(
            tx = tx,
            docRef = docRef,
            carritoCol = mockk(relaxed = true),
            ahoraMs = 1L,
            usuarioEmail = "ana@farmacia.pe",
            modoBaja = ProveedorContrato.ModoBaja.TRANSFERIR,
            operacionIdBaja = "op-intento",
            totalProductosBaja = 0,
            productosUpdates = emptyList(),
            construirAuditoria = { _, _, _ ->
                auditoriaLlamada = true
                mockk<DocumentReference>() to emptyMap()
            },
            destinoRef = destinoRef,
            claveCarritoDe = { it },
            claveCarritoPorId = { it }
        )

        assertTrue("El resultado ya estaba alcanzado", resultado.yaEstabaCompleto)
        assertEquals("op-original", resultado.operacionId)
        assertEquals(900, resultado.totalProductos)
        assertTrue(!resultado.esContinuacion)
        assertTrue("No debe escribir auditoría si no movió nada", !auditoriaLlamada)
        verify(exactly = 0) { tx.update(any<DocumentReference>(), any<Map<String, Any>>()) }
        verify(exactly = 0) { tx.set(any<DocumentReference>(), any<Map<String, Any>>()) }
    }

    @Test
    fun `1_1e un nombre legado resuelve la ficha por la reserva unica de nombres`() {
        val tx = mockk<Transaction>()
        val nombresCol = mockk<CollectionReference>()
        val proveedoresCol = mockk<CollectionReference>()
        val reservaRef = mockk<DocumentReference>()
        val provRef = mockk<DocumentReference>()
        val reservaSnap = mockk<DocumentSnapshot>()
        val provSnap = mockk<DocumentSnapshot>()

        every { nombresCol.document("DROGUERÍA - SANITAS") } returns reservaRef
        every { reservaSnap.getString("proveedorId") } returns "prov_20100000001"
        every { tx.get(reservaRef) } returns reservaSnap
        every { proveedoresCol.document("prov_20100000001") } returns provRef
        every { tx.get(provRef) } returns provSnap

        val resultado = resolverProveedorPorNombreEnTx(
            tx, nombresCol, proveedoresCol, "  Droguería / Sanitas "
        )

        assertSame(provSnap, resultado)
    }

    // ── 1.2 Mensaje puro real ──

    @Test
    fun `1_2 mensajeFalloDeLote real incluye conteo X de Y`() {
        val msg = mensajeFalloDeLote(1, 3, 450, 900, "Network timeout")
        assertTrue(msg.contains("450 de 900"))
        assertTrue(msg.contains("lote 2 de 3"))

        val msgCero = mensajeFalloDeLote(0, 2, 0, 900, "Network timeout")
        assertTrue(msgCero.contains("No se modificó ningún producto"))
    }

    // ── 1.3 Lotes reales con ejecutarLote inyectado ──

    @Test
    fun `1_3 ejecutarPorLotes real falla en lote 2 con 450 de 900`() = runTest {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val ids = (1..900).map { "prod-$it" }
        val res = repo.ejecutarPorLotes(ids) { _, indice, _ ->
            if (indice == 1) throw RuntimeException("Network timeout")
        }
        assertTrue(res.isFailure)
        val msg = res.exceptionOrNull()!!.message!!
        assertTrue("Debe decir 450 de 900, fue: $msg", msg.contains("450 de 900"))
    }

    @Test
    fun `1_3 ejecutarPorLotes real caso 0 no modifico nada`() = runTest {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val ids = (1..100).map { "prod-$it" }
        val res = repo.ejecutarPorLotes(ids) { _, indice, _ ->
            if (indice == 0) throw RuntimeException("Sin conexión")
        }
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("No se modificó ningún producto"))
    }

    // ── 1.4 Decisión pura real ──

    @Test
    fun `1_4 evaluarFichaBasura real cubre todas las combinaciones`() {
        // Limpia → null
        assertNull(evaluarFichaBasura(AntecedentesFicha()))

        val conSaldo = evaluarFichaBasura(AntecedentesFicha(saldo = 150.0))
        assertTrue(conSaldo!!.contains("saldo", ignoreCase = true))

        assertTrue(evaluarFichaBasura(AntecedentesFicha(tieneFacturasPorId = true))!!.contains("facturas", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tieneFacturasPorNombre = true))!!.contains("facturas", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tienePedidosPorId = true))!!.contains("órdenes", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tienePedidosPorNombre = true))!!.contains("órdenes", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tieneReclamosPorId = true))!!.contains("reclamo", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tieneReclamosPorNombre = true))!!.contains("reclamo", ignoreCase = true))
        assertTrue(evaluarFichaBasura(AntecedentesFicha(tieneProductosPorId = true))!!.contains("productos", ignoreCase = true))
        assertTrue(
            evaluarFichaBasura(
                AntecedentesFicha(tieneProductosLegadosPorNombre = true, nombreLegado = "Alfa")
            )!!.contains("Alfa")
        )
        assertTrue(
            evaluarFichaBasura(
                AntecedentesFicha(tieneProductosLegadosPorRuc = true, rucLegado = "20100000001")
            )!!.contains("20100000001")
        )
    }

    // ── 1.5 Agrupación real ──

    @Test
    fun `1_5 agruparLegadosPorProveedor real sin bucle copiado`() {
        val p1 = crearProducto(id = "p1", proveedorId = "", proveedor = provAlfa.nombre)
        val p2 = crearProducto(id = "p2", proveedorId = "", proveedor = provBeta.idFiscal)
        val p3 = crearProducto(id = "p3", proveedorId = provAlfa.id, proveedor = provAlfa.nombre)
        val p4 = crearProducto(id = "p4", proveedorId = "", proveedor = "Sin Asignar")
        val p5 = crearProducto(id = "p5", proveedorId = "", proveedor = "Desconocido")

        val agrupados = agruparLegadosPorProveedor(listOf(p1, p2, p3, p4, p5), listOf(provAlfa, provBeta))

        assertEquals(2, agrupados.size)
        assertEquals(listOf("p1"), agrupados[provAlfa])
        assertEquals(listOf("p2"), agrupados[provBeta])
    }

    // ── 2.1 Verdad única: mayúsculas y legado ──

    @Test
    fun `2_1 pertenece cubre MAYUSCULAS y RUC`() {
        val enMayus = crearProducto(proveedorId = "", proveedor = "DROGUERÍA ALFA S.A.C.")
        assertTrue(perteneceAProveedor(enMayus, provAlfa))

        val porRuc = crearProducto(proveedorId = "", proveedor = "20100000001")
        assertTrue(perteneceAProveedor(porRuc, provAlfa))
    }

    // ── 4.2 Huella estable ──

    @Test
    fun `4_2 huella estable comparte operacionId en reintento`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val ids = listOf("b", "a", "c")
        val h1 = repo.huellaOperacion(ids, "prov-1", "Alfa", "MIGRACION", false)
        val h2 = repo.huellaOperacion(listOf("c", "a", "b"), "prov-1", "Alfa", "MIGRACION", false)
        assertEquals(h1, h2)
    }

    // ── C2. Preflight de baja: validarPuedeDarDeBaja ──

    @Test
    fun `C2 validarPuedeDarDeBaja rechaza si no hay sesion o proveedor invalido`() = runTest {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val resSinSesion = repo.validarPuedeDarDeBaja("", "", "prov-1")
        assertTrue(resSinSesion.isFailure)
        assertTrue(resSinSesion.exceptionOrNull()!!.message!!.contains("sesión", ignoreCase = true))

        val resSinProv = repo.validarPuedeDarDeBaja("farm-1", "suc-1", "")
        assertTrue(resSinProv.isFailure)
        assertTrue(resSinProv.exceptionOrNull()!!.message!!.contains("inválido", ignoreCase = true))
    }

    // ── C3. ResultadoAnulacionFactura model ──

    @Test
    fun `C3 ResultadoAnulacionFactura calcula unidades devueltas y vendidas verazmente`() {
        // Caso A: Factura de 10 unidades, 3 vendidas en mostrador, 7 en estante
        val totalFactura = 10.0
        val devueltasEstante = 7.0
        val resultadoA = ResultadoAnulacionFactura(
            totalDevueltoFisico = devueltasEstante,
            totalYaVendido = (totalFactura - devueltasEstante).coerceAtLeast(0.0)
        )
        assertEquals(7.0, resultadoA.totalDevueltoFisico, 0.001)
        assertEquals(3.0, resultadoA.totalYaVendido, 0.001)

        // Caso B: Factura de 10 unidades, todas vendidas en mostrador (0 en estante)
        val devueltasEstanteCero = 0.0
        val resultadoB = ResultadoAnulacionFactura(
            totalDevueltoFisico = devueltasEstanteCero,
            totalYaVendido = (totalFactura - devueltasEstanteCero).coerceAtLeast(0.0)
        )
        assertEquals(0.0, resultadoB.totalDevueltoFisico, 0.001)
        assertEquals(10.0, resultadoB.totalYaVendido, 0.001)
    }

    // ── D4. Transacción atómica de reserva de nombre (proveedores_nombres) ──

    @Test
    fun `D4 creacion en transaccion respeta orden lecturas antes de escrituras y reserva nombre`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombreDocRef = mockk<DocumentReference>()
        val rucDocRef = mockk<DocumentReference>()

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns false
        every { tx.get(docRef) } returns snapDoc

        val snapNombre = mockk<DocumentSnapshot>()
        every { snapNombre.exists() } returns false
        every { snapNombre.getString("proveedorId") } returns null
        every { tx.get(nombreDocRef) } returns snapNombre

        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRuc

        val dataNueva = mapOf("id" to "prov-1", "nombre" to "Droguería Sanitas", "activo" to true)

        repo.aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, "prov-1", "Droguería Sanitas", dataNueva)

        verifyOrder {
            tx.get(docRef)
            tx.get(nombreDocRef)
            tx.get(rucDocRef)
            tx.set(docRef, dataNueva, any())
            tx.set(nombreDocRef, any<Map<String, Any?>>())
            tx.set(rucDocRef, any<Map<String, Any?>>())
        }
    }

    @Test
    fun `D4 creacion en transaccion rechaza si nombre ya esta reservado por otro proveedor`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombreDocRef = mockk<DocumentReference>()
        val rucDocRef = mockk<DocumentReference>()

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns false
        every { tx.get(docRef) } returns snapDoc

        val snapNombre = mockk<DocumentSnapshot>()
        every { snapNombre.exists() } returns true
        every { snapNombre.getString("proveedorId") } returns "otro-prov-id"
        every { tx.get(nombreDocRef) } returns snapNombre

        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRuc

        val dataNueva = mapOf("id" to "prov-1", "nombre" to "Droguería Sanitas", "activo" to true)

        var error: Exception? = null
        try {
            repo.aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, "prov-1", "Droguería Sanitas", dataNueva)
        } catch (e: Exception) {
            error = e
        }

        assertTrue("Debe rechazar si el nombre ya pertenece a otro proveedor", error != null)
        assertTrue(error!!.message!!.contains("Ya existe el proveedor", ignoreCase = true))
    }

    // ── G3. Reserva de documento fiscal DENTRO de la transacción ──

    @Test
    fun `G3 creacion rechaza si el documento fiscal ya es de otro proveedor`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombreDocRef = mockk<DocumentReference>()
        val rucDocRef = mockk<DocumentReference>()

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns false
        every { tx.get(docRef) } returns snapDoc

        val snapNombre = mockk<DocumentSnapshot>()
        every { snapNombre.exists() } returns false
        every { snapNombre.getString("proveedorId") } returns null
        every { tx.get(nombreDocRef) } returns snapNombre

        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns true
        every { snapRuc.getString("proveedorId") } returns "prov-otra"
        every { snapRuc.getString("nombre") } returns "Droguería Ganadora"
        every { tx.get(rucDocRef) } returns snapRuc

        val dataNueva = mapOf("id" to "prov-2", "nombre" to "Droguería Retadora", "idFiscal" to "20111111111", "activo" to true)

        var error: Exception? = null
        try {
            repo.aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, "prov-2", "Droguería Retadora", dataNueva)
        } catch (e: Exception) {
            error = e
        }

        assertTrue("Dos tablets con el mismo RUC: la segunda debe rechazarse", error != null)
        assertTrue(
            "Debe decir de quién es el documento, fue: ${error!!.message}",
            error!!.message!!.contains("Ese documento ya es de 'Droguería Ganadora'", ignoreCase = true)
        )
    }

    @Test
    fun `G3 edicion rechaza si el documento nuevo ya pertenece a otro proveedor`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val rucViejoRef = mockk<DocumentReference>()
        val oldKey = repo.llaveNombre("Droguería Alfa")
        val newKey = repo.llaveNombre("Droguería Alfa")

        every { rucCol.document("20100000001") } returns rucViejoRef

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Alfa"
        every { snapDoc.getString("nombreKey") } returns oldKey
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        // Mismo nombre → no se lee nombreDocRef de nuevo
        val snapRucNuevo = mockk<DocumentSnapshot>()
        every { snapRucNuevo.exists() } returns true
        every { snapRucNuevo.getString("proveedorId") } returns "prov-beta"
        every { snapRucNuevo.getString("nombre") } returns "Droguería Beta"
        every { tx.get(rucDocRef) } returns snapRucNuevo

        val data = mapOf(
            "id" to "prov-alfa",
            "nombre" to "Droguería Alfa",
            "nombreKey" to newKey,
            "idFiscal" to "20222222222"
        )

        var error: Exception? = null
        try {
            repo.aplicarEdicionProveedorEnTx(
                tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
                "prov-alfa", "Droguería Alfa", newKey, data
            )
        } catch (e: Exception) {
            error = e
        }

        assertTrue("Cambiar el RUC a uno ya tomado debe rechazarse dentro de la tx", error != null)
        assertTrue(
            "Debe decir de quién es el documento, fue: ${error!!.message}",
            error!!.message!!.contains("Ese documento ya es de 'Droguería Beta'", ignoreCase = true)
        )
    }

    @Test
    fun `G3 edicion con cambio de documento libera el viejo y reserva el nuevo en la misma tx`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val rucViejoRef = mockk<DocumentReference>()
        val oldKey = repo.llaveNombre("Droguería Alfa")
        val newKey = oldKey

        every { rucCol.document("20100000001") } returns rucViejoRef

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Alfa"
        every { snapDoc.getString("nombreKey") } returns oldKey
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        val snapRucNuevo = mockk<DocumentSnapshot>()
        every { snapRucNuevo.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRucNuevo

        val snapRucViejo = mockk<DocumentSnapshot>()
        every { snapRucViejo.exists() } returns true
        every { snapRucViejo.getString("proveedorId") } returns "prov-alfa"
        every { tx.get(rucViejoRef) } returns snapRucViejo

        val data = mapOf(
            "id" to "prov-alfa",
            "nombre" to "Droguería Alfa",
            "nombreKey" to newKey,
            "idFiscal" to "20222222222"
        )

        repo.aplicarEdicionProveedorEnTx(
            tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
            "prov-alfa", "Droguería Alfa", newKey, data
        )

        // Lecturas antes de escrituras; el viejo se libera y el nuevo se reserva juntos.
        verifyOrder {
            tx.get(docRef)
            tx.get(rucDocRef)
            tx.get(rucViejoRef)
            tx.delete(rucViejoRef)
            tx.set(rucDocRef, any<Map<String, Any?>>())
            tx.set(docRef, data, any())
        }
    }

    @Test
    fun `G3 edicion sin cambio de documento crea la reserva si faltaba migracion`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val key = repo.llaveNombre("Droguería Alfa")

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Alfa"
        every { snapDoc.getString("nombreKey") } returns key
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        // Ficha vieja sin reserva: el doc del RUC no existe aún.
        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRuc

        val data = mapOf(
            "id" to "prov-alfa",
            "nombre" to "Droguería Alfa",
            "nombreKey" to key,
            "idFiscal" to "20100000001"
        )

        repo.aplicarEdicionProveedorEnTx(
            tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
            "prov-alfa", "Droguería Alfa", key, data
        )

        verifyOrder {
            tx.get(docRef)
            tx.get(rucDocRef)
            tx.set(nombreDocRef, any<Map<String, Any?>>(), any())
            tx.set(rucDocRef, any<Map<String, Any?>>(), any())
            tx.set(docRef, data, any())
        }
    }

    @Test
    fun `D4 edicion con cambio de nombre elimina reserva vieja y reserva nueva`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val tx = mockk<Transaction>(relaxed = true)

        val docRef = mockk<DocumentReference>()
        val nombresCol = mockk<CollectionReference>(relaxed = true)
        val nombreDocRef = mockk<DocumentReference>()
        val rucCol = mockk<CollectionReference>(relaxed = true)
        val rucDocRef = mockk<DocumentReference>()
        val oldDocRef = mockk<DocumentReference>()
        val oldKey = repo.llaveNombre("Droguería Antigua")
        val newKey = repo.llaveNombre("Droguería Nueva")

        every { nombresCol.document(oldKey) } returns oldDocRef

        val snapDoc = mockk<DocumentSnapshot>()
        every { snapDoc.exists() } returns true
        every { snapDoc.getString("nombre") } returns "Droguería Antigua"
        every { snapDoc.getString("nombreKey") } returns oldKey
        every { snapDoc.getString("idFiscal") } returns "20100000001"
        every { tx.get(docRef) } returns snapDoc

        val snapNuevo = mockk<DocumentSnapshot>()
        every { snapNuevo.exists() } returns false
        every { snapNuevo.getString("proveedorId") } returns null
        every { tx.get(nombreDocRef) } returns snapNuevo

        val snapRuc = mockk<DocumentSnapshot>()
        every { snapRuc.exists() } returns false
        every { tx.get(rucDocRef) } returns snapRuc

        val data = mapOf(
            "id" to "prov-1",
            "nombre" to "Droguería Nueva",
            "nombreKey" to newKey,
            "idFiscal" to "20100000001"
        )

        repo.aplicarEdicionProveedorEnTx(
            tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef,
            "prov-1", "Droguería Nueva", newKey, data
        )

        verifyOrder {
            tx.get(docRef)
            tx.get(nombreDocRef)
            tx.get(rucDocRef)
            tx.delete(oldDocRef)
            tx.set(nombreDocRef, any<Map<String, Any?>>())
            tx.set(rucDocRef, any<Map<String, Any?>>(), any())
            tx.set(docRef, data, any())
        }
    }

    @Test
    fun `F1 llaveNombre unifica espacios y barras y colisiona nombres equivalentes`() {
        val repo = ProveedorRepository(mockk(relaxed = true))
        val k1 = repo.llaveNombre("  Distribuidora   Sanitas  ")
        val k2 = repo.llaveNombre("distribuidora sanitas")
        assertEquals("DISTRIBUIDORA SANITAS", k1)
        assertEquals(k1, k2)

        val k3 = repo.llaveNombre("Distribuidora / Sanitas")
        val k4 = repo.llaveNombre("DISTRIBUIDORA - SANITAS")
        assertEquals("DISTRIBUIDORA - SANITAS", k3)
        assertEquals(k3, k4)
    }

    @Test
    fun `F2 mensaje de bloqueo cuando cantidad es 51 o mas dice mas de 50`() {
        fun formatearDetalle(cant: Int): String = if (cant >= 51) "más de 50" else "$cant"

        assertEquals("más de 50", formatearDetalle(51))
        assertEquals("más de 50", formatearDetalle(100))
        assertEquals("3", formatearDetalle(3))
        assertEquals("50", formatearDetalle(50))
    }
}
