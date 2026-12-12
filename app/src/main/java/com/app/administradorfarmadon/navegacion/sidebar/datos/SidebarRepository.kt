package com.app.administradorfarmadon.navegacion.sidebar.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.modulos.domain.CatalogoHerramienta
import com.app.administradorfarmadon.modulos.domain.CatalogoHijo
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Puerta canónica oficial para leer el catálogo compartido de herramientas del plan (R5, R5.1).
 */
class SidebarRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "SidebarRepository"
    }

    /**
     * Observa en tiempo real las herramientas activas del ecosistema.
     */
    fun observarCatalogoHerramientas(): Flow<List<CatalogoHerramienta>> = callbackFlow {
        val herramientasRef = EcosistemaPaths.herramientasPlan(db)
            .whereEqualTo("estado", "activo")

        val toolsListener = herramientasRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando herramientas_plan: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            val catalogo = snapshot?.documents?.mapNotNull { doc ->
                val nombre = doc.getString("nombre") ?: ""
                if (nombre.isEmpty()) {
                    Log.w(TAG, "Herramienta sin nombre en el catálogo (id=${doc.id}): se omite del menú.")
                    return@mapNotNull null
                }

                @Suppress("UNCHECKED_CAST")
                val hijos = (doc.get("hijos") as? List<Map<String, Any?>>)?.mapNotNull { h ->
                    CatalogoHijo(
                        clave = h["clave"] as? String ?: "",
                        nombre = h["nombre"] as? String ?: "",
                        activo = (h["activo"] as? Boolean) ?: true
                    )
                } ?: emptyList()

                CatalogoHerramienta(
                    id = doc.id,
                    modulo = doc.getString("modulo") ?: doc.id,
                    nombre = nombre,
                    categoria = doc.getString("categoria") ?: "OTROS",
                    orden = doc.getDouble("orden")?.toInt() ?: 0,
                    icono = doc.getString("icono") ?: "",
                    estado = doc.getString("estado") ?: "activo",
                    hijos = hijos
                )
            } ?: emptyList()

            trySend(catalogo)
        }

        awaitClose { toolsListener.remove() }
    }
}
