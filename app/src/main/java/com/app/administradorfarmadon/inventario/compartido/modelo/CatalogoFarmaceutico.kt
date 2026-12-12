package com.app.administradorfarmadon.inventario.compartido.modelo

import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper

/**
 * Catálogo canónico de la dosis y coherencia farmacéutica (R25, F1, R18).
 *
 * La dosis vive separada del envase: `concentracion` guarda el valor
 * ("500", "500/125") y `concentracionUnidad` guarda su unidad de catálogo
 * ("mg", "mg/5mL"). `medidaConcentracion` es solo el espejo del envase
 * ("30 Tab") y nunca se lee como dosis.
 *
 * La coherencia se decide por pareja (forma + envase + unidad de contenido),
 * no por listas sueltas: cada forma declara exactamente qué unidades acepta
 * en cada envase. Así la interfaz no ofrece una pareja que el guardado va a
 * rechazar y el catálogo físico no contradice la ficha clínica.
 *
 * Kotlin puro: sin Android, Firebase ni Compose. Se prueba en JVM.
 */
object CatalogoFarmaceutico {

    /** Límite máximo de caracteres para el registro sanitario. */
    const val REGISTRO_SANITARIO_MAXIMO = 60

    /**
     * Tope lógico del contenido de un envase (ej. 10000 tabletas o 10000 ml).
     * Evita fichas absurdas por un dedo de más al teclear la cantidad.
     */
    const val CONTENIDO_ENVASE_MAXIMO = 10000.0

    /**
     * Regla física y clínica de una familia de formas farmacéuticas.
     *
     * @property contenidoPorEmpaque Unidades de contenido que esa forma admite
     *        en cada envase concreto. Es la verdad clínica por pareja.
     * @property unidadesConcentracion Unidades de dosis válidas para esa forma.
     */
    private data class PerfilForma(
        val contenidoPorEmpaque: Map<String, Set<String>>,
        val unidadesConcentracion: Set<String>
    ) {
        /** Envases donde esa forma puede existir. */
        val empaquesCompatibles: Set<String>
            get() = contenidoPorEmpaque.keys

        /** Unión de unidades de contenido de la forma, para filtros parciales. */
        val unidadesContenido: Set<String>
            get() = contenidoPorEmpaque.values.flatten().toSet()

        /**
         * Unidades que esa forma admite en un envase concreto.
         *
         * La comparación ignora mayúsculas y tildes para que "Blister" y
         * "Blíster" no creen dos reglas distintas.
         */
        fun unidadesPara(empaque: String): Set<String> {
            val clave = claveEmpaque(empaque)
            return contenidoPorEmpaque.entries
                .firstOrNull { claveEmpaque(it.key) == clave }
                ?.value
                .orEmpty()
        }
    }

    /** Pareja clínica canónica, expuesta para la prueba de cero contradicciones. */
    internal data class ParContenido(
        val forma: String,
        val empaque: String,
        val unidad: String
    )

    private fun perfil(
        concentracion: Set<String>,
        vararg contenido: Pair<String, Set<String>>
    ): PerfilForma = PerfilForma(contenido.toMap(), concentracion)

    private val CONCENTRACION_SOLIDA = setOf("mg", "g", "mcg", "UI")
    private val CONCENTRACION_TOPICA = setOf("mg", "g", "mcg", "UI", "%")
    private val CONCENTRACION_LIQUIDA = setOf("mg", "g", "mcg", "UI", "%", "mg/mL", "mg/5mL", "UI/mL")
    private val CONCENTRACION_TODAS = setOf("mg", "g", "mcg", "UI", "%", "mg/mL", "mg/5mL", "UI/mL")

    private val EMPAQUES_OTRO: List<String> = listOf(
        "Caja", "Frasco", "Botella", "Tubo", "Blíster", "Ampolla", "Sobre",
        "Gotero", "Spray", "Lata", "Bolsa", "Pote", "Inhalador", "Sachet",
        "Tira", "Paquete", "Unidad"
    )

    private val UNIDADES_CONTENIDO_OTRO: Set<String> = setOf(
        "Tab", "Cáp", "Sob", "Und", "Par", "ml", "L", "Got", "g", "kg", "Dosis"
    )

    /**
     * Matriz canónica por forma farmacéutica (SSOT - R25).
     *
     * Cada forma declara el contenido real de cada envase. No hay productos
     * cartesianos: un Frasco de tabletas acepta Tab/Cáp, un Frasco de polvo
     * acepta g/kg y un Frasco de jarabe acepta ml/L, sin mezclarse entre sí.
     */
    private val PERFILES_POR_FORMA: Map<String, PerfilForma> = buildMap {
        val solidosOrales = perfil(
            CONCENTRACION_SOLIDA,
            "Caja" to setOf("Tab", "Cáp", "Und"),
            "Blíster" to setOf("Tab", "Cáp", "Und"),
            "Frasco" to setOf("Tab", "Cáp"),
            "Sobre" to setOf("Tab", "Cáp"),
            "Tira" to setOf("Tab", "Cáp", "Und"),
            "Unidad" to setOf("Tab", "Cáp", "Und")
        )
        listOf("TABLETA", "CAPSULA", "COMPRIMIDO", "GRAGEA").forEach { put(it, solidosOrales) }

        put(
            "EFERVESCENTE",
            perfil(
                CONCENTRACION_SOLIDA,
                "Caja" to setOf("Tab", "Und"),
                "Tubo" to setOf("Tab", "Und"),
                "Sobre" to setOf("Tab"),
                "Blíster" to setOf("Tab"),
                "Frasco" to setOf("Tab"),
                "Tira" to setOf("Tab"),
                "Unidad" to setOf("Tab", "Und")
            )
        )

        val polvosYGranulados = perfil(
            CONCENTRACION_TOPICA,
            "Caja" to setOf("Sob", "Und"),
            "Sobre" to setOf("g"),
            "Frasco" to setOf("g", "kg"),
            "Pote" to setOf("g", "kg"),
            "Lata" to setOf("g", "kg"),
            "Sachet" to setOf("g"),
            "Bolsa" to setOf("Sob", "g", "kg"),
            "Unidad" to setOf("g", "Und")
        )
        listOf("POLVO", "GRANULADO").forEach { put(it, polvosYGranulados) }

        val liquidosOralesYTopicos = perfil(
            CONCENTRACION_LIQUIDA,
            "Frasco" to setOf("ml", "L"),
            "Botella" to setOf("ml", "L"),
            "Caja" to setOf("Und"),
            "Sachet" to setOf("ml"),
            "Sobre" to setOf("ml"),
            "Unidad" to setOf("ml", "Und")
        )
        listOf("JARABE", "SUSPENSION", "LOCION", "SHAMPOO").forEach { put(it, liquidosOralesYTopicos) }

        put(
            "SOLUCION",
            perfil(
                CONCENTRACION_LIQUIDA,
                "Frasco" to setOf("ml", "L", "Got"),
                "Botella" to setOf("ml", "L"),
                "Gotero" to setOf("ml", "Got"),
                "Ampolla" to setOf("ml"),
                "Spray" to setOf("ml", "L", "Got"),
                "Caja" to setOf("Und"),
                "Bolsa" to setOf("ml", "L"),
                "Sachet" to setOf("ml"),
                "Unidad" to setOf("ml", "Und")
            )
        )

        put(
            "GOTAS",
            perfil(
                CONCENTRACION_LIQUIDA,
                "Gotero" to setOf("ml", "Got"),
                "Frasco" to setOf("ml", "Got"),
                "Caja" to setOf("Und"),
                "Unidad" to setOf("ml", "Und")
            )
        )

        val inyectables = perfil(
            CONCENTRACION_LIQUIDA,
            "Ampolla" to setOf("ml"),
            "Frasco" to setOf("ml", "g"),
            "Caja" to setOf("Und"),
            "Unidad" to setOf("Und")
        )
        listOf("AMPOLLA", "INYECTABLE", "SOLUCION INYECTABLE").forEach { put(it, inyectables) }

        val semisolidosTopicos = perfil(
            CONCENTRACION_TOPICA,
            "Tubo" to setOf("g", "mg", "ml"),
            "Pote" to setOf("g", "mg", "ml"),
            "Frasco" to setOf("g", "mg", "ml"),
            "Sachet" to setOf("g", "mg", "ml"),
            "Sobre" to setOf("g", "mg", "ml"),
            "Caja" to setOf("Und"),
            "Unidad" to setOf("g", "ml", "Und")
        )
        listOf("CREMA", "POMADA", "GEL", "UNGUENTO").forEach { put(it, semisolidosTopicos) }

        put(
            "JABON",
            perfil(
                CONCENTRACION_TOPICA,
                "Caja" to setOf("Und"),
                "Frasco" to setOf("ml", "L", "g"),
                "Botella" to setOf("ml", "L", "g"),
                "Pote" to setOf("g", "ml"),
                "Paquete" to setOf("Und"),
                "Unidad" to setOf("Und", "g")
            )
        )

        val aerosoles = perfil(
            CONCENTRACION_LIQUIDA,
            "Inhalador" to setOf("Dosis"),
            "Spray" to setOf("ml", "L", "Dosis", "Und"),
            "Frasco" to setOf("ml", "Dosis"),
            "Lata" to setOf("ml", "L", "Dosis", "Und"),
            "Caja" to setOf("Und"),
            "Unidad" to setOf("Und")
        )
        listOf("INHALADOR", "SUSPENSION AEROSOL", "SPRAY").forEach { put(it, aerosoles) }

        val supositoriosYOvulos = perfil(
            CONCENTRACION_TOPICA,
            "Caja" to setOf("Und"),
            "Blíster" to setOf("Und"),
            "Tira" to setOf("Und"),
            "Sobre" to setOf("Und"),
            "Unidad" to setOf("Und")
        )
        listOf("SUPOSITORIO", "OVULO").forEach { put(it, supositoriosYOvulos) }

        put(
            "PARCHE",
            perfil(
                CONCENTRACION_TOPICA,
                "Caja" to setOf("Und"),
                "Sobre" to setOf("Und"),
                "Sachet" to setOf("Und"),
                "Paquete" to setOf("Und"),
                "Unidad" to setOf("Und")
            )
        )

        put(
            "OTRO",
            perfil(
                CONCENTRACION_TODAS,
                *EMPAQUES_OTRO.map { emp ->
                    emp to com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
                        .obtenerUnidadesPorEmpaque(emp)
                        .toSet()
                }.toTypedArray()
            )
        )
    }

    private fun claveUnidad(raw: String): String =
        IdentidadProductoHelper.sinTildes(raw.trim().lowercase()).replace(" ", "")

    private fun nombreForma(formaCanonica: String): String =
        formaCanonica.lowercase().replaceFirstChar { it.titlecase() }

    /**
     * Todas las parejas clínicas canónicas, sin el cajón "OTRO".
     *
     * La usa la prueba que exige que ningún par clínico sea rechazado por el
     * catálogo físico. Es interna: no es API de pantalla.
     */
    internal fun paresDeContenido(): List<ParContenido> =
        PERFILES_POR_FORMA.entries
            .filter { it.key != "OTRO" }
            .flatMap { (forma, perfil) ->
                perfil.contenidoPorEmpaque.flatMap { (empaque, unidades) ->
                    unidades.map { ParContenido(forma, empaque, it) }
                }
            }

    /**
     * Unidades de concentración válidas según la forma farmacéutica elegida.
     *
     * Si la forma está vacía o no pertenece al catálogo, devuelve todas las
     * unidades oficiales de concentración.
     */
    fun obtenerUnidadesConcentracionPorForma(forma: String): List<String> {
        val formaCanonica = normalizarForma(forma)
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return UNIDADES_CONCENTRACION
        return UNIDADES_CONCENTRACION.filter { unidad ->
            perfil.unidadesConcentracion.any { it.equals(unidad, ignoreCase = true) }
        }
    }

    /**
     * Empaques comerciales compatibles con la forma farmacéutica elegida.
     */
    fun obtenerEmpaquesPorForma(forma: String, todosLosEmpaques: List<String>): List<String> {
        val formaCanonica = normalizarForma(forma)
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return todosLosEmpaques
        val filtrados = todosLosEmpaques.filter { emp ->
            perfil.empaquesCompatibles.any { it.equals(emp, ignoreCase = true) }
        }
        return if (filtrados.isNotEmpty()) filtrados else todosLosEmpaques
    }

    /**
     * Unidades de contenido compatibles con la forma farmacéutica elegida.
     *
     * Es la unión de la forma. Cuando ya hay un envase elegido, usa la
     * sobrecarga con [empaque] para respetar la pareja exacta.
     */
    fun obtenerUnidadesContenidoPorForma(forma: String, todasLasUnidades: List<String>): List<String> {
        val formaCanonica = normalizarForma(forma)
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return todasLasUnidades
        val filtradas = todasLasUnidades.filter { uni ->
            val uClave = claveUnidad(uni)
            perfil.unidadesContenido.any { claveUnidad(it) == uClave }
        }
        return if (filtradas.isNotEmpty()) filtradas else todasLasUnidades
    }

    /**
     * Unidades de contenido que la forma admite en un envase concreto.
     *
     * Es la verdad por pareja: si la forma no declara ese envase, devuelve la
     * unión de la forma para no bloquear una elección parcial.
     */
    fun obtenerUnidadesContenidoPorForma(
        forma: String,
        empaque: String,
        todasLasUnidades: List<String>
    ): List<String> {
        val formaCanonica = normalizarForma(forma)
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return todasLasUnidades
        val unidades = perfil.unidadesPara(empaque)
        if (unidades.isEmpty()) return obtenerUnidadesContenidoPorForma(forma, todasLasUnidades)
        val filtradas = todasLasUnidades.filter { uni ->
            val uClave = claveUnidad(uni)
            unidades.any { claveUnidad(it) == uClave }
        }
        return if (filtradas.isNotEmpty()) filtradas else todasLasUnidades
    }

    /**
     * Formas farmacéuticas compatibles con lo que la persona ya eligió en
     * concentración, envase o unidad del contenido.
     *
     * Si el filtro deja la lista vacía (caso extremo), devuelve el catálogo
     * completo para no bloquear la elección.
     */
    fun obtenerFormasCompatibles(
        empaque: String = "",
        unidadContenido: String = "",
        concentracionFarmaceutica: String = ""
    ): List<String> {
        val empTrim = empaque.trim()
        val uniTrim = unidadContenido.trim()
        val (_, dosisUni) = separarDosis(concentracionFarmaceutica)
        if (empTrim.isBlank() && uniTrim.isBlank() && dosisUni.isBlank()) {
            return FORMAS_FARMACEUTICAS
        }
        val compatibles = FORMAS_FARMACEUTICAS.filter { forma ->
            (empTrim.isBlank() || errorFormaYEmpaque(forma, empTrim) == null) &&
                (uniTrim.isBlank() || errorFormaYUnidad(forma, uniTrim) == null) &&
                (empTrim.isBlank() || uniTrim.isBlank() ||
                    errorFormaEmpaqueYUnidad(forma, empTrim, uniTrim) == null) &&
                (dosisUni.isBlank() || errorFormaYConcentracion(forma, dosisUni) == null)
        }
        return if (compatibles.isNotEmpty()) compatibles else FORMAS_FARMACEUTICAS
    }

    /**
     * Dice si la forma farmacéutica contradice el envase comercial elegido.
     *
     * Un jarabe no viene en blíster ni una tableta viene en tubo o ampolla.
     *
     * @param forma Forma farmacéutica elegida.
     * @param empaque Envase elegido ("Caja", "Blíster", "Tubo"...).
     * @return Mensaje claro para la persona, o null si combinan bien.
     */
    fun errorFormaYEmpaque(forma: String, empaque: String): String? {
        val formaCanonica = normalizarForma(forma)
        val empLimpio = empaque.trim()
        if (formaCanonica.isBlank() || empLimpio.isBlank()) return null
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return null
        val combina = perfil.empaquesCompatibles.any {
            IdentidadProductoHelper.sinTildes(it.lowercase()) ==
                IdentidadProductoHelper.sinTildes(empLimpio.lowercase())
        }
        if (combina) return null
        val sugeridos = perfil.empaquesCompatibles.take(3).joinToString(", ")
        return "La forma ${nombreForma(formaCanonica)} no viene en $empLimpio. " +
            "Usa un envase compatible ($sugeridos)."
    }

    /**
     * Dice si la forma farmacéutica contradice la unidad del contenido del envase.
     *
     * Es una revisión de forma: si la unidad existe para esa forma en algún
     * envase, no la bloquea. La pareja exacta la decide
     * [errorFormaEmpaqueYUnidad] cuando ya hay envase.
     *
     * @param forma Forma farmacéutica elegida (texto del catálogo).
     * @param unidadContenido Unidad del contenido del envase ("Tab", "ml"...).
     * @return Mensaje para la persona, o null si no hay contradicción.
     */
    fun errorFormaYUnidad(forma: String, unidadContenido: String): String? {
        val formaCanonica = normalizarForma(forma)
        val uniLimpia = unidadContenido.trim()
        if (formaCanonica.isBlank() || uniLimpia.isBlank()) return null
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return null
        val unidad = claveUnidad(uniLimpia)
        val combina = perfil.unidadesContenido.any { claveUnidad(it) == unidad }
        if (combina) return null
        val sugeridas = perfil.unidadesContenido.take(3).joinToString(", ")
        return when {
            unidad in setOf("tab", "cap") ->
                "La forma ${nombreForma(formaCanonica)} no se cuenta en tabletas o cápsulas. " +
                    "Revisa la forma o usa: $sugeridas."
            else ->
                "La forma ${nombreForma(formaCanonica)} no se mide en $uniLimpia. " +
                    "Revisa la forma o usa: $sugeridas."
        }
    }

    /**
     * Dice si una forma acepta una unidad de contenido en un envase concreto.
     *
     * Es la verdad por pareja: evita que una forma permita "Frasco + Und"
     * solo porque "Und" existe para otro envase de la misma forma.
     *
     * @param forma Forma farmacéutica elegida.
     * @param empaque Envase elegido.
     * @param unidadContenido Unidad del contenido elegida.
     * @return Mensaje para la persona, o null si la pareja es válida.
     */
    fun errorFormaEmpaqueYUnidad(
        forma: String,
        empaque: String,
        unidadContenido: String
    ): String? {
        val formaCanonica = normalizarForma(forma)
        val empLimpio = empaque.trim()
        val uniLimpia = unidadContenido.trim()
        if (formaCanonica.isBlank() || empLimpio.isBlank() || uniLimpia.isBlank()) {
            return null
        }
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return null
        val unidades = perfil.unidadesPara(empLimpio)
        if (unidades.isEmpty()) {
            return errorFormaYEmpaque(formaCanonica, empLimpio)
        }
        val unidad = claveUnidad(uniLimpia)
        val combina = unidades.any { claveUnidad(it) == unidad }
        if (combina) return null
        val sugeridas = unidades.take(5).joinToString(", ")
        return "La forma ${nombreForma(formaCanonica)} no combina $empLimpio con $uniLimpia. " +
            "Usa: $sugeridas."
    }

    /**
     * Dice si la unidad de la concentración contradice la forma farmacéutica.
     *
     * Una tableta no tiene concentración en mg/mL ni en %: cada forma acepta
     * solo las unidades de dosis que existen para ella.
     *
     * @param forma Forma farmacéutica elegida.
     * @param unidadConcentracion Unidad de la dosis ("mg", "mg/mL"...).
     * @return Mensaje para la persona, o null si no hay contradicción.
     */
    fun errorFormaYConcentracion(forma: String, unidadConcentracion: String): String? {
        val formaCanonica = normalizarForma(forma)
        val uniLimpia = unidadConcentracion.trim()
        if (formaCanonica.isBlank() || uniLimpia.isBlank()) return null
        val perfil = PERFILES_POR_FORMA[formaCanonica] ?: return null
        val unidad = claveUnidad(uniLimpia)
        val combina = perfil.unidadesConcentracion.any { claveUnidad(it) == unidad }
        if (combina) return null
        val sugeridas = perfil.unidadesConcentracion.joinToString(", ")
        return "La concentración en $uniLimpia no combina con la forma ${nombreForma(formaCanonica)}. " +
            "Usa: $sugeridas."
    }

    /** Catálogo canónico de condiciones comerciales. */
    val CONDICIONES_COMERCIALES: List<String> = listOf("COMERCIAL", "GENERICO")

    /**
     * Lleva un texto a su condición comercial de catálogo ("COMERCIAL" o "GENERICO").
     */
    fun normalizarCondicionComercial(raw: String): String {
        val limpio = IdentidadProductoHelper.sinTildes(raw.trim().uppercase())
        return CONDICIONES_COMERCIALES.firstOrNull { IdentidadProductoHelper.sinTildes(it) == limpio } ?: ""
    }

    /** Catálogo canónico de formas farmacéuticas. */
    val FORMAS_FARMACEUTICAS: List<String> = listOf(
        "TABLETA",
        "CAPSULA",
        "JARABE",
        "SUSPENSION",
        "SOLUCION",
        "CREMA",
        "POMADA",
        "GEL",
        "UNGUENTO",
        "AMPOLLA",
        "INYECTABLE",
        "GOTAS",
        "SUPOSITORIO",
        "OVULO",
        "INHALADOR",
        "SPRAY",
        "PARCHE",
        "POLVO",
        "GRANULADO",
        "LOCION",
        "JABON",
        "SHAMPOO",
        "EFERVESCENTE",
        "COMPRIMIDO",
        "GRAGEA",
        "SOLUCION INYECTABLE",
        "SUSPENSION AEROSOL",
        "OTRO"
    )

    /**
     * Normaliza la forma farmacéutica ingresada contra el catálogo oficial.
     * Devuelve la forma canónica si coincide de manera exacta (sin tildes ni mayúsculas),
     * o vacío ("") si el texto no pertenece al catálogo oficial.
     */
    fun normalizarForma(raw: String): String {
        val limpio = IdentidadProductoHelper.sinTildes(raw.trim().uppercase())
        if (limpio.isBlank()) return ""
        return FORMAS_FARMACEUTICAS.firstOrNull { IdentidadProductoHelper.sinTildes(it) == limpio } ?: ""
    }

    /**
     * Unidades válidas para la dosis real de un medicamento.
     *
     * No incluye unidades de volumen o bulto de envase ("ml", "L", "kg") para
     * que la persona nunca confunda el tamaño del frasco con la concentración.
     */
    val UNIDADES_CONCENTRACION: List<String> = listOf(
        "mg",
        "g",
        "mcg",
        "UI",
        "%",
        "mg/mL",
        "mg/5mL",
        "UI/mL"
    )

    /** Nombres escritos por la persona que caen a la misma unidad canónica. */
    private val ALIAS: Map<String, String> = mapOf(
        "miligramo" to "mg",
        "miligramos" to "mg",
        "gramo" to "g",
        "gramos" to "g",
        "microgramo" to "mcg",
        "microgramos" to "mcg",
        "ug" to "mcg",
        "unidadinternacional" to "UI",
        "unidadesinternacionales" to "UI",
        "ui" to "UI",
        "mg/ml" to "mg/mL",
        "mg/5ml" to "mg/5mL",
        "ui/ml" to "UI/mL"
    )

    /**
     * Lleva una unidad escrita a su forma de catálogo.
     *
     * @param raw Unidad tal como la escribió la persona ("MG", "miligramos",
     *            "mg/5 ml").
     * @return Unidad canónica, o vacío si no pertenece al catálogo. Vacío es
     *         una respuesta honesta: nunca se inventa una unidad.
     */
    fun normalizarUnidadConcentracion(raw: String): String {
        val limpio = raw.trim().replace(" ", "").replace(",", ".")
        if (limpio.isBlank()) return ""
        val directa = UNIDADES_CONCENTRACION.firstOrNull { it.equals(limpio, ignoreCase = true) }
        if (directa != null) return directa
        return ALIAS[limpio.lowercase()].orEmpty()
    }

    /**
     * Separa la dosis escrita en valor y unidad de catálogo.
     *
     * Acepta "500 mg", "500mg", "500/125 mg", "500 + 125 mg" y "1 mg/5 mL".
     * Si la unidad no existe en el catálogo, se devuelve vacía para que la
     * puerta la rechace con un mensaje claro; jamás se guarda "Tab" como dosis.
     *
     * @param raw Dosis tal como la escribió la persona.
     * @return Valor normalizado y unidad canónica.
     */
    fun separarDosis(raw: String): Pair<String, String> {
        val limpio = raw.trim()
        if (limpio.isBlank()) return "" to ""
        val match = Regex("""^(\d+(?:[.,]\d+)?(?:\s*[/+]\s*\d+(?:[.,]\d+)?)*)\s*(.*)$""")
            .find(limpio) ?: return "" to ""
        val valor = normalizarValorDosis(match.groupValues[1])
        val unidad = normalizarUnidadConcentracion(match.groupValues[2])
        return valor to unidad
    }

    /**
     * Normaliza el valor de la dosis: coma por punto, sin espacios alrededor
     * del separador y sin ceros de sobra. Un "+" se guarda como "/".
     */
    fun normalizarValorDosis(raw: String): String =
        raw.trim()
            .replace(Regex("\\s*[/+]\\s*"), "/")
            .split("/")
            .joinToString("/") { parte ->
                val numero = parte.trim().replace(',', '.')
                numero.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString() ?: numero
            }

    /**
     * Una dosis es válida si tiene unidad de catálogo y cada parte del valor
     * (incluidas las combinaciones "500/125") es un número mayor a cero.
     */
    fun esDosisValida(valor: String, unidad: String): Boolean {
        if (normalizarUnidadConcentracion(unidad).isBlank()) return false
        val partes = valor.trim().split("/")
        if (partes.isEmpty() || partes.any { it.trim().isBlank() }) return false
        return partes.all { parte ->
            parte.trim().replace(',', '.').toDoubleOrNull()?.let { it > 0.0 } == true
        }
    }

    /** Une valor y unidad en el texto legible de la dosis ("500 mg"). */
    fun unirDosis(valor: String, unidad: String): String =
        listOf(valor.trim(), unidad.trim()).filter { it.isNotBlank() }.joinToString(" ")

    /**
     * Lleva un texto de dosis a la forma canónica comparable.
     *
     * "500mg", "500 + 125 MG" y "500 / 125 mg" devuelven la misma escritura
     * ("500 mg", "500/125 mg"), para que un reintento o una ficha vieja no se
     * confundan con un dato distinto. Si el texto no se puede separar en valor
     * y unidad de catálogo, se devuelve el texto limpio: nunca se inventa una
     * unidad para hacerlo pasar.
     *
     * @param raw Dosis escrita o guardada.
     * @return Dosis canónica, o el texto limpio si no es una dosis de catálogo.
     */
    fun normalizarDosisTexto(raw: String): String {
        val limpio = raw.trim()
        if (limpio.isBlank()) return ""
        val (valor, unidad) = separarDosis(limpio)
        val unidadFinal = normalizarUnidadConcentracion(unidad)
        if (valor.isBlank() || unidadFinal.isBlank()) return limpio
        return unirDosis(valor, unidadFinal)
    }

    /**
     * Lee la dosis desde una ficha guardada.
     *
     * Las fichas viejas traen la dosis en `concentracionFarmaceutica`; se
     * respeta ese valor mientras exista. Las fichas nuevas guardan el valor y
     * la unidad canónicos, y al editarse se borra la llave vieja para que la
     * dosis tenga una sola fuente.
     *
     * @param concentracion Valor canónico guardado.
     * @param unidad Unidad canónica guardada.
     * @param legacy Dosis completa de una ficha anterior, o vacío.
     * @param envase Espejo del envase de la ficha ("100 Tab"). Si la pareja
     *               canónica coincide con el envase, se trata de una ficha v1
     *               y no se devuelve como dosis.
     * @return Dosis legible ("500 mg"), o vacío si no hay dato verificable.
     */
    fun dosisDesdeFicha(
        concentracion: String,
        unidad: String,
        legacy: String,
        envase: String = ""
    ): String {
        if (legacy.isNotBlank()) return legacy.trim()
        val (valorCrudo, unidadDetectada) = separarDosis(concentracion)
        val unidadFinal = normalizarUnidadConcentracion(unidad.ifBlank { unidadDetectada })
        if (valorCrudo.isBlank() || unidadFinal.isBlank()) return ""
        val dosis = unirDosis(normalizarValorDosis(valorCrudo), unidadFinal)
        // Una ficha v1 guardaba en `concentracion` el mismo envase que en
        // `medidaConcentracion`. Si ambos coinciden, es envase, no dosis.
        if (envase.isNotBlank() && dosis.equals(envase.trim(), ignoreCase = true)) {
            return ""
        }
        return dosis
    }
}

/**
 * Clave de comparación de un envase: sin mayúsculas ni tildes.
 *
 * Vive fuera del objeto para que [CatalogoFarmaceutico.PerfilForma] pueda
 * usarla sin duplicar la normalización.
 */
private fun claveEmpaque(raw: String): String =
    IdentidadProductoHelper.sinTildes(raw.trim().lowercase())
