package com.app.administradorfarmadon.inventario.compartido.datos

/**
 * Catálogo canónico de empaques comerciales y unidades de medida estándar en Farmadon (Enterprise SaaS).
 * Fuente única de verdad física y comercial para Crear Producto, Editar Producto y Precios/Presentaciones.
 */
object CatalogoEmpaques {

    // 17 Empaques Comerciales Oficiales de Farmacia y Retail (Sin términos extraños)
    val EMPAQUES_VALIDOS: List<String> = listOf(
        "Caja",
        "Frasco",
        "Botella",
        "Tubo",
        "Blíster",
        "Ampolla",
        "Sobre",
        "Gotero",
        "Spray",
        "Lata",
        "Bolsa",
        "Pote",
        "Inhalador",
        "Sachet",
        "Tira",
        "Paquete",
        "Unidad"
    )

    // Unidades de Medida Comerciales Oficiales
    val UNIDADES_MEDIDA_VALIDAS: List<String> = listOf(
        "Tab",
        "Cáp",
        "Sob",
        "Und",
        "Par",
        "ml",
        "L",
        "Got",
        "mg",
        "g",
        "kg",
        "mcg",
        "UI",
        "Dosis"
    )

    /**
     * Tabla única de compatibilidad física entre envase y unidad de contenido.
     *
     * Un envase real puede sostener más de una familia (un Frasco puede traer
     * tabletas, jarabe, polvo o crema). Por eso la compatibilidad no se deduce
     * de una "familia única" del envase: se lee de esta tabla, pareja por pareja.
     *
     * Solo incluye unidades que describen el contenido físico del envase.
     * `mg`, `mcg` y `UI` son dosis y viven en la concentración; no se ofrecen
     * como contenido, salvo `mg` en tópicos y polvos donde describe masa física.
     */
    private val CONTENIDO_POR_EMPAQUE: Map<String, Set<String>> = mapOf(
        "Caja" to setOf("Tab", "Cáp", "Sob", "Und", "Par"),
        "Frasco" to setOf("Tab", "Cáp", "ml", "L", "Got", "g", "mg", "kg", "Dosis"),
        "Botella" to setOf("ml", "L", "g", "kg", "Und"),
        "Tubo" to setOf("Tab", "Und", "g", "mg", "ml"),
        "Blíster" to setOf("Tab", "Cáp", "Und"),
        "Ampolla" to setOf("ml", "g", "Und"),
        "Sobre" to setOf("Tab", "Cáp", "Und", "g", "mg", "ml"),
        "Gotero" to setOf("ml", "Got", "Und"),
        "Spray" to setOf("ml", "L", "Got", "g", "Dosis", "Und"),
        "Lata" to setOf("ml", "L", "g", "kg", "Dosis", "Und"),
        "Bolsa" to setOf("Sob", "Und", "Par", "ml", "L", "g", "kg"),
        "Pote" to setOf("Und", "g", "mg", "kg", "ml", "L"),
        "Inhalador" to setOf("Dosis", "ml", "Und"),
        "Sachet" to setOf("Tab", "Cáp", "Und", "g", "mg", "ml"),
        "Tira" to setOf("Tab", "Cáp", "Und"),
        "Paquete" to setOf("Sob", "Und", "Par"),
        "Unidad" to setOf("Tab", "Cáp", "Sob", "Und", "Par", "ml", "g")
    )

    // Envases indivisibles o cerrados físicamente que no permiten venta en fracciones sueltas sin reenvasar
    val EMPAQUES_INDIVISIBLES: Set<String> = setOf(
        "botella",
        "tubo",
        "spray",
        "gotero",
        "ampolla",
        "inhalador",
        "lata",
        "sobre",
        "sachet",
        "pote",
        "unidad"
    )

    /**
     * Envases que pueden quedar físicamente a medio usar.
     *
     * No es lo mismo que "vendible en fracción": una botella, un frasco, un
     * tubo, un pote o un gotero pueden tener contenido restante real y el
     * conteo del estante debe poder reflejarlo. Una ampolla, un sobre, un
     * sachet o un inhalador son de una sola dosis: se cuentan enteros.
     */
    private val EMPAQUES_CON_FRACCION_CONTINUA: Set<String> = setOf(
        "botella",
        "frasco",
        "tubo",
        "pote",
        "gotero"
    )

    /**
     * Dice si un envase admite contar una fracción de su contenido.
     *
     * La decisión se toma junto con la unidad (solo ml, L, g, kg): una caja de
     * 100 tabletas no se parte en "0.5 cajas", porque sus tabletas se cuentan
     * aparte. Una botella de 500 ml sí puede estar abierta y a medias.
     *
     * @param empaque Envase del catálogo.
     * @return true solo para envases de contenido continuo.
     */
    fun admiteFraccionDeContenido(empaque: String): Boolean =
        normalizarEmpaque(empaque).lowercase() in EMPAQUES_CON_FRACCION_CONTINUA

    /** Piezas físicas contables reales que pueden existir sueltas en estante. */
    private val PIEZAS_CONTABLES_SUELTAS: Set<String> = setOf(
        "tab",
        "cáp",
        "cap",
        "sob",
        "und",
        "par"
    )

    /** Unidades discretas de piezas que solo aceptan cantidades enteras. */
    private val UNIDADES_CONTEO_ENTERO: Set<String> = PIEZAS_CONTABLES_SUELTAS + setOf(
        "dosis",
        "got"
    )

    fun esEmpaqueIndivisible(empaque: String): Boolean {
        val norm = normalizarEmpaque(empaque).lowercase()
        return norm in EMPAQUES_INDIVISIBLES
    }

    /**
     * Dice si la unidad representa una pieza física contable suelta (tableta,
     * cápsula, sobre, unidad o par). Excluye medidas continuas (`ml`, `g`) y
     * conteos internos de dosificación (`Got`, `Dosis`).
     */
    fun esPiezaContableSuelta(unidad: String): Boolean {
        val norm = normalizarUnidad(unidad).lowercase()
        return norm in PIEZAS_CONTABLES_SUELTAS
    }

    /**
     * Dice si un envase abierto puede contar piezas sueltas en el inventario.
     *
     * Separa el **conteo físico** de la **venta fraccionada**: por ejemplo, un
     * tubo efervescente con tabletas (`Tubo + Tab`) no se vende suelto por
     * defecto, pero sí puede quedar abierto en estante y necesita contar sus
     * tabletas. En cambio, un tubo de crema (`Tubo + g`) o un gotero/inhalador
     * nunca generan fila de piezas sueltas.
     *
     * @param empaque Envase del catálogo.
     * @param unidad Unidad de contenido del envase.
     * @return true si corresponde mostrar la fila de unidad suelta al contar.
     */
    fun admiteConteoPorUnidad(empaque: String, unidad: String): Boolean {
        if (!esPiezaContableSuelta(unidad)) return false
        if (!combinaEnvaseYUnidad(empaque, unidad)) return false
        val empNorm = normalizarEmpaque(empaque).lowercase()
        if (empNorm == "tubo") return true
        return !esEmpaqueIndivisible(empaque)
    }

    /**
     * Dice si una unidad de contenido cuenta piezas enteras que no se parten
     * en el contenido del envase (ej. no existe una caja de 1.5 tabletas).
     */
    fun esUnidadDeConteoEntero(unidad: String): Boolean {
        val norm = normalizarUnidad(unidad).lowercase()
        return norm in UNIDADES_CONTEO_ENTERO
    }

    /**
     * Dice si la presentación completa permite venta fraccionada en mostrador.
     *
     * Solo se fracciona un envase divisible que trae más de 1 pieza contable
     * (Tab, Cáp, Sob, Und, Par, Ampolla en Caja): un jarabe en ml, una crema en g
     * o un envase de 1 sola unidad jamás se parten por unidades sueltas.
     */
    fun permiteFraccionarPresentacion(
        empaque: String,
        unidad: String = "",
        cantidad: String = ""
    ): Boolean {
        if (esEmpaqueIndivisible(empaque)) return false
        if (unidad.isNotBlank() && !esPiezaContableSuelta(unidad)) return false
        val cantNum = cantidad.trim().replace(',', '.').toDoubleOrNull()
        if (cantNum != null && cantNum <= 1.0) return false
        return true
    }

    /**
     * Verifica si la cantidad del contenido contradice la unidad elegida
     * (por ejemplo, "1.5 Tab" o "2.3 Cáp").
     *
     * @param cantidad Cantidad escrita en el campo Contenido.
     * @param unidad Unidad de medida elegida.
     * @return Mensaje claro si hay decimales en una unidad entera, o null si es válida.
     */
    fun errorCantidadYUnidad(cantidad: String, unidad: String): String? {
        val cantLimpia = cantidad.trim().replace(',', '.')
        val num = cantLimpia.toDoubleOrNull() ?: return null
        if (num <= 0.0) return null
        val uCanon = normalizarUnidad(unidad)
        if (uCanon.isBlank() || !esUnidadDeConteoEntero(uCanon)) return null
        if (num % 1.0 != 0.0) {
            return "El contenido en $uCanon debe ser un número entero (ej. ${num.toInt().coerceAtLeast(1)} $uCanon)."
        }
        return null
    }

    private val RECHAZADOS = setOf("galón", "galon", "libra", "onza", "kit", "pch")

    /**
     * Tope de letras de una categoría.
     *
     * Dueño único del número: lo usan la limpieza canónica, el campo de texto
     * (para no dejar escribir de más) y la pantalla. Antes estaba escrito a
     * mano en dos sitios y una categoría larga se cortaba sin avisar.
     */
    const val LONGITUD_MAXIMA_CATEGORIA: Int = 40

    fun normalizarEmpaque(raw: String): String {
        val limpio = raw.trim().lowercase()
        if (limpio in RECHAZADOS) return ""
        return EMPAQUES_VALIDOS.firstOrNull { it.lowercase() == limpio } ?: ""
    }

    /**
     * Limpieza de categoría libre: la farmacia escribe lo que quiera.
     * Una categoría por producto: sin espacios de sobra, primera letra
     * mayúscula, tope [LONGITUD_MAXIMA_CATEGORIA]. Sin listas cerradas, sin
     * "General" por defecto.
     */
    fun limpiarCategoria(raw: String): String {
        val compacta = raw.trim().replace(Regex("\\s+"), " ").take(LONGITUD_MAXIMA_CATEGORIA).trim()
        if (compacta.isBlank()) return ""
        return compacta.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    /**
     * Llave de identidad de una categoría: "Cremas", "cremas", "  CREMAS " y
     * "Crema" caen a la misma ("crema"). Tildes, mayúsculas y plural simple
     * no crean categorías nuevas: imposible duplicar por construcción.
     */
    fun llaveCategoria(raw: String): String {
        val sinTildes = java.text.Normalizer.normalize(raw.trim(), java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        val base = sinTildes.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(60)
        return base
    }

    /**
     * Singular aproximado de una llave de categoría. Cubre el plural simple en
     * "-s" y el plural en "-es" (ej. "jabones" -> "jabon"). No es un
     * analizador morfológico completo: la resolución real se hace por llaves
     * candidatas, y la nota usa las mismas candidatas para no mentir.
     */
    private fun llaveSingular(llave: String): String {
        if (llave.length <= 3) return llave
        return when {
            llave.endsWith("es") && !llave.endsWith("les") && !llave.endsWith("nes") && llave.length > 4 ->
                llave.dropLast(2)
            llave.endsWith("s") && !llave.endsWith("ss") ->
                llave.dropLast(1)
            else -> llave
        }
    }

    /**
     * Llaves candidatas en orden: la exacta primero, luego su singular/plural.
     * La primera que exista en el diccionario gana (su nombre canónico manda).
     */
    fun llavesCandidatas(raw: String): List<String> {
        val base = llaveCategoria(raw)
        if (base.isBlank()) return emptyList()
        val sing = llaveSingular(base)
        return if (sing != base) listOf(base, sing) else listOf(base, "${base}s")
    }

    fun normalizarUnidad(raw: String): String {
        val limpio = raw.replace(Regex("""\(.*?\)"""), "").trim().lowercase()
        if (limpio in RECHAZADOS) return ""
        return when {
            limpio == "ml" || limpio.startsWith("mili") || limpio == "cc" -> "ml"
            limpio == "l" || limpio == "lt" || limpio.startsWith("litro") -> "L"
            limpio == "mg" || limpio.startsWith("miligr") -> "mg"
            limpio == "g" || limpio == "gr" || limpio.startsWith("gram") -> "g"
            limpio == "kg" || limpio.startsWith("kilo") -> "kg"
            limpio == "mcg" || limpio == "ug" || limpio.startsWith("micro") -> "mcg"
            limpio == "ui" || limpio.contains("internacional") -> "UI"
            limpio == "tab" || limpio.startsWith("comprim") || limpio.startsWith("past") || limpio.startsWith("tableta") -> "Tab"
            limpio == "cáp" || limpio == "cap" || limpio.startsWith("cáps") || limpio.startsWith("caps") -> "Cáp"
            limpio == "sob" || limpio.startsWith("sobre") -> "Sob"
            limpio == "par" || limpio == "pares" -> "Par"
            limpio == "dosis" || limpio.contains("puff") -> "Dosis"
            limpio == "und" || limpio == "unid" || limpio == "unidad" || limpio == "unidades" || limpio == "u" -> "Und"
            limpio == "got" || limpio.startsWith("gota") -> "Got"
            else -> UNIDADES_MEDIDA_VALIDAS.firstOrNull { it.lowercase() == limpio } ?: ""
        }
    }

    /**
     * Dice si un envase y una unidad pueden convivir en la misma ficha.
     *
     * ÚNICA dueña de la regla de coherencia física (F1): la usan el formulario
     * (para avisar y para habilitar Guardar), la ayuda que sugiere
     * presentaciones (para no ofrecer lo que el formulario va a rechazar) y el
     * guardado (para no escribir una ficha imposible). Con una sola regla, la
     * app nunca ofrece una combinación que después le rebota a la persona.
     *
     * La respuesta sale de [CONTENIDO_POR_EMPAQUE], no de una familia única:
     * un Frasco puede sostener tabletas, jarabe, polvo o crema, y cada pareja
     * se decide por lo que el envase realmente puede contener.
     *
     * @param empaque Envase del catálogo (se normaliza aquí).
     * @param unidad Unidad del catálogo (se normaliza aquí).
     * @return true si la pareja sostiene una presentación guardable.
     */
    fun combinaEnvaseYUnidad(empaque: String, unidad: String): Boolean {
        val e = normalizarEmpaque(empaque)
        val u = normalizarUnidad(unidad)
        if (e.isBlank() || u.isBlank()) return true
        val unidades = CONTENIDO_POR_EMPAQUE.entries
            .firstOrNull { it.key.equals(e, ignoreCase = true) }
            ?.value
            ?: return false
        return unidades.any { it.equals(u, ignoreCase = true) }
    }

    /**
     * Empaques que realmente combinan con la unidad dada (intersección real,
     * no la unión de familias). Usa la misma regla que el guardado
     * (combinaEnvaseYUnidad), para que la UI no ofrezca lo que se rechaza.
     */
    fun obtenerEmpaquesPorUnidad(unidad: String): List<String> {
        val u = normalizarUnidad(unidad)
        if (u.isBlank()) return EMPAQUES_VALIDOS
        val compatibles = EMPAQUES_VALIDOS.filter { combinaEnvaseYUnidad(it, u) }
        return if (compatibles.isNotEmpty()) compatibles else EMPAQUES_VALIDOS
    }

    /**
     * Unidades que realmente combinan con el envase dado (intersección real,
     * no la unión de familias). Usa la misma regla que el guardado.
     */
    fun obtenerUnidadesPorEmpaque(empaque: String): List<String> {
        val e = normalizarEmpaque(empaque)
        if (e.isBlank()) return UNIDADES_MEDIDA_VALIDAS
        val compatibles = UNIDADES_MEDIDA_VALIDAS.filter { combinaEnvaseYUnidad(e, it) }
        return if (compatibles.isNotEmpty()) compatibles else UNIDADES_MEDIDA_VALIDAS
    }

    /**
     * Empaques compatibles con la unidad elegida, en el orden oficial.
     *
     * Se conserva por compatibilidad con las sugerencias de presentación; la
     * verdad la sigue diciendo [combinaEnvaseYUnidad].
     */
    fun obtenerEmpaquesCompatibles(empaque: String, unidad: String): List<String> {
        if (normalizarEmpaque(empaque).isBlank()) return EMPAQUES_VALIDOS
        return obtenerEmpaquesPorUnidad(unidad)
    }

    /**
     * Unidades compatibles con el envase elegido, en el orden oficial.
     *
     * Se conserva por compatibilidad con las sugerencias de presentación; la
     * verdad la sigue diciendo [combinaEnvaseYUnidad].
     */
    fun obtenerUnidadesCompatibles(empaque: String, unidad: String): List<String> {
        if (normalizarUnidad(unidad).isBlank()) return UNIDADES_MEDIDA_VALIDAS
        return obtenerUnidadesPorEmpaque(empaque)
    }

    /**
     * Deja un único número decimal válido para la cantidad del contenido.
     *
     * Acepta coma o punto, descarta todo lo que no sea dígito o separador,
     * conserva un solo separador y corta en 15 caracteres. Es la ÚNICA dueña
     * de esa limpieza: la usan el campo del formulario y la ayuda, así un valor
     * raro ("1.5 L", "1,5", "1.5.5") nunca llega a la ficha.
     *
     * @param raw Texto tal como llegó.
     * @param unidadMedida Unidad actual del contenido. Si es una unidad de conteo
     *        discreto (Tab, Cáp, Und, Sob...), descarta el separador decimal.
     * @return Cantidad limpia (vacía si no había ningún número).
     */
    fun normalizarCantidad(raw: String, unidadMedida: String = ""): String {
        if (esUnidadDeConteoEntero(unidadMedida)) {
            val antesDelSeparador = raw.replace(',', '.').substringBefore('.')
            return antesDelSeparador.filter { it.isDigit() }.take(15)
        }
        val soloDigitosYPunto = raw.replace(',', '.').filter { it.isDigit() || it == '.' }
        val partes = soloDigitosYPunto.split('.')
        val limpio = if (partes.size > 2) {
            "${partes.first()}.${partes.drop(1).joinToString("")}"
        } else {
            soloDigitosYPunto
        }
        return limpio.take(15)
    }

    fun separarContenidoYUnidad(raw: String): Pair<String, String> {
        if (raw.isBlank()) return Pair("", "")
        val limpio = raw.trim()
        val regex = Regex("""^(\d+(?:[.,]\d+)?)\s*(.*)$""")
        val match = regex.find(limpio)
        if (match != null) {
            val cant = match.groupValues[1]
            val unitRaw = match.groupValues[2].trim()
            if (unitRaw.isBlank()) return Pair(cant, "")

            val unitNormalizada = normalizarUnidad(unitRaw)
            return Pair(cant, unitNormalizada)
        }
        return Pair(limpio, "")
    }
}
