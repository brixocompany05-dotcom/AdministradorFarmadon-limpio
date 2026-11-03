package com.app.administradorfarmadon.configuracion.usuarios.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.modulos.domain.CatalogoHerramienta
import com.app.administradorfarmadon.modulos.domain.CatalogoHijo
import com.app.administradorfarmadon.modulos.domain.ModulosResueltos
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Resuelve en tiempo real las herramientas permitidas por el plan de la farmacia,
 * escuchando el catálogo global de herramientas, la suscripción contratada
 * y los featureOverrides específicos de la farmacia.
 */
class HerramientasPlanResolver(
    private val db: FirebaseFirestore
) {
    companion object {
        private const val TAG = "HerramientasPlanResolver"
    }

    /**
     * Resuelve en vivo las herramientas del plan contratado (catálogo × contrato).
     *
     * La suscripción se elige con la regla única [PermisoSede.elegirVigente],
     * igual que el menú y la vigencia: con varios documentos, nunca gana uno
     * viejo por orden de llegada.
     *
     * @param clienteId Farmacia a observar.
     * @return Flujo con las herramientas resueltas o el error honesto.
     */
    fun observarHerramientasDelPlan(clienteId: String): Flow<HerramientasPlanResueltas> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(HerramientasPlanResueltas())
            awaitClose {}
            return@callbackFlow
        }

        var catalogoHerramientas: List<CatalogoHerramienta> = emptyList()
        var featuresPlanHerramientas: Set<String> = emptySet()
        var overridesClienteHerramientas: Map<String, Boolean> = emptyMap()
        var planNombreCache: String = ""

        fun resolverYEnviar() {
            val resueltos = if (catalogoHerramientas.isNotEmpty() && featuresPlanHerramientas.isNotEmpty()) {
                ModulosResueltos.resolver(catalogoHerramientas, featuresPlanHerramientas, overridesClienteHerramientas)
            } else emptyList()
            trySend(
                HerramientasPlanResueltas(
                    herramientas = resueltos,
                    planNombre = planNombreCache,
                    error = false
                )
            )
        }

        val listeners = mutableListOf<ListenerRegistration>()

        try {
            listeners += EcosistemaPaths.herramientasPlan(db)
                .whereEqualTo("estado", "activo")
                .addSnapshotListener { snap, error ->
                    if (error != null) {
                        Log.e(TAG, "Error escuchando catalogo de herramientas: ${error.message}", error)
                        trySend(HerramientasPlanResueltas(error = true))
                        return@addSnapshotListener
                    }
                    catalogoHerramientas = snap?.documents?.mapNotNull { doc ->
                        val nombre = doc.getString("nombre") ?: return@mapNotNull null
                        if (nombre.isBlank()) return@mapNotNull null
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
                    resolverYEnviar()
                }

            val susRef = db.collection("farmaciapp").document("app")
                .collection("farmacias").document(clienteId)
                .collection("suscripciones")

            listeners += susRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando suscripcion del plan: ${error.message}", error)
                    trySend(HerramientasPlanResueltas(error = true))
                    return@addSnapshotListener
                }
                // REGLA ÚNICA (F1): la vigente, no "la primera que aparece".
                val doc = PermisoSede.elegirVigente(snap?.documents.orEmpty())
                @Suppress("UNCHECKED_CAST")
                featuresPlanHerramientas = (doc?.get("planHerramientasContratadas") as? List<String>)?.toSet() ?: emptySet()
                planNombreCache = doc?.getString("planNombre") ?: planNombreCache
                resolverYEnviar()
            }

            val farmRef = db.collection("farmaciapp").document("app")
                .collection("farmacias").document(clienteId)

            listeners += farmRef.addSnapshotListener { snap, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando overrides de la farmacia: ${error.message}", error)
                    trySend(HerramientasPlanResueltas(error = true))
                    return@addSnapshotListener
                }
                @Suppress("UNCHECKED_CAST")
                overridesClienteHerramientas = (snap?.get("featureOverrides") as? Map<String, Boolean>) ?: emptyMap()
                if (planNombreCache.isBlank()) {
                    planNombreCache = snap?.getString("planNombre") ?: snap?.getString("plan") ?: planNombreCache
                }
                resolverYEnviar()
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se pudieron abrir las escuchas del plan: ${e.message}", e)
            trySend(HerramientasPlanResueltas(error = true))
        }

        awaitClose {
            listeners.forEach { it.remove() }
        }
    }
}
