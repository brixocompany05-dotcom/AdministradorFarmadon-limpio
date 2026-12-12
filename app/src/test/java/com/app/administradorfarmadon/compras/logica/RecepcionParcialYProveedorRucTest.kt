package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.modelo.PedidoCompra
import com.app.administradorfarmadon.compras.modelo.RecepcionEntrega
import com.app.administradorfarmadon.compras.recepcion.logica.RecepcionMercaderiaEstado
import com.app.administradorfarmadon.compras.ui.componentes.cuentas.mapearItemFacturaUi
import com.app.administradorfarmadon.compras.ui.componentes.proveedores.mapearItemProveedorUi
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecepcionParcialYProveedorRucTest {

    @Test
    fun `segunda entrega sugiere lotes previos de la orden y precarga precio real`() {
        val pedido = PedidoCompra(
            id = "ped-parcial-1",
            proveedorId = "prov-1",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-1",
                    productoNombre = "Ibuprofeno 400mg",
                    presentacion = "Caja",
                    cantidad = 3,
                    cantidadRecibida = 2,
                    precioCompra = 0.0,
                    totalCostoRecibido = 24.0
                )
            ),
            recepciones = listOf(
                RecepcionEntrega(
                    id = "rec-1",
                    numeroFactura = "F001-0010",
                    items = listOf(
                        ItemRecepcionEntrega(
                            productoId = "prod-1",
                            productoNombre = "Ibuprofeno 400mg",
                            presentacion = "Caja",
                            loteNumero = "L-PREV-01",
                            vencimiento = "08/2028",
                            cantidadComprada = 2,
                            cantidadTotal = 2.0,
                            costoUnitarioReal = 12.0,
                            costoTotalReal = 24.0
                        )
                    )
                )
            )
        )

        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        val fila = estado.items.single()

        assertEquals(1, fila.lotesPreviosOrden.size)
        assertEquals("L-PREV-01", fila.lotesPreviosOrden.first().loteNumero)
        assertEquals("08/2028", fila.lotesPreviosOrden.first().vencimiento)
        assertEquals(2, fila.lotesPreviosOrden.first().cantidadPrevia)
        assertEquals("12.00", fila.costoUnitario)
        assertEquals("entrega previa", fila.costoRecordadoFecha)
    }

    @Test
    fun `historial separa filas cuando entregas parciales llegan con lotes distintos`() {
        val pedido = PedidoCompra(
            id = "ped-lotes-distintos",
            estado = "RECIBIDO",
            items = listOf(
                ItemPedidoCompra(
                    productoId = "prod-1",
                    productoNombre = "Amoxicilina 500mg",
                    presentacion = "Caja",
                    cantidad = 3,
                    cantidadRecibida = 3,
                    precioCompra = 10.0,
                    totalCostoRecibido = 32.0
                )
            ),
            recepciones = listOf(
                RecepcionEntrega(
                    id = "r1",
                    items = listOf(
                        ItemRecepcionEntrega(
                            productoId = "prod-1",
                            productoNombre = "Amoxicilina 500mg",
                            presentacion = "Caja",
                            loteNumero = "LOT-A",
                            vencimiento = "05/2028",
                            cantidadComprada = 2,
                            cantidadTotal = 2.0,
                            costoUnitarioReal = 10.0,
                            costoTotalReal = 20.0
                        )
                    )
                ),
                RecepcionEntrega(
                    id = "r2",
                    items = listOf(
                        ItemRecepcionEntrega(
                            productoId = "prod-1",
                            productoNombre = "Amoxicilina 500mg",
                            presentacion = "Caja",
                            loteNumero = "LOT-B",
                            vencimiento = "09/2028",
                            cantidadComprada = 1,
                            cantidadTotal = 1.0,
                            costoUnitarioReal = 12.0,
                            costoTotalReal = 12.0
                        )
                    )
                )
            )
        )

        val lineas = lineasProductosHistorial(pedido)
        assertEquals(2, lineas.size)

        assertEquals("LOT-A", lineas[0].loteNumero)
        assertEquals("05/2028", lineas[0].vencimiento)
        assertEquals(2, lineas[0].cantidadComprada)
        assertEquals(10.0, lineas[0].precioUnitario, 0.001)
        assertEquals(20.0, lineas[0].subtotal, 0.001)

        assertEquals("LOT-B", lineas[1].loteNumero)
        assertEquals("09/2028", lineas[1].vencimiento)
        assertEquals(1, lineas[1].cantidadComprada)
        assertEquals(12.0, lineas[1].precioUnitario, 0.001)
        assertEquals(12.0, lineas[1].subtotal, 0.001)
    }

    @Test
    fun `factura consolida mismo lote y mantiene separados lotes distintos`() {
        val entrega1 = listOf(
            FacturaContrato.itemFactura(
                productoId = "p1",
                productoNombre = "Producto",
                empaque = "Caja",
                loteNumero = "L1",
                vencimiento = "05/2028",
                cantidadTotal = 2.0,
                cantidadComprada = 2.0,
                bonificacionGratis = 0.0,
                costoTotal = 20.0,
                costoUnitario = 10.0
            )
        )
        val entrega2 = listOf(
            FacturaContrato.itemFactura(
                productoId = "p1",
                productoNombre = "Producto",
                empaque = "Caja",
                loteNumero = "L2",
                vencimiento = "09/2028",
                cantidadTotal = 1.0,
                cantidadComprada = 1.0,
                bonificacionGratis = 0.0,
                costoTotal = 12.0,
                costoUnitario = 12.0
            )
        )

        val items = FacturaItemConsolidador.consolidarItemsFactura(entrega1, entrega2)
        assertEquals(2, items.size)
        assertEquals("L1", items[0]["loteNumero"])
        assertEquals(10.0, (items[0]["costoUnitario"] as Number).toDouble(), 0.001)
        assertEquals("L2", items[1]["loteNumero"])
        assertEquals(12.0, (items[1]["costoUnitario"] as Number).toDouble(), 0.001)
    }

    @Test
    fun `validador documento proveedor informa digitos faltantes y digito verificador RUC`() {
        val faltante = ProveedorDocumentoValidator.evaluar("2010007097", "PE", permiteDni = false)
        assertFalse(faltante.esValido)
        assertNotNull(faltante.mensajeEnVivo)
        val msgFaltante = faltante.mensajeEnVivo.orEmpty()
        assertTrue(msgFaltante.contains("1 dígito"))
        assertTrue(msgFaltante.contains("10/11"))

        val invalidoCheck = ProveedorDocumentoValidator.evaluar("20100070979", "PE", permiteDni = false)
        assertFalse(invalidoCheck.esValido)
        assertNotNull(invalidoCheck.mensajeEnVivo)
        val msgCheck = invalidoCheck.mensajeEnVivo.orEmpty()
        assertTrue(msgCheck.contains("no corresponde"))

        val valido = ProveedorDocumentoValidator.evaluar("20100070970", "PE", permiteDni = false)
        assertTrue(valido.esValido)
        assertNull(valido.mensajeEnVivo)
    }

    @Test
    fun `activar saldo a favor antes del numero de factura no se pierde al empezar a editar comprobante`() {
        val pedido = PedidoCompra(
            id = "ped-saldo",
            proveedorId = "prov-1",
            items = listOf(ItemPedidoCompra(productoId = "p1", cantidad = 3, precioCompra = 10.0))
        )
        val estado = RecepcionMercaderiaEstado(
            pedido = pedido,
            saldoAFavorDisponible = 15.0
        )

        estado.onUsarSaldoAFavorChanged(true)
        estado.onFacturaChanged("")
        assertTrue(estado.usarSaldoAFavor)
        // Mientras falte el número de comprobante, no se envía saldo ni dinero S/C.
        assertEquals(0.0, estado.saldoAFavorParaAsentar, 0.001)

        estado.onFacturaChanged("F001-123")
        estado.items[0].cantidadRecibir = "3"
        estado.items[0].costoUnitario = "10.00"
        assertTrue(estado.usarSaldoAFavor)
        assertEquals(15.0, estado.saldoAFavorParaAsentar, 0.001)
    }

    @Test
    fun `modo sin factura limpia monto manual y etiqueta barra como total de lo que entra hoy`() {
        val pedido = PedidoCompra(
            id = "ped-sc",
            proveedorId = "prov-1",
            items = listOf(ItemPedidoCompra(productoId = "p1", cantidad = 3, precioCompra = 10.0))
        )
        val estado = RecepcionMercaderiaEstado(pedido = pedido)
        estado.items[0].cantidadRecibir = "2"
        estado.items[0].costoUnitario = "10.00"
        estado.onFacturaChanged("F001-1")
        estado.onMontoFacturaChanged("99.00")

        estado.activarModoSinFactura()
        assertEquals("", estado.montoFacturaManual)
        assertEquals(20.0, estado.totalFacturaFinal, 0.001)
        assertEquals("TOTAL DE LO QUE ENTRA HOY", estado.etiquetaBarraRecepcion)
    }

    @Test
    fun `directorio proveedores refleja saldo a favor y factura sin total fijo liquidada muestra saldo cero`() {
        val prov = Proveedor(
            id = "prov-saldo",
            nombre = "DROGUERIA PRUEBA",
            idFiscal = "20512345678",
            saldoAFavor = 45.50
        )
        val uiProv = mapearItemProveedorUi(prov, cantidadProductos = 2, deudaPendiente = 0.0, simboloMoneda = "S/")
        assertTrue(uiProv.tieneSaldoAFavor)
        assertEquals("S/ 45.50", uiProv.saldoAFavorMontoTexto)
        assertEquals("Disponible", uiProv.saldoAFavorSubTexto)

        val facturaContadoSinFijo = FacturaCompra(
            id = "f-1",
            numeroFactura = "F9700",
            pedidoId = "ped-1",
            proveedorNombre = "MELENDEZ",
            condicionPago = "Contado",
            montoTotal = 0.0,
            montoAcumulado = 15.0,
            montoPagado = 15.0,
            estadoPago = "PENDIENTE"
        )
        val uiFac = mapearItemFacturaUi(facturaContadoSinFijo, "S/")
        assertEquals("S/ 0.00", uiFac.montoPrincipal)
        assertEquals("Pagada · entrega parcial", uiFac.estadoMostrado)
        assertEquals("Abonado S/ 15.00", uiFac.saldoSublinea)
    }
}
