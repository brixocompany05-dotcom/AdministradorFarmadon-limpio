package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cambios sin guardar del expediente de personal: la ficha archivada abierta
 * siempre trae pendiente (la reactivación misma) y el acceso no ensucia el
 * formulario (se mueve por su puerta con confirmación).
 */
class UsuariosUiStateTest {

    private val activa = UsuarioFarmacia(
        id = "u1",
        nombre = "Ana Perez",
        dni = "12345678",
        telefono = "999888777",
        email = "ana@farmacia.com",
        rolId = "cajero",
        sucursalId = "s1",
        acceso = true,
        dadoDeBaja = false
    )

    private fun estadoLimpioSobre(usuario: UsuarioFarmacia) = UsuariosUiState(
        usuarioSeleccionado = usuario,
        formNombre = usuario.nombre,
        formDni = usuario.dni,
        formTelefono = usuario.telefono,
        formEmail = usuario.email,
        formRolId = usuario.rolId,
        formSucursalId = usuario.sucursalId,
        formAcceso = usuario.acceso,
        formPermisosModulos = usuario.permisosModulos
    )

    @Test
    fun hayCambiosSinGuardar_fichaDeBajaAbierta_reportaPendiente() {
        val baja = activa.copy(dadoDeBaja = true, acceso = false)
        assertTrue(estadoLimpioSobre(baja).hayCambiosSinGuardar)
    }

    @Test
    fun hayCambiosSinGuardar_soloAccesoDistinto_noEnsucia() {
        val estado = estadoLimpioSobre(activa).copy(formAcceso = false)
        assertFalse(estado.hayCambiosSinGuardar)
    }

    @Test
    fun hayCambiosSinGuardar_nombreDistinto_reportaPendiente() {
        val estado = estadoLimpioSobre(activa).copy(formNombre = "Ana Perez Lopez")
        assertTrue(estado.hayCambiosSinGuardar)
    }

    @Test
    fun hayCambiosSinGuardar_formularioIgual_noReporta() {
        assertFalse(estadoLimpioSobre(activa).hayCambiosSinGuardar)
    }
}
