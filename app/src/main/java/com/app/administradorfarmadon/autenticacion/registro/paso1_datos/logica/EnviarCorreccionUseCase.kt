package com.app.administradorfarmadon.autenticacion.registro.paso1_datos.logica

import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.ConflictoVersionException
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.LectorPlanRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.PlanNoDisponibleException
import com.app.administradorfarmadon.autenticacion.registro.paso1_datos.datos.Paso1UiState
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.*

interface EnviarCorreccionUseCase {
    /**
     * Envía la corrección del expediente dentro de una transacción.
     *
     * @param uid             auth uid del postulante (para dar con el expediente).
     * @param state           datos ya validados del formulario corregido.
     * @param requestId       identificador de este envío (reserva de trazabilidad).
     * @param versionOriginal versión del expediente que el postulante tenía a la vista.
     * @param originalRuc     RUC del expediente; nunca se cambia en corrección.
     * @param nuevoPlanId     plan elegido si la central pidió cambiar de plan.
     * @throws ConflictoVersionException   la central editó el expediente mientras tanto.
     * @throws PlanNoDisponibleException   el plan nuevo ya no existe o fue apagado.
     */
    suspend fun ejecutar(
        uid: String,
        state: Paso1UiState,
        requestId: String,
        versionOriginal: Long,
        originalRuc: String,
        nuevoPlanId: String = ""
    )
}

class EnviarCorreccionUseCaseImpl(private val db: FirebaseFirestore = FarmadonFirestore.db) : EnviarCorreccionUseCase {
    /**
     * Guarda la corrección en una sola transacción atómica (R9, R25): con la versión vigente del
     * expediente, respetando la identidad inmutable previa (RUC y correo sin mutar para evitar huérfanos),
     * con el plan nuevo comprobado y tasado dentro de la misma operación, y sellando la línea de tiempo.
     *
     * @throws ConflictoVersionException la central editó el expediente mientras tanto.
     * @throws PlanNoDisponibleException el plan nuevo ya no existe o fue apagado.
     */

    override suspend fun ejecutar(
        uid: String,
        state: Paso1UiState,
        requestId: String,
        versionOriginal: Long,
        originalRuc: String,
        nuevoPlanId: String
    ) {
        db.runTransaction { tx ->
            val targetRuc = if (originalRuc.isNotBlank()) originalRuc else uid
            val solicitudesCol = AuthPaths.solicitudes(db)
            val solicitudRef = solicitudesCol.document(targetRuc)

            // 1. Lectura y validación directa del expediente
            var doc = tx.get(solicitudRef)
            var actualRef = solicitudRef

            if (!doc.exists() && uid.isNotBlank() && uid != targetRuc) {
                val altRef = solicitudesCol.document(uid)
                val altDoc = tx.get(altRef)
                if (altDoc.exists()) {
                    actualRef = altRef
                    doc = altDoc
                }
            }

            if (!doc.exists()) {
                throw Exception("No se encontró el expediente de solicitud para la farmacia.")
            }

            val versionActual = doc.getLong("version") ?: 1L
            if (versionOriginal > 0 && versionActual != versionOriginal) {
                throw ConflictoVersionException(
                    "El expediente fue modificado por BRIXO mientras editabas. Recarga para ver los cambios."
                )
            }
            val savedUid = doc.getString("uid") ?: "cliente"

            // Un reenvío sin cambios no es una corrección: dejaría el expediente
            // marcado como "corregido" con ANTES = DESPUÉS y el agente aprobaría
            // el mismo dato observado. Se exige un cambio real en al menos uno
            // de los campos que BRIXO pidió corregir.
            val camposObservados = (doc.get("camposACorregir") as? List<*>)
                ?.filterIsInstance<String>()
                ?: emptyList()
            if (camposObservados.isNotEmpty()) {
                val hayCambio = camposObservados.any { campo ->
                    when (campo) {
                        "nombreFarmacia" -> state.nombreFarmacia.trim() != (doc.getString("nombreFarmacia") ?: "").trim()
                        "dueno" -> state.dueno.trim() != (doc.getString("dueno") ?: "").trim()
                        "telefono" -> state.telefono.trim() != (doc.getString("telefono") ?: "").trim()
                        "direccion" -> state.direccion.trim() != (doc.getString("direccion") ?: "").trim()
                        "ruc" -> state.ruc.trim() != (doc.getString("ruc") ?: "").trim()
                        "planId", "plan" -> nuevoPlanId.isNotBlank() && nuevoPlanId != (doc.getString("planId") ?: "")
                        "ubicacionGeo" -> {
                            val actual = doc.getGeoPoint("ubicacionGeo")
                            val lat = state.latitud
                            val lng = state.longitud
                            actual == null || lat == null || lng == null ||
                                actual.latitude != lat || actual.longitude != lng
                        }
                        else -> true
                    }
                }
                if (!hayCambio) {
                    throw Exception("No cambiaste el dato observado. Corrige el campo señalado antes de enviar.")
                }
            }

            // 2. Preparar actualización limpia de los campos corregidos
            val now = Date()
            val iso8601 = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.format(now)

            val detalleNota = if (state.notaAclaratoria.isNotBlank()) {
                state.notaAclaratoria.trim()
            } else {
                "El cliente envió la corrección solicitada directamente."
            }

            val rucInmutable = if (originalRuc.isNotBlank()) originalRuc else targetRuc
            val updates = mutableMapOf<String, Any>(
                "nombreFarmacia" to state.nombreFarmacia.trim(),
                "dueno" to state.dueno.trim(),
                "ruc" to rucInmutable,
                "telefono" to state.telefono.trim(),
                "direccion" to state.direccion.trim(),
                "estado" to "pendiente",
                "correccionSolicitada" to false,
                "fechaSolicitud" to FieldValue.serverTimestamp(),
                "version" to versionActual + 1,
                "correccionRecibidaAt" to FieldValue.serverTimestamp(),
                "fechaCorreccion" to iso8601,
                "fechaCorreccion_ts" to FieldValue.serverTimestamp(),
                "lineaTiempo" to FieldValue.arrayUnion(mapOf(
                    "tipo" to "CORRECCION_ENVIADA_CLIENTE",
                    "agente" to savedUid,
                    "ts" to com.google.firebase.Timestamp(now),
                    "detalle" to detalleNota
                ))
            )

            if (state.notaAclaratoria.isNotBlank()) {
                updates["notaAclaratoriaCliente"] = state.notaAclaratoria.trim()
            }

            if (state.latitud != null && state.longitud != null) {
                updates["ubicacionGeo"] = GeoPoint(state.latitud, state.longitud)
            }

            // Persistir cambio de plan si el cliente eligió uno distinto al observado.
            // Sin esto, la corrección de plan se perdía silenciosamente: el doc
            // seguía con el planId viejo y BrixoPanel aprobaría el plan equivocado.
            // El plan se relee AQUÍ dentro, con la verdad del momento: si murió,
            // no se guarda nada (PlanNoDisponible) y si vive, nombre y precio se
            // toman de él — jamás queda un precio viejo pegado a un plan nuevo.
            val planNuevo = nuevoPlanId.trim()
            val planOriginalDoc = doc.getString("planId") ?: ""
            if (planNuevo.isNotBlank() && planNuevo != planOriginalDoc) {
                val planDoc = tx.get(EcosistemaPaths.planes(db).document(planNuevo))
                val precioPlan = planDoc.getDouble("precioMensual")
                if (!LectorPlanRegistro.estaVivo(planDoc) || precioPlan == null) {
                    throw PlanNoDisponibleException()
                }
                updates["planId"] = planNuevo
                updates["precioOfrecido"] = precioPlan
                // Solo sobrescribir el nombre si el plan lo trae: un "" borraría
                // el dato existente (fallo silencioso).
                planDoc.getString("nombre")?.let { updates["planNombre"] = it }
            }

            // Persistir país elegido/corregido + sus monedas derivadas del catálogo.
            // Sin esto, la elección de país durante una corrección moría al enviar:
            // el expediente quedaba huérfano de país y la aprobación inventaría uno.
            val paisEnDoc = (doc.getString("pais") ?: "").trim().uppercase()
            val paisCorregido = state.paisIso.trim().uppercase()
            if (paisCorregido.isNotBlank() && paisCorregido != paisEnDoc) {
                val monedaPais = com.app.administradorfarmadon.organizacion.datos.CatalogoPaises.monedaDe(paisCorregido)
                if (monedaPais.first.isNotBlank()) {
                    updates["pais"] = paisCorregido
                    updates["monedaOperativa"] = monedaPais.first
                    updates["simboloMoneda"] = monedaPais.second
                }
            }


            tx.update(actualRef, updates)
        }.await()
    }
}

