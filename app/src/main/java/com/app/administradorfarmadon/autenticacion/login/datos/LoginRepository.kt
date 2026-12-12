package com.app.administradorfarmadon.autenticacion.login.datos

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.listanegra.datos.ListaNegraRepository
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.autenticacion.login.modelo.PuertaResultado
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.CODIGO_ESTADO_AUSENTE
import com.app.administradorfarmadon.autenticacion.login.modelo.CODIGO_ROL_AUSENTE
import com.app.administradorfarmadon.autenticacion.login.modelo.EstadoVigilanciaAcceso
import com.app.administradorfarmadon.autenticacion.login.logica.ClasificadorCausas
import com.app.administradorfarmadon.autenticacion.login.modelo.ResultadoVerificacionPostLogin
import com.app.administradorfarmadon.autenticacion.login.modelo.LoginIncidenteTipo
import com.app.administradorfarmadon.base_datos.FirestoreFieldUtils
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.PermisoSede
import com.app.administradorfarmadon.compartido.logica.PuertaDueno
import com.app.administradorfarmadon.compartido.PersistenceResilience
import com.app.administradorfarmadon.sesion.datos.SesionRepository
import com.app.administradorfarmadon.sesion.logica.ResolvedorSede
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

/**
 * Puerta canónica oficial (R5.1) de datos para autenticación, verificación de cuenta,
 * acceso a farmacia y sincronización de sede/configuración.
 *
 * Cumplimiento de Principios Arquitectónicos y Reglas Supremanentes:
 * - **R21 (Ingreso Verificado):** Ninguna sesión se da por válida sin confirmar en el servidor
 *   la existencia de la cuenta, que `acceso == true`, que la farmacia esté activa (no suspendida),
 *   que la suscripción sea vigente y que exista una sede asignada resoluble.
 * - **R25 (Modelo Padre-Hijos / Cero Huérfanos):** Toda la información de sesión requerida por
 *   los módulos subsiguientes (moneda, país fiscal, sede efectiva, rol canónico) se consolida y
 *   resuelve a través del contrato padre canónico antes de persistir la sesión.
 * - **R10 & R3 (Resiliencia y Verdad):** Lecturas contra el servidor con reintentos automáticos
 *   ante fallos de conexión, informando siempre las causas reales sin sustituir fallas por valores
 *   por defecto.
 */
class LoginRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {

    private val TAG = "LoginRepository"

    /**
     * Única puerta de lectura contra la central con reintentos de red (R10):
     * un parpadeo de conexión se cura solo y no llega a la persona; solo un
     * fallo real se informa, con su causa.
     *
     * @param bloque lectura que puede fallar por red.
     * @return el dato leído del servidor.
     */
    private suspend fun <T> leerDeLaCentral(bloque: suspend () -> T): T =
        PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) { bloque() }

    suspend fun autenticar(email: String, contrasena: String): AuthResult {
        return leerDeLaCentral {
            auth.signInWithEmailAndPassword(email, contrasena).await()
        }
    }

    fun obtenerUsuarioActualUid(): String? = auth.currentUser?.uid

    fun obtenerUsuarioActualEmail(): String? = auth.currentUser?.email

    fun cerrarSesion() {
        auth.signOut()
    }

    suspend fun consultarListaNegra(email: String): DocumentSnapshot? {
        return ListaNegraRepository.consultar(firestore, "", email)
    }

    /**
     * Ficha del usuario contra el servidor (R8). Siempre del servidor: una copia
     * vieja del teléfono no decide quién entra.
     */
    suspend fun consultarUsuarioFarmacia(uid: String): DocumentSnapshot {
        return leerDeLaCentral {
            AuthPaths.usuariosFarmacia(firestore).document(uid).get(Source.SERVER).await()
        }
    }

    /** Solicitud del usuario contra el servidor (R8), por el campo "uid". */
    suspend fun consultarSolicitud(uid: String): DocumentSnapshot? {
        return leerDeLaCentral {
            AuthPaths.solicitudes(firestore)
                .whereEqualTo("uid", uid)
                .limit(1)
                .get(Source.SERVER)
                .await()
                .documents
                .firstOrNull()
        }
    }

    fun observarSolicitud(
        uid: String,
        onCambio: (DocumentSnapshot?) -> Unit,
        onError: (Exception?) -> Unit
    ): ListenerRegistration {
        return AuthPaths.solicitudes(firestore)
            .whereEqualTo("uid", uid)
            .limit(1)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onError(error)
                    return@addSnapshotListener
                }
                val doc = snapshot?.documents?.firstOrNull()
                onCambio(doc)
            }
    }

    suspend fun enviarCorreoRecuperacion(email: String) {
        leerDeLaCentral {
            auth.sendPasswordResetEmail(email).await()
        }
    }

    /**
     * Verificación exhaustiva de acceso post-login según R1, R21 y R3.
     */
    suspend fun verificarAccesoPostLogin(
        uid: String,
        userDoc: DocumentSnapshot,
        emailSesion: String
    ): ResultadoVerificacionPostLogin {
        val clienteId = userDoc.getString("clienteId") ?: ""

        if (clienteId.isBlank()) return ResultadoVerificacionPostLogin.PerfilEnProceso

        val accesoPermitido = FirestoreFieldUtils.parseBoolean(userDoc.get("acceso")) &&
            userDoc.getBoolean("dadoDeBaja") != true
        if (!accesoPermitido) {
            val motivo = if (userDoc.getBoolean("dadoDeBaja") == true)
                "Tu ficha fue dada de baja por la administración de la farmacia."
            else
                "Tu acceso fue suspendido por la administración de la farmacia. " +
                    "Contacta a la administración para reactivarlo."
            return ResultadoVerificacionPostLogin.AccesoDenegado(motivo)
        }

        // Las tres lecturas de la verificación viajan en paralelo (ninguna
        // depende de otra: todas cuelgan del clienteId ya confirmado contra
        // la ficha del usuario). El orden de las puertas NO cambia: la
        // farmacia manda primero, y plan/sedes se juzgan después, igual que
        // siempre; solo se ahorra el tiempo de espera entre lecturas.
        var subResultado: Result<com.google.firebase.firestore.QuerySnapshot>? = null
        var sedesResultado: Result<List<DocumentSnapshot>>? = null
        val farmaciaDoc = try {
            // La farmacia suspendida se decide con la verdad del servidor,
            // nunca con la copia del teléfono.
            coroutineScope {
                val diferidoFarmacia = async {
                    leerDeLaCentral {
                        FarmadonPaths.farmacia(firestore, clienteId).get(Source.SERVER).await()
                    }
                }
                val diferidoSub = async {
                    leerDeLaCentral {
                        FarmadonPaths.suscripciones(firestore, clienteId).get(Source.SERVER).await()
                    }
                }
                val diferidoSedes = async {
                    leerDeLaCentral {
                        FarmadonPaths.sucursales(firestore, clienteId).get(Source.SERVER).await().documents
                    }
                }
                val docFarmacia = diferidoFarmacia.await()
                subResultado = try {
                    Result.success(diferidoSub.await())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                sedesResultado = try {
                    Result.success(diferidoSedes.await())
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Result.failure(e)
                }
                docFarmacia
            }
        } catch (e: Exception) {
            Log.e(TAG, "[LOGIN] Error de red al consultar farmacia (clienteId=$clienteId)", e)
            return ResultadoVerificacionPostLogin.AccesoNoVerificable(clasificarCausaVerificacion(e))
        }
        if (!farmaciaDoc.exists()) {
            Log.e(TAG, "[LOGIN] Documento de farmacia inexistente para clienteId=$clienteId")
            return ResultadoVerificacionPostLogin.AccesoDenegado(
                motivo = "No se encontró el registro de la farmacia asociada a tu cuenta. " +
                    "Contacta a soporte de BRIXO.",
                titulo = "No pudimos verificar tu acceso"
            )
        }
        // Si el campo falta es ficha dañada (el panel siempre lo escribe):
        // no se imagina "activa", no se deja pasar. Mismo código que la vigilancia.
        val estadoFarmacia = farmaciaDoc.getString("estado")
        if (estadoFarmacia == null) {
            Log.w(TAG, "[LOGIN] Ficha de farmacia sin campo 'estado' (clienteId=$clienteId)")
            return ResultadoVerificacionPostLogin.AccesoNoVerificable(
                CausaVerificacion(
                    codigo = CODIGO_ESTADO_AUSENTE,
                    detalle = "El registro de la farmacia no trae el campo 'estado', " +
                        "así que no se puede confirmar si está activa o suspendida. " +
                        "Reintenta; si continúa, contacta a soporte con este código.",
                    reintentable = true
                )
            )
        }
        if (estadoFarmacia.trim().lowercase() == "suspendido") {
            return ResultadoVerificacionPostLogin.AccesoDenegado(
                "El acceso está restringido porque la farmacia fue suspendida por la " +
                    "administración. Contacta a soporte para reactivarla."
            )
        }

        val sedeAsignada = userDoc.getString("sucursalId")?.trim().orEmpty()

        var nombre = userDoc.getString("nombre")?.trim().orEmpty().ifBlank { emailSesion }
        // Sin default a propósito: si el servidor no trae rol, queda en blanco para
        // que la guarda de después de reconocer al dueño lo detecte (F6).
        var rol = userDoc.getString("rol") ?: userDoc.getString("rolNombre") ?: ""

        // La detección y sincronización del dueño vive en
        // datos/SincronizadorPerfilDueno.kt; aquí solo se toman sus valores.
        val perfil = sincronizador.resolverPerfil(
            uid = uid,
            clienteId = clienteId,
            userDoc = userDoc,
            farmaciaDoc = farmaciaDoc,
            emailSesion = emailSesion,
            nombreActual = nombre,
            rolActual = rol
        )
        nombre = perfil.nombre
        rol = perfil.rol

        // La detección de dueño de arriba ya resolvió "Dueño". Si todavía no hay
        // rol NI marca de dueño, no se inventa "Colaborador": no se deja pasar.
        // Un solo código para este caso (F1): el de la vigilancia ya lo usa.
        val marcaDueno = userDoc.getBoolean("esDueno") == true
        if (rol.isBlank() && !PuertaDueno.esDueno(esDueno = marcaDueno, rolNombre = rol)) {
            Log.w(TAG, "[LOGIN] Ficha de usuario sin rol ni marca de dueño (uid=$uid)")
            return ResultadoVerificacionPostLogin.AccesoNoVerificable(
                CausaVerificacion(
                    codigo = CODIGO_ROL_AUSENTE,
                    detalle = "Tu ficha no trae el dato de tu rol, así que no se puede " +
                        "confirmar tu acceso. Reintenta; si continúa, contacta a soporte " +
                        "con este código.",
                    reintentable = true
                )
            )
        }

        // El plan y la lista de sedes se leen del servidor. Si algo falla, NO se
        // asume nada: el resolvedor recibe "no leído" y no deja entrar a ciegas.
        var planLeido: Boolean
        var planPermiteMultiSede: Boolean
        try {
            // Sin limit(1): si hay más de un documento de suscripción, la elección
            // de la vigente la hace la regla única, no el orden de Firestore.
            // Source.SERVER: una decisión de a dónde se entra no se toma con una
            // copia vieja guardada en el teléfono.
            val subSnap = (subResultado ?: Result.failure(Exception("plan no leído"))).getOrThrow()
            planPermiteMultiSede = PermisoSede.permiteMultiSede(
                PermisoSede.elegirVigente(subSnap.documents)?.data
            )
            planLeido = true
        } catch (e: Exception) {
            Log.e(TAG, "[LOGIN] No se pudo leer el plan (clienteId=$clienteId)", e)
            planPermiteMultiSede = false
            planLeido = false
        }

        var sedesLeidas: Boolean
        var sedesActivas: List<ResolvedorSede.SedeViva>
        var sedesInactivas: List<ResolvedorSede.SedeViva>
        try {
            // Source.SERVER: entrar a una sede es una decisión de negocio; se toma
            // con la verdad del servidor, no con la copia guardada en el teléfono.
            // Se leen TODAS una sola vez y se separan acá: así el resolvedor puede
            // distinguir "en mantenimiento" de "cerrada" sin otra lectura.
            val docsSedes = (sedesResultado ?: Result.failure<List<DocumentSnapshot>>(Exception("sedes no leídas"))).getOrThrow()
            fun vivaDe(doc: DocumentSnapshot) =
                ResolvedorSede.SedeViva(
                    id = doc.id,
                    nombre = doc.getString("nombre").orEmpty(),
                    esPrincipal = doc.getBoolean("esPrincipal") == true
                )
            sedesActivas = docsSedes.filter { it.getBoolean("activa") != false }.map { vivaDe(it) }
            sedesInactivas = docsSedes.filter { it.getBoolean("activa") == false }.map { vivaDe(it) }
            sedesLeidas = true
        } catch (e: Exception) {
            Log.e(TAG, "[LOGIN] No se pudieron leer las sedes (clienteId=$clienteId)", e)
            sedesActivas = emptyList()
            sedesInactivas = emptyList()
            sedesLeidas = false
        }

        // REGLA ÚNICA de sede: una sola función decide a dónde entra la persona.
        // El login ya no inventa sede ni degrada el rol cuando el servidor falla.
        // La marca de dueño manda junto con el rol: una ficha con esDueno=true y
        // un rol viejo sigue siendo tratada como dueño, no como sede fija.
        val esDueno = PuertaDueno.esDueno(esDueno = marcaDueno, rolNombre = rol)
        if (!esDueno && sedeAsignada.isBlank()) {
            return ResultadoVerificacionPostLogin.AccesoNoVerificable(
                CausaVerificacion(
                    codigo = "SEDE_NO_ASIGNADA",
                    detalle = "Tu ficha no tiene una sede asignada, así que no podemos " +
                        "confirmar dónde debes operar. Pide a la administración de tu " +
                        "farmacia que te asigne una sede.",
                    reintentable = false
                )
            )
        }
        val ultimaSedeNubeId = userDoc.getString("ultimaSedeOperadaId").orEmpty()
        val destino = ResolvedorSede.resolver(
            ResolvedorSede.Entrada(
                sedeAsignadaId = sedeAsignada,
                esDueno = esDueno,
                planPermiteMultiSede = planPermiteMultiSede,
                planLeido = planLeido,
                sedesActivas = sedesActivas,
                sedesLeidas = sedesLeidas,
                ultimaSedeNubeId = ultimaSedeNubeId,
                nombreUltimaSedeCerrada = userDoc.getString("ultimaSedeOperadaNombre").orEmpty(),
                sedesInactivas = sedesInactivas
            )
        )

        when (destino) {
            is ResolvedorSede.Destino.Entrar -> {
                Log.i(
                    TAG,
                    "[LOGIN] Destino verificado por el resolvedor: ${destino.sucursalId} (${destino.sucursalNombre})"
                )
                return ResultadoVerificacionPostLogin.Ok(
                    clienteId = clienteId,
                    sucursalId = destino.sucursalId,
                    sucursalNombre = destino.sucursalNombre,
                    rol = rol,
                    nombre = nombre,
                    email = emailSesion
                ).let { resultado ->
                    destino.aviso?.let { aviso ->
                        guardarAvisoSedePendiente(aviso)
                    }
                    // La sede donde entra queda registrada como su última operada,
                    // haya o no aviso: así un fijo sin registro empieza a tenerlo
                    // desde hoy, y un aviso mostrado no vuelve a salir mañana (el
                    // aviso informa una vez, no persigue). Solo escribe si cambió.
                    if (ultimaSedeNubeId.trim() != destino.sucursalId) {
                        fijarUltimaSedeOperada(uid, clienteId, destino.sucursalId, destino.sucursalNombre)
                    }
                    resultado
                }
            }

            is ResolvedorSede.Destino.NoVerificable -> {
                // El servidor no respondió: no se entra a ninguna sede. Se ve la
                // causa real y se reintenta (igual que el colaborador de sede fija).
                return ResultadoVerificacionPostLogin.AccesoNoVerificable(
                    CausaVerificacion(
                        codigo = "SEDES_NO_CONFIRMADAS",
                        detalle = "No pudimos confirmar tus sedes en el servidor. " +
                            "Reintenta; si el problema continúa, revisa tu conexión.",
                        reintentable = true
                    )
                )
            }

            is ResolvedorSede.Destino.SinSedes -> {
                // La farmacia no tiene sedes: no es un fallo de red, no se reintenta.
                return ResultadoVerificacionPostLogin.AccesoDenegado(
                    motivo = "Tu farmacia aún no tiene sedes configuradas. " +
                        "Contacta a soporte de BRIXO para terminar la configuración.",
                    titulo = "No pudimos verificar tu acceso"
                )
            }

            is ResolvedorSede.Destino.SedeEnMantenimiento -> {
                // Su sede existe pero está en pausa temporal: se frena con calma,
                // con el título y mensaje de la regla única (sin tono de cierre).
                return ResultadoVerificacionPostLogin.AccesoDenegado(
                    motivo = destino.mensaje,
                    titulo = destino.titulo
                )
            }

            is ResolvedorSede.Destino.SedeCerrada -> {
                // Su sede fija cerró y su ficha no fue reubicada: NO se la mueve
                // a otra sede en silencio. Se detiene con la causa real.
                return ResultadoVerificacionPostLogin.AccesoDenegado(
                    motivo = destino.mensaje,
                    titulo = destino.titulo
                )
            }
        }
    }

    /**
     * Deja el aviso de reubicación listo para que la sesión lo muestre cuando la
     * persona ya está dentro (una sola vez). No se persigue: se guarda y se borra
     * al mostrarse.
     */
    private fun guardarAvisoSedePendiente(aviso: String) {
        try {
            AvisoSesionPendiente.guardar(aviso)
        } catch (e: Exception) {
            Log.w(TAG, "[LOGIN] No se pudo guardar el aviso de sede: ${e.message}")
        }
    }

    /**
     * Fija la sede donde entró como la última operada por el MISMO camino que
     * usa el cambio manual de sede (un solo camino de escritura, R5.1). Sin
     * esto un aviso de cambio de sede volvería a salir en cada apertura.
     */
    private suspend fun fijarUltimaSedeOperada(
        uid: String,
        clienteId: String,
        sucursalId: String,
        sucursalNombre: String
    ) {
        try {
            SesionRepository().guardarUltimaSedeOperada(clienteId, uid, sucursalId, sucursalNombre)
        } catch (e: Exception) {
            // La persona ya entró: si esto falla, entró igual. Se registra la
            // causa; no se inventa un éxito.
            Log.e(TAG, "[LOGIN] No se pudo fijar la última sede operada: ${e.message}", e)
        }
    }

    /**
     * Guarda la sesión cuando el servidor confirmó el acceso. Un solo lugar para
     * todas las entradas (login interactivo y verificación al abrir la app).
     * Vive en datos/EscritorSesionVerificada.kt; aquí solo se deriva.
     */
    suspend fun guardarSesionVerificada(
        context: Context,
        uid: String,
        resultado: ResultadoVerificacionPostLogin.Ok
    ) = escritor.guardar(context, uid, resultado)

    suspend fun intentarEntrarFarmacia(
        uid: String,
        userDoc: DocumentSnapshot,
        emailSesion: String,
        context: Context,
        onAccesoDenegado: (String, String) -> Unit,
        onNoVerificable: (CausaVerificacion) -> Unit,
        onExito: (String, String) -> Unit
    ): PuertaResultado {
        when (val resultado = verificarAccesoPostLogin(uid, userDoc, emailSesion)) {
            is ResultadoVerificacionPostLogin.Ok -> {
                guardarSesionVerificada(context, uid, resultado)
                onExito(uid, emailSesion)
                return PuertaResultado.ENTRO
            }
            // Respuesta definitiva del servidor: la sesión se cierra UNA sola vez,
            // en el lugar que corresponde, con el motivo real en pantalla.
            is ResultadoVerificacionPostLogin.AccesoDenegado -> {
                onAccesoDenegado(resultado.motivo, resultado.titulo)
                return PuertaResultado.ACCESO_DENEGADO
            }
            is ResultadoVerificacionPostLogin.PerfilEnProceso -> {
                return PuertaResultado.PERFIL_EN_PROCESO
            }
            // No se pudo verificar: la sesión NO se destruye. Se informa la causa
            // real y se reintenta.
            is ResultadoVerificacionPostLogin.AccesoNoVerificable -> {
                onNoVerificable(resultado.causa)
                return PuertaResultado.NO_VERIFICABLE
            }
        }
    }

    // ── VIGILANCIA EN VIVO DEL ACCESO (R21: una sola puerta) ──────────────────
    // Vive en datos/VigilanciaAcceso.kt; aquí solo se deriva para conservar
    // una sola puerta pública.

    private val vigilancia = VigilanciaAcceso(firestore)
    private val sincronizador = SincronizadorPerfilDueno(firestore)
    private val escritor = EscritorSesionVerificada(firestore)

    fun detenerVigilanciaAcceso() = vigilancia.detenerVigilanciaAcceso()

    /**
     * Puerta del clasificador puro (logica/ClasificadorCausas): la firma no
     * cambia, los que llaman ni se enteran del orden interno.
     */
    fun clasificarCausaVerificacion(error: Exception?): CausaVerificacion =
        ClasificadorCausas.clasificar(error)

    fun observarAccesoSesion(uid: String, onEvento: (EstadoVigilanciaAcceso) -> Unit) =
        vigilancia.observarAccesoSesion(uid, onEvento)
}
