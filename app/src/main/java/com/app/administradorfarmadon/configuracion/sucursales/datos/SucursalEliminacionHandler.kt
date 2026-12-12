package com.app.administradorfarmadon.configuracion.sucursales.datos

import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.sucursales.logica.SucursalValidador
import com.app.administradorfarmadon.configuracion.usuarios.datos.ContratosUsuarioPadre
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

class SucursalEliminacionHandler(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth
) {
    companion object {
        private const val TAG = "SucursalEliminacionHdl"

        /**
         * Regla única de "sigue activo": solo cuenta quien NO tiene sello de baja.
         *
         * Las fichas antiguas sin ese campo cuentan como activas. Se usa igual
         * en la lectura previa y en la re-lectura dentro de la transacción,
         * para que nadie dado de baja entremedio sea tocado ni contado.
         */
        private fun fichaSigueActiva(ficha: DocumentSnapshot): Boolean =
            ficha.getBoolean("dadoDeBaja") != true

        /**
         * El dueño no es "personal de sede": su ficha es itinerante y no puede
         * sellarse ni reubicarse al eliminar una sede (R1/R25).
         */
        private fun esFichaDueno(ficha: DocumentSnapshot): Boolean {
            if (ficha.getBoolean("esDueno") == true) return true
            val rol = ficha.getString("rolNombre") ?: ficha.getString("rol") ?: ""
            return PuertaDueno.esDueno(rolNombre = rol)
        }
    }

    suspend fun ejecutarEliminacion(
        clienteId: String,
        sucursalId: String,
        manejoPersonal: ManejoPersonalEliminacion
    ) {
        if (sucursalId == "principal") {
            throw IllegalStateException("La Sede Principal es el ancla del negocio y no puede ser eliminada.")
        }
        if (clienteId.isBlank()) throw IllegalArgumentException("ID de farmacia inválido.")

        // Personal ACTIVO vinculado a la sede (las bajas selladas no se
        // reubican ni se cuentan: ya no tienen acceso y no vuelven).
        val usuariosSubRef = SucursalesPaths.usuarios(db, clienteId)
        val usuariosAfectados = usuariosSubRef.whereEqualTo("sucursalId", sucursalId).get().await()
            .documents.filter { fichaSigueActiva(it) && !esFichaDueno(it) }

        // Sedes reales para reconstruir el espejo dentro de la tx con verdad
        // fresca del servidor (misma reconstrucción canónica que al guardar).
        val sedesPrevias = SucursalesPaths.sucursales(db, clienteId).get().await().documents

        // Transacción en DOS FASES: primero TODAS las lecturas (sede,
        // farmacia, fichas del personal, sedes del espejo) y después TODAS
        // las escrituras. Firestore aborta si una lectura llega después de
        // una escritura, y con 2+ empleados eso fallaba siempre.
        db.runTransaction { tx ->
            val docRef = SucursalesPaths.sucursales(db, clienteId).document(sucursalId)
            val snap = tx.get(docRef)
            if (!snap.exists()) {
                throw IllegalStateException("La sede que intentas eliminar ya fue dada de baja o eliminada previamente por otro usuario.")
            }
            if (snap.getBoolean("esPrincipal") == true) {
                throw IllegalStateException("La Sede Principal no puede ser eliminada.")
            }

            val nombreEliminado = snap.getString("nombre") ?: "Sede"
            val direccionEliminada = snap.getString("direccion") ?: ""

            val farmaciaRef = SucursalesPaths.farmacia(db, clienteId)
            val farmaciaSnap = tx.get(farmaciaRef)

            // 1. Procesar colaboradores según la decisión del dueño/administrador.
            // FASE LECTURAS: fichas frescas de cada afectado (solo siguen en
            // juego los que existen, permanecen en esta sede y siguen activos:
            // si otra terminal le dio de baja entremedio, ya no se lo toca).
            val fichasFrescas = usuariosAfectados.mapNotNull { uDoc ->
                val uRef = SucursalesPaths.usuarios(db, clienteId).document(uDoc.id)
                try {
                    val freshSnap = tx.get(uRef)
                    if (!freshSnap.exists()) return@mapNotNull null
                    if (freshSnap.getString("sucursalId") != sucursalId) return@mapNotNull null
                    if (!fichaSigueActiva(freshSnap)) return@mapNotNull null
                    if (esFichaDueno(freshSnap)) return@mapNotNull null
                    freshSnap
                } catch (_: Exception) { null }
            }

            // Sedes frescas para el espejo (sin la que se elimina).
            val sedesFrescas = sedesPrevias
                .filter { it.id != sucursalId }
                .map { tx.get(it.reference) }
                .filter { it.exists() }
            val idsFrescas = sedesFrescas.map { it.id }.toSet()

            // Destinos frescos: cada sede a donde va personal debe existir,
            // ser distinta de la que se elimina y seguir operativa. Si la
            // pantalla quedó vieja (otra terminal la apagó o borró), se
            // rechaza todo aquí antes de mover a nadie.
            val idsDestino = SucursalValidador.idsSedeDestino(manejoPersonal, usuariosAfectados.map { it.id })
            val nombresDestino = mutableMapOf<String, String>()
            idsDestino.forEach { destinoId ->
                if (destinoId == sucursalId) {
                    throw IllegalStateException("El personal no puede quedarse en la sede que se elimina. Elige otra sede destino.")
                }
                val destinoSnap = tx.get(SucursalesPaths.sucursales(db, clienteId).document(destinoId))
                if (!destinoSnap.exists()) {
                    throw IllegalStateException("La sede destino elegida ya no existe. No se movió a nadie: elimina de nuevo y elige otra sede.")
                }
                if (destinoSnap.getBoolean("activa") == false) {
                    val nombreDestino = destinoSnap.getString("nombre")?.ifBlank { null } ?: "elegida"
                    throw IllegalStateException("La sede destino $nombreDestino ya no está operativa. No se movió a nadie: elimina de nuevo y elige otra sede.")
                }
                nombresDestino[destinoId] = destinoSnap.getString("nombre")?.trim()
                    ?.takeIf { it.isNotBlank() } ?: ""
            }

            // FASE ESCRITURAS: aplicar la decisión del dueño a cada ficha fresca.
            fichasFrescas.forEach { freshSnap ->
                val uRef = SucursalesPaths.usuarios(db, clienteId).document(freshSnap.id)
                val globalRef = SucursalesPaths.usuariosFarmacia(db).document(freshSnap.id)

                when (manejoPersonal) {
                    is ManejoPersonalEliminacion.EliminarTodos -> {
                        // Sello canónico de baja U1: cero eliminación física ni punteros rotos (R25)
                        tx.update(uRef, ContratosUsuarioPadre.mapaSelloBajaTenant())
                        tx.set(globalRef, ContratosUsuarioPadre.mapaSelloBajaGlobal(), SetOptions.merge())
                    }
                    is ManejoPersonalEliminacion.ReubicarTodos -> {
                        val nombreDestino = nombresDestino[manejoPersonal.nuevaSucursalId]
                            ?.takeIf { it.isNotBlank() } ?: manejoPersonal.nuevaSucursalNombre
                        tx.update(
                            uRef,
                            ContratosUsuarioPadre.mapaReubicacionSedeTenant(
                                manejoPersonal.nuevaSucursalId,
                                nombreDestino
                            )
                        )
                        tx.set(
                            globalRef,
                            ContratosUsuarioPadre.mapaReubicacionSedeGlobal(
                                manejoPersonal.nuevaSucursalId,
                                nombreDestino
                            ),
                            SetOptions.merge()
                        )
                    }
                    is ManejoPersonalEliminacion.ReubicarIndividual -> {
                        val destino = manejoPersonal.destinos[freshSnap.id] ?: Pair("principal", "Sede Principal")
                        val nombreDestino = nombresDestino[destino.first]
                            ?.takeIf { it.isNotBlank() } ?: destino.second
                        tx.update(
                            uRef,
                            ContratosUsuarioPadre.mapaReubicacionSedeTenant(
                                destino.first,
                                nombreDestino
                            )
                        )
                        tx.set(
                            globalRef,
                            ContratosUsuarioPadre.mapaReubicacionSedeGlobal(
                                destino.first,
                                nombreDestino
                            ),
                            SetOptions.merge()
                        )
                    }
                }
            }

            // 2. Eliminar documento de sucursal
            tx.delete(docRef)

            // 3. Reconstruir el espejo con la misma regla canónica que al
            // guardar: los documentos frescos mandan y se conserva lo que
            // otra terminal creó entremedio (en el array pero fuera del
            // listado previo), menos la sede eliminada.
            if (farmaciaSnap.exists()) {
                @Suppress("UNCHECKED_CAST")
                val rawSucursales = farmaciaSnap.get("sucursales") as? List<Map<String, Any?>> ?: emptyList()
                val espejoReconstruido =
                    sedesFrescas.map { ContratosSucursalPadre.mapaResumenDesdeSnap(it) } +
                    rawSucursales.filter {
                        val id = it["id"] as? String ?: ""
                        id != sucursalId && id !in idsFrescas
                    }
                tx.update(farmaciaRef, mapOf(
                    "sucursales" to espejoReconstruido,
                    "updatedAt" to FieldValue.serverTimestamp()
                ))
            }

            // 4. Registrar Evento de Auditoría Atómica por Eliminación (R25)
            val userEmail = auth.currentUser?.email ?: "dueño@farmacia.com"
            val userUid = auth.currentUser?.uid ?: ""
            val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
            val auditLocalRef = SucursalesPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

            // La auditoría cuenta a los que REALMENTE se modificaron adentro
            // (fichas frescas), no a los de la lectura previa: si alguien se
            // movió o fue dado de baja entremedio, el registro dice la verdad.
            val modoDesc = when (manejoPersonal) {
                is ManejoPersonalEliminacion.EliminarTodos -> "Cuentas de ${fichasFrescas.size} colaboradores dadas de baja canónicamente (U1)."
                is ManejoPersonalEliminacion.ReubicarTodos -> "${fichasFrescas.size} colaboradores reubicados a ${manejoPersonal.nuevaSucursalNombre}."
                is ManejoPersonalEliminacion.ReubicarIndividual -> "${fichasFrescas.size} colaboradores reubicados individualmente."
            }

            val auditData = ContratosSucursalPadre.mapaAuditoriaSucursal(
                actorUid = userUid,
                actorEmail = userEmail,
                tenantId = clienteId,
                sucursalId = sucursalId,
                accion = "ELIMINACION_SUCURSAL",
                motivo = "Baja de sede: $nombreEliminado ($direccionEliminada). $modoDesc",
                colaboradoresAfectados = fichasFrescas.size,
                antes = mapOf(
                    "nombre" to nombreEliminado,
                    "direccion" to direccionEliminada
                )
            )
            tx.set(auditGlobalRef, auditData)
            tx.set(auditLocalRef, auditData)
        }.await()
    }
}
