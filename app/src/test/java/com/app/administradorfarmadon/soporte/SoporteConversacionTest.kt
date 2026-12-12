package com.app.administradorfarmadon.soporte

import com.app.administradorfarmadon.soporte.datos.SoporteRepository
import com.app.administradorfarmadon.soporte.modelo.MensajeSoporte
import com.app.administradorfarmadon.soporte.modelo.SoporteAsignacion
import com.app.administradorfarmadon.soporte.modelo.SoporteCategorias
import com.app.administradorfarmadon.soporte.modelo.SoporteEstado
import com.app.administradorfarmadon.soporte.modelo.SoporteTicket
import com.app.administradorfarmadon.soporte.modelo.combinarHistorialSoporte
import com.app.administradorfarmadon.soporte.modelo.debeIgnorarDobleEnvio
import com.app.administradorfarmadon.soporte.modelo.textoCabeceraAgente
import com.app.administradorfarmadon.soporte.modelo.textoEventoSistemaVisible
import com.app.administradorfarmadon.soporte.ui.componentes.textoEstadoEnvioSoporte
import java.io.IOException
import org.junit.Assert.*
import org.junit.Test

/**
 * Blindaje puro del módulo Soporte (sin Firebase):
 * estados, cierre irreversible, categorías, orden e idempotencia.
 */
class SoporteConversacionTest {

    @Test
    fun `estados legacy se normalizan sin romper tickets viejos`() {
        assertEquals(SoporteEstado.OPEN, SoporteEstado.normalizar("ABIERTO"))
        assertEquals(SoporteEstado.IN_PROGRESS, SoporteEstado.normalizar("EN_PROCESO"))
        assertEquals(SoporteEstado.RESOLVED, SoporteEstado.normalizar("RESUELTO"))
        assertEquals(SoporteEstado.CLOSED, SoporteEstado.normalizar("CLOSED"))
        assertEquals(SoporteEstado.OPEN, SoporteEstado.normalizar(null))
    }

    @Test
    fun `CLOSED y RESUELTO bloquean escritura, el resto permite`() {
        assertFalse(SoporteTicket(estado = "CLOSED").puedeEscribir)
        assertFalse(SoporteTicket(estado = "RESUELTO").puedeEscribir)
        assertFalse(SoporteTicket(estado = "RESOLVED").puedeEscribir)
        assertTrue(SoporteTicket(estado = "OPEN").puedeEscribir)
        assertTrue(SoporteTicket(estado = "WAITING_CUSTOMER").puedeEscribir)
        assertTrue(SoporteTicket(estado = "WAITING_BRIXO").puedeEscribir)
        assertTrue(SoporteTicket(estado = "ABIERTO").puedeEscribir)
    }

    @Test
    fun `categorias oficiales tienen etiqueta humana`() {
        assertEquals("Caja", SoporteCategorias.etiqueta("CAJA"))
        assertEquals("Facturación electrónica", SoporteCategorias.etiqueta("FACTURACION_ELECTRONICA"))
        assertEquals("Inventario", SoporteCategorias.etiqueta("INVENTARIO_STOCK"))
        assertEquals("Otro", SoporteCategorias.etiqueta("LOQUESEA"))
    }

    @Test
    fun `mensajes se deduplican por clientMessageId y se ordenan determinista`() {
        val ticket = SoporteTicket(
            id = "tk_1",
            descripcion = "No puedo cerrar caja",
            fechaMs = 1000L,
            mensajes = listOf(
                MensajeSoporte(id = "a", clientMessageId = "k1", texto = "Hola", fechaMs = 2000L),
                MensajeSoporte(id = "a-duplicado", clientMessageId = "k1", texto = "Hola", fechaMs = 2000L),
                MensajeSoporte(id = "b", clientMessageId = "k2", texto = "¿Qué mensaje aparece?", fechaMs = 1500L)
            )
        )
        val ordenados = ticket.obtenerTodosLosMensajes()
        // descripcion (1000) + k2 (1500) + k1 (2000). El duplicado k1 no aparece dos veces.
        assertEquals(3, ordenados.size)
        assertTrue(ordenados[0].fechaMs <= ordenados[1].fechaMs)
        assertTrue(ordenados[1].fechaMs <= ordenados[2].fechaMs)
        assertEquals(1, ordenados.count { it.clientMessageId == "k1" })
    }

    @Test
    fun `adjunto mayor a 10MB se rechaza con mensaje humano`() {
        val res = SoporteRepository.validarAdjuntoPuro("foto.png", 11L * 1024L * 1024L, "image/png")
        assertTrue(res.isFailure)
        assertTrue(res.exceptionOrNull()!!.message!!.contains("10 MB"))
    }

    @Test
    fun `adjunto con mime no permitido se rechaza`() {
        val res = SoporteRepository.validarAdjuntoPuro("app.exe", 1024L, "application/x-msdownload")
        assertTrue(res.isFailure)
    }

    @Test
    fun `el primer mensaje no se pinta dos veces cuando ya llego en vivo`() {
        val base = listOf(
            MensajeSoporte(id = "msg_init_tk1", clientMessageId = "", texto = "No puedo cerrar caja", fechaMs = 1000L),
            MensajeSoporte(id = "x", clientMessageId = "kx", texto = "Viejo", fechaMs = 500L)
        )
        val vivos = listOf(
            MensajeSoporte(id = "m1", clientMessageId = "k1", texto = "No puedo cerrar caja", fechaMs = 1000L, emisor = "FARMACIA")
        )
        val out = combinarHistorialSoporte(base, vivos, "No puedo cerrar caja", 1000L)
        assertEquals(2, out.size)
        assertTrue(out.none { it.id == "msg_init_tk1" })
    }

    @Test
    fun `sin asignacion no nombra agente y pide espera honesta`() {
        val t = SoporteTicket(estado = "OPEN", responsableAgenteId = "", responsableAgenteNombre = "")
        assertFalse(t.tieneAgenteAsignado)
        assertEquals("En cola", t.textoAtencion)
    }

    @Test
    fun `con asignacion basta con En atención, el quién vive en el chat`() {
        val t = SoporteTicket(
            estado = "IN_PROGRESS",
            responsableAgenteId = "ag1", responsableAgenteNombre = "Carlos",
            assignmentState = SoporteAsignacion.ASSIGNED
        )
        assertTrue(t.tieneAgenteAsignado)
        assertEquals("En atención", t.textoAtencion)
    }

    @Test
    fun `asignacion liberada vuelve a cola sin nombrar dueno anterior`() {
        val t = SoporteTicket(
            estado = "IN_PROGRESS",
            responsableAgenteId = "", responsableAgenteNombre = "",
            assignmentState = SoporteAsignacion.RELEASED
        )
        assertFalse(t.tieneAgenteAsignado)
        assertEquals("En cola", t.textoAtencion)
    }

    @Test
    fun `optimista desaparece cuando el servidor lo confirma con la misma clave`() {
        val base = emptyList<MensajeSoporte>()
        val vivos = listOf(
            MensajeSoporte(id = "k1", clientMessageId = "k1", texto = "Hola", fechaMs = 1000L, estadoLectura = "ENTREGADO")
        )
        val optimistas = listOf(
            MensajeSoporte(id = "k1", clientMessageId = "k1", texto = "Hola", fechaMs = 1000L, estadoLectura = "ENVIANDO")
        )
        val out = combinarHistorialSoporte(base, vivos, "", 0L, optimistas)
        // Uno solo, y manda la copia del servidor (la verdad), no el borrador.
        assertEquals(1, out.size)
        assertEquals("Hola", out[0].texto)
        assertEquals("ENTREGADO", out[0].estadoLectura)
    }

    @Test
    fun `optimista fallido se queda visible hasta reintentar`() {
        val out = combinarHistorialSoporte(
            emptyList(), emptyList(), "", 0L,
            listOf(MensajeSoporte(id = "k9", clientMessageId = "k9", texto = "Ayuda", fechaMs = 1000L, estadoLectura = "ERROR"))
        )
        assertEquals(1, out.size)
        assertEquals("ERROR", out[0].estadoLectura)
    }

    @Test
    fun `mismo texto dos veces seguidas se ignora, distinto pasa`() {
        assertTrue(debeIgnorarDobleEnvio("hola", 1000L, "hola", 2000L))
        assertFalse(debeIgnorarDobleEnvio("hola", 1000L, "hola", 3000L))
        assertFalse(debeIgnorarDobleEnvio("hola", 1000L, "otra cosa", 1200L))
        assertFalse(debeIgnorarDobleEnvio(null, 0L, "hola", 1000L))
    }

    @Test
    fun `mensaje de cierre es veraz y guía al siguiente paso`() {
        assertTrue(SoporteRepository.ERROR_CONVERSACION_CERRADA.contains("cerrada"))
        assertTrue(SoporteRepository.ERROR_CONVERSACION_CERRADA.contains("nuevo"))
    }

    @Test
    fun `cola FIFO mantiene orden exacto de primero a ultimo aunque compartan fechaMs`() {
        val optimistas = listOf(
            MensajeSoporte(id = "cap_1000", clientMessageId = "cap_1000", texto = "Captura 3", fechaMs = 1000L, secuenciaLocal = 3L, estadoLectura = "EN_COLA"),
            MensajeSoporte(id = "msg_1000", clientMessageId = "msg_1000", texto = "Primero 1", fechaMs = 1000L, secuenciaLocal = 1L, estadoLectura = "EN_COLA"),
            MensajeSoporte(id = "msg_1001", clientMessageId = "msg_1001", texto = "Segundo 2", fechaMs = 1000L, secuenciaLocal = 2L, estadoLectura = "EN_COLA")
        )
        val out = combinarHistorialSoporte(emptyList(), emptyList(), "", 0L, optimistas)
        assertEquals(listOf("Primero 1", "Segundo 2", "Captura 3"), out.map { it.texto })
    }

    @Test
    fun `presencia y escribiendo solo aplican con ventana real reciente`() {
        val ahora = 100_000L
        val ticketActivo = SoporteTicket(
            agenteEnLinea = false,
            agenteUltimaActividadMs = ahora - 30_000L,
            agenteEscribiendoMs = ahora - 4_000L
        )
        val ticketExpirado = SoporteTicket(
            agenteEnLinea = false,
            agenteUltimaActividadMs = ahora - 180_000L,
            agenteEscribiendoMs = ahora - 15_000L
        )
        assertTrue(ticketActivo.estaAgenteEnLineaAhora(ahora))
        assertTrue(ticketActivo.estaAgenteEscribiendoAhora(ahora))
        assertFalse(ticketExpirado.estaAgenteEnLineaAhora(ahora))
        assertFalse(ticketExpirado.estaAgenteEscribiendoAhora(ahora))
    }

    @Test
    fun `clasificador de red distingue falla recuperable de error de negocio y estados visuales`() {
        assertTrue(SoporteRepository.esErrorRecuperableDeRed(IOException("network offline")))
        assertFalse(SoporteRepository.esErrorRecuperableDeRed(IllegalStateException("Conversación cerrada")))
        assertEquals("En cola", textoEstadoEnvioSoporte("EN_COLA"))
        assertEquals("Enviando…", textoEstadoEnvioSoporte("ENVIANDO"))
        assertEquals("Enviado", textoEstadoEnvioSoporte("ENTREGADO"))
        assertEquals("Visto", textoEstadoEnvioSoporte("LEIDO"))
    }

    @Test
    fun `cabecera y mensaje de toma muestran nombre del agente y nunca dicen esperando especialista si ya fue tomado`() {
        val asignadoConNombre = SoporteTicket(
            estado = SoporteEstado.IN_PROGRESS,
            responsableAgenteId = "ag_1",
            responsableAgenteNombre = "Brixocompany05",
            assignmentState = SoporteAsignacion.ASSIGNED
        )
        assertEquals(
            "Atiende: Brixocompany05 · En línea",
            textoCabeceraAgente(asignadoConNombre, agenteEnLinea = true, agenteEscribiendo = false)
        )

        val asignadoLegacySinNombre = asignadoConNombre.copy(responsableAgenteNombre = "")
        val cabeceraSinNombre = textoCabeceraAgente(asignadoLegacySinNombre, agenteEnLinea = true, agenteEscribiendo = false)
        assertFalse(cabeceraSinNombre.contains("Esperando especialista"))
        assertTrue(cabeceraSinNombre.startsWith("En atención"))

        val sinTomar = SoporteTicket(estado = SoporteEstado.OPEN, assignmentState = SoporteAsignacion.UNASSIGNED)
        assertEquals(
            "Esperando especialista",
            textoCabeceraAgente(sinTomar, agenteEnLinea = true, agenteEscribiendo = false)
        )

        val eventoSinNombre = MensajeSoporte(
            emisor = "SISTEMA",
            evento = "TAKE",
            texto = " ha tomado tu solicitud. Él será quien te atienda a partir de ahora."
        )
        assertEquals(
            "Brixocompany05 ha tomado tu solicitud. Él será quien te atienda a partir de ahora.",
            textoEventoSistemaVisible(eventoSinNombre, "Brixocompany05")
        )
    }

    @Test
    fun `mensaje con cita expone tieneCita y datos de referencia`() {
        val m = MensajeSoporte(
            id = "m2",
            texto = "Ese mismo era el error",
            replyToMessageId = "m1",
            replyToAutorNombre = "Brixocompany05",
            replyToTexto = "¿El cierre de caja de ayer?",
            replyToEmisor = "BRIXO"
        )
        assertTrue(m.tieneCita)
        assertEquals("m1", m.replyToMessageId)
        assertFalse(MensajeSoporte(id = "m3", texto = "Sin cita").tieneCita)
    }

    @Test
    fun `mensaje con acceso directo conserva ruta y etiqueta de navegacion`() {
        val m = MensajeSoporte(
            id = "m_nav",
            emisor = "BRIXO",
            texto = "Revisa tu estado en Mi Plan",
            accionRuta = "config_plan",
            accionEtiqueta = "Abrir Mi Plan"
        )
        assertEquals("config_plan", m.accionRuta)
        assertEquals("Abrir Mi Plan", m.accionEtiqueta)
    }

    @Test
    fun `liberar y resolver apagan presencia activa y muestran cabecera exacta sin contradiccion`() {
        val ahora = 500_000L
        val liberado = SoporteTicket(
            estado = SoporteEstado.IN_PROGRESS,
            assignmentState = SoporteAsignacion.RELEASED,
            responsableAgenteId = "",
            responsableAgenteNombre = "",
            agenteEnLinea = false
        )
        assertFalse(liberado.tieneAgenteAsignado)
        assertEquals(
            "Buscando otro especialista",
            textoCabeceraAgente(liberado, agenteEnLinea = true, agenteEscribiendo = true)
        )

        val resuelto = SoporteTicket(
            estado = SoporteEstado.RESOLVED,
            assignmentState = SoporteAsignacion.ASSIGNED,
            responsableAgenteId = "ag_1",
            responsableAgenteNombre = "Carlos",
            agenteEnLinea = true,
            agenteUltimaActividadMs = ahora
        )
        assertFalse(resuelto.tieneAgenteAsignado)
        assertFalse(resuelto.estaAgenteEnLineaAhora(ahora))
        assertEquals(
            "Resuelto · Atendió Carlos",
            textoCabeceraAgente(resuelto, agenteEnLinea = true, agenteEscribiendo = false)
        )

        val cerrado = resuelto.copy(estado = SoporteEstado.CLOSED)
        assertEquals(
            "Cerrado · Atendió Carlos",
            textoCabeceraAgente(cerrado, agenteEnLinea = true, agenteEscribiendo = false)
        )
    }
}

