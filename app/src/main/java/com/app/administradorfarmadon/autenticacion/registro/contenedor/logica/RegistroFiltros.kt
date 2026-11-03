package com.app.administradorfarmadon.autenticacion.registro.contenedor.logica

import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.listanegra.datos.ListaNegraRepository
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.compartido.codigoSoporte
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.ESTADOS_SOLICITUD_ACTIVA
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.LectorPlanRegistro
import com.app.administradorfarmadon.autenticacion.registro.contenedor.datos.RegistroIncidenteTipo
import com.app.administradorfarmadon.base_datos.PlanSuscripcion
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.sha256
import com.app.administradorfarmadon.compartido.normalizarDocumento
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

sealed class FiltroRegistroResultado {
    data object PASA : FiltroRegistroResultado()
    data class FALLA(
        val mensaje: String,
        val tipo: RegistroIncidenteTipo? = null,
        val esTemporal: Boolean = false
    ) : FiltroRegistroResultado()
}

object RegistroFiltros {

    /**
     * Revisa, en orden y contra el servidor, los cuatro motivos que impiden
     * registrar un RUC: ya es cliente, ya tiene solicitud viva, está
     * restringido o el plan elegido ya no está disponible. Corta en el primer
     * motivo encontrado. Es un aviso previo para la persona; la escritura
     * vuelve a comprobar todo dentro de su transacción.
     *
     * @param db    base de datos de la central.
     * @param ruc   documento del postulante (se normaliza aquí).
     * @param email correo del postulante (se normaliza aquí).
     * @param plan  plan elegido, si el paso ya lo tiene.
     * @return PASA si nada bloquea, o FALLA con el motivo y su tipo de aviso.
     */
    suspend fun verificar(
        db: FirebaseFirestore,
        ruc: String,
        email: String,
        plan: PlanSuscripcion?
    ): FiltroRegistroResultado {
        val rucLimpio = ruc.normalizarDocumento()
        val emailLimpio = email.trim().lowercase()
        if (rucLimpio.isBlank()) {
            return FiltroRegistroResultado.FALLA(
                "Ingresa un RUC/DNI válido para continuar.",
                tipo = RegistroIncidenteTipo.ERROR_BASE_DATOS
            )
        }

        // FILTRO 1 · ¿Ya es cliente?
        // La verdad real: el documento de negocio farmacias/{RUC} que BrixoPanel
        // crea al aprobar. Cero tarjetas intermedias: un dato, una ruta.
        val farmaciaDoc = try {
            FarmadonPaths.farmacia(db, rucLimpio).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }
        if (farmaciaDoc != null && farmaciaDoc.exists()) {
            return FiltroRegistroResultado.FALLA(
                "Este RUC ya está registrado en el sistema.",
                tipo = RegistroIncidenteTipo.RUC_EXISTENTE
            )
        }

        // FILTRO 2 · ¿Ya envió una solicitud y sigue EN PROCESO?
        // Bloquea los tres estados vivos: un reenvío durante la revisión
        // borraría la custodia del agente. "rechazada" SÍ permite reintento.
        val solDoc = try {
            AuthPaths.solicitudes(db).document(rucLimpio).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }
        if (solDoc != null && solDoc.exists() && solDoc.getString("estado") in ESTADOS_SOLICITUD_ACTIVA) {
            return FiltroRegistroResultado.FALLA(
                "Este RUC ya tiene una solicitud en proceso. Espera la revisión de BRIXO.",
                tipo = RegistroIncidenteTipo.RUC_DUPLICADO_EN_COLA
            )
        }

        // FILTRO 3 · ¿Está en la lista negra?
        val restRuc = try {
            AuthPaths.existeRestringido(db).document(rucLimpio).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }
        val restEmail = try {
            AuthPaths.existeRestringido(db).document(emailLimpio.sha256()).get(Source.SERVER).await()
        } catch (e: FirebaseFirestoreException) {
            if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
        }
        if ((restRuc != null && restRuc.exists()) || (restEmail != null && restEmail.exists())) {
        	val motivo = try {
        		ListaNegraRepository.consultar(db, rucLimpio, emailLimpio)?.getString("motivo")
        	} catch (e: Exception) {
        		return FiltroRegistroResultado.FALLA(
        			"No pudimos verificar la lista de bloqueados. Código para soporte: ${e.codigoSoporte()}.",
        			tipo = if (esFallaConexion(e)) RegistroIncidenteTipo.SIN_INTERNET else RegistroIncidenteTipo.ERROR_BASE_DATOS
        		)
        	}

        	return FiltroRegistroResultado.FALLA(
        		"Este RUC/correo está restringido. ${motivo ?: "Sin motivo registrado."}",
        		tipo = RegistroIncidenteTipo.USUARIO_BANEADO
        	)
        }

        // FILTRO 4 · ¿El plan elegido sigue activo?
        if (plan != null && plan.id.isNotBlank()) {
            val planDoc = try {
                EcosistemaPaths.planes(db).document(plan.id).get(Source.SERVER).await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
            }
            if (planDoc != null && !LectorPlanRegistro.estaVivo(planDoc)) {
                return FiltroRegistroResultado.FALLA(
                    "El plan seleccionado ya no está disponible. Elige otro.",
                    tipo = RegistroIncidenteTipo.PLAN_NO_DISPONIBLE
                )
            }
        }

        return FiltroRegistroResultado.PASA
    }
}
