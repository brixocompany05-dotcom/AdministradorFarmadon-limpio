package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Candados del alta de personal: cuándo se puede intentar guardar según la red
 * en vivo y aviso cuando la sede elegida desaparece antes de guardar. Lista de
 * pendientes para el botón gris y salto a la primera pestaña con error.
 */
class UsuarioValidadorTest {

    @Test
    fun puedeIntentarGuardado_conectado_permite() {
        assertTrue(UsuarioValidador.puedeIntentarGuardado(NetworkStatus.CONECTADO))
    }

    @Test
    fun puedeIntentarGuardado_conexionLenta_permiteYFirebaseDecide() {
        assertTrue(UsuarioValidador.puedeIntentarGuardado(NetworkStatus.CONEXION_LENTA))
    }

    @Test
    fun puedeIntentarGuardado_degradada_permiteYFirebaseDecide() {
        assertTrue(UsuarioValidador.puedeIntentarGuardado(NetworkStatus.ESTADO_DEGRADADO))
    }

    @Test
    fun puedeIntentarGuardado_sinSalida_bloquea() {
        assertFalse(UsuarioValidador.puedeIntentarGuardado(NetworkStatus.SIN_SALIDA))
    }

    @Test
    fun puedeIntentarGuardado_desconectado_bloquea() {
        assertFalse(UsuarioValidador.puedeIntentarGuardado(NetworkStatus.DESCONECTADO))
    }

    @Test
    fun validarSedeSigueViva_sedePresente_noAdvierte() {
        val sedes = listOf(
            Sucursal(id = "s1", nombre = "Centro"),
            Sucursal(id = "s2", nombre = "Norte")
        )
        assertNull(UsuarioValidador.validarSedeSigueViva("s1", sedes))
    }

    @Test
    fun validarSedeSigueViva_sedeDesaparecida_advierteConSiguientePaso() {
        val sedes = listOf(Sucursal(id = "s2", nombre = "Norte"))
        assertEquals(
            "La sede elegida ya no existe. Elige otra sede para guardar.",
            UsuarioValidador.validarSedeSigueViva("s1", sedes)
        )
    }

    @Test
    fun validarSedeSigueViva_sedeEnBlanco_noOpina() {
        val sedes = listOf(Sucursal(id = "s1", nombre = "Centro"))
        assertNull(UsuarioValidador.validarSedeSigueViva("", sedes))
    }

    @Test
    fun validarSedeSigueViva_itinerante_noOpina() {
        val sedes = listOf(Sucursal(id = "s1", nombre = "Centro"))
        assertNull(UsuarioValidador.validarSedeSigueViva("todas", sedes))
    }

    @Test
    fun validarSedeSigueViva_listaVacia_noOpina() {
        assertNull(UsuarioValidador.validarSedeSigueViva("s1", emptyList()))
    }

    @Test
    fun pendientesParaGuardar_formularioFrescoCreacion_listaSieteEnOrden() {
        val pendientes = UsuarioValidador.pendientesParaGuardar(
            UsuariosUiState(esModoCreacion = true)
        )
        assertEquals(
            listOf("Nombre", "DNI", "Teléfono", "Correo", "Rol", "Sede", "Clave"),
            pendientes.map { it.texto }
        )
        assertEquals(
            listOf(0, 0, 0, 0, 1, 1, 2),
            pendientes.map { it.pestana }
        )
    }

    @Test
    fun pendientesParaGuardar_soloFaltaCorreo_unPendiente() {
        val pendientes = UsuarioValidador.pendientesParaGuardar(
            UsuariosUiState(
                esModoCreacion = true,
                formNombre = "Juan Perez",
                formDni = "12345678",
                formTelefono = "999888777",
                formEmail = "",
                formPassword = "secreta1",
                formRolId = "cajero",
                formSucursalId = "s1"
            )
        )
        assertEquals(1, pendientes.size)
        assertEquals("Correo", pendientes.first().texto)
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, pendientes.first().pestana)
    }

    @Test
    fun pendientesParaGuardar_edicionMasErrorActivo_uneYOrdena() {
        val pendientes = UsuarioValidador.pendientesParaGuardar(
            UsuariosUiState(
                esModoCreacion = false,
                formNombre = "Juan Perez",
                formDni = "12345678",
                formTelefono = "999888777",
                formEmail = "",
                formRolId = "cajero",
                formSucursalId = "s1",
                formErrores = mapOf("sucursal" to "La sede elegida ya no existe.")
            )
        )
        assertEquals(
            listOf("Correo", "Sede"),
            pendientes.map { it.texto }
        )
        assertEquals(
            listOf(PestanasUsuarioFormulario.IDENTIDAD, PestanasUsuarioFormulario.ACCESO),
            pendientes.map { it.pestana }
        )
    }

    @Test
    fun primeraPestanaConError_variosErrores_devuelveLaPrimera() {
        assertEquals(
            PestanasUsuarioFormulario.IDENTIDAD,
            UsuarioValidador.primeraPestanaConError(mapOf("password" to "x", "nombre" to "y"))
        )
    }

    @Test
    fun primeraPestanaConError_soloClave_devuelveSeguridad() {
        assertEquals(
            PestanasUsuarioFormulario.SEGURIDAD,
            UsuarioValidador.primeraPestanaConError(mapOf("password" to "x"))
        )
    }

    @Test
    fun primeraPestanaConError_soloSede_devuelveAcceso() {
        assertEquals(
            PestanasUsuarioFormulario.ACCESO,
            UsuarioValidador.primeraPestanaConError(mapOf("sucursal" to "x"))
        )
    }

    @Test
    fun primeraPestanaConError_sinErrores_devuelveNull() {
        assertNull(UsuarioValidador.primeraPestanaConError(emptyMap()))
    }

    @Test
    fun pestanaDeCampo_cadaCampo_mapeaSuPestana() {
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, UsuarioValidador.pestanaDeCampo("nombre"))
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, UsuarioValidador.pestanaDeCampo("dni"))
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, UsuarioValidador.pestanaDeCampo("telefono"))
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, UsuarioValidador.pestanaDeCampo("email"))
        assertEquals(PestanasUsuarioFormulario.ACCESO, UsuarioValidador.pestanaDeCampo("rol"))
        assertEquals(PestanasUsuarioFormulario.ACCESO, UsuarioValidador.pestanaDeCampo("sucursal"))
        assertEquals(PestanasUsuarioFormulario.SEGURIDAD, UsuarioValidador.pestanaDeCampo("password"))
    }

    @Test
    fun pestanaDeCampo_claveDesconocida_caeEnPrimeraPestana() {
        assertEquals(PestanasUsuarioFormulario.IDENTIDAD, UsuarioValidador.pestanaDeCampo("otro"))
    }

    // Liberación BRIXO (14/10): DNI y teléfono de bajas se pueden reusar,
    // el correo atado a una baja guía a recontratar.

    private val bajaArchivada = UsuarioFarmacia(
        id = "u-baja",
        dni = "12345678",
        telefono = "999888777",
        email = "baja@farmacia.com",
        dadoDeBaja = true
    )

    private val activo = UsuarioFarmacia(
        id = "u-activo",
        dni = "87654321",
        telefono = "911222333",
        email = "activo@farmacia.com",
        dadoDeBaja = false
    )

    @Test
    fun buscarDuplicadoDni_dniSoloEnBaja_permiteReusar() {
        assertNull(UsuarioValidador.buscarDuplicadoDni("12345678", "", listOf(bajaArchivada, activo)))
    }

    @Test
    fun buscarDuplicadoDni_dniEnActivo_bloquea() {
        assertEquals(
            "Ya existe un usuario registrado con este DNI",
            UsuarioValidador.buscarDuplicadoDni("87654321", "", listOf(bajaArchivada, activo))
        )
    }

    @Test
    fun buscarDuplicadoTelefono_telSoloEnBaja_permiteReusar() {
        assertNull(UsuarioValidador.buscarDuplicadoTelefono("999888777", "", listOf(bajaArchivada, activo)))
    }

    @Test
    fun buscarDuplicadoTelefono_telEnActivo_bloquea() {
        assertEquals(
            "Este teléfono ya está registrado con otro usuario",
            UsuarioValidador.buscarDuplicadoTelefono("911222333", "", listOf(bajaArchivada, activo))
        )
    }

    @Test
    fun buscarDuplicadoEmail_correoSoloEnBaja_guiaARecontratar() {
        assertEquals(
            "Ese correo sigue atado a una cuenta dada de baja. Recontrata esa ficha o usa otro correo.",
            UsuarioValidador.buscarDuplicadoEmail("baja@farmacia.com", "", listOf(bajaArchivada, activo))
        )
    }

    @Test
    fun buscarDuplicadoEmail_correoEnActivo_bloquea() {
        assertEquals(
            "Ya existe un usuario registrado con este correo",
            UsuarioValidador.buscarDuplicadoEmail("activo@farmacia.com", "", listOf(bajaArchivada, activo))
        )
    }

    @Test
    fun buscarDuplicadoEmail_activoYBajaConMismoCorreo_ganaElActivo() {
        val bajaMismoCorreo = bajaArchivada.copy(id = "u-baja2", email = "activo@farmacia.com")
        assertEquals(
            "Ya existe un usuario registrado con este correo",
            UsuarioValidador.buscarDuplicadoEmail("activo@farmacia.com", "", listOf(bajaMismoCorreo, activo))
        )
    }

    @Test
    fun revalidarDuplicadosEnTiempoReal_bajaNoBloqueaDniNiTel_peroGuiaCorreo() {
        val errores = UsuarioValidador.revalidarDuplicadosEnTiempoReal(
            UsuariosUiState(
                formDni = "12345678",
                formTelefono = "999888777",
                formEmail = "baja@farmacia.com",
                usuarios = listOf(bajaArchivada, activo)
            )
        )
        assertFalse(errores.containsKey("dni"))
        assertFalse(errores.containsKey("telefono"))
        assertEquals(
            "Ese correo sigue atado a una cuenta dada de baja. Recontrata esa ficha o usa otro correo.",
            errores["email"]
        )
    }

    @Test
    fun esEmailValido_correoNormal_acepta() {
        assertTrue(UsuarioValidador.esEmailValido("ana@farmacia.com"))
    }

    @Test
    fun esEmailValido_sinArrobaOCola_rechaza() {
        assertFalse(UsuarioValidador.esEmailValido("anaenfarmacia.com"))
        assertFalse(UsuarioValidador.esEmailValido("ana@farmacia"))
        assertFalse(UsuarioValidador.esEmailValido(""))
    }

    @Test
    fun validarDniBasico_vacioYCorto_avisaConMensajeUnico() {
        assertEquals("El DNI o documento es obligatorio", UsuarioValidador.validarDniBasico(""))
        assertEquals("El documento debe tener al menos 6 dígitos", UsuarioValidador.validarDniBasico("123"))
        assertNull(UsuarioValidador.validarDniBasico("12345678"))
    }

    @Test
    fun validarTelefonoBasico_vacio_avisaConMensajeUnico() {
        assertEquals("El teléfono móvil es obligatorio", UsuarioValidador.validarTelefonoBasico(""))
        assertNull(UsuarioValidador.validarTelefonoBasico("999888777"))
    }

    @Test
    fun validarEmailBasico_vacioYMalFormato_avisaConMensajeUnico() {
        assertEquals(
            "El correo electrónico es obligatorio para el acceso",
            UsuarioValidador.validarEmailBasico("")
        )
        assertEquals(
            "Ingresa un correo válido (ej. usuario@gmail.com)",
            UsuarioValidador.validarEmailBasico("anaenfarmacia")
        )
        assertNull(UsuarioValidador.validarEmailBasico("ana@farmacia.com"))
    }

    @Test
    fun validarPasswordCreacion_vaciaYCorta_avisaConMensajeUnico() {
        assertEquals(
            "Define una contraseña de acceso para el colaborador",
            UsuarioValidador.validarPasswordCreacion("")
        )
        assertEquals(
            "La contraseña debe tener al menos 6 caracteres",
            UsuarioValidador.validarPasswordCreacion("123")
        )
        assertNull(UsuarioValidador.validarPasswordCreacion("clave12"))
    }

    @Test
    fun validarFormulario_creacionVacia_pideCadaObligatorio() {
        val errores = UsuarioValidador.validarFormulario(
            UsuariosUiState(esModoCreacion = true, formSucursalId = "")
        )
        assertEquals("El nombre y apellidos son obligatorios", errores["nombre"])
        assertEquals("El DNI o documento es obligatorio", errores["dni"])
        assertEquals("El teléfono móvil es obligatorio", errores["telefono"])
        assertEquals("El correo electrónico es obligatorio para el acceso", errores["email"])
        assertEquals("Define una contraseña de acceso para el colaborador", errores["password"])
        assertEquals("Selecciona un rol para el colaborador", errores["rol"])
        assertEquals("Asigna una sede al colaborador", errores["sucursal"])
    }

    @Test
    fun validarFormulario_emailMalFormato_pideCorreoValido() {
        val errores = UsuarioValidador.validarFormulario(
            UsuariosUiState(
                esModoCreacion = true,
                formNombre = "Ana Perez",
                formDni = "12345678",
                formTelefono = "999888777",
                formEmail = "anaenfarmacia",
                formPassword = "clave12",
                formRolId = "cajero",
                formSucursalId = "s1"
            )
        )
        assertEquals("Ingresa un correo válido (ej. usuario@gmail.com)", errores["email"])
    }
}
