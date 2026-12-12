package com.app.administradorfarmadon.ventas.compartido.ui

/**
 * Nombre de producto listo para mostrarse en mostrador, constancias y tickets.
 *
 * Los datos históricos pueden traer códigos internos pegados al nombre
 * (por ejemplo, "Paracetamol 500 PRD-002"). Ese código no significa nada para
 * la persona que atiende ni para el cliente: se retira de la vista.
 *
 * Además, cuando la presentación es una forma sólida oral (tableta,
 * comprimido o cápsula) y el nombre termina en un número de concentración,
 * se agrega la unidad "mg" para que "Paracetamol 500" se lea completo:
 * "Paracetamol 500 mg". No se inventa nada en líquidos, cremas ni soluciones.
 *
 * @param nombre Nombre tal como viene guardado.
 * @param presentacion Presentación comercial (ej. "Caja x 100 Tab").
 * @return Nombre limpio y comprensible para la persona.
 */
fun nombreProductoVisible(nombre: String, presentacion: String = ""): String {
    val original = nombre.trim()
    if (original.isEmpty()) return original

    var limpio = original
        .replace(CODIGO_INTERNO_AL_FINAL, "")
        .replace(ESPACIOS_DOBLES, " ")
        .trim()

    if (limpio.isBlank()) return original

    val esSolidoOral = FORMA_SOLIDA_ORAL.containsMatchIn(presentacion)
    val yaTieneUnidad = UNIDAD_EN_NOMBRE.containsMatchIn(limpio)
    if (esSolidoOral && !yaTieneUnidad && TERMINA_EN_NUMERO.containsMatchIn(limpio)) {
        limpio = "$limpio mg"
    }
    return limpio
}

/** Códigos internos que nunca deben verse en el mostrador. */
private val CODIGO_INTERNO_AL_FINAL = Regex(
    pattern = """\s+(?:PRD|SKU|COD|FMD)[-_ ]?\d+\s*$""",
    option = RegexOption.IGNORE_CASE
)

private val ESPACIOS_DOBLES = Regex("""\s{2,}""")

private val FORMA_SOLIDA_ORAL = Regex(
    pattern = """(?i)\b(tab|tabl|tableta|comprimido|cápsula|capsula|caps|blister|blíster)"""
)

private val TERMINA_EN_NUMERO = Regex("""\s+\d+(?:[.,]\d+)?\s*$""")

private val UNIDAD_EN_NOMBRE = Regex("""(?i)\b(mg|g|ml|l|mcg|ui|%)\b""")
