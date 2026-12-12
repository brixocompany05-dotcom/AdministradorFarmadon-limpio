package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

/**
 * Utilidades compartidas internas para las puertas de escritura del asistente de inventario.
 */
internal object AccionesAuditorComun {

    suspend fun cargarProductoYLote(
        firestore: FirebaseFirestore,
        productId: String,
        loteNumero: String,
        preferirDisponible: Boolean = false
    ): Triple<String, MoldeProductos, LoteProducto>? {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) return null
        val snap = FarmadonPaths.inventario(firestore, clienteId, sucursalId)
            .document(productId)
            .get()
            .await()
        if (!snap.exists()) return null
        val molde = ProductoParser.parseToMolde(snap) ?: return null
        val lote = when {
            loteNumero.isNotBlank() ->
                molde.lotes.values.firstOrNull { it.numero.equals(loteNumero.trim(), ignoreCase = true) }
            preferirDisponible ->
                molde.lotes.values.firstOrNull { it.cantidad > 0.001 }
            else ->
                molde.lotes.values.firstOrNull { it.cantidadBloqueada > 0.001 }
                    ?: molde.lotes.values.firstOrNull { it.cantidad > 0.001 }
        } ?: return null
        return Triple(clienteId, molde, lote)
    }

    /**
     * ID de operación idempotente del asistente: si la propuesta trae un
     * ticket estable (mismo mensaje + mismo contenido), el reintento por
     * corte de red o reapertura del chat responde "ya aplicada" sin mover
     * stock dos veces (las puertas canónicas deduplican por este ID). Sin
     * ticket estable se genera uno nuevo al azar (comportamiento legado).
     */
    fun idOperacion(prefijo: String, productId: String, loteNumero: String, estable: String): String {
        val base = "${prefijo}_${productId}_${loteNumero}"
        return if (estable.isNotBlank()) {
            val limpio = estable.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
            "${base}_$limpio"
        } else {
            "${base}_${java.util.UUID.randomUUID()}"
        }
    }

    fun mapearResultadoFinanciero(
        res: ResultadoOperacionFinanciera,
        fallbackError: String
    ): Result<Unit> = when (res) {
        is ResultadoOperacionFinanciera.Aplicada,
        is ResultadoOperacionFinanciera.YaAplicada -> Result.success(Unit)
        is ResultadoOperacionFinanciera.Conflicto ->
            Result.failure(IllegalStateException(res.motivo))
        is ResultadoOperacionFinanciera.ErrorPermanente ->
            Result.failure(res.error)
        is ResultadoOperacionFinanciera.ErrorReintentable ->
            Result.failure(res.error)
        is ResultadoOperacionFinanciera.Pendiente ->
            Result.failure(IllegalStateException(res.mensaje.ifBlank { "Operación en proceso de confirmación." }))
        is ResultadoOperacionFinanciera.Desconocido ->
            Result.failure(IllegalStateException(res.motivo.ifBlank { fallbackError }))
        is ResultadoOperacionFinanciera.Cancelada ->
            Result.failure(IllegalStateException(res.motivo.ifBlank { "Operación cancelada." }))
    }
}
