package com.app.administradorfarmadon.configuracion.sucursales.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigMapper
import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.configuracion.sucursales.logica.PermisoSucursales
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoMapper
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.GeoPoint
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class SucursalesRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "SucursalesRepository"
    }

    private val eliminacionHandler = SucursalEliminacionHandler(db, auth)

    suspend fun resolverClienteId(): String {
        val uid = auth.currentUser?.uid ?: return ""
        val userDoc = SucursalesPaths.usuariosFarmacia(db).document(uid).get().await()
        return userDoc.getString("clienteId")
            ?: (userDoc.get("clienteIds") as? List<*>)?.firstOrNull()?.toString()
            ?: ""
    }

    /**
     * Plan vigente de la farmacia. Combina farmacia doc (planId, planNombre)
     * con sesión de suscripción (maxSucursalesAlContratar). La suscripción
     * es la única fuente de maxSuclusales (B4 — contrato congelado). No se
     * consulta el catálogo de planes en vivo.
     */
    fun observarInfoPlan(clienteId: String): Flow<InfoPlanCliente> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(InfoPlanCliente())
            awaitClose {}
            return@callbackFlow
        }

        var planId = ""
        var planNombre = "Plan Estándar"
        var maxSucursalesSub: Int? = null
        var subDocumentoExiste = false

        fun emitir() {
            val maxFinal = maxSucursalesSub ?: 1
            // Si hay suscripción pero sin límite escrito, se reporta como no configurado
            // (sin suscripción alguna se mantiene el 1 cerrado: fail-closed honesto).
            val limiteNoConfigurado = subDocumentoExiste && maxSucursalesSub == null
            trySend(InfoPlanCliente(planId = planId, planNombre = planNombre, maxSucursales = maxFinal, limiteNoConfigurado = limiteNoConfigurado))
        }

        val farmaciaListener = SucursalesPaths.farmacia(db, clienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando plan de la farmacia: ${error.message}", error)
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    planId = snapshot.getString("planId") ?: ""
                    planNombre = snapshot.getString("planNombre") ?: "Plan Estándar"
                }
                emitir()
            }

        val subListener = SucursalesPaths.farmacia(db, clienteId).collection("suscripciones")
            .addSnapshotListener { subSnapshot, subError ->
                if (subError != null) {
                    Log.e(TAG, "Error escuchando suscripción: ${subError.message}", subError)
                    return@addSnapshotListener
                }
                // REGLA ÚNICA (PermisoSede): la vigente, no "la primera que aparece".
                val subDoc = PermisoSede.elegirVigente(subSnapshot?.documents.orEmpty())
                subDocumentoExiste = subDoc != null
                maxSucursalesSub = PermisoSede.topeEscrito(subDoc?.data)?.toInt()
                emitir()
            }

        awaitClose {
            farmaciaListener.remove()
            subListener.remove()
        }
    }

    fun observarSucursales(clienteId: String): Flow<List<Sucursal>> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val listener = SucursalesPaths.sucursales(db, clienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.e(TAG, "Error escuchando sucursales: ${error.message}", error)
                    cerrarPorErrorEscucha(error)
                    return@addSnapshotListener
                }

                val sucursales = snapshot?.documents?.mapNotNull { doc ->
                    try {
                        val geo = doc.getGeoPoint("ubicacionGeo")
                        Sucursal(
                            id = doc.id,
                            nombre = doc.getString("nombre") ?: "",
                            direccion = doc.getString("direccion") ?: "",
                            telefono = doc.getString("telefono") ?: "",
                            latitud = geo?.latitude ?: doc.getDouble("latitud"),
                            longitud = geo?.longitude ?: doc.getDouble("longitud"),
                            esPrincipal = doc.getBoolean("esPrincipal") ?: false,
                            activa = doc.getBoolean("activa") ?: true,
                            responsable = doc.getString("responsable") ?: "",
                            codigoInterno = doc.getString("codigoInterno") ?: "",
                            fechaCreacion = doc.get("fechaCreacion"),
                            serieBoleta = doc.getString("serieBoleta") ?: "",
                            serieFactura = doc.getString("serieFactura") ?: "",
                            serieNotaCreditoBoleta = doc.getString("serieNotaCreditoBoleta") ?: "",
                            serieNotaCreditoFactura = doc.getString("serieNotaCreditoFactura") ?: ""
                        )
                    } catch (e: Exception) {
                        // R3: cero fallas silenciosas. No descartamos la sede ni la ocultamos;
                        // la mostramos con datos de respaldo para que el dueño vea que existe
                        // y reportamos el error real en el log.
                        Log.e(TAG, "Sede ${doc.id} tiene datos corruptos: ${e.message}", e)
                        Sucursal(
                            id = doc.id,
                            nombre = "Sede con datos corruptos",
                            direccion = "Requiere revisión en BrixoPanel"
                        )
                    }
                } ?: emptyList()

                trySend(sucursales)
            }

        awaitClose { listener.remove() }
    }

    /**
     * Puerta canónica del módulo (R5.1): solo el dueño parado en la Sede
     * Principal puede guardar, suspender o borrar sucursales.
     *
     * Usa la regla única [PermisoSucursales] con el mismo orden permiso→sede
     * que Configuración: el permiso especial se revisa antes que la sede, para
     * que ningún atajo de navegación deje pasar a un colaborador.
     */
    private fun validarPermisoPrincipal(accion: String) {
        val tienePermiso = com.app.administradorfarmadon.compartido.logica.PermisosSesion.gestionarSedes
        val sucursalActiva = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId }
        val esSedePrincipal = sucursalActiva.equals("principal", ignoreCase = true)
        val motivo = PermisoSucursales.mensajeDenegacion(accion, tienePermiso, esSedePrincipal)
        if (motivo != null) throw IllegalStateException(motivo)
    }

    /**
     * Resumen espejo de una sede desde su documento fresco de la subcolección.
     *
     * Lee los valores reales (nombre, estado, código, principalidad) y arma el
     * mapa con el contrato Padre. Base del espejo que se guarda en la farmacia.
     */
    private fun resumenDesdeSnap(snap: DocumentSnapshot): Map<String, Any> =
        ContratosSucursalPadre.mapaResumenDesdeSnap(snap)

    suspend fun guardarSucursal(clienteId: String, sucursal: Sucursal, pagosSucursalNueva: Set<String>? = null) {
        if (clienteId.isBlank()) throw IllegalArgumentException("ID de farmacia inválido.")
        validarPermisoPrincipal("registrar o editar sucursales")

        // CONTRATO CONGELADO (B4): el tope de sedes vive en la suscripción, no en
        // el doc de farmacia. Se lee antes de la tx para feedback rápido, pero la
        // verdad se re-lee DENTRO de la tx (raíz: evita que el plan cambie entre
        // lectura y tx). La elección de la suscripción vigente es la REGLA ÚNICA
        // (PermisoSede), no "la primera que aparece".
        var maxPermitidoGlobal = 1
        val subSnap = SucursalesPaths.farmacia(db, clienteId).collection("suscripciones").get().await()
        val subDoc = PermisoSede.elegirVigente(subSnap.documents)
        val maxFromSub = PermisoSede.topeContratado(subDoc?.data).toInt().takeIf { it > 0 }
        if (maxFromSub != null) maxPermitidoGlobal = maxFromSub
        val subDocRef = subDoc?.reference

        // Sedes reales para validar y reconstruir dentro de la tx: se listan aquí
        // y cada documento se re-lee DENTRO de la tx (verdad fresca del servidor).
        // Sirven para duplicados, cupo, códigos, series y resumen espejo.
        val sedesPrevias = SucursalesPaths.sucursales(db, clienteId).get().await().documents

        db.runTransaction { tx ->
            val farmaciaRef = SucursalesPaths.farmacia(db, clienteId)
            val farmaciaSnap = tx.get(farmaciaRef)
            if (!farmaciaSnap.exists()) {
                throw IllegalStateException("No se encontró el registro de la farmacia.")
            }

            @Suppress("UNCHECKED_CAST")
            val rawSucursales = farmaciaSnap.get("sucursales") as? List<Map<String, Any?>> ?: emptyList()

            // VERDAD FRESCA: los documentos reales mandan sobre el array viejo.
            // Se re-leen dentro de la tx (se ignora lo borrado entremedio) y se
            // les suma lo que otra terminal creó entremedio (está en el array
            // fresco pero aún no en el listado previo): así ninguna validación
            // ni el espejo pierden sedes por una carrera entre terminales.
            val sedesFrescas = sedesPrevias.map { tx.get(it.reference) }.filter { it.exists() }
            val idsFrescas = sedesFrescas.map { it.id }.toSet()
            val base: List<Map<String, Any?>> =
                sedesFrescas.map { resumenDesdeSnap(it) } +
                rawSucursales.filter { (it["id"] as? String ?: "") !in idsFrescas }

            val nombreTrim = sucursal.nombre.trim()
            val direccionTrim = sucursal.direccion.trim()

            // Blindaje 1: Cero nombres de sede duplicados en la misma farmacia
            val nombreDuplicado = base.any {
                it["id"] != sucursal.id && (it["nombre"] as? String)?.trim().equals(nombreTrim, ignoreCase = true)
            }
            if (nombreDuplicado) {
                throw IllegalStateException("NOMBRE_DUPLICADO: Ya existe una sede registrada con este nombre.")
            }

            // Blindaje 2: Cero direcciones físicas idénticas en la misma farmacia
            val direccionDuplicada = base.any {
                it["id"] != sucursal.id && (it["direccion"] as? String)?.trim().equals(direccionTrim, ignoreCase = true)
            }
            if (direccionDuplicada) {
                throw IllegalStateException("DIRECCION_DUPLICADA: Ya existe una sede registrada en esta misma dirección.")
            }

                if (sucursal.id.isBlank()) {
                    // ── MODO CREACIÓN: Validar cupos en servidor ──
                    // RAÍZ: re-leer max dentro de la tx (evita carrera si BRIXO cambió plan entre get() y tx)
                    var maxTx = maxPermitidoGlobal
                    if (subDocRef != null) {
                        try {
                            // REGLA ÚNICA (PermisoSede): el tope sale de la misma
                            // puerta que el resto de la app, re-leído dentro de la
                            // transacción contra el documento ya elegido como vigente.
                            val freshSnap = tx.get(subDocRef)
                            val freshMax = PermisoSede.topeContratado(freshSnap.data).toInt()
                                .takeIf { it > 0 }
                            if (freshMax != null) maxTx = freshMax
                        } catch (_: Exception) { /* conserva maxPermitidoGlobal si falla lectura tx */ }
                    }
                    // Mantenimiento no es eliminación: TODAS las sedes existentes
                    // ocupan cupo, estén operando o en mantenimiento. Solo
                    // eliminar una sede libera su lugar en el plan.
                    val ocupadasEnDoc = base.size
                    if (ocupadasEnDoc >= maxTx) {
                        throw IllegalStateException("LIMITE_ALCANZADO: Tu plan contratado permite hasta $maxTx sedes.")
                    }

                // Generar referencia y código interno secuencial (regla única
                // compartida con el cliente: max sufijo real + 1, nunca SEDE-01).
                val col = SucursalesPaths.sucursales(db, clienteId)
                val docRef = col.document()
                val sucursalId = docRef.id
                val codigoSecuencial = sucursal.codigoInterno.trim().ifBlank {
                    siguienteCodigoSede(base.map { it["codigoInterno"] as? String })
                }

                // Validar que el emisor fiscal esté completo y verificado (FASE F2)
                val emisorRef = FarmadonPaths.facturacionEmisor(db, clienteId)
                val emisorSnap = tx.get(emisorRef)
                val emisorRuc = emisorSnap.getString("ruc")?.trim().orEmpty()
                val emisorVerificado = emisorSnap.getBoolean("verificadoOk") == true
                val emisorToken = emisorSnap.getString("personaToken")?.trim().orEmpty()
                val emisorPersonaId = emisorSnap.getString("personaId")?.trim().orEmpty()
                val emisorRazon = emisorSnap.getString("razonSocial")?.trim().orEmpty()
                val emisorDireccion = emisorSnap.getString("direccionFiscal")?.trim().orEmpty()

                val emisorCompleto = emisorVerificado &&
                    emisorRuc.length == 11 && emisorRuc.all { it.isDigit() } &&
                    emisorToken.isNotBlank() && emisorPersonaId.isNotBlank() &&
                    emisorRazon.isNotBlank() && emisorDireccion.isNotBlank()

                if (!emisorCompleto) {
                    throw IllegalStateException("EMISOR_INCOMPLETO: Debes configurar y verificar la Facturación Electrónica en la Sede Principal antes de crear nuevas sedes.")
                }

                val seriesRef = FarmadonPaths.facturacionSeries(db, clienteId)
                val seriesSnap = tx.get(seriesRef)
                val proximoIndice = (seriesSnap.getLong("proximoIndice") ?: 1L).coerceAtLeast(1L)

                // La sede nueva hereda las reglas POS de la Sede Principal dentro
                // de la MISMA transacción. Si la principal aún no tiene reglas
                // vigentes, nace con los valores por defecto (0 = sin límite).
                val principalPosConfigSnap = tx.get(
                    FarmadonPaths.sucursal(db, clienteId, "principal")
                        .collection("catalogos").document("posConfig")
                )
                val configHeredada: PosConfig
                val origenConfig: String
                if (principalPosConfigSnap.exists()) {
                    val base = PosConfigMapper.mapearDocumentoAPosConfig(
                        principalPosConfigSnap.data,
                        clienteId,
                        "principal",
                        existe = true
                    )
                    if (base.estaVigente) {
                        configHeredada = base.copy(
                            farmaciaId = clienteId,
                            sucursalId = sucursalId,
                            existeEnServidor = true,
                            esBorrador = false
                        )
                        origenConfig = "Copia de Sede Principal"
                    } else {
                        configHeredada = PosConfig(
                            farmaciaId = clienteId,
                            sucursalId = sucursalId,
                            existeEnServidor = true,
                            esBorrador = false
                        )
                        origenConfig = "Valores por defecto"
                    }
                } else {
                    configHeredada = PosConfig(
                        farmaciaId = clienteId,
                        sucursalId = sucursalId,
                        existeEnServidor = true,
                        esBorrador = false
                    )
                    origenConfig = "Valores por defecto"
                }

                // RESERVA 001 + CERO SERIES REPETIDAS: sobre las sedes frescas
                // ya leídas arriba se averigua qué índices están ocupados.
                val indicesUsados = sedesFrescas.mapNotNull { snap ->
                    indiceDesdeSerieBoleta(snap.getString("serieBoleta").orEmpty())
                }.toMutableSet()

                // Si la Principal aún no tiene serie y el 001 está libre, se le
                // reserva aquí mismo dentro de la misma transacción (todo o nada).
                sedesFrescas.firstOrNull { snap ->
                    snap.getBoolean("esPrincipal") == true &&
                        snap.getString("serieBoleta").isNullOrBlank()
                }?.let { principalSinSerie ->
                    if (!indicesUsados.contains(INDICE_SERIE_SEDE_PRINCIPAL)) {
                        tx.update(
                            principalSinSerie.reference,
                            ContratosSucursalPadre.mapaSeriesFiscales(
                                derivarSeriesPorIndice(INDICE_SERIE_SEDE_PRINCIPAL)
                            ) + mapOf("updatedAt" to FieldValue.serverTimestamp())
                        )
                        indicesUsados.add(INDICE_SERIE_SEDE_PRINCIPAL)
                    }
                }

                // La sede nueva nace siempre desde la 002 en adelante y salta
                // cualquier índice que otra sede ya tenga ocupado.
                val indiceSedeNueva = siguienteIndiceLibre(
                    maxOf(proximoIndice, INDICE_MINIMO_SERIE_SEDE_NUEVA),
                    indicesUsados
                )
                val seriesNuevas = derivarSeriesPorIndice(indiceSedeNueva)
                // El contador nunca retrocede: si estaba atrasado, se repara.
                val proximoContador = maxOf(proximoIndice, indiceSedeNueva + 1L)

                val data = ContratosSucursalPadre.mapaDocumentoSucursal(
                    sucursalId = sucursalId,
                    clienteId = clienteId,
                    nombre = sucursal.nombre,
                    direccion = sucursal.direccion,
                    telefono = sucursal.telefono,
                    esPrincipal = false,
                    activa = sucursal.activa,
                    responsable = sucursal.responsable,
                    codigoInterno = codigoSecuencial,
                    seriesFiscales = seriesNuevas,
                    latitud = sucursal.latitud,
                    longitud = sucursal.longitud,
                    esCreacion = true
                )

                // 1. Escribir documento en subcolección
                tx.set(docRef, data)

                // 1b. CONTRATO DE MÉTODOS DE PAGO DE LA SEDE NUEVA (B4 — queda fijo al nacer):
                //     se crean SOLO las instancias de los tipos elegidos al crear la sede,
                //     con el constructor canónico del módulo de pagos (misma forma y
                //     sellos que una cuenta configurada). La sede principal puede luego
                //     completar datos y activar/desactivar; las demás sedes ya creadas
                //     conservan su contrato sin pisarse entre sí.
                if (pagosSucursalNueva != null) {
                    val instancias = pagosSucursalNueva.sorted().associate { tipoId ->
                        UUID.randomUUID().toString() to MetodosPagoMapper.mapaNuevaInstancia(
                            farmaciaId = clienteId,
                            sucursalId = sucursalId,
                            tipoId = tipoId,
                            datos = emptyMap(),
                            actorUid = auth.currentUser?.uid ?: ""
                        )
                    }
                    if (instancias.isNotEmpty()) {
                        tx.set(
                            FarmadonPaths.sucursal(db, clienteId, sucursalId)
                                .collection("catalogos").document("metodosPago"),
                            mapOf("instancias" to instancias),
                            SetOptions.merge()
                        )
                    }
                }

                // 1c. Avanzar atómicamente el contador de series fiscales de la farmacia
                tx.set(seriesRef, mapOf("proximoIndice" to proximoContador), SetOptions.merge())

                // 1d. La sede nace con las reglas POS de la Sede Principal (o con
                //     los valores por defecto si la principal aún no las guardó).
                //     La escritura viaja en esta misma transacción: si la sede no
                //     se crea, sus reglas tampoco existen.
                val actorUid = auth.currentUser?.uid ?: ""
                tx.set(
                    FarmadonPaths.sucursal(db, clienteId, sucursalId)
                        .collection("catalogos").document("posConfig"),
                    PosConfigMapper.crearMapaParaGuardar(
                        config = configHeredada,
                        farmaciaId = clienteId,
                        sucursalId = sucursalId,
                        usuarioId = actorUid,
                        usuarioNombre = origenConfig,
                        rolUsuario = "Sistema",
                        ahoraMs = HoraServidor.ahoraMs()
                    )
                )

                // 2. Array resumen = ESPEJO reconstruido desde los documentos reales
                //    (misma base de la validación + la sede nueva). La Principal jamás
                //    se pierde porque también es un documento de la subcolección.
                val nuevaLista = base + ContratosSucursalPadre.mapaResumenParaFarmacia(
                    sucursalId = sucursalId,
                    nombre = sucursal.nombre,
                    direccion = sucursal.direccion,
                    activa = sucursal.activa,
                    codigoInterno = codigoSecuencial,
                    esPrincipal = false
                )
                // El espejo tampoco puede superar el cupo: se cuentan todas las
                // sedes existentes, incluidas las que están en mantenimiento.
                if (nuevaLista.size > maxTx) {
                    throw IllegalStateException("INCONSISTENCIA_CUPO: Se superaría el cupo de $maxTx sedes del plan.")
                }
                tx.update(farmaciaRef, mapOf(
                    "sucursales" to nuevaLista,
                    "updatedAt" to FieldValue.serverTimestamp()
                ))

                // 3. Registrar Evento de Auditoría Atómica (Ecosistema Compartido + Cliente)
                val userEmail = auth.currentUser?.email ?: "dueño@farmacia.com"
                val userUid = auth.currentUser?.uid ?: ""
                val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
                val auditLocalRef = SucursalesPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

                val auditData = ContratosSucursalPadre.mapaAuditoriaSucursal(
                    actorUid = userUid,
                    actorEmail = userEmail,
                    tenantId = clienteId,
                    sucursalId = sucursalId,
                    accion = "CREACION_SUCURSAL",
                    motivo = "Registro de nueva sede operativa: ${sucursal.nombre.trim()} ($codigoSecuencial)",
                    despues = mapOf(
                        "nombre" to sucursal.nombre.trim(),
                        "direccion" to sucursal.direccion.trim(),
                        "telefono" to sucursal.telefono.trim(),
                        "responsable" to sucursal.responsable.trim(),
                        "codigoInterno" to codigoSecuencial
                    )
                )
                tx.set(auditGlobalRef, auditData)
                tx.set(auditLocalRef, auditData)
            } else {
                // ── MODO EDICIÓN: Actualizar sede existente ──
                val docRef = SucursalesPaths.sucursales(db, clienteId).document(sucursal.id)
                val existingSnap = tx.get(docRef)
                val esPrincipalReal = existingSnap.getBoolean("esPrincipal") ?: sucursal.esPrincipal

                val nombreAnterior = existingSnap.getString("nombre") ?: ""
                val direccionAnterior = existingSnap.getString("direccion") ?: ""
                val telefonoAnterior = existingSnap.getString("telefono") ?: ""
                val responsableAnterior = existingSnap.getString("responsable") ?: ""
                val activaAnterior = existingSnap.getBoolean("activa") ?: true

                // Reactivar mantenimiento no cambia el cupo: la sede nunca dejó
                // de existir ni de ocupar su lugar. Solo eliminarla lo libera.

                val data = ContratosSucursalPadre.mapaDocumentoSucursal(
                    sucursalId = sucursal.id,
                    clienteId = clienteId,
                    nombre = sucursal.nombre,
                    direccion = sucursal.direccion,
                    telefono = sucursal.telefono,
                    esPrincipal = esPrincipalReal,
                    activa = sucursal.activa,
                    responsable = sucursal.responsable,
                    codigoInterno = sucursal.codigoInterno,
                    latitud = sucursal.latitud,
                    longitud = sucursal.longitud,
                    esCreacion = false
                )

                tx.update(docRef, data)

                // Espejo reconstruido: la sede editada con sus valores nuevos
                // (incluido activa, que no altera el cupo: mantenimiento sigue
                // existiendo), el resto desde sus documentos frescos.
                val listaActualizada = base.map { item ->
                    if (item["id"] == sucursal.id) {
                        ContratosSucursalPadre.mapaResumenParaFarmacia(
                            sucursalId = sucursal.id,
                            nombre = sucursal.nombre,
                            direccion = sucursal.direccion,
                            activa = sucursal.activa,
                            codigoInterno = sucursal.codigoInterno,
                            esPrincipal = esPrincipalReal
                        )
                    } else {
                        item
                    }
                }
                tx.update(farmaciaRef, mapOf(
                    "sucursales" to listaActualizada,
                    "updatedAt" to FieldValue.serverTimestamp()
                ))

                // Registrar Evento de Auditoría Atómica por Edición
                val userEmail = auth.currentUser?.email ?: "dueño@farmacia.com"
                val userUid = auth.currentUser?.uid ?: ""
                val auditGlobalRef = EcosistemaPaths.auditoriaClientes(db).document()
                val auditLocalRef = SucursalesPaths.auditoriaLocal(db, clienteId).document(auditGlobalRef.id)

                val auditData = ContratosSucursalPadre.mapaAuditoriaSucursal(
                    actorUid = userUid,
                    actorEmail = userEmail,
                    tenantId = clienteId,
                    sucursalId = sucursal.id,
                    accion = "EDICION_SUCURSAL",
                    motivo = "Edición de sede: ${sucursal.nombre.trim()} (${sucursal.codigoInterno.trim()})",
                    antes = mapOf(
                        "nombre" to nombreAnterior,
                        "direccion" to direccionAnterior,
                        "telefono" to telefonoAnterior,
                        "responsable" to responsableAnterior,
                        "activa" to activaAnterior
                    ),
                    despues = mapOf(
                        "nombre" to sucursal.nombre.trim(),
                        "direccion" to sucursal.direccion.trim(),
                        "telefono" to sucursal.telefono.trim(),
                        "responsable" to sucursal.responsable.trim(),
                        "activa" to sucursal.activa
                    )
                )
                tx.set(auditGlobalRef, auditData)
                tx.set(auditLocalRef, auditData)
            }
        }.await()
    }

    /**
     * Backfill determinista de series fiscales para sucursales preexistentes que no cuenten con ellas.
     * La Principal recibe el 001 si está libre; las demás, la siguiente libre desde la 002,
     * saltando índices que otra sede ya tenga ocupados (aunque el contador esté atrasado).
     * Orden determinista: la principal primero, luego por fecha de creación o ID.
     * Todo dentro de una sola transacción atómica, garantizando que ninguna sede comparta serie.
     */
    suspend fun asegurarSeriesFaltantes(clienteId: String) {
        if (clienteId.isBlank()) return
        val sucursalesSnap = SucursalesPaths.sucursales(db, clienteId).get().await()
        if (sucursalesSnap.isEmpty) return

        val seriesRef = FarmadonPaths.facturacionSeries(db, clienteId)

        db.runTransaction { tx ->
            // 1. Todas las lecturas antes de escrituras
            val seriesSnap = tx.get(seriesRef)
            val proximoIndice = (seriesSnap.getLong("proximoIndice") ?: 1L).coerceAtLeast(1L)

            val docsFrescos = sucursalesSnap.documents.map { doc ->
                doc.id to tx.get(doc.reference)
            }

            val faltantes = docsFrescos.filter { (_, snap) ->
                snap.getString("serieBoleta").isNullOrBlank()
            }

            if (faltantes.isEmpty()) {
                return@runTransaction
            }

            // Índices que alguna sede ya tiene en su serie: jamás se reasignan.
            val indicesUsados = docsFrescos.mapNotNull { (_, snap) ->
                indiceDesdeSerieBoleta(snap.getString("serieBoleta").orEmpty())
            }.toMutableSet()

            val ordenadas = faltantes.sortedWith(
                compareByDescending<Pair<String, DocumentSnapshot>> { it.second.getBoolean("esPrincipal") ?: false }
                    .thenBy { (it.second.get("fechaCreacion") as? Timestamp)?.toDate()?.time ?: 0L }
                    .thenBy { it.first }
            )

            // 2. Todas las escrituras
            var maxAsignado = 0L
            for ((_, snap) in ordenadas) {
                val esPrincipal = snap.getBoolean("esPrincipal") == true
                val indice = if (esPrincipal && !indicesUsados.contains(INDICE_SERIE_SEDE_PRINCIPAL)) {
                    INDICE_SERIE_SEDE_PRINCIPAL
                } else {
                    siguienteIndiceLibre(
                        maxOf(proximoIndice, INDICE_MINIMO_SERIE_SEDE_NUEVA),
                        indicesUsados
                    )
                }
                indicesUsados.add(indice)
                if (indice > maxAsignado) maxAsignado = indice
                val series = derivarSeriesPorIndice(indice)
                tx.update(
                    snap.reference,
                    ContratosSucursalPadre.mapaSeriesFiscales(series) +
                        mapOf("updatedAt" to FieldValue.serverTimestamp())
                )
            }

            tx.set(seriesRef, mapOf("proximoIndice" to maxOf(proximoIndice, maxAsignado + 1L)), SetOptions.merge())
        }.await()
    }

    suspend fun eliminarSucursal(
        clienteId: String,
        sucursalId: String,
        manejoPersonal: ManejoPersonalEliminacion = ManejoPersonalEliminacion.ReubicarTodos("todas", "Todas las Sedes (Itinerante)")
    ) {
        validarPermisoPrincipal("activar, desactivar o eliminar sucursales")
        eliminacionHandler.ejecutarEliminacion(clienteId, sucursalId, manejoPersonal)
    }

    /**
     * Consulta el personal ACTIVO asignado a una sucursal específica.
     *
     * Excluye a quien ya tiene `dadoDeBaja == true` (fichas viejas sin
     * acceso): el dueño solo ve y decide sobre gente que trabaja hoy ahí.
     * Encapsula la consulta de Firestore fuera del ViewModel (R6).
     */
    suspend fun obtenerColaboradoresDeSucursal(
        clienteId: String,
        sucursalId: String
    ): List<com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem> {
        if (clienteId.isBlank() || sucursalId.isBlank()) return emptyList()
        val usersSnap = SucursalesPaths.usuarios(db, clienteId)
            .whereEqualTo("sucursalId", sucursalId)
            .get()
            .await()

        return usersSnap.documents
            .filter {
                it.getBoolean("dadoDeBaja") != true &&
                    it.getBoolean("esDueno") != true &&
                    !PuertaDueno.esDueno(
                        rolNombre = it.getString("rolNombre") ?: it.getString("rol") ?: ""
                    )
            }
            .map { doc ->
            com.app.administradorfarmadon.configuracion.sucursales.logica.ColaboradorItem(
                id = doc.id,
                nombre = doc.getString("nombre") ?: doc.getString("usuario") ?: "Colaborador",
                rol = doc.getString("rolNombre") ?: doc.getString("rol") ?: "Personal"
            )
        }
    }
}
