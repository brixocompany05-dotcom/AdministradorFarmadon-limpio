package com.app.administradorfarmadon.compras.datos

import com.google.firebase.firestore.FieldValue

/**
 * Contrato Padre Canónico para Asientos de Auditoría en Operaciones de Compras (R25 - SSOT).
 *
 * Centraliza la creación inmutable del registro journal persistido en `operaciones_compras`
 * para garantizar trazabilidad, idempotencia y auditoría de todas las mutaciones financieras
 * y de inventario dentro del módulo de compras (R9, R5.1, R1).
 */
object OperacionComprasContrato {

    /** Llaves obligatorias y comunes presentes en el asiento journal de compras. */
    val LLAVES_BASE: List<String> = listOf(
        "id",
        "operacionId",
        "tipo",
        "farmaciaId",
        "sucursalId",
        "usuarioEmail",
        "usuarioNombre",
        "creadoEl",
        "fechaMs"
    )

    /** Llaves opcionales comúnmente añadidas al asiento journal. */
    val LLAVES_OPCIONALES: List<String> = listOf(
        "huella",
        "fechaLegible",
        "fecha"
    )

    /**
     * Construye un asiento journal canónico inmutable para la colección `operaciones_compras` (R25).
     *
     * @param tipoOperacion Nombre formal del tipo de operación (ej. "REGISTRAR_ABONO", "DESCARTAR_FALTANTES", "ANULAR_FACTURA").
     * @param operacionId Identificador único de la operación (UUID / idempotencia).
     * @param farmaciaId Identificador de la farmacia autorizada.
     * @param sucursalId Identificador de la sucursal autorizada.
     * @param usuarioEmail Correo electrónico del operador responsable.
     * @param usuarioNombre Nombre descriptivo del operador responsable.
     * @param huella Huella digital criptográfica o hash de idempotencia de la operación.
     * @param fechaMs Marca de tiempo exacta en milisegundos.
     * @param fechaLegible Fecha en formato legible para auditoría humana (dd/MM/yyyy HH:mm).
     * @param datosAdicionales Mapa complementario con atributos específicos de la operación.
     * @return Mapa canónico inmutable listo para set en `operaciones_compras`.
     */
    fun asientoJournal(
        tipoOperacion: String,
        operacionId: String,
        farmaciaId: String,
        sucursalId: String,
        usuarioEmail: String,
        usuarioNombre: String,
        huella: String = "",
        fechaMs: Long,
        fechaLegible: String = "",
        datosAdicionales: Map<String, Any?> = emptyMap()
    ): Map<String, Any> {
        val mapa = mutableMapOf<String, Any>(
            "id" to operacionId,
            "operacionId" to operacionId,
            "tipo" to tipoOperacion,
            "farmaciaId" to farmaciaId,
            "sucursalId" to sucursalId,
            "usuarioEmail" to usuarioEmail,
            "usuarioNombre" to usuarioNombre,
            "creadoEl" to FieldValue.serverTimestamp(),
            "fechaMs" to fechaMs
        )
        if (huella.isNotBlank()) {
            mapa["huella"] = huella
        }
        if (fechaLegible.isNotBlank()) {
            mapa["fechaLegible"] = fechaLegible
            mapa["fecha"] = fechaLegible
        }
        for ((k, v) in datosAdicionales) {
            if (v != null) {
                mapa[k] = v
            }
        }
        return mapa
    }
}
