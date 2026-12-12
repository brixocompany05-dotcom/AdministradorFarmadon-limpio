package com.app.administradorfarmadon.ventas.recetas.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.ventas.recetas.modelo.RegistroRecetaMedica
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/**
 * Repositorio de lectura y observación del Libro de Control de Recetas Médicas (R8/R25).
 * Aísla las consultas de Firestore dentro del contexto de farmacia y sucursal en sesión.
 */
class LibroRecetasRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {
    companion object {
        private const val TAG = "LibroRecetasRepo"
    }

    private fun ids(): Pair<String, String>? {
        val fId = SessionManager.farmaciaId.trim()
        val sId = SessionManager.sucursalId.trim()
        if (fId.isBlank() || sId.isBlank()) return null
        return fId to sId
    }

    /**
     * Escucha en vivo los registros de recetas de un mes específico (ej: "2026-11").
     * Se cancela limpiamente cuando el flujo deja de ser recolectado (R8).
     */
    fun observarRecetasDelMes(mesClave: String): Flow<List<RegistroRecetaMedica>> = callbackFlow {
        val (farmaciaId, sucursalId) = ids() ?: run {
            trySend(emptyList())
            close()
            return@callbackFlow
        }

        val ref = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
            .collection("libro_recetas")

        val listener: ListenerRegistration = ref
            .whereGreaterThanOrEqualTo("diaClave", "$mesClave-01")
            .whereLessThanOrEqualTo("diaClave", "$mesClave-31")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error observando recetas del mes $mesClave: ${error.message}", error)
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                if (snapshot == null) {
                    trySend(emptyList())
                    return@addSnapshotListener
                }

                val lista = snapshot.documents.mapNotNull { doc ->
                    try {
                        val d = doc.data ?: return@mapNotNull null
                        RegistroRecetaMedica(
                            id = doc.id,
                            ventaId = d["ventaId"] as? String ?: "",
                            numeroVenta = d["numeroVenta"] as? String ?: "",
                            tipoComprobante = d["tipoComprobante"] as? String ?: "",
                            fechaMs = (d["fechaMs"] as? Number)?.toLong() ?: 0L,
                            diaClave = d["diaClave"] as? String ?: "",
                            productoId = d["productoId"] as? String ?: "",
                            productoNombre = d["productoNombre"] as? String ?: "",
                            presentacionNombre = d["presentacionNombre"] as? String ?: "",
                            cantidad = (d["cantidad"] as? Number)?.toInt() ?: 1,
                            lotesTexto = d["lotesTexto"] as? String ?: "",
                            numeroReceta = d["numeroReceta"] as? String ?: "",
                            fechaReceta = d["fechaReceta"] as? String ?: "",
                            medicoNombre = d["medicoNombre"] as? String ?: "",
                            medicoColegiatura = d["medicoColegiatura"] as? String ?: "",
                            esRetenida = d["esRetenida"] as? Boolean ?: false,
                            pacienteNombre = d["pacienteNombre"] as? String ?: "",
                            pacienteDocumento = d["pacienteDocumento"] as? String ?: "",
                            observaciones = d["observaciones"] as? String ?: "",
                            cajeroId = d["cajeroId"] as? String ?: "",
                            cajeroNombre = d["cajeroNombre"] as? String ?: "",
                            cajaSesionId = d["cajaSesionId"] as? String ?: ""
                        )
                    } catch (e: Exception) {
                        Log.e(TAG, "Error parseando receta ${doc.id}: ${e.message}")
                        null
                    }
                }.sortedByDescending { it.fechaMs }

                trySend(lista)
            }

        awaitClose {
            listener.remove()
        }
    }
}
