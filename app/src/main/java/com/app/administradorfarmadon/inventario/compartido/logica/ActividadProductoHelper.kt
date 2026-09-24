package com.app.administradorfarmadon.inventario.compartido.logica

import com.google.firebase.firestore.FieldValue

/**
 * Fuente única de la marca de actividad y reglas de protección física de productos.
 *
 * Principio:
 * Mientras un producto no tenga actividad física o comercial, se edita normal.
 * Cuando ya participa en la operación (compra, recepción, existencia, venta,
 * devolución, anulación, kardex), su identidad física y comercial se congela.
 * La historia no se reescribe.
 */
object ActividadProductoHelper {

    const val CAMPO_TUVO_ACTIVIDAD = "tuvoActividad"
    const val CAMPO_ULTIMA_ACTIVIDAD_EN = "ultimaActividadEn"

    /** Mapa de campos para marcar actividad en la ficha del producto (primer nivel, regla R10). */
    fun marcaActividadMap(): Map<String, Any> = mapOf(
        CAMPO_TUVO_ACTIVIDAD to true,
        CAMPO_ULTIMA_ACTIVIDAD_EN to FieldValue.serverTimestamp()
    )

    /** Aplica los campos de actividad a un mapa mutable de actualización del producto. */
    fun aplicarMarcaActividad(map: MutableMap<String, Any>) {
        map[CAMPO_TUVO_ACTIVIDAD] = true
        map[CAMPO_ULTIMA_ACTIVIDAD_EN] = FieldValue.serverTimestamp()
    }

    /**
     * Función pura de decisión: evalúa si un producto tiene actividad física o comercial registrada.
     * Actividad: tuvoActividad == true o stock > 0.001 o el mapa lotes tiene entradas.
     */
    fun tieneActividad(
        tuvoActividad: Boolean?,
        stock: Number?,
        lotes: Map<*, *>?
    ): Boolean {
        if (tuvoActividad == true) return true
        if ((stock?.toDouble() ?: 0.0) > 0.001) return true
        if (lotes.isNullOrEmpty()) return false
        return lotes.values.any { v ->
            val m = v as? Map<*, *> ?: return@any false
            val c = (m["cantidad"] as? Number)?.toDouble() ?: 0.0
            val cb = (m["cantidadBloqueada"] as? Number)?.toDouble() ?: 0.0
            val entradas = (m["entradas"] as? List<*>)?.isNotEmpty() == true
            c > 0.001 || cb > 0.001 || entradas || m["fechaIngreso"] != null || m["ultimaEntrada"] != null
        }
    }

    /**
     * Función pura de decisión: evalúa si un cambio modifica la identidad física/comercial protegida.
     *
     * Campos de identidad física/comercial (los 6):
     * - nombre, empaque, contenido, contenidoUnidad, medidaConcentracion (capturados en la clave canónica)
     * - principioActivo
     *
     * Se permite el cambio cosmético (ej. "500mg" vs "500 mg", mayúsculas, tildes) si la clave canónica
     * normalizada no cambia.
     */
    fun cambiaIdentidadFisica(
        claveIdentidadVieja: String,
        claveIdentidadNueva: String,
        principioActivoViejo: String,
        principioActivoNuevo: String
    ): Boolean {
        val cambioClave = claveIdentidadVieja.trim() != claveIdentidadNueva.trim()
        val cambioPrincipio = IdentidadProductoHelper.normalizarNombre(principioActivoViejo) != IdentidadProductoHelper.normalizarNombre(principioActivoNuevo)
        return cambioClave || cambioPrincipio
    }
}
