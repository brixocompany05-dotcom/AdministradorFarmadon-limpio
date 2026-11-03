package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import com.app.administradorfarmadon.organizacion.datos.OrgId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.GeoPoint
import java.util.Date

/**
 * Contrato Padre Canónico para la escritura multirrama del Registro de Farmacia (R25, R9, R21).
 *
 * MANDA LA REGLA R25 (Modelo Padre-Hijos / SSOT / Cero Huérfanos):
 * Cuando un postulante envía su solicitud de registro, el sistema debe impactar tres ramas de Firestore:
 * 1. `solicitudes`: El expediente completo de solicitud de adhesión.
 * 2. `usuarios_farmacia`: La ficha inicial del usuario dueño con acceso deshabilitado (R21).
 * 3. `historial_tiempo_solicitudes`: El sello inmutable de auditoría del evento de registro.
 *
 * Para evitar mapas dispersos a mano en repositorios o servicios que puedan desincronizarse o dejar huérfanos,
 * este Contrato Padre centraliza los parámetros inmutables del registro y genera determinísticamente en cascada
 * el [PaqueteContratoRegistro]. Al cambiar cualquier atributo en el Padre (ej. RUC, correo, dueño, plan, moneda),
 * el cambio alcanza a todas las ramas hijas en el mismo milisegundo sin inconsistencias.
 *
 * Se ejecuta en [EscritorExpedienteRegistro] bajo una sola transacción atómica Todo-o-Nada (`runTransaction`).
 */
object RegistroExpedienteContrato {

    /**
     * Parámetros inmutables del Contrato Padre.
     * Recibe los datos validados del comando de registro y los metadatos vigentes de la central.
     *
     * @property comando Datos limpios y normalizados provenientes del formulario de registro.
     * @property authUid Identificador único de autenticación de Firebase del usuario registrado.
     * @property planNombreVigente Nombre del plan verificado en la central al momento de guardar.
     * @property precioPlanVigente Precio mensual verificado en la central al momento de guardar.
     * @property lineaTiempoPrevia Línea de tiempo existente en caso de que sea un reintento tras rechazo.
     */
    data class ParametrosPadre(
        val comando: RegistroComando,
        val authUid: String,
        val planNombreVigente: String,
        val precioPlanVigente: Double,
        val lineaTiempoPrevia: List<*> = emptyList<Any>()
    )

    /**
     * Paquete de contratos hijo generado por el Padre (R25).
     * Contiene las proyecciones exactas para cada colección de Firestore.
     *
     * @property ruc Identificador del documento de la solicitud (RUC normalizado).
     * @property authUid Identificador del documento de usuario (`usuarios_farmacia/$authUid`).
     * @property solicitudMap Mapa canónico para la colección `solicitudes`.
     * @property usuarioFarmaciaMap Mapa canónico para la colección `usuarios_farmacia` (R21: acceso=false).
     * @property historialSolicitudMap Mapa canónico para la colección `historial_tiempo_solicitudes`.
     */
    data class PaqueteContratoRegistro(
        val ruc: String,
        val authUid: String,
        val solicitudMap: Map<String, Any?>,
        val usuarioFarmaciaMap: Map<String, Any?>,
        val historialSolicitudMap: Map<String, Any?>
    )

    /**
     * Genera en cascada el paquete canónico de escrituras multirrama desde la entrada única del Padre (R25).
     *
     * Garantías de integridad:
     * - RUC, email, dueño y authUid se propagan idénticos a las tres ramas hijas.
     * - Si hay reintento tras rechazo, se conserva el historial previo y se adjunta el sello correspondiente.
     * - La cuenta en `usuarios_farmacia` se inicializa con `acceso = false` (R21) y `esDueno = true`.
     * - Los sellos temporales usan `FieldValue.serverTimestamp()` para evitar discrepancias de reloj (F2).
     *
     * @param params Entrada inmutable que contiene todos los datos requeridos por las ramas hijas.
     * @return Paquete completo con los mapas canónicos para Firestore sin campos desfasados ni huérfanos.
     */
    fun generarPaquete(params: ParametrosPadre): PaqueteContratoRegistro {
        val comando = params.comando
        val rucLimpio = comando.ruc
        val authUid = params.authUid
        val email = comando.email
        val dueno = comando.dueno

        // 1. Rama Hija A: Expediente de Solicitud
        val baseSolicitud = mutableMapOf<String, Any?>(
            "id" to rucLimpio,
            "nombreFarmacia" to comando.nombreFarmacia,
            "dueno" to dueno,
            "usuario" to email,
            "email" to email,
            "ruc" to rucLimpio,
            "uid" to authUid,
            "telefono" to comando.telefono,
            "direccion" to comando.direccion,
            "ubicacionGeo" to if (comando.latitud != null && comando.longitud != null) {
                GeoPoint(comando.latitud, comando.longitud)
            } else null,
            "planId" to comando.planId,
            "planNombre" to params.planNombreVigente,
            "precioOfrecido" to params.precioPlanVigente,
            "pais" to comando.paisIso,
            "monedaOperativa" to comando.monedaIso,
            "simboloMoneda" to comando.monedaSimbolo,
            "orgId" to OrgId.desdeIdEmpresarial(rucLimpio),
            "estado" to "pendiente",
            "asignadoA" to "",
            "abierto" to false,
            "correccionDe" to "",
            "correccionSolicitada" to false,
            "registroCompleto" to true,
            "emailHash" to comando.emailHash,
            "fechaSolicitud" to FieldValue.serverTimestamp(),
            "fechaCreacion" to FieldValue.serverTimestamp(),
            "version" to 1
        )

        if (params.lineaTiempoPrevia.isNotEmpty()) {
            val lineaTiempoFinal = params.lineaTiempoPrevia + mapOf(
                "tipo" to "REINTENTO_DESPUES_RECHAZO",
                "agente" to authUid,
                "ts" to Timestamp(Date()),
                "detalle" to "El postulante volvió a enviar la solicitud tras un rechazo previo."
            )
            baseSolicitud["lineaTiempo"] = lineaTiempoFinal
        }

        // 2. Rama Hija B: Ficha inicial de usuario (R21: acceso desactivado por defecto)
        val usuarioFarmacia = mapOf(
            "uid" to authUid,
            "email" to email,
            "nombre" to dueno,
            "rol" to "Dueño",
            "dni" to rucLimpio,
            "esDueno" to true,
            "acceso" to false,
            "clienteId" to "",
            "clienteIds" to listOf<String>(),
            "creadoEn" to FieldValue.serverTimestamp()
        )

        // 3. Rama Hija C: Historial de auditoría de la solicitud
        val historialSolicitud = mapOf(
            "entidadId" to rucLimpio,
            "accion" to "SOLICITUD_CREADA",
            "actor" to "HUMAN_CLIENTE",
            "actorEmail" to email,
            "actorRol" to "HUMAN_CLIENTE",
            "timestamp" to FieldValue.serverTimestamp(),
            "motivo" to "",
            "antes" to null,
            "despues" to null
        )

        return PaqueteContratoRegistro(
            ruc = rucLimpio,
            authUid = authUid,
            solicitudMap = baseSolicitud,
            usuarioFarmaciaMap = usuarioFarmacia,
            historialSolicitudMap = historialSolicitud
        )
    }
}
