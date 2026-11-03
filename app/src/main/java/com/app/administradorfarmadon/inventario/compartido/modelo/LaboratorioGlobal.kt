package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Modelo de un laboratorio/fabricante en el catálogo global compartido (R25).
 *
 * @property id Llave canónica del laboratorio.
 * @property nombre Nombre visible del laboratorio.
 * @property requiereRevision Marca si fue creado por un usuario y requiere revisión central.
 */
data class LaboratorioGlobal(
    val id: String = "",
    val nombre: String = "",
    val requiereRevision: Boolean = false,
    val creadoEn: Any? = null
)
