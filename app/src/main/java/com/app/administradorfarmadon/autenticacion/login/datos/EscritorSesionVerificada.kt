package com.app.administradorfarmadon.autenticacion.login.datos

import android.content.Context
import android.util.Log
import com.app.administradorfarmadon.autenticacion.datos.AuthPaths
import com.app.administradorfarmadon.autenticacion.listanegra.datos.esFallaConexion
import com.app.administradorfarmadon.autenticacion.login.modelo.ResultadoVerificacionPostLogin
import com.app.administradorfarmadon.compartido.PersistenceResilience
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.organizacion.datos.PaisNacionalRepository
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

/**
 * Único escritor canónico de sesión verificada (R21, R25: Single Source of Truth).
 *
 * Responsabilidades bajo el Modelo Padre-Hijos (R25):
 * - Consolida en una sola operación atómica y consistente todos los parámetros esenciales de la sesión:
 *   identidad del usuario, rol verificado, tenant (clienteId), sede efectiva, moneda operativa y
 *   configuración fiscal nacional.
 * - Evita ramas o estados huérfanos entre SharedPreferences, la configuración nacional y los subsistemas.
 * - Es el único punto de entrada de datos hacia [SessionManager] tras confirmar el acceso en el servidor.
 *
 * @param firestore Instancia de [FirebaseFirestore] para lecturas directas contra el servidor.
 */
class EscritorSesionVerificada(
    private val firestore: FirebaseFirestore
) {

    private val TAG = "EscritorSesionVerificada"

    suspend fun guardar(
        context: Context,
        uid: String,
        resultado: ResultadoVerificacionPostLogin.Ok
    ) {
        SessionManager.guardarSesion(
            context = context,
            id = uid,
            nombre = resultado.nombre,
            rolUsuario = resultado.rol,
            tenantId = resultado.clienteId,
            sedeId = resultado.sucursalId,
            sedeNombre = resultado.sucursalNombre
        )
        SessionManager.email = resultado.email

        try {
            // Moneda, país e impuestos salen del contrato: se leen del servidor
            // con reintentos de red (F3), para que la sesión nazca completa.
            val clienteDoc = PersistenceResilience.conReintentos(isRecoverable = { esFallaConexion(it) }) {
                AuthPaths.clientes(firestore).document(resultado.clienteId).get(Source.SERVER).await()
            }
            val codigo = clienteDoc.getString("monedaOperativa")?.trim()?.takeIf { it.isNotBlank() }
            val simbolo = clienteDoc.getString("simboloMoneda")?.trim()?.takeIf { it.isNotBlank() }
            if (codigo != null) SessionManager.monedaCodigo = codigo
            if (simbolo != null) SessionManager.monedaSimbolo = simbolo

            val pais = clienteDoc.getString("pais")?.trim()?.uppercase()?.takeIf { it.isNotBlank() }
            if (pais != null) SessionManager.paisIso = pais

            val impCod = clienteDoc.getString("impuestoCodigo")?.trim()?.takeIf { it.isNotBlank() }
            val impTasa = (clienteDoc.get("impuestoTasa") as? Number)?.toDouble()
            if (impCod != null && impTasa != null && impTasa >= 0) {
                SessionManager.guardarPaisFiscal(
                    iso = pais ?: SessionManager.paisIso,
                    version = clienteDoc.getLong("paisVersion") ?: 0L,
                    impCodigo = impCod,
                    impTasa = impTasa,
                    impIncluido = clienteDoc.getBoolean("impuestoIncluido") ?: true
                )
            }

            try {
                val isoPub = pais ?: SessionManager.paisIso
                val pub = PaisNacionalRepository().obtenerPais(isoPub)
                ConfigNacional.actualizar(pub, confirmadaAusencia = (pub == null))
                val zonaPub = pub?.zonaHorariaId?.trim().orEmpty()
                if (zonaPub.isNotBlank()) {
                    SessionManager.zonaHorariaId = zonaPub
                }
            } catch (_: Exception) {
                ConfigNacional.actualizar(ConfigNacional.pais, confirmadaAusencia = false)
            }
        } catch (e: Exception) {
            Log.e(
                TAG,
                "[LOGIN] No se pudo leer la moneda del cliente (${resultado.clienteId}). Se conserva '${SessionManager.monedaCodigo}'.",
                e
            )
        }
    }
}
