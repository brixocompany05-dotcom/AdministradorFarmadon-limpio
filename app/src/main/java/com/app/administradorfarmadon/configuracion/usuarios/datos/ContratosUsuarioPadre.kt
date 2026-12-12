package com.app.administradorfarmadon.configuracion.usuarios.datos

import com.google.firebase.firestore.FieldValue

/**
 * Contrato Canónico Padre para Personal y Usuarios de Farmacia (SSOT / R25).
 *
 * Centraliza la estructura inmutable y la serialización de todos los documentos y
 * mutaciones del dominio de usuarios tanto para la subcolección de la farmacia
 * (`farmacias/{farmaciaId}/usuarios/{usuarioId}`) como para el índice global
 * (`farmaciapp/app/usuarios_farmacia/{usuarioId}`).
 *
 * Garantiza cero discrepancias de esquemas, cero campos huérfanos y paridad estricta
 * entre los dos destinos de escritura en cada transacción atómica.
 */
object ContratosUsuarioPadre {

    /**
     * Construye el mapa canónico de datos para la subcolección tenant de la farmacia
     * (`farmacias/{clienteId}/usuarios/{usuarioId}`).
     *
     * @param clienteId Identificador de la farmacia propietaria.
     * @param nombre Nombre completo del colaborador.
     * @param dni Documento de identidad normalizado.
     * @param telefono Teléfono móvil limpio.
     * @param email Correo electrónico normalizado en minúsculas.
     * @param rolId Identificador único del rol.
     * @param rolNombre Nombre legible del rol asignado.
     * @param sucursalId Identificador de la sede ("todas" o id específico).
     * @param sucursalNombre Nombre de la sede asignada.
     * @param acceso Bandera de habilitación de acceso.
     * @param permisosModulos Mapa de permisos específicos por módulo.
     * @param permisosEspeciales Mapa de permisos de Configuración y dinero.
     * @param esCreacion Indica si es un alta nueva (agrega fecha de creación y actor).
     * @param actorUid UID del usuario administrador que ejecuta la operación.
     */
    fun mapaSubcoleccionTenant(
        clienteId: String,
        nombre: String,
        dni: String,
        telefono: String,
        email: String,
        rolId: String,
        rolNombre: String,
        sucursalId: String,
        sucursalNombre: String,
        acceso: Boolean,
        permisosModulos: Map<String, Boolean>,
        permisosEspeciales: Map<String, Boolean> = emptyMap(),
        esCreacion: Boolean,
        actorUid: String? = null
    ): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "clienteId" to clienteId,
            "farmaciaId" to clienteId,
            "nombre" to nombre.trim(),
            "dni" to dni,
            "telefono" to telefono,
            "email" to email.trim().lowercase(),
            "rolId" to rolId,
            "rolNombre" to rolNombre,
            "sucursalId" to sucursalId,
            "sucursalNombre" to sucursalNombre,
            "acceso" to acceso,
            "estado" to if (acceso) "ACTIVO" else "SUSPENDIDO",
            "dadoDeBaja" to false,
            "actualizadoEn" to FieldValue.serverTimestamp(),
            "permisosModulos" to permisosModulos,
            "permisosEspeciales" to permisosEspeciales
        )

        if (esCreacion) {
            payload["fechaCreacion"] = FieldValue.serverTimestamp()
            if (!actorUid.isNullOrBlank()) {
                payload["creadoPor"] = actorUid
            }
        }
        return payload
    }

    /**
     * Construye el mapa canónico para el índice global de autenticación
     * (`farmaciapp/app/usuarios_farmacia/{usuarioId}`).
     *
     * @param clienteId Identificador de la farmacia tenant.
     * @param nombre Nombre completo del colaborador.
     * @param dni Documento de identidad normalizado.
     * @param telefono Teléfono móvil limpio.
     * @param email Correo electrónico normalizado en minúsculas.
     * @param rolId Identificador del rol.
     * @param rolNombre Nombre legible del rol (persistido como rol e rolId).
     * @param sucursalId Identificador de la sede asignada.
     * @param sucursalNombre Nombre de la sede asignada.
     * @param acceso Bandera de acceso habilitado.
     * @param permisosModulos Mapa de permisos por módulo.
     * @param permisosEspeciales Mapa de permisos de Configuración y dinero.
     * @param esCreacion Indica si es un registro inicial.
     * @param actorUid UID del administrador actor.
     */
    fun mapaIndiceGlobal(
        clienteId: String,
        nombre: String,
        dni: String,
        telefono: String,
        email: String,
        rolId: String,
        rolNombre: String,
        sucursalId: String,
        sucursalNombre: String,
        acceso: Boolean,
        permisosModulos: Map<String, Boolean>,
        permisosEspeciales: Map<String, Boolean> = emptyMap(),
        esCreacion: Boolean,
        actorUid: String? = null
    ): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "clienteId" to clienteId,
            "nombre" to nombre.trim(),
            "dni" to dni,
            "telefono" to telefono,
            "email" to email.trim().lowercase(),
            "rol" to rolNombre,
            "rolId" to rolId,
            "sucursalId" to sucursalId,
            "sucursalNombre" to sucursalNombre,
            "acceso" to acceso,
            "estado" to if (acceso) "ACTIVO" else "SUSPENDIDO",
            "dadoDeBaja" to false,
            "updatedAt" to FieldValue.serverTimestamp(),
            "permisosModulos" to permisosModulos,
            "permisosEspeciales" to permisosEspeciales
        )

        if (esCreacion) {
            payload["createdAt"] = FieldValue.serverTimestamp()
            if (!actorUid.isNullOrBlank()) {
                payload["creadoPor"] = actorUid
            }
        }
        return payload
    }

    /**
     * Sello de baja canónico para la subcolección tenant de la farmacia (Regla U1).
     * Apaga el acceso y marca el estado DADO_DE_BAJA sin romper punteros históricos.
     */
    fun mapaSelloBajaTenant(): Map<String, Any?> = mapOf(
        "dadoDeBaja" to true,
        "acceso" to false,
        "estado" to "DADO_DE_BAJA",
        "actualizadoEn" to FieldValue.serverTimestamp()
    )

    /**
     * Sello de baja canónico para el índice global de autenticación (Regla U1).
     * Apaga el acceso para fail-closed inmediato en login y conserva el correo para recontratación.
     */
    fun mapaSelloBajaGlobal(): Map<String, Any?> = mapOf(
        "dadoDeBaja" to true,
        "acceso" to false,
        "estado" to "DADO_DE_BAJA",
        "updatedAt" to FieldValue.serverTimestamp()
    )

    /**
     * Mapa para mutación de suspensión o reactivación de acceso en subcolección tenant.
     *
     * @param nuevoAcceso true para reactivar, false para suspender.
     */
    fun mapaCambioAccesoTenant(nuevoAcceso: Boolean): Map<String, Any?> = mapOf(
        "acceso" to nuevoAcceso,
        "estado" to if (nuevoAcceso) "ACTIVO" else "SUSPENDIDO",
        "actualizadoEn" to FieldValue.serverTimestamp()
    )

    /**
     * Mapa para mutación de suspensión o reactivación de acceso en índice global.
     *
     * @param nuevoAcceso true para reactivar, false para suspender.
     */
    fun mapaCambioAccesoGlobal(nuevoAcceso: Boolean): Map<String, Any?> = mapOf(
        "acceso" to nuevoAcceso,
        "estado" to if (nuevoAcceso) "ACTIVO" else "SUSPENDIDO",
        "updatedAt" to FieldValue.serverTimestamp()
    )

    /**
     * Mapa de reubicación de colaborador a una nueva sede para subcolección tenant.
     *
     * @param nuevaSucursalId Identificador de la nueva sede.
     * @param nuevaSucursalNombre Nombre de la nueva sede.
     */
    fun mapaReubicacionSedeTenant(nuevaSucursalId: String, nuevaSucursalNombre: String): Map<String, Any?> = mapOf(
        "sucursalId" to nuevaSucursalId,
        "sucursalNombre" to nuevaSucursalNombre,
        "actualizadoEn" to FieldValue.serverTimestamp()
    )

    /**
     * Mapa de reubicación de colaborador a una nueva sede para índice global.
     *
     * @param nuevaSucursalId Identificador de la nueva sede.
     * @param nuevaSucursalNombre Nombre de la nueva sede.
     */
    fun mapaReubicacionSedeGlobal(nuevaSucursalId: String, nuevaSucursalNombre: String): Map<String, Any?> = mapOf(
        "sucursalId" to nuevaSucursalId,
        "sucursalNombre" to nuevaSucursalNombre,
        "updatedAt" to FieldValue.serverTimestamp()
    )

    /**
     * Mapa canónico para registro de auditoría de usuarios y colaboradores.
     *
     * @param actorUid UID del usuario actor.
     * @param actorEmail Correo del usuario actor.
     * @param tenantId Identificador de la farmacia tenant.
     * @param usuarioId UID del colaborador objeto de la acción.
     * @param usuarioNombre Nombre del colaborador.
     * @param accion Nombre canónico de la acción (ej. CREACION_USUARIO, BAJA_USUARIO).
     * @param motivo Explicación legible de la acción.
     * @param rolNombre Rol asignado al colaborador (opcional).
     * @param antes Datos previos de la entidad (opcional).
     * @param despues Datos posteriores de la entidad (opcional).
     * @param candadosLiberados Lista de identificadores liberados tras baja (opcional).
     */
    fun mapaAuditoriaUsuario(
        actorUid: String,
        actorEmail: String,
        tenantId: String,
        usuarioId: String,
        usuarioNombre: String,
        accion: String,
        motivo: String,
        rolNombre: String? = null,
        antes: Map<String, Any?>? = null,
        despues: Map<String, Any?>? = null,
        candadosLiberados: List<String>? = null
    ): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "seccion" to "personal_usuarios",
            "actorUid" to actorUid,
            "actorEmail" to actorEmail,
            "actorRol" to "ADMINISTRADOR",
            "actorType" to "HUMAN",
            "tenantId" to tenantId,
            "entidad" to "usuario_farmacia",
            "entidadId" to usuarioId,
            "usuarioNombre" to usuarioNombre,
            "accion" to accion,
            "motivo" to motivo,
            "timestamp" to FieldValue.serverTimestamp()
        )
        if (!rolNombre.isNullOrBlank()) payload["rolNombre"] = rolNombre
        if (antes != null) payload["antes"] = antes
        if (despues != null) payload["despues"] = despues
        if (!candadosLiberados.isNullOrEmpty()) payload["candadosLiberados"] = candadosLiberados
        return payload
    }

    /**
     * Respaldo aislado de la clave inicial registrada al crear un colaborador (R25).
     *
     * Vive fuera de la ficha común (`accesos_brixo/{uid}`), donde solo el agente de
     * BrixoPanel puede leerla para ayudar al trabajador si olvida su contraseña.
     */
    fun mapaRespaldoAccesoBrixo(
        uid: String,
        farmaciaId: String,
        email: String,
        nombre: String,
        rolNombre: String,
        claveAcceso: String,
        actorUid: String
    ): Map<String, Any?> = mapOf(
        "uid" to uid,
        "farmaciaId" to farmaciaId,
        "email" to email.trim().lowercase(),
        "nombre" to nombre.trim().take(160),
        "rolNombre" to rolNombre.trim().take(80),
        "claveAcceso" to claveAcceso,
        "creadoPor" to actorUid.take(128),
        "creadoEl" to FieldValue.serverTimestamp()
    )
}
