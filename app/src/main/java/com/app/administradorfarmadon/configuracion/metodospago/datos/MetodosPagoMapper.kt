package com.app.administradorfarmadon.configuracion.metodospago.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.google.firebase.firestore.FieldValue

/**
 * Mapper canónico y generador de contratos de datos para Métodos de Cobro y Pago (SSOT / R25).
 *
 * Centraliza la serialización y deserialización de instancias de pago entre los modelos
 * de dominio y los documentos de Firestore. Garantiza que toda mutación registre los sellos
 * de auditoría obligatorios (`actualizadoPorId`, `actualizadoEnMs`) y respete el aislamiento
 * multi-sucursal (R1).
 */
object MetodosPagoMapper {

    /**
     * Transforma un nodo crudo de Firestore en un modelo [InstanciaPago].
     *
     * @param id Identificador único de la instancia en el mapa.
     * @param raw Contenido clave-valor recuperado del documento.
     * @param farmaciaDefecto Identificador del tenant en sesión.
     * @param sucursalDefecto Identificador de la sede activa.
     */
    fun desdeMapa(
        id: String,
        raw: Map<*, *>,
        farmaciaDefecto: String,
        sucursalDefecto: String
    ): InstanciaPago {
        val fId = (raw["farmaciaId"] as? String)?.ifBlank { farmaciaDefecto } ?: farmaciaDefecto
        val sId = (raw["sucursalId"] as? String)?.ifBlank { sucursalDefecto } ?: sucursalDefecto
        val tId = (raw["tipoId"] as? String) ?: ""
        val act = raw["activa"] == true
        val datosMap = (raw["datos"] as? Map<*, *>)
            ?.mapNotNull { (k, v) ->
                (k as? String)?.let { it to (v?.toString()?.trim() ?: "") }
            }
            ?.toMap()
            ?: emptyMap()

        return InstanciaPago(
            id = id,
            farmaciaId = fId,
            sucursalId = sId,
            tipoId = tId,
            activa = act,
            datos = datosMap
        )
    }

    /**
     * Construye el mapa canónico para dar de alta una nueva cuenta de pago en una sucursal.
     *
     * @param farmaciaId Tenant al que pertenece la sede.
     * @param sucursalId Sede receptora de la configuración.
     * @param tipoId Tipo de pago del catálogo fijo.
     * @param datos Campos específicos (titular, número, cuenta, banco).
     * @param actorUid Usuario que ejecuta la acción (auditoría).
     */
    fun mapaNuevaInstancia(
        farmaciaId: String,
        sucursalId: String,
        tipoId: String,
        datos: Map<String, String>,
        actorUid: String = SessionManager.idCajera
    ): Map<String, Any> {
        val datosLimpios = datos.mapValues { (_, v) -> v.trim() }
        return mapOf(
            "farmaciaId" to farmaciaId,
            "sucursalId" to sucursalId,
            "tipoId" to tipoId,
            "activa" to true,
            "datos" to datosLimpios,
            "actualizadoPorId" to actorUid,
            "actualizadoEnMs" to System.currentTimeMillis()
        )
    }

    /**
     * Genera la carga atómica para activar o suspender un canal de cobro.
     *
     * @param activa Estado deseado del canal de pago.
     * @param actorUid Usuario que modifica el estado.
     */
    fun mapaActualizarActiva(
        activa: Boolean,
        actorUid: String = SessionManager.idCajera
    ): Map<String, Any> = mapOf(
        "activa" to activa,
        "actualizadoPorId" to actorUid,
        "actualizadoEnMs" to System.currentTimeMillis()
    )

    /**
     * Genera la carga canónica para actualizar los datos bancarios de una cuenta existente.
     *
     * @param datos Mapa con los nuevos valores de cobro.
     * @param actorUid Usuario responsable de la modificación.
     */
    fun mapaActualizarDatos(
        datos: Map<String, String>,
        actorUid: String = SessionManager.idCajera
    ): Map<String, Any> {
        val datosLimpios = datos.mapValues { (_, v) -> v.trim() }
        return mapOf(
            "datos" to datosLimpios,
            "actualizadoPorId" to actorUid,
            "actualizadoEnMs" to System.currentTimeMillis()
        )
    }

    /**
     * Genera la instrucción de eliminación atómica para un canal dentro del mapa de instancias.
     *
     * @param id Identificador de la instancia a desvincular.
     */
    fun mapaEliminarInstancia(id: String): Map<String, Any> = mapOf(
        "instancias.$id" to FieldValue.delete()
    )
}
