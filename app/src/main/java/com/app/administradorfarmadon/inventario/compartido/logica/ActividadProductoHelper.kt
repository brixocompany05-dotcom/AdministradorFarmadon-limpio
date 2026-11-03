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

    /**
     * Tipo del movimiento que nace con la ficha ("Alta de Catálogo").
     *
     * Existe, pero NO es actividad: se escribe con cantidad cero al crear el
     * producto y no movió stock, lotes ni dinero. Si contara como historia, la
     * ficha quedaría con la identidad congelada desde el primer segundo.
     */
    const val TIPO_ALTA_INICIAL = "CREACION_PRODUCTO"

    /** Mapa de campos para marcar actividad en la ficha del producto (primer nivel, regla R10). */
    fun marcaActividadMap(): Map<String, Any> = mapOf(
        CAMPO_TUVO_ACTIVIDAD to true,
        CAMPO_ULTIMA_ACTIVIDAD_EN to FieldValue.serverTimestamp()
    )

    /**
     * Mapa para retirar el sello cuando se comprobó que la única historia es el
     * alta: corrige una ficha que quedó congelada sin haber trabajado nunca.
     */
    fun mapaSinActividad(): Map<String, Any> = mapOf(
        CAMPO_TUVO_ACTIVIDAD to FieldValue.delete(),
        CAMPO_ULTIMA_ACTIVIDAD_EN to FieldValue.delete()
    )

    /** Aplica los campos de actividad a un mapa mutable de actualización del producto. */
    fun aplicarMarcaActividad(map: MutableMap<String, Any>) {
        map[CAMPO_TUVO_ACTIVIDAD] = true
        map[CAMPO_ULTIMA_ACTIVIDAD_EN] = FieldValue.serverTimestamp()
    }

    /**
     * Dice si un movimiento del Kardex es el alta inicial y no actividad.
     *
     * Compara sin distinguir mayúsculas ni espacios: "creacion_producto" también
     * es el nacimiento de la ficha.
     *
     * @param tipo Tipo del movimiento tal como quedó guardado.
     * @return true si es el alta de catálogo.
     */
    fun esAltaInicial(tipo: String): Boolean =
        tipo.trim().equals(TIPO_ALTA_INICIAL, ignoreCase = true)

    /**
     * Dice si entre los movimientos leídos hubo actividad de verdad.
     *
     * Un movimiento sin tipo reconocible cuenta como actividad: ante la duda se
     * protege la historia, nunca se abre de más.
     *
     * @param tipos Tipos de los movimientos del producto.
     * @return true si alguno no es el alta inicial.
     */
    fun hayActividadReal(tipos: List<String>): Boolean =
        tipos.any { !esAltaInicial(it) }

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
     * Función pura de decisión: dice si una edición cambia la PRESENTACIÓN FÍSICA
     * de un producto que ya tiene historia.
     *
     * Solo el envase, el contenido y la unidad quedan fijos: son los que dan
     * significado a las existencias, a los lotes y al Kardex. El nombre y el
     * principio activo sí se pueden corregir, porque un typo no cambia cuánto
     * stock hay ni cómo se interpreta la historia.
     *
     * Los cambios cosméticos ("500mg" vs "500 mg", mayúsculas, tildes, "1,5" vs
     * "1.5") no cuentan: la clave física normalizada queda igual.
     *
     * @param empaqueViejo Envase guardado antes de editar.
     * @param contenidoViejo Contenido guardado antes de editar.
     * @param unidadVieja Unidad guardada antes de editar.
     * @param medidaVieja Concentración guardada antes de editar.
     * @param empaqueNuevo Envase del formulario.
     * @param contenidoNuevo Contenido del formulario.
     * @param unidadNueva Unidad del formulario.
     * @param medidaNueva Concentración del formulario.
     * @return true si cambia la presentación física de verdad.
     */
    @Suppress("LongParameterList")
    fun cambiaPresentacionFisica(
        empaqueViejo: String,
        contenidoViejo: String,
        unidadVieja: String,
        medidaVieja: String,
        empaqueNuevo: String,
        contenidoNuevo: String,
        unidadNueva: String,
        medidaNueva: String
    ): Boolean {
        val vieja = IdentidadProductoHelper.claveFisica(
            empaque = empaqueViejo,
            contenido = contenidoViejo,
            unidad = unidadVieja,
            medida = medidaVieja
        )
        val nueva = IdentidadProductoHelper.claveFisica(
            empaque = empaqueNuevo,
            contenido = contenidoNuevo,
            unidad = unidadNueva,
            medida = medidaNueva
        )
        return vieja != nueva
    }
}
