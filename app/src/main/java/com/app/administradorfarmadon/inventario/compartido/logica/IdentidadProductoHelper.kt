package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

/**
 * Fuente única de la identidad real de un producto, aislada por SEDE.
 * "Gemelo" = mismo producto escrito distinto: tildes, mayúsculas, espacios,
 * guiones, "500mg" vs "500 mg", "1,5" vs "1.5", "Litros" vs "L", o typo en
 * la primera palabra. Solo la clave exacta bloquea; los typos de 1-2 letras
 * preguntan y la persona decide (nunca una puerta cerrada sin salida).
 * Los gemelos JAMÁS se permiten:
 *  - Candidatos por red difusa determinística (borrado de letras, SymSpell)
 *    más presentación exacta para fichas viejas: sin letras arbitrarias.
 *  - Candado atómico en transacción (índice por clave): sin carrera.
 * Distinto envase, distinta dosis ("400mg" vs "600mg") o distinto nombre
 * NO son gemelos: son productos legítimamente distintos.
 */
object IdentidadProductoHelper {

    // ── Normalización pura ──────────────────────────────────────────

    fun sinTildes(t: String): String =
        java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")

    /** Nombre canónico: minúsculas, sin tildes, separadores a espacio,
     *  decimales protegidos ("1.5"/"1,5" no se parten), número y unidad
     *  separados ("500mg" -> "500 mg"), espacios colapsados. */
    fun normalizarNombre(nombre: String): String =
        sinTildes(nombre.trim().lowercase())
            // Decimal protegido: "1,5" y "1.5" sobreviven a la limpieza.
            .replace(Regex("(?<=[0-9])[.,](?=[0-9])"), "§")
            .replace(Regex("[^a-z0-9§]+"), " ")
            .replace("§", ".")
            // Decimales dentro del nombre también se canonizan: "1.50" -> "1.5".
            .replace(Regex("[0-9]+\\.[0-9]+")) { m -> normalizarContenido(m.value) }
            .replace(Regex("(?<=[0-9])(?=[a-z])"), " ")
            .replace(Regex("(?<=[a-z])(?=[0-9])"), " ")
            .trim()
            .replace(Regex("\\s+"), " ")

    /** Contenido canónico: "1,5" -> "1.5", "1.50" -> "1.5", "1" -> "1". */
    fun normalizarContenido(contenido: String): String {
        val limpio = contenido.trim().replace(',', '.')
        val num = limpio.toDoubleOrNull() ?: return limpio.lowercase()
        return if (num % 1.0 == 0.0) num.toLong().toString()
        else java.math.BigDecimal(num).stripTrailingZeros().toPlainString()
    }

    fun normalizarEmpaque(empaque: String): String {
        val canonico = CatalogoEmpaques.normalizarEmpaque(empaque)
        return (canonico.ifBlank { empaque.trim() }).lowercase()
    }

    fun normalizarUnidad(unidad: String): String {
        val canonica = CatalogoEmpaques.normalizarUnidad(unidad)
        return (canonica.ifBlank { unidad.trim() }).lowercase()
    }

    /** Si el contenido viene vacío (productos viejos), se rescata de la medida. */
    fun contenidoYUnidad(contenido: String, unidad: String, medida: String): Pair<String, String> {
        if (contenido.isNotBlank() && unidad.isNotBlank()) return contenido to unidad
        val match = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(.*)$").find(medida.trim())
        val deMedida = if (match != null) match.groupValues[1] to match.groupValues[2].trim() else "" to ""
        return (contenido.ifBlank { deMedida.first }) to (unidad.ifBlank { deMedida.second })
    }

    /**
     * Lleva contenido + unidad a la unidad base del perfil (ml/g) cuando el
     * perfil es líquido o peso, para que "1 L" y "1000 ml" (o "500 mg" y
     * "0.5 g") produzcan la misma clave de identidad. Los perfiles de conteo
     * se dejan tal cual (su unidad ya es la base).
     */
    fun normalizarPresentacionABase(contenido: String, unidad: String): Pair<String, String> {
        val num = contenido.trim().replace(',', '.').toDoubleOrNull()
        val perfil = PerfilUnidades.perfilDeUnidad(unidad)
        if (num == null || (perfil != PerfilUnidades.PerfilFisico.LIQUIDO && perfil != PerfilUnidades.PerfilFisico.PESO)) {
            return normalizarContenido(contenido) to normalizarUnidad(unidad)
        }
        val baseAmount = PerfilUnidades.aUnidadBase(num, unidad)
        val baseUnit = if (perfil == PerfilUnidades.PerfilFisico.LIQUIDO) "ml" else "g"
        return normalizarContenido(baseAmount.toString()) to baseUnit
    }

    /**
     * Clave física de la identidad: envase + contenido normalizado a su unidad base.
     *
     * NO incluye el nombre comercial ni el principio activo: corregir un nombre
     * no cambia lo que el stock significa. Es la regla que decide si una edición
     * puede tocar la presentación de un producto que ya tiene historia.
     *
     * @param empaque Envase del producto.
     * @param contenido Contenido tal como se muestra.
     * @param unidad Unidad del contenido.
     * @param medida Medida de concentración (se usa si falta el contenido).
     * @return Clave física normalizada (envase|contenidoBase|unidadBase).
     */
    fun claveFisica(
        empaque: String,
        contenido: String,
        unidad: String,
        medida: String = ""
    ): String {
        val (c, u) = contenidoYUnidad(contenido, unidad, medida)
        val (baseC, baseU) = normalizarPresentacionABase(c, u)
        return "${normalizarEmpaque(empaque)}|$baseC|$baseU"
    }

    /**
     * Huella digital canónica del producto: nombre + presentación física +
     * laboratorio + dosis médica + forma farmacéutica + tipo + condición comercial.
     */
    fun claveIdentidad(d: DatosIdentidad): String {
        val dosisCanonica = if (d.dosis.isBlank()) {
            ""
        } else {
            CatalogoFarmaceutico.normalizarDosisTexto(CatalogoFarmaceutico.unirDosis(d.dosis, d.dosisUnidad)).lowercase()
        }
        return listOf(
            "${normalizarNombre(d.nombre)}|${claveFisica(d.empaque, d.contenido, d.unidad, d.medida)}",
            normalizarNombre(d.laboratorio),
            dosisCanonica,
            normalizarNombre(d.formaFarmaceutica),
            normalizarNombre(d.tipoProducto),
            normalizarNombre(d.condicionComercial)
        ).joinToString("|")
    }

    /** Clave de identidad ignorando la condición comercial (para detectar genérico vs comercial). */
    fun claveIdentidadSinCondicion(d: DatosIdentidad): String {
        val dosisCanonica = if (d.dosis.isBlank()) {
            ""
        } else {
            CatalogoFarmaceutico.normalizarDosisTexto(CatalogoFarmaceutico.unirDosis(d.dosis, d.dosisUnidad)).lowercase()
        }
        return listOf(
            "${normalizarNombre(d.nombre)}|${claveFisica(d.empaque, d.contenido, d.unidad, d.medida)}",
            normalizarNombre(d.laboratorio),
            dosisCanonica,
            normalizarNombre(d.formaFarmaceutica),
            normalizarNombre(d.tipoProducto)
        ).joinToString("|")
    }

    /** Sobrecarga de compatibilidad posicional. */
    fun claveIdentidad(
        nombre: String,
        empaque: String,
        contenido: String,
        unidad: String,
        medida: String = "",
        laboratorio: String = "",
        dosis: String = "",
        dosisUnidad: String = "",
        formaFarmaceutica: String = "",
        tipoProducto: String = "",
        condicionComercial: String = ""
    ): String = claveIdentidad(
        DatosIdentidad(
            nombre = nombre, empaque = empaque, contenido = contenido, unidad = unidad,
            medida = medida, laboratorio = laboratorio, dosis = dosis, dosisUnidad = dosisUnidad,
            formaFarmaceutica = formaFarmaceutica, tipoProducto = tipoProducto,
            condicionComercial = condicionComercial
        )
    )

    /** Distancia de edición clásica (duplicada aquí como fuente única de texto). */
    fun distancia(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                curr[j] = minOf(
                    prev[j] + 1,
                    curr[j - 1] + 1,
                    prev[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
                )
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[b.length]
    }

    /**
     * Distancia de edición con transposición (Damerau-Levenshtein, variante OSA).
     *
     * Igual que [distancia], pero un cruce de dos letras vecinas cuenta como UN
     * cambio, no dos: "crema" y "cerma" quedan a distancia 1. Es el error de
     * tecleo más común al escribir a mano, así que esta es la medida que usan
     * las comparaciones de nombres (categorías) y no la clásica.
     *
     * @param a Primer texto ya normalizado.
     * @param b Segundo texto ya normalizado.
     * @return Mínimo de inserciones, borrados, cambios o cruces para pasar de a a b.
     */
    fun distanciaDamerau(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val filas = a.length + 1
        val columnas = b.length + 1
        val d = Array(filas) { IntArray(columnas) }
        for (i in 0 until filas) d[i][0] = i
        for (j in 0 until columnas) d[0][j] = j
        for (i in 1 until filas) {
            for (j in 1 until columnas) {
                val costo = if (a[i - 1] == b[j - 1]) 0 else 1
                var valor = minOf(
                    d[i - 1][j] + 1,
                    d[i][j - 1] + 1,
                    d[i - 1][j - 1] + costo
                )
                if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
                    valor = minOf(valor, d[i - 2][j - 2] + 1)
                }
                d[i][j] = valor
            }
        }
        return d[a.length][b.length]
    }

    /** Grado de coincidencia entre lo que se escribe y una ficha existente. */
    enum class ClaseIdentidad {
        DISTINTO,                         // Otro producto: se permite
        IGUAL,                            // Clave canónica idéntica: se bloquea (no hay razón legítima para duplicar)
        MISMO_PRODUCTO_OTRA_CONDICION,    // Mismo producto pero distinta condición comercial (ej: genérico vs comercial): aviso, no bloquea
        TYPO_LEVE,                        // Misma presentación + 1 letra de diferencia: se pregunta, decide la persona
        TYPO_FUERTE                       // Misma presentación + 2 letras de diferencia: se pregunta, decide la persona
    }

    /**
     * Clasificación única de identidad desde [DatosIdentidad].
     */
    fun clasificar(a: DatosIdentidad, b: DatosIdentidad): ClaseIdentidad {
        val claveA = claveIdentidad(a)
        val claveB = claveIdentidad(b)
        if (claveA == claveB) {
            return ClaseIdentidad.IGUAL
        }

        // Si la clave sin condición comercial es idéntica, pero las condiciones comerciales difieren:
        val claveSinCondA = claveIdentidadSinCondicion(a)
        val claveSinCondB = claveIdentidadSinCondicion(b)
        if (claveSinCondA == claveSinCondB) {
            val condA = normalizarNombre(a.condicionComercial)
            val condB = normalizarNombre(b.condicionComercial)
            if (condA != condB && (condA.isNotBlank() || condB.isNotBlank())) {
                return ClaseIdentidad.MISMO_PRODUCTO_OTRA_CONDICION
            }
        }

        return when (SospechaIdentidad.analizar(a, b)) {
            SospechaIdentidad.Nivel.IDENTICA -> ClaseIdentidad.IGUAL
            SospechaIdentidad.Nivel.SOSPECHA_LEVE -> ClaseIdentidad.TYPO_LEVE
            SospechaIdentidad.Nivel.SOSPECHA_FUERTE -> ClaseIdentidad.TYPO_FUERTE
            SospechaIdentidad.Nivel.NINGUNA -> ClaseIdentidad.DISTINTO
        }
    }

    /** Sobrecarga de compatibilidad posicional. */
    fun clasificar(
        nombreA: String, empaqueA: String, contenidoA: String, unidadA: String, medidaA: String = "",
        nombreB: String, empaqueB: String, contenidoB: String, unidadB: String, medidaB: String = "",
        laboratorioA: String = "", laboratorioB: String = "",
        dosisA: String = "", dosisUnidadA: String = "", formaA: String = "", tipoA: String = "",
        dosisB: String = "", dosisUnidadB: String = "", formaB: String = "", tipoB: String = "",
        condicionComercialA: String = "", condicionComercialB: String = ""
    ): ClaseIdentidad = clasificar(
        DatosIdentidad(
            nombre = nombreA, empaque = empaqueA, contenido = contenidoA, unidad = unidadA,
            medida = medidaA, laboratorio = laboratorioA, dosis = dosisA, dosisUnidad = dosisUnidadA,
            formaFarmaceutica = formaA, tipoProducto = tipoA, condicionComercial = condicionComercialA
        ),
        DatosIdentidad(
            nombre = nombreB, empaque = empaqueB, contenido = contenidoB, unidad = unidadB,
            medida = medidaB, laboratorio = laboratorioB, dosis = dosisB, dosisUnidad = dosisUnidadB,
            formaFarmaceutica = formaB, tipoProducto = tipoB, condicionComercial = condicionComercialB
        )
    )

    /** ¿Bloquea el guardado? Solo la clave exacta: mismo nombre + misma presentación. */
    fun esBloqueante(clase: ClaseIdentidad): Boolean = clase == ClaseIdentidad.IGUAL

    /**
     * ¿Son el MISMO producto (gemelos)? Solo con evidencia dura:
     * misma clave de identidad, o sospecha con evidencia suficiente.
     * La sospecha se usa para preguntar con la verdad a la vista, nunca para bloquear en seco.
     */
    fun esMismoProducto(
        nombreA: String, empaqueA: String, contenidoA: String, unidadA: String,
        nombreB: String, empaqueB: String, contenidoB: String, unidadB: String,
        medidaA: String = "", medidaB: String = ""
    ): Boolean = clasificar(
        nombreA, empaqueA, contenidoA, unidadA, medidaA,
        nombreB, empaqueB, contenidoB, unidadB, medidaB
    ) != ClaseIdentidad.DISTINTO

    // ── Red difusa determinística (typos de 1 letra garantizados) ───

    /**
     * Claves de búsqueda difusa, en dos pases más forma compacta y variante E4:
     *  1. Forma compacta (sin espacios) y variante decimal E4 por token numérico.
     *  2. Todas las palabras con su forma exacta y TODAS sus variantes de una
     *     letra (lineal y siempre completo: ningún nombre real queda sin red).
     *  3. Variantes de DOS letras de la primera palabra mientras quepan en el techo.
     */
    fun clavesFuzzy(nombre: String): List<String> {
        val normalizado = normalizarNombre(nombre)
        if (normalizado.isBlank()) return emptyList()
        val palabras = normalizado.split(' ').filter { it.isNotBlank() }
        if (palabras.isEmpty()) return emptyList()
        val claves = LinkedHashSet<String>()
        val compacta = normalizado.replace(" ", "")
        if (compacta.isNotBlank()) {
            claves.add(compacta)
        }
        for (palabra in palabras) {
            claves.add(palabra)
            if (palabra.any { it.isDigit() }) {
                val e4 = SospechaIdentidad.normalizarNumeroDecimal(palabra)
                if (e4.isNotBlank() && e4 != palabra) {
                    claves.add(e4)
                }
            }
            if (palabra.length >= 4) {
                for (i in palabra.indices) {
                    claves.add(palabra.removeRange(i, i + 1))
                }
            }
        }
        val primera = palabras.first()
        if (primera.length >= 6 && claves.size < FUZZY_MAX_CLAVES) {
            paseDos@ for (i in primera.indices) {
                val unaMenos = primera.removeRange(i, i + 1)
                for (j in unaMenos.indices) {
                    claves.add(unaMenos.removeRange(j, j + 1))
                    if (claves.size >= FUZZY_MAX_CLAVES) break@paseDos
                }
            }
        }
        return claves.toList()
    }

    private const val FUZZY_MAX_CLAVES = 1200
    private const val FUZZY_LOTE_QUERY = 30 // límite duro de Firestore por consulta
    private const val PAGINA_CANDIDATOS = 150 // tamaño de página; se pagina hasta agotar

    /** Presentación tal como se compara: envase + contenido + unidad. */
    data class CoincidenciaIdentidad(
        val similar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar,
        val clase: ClaseIdentidad
    )

    /**
     * Devuelve la coincidencia más grave contra los candidatos recibiendo [DatosIdentidad].
     */
    fun mejorCoincidencia(
        entrada: DatosIdentidad,
        candidatos: List<com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar>
    ): CoincidenciaIdentidad? {
        var mejor: CoincidenciaIdentidad? = null
        for (c in candidatos) {
            val clase = clasificar(entrada, c.toDatosIdentidad())
            if (clase == ClaseIdentidad.DISTINTO) continue
            if (mejor == null || gravedad(clase) > gravedad(mejor.clase)) {
                mejor = CoincidenciaIdentidad(c, clase)
            }
            if (mejor.clase == ClaseIdentidad.IGUAL) break
        }
        return mejor
    }

    /** Sobrecarga de compatibilidad posicional. */
    fun mejorCoincidencia(
        nombre: String, empaque: String, contenido: String, unidad: String, medida: String = "",
        laboratorio: String = "",
        candidatos: List<com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar>,
        dosis: String = "",
        dosisUnidad: String = "",
        formaFarmaceutica: String = "",
        tipoProducto: String = "",
        condicionComercial: String = ""
    ): CoincidenciaIdentidad? = mejorCoincidencia(
        DatosIdentidad(
            nombre = nombre, empaque = empaque, contenido = contenido, unidad = unidad,
            medida = medida, laboratorio = laboratorio, dosis = dosis, dosisUnidad = dosisUnidad,
            formaFarmaceutica = formaFarmaceutica, tipoProducto = tipoProducto,
            condicionComercial = condicionComercial
        ),
        candidatos
    )

    private fun gravedad(clase: ClaseIdentidad): Int = when (clase) {
        ClaseIdentidad.IGUAL -> 4
        ClaseIdentidad.MISMO_PRODUCTO_OTRA_CONDICION -> 2
        ClaseIdentidad.TYPO_LEVE -> 2
        ClaseIdentidad.TYPO_FUERTE -> 1
        ClaseIdentidad.DISTINTO -> 0
    }

    // ── Búsqueda de candidatos (sin letras arbitrarias) ─────────────

    /**
     * Candidatos a comparar antes de guardar, por dos redes determinísticas:
     *  1. Claves difusas: encuentra cualquier typo de 1-2 letras en una palabra,
     *     sin depender de las primeras letras. Es completa por sí sola para los
     *     productos que ya tienen huella (nuevos y reparados).
     *  2. Presentación exacta: rescata fichas viejas sin claves difusas
     *     (mismo envase, mismo contenido, misma unidad). Se omite cuando la sede
     *     ya fue reparada (marca en configuración), porque todas las fichas
     *     tienen huella y esta red solo agregaría lecturas.
     * Cada red se pagina HASTA AGOTAR las coincidencias (sin topes) y se corta
     * apenas aparece la clave exacta, que es lo único que bloquea.
     * Se deduplican por id; la comparación fina la hace [mejorCoincidencia].
     * Si la red falla, lanza: el guardado decide y avisa con la causa real.
     */
    suspend fun buscarCandidatosIdentidad(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        nombre: String,
        empaque: String,
        contenido: String,
        unidad: String,
        medida: String = "",
        laboratorio: String = "",
        excludeId: String = "",
        dosis: String = "",
        dosisUnidad: String = "",
        formaFarmaceutica: String = "",
        tipoProducto: String = ""
    ): List<com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar> {
        if (clienteId.isBlank() || nombre.isBlank()) return emptyList()
        val inv = FarmadonPaths.inventario(db, clienteId, sucursalId)
        // Concurrente (R9): N consultas en paralelo escriben vía agregar()
        // mientras otras leen vía hayIgual(); un mapa común se rompería o
        // perdería avisos. La escritura es idempotente (mismo id, mismo dato).
        val encontrados = ConcurrentHashMap<String, com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar>()

        fun agregar(docs: List<DocumentSnapshot>) {
            for (doc in docs) {
                if (doc.id == excludeId || encontrados.containsKey(doc.id)) continue
                val n = doc.getString("nombre")?.trim().orEmpty()
                if (n.isBlank()) continue
                val medidaDoc = (doc.getString("medidaConcentracion") ?: doc.getString("concentracion"))?.trim().orEmpty()
                encontrados[doc.id] = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
                    id = doc.id,
                    nombre = n,
                    laboratorio = doc.getString("laboratorio")?.trim().orEmpty(),
                    empaque = doc.getString("empaque")?.trim().orEmpty(),
                    contenido = doc.getString("contenido")?.trim().orEmpty(),
                    unidad = (doc.getString("contenidoUnidad") ?: doc.getString("unidadBase"))?.trim().orEmpty(),
                    medida = medidaDoc,
                    dosis = CatalogoFarmaceutico.dosisDesdeFicha(
                        concentracion = doc.getString("concentracion").orEmpty(),
                        unidad = doc.getString("concentracionUnidad").orEmpty(),
                        legacy = doc.getString("concentracionFarmaceutica").orEmpty(),
                        envase = medidaDoc
                    ),
                    formaFarmaceutica = doc.getString("formaFarmaceutica")?.trim().orEmpty(),
                    tipoProducto = doc.getString("tipoProducto")?.trim().orEmpty(),
                    condicionComercial = doc.getString("condicionComercial")?.trim().orEmpty()
                )
            }
        }

        fun hayIgual(): Boolean = encontrados.values.any { c ->
            clasificar(
                DatosIdentidad(
                    nombre = nombre, empaque = empaque, contenido = contenido, unidad = unidad,
                    medida = medida, laboratorio = laboratorio, dosis = dosis, dosisUnidad = dosisUnidad,
                    formaFarmaceutica = formaFarmaceutica, tipoProducto = tipoProducto
                ),
                c.toDatosIdentidad()
            ) == ClaseIdentidad.IGUAL
        }

        suspend fun paginar(base: com.google.firebase.firestore.Query) {
            var cursor: DocumentSnapshot? = null
            while (!hayIgual()) {
                var q = base.limit(PAGINA_CANDIDATOS.toLong())
                if (cursor != null) q = q.startAfter(cursor)
                val snap = q.get().await()
                if (snap.isEmpty) break
                agregar(snap.documents)
                if (snap.documents.size < PAGINA_CANDIDATOS) break
                cursor = snap.documents.last()
            }
        }

        // Todas las redes se lanzan en paralelo: el guardado paga pocos viajes,
        // no una fila de consultas.
        val consultas = mutableListOf<com.google.firebase.firestore.Query>()
        clavesFuzzy(nombre).chunked(FUZZY_LOTE_QUERY).forEach { lote ->
            consultas += inv.whereArrayContainsAny("identidadFuzzy", lote)
        }
        val emp = empaque.trim()
        val cant = contenido.trim()
        val uni = unidad.trim()
        if (!sedeYaReparada(db, clienteId, sucursalId) && emp.isNotBlank() && cant.isNotBlank() && uni.isNotBlank()) {
            consultas += inv.whereEqualTo("empaque", emp)
                .whereEqualTo("contenido", cant)
                .whereEqualTo("contenidoUnidad", uni)
            // Fichas viejas que solo guardaron la medida combinada ("500 mg").
            val medidaBuscada = medida.trim().ifBlank { "$cant $uni".trim() }
            if (medidaBuscada.isNotBlank()) {
                consultas += inv.whereEqualTo("empaque", emp)
                    .whereEqualTo("medidaConcentracion", medidaBuscada)
            }
        }

        coroutineScope {
            consultas.map { base -> async { paginar(base) } }.awaitAll()
        }
        return encontrados.values.toList()
    }

    /**
     * ¿La sede ya fue reparada? Ante cualquier duda (red, marca ausente) se
     * responde "no": nunca se salta una red por optimismo.
     */
    suspend fun sedeYaReparada(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String
    ): Boolean = try {
        val marca = FarmadonPaths.marcaIdentidadSede(db, clienteId, sucursalId).get().await()
        (marca.getLong("identidadReparadaVersion") ?: 0L) >= 1L
    } catch (e: Exception) {
        false
    }

    // ── Candado atómico por índice (sin carrera) ────────────────────

    fun indiceIdentidadRef(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        clave: String
    ): DocumentReference =
        FarmadonPaths.indicesFichas(db, clienteId, sucursalId)
            .document("idn-${clave.hashCode()}_" + clave.take(80).replace("/", "-").replace("|", "_"))

    /**
     * Verifica el candado de identidad sin escribir durante la lectura.
     *
     * Firestore exige todas las lecturas antes de la primera escritura. Si el
     * índice pertenece a un producto que ya no existe, NO se borra aquí: se
     * devuelve la referencia para que el llamador la elimine después de su
     * última lectura, dentro de la misma transacción.
     *
     * @return Índice fantasma que el llamador debe borrar después de leer, o
     *         null si no hay nada que limpiar.
     */
    fun verificarIdentidadUnicidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        clave: String,
        productoIdActual: String
    ): DocumentReference? {
        if (clave.isBlank()) return null
        val ref = indiceIdentidadRef(db, clienteId, sucursalId, clave)
        val snap = tx.get(ref)
        if (!snap.exists()) return null
        val dueno = snap.getString("productoId") ?: ""
        if (dueno.isBlank() || dueno == productoIdActual) return null
        // Candado fantasma: si su dueño ya no existe, se libera después de la
        // última lectura para no romper el orden lectura → escritura.
        val duenoVive = tx.get(FarmadonPaths.inventario(db, clienteId, sucursalId).document(dueno)).exists()
        if (!duenoVive) return ref
        val nombre = snap.getString("productoNombre") ?: "otro producto"
        throw IllegalArgumentException(
            "Ya tienes '$nombre' con esa misma presentación. " +
                "No se puede duplicar el mismo producto; para más stock, usa su ficha en el inventario."
        )
    }

    /** Llaves canónicas del candado de identidad, en orden. */
    val LLAVES_INDICE: List<String> = listOf(
        "productoId",
        "productoNombre",
        "clave",
        "actualizadoEn"
    )

    /**
     * Mapa canónico del candado de identidad (una sola dueña, R25).
     *
     * Crear, editar y la reparación escriben exactamente esta forma: si
     * mañana cambia una llave, cambia una sola vez y alcanza a los tres.
     *
     * @param clave Clave de identidad que protege el candado.
     * @param productoId Dueño del candado.
     * @param productoNombre Nombre visible del dueño.
     * @return Mapa listo para guardar.
     */
    fun mapaIndiceIdentidad(
        clave: String,
        productoId: String,
        productoNombre: String
    ): Map<String, Any> = mapOf(
        "productoId" to productoId,
        "productoNombre" to productoNombre,
        "clave" to clave,
        "actualizadoEn" to FieldValue.serverTimestamp()
    )

    fun crearIndiceIdentidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        clave: String,
        productoId: String,
        productoNombre: String
    ) {
        if (clave.isBlank()) return
        tx.set(
            indiceIdentidadRef(db, clienteId, sucursalId, clave),
            mapaIndiceIdentidad(clave, productoId, productoNombre)
        )
    }

    /** En edición: libera la clave vieja (si cambió y es de este producto) y registra la nueva. */
    fun actualizarIndiceIdentidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        claveVieja: String,
        claveNueva: String,
        productoId: String,
        productoNombre: String,
        liberarClaveVieja: Boolean = true
    ) {
        if (liberarClaveVieja && claveVieja.isNotBlank() && claveVieja != claveNueva) {
            tx.delete(indiceIdentidadRef(db, clienteId, sucursalId, claveVieja))
        }
        if (claveNueva.isNotBlank()) {
            tx.set(
                indiceIdentidadRef(db, clienteId, sucursalId, claveNueva),
                mapaIndiceIdentidad(claveNueva, productoId, productoNombre)
            )
        }
    }

    /** Libera el candado de identidad: se usa al eliminar un producto. */
    fun liberarIndiceIdentidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        clave: String
    ) {
        if (clave.isBlank()) return
        tx.delete(indiceIdentidadRef(db, clienteId, sucursalId, clave))
    }

    /** Mensaje humano que muestra cómo existe el producto ya registrado. */
    fun gemeloMensaje(existente: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar): String {
        val esMedicamento = existente.tipoProducto.trim().equals("MEDICAMENTO", ignoreCase = true) ||
            existente.dosis.isNotBlank() || existente.formaFarmaceutica.isNotBlank() || existente.laboratorio.isNotBlank()
        val ayudaDiferenciadora = if (esMedicamento) {
            "si es de otro laboratorio, concentración o envase, indícalo en la ficha y guarda de nuevo."
        } else {
            "si es una variante distinta, ajusta el nombre comercial (incluyendo la marca en el nombre) o la presentación (envase y contenido)."
        }
        return "Ya tienes '${existente.descripcionVisible()}'. " +
            "No se puede duplicar el mismo producto; $ayudaDiferenciadora " +
            "Para más stock, usa su ficha en el inventario."
    }

    /** Mensaje del aviso por typo o condición distinta: decide la persona, no bloquea solo. */
    fun parecidoMensaje(similar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar): String =
        "Se parece a '${similar.descripcionVisible()}', que ya tienes " +
            "con esa presentación. Si es de otra condición comercial o un producto distinto, confirma para crearlo."
}

/**
 * Aviso de identidad: existe un producto parecido (typo de 2 letras) con la
 * misma presentación. No es un error definitivo: la persona confirma y sigue.
 */
class IdentidadParecidaException(
    val similar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar
) : Exception(IdentidadProductoHelper.parecidoMensaje(similar))
