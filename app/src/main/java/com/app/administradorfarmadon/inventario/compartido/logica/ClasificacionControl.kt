package com.app.administradorfarmadon.inventario.compartido.logica

/** Vocabulario de clasificación que el sistema ya usa (prompt IA + lectores). */
private val CLASIFICACIONES_CONTROL_CONOCIDAS = setOf(
    "VENTA_LIBRE", "RECETA_MEDICA", "CONTROLADO", "ANTIBIOTICO", "PSICOTROPICO", "ESTUPEFACIENTE"
)

/**
 * Clasificación de control que se guarda en la ficha.
 *
 * Respeta la detectada (lupa IA) cuando trae un valor específico del
 * vocabulario del sistema (RECETA_MEDICA, ANTIBIOTICO, PSICOTROPICO,
 * ESTUPEFACIENTE, CONTROLADO). Si la ficha exige receta y no hay una
 * clasificación específica, se deriva CONTROLADO; la receta jamás queda como
 * VENTA_LIBRE. Sin receta, VENTA_LIBRE es la única válida (no puede haber
 * clasificación especial sin receta). Lo general siempre es VENTA_LIBRE.
 *
 * Es pura: sin Firebase, 100% testeable.
 *
 * @param esGeneral Si el producto es de mostrador (no medicamento).
 * @param guardada Clasificación que trae la ficha (puede venir vacía o sucia).
 * @param requiereReceta Si exige receta médica; tiene prioridad sobre VENTA_LIBRE.
 * @return Clasificación canónica en mayúsculas.
 */
fun resolverClasificacionControl(
    esGeneral: Boolean,
    guardada: String,
    requiereReceta: Boolean
): String {
    if (esGeneral || !requiereReceta) return "VENTA_LIBRE"
    val limpia = guardada.trim().uppercase()
    if (limpia in CLASIFICACIONES_CONTROL_CONOCIDAS && limpia != "VENTA_LIBRE") {
        return limpia
    }
    return "CONTROLADO"
}
