package com.app.administradorfarmadon.configuracion.sucursales.datos

import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.GeoPoint

/**
 * Contrato Canónico Padre para Sedes y Sucursales de Farmacia (SSOT / R25).
 *
 * Centraliza la estructura inmutable y la serialización de todos los documentos y
 * mutaciones del dominio de sucursales tanto para la subcolección
 * (`farmacias/{farmaciaId}/sucursales/{sucursalId}`), como para el array espejo en
 * el documento de la farmacia (`farmacias/{farmaciaId}.sucursales`) y los registros de auditoría.
 *
 * Garantiza cero discrepancias de campos, cero ramas huérfanas y consistencia atómica Todo-o-Nada.
 */
object ContratosSucursalPadre {

    /**
     * Construye el mapa canónico para el documento de la sucursal en su subcolección
     * (`farmacias/{clienteId}/sucursales/{sucursalId}`).
     *
     * @param sucursalId Identificador único de la sede.
     * @param clienteId Identificador de la farmacia tenant.
     * @param nombre Nombre comercial de la sede.
     * @param direccion Dirección física.
     * @param telefono Teléfono de contacto de la sede.
     * @param esPrincipal Indica si es la sede principal/matriz del negocio.
     * @param activa Estado operativo de la sede.
     * @param responsable Nombre del encargado o regente de la sede.
     * @param codigoInterno Código correlativo oficial de la sede (ej. SEDE-01).
     * @param seriesFiscales Series electrónicas derivadas deterministamente (SUNAT). Null en edición si no se alteran.
     * @param latitud Coordenada de latitud geográfica (opcional).
     * @param longitud Coordenada de longitud geográfica (opcional).
     * @param esCreacion Indica si es creación inicial para incluir `fechaCreacion`.
     */
    fun mapaDocumentoSucursal(
        sucursalId: String,
        clienteId: String,
        nombre: String,
        direccion: String,
        telefono: String,
        esPrincipal: Boolean,
        activa: Boolean,
        responsable: String,
        codigoInterno: String,
        seriesFiscales: SeriesFiscalesSede? = null,
        latitud: Double? = null,
        longitud: Double? = null,
        esCreacion: Boolean = false
    ): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "id" to sucursalId,
            "clienteId" to clienteId,
            "farmaciaId" to clienteId,
            "sucursalId" to sucursalId,
            "nombre" to nombre.trim(),
            "direccion" to direccion.trim(),
            "telefono" to telefono.trim(),
            "esPrincipal" to esPrincipal,
            "activa" to activa,
            "responsable" to responsable.trim(),
            "codigoInterno" to codigoInterno.trim(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        if (esCreacion) {
            payload["fechaCreacion"] = FieldValue.serverTimestamp()
        }

        if (seriesFiscales != null) {
            payload["serieBoleta"] = seriesFiscales.serieBoleta
            payload["serieFactura"] = seriesFiscales.serieFactura
            payload["serieNotaCreditoBoleta"] = seriesFiscales.serieNotaCreditoBoleta
            payload["serieNotaCreditoFactura"] = seriesFiscales.serieNotaCreditoFactura
        }

        if (latitud != null && longitud != null) {
            payload["ubicacionGeo"] = GeoPoint(latitud, longitud)
            payload["latitud"] = latitud
            payload["longitud"] = longitud
        }

        return payload
    }

    /**
     * Construye el mapa canónico con las 4 llaves de series fiscales de una sede.
     *
     * Único lugar donde nacen estas llaves para actualizaciones parciales
     * (reserva de la Principal, relleno de faltantes). Prohibido armarlas a mano.
     *
     * @param series Series derivadas con [derivarSeriesPorIndice].
     */
    fun mapaSeriesFiscales(series: SeriesFiscalesSede): Map<String, String> = mapOf(
        "serieBoleta" to series.serieBoleta,
        "serieFactura" to series.serieFactura,
        "serieNotaCreditoBoleta" to series.serieNotaCreditoBoleta,
        "serieNotaCreditoFactura" to series.serieNotaCreditoFactura
    )

    /**
     * Construye el mapa canónico de resumen que se almacena en el array `sucursales`
     * del documento padre de la farmacia (`farmacias/{clienteId}`).
     *
     * El resumen es un espejo operativo: lleva todo lo que el servidor necesita
     * para validar sin releer la subcolección (cupo por activas, códigos y
     * presencia de la Principal). Prohibido resumir con menos llaves.
     *
     * @param sucursalId Identificador de la sede.
     * @param nombre Nombre comercial.
     * @param direccion Dirección física.
     * @param activa Estado operativo (las desactivadas no consumen cupo).
     * @param codigoInterno Código correlativo oficial (ej. SEDE-02).
     * @param esPrincipal Indica si es la sede principal/matriz del negocio.
     */
    fun mapaResumenParaFarmacia(
        sucursalId: String,
        nombre: String,
        direccion: String,
        activa: Boolean,
        codigoInterno: String,
        esPrincipal: Boolean
    ): Map<String, Any> = mapOf(
        "id" to sucursalId,
        "nombre" to nombre.trim(),
        "direccion" to direccion.trim(),
        "activa" to activa,
        "codigoInterno" to codigoInterno.trim(),
        "esPrincipal" to esPrincipal
    )

    /**
     * Resumen canónico de una sede leída de Firestore.
     *
     * Única dueña del paso documento→espejo: la usan tanto el guardado
     * como el borrado para reconstruir el array `sucursales` de la farmacia
     * con las mismas 6 llaves. Prohibido resumir a mano en otro lugar.
     */
    fun mapaResumenDesdeSnap(snap: DocumentSnapshot): Map<String, Any> =
        mapaResumenParaFarmacia(
            sucursalId = snap.id,
            nombre = snap.getString("nombre").orEmpty(),
            direccion = snap.getString("direccion").orEmpty(),
            activa = snap.getBoolean("activa") != false,
            codigoInterno = snap.getString("codigoInterno").orEmpty(),
            esPrincipal = snap.getBoolean("esPrincipal") == true
        )

    /**
     * Construye el payload canónico para eventos de auditoría de sucursales.
     *
     * @param actorUid UID del usuario que realiza la operación.
     * @param actorEmail Correo del actor.
     * @param tenantId Identificador de la farmacia.
     * @param sucursalId Identificador de la sucursal involucrada.
     * @param accion Nombre canónico del evento (ej. CREACION_SUCURSAL, EDICION_SUCURSAL, ELIMINACION_SUCURSAL).
     * @param motivo Justificación o detalle de la acción.
     * @param antes Estado previo de los datos (opcional).
     * @param despues Estado resultante de los datos (opcional).
     * @param colaboradoresAfectados Cantidad de usuarios reubicados o dados de baja (opcional).
     */
    fun mapaAuditoriaSucursal(
        actorUid: String,
        actorEmail: String,
        tenantId: String,
        sucursalId: String,
        accion: String,
        motivo: String,
        antes: Map<String, Any?>? = null,
        despues: Map<String, Any?>? = null,
        colaboradoresAfectados: Int? = null
    ): Map<String, Any?> {
        val payload = mutableMapOf<String, Any?>(
            "seccion" to "sucursales",
            "actorUid" to actorUid,
            "actorEmail" to actorEmail,
            "actorRol" to "DUEÑO_FARMACIA",
            "actorType" to "HUMAN",
            "tenantId" to tenantId,
            "entidad" to "sucursal",
            "entidadId" to tenantId,
            "sucursalId" to sucursalId,
            "accion" to accion,
            "motivo" to motivo,
            "timestamp" to FieldValue.serverTimestamp()
        )
        if (antes != null) payload["antes"] = antes
        if (despues != null) payload["despues"] = despues
        if (colaboradoresAfectados != null) payload["colaboradoresAfectados"] = colaboradoresAfectados
        return payload
    }
}
