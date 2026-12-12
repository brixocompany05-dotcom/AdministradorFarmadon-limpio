package com.app.administradorfarmadon.autenticacion.login.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.login.logica.ClasificadorCausas
import com.app.administradorfarmadon.autenticacion.login.modelo.CODIGO_ESTADO_AUSENTE
import com.app.administradorfarmadon.autenticacion.login.modelo.CausaVerificacion
import com.app.administradorfarmadon.autenticacion.login.modelo.EstadoVigilanciaAcceso
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

/**
 * Vigilancia en vivo del acceso (R21: puerta de verificación continua; R25: SSOT en vivo).
 *
 * Cumplimiento de Principios Arquitectónicos:
 * - **R21 (Ingreso y Permanencia Verificada):** Escucha en tiempo real tanto el documento global del usuario
 *   como el documento de la farmacia para detectar inmediatamente suspensiones, revocaciones de acceso o
 *   eliminación de fichas, expulsando al usuario si el servidor invalida su autorización.
 * - **R25 (Cero Huérfanos):** Si el registro desaparece o se invalida en el servidor, no permite estados fantasma
 *   en la app local y reporta un evento estructurado ([EstadoVigilanciaAcceso]) para cerrar la sesión en cascada.
 * - **Sin fallos mudos (R19):** Todo error de Firestore se traduce fielmente mediante [ClasificadorCausas].
 *
 * @param firestore Instancia de [FirebaseFirestore] para escuchar snapshots en vivo.
 */
class VigilanciaAcceso(
    private val firestore: FirebaseFirestore
) {

    private val TAG = "VigilanciaAcceso"

    private var vigilanciaUsuario: ListenerRegistration? = null
    private var vigilanciaFarmacia: ListenerRegistration? = null
    private var vigilanciaFarmaciaClienteId: String? = null

    fun detenerVigilanciaAcceso() {
        vigilanciaUsuario?.remove()
        vigilanciaUsuario = null
        vigilanciaFarmacia?.remove()
        vigilanciaFarmacia = null
        vigilanciaFarmaciaClienteId = null
    }

    /**
     * Vigila en vivo el documento del usuario y el de su farmacia.
     *
     * Ninguna falla se silencia: si Firebase responde con error, se entrega la
     * causa real. Si el dato que valida el acceso no existe o es ilegible, se
     * declara no verificable en lugar de suponer que todo sigue bien.
     */
    fun observarAccesoSesion(uid: String, onEvento: (EstadoVigilanciaAcceso) -> Unit) {
        detenerVigilanciaAcceso()

        vigilanciaUsuario = AuthPaths.usuariosFarmacia(firestore).document(uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onEvento(
                        EstadoVigilanciaAcceso.FallaVerificacion(ClasificadorCausas.clasificar(error))
                    )
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    onEvento(
                        EstadoVigilanciaAcceso.RegistroIlegible(
                            "No pudimos verificar tu acceso: el registro de tu usuario ya no " +
                                "existe en el sistema. La sesión se cerró por seguridad."
                        )
                    )
                    return@addSnapshotListener
                }
                when (snapshot.get("acceso")) {
                    null -> onEvento(
                        EstadoVigilanciaAcceso.RegistroIlegible(
                            "No pudimos verificar tu acceso: tu registro no trae el dato que " +
                                "confirma si puedes entrar. La sesión se cerró por seguridad; " +
                                "contacta a soporte."
                        )
                    )
                    !is Boolean -> onEvento(
                        EstadoVigilanciaAcceso.RegistroIlegible(
                            "No pudimos verificar tu acceso: el dato de acceso no es válido " +
                                "(no es sí o no). La sesión se cerró por seguridad; " +
                                "contacta a soporte."
                        )
                    )
                    false -> {
                        val motivo = if (snapshot.getBoolean("dadoDeBaja") == true)
                            "Tu ficha fue dada de baja por la administración de la farmacia."
                        else
                            "Tu acceso fue suspendido por la administración de la farmacia. " +
                                "Contacta a la administración para reactivarlo."
                        onEvento(EstadoVigilanciaAcceso.AccesoRevocado(motivo))
                    }
                    else -> {
                        val clienteId = snapshot.getString("clienteId")?.trim().orEmpty()
                        if (clienteId.isNotBlank()) vigilarFarmacia(clienteId, onEvento)
                    }
                }
                return@addSnapshotListener
            }
    }

    private fun vigilarFarmacia(
        clienteId: String,
        onEvento: (EstadoVigilanciaAcceso) -> Unit
    ) {
        // El vigía de la farmacia se engancha una sola vez por farmacia: un cambio
        // en el documento del usuario no vuelve a abrir la escucha.
        if (vigilanciaFarmaciaClienteId == clienteId && vigilanciaFarmacia != null) return
        vigilanciaFarmacia?.remove()
        vigilanciaFarmaciaClienteId = clienteId
        vigilanciaFarmacia = FarmadonPaths.farmacia(firestore, clienteId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    onEvento(
                        EstadoVigilanciaAcceso.FallaVerificacion(ClasificadorCausas.clasificar(error))
                    )
                    return@addSnapshotListener
                }
                if (snapshot == null || !snapshot.exists()) {
                    onEvento(
                        EstadoVigilanciaAcceso.RegistroIlegible(
                            "No pudimos verificar el estado de tu farmacia: su registro " +
                                "desapareció del sistema. La sesión se cerró por seguridad."
                        )
                    )
                    return@addSnapshotListener
                }
                val estado = snapshot.getString("estado")
                if (estado == null) {
                onEvento(
                    EstadoVigilanciaAcceso.FallaVerificacion(
                        CausaVerificacion(
                            codigo = CODIGO_ESTADO_AUSENTE,
                                detalle = "El registro de la farmacia no trae el campo 'estado', " +
                                    "así que no se puede confirmar si está activa o suspendida. " +
                                    "Reintenta; si continúa, contacta a soporte con este código.",
                                reintentable = true
                            )
                        )
                    )
                    return@addSnapshotListener
                }
                if (estado.trim().lowercase() == "suspendido") {
                    onEvento(
                        EstadoVigilanciaAcceso.AccesoRevocado(
                            "La suscripción de la farmacia fue suspendida. " +
                                "Contacta a soporte para reactivarla."
                        )
                    )
                }
            }
    }
}
