package com.app.administradorfarmadon.ventas.devoluciones.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.app.administradorfarmadon.ventas.compartido.logica.CatalogoMotivosCaja
import com.app.administradorfarmadon.ventas.compartido.logica.CondicionDevolucion
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.ventas.devoluciones.reembolso.logica.GestorReembolsoDevolucion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DevolucionesReglasTest {

    private val instEfectivo = InstanciaPago(
        id = "inst_efectivo",
        tipoId = "EFECTIVO",
        activa = true
    )
    private val instYape = InstanciaPago(
        id = "inst_yape",
        tipoId = "YAPE",
        activa = true
    )
    private val instTarjeta = InstanciaPago(
        id = "inst_tarjeta",
        tipoId = "TARJETA_POS",
        activa = true
    )

    @Before
    fun setUp() {
        NetworkHealthMonitor.setEstadoParaPruebas(NetworkStatus.CONECTADO)
    }

    @After
    fun tearDown() {
        NetworkHealthMonitor.setEstadoParaPruebas(NetworkStatus.DESCONECTADO)
    }

    @Test
    fun metodosReembolsoDisponibles_excluyeTarjetaPOS() {
        val uiState = DevolucionesUiState(
            metodosPagoDisponibles = listOf(instEfectivo, instYape, instTarjeta)
        )

        val disponibles = uiState.metodosReembolsoDisponibles

        assertEquals(2, disponibles.size)
        assertTrue(disponibles.any { it.tipoId == "EFECTIVO" })
        assertTrue(disponibles.any { it.tipoId == "YAPE" })
        assertFalse(disponibles.any { it.tipoId == "TARJETA_POS" })
    }

    @Test
    fun instanciaReembolsoSeleccionada_cuandoSoloHayTarjeta_esNull() {
        val uiState = DevolucionesUiState(
            metodosPagoDisponibles = listOf(instTarjeta),
            instanciaReembolsoId = "inst_tarjeta"
        )

        assertTrue(uiState.metodosReembolsoDisponibles.isEmpty())
        assertNull(uiState.instanciaReembolsoSeleccionada)
    }

    @Test
    fun instanciaReembolsoSeleccionada_nuncaCaeEnTarjetaPOS() {
        val uiState = DevolucionesUiState(
            metodosPagoDisponibles = listOf(instTarjeta, instYape),
            instanciaReembolsoId = "inst_tarjeta" // forzado externamente
        )

        // Al no estar en metodosReembolsoDisponibles, la selección cae en el primer método de reembolso válido
        val seleccionada = uiState.instanciaReembolsoSeleccionada

        assertEquals("inst_yape", seleccionada?.id)
        assertEquals("YAPE", seleccionada?.tipoId)
    }

    @Test
    fun gestorReembolsoDevolucion_conIntentoTarjetaPOS_bloqueaConMensajeExplicito() {
        val gestor = GestorReembolsoDevolucion()
        val venta = Venta(
            id = "v1",
            numeroCompleto = "B001-000001",
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    presentacionId = "pr1",
                    nombreProducto = "Paracetamol",
                    cantidad = 2,
                    precioUnitario = 5.0,
                    subtotal = 10.0
                )
            ),
            total = 10.0
        )

        // Se intenta reembolsar seleccionando la instancia de tarjeta
        val uiState = DevolucionesUiState(
            ventaSeleccionada = venta,
            itemsSeleccionados = mapOf("p1_pr1" to 1),
            condicionesPorItem = mapOf("p1_pr1" to CondicionDevolucion.APTA),
            motivo = CatalogoMotivosCaja.MOTIVOS_DEVOLUCION.first(),
            estadoCaja = EstadoCaja(
                estado = CajaSesion.ESTADO_ABIERTA,
                sesionId = "sesion_1",
                aperturaMs = System.currentTimeMillis(),
                fondoInicial = 100.0
            ),
            metodosPagoDisponibles = listOf(instTarjeta),
            instanciaReembolsoId = "inst_tarjeta"
        )

        val resultado = gestor.validarPrecondiciones(uiState)

        assertTrue(resultado.isFailure)
        val errorMsg = resultado.exceptionOrNull()?.message.orEmpty()
        assertEquals(
            "No se puede emitir un reembolso directo a Tarjeta (POS). Las devoluciones con tarjeta deben procesarse a través del operador bancario o reembolsarse en efectivo o billetera digital.",
            errorMsg
        )
    }

    @Test
    fun gestorReembolsoDevolucion_sinMetodo_bloqueaConMensajeExplicito() {
        val gestor = GestorReembolsoDevolucion()
        val venta = Venta(
            id = "v1",
            numeroCompleto = "B001-000001",
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    presentacionId = "pr1",
                    nombreProducto = "Paracetamol",
                    cantidad = 2,
                    precioUnitario = 5.0,
                    subtotal = 10.0
                )
            ),
            total = 10.0
        )

        // Sede sin métodos de pago
        val uiState = DevolucionesUiState(
            ventaSeleccionada = venta,
            itemsSeleccionados = mapOf("p1_pr1" to 1),
            condicionesPorItem = mapOf("p1_pr1" to CondicionDevolucion.APTA),
            motivo = CatalogoMotivosCaja.MOTIVOS_DEVOLUCION.first(),
            estadoCaja = EstadoCaja(
                estado = CajaSesion.ESTADO_ABIERTA,
                sesionId = "sesion_1",
                aperturaMs = System.currentTimeMillis(),
                fondoInicial = 100.0
            ),
            metodosPagoDisponibles = emptyList(),
            instanciaReembolsoId = ""
        )

        val resultado = gestor.validarPrecondiciones(uiState)

        assertTrue(resultado.isFailure)
        assertEquals("Seleccione un método de reembolso válido.", resultado.exceptionOrNull()?.message)
    }

    @Test
    fun gestorReembolsoDevolucion_conMetodoValido_procedeSinErrorDeValidacion() {
        val gestor = GestorReembolsoDevolucion()
        val venta = Venta(
            id = "v1",
            numeroCompleto = "B001-000001",
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    presentacionId = "pr1",
                    nombreProducto = "Paracetamol",
                    cantidad = 2,
                    precioUnitario = 5.0,
                    subtotal = 10.0
                )
            ),
            total = 10.0
        )

        val uiState = DevolucionesUiState(
            ventaSeleccionada = venta,
            itemsSeleccionados = mapOf("p1_pr1" to 1),
            condicionesPorItem = mapOf("p1_pr1" to CondicionDevolucion.APTA),
            motivo = CatalogoMotivosCaja.MOTIVOS_DEVOLUCION.first(),
            estadoCaja = EstadoCaja(
                estado = CajaSesion.ESTADO_ABIERTA,
                sesionId = "sesion_1",
                aperturaMs = System.currentTimeMillis(),
                fondoInicial = 100.0
            ),
            metodosPagoDisponibles = listOf(instEfectivo, instTarjeta),
            instanciaReembolsoId = "inst_efectivo"
        )

        val resultado = gestor.validarPrecondiciones(uiState)

        assertTrue("Con efectivo configurado y turno abierto, la validación de precondiciones debe ser exitosa", resultado.isSuccess)
    }

    @Test
    fun factorDescuento_yMontoReembolso_coincidenExactamenteConTransaccionRepositorio() {
        val venta = Venta(
            id = "v_redondeo",
            subtotal = 100.0,
            descuento = 10.0,
            total = 89.90,
            items = listOf(
                ItemVenta(
                    productoId = "p1",
                    presentacionId = "pr1",
                    precioUnitario = 50.0,
                    subtotal = 50.0,
                    cantidad = 1
                ),
                ItemVenta(
                    productoId = "p2",
                    presentacionId = "pr2",
                    precioUnitario = 50.0,
                    subtotal = 50.0,
                    cantidad = 1
                )
            )
        )
        val uiState = DevolucionesUiState(
            ventaSeleccionada = venta,
            itemsSeleccionados = mapOf("p1_pr1" to 1)
        )

        val factorUi = uiState.factorDescuento
        val reembolsoUi = uiState.montoReembolsoCalculado

        val factorTx = if (venta.subtotal > 0.0) (venta.total / venta.subtotal) else 1.0
        val reembolsoTx = kotlin.math.round((50.0 * factorTx) * 100.0) / 100.0

        assertEquals(factorTx, factorUi, 0.000001)
        assertEquals(reembolsoTx, reembolsoUi, 0.000001)
    }
}
