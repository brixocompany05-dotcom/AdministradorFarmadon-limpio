package com.app.administradorfarmadon.configuracion.usuarios.logica

import com.app.administradorfarmadon.appconexioninternet.NetworkHealthMonitor
import com.app.administradorfarmadon.appconexioninternet.NetworkStatus
import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.configuracion.usuarios.datos.RolFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.datos.UsuarioFarmacia
import com.app.administradorfarmadon.modulos.domain.ModuloResuelto

data class UsuariosUiState(
    val usuarios: List<UsuarioFarmacia> = emptyList(),
    val roles: List<RolFarmacia> = emptyList(),
    val sucursales: List<Sucursal> = emptyList(),
    val usuarioSeleccionado: UsuarioFarmacia? = null,

    val filtroRol: String? = null,
    val busquedaQuery: String = "",
    val esModoCreacion: Boolean = false,
    val verDadasDeBaja: Boolean = false,

    val clienteId: String = "",
    val usuarioActualUid: String = "",

    val cargando: Boolean = true,
    val guardando: Boolean = false,
    val solicitandoClaveSoporte: Boolean = false,
    val solicitudClaveEnviadaEmail: String? = null,
    // Red en vivo (precedente: LoginUiState): el candado de guardado la consulta
    // antes de intentar cualquier escritura, para no crear claves huérfanas.
    val estadoRed: NetworkStatus = NetworkHealthMonitor.status.value,
    // Salto sugerido de pestaña (un solo uso): al fallar el guardado, la UI salta
    // a la primera pestaña con pendiente y luego lo consume. Null = sin sugerencia.
    val pestanaSugerida: Int? = null,
    val mostrarDialogoSuspender: Boolean = false,
    val mostrarDialogoEliminar: Boolean = false,
    val mostrarDialogoDescartar: Boolean = false,
    val motivoBaja: String = "",
    val pestanaActiva: Int = 0,
    val mensajeExito: String? = null,
    val mensajeError: String? = null,

    // Formulario reactivo
    val formNombre: String = "",
    val formDni: String = "",
    val formTelefono: String = "",
    val formEmail: String = "",
    val formPassword: String = "",
    val formRolId: String = "",
    val formRolNombre: String = "",
    val formSucursalId: String = "",
    val formSucursalNombre: String = "",
    val formAcceso: Boolean = true,
    val formErrores: Map<String, String> = emptyMap(),
    // Plan multi-sede (R1): "Todas las Sedes" solo existe si maxSucursales > 1.
    // Si el plan es 1 sede, el camino itinerante ni se ofrece (imposibilidad, no error).
    val planPermiteMultiSede: Boolean = false,
    // Herramientas del plan contratado (resueltas vivo)
    val herramientasPlan: List<ModuloResuelto> = emptyList(),
    val planNombre: String = "",
    val cargandoHerramientas: Boolean = true,
    // Verdad honesta: si la lectura del plan fallo, no es lo mismo que "no contrato nada" (R3)
    val errorHerramientas: Boolean = false,
    // Selector por usuario: qué módulos opera este usuario (solo los del plan)
    val formPermisosModulos: Map<String, Boolean> = emptyMap(),
    // Permisos especiales de Configuración y dinero (ver PermisosEspeciales)
    val formPermisosEspeciales: Map<String, Boolean> = emptyMap()
) {
    val totalUsuarios: Int get() = usuarios.count { !it.dadoDeBaja }
    val totalDadasDeBaja: Int get() = usuarios.count { it.dadoDeBaja }

    val usuariosFiltrados: List<UsuarioFarmacia>
        get() {
            // Pestaña DADOS DE BAJA: solo sellados. Resto: la lista activa de siempre.
            val base = if (verDadasDeBaja) {
                usuarios.filter { it.dadoDeBaja }
            } else {
                usuarios.filter { !it.dadoDeBaja }
            }
            return base.filter { u ->
                val coincideRol = verDadasDeBaja || filtroRol == null ||
                        u.rolNombre.equals(filtroRol, ignoreCase = true) || u.rolId == filtroRol
                val coincideTexto = busquedaQuery.isBlank() ||
                        u.nombre.contains(busquedaQuery, ignoreCase = true) ||
                        u.dni.contains(busquedaQuery) ||
                        u.sucursalNombre.contains(busquedaQuery, ignoreCase = true)
                coincideRol && coincideTexto
            }
        }

    val hayCambiosSinGuardar: Boolean
        get() {
            return if (esModoCreacion) {
                formNombre.trim().isNotBlank() ||
                formDni.trim().isNotBlank() ||
                formTelefono.trim().isNotBlank() ||
                formEmail.trim().isNotBlank() ||
                formPassword.isNotBlank() ||
                (formPermisosModulos.isNotEmpty() && formPermisosModulos.any { it.value == false })
            } else {
                val u = usuarioSeleccionado ?: return false
                // Ficha archivada abierta = recontratación pendiente: siempre
                // hay algo sin guardar (la reactivación misma), aunque no se
                // haya retocado ningún campo todavía.
                if (u.dadoDeBaja) return true
                // El acceso no ensucia el formulario: en fichas existentes se
                // mueve solo por su puerta con confirmación, nunca al guardar.
                formNombre.trim() != u.nombre.trim() ||
                formDni.trim() != u.dni.trim() ||
                formTelefono.trim() != u.telefono.trim() ||
                formEmail.trim().lowercase() != u.email.trim().lowercase() ||
                formPassword.isNotBlank() ||
                formRolId != u.rolId ||
                formSucursalId != u.sucursalId ||
                formPermisosModulos != u.permisosModulos ||
                formPermisosEspeciales != permisosEspecialesEfectivos(u)
            }
        }

    /**
     * Permisos especiales que la ficha representa aunque el mapa esté vacío.
     *
     * Las fichas antiguas no tienen el mapa: para ellas rige el preset de su
     * rol. Así el formulario no se marca como "modificado" solo por mostrar
     * los permisos que la persona ya tenía.
     *
     * @param usuario Ficha abierta.
     * @return Mapa efectivo de permisos especiales.
     */
    private fun permisosEspecialesEfectivos(usuario: UsuarioFarmacia): Map<String, Boolean> =
        if (usuario.permisosEspeciales.isNotEmpty()) {
            usuario.permisosEspeciales
        } else {
            PresetPermisosRol.permisosEspecialesPara(usuario.rolNombre, usuario.esDueno)
        }

    // Herramientas visibles para el selector (solo las del plan, ordenadas)
    /** Candado de conexión: false solo cuando no hay salida real (ver Validador). */
    val haySalidaParaGuardar: Boolean get() = UsuarioValidador.puedeIntentarGuardado(estadoRed)

    val herramientasVisibles: List<ModuloResuelto> get() = herramientasPlan
    val totalHerramientasPlan: Int get() = herramientasPlan.size
    val totalHerramientasHabilitadas: Int get() = if (formPermisosModulos.isEmpty()) {
        // Si no hay override, hereda todo lo del plan (según rol base, pero UI muestra todo habilitado por defecto)
        herramientasPlan.size
    } else {
        formPermisosModulos.count { it.value == true }
    }
}
