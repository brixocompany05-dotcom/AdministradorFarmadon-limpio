package com.app.administradorfarmadon.compras.recepcion.logica

import com.app.administradorfarmadon.compras.datos.PedidoCompra
import com.app.administradorfarmadon.compras.datos.RecepcionEntrega
import com.app.administradorfarmadon.compras.logica.ItemPedidoCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RecepcionMercaderiaEstadoTest {

    @Test
    fun `una segunda recepcion muestra lo recibido antes y continua la misma factura`() {
        val pedido = PedidoCompra(
            id = "pedido-1",
            proveedorId = "proveedor-1",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "producto-1",
                    productoNombre = "Producto real",
                    cantidad = 10,
                    cantidadRecibida = 6
                )
            ),
            recepciones = listOf(
                RecepcionEntrega(
                    numeroFactura = "F-100",
                    montoFactura = 1000.0,
                    condicionPago = "Crédito",
                    fechaVencimientoPago = "28/09/2026"
                )
            )
        )
        val factura = FacturaCompra(
            id = "proveedor-1__F-100",
            numeroFactura = "F-100",
            proveedorId = "proveedor-1",
            montoTotal = 1000.0,
            condicionPago = "Crédito",
            fechaVencimientoPago = "28/09/2026"
        )

        val estado = RecepcionMercaderiaEstado(
            pedido = pedido,
            facturaExistente = factura
        )

        assertEquals("F-100", estado.numeroFactura)
        // El manual nace vacío (el total viejo no envenena el acta nueva);
        // el papel que continúa se muestra aparte como fijo.
        assertEquals("", estado.montoFacturaManual)
        assertEquals(1000.0, estado.montoPapelFijo ?: 0.0, 0.001)
        assertEquals(6, estado.unidadesRecibidasAntes)
        // Simular digitado manual de la entrega física (no hay autollenado)
        estado.items[0].cantidadRecibir = "4"
        assertEquals(4, estado.unidadesEstaEntrega)
        assertEquals(0, estado.unidadesPendientesDespues)
        assertTrue(estado.facturaContinua)
    }

    @Test
    fun `fecha de emision del papel se inicializa desde la factura existente y se actualiza`() {
        val factura = FacturaCompra(
            id = "proveedor-1__F-100",
            numeroFactura = "F-100",
            fechaEmision = "15/08/2026"
        )
        val estado = RecepcionMercaderiaEstado(
            pedido = PedidoCompra(id = "pedido-1"),
            facturaExistente = factura
        )

        assertEquals("15/08/2026", estado.fechaEmisionPapel)
        estado.onFechaEmisionPapelChanged("20/08/2026")
        assertEquals("20/08/2026", estado.fechaEmisionPapel)
    }

    @Test
    fun `bonificacion con factor 1 prorratea costo unitario base correctamente sin inflar`() {
        val pedido = PedidoCompra(
            id = "pedido-1",
            proveedorId = "prov-1",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-1",
                    productoNombre = "Paracetamol 500mg",
                    cantidad = 10,
                    precioCompra = 50.0
                )
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "10"
        estado.items[0].bonificacionGratis = "2"
        estado.items[0].loteNumero = "LOTE123"
        estado.items[0].vencimiento = "12/2028"
        // Primera compra: el costo real se captura de la factura (ya no se deduce).
        estado.items[0].costoUnitario = "50.00"

        val itemsAsentar = estado.construirItemsAAsentar()
        org.junit.Assert.assertNotNull(itemsAsentar)
        val item = itemsAsentar!!.first()
        assertEquals(10, item.cantidadComprada)
        assertEquals(2, item.bonificacionGratis)
        assertEquals(12.0, item.cantidadTotal, 0.001)
        assertEquals(500.0, item.costoTotalReal, 0.001)
        // 500 / 12 = 41.666...
        assertEquals(41.6666, item.costoUnitarioReal, 0.001)
    }

    @Test
    fun `factor mayor la recepcion NO multiplica el estante 2 cajas entran como 2`() {
        // Producto con caja de 100. El lote se cuenta en CAJAS (ver UnidadVentaHelper).
        // Recibir 2 cajas debe meter 2 al estante, no 200.
        val productoCaja = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct(
            id = "prod-caja",
            name = "Panadol Caja",
            presentation = "Caja de 100",
            code = "775",
            category = "Analgésicos",
            stock = 10,
            minStock = 1,
            expiryDate = "2027-12-31",
            status = "Disponible",
            purchasePrice = 25.0,
            empaque = "Caja de 100",
            presentaciones = listOf(
                com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen(
                    id = "p1",
                    nombre = "Caja de 100",
                    precio = 25.0,
                    unidades = 100
                )
            )
        )
        val pedido = PedidoCompra(
            id = "pedido-factor",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-caja",
                    productoNombre = "Panadol Caja",
                    presentacion = "Caja de 100",
                    cantidad = 5,
                    precioCompra = 25.0
                )
            )
        )
        val estado = RecepcionMercaderiaEstado(
            pedido = pedido,
            catalogoProductos = listOf(productoCaja)
        )
        estado.items[0].cantidadRecibir = "2"
        estado.items[0].loteNumero = "LOTE-CAJA"
        estado.items[0].vencimiento = "12/2028"
        estado.items[0].costoUnitario = "25.00"

        val fila = estado.items[0]
        assertEquals("El factor del inventario es el de la caja (100)", 100.0, fila.factorContenido, 0.001)

        val items = estado.construirItemsAAsentar()
        org.junit.Assert.assertNotNull(items)
        val item = items!!.first()
        assertEquals("El estante recibe unidades FÍSICAS (2 cajas), no contenido", 2.0, item.cantidadTotal, 0.001)
        assertEquals("Costo por caja en el lote", 25.0, item.costoUnitarioReal, 0.001)
        assertEquals(50.0, item.costoTotalReal, 0.001)
    }

    private fun crearProducto(
        id: String = "prod-1",
        nombre: String = "Paracetamol 500mg",
        proveedorId: String = "",
        proveedor: String = "",
        precioCompra: Double = 10.0
    ) = com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct(
        id = id,
        name = nombre,
        presentation = "Caja x 100",
        code = "7750001",
        category = "Analgésicos",
        stock = 50,
        minStock = 10,
        expiryDate = "2026-12-31",
        status = "Disponible",
        purchasePrice = precioCompra,
        proveedorId = proveedorId,
        proveedor = proveedor
    )

    @Test
    fun `adicional con cantidad mayor a cero no entra en itemsConSobrante ni bloquea por sobrante`() {
        val pedido = PedidoCompra(
            id = "pedido-1",
            proveedorId = "prov-1",
            items = emptyList() // Sin ítems pedidos inicialmente
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)

        val prodAdicional = crearProducto(
            id = "prod-extra-1",
            nombre = "Alcohol 70%",
            precioCompra = 10.0
        )
        estado.agregarProductoAdicional(prodAdicional)

        val filaAdicional = estado.items.first { it.productoId == "prod-extra-1" }
        filaAdicional.cantidadRecibir = "5"
        filaAdicional.loteNumero = "LOTE-ALC"
        filaAdicional.vencimiento = "12/2028"

        // cantidadPendiente es 0 para un adicional, pero no debe considerarse sobrante
        assertEquals(0, filaAdicional.cantidadPendiente)
        assertTrue("itemsConSobrante debe estar vacío para adicionales", estado.itemsConSobrante.isEmpty())
        assertEquals(0, estado.productosConSobrante)
    }

    @Test
    fun `filtro de adicional rechaza producto con proveedorId distinto aunque nombre coincida`() {
        val catalogo = listOf(
            crearProducto(
                id = "p-1",
                nombre = "Amoxicilina",
                proveedorId = "prov-B",
                proveedor = "Droguería Alfa" // Mismo nombre pero distinto ID
            ),
            crearProducto(
                id = "p-2",
                nombre = "Ibuprofeno",
                proveedorId = "prov-A",
                proveedor = "Droguería Alfa"
            ),
            crearProducto(
                id = "p-3",
                nombre = "Gasas",
                proveedorId = "",
                proveedor = "Sin Proveedor"
            )
        )

        val proveedorIdRecepcion = "prov-A"
        val proveedorNombreRecepcion = "Droguería Alfa"

        val permitidos = catalogo.filter { p ->
            if (proveedorIdRecepcion.isNotBlank() && p.proveedorId.isNotBlank() && p.proveedorId != proveedorIdRecepcion) {
                return@filter false
            }
            val coincideId = proveedorIdRecepcion.isNotBlank() && p.proveedorId.isNotBlank() && p.proveedorId == proveedorIdRecepcion
            val idsCompatibles = p.proveedorId.isBlank() || proveedorIdRecepcion.isBlank() || p.proveedorId == proveedorIdRecepcion
            val coincideNombre = idsCompatibles && proveedorNombreRecepcion.isNotBlank() && p.proveedor.isNotBlank() && p.proveedor.equals(proveedorNombreRecepcion, ignoreCase = true)
            val sinProveedor = p.proveedorId.isBlank() && (p.proveedor.isBlank() || p.proveedor.equals("Sin Proveedor", ignoreCase = true))
            coincideId || coincideNombre || sinProveedor
        }

        assertEquals(2, permitidos.size)
        assertTrue("p-2 (mismo ID prov-A) debe estar permitido", permitidos.any { it.id == "p-2" })
        assertTrue("p-3 (sin proveedor) debe estar permitido", permitidos.any { it.id == "p-3" })
        org.junit.Assert.assertFalse("p-1 (prov-B) NO debe permitirse aunque coincida el nombre Droguería Alfa", permitidos.any { it.id == "p-1" })
    }

    @Test
    fun `hayDatosSinGuardar detecta modificacion de costo unitario`() {
        val pedido = PedidoCompra(
            id = "pedido-1",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "producto-1",
                    productoNombre = "Paracetamol",
                    cantidad = 10,
                    precioCompra = 2.50
                )
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        org.junit.Assert.assertFalse("Inicialmente sin cambios no debe haber datos sin guardar", estado.hayDatosSinGuardar)

        // Modificar solo el costo unitario de 2.50 a 3.00
        estado.items[0].costoUnitario = "3.00"
        estado.items[0].costoModificado = true
        assertTrue("Modificar solo el costo unitario debe activar hayDatosSinGuardar", estado.hayDatosSinGuardar)
    }

    @Test
    fun `hayDatosSinGuardar detecta condicion de pago y saldo a favor`() {
        val pedido = PedidoCompra(
            id = "pedido-2",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 5, precioCompra = 10.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(
            pedido = pedido,
            saldoAFavorDisponible = 100.0
        )

        // Cambiar condición de pago a Crédito
        estado.onCondicionPagoChanged("Crédito")
        assertTrue("Cambiar condición de pago debe activar hayDatosSinGuardar", estado.hayDatosSinGuardar)

        // Restaurar a Contado y activar saldo a favor con items digitados
        estado.onCondicionPagoChanged("Contado")
        estado.items[0].cantidadRecibir = "2"
        estado.onUsarSaldoAFavorChanged(true)
        assertTrue("Aplicar saldo a favor debe activar hayDatosSinGuardar", estado.hayDatosSinGuardar)
    }

    @Test
    fun `pedido sin proveedor mantiene condicion al contado y no permite credito`() {
        val pedido = PedidoCompra(
            id = "pedido-sin-prov",
            proveedorId = "",
            proveedorNombre = "Sin Proveedor",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 5, precioCompra = 10.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)

        assertTrue(estado.esPedidoSinProveedor)
        assertEquals("Contado", estado.condicionPago)

        estado.onCondicionPagoChanged("Crédito")
        assertEquals("Contado", estado.condicionPago)
    }

    // ── C5 (raíz): el regalo NO cierra el saldo del pedido ──

    @Test
    fun `C5 el regalo no cierra el saldo del pedido solo lo comprado`() {
        val pedido = PedidoCompra(
            id = "pedido-c5",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-1",
                    productoNombre = "Paracetamol",
                    cantidad = 10,
                    cantidadRecibida = 0
                )
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        // Llegan 8 compradas + 2 de regalo
        estado.items[0].cantidadRecibir = "8"
        estado.items[0].bonificacionGratis = "2"

        // Lo físico de hoy son 10 (entran al stock)
        assertEquals(10, estado.unidadesEstaEntrega)
        // Pero lo que cierra el pedido es SOLO las 8 compradas
        assertEquals(8, estado.unidadesRecibidasDespues)
        // Siguen faltando 2 compradas: el regalo no las paga
        assertEquals(2, estado.unidadesPendientesDespues)
    }

    @Test
    fun `C5 recibir lo comprado completo cierra el pedido aunque haya regalo`() {
        val pedido = PedidoCompra(
            id = "pedido-c5b",
            items = listOf(
                ItemPedidoCompra(productoId = "prod-1", cantidad = 8, cantidadRecibida = 0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "8"
        estado.items[0].bonificacionGratis = "2"

        assertEquals(0, estado.unidadesPendientesDespues)
    }

    // ── C4 (raíz): el descuadre papel vs filas se detecta con la cifra real ──

    @Test
    fun `C4 sin monto manual no hay descuadre`() {
        val pedido = PedidoCompra(
            id = "pedido-c4",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 10, precioCompra = 5.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "10"
        estado.items[0].costoUnitario = "5.00"
        assertEquals(50.0, estado.totalFacturaFinal, 0.001)
        org.junit.Assert.assertFalse(estado.hayDescuadrePapel)
        assertEquals("", estado.notasActaDescuadre("S/"))
    }

    @Test
    fun `C4 exceso recibido contra el papel detecta anomalia y deja constancia`() {
        val pedido = PedidoCompra(
            id = "pedido-c4b",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 10, precioCompra = 5.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "10"
        estado.items[0].costoUnitario = "5.00"
        estado.onFacturaChanged("F001-1")
        // Las filas suman 50; el papel dice 40: llegó más de lo facturado.
        estado.onMontoFacturaChanged("40")

        // La deuda sigue el PAPEL (decisión del dueño), no la suma de filas.
        assertEquals(40.0, estado.totalFacturaFinal, 0.001)
        assertTrue(estado.hayDescuadrePapel)
        // El descuadre es |papel − recibido| = |40 − 50| = 10.
        assertEquals(10.0, kotlin.math.abs(estado.verdadFactura.diferencia), 0.001)
        val notas = estado.notasActaDescuadre("S/")
        assertTrue("La constancia debe nombrar el papel", notas.contains("papel"))
        assertTrue("La constancia debe nombrar lo recibido", notas.contains("recibido"))
        assertTrue("La constancia debe decir que sobra", notas.contains("Sobran"))
        assertTrue("La constancia debe decir que el usuario confirmó", notas.contains("confirmó"))
    }

    @Test
    fun `C4 faltante contra el papel se informa pero no es anomalia`() {
        val pedido = PedidoCompra(
            id = "pedido-c4-faltante",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 10, precioCompra = 5.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "10"
        estado.items[0].costoUnitario = "5.00"
        // Las filas suman 50; el papel dice 100: falta mercadería, no es exceso.
        estado.onMontoFacturaChanged("100")

        assertEquals(100.0, estado.totalFacturaFinal, 0.001)
        org.junit.Assert.assertFalse(estado.hayDescuadrePapel)
        assertEquals("", estado.notasActaDescuadre("S/"))
    }

    @Test
    fun `C4 monto del papel igual a las filas no hay descuadre`() {
        val pedido = PedidoCompra(
            id = "pedido-c4c",
            items = listOf(
                ItemPedidoCompra(productoId = "p-1", cantidad = 10, precioCompra = 5.0)
            )
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "10"
        estado.onMontoFacturaChanged("50.00")

        org.junit.Assert.assertFalse(estado.hayDescuadrePapel)
        assertEquals("", estado.notasActaDescuadre("S/"))
    }
}
