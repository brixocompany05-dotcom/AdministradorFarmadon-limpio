package com.app.administradorfarmadon.sesion.modelo

import com.app.administradorfarmadon.configuracion.sucursales.datos.Sucursal
import com.app.administradorfarmadon.suscripcion.vigencia.modelo.EstadoComercialFarmacia

/**
 * Entidades inmutables que representan el estado de sesión de la persona y su farmacia (R5, R8).
 */
data class UsuarioSesion(
    val existe: Boolean = false,
    val acceso: Boolean = false,
    val nombre: String = "Personal",
    val email: String = "",
    val rawSucursalId: String = "",
    val rawSucursalNombre: String = "Sede Principal",
    val rolId: String = "",
    val rolNombre: String = "",
    val esDueno: Boolean = false,
    val permisosModulos: Map<String, Boolean> = emptyMap(),
    val permisosEspeciales: Map<String, Boolean> = emptyMap(),
    val clienteId: String = ""
)

data class FarmaciaSesion(
    val nombreFarmacia: String = "Mi Farmacia",
    val ruc: String = "",
    val paisIso: String? = null,
    val paisVersion: Long = 0L,
    val monedaCodigo: String? = null,
    val monedaSimbolo: String? = null,
    val impuestoCodigo: String? = null,
    val impuestoTasa: Double? = null,
    val impuestoIncluido: Boolean = true,
    val featureOverrides: Map<String, Boolean> = emptyMap(),
    val estadoComercial: EstadoComercialFarmacia = EstadoComercialFarmacia()
)
