package com.app.administradorfarmadon.inventario.crearproductogeneral.datos

/**
 * Catálogo canónico de empaques comerciales y unidades de medida estándar en Farmadon (Enterprise SaaS).
 * Fuente única de verdad física y comercial para Crear Producto, Editar Producto y Precios/Presentaciones.
 */
object CatalogoEmpaques {

    enum class FamiliaFisica(
        val etiqueta: String,
        val empaquesCompatibles: List<String>,
        val unidadesCompatibles: List<String>,
        val unidadKardexSugerida: String
    ) {
        SOLIDO_ORAL(
            etiqueta = "Sólidos Orales / Dosificados",
            empaquesCompatibles = listOf("Caja", "Blíster", "Sobre", "Tira", "Frasco", "Unidad"),
            unidadesCompatibles = listOf("Tab", "Cáp", "Sob", "g", "Und"),
            unidadKardexSugerida = "Tab"
        ),
        LIQUIDO_VOLUMEN(
            etiqueta = "Líquidos / Volumen",
            empaquesCompatibles = listOf("Frasco", "Botella", "Gotero", "Ampolla", "Spray", "Caja", "Sachet", "Bolsa", "Unidad"),
            unidadesCompatibles = listOf("ml", "L", "Got"),
            unidadKardexSugerida = "ml"
        ),
        TOPICOS_PESO(
            etiqueta = "Tópicos / Masa (Gramos)",
            empaquesCompatibles = listOf("Tubo", "Pote", "Sachet", "Frasco", "Caja", "Unidad"),
            unidadesCompatibles = listOf("g", "mg"),
            unidadKardexSugerida = "g"
        ),
        TOPICOS_VOLUMEN(
            etiqueta = "Tópicos / Volumen (Mililitros)",
            empaquesCompatibles = listOf("Tubo", "Pote", "Sachet", "Frasco", "Caja", "Unidad"),
            unidadesCompatibles = listOf("ml", "L"),
            unidadKardexSugerida = "ml"
        ),
        DOSIS_MEDIDA(
            etiqueta = "Dosis / UI / Medidas",
            empaquesCompatibles = listOf("Inhalador", "Spray", "Lata", "Frasco", "Ampolla", "Caja", "Unidad"),
            unidadesCompatibles = listOf("UI", "Dosis"),
            unidadKardexSugerida = "Dosis"
        ),
        AEROSOLES(
            etiqueta = "Aerosoles / Inhaladores",
            empaquesCompatibles = listOf("Inhalador", "Spray", "Lata", "Frasco", "Caja", "Unidad"),
            unidadesCompatibles = listOf("Dosis", "ml"),
            unidadKardexSugerida = "Dosis"
        ),
        PESO_MASA(
            etiqueta = "Peso / Granel / Polvos",
            empaquesCompatibles = listOf("Pote", "Lata", "Bolsa", "Caja", "Paquete", "Unidad"),
            unidadesCompatibles = listOf("g", "kg"),
            unidadKardexSugerida = "g"
        ),
        INSUMOS_PIEZAS(
            etiqueta = "Insumos / Conteo Unitario",
            empaquesCompatibles = listOf("Caja", "Paquete", "Bolsa", "Tira", "Unidad"),
            unidadesCompatibles = listOf("Und", "Par"),
            unidadKardexSugerida = "Und"
        )
    }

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

    /** Unidades discretas de piezas que solo aceptan cantidades enteras. */
    private val UNIDADES_CONTEO_ENTERO: Set<String> = setOf(
        "tab",
        "cáp",
        "cap",
        "sob",
        "und",
        "par",
        "dosis",
        "got"
    )

    fun esEmpaqueIndivisible(empaque: String): Boolean {
        val norm = normalizarEmpaque(empaque).lowercase()
        return norm in EMPAQUES_INDIVISIBLES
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
        val u = normalizarUnidad(unidad).lowercase()
        if (u.isNotBlank() && u !in setOf("tab", "cáp", "sob", "und", "par")) return false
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

    fun detectarFamiliaFisica(empaque: String, unidad: String): FamiliaFisica {
        val u = normalizarUnidad(unidad).lowercase()
        val e = normalizarEmpaque(empaque).lowercase()

        return when {
            u in listOf("ui") || (e in listOf("inhalador", "spray", "ampolla") && u in listOf("ui", "dosis")) -> FamiliaFisica.DOSIS_MEDIDA
            e in listOf("tubo", "sachet", "pote") && u in listOf("g", "mg") -> FamiliaFisica.TOPICOS_PESO
            e in listOf("tubo", "sachet", "pote") && u in listOf("ml", "l") -> FamiliaFisica.TOPICOS_VOLUMEN
            e in listOf("inhalador", "spray") || u == "dosis" -> FamiliaFisica.AEROSOLES
            u in listOf("tab", "cáp", "sob") || e in listOf("blíster", "sobre") -> FamiliaFisica.SOLIDO_ORAL
            u in listOf("ml", "l", "got") || e in listOf("botella", "frasco", "gotero", "ampolla") -> FamiliaFisica.LIQUIDO_VOLUMEN
            u in listOf("g", "kg", "mcg") -> FamiliaFisica.PESO_MASA
            u in listOf("par", "und") || e in listOf("paquete", "bolsa", "tira", "unidad") -> FamiliaFisica.INSUMOS_PIEZAS
            else -> FamiliaFisica.SOLIDO_ORAL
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
     * La familia se decide con la pareja completa: un envase y una unidad que
     * pertenecen a familias distintas no forman una presentación válida.
     *
     * @param empaque Envase del catálogo (se normaliza aquí).
     * @param unidad Unidad del catálogo (se normaliza aquí).
     * @return true si la pareja sostiene una presentación guardable.
     */
    fun combinaEnvaseYUnidad(empaque: String, unidad: String): Boolean {
        val e = normalizarEmpaque(empaque)
        val u = normalizarUnidad(unidad)
        if (e.isBlank() || u.isBlank()) return true
        val familia = detectarFamiliaFisica(e, u)
        return familia.empaquesCompatibles.any { it.equals(e, ignoreCase = true) } &&
            familia.unidadesCompatibles.any { it.equals(u, ignoreCase = true) }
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

    fun obtenerEmpaquesCompatibles(empaque: String, unidad: String): List<String> {
        val familia = detectarFamiliaFisica(empaque, unidad)
        return familia.empaquesCompatibles
    }

    fun obtenerUnidadesCompatibles(empaque: String, unidad: String): List<String> {
        val familia = detectarFamiliaFisica(empaque, unidad)
        return familia.unidadesCompatibles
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
