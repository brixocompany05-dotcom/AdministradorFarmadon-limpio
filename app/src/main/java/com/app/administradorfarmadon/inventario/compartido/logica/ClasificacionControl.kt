package com.app.administradorfarmadon.inventario.compartido.logica

/** Vocabulario de clasificación que el sistema ya usa (prompt IA + lectores). */
private val CLASIFICACIONES_CONTROL_CONOCIDAS = setOf(
    "VENTA_LIBRE", "RECETA_MEDICA", "CONTROLADO", "ANTIBIOTICO", "PSICOTROPICO", "ESTUPEFACIENTE"
)

/**
 * Clasificación de control que se guarda en la ficha.
 *
 * Respeta la clasificación detectada (lupa IA) cuando trae un valor específico
 * del vocabulario del sistema (RECETA_MEDICA, ANTIBIOTICO, PSICOTROPICO,
 * ESTUPEFACIENTE, CONTROLADO). Una detección específica no se pierde aunque la
 * pantalla haya llegado sin la marca de receta: la clasificación manda y
 * [requiereRecetaSegunClasificacion] devuelve la receta que corresponde.
 *
 * Si no hay clasificación específica, la receta decide: con receta se guarda
 * CONTROLADO; sin receta, VENTA_LIBRE. Lo general siempre es VENTA_LIBRE.
 *
 * Es pura: sin Firebase, 100% testeable.
 *
 * @param esGeneral Si el producto es de mostrador (no medicamento).
 * @param guardada Clasificación que trae la ficha (puede venir vacía o sucia).
 * @param requiereReceta Si la pantalla ya marcó que exige receta médica.
 * @return Clasificación canónica en mayúsculas.
 */
fun resolverClasificacionControl(
    esGeneral: Boolean,
    guardada: String,
    requiereReceta: Boolean
): String {
    if (esGeneral) return "VENTA_LIBRE"
    val limpia = guardada.trim().uppercase()
    if (limpia in CLASIFICACIONES_CONTROL_CONOCIDAS && limpia != "VENTA_LIBRE") {
        return limpia
    }
    return if (requiereReceta) "CONTROLADO" else "VENTA_LIBRE"
}

/**
 * Deriva si la ficha debe pedir receta a partir de la clasificación final.
 *
 * Una clasificación específica (antibiótico, controlado, psicotrópico,
 * estupefaciente o receta médica) exige receta aunque la pantalla haya llegado
 * con la marca apagada. Así no queda una ficha incoherente: nunca se guarda un
 * antibiótico como venta libre.
 *
 * @param esGeneral Si el producto es de mostrador.
 * @param requiereReceta Marca que traía la pantalla.
 * @param clasificacion Clasificación final ya resuelta.
 * @return true si la ficha debe pedir receta.
 */
fun requiereRecetaSegunClasificacion(
    esGeneral: Boolean,
    requiereReceta: Boolean,
    clasificacion: String
): Boolean {
    if (esGeneral) return false
    if (requiereReceta) return true
    return CondicionVenta.desdeClave(clasificacion)?.requiereReceta == true
}
