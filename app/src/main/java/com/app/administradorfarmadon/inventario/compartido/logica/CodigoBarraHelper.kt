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
        val codLimpio = limpiar(codigoRaw)
        if (codLimpio.isBlank() || clienteId.isBlank()) return null

        val inv = FarmadonPaths.inventario(db, clienteId, sucursalId)

        val snap1 = inv.whereEqualTo("codigoBarras", codLimpio).limit(5).get().await()
        snap1.documents.firstOrNull { it.id != excludeId }?.let {
            return Pair(it.id, it.getString("nombre") ?: "otro producto")
        }

        val snap2 = inv.whereEqualTo("codigo", codLimpio).limit(5).get().await()
        snap2.documents.firstOrNull { it.id != excludeId }?.let {
            return Pair(it.id, it.getString("nombre") ?: "otro producto")
        }

        val snap3 = inv.whereArrayContains("codigosSecundarios", codLimpio).limit(5).get().await()
        snap3.documents.firstOrNull { it.id != excludeId }?.let {
            return Pair(it.id, it.getString("nombre") ?: "otro producto")
        }

        val base = baseSinSufijo(codLimpio)
        if (base.isNotBlank() && base != codLimpio) {
            val base1 = inv.whereEqualTo("codigoBarras", base).limit(5).get().await()
                .documents.firstOrNull { it.id != excludeId }
                ?: inv.whereEqualTo("codigo", base).limit(5).get().await()
                    .documents.firstOrNull { it.id != excludeId }
            if (base1 != null) {
                val nombre = base1.getString("nombre") ?: "otro producto"
                return Pair(base1.id, "$nombre (Fracción de $base)")
            }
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

    suspend fun generarCodigoInternoUnico(db: FirebaseFirestore, clienteId: String): String {
        val random = Random()
        for (intento in 1..10) {
            val numero = random.nextInt(900000) + 100000
            val candidato = "FMD-$numero"
            if (buscarDuplicadoOutside(db, clienteId, candidato) == null) {
                return candidato
            }
        }
        return "FMD-${System.currentTimeMillis().toString().takeLast(8)}"
    }

    suspend fun generarCodigoPresentacionUnico(
        db: FirebaseFirestore,
        clienteId: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva
    ): String {
        val random = Random()
        repeat(50) {
            val numero = random.nextInt(900000) + 100000
            val candidato = "FMD-$numero"
            val ref = indiceRef(db, clienteId, sucursalId, candidato)
            if (!ref.get().await().exists() &&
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
