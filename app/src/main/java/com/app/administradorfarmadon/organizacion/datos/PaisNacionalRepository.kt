package com.app.administradorfarmadon.organizacion.datos

import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.organizacion.modelo.PaisNacional
import kotlinx.coroutines.tasks.await

/**
 * Lector de la ficha nacional publicada por BrixoPanel. SOLO lectura.
 */
class PaisNacionalRepository {

    private val db get() = FarmadonFirestore.db

    /** Foto puntual para decisiones únicas (el alta congela; la venta congela). */
    suspend fun obtenerPais(iso: String): PaisNacional? {
        val id = iso.uppercase().trim()
        if (id.isBlank()) return null
        val doc = EcosistemaPaths.paises(db).document(id).get().await()
        if (!doc.exists()) return null
        return try {
            PaisNacional.fromMap(doc.id, doc.data ?: emptyMap()).takeIf { it.publicado() }
        } catch (_: Exception) { null }
    }
}
