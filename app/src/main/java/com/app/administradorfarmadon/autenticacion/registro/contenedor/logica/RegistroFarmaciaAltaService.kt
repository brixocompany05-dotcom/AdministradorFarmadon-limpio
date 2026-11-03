package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.*
import com.app.administradorfarmadon.compartido.codigoSoporte
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.app.administradorfarmadon.compartido.sha256
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Portal canónico de alta de una farmacia nueva (R5.1, R9, R25).
 *
 * Toda la secuencia de creación vive aquí (fuera de las pantallas), para que la
 * arquitectura mantenga su orden: filtros → credencial → expediente →
 * compensación/verificación. La pantalla solo dispara la acción y pinta el
 * resultado; nunca escribe directa en la base.
 *
 * Aplica el Modelo Padre-Hijos (R25):
 * Los datos se toman del estado Padre inmutable [RegistroFarmaciaUiState] y se transforman
 * en un [RegistroComando] inmutable para ser enviados a [EscritorExpedienteRegistro],
 * quien ejecuta la mutación multirrama en Firestore gobernada por [RegistroExpedienteContrato].
 *
 * @param state estado ya validado del formulario.
 * @param onProgreso notifica porcentaje y texto, para que la persona siga lo que
 *                    ocurre sin verlo como un bloqueo.
 * @return [RegistroAltaFarmaciaResultado.Exitoso] cuando todo quedó completo, o
 *         [RegistroAltaFarmaciaResultado.Fallo] con el motivo humano del rechazo.
 */
internal object RegistroFarmaciaAltaService {


    suspend fun ejecutar(
        state: RegistroFarmaciaUiState,
        onProgreso: (Float, String) -> Unit
    ): RegistroAltaFarmaciaResultado {
        onProgreso(0.10f, "Estableciendo conexión segura...")
        val email = state.paso1.email.trim().lowercase()
        val ruc = state.paso1.ruc.normalizarDocumento()
        var cuentaCreada: FirebaseUser? = null

        try {
            val planSeleccionado = state.paso2.planSeleccionado
            val db = FarmadonFirestore.db

            onProgreso(0.35f, "Comprobando duplicados en la central...")

            val resultadoFiltros = try {
                RegistroFiltros.verificar(db, ruc, email, planSeleccionado)
            } catch (e: Exception) {
                Log.w("VIORA_REGISTRO", "Filtros sin red o error de base de datos", e)
                val tipo = when (e) {
                    is FirebaseNetworkException -> RegistroIncidenteTipo.SIN_INTERNET
                    is FirebaseFirestoreException -> if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) RegistroIncidenteTipo.SIN_INTERNET else RegistroIncidenteTipo.ERROR_BASE_DATOS
                    else -> RegistroIncidenteTipo.ERROR_BASE_DATOS
                }
                return RegistroAltaFarmaciaResultado.Fallo(tipo, codigo = e.codigoSoporte())
            }

            when (resultadoFiltros) {
                is FiltroRegistroResultado.FALLA -> {
                    return RegistroAltaFarmaciaResultado.Fallo(
                        tipo = resultadoFiltros.tipo ?: RegistroIncidenteTipo.ERROR_BASE_DATOS,
                        customMensaje = if (resultadoFiltros.tipo == RegistroIncidenteTipo.USUARIO_BANEADO) resultadoFiltros.mensaje else null
                    )
                }
                FiltroRegistroResultado.PASA -> Unit
            }

            onProgreso(0.60f, "Creando credenciales de acceso...")

            // Reanudación: si la sesión viva es del mismo correo, la cuenta ya
            // existe por un intento anterior que no terminó de guardar.
            val sesionViva = FirebaseAuth.getInstance().currentUser
            if (email.isNotBlank() && sesionViva != null &&
                sesionViva.email?.trim()?.lowercase() == email && sesionViva.uid.isNotBlank()
            ) {
                val uid = sesionViva.uid
                onProgreso(0.85f, "Completando tu expediente en la central...")
                guardarEnFirestoreConTransaccion(state, uid)
                FirebaseAuth.getInstance().signOut()
                onProgreso(1.0f, "¡Completado exitosamente!")
                return RegistroAltaFarmaciaResultado.Exitoso
            }

            val contrasena = state.paso1.contrasena
            val authResult = FirebaseAuth.getInstance()
                .createUserWithEmailAndPassword(email, contrasena)
                .await()
            cuentaCreada = authResult.user
            val authUid = cuentaCreada?.uid ?: throw IllegalStateException("No se pudo crear la cuenta de usuario")

            onProgreso(0.85f, "Guardando expediente en la central...")
            guardarEnFirestoreConTransaccion(state, authUid)
            cuentaCreada = null
            FirebaseAuth.getInstance().signOut()

            onProgreso(1.0f, "¡Completado exitosamente!")
            return RegistroAltaFarmaciaResultado.Exitoso
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                try {
                    val guardado = LimpiezaCuentaRegistro.verificarExpedienteGuardado(
                        FarmadonFirestore.db, ruc, cuentaCreada?.uid.orEmpty()
                    )
                    if (guardado == true) {
                        FirebaseAuth.getInstance().signOut()
                    } else {
                        LimpiezaCuentaRegistro.borrarCuenta(cuentaCreada)
                    }
                } catch (_: Exception) {
                    try { LimpiezaCuentaRegistro.borrarCuenta(cuentaCreada) } catch (_: Exception) { }
                }
            }
            throw e
        } catch (e: Exception) {
            Log.e("VIORA_REGISTRO", "Error durante el registro: ${e.message}", e)
            if (cuentaCreada == null) {
                val incidente = mapearFalloRegistro(e)
                return RegistroAltaFarmaciaResultado.Fallo(incidente, codigo = e.codigoSoporte())
            }
            when (LimpiezaCuentaRegistro.limpiar(cuentaCreada, ruc)) {
                LimpiezaCuentaRegistro.Resultado.EXPEDIENTE_VIVO -> {
                    FirebaseAuth.getInstance().signOut()
                    return RegistroAltaFarmaciaResultado.Fallo(RegistroIncidenteTipo.SOLICITUD_YA_GUARDADA)
                }
                LimpiezaCuentaRegistro.Resultado.DESCONOCIDO, LimpiezaCuentaRegistro.Resultado.BORRADO_FALLIDO -> {
                    val tipo = when (e) {
                        is FirebaseNetworkException -> RegistroIncidenteTipo.SIN_INTERNET
                        is FirebaseFirestoreException ->
                            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) RegistroIncidenteTipo.SIN_INTERNET else RegistroIncidenteTipo.ERROR_BASE_DATOS
                        else -> RegistroIncidenteTipo.ERROR_BASE_DATOS
                    }
                    return RegistroAltaFarmaciaResultado.Fallo(
                        tipo,
                        customMensaje = "No pudimos confirmar si tu expediente se guardó. " +
                            "No crees otra cuenta: revisa tu internet y toca Reintentar, " +
                            "o entra con tu correo y usa Completar mi registro.",
                        codigo = e.codigoSoporte()
                    )
                }
                else -> Unit
            }
            val incidente = mapearFalloRegistro(e)
            return RegistroAltaFarmaciaResultado.Fallo(incidente, codigo = e.codigoSoporte())
        }
    }

    private suspend fun guardarEnFirestoreConTransaccion(state: RegistroFarmaciaUiState, authUid: String) {
        val comando = RegistroComando.desde(state.paso1, state.paso2.planSeleccionado)
        EscritorExpedienteRegistro.guardar(comando, authUid)
    }

    /** Un solo lugar que traduce un fallo del envío a su aviso (F1). */
    private fun mapearFalloRegistro(e: Exception): RegistroIncidenteTipo = when (e) {
        is FirebaseAuthUserCollisionException -> RegistroIncidenteTipo.CORREO_EXISTENTE
        is RucDuplicadoException -> RegistroIncidenteTipo.RUC_EXISTENTE
        is RucDuplicadoEnColaException -> RegistroIncidenteTipo.RUC_DUPLICADO_EN_COLA
        is PlanNoDisponibleException -> RegistroIncidenteTipo.PLAN_NO_DISPONIBLE
        is FirebaseNetworkException -> RegistroIncidenteTipo.SIN_INTERNET
        is FirebaseFirestoreException -> {
            if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE) RegistroIncidenteTipo.SIN_INTERNET
            else RegistroIncidenteTipo.ERROR_DESCONOCIDO
        }
        else -> RegistroIncidenteTipo.ERROR_DESCONOCIDO
    }
}
