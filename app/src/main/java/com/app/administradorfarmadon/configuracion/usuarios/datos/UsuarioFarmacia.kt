package com.app.administradorfarmadon.configuracion.usuarios.datos

/**
 * Modelo de Colaborador / Usuario de una Farmacia.
 */
data class UsuarioFarmacia(
    val id: String = "",
    val clienteId: String = "",
    val nombre: String = "",
    val dni: String = "",
    val telefono: String = "",
    val email: String = "",
    val password: String = "",
    val rolId: String = "",
    val rolNombre: String = "",
    val sucursalId: String = "",
    val sucursalNombre: String = "",
    val acceso: Boolean = true,
    val estado: String = "ACTIVO", // "ACTIVO", "SUSPENDIDO", "DADO_DE_BAJA"
    val dadoDeBaja: Boolean = false,
    // Cuenta titular de la farmacia: nace en la aprobación de BRIXO y es intocable
    // (nadie puede editarla, suspenderla ni darla de baja desde Farmadon).
    val esDueno: Boolean = false,
    val fechaCreacion: Any? = null,
    val actualizadoEn: Any? = null,
    // RAÍZ: switches que el dueño le marcó a esta persona al crearle su usuario.
    // Si el mapa está vacío, ve todo su plan contratado. El rol es solo etiqueta.
    // Solo se muestran/se guardan módulos que están en el plan contratado (ModulosResueltos).
    val permisosModulos: Map<String, Boolean> = emptyMap(),
    // Permisos especiales de Configuración y dinero (ver PermisosEspeciales).
    // Vacío en fichas antiguas: la sesión aplica el preset del rol.
    val permisosEspeciales: Map<String, Boolean> = emptyMap()
)
