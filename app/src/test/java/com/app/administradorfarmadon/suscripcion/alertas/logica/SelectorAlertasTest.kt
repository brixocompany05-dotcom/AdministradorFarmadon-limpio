package com.app.administradorfarmadon.suscripcion.alertas.logica

import com.app.administradorfarmadon.suscripcion.alertas.datos.TipoAlertaSuscripcion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/**
 * Pruebas del SUPERVISOR PURO de alertas (R5). Sin Firebase ni Android: solo se verifica
 * que la decisión de "qué alerta toca y en qué orden" vive aquí y se comporta bien.
 */
class SelectorAlertasTest {

    private val tzLima = TimeZone.getTimeZone("America/Lima")
    private val ahora = run {
        val cal = Calendar.getInstance(tzLima)
        cal.set(2026, Calendar.OCTOBER, 5, 0, 0, 0)
        cal.timeInMillis
    }

    private fun fecha(dia: Int): Date {
        val cal = Calendar.getInstance(tzLima)
        cal.set(2026, Calendar.OCTOBER, dia, 0, 0, 0)
        return cal.time
    }

    private fun suscripcion(
        estado: String = "activa",
        fechaFin: Date? = fecha(10),
        fechaInicio: Date? = fecha(1),
        fechaFinOriginal: Date? = null,
        esPrueba: Boolean = false,
        diasPrueba: Int = 0,
        periodo: String = "mensual",
        beneficioTipo: String = "",
        beneficioValor: Int = 0
    ) = SelectorAlertas.SuscripcionEntrada(
        existe = true,
        estado = estado,
        fechaInicio = fechaInicio,
        fechaFin = fechaFin,
        fechaFinOriginal = fechaFinOriginal,
        esPrueba = esPrueba,
        diasPruebaContratados = diasPrueba,
        periodo = periodo,
        beneficioTipo = beneficioTipo,
        beneficioValor = beneficioValor
    )

    @Test
    fun `sin contrato registrado no emite alerta`() {
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = null, ahoraMs = ahora)
        )
        assertNull(r)
    }

    @Test
    fun `dentro de la ventana de aviso emite el aviso preventivo`() {
        // Vence el 10, hoy es el 5 (faltan 5 días, dentro de la ventana de 7).
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = suscripcion(), esAdminODueno = true, ahoraMs = ahora)
        )
        assertEquals(TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D, r?.tipo)
        assertTrue(r!!.id.startsWith("AVISO_7D_"))
        // Flotante y con cierre automático: no se queda hasta que alguien lo toque.
        assertFalse(r.esPersistente)
        assertEquals(8, r.autoHideSegundos)
    }

    @Test
    fun `fuera de la ventana de aviso no emite alerta`() {
        // Vence el 20, hoy es el 5 (faltan 15 días): no hay aviso.
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = suscripcion(fechaFin = fecha(20)), esAdminODueno = true, ahoraMs = ahora)
        )
        assertNull(r)
    }

    @Test
    fun `suspendida no emite banner lo cubre el bloqueo de pantalla`() {
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = suscripcion(estado = "suspendida"), esAdminODueno = true, ahoraMs = ahora)
        )
        assertNull(r)
    }

    @Test
    fun `vencida no emite banner lo cubre el bloqueo de pantalla`() {
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = suscripcion(fechaFin = fecha(3)), esAdminODueno = true, ahoraMs = ahora)
        )
        assertNull(r)
    }

    @Test
    fun `comprobante observado tiene prioridad sobre el aviso de vencimiento`() {
        val pago = SelectorAlertas.PagoObservadoEntrada(
            documentoId = "sol123",
            estado = "OBSERVADO",
            mensajeBrixo = "Revisa el número de operación.",
            motivoObservacion = null,
            marcaTiempoMs = 1728100000000L
        )
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                pagoObservado = pago,
                suscripcion = suscripcion(),
                esAdminODueno = true,
                ahoraMs = ahora
            )
        )
        assertEquals(TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO, r?.tipo)
        assertEquals("PAGO_OBS_sol123_1728100000000", r?.id)
        assertEquals("Revisa el número de operación.", r?.mensaje)
    }

    @Test
    fun `alerta ya leida no se vuelve a mostrar`() {
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(),
                esAdminODueno = true,
                ahoraMs = ahora
            )
        )
        val id = r!!.id
        val segunda = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(),
                esAdminODueno = true,
                ahoraMs = ahora,
                leidasIds = setOf(id)
            )
        )
        assertNull(segunda)
    }

    @Test
    fun `aviso de vencimiento lo ve cualquier rol no solo el dueno`() {
        // Regla de experiencia del dueño: el personal en caja también debe estar al tanto.
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(suscripcion = suscripcion(), esAdminODueno = false, ahoraMs = ahora)
        )
        assertEquals(TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D, r?.tipo)
    }

    @Test
    fun `pago aprobado emite celebracion una sola vez`() {
        // Vence el 25 (lejos, sin preventivo): solo la celebración.
        val entrada = SelectorAlertas.Entrada(
            suscripcion = suscripcion(fechaFin = fecha(25)),
            esAdminODueno = false,
            ahoraMs = ahora,
            pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(
                documentoId = "sol_9",
                marcaTiempoMs = 777L,
                reportadoPorEmail = "caja@farmacia.pe"
            ),
            emailActual = "caja@farmacia.pe"
        )
        val r = SelectorAlertas.seleccionar(entrada)
        assertEquals(TipoAlertaSuscripcion.PAGO_EXITOSO, r?.tipo)
        assertEquals("PAGO_OK_sol_9_777", r?.id)
        assertEquals("sol_9", r?.referenciaId)
        val segunda = SelectorAlertas.seleccionar(entrada.copy(leidasIds = setOf("PAGO_OK_sol_9_777")))
        assertNull(segunda)
    }

    @Test
    fun `observado gana a preventivo y preventivo gana a aprobado`() {
        // Cambio de contrato aprobado (4.2): en ventana, el aviso va antes que
        // la celebración de un pago viejo para que lo urgente no quede tapado.
        // Preventivo presente (vence el 10) + aprobado: gana el preventivo.
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(),
                esAdminODueno = true,
                ahoraMs = ahora,
                pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(
                    documentoId = "sol_9",
                    marcaTiempoMs = 777L,
                    reportadoPorEmail = "caja@farmacia.pe"
                ),
                emailActual = "caja@farmacia.pe"
            )
        )
        assertEquals(TipoAlertaSuscripcion.AVISO_PREVENTIVO_7D, r?.tipo)
        // Y con observado también presente, gana el observado (es lo accionable).
        val r2 = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(),
                esAdminODueno = true,
                ahoraMs = ahora,
                pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(
                    documentoId = "sol_9",
                    marcaTiempoMs = 777L,
                    reportadoPorEmail = "caja@farmacia.pe"
                ),
                emailActual = "caja@farmacia.pe",
                pagoObservado = SelectorAlertas.PagoObservadoEntrada(
                    documentoId = "sol_8",
                    estado = "OBSERVADO",
                    mensajeBrixo = "Corrige",
                    motivoObservacion = null,
                    marcaTiempoMs = 666L
                )
            )
        )
        assertEquals(TipoAlertaSuscripcion.COMPROBANTE_OBSERVADO, r2?.tipo)
    }

    @Test
    fun `solo lo ve quien subio el comprobante aunque no sea dueno`() {
        val r = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(fechaFin = fecha(25)),
                esAdminODueno = false,
                ahoraMs = ahora,
                pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(
                    documentoId = "sol_9",
                    marcaTiempoMs = 777L,
                    reportadoPorEmail = "caja@farmacia.pe"
                ),
                emailActual = "caja@farmacia.pe"
            )
        )
        assertEquals(TipoAlertaSuscripcion.PAGO_EXITOSO, r?.tipo)
    }

    @Test
    fun `quien no lo subio no ve celebracion`() {
        // Otro correo en sesión: no sale nada.
        val ajeno = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(fechaFin = fecha(25)),
                esAdminODueno = true,
                ahoraMs = ahora,
                pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(
                    documentoId = "sol_9",
                    marcaTiempoMs = 777L,
                    reportadoPorEmail = "caja@farmacia.pe"
                ),
                emailActual = "dueno@farmacia.pe"
            )
        )
        assertNull(ajeno)
        // Sin correo registrado (documento viejo): tampoco se celebra.
        val sinCorreo = SelectorAlertas.seleccionar(
            SelectorAlertas.Entrada(
                suscripcion = suscripcion(fechaFin = fecha(25)),
                esAdminODueno = true,
                ahoraMs = ahora,
                pagoAprobado = SelectorAlertas.PagoAprobadoEntrada(documentoId = "sol_9", marcaTiempoMs = 777L),
                emailActual = "caja@farmacia.pe"
            )
        )
        assertNull(sinCorreo)
    }
}
