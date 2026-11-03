package com.app.administradorfarmadon.compras.datos.handlers

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.OperacionComprasContrato
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.logica.FacturaContrato
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Handler especializado para MarcarRevisionFactura (R1, R3, R14).
 * Registra quién vio la diferencia de una factura y cuándo, para sacarla
 * de pendientes. No cambia deuda, pagos ni mercadería: solo la marca.
 */
internal object RevisionFacturaHandler {

    suspend fun ejecutar(
        db: FirebaseFirestore,
        cmd: ComandoOperacionCompras.MarcarRevisionFactura,
        huella: String
    ): ResultadoOperacionFinanciera {
        if (cmd.facturaId.isBlank()) {
            return ResultadoOperacionFinanciera.ErrorPermanente(
                IllegalArgumentException("La factura no tiene identificador."),
                "La factura no tiene identificador."
            )
        }

        val docRef = FarmadonPaths.comprasFacturas(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.facturaId)
        val opRef = FarmadonPaths.operacionesCompras(db, cmd.farmaciaId, cmd.sucursalId).document(cmd.operacionId)

        val zona = ZonaComercial.horaria()
        val ahoraMs = HoraServidor.ahoraMs()
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US).apply { timeZone = zona }
        val fechaLegible = sdf.format(Date(ahoraMs))

        val revisionData = FacturaContrato.revisionFactura(
            revisadoPorNombre = cmd.usuarioNombre,
            revisadoPorEmail = cmd.usuarioEmail,
            fechaLegible = fechaLegible,
            fechaMs = ahoraMs
        )
        val journalData = OperacionComprasContrato.asientoJournal(
            tipoOperacion = "MARCAR_REVISION_FACTURA",
            operacionId = cmd.operacionId,
            farmaciaId = cmd.farmaciaId,
            sucursalId = cmd.sucursalId,
            usuarioEmail = cmd.usuarioEmail,
            usuarioNombre = cmd.usuarioNombre,
            huella = huella,
            fechaMs = ahoraMs,
            fechaLegible = fechaLegible,
            datosAdicionales = mapOf(
                "facturaId" to cmd.facturaId
            )
        )

        return try {
            db.runTransaction { tx ->
                val opSnap = tx.get(opRef)
                if (opSnap.exists()) {
                    val huellaOp = opSnap.getString("huella").orEmpty()
                    return@runTransaction if (huellaOp == huella) {
                        ResultadoOperacionFinanciera.YaAplicada("La revisión ya estaba registrada; no se aplicó de nuevo.")
                    } else {
                        ResultadoOperacionFinanciera.Conflicto("Existe una operación con el mismo ID '${cmd.operacionId}' pero distinto contenido.")
                    }
                }

                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("La factura no existe.")
                val fact = FacturaCompraRepository.mapear(snap)
                    ?: throw IllegalStateException("No se pudo leer la factura.")
                if (fact.esAnulada) throw IllegalStateException("No se puede revisar: esta factura fue anulada.")

                tx.update(
                    docRef,
                    mapOf(
                        "revision" to revisionData,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )
                tx.set(opRef, journalData)

                ResultadoOperacionFinanciera.Aplicada("Diferencia marcada como revisada.")
            }.await()
        } catch (e: Exception) {
            ClasificadorErrorFirestore.clasificar(
                e = e,
                mensajeFallbackPermanente = "Error al marcar la revisión."
            )
        }
    }
}
