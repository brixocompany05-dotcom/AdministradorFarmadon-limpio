package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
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

    private fun sinTildes(t: String): String =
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

    fun claveIdentidad(
        nombre: String,
        empaque: String,
        contenido: String,
        unidad: String,
        medida: String = ""
    ): String {
        val (c, u) = contenidoYUnidad(contenido, unidad, medida)
        return "${normalizarNombre(nombre)}|${normalizarEmpaque(empaque)}|" +
            "${normalizarContenido(c)}|${normalizarUnidad(u)}"
    }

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

    /** Grado de coincidencia entre lo que se escribe y una ficha existente. */
    enum class ClaseIdentidad {
        DISTINTO,     // Otro producto: se permite
        IGUAL,        // Clave canónica idéntica: se bloquea (no hay razón legítima para duplicar)
        TYPO_LEVE,    // Misma presentación + 1 letra de diferencia: se pregunta, decide la persona
        TYPO_FUERTE   // Misma presentación + 2 letras de diferencia: se pregunta, decide la persona
    }

    /**
     * Clasificación única de identidad. Delega en la red de 2 capas de SospechaIdentidad.
     */
    fun clasificar(
        nombreA: String, empaqueA: String, contenidoA: String, unidadA: String, medidaA: String = "",
        nombreB: String, empaqueB: String, contenidoB: String, unidadB: String, medidaB: String = ""
    ): ClaseIdentidad = when (SospechaIdentidad.analizar(
        nombreA, empaqueA, contenidoA, unidadA, medidaA,
        nombreB, empaqueB, contenidoB, unidadB, medidaB
    )) {
        SospechaIdentidad.Nivel.IDENTICA -> ClaseIdentidad.IGUAL
        SospechaIdentidad.Nivel.SOSPECHA_LEVE -> ClaseIdentidad.TYPO_LEVE
        SospechaIdentidad.Nivel.SOSPECHA_FUERTE -> ClaseIdentidad.TYPO_FUERTE
        SospechaIdentidad.Nivel.NINGUNA -> ClaseIdentidad.DISTINTO
    }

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
     * Devuelve la coincidencia más grave contra los candidatos: IGUAL pesa más
     * que TYPO_LEVE, y TYPO_LEVE más que TYPO_FUERTE. Función pura y probable.
     */
    fun mejorCoincidencia(
        nombre: String, empaque: String, contenido: String, unidad: String, medida: String = "",
        candidatos: List<com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar>
    ): CoincidenciaIdentidad? {
        var mejor: CoincidenciaIdentidad? = null
        for (c in candidatos) {
            val clase = clasificar(
                nombre, empaque, contenido, unidad, medida,
                c.nombre, c.empaque, c.contenido, c.unidad, c.medida
            )
            if (clase == ClaseIdentidad.DISTINTO) continue
            if (mejor == null || gravedad(clase) > gravedad(mejor.clase)) {
                mejor = CoincidenciaIdentidad(c, clase)
            }
            if (mejor.clase == ClaseIdentidad.IGUAL) break
        }
        return mejor
    }

    private fun gravedad(clase: ClaseIdentidad): Int = when (clase) {
        ClaseIdentidad.IGUAL -> 3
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
        excludeId: String = ""
    ): List<com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar> {
        if (clienteId.isBlank() || nombre.isBlank()) return emptyList()
        val inv = FarmadonPaths.inventario(db, clienteId, sucursalId)
        val encontrados = LinkedHashMap<String, com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar>()

        fun agregar(docs: List<DocumentSnapshot>) {
            for (doc in docs) {
                if (doc.id == excludeId || encontrados.containsKey(doc.id)) continue
                val n = doc.getString("nombre")?.trim().orEmpty()
                if (n.isBlank()) continue
                encontrados[doc.id] = com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar(
                    id = doc.id,
                    nombre = n,
                    empaque = doc.getString("empaque")?.trim().orEmpty(),
                    contenido = doc.getString("contenido")?.trim().orEmpty(),
                    unidad = (doc.getString("contenidoUnidad") ?: doc.getString("unidadBase"))?.trim().orEmpty(),
                    medida = (doc.getString("medidaConcentracion") ?: doc.getString("concentracion"))?.trim().orEmpty()
                )
            }
        }

        fun hayIgual(): Boolean = encontrados.values.any { c ->
            clasificar(
                nombre, empaque, contenido, unidad, medida,
                c.nombre, c.empaque, c.contenido, c.unidad, c.medida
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

    fun verificarIdentidadUnicidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        clave: String,
        productoIdActual: String
    ) {
        if (clave.isBlank()) return
        val ref = indiceIdentidadRef(db, clienteId, sucursalId, clave)
        val snap = tx.get(ref)
        if (!snap.exists()) return
        val dueno = snap.getString("productoId") ?: ""
        if (dueno.isBlank() || dueno == productoIdActual) return
        // Candado fantasma: si su dueño ya no existe, se libera aquí mismo
        // (la reparación también lo limpia, pero el guardado no debe quedar preso).
        val duenoVive = tx.get(FarmadonPaths.inventario(db, clienteId, sucursalId).document(dueno)).exists()
        if (!duenoVive) {
            tx.delete(ref)
            return
        }
        val nombre = snap.getString("productoNombre") ?: "otro producto"
        throw IllegalArgumentException(
            "Ya tienes '$nombre' con esa misma presentación. " +
                "No se puede duplicar el mismo producto; para más stock, usa su ficha en el inventario."
        )
    }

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
            mapOf(
                "productoId" to productoId,
                "productoNombre" to productoNombre,
                "clave" to clave,
                "actualizadoEn" to FieldValue.serverTimestamp()
            )
        )
    }

    /** En edición: libera la clave vieja (si cambió) y registra la nueva. */
    fun actualizarIndiceIdentidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        claveVieja: String,
        claveNueva: String,
        productoId: String,
        productoNombre: String
    ) {
        if (claveVieja.isNotBlank() && claveVieja != claveNueva) {
            tx.delete(indiceIdentidadRef(db, clienteId, sucursalId, claveVieja))
        }
        if (claveNueva.isNotBlank()) {
            tx.set(
                indiceIdentidadRef(db, clienteId, sucursalId, claveNueva),
                mapOf(
                    "productoId" to productoId,
                    "productoNombre" to productoNombre,
                    "clave" to claveNueva,
                    "actualizadoEn" to FieldValue.serverTimestamp()
                )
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
    fun gemeloMensaje(existente: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar): String =
        "Ya tienes '${existente.nombre} — ${existente.presentacionVisible()}'. " +
            "No se puede duplicar el mismo producto; para más stock, usa su ficha en el inventario."

    /** Mensaje del aviso por typo de 2 letras: decide la persona, no bloquea solo. */
    fun parecidoMensaje(similar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar): String =
        "Se parece a '${similar.nombre} — ${similar.presentacionVisible()}', que ya tienes " +
            "con la misma presentación. Si es un producto distinto, confirma para crearlo."
}

/**
 * Aviso de identidad: existe un producto parecido (typo de 2 letras) con la
 * misma presentación. No es un error definitivo: la persona confirma y sigue.
 */
class IdentidadParecidaException(
    val similar: com.app.administradorfarmadon.inventario.compartido.modelo.ProductoSimilar
) : Exception(IdentidadProductoHelper.parecidoMensaje(similar))
