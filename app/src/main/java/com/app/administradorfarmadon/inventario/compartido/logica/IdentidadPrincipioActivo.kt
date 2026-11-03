package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal

/**
 * Identidad única de un principio activo del catálogo global.
 *
 * Es la única responsabilidad que decide si dos textos son el mismo principio.
 * No escribe en Firebase, no conoce la pantalla y no lanza errores de negocio:
 * devuelve una resolución (existente, similar, nuevo o inválido) para que el
 * llamador decida. La red sigue siendo la única falla operativa.
 *
 * Reglas de canonicalización:
 * - Mayúsculas, tildes, signos y espacios no crean un principio nuevo.
 * - La concentración y la forma farmacéutica no son parte del nombre.
 * - Las sales e hidratos conocidos se mapean al principio base.
 * - Los sinónimos clínicos curados se mapean al nombre canónico.
 * - Una combinación ("A + B") se separa en componentes; no se guarda como
 *   un principio combinado.
 * - Un parecido no confirmado no se fusiona automáticamente: se devuelve
 *   como [Resolucion.Similar] para que la persona elija.
 */
object IdentidadPrincipioActivo {

    /** Cómo se llegó al nombre canónico. */
    enum class Coincidencia { EXACTO, SINONIMO, SAL }

    /** Resultado canónico de un texto. */
    data class Canonico(
        val nombre: String,
        val clave: String,
        val componentes: List<String>,
        val coincidencia: Coincidencia,
        val invalido: String? = null
    ) {
        val esValido: Boolean get() = invalido == null
    }

    /** Lo que el catálogo debe hacer con un texto. */
    sealed interface Resolucion {
        data class Existente(val principio: PrincipioActivoGlobal, val coincidencia: Coincidencia) : Resolucion
        data class Similar(val candidato: PrincipioActivoGlobal, val canonico: Canonico) : Resolucion
        data class Nuevo(val canonico: Canonico) : Resolucion
        data class Invalido(val mensaje: String) : Resolucion
    }

    private data class Alias(val nombre: String, val tipo: Coincidencia)

    // Tabla clínica curada: no se alimenta desde la app; se revisa con el
    // producto. Incluye bases, sales/hidratos y sinónimos frecuentes.
    private val ALIAS: Map<String, Alias> = buildMap {
        fun base(nombre: String, vararg alias: String) {
            put(clave(nombre), Alias(nombre, Coincidencia.EXACTO))
            alias.forEach { put(clave(it), Alias(nombre, Coincidencia.SINONIMO)) }
        }
        fun sal(nombre: String, vararg sales: String) {
            put(clave(nombre), Alias(nombre, Coincidencia.EXACTO))
            sales.forEach { put(clave(it), Alias(nombre, Coincidencia.SAL)) }
        }
        base("Paracetamol", "acetaminofen", "acetaminofeno")
        sal("Amoxicilina", "amoxicilina trihidrato")
        sal("Ampicilina", "ampicilina trihidrato", "ampicilina sodica")
        sal("Metformina", "metformina clorhidrato")
        sal("Diclofenaco", "diclofenaco sodico", "diclofenaco potasico", "diclofenaco dietilamina")
        base("Ibuprofeno")
        sal("Naproxeno", "naproxeno sodico")
        base("Acido acetilsalicilico", "aspirina", "asa")
        base("Salbutamol", "albuterol")
        base("Adrenalina", "epinefrina")
        base("Acido ascorbico", "vitamina c")
        base("Tiamina", "vitamina b1")
        base("Piridoxina", "vitamina b6")
        base("Cianocobalamina", "vitamina b12")
        base("Retinol", "vitamina a")
        base("Colecalciferol", "vitamina d")
        base("Tocoferol", "vitamina e")
        base("Fitomenadiona", "vitamina k")
        base("Acido folico", "folato")
        base("Hierro", "sulfato ferroso", "fumarato ferroso", "hierro elemental")
        base("Calcio", "carbonato calcico", "citrato calcico")
        base("Magnesio", "oxido de magnesio", "hidroxido de magnesio")
        base("Zinc", "sulfato de zinc")
        sal("Clorfenamina", "clorfenamina maleato")
        sal("Dexclorfeniramina", "dexclorfeniramina maleato")
        sal("Ketorolaco", "ketorolaco trometamina")
        sal("Tramadol", "tramadol clorhidrato")
        sal("Codeina", "codeina fosfato")
        sal("Morfina", "morfina sulfato")
        sal("Ondansetron", "ondansetron clorhidrato")
        base("Omeprazol")
        sal("Esomeprazol", "esomeprazol magnesio")
        sal("Pantoprazol", "pantoprazol sodico")
        sal("Montelukast", "montelukast sodico")
        sal("Cetirizina", "cetirizina diclorhidrato")
        sal("Levocetirizina", "levocetirizina diclorhidrato")
        base("Loratadina")
        sal("Ambroxol", "ambroxol clorhidrato")
        sal("Bromhexina", "bromhexina clorhidrato")
        base("Metamizol", "dipirona", "metamizol sodico")
        base("Nimesulida")
        base("Celecoxib")
        base("Etoricoxib")
        base("Meloxicam")
        base("Piroxicam")
        base("Indometacina")
        base("Acido mefenamico")
        base("Prednisona")
        base("Prednisolona")
        sal("Dexametasona", "dexametasona fosfato")
        sal("Betametasona", "betametasona valerato", "betametasona dipropionato")
        sal("Hidrocortisona", "hidrocortisona acetato")
        sal("Triamcinolona", "triamcinolona acetonido")
        base("Budesonida")
        sal("Beclometasona", "beclometasona dipropionato")
        sal("Fluticasona", "fluticasona propionato", "fluticasona furoato")
        sal("Metoclopramida", "metoclopramida clorhidrato")
        base("Domperidona")
        sal("Butilescopolamina", "butilescopolamina bromuro")
        sal("Hioscina", "hioscina butilbromuro")
        base("Ranitidina")
        sal("Ceftriaxona", "ceftriaxona sodica")
        sal("Cefuroxima", "cefuroxima axetilo")
        sal("Amikacina", "amikacina sulfato")
        sal("Gentamicina", "gentamicina sulfato")
        sal("Vancomicina", "vancomicina clorhidrato")
        sal("Clindamicina", "clindamicina clorhidrato")
        sal("Doxiciclina", "doxiciclina hiclato")
        base("Azitromicina")
        base("Claritromicina")
        base("Eritromicina")
        base("Ciprofloxacino")
        base("Levofloxacino")
        base("Fluconazol")
        base("Albendazol")
        base("Metronidazol")
        base("Tinidazol")
        base("Aciclovir")
        sal("Valaciclovir", "valaciclovir clorhidrato")
        base("Cloruro de sodio", "solucion salina", "suero fisiologico")
        base("Complejo B")
    }

    /** Palabras que no son un principio: formas farmacéuticas o relleno. */
    private val FORMAS = setOf(
        "solucion", "jarabe", "suspension", "crema", "gel", "pomada", "gotas",
        "tableta", "comprimido", "capsula", "polvo", "inyectable", "sobre",
        "ovulo", "supositorio", "locion", "shampoo", "suero", "agua", "alcohol",
        "emulsion", "unguento", "spray", "aerosol", "complejo"
    )

    private val RELLENO = setOf("de", "del", "la", "el", "los", "las", "con", "para", "en")

    private val DOSIS = Regex(
        """\b\d+(?:[.,]\d+)?\s*(?:mg|g|mcg|µg|ug|ml|l|ui|iu|%)\b""",
        RegexOption.IGNORE_CASE
    )
    private val PRESENTACION = Regex(
        """\b\d+\s*(?:x|por)\s*\d+\b""",
        RegexOption.IGNORE_CASE
    )

    /**
     * Canoniza un texto libre.
     *
     * @param texto Lo que escribió la persona.
     * @return Nombre canónico, clave y componentes; o el motivo de invalidez.
     */
    fun canonizar(texto: String): Canonico {
        val limpio = limpiar(texto)
        if (limpio.isBlank()) return invalido("Escribe el principio activo.")
        val partes = separar(limpio)
        if (partes.isEmpty()) return invalido("Escribe el principio activo.")
        val canonizados = partes.map { canonizarUno(it) }
        canonizados.firstOrNull { it.invalido != null }?.let { return it }
        val primero = canonizados.first()
        return Canonico(
            nombre = primero.nombre,
            clave = primero.clave,
            componentes = canonizados.map { it.nombre },
            coincidencia = primero.coincidencia
        )
    }

    /**
     * Resuelve el texto contra el catálogo global cargado.
     *
     * No escribe: devuelve si es el mismo, si se parece a uno existente, si es
     * nuevo o si el texto no sirve. El llamador decide el siguiente paso.
     *
     * @param texto Texto escrito.
     * @param catalogo Principios globales cargados.
     * @return Resolución de identidad.
     */
    fun resolver(texto: String, catalogo: List<PrincipioActivoGlobal>): Resolucion {
        val canonico = canonizar(texto)
        if (!canonico.esValido) return Resolucion.Invalido(canonico.invalido ?: "Principio inválido.")
        if (canonico.componentes.size > 1) {
            return Resolucion.Nuevo(
                canonico.copy(nombre = canonico.componentes.joinToString(" + "))
            )
        }
        catalogo.firstOrNull {
            it.nombreNormalizado == canonico.clave ||
                clave(it.nombre) == canonico.clave
        }?.let {
            return Resolucion.Existente(it, canonico.coincidencia)
        }
        val parecido = catalogo.asSequence()
            .filter { it.nombreNormalizado.isNotBlank() }
            .map { it to IdentidadProductoHelper.distanciaDamerau(canonico.clave, it.nombreNormalizado) }
            .filter { (_, distancia) -> distancia in 1..2 }
            .minByOrNull { (_, distancia) -> distancia }
            ?.first
        return if (parecido != null) {
            Resolucion.Similar(parecido, canonico)
        } else {
            Resolucion.Nuevo(canonico)
        }
    }

    private fun canonizarUno(parte: String): Canonico {
        val base = base(parte)
        if (base.isBlank()) return invalido("Escribe el principio activo.")
        ALIAS[base]?.let { return canonicoDe(it) }
        val sinForma = quitarForma(base)
        if (sinForma.isBlank()) return invalido("Escribe el principio activo, no la forma farmacéutica.")
        if (sinForma != base) {
            ALIAS[sinForma]?.let { return canonicoDe(it) }
            return canonicoSimple(sinForma)
        }
        if (base in FORMAS) return invalido("Escribe el principio activo, no la forma farmacéutica.")
        return canonicoSimple(base)
    }

    private fun canonicoDe(alias: Alias): Canonico = Canonico(
        nombre = alias.nombre,
        clave = clave(alias.nombre),
        componentes = listOf(alias.nombre),
        coincidencia = alias.tipo
    )

    private fun canonicoSimple(base: String): Canonico {
        val nombre = titulo(base)
        return Canonico(
            nombre = nombre,
            clave = clave(nombre),
            componentes = listOf(nombre),
            coincidencia = Coincidencia.EXACTO
        )
    }

    private fun invalido(mensaje: String): Canonico = Canonico(
        nombre = "",
        clave = "",
        componentes = emptyList(),
        coincidencia = Coincidencia.EXACTO,
        invalido = mensaje
    )

    private fun limpiar(texto: String): String {
        var s = texto.replace(Regex("\\([^)]*\\)"), " ")
        s = s.replace(DOSIS, " ")
        s = s.replace(PRESENTACION, " ")
        return s.replace(Regex("\\s+"), " ").trim(' ', ',', '.', ';', ':', '-', '+', '/')
    }

    private fun separar(limpio: String): List<String> = limpio
        .split(Regex("""\s*(?:\+|/|\by\b|\bcon\b)\s*""", RegexOption.IGNORE_CASE))
        .map { it.trim() }
        .filter { it.isNotBlank() }

    private fun base(parte: String): String {
        val normal = IdentidadProductoHelper.normalizarNombre(parte)
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (normal.isBlank()) return ""
        return normal.trim()
    }

    private fun quitarForma(base: String): String {
        val palabras = base.split(" ")
            .filter { it.isNotBlank() && it !in FORMAS && it !in RELLENO }
        return palabras.joinToString(" ").trim()
    }

    private fun titulo(base: String): String =
        base.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }

    private fun clave(nombre: String): String = IdentidadProductoHelper.normalizarNombre(nombre)
        .replace(Regex("[^a-z0-9 ]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
