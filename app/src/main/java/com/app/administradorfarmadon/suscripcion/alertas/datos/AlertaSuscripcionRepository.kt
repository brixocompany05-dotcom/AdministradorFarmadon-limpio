package com.app.administradorfarmadon.suscripcion.alertas.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.suscripcion.alertas.logica.SelectorAlertas
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * CARTERO DE ALERTAS (R5): su única responsabilidad es traer la información de Firebase
 * (suscripción, pagos observados y aprobados, avisos ya leídos) y guardar los acuses.
 * NO decide qué alerta mostrar ni escribe sus textos: eso lo hace el supervisor puro
 * [SelectorAlertas], en la capa de lógica. Aquí solo se extraen los datos y se delega.
 */
class AlertaSuscripcionRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "AlertaSuscripcionRepo"
        internal const val MAX_HISTORIAL_LEIDAS = 150
        private const val DEBOUNCE_MS = 300L
    }

    // Supresión inmediata en memoria por usuario para evitar parpadeos en la sesión activa
    private val leidasEnMemoria = ConcurrentHashMap<String, MutableSet<String>>()
    // Acuses pendientes de persistencia para reintentar automáticamente tras reconexión o fallo
    private val acusesPendientes = ConcurrentHashMap<String, MutableSet<String>>()

    /**
     * Texto de lo que no se pudo verificar. null = todas las escuchas respondieron.
     *
     * Es la verdad persistente de la verificación: un aviso descartable puede desaparecer,
     * pero mientras esto tenga texto el problema sigue existiendo y debe verse. Además dice
     * exactamente qué falló, en vez de culpar siempre a la suscripción.
     */
    private val _fallaVerificacion = MutableStateFlow<String?>(null)
    val fallaVerificacion: StateFlow<String?> = _fallaVerificacion.asStateFlow()

    /** Limpia la memoria de sesión al cerrar cuenta: nada de la persona anterior sobrevive. */
    fun limpiarMemoriaSesion() {
        _fallaVerificacion.value = null
        leidasEnMemoria.clear()
        acusesPendientes.clear()
    }

    fun marcarLeidaEnMemoria(usuarioUid: String, alertaId: String) {
        if (usuarioUid.isNotBlank() && alertaId.isNotBlank()) {
            leidasEnMemoria.getOrPut(usuarioUid) { ConcurrentHashMap.newKeySet() }.add(alertaId)
            acusesPendientes.getOrPut(usuarioUid) { ConcurrentHashMap.newKeySet() }.add(alertaId)
            // Respaldo en el teléfono: el visto sobrevive sin red y al cerrar la app.
            AcusesLeidasPrefs.agregarLeida(usuarioUid, alertaId)
            persistirPendientes(usuarioUid)
        }
    }

    /**
     * Guarda en el teléfono los acuses aún no confirmados por el servidor.
     *
     * Al reabrir, se recargan y se reintentan solos: ningún visto se pierde
     * porque la app se cerró antes de que hubiera red.
     *
     * @param usuarioUid dueño de los acuses.
     */
    private fun persistirPendientes(usuarioUid: String) {
        AcusesLeidasPrefs.guardarPendientes(usuarioUid, acusesPendientes[usuarioUid] ?: emptySet())
    }

    fun estaLeidaEnMemoria(usuarioUid: String, alertaId: String): Boolean {
        return leidasEnMemoria[usuarioUid]?.contains(alertaId) == true
    }

    fun reintentarAcusesPendientes(clienteId: String, usuarioUid: String) {
        if (clienteId.isBlank() || usuarioUid.isBlank()) return
        if (clienteId != SessionManager.clienteIdGarantizado) return

        val pendientes = acusesPendientes[usuarioUid]?.toList() ?: emptyList()
        if (pendientes.isEmpty()) return

        val ref = FarmadonPaths.farmacia(db, clienteId)
            .collection("notificaciones_leidas").document(usuarioUid)

        db.runTransaction { transaction ->
            val snap = transaction.get(ref)
            @Suppress("UNCHECKED_CAST")
            val actuales = (snap.get("leidas") as? List<String>) ?: emptyList()
            val nuevos = pendientes.filter { it !in actuales }
            if (nuevos.isNotEmpty()) {
                val nuevaLista = (actuales + nuevos).takeLast(MAX_HISTORIAL_LEIDAS)
                transaction.set(
                    ref,
                    mapOf(
                        "usuarioUid" to usuarioUid,
                        "leidas" to nuevaLista,
                        "ultimaLectura" to FieldValue.serverTimestamp()
                    ),
                    SetOptions.merge()
                )
            }
            null
        }.addOnSuccessListener {
            acusesPendientes[usuarioUid]?.removeAll(pendientes.toSet())
            persistirPendientes(usuarioUid)
        }.addOnFailureListener { e ->
            Log.w(TAG, "Reintento de acuses en transacción falló: ${e.message}")
        }
    }

    fun marcarAlertaLeidaSilenciosa(
        clienteId: String,
        usuarioUid: String,
        alertaId: String
    ) {
        if (clienteId.isBlank() || usuarioUid.isBlank() || alertaId.isBlank()) return
        if (alertaId == "ERROR_VERIFICACION") return
        if (clienteId != SessionManager.clienteIdGarantizado) return

        marcarLeidaEnMemoria(usuarioUid, alertaId)
        reintentarAcusesPendientes(clienteId, usuarioUid)
    }

    /**
     * Escucha en vivo la alerta pendiente (suscripción + pagos + acuses).
     *
     * La suscripción se elige con la regla única [PermisoSede.elegirVigente],
     * igual que el menú y la vigencia: con varios documentos, la alerta habla
     * del contrato vigente, nunca de uno viejo por orden de llegada.
     *
     * @param clienteId Farmacia aislada (R1).
     * @param usuarioUid Persona que verá la alerta.
     * @param esAdminODueno Si decide alertas de cobro.
     * @return Flujo con la alerta pendiente o null si no hay.
     */
    fun escucharAlertaPendiente(
        clienteId: String,
        usuarioUid: String,
        esAdminODueno: Boolean
    ): Flow<AlertaSuscripcionItem?> = callbackFlow {
        if (clienteId.isBlank() || usuarioUid.isBlank()) {
            trySend(null)
            close()
            return@callbackFlow
        }

        // R1: Aislamiento por farmacia
        if (clienteId != SessionManager.clienteIdGarantizado) {
            trySend(null)
            close()
            return@callbackFlow
        }

        // Vistos guardados en el teléfono: se recargan al abrir para que un aviso
        // descartado sin red no vuelva a aparecer. Los pendientes se reintentan
        // solos por el camino que ya existe al reconectar.
        leidasEnMemoria.getOrPut(usuarioUid) { ConcurrentHashMap.newKeySet() }
            .addAll(AcusesLeidasPrefs.leidasDe(usuarioUid))
        acusesPendientes.getOrPut(usuarioUid) { ConcurrentHashMap.newKeySet() }
            .addAll(AcusesLeidasPrefs.pendientesDe(usuarioUid))

        var leidasIds = emptySet<String>()
        var ultimoSnapshotSuscripcion: com.google.firebase.firestore.DocumentSnapshot? = null
        var ultimoSnapshotPagoObservado: com.google.firebase.firestore.DocumentSnapshot? = null
        var ultimoSnapshotPagoAprobado: com.google.firebase.firestore.DocumentSnapshot? = null
        val listenersConFallo = mutableSetOf<String>()
        var debounceJob: Job? = null
        var ventanaJob: Job? = null

        fun evaluarYEmitir() {
            ventanaJob?.cancel()
            ventanaJob = null
            // R19: Error honesto visible en pantalla si falló cualquiera de las escuchas.
            // La decisión y el texto los arma el supervisor puro; aquí solo se reporta la falla.
            if (listenersConFallo.isNotEmpty()) {
                val item = SelectorAlertas.itemFallaVerificacion(listenersConFallo)
                _fallaVerificacion.value = item.mensaje
                trySend(item)
                return
            }

            // Todas las escuchas responden: la verificación está sana.
            _fallaVerificacion.value = null

            // ── El cartero solo EXTRAE los datos de Firebase. No decide ni escribe textos. ──
            val subDoc = ultimoSnapshotSuscripcion
            val pagoObs = ultimoSnapshotPagoObservado
            val pagoApr = ultimoSnapshotPagoAprobado
            val emailActual = FirebaseAuth.getInstance().currentUser?.email ?: ""

            val pagoEntrada = pagoObs?.takeIf { it.exists() }?.let { doc ->
                SelectorAlertas.PagoObservadoEntrada(
                    documentoId = doc.id,
                    estado = doc.getString("estado") ?: "",
                    mensajeBrixo = doc.getString("mensajeBrixo"),
                    motivoObservacion = doc.getString("motivoObservacion"),
                    marcaTiempoMs = CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("subsanadaAt") ?: doc.get("createdAt")
                    )?.time ?: 0L
                )
            }

            val pagoAprobadaEntrada = pagoApr?.takeIf { it.exists() }?.let { doc ->
                val banco = doc.getString("banco") ?: ""
                val operacion = doc.getString("numeroOperacion") ?: ""
                SelectorAlertas.PagoAprobadoEntrada(
                    reportadoPorEmail = doc.getString("reportadoPorEmail") ?: "",
                    documentoId = doc.id,
                    marcaTiempoMs = CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("createdAt")
                    )?.time ?: 0L,
                    esAltaInicial = banco == "Alta Inicial BRIXO" ||
                        banco == "Activación Manual BRIXO" ||
                        operacion.startsWith("ALTA-")
                )
            }

            val suscripcionEntrada = subDoc?.takeIf { it.exists() }?.let { doc ->
                SelectorAlertas.SuscripcionEntrada(
                    existe = true,
                    estado = doc.getString("estado") ?: "activa",
                    fechaInicio = CalculadorSuscripcion.parsearFecha(doc.get("fechaInicio")),
                    fechaFin = CalculadorSuscripcion.parsearFecha(doc.get("fechaFin")),
                    fechaFinOriginal = CalculadorSuscripcion.parsearFecha(doc.get("fechaFinOriginal")),
                    esPrueba = doc.getBoolean("esPrueba") ?: false,
                    diasPruebaContratados = (doc.getLong("diasPruebaContratados") ?: 0L).toInt(),
                    periodo = doc.getString("periodo") ?: "mensual",
                    beneficioTipo = doc.getString("beneficioTipo") ?: "",
                    beneficioValor = (doc.getLong("beneficioValor") ?: 0L).toInt()
                )
            }

            // ── El supervisor decide QUÉ alerta toca, EN QUÉ orden y con QUÉ texto. ──
            val alertaSeleccionada = SelectorAlertas.seleccionar(
                SelectorAlertas.Entrada(
                    pagoObservado = pagoEntrada,
                    pagoAprobado = pagoAprobadaEntrada,
                    emailActual = emailActual,
                    suscripcion = suscripcionEntrada,
                    leidasIds = leidasIds,
                    leidasEnMemoria = leidasEnMemoria[usuarioUid] ?: emptySet(),
                    esAdminODueno = esAdminODueno,
                    ahoraMs = HoraServidor.ahoraMs()
                )
            )

            trySend(alertaSeleccionada)

            // Reloj de ventana: si la tablet queda abierta al cruzar el umbral
            // de los 7 días, ningún documento cambia y el aviso no saldría. Se
            // programa una reevaluación justo al entrar en ventana (precedente:
            // la alarma de vigencia de SuscripcionViewModel).
            val esperaVentana = CalculadorSuscripcion.msParaInicioVentana(
                suscripcionEntrada?.fechaFin?.time ?: 0L,
                HoraServidor.ahoraMs()
            )
            if (esperaVentana > 0L) {
                ventanaJob = launch {
                    delay(esperaVentana)
                    evaluarYEmitir()
                }
            }
        }

        fun programarEvaluacion() {
            debounceJob?.cancel()
            debounceJob = launch {
                delay(DEBOUNCE_MS)
                evaluarYEmitir()
            }
        }

        // Listener 1: Acuses de lectura del usuario (Aislamiento por usuario y farmacia)
        val leidasRef = FarmadonPaths.farmacia(db, clienteId)
            .collection("notificaciones_leidas").document(usuarioUid)

        val regLeidas: ListenerRegistration = leidasRef.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "Error escuchando notificaciones_leidas: ${err.message}", err)
                listenersConFallo.add("leidas")
                programarEvaluacion()
                return@addSnapshotListener
            }
            listenersConFallo.remove("leidas")
            @Suppress("UNCHECKED_CAST")
            val lista = (snap?.get("leidas") as? List<String>) ?: emptyList()
            leidasIds = lista.toSet()

            // Descartar de pendientes los que ya están en Firestore y reintentar si quedan pendientes
            val pendientes = acusesPendientes[usuarioUid]
            if (pendientes != null && pendientes.isNotEmpty()) {
                pendientes.removeAll(leidasIds)
                persistirPendientes(usuarioUid)
                if (pendientes.isNotEmpty()) {
                    reintentarAcusesPendientes(clienteId, usuarioUid)
                }
            }

            programarEvaluacion()
        }

        // Listener 2: Suscripción corporativa en tiempo real
        val subQuery = FarmadonPaths.suscripciones(db, clienteId)

        val regSuscripcion: ListenerRegistration = subQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "Error escuchando suscripciones: ${err.message}", err)
                listenersConFallo.add("suscripciones")
                programarEvaluacion()
                return@addSnapshotListener
            }
            listenersConFallo.remove("suscripciones")
            // REGLA ÚNICA (F1): la vigente, no "la primera que aparece".
            ultimoSnapshotSuscripcion = PermisoSede.elegirVigente(snap?.documents.orEmpty())
            programarEvaluacion()
        }

        // Listener 3: Solicitudes de pago observadas en tiempo real
        val pagosQuery = db.collection("compartido").document("ecosistema").collection("solicitudes_pago")
            .whereEqualTo("clienteId", clienteId)

        val regPagos: ListenerRegistration = pagosQuery.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.w(TAG, "Error escuchando solicitudes_pago para alertas: ${err.message}", err)
                listenersConFallo.add("pagos")
                programarEvaluacion()
                return@addSnapshotListener
            }
            listenersConFallo.remove("pagos")
            val docs = snap?.documents ?: emptyList()
            ultimoSnapshotPagoAprobado = docs
                .filter { doc ->
                    val est = (doc.getString("estado") ?: "").uppercase()
                    est == "APROBADO" || est == "APROBADA"
                }
                .maxByOrNull { doc ->
                    CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("createdAt")
                    )?.time ?: 0L
                }
            ultimoSnapshotPagoObservado = docs
                .filter { doc ->
                    val est = (doc.getString("estado") ?: "").uppercase()
                    est == "OBSERVADO" || est == "OBSERVADA" || est == "RECHAZADO" || est == "RECHAZADA"
                }
                .maxByOrNull { doc ->
                    CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("subsanadaAt") ?: doc.get("createdAt")
                    )?.time ?: 0L
                }
                ?: docs.maxByOrNull { doc ->
                    CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("subsanadaAt") ?: doc.get("createdAt")
                    )?.time ?: 0L
                }
            programarEvaluacion()
        }

        awaitClose {
            debounceJob?.cancel()
            ventanaJob?.cancel()
            regLeidas.remove()
            regSuscripcion.remove()
            regPagos.remove()
        }
    }
}
