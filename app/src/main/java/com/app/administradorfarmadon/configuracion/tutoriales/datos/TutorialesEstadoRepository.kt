package com.app.administradorfarmadon.configuracion.tutoriales.datos

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.configuracion.metodospago.datos.MetodosPagoRepository
import com.app.administradorfarmadon.configuracion.pos.datos.PosConfigRepository
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.datos.ImpresionPrefs
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.EstadoImpresoraTerminal
import com.app.administradorfarmadon.configuracion.tutoriales.modelo.EstadoOperativoFarmacia
import com.app.administradorfarmadon.configuracion.usuarios.datos.HerramientasPlanResolver
import com.app.administradorfarmadon.configuracion.usuarios.datos.HerramientasPlanResueltas
import com.app.administradorfarmadon.facturacion.configuracion.datos.FacturacionConfigRepository
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.logica.esDeJornadaAnterior
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/**
 * Fuente única de datos para el Centro de Tutoriales (R1 · R5 · R8 · R35).
 *
 * Reutiliza las puertas canónicas existentes para resolver las herramientas del plan
 * y observar en tiempo real qué pasos operativos ya completó la farmacia/sede.
 */
class TutorialesEstadoRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "TutorialesEstadoRepo"
    }

    private val herramientasResolver = HerramientasPlanResolver(db)
    private val facturacionRepo = FacturacionConfigRepository(db)
    private val metodosRepo = MetodosPagoRepository(db)
    private val posConfigRepo = PosConfigRepository(db)
    private val cajaRepo = CajaRepository(db)

    /**
     * Observa en vivo las herramientas habilitadas por el plan contratado (catálogo × contrato).
     */
    fun observarHerramientasDelPlan(farmaciaId: String): Flow<HerramientasPlanResueltas> =
        herramientasResolver.observarHerramientasDelPlan(farmaciaId)

    /**
     * Combina las señales en vivo de preparación de la sede y farmacia sin inventar datos.
     */
    fun observarEstadoOperativo(
        farmaciaId: String,
        sucursalId: String,
        nombreSede: String
    ): Flow<EstadoOperativoFarmacia> {
        if (farmaciaId.isBlank()) {
            return flowOf(EstadoOperativoFarmacia(nombreSede = nombreSede))
        }

        val sede = sucursalId.ifBlank { "principal" }

        val emisorFlow = facturacionRepo.observarEmisor(farmaciaId, sede)
            .catch { err ->
                Log.w(TAG, "Sin lectura de emisor en tutoriales: ${err.message}")
                emit(null)
            }

        val metodosFlow = metodosRepo.observarMetodosPago(sede)
            .catch { err ->
                Log.w(TAG, "Sin lectura de métodos de pago en tutoriales: ${err.message}")
                emit(emptyList())
            }

        val posConfigFlow = posConfigRepo.observar(sede)
            .catch { err ->
                Log.w(TAG, "Sin lectura de reglas POS en tutoriales: ${err.message}")
                emit(
                    com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig(
                        farmaciaId = farmaciaId,
                        sucursalId = sede,
                        existeEnServidor = false,
                        esBorrador = true
                    )
                )
            }

        val cajaFlow = cajaRepo.observarEstadoCaja()
            .catch { err ->
                Log.w(TAG, "Sin lectura de caja en tutoriales: ${err.message}")
                emit(com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja())
            }

        val productosFlow = observarTieneProductos(farmaciaId, sede)
        val equipoFlow = observarTieneEquipo(farmaciaId)
        val impresoraFlow: Flow<EstadoImpresoraTerminal> = ImpresionPrefs.estadoFlow

        val bloqueNegocio = combine(emisorFlow, metodosFlow, posConfigFlow) { emisor, metodos, posCfg ->
            Triple(emisor, metodos.count { it.activa }, posCfg.estaVigente)
        }

        val bloqueOperacion = combine(cajaFlow, productosFlow, equipoFlow, impresoraFlow) { caja, hayProd, hayEquipo, impresora ->
            QuadOperativo(
                cajaAbierta = caja.estado == CajaSesion.ESTADO_ABIERTA,
                cajaPendienteAnterior = caja.esDeJornadaAnterior(),
                tieneProductos = hayProd,
                tieneEquipo = hayEquipo,
                impresora = impresora
            )
        }

        return combine(bloqueNegocio, bloqueOperacion) { (emisor, metodosCount, posPersonalizado), op ->
            EstadoOperativoFarmacia(
                nombreSede = nombreSede,
                emisorCompleto = emisor?.estaCompleta == true,
                emisorFaltantes = emisor?.camposFaltantes().orEmpty(),
                metodosPagoActivosCount = metodosCount,
                posConfigPersonalizado = posPersonalizado,
                impresoraConfigurada = op.impresora.tieneImpresoraAsignada,
                nombreImpresora = op.impresora.nombre,
                tieneProductosEnSede = op.tieneProductos,
                tieneColaboradoresAdicionales = op.tieneEquipo,
                cajaAbiertaHoy = op.cajaAbierta && !op.cajaPendienteAnterior,
                cajaPendienteCierreAnterior = op.cajaPendienteAnterior
            )
        }
    }

    /** Verifica con lectura acotada (`limit(1)`) si la sede ya tiene al menos un producto. */
    private fun observarTieneProductos(farmaciaId: String, sucursalId: String): Flow<Boolean> = callbackFlow {
        val reg = FarmadonPaths.inventario(db, farmaciaId, sucursalId)
            .limit(1)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Error verificando productos en sede: ${err.message}")
                    trySend(false)
                    return@addSnapshotListener
                }
                trySend(snap != null && !snap.isEmpty)
            }
        awaitClose { reg.remove() }
    }

    /** Verifica con lectura acotada (`limit(2)`) si ya existe más de una cuenta en la farmacia. */
    private fun observarTieneEquipo(farmaciaId: String): Flow<Boolean> = callbackFlow {
        val reg = FarmadonPaths.usuarios(db, farmaciaId)
            .limit(2)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(TAG, "Error verificando colaboradores: ${err.message}")
                    trySend(false)
                    return@addSnapshotListener
                }
                trySend((snap?.size() ?: 0) > 1)
            }
        awaitClose { reg.remove() }
    }

    private data class QuadOperativo(
        val cajaAbierta: Boolean,
        val cajaPendienteAnterior: Boolean,
        val tieneProductos: Boolean,
        val tieneEquipo: Boolean,
        val impresora: EstadoImpresoraTerminal
    )
}
