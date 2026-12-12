package com.app.administradorfarmadon.ventas.compartido.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.google.firebase.firestore.FirebaseFirestoreException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class DiagnosticoOperacionPosTest {

    @Before
    fun setUp() {
        NetworkHealthMonitor.setEstadoParaPruebas(NetworkStatus.CONECTADO)
    }

    @After
    fun tearDown() {
        NetworkHealthMonitor.setEstadoParaPruebas(NetworkStatus.DESCONECTADO)
    }

    @Test
    fun `saldo de caja insuficiente se clasifica como VALIDACION_NEGOCIO y no como TURNO_CAJA_INVALIDO`() {
        val error = IllegalStateException("Efectivo insuficiente en caja para realizar el retiro.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.VALIDACION_NEGOCIO, diag.tipo)
        assertNotEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
        assertTrue(diag.mensajeUsuario.contains("Efectivo insuficiente en caja"))
    }

    @Test
    fun `salida negativa de caja se clasifica como VALIDACION_NEGOCIO`() {
        val error = IllegalStateException("Esta salida dejaría la caja con saldo negativo.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.VALIDACION_NEGOCIO, diag.tipo)
        assertNotEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
    }

    @Test
    fun `fondo inicial invalido se clasifica como VALIDACION_NEGOCIO`() {
        val error = IllegalArgumentException("El fondo inicial no puede ser negativo.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.VALIDACION_NEGOCIO, diag.tipo)
        assertNotEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
    }

    @Test
    fun `turno de caja vencido se clasifica como TURNO_CAJA_INVALIDO`() {
        val error = IllegalStateException("El turno de caja se encuentra vencido. Realice el cierre.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
        assertEquals("Turno de caja no disponible", diag.titulo)
    }

    @Test
    fun `caja ya cerrada se clasifica como TURNO_CAJA_INVALIDO`() {
        val error = IllegalStateException("La caja ya está cerrada para esta sucursal.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
    }

    @Test
    fun `bloqueo operativo de turno se clasifica como TURNO_CAJA_INVALIDO`() {
        val error = IllegalStateException("Existe un bloqueo operativo: el turno anterior debe cerrarse.")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO, diag.tipo)
    }

    @Test
    fun `falla de red con UnknownHostException se clasifica como SIN_CONEXION_RED`() {
        val error = UnknownHostException("firestore.googleapis.com: Unable to resolve host")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.SIN_CONEXION_RED, diag.tipo)
    }

    @Test
    fun `falla de red con SocketTimeoutException se clasifica como SIN_CONEXION_RED`() {
        val error = SocketTimeoutException("connect timed out")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.SIN_CONEXION_RED, diag.tipo)
    }

    @Test
    fun `falla de permisos Firestore se clasifica como PERMISOS_O_SESION`() {
        val error = FirebaseFirestoreException(
            "Missing or insufficient permissions.",
            FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.PERMISOS_O_SESION, diag.tipo)
        assertEquals("Sesión o permisos no válidos", diag.titulo)
    }

    @Test
    fun `falla de cuota saturada se clasifica como LIMITE_SERVIDOR_SATURADO`() {
        val error = FirebaseFirestoreException(
            "Quota exceeded.",
            FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED
        )
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.LIMITE_SERVIDOR_SATURADO, diag.tipo)
        assertEquals("Servidor temporalmente ocupado", diag.titulo)
    }

    @Test
    fun `conflicto de stock concurrente se clasifica como CONFLICTO_STOCK_O_CONCURRENCIA`() {
        val error = IllegalStateException("stock insuficiente en lote L-1234 para completar la venta")
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.CONFLICTO_STOCK_O_CONCURRENCIA, diag.tipo)
        assertEquals("Stock modificado por otra caja", diag.titulo)
    }

    @Test
    fun `FAILED_PRECONDITION sin mencion de stock muestra el codigo real y no finge stock`() {
        val error = FirebaseFirestoreException(
            "Invalid query. You have a type mismatch in your query.",
            FirebaseFirestoreException.Code.FAILED_PRECONDITION
        )
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.ERROR_INTERNO_FIREBASE, diag.tipo)
        assertTrue(diag.titulo.contains("FAILED_PRECONDITION"))
    }

    @Test
    fun `FAILED_PRECONDITION con mencion de stock sigue siendo conflicto de stock`() {
        val error = FirebaseFirestoreException(
            "stock insuficiente en lote L-9 para completar la venta",
            FirebaseFirestoreException.Code.FAILED_PRECONDITION
        )
        val diag = DiagnosticoOperacionPos.analizar(error)

        assertEquals(TipoFallaOperacionPos.CONFLICTO_STOCK_O_CONCURRENCIA, diag.tipo)
    }

    @Test
    fun `mensajeCompleto concatena verazmente titulo y mensaje sin perder la razon original`() {
        val error = IllegalStateException("Razón específica de negocio sin maquillar")
        val diag = DiagnosticoOperacionPos.analizar(error)

        val completo = diag.mensajeCompleto()
        assertTrue(completo.contains("Razón específica de negocio sin maquillar"))
        assertTrue(completo.contains(diag.titulo))
    }

    // R28: el botón Reintentar solo se promete cuando reintentar con la misma
    // huella idempotente es seguro (red caída o servidor saturado). Todo lo
    // demás se resuelve revisando datos, sesión o turno.
    @Test
    fun `red caida y servidor saturado admiten reintento`() {
        assertTrue(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.SIN_CONEXION_RED))
        assertTrue(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.LIMITE_SERVIDOR_SATURADO))
    }

    @Test
    fun `negocio conflicto turno permisos y errores internos no visten reintento`() {
        assertFalse(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.VALIDACION_NEGOCIO))
        assertFalse(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.CONFLICTO_STOCK_O_CONCURRENCIA))
        assertFalse(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.TURNO_CAJA_INVALIDO))
        assertFalse(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.PERMISOS_O_SESION))
        assertFalse(DiagnosticoOperacionPos.esReintentable(TipoFallaOperacionPos.ERROR_INTERNO_FIREBASE))
    }
}
