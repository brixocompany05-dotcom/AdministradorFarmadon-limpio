package com.app.administradorfarmadon.autenticacion.registro.contenedor.datos

import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.compartido.datos.EcosistemaPaths
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import kotlinx.coroutines.tasks.await

/**
 * Puerta canónica de escritura del expediente (R5.1, R9, R25): todo el registro se
 * guarda aquí, en una sola transacción atómica multirrama (`runTransaction`).
 *
 * MANDA LA REGLA R25 (Modelo Padre-Hijos / SSOT / Cero Huérfanos):
 * La generación de los mapas para las colecciones `solicitudes`, `historial_tiempo_solicitudes`
 * y `usuarios_farmacia` se delega estrictamente al Contrato Padre Canónico [RegistroExpedienteContrato].
 * Al cambiar cualquier dato en el Padre inmutable, se actualiza en cascada para todos los hijos
 * en el mismo milisegundo, eliminando mapas dispersos a mano y estados huérfanos.
 *
 * Si la transacción falla en cualquier punto, ninguna rama escribe (R9: Todo-o-Nada).
 */
object EscritorExpedienteRegistro {

    /**
     * Guarda el expediente completo del postulante dentro de una transacción atómica:
     * o quedan la solicitud, el historial y la ficha del usuario con acceso inactivo (R21),
     * o no queda nada (R9, R25).
     *
     * @param comando datos ya validados del formulario.
     * @param authUid llave de la cuenta recién creada.
     * @throws RucDuplicadoException        el RUC ya es cliente.
     * @throws RucDuplicadoEnColaException  ya hay solicitud viva con ese RUC.
     * @throws PlanNoDisponibleException    el plan elegido ya no existe o fue apagado.
     */
    suspend fun guardar(comando: RegistroComando, authUid: String) {
        val db = FarmadonFirestore.db
        val rucLimpio = comando.ruc
        db.runTransaction { tx ->
            val farmaciaExistenteRef = FarmadonPaths.farmacias(db).document(rucLimpio)
            val farmaciaDoc = tx.get(farmaciaExistenteRef)
            if (farmaciaDoc.exists()) throw RucDuplicadoException()

            val solRef = AuthPaths.solicitudes(db).document(rucLimpio)
            if (comando.planId.isBlank()) throw PlanNoDisponibleException()
            val planRef = EcosistemaPaths.planes(db).document(comando.planId)
            val solDoc = tx.get(solRef)
            // Misma guarda que el FILTRO 2 (fuente única ESTADOS_SOLICITUD_ACTIVA):
            // los tres estados vivos bloquean el reenvío — un pisón borraría la
            // custodia del agente. "rechazada" pasa: reintento legítimo que
            // conserva la línea de tiempo de abajo.
            if (solDoc.exists() && solDoc.getString("estado") in ESTADOS_SOLICITUD_ACTIVA) {
                throw RucDuplicadoEnColaException()
            }
            // Reintento tras rechazo: el doc se rehace limpio, pero la línea de
            // tiempo ANTERIOR se conserva y se sella el reintento. BrixoPanel así
            // ve el contexto completo (por qué fue rechazado antes) al revisarlo.
            val lineaTiempoPrevia: List<*> = if (solDoc.exists()) {
                (solDoc.get("lineaTiempo") as? List<*>) ?: emptyList<Any>()
            } else emptyList<Any>()
            val planDoc = tx.get(planRef)
            if (!LectorPlanRegistro.estaVivo(planDoc)) {
                throw PlanNoDisponibleException()
            }
            // El precio y el nombre se leen de la central: aunque el catálogo
            // del teléfono diga otra cosa (draft viejo, price null), el expediente
            // queda con el valor vigente del plan (nadie paga un precio inventado).
            val precioPlanVigente = planDoc.getDouble("precioMensual")
                ?: throw PlanNoDisponibleException()
            val planNombreVigente = planDoc.getString("nombre")?.takeIf { it.isNotBlank() } ?: comando.planNombre

            // MODELO PADRE-HIJOS (R25):
            // Construcción centralizada de todas las ramas hijas desde el Contrato Padre inmutable.
            val paramsPadre = comando.aParametrosPadre(
                authUid = authUid,
                planNombreVigente = planNombreVigente,
                precioPlanVigente = precioPlanVigente,
                lineaTiempoPrevia = lineaTiempoPrevia
            )
            val paquete = RegistroExpedienteContrato.generarPaquete(paramsPadre)

            // 1. Escritura Rama Hija A: Expediente de Solicitud
            tx.set(solRef, paquete.solicitudMap)

            // 2. Escritura Rama Hija B: Historial / Auditoría de la Solicitud
            val historialRef = AuthPaths.historialTiempoSolicitudes(db).document()
            tx.set(historialRef, paquete.historialSolicitudMap)

            // 3. Escritura Rama Hija C: Ficha de Usuario Farmacia (R21: acceso inicial inactivo)
            tx.set(AuthPaths.usuariosFarmacia(db).document(authUid), paquete.usuarioFarmaciaMap)
        }.await()
    }
}

