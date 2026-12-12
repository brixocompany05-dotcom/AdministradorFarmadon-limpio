package com.app.administradorfarmadon.analitica_reportes.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.PuertaMultisede
import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.SucursalInfo
import com.app.administradorfarmadon.ventas.compartido.datos.CajaRepository
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.modelo.FacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.ventas.compartido.datos.CuentaCorrienteRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.CajaSesion
import com.app.administradorfarmadon.ventas.compartido.modelo.CuentaCorriente
import com.app.administradorfarmadon.ventas.compartido.modelo.DevolucionVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.EstadoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.MovimientoCaja
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.app.administradorfarmadon.configuracion.metodospago.modelo.InstanciaPago
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Repositorio exclusivo de lectura para el módulo Analítica (R1/R4/R8/R19/R25).
 *
 * R1: Consulta estrictamente dentro de farmaciaId (tenant) y sucursalId.
 * R8: Verdad vigente vía listeners (callbackFlow) para datos vivos (hoy, caja activa)
 *     y consultas puntuales (.get()) en rangos históricos.
 * R10/R11: Cero serverTimestamp en arrays, Firebase gestiona reconexión.
 * R19/F6: Cero fallos mudos; las excepciones de Firestore se propagan para honestidad del consolidado.
 * R25: Consolidación gobernada por modelos inmutables y fuente única de verdad.
 */
class AnaliticaRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val ventasRepo: VentasRepository = VentasRepository(),
    private val cajaRepo: CajaRepository = CajaRepository()
) {
    companion object {
        private const val TAG = "AnaliticaRepository"
    }

    /**
     * Escucha en vivo de las ventas del día de hoy para la sede seleccionada (R8).
     * Usa query de 1 solo campo ("diaClave").
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param diaHoy Clave del día en formato YYYY-MM-DD.
     * @return [Flow] reactivo con la lista de [Venta] registradas hoy.
     */
    fun observarVentasHoy(farmaciaId: String, sucursalId: String, diaHoy: String): Flow<List<Venta>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || diaHoy.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            .whereEqualTo("diaClave", diaHoy)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando ventas hoy ($diaHoy): ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val ventas = snapshot.documents.mapNotNull { doc ->
                    ventasRepo.parseVenta(doc.id, doc.data)
                }
                trySend(ventas)
            } else {
                trySend(emptyList())
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Helper para paginar consultas de Firestore en lotes de 500 hasta agotar resultados (R8/R13).
     * Previene recortes silenciosos de datos cuando una colección tiene miles de registros.
     */
    private suspend fun agotarConsultaPaginada(
        queryBase: Query,
        tamanioLote: Long = 500L
    ): List<DocumentSnapshot> {
        val docs = mutableListOf<DocumentSnapshot>()
        var ultimo: DocumentSnapshot? = null
        var continuar = true

        while (continuar) {
            var q = queryBase.limit(tamanioLote)
            if (ultimo != null) {
                q = q.startAfter(ultimo)
            }
            val snap = q.get().await()
            if (snap.isEmpty) {
                continuar = false
            } else {
                docs.addAll(snap.documents)
                if (snap.size() < tamanioLote) {
                    continuar = false
                } else {
                    ultimo = snap.documents.last()
                }
            }
        }
        return docs
    }

    /**
     * Consulta histórica de ventas para un período (R8/R13).
     * Los días se leen EN PARALELO (misma verdad, tiempo del más lento, no la suma).
     * Falla rápido como antes: si un día falla, todo falla (cero verdades a medias).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param dias Lista de claves de días a consultar en formato YYYY-MM-DD.
     * @return Lista consolidada de [Venta] para los días especificados.
     * @throws Exception Si la consulta de algún día falla.
     */
    suspend fun obtenerVentasPeriodo(
        farmaciaId: String,
        sucursalId: String,
        dias: List<String>
    ): List<Venta> {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || dias.isEmpty()) return emptyList()

        val coleccion = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
        return coroutineScope {
            dias.map { dia ->
                async {
                    try {
                        val docs = agotarConsultaPaginada(coleccion.whereEqualTo("diaClave", dia))
                        docs.mapNotNull { doc ->
                            ventasRepo.parseVenta(doc.id, doc.data)
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "Error consultando ventas del día $dia: ${e.message}", e)
                        throw e
                    }
                }
            }.awaitAll().flatten()
        }
    }

    /**
     * Escucha en vivo de las devoluciones de hoy para la sede seleccionada (R8).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param diaHoy Clave del día en formato YYYY-MM-DD.
     * @return [Flow] reactivo con la lista de [DevolucionVenta] registradas hoy.
     */
    fun observarDevolucionesHoy(farmaciaId: String, sucursalId: String, diaHoy: String): Flow<List<DevolucionVenta>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || diaHoy.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)
            .whereEqualTo("diaClave", diaHoy)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando devoluciones hoy ($diaHoy): ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot != null) {
                val devs = snapshot.documents.mapNotNull { doc ->
                    ventasRepo.parseDevolucion(doc.id, doc.data)
                }
                trySend(devs)
            } else {
                trySend(emptyList())
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Consulta histórica de devoluciones en un período (R8).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param dias Lista de claves de días a consultar.
     * @param inicioMs Timestamp inicial en milisegundos.
     * @param finMs Timestamp final en milisegundos.
     * @return Lista consolidada de [DevolucionVenta] sin duplicados.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerDevolucionesPeriodo(
        farmaciaId: String,
        sucursalId: String,
        dias: List<String>,
        inicioMs: Long,
        finMs: Long
    ): List<DevolucionVenta> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()

        val coleccion = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId)

        // Día × día + rango fechaMs EN PARALELO (misma unión por id, mismo fallo rápido).
        return coroutineScope {
            val porDia = if (dias.isNotEmpty()) {
                dias.map { dia ->
                    async {
                        try {
                            val docs = agotarConsultaPaginada(coleccion.whereEqualTo("diaClave", dia))
                            docs.mapNotNull { doc ->
                                ventasRepo.parseDevolucion(doc.id, doc.data)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error en lectura diaClave de devoluciones ($dia): ${e.message}", e)
                            throw e
                        }
                    }
                }
            } else emptyList()

            val porRango = if (inicioMs > 0 && finMs >= inicioMs) {
                // Complementaria por rango fechaMs: no pierde históricas sin diaClave.
                listOf(
                    async {
                        try {
                            val qFecha = coleccion
                                .whereGreaterThanOrEqualTo("fechaMs", inicioMs)
                                .whereLessThanOrEqualTo("fechaMs", finMs)
                                .orderBy("fechaMs")
                            val docs = agotarConsultaPaginada(qFecha)
                            docs.mapNotNull { doc ->
                                ventasRepo.parseDevolucion(doc.id, doc.data)
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error en lectura por rango fechaMs de devoluciones: ${e.message}", e)
                            throw e
                        }
                    }
                )
            } else emptyList()

            (porDia + porRango).awaitAll().flatten().associateBy { it.id }.values.toList()
        }
    }

    /**
     * Escucha en vivo de TODOS los punteros de turno vigentes de la sede (R1/R8/R13).
     *
     * Puntería corregida: el POS escribe el puntero del turno por cajero (`actual_<cajeroId>`,
     * o `actual` si el cajero no tiene ID). Leer el documento genérico `actual` dejaba a
     * Analítica ciega ante los turnos abiertos reales. Se escucha el rango de documentos
     * [actual .. actual\uFFFF] dentro de caja_sesiones (misma sede, R1) y se devuelven solo
     * los punteros ABIERTOS; el ViewModel los combina en un único estado de la sede.
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @return [Flow] reactivo con los [EstadoCaja] abiertos de la sede.
     */
    fun observarEstadoCaja(farmaciaId: String, sucursalId: String): Flow<List<EstadoCaja>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId)
            .whereGreaterThanOrEqualTo(FieldPath.documentId(), "actual")
            .whereLessThanOrEqualTo(FieldPath.documentId(), "actual\uffff")

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando punteros de caja: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            val punteros = snapshot?.documents
                ?.filter { it.id.startsWith("actual") }
                ?.mapNotNull { cajaRepo.parseEstadoCaja(it.data) }
                ?.filter { it.estado == CajaSesion.ESTADO_ABIERTA }
                ?: emptyList()

            trySend(punteros)
        }

        awaitClose { listener.remove() }
    }

    /**
     * Consulta puntual de los punteros de turno vigentes de la sede, combinados en un único
     * EstadoCaja agregado (R1/R13). Lanza la excepción real para que el ViewModel la declare
     * como fuente fallida (R3/R9: nunca devolver "caja cerrada" fingiendo que fue leído).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @return [EstadoCaja] combinado de los turnos abiertos de la sede.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerEstadoCajaPuntual(farmaciaId: String, sucursalId: String): EstadoCaja {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return EstadoCaja()
        return try {
            val snap = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId)
                .whereGreaterThanOrEqualTo(FieldPath.documentId(), "actual")
                .whereLessThanOrEqualTo(FieldPath.documentId(), "actual\uffff")
                .get()
                .await()
            val punteros = snap.documents
                .filter { it.id.startsWith("actual") }
                .mapNotNull { cajaRepo.parseEstadoCaja(it.data) }
                .filter { it.estado == CajaSesion.ESTADO_ABIERTA }
            AnaliticaCalculadora.combinarEstadosCaja(punteros)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo estado de caja puntual: ${e.message}", e)
            throw e
        }
    }

    /**
     * Escucha en vivo de los movimientos de la sesión de caja actual (R8).
     * Query de 1 solo campo: "cajaSesionId".
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param sesionId Identificador de la sesión de caja.
     * @return [Flow] reactivo con la lista de [MovimientoCaja].
     */
    fun observarCajaMovimientos(
        farmaciaId: String,
        sucursalId: String,
        sesionId: String
    ): Flow<List<MovimientoCaja>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || sesionId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }

        val ref = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId)
            .whereEqualTo("cajaSesionId", sesionId)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando caja_movimientos: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            val movs = snapshot?.documents?.mapNotNull { doc ->
                cajaRepo.parseMovimiento(doc.id, doc.data)
            } ?: emptyList()

            trySend(movs)
        }

        awaitClose { listener.remove() }
    }

    /**
     * Consulta histórica de movimientos de una sesión de caja específica (R8).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param sesionId Identificador de la sesión de caja.
     * @return Lista de [MovimientoCaja] de la sesión.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerCajaMovimientos(
        farmaciaId: String,
        sucursalId: String,
        sesionId: String
    ): List<MovimientoCaja> {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || sesionId.isBlank()) return emptyList()
        return try {
            val snap = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId)
                .whereEqualTo("cajaSesionId", sesionId)
                .get()
                .await()
            snap.documents.mapNotNull { doc -> cajaRepo.parseMovimiento(doc.id, doc.data) }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo movimientos de caja $sesionId: ${e.message}", e)
            throw e
        }
    }

    /**
     * Escucha en vivo el historial de turnos de caja para arqueos y auditoría financiera.
     *
     * @param limite Cantidad máxima de sesiones a escuchar en el stream.
     * @return [Flow] reactivo con la lista de [CajaSesion] más recientes.
     */
    fun observarHistorialSesionesCaja(limite: Int = 50): Flow<List<CajaSesion>> {
        return cajaRepo.observarHistorialSesiones(limite)
    }

    /**
     * Obtiene el historial de turnos de caja para reportes y auditoría contable (R8/R13/R19).
     * Consulta acotada en servidor por fecha descendente.
     * Si ocurre un error de Firestore o conectividad, re-lanza la excepción (R19 / F6)
     * para que la capa de consolidación declare la fuente como fallida honestamente.
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param limite Cantidad máxima de sesiones a recuperar.
     * @return Lista de [CajaSesion] registradas.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerHistorialSesionesCaja(farmaciaId: String, sucursalId: String, limite: Int = 50): List<CajaSesion> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val snap = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId)
                .orderBy("aperturaMs", Query.Direction.DESCENDING)
                .limit((limite + 1).toLong())
                .get().await()
            snap.documents.mapNotNull { doc ->
                // Excluir TODOS los punteros (doc 'actual' legacy y 'actual_<cajeroId>'):
                // el turno abierto entra una sola vez por su documento de sesión real;
                // el estado vivo del puntero se lee por la vía exclusiva de observarEstadoCaja (R13: cero doble conteo).
                if (doc.id.startsWith("actual")) null else cajaRepo.parseSesion(doc.id, doc.data)
            }.take(limite)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo historial de sesiones de caja: ${e.message}", e)
            throw e
        }
    }

    /**
     * Obtiene todas las sesiones de caja del período indicado para conciliación y estado financiero (R8/R13/R19).
     * Utiliza paginación por lotes en Firestore para soportar miles de turnos sin trabas ni pérdida de datos.
     * Re-lanza cualquier falla de lectura para evitar fallos mudos (R19 / F6).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param inicioMs Timestamp inicial en milisegundos.
     * @param finMs Timestamp final en milisegundos.
     * @return Lista de [CajaSesion] comprendidas en el rango temporal.
     * @throws Exception Si la consulta en Firestore falla.
     */
    suspend fun obtenerSesionesCajaPeriodo(
        farmaciaId: String,
        sucursalId: String,
        inicioMs: Long,
        finMs: Long
    ): List<CajaSesion> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val coleccion = FarmadonPaths.cajaSesiones(db, farmaciaId, sucursalId)
            val docs = if (inicioMs > 0L) {
                // Margen de 24 horas para capturar turnos nocturnos abiertos el día anterior que cerraron en el período
                val margenApertura = maxOf(0L, inicioMs - 86_400_000L)
                val q = coleccion
                    .whereGreaterThanOrEqualTo("aperturaMs", margenApertura)
                    .whereLessThanOrEqualTo("aperturaMs", finMs)
                agotarConsultaPaginada(q)
            } else {
                agotarConsultaPaginada(coleccion)
            }
            docs.mapNotNull { doc ->
                // Excluir TODOS los punteros ('actual' y 'actual_<cajeroId>'): si entraran, el turno
                // abierto se contaría DOS veces (documento de sesión + puntero) en el historial y en
                // el puntero de conciliación. El estado vivo se lee solo por observarEstadoCaja (R13).
                if (doc.id.startsWith("actual")) null else cajaRepo.parseSesion(doc.id, doc.data)
            }.filter { s ->
                val tiempoCorte = if (s.cierreMs > 0L) s.cierreMs else s.aperturaMs
                tiempoCorte in inicioMs..finMs
            }.sortedByDescending { it.aperturaMs }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo sesiones de caja del período: ${e.message}", e)
            throw e
        }
    }

    /**
     * Obtiene los movimientos de caja (ingresos, retiros) dentro del período indicado (R8/R13/R19).
     * Paginado en servidor por fecha. Re-lanza excepciones para honestidad del consolidado (R19 / F6).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param inicioMs Timestamp inicial en milisegundos.
     * @param finMs Timestamp final en milisegundos.
     * @return Lista de [MovimientoCaja] registrados en el rango temporal.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerMovimientosCajaPeriodo(
        farmaciaId: String,
        sucursalId: String,
        inicioMs: Long,
        finMs: Long
    ): List<MovimientoCaja> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val coleccion = FarmadonPaths.cajaMovimientos(db, farmaciaId, sucursalId)
            val docs = if (inicioMs > 0L) {
                val q = coleccion
                    .whereGreaterThanOrEqualTo("fechaMs", inicioMs)
                    .whereLessThanOrEqualTo("fechaMs", finMs)
                agotarConsultaPaginada(q)
            } else {
                agotarConsultaPaginada(coleccion)
            }
            docs.mapNotNull { doc ->
                cajaRepo.parseMovimiento(doc.id, doc.data)
            }.filter { m ->
                m.fechaMs in inicioMs..finMs
            }.sortedByDescending { it.fechaMs }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo movimientos de caja del período: ${e.message}", e)
            throw e
        }
    }

    /**
     * Cuentas de fiado con deuda viva en la sede EN VISTA (ver ≠ operar, R1):
     * usa los ids explícitos de Analítica, jamás la sede de la sesión del POS.
     * Colección inexistente = vacío real (el fiado nunca se activó aquí).
     */
    suspend fun obtenerCuentasConDeuda(
        farmaciaId: String,
        sucursalId: String
    ): List<CuentaCorriente> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val coleccion = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                .collection("cuentas_corriente")
            val docs = agotarConsultaPaginada(
                coleccion.whereGreaterThan("saldoCentimos", 0L)
            )
            docs.map { doc -> CuentaCorrienteRepository.mapearCuenta(doc.id, doc.data) }
                .filter { it.saldoCentimos > 0L }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo cuentas por cobrar: ${e.message}", e)
            throw e
        }
    }

    /**
     * Consulta de documentos fiscales emitidos en la farmacia (R1/R8/F2).
     * Aplica filtro por rango de fechas [inicioMs..finMs] directamente en Firestore para evitar
     * escanear comprobantes históricos innecesarios, y filtra en memoria por la sucursal activa.
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal (o vacío si se procesan todas).
     * @param inicioMs Timestamp inicial en milisegundos.
     * @param finMs Timestamp final en milisegundos.
     * @return Lista de [FacturacionDocumento] emitidos en el período.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerFacturacionDocumentos(
        farmaciaId: String,
        sucursalId: String,
        inicioMs: Long,
        finMs: Long
    ): List<FacturacionDocumento> {
        if (farmaciaId.isBlank()) return emptyList()
        return try {
            val coleccion = FarmadonPaths.facturacionDocumentos(db, farmaciaId)
            val q = if (inicioMs > 0L && finMs >= inicioMs) {
                coleccion
                    .whereGreaterThanOrEqualTo("fechaMs", inicioMs)
                    .whereLessThanOrEqualTo("fechaMs", finMs)
                    .orderBy("fechaMs", Query.Direction.DESCENDING)
            } else {
                coleccion.orderBy("fechaMs", Query.Direction.DESCENDING)
            }
            val docs = agotarConsultaPaginada(q)

            docs.mapNotNull { doc ->
                val d = doc.data ?: return@mapNotNull null
                FacturacionDocumento(
                    id = doc.id,
                    tipo = d["tipo"] as? String ?: "BOLETA",
                    serie = d["serie"] as? String ?: "",
                    correlativo = (d["correlativo"] as? Number)?.toLong() ?: 0L,
                    numeroCompleto = d["numeroCompleto"] as? String ?: "",
                    clienteTipoDoc = d["clienteTipoDoc"] as? String ?: "NINGUNO",
                    clienteNumeroDoc = d["clienteNumeroDoc"] as? String ?: "",
                    clienteNombre = d["clienteNombre"] as? String ?: "Consumidor Final",
                    ventaId = d["ventaId"] as? String ?: "",
                    devolucionId = d["devolucionId"] as? String ?: "",
                    sucursalId = d["sucursalId"] as? String ?: "",
                    total = (d["total"] as? Number)?.toDouble() ?: 0.0,
                    estadoEnvio = d["estadoEnvio"] as? String ?: FacturacionDocumento.ESTADO_PENDIENTE,
                    fechaMs = (d["fechaMs"] as? Number)?.toLong() ?: 0L,
                    motivo = d["motivo"] as? String ?: "",
                    moduloOrigen = d["moduloOrigen"] as? String ?: "POS",
                    xmlUrl = d["xmlUrl"] as? String ?: "",
                    cdrUrl = d["cdrUrl"] as? String ?: "",
                    pdfUrl = d["pdfUrl"] as? String ?: ""
                )
            }.filter { doc ->
                (doc.sucursalId.isBlank() || doc.sucursalId == sucursalId) &&
                    (inicioMs <= 0L || doc.fechaMs in inicioMs..finMs)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando facturacion_documentos: ${e.message}", e)
            throw e
        }
    }

    /**
     * Consulta si el plan comercial activo del negocio autoriza la consolidación multi-sede (R5/R5.1).
     * Centraliza el llamado a [PuertaMultisede] para que la capa de presentación (ViewModel)
     * no dependa directamente de [FirebaseFirestore].
     *
     * @param farmaciaId Identificador canónico del negocio.
     * @return `true` si el plan permite multi-sede; `false` si es mono-sede o no autorizado.
     */
    suspend fun planPermiteMultiSede(farmaciaId: String): Boolean {
        return PuertaMultisede.planPermiteMultiSede(db, farmaciaId)
    }

    /**
     * Busca ventas por número visible (ej: B001-000042) para drill-down dentro de la sede seleccionada (R1).
     * Consulta directamente en la colección de la sede en vista (FarmadonPaths.ventas) garantizando
     * aislamiento total sin depender de la sesión activa en SessionManager.
     *
     * @param farmaciaId Identificador canónico del negocio.
     * @param sucursalId Identificador de la sucursal o sede consultada.
     * @param texto Correlativo, serie o número completo del comprobante buscado.
     * @return [Result] con el listado de ventas encontradas ordenadas cronológicamente descendente.
     */
    suspend fun buscarVentaPorNumero(
        farmaciaId: String,
        sucursalId: String,
        texto: String
    ): Result<List<Venta>> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalArgumentException("farmaciaId y sucursalId son obligatorios."))
        }
        val queryLimpia = texto.trim().uppercase()
        if (queryLimpia.isBlank()) return Result.success(emptyList())

        return try {
            val col = FarmadonPaths.ventas(db, farmaciaId, sucursalId)
            val resultados = mutableMapOf<String, Venta>()

            // 1. Búsqueda exacta por numeroCompleto
            val porNumeroCompleto = col.whereEqualTo("numeroCompleto", queryLimpia).get().await()
            for (doc in porNumeroCompleto.documents) {
                ventasRepo.parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
            }

            // 2. Búsqueda flexible formato SERIE-CORRELATIVO (ej: B001-121, b001-000121, B001-000042)
            val matchSerieCorr = Regex("^([A-Z0-9]+)-0*(\\d+)$").matchEntire(queryLimpia)
            if (matchSerieCorr != null) {
                val serieBuscada = matchSerieCorr.groupValues[1]
                val corrLong = matchSerieCorr.groupValues[2].toLongOrNull()
                if (corrLong != null) {
                    val porCorrelativo = col.whereEqualTo("correlativo", corrLong).get().await()
                    for (doc in porCorrelativo.documents) {
                        val serieDoc = doc.getString("serie")?.trim()?.uppercase() ?: ""
                        if (serieDoc == serieBuscada) {
                            ventasRepo.parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
                        }
                    }
                }
            }

            // 3. Si son solo dígitos (con o sin ceros a la izquierda: 121, 000121, #121)
            val correlativoLong = queryLimpia.removePrefix("#").trim().toLongOrNull()
            if (correlativoLong != null) {
                val porCorrelativo = col.whereEqualTo("correlativo", correlativoLong).get().await()
                for (doc in porCorrelativo.documents) {
                    ventasRepo.parseVenta(doc.id, doc.data)?.let { resultados[it.id] = it }
                }
            }

            val lista = resultados.values.sortedByDescending { it.fechaHoraMs }
            Result.success(lista)
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando venta en sede $sucursalId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Sobrecarga de transición para retrocompatibilidad mientras la capa de presentación
     * adopta los identificadores de sede explícitos (R1).
     *
     * @param texto Correlativo, serie o número de comprobante.
     * @return [Result] con las ventas encontradas.
     */
    @Deprecated("Usar buscarVentaPorNumero(farmaciaId, sucursalId, texto) para garantizar aislamiento R1.")
    suspend fun buscarVentaPorNumero(texto: String): Result<List<Venta>> {
        return ventasRepo.buscarVentaPorNumero(texto)
    }

    /**
     * Lee una venta puntual vinculada para drill-down e inspección detallada (R1/R8).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param ventaId Identificador de documento de la venta.
     * @return [Venta] encontrada o `null` si no existe o hubo error de lectura.
     */
    suspend fun obtenerVentaVinculada(farmaciaId: String, sucursalId: String, ventaId: String): Venta? {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || ventaId.isBlank()) return null
        return try {
            val snap = FarmadonPaths.ventas(db, farmaciaId, sucursalId).document(ventaId).get().await()
            ventasRepo.parseVenta(snap.id, snap.data)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo venta vinculada $ventaId: ${e.message}", e)
            null
        }
    }

    /**
     * Lee una devolución puntual vinculada para drill-down e inspección detallada (R1/R8).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param devolucionId Identificador de documento de la devolución.
     * @return [DevolucionVenta] encontrada o `null` si no existe o hubo error de lectura.
     */
    suspend fun obtenerDevolucionVinculada(farmaciaId: String, sucursalId: String, devolucionId: String): DevolucionVenta? {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || devolucionId.isBlank()) return null
        return try {
            val snap = FarmadonPaths.devoluciones(db, farmaciaId, sucursalId).document(devolucionId).get().await()
            ventasRepo.parseDevolucion(snap.id, snap.data)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo devolucion vinculada $devolucionId: ${e.message}", e)
            null
        }
    }

    /**
     * Obtiene el catálogo de inventario de la sede para métricas de quiebres e inmovilizados (R1).
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @return Lista de productos [MoldeProductos] activos en la sede.
     * @throws Exception Si la lectura de inventario falla.
     */
    suspend fun obtenerInventarioSede(farmaciaId: String, sucursalId: String): List<MoldeProductos> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val docs = agotarConsultaPaginada(FarmadonPaths.inventario(db, farmaciaId, sucursalId))
            docs.mapNotNull { com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser.parseToMolde(it) }
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando inventario para analítica: ${e.message}", e)
            throw e
        }
    }

    /**
     * Filtra y mapea un documento de compra verificando validez comercial y coherencia temporal (R3/F2).
     * Descarta compras sin fecha comprobable (fechaDocMs <= 0L) para evitar filtraciones silenciosas.
     */
    private fun filtrarYMapearFactura(
        doc: com.google.firebase.firestore.DocumentSnapshot,
        inicioMs: Long,
        finMs: Long,
        sdf1: java.text.SimpleDateFormat,
        sdf2: java.text.SimpleDateFormat
    ): FacturaCompra? {
        val id = doc.id
        val numFactura = doc.getString("numeroFactura") ?: doc.getString("numero") ?: id
        if (numFactura.startsWith("S/C") || numFactura.equals("AJUSTE", ignoreCase = true)) {
            return null
        }
        val estado = doc.getString("estadoPago") ?: "PENDIENTE"
        if (estado.equals("ANULADA", ignoreCase = true) || estado.equals("CANCELADA", ignoreCase = true)) {
            return null
        }

        // Filtrar estrictamente por fecha del período seleccionado (Fecha comercial de emisión o recepción)
        val fEmision = (doc.get("fechaEmision") as? String) ?: (doc.get("fecha") as? String) ?: ""
        val fReg = (doc.get("fechaRegistro") as? String) ?: (doc.get("fechaRecepcion") as? String) ?: ""
        val d1 = try { if (fEmision.isNotBlank()) (if (fEmision.contains("-")) sdf2.parse(fEmision) else sdf1.parse(fEmision))?.time else null } catch (_: Exception) { null }
        val d2 = try { if (fReg.isNotBlank()) (if (fReg.contains("-")) sdf2.parse(fReg) else sdf1.parse(fReg))?.time else null } catch (_: Exception) { null }
        val tsCreado = doc.getTimestamp("creadoEl")?.toDate()?.time
        val fechaDocMs: Long = d1 ?: d2 ?: tsCreado ?: 0L

        // Tratamiento robusto: descartar compras sin fecha válida (R3/F2: cero facturas huérfanas en cualquier período)
        if (fechaDocMs <= 0L) {
            return null
        }

        if (inicioMs > 0L && finMs >= inicioMs) {
            if (fechaDocMs !in inicioMs..finMs) {
                return null
            }
        }

        return FacturaCompraRepository.mapear(doc)
    }

    /**
     * Obtiene las facturas de compra de la sede (R1) filtradas por el período solicitado.
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param inicioMs Timestamp inicial en milisegundos (0L para no limitar inicio).
     * @param finMs Timestamp final en milisegundos (0L para no limitar fin).
     * @return Lista de [FacturaCompra] válidas del período.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerComprasPeriodo(
        farmaciaId: String,
        sucursalId: String,
        inicioMs: Long = 0L,
        finMs: Long = 0L
    ): List<FacturaCompra> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val docs = agotarConsultaPaginada(FarmadonPaths.comprasFacturas(db, farmaciaId, sucursalId))
            val sdf1 = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).apply { timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }
            val sdf2 = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }

            docs.mapNotNull { doc ->
                filtrarYMapearFactura(doc, inicioMs, finMs, sdf1, sdf2)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando compras para analítica: ${e.message}", e)
            throw e
        }
    }

    /**
     * Escucha viva en tiempo real de compras del período seleccionado (R8 Verdad Vigente).
     * Toda inserción, edición, abono o anulación en Firestore se emite de inmediato.
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @param inicioMs Timestamp inicial en milisegundos.
     * @param finMs Timestamp final en milisegundos.
     * @return [Flow] reactivo con las facturas [FacturaCompra] del período.
     */
    fun observarComprasPeriodo(
        farmaciaId: String,
        sucursalId: String,
        inicioMs: Long = 0L,
        finMs: Long = 0L
    ): Flow<List<FacturaCompra>> = callbackFlow {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val sdf1 = java.text.SimpleDateFormat("dd/MM/yyyy", java.util.Locale.US).apply { timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }
        val sdf2 = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = com.app.administradorfarmadon.compartido.logica.ZonaComercial.horaria() }

        val ref = FarmadonPaths.comprasFacturas(db, farmaciaId, sucursalId)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando compras en tiempo real: ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            val docs = snapshot?.documents ?: emptyList()
            val facturas = docs.mapNotNull { doc ->
                filtrarYMapearFactura(doc, inicioMs, finMs, sdf1, sdf2)
            }
            trySend(facturas)
        }

        awaitClose {
            listener.remove()
        }
    }

    /**
     * Obtiene el listado de todas las sucursales de la farmacia para selectores y consolidación (R1).
     *
     * @param farmaciaId Identificador canónico del negocio.
     * @return Lista de [SucursalInfo] con metadatos de las sucursales registradas.
     * @throws Exception Si la consulta en Firestore falla.
     */
    suspend fun obtenerSucursales(farmaciaId: String): List<SucursalInfo> {
        if (farmaciaId.isBlank()) return emptyList()
        return try {
            val snap = FarmadonPaths.sucursales(db, farmaciaId).get().await()
            snap.documents.mapNotNull { doc ->
                SucursalInfo(
                    id = doc.id,
                    nombre = doc.getString("nombre") ?: "Sede",
                    activa = doc.getBoolean("activa") ?: true,
                    esPrincipal = doc.getBoolean("esPrincipal") ?: false
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo sucursales para analítica: ${e.message}", e)
            throw e
        }
    }

    /**
     * Obtiene el contrato activo de métodos de pago configurados para la sede (R1).
     * Documento: catalogos/metodosPago -> instancias: { id: { farmaciaId, sucursalId, tipoId, activa, datos } }
     *
     * @param farmaciaId Identificador del negocio.
     * @param sucursalId Identificador de la sucursal.
     * @return Lista de [InstanciaPago] configuradas en la sede.
     * @throws Exception Si la lectura en Firestore falla.
     */
    suspend fun obtenerMetodosPagoConfigurados(
        farmaciaId: String,
        sucursalId: String
    ): List<InstanciaPago> {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return emptyList()
        return try {
            val docRef = FarmadonPaths.sucursal(db, farmaciaId, sucursalId)
                .collection("catalogos")
                .document("metodosPago")
            val snap = docRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val raw = (snap.get("instancias") as? Map<String, Any>) ?: emptyMap()
            raw.mapNotNull { (id, v) ->
                if (v is Map<*, *>) {
                    InstanciaPago(
                        id = id,
                        farmaciaId = (v["farmaciaId"] as? String) ?: farmaciaId,
                        sucursalId = (v["sucursalId"] as? String) ?: sucursalId,
                        tipoId = (v["tipoId"] as? String) ?: "",
                        activa = v["activa"] == true,
                        datos = (v["datos"] as? Map<*, *>)
                            ?.mapNotNull { (k, val_) -> (k as? String)?.let { it to (val_?.toString() ?: "") } }
                            ?.toMap() ?: emptyMap()
                    )
                } else null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo metodosPago de $sucursalId: ${e.message}", e)
            throw e
        }
    }

}
