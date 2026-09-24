package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Reparación única de la identidad del catálogo, aislada por SEDE:
 *  - Escribe `identidadClave`/`identidadFuzzy` en las fichas que no lo tengan
 *    (los productos nuevos ya nacen con ellos).
 *  - Reconstruye los candados atómicos `idn-` que falten, sin pisar al dueño
 *    legítimo cuando dos fichas comparten la misma identidad (eso se reporta).
 *  - Libera candados fantasma (su dueño ya no existe) e índices legacy muertos.
 * No inventa datos: solo indexa lo que ya existe. Idempotente: correrla de
 * nuevo no cambia nada de lo que ya está bien.
 */
class ReparacionIdentidadRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {

    data class ConflictoIdentidad(
        val nombreA: String,
        val nombreB: String
    )

    data class ReporteReparacion(
        val totalProductos: Int,
        val reparados: Int,
        val yaEstabanBien: Int,
        val omitidos: Int,
        val indicesCreados: Int,
        val fantasmasLiberados: Int,
        val conflictos: List<ConflictoIdentidad>,
        // Si la marca de sede reparada no se pudo guardar, se dice con verdad:
        // los próximos guardados harán la verificación completa (más lecturas).
        val marcaNoGuardada: Boolean = false
    )

    private data class Ficha(
        val id: String,
        val nombre: String,
        val clave: String,
        val fuzzy: List<String>,
        val camposOk: Boolean
    )

    private sealed class Op {
        data class Set(val datos: Map<String, Any>) : Op()
        object Delete : Op()
    }

    private val LOTE_ESCRITURA = 350

    suspend fun reparar(
        clienteId: String,
        sucursalId: String,
        onProgreso: (hechos: Int, total: Int) -> Unit = { _, _ -> }
    ): ReporteReparacion {
        require(clienteId.isNotBlank() && sucursalId.isNotBlank()) {
            "Sesión no válida: falta la farmacia o la sede."
        }

        val productosSnap = FarmadonPaths.inventario(db, clienteId, sucursalId).get().await().documents
        val indicesSnap = FarmadonPaths.indicesFichas(db, clienteId, sucursalId).get().await().documents
        val indicesSnapPorId = indicesSnap.associateBy { it.id }
        val idsVivos = productosSnap.map { it.id }.toSet()

        // ── 1. Identidad real de cada ficha viva ────────────────────
        val fichas = ArrayList<Ficha>(productosSnap.size)
        var omitidos = 0
        val total = productosSnap.size
        for ((i, doc) in productosSnap.withIndex()) {
            val nombre = doc.getString("nombre")?.trim().orEmpty()
            if (nombre.isBlank()) {
                omitidos++
                onProgreso(i + 1, total)
                continue
            }
            val empaque = doc.getString("empaque")?.trim().orEmpty()
            val contenido = doc.getString("contenido")?.trim().orEmpty()
            val unidad = (doc.getString("contenidoUnidad") ?: doc.getString("unidadBase"))?.trim().orEmpty()
            val medida = (doc.getString("medidaConcentracion") ?: doc.getString("concentracion"))?.trim().orEmpty()
            val clave = IdentidadProductoHelper.claveIdentidad(nombre, empaque, contenido, unidad, medida)
            val fuzzy = IdentidadProductoHelper.clavesFuzzy(nombre)
            val camposCompletos = doc.getString("identidadClave") == clave &&
                ((doc.get("identidadFuzzy") as? List<*>)?.isNotEmpty() == true)
            fichas.add(Ficha(doc.id, nombre, clave, fuzzy, camposCompletos))
            onProgreso(i + 1, total)
        }

        // ── 2. Dueño elegido por clave (respeta el candado vivo) ────
        val vivasPorClave = fichas.groupBy { it.clave }
        val duenioIndicePorClave = HashMap<String, String>()
        for (d in indicesSnap) {
            val clave = d.getString("clave")?.takeIf { it.isNotBlank() } ?: continue
            val pid = d.getString("productoId")?.takeIf { it.isNotBlank() } ?: continue
            duenioIndicePorClave.putIfAbsent(clave, pid)
        }
        val duenioElegidoPorClave = HashMap<String, String>()
        for ((clave, lista) in vivasPorClave) {
            val actual = duenioIndicePorClave[clave]
            val elegido = if (actual != null && lista.any { it.id == actual }) actual else lista.first().id
            duenioElegidoPorClave[clave] = elegido
        }

        // ── 3. Operaciones: fichas, índices y limpieza ──────────────
        val ops = LinkedHashMap<String, Pair<DocumentReference, Op>>()

        fun planificar(ref: DocumentReference, op: Op) {
            ops[ref.path] = ref to op
        }

        var reparados = 0
        var yaEstabanBien = 0
        var indicesCreados = 0

        // Primero la limpieza (los sets posteriores mandan si toca el mismo doc).
        for (d in indicesSnap) {
            val esIdentidad = d.id.startsWith("idn-")
            val duenio = d.getString("productoId")?.takeIf { it.isNotBlank() }
            val vivo = duenio != null && duenio in idsVivos
            val debeBorrar = if (esIdentidad) !vivo else true // legacy: nadie lo usa ya
            if (debeBorrar) {
                planificar(d.reference, Op.Delete)
            }
        }

        for (f in fichas) {
            val esDuenio = duenioElegidoPorClave[f.clave] == f.id
            val indiceRef = IdentidadProductoHelper.indiceIdentidadRef(db, clienteId, sucursalId, f.clave)
            val indiceDoc = indicesSnapPorId[indiceRef.id]
            val indiceOk = indiceDoc?.getString("productoId") == f.id
            var reparada = false

            if (!f.camposOk) {
                planificar(
                    FarmadonPaths.inventario(db, clienteId, sucursalId).document(f.id),
                    Op.Set(
                        mapOf(
                            "identidadClave" to f.clave,
                            "identidadFuzzy" to f.fuzzy,
                            "identidadVersion" to 1
                        )
                    )
                )
                reparada = true
            }
            if (esDuenio && !indiceOk) {
                planificar(
                    indiceRef,
                    Op.Set(
                        mapOf(
                            "productoId" to f.id,
                            "productoNombre" to f.nombre,
                            "clave" to f.clave,
                            "actualizadoEn" to FieldValue.serverTimestamp()
                        )
                    )
                )
                indicesCreados++
                reparada = true
            }
            if (reparada) reparados++ else yaEstabanBien++
        }

        // ── 4. Conflictos: dos fichas vivas con la misma identidad ──
        val fantasmasLiberados = ops.values.count { it.second is Op.Delete }
        val conflictos = mutableListOf<ConflictoIdentidad>()
        for ((_, lista) in vivasPorClave) {
            if (lista.size > 1) {
                val primera = lista.first()
                lista.drop(1).forEach { otra ->
                    conflictos += ConflictoIdentidad(
                        nombreA = primera.nombre,
                        nombreB = otra.nombre
                    )
                }
            }
        }

        // ── 5. Escribir por lotes (nada a medias) ───────────────────
        val operaciones = ops.values.toList()
        operaciones.chunked(LOTE_ESCRITURA).forEach { lote ->
            val batch = db.batch()
            lote.forEach { (ref, op) ->
                when (op) {
                    is Op.Set -> batch.set(ref, op.datos, com.google.firebase.firestore.SetOptions.merge())
                    Op.Delete -> batch.delete(ref)
                }
            }
            batch.commit().await()
        }

        // Marca de sede reparada: habilita saltar la red de presentación en los
        // guardados (las fichas ya tienen huella). Si no se puede guardar, se
        // reporta: nunca se miente sobre el estado del mantenimiento.
        val marcaOk = try {
            FarmadonPaths.marcaIdentidadSede(db, clienteId, sucursalId).set(
                mapOf(
                    "identidadReparadaVersion" to 1L,
                    "identidadReparadaEn" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            ).await()
            true
        } catch (e: Exception) {
            false
        }

        return ReporteReparacion(
            totalProductos = total,
            reparados = reparados,
            yaEstabanBien = yaEstabanBien,
            omitidos = omitidos,
            indicesCreados = indicesCreados,
            fantasmasLiberados = fantasmasLiberados,
            conflictos = conflictos,
            marcaNoGuardada = !marcaOk
        )
    }
}
