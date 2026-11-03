package com.app.administradorfarmadon.configuracion.sucursales.logica

import com.app.administradorfarmadon.configuracion.sucursales.datos.ManejoPersonalEliminacion
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SucursalValidadorTest {

    private val sedeExistente = Sucursal(
        id = "sede-1",
        nombre = "Sede Norte",
        direccion = "Av. Lima 123"
    )

    private fun estadoCreacion(
        nombre: String = "Sede Sur Nueva",
        direccion: String = "Av. Arequipa 456",
        telefono: String = "987654321",
        responsable: String = "Ana Pérez",
        latitud: Double? = -12.0,
        longitud: Double? = -77.0,
        pagos: Set<String> = setOf("efectivo"),
        sucursales: List<Sucursal> = listOf(sedeExistente)
    ) = SucursalesUiState(
        esModoCreacion = true,
        sucursales = sucursales,
        formNombre = nombre,
        formDireccion = direccion,
        formTelefono = telefono,
        formResponsable = responsable,
        formLatitud = latitud,
        formLongitud = longitud,
        formPagosSeleccionados = pagos
    )

    @Test
    fun clavesDelPaso_reparteCamposSinTraslape() {
        assertEquals(setOf("nombre", "telefono", "responsable"), SucursalValidador.clavesDelPaso(1))
        assertEquals(setOf("direccion"), SucursalValidador.clavesDelPaso(2))
        assertEquals(setOf("pagos"), SucursalValidador.clavesDelPaso(3))
    }

    @Test
    fun validarPaso_devuelveSoloErroresDeEsePaso() {
        val state = estadoCreacion(nombre = "AB", direccion = "Av. Lima 123", pagos = emptySet())

        assertEquals(setOf("nombre"), SucursalValidador.validarPaso(state, 1).keys)
        assertEquals(setOf("direccion"), SucursalValidador.validarPaso(state, 2).keys)
        assertEquals(setOf("pagos"), SucursalValidador.validarPaso(state, 3).keys)
    }

    @Test
    fun validarPaso_pasoLimpioPasaAunqueOtroPasoFalle() {
        val state = estadoCreacion(direccion = "Av. Lima 123", pagos = emptySet())

        assertTrue(SucursalValidador.validarPaso(state, 1).isEmpty())
    }

    @Test
    fun escenarioBug_telefonoCortoNoBlanco_loAtrapaElPaso1() {
        // 6 dígitos sí pasa el "no vacío" del botón Siguiente, pero no la regla.
        val state = estadoCreacion(telefono = "123456")

        val errores = SucursalValidador.validarPaso(state, 1)

        assertEquals("Ingresa un número de contacto válido (mínimo 7 dígitos)", errores["telefono"])
    }

    @Test
    fun escenarioBug_direccionDuplicada_loAtrapaElPaso2() {
        val state = estadoCreacion(direccion = "av. lima 123")

        val errores = SucursalValidador.validarPaso(state, 2)

        assertEquals("Ya tienes una sede registrada en esta misma dirección", errores["direccion"])
    }

    @Test
    fun pasoDelPrimerError_regresaAlPasoMasTempranoConFalla() {
        assertEquals(1, SucursalValidador.pasoDelPrimerError(mapOf("telefono" to "x", "direccion" to "y")))
        assertEquals(1, SucursalValidador.pasoDelPrimerError(mapOf("nombre" to "x", "pagos" to "y")))
        assertEquals(2, SucursalValidador.pasoDelPrimerError(mapOf("direccion" to "x", "pagos" to "y")))
        assertEquals(2, SucursalValidador.pasoDelPrimerError(mapOf("direccion" to "x")))
        assertEquals(3, SucursalValidador.pasoDelPrimerError(mapOf("pagos" to "x")))
    }

    @Test
    fun sugerirSiguienteCodigo_maximoMasUno() {
        val sedes = listOf(
            sedeExistente.copy(id = "s1", codigoInterno = "SEDE-01"),
            sedeExistente.copy(id = "s2", nombre = "Otra", direccion = "Otra 1", codigoInterno = "SEDE-02")
        )

        assertEquals("SEDE-03", SucursalValidador.sugerirSiguienteCodigo(sedes))
    }

    @Test
    fun sugerirSiguienteCodigo_sinSedes_nuncaEsSEDE01() {
        assertEquals("SEDE-02", SucursalValidador.sugerirSiguienteCodigo(emptyList()))
    }

    @Test
    fun idsSedeDestino_bajaTotal_sinDestinos() {
        assertTrue(
            SucursalValidador.idsSedeDestino(ManejoPersonalEliminacion.EliminarTodos, listOf("ana", "pepe")).isEmpty()
        )
    }

    @Test
    fun idsSedeDestino_todosIgual_devuelveLaSede() {
        val manejo = ManejoPersonalEliminacion.ReubicarTodos("principal", "Sede Principal")

        assertEquals(setOf("principal"), SucursalValidador.idsSedeDestino(manejo, listOf("ana")))
    }

    @Test
    fun idsSedeDestino_itineranteYBlancos_noSonDocumentos() {
        assertTrue(
            SucursalValidador.idsSedeDestino(
                ManejoPersonalEliminacion.ReubicarTodos("todas", "Itinerante"), listOf("ana")
            ).isEmpty()
        )
        assertTrue(
            SucursalValidador.idsSedeDestino(
                ManejoPersonalEliminacion.ReubicarTodos("  ", "X"), listOf("ana")
            ).isEmpty()
        )
        assertTrue(
            SucursalValidador.idsSedeDestino(
                ManejoPersonalEliminacion.ReubicarIndividual(mapOf("ana" to Pair("todas", "Itinerante"))),
                listOf("ana")
            ).isEmpty()
        )
    }

    @Test
    fun idsSedeDestino_individual_mezclaYRespaldoPrincipal() {
        val manejo = ManejoPersonalEliminacion.ReubicarIndividual(
            mapOf("ana" to Pair("sur", "Sucursal Sur"))
        )

        assertEquals(setOf("sur", "principal"), SucursalValidador.idsSedeDestino(manejo, listOf("ana", "pepe")))
    }

    @Test
    fun mensajeExitoEliminacion_todosIgual_cuentaYDestino() {
        val texto = SucursalValidador.mensajeExitoEliminacion(
            "Sucursal Norte",
            ManejoPersonalEliminacion.ReubicarTodos("principal", "Sede Principal"),
            2
        )

        assertEquals("«Sucursal Norte» eliminada. 2 colaboradores reubicados en Sede Principal.", texto)
    }

    @Test
    fun mensajeExitoEliminacion_bajaTotal_enPluralYSingular() {
        assertEquals(
            "«Sucursal Norte» eliminada. 2 colaboradores dados de baja.",
            SucursalValidador.mensajeExitoEliminacion(
                "Sucursal Norte", ManejoPersonalEliminacion.EliminarTodos, 2
            )
        )
        assertEquals(
            "«Sucursal Norte» eliminada. 1 colaborador dado de baja.",
            SucursalValidador.mensajeExitoEliminacion(
                "Sucursal Norte", ManejoPersonalEliminacion.EliminarTodos, 1
            )
        )
    }

    @Test
    fun mensajeExitoEliminacion_individual_resumeSinListaLarga() {
        val texto = SucursalValidador.mensajeExitoEliminacion(
            "Sucursal Norte",
            ManejoPersonalEliminacion.ReubicarIndividual(mapOf("ana" to Pair("sur", "Sucursal Sur"))),
            3
        )

        assertEquals("«Sucursal Norte» eliminada. 3 colaboradores reubicados en sus nuevas sedes.", texto)
    }

    @Test
    fun mensajeExitoEliminacion_sinPersonal_soloLaSede() {
        val texto = SucursalValidador.mensajeExitoEliminacion(
            "Sucursal Norte",
            ManejoPersonalEliminacion.ReubicarTodos("todas", "Todas las Sedes (Itinerante)"),
            0
        )

        assertEquals("«Sucursal Norte» eliminada.", texto)
    }
}
