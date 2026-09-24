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
            unidadesCompatibles = listOf("Tab", "Cáp", "Sob", "mg", "g", "Und"),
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
            unidadesCompatibles = listOf("g", "kg", "mg", "mcg"),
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
        "lata"
    )

    fun esEmpaqueIndivisible(empaque: String): Boolean {
        val norm = normalizarEmpaque(empaque).lowercase()
        return norm in EMPAQUES_INDIVISIBLES
    }

    fun esEmpaqueFraccionablePermitido(empaque: String): Boolean {
        return !esEmpaqueIndivisible(empaque)
    }

    private val RECHAZADOS = setOf("galón", "galon", "libra", "onza", "kit", "pch")

    fun normalizarEmpaque(raw: String): String {
        val limpio = raw.trim().lowercase()
        if (limpio in RECHAZADOS) return ""
        return EMPAQUES_VALIDOS.firstOrNull { it.lowercase() == limpio } ?: ""
    }

    /**
     * Limpieza de categoría libre: la farmacia escribe lo que quiera.
     * Una categoría por producto: sin espacios de sobra, primera letra
     * mayúscula, tope 40 letras. Sin listas cerradas, sin "General" por defecto.
     */
    fun limpiarCategoria(raw: String): String {
        val compacta = raw.trim().replace(Regex("\\s+"), " ").take(40).trim()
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
        return sinTildes.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(60)
    }

    private fun llaveSingular(llave: String): String =
        if (llave.length > 4 && llave.endsWith("s") && !llave.endsWith("ss")) llave.dropLast(1) else llave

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

    fun obtenerEmpaquesPorUnidad(unidad: String): List<String> {
        val u = normalizarUnidad(unidad)
        if (u.isBlank()) return EMPAQUES_VALIDOS
        val familia = FamiliaFisica.entries.firstOrNull { fam -> fam.unidadesCompatibles.any { it.equals(u, ignoreCase = true) } }
        return familia?.empaquesCompatibles ?: EMPAQUES_VALIDOS
    }

    fun obtenerUnidadesPorEmpaque(empaque: String): List<String> {
        val e = normalizarEmpaque(empaque)
        if (e.isBlank()) return UNIDADES_MEDIDA_VALIDAS
        val familia = FamiliaFisica.entries.firstOrNull { fam -> fam.empaquesCompatibles.any { it.equals(e, ignoreCase = true) } }
        return familia?.unidadesCompatibles ?: UNIDADES_MEDIDA_VALIDAS
    }

    fun obtenerEmpaquesCompatibles(empaque: String, unidad: String): List<String> {
        val familia = detectarFamiliaFisica(empaque, unidad)
        return familia.empaquesCompatibles
    }

    fun obtenerUnidadesCompatibles(empaque: String, unidad: String): List<String> {
        val familia = detectarFamiliaFisica(empaque, unidad)
        return familia.unidadesCompatibles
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
