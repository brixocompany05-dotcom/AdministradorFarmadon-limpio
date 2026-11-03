package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.LectorPlanRegistro
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.compartido.codigoSoporte
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Avisos tempranos del registro: revisan RUC y plan contra la central antes
 * de enviar, para que la persona corrija a tiempo. Un aviso informa, no
 * bloquea: el envío decide con la verdad del momento.
 */
class GestorAvisosRegistro(
    private val scope: CoroutineScope,
    private val leer: () -> RegistroFarmaciaUiState,
    private val actualizar: ((RegistroFarmaciaUiState) -> RegistroFarmaciaUiState) -> Unit
) {

    fun verificarTemprano(ruc: String) {
        scope.launch {
            try {
                val db = FarmadonFirestore.db
                val rucTrim = ruc.normalizarDocumento()
                if (rucTrim.isBlank()) {
                    actualizar { it.copy(paso2 = it.paso2.copy(aviso = null)) }
                    return@launch
                }
                val emailLower = leer().paso1.email.trim().lowercase()
                val resultado = RegistroFiltros.verificar(db, rucTrim, emailLower, null)
                val aviso: String? = when (resultado) {
                    is FiltroRegistroResultado.FALLA -> resultado.mensaje
                    FiltroRegistroResultado.PASA -> null
                }
                actualizar { it.copy(paso2 = it.paso2.copy(aviso = aviso)) }
            } catch (e: Exception) {
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    actualizar { it.copy(paso2 = it.paso2.copy(aviso = null)) }
                } else {
                    val mensaje = mapearErrorAviso(e)
                    actualizar { it.copy(paso2 = it.paso2.copy(aviso = mensaje)) }
                }
            }
        }
    }

    fun verificarPlan(plan: PlanSuscripcion) {
        if (plan.id.isBlank()) return
        scope.launch {
            try {
                // Verificación ACOTADA al plan: el RUC/correo ya fue validado al
                // entrar al paso (aviso temprano). Re-ejecutar el pipeline completo
                // aquí mostraba errores ajenos ("Atención con el RUC") al solo
                // tocar una tarjeta.
                val vivo = LectorPlanRegistro.planVivo(FarmadonFirestore.db, plan.id)
                if (!vivo) {
                    actualizar { cs ->
                        // Suelta la selección: un plan muerto no puede seguir elegible.
                        cs.copy(
                            paso2 = cs.paso2.copy(
                                aviso = "El plan seleccionado ya no está disponible. Elige otro.",
                                planSeleccionado = null
                            )
                        )
                    }
                }
            } catch (e: Exception) {
                if (e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    actualizar { it.copy(paso2 = it.paso2.copy(aviso = null)) }
                } else {
                    val mensaje = mapearErrorAviso(e)
                    actualizar { it.copy(paso2 = it.paso2.copy(aviso = mensaje)) }
                }
            }
        }
    }

    /** Texto del aviso para un fallo de lectura del catálogo. */
    fun avisoParaError(e: Throwable): String = mapearErrorAviso(e)

    private fun mapearErrorAviso(e: Throwable): String {
        return when {
            e is FirebaseNetworkException -> "No hay internet. Revisá tu conexión para poder verificar los datos."
            e is FirebaseFirestoreException && e.code in listOf(
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
            ) -> "El servidor no responde. Intentá de nuevo en unos segundos."
            e is FirebaseFirestoreException && e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED -> "Error de permisos. Contactá a soporte."
            else -> "No pudimos verificar los datos. Código para soporte: ${e.codigoSoporte()}."
        }
    }
}
