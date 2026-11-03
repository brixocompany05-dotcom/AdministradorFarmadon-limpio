package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.tasks.await
import java.util.Random

/**
 * Fuente única de verdad para códigos de barras, aislada por SEDE.
 * - Limpia y normaliza en un solo sitio (sin Regex duplicado).
 * - Centraliza la búsqueda de duplicados fuera de transacción (3 índices + sufijo fracción).
 * - Provee el índice atómico dentro de transacción para blindaje real sin carrera.
 */
object CodigoBarraHelper {

    private val REGEX_LIMPIEZA = Regex("[^a-zA-Z0-9_-]")
    private val REGEX_FRACCION = Regex("-(B|U)\\d+$", RegexOption.IGNORE_CASE)

    fun limpiar(raw: String): String =
        raw.replace(REGEX_LIMPIEZA, "").uppercase().trim()

    fun leerCodigo(doc: DocumentSnapshot): String =
        doc.getString("codigoBarras") ?: doc.getString("codigo") ?: ""

    fun baseSinSufijo(codigoLimpio: String): String =
        codigoLimpio.replace(REGEX_FRACCION, "").trim()

    fun esValido(codigoLimpio: String): Boolean = codigoLimpio.isNotBlank()

    /** Longitud apta para el lector de pistola (Code128 en etiqueta 50x30). */
    const val LONGITUD_MINIMA = 4
    const val LONGITUD_MAXIMA = 20

    /**
     * ÚNICA regla de longitud (la usan la pantalla, el guardado y la impresora).
     * - Muy corto: el lector no lo lee de forma confiable.
     * - Demasiado largo: en la etiqueta saldría cortado o ilegible.
     * @return mensaje humano del problema, o null si la longitud está bien.
     */
    fun problemaDeLongitud(codigoLimpio: String): String? = when {
        codigoLimpio.isBlank() -> null // la ausencia de código se valida en cada puerta
        codigoLimpio.length < LONGITUD_MINIMA ->
            "El código '$codigoLimpio' tiene ${codigoLimpio.length} caracteres y el lector " +
                "necesita al menos $LONGITUD_MINIMA para leerlo de forma confiable. " +
                "Usa un código de $LONGITUD_MINIMA a $LONGITUD_MAXIMA caracteres."
        codigoLimpio.length > LONGITUD_MAXIMA ->
            "El código '$codigoLimpio' tiene ${codigoLimpio.length} caracteres y excede el " +
                "máximo de $LONGITUD_MAXIMA: en la etiqueta saldría cortado o ilegible. " +
                "Usa un código de $LONGITUD_MINIMA a $LONGITUD_MAXIMA caracteres."
        else -> null
    }

    fun claveFicha(nombre: String, empaque: String, medida: String): String {
        fun norm(s: String) = s.trim().lowercase().replace(Regex("\\s+"), " ")
        return "${norm(nombre)}|${norm(empaque)}|${norm(medida)}"
    }

    fun indiceFichaRef(db: FirebaseFirestore, clienteId: String, sucursalId: String, clave: String): DocumentReference =
        FarmadonPaths.indicesFichas(db, clienteId, sucursalId).document(clave.hashCode().toString() + "_" + clave.take(80).replace("/", "-").replace("|", "_"))

    fun borrarIndiceFichaEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        claveFicha: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ) {
        if (claveFicha.isBlank()) return
        val ref = indiceFichaRef(db, clienteId, sucursalId, claveFicha)
        tx.delete(ref)
    }

    fun indiceRef(db: FirebaseFirestore, clienteId: String, sucursalId: String, codigoLimpio: String): DocumentReference =
        FarmadonPaths.indicesCodigos(db, clienteId, sucursalId).document(codigoLimpio)

    suspend fun buscarDuplicadoOutside(
        db: FirebaseFirestore,
        clienteId: String,
        codigoRaw: String,
        excludeId: String = "",
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ): Pair<String, String>? {
        val ficha = buscarFichaPorCodigo(db, clienteId, codigoRaw, excludeId, sucursalId) ?: return null
        return Pair(ficha.productoId, ficha.nombreParaAviso())
    }

    /**
     * Ficha concreta de una sede que corresponde a un código, y cómo se resolvió.
     *
     * @param documento Documento real del inventario de esa sede.
     * @param codigoBase Código base del que esta ficha es una fracción ("" si no lo es).
     */
    data class FichaPorCodigo(
        val documento: DocumentSnapshot,
        val codigoBase: String = ""
    ) {
        val productoId: String get() = documento.id

        val nombre: String get() = documento.getString("nombre") ?: "otro producto"

        /** Nombre honesto para un aviso: dice si es una fracción de otro código. */
        fun nombreParaAviso(): String =
            if (codigoBase.isBlank()) nombre else "$nombre (Fracción de $codigoBase)"
    }

    /**
     * Busca la ficha que corresponde a un código dentro de UNA sede.
     *
     * Es la única regla de resolución del catálogo: código de barras, código
     * interno, códigos secundarios y, al final, la fracción del código base.
     * La usan el aviso de duplicado de esta sede y la búsqueda de la misma
     * ficha en las demás sedes del negocio: un solo criterio para todos.
     *
     * @param db Firestore.
     * @param clienteId Farmacia dueña del inventario.
     * @param codigoRaw Código tal como llegó (se limpia aquí).
     * @param excludeId Producto que no cuenta como coincidencia (su propia ficha).
     * @param sucursalId Sede donde se busca.
     * @return La ficha encontrada, o null si el código está libre en esa sede.
     */
    suspend fun buscarFichaPorCodigo(
        db: FirebaseFirestore,
        clienteId: String,
        codigoRaw: String,
        excludeId: String = "",
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ): FichaPorCodigo? {
        val codLimpio = limpiar(codigoRaw)
        if (codLimpio.isBlank() || clienteId.isBlank()) return null

        val inv = FarmadonPaths.inventario(db, clienteId, sucursalId)

        inv.whereEqualTo("codigoBarras", codLimpio).limit(5).get().await()
            .documents.firstOrNull { it.id != excludeId }?.let { return FichaPorCodigo(it) }

        inv.whereEqualTo("codigo", codLimpio).limit(5).get().await()
            .documents.firstOrNull { it.id != excludeId }?.let { return FichaPorCodigo(it) }

        inv.whereArrayContains("codigosSecundarios", codLimpio).limit(5).get().await()
            .documents.firstOrNull { it.id != excludeId }?.let { return FichaPorCodigo(it) }

        val base = baseSinSufijo(codLimpio)
        if (base.isNotBlank() && base != codLimpio) {
            val deBase = inv.whereEqualTo("codigoBarras", base).limit(5).get().await()
                .documents.firstOrNull { it.id != excludeId }
                ?: inv.whereEqualTo("codigo", base).limit(5).get().await()
                    .documents.firstOrNull { it.id != excludeId }
            if (deBase != null) return FichaPorCodigo(deBase, codigoBase = base)
        }
        return null
    }

    fun verificarUnicidadEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        codigoLimpio: String,
        productoIdActual: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ) {
        if (codigoLimpio.isBlank()) return

        val ref = indiceRef(db, clienteId, sucursalId, codigoLimpio)
        val snap = tx.get(ref)
        if (snap.exists()) {
            val dueno = snap.getString("productoId") ?: ""
            if (dueno.isNotBlank() && dueno != productoIdActual) {
                val nombre = snap.getString("productoNombre") ?: "otro producto"
                throw IllegalArgumentException("El código '$codigoLimpio' ya pertenece a '$nombre'.")
            }
            if (dueno.isBlank()) {
                throw IllegalArgumentException("El código '$codigoLimpio' ya está asignado a otro producto.")
            }
        }

        val base = baseSinSufijo(codigoLimpio)
        if (base.isNotBlank() && base != codigoLimpio) {
            val baseRef = indiceRef(db, clienteId, sucursalId, base)
            val baseSnap = tx.get(baseRef)
            if (baseSnap.exists()) {
                val duenoBase = baseSnap.getString("productoId") ?: ""
                if (duenoBase.isNotBlank() && duenoBase != productoIdActual) {
                    val nombreBase = baseSnap.getString("productoNombre") ?: "otro producto"
                    throw IllegalArgumentException("El código base '$base' ya pertenece a '$nombreBase' (fracción $codigoLimpio).")
                }
            }
        }
    }

    suspend fun generarCodigoInternoUnico(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ): String = sortearCodigoFmdUnico(db, clienteId, sucursalId, intentos = 10, revisarIndice = false)

    suspend fun generarCodigoPresentacionUnico(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ): String = sortearCodigoFmdUnico(db, clienteId, sucursalId, intentos = 50, revisarIndice = true)

    /**
     * Sorteo único de códigos "FMD-######" (R25: un solo generador).
     *
     * Prueba candidatos al azar hasta hallar uno libre contra Firestore; si se
     * acaban los intentos, usa la hora como último recurso. La presentación
     * además revisa el índice atómico porque su código vive ahí.
     *
     * @param intentos cuántos candidatos se prueban antes del último recurso.
     * @param revisarIndice true si el candidato también debe estar libre en el índice.
     * @return código libre (o con hora si se agotaron los intentos).
     */
    private suspend fun sortearCodigoFmdUnico(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String,
        intentos: Int,
        revisarIndice: Boolean
    ): String {
        val random = Random()
        repeat(intentos) {
            val numero = random.nextInt(900000) + 100000
            val candidato = "FMD-$numero"
            val libreEnIndice = !revisarIndice ||
                !indiceRef(db, clienteId, sucursalId, candidato).get().await().exists()
            if (libreEnIndice &&
                buscarDuplicadoOutside(db, clienteId, candidato, "", sucursalId) == null
            ) {
                return candidato
            }
        }
        return "FMD-${System.currentTimeMillis().toString().takeLast(8)}"
    }

    fun crearIndiceEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        codigoLimpio: String,
        productoId: String,
        productoNombre: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ) {
        if (codigoLimpio.isBlank()) return
        val ref = indiceRef(db, clienteId, sucursalId, codigoLimpio)
        tx.set(
            ref,
            mapOf(
                "productoId" to productoId,
                "productoNombre" to productoNombre,
                "actualizadoEn" to FieldValue.serverTimestamp()
            )
        )
    }

    fun borrarIndiceEnTransaccion(
        tx: Transaction,
        db: FirebaseFirestore,
        clienteId: String,
        codigoLimpio: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ) {
        if (codigoLimpio.isBlank()) return
        val ref = indiceRef(db, clienteId, sucursalId, codigoLimpio)
        tx.delete(ref)
    }
}
