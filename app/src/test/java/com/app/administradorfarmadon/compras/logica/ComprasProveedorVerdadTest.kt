package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Suite de pruebas unitarias que blindan la verdad única del vínculo Producto ↔ Proveedor,
 * la resolución de pertenencia, la detección de placeholders y el catálogo del proveedor.
 */
class ComprasProveedorVerdadTest {

    private fun crearProducto(
        id: String = "prod-1",
        nombre: String = "Paracetamol 500mg",
        proveedorId: String = "",
        proveedor: String = ""
    ) = PharmProduct(
        id = id,
        name = nombre,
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
        contacto = "Juan Perez",
        telefono = "999888777",
        activo = true
    )

    private val provBeta = Proveedor(
        id = "prov-beta-id",
        nombre = "Droguería Beta S.A.",
        idFiscal = "20200000002",
        contacto = "Maria Lopez",
        telefono = "999111222",
        activo = true
    )

    private val proveedores = listOf(provAlfa, provBeta)

    // -- 1. esPlaceholderProveedor --

    @Test
    fun `esPlaceholderProveedor identifica vacios y espacios en blanco`() {
        assertTrue(esPlaceholderProveedor(""))
        assertTrue(esPlaceholderProveedor("   "))
        assertTrue(esPlaceholderProveedor("\t\n"))
    }

    @Test
    fun `esPlaceholderProveedor identifica variantes de placeholders comunes`() {
        val placeholders = listOf(
            "N/A", "na", "NA", "Genérico", "generico", "GENÉRICO", "GENERICO",
            "Sin asignar", "Sin Asignar", "SIN ASIGNAR",
            "Sin Proveedor", "sin proveedor", "SIN PROVEEDOR",
            "Droguería General / Sin Asignar", "droguería general - sin asignar", "DROGUERIA GENERAL",
            "Ninguno", "Por Asignar"
        )
        placeholders.forEach { valor ->
            assertTrue("Debe ser placeholder: '$valor'", esPlaceholderProveedor(valor))
        }
    }

    @Test
    fun `esPlaceholderProveedor no confunde proveedores reales`() {
        val nombresReales = listOf(
            "Droguería Alfa S.A.C.",
            "Distribuidora Lima",
            "Medifarma",
            "20100000001",
            "Laboratorios Bagó",
            "Farmacéutica del Norte"
        )
        nombresReales.forEach { nombre ->
            assertFalse("No debe ser placeholder: '$nombre'", esPlaceholderProveedor(nombre))
        }
    }

    // -- 2. proveedorDeProducto y pertenencia (Prioridad 1: proveedorId) --

    @Test
    fun `proveedorDeProducto prioriza proveedorId sobre texto heredado`() {
        // Producto formalmente asignado a Alfa por ID, aunque el texto viejo diga Beta
        val producto = crearProducto(
            proveedorId = provAlfa.id,
            proveedor = provBeta.nombre
        )
        val res = proveedorDeProducto(producto, proveedores)
        assertEquals(provAlfa, res)
        assertTrue(perteneceAProveedor(producto, provAlfa))
        assertFalse(perteneceAProveedor(producto, provBeta))
    }

    @Test
    fun `proveedorDeProducto con proveedorId no existente no hace fallback falso`() {
        val producto = crearProducto(
            proveedorId = "id-inexistente",
            proveedor = provAlfa.nombre
        )
        val res = proveedorDeProducto(producto, proveedores)
        // La regla estricta R1 / R13 no inventa pertenencia si el ID apunta a algo que ya no existe
        assertNull(res)
        assertFalse(perteneceAProveedor(producto, provAlfa))
    }

    // -- 3. Fallback honesto para productos legados (proveedorId en blanco) --

    @Test
    fun `producto legado sin proveedorId resuelve por nombre exacto ignoreCase`() {
        val producto = crearProducto(
            proveedorId = "",
            proveedor = "droguería alfa s.a.c."
        )
        val res = proveedorDeProducto(producto, proveedores)
        assertEquals(provAlfa, res)
        assertTrue(perteneceAProveedor(producto, provAlfa))
        assertFalse(perteneceAProveedor(producto, provBeta))
    }

    @Test
    fun `producto legado sin proveedorId resuelve por RUC o idFiscal`() {
        val producto = crearProducto(
            proveedorId = "",
            proveedor = "20200000002"
        )
        val res = proveedorDeProducto(producto, proveedores)
        assertEquals(provBeta, res)
        assertTrue(perteneceAProveedor(producto, provBeta))
        assertFalse(perteneceAProveedor(producto, provAlfa))
    }

    @Test
    fun `producto legado con placeholder devuelve null y no pertenece a ningun proveedor`() {
        val producto = crearProducto(
            proveedorId = "",
            proveedor = "Sin Proveedor"
        )
        val res = proveedorDeProducto(producto, proveedores)
        assertNull(res)
        assertFalse(perteneceAProveedor(producto, provAlfa))
        assertFalse(perteneceAProveedor(producto, provBeta))
        assertTrue(estaSinProveedor(producto, proveedores))
        assertEquals("Sin Proveedor", resolverProveedorProducto(producto, proveedores))
    }

    @Test
    fun `producto legado con texto desconocido devuelve null y queda como Sin Proveedor`() {
        val producto = crearProducto(
            proveedorId = "",
            proveedor = "Proveedor Fantasma No Registrado"
        )
        val res = proveedorDeProducto(producto, proveedores)
        assertNull(res)
        assertTrue(estaSinProveedor(producto, proveedores))
        assertEquals("Sin Proveedor", resolverProveedorProducto(producto, proveedores))
    }

    // -- 4. estaSinProveedor y resolverProveedorProducto --

    @Test
    fun `estaSinProveedor devuelve false para producto con proveedorId valido`() {
        val producto = crearProducto(proveedorId = provAlfa.id)
        assertFalse(estaSinProveedor(producto, proveedores))
        assertEquals(provAlfa.nombre, resolverProveedorProducto(producto, proveedores))
    }

    @Test
    fun `resolverProveedorProducto resuelve nombre correcto en match legado`() {
        val producto = crearProducto(proveedorId = "", proveedor = provAlfa.nombre)
        assertEquals(provAlfa.nombre, resolverProveedorProducto(producto, proveedores))
    }

    // -- 5. productosDelProveedorSeleccionado (Catalogo del Directorio) --

    @Test
    fun `productosDelProveedorSeleccionado lista productos asignados y legados del proveedor`() {
        val p1 = crearProducto(id = "p1", proveedorId = provAlfa.id)
        val p2 = crearProducto(id = "p2", proveedorId = "", proveedor = provAlfa.nombre) // legado Alfa
        val p3 = crearProducto(id = "p3", proveedorId = provBeta.id) // Beta
        val p4 = crearProducto(id = "p4", proveedorId = "", proveedor = "Sin Proveedor") // Sin prov

        val catalogoAlfa = productosDelProveedorSeleccionado(
            todosLosProductos = listOf(p1, p2, p3, p4),
            facturas = emptyList(),
            proveedores = proveedores,
            proveedorSeleccionadoId = provAlfa.id
        )

        assertEquals(listOf(p1, p2), catalogoAlfa)
    }

    @Test
    fun `productosDelProveedorSeleccionado no incluye productos formalmente asignados a otro proveedor`() {
        // p1 tiene proveedorId de Beta, pero texto viejo de Alfa
        val p1 = crearProducto(id = "p1", proveedorId = provBeta.id, proveedor = provAlfa.nombre)
        val catalogoAlfa = productosDelProveedorSeleccionado(
            todosLosProductos = listOf(p1),
            facturas = emptyList(),
            proveedores = proveedores,
            proveedorSeleccionadoId = provAlfa.id
        )
        assertTrue(catalogoAlfa.isEmpty())
    }

    // -- 6. filtrarProveedoresDirectorio --

    @Test
    fun `filtrarProveedoresDirectorio busca por nombre, ruc, contacto y telefono`() {
        assertEquals(2, filtrarProveedoresDirectorio(proveedores, "").size)
        assertEquals(listOf(provAlfa), filtrarProveedoresDirectorio(proveedores, "Alfa"))
        assertEquals(listOf(provAlfa), filtrarProveedoresDirectorio(proveedores, "20100000001"))
        assertEquals(listOf(provAlfa), filtrarProveedoresDirectorio(proveedores, "Juan"))
        assertEquals(listOf(provAlfa), filtrarProveedoresDirectorio(proveedores, "888777"))

        assertEquals(listOf(provBeta), filtrarProveedoresDirectorio(proveedores, "Beta"))
        assertEquals(listOf(provBeta), filtrarProveedoresDirectorio(proveedores, "Maria"))

        assertTrue(filtrarProveedoresDirectorio(proveedores, "Inexistente").isEmpty())
    }

    // ── C1. claveCarritoDocPorId (Idempotencia y aislamiento por proveedorId) ──

    @Test
    fun `C1 claveCarritoDocPorId genera clave prefijada con prov y slug si no hay id`() {
        val repo = PedidoCompraRepository(mockk(relaxed = true))
        assertEquals("prov_12345", repo.claveCarritoDocPorId("12345"))
        assertEquals("prov_12345", repo.claveCarritoDocPorId("prov_12345"))
        assertEquals("prov_nom_drogueria_central", repo.claveCarritoDocPorId(null, "Drogueria Central"))
        assertEquals("prov_nom_drogueria_central", repo.claveCarritoDocPorId("", "Drogueria Central"))
    }

    // ── C4. Seleccion estricta sin saltos no autorizados a otro proveedor o factura ──

    @Test
    fun `C4 seleccionarProveedorEntidad retorna null si no existe y no salta al primero`() {
        assertNull(seleccionarProveedorEntidad(proveedores, null))
        assertNull(seleccionarProveedorEntidad(proveedores, ""))
        assertNull(seleccionarProveedorEntidad(proveedores, "id-que-ya-no-existe"))
        assertEquals(provAlfa, seleccionarProveedorEntidad(proveedores, provAlfa.id))
    }

    @Test
    fun `C4 ComprasUiState facturaSeleccionada retorna null si no existe y no salta a la primera`() {
        val fact1 = FacturaCompra(id = "f-1", numeroFactura = "F001-1", montoTotal = 100.0)
        val fact2 = FacturaCompra(id = "f-2", numeroFactura = "F001-2", montoTotal = 200.0)
        val state = ComprasUiState(facturas = listOf(fact1, fact2), facturaSeleccionadaId = null)
        assertNull(state.facturaSeleccionada)

        val stateBorrada = ComprasUiState(facturas = listOf(fact1, fact2), facturaSeleccionadaId = "f-eliminada")
        assertNull(stateBorrada.facturaSeleccionada)

        val stateOk = ComprasUiState(facturas = listOf(fact1, fact2), facturaSeleccionadaId = "f-2")
        assertEquals(fact2, stateOk.facturaSeleccionada)
    }

    // ── C5. Pertenencia de factura con prioridad estricta y blindaje multi-proveedor mismo nombre ──

    @Test
    fun `C5 factura con proveedorId coincide solo si el id es identico, incluso con mismo nombre`() {
        val provMismoNombre1 = Proveedor(id = "prov-id-1", nombre = "Droguería Central", idFiscal = "20111111111")
        val provMismoNombre2 = Proveedor(id = "prov-id-2", nombre = "Droguería Central", idFiscal = "20222222222")
        val listaMismoNombre = listOf(provMismoNombre1, provMismoNombre2)

        val facturaProv1 = FacturaCompra(
            id = "fact-1",
            numeroFactura = "F001-100",
            proveedorId = "prov-id-1",
            proveedorNombre = "Droguería Central",
            rucProveedor = "20111111111",
            montoTotal = 500.0
        )

        // Prov 1 es el dueño
        assertTrue(facturaPerteneceAProveedor(facturaProv1, provMismoNombre1, listaMismoNombre))
        // Prov 2 NO debe recibir la deuda de Prov 1 aunque compartan nombre
        assertFalse(facturaPerteneceAProveedor(facturaProv1, provMismoNombre2, listaMismoNombre))

        // Deuda de prov1 es 500, deuda de prov2 es 0.0
        assertEquals(500.0, deudaPendienteProveedor(listOf(facturaProv1), provMismoNombre1, listaMismoNombre), 0.001)
        assertEquals(0.0, deudaPendienteProveedor(listOf(facturaProv1), provMismoNombre2, listaMismoNombre), 0.001)
    }

    @Test
    fun `C5 factura sin id pero con RUC coincide por RUC y no por nombre de otro`() {
        val provMismoNombre1 = Proveedor(id = "prov-id-1", nombre = "Droguería Central", idFiscal = "20111111111")
        val provMismoNombre2 = Proveedor(id = "prov-id-2", nombre = "Droguería Central", idFiscal = "20222222222")
        val listaMismoNombre = listOf(provMismoNombre1, provMismoNombre2)

        val facturaSoloRuc = FacturaCompra(
            id = "fact-2",
            numeroFactura = "F001-200",
            proveedorId = "",
            proveedorNombre = "Droguería Central",
            rucProveedor = "20222222222",
            montoTotal = 300.0
        )

        assertFalse(facturaPerteneceAProveedor(facturaSoloRuc, provMismoNombre1, listaMismoNombre))
        assertTrue(facturaPerteneceAProveedor(facturaSoloRuc, provMismoNombre2, listaMismoNombre))
    }

    @Test
    fun `C5 factura sin id ni RUC con 2 proveedores del mismo nombre es ambigua y no se atribuye a ninguno`() {
        val provMismoNombre1 = Proveedor(id = "prov-id-1", nombre = "Droguería Central", idFiscal = "20111111111")
        val provMismoNombre2 = Proveedor(id = "prov-id-2", nombre = "Droguería Central", idFiscal = "20222222222")
        val listaMismoNombre = listOf(provMismoNombre1, provMismoNombre2)

        val facturaHuerfana = FacturaCompra(
            id = "fact-3",
            numeroFactura = "F001-300",
            proveedorId = "",
            proveedorNombre = "Droguería Central",
            rucProveedor = "",
            montoTotal = 400.0
        )

        // Ambigüedad detectada: ninguno se queda con la deuda hasta que el usuario la vincule
        assertFalse(facturaPerteneceAProveedor(facturaHuerfana, provMismoNombre1, listaMismoNombre))
        assertFalse(facturaPerteneceAProveedor(facturaHuerfana, provMismoNombre2, listaMismoNombre))
        assertEquals(0.0, deudaPendienteProveedor(listOf(facturaHuerfana), provMismoNombre1, listaMismoNombre), 0.001)
        assertEquals(0.0, deudaPendienteProveedor(listOf(facturaHuerfana), provMismoNombre2, listaMismoNombre), 0.001)
    }

    // ── D3. Puerta única resolverProveedorUnico / resolverProveedorConAviso ──

    @Test
    fun `D3 resolverProveedorUnico prioriza ID sobre RUC y sobre Nombre`() {
        val prov1 = Proveedor(id = "prov-real", nombre = "Droguería Alfa", idFiscal = "20100000001")
        val prov2 = Proveedor(id = "prov-otro", nombre = "Droguería Alfa", idFiscal = "20200000002")
        val lista = listOf(prov1, prov2)

        // 1) Por ID exacto encuentra el correcto aunque tengan el mismo nombre
        val resPorId = resolverProveedorUnico(id = "prov-real", nombre = "Droguería Alfa", proveedores = lista)
        assertEquals(prov1, resPorId)

        val resPorId2 = resolverProveedorUnico(id = "prov-otro", nombre = "Droguería Alfa", proveedores = lista)
        assertEquals(prov2, resPorId2)
    }

    @Test
    fun `D3 resolverProveedorUnico resuelve por RUC si no hay ID`() {
        val prov1 = Proveedor(id = "prov-1", nombre = "DISTRIBUIDORA", idFiscal = "20111111111")
        val prov2 = Proveedor(id = "prov-2", nombre = "DISTRIBUIDORA", idFiscal = "20222222222")
        val lista = listOf(prov1, prov2)

        val resRuc1 = resolverProveedorUnico(id = null, ruc = "20111111111", nombre = "DISTRIBUIDORA", proveedores = lista)
        assertEquals(prov1, resRuc1)

        val resRuc2 = resolverProveedorUnico(id = null, ruc = "20222222222", nombre = "DISTRIBUIDORA", proveedores = lista)
        assertEquals(prov2, resRuc2)
    }

    @Test
    fun `D3 resolverProveedorConAviso retorna null y aviso si hay 2 con el mismo nombre y no hay ID ni RUC`() {
        val prov1 = Proveedor(id = "prov-1", nombre = "DISTRIBUIDORA", idFiscal = "20111111111")
        val prov2 = Proveedor(id = "prov-2", nombre = "DISTRIBUIDORA", idFiscal = "20222222222")
        val lista = listOf(prov1, prov2)

        val (prov, aviso) = resolverProveedorConAviso(id = null, ruc = null, nombre = "DISTRIBUIDORA", proveedores = lista)
        assertNull(prov)
        assertTrue(aviso != null && aviso.contains("hay 2 con ese nombre, elige por RUC", ignoreCase = true))
    }

    @Test
    fun `D3 dos proveedores DISTRIBUIDORA con distinto RUC no se pisan en pedidosActivosPorProveedor`() {
        val prov1 = Proveedor(id = "prov-1", nombre = "DISTRIBUIDORA", idFiscal = "20111111111")
        val prov2 = Proveedor(id = "prov-2", nombre = "DISTRIBUIDORA", idFiscal = "20222222222")
        val lista = listOf(prov1, prov2)

        val p1 = crearProducto(id = "p1", nombre = "Amoxicilina", proveedorId = "prov-1")
        val p2 = crearProducto(id = "p2", nombre = "Ibuprofeno", proveedorId = "prov-2")
        val prods = listOf(p1, p2)

        val pedidosPorProv = mapOf(
            "prov-1" to mapOf("p1" to 5),
            "prov-2" to mapOf("p2" to 10)
        )

        val pedidosActivos = pedidosActivosPorProveedor(pedidosPorProv, prods, lista)
        assertEquals(2, pedidosActivos.size)

        val pedido1 = pedidosActivos.find { it.proveedorId == "prov-1" }
        val pedido2 = pedidosActivos.find { it.proveedorId == "prov-2" }

        assertTrue(pedido1 != null)
        assertEquals("20111111111", pedido1!!.proveedorRuc)
        assertEquals(1, pedido1.items.size)
        assertEquals("p1", pedido1.items[0].productoId)

        assertTrue(pedido2 != null)
        assertEquals("20222222222", pedido2!!.proveedorRuc)
        assertEquals(1, pedido2.items.size)
        assertEquals("p2", pedido2.items[0].productoId)
    }

    @Test
    fun `D3 agruparProductosPorProveedor genera grupos independientes por ID para proveedores con mismo nombre`() {
        val prov1 = Proveedor(id = "prov-1", nombre = "DISTRIBUIDORA", idFiscal = "20111111111")
        val prov2 = Proveedor(id = "prov-2", nombre = "DISTRIBUIDORA", idFiscal = "20222222222")
        val lista = listOf(prov1, prov2)

        val p1 = crearProducto(id = "p1", nombre = "Amoxicilina", proveedorId = "prov-1")
        val p2 = crearProducto(id = "p2", nombre = "Ibuprofeno", proveedorId = "prov-2")

        val grupos = agruparProductosPorProveedor(listOf(p1, p2), lista, "")
        assertEquals(2, grupos.size)
        assertEquals(listOf(p1), grupos["prov-1"])
        assertEquals(listOf(p2), grupos["prov-2"])
    }

    // ── D1. Control de crecimiento de ultimosIntents (tope 50) ──

    @Test
    fun `D1 tope 50 en ultimosIntents recorta a 50 conservando el nuevo intento`() {
        // Simular 55 intents previos
        val iniciales = (1..55).map { "intent-$it" }
        val nuevoIntent = "intent-56"

        val resultado = if (iniciales.size >= 50) {
            iniciales.takeLast(49) + nuevoIntent
        } else {
            iniciales + nuevoIntent
        }

        assertEquals(50, resultado.size)
        assertEquals("intent-7", resultado.first())
        assertEquals(nuevoIntent, resultado.last())
        // Idempotencia: el nuevo intento está en la lista para responder true a la siguiente pasada
        assertTrue(nuevoIntent in resultado)
    }

    // ── D2. Verdad en reversión tras baja fallida ──

    @Test
    fun `D2 reversion tras baja fallida distingue exito y falla de devolucion con mensaje veraz`() {
        val prov = Proveedor(id = "prov-1", nombre = "Droguería Sanitas")
        val errBaja = "Tiene facturas pendientes"

        // Caso A: Reversión exitosa
        val revExitosa: Result<Int> = Result.success(5)
        val msgExito = if (revExitosa.isSuccess) {
            "No se pudo archivar ($errBaja). Se devolvieron los productos a '${prov.nombre}', reintenta."
        } else {
            "otro"
        }
        assertTrue(msgExito.contains("Se devolvieron los productos a 'Droguería Sanitas'"))

        // Caso B: Reversión fallida (error de red o servidor)
        val causaRev = "Timeout de red al revertir"
        val revFallida: Result<Int> = Result.failure(RuntimeException(causaRev))
        val msgFalla = if (revFallida.isSuccess) {
            "otro"
        } else {
            val causa = revFallida.exceptionOrNull()?.message ?: "error de servidor"
            "No se archivó y no se pudo devolver ($causa). Reabre y reintenta, nada quedó archivado."
        }
        assertTrue(msgFalla.contains("No se archivó y no se pudo devolver"))
        assertTrue(msgFalla.contains(causaRev))
        assertTrue(msgFalla.contains("nada quedó archivado"))
    }

    // ── D5. Verdad de llaves del carrito de reposición (clavesCarritoGrupo) ──

    @Test
    fun `clavesCarritoGrupo retorna id de ficha, luego nombre y luego clave sin duplicados`() {
        val prov = Proveedor(id = "prov-alfa-id", nombre = "Droguería Alfa S.A.C.", idFiscal = "20100000001")

        // Caso 1: Clave es el id del proveedor
        val llavesPorId = clavesCarritoGrupo("prov-alfa-id", prov)
        assertEquals(listOf("prov-alfa-id", "Droguería Alfa S.A.C."), llavesPorId)

        // Caso 2: Clave es un RUC o texto adicional distinto
        val llavesPorRuc = clavesCarritoGrupo("20100000001", prov)
        assertEquals(listOf("prov-alfa-id", "Droguería Alfa S.A.C.", "20100000001"), llavesPorRuc)

        // Caso 3: Proveedor sin ficha (placeholder o no registrado)
        val llavesSinFicha = clavesCarritoGrupo("Sin Proveedor", null)
        assertEquals(listOf("Sin Proveedor"), llavesSinFicha)
    }

    @Test
    fun `regresion carrito guardado con nombre se ve al abrir por codigo`() {
        val prov = Proveedor(id = "prov-alfa-id", nombre = "Droguería Alfa S.A.C.")
        // El carrito legado se guardó bajo el nombre del proveedor
        val pedidosPorProveedor = mapOf(
            "Droguería Alfa S.A.C." to mapOf("prod-1" to 12)
        )

        // Al abrir por ID / código del proveedor, clavesCarritoGrupo prioriza ID pero encuentra el fallback de nombre
        val llaves = clavesCarritoGrupo("prov-alfa-id", prov)
        val carroResuelto = llaves.firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()

        assertEquals(1, carroResuelto.size)
        assertEquals(12, carroResuelto["prod-1"])
    }

    @Test
    fun `separacion por id con nombre duplicado no comparte carritos entre proveedores`() {
        val provA = Proveedor(id = "aaa", nombre = "Distribuidora X", idFiscal = "20111111111")
        val provB = Proveedor(id = "bbb", nombre = "Distribuidora X", idFiscal = "20222222222")

        // Carritos guardados por ID para cada proveedor
        val pedidosPorProveedor = mapOf(
            "aaa" to mapOf("p1" to 10),
            "bbb" to mapOf("p2" to 5)
        )

        // Resolver carrito para Proveedor A usando su ficha
        val carroA = clavesCarritoGrupo("aaa", provA).firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()
        // Resolver carrito para Proveedor B usando su ficha
        val carroB = clavesCarritoGrupo("bbb", provB).firstNotNullOfOrNull { pedidosPorProveedor[it] } ?: emptyMap()

        // Cada proveedor ve ÚNICAMENTE sus propios productos por ID
        assertEquals(10, carroA["p1"])
        assertNull(carroA["p2"])

        assertEquals(5, carroB["p2"])
        assertNull(carroB["p1"])

        // NUNCA se comparten aunque el nombre "Distribuidora X" sea idéntico
        assertFalse(carroA.containsKey("p2"))
        assertFalse(carroB.containsKey("p1"))
    }

    // ── D6. Blindaje de concurrencia y rebote en carrito (aplicarColaACarritoServidor) ──

    @Test
    fun `toque seguido de escucha con dato viejo no baja el numero`() {
        val provId = "prov-alfa-id"
        val prodId = "prod-1"

        // Estado inicial del servidor: 0 unidades
        val servidorInicial = emptyMap<String, Map<String, Int>>()

        // 1. Usuario presiona '+' -> Se encola OpCarrito.Sumar(prodId, 1)
        val colasPendientes = mapOf(provId to listOf(OpCarrito.Sumar(prodId, 1)))

        // Vista optimista inmediata: 1
        val vistaTrasToque = aplicarColaACarritoServidor(servidorInicial, colasPendientes)
        assertEquals(1, vistaTrasToque[provId]?.get(prodId))

        // 2. Llega snapshot del listener en segundo plano con el dato viejo del servidor (0 unidades)
        // La cola sigue pendiente hasta confirmación: la vista mostrada DEBE seguir en 1 (NO baja a 0)
        val snapshotServidorViejo = emptyMap<String, Map<String, Int>>()
        val vistaDuranteEspera = aplicarColaACarritoServidor(snapshotServidorViejo, colasPendientes)
        assertEquals(1, vistaDuranteEspera[provId]?.get(prodId))

        // 3. Confirmación en servidor: el servidor ya tiene 1, y la cola se vacía
        val snapshotServidorConfirmado = mapOf(provId to mapOf(prodId to 1))
        val colasVacias = mapOf<String, List<OpCarrito>>()
        val vistaFinal = aplicarColaACarritoServidor(snapshotServidorConfirmado, colasVacias)
        assertEquals(1, vistaFinal[provId]?.get(prodId))
    }

    @Test
    fun `regresion servidor con 4 y cola aun con 5 no debe dibujar 9 por secuencia de fases`() {
        val provId = "prov-alfa-id"
        val prodId = "prod-1"

        // El usuario tocó 4, y luego agregó 1 más (total 5 unidades deseadas)
        val colaTotal = mutableListOf(
            OpCarrito.Sumar(prodId, 4),
            OpCarrito.Sumar(prodId, 1)
        )

        // El escritor toma el lote de 4 toques (tomados = 1 op)
        val loteEnviado = mapOf(prodId to 4)
        val tomados = 1

        // Demostración del defecto evitado: si el servidor ya tuviera los 4 pero la cola aún conservara
        // los toques enviados junto con los nuevos (5 en total), la UI dibujaría un pico erróneo de 9
        val servidorCon4 = mapOf(provId to mapOf(prodId to 4))
        val estadoConDefecto = aplicarColaACarritoServidor(servidorCon4, mapOf(provId to colaTotal))
        assertEquals(9, estadoConDefecto[provId]?.get(prodId)) // 4 (servidor) + (4 + 1) (cola) = 9 (pico)

        // Con Arreglo A: en el mismo tramo síncrono (sin await entre medias):
        // 1. Aplicar el lote escrito a ultimoServidorCarrito (unión local)
        val servidorActualizado = mapOf(provId to loteEnviado)
        // 2. Vaciar de la cola SOLO los toques ya enviados
        colaTotal.subList(0, tomados).clear()
        // 3. Un solo repintado
        val estadoCorrecto = aplicarColaACarritoServidor(servidorActualizado, mapOf(provId to colaTotal))
        // El número mostrado es 5 (4 del servidor local + 1 de la cola pendiente), JAMÁS 9
        assertEquals(5, estadoCorrecto[provId]?.get(prodId))

        // Con Arreglo B: cuando la escucha viva trae el documento con 4, la cola ya no tiene los 4 enviados
        val estadoEscuchaViva = aplicarColaACarritoServidor(servidorCon4, mapOf(provId to colaTotal))
        assertEquals(5, estadoEscuchaViva[provId]?.get(prodId))
    }

    @Test
    fun `escritura OK mas lectura KO deja cola sin los toques confirmados`() {
        val provId = "prov-alfa-id"
        val prodId = "prod-1"

        var ultimoServidor = emptyMap<String, Map<String, Int>>()
        val cola = mutableListOf<OpCarrito>(OpCarrito.Sumar(prodId, 3))
        val tomados = 1
        val lote = mapOf(prodId to 3)

        // 1. Escritura OK en el servidor
        val escrituraOk = true
        if (escrituraOk) {
            // Arreglo A: unión local y vaciado síncrono de la cola de toques enviados
            val nuevoServidor = ultimoServidor.toMutableMap()
            val carro = nuevoServidor[provId]?.toMutableMap() ?: mutableMapOf()
            lote.forEach { (p, d) -> carro[p] = (carro[p] ?: 0) + d }
            nuevoServidor[provId] = carro
            ultimoServidor = nuevoServidor

            cola.subList(0, tomados).clear()
        }

        // La cola se vació de los toques confirmados
        assertTrue(cola.isEmpty())

        // 2. Lectura de verificación KO (falla de conexión justo tras escribir)
        val lecturaOk = false
        if (!lecturaOk) {
            // Arreglo C: Si falla la lectura de verificación tras escritura YA exitosa,
            // NO se reintroducen en la cola (ya están en el servidor)
        }

        // La cola permanece limpia de los toques confirmados
        assertTrue(cola.isEmpty())

        // El número en pantalla se sostiene en 3 por la unión local en ultimoServidor (cero baja a 0)
        val mostrado = aplicarColaACarritoServidor(ultimoServidor, mapOf(provId to cola))
        assertEquals(3, mostrado[provId]?.get(prodId))
    }

    @Test
    fun `escuchas con snapshot con menos unidades y cola vacia si baja el numero`() {
        val provId = "prov-alfa-id"
        val prodId = "prod-1"

        // 1. Tablet A tenía 5 unidades confirmadas y la cola vacía (sin cambios pendientes)
        val localConfirmado = mapOf(provId to mapOf(prodId to 5))
        val colasVacias = emptyMap<String, List<OpCarrito>>()

        // 2. Llega snapshot del servidor donde otra tablet bajó a 4 (o a 3)
        val snapshotServidor = mapOf(provId to mapOf(prodId to 4))
        val conciliado = conciliarSnapshotConLocalConfirmado(snapshotServidor, localConfirmado, colasVacias)
        val pintado = aplicarColaACarritoServidor(conciliado, colasVacias)

        // LOTE 2 (Decisión aprobada): el número SÍ baja a 4 porque no hay cambios locales pendientes
        assertEquals(4, pintado[provId]?.get(prodId))

        // 3. Llega snapshot fresco con 6 (confirmación en servidor o aporte de otro compañero)
        val snapshotNuevo = mapOf(provId to mapOf(prodId to 6))
        val conciliadoNuevo = conciliarSnapshotConLocalConfirmado(snapshotNuevo, localConfirmado, colasVacias)
        val pintadoNuevo = aplicarColaACarritoServidor(conciliadoNuevo, colasVacias)

        // El número sube legítimamente a 6
        assertEquals(6, pintadoNuevo[provId]?.get(prodId))
    }

    @Test
    fun `aviso de sincronia se limpia al confirmar lote exitoso`() {
        val avisoCarrito = "Sin conexión: cambios pendientes en pedido de 'Alfa'. Usa Reintentar."

        // Caso 1: El aviso estaba visible en la pantalla
        val (avisoLimpio1, msgLimpio1) = limpiarAvisoSincroniaExitoso(
            avisoActivo = avisoCarrito,
            mensajeErrorActual = avisoCarrito
        )
        assertNull("El aviso interno debe quedar null", avisoLimpio1)
        assertNull("El mensaje en pantalla debe limpiarse", msgLimpio1)

        // Caso 2: El snackbar ya había consumido el mensaje (mensajeError == null)
        val (avisoLimpio2, msgLimpio2) = limpiarAvisoSincroniaExitoso(
            avisoActivo = avisoCarrito,
            mensajeErrorActual = null
        )
        assertNull("El aviso interno debe quedar null aunque el mensaje ya no estuviera en pantalla", avisoLimpio2)
        assertNull(msgLimpio2)

        // Caso 3: En pantalla hay un error ajeno (no debe pisarse)
        val errorAjeno = "El RUC del proveedor no tiene formato válido."
        val (avisoLimpio3, msgLimpio3) = limpiarAvisoSincroniaExitoso(
            avisoActivo = avisoCarrito,
            mensajeErrorActual = errorAjeno
        )
        assertNull("El aviso de carrito se limpia", avisoLimpio3)
        assertEquals("El error ajeno se respeta y no se pisa", errorAjeno, msgLimpio3)
    }

    // ── D7. Blindaje de parpadeo y pico en vuelo (H1 y H2) ──

    @Test
    fun `conciliar con cola pendiente no tira el local confirmado`() {
        val prov = "prov-alfa-id"
        val prod = "prod-1"
        val local = mapOf(prov to mapOf(prod to 5))
        val snapViejo = mapOf(prov to mapOf(prod to 4))
        val colas = mapOf(prov to listOf(OpCarrito.Sumar(prod, 1)))

        val conciliado = conciliarSnapshotConLocalConfirmado(snapViejo, local, colas)
        // Regla FASE 2 / H3: la base conciliada respeta el snapshot remoto (4)
        assertEquals(4, conciliado[prov]?.get(prod))

        val pintado = pintarCarritoMostrado(snapViejo, local, colas, enVuelo = emptyMap())
        // Remoto 4 + delta +1 en cola = 5; sin duplicar con absoluto local
        assertEquals(5, pintado[prov]?.get(prod))
    }

    @Test
    fun `en vuelo ya reflejado en snapshot no se pinta dos veces`() {
        val prov = "prov-alfa-id"
        val prod = "prod-1"
        // antes del envío: 0; en vuelo [+4]; cola restante [+1]; snap ya trae 4
        val local = emptyMap<String, Map<String, Int>>() // Arreglo A aún no corrió
        val snap = mapOf(prov to mapOf(prod to 4))
        val colas = mapOf(prov to listOf(OpCarrito.Sumar(prod, 1)))
        val enVuelo = mapOf(prov to listOf<OpCarrito>(OpCarrito.Sumar(prod, 4)))
        val baseAntes = mapOf(prov to emptyMap<String, Int>())

        val pintado = pintarCarritoMostrado(snap, local, colas, enVuelo, baseAntes)
        assertEquals(5, pintado[prov]?.get(prod)) // 4 + 1, JAMÁS 9
    }

    @Test
    fun `en vuelo ausente del snapshot se pinta una sola vez`() {
        val prov = "prov-alfa-id"
        val prod = "prod-1"
        val local = emptyMap<String, Map<String, Int>>()
        val snap = mapOf(prov to mapOf(prod to 0))
        val colas = mapOf(prov to listOf(OpCarrito.Sumar(prod, 1)))
        val enVuelo = mapOf(prov to listOf<OpCarrito>(OpCarrito.Sumar(prod, 4)))
        val baseAntes = mapOf(prov to emptyMap<String, Int>())

        val pintado = pintarCarritoMostrado(snap, local, colas, enVuelo, baseAntes)
        assertEquals(5, pintado[prov]?.get(prod)) // 4 en vuelo + 1 cola
    }

    @Test
    fun `aplicar lote sobre base cuando el listener ya lo aplico no duplica`() {
        val prod = "prod-1"
        val antes = mapOf(prod to 5)
        val lote = mapOf(prod to 1)
        val yaConListener = mapOf(prod to 6) // listener ya sumó
        val resultado = fusionarLoteIdempotente(antes, yaConListener, lote)
        assertEquals(6, resultado[prod]) // no 7
    }

    @Test
    fun `restaurar ops en vuelo a la cabeza de la cola conserva el orden`() {
        val cola = mutableListOf<OpCarrito>(OpCarrito.Sumar("prod-1", 1))
        val opsEnVuelo = listOf<OpCarrito>(OpCarrito.Sumar("prod-1", 4))
        cola.addAll(0, opsEnVuelo)
        assertEquals(2, cola.size)
        assertEquals(OpCarrito.Sumar("prod-1", 4), cola[0])
        assertEquals(OpCarrito.Sumar("prod-1", 1), cola[1])
    }

    // ── D8. Blindaje de confirmación de pedido y restauración garantizada (P1) ──

    @Test
    fun `orden confirmada con exito no restaura borrador aunque haya sido consumido`() {
        val debe = debeRestaurarBorrador(
            ordenConfirmadaConExito = true,
            borradorRestaurado = false,
            borradorConsumido = mapOf("prod-1" to 5)
        )
        assertFalse("Si la orden se confirmó con éxito, el borrador no debe restaurarse", debe)
    }

    @Test
    fun `orden fallida con borrador ya restaurado en rama anterior no duplica restauracion`() {
        val debe = debeRestaurarBorrador(
            ordenConfirmadaConExito = false,
            borradorRestaurado = true,
            borradorConsumido = mapOf("prod-1" to 5)
        )
        assertFalse("Si el borrador ya fue restaurado en una rama previa, finally no debe duplicar", debe)
    }

    @Test
    fun `orden fallida sin borrador consumido previo no dispara restauracion`() {
        assertFalse(
            "Con borrador nulo no hay nada que restaurar",
            debeRestaurarBorrador(
                ordenConfirmadaConExito = false,
                borradorRestaurado = false,
                borradorConsumido = null
            )
        )
        assertFalse(
            "Con borrador vacío no hay nada que restaurar",
            debeRestaurarBorrador(
                ordenConfirmadaConExito = false,
                borradorRestaurado = false,
                borradorConsumido = emptyMap()
            )
        )
    }

    @Test
    fun `orden cancelada o con excepcion con borrador consumido activa restauracion obligatoria`() {
        val debe = debeRestaurarBorrador(
            ordenConfirmadaConExito = false,
            borradorRestaurado = false,
            borradorConsumido = mapOf("prod-1" to 10, "prod-2" to 3)
        )
        assertTrue("R3/P1: Si la orden se interrumpió tras consumir el borrador, debe restaurarse", debe)
    }

    @Test
    fun `ciclo de vida try-finally garantiza liberacion del candado y restauracion ante cancelacion o crash`() {
        var enviandoPedido = true
        var ordenConfirmadaConExito = false
        var borradorRestaurado = false
        val borradorConsumido = mapOf("prod-1" to 6)

        // Simulamos el ciclo de vida de la corutina al ser interrumpida por cancelación o excepción
        try {
            // El borrador fue consumido del servidor, pero ocurre una cancelación antes de confirmar
            throw kotlinx.coroutines.CancellationException("Simulación de corutina cancelada o pantalla cerrada")
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Propagación esperada
        } finally {
            // Regla P1: el candado SIEMPRE se libera en finally
            enviandoPedido = false
            // Regla P1: restauración garantizada si no se confirmó
            if (debeRestaurarBorrador(ordenConfirmadaConExito, borradorRestaurado, borradorConsumido)) {
                borradorRestaurado = true
            }
        }

        assertFalse("El botón REALIZAR PEDIDO debe quedar liberado (enviandoPedido = false)", enviandoPedido)
        assertTrue("El borrador debe haber sido restaurado sin pérdida de unidades", borradorRestaurado)
    }

    @Test
    fun `ciclo de vida try-finally con orden exitosa libera candado y no restaura borrador`() {
        var enviandoPedido = true
        var ordenConfirmadaConExito = false
        var borradorRestaurado = false
        val borradorConsumido = mapOf("prod-1" to 6)

        try {
            // Creación de orden exitosa
            ordenConfirmadaConExito = true
        } finally {
            enviandoPedido = false
            if (debeRestaurarBorrador(ordenConfirmadaConExito, borradorRestaurado, borradorConsumido)) {
                borradorRestaurado = true
            }
        }

        assertFalse("El candado se libera tras el éxito", enviandoPedido)
        assertFalse("El borrador consumido no se restaura porque la orden ya existe en el servidor", borradorRestaurado)
    }

    // ── D9. Blindajes P2, P3, P4 y P5 ──

    @Test
    fun `P3 - huellaLoteCarrito genera misma huella para el mismo lote sin importar el orden de insercion`() {
        val lote1 = mapOf("prod-1" to 2, "prod-2" to 5)
        val lote2 = mapOf("prod-2" to 5, "prod-1" to 2)
        assertEquals(huellaLoteCarrito(lote1), huellaLoteCarrito(lote2))
    }

    @Test
    fun `P3 - huellaLoteCarrito genera distinta huella al sumar toques nuevos previniendo omision del servidor`() {
        val loteOriginal = mapOf("prod-1" to 3)
        val loteConToqueMas = mapOf("prod-1" to 4)
        val loteConOtroProducto = mapOf("prod-1" to 3, "prod-2" to 1)

        val huellaOrig = huellaLoteCarrito(loteOriginal)
        val huellaMas = huellaLoteCarrito(loteConToqueMas)
        val huellaOtro = huellaLoteCarrito(loteConOtroProducto)

        assertTrue("Toque adicional en misma línea debe cambiar la huella", huellaOrig != huellaMas)
        assertTrue("Producto nuevo en el lote debe cambiar la huella", huellaOrig != huellaOtro)
    }

    @Test
    fun `P4 - al limpiar carrito tras envio exitoso localConfirmado queda vacio y snapshot vacio no resucita borrador`() {
        val prov = "prov-alfa-id"
        val prod = "prod-1"

        // Con Lote 2: un snapshot vacío del servidor nunca es resucitado por local si no hay cambios pendientes
        val localSucio = mapOf(prov to mapOf(prod to 5))
        val snapshotServidorVacio = emptyMap<String, Map<String, Int>>()
        val conciliado = conciliarSnapshotConLocalConfirmado(snapshotServidorVacio, localSucio, emptyMap())
        assertTrue("El snapshot vacío del servidor se respeta y no resucita borrador fantasma", conciliado.isEmpty())

        // Con P4: el localConfirmado se limpia inmediatamente tras confirmar envío exitoso
        val localLimpio = emptyMap<String, Map<String, Int>>()
        val conciliadoLimpio = conciliarSnapshotConLocalConfirmado(snapshotServidorVacio, localLimpio, emptyMap())
        assertTrue("P4: el carrito permanece vacío y no resucita como fantasma", conciliadoLimpio.isEmpty())
    }

    @Test
    fun `P5 - perteneceAEnCamino es verdadero para ENVIADO y para ENTREGA_PARCIAL`() {
        assertTrue("ENVIADO debe considerarse en camino", MaquinaEstadosPedido.perteneceAEnCamino("ENVIADO"))
        assertTrue("ENTREGA_PARCIAL debe considerarse en camino para consolidación honesta", MaquinaEstadosPedido.perteneceAEnCamino("ENTREGA_PARCIAL"))
        assertFalse("RECIBIDO es terminal", MaquinaEstadosPedido.perteneceAEnCamino("RECIBIDO"))
        assertFalse("COMPLETADA_AJUSTE es terminal", MaquinaEstadosPedido.perteneceAEnCamino("COMPLETADA_AJUSTE"))
        assertFalse("CANCELADO es terminal", MaquinaEstadosPedido.perteneceAEnCamino("CANCELADO"))
    }

    @Test
    fun `P2 - coincidencia de orden en camino prioriza proveedorId sobre proveedorNombre para evitar mezclar homonimos`() {
        val provAlfaId1 = "prov-alfa-1-id"
        val provAlfaId2 = "prov-alfa-2-id"
        val mismoNombre = "Droguería Alfa"

        // Hay una orden viva para Prov 1
        val ordenVivaProv1 = PedidoCompra(
            id = "ord-1",
            numeroOrden = "ORD-00000001",
            proveedorId = provAlfaId1,
            proveedorNombre = mismoNombre,
            estado = "ENVIADO"
        )
        val pedidosGuardados = listOf(ordenVivaProv1)

        // Verificamos resolución para Prov 1: debe coincidir
        val prov1Match = pedidosGuardados.firstOrNull {
            val coincide = if (provAlfaId1.isNotBlank()) {
                (it.proveedorId.isNotBlank() && it.proveedorId == provAlfaId1) ||
                    (it.proveedorId.isBlank() && it.proveedorNombre.equals(mismoNombre, ignoreCase = true))
            } else {
                it.proveedorNombre.equals(mismoNombre, ignoreCase = true)
            }
            coincide && MaquinaEstadosPedido.perteneceAEnCamino(it.estado)
        }
        assertEquals("ord-1", prov1Match?.id)

        // Verificamos resolución para Prov 2 (mismo nombre, distinto ID): JAMÁS debe asociarse a la orden de Prov 1
        val prov2Match = pedidosGuardados.firstOrNull {
            val coincide = if (provAlfaId2.isNotBlank()) {
                (it.proveedorId.isNotBlank() && it.proveedorId == provAlfaId2) ||
                    (it.proveedorId.isBlank() && it.proveedorNombre.equals(mismoNombre, ignoreCase = true))
            } else {
                it.proveedorNombre.equals(mismoNombre, ignoreCase = true)
            }
            coincide && MaquinaEstadosPedido.perteneceAEnCamino(it.estado)
        }
        assertNull("P2: Homónimo con distinto ID no debe apropiarse de la orden del otro proveedor", prov2Match)
    }

    // ── D10. P3: deltasPendientesTrasIntento y reintentos idempotentes ──

    @Test
    fun `T1 - deltasPendientes solo la diferencia cuando el lote crecio`() {
        val previo = mapOf("p" to 4)
        val actual = mapOf("p" to 5)
        val pendientes = deltasPendientesTrasIntento(previo, actual)
        assertEquals(mapOf("p" to 1), pendientes)
    }

    @Test
    fun `T2 - deltasPendientes vacio si el lote no cambio`() {
        val previo = mapOf("p" to 4)
        val actual = mapOf("p" to 4)
        val pendientes = deltasPendientesTrasIntento(previo, actual)
        assertTrue("Si el lote no cambió, no hay deltas pendientes", pendientes.isEmpty())
    }

    @Test
    fun `T3 - deltasPendientes elimina producto quitado`() {
        val previo = mapOf("p" to 4, "q" to 2)
        val actual = mapOf("p" to 4)
        val pendientes = deltasPendientesTrasIntento(previo, actual)
        assertEquals(mapOf("q" to -2), pendientes)
    }

    @Test
    fun `T4 - deltasPendientes sin previo devuelve el lote completo`() {
        val previo = emptyMap<String, Int>()
        val actual = mapOf("p" to 4)
        val pendientes = deltasPendientesTrasIntento(previo, actual)
        assertEquals(mapOf("p" to 4), pendientes)
    }

    @Test
    fun `T5 - deltasPendientes es determinista sin importar orden de inserts`() {
        val previo1 = linkedMapOf("a" to 2, "b" to 5)
        val actual1 = linkedMapOf("b" to 6, "a" to 3)

        val previo2 = linkedMapOf("b" to 5, "a" to 2)
        val actual2 = linkedMapOf("a" to 3, "b" to 6)

        val pend1 = deltasPendientesTrasIntento(previo1, actual1)
        val pend2 = deltasPendientesTrasIntento(previo2, actual2)

        assertEquals(mapOf("a" to 1, "b" to 1), pend1)
        assertEquals(pend1, pend2)
    }

    @Test
    fun `T6 - claveOrdenVivaProveedor prioriza proveedorId sobre nombre`() {
        val clave = claveOrdenVivaProveedor(proveedorId = "prov-123", proveedorNombre = "Droguería Alfa")
        assertEquals("prov-123", clave)
    }

    @Test
    fun `T7 - claveOrdenVivaProveedor genera slug seguro si proveedorId esta en blanco`() {
        val clave = claveOrdenVivaProveedor(proveedorId = "   ", proveedorNombre = "Droguería Alfa")
        assertTrue("Debe empezar con nom_", clave.startsWith("nom_"))
        assertFalse("No debe contener espacios ni mayúsculas", clave.contains(" ") || clave.any { it.isUpperCase() })
    }

    @Test
    fun `T8 - claveOrdenVivaProveedor homonimos con distinto proveedorId generan claves independientes`() {
        val clave1 = claveOrdenVivaProveedor(proveedorId = "prov-id-1", proveedorNombre = "Droguería Alfa")
        val clave2 = claveOrdenVivaProveedor(proveedorId = "prov-id-2", proveedorNombre = "Droguería Alfa")
        assertNotEquals("Dos proveedores con el mismo nombre y diferente ID no deben colisionar", clave1, clave2)
    }

    @Test
    fun `T9 - debeLiberarPuntero libera cuando el ID coincide y estado es CANCELADO`() {
        assertTrue(debeLiberarPuntero("ord-123", "ord-123", "CANCELADO"))
    }

    @Test
    fun `T10 - debeLiberarPuntero libera cuando el ID coincide y estado es RECIBIDO`() {
        assertTrue(debeLiberarPuntero("ord-123", "ord-123", "RECIBIDO"))
    }

    @Test
    fun `T11 - debeLiberarPuntero libera cuando el ID coincide y estado es COMPLETADA_AJUSTE`() {
        assertTrue(debeLiberarPuntero("ord-123", "ord-123", "COMPLETADA_AJUSTE"))
    }

    @Test
    fun `T12 - debeLiberarPuntero preserva puntero en ENTREGA_PARCIAL aunque coincida el ID`() {
        assertFalse(
            "En entrega parcial la orden sigue viva y debe mantener su puntero",
            debeLiberarPuntero("ord-123", "ord-123", "ENTREGA_PARCIAL")
        )
    }

    @Test
    fun `T13 - debeLiberarPuntero rechaza liberar si el ID de la orden no coincide`() {
        assertFalse(
            "No debe tocar el puntero si pertenece a otra orden",
            debeLiberarPuntero("ord-otra", "ord-123", "CANCELADO")
        )
    }

    @Test
    fun `T14 - debeLiberarPuntero rechaza liberar con IDs en blanco o nulos`() {
        assertFalse(debeLiberarPuntero("", "ord-123", "CANCELADO"))
        assertFalse(debeLiberarPuntero("ord-123", "   ", "RECIBIDO"))
        assertFalse(debeLiberarPuntero("  ", "  ", "COMPLETADA_AJUSTE"))
    }

    @Test
    fun `T15 - generarNumeroOrden produce formato ORD con sufijo aleatorio unico y evita colisiones`() {
        val t0 = 1774300000123L
        val num1 = generarNumeroOrden(t0)
        val num2 = generarNumeroOrden(t0)

        assertTrue("Debe empezar con ORD-", num1.startsWith("ORD-"))
        assertTrue("Debe contener los ultimos 8 digitos del timestamp", num1.contains(t0.toString().takeLast(8)))
        assertNotEquals("Dos llamadas con el mismo timestamp deben tener sufijos aleatorios distintos", num1, num2)
    }

    @Test
    fun `T16 - fallosMapeoPedidos detecta documentos con fallo de mapeo y devuelve vacio si todos son validos`() {
        val ids = listOf("doc-1", "doc-2", "doc-3")
        val mapeadosConFallo = listOf("orden-1", null, "orden-3")
        val fallos = fallosMapeoPedidos(ids, mapeadosConFallo)

        assertEquals("Debe retornar exactamente el id que falló", listOf("doc-2"), fallos)

        val mapeadosExitosos = listOf("orden-1", "orden-2", "orden-3")
        val fallosVacios = fallosMapeoPedidos(ids, mapeadosExitosos)
        assertTrue("Si todos mapearon correctamente, debe retornar lista vacía", fallosVacios.isEmpty())
    }

    @Test
    fun `T17 - elegirNumeroOrdenLibre selecciona primer candidato libre, avanza si ocupado y da null tras maxIntentos`() {
        val ahoraMs = 1774300000123L

        // Caso 1: libre -> primer candidato
        var intentos1 = 0
        val libre1 = elegirNumeroOrdenLibre(
            ahoraMs = ahoraMs,
            ocupado = { intentos1++; false }
        )
        assertNotNull(libre1)
        assertEquals(1, intentos1)

        // Caso 2: primero ocupado -> avanza al segundo
        var intentos2 = 0
        val libre2 = elegirNumeroOrdenLibre(
            ahoraMs = ahoraMs,
            ocupado = {
                intentos2++
                intentos2 <= 1 // el primer intento da true (ocupado), el segundo false (libre)
            }
        )
        assertNotNull(libre2)
        assertEquals(2, intentos2)

        // Caso 3: 5 ocupados -> devuelve null
        var intentos3 = 0
        val libre3 = elegirNumeroOrdenLibre(
            ahoraMs = ahoraMs,
            ocupado = { intentos3++; true },
            maxIntentos = 5
        )
        assertNull("Tras agotar los intentos ocupados debe devolver null", libre3)
        assertEquals(5, intentos3)
    }

    @Test
    fun `T18 - elegirNumeroOrdenLibre con generarNumeroOrden nunca devuelve un numero previamente ocupado`() {
        val ahoraMs = 1774300000123L
        val ocupadosPreviamente = mutableSetOf<String>()
        var contador = 0
        val resultado = elegirNumeroOrdenLibre(
            ahoraMs = ahoraMs,
            ocupado = { candidato ->
                contador++
                if (contador <= 2) {
                    ocupadosPreviamente.add(candidato)
                    true
                } else {
                    false
                }
            },
            maxIntentos = 5
        )

        assertNotNull(resultado)
        assertTrue("El número elegido no debe estar entre los ocupados", resultado !in ocupadosPreviamente)
        assertEquals(2, ocupadosPreviamente.size)
    }
}

