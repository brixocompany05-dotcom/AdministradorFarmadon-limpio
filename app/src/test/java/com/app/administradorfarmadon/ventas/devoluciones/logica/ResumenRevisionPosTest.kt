package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.ClienteDeVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemCambioNuevo
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumenRevisionPosTest {

    private val instEfectivo = InstanciaPago(id = "inst_efectivo", tipoId = "EFECTIVO", activa = true)
    private val instYape = InstanciaPago(id = "inst_yape", tipoId = "YAPE", activa = true)

    private fun ventaBase(clienteNombre: String = "Juan Pérez"): Venta = Venta(
        tipoComprobante = "BOLETA",
        numeroCompleto = "B001-123",
        cliente = ClienteDeVenta(nombre = clienteNombre),
        items = listOf(
            ItemVenta(productoId = "p1", presentacionId = "pr1", cantidad = 4, precioUnitario = 10.0),
            ItemVenta(productoId = "p2", presentacionId = "pr2", cantidad = 2, precioUnitario = 5.0)
        ),
        subtotal = 50.0,
        descuento = 0.0,
        total = 50.0
    )

    private fun estadoDevolucionSimple(): DevolucionesUiState = DevolucionesUiState(
        ventaSeleccionada = ventaBase(),
        itemsSeleccionados = mapOf("p1_pr1" to 2, "p2_pr2" to 1),
        condicionesPorItem = mapOf("p1_pr1" to CondicionDevolucion.APTA, "p2_pr2" to CondicionDevolucion.DANADA),
        motivo = "Producto fallado",
        metodosPagoDisponibles = listOf(instEfectivo, instYape),
        instanciaReembolsoId = "inst_efectivo"
    )

    @Test
    fun condicionResumida_todosAptos() {
        assertEquals("Todos aptos", ResumenRevisionPos.condicionResumida(listOf("APTA", "APTA")))
    }

    @Test
    fun condicionResumida_mixto() {
        assertEquals("1 aptos · 1 va a merma", ResumenRevisionPos.condicionResumida(listOf("APTA", "DANADA")))
    }

    @Test
    fun condicionResumida_todoMerma() {
        assertEquals("Todo va a merma", ResumenRevisionPos.condicionResumida(listOf("DANADA", "VENCIDA")))
    }

    @Test
    fun soloDevolucion_filasYboton() {
        val resumen = ResumenRevisionPos.armar(estadoDevolucionSimple(), "S/", esOtroTurno = false)
        assertNotNull(resumen)
        assertEquals("Revisa antes de devolver", resumen!!.titulo)
        assertEquals(ModoRevision.DEVOLUCION, resumen.modo)
        assertEquals("SÍ, DEVOLVER", resumen.textoBotonSi)
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("BOLETA B001-123", mapa["Venta:"])
        assertEquals("Juan Pérez", mapa["Cliente:"])
        assertEquals("3 u. · S/ 25.00", mapa["Devuelve:"])
        assertEquals("1 aptos · 1 va a merma", mapa["Condición:"])
        assertEquals("EFECTIVO", mapa["Forma:"])
        assertEquals("Producto fallado", mapa["Motivo:"])
        assertTrue(resumen.lineas.none { it.etiqueta == "Origen:" })
    }

    @Test
    fun cambio_aDevolver() {
        val estado = estadoDevolucionSimple().copy(
            itemsNuevos = listOf(ItemCambioNuevo(productoId = "p3", nombreProducto = "Alcohol", cantidad = 1, precioUnitario = 10.0)),
            metodoNuevoId = "inst_efectivo"
        )
        val resumen = ResumenRevisionPos.armar(estado, "S/", esOtroTurno = false)
        assertNotNull(resumen)
        assertEquals("Revisa antes de confirmar el cambio", resumen!!.titulo)
        assertEquals(ModoRevision.CAMBIO, resumen.modo)
        assertEquals("SÍ, CONFIRMAR CAMBIO", resumen.textoBotonSi)
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("1 u. · S/ 10.00", mapa["Se lleva:"])
        assertEquals("A DEVOLVER S/ 15.00", mapa["Resultado:"])
        assertEquals("EFECTIVO / EFECTIVO", mapa["Forma:"])
    }

    @Test
    fun cambio_aCobrar() {
        val estado = estadoDevolucionSimple().copy(
            itemsNuevos = listOf(ItemCambioNuevo(productoId = "p3", nombreProducto = "Alcohol", cantidad = 4, precioUnitario = 10.0)),
            metodoNuevoId = "inst_yape"
        )
        val resumen = ResumenRevisionPos.armar(estado, "S/", esOtroTurno = false)!!
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("A COBRAR S/ 15.00", mapa["Resultado:"])
        assertEquals("EFECTIVO / YAPE", mapa["Forma:"])
    }

    @Test
    fun cambio_parejo() {
        val estado = estadoDevolucionSimple().copy(
            itemsNuevos = listOf(ItemCambioNuevo(productoId = "p3", nombreProducto = "Alcohol", cantidad = 5, precioUnitario = 5.0)),
            metodoNuevoId = "inst_efectivo"
        )
        val resumen = ResumenRevisionPos.armar(estado, "S/", esOtroTurno = false)!!
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("PAREJO S/ 0.00", mapa["Resultado:"])
    }

    @Test
    fun consumidorFinal_muestraClienteGeneral_yOrigenOtroTurno() {
        val estado = estadoDevolucionSimple().copy(ventaSeleccionada = ventaBase(clienteNombre = ""))
        val resumen = ResumenRevisionPos.armar(estado, "S/", esOtroTurno = true)!!
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("Cliente General", mapa["Cliente:"])
        assertEquals("Venta de otro turno", mapa["Origen:"])
    }

    @Test
    fun descarte_armaResumenCorrecto() {
        val dev = com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta(
            id = "dev_123",
            numeroCompleto = "NC01-0005",
            montoReembolso = 35.0,
            metodoReembolso = "EFECTIVO"
        )
        val estado = DevolucionesUiState(
            cambioPendiente = CambioPendienteUi(devolucion = dev),
            confirmandoDescarte = true
        )
        val resumen = ResumenRevisionPos.armar(estado, "S/")
        assertNotNull(resumen)
        assertEquals("Descartar venta del cambio", resumen!!.titulo)
        assertEquals(ModoRevision.DESCARTE, resumen.modo)
        assertEquals("SÍ, DESCARTAR CAMBIO", resumen.textoBotonSi)
        val mapa = resumen.lineas.associate { it.etiqueta to it.valor }
        assertEquals("NC NC01-0005", mapa["Nota de Crédito:"])
        assertEquals("S/ 35.00 (EFECTIVO)", mapa["Reembolso emitido:"])
    }
}
