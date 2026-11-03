package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Condición de venta de un medicamento.
 *
 * Es la lista única que alimenta el selector, la sugerencia de la ayuda y la
 * validación del alta. La persona siempre puede corregirla; la ayuda solo
 * propone. La clave es el valor canónico que se guarda en
 * `clasificacionControl`; los alias legacy del inventario (`RX`,
 * `ESTUPEFACIENTES`, etc.) se normalizan al leerlos, nunca se vuelven a
 * escribir.
 *
 * La condición decide también si la venta exige receta: por eso el alta no
 * puede dejar un medicamento en "VENTA_LIBRE" por silencio.
 *
 * @property clave Valor canónico persistido en la ficha.
 * @property etiqueta Texto corto que ve la persona.
 * @property descripcion Consecuencia en palabras simples para el selector.
 * @property requiereReceta true si la caja debe pedir receta antes de cobrar.
 */
enum class CondicionVenta(
    val clave: String,
    val etiqueta: String,
    val descripcion: String,
    val requiereReceta: Boolean
) {
    VENTA_LIBRE(
        clave = "VENTA_LIBRE",
        etiqueta = "Venta libre",
        descripcion = "No necesita receta.",
        requiereReceta = false
    ),
    RECETA_MEDICA(
        clave = "RECETA_MEDICA",
        etiqueta = "Con receta",
        descripcion = "Receta simple; no es un controlado.",
        requiereReceta = true
    ),
    ANTIBIOTICO(
        clave = "ANTIBIOTICO",
        etiqueta = "Antibiótico",
        descripcion = "Requiere receta.",
        requiereReceta = true
    ),
    CONTROLADO(
        clave = "CONTROLADO",
        etiqueta = "Controlado",
        descripcion = "Requiere receta y registro de control.",
        requiereReceta = true
    ),
    PSICOTROPICO(
        clave = "PSICOTROPICO",
        etiqueta = "Psicotrópico",
        descripcion = "Requiere receta y control especial.",
        requiereReceta = true
    ),
    ESTUPEFACIENTE(
        clave = "ESTUPEFACIENTE",
        etiqueta = "Estupefaciente",
        descripcion = "Requiere receta y control especial.",
        requiereReceta = true
    );

    companion object {
        /**
         * Devuelve la condición canónica para un valor guardado o sugerido.
         *
         * Acepta los alias que ya existen en el inventario para no mostrar
         * "sin clasificar" en fichas viejas. Un valor vacío o desconocido
         * devuelve `null`: el alta lo trata como pendiente, nunca como venta
         * libre.
         *
         * @param valor Clave guardada, heredada o sugerida por la ayuda.
         * @return Condición canónica o null si no se reconoce.
         */
        fun desdeClave(valor: String): CondicionVenta? = when (valor.trim().uppercase()) {
            "VENTA_LIBRE" -> VENTA_LIBRE
            "RECETA_MEDICA", "CON_RECETA", "RX", "RX_RETENCION" -> RECETA_MEDICA
            "ANTIBIOTICO" -> ANTIBIOTICO
            "CONTROLADO" -> CONTROLADO
            "PSICOTROPICO" -> PSICOTROPICO
            "ESTUPEFACIENTE", "ESTUPEFACIENTES" -> ESTUPEFACIENTE
            else -> null
        }
    }
}
