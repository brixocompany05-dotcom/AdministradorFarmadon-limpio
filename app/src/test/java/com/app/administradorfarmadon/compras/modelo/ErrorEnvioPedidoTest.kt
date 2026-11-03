package com.app.administradorfarmadon.compras.modelo

import com.app.administradorfarmadon.compras.logica.coordinadores.GestionPedidosCoordinador
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class ErrorEnvioPedidoTest {

    @Test
    fun proveedorArchivadoContieneFraseClaraYAccion() {
        val error = ErrorEnvioPedido.ProveedorArchivado
        assertTrue(error.mensajeUsuario.contains("archivado"))
        assertTrue(error.accionSugerida.contains("Proveedores"))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun borradorVacioContieneFraseClaraYAccion() {
        val error = ErrorEnvioPedido.BorradorVacio
        assertTrue(error.mensajeUsuario.contains("borrador"))
        assertTrue(error.accionSugerida.contains("Pedidos"))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun productosFueraDeInventarioContieneFraseClara() {
        val error = ErrorEnvioPedido.ProductosFueraDeInventario
        assertTrue(error.mensajeUsuario.contains("inventario"))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun ordenNoAdmiteAgregadosFormateaNumeroYEstado() {
        val error = ErrorEnvioPedido.OrdenNoAdmiteAgregados(numeroOrden = "ORD-0099", estado = "RECIBIDO")
        assertTrue(error.mensajeUsuario.contains("ORD-0099"))
        assertTrue(error.mensajeUsuario.contains("RECIBIDO"))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun numeroOrdenNoDisponibleRecomiendaReintentar() {
        val error = ErrorEnvioPedido.NumeroOrdenNoDisponible
        assertTrue(error.accionSugerida.contains("reintentar", ignoreCase = true))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun sinSesionAvisaIniciarSesion() {
        val error = ErrorEnvioPedido.SinSesion
        assertTrue(error.mensajeUsuario.contains("sesión", ignoreCase = true))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun ticketYaProcesadoIndicaOrdenYCantidadPendiente() {
        val error = ErrorEnvioPedido.TicketYaProcesado(
            ticketId = "t-1",
            numeroOrden = "ORD-0050",
            itemsPendientes = 4
        )
        assertTrue(error.mensajeUsuario.contains("ORD-0050"))
        assertTrue(error.accionSugerida.contains("4 productos pendientes"))
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(error)
        assertEquals(error.mensajeCompleto(), traducido)
    }

    @Test
    fun fallaDeRedMuestraAvisoAmigableSinDuplicar() {
        val errorRed = IOException("Connection reset by peer")
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(errorRed)
        assertTrue(traducido.contains("Se interrumpió la conexión al procesar el pedido"))
        assertTrue(traducido.contains("No sabemos si la orden quedó registrada"))
    }

    @Test
    fun errorFirestoreUnavailableSeClasificaComoRed() {
        val errorFirestore = FirebaseFirestoreException(
            "The service is currently unavailable",
            FirebaseFirestoreException.Code.UNAVAILABLE
        )
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(errorFirestore)
        assertTrue(traducido.contains("Se interrumpió la conexión al procesar el pedido"))
        assertFalse(traducido.contains("The service is currently unavailable"))
    }

    @Test
    fun errorInesperadoNuncaMuestraMensajeTecnicoCrudo() {
        val excepcionCruda = IllegalStateException("SQL/INTERNAL_CRASH_DUMP: null pointer at 0x9928374")
        val avisoBorrador = "El pedido sigue en el borrador; reintenta."
        val traducido = GestionPedidosCoordinador.traducirErrorEnvio(excepcionCruda, avisoBorrador)

        // Verificamos que NUNCA se filtre la traza cruda del sistema
        assertFalse(traducido.contains("SQL/INTERNAL_CRASH_DUMP"))
        assertFalse(traducido.contains("null pointer"))
        assertTrue(traducido.contains("Ocurrió un inconveniente al procesar la orden"))
        assertTrue(traducido.contains(avisoBorrador))
    }

    @Test
    fun traducirErrorAccionOrdenTraduceErroresDeCancelacion() {
        val errorRecepcion = IllegalStateException("No se puede cancelar: 'Juan' está recibiendo esta orden ahora.")
        val traducido = GestionPedidosCoordinador.traducirErrorAccionOrden(errorRecepcion, "cancelar")
        assertTrue(traducido.contains("está recibiendo"))

        val errorRed = IOException("Socket timed out")
        val traducidoRed = GestionPedidosCoordinador.traducirErrorAccionOrden(errorRed, "cancelar")
        assertTrue(traducidoRed.contains("Se interrumpió la conexión al cancelar la orden"))

        val errorDesconocido = RuntimeException("CRASH_DUMP_CANCEL")
        val traducidoDesconocido = GestionPedidosCoordinador.traducirErrorAccionOrden(errorDesconocido, "cancelar")
        assertFalse(traducidoDesconocido.contains("CRASH_DUMP_CANCEL"))
        assertEquals("No se pudo cancelar la orden. Revisa su estado en la lista de pedidos.", traducidoDesconocido)
    }
}
