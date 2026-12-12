package com.app.administradorfarmadon.configuracion.plan.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.suscripcion.reportepago.datos.SolicitudPagoRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Repositorio de Plan y Facturación.
 * Coordina las escuchas en tiempo real (R8) con Firestore y delega la transformación
 * de documentos al [PlanFacturacionMapper].
 */
class PlanFacturacionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val solicitudPagoRepo: SolicitudPagoRepository = SolicitudPagoRepository(db, auth)
) {
    companion object {
        private const val TAG = "PlanFacturacionRepo"
    }

    suspend fun resolverClienteId(): String {
        val uid = auth.currentUser?.uid ?: return ""
        val userDoc = PlanFacturacionPaths.usuariosFarmacia(db).document(uid).get().await()
        return userDoc.getString("clienteId")
            ?: (userDoc.get("clienteIds") as? List<*>)?.firstOrNull()?.toString()
            ?: ""
    }

    /**
     * Fuente viva del estado de cuenta (R8 — Verdad en Tiempo Real).
     * Combina suscripción, estado de farmacia y conteo de sucursales activas.
     */
    fun observarPlanInfo(clienteId: String): Flow<PlanFacturacionInfo> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(PlanFacturacionInfo(estadoSuscripcion = "sin_suscripcion"))
            awaitClose {}
            return@callbackFlow
        }

        var subDoc: DocumentSnapshot? = null
        var estadoFarmacia = ""
        var farmaciaSinSub: Triple<String, String, Int>? = null // planId, nombre, maxSucursales
        var sucursalesActivas = 0
        var monedaCodigoVivo = "PEN"
        var monedaSimboloVivo = "S/"
        var precioCatalogoCache: Pair<String, Double>? = null
        var precioCatalogoEnCurso: String? = null

        fun emitir() {
            val doc = subDoc
            if (doc == null || !doc.exists()) {
                val fb = farmaciaSinSub
                trySend(
                    PlanFacturacionInfo(
                        planId = fb?.first ?: "",
                        planNombre = fb?.second ?: "Sin Plan Asignado",
                        maxSucursales = fb?.third ?: 1,
                        sucursalesActivas = sucursalesActivas,
                        monedaCodigo = monedaCodigoVivo,
                        monedaSimbolo = monedaSimboloVivo,
                        estadoSuscripcion = "sin_suscripcion"
                    )
                )
                return
            }
            @Suppress("UNCHECKED_CAST")
            val features = (doc.get("planHerramientasContratadas") as? List<String>) ?: emptyList()
            val nombreEcosistema = doc.getString("planNombre") ?: "Plan Estándar"
            val planIdDoc = doc.getString("planId") ?: ""
            // Misma cadena que el diálogo de pago: contrato, campo histórico,
            // catálogo. Sin el tercer eslabón la tarjeta mostraba S/ 0.00.
            val precioEcosistema = (doc.get("precioAlContratar") as? Number)?.toDouble()
                ?: (doc.get("precio") as? Number)?.toDouble()
                ?: precioCatalogoCache?.takeIf { it.first == planIdDoc }?.second
                ?: 0.0

            trySend(
                PlanFacturacionMapper.construirDesdeSuscripcion(
                    doc = doc,
                    sucursalesActivas = sucursalesActivas,
                    features = features,
                    nombreEcosistema = nombreEcosistema,
                    precioEcosistema = precioEcosistema,
                    estadoFarmacia = estadoFarmacia,
                    monedaCodigo = monedaCodigoVivo,
                    monedaSimbolo = monedaSimboloVivo
                )
            )

            if (precioEcosistema <= 0.0 && planIdDoc.isNotBlank() &&
                precioCatalogoCache?.first != planIdDoc && precioCatalogoEnCurso != planIdDoc
            ) {
                precioCatalogoEnCurso = planIdDoc
                launch(Dispatchers.IO) {
                    val snapCatalogo = try {
                        EcosistemaPaths.planes(db).document(planIdDoc).get().await()
                    } catch (e: Exception) {
                        Log.w(TAG, "No se pudo leer el precio de catálogo: ${e.message}")
                        null
                    }
                    val precioCatalogo = (snapCatalogo?.get("precioMensual") as? Number)?.toDouble()
                        ?: (snapCatalogo?.get("precio") as? Number)?.toDouble() ?: 0.0
                    precioCatalogoCache = planIdDoc to precioCatalogo
                    precioCatalogoEnCurso = null
                    emitir()
                }
            }
        }

        val farmaciaListener = PlanFacturacionPaths.farmacia(db, clienteId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.e(TAG, "Error escuchando farmacia: ${err.message}", err)
                    return@addSnapshotListener
                }
                if (snap == null || !snap.exists()) {
                    farmaciaSinSub = null
                    estadoFarmacia = ""
                    monedaCodigoVivo = "PEN"
                    monedaSimboloVivo = "S/"
                } else {
                    estadoFarmacia = (snap.getString("estado") ?: "").lowercase()
                    farmaciaSinSub = Triple(
                        snap.getString("planId") ?: "",
                        snap.getString("planNombre") ?: snap.getString("plan") ?: "Sin Plan Asignado",
                        1
                    )
                    monedaCodigoVivo = snap.getString("monedaOperativa")?.takeIf { it.isNotBlank() }
                        ?: snap.getString("monedaCodigo") ?: "PEN"
                    monedaSimboloVivo = snap.getString("simboloMoneda")?.takeIf { it.isNotBlank() }
                        ?: when (monedaCodigoVivo) {
                            "USD" -> "$"; "EUR" -> "€"; "COP" -> "$"; "CLP" -> "$"; "ARS" -> "$"; "VES" -> "Bs."; else -> "S/"
                        }
                    try {
                        if (monedaCodigoVivo != SessionManager.monedaCodigo ||
                            monedaSimboloVivo != SessionManager.monedaSimbolo) {
                            SessionManager.monedaCodigo = monedaCodigoVivo
                            SessionManager.monedaSimbolo = monedaSimboloVivo
                        }
                    } catch (_: Exception) {}
                }
                emitir()
            }

        val sucursalesListener = PlanFacturacionPaths.sucursales(db, clienteId)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.e(TAG, "Error escuchando sedes: ${err.message}", err)
                    return@addSnapshotListener
                }
                sucursalesActivas = snap?.size() ?: 0
                emitir()
            }

        val subListener = PlanFacturacionPaths.suscripciones(db, clienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando suscripción: ${error.message}", error)
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                // REGLA ÚNICA (F1): la vigente, no "la primera que aparece".
                subDoc = PermisoSede.elegirVigente(snapshot?.documents.orEmpty())
                emitir()
            }

        awaitClose {
            subListener.remove()
            farmaciaListener.remove()
            sucursalesListener.remove()
        }
    }

    /**
     * Observa el historial de pagos y movimientos auditados de la suscripción.
     */
    fun observarHistorialPagos(clienteId: String): Flow<List<HistorialPagoItem>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        var auditListener: ListenerRegistration? = null
        val suscripcionesRef = PlanFacturacionPaths.suscripciones(db, clienteId)

        val subListener = suscripcionesRef.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando suscripción para historial: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            // REGLA ÚNICA (F1): el historial cuelga del contrato vigente.
            val doc = PermisoSede.elegirVigente(snapshot?.documents.orEmpty())
            if (doc == null || !doc.exists()) {
                auditListener?.remove()
                auditListener = null
                trySend(emptyList())
                return@addSnapshotListener
            }

            val subId = doc.id
            val auditoriaRef = PlanFacturacionPaths.auditoriaSuscripcion(db, clienteId, subId)
                .orderBy("fecha", Query.Direction.DESCENDING)

            auditListener?.remove()
            auditListener = auditoriaRef.addSnapshotListener { auditSnap, auditErr ->
                if (auditErr != null) {
                    val esInexistente = (auditErr.message ?: "").contains("NOT_FOUND", ignoreCase = true)
                    if (esInexistente) {
                        trySend(PlanFacturacionMapper.mapearHistorialFallback(doc))
                        return@addSnapshotListener
                    }
                    Log.e(TAG, "Error leyendo auditoría de pagos: ${auditErr.message}", auditErr)
                    close(auditErr)
                    return@addSnapshotListener
                }

                val lista = PlanFacturacionMapper.mapearHistorialAuditoria(auditSnap?.documents ?: emptyList())
                trySend(lista)
            }
        }

        awaitClose {
            subListener.remove()
            auditListener?.remove()
            auditListener = null
        }
    }

    /**
     * Observa las cuentas bancarias oficiales publicadas por BRIXO Central.
     * Delega en la puerta canónica [SolicitudPagoRepository].
     */
    fun observarCanalesPagoBrixo(): Flow<BrixoCanalesPagoInfo> =
        solicitudPagoRepo.observarCanalesPagoBrixo()

    /**
     * Observa el catálogo público de planes disponible en el ecosistema.
     */
    fun observarCatalogoPlanes(): Flow<List<PlanCatalogoItem>> = callbackFlow {
        val planesRef = EcosistemaPaths.planes(db)
        val listener = planesRef.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando catálogo de planes: ${err.message}", err)
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            val docs = snap?.documents ?: emptyList()
            trySend(PlanFacturacionMapper.mapearCatalogoPlanes(docs))
        }
        awaitClose { listener.remove() }
    }

    /**
     * Observa la última solicitud de pago reportada por la farmacia.
     * Delega en la puerta canónica [SolicitudPagoRepository] (R5.1).
     */
    fun observarUltimaSolicitudPago(clienteId: String): Flow<SolicitudPagoInfo?> =
        solicitudPagoRepo.observarUltimaSolicitud(clienteId).map { solicitud ->
            solicitud?.let {
                SolicitudPagoInfo(
                    id = it.id,
                    estado = it.estado,
                    banco = it.banco,
                    montoReportado = it.montoReportado,
                    numeroOperacion = it.numeroOperacion,
                    comprobanteUrl = it.comprobanteUrl,
                    mensajeBrixo = it.mensajeBrixo,
                    notaAclaratoriaCliente = it.notaAclaratoriaCliente,
                    fechaReporte = it.fechaReporte,
                    fechaObservacion = it.fechaObservacion
                )
            }
        }
}
