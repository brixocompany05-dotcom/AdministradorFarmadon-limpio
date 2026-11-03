package com.app.administradorfarmadon.inventario.compartido.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadPrincipioActivo
import com.app.administradorfarmadon.inventario.compartido.logica.IdentidadProductoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoGlobal
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

/**
 * Catálogo global de principios activos, compartido por todos los clientes.
 *
 * Cualquier farmacia autenticada lo lee y puede alimentarlo creando un nombre
 * nuevo. El id es la llave canónica del nombre: dos farmacias que escriben
 * "Amoxicilina", "amoxicilina" o "AMOXICILINA" escriben el mismo documento.
 *
 * No guarda stock, precios, lotes ni ventas: eso sigue siendo de cada cliente.
 * La curaduría (sinónimos, fusiones) es una tarea central posterior; el alta
 * automática deja los sinónimos vacíos.
 */
class PrincipioActivoGlobalRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "PrincipioActivoGlobal"
    }

    /**
     * Observa el catálogo global en vivo (caché primero, verdad del servidor
     * después, reconexión automática).
     *
     * @return Flujo de estados del catálogo.
     */
    fun observarPrincipiosActivosEstado(): Flow<EstadoCatalogo<PrincipioActivoGlobal>> =
        ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.principiosActivosGlobales(db)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "los principios activos",
            mapear = { doc ->
                val nombre = doc.getString("nombre")?.trim().orEmpty()
                if (nombre.isBlank()) {
                    null
                } else {
                    PrincipioActivoGlobal(
                        id = doc.id,
                        nombre = nombre,
                        nombreNormalizado = doc.getString("nombreNormalizado")
                            ?.trim()
                            .orEmpty()
                            .ifBlank { IdentidadProductoHelper.normalizarNombre(nombre) },
                        sinonimos = (doc.get("sinonimos") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
                            .orEmpty(),
                        creadoEn = doc.get("creadoEn"),
                        actualizadoEn = doc.get("actualizadoEn"),
                        requiereRevision = doc.getBoolean("requiereRevision") == true
                    )
                }
            }
        )

    /**
     * Crea el principio activo en el catálogo global si todavía no existe.
     *
     * La transacción lee el documento por su llave normalizada y lo crea solo
     * si falta: dos terminales que crean el mismo nombre a la vez terminan con
     * un único documento. Si ya existe, devuelve el nombre canónico guardado,
     * no el texto que acaba de escribir la persona.
     *
     * @param nombre Nombre escrito por la persona.
     * @return Principio canónico, o el fallo real de la nube.
     */
    suspend fun crearSiNoExiste(nombre: String, requiereRevision: Boolean = false): Result<PrincipioActivoGlobal> {
        return try {
            val catalogo = leerCatalogo()
            when (val resolucion = IdentidadPrincipioActivo.resolver(nombre, catalogo)) {
                is IdentidadPrincipioActivo.Resolucion.Existente ->
                    Result.success(resolucion.principio)

                is IdentidadPrincipioActivo.Resolucion.Similar ->
                    crearCanonico(resolucion.canonico, requiereRevision = true)

                is IdentidadPrincipioActivo.Resolucion.Nuevo ->
                    crearCanonico(resolucion.canonico, requiereRevision)

                is IdentidadPrincipioActivo.Resolucion.Invalido ->
                    Result.failure(IllegalArgumentException(resolucion.mensaje))
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo resolver el catálogo global: ${e.message}")
            Result.failure(e)
        }
    }

    /** Catálogo global actual, para resolver identidad antes de escribir. */
    private suspend fun leerCatalogo(): List<PrincipioActivoGlobal> =
        FarmadonPaths.principiosActivosGlobales(db).get().await().documents.mapNotNull { doc ->
            val nombre = doc.getString("nombre")?.trim().orEmpty()
            if (nombre.isBlank()) {
                null
            } else {
                PrincipioActivoGlobal(
                    id = doc.id,
                    nombre = nombre,
                    nombreNormalizado = doc.getString("nombreNormalizado")
                        ?.trim()
                        .orEmpty()
                        .ifBlank { IdentidadProductoHelper.normalizarNombre(nombre) },
                    requiereRevision = doc.getBoolean("requiereRevision") == true
                )
            }
        }

    /**
     * Persiste un principio ya canonizado.
     *
     * La decisión de identidad vive en [IdentidadPrincipioActivo]; aquí solo se
     * guarda. Si el id canónico existe, devuelve la verdad del servidor; si no,
     * nace con la marca de revisión cuando la persona confirmó que era distinto.
     *
     * @param canonico Resultado canónico ya validado.
     * @param requiereRevision Marca para la limpieza de parecidos.
     * @return Principio persistido o el fallo real de la nube.
     */
    suspend fun crearCanonico(
        canonico: IdentidadPrincipioActivo.Canonico,
        requiereRevision: Boolean = false
    ): Result<PrincipioActivoGlobal> {
        val visible = canonico.nombre
        val normalizado = canonico.clave
        if (!canonico.esValido || normalizado.isBlank()) {
            return Result.failure(IllegalArgumentException(canonico.invalido ?: "Principio inválido."))
        }
        val id = normalizado.replace(' ', '-')
        val ref = FarmadonPaths.principiosActivosGlobales(db).document(id)
        return try {
            val creado = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    PrincipioActivoGlobal(
                        id = id,
                        nombre = snap.getString("nombre")?.trim().orEmpty().ifBlank { visible },
                        nombreNormalizado = snap.getString("nombreNormalizado")
                            ?.trim()
                            .orEmpty()
                            .ifBlank { normalizado },
                        sinonimos = (snap.get("sinonimos") as? List<*>)
                            ?.mapNotNull { it?.toString()?.trim()?.takeIf(String::isNotBlank) }
                            .orEmpty(),
                        creadoEn = snap.get("creadoEn"),
                        actualizadoEn = snap.get("actualizadoEn"),
                        requiereRevision = snap.getBoolean("requiereRevision") == true
                    )
                } else {
                    tx.set(
                        ref,
                        mapOf(
                            "id" to id,
                            "nombre" to visible,
                            "nombreNormalizado" to normalizado,
                            "sinonimos" to emptyList<String>(),
                            "creadoEn" to FieldValue.serverTimestamp(),
                            "actualizadoEn" to FieldValue.serverTimestamp(),
                            "requiereRevision" to requiereRevision
                        )
                    )
                    PrincipioActivoGlobal(
                        id = id,
                        nombre = visible,
                        nombreNormalizado = normalizado,
                        requiereRevision = requiereRevision
                    )
                }
            }.await()
            Result.success(creado)
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo alimentar el catálogo global: ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * Siembra el catálogo global con los principios que ya existen en las
     * fichas de una farmacia.
     *
     * Es una migración idempotente y best-effort: lee los productos de sus
     * sucursales, junta los nombres únicos (el texto único viejo y la lista
     * nueva) y crea los que falten. No modifica ningún producto, no borra
     * nombres y no comparte stock: solo alimenta el vocabulario común.
     *
     * @param clienteId Farmacia cuyas fichas se van a sembrar.
     */
    suspend fun sembrarDesdeFarmacia(clienteId: String) {
        if (clienteId.isBlank()) return
        try {
            val nombres = mutableSetOf<String>()
            val sedes = FarmadonPaths.sucursales(db, clienteId).get().await()
                .documents.map { it.id }
                .ifEmpty { listOf("principal") }
            for (sede in sedes) {
                var ultimo: com.google.firebase.firestore.DocumentSnapshot? = null
                while (true) {
                    val base = FarmadonPaths.inventario(db, clienteId, sede).limit(400)
                    val pagina = (if (ultimo == null) base else base.startAfter(ultimo)).get().await()
                    if (pagina.isEmpty) break
                    for (doc in pagina.documents) {
                        doc.getString("principioActivo")
                            ?.trim()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { nombres.add(it) }
                        (doc.get("principiosActivos") as? List<*>)?.forEach { item ->
                            val nombre = (item as? Map<*, *>)?.get("nombre")?.toString()?.trim()
                            if (!nombre.isNullOrBlank()) nombres.add(nombre)
                        }
                    }
                    ultimo = pagina.documents.last()
                    if (pagina.size() < 400) break
                }
            }
            nombres.forEach { nombre ->
                val canonico = IdentidadPrincipioActivo.canonizar(nombre)
                if (!canonico.esValido) return@forEach
                canonico.componentes.forEach { componente -> crearSiNoExiste(componente) }
            }
            Log.d(TAG, "Semilla de principios activos: ${nombres.size} nombres revisados.")
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo sembrar el catálogo global de principios: ${e.message}")
        }
    }
}
