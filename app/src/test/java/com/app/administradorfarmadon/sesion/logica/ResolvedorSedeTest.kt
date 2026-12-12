package com.app.administradorfarmadon.sesion.logica

import com.app.administradorfarmadon.compartido.logica.PermisoSede
import org.junit.Assert.*
import org.junit.Test

/**
 * Pruebas de la REGLA ÚNICA de sede (JVM puro, sin Firebase ni teléfono).
 * Cada caso es un camino de la regla del dueño: qué se espera que pase al entrar.
 */
class ResolvedorSedeTest {

    private val principal = ResolvedorSede.SedeViva("principal", "Sede Principal", esPrincipal = true)
    private val norte = ResolvedorSede.SedeViva("norte", "Sede Norte", esPrincipal = false)
    private val sur = ResolvedorSede.SedeViva("sur", "Sede Sur", esPrincipal = false)

    private fun entrada(
        sedeAsignadaId: String = "",
        esDueno: Boolean = false,
        planPermiteMultiSede: Boolean = false,
        planLeido: Boolean = true,
        sedesActivas: List<ResolvedorSede.SedeViva> = listOf(principal),
        sedesLeidas: Boolean = true,
        ultimaSedeNubeId: String = "",
        nombreUltimaSedeCerrada: String = "",
        sedesInactivas: List<ResolvedorSede.SedeViva> = emptyList()
    ) = ResolvedorSede.Entrada(
        sedeAsignadaId = sedeAsignadaId,
        esDueno = esDueno,
        planPermiteMultiSede = planPermiteMultiSede,
        planLeido = planLeido,
        sedesActivas = sedesActivas,
        sedesLeidas = sedesLeidas,
        ultimaSedeNubeId = ultimaSedeNubeId,
        nombreUltimaSedeCerrada = nombreUltimaSedeCerrada,
        sedesInactivas = sedesInactivas
    )

    // ── Sede fija: siempre su sede, nunca otra ──

    @Test
    fun `sede fija entra a su sede aunque existan otras`() {
        val d = ResolvedorSede.resolver(
            entrada(sedeAsignadaId = "norte", sedesActivas = listOf(principal, norte, sur))
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertEquals("norte", (d as ResolvedorSede.Destino.Entrar).sucursalId)
        assertNull(d.aviso)
    }

    @Test
    fun `sede fija cerrada NO se mueve a otra sede en silencio`() {
        // Su ficha sigue diciendo "norte" pero la sede ya no está en las activas.
        val d = ResolvedorSede.resolver(
            entrada(sedeAsignadaId = "norte", sedesActivas = listOf(principal, sur))
        )
        assertTrue("Una sede fija cerrada no debe reubicarse sola", d is ResolvedorSede.Destino.SedeCerrada)
    }

    // ── Itinerante: su última sede de la nube ──

    @Test
    fun `itinerante entra a su ultima sede viva sin aviso`() {
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "todas",
                planPermiteMultiSede = true,
                sedesActivas = listOf(principal, norte, sur),
                ultimaSedeNubeId = "sur"
            )
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertEquals("sur", (d as ResolvedorSede.Destino.Entrar).sucursalId)
        assertNull(d.aviso)
    }

    @Test
    fun `itinerante con ultima sede cerrada entra a principal AVISANDO`() {
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "todas",
                planPermiteMultiSede = true,
                sedesActivas = listOf(principal, sur),
                ultimaSedeNubeId = "norte",
                nombreUltimaSedeCerrada = "Sede Norte"
            )
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        val e = d as ResolvedorSede.Destino.Entrar
        assertEquals("principal", e.sucursalId)
        assertNotNull("Debe avisar que su última sede cerró", e.aviso)
        val aviso = requireNotNull(e.aviso)
        assertTrue(aviso.contains("Sede Norte"))
        assertTrue(aviso.contains("Sede Principal"))
    }

    @Test
    fun `itinerante sin ultima sede entra a principal sin inventar aviso`() {
        val d = ResolvedorSede.resolver(
            entrada(sedeAsignadaId = "todas", planPermiteMultiSede = true, sedesActivas = listOf(principal, sur))
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        val e = d as ResolvedorSede.Destino.Entrar
        assertEquals("principal", e.sucursalId)
        assertNull(e.aviso)
    }

    @Test
    fun `una sola sede existente entra a esa sin problemas`() {
        val d = ResolvedorSede.resolver(
            entrada(sedeAsignadaId = "todas", planPermiteMultiSede = false, sedesActivas = listOf(principal))
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertEquals("principal", (d as ResolvedorSede.Destino.Entrar).sucursalId)
    }

    // ── Dueño: se respeta su sello, no se degrada ──

    @Test
    fun `dueno sin sede en ficha entra a su ultima sede viva`() {
        val d = ResolvedorSede.resolver(
            entrada(
                esDueno = true,
                planPermiteMultiSede = true,
                sedesActivas = listOf(principal, norte),
                ultimaSedeNubeId = "norte"
            )
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertEquals("norte", (d as ResolvedorSede.Destino.Entrar).sucursalId)
    }

    // ── Sin prueba del servidor: NO se inventa destino ──

    @Test
    fun `sin poder leer el plan NO entra a ninguna sede`() {
        val d = ResolvedorSede.resolver(entrada(planLeido = false))
        assertEquals(ResolvedorSede.Destino.NoVerificable, d)
    }

    @Test
    fun `sin poder leer las sedes NO entra a ninguna sede`() {
        val d = ResolvedorSede.resolver(entrada(sedesLeidas = false))
        assertEquals(ResolvedorSede.Destino.NoVerificable, d)
    }

    @Test
    fun `farmacia sin sedes NO se reintenta indefinidamente`() {
        val d = ResolvedorSede.resolver(entrada(sedesActivas = emptyList()))
        assertEquals(ResolvedorSede.Destino.SinSedes, d)
    }

    // ── La regla del plan: el tope manda, el nombre no ──

    @Test
    fun `el tope contratado decide el multisede, no el nombre del plan`() {
        assertTrue(PermisoSede.permiteMultiSede(mapOf("maxSucursalesAlContratar" to 3L)))
        assertTrue(PermisoSede.permiteMultiSede(mapOf("maxSucursalesAlContratar" to "3")))
        assertTrue(PermisoSede.permiteMultiSede(mapOf("maxSucursales" to 2L)))
        assertFalse(PermisoSede.permiteMultiSede(mapOf("maxSucursalesAlContratar" to 1L)))
        assertFalse("Sin dato, fail-closed a una sede", PermisoSede.permiteMultiSede(emptyMap()))
        assertFalse(PermisoSede.permiteMultiSede(null))
    }

    // ── Itinerancia: UNA sola regla para login y sesión (punto 5) ──

    @Test
    fun `sede fija sin codigo de rol NO es itinerante`() {
        // El caso que la sesión abierta trataba mal: cajera de sede fija sin rolId.
        assertFalse(ResolvedorSede.esItinerante("norte", esDueno = false))
    }

    @Test
    fun `solo todas o el dueno son itinerantes`() {
        assertTrue(ResolvedorSede.esItinerante("todas", esDueno = false))
        assertTrue(ResolvedorSede.esItinerante("norte", esDueno = true))
        assertFalse(
            "Una ficha sin sede asignada no puede abrir cualquier sede",
            ResolvedorSede.esItinerante("", esDueno = false)
        )
    }

    @Test
    fun `sede fija sin rol confirmado sigue siendo de sede fija en el resolvedor`() {
        val d = ResolvedorSede.resolver(
            entrada(sedeAsignadaId = "norte", sedesActivas = listOf(principal, norte))
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertEquals("norte", (d as ResolvedorSede.Destino.Entrar).sucursalId)
    }

    // ── Mantenimiento temporal vs cierre definitivo ──

    @Test
    fun `sede fija en mantenimiento frena con calma, sin tono de cierre`() {
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "norte",
                sedesActivas = listOf(principal, sur),
                sedesInactivas = listOf(norte)
            )
        )
        assertTrue(d is ResolvedorSede.Destino.SedeEnMantenimiento)
        val m = d as ResolvedorSede.Destino.SedeEnMantenimiento
        assertEquals("Sede en mantenimiento temporal", m.titulo)
        assertTrue(m.mensaje.contains("Sede Norte"))
        assertTrue(m.mensaje.contains("volver a ingresar con normalidad"))
    }

    @Test
    fun `sede fija inexistente sigue siendo cierre definitivo`() {
        // No está ni en activas ni en inactivas: el documento ya no existe.
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "norte",
                sedesActivas = listOf(principal, sur),
                sedesInactivas = emptyList()
            )
        )
        assertTrue(d is ResolvedorSede.Destino.SedeCerrada)
        val c = d as ResolvedorSede.Destino.SedeCerrada
        assertEquals("Sede cerrada", c.titulo)
    }

    // ── Reubicación mientras estaba desconectada ──

    @Test
    fun `sede fija cambiada en la nube entra a la nueva AVISANDO una vez`() {
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "sur",
                sedesActivas = listOf(principal, norte, sur),
                ultimaSedeNubeId = "norte"
            )
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        val e = d as ResolvedorSede.Destino.Entrar
        assertEquals("sur", e.sucursalId)
        assertNotNull("Debe avisar que su sede asignada cambió", e.aviso)
        assertTrue(requireNotNull(e.aviso).contains("Sede Sur"))
    }

    @Test
    fun `sede fija sin cambios entra en silencio`() {
        val d = ResolvedorSede.resolver(
            entrada(
                sedeAsignadaId = "norte",
                sedesActivas = listOf(principal, norte, sur),
                ultimaSedeNubeId = "norte"
            )
        )
        assertTrue(d is ResolvedorSede.Destino.Entrar)
        assertNull((d as ResolvedorSede.Destino.Entrar).aviso)
    }
}
