package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.ZonaComercial
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Calendar

/** Foto de caja y comprobantes de hoy, solo lectura (sin tocar dinero). */
data class ResumenCajaHoy(
    /** Hay al menos un turno abierto HOY (apertura de hoy, estado ABIERTA). */
    val cajaAbiertaHoy: Boolean,
    /** Cajeros con turno abierto hoy (puede haber varios a la vez). */
    val nombresHoy: List<String>,
    /** Cajeros con turno abierto de un día anterior SIN cerrar (vencidos). */
    val nombresSinCerrar: List<String>,
    /** Ventas de hoy: turnos abiertos hoy + turnos ya cerrados hoy. */
    val totalVentasHoy: Double,
    val cantidadVentasHoy: Int,
    /** Efectivo que debería haber SOLO en los turnos abiertos de hoy. */
    val efectivoEsperado: Double,
    val faltantesEmitir: Int,
    val rechazados: Int
)

/**
 * Lee la caja de hoy con las MISMAS fuentes que el POS: los punteros vivos
 * por cajero (`caja_sesiones/actual_*`, con el efectivo esperado ya calculado
 * por la contabilidad de caja) y la bandeja fiscal de la sede. Sin listeners
 * nuevos: lecturas puntuales con timeout (R1/R35).
 *
 * Reglas anti-invención:
 * - Un turno con `estado != ABIERTA` jamás cuenta como abierto.
 * - Un turno abierto de un día anterior NO es la caja de hoy: se reporta
 *   aparte como «sin cerrar» y NO suma a las ventas ni al efectivo de hoy.
 * - Sin turnos abiertos hoy, se dice tal cual; no se fabrica ningún turno.
 */
class InvestigadorCajaDatos(
    private val firestore: FirebaseFirestore = FarmadonFirestore.db
) {
    /**
     * @param incluirFacturacion false cuando la persona no tiene el módulo
     *   de Facturación: la bandeja fiscal ni se consulta.
     */
    suspend fun cargarResumenHoy(
        incluirFacturacion: Boolean = true
    ): ResumenCajaHoy? = withContext(Dispatchers.IO) {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank()) return@withContext null

        val inicioHoy = inicioHoyMs()
        val repo = CajaRepository(firestore)
        val col = FarmadonPaths.sucursal(firestore, clienteId, sucursalId).collection("caja_sesiones")

        // 1) Punteros ABIERTOS (hoy o vencidos sin cerrar), de TODOS los cajeros.
        val abiertos = runCatching {
            col.whereEqualTo("estado", CajaSesion.ESTADO_ABIERTA).get().await()
        }.getOrNull()?.documents.orEmpty()
            .filter { it.id.startsWith("actual") }
            .mapNotNull { repo.parseEstadoCaja(it.data) }
            .filter { it.estado == CajaSesion.ESTADO_ABIERTA }

        val deHoy = abiertos.filter { it.aperturaMs >= inicioHoy }
        val vencidos = abiertos.filter { it.aperturaMs < inicioHoy }

        // 2) Punteros ya cerrados hoy (sus ventas sí ocurrieron hoy).
        val cerradosHoy = runCatching {
            col.whereGreaterThanOrEqualTo("aperturaMs", inicioHoy).get().await()
        }.getOrNull()?.documents.orEmpty()
            .filter { it.id.startsWith("actual") }
            .mapNotNull { repo.parseEstadoCaja(it.data) }
            .filter { it.estado == CajaSesion.ESTADO_CERRADA && it.aperturaMs >= inicioHoy }

        // 3) Comprobantes de hoy: pendientes de emitir y rechazados.
        // Sin el módulo de Facturación asignado, ni se consulta la bandeja.
        var faltantes = 0
        var rechazados = 0
        if (incluirFacturacion) runCatching {
            val snap = FarmadonPaths.facturacionDocumentos(firestore, clienteId)
                .whereEqualTo("sucursalId", sucursalId)
                .whereGreaterThanOrEqualTo("fechaMs", inicioHoy)
                .get()
                .await()
            for (doc in snap.documents) {
                if (!doc.getString("reemplazadoPorDocId").isNullOrBlank()) continue
                val est = doc.getString("estadoEnvio").orEmpty()
                val quemado = doc.getBoolean("numeroQuemado") ?: false
                when {
                    quemado || est == "RECHAZADO" -> rechazados++
                    est == "PENDIENTE" -> faltantes++
                }
            }
        }

        ResumenCajaHoy(
            cajaAbiertaHoy = deHoy.isNotEmpty(),
            nombresHoy = deHoy.map { it.abiertoPorNombre.ifBlank { it.cajeroId } }
                .filter { it.isNotBlank() }.distinct(),
            nombresSinCerrar = vencidos.map { it.abiertoPorNombre.ifBlank { it.cajeroId } }
                .filter { it.isNotBlank() }.distinct(),
            totalVentasHoy = deHoy.sumOf { it.totalVentas } + cerradosHoy.sumOf { it.totalVentas },
            cantidadVentasHoy = deHoy.sumOf { it.cantidadVentas } + cerradosHoy.sumOf { it.cantidadVentas },
            efectivoEsperado = deHoy.sumOf { it.efectivoEsperado },
            faltantesEmitir = faltantes,
            rechazados = rechazados
        )
    }

    private fun inicioHoyMs(): Long {
        val cal = Calendar.getInstance(ZonaComercial.horaria())
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}
