package com.app.administradorfarmadon.clientes.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.clientes.logica.ClienteFormularioReglas
import com.app.administradorfarmadon.clientes.logica.FidelizacionReglas
import com.app.administradorfarmadon.clientes.modelo.ClienteFarmacia
import com.app.administradorfarmadon.clientes.modelo.FidelizacionConfig
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.ConfigNacional
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.organizacion.datos.CatalogoPaises
import com.app.administradorfarmadon.ventas.compartido.datos.VentasRepository
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * REPOSITORIO DEL DIRECTORIO DE CLIENTES (R1/R3/R8).
 *
 * El directorio pertenece a la farmacia (todas las sucursales comparten la ficha del cliente).
 * La clave del documento es su número de documento oficial (DNI o RUC), imposibilitando
 * duplicaciones transaccionales desde múltiples terminales.
 */
class ClientesRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db,
    private val ventasRepository: VentasRepository = VentasRepository()
) {
    companion object {
        private const val TAG = "ClientesRepository"
    }

    private fun farmaciaId(): String? = SessionManager.clienteIdGarantizado.takeIf { it.isNotBlank() }

    /**
     * Observa en vivo la lista completa de clientes del directorio de la farmacia.
     */
    fun observarClientes(): Flow<List<ClienteFarmacia>> = callbackFlow {
        val fId = farmaciaId() ?: run {
            close(IllegalStateException("No hay sesión de farmacia activa."))
            return@callbackFlow
        }
        val ref = FarmadonPaths.clientesDirectorio(db, fId)
        val listener = ref.addSnapshotListener { snap, err ->
            if (err != null) {
                Log.e(TAG, "Error escuchando clientes: ${err.message}", err)
                cerrarPorErrorEscucha(err)
                return@addSnapshotListener
            }
            val lista = snap?.documents?.mapNotNull { doc ->
                parseCliente(doc.id, doc.data)
            }?.sortedBy { it.nombre } ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    /**
     * Consulta el total veraz de clientes registrados en Firestore mediante una agregación de servidor (R8/R12).
     */
    suspend fun obtenerTotalClientes(): Int {
        val fId = farmaciaId() ?: return 0
        return try {
            FarmadonPaths.clientesDirectorio(db, fId)
                .count().get(com.google.firebase.firestore.AggregateSource.SERVER).await().count.toInt()
        } catch (e: Exception) {
            Log.e(TAG, "Error consultando total global de clientes: ${e.message}", e)
            0
        }
    }

    /**
     * Busca un cliente directamente por su DNI o RUC (búsqueda puntual por llave).
     */
    suspend fun buscarClientePorDocumento(numeroDocumento: String): Result<ClienteFarmacia?> {
        val fId = farmaciaId() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val paisCli = runCatching { SessionManager.paisIso }.getOrDefault("")
        val docLimpio = CatalogoPaises.normalizarDocumento(paisCli, numeroDocumento).trim()
            .ifBlank { numeroDocumento.trim() }
        if (docLimpio.isBlank()) return Result.success(null)

        return try {
            val col = FarmadonPaths.clientesDirectorio(db, fId)
            val snap = col.document(docLimpio).get().await()
            if (snap.exists()) {
                Result.success(parseCliente(snap.id, snap.data))
            } else {
                val porCampo = col.whereEqualTo("numeroDocumento", docLimpio).limit(1).get().await()
                val docEncontrado = porCampo.documents.firstOrNull()
                if (docEncontrado != null) {
                    Result.success(parseCliente(docEncontrado.id, docEncontrado.data))
                } else {
                    Result.success(null)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error buscando cliente por documento: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Guarda o edita un cliente en transacción atómica evitando duplicados y pérdida de puntos.
     *
     * @param permitirLimpiarOpcionales true cuando la edición viene de CRM (guarda tal cual los opcionales);
     * false cuando viene desde POS para no borrar teléfono/notas previos.
     * @param idOriginal ID del documento en Firestore al editar (vacío cuando es alta nueva).
     */
    suspend fun guardarCliente(
        cliente: ClienteFarmacia,
        permitirLimpiarOpcionales: Boolean = false,
        idOriginal: String = ""
    ): Result<ClienteFarmacia> {
        val fId = farmaciaId() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))

        val paisCli = runCatching { SessionManager.paisIso }.getOrDefault("")
        val validacion = ClienteFormularioReglas.validar(
            tipoDocumento = cliente.tipoDocumento,
            numeroDocumento = cliente.numeroDocumento,
            nombre = cliente.nombre,
            telefono = if (permitirLimpiarOpcionales) cliente.telefono else "",
            paisIso = paisCli
        )
        if (!validacion.esValido) {
            return Result.failure(IllegalArgumentException(validacion.mensajePendiente ?: "Revisa los datos del cliente."))
        }

        val tipo = validacion.tipoDocumentoNormalizado
        val num = validacion.numeroDocumentoLimpio
        val nombre = validacion.nombreLimpio
        val telFinal = if (permitirLimpiarOpcionales) {
            validacion.telefonoLimpio
        } else {
            CatalogoPaises.telefonoSinPrefijo(paisCli, cliente.telefono).filter { it.isDigit() }
        }
        val docId = num
        val originalLimpio = idOriginal.trim()
        val ahoraMs = HoraServidor.ahoraMs()

        return try {
            val col = FarmadonPaths.clientesDirectorio(db, fId)
            val newRef = col.document(docId)
            val cambioIdentificador = originalLimpio.isNotBlank() && originalLimpio != docId
            val oldRef = if (cambioIdentificador) col.document(originalLimpio) else null

            val resultadoFinal = db.runTransaction { tx ->
                val newSnap = tx.get(newRef)
                val oldSnap = if (oldRef != null) tx.get(oldRef) else null

                // Alta nueva: bloquea sobrescribir silenciosamente un cliente existente.
                if (originalLimpio.isBlank() && permitirLimpiarOpcionales && newSnap.exists()) {
                    val nomExistente = extraerCampoTexto(newSnap.data, "nombre", "razonSocial", "nombreCompleto")
                        .ifBlank { docId }
                    throw IllegalStateException("Ya existe un cliente registrado con $tipo $num ($nomExistente). Búscalo en la lista para editarlo.")
                }

                // Cambio de documento al editar: jamás fusiona sobre otro cliente ajeno.
                if (cambioIdentificador && newSnap.exists()) {
                    val nomAjeno = extraerCampoTexto(newSnap.data, "nombre", "razonSocial", "nombreCompleto")
                        .ifBlank { docId }
                    throw IllegalStateException("El documento $tipo $num ya pertenece a otro cliente ($nomAjeno).")
                }

                val snapFuente = when {
                    cambioIdentificador && oldSnap?.exists() == true -> oldSnap
                    newSnap.exists() -> newSnap
                    else -> null
                }

                val creadoPorBase = cliente.creadoPor.trim().ifBlank {
                    snapFuente?.getString("creadoPor")?.trim().orEmpty()
                }.ifBlank { SessionManager.nombreUsuario }

                val fechaMsBase = when {
                    cliente.fechaMs > 0L -> cliente.fechaMs
                    else -> (snapFuente?.getLong("fechaMs") ?: 0L).takeIf { it > 0L } ?: ahoraMs
                }

                val data = mutableMapOf<String, Any>(
                    "id" to docId,
                    "tipoDocumento" to tipo,
                    "numeroDocumento" to num,
                    "nombre" to nombre,
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "creadoPor" to creadoPorBase,
                    "fechaMs" to fechaMsBase
                )

                if (permitirLimpiarOpcionales || telFinal.isNotBlank()) {
                    data["telefono"] = telFinal
                }
                if (permitirLimpiarOpcionales || cliente.direccion.isNotBlank()) {
                    data["direccion"] = cliente.direccion.trim()
                }
                if (permitirLimpiarOpcionales || cliente.notas.isNotBlank()) {
                    data["notas"] = cliente.notas.trim()
                }

                val puntosPreservados = (snapFuente?.getLong("puntos") ?: cliente.puntos).coerceAtLeast(0L)
                val acumPreservados = (snapFuente?.getLong("puntosAcumuladosHistoricos") ?: cliente.puntosAcumuladosHistoricos).coerceAtLeast(0L)
                val canjPreservados = (snapFuente?.getLong("puntosCanjeadosHistoricos") ?: cliente.puntosCanjeadosHistoricos).coerceAtLeast(0L)
                val versionPreservada = snapFuente?.getLong("fidelizacionVersion") ?: cliente.fidelizacionVersion

                if (snapFuente != null || puntosPreservados > 0L || acumPreservados > 0L) {
                    data["puntos"] = puntosPreservados
                    data["puntosAcumuladosHistoricos"] = acumPreservados
                    data["puntosCanjeadosHistoricos"] = canjPreservados
                    data["fidelizacionVersion"] = versionPreservada
                }

                tx.set(newRef, data, SetOptions.merge())
                if (oldRef != null && oldSnap?.exists() == true) {
                    tx.delete(oldRef)
                }

                val telResult = if (permitirLimpiarOpcionales || telFinal.isNotBlank()) telFinal
                else extraerCampoTexto(snapFuente?.data, "telefono", "celular", "whatsapp", "telefonoWhatsapp")
                val dirResult = if (permitirLimpiarOpcionales || cliente.direccion.isNotBlank()) cliente.direccion.trim()
                else extraerCampoTexto(snapFuente?.data, "direccion", "domicilio", "direccionFiscal")
                val notasResult = if (permitirLimpiarOpcionales || cliente.notas.isNotBlank()) cliente.notas.trim()
                else extraerCampoTexto(snapFuente?.data, "notas", "observaciones", "nota")

                cliente.copy(
                    id = docId,
                    tipoDocumento = tipo,
                    numeroDocumento = num,
                    nombre = nombre,
                    telefono = telResult,
                    direccion = dirResult,
                    notas = notasResult,
                    creadoPor = creadoPorBase,
                    fechaMs = fechaMsBase,
                    puntos = puntosPreservados,
                    puntosAcumuladosHistoricos = acumPreservados,
                    puntosCanjeadosHistoricos = canjPreservados,
                    fidelizacionVersion = versionPreservada
                )
            }.await()

            Result.success(resultadoFinal)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando cliente: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Lee la configuración vigente de puntos de fidelización de la farmacia. */
    suspend fun obtenerConfigFidelizacion(): Result<FidelizacionConfig> {
        val fId = farmaciaId() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        return try {
            val snap = FarmadonPaths.farmacia(db, fId).get().await()
            val config = FidelizacionReglas.fromMap(snap.get("fidelizacion") as? Map<*, *>)
            SessionManager.actualizarFidelizacionConfig(config)
            Result.success(config)
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo config de fidelización: ${e.message}", e)
            Result.failure(e)
        }
    }

    /** Guarda las reglas de puntos de fidelización a nivel de farmacia (merge seguro). */
    suspend fun guardarConfigFidelizacion(config: FidelizacionConfig): Result<FidelizacionConfig> {
        val fId = farmaciaId() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (config.montoPorPunto <= 0.0 || config.puntosMinimosCanje <= 0L || config.valorCanjePorPunto <= 0.0) {
            return Result.failure(IllegalArgumentException("Todos los valores del programa de puntos deben ser mayores a cero."))
        }
        return try {
            val ahoraMs = HoraServidor.ahoraMs()
            val usuario = SessionManager.nombreUsuario
            val limpia = config.copy(
                actualizadoPor = usuario,
                actualizadoEnMs = ahoraMs
            )
            FarmadonPaths.farmacia(db, fId)
                .set(
                    mapOf("fidelizacion" to FidelizacionReglas.toMap(limpia, usuario, ahoraMs)),
                    SetOptions.merge()
                )
                .await()
            SessionManager.actualizarFidelizacionConfig(limpia)
            Result.success(limpia)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando config de fidelización: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Elimina un cliente del directorio.
     */
    suspend fun eliminarCliente(clienteId: String): Result<Unit> {
        val fId = farmaciaId() ?: return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (clienteId.isBlank()) return Result.failure(IllegalArgumentException("ID de cliente no válido."))

        return try {
            FarmadonPaths.clientesDirectorio(db, fId).document(clienteId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error eliminando cliente: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Ventas recientes de la sede activa (ventana de [dias] días) para derivar
     * reposiciones habituales de «Avisar hoy». Lectura puntual paginada por
     * fecha de servidor; relanza el fallo para que la pantalla lo declare.
     */
    suspend fun obtenerVentasRecientesSede(dias: Int = 120): List<Venta> {
        val fId = farmaciaId() ?: return emptyList()
        val sId = SessionManager.sucursalIdEfectiva
        if (sId.isBlank()) return emptyList()
        return try {
            val desdeMs = HoraServidor.ahoraMs() - dias.toLong() * 86_400_000L
            val resultado = mutableListOf<Venta>()
            var ultimo: com.google.firebase.firestore.DocumentSnapshot? = null
            var paginas = 0
            while (paginas < 20) {
                var q = FarmadonPaths.ventas(db, fId, sId)
                    .orderBy(
                        "fechaHoraMs",
                        com.google.firebase.firestore.Query.Direction.DESCENDING
                    )
                    .limit(500L)
                if (ultimo != null) q = q.startAfter(ultimo)
                val snap = q.get().await()
                if (snap.isEmpty) break
                for (doc in snap.documents) {
                    val venta = ventasRepository.parseVenta(doc.id, doc.data) ?: continue
                    if (venta.fechaHoraMs >= desdeMs) resultado.add(venta)
                }
                if (snap.size() < 500) break
                ultimo = snap.documents.last()
                if ((ultimo.data?.get("fechaHoraMs") as? Number)?.toLong()?.let { it < desdeMs } == true) break
                paginas++
            }
            resultado
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Error obteniendo ventas recientes: ${e.message}", e)
            throw e
        }
    }

    /**
     * Observa el historial de compras efectuadas por el cliente en la sucursal actual.
     */
    fun observarHistorialVentas(clienteId: String): Flow<List<Venta>> {
        return ventasRepository.observarHistorialCliente(clienteId)
    }

    private fun parseCliente(id: String, data: Map<String, Any>?): ClienteFarmacia? {
        if (data == null) return null
        return try {
            val paisCli = runCatching { SessionManager.paisIso }.getOrDefault("")
            val numRaw = extraerCampoTexto(data, "numeroDocumento", "documento", "dni", "ruc")
                .ifBlank { id }
            val numNorm = CatalogoPaises.normalizarDocumento(paisCli, numRaw).ifBlank { numRaw }
            val tipoRaw = extraerCampoTexto(data, "tipoDocumento", "tipoDoc").uppercase()
            val tipoNorm = when {
                tipoRaw.isNotBlank() && tipoRaw != "NINGUNO" -> tipoRaw
                numNorm.isNotBlank() -> ConfigNacional.tipoPorLongitud(numNorm, paisCli)
                    ?: CatalogoPaises.tipoSugerido(paisCli, numNorm)
                else -> "DNI"
            }

            ClienteFarmacia(
                id = id,
                tipoDocumento = tipoNorm,
                numeroDocumento = numNorm,
                nombre = extraerCampoTexto(data, "nombre", "razonSocial", "nombreCompleto"),
                telefono = extraerCampoTexto(data, "telefono", "celular", "whatsapp", "telefonoWhatsapp"),
                direccion = extraerCampoTexto(data, "direccion", "domicilio", "direccionFiscal"),
                notas = extraerCampoTexto(data, "notas", "observaciones", "nota"),
                creadoPor = extraerCampoTexto(data, "creadoPor"),
                fechaMs = (data["fechaMs"] as? Number)?.toLong() ?: 0L,
                puntos = ((data["puntos"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                puntosAcumuladosHistoricos = ((data["puntosAcumuladosHistoricos"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                puntosCanjeadosHistoricos = ((data["puntosCanjeadosHistoricos"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                fidelizacionVersion = (data["fidelizacionVersion"] as? Number)?.toLong() ?: 0L
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando cliente $id: ${e.message}", e)
            null
        }
    }

    private fun extraerCampoTexto(data: Map<String, Any>?, vararg llaves: String): String {
        if (data == null) return ""
        for (k in llaves) {
            val v = data[k] ?: continue
            val s = when (v) {
                is String -> v.trim()
                is Number -> v.toLong().toString()
                else -> ""
            }
            if (s.isNotBlank()) return s
        }
        return ""
    }
}
