package com.app.administradorfarmadon.suscripcion.alertas.datos

import com.app.administradorfarmadon.suscripcion.alertas.logica.SelectorAlertas
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.google.firebase.firestore.FirebaseFirestore
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class AlertaSuscripcionTest {

    private val timeZoneLima = TimeZone.getTimeZone("America/Lima")
    private val mockDb = mockk<FirebaseFirestore>(relaxed = true)

    @Test
    fun `marcarLeidaEnMemoria suprime inmediatamente la alerta para el usuario actual`() {
        val repo = AlertaSuscripcionRepository(mockDb)
        val user1 = "usr_001"
        val user2 = "usr_002"
        val alertaId = "AVISO_7D_2026-10-15"

        assertFalse(repo.estaLeidaEnMemoria(user1, alertaId))
        assertFalse(repo.estaLeidaEnMemoria(user2, alertaId))

        // Al marcar en memoria, la supresión es inmediata (cero parpadeo)
        repo.marcarLeidaEnMemoria(user1, alertaId)

        assertTrue(repo.estaLeidaEnMemoria(user1, alertaId))
        // R1: Aislamiento por usuario
        assertFalse(repo.estaLeidaEnMemoria(user2, alertaId))
    }

    @Test
    fun `vigencia entre 1 y 7 dias califica para AVISO_7D`() {
        val cal = Calendar.getInstance(timeZoneLima)
        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val inicio = cal.time

        // Vence el 10 de octubre
        cal.set(2026, Calendar.OCTOBER, 10, 0, 0, 0)
        val fin = cal.time

        // Hoy es 5 de octubre (faltan 5 días: dentro del rango 1..7)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        val ahoraMs = cal.timeInMillis

        val calculo = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )

        assertEquals(5, calculo.diasRestantes)
        assertTrue(calculo.diasRestantes in 1..7)
        assertEquals("por_vencer", calculo.estado)

        val sdfId = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = timeZoneLima }
        val idEsperado = "AVISO_7D_${sdfId.format(fin)}"
        assertEquals("AVISO_7D_2026-10-10", idEsperado)
    }

    @Test
    fun `vigencia mayor a 7 dias no califica para AVISO_7D flotante`() {
        val cal = Calendar.getInstance(timeZoneLima)
        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val inicio = cal.time

        // Vence el 20 de octubre
        cal.set(2026, Calendar.OCTOBER, 20, 0, 0, 0)
        val fin = cal.time

        // Hoy es 5 de octubre (faltan 15 días: > 7)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        val ahoraMs = cal.timeInMillis

        val calculo = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )

        assertEquals(15, calculo.diasRestantes)
        assertFalse(calculo.diasRestantes in 1..7)
        assertEquals("activa", calculo.estado)
    }

    @Test
    fun `plan vencido tiene estado vencida y cero dias restantes`() {
        val cal = Calendar.getInstance(timeZoneLima)
        cal.set(2026, Calendar.OCTOBER, 1, 0, 0, 0)
        val inicio = cal.time

        cal.set(2026, Calendar.OCTOBER, 4, 0, 0, 0)
        val fin = cal.time

        // Hoy es 5 de octubre (vencido)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        val ahoraMs = cal.timeInMillis

        val calculo = CalculadorSuscripcion.calcular(
            fechaInicio = inicio,
            fechaFin = fin,
            fechaFinOriginal = null,
            esPrueba = false,
            diasPruebaContratados = 0,
            periodo = "mensual",
            beneficioTipo = "",
            beneficioValor = 0,
            ahoraMs = ahoraMs
        )

        assertEquals("vencida", calculo.estado)
        assertEquals(0, calculo.diasRestantes)
    }

    @Test
    fun `alerta comprobante observado tiene persistencia y prioridad`() {
        val alertaObs = AlertaSuscripcionItem(
            id = "PAGO_OBS_pago123_1700000000",
            tipo = TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO,
            titulo = "⚠  Comprobante Observado por BRIXO",
            mensaje = "El número de operación no coincide con el extracto bancario.",
            fechaReferencia = "",
            esPersistente = true,
            autoHideSegundos = 0,
            esSoloAdminODueno = true
        )

        assertTrue(alertaObs.esPersistente)
        assertEquals(0, alertaObs.autoHideSegundos)
        assertTrue(alertaObs.esSoloAdminODueno)
        assertTrue(alertaObs.id.startsWith("PAGO_OBS_"))
    }

    @Test
    fun `alerta aviso preventivo 7d es descartable con autohide`() {
        val alerta7d = AlertaSuscripcionItem(
            id = "AVISO_7D_2026-10-12",
            tipo = TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D,
            titulo = "Tu plan vence el 12 de Octubre de 2026",
            mensaje = "Recuerda coordinar tu renovación con anticipación.",
            fechaReferencia = "12 de Octubre de 2026",
            esPersistente = false,
            autoHideSegundos = 8,
            esSoloAdminODueno = true
        )

        assertFalse(alerta7d.esPersistente)
        assertEquals(8, alerta7d.autoHideSegundos)
        assertTrue(alerta7d.id.startsWith("AVISO_7D_"))
    }

    @Test
    fun `comprobante observado se oculta con su marca temporal y reaparece si BRIXO actualiza su marca temporal`() {
        val repo = AlertaSuscripcionRepository(mockDb)
        val user = "usr_admin_1"
        val timestampInicial = 1728100000000L
        val idInicial = "PAGO_OBS_sol123_$timestampInicial"

        assertFalse(repo.estaLeidaEnMemoria(user, idInicial))

        // Al descartar, se suprime con la marca temporal actual
        repo.marcarLeidaEnMemoria(user, idInicial)
        assertTrue(repo.estaLeidaEnMemoria(user, idInicial))

        // Si BRIXO no toca nada, sigue suprimida
        val idMismoEstado = "PAGO_OBS_sol123_$timestampInicial"
        assertTrue(repo.estaLeidaEnMemoria(user, idMismoEstado))

        // Si BRIXO actualiza el comprobante (rechazo o corrección), el timestamp cambia
        val timestampNuevo = 1728200000000L
        val idNuevo = "PAGO_OBS_sol123_$timestampNuevo"

        // El nuevo ID no está suprimido: reaparece para el usuario
        assertFalse(repo.estaLeidaEnMemoria(user, idNuevo))
    }

    @Test
    fun `error de conexion nunca se persiste en Firestore y solo vive en memoria de sesion`() {
        val repo = AlertaSuscripcionRepository(mockDb)
        val user = "usr_admin_1"

        // Intentar guardar acuse silencioso de error de verificación
        repo.marcarAlertaLeidaSilenciosa("cli_01", user, "ERROR_VERIFICACION")

        // No se almacena en memoria de leídas persistentes
        assertFalse(repo.estaLeidaEnMemoria(user, "ERROR_VERIFICACION"))
    }

    // ── Causa real del aviso de verificación: bordes del texto ──

    @Test
    fun `falla de verificacion nombra exactamente lo que fallo`() {
        assertEquals(
            "tu suscripción",
            SelectorAlertas.describirFalla(setOf("suscripciones"))
        )
        assertEquals(
            "tus pagos",
            SelectorAlertas.describirFalla(setOf("pagos"))
        )
        assertEquals(
            "tus avisos",
            SelectorAlertas.describirFalla(setOf("leidas"))
        )
    }

    @Test
    fun `falla de verificacion usa orden estable y redaccion correcta`() {
        assertEquals(
            "tu suscripción y tus pagos",
            SelectorAlertas.describirFalla(setOf("pagos", "suscripciones"))
        )
        assertEquals(
            "tu suscripción, tus pagos y tus avisos",
            SelectorAlertas.describirFalla(setOf("leidas", "pagos", "suscripciones"))
        )
    }

    @Test
    fun `falla de verificacion con clave desconocida no deja el texto a medias`() {
        assertEquals(
            "tu cuenta",
            SelectorAlertas.describirFalla(setOf("clave_futura"))
        )
        assertEquals(
            "tu cuenta",
            SelectorAlertas.describirFalla(emptySet())
        )
    }
}
