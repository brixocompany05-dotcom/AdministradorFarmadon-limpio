package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Principio activo del catálogo global compartido entre todos los clientes.
 *
 * No pertenece a una farmacia: es vocabulario clínico común. El producto de
 * cada cliente guarda su propia concentración, marca, laboratorio y stock; lo
 * único compartido es el nombre canónico del principio.
 *
 * @property id Llave canónica (nombre normalizado con guiones).
 * @property nombre Nombre visible ("Amoxicilina").
 * @property nombreNormalizado Clave sin tildes ni mayúsculas para búsqueda.
 * @property sinonimos Variantes conocidas (Amoxi, Acetaminofén…). Se conserva
 *                     para la curaduría central; el alta automática los deja vacíos.
 * @property creadoEn Momento en que cualquier farmacia lo alimentó.
 * @property actualizadoEn Última modificación de curaduría.
 * @property requiereRevision true si se creó sobre un parecido no confirmado.
 */
data class PrincipioActivoGlobal(
    val id: String = "",
    val nombre: String = "",
    val nombreNormalizado: String = "",
    val sinonimos: List<String> = emptyList(),
    val creadoEn: Any? = null,
    val actualizadoEn: Any? = null,
    val requiereRevision: Boolean = false
)
