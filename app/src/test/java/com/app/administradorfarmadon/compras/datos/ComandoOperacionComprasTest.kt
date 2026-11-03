package com.app.administradorfarmadon.compras.datos

import com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ComandoOperacionComprasTest {

    @Test
    fun huella_esDeterministaParaMismosParametros() {
        val cmd1 = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja@farmadon.pe",
            usuarioNombre = "Cajero 1",
            facturaId = "FAC-100",
            monto = 150.50,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-9988",
            notas = ""
        )

        val cmd2 = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja@farmadon.pe",
            usuarioNombre = "Cajero 1",
            facturaId = "FAC-100",
            monto = 150.50,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-9988",
            notas = ""
        )

        assertEquals(cmd1.calcularHuella(), cmd2.calcularHuella())
    }

    @Test
    fun huella_cambiaAlVariarCualquierParametroCritico() {
        val cmdBase = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja@farmadon.pe",
            usuarioNombre = "Cajero 1",
            facturaId = "FAC-100",
            monto = 150.50,
            metodoPago = "Efectivo",
            numeroOperacion = "OP-9988"
        )

        // Variar monto por 1 centavo
        val cmdDistintoMonto = cmdBase.copy(monto = 150.51)
        assertNotEquals(cmdBase.calcularHuella(), cmdDistintoMonto.calcularHuella())

        // Variar método de pago
        val cmdDistintoMetodo = cmdBase.copy(metodoPago = "Transferencia")
        assertNotEquals(cmdBase.calcularHuella(), cmdDistintoMetodo.calcularHuella())

        // Variar factura
        val cmdDistintaFactura = cmdBase.copy(facturaId = "FAC-101")
        assertNotEquals(cmdBase.calcularHuella(), cmdDistintaFactura.calcularHuella())

        // Variar sucursal (R1 Aislamiento)
        val cmdDistintaSucursal = cmdBase.copy(sucursalId = "SUCURSAL_NORTE")
        assertNotEquals(cmdBase.calcularHuella(), cmdDistintaSucursal.calcularHuella())
    }

    @Test
    fun huella_ordenDeMetodosNoCambiaLaHuella() {
        val cmd1 = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja@farmadon.pe",
            usuarioNombre = "Cajero 1",
            facturaId = "FAC-100",
            monto = 100.0,
            metodoPago = "Mixto",
            pagos = listOf(
                PagoDetalle("Efectivo", 60.0, ""),
                PagoDetalle("Yape", 40.0, "OP-123")
            )
        )

        val cmd2 = ComandoOperacionCompras.RegistrarAbonoFactura(
            operacionId = "OP-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "caja@farmadon.pe",
            usuarioNombre = "Cajero 1",
            facturaId = "FAC-100",
            monto = 100.0,
            metodoPago = "Mixto",
            pagos = listOf(
                PagoDetalle("Yape", 40.0, "OP-123"),
                PagoDetalle("Efectivo", 60.0, "")
            )
        )

        assertEquals(cmd1.calcularHuella(), cmd2.calcularHuella())
    }

    @Test
    fun notaCredito_huellaIncluyeNumeroMontoYMotivo() {
        val cmdNC = ComandoOperacionCompras.RegistrarNotaCreditoFactura(
            operacionId = "NC-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            facturaId = "FAC-001",
            numeroDocumento = "NC-0001",
            monto = 50.0,
            motivo = "Descuento comercial"
        )

        val cmdNCDistintoMonto = cmdNC.copy(monto = 55.0)
        assertNotEquals(cmdNC.calcularHuella(), cmdNCDistintoMonto.calcularHuella())

        val cmdNCDistintoMotivo = cmdNC.copy(motivo = "Ajuste de precio")
        assertNotEquals(cmdNC.calcularHuella(), cmdNCDistintoMotivo.calcularHuella())
    }

    @Test
    fun devolucionProveedor_huellaIncluyeCompensacionYGuia() {
        val cmdDev = ComandoOperacionCompras.RegistrarDevolucionProveedor(
            operacionId = "DEV-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            productId = "PROD-X",
            loteNumero = "LOTE-1",
            cantidadDevuelta = 20.0,
            guiaRetiro = "GR-1234",
            motivo = "Merma",
            modalidadCompensacion = "DEVOLUCION_FISICA"
        )

        val cmdDevDistintaGuia = cmdDev.copy(guiaRetiro = "GR-9999")
        assertNotEquals(cmdDev.calcularHuella(), cmdDevDistintaGuia.calcularHuella())

        val cmdDevDistintaCantidad = cmdDev.copy(cantidadDevuelta = 15.0)
        assertNotEquals(cmdDev.calcularHuella(), cmdDevDistintaCantidad.calcularHuella())
    }

    @Test
    fun canjeProducto_huellaIncluyeLoteDestinoYCantidad() {
        val cmdCanje = ComandoOperacionCompras.RegistrarCanjeProducto(
            operacionId = "CANJE-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "admin@farmadon.pe",
            usuarioNombre = "Admin",
            productId = "PROD-1",
            loteOrigenNumero = "LOT-OLD",
            cantidadCanjeada = 5.0,
            nuevoLoteNumero = "LOT-NEW",
            nuevoVencimiento = "2027-12-31",
            guiaCanje = "GC-001",
            motivo = "Vencimiento próximo"
        )

        val cmdDistintoLoteNuevo = cmdCanje.copy(nuevoLoteNumero = "LOT-NEW-2")
        assertNotEquals(cmdCanje.calcularHuella(), cmdDistintoLoteNuevo.calcularHuella())

        val cmdDistintaCantidad = cmdCanje.copy(cantidadCanjeada = 6.0)
        assertNotEquals(cmdCanje.calcularHuella(), cmdDistintaCantidad.calcularHuella())
    }

    @Test
    fun recepcionPedido_huellaIncluyeFechaDeVencimiento() {
        val base = ComandoOperacionCompras.RecepcionPedido(
            operacionId = "REC-001",
            farmaciaId = "FARMACIA_TEST",
            sucursalId = "SUCURSAL_CENTRAL",
            usuarioEmail = "compras@farmadon.pe",
            usuarioNombre = "Compras",
            pedidoId = "PED-1",
            numeroFactura = "F-100",
            condicionPago = "Crédito",
            fechaVencimientoPago = "30/11/2026",
            montoFactura = 100.0,
            items = emptyList()
        )
        val conOtraFecha = base.copy(fechaVencimientoPago = "15/12/2026")
        assertNotEquals(
            "Cambiar el vencimiento cambia la huella: no se puede ignorar en un reintento",
            base.calcularHuella(),
            conOtraFecha.calcularHuella()
        )
    }
}
