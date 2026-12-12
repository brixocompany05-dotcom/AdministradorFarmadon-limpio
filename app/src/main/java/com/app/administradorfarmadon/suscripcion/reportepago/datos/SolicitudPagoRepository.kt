package com.app.administradorfarmadon.suscripcion.reportepago.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.configuracion.plan.datos.PlanFacturacionPaths
import com.app.administradorfarmadon.configuracion.plan.logica.HistorialPagoRegistro
import com.app.administradorfarmadon.suscripcion.nucleo.CalculadorSuscripcion
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.BrixoCanalesPagoInfo
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.EstadoSolicitudPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.MetodoPagoBrixoItem
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.ReportarPagoComando
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.ResumenPlanPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SolicitudPago
import com.app.administradorfarmadon.suscripcion.reportepago.modelo.SubsanarPagoComando
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Puerta canónica oficial para la gestión de solicitudes de pago en Farmadon (R5.1).
 * Centraliza validaciones de vigencia, concurrencia en transacciones atómicas,
 * subida física de comprobantes y persistencia en Firestore.
 */
class SolicitudPagoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    companion object {
        private const val TAG = "SolicitudPagoRepo"
    }

    /**
     * Correo de la sesión actual, para saber si un comprobante lo subió esta persona.
     *
     * @return correo autenticado o vacío si no hay sesión.
     */
    fun emailActual(): String = auth.currentUser?.email ?: ""

    /**
     * Observa en tiempo real la solicitud de pago más relevante para la farmacia (R8).
     * Aplica jerarquía de atención: OBSERVADO > SUBSANADA > PENDIENTE > DEMÁS.
     */
    fun observarUltimaSolicitud(clienteId: String): Flow<SolicitudPago?> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }

        val ref = db.collection("compartido").document("ecosistema").collection("solicitudes_pago")
            .whereEqualTo("clienteId", clienteId)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.w(TAG, "Error escuchando solicitudes_pago: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            val docs = snapshot?.documents ?: emptyList()
            if (docs.isEmpty()) {
                trySend(null)
                return@addSnapshotListener
            }

            fun prioridadEstado(estado: String): Int = when (estado.uppercase()) {
                "OBSERVADO", "OBSERVADA", "RECHAZADO", "RECHAZADA" -> 4
                "SUBSANADA", "SUBSANADO" -> 3
                "PENDIENTE" -> 2
                else -> 1
            }

            val masReciente = docs.maxWithOrNull(
                compareBy<DocumentSnapshot> { doc ->
                    prioridadEstado(doc.getString("estado") ?: "")
                }.thenBy { doc ->
                    CalculadorSuscripcion.parsearFecha(
                        doc.get("updatedAt") ?: doc.get("subsanadaAt") ?: doc.get("createdAt")
                    )?.time ?: 0L
                }
            )

            if (masReciente == null || !masReciente.exists()) {
                trySend(null)
                return@addSnapshotListener
            }

            trySend(SolicitudPago.fromSnapshot(masReciente))
        }

        awaitClose { listener.remove() }
    }

    /**
     * Puerta canónica para registrar un nuevo comprobante de pago inicial (R5.1).
     *
     * Orden del camino, de adelante hacia atrás, para que nada quede a medias ni se duplique:
     *   1. Identidad del negocio y del contrato.
     *   2. Validar que la ventana de pago esté abierta (se puede reportar).
     *   3. Crear el registro del pago con su identidad única de intento (el "ticket"). La
     *      creación y el rastro del historial ocurren DENTRO de una sola transacción que
     *      pregunta y escribe juntas: el candado contra el doble cobro no depende de una
     *      lectura previa que un corte de red pueda romper. La única prueba del pago es el
     *      Nº de operación; no se reciben fotos.
     *
     * Si la transacción falla, el pago no existe y el reintento con el mismo ticket no
     * duplica el registro. El documento lleva el id del contrato (suscripcionId) para
     * que BRIXO sume su veredicto al mismo hilo del historial.
     */
    suspend fun reportarNuevoPago(comando: ReportarPagoComando): Result<Unit> = runCatching {
        val email = auth.currentUser?.email ?: ""

        // 1. Identidad del negocio.
        val farmaciaSnap = try {
            FarmadonPaths.farmacia(db, comando.clienteId).get().await()
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo leer la farmacia para el comprobante: ${e.message}", e)
            null
        }
        val nombreFarmaciaReal = farmaciaSnap?.getString("nombreFarmacia")
            ?: farmaciaSnap?.getString("nombreComercial")
            ?: farmaciaSnap?.getString("nombre")
            ?: farmaciaSnap?.getString("razonSocial")
            ?: SessionManager.farmaciaNombre.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("No pudimos identificar los datos de tu farmacia.")

        // 2. Leer el contrato y validar la ventana de pago ANTES de tocar el servidor con datos.
        val subSnapVentana = try {
            // REGLA ÚNICA (F1): ventana e historial contra el contrato vigente.
            val docsVentana = FarmadonPaths.farmacia(db, comando.clienteId)
                .collection("suscripciones")
                .get(Source.SERVER)
                .await()
                .documents
            PermisoSede.elegirVigente(docsVentana)
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo leer el contrato para la ventana de pago: ${e.message}", e)
            throw e
        }
        if (subSnapVentana == null) {
            throw IllegalStateException("Esta farmacia no tiene un contrato registrado. Contacta a soporte de BRIXO.")
        }

        val finMsVentana = CalculadorSuscripcion.parsearFecha(subSnapVentana.get("fechaFin"))?.time ?: 0L
        if (finMsVentana <= 0L) {
            throw IllegalStateException("No pudimos leer la fecha de vigencia de tu contrato. Contacta a soporte de BRIXO.")
        }

        val hoyMsVentana = HoraServidor.ahoraMs()
        if (!CalculadorSuscripcion.enVentanaPago(finMsVentana, hoyMsVentana)) {
            throw IllegalStateException("Solo puedes reportar tu pago cuando faltan ${CalculadorSuscripcion.DIAS_VENTANA_PAGO} días o menos para vencer, o cuando ya venció.")
        }

        // 3. La constancia ya no lleva foto: la única prueba es el Nº de operación. El campo
        //    se guarda vacío en los pagos nuevos; los comprobantes viejos se conservan y se
        //    siguen mostrando en el historial.
        val urlDescarga = ""

        // 4. Crear el pago y su rastro de historial dentro de UNA transacción atómica.
        //    El candado anti-duplicado pregunta y escribe en la misma operación: si el documento
        //    ya existe (reintento por corte de red), NO se pisa ni se duplica — se conserva el
        //    pago guardado y el mismo hecho de historial se reescribe con el ticket como id.
        //    Antes la verificación era una lectura aparte cuyo fallo dejaba el candado anulado;
        //    ahora la protección vive dentro de la escritura, que es donde de verdad importa.
        val solRef = EcosistemaPaths.solicitudesPago(db).document(comando.intentoId)
        val data = mapOf(
            "clienteId" to comando.clienteId,
            "suscripcionId" to subSnapVentana.id,
            "nombreFarmacia" to nombreFarmaciaReal,
            "banco" to comando.banco.trim(),
            "montoReportado" to comando.monto,
            "numeroOperacion" to comando.numeroOperacion.trim(),
            "comprobanteUrl" to urlDescarga,
            "notaAclaratoria" to comando.notaAclaratoria.trim(),
            "reportadoPorEmail" to email,
            "reportadoPorNombre" to (SessionManager.nombreUsuario.ifBlank { "Administrador" }),
            "estado" to EstadoSolicitudPago.PENDIENTE,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
            "lineaTiempo" to listOf(mapOf(
                "tipo" to "PAGO_REPORTADO_CLIENTE",
                "agente" to email,
                "detalle" to "Comprobante reportado inicialmente por el cliente."
            ))
        )
        // Hecho de apertura del pago: la farmacia reportó. El id del hecho en la bitácora es
        // el TICKET + el paso REPORTADO, la misma convención que usa BrixoPanel para sus pasos
        // (ticket + el estado que escribe). Así los dos proyectos hablan el mismo idioma: todo
        // hecho del mismo pago comparte el ticket, y como un pago tiene varios pasos (reportado,
        // observado, aprobado) ninguno borra al otro. El reintento reescribe el MISMO hecho.
        val hecho = HistorialPagoRegistro.armarHecho(
            ticket = comando.intentoId,
            mesCubierto = HistorialPagoRegistro.mesCubierto(hoyMsVentana),
            monto = comando.monto,
            estado = HistorialPagoRegistro.EstadoPago.REPORTADO,
            banco = comando.banco.trim(),
            numeroOperacion = comando.numeroOperacion.trim(),
            actor = HistorialPagoRegistro.Actor.FARMACIA,
            detalle = "Comprobante reportado por la farmacia, pendiente de revisión de BRIXO."
        )
        val subId = subSnapVentana.id
        val idHechoReportado = "${comando.intentoId}__${HistorialPagoRegistro.EstadoPago.REPORTADO}"
        val historialRef = PlanFacturacionPaths.auditoriaSuscripcion(db, comando.clienteId, subId)
            .document(idHechoReportado)
        db.runTransaction { tx ->
            val yaExiste = tx.get(solRef).exists()
            if (!yaExiste) {
                tx.set(solRef, data)
            }
            // El hecho de historial escribe con id derivado del ticket: en un reintento
            // reescribe el MISMO hecho (no duplica) y BRIXO suma su veredicto al mismo hilo.
            tx.set(historialRef, hecho)
            null
        }.await()
    }

    /**
     * Puerta canónica para subsanar un comprobante observado por BRIXO (R5.1).
     * Transacción atómica que garantiza consistencia y protege concurrencia contra aprobaciones simultáneas.
     * Además deja el hecho SUBSANADA en el historial del contrato (mismo hilo del
     * ticket) y completa el id del contrato si el comprobante viejo no lo trae.
     */
    suspend fun subsanarPagoObservado(comando: SubsanarPagoComando): Result<Unit> = runCatching {
        val email = auth.currentUser?.email ?: ""
        // Sin foto nueva: la corrección conserva el comprobante que ya estaba.
        val urlDescarga = comando.comprobanteUrlActual

        val solRef = db.collection("compartido").document("ecosistema")
            .collection("solicitudes_pago").document(comando.solicitudId)

        // Id del contrato para el hecho SUBSANADA: el comprobante nuevo lo trae en el
        // documento; si es viejo se busca el contrato. Fuera de la transacción porque
        // esta versión solo lee documentos dentro de ella. Si no se resuelve, la
        // corrección igual se guarda y solo se omite el hecho.
        val subIdCorreccion = try {
            val previa = solRef.get().await()
            previa.getString("suscripcionId")?.takeIf { it.isNotBlank() }
                ?: previa.getString("clienteId")?.takeIf { it.isNotBlank() }?.let { cid ->
                    // REGLA ÚNICA (F1): el hecho cuelga del contrato vigente.
                    PermisoSede.elegirVigente(
                        FarmadonPaths.suscripciones(db, cid).get(Source.SERVER).await().documents
                    )?.id
                } ?: ""
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo resolver el contrato para el hecho SUBSANADA: ${e.message}")
            ""
        }

        db.runTransaction { tx ->
            val snap = tx.get(solRef)
            if (!snap.exists()) throw IllegalStateException("La solicitud de pago ya no existe.")

            val estadoActualDoc = (snap.getString("estado") ?: "").uppercase()
            if (EstadoSolicitudPago.esAprobada(estadoActualDoc)) {
                throw IllegalStateException("Esta solicitud ya fue aprobada por BRIXO.")
            }
            if (!EstadoSolicitudPago.esObservada(estadoActualDoc)) {
                throw IllegalStateException("La constancia no está a la espera de corrección.")
            }

            // El número corregido reemplaza al observado: el anterior queda guardado tal
            // cual estaba en el servidor, para que se vea qué cambió.
            val opAnterior = snap.getString("numeroOperacion") ?: ""
            val updates = mutableMapOf<String, Any>(
                "numeroOperacionAnterior" to opAnterior,
                "montoReportado" to comando.monto,
                "banco" to comando.banco.trim(),
                "numeroOperacion" to comando.numeroOperacion.trim(),
                "comprobanteUrl" to urlDescarga,
                "notaAclaratoria" to comando.notaAclaratoria.trim(),
                "notaAclaratoriaCliente" to comando.notaAclaratoria.trim(),
                "estado" to EstadoSolicitudPago.SUBSANADA,
                "subsanadaAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
                "lineaTiempo" to FieldValue.arrayUnion(mapOf(
                    "tipo" to "SUBSANACION_CLIENTE",
                    "agente" to email,
                    "detalle" to comando.notaAclaratoria.trim().ifBlank { "El cliente envió el comprobante subsanado." }
                ))
            )

            // Hecho de corrección en el mismo hilo del ticket: sin esto, el historial
            // salta de observado a aprobado sin mostrar qué cambió.
            val clienteIdDoc = snap.getString("clienteId") ?: ""
            if (subIdCorreccion.isNotBlank()) {
                updates["suscripcionId"] = subIdCorreccion
                val idHechoSubsanada =
                    "${comando.solicitudId}__${HistorialPagoRegistro.EstadoPago.SUBSANADA}"
                tx.set(
                    PlanFacturacionPaths.auditoriaSuscripcion(db, clienteIdDoc, subIdCorreccion)
                        .document(idHechoSubsanada),
                    HistorialPagoRegistro.armarHecho(
                        ticket = comando.solicitudId,
                        mesCubierto = HistorialPagoRegistro.mesCubierto(HoraServidor.ahoraMs()),
                        monto = comando.monto,
                        estado = HistorialPagoRegistro.EstadoPago.SUBSANADA,
                        actor = HistorialPagoRegistro.Actor.FARMACIA,
                        detalle = "La farmacia corrigió su comprobante observado.",
                        banco = comando.banco.trim(),
                        numeroOperacion = comando.numeroOperacion.trim()
                    )
                )
            }

            tx.update(solRef, updates)
        }.await()
    }

    /**
     * Observa las cuentas bancarias oficiales publicadas por BRIXO Central en tiempo real.
     */
    fun observarCanalesPagoBrixo(): Flow<BrixoCanalesPagoInfo> = callbackFlow {
        // Ruta real donde el panel escribe. La vieja brixo_configuracion/empresa no existe
        // en la base, por eso la farmacia veía la lista de cuentas vacía.
        val docRef = db.collection("brixo").document("configuracion")

        val listener = docRef.addSnapshotListener { snap, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando canales de pago: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snap == null) {
                Log.e(TAG, "Respuesta nula de canales de pago")
                close(IllegalStateException("Respuesta nula de BRIXO — verifica conexión o permisos"))
                return@addSnapshotListener
            }

            if (!snap.exists()) {
                trySend(BrixoCanalesPagoInfo())
                return@addSnapshotListener
            }

            // País de la farmacia en sesión: la identidad corporativa de BRIXO es global,
            // pero las CUENTAS de pago se filtran por país para que nadie vea la cuenta de otro.
            val paisFarmacia = SessionManager.paisIso.uppercase().trim()

            val razonSocial = snap.getString("razonSocial") ?: snap.getString("nombreEmpresa") ?: "BRIXO SOLUTIONS"
            val ruc = snap.getString("ruc") ?: ""
            val whatsapp = snap.getString("whatsappCobranzas") ?: snap.getString("telefonoCobranzas") ?: ""
            val email = snap.getString("emailCobranzas") ?: snap.getString("email") ?: ""
            val mensajeWa = snap.getString("mensajePrellenadoWhatsapp")
                ?: "Hola BRIXO, adjunto comprobante de pago de mi farmacia."

            @Suppress("UNCHECKED_CAST")
            val cuentasRaw = snap.get("cuentas") as? List<Map<String, Any>> ?: emptyList()
            val metodosActivos = cuentasRaw
                .filterNot { (it["id"] as? String)?.contains("default", ignoreCase = true) == true }
                .filter { (it["activo"] as? Boolean) != false }
                .map { map ->
                    MetodoPagoBrixoItem(
                        id = map["id"] as? String ?: "",
                        paisIso = (map["paisIso"] as? String ?: "").uppercase().trim(),
                        bancoNombre = map["bancoNombre"] as? String ?: "",
                        tipoCuenta = map["tipoCuenta"] as? String ?: "CORRIENTE",
                        moneda = map["moneda"] as? String ?: "PEN",
                        numeroCuenta = map["numeroCuenta"] as? String ?: "",
                        numeroCci = map["numeroCci"] as? String ?: "",
                        titular = map["titular"] as? String ?: razonSocial,
                        iconoKey = map["iconoKey"] as? String ?: ""
                    )
                }
                // Filtro por país: solo la cuenta del país de la farmacia. Una cuenta sin
                // país (legada) o una farmacia sin país se muestra igual, para no perder
                // datos viejos ni dejar a alguien sin cuentas por un dato que falta.
                .filter { it.paisIso.isBlank() || paisFarmacia.isBlank() || it.paisIso == paisFarmacia }

            trySend(
                BrixoCanalesPagoInfo(
                    razonSocial = razonSocial,
                    ruc = ruc,
                    whatsappCobranzas = whatsapp,
                    emailCobranzas = email,
                    mensajePrellenado = mensajeWa,
                    metodosActivos = metodosActivos
                )
            )
        }

        awaitClose { listener.remove() }
    }

    /**
     * Observa el nombre y costo de la suscripción contratada para el formulario de pago.
     * Si el contrato no trae precio, usa el del catálogo del plan (tercer eslabón,
     * misma cadena que BRIXO): un contrato en cero no bloquea el reporte cuando el
     * catálogo sí tiene precio.
     */
    fun observarResumenPlan(clienteId: String): Flow<ResumenPlanPago> = callbackFlow {
        if (clienteId.isBlank()) {
            trySend(ResumenPlanPago())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.suscripciones(db, clienteId)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando resumen del plan: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            // REGLA ÚNICA (F1): precio y nombre del contrato vigente.
            val doc = PermisoSede.elegirVigente(snapshot?.documents.orEmpty())
            if (doc == null || !doc.exists()) {
                trySend(ResumenPlanPago())
                return@addSnapshotListener
            }

            val nombre = doc.getString("planNombre") ?: "Plan Estándar"
            val precio = (doc.get("precioAlContratar") as? Number)?.toDouble()
                ?: (doc.get("precio") as? Number)?.toDouble() ?: 0.0
            val proxima = (doc.get("precioProximaRenovacion") as? Number)?.toDouble()
            val planIdCatalogo = doc.getString("planId") ?: ""

            if (precio > 0.0 || planIdCatalogo.isBlank()) {
                trySend(
                    ResumenPlanPago(
                        planNombre = nombre,
                        precioMensual = precio,
                        precioProximaRenovacion = proxima
                    )
                )
                return@addSnapshotListener
            }
            // Contrato sin precio: tercer eslabón, el catálogo (misma cadena que BRIXO
            // usa al aprobar). Si el catálogo tampoco responde, se emite cero como
            // antes y el formulario lo informa; nunca se inventa un precio.
            launch(Dispatchers.IO) {
                val catalogo = try {
                    EcosistemaPaths.planes(db).document(planIdCatalogo).get().await()
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo leer el precio de catálogo: ${e.message}")
                    null
                }
                val precioCatalogo = (catalogo?.get("precioMensual") as? Number)?.toDouble()
                    ?: (catalogo?.get("precio") as? Number)?.toDouble() ?: 0.0
                trySend(
                    ResumenPlanPago(
                        planNombre = nombre,
                        precioMensual = precioCatalogo,
                        precioProximaRenovacion = proxima
                    )
                )
            }
        }

        awaitClose { listener.remove() }
    }
}
