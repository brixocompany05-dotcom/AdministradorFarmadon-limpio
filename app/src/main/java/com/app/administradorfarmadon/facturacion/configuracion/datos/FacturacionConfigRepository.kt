package com.app.administradorfarmadon.facturacion.configuracion.datos
import com.app.administradorfarmadon.compartido.datos.cerrarPorErrorEscucha

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.facturacion.configuracion.logica.TraductorErroresSunat
import com.app.administradorfarmadon.facturacion.datos.FacturacionContrato
import com.app.administradorfarmadon.facturacion.envio.datos.ApisunatClient
import com.app.administradorfarmadon.facturacion.envio.datos.ApisunatConfig
import com.app.administradorfarmadon.facturacion.envio.datos.ApisunatResultado
import com.app.administradorfarmadon.facturacion.envio.datos.FacturacionPayloadBuilder
import com.app.administradorfarmadon.ventas.compartido.modelo.FacturacionDocumento
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class FacturacionConfigRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "FacturacionConfigRepo"
        private const val APISUNAT_LAST_DOCUMENT_URL = ApisunatConfig.LAST_DOCUMENT_URL
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private fun esPrincipal(sucursalId: String): Boolean =
        sucursalId.isBlank() || sucursalId.equals("principal", ignoreCase = true)

    /**
     * El Emisor Fiscal (RUC, Razón Social, Apisunat) pertenece a toda la empresa (`farmaciaId`),
     * compartiéndose en todas sus sedes; cada sucursal conserva sus propias series y comprobantes (R1/R25).
     */
    private fun refEmisorSede(farmaciaId: String, @Suppress("UNUSED_PARAMETER") sucursalId: String): DocumentReference =
        FarmadonPaths.facturacionEmisor(db, farmaciaId)

    private fun refHistorialSede(farmaciaId: String, @Suppress("UNUSED_PARAMETER") sucursalId: String): CollectionReference =
        FarmadonPaths.facturacionEmisorHistorial(db, farmaciaId)

    private fun refEstadoActualSede(farmaciaId: String, @Suppress("UNUSED_PARAMETER") sucursalId: String): DocumentReference =
        FarmadonPaths.facturacionConfig(db, farmaciaId).document(FacturacionContrato.DOC_ESTADO_ACTUAL)

    /**
     * Escucha viva del emisor fiscal en sede principal (compatibilidad con callers sin sede explícita).
     */
    fun observarEmisor(farmaciaId: String): Flow<EmisorFiscal?> =
        observarEmisor(farmaciaId, "principal")

    /**
     * Escucha viva de los datos del emisor fiscal aislada por sucursal (R1, R8).
     */
    fun observarEmisor(farmaciaId: String, sucursalId: String): Flow<EmisorFiscal?> = callbackFlow {
        if (farmaciaId.isBlank()) {
            trySend(null)
            awaitClose {}
            return@callbackFlow
        }

        val ref = refEmisorSede(farmaciaId, sucursalId)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando emisor fiscal ($sucursalId): ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }

            if (snapshot != null && snapshot.exists()) {
                val data = snapshot.data ?: emptyMap<String, Any?>()
                val emisor = EmisorFiscal(
                    ruc = (data["ruc"] as? String)?.trim().orEmpty(),
                    razonSocial = (data["razonSocial"] as? String)?.trim().orEmpty(),
                    direccionFiscal = (data["direccionFiscal"] as? String)?.trim().orEmpty(),
                    personaId = (data["personaId"] as? String)?.trim().orEmpty(),
                    personaToken = (data["personaToken"] as? String)?.trim().orEmpty(),
                    modo = (data["modo"] as? String)?.trim()?.takeIf { it == EmisorFiscal.MODO_PRODUCCION } ?: EmisorFiscal.MODO_DESARROLLO,
                    verificadoOk = (data["verificadoOk"] as? Boolean) ?: false,
                    ultimoError = (data["ultimoError"] as? String)?.trim().orEmpty(),
                    actualizadoPor = (data["actualizadoPor"] as? String)?.trim().orEmpty(),
                    actualizadoEl = data["actualizadoEl"]
                )
                trySend(emisor)
            } else {
                trySend(null)
            }
        }

        awaitClose { listener.remove() }
    }

    /**
     * Obtiene una lectura puntual del emisor fiscal aislado por sede.
     */
    suspend fun obtenerEmisor(farmaciaId: String, sucursalId: String = "principal"): EmisorFiscal? {
        if (farmaciaId.isBlank()) return null
        val snap = refEmisorSede(farmaciaId, sucursalId).get().await()
        if (!snap.exists()) return null
        val data = snap.data ?: return null
        return EmisorFiscal(
            ruc = (data["ruc"] as? String)?.trim().orEmpty(),
            razonSocial = (data["razonSocial"] as? String)?.trim().orEmpty(),
            direccionFiscal = (data["direccionFiscal"] as? String)?.trim().orEmpty(),
            personaId = (data["personaId"] as? String)?.trim().orEmpty(),
            personaToken = (data["personaToken"] as? String)?.trim().orEmpty(),
            modo = (data["modo"] as? String)?.trim()?.takeIf { it == EmisorFiscal.MODO_PRODUCCION } ?: EmisorFiscal.MODO_DESARROLLO,
            verificadoOk = (data["verificadoOk"] as? Boolean) ?: false,
            ultimoError = (data["ultimoError"] as? String)?.trim().orEmpty(),
            actualizadoPor = (data["actualizadoPor"] as? String)?.trim().orEmpty(),
            actualizadoEl = data["actualizadoEl"]
        )
    }

    /**
     * Resuelve el emisor fiscal para transmisión ante SUNAT de un comprobante específico de [sucursalId]:
     * prioriza el emisor configurado en la propia sede y, si aún no ha definido credenciales propias,
     * utiliza las credenciales fiscales de la farmacia matriz sin exponerlas en la configuración UI de la sede.
     */
    suspend fun obtenerEmisorParaEnvio(farmaciaId: String, sucursalId: String): EmisorFiscal? {
        val propio = obtenerEmisor(farmaciaId, sucursalId)
        if (propio != null && propio.estaCompleta) return propio
        return if (!esPrincipal(sucursalId)) obtenerEmisor(farmaciaId, "principal") else propio
    }

    /**
     * Compara el emisor anterior con el nuevo y devuelve la lista de cambios.
     * Función pura (sin Firebase) para que el cálculo sea testeable y exacto.
     * El token se compara por presencia y se registra enmascarado, jamás completo.
     */
    fun calcularCambiosEmisor(antes: EmisorFiscal?, despues: EmisorFiscal): List<DetalleCambioEmisor> {
        if (antes == null) {
            return listOf(
                DetalleCambioEmisor("RUC", "", despues.ruc.trim()),
                DetalleCambioEmisor("Razón Social", "", despues.razonSocial.trim()),
                DetalleCambioEmisor("Dirección Fiscal", "", despues.direccionFiscal.trim()),
                DetalleCambioEmisor("Persona ID", "", despues.personaId.trim()),
                DetalleCambioEmisor("Persona Token", "", enmascararToken(despues.personaToken)),
                DetalleCambioEmisor("Modo", "", despues.modo)
            )
        }
        val cambios = mutableListOf<DetalleCambioEmisor>()
        if (antes.ruc.trim() != despues.ruc.trim()) {
            cambios.add(DetalleCambioEmisor("RUC", antes.ruc.trim(), despues.ruc.trim()))
        }
        if (antes.razonSocial.trim() != despues.razonSocial.trim()) {
            cambios.add(DetalleCambioEmisor("Razón Social", antes.razonSocial.trim(), despues.razonSocial.trim()))
        }
        if (antes.direccionFiscal.trim() != despues.direccionFiscal.trim()) {
            cambios.add(DetalleCambioEmisor("Dirección Fiscal", antes.direccionFiscal.trim(), despues.direccionFiscal.trim()))
        }
        if (antes.personaId.trim() != despues.personaId.trim()) {
            cambios.add(DetalleCambioEmisor("Persona ID", antes.personaId.trim(), despues.personaId.trim()))
        }
        if (antes.personaToken.trim() != despues.personaToken.trim()) {
            cambios.add(DetalleCambioEmisor("Persona Token", enmascararToken(antes.personaToken), enmascararToken(despues.personaToken)))
        }
        if (antes.modo != despues.modo) {
            cambios.add(DetalleCambioEmisor("Modo", antes.modo, despues.modo))
        }
        return cambios
    }

    fun enmascararToken(token: String): String {
        val t = token.trim()
        if (t.isBlank()) return "(vacío)"
        if (t.length <= 4) return "****"
        return "****" + t.takeLast(4)
    }

    /**
     * Escucha viva del historial de cambios del emisor aislada por sucursal (R1, R8).
     * Ordenados del más reciente al más antiguo en memoria (cero índices compuestos).
     */
    fun observarHistorialEmisor(
        farmaciaId: String,
        sucursalId: String = "principal",
        limite: Int = 50
    ): Flow<List<ActaCambioEmisor>> = callbackFlow {
        if (farmaciaId.isBlank()) {
            trySend(emptyList())
            awaitClose {}
            return@callbackFlow
        }
        val ref = refHistorialSede(farmaciaId, sucursalId)
        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando historial del emisor ($sucursalId): ${error.message}", error)
                cerrarPorErrorEscucha(error)
                return@addSnapshotListener
            }
            val lista = snapshot?.documents?.mapNotNull { doc ->
                parseActa(doc.id, doc.data)
            }?.filter { acta ->
                if (esPrincipal(sucursalId)) {
                    acta.sedeId.isBlank() || acta.sedeId.equals("principal", ignoreCase = true)
                } else {
                    acta.sedeId == sucursalId
                }
            }?.sortedByDescending { it.fechaMs }?.take(limite) ?: emptyList()
            trySend(lista)
        }
        awaitClose { listener.remove() }
    }

    private fun parseActa(id: String, data: Map<String, Any?>?): ActaCambioEmisor? {
        if (data == null) return null
        return try {
            val fechaMs = (data["fechaMs"] as? Number)?.toLong()
                ?: (data["fecha"] as? com.google.firebase.Timestamp)?.toDate()?.time
                ?: 0L
            @Suppress("UNCHECKED_CAST")
            val cambiosRaw = data["cambios"] as? List<Map<String, Any?>> ?: emptyList()
            ActaCambioEmisor(
                id = id,
                fechaMs = fechaMs,
                fechaLegible = (data["fechaLegible"] as? String).orEmpty(),
                usuarioEmail = (data["usuarioEmail"] as? String).orEmpty(),
                usuarioNombre = (data["usuarioNombre"] as? String).orEmpty(),
                sedeId = (data["sedeId"] as? String)?.ifBlank { "principal" } ?: "principal",
                resultado = (data["resultado"] as? String).orEmpty(),
                verificadoOk = (data["verificadoOk"] as? Boolean) ?: false,
                ultimoError = (data["ultimoError"] as? String).orEmpty(),
                cambios = cambiosRaw.map {
                    DetalleCambioEmisor(
                        campo = (it["campo"] as? String).orEmpty(),
                        antes = (it["antes"] as? String).orEmpty(),
                        despues = (it["despues"] as? String).orEmpty()
                    )
                }
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error parseando acta del emisor $id: ${e.message}", e)
            null
        }
    }

    /**
     * Realiza una llamada de validación real contra el endpoint lastDocument de APISUNAT.
     * Cero tokens expuestos en logs (Regla 4).
     */
    suspend fun pingApisunat(personaId: String, personaToken: String): Result<String> =
        consultarLastDocument(personaId, personaToken, "03", "B001")
            .map { "Conexión con APISUNAT verificada exitosamente." }

    /**
     * Consulta `/personas/lastDocument` para una serie específica y devuelve el último
     * correlativo encontrado en APISUNAT (`null` o `0` cuando la serie aún no ha emitido).
     */
    suspend fun consultarLastDocument(
        personaId: String,
        personaToken: String,
        tipoSunat: String,
        serie: String
    ): Result<Long?> = withContext(Dispatchers.IO) {
        val pid = personaId.trim()
        val token = personaToken.trim()

        if (pid.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("El campo personaId es requerido para verificar conexión."))
        }
        if (token.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("El campo personaToken es requerido para verificar conexión."))
        }

        try {
            val jsonBody = JSONObject().apply {
                put("personaId", pid)
                put("personaToken", token)
                put("type", tipoSunat)
                put("serie", serie.trim())
            }.toString()

            val requestBody = jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType())
            val request = Request.Builder()
                .url(APISUNAT_LAST_DOCUMENT_URL)
                .post(requestBody)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                val statusCode = response.code

                if (response.isSuccessful) {
                    val correlativo = TraductorErroresSunat.extraerCorrelativoDeRespuesta(responseBody)
                    Result.success(correlativo)
                } else {
                    val mensajeProveedor = extraerMensajeErrorApisunat(responseBody, statusCode, response.message)
                    Result.failure(IllegalStateException(mensajeProveedor))
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Excepción de red al verificar conexión con APISUNAT: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException("No se pudo conectar con el servidor de APISUNAT: ${e.localizedMessage ?: e.message}"))
        }
    }

    /**
     * Sincroniza los contadores locales de comprobantes (`contadores/ventas`) con los
     * últimos correlativos ya emitidos en APISUNAT para esta sucursal.
     *
     * Regla estricta: solo avanza hacia arriba (`remote > local`), jamás retrocede ni
     * pisa correlativos mayores ya registrados localmente en la farmacia.
     */
    suspend fun sincronizarCorrelativosDesdeApisunat(
        farmaciaId: String,
        sucursalId: String,
        emisor: EmisorFiscal,
        serieBoleta: String,
        serieFactura: String,
        serieNcBoleta: String,
        serieNcFactura: String
    ): Result<Map<String, Long>> = withContext(Dispatchers.IO) {
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Farmacia o sucursal no válida."))
        }
        if (emisor.personaId.isBlank() || emisor.personaToken.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Faltan credenciales APISUNAT."))
        }

        val consultas = listOf(
            Triple("ultimaBoleta", "03", serieBoleta.ifBlank { "B001" }),
            Triple("ultimaFactura", "01", serieFactura.ifBlank { "F001" }),
            Triple("ultimaNcBoleta", "07", serieNcBoleta.ifBlank { "BC01" }),
            Triple("ultimaNcFactura", "07", serieNcFactura.ifBlank { "FC01" })
        )

        val halladosPorCampo = mutableMapOf<String, Long>()
        val halladosPorSerie = mutableMapOf<String, Long>()
        var algunExito = false
        var primerError: Throwable? = null

        for ((campo, tipo, serie) in consultas) {
            val res = consultarLastDocument(emisor.personaId, emisor.personaToken, tipo, serie)
            if (res.isSuccess) {
                algunExito = true
                val num = res.getOrNull()
                if (num != null && num > 0L) {
                    halladosPorCampo[campo] = num
                    halladosPorSerie[serie] = num
                }
            } else if (primerError == null) {
                primerError = res.exceptionOrNull()
            }
        }

        if (!algunExito && primerError != null) {
            return@withContext Result.failure(primerError)
        }
        if (halladosPorCampo.isEmpty()) {
            return@withContext Result.success(emptyMap())
        }

        return@withContext try {
            val contadorRef = FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("ventas")
            val aplicados = mutableMapOf<String, Long>()
            db.runTransaction { tx ->
                val snap = tx.get(contadorRef)
                val updates = mutableMapOf<String, Any>()
                halladosPorCampo.forEach { (campo, remoto) ->
                    val local = (snap.get(campo) as? Number)?.toLong() ?: 0L
                    if (remoto > local) {
                        updates[campo] = remoto
                        val serieCorresp = consultas.firstOrNull { it.first == campo }?.third ?: campo
                        aplicados[serieCorresp] = remoto
                    }
                }
                if (updates.isNotEmpty()) {
                    tx.set(contadorRef, updates, SetOptions.merge())
                }
                null
            }.await()
            Result.success(aplicados)
        } catch (e: Exception) {
            Log.e(TAG, "Error sincronizando correlativos locales: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Emite una boleta de prueba real contra el entorno Sandbox (`DESARROLLO`) de APISUNAT
     * sin registrar ventas ni consumir correlativos reales en Firestore (R11).
     */
    suspend fun emitirComprobantePruebaDesarrollo(
        emisor: EmisorFiscal,
        serieBoleta: String
    ): Result<String> = withContext(Dispatchers.IO) {
        if (emisor.modo != EmisorFiscal.MODO_DESARROLLO) {
            return@withContext Result.failure(
                IllegalStateException("La boleta de prueba solo se ejecuta en modo Desarrollo / Pruebas.")
            )
        }
        if (!emisor.estaCompleta) {
            return@withContext Result.failure(
                IllegalStateException("Verifica y guarda primero tus datos fiscales y credenciales APISUNAT.")
            )
        }

        val serie = serieBoleta.ifBlank { "B001" }
        val ultimo = consultarLastDocument(emisor.personaId, emisor.personaToken, "03", serie).getOrNull() ?: 0L
        val correlativoPrueba = (ultimo + 1L).coerceAtLeast(1L)
        val ahoraMs = HoraServidor.ahoraMs().takeIf { it > 0L } ?: System.currentTimeMillis()
        val impuestoTasa = SessionManager.impuestoTasa.takeIf { it >= 0 } ?: 18.0
        val moneda = SessionManager.monedaCodigo.ifBlank { "PEN" }
        val pais = SessionManager.paisIso.ifBlank { "PE" }

        val docPrueba = FacturacionDocumento(
            id = "sandbox_$ahoraMs",
            tipo = FacturacionContrato.TIPO_BOLETA,
            serie = serie,
            correlativo = correlativoPrueba,
            numeroCompleto = "$serie-${correlativoPrueba.toString().padStart(6, '0')}",
            clienteTipoDoc = "NINGUNO",
            clienteNumeroDoc = "",
            clienteNombre = "CLIENTE PRUEBA SANDBOX",
            total = 1.0,
            fechaMs = ahoraMs
        )
        val ventaPrueba = Venta(
            id = "sandbox_$ahoraMs",
            serie = serie,
            correlativo = correlativoPrueba,
            tipoComprobante = FacturacionContrato.TIPO_BOLETA,
            total = 1.0,
            subtotal = 1.0,
            monedaCodigo = moneda,
            paisIso = pais,
            impuestoTasa = impuestoTasa,
            impuestoIncluido = true,
            fechaHoraMs = ahoraMs,
            items = listOf(
                ItemVenta(
                    productoId = "TEST-01",
                    nombreProducto = "PRUEBA DE CONEXIÓN VIORA",
                    cantidad = 1,
                    precioUnitario = 1.0
                )
            )
        )

        val payload = try {
            FacturacionPayloadBuilder.construirSendBillPayload(
                emisor = emisor,
                doc = docPrueba,
                venta = ventaPrueba
            )
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }

        return@withContext when (val res = ApisunatClient().emitirDocumento(payload)) {
            is ApisunatResultado.Exito -> Result.success(
                "Boleta de prueba ${docPrueba.numeroCompleto} enviada en modo Sandbox (${res.estadoSunat}). Ya puedes activar Producción SUNAT cuando tengas tu certificado vigente."
            )
            is ApisunatResultado.ErrorProveedor -> Result.failure(IllegalStateException(res.mensaje))
            is ApisunatResultado.FallaRed -> Result.failure(IllegalStateException(res.mensaje))
        }
    }

    /**
     * Guarda la configuración del emisor de [sucursalId] y ejecuta la verificación real en APISUNAT.
     * Si la verificación pasa: verificadoOk = true, ultimoError = ""
     * Si la verificación falla: verificadoOk = false, ultimoError = mensaje real del proveedor.
     */
    suspend fun guardarYVerificarEmisor(
        farmaciaId: String,
        emisor: EmisorFiscal,
        usuarioEmail: String,
        sucursalId: String = SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId.ifBlank { "principal" } }
    ): Result<EmisorFiscal> {
        if (farmaciaId.isBlank()) {
            return Result.failure(IllegalArgumentException("ID de farmacia no válido."))
        }

        // 1. Control de permiso: puerta única de raíz.
        if (!com.app.administradorfarmadon.compartido.logica.PermisosSesion.configurarFacturacion) {
            return Result.failure(
                IllegalStateException("Acceso denegado: no tienes permiso para modificar la configuración fiscal.")
            )
        }

        // 2. Resolución estricta de sede objetivo (aislamiento R1)
        val sedeObjetivo = sucursalId.ifBlank {
            SessionManager.sucursalIdEfectiva.ifBlank { SessionManager.sucursalId.ifBlank { "principal" } }
        }
        val docRef = refEmisorSede(farmaciaId, sedeObjetivo)
        val estadoActualRef = refEstadoActualSede(farmaciaId, sedeObjetivo)

        // 3. Validación de integridad de campos
        val rucLimpio = emisor.ruc.trim()
        if (rucLimpio.length != 11 || !rucLimpio.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("El RUC debe tener exactamente 11 dígitos numéricos."))
        }
        if (emisor.razonSocial.isBlank()) {
            return Result.failure(IllegalArgumentException("La Razón Social es obligatoria."))
        }
        if (emisor.direccionFiscal.isBlank()) {
            return Result.failure(IllegalArgumentException("La Dirección Fiscal es obligatoria."))
        }
        if (emisor.personaId.isBlank() || emisor.personaToken.isBlank()) {
            try {
                estadoActualRef.set(
                    FacturacionContrato.estadoFiscal(
                        conectado = false,
                        estadoTexto = FacturacionContrato.ESTADO_FISCAL_SIN_CONFIGURAR,
                        ultimoError = "Faltan credenciales de APISUNAT (personaId o token).",
                        actualizadoAt = HoraServidor.ahoraMs()
                    ),
                    SetOptions.merge()
                ).await()
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo actualizar estado_actual tras faltar credenciales: ${e.message}", e)
            }
            return Result.failure(IllegalArgumentException("El personaId y el token de APISUNAT son obligatorios."))
        }

        // 4. Ejecutar prueba real de conexión con APISUNAT ANTES de alterar Firestore
        val resultadoPing = pingApisunat(emisor.personaId, emisor.personaToken)
        val verificado = resultadoPing.isSuccess
        val errorDetalle = if (verificado) "" else (resultadoPing.exceptionOrNull()?.message ?: "Error desconocido de APISUNAT")

        val emisorGuardar = emisor.copy(
            ruc = rucLimpio,
            razonSocial = emisor.razonSocial.trim(),
            direccionFiscal = emisor.direccionFiscal.trim(),
            personaId = emisor.personaId.trim(),
            personaToken = emisor.personaToken.trim(),
            verificadoOk = verificado,
            ultimoError = errorDetalle,
            actualizadoPor = usuarioEmail.trim()
        )

        val data = FacturacionContrato.emisorFiscal(
            ruc = emisorGuardar.ruc,
            razonSocial = emisorGuardar.razonSocial,
            direccionFiscal = emisorGuardar.direccionFiscal,
            personaId = emisorGuardar.personaId,
            personaToken = emisorGuardar.personaToken,
            modo = emisorGuardar.modo,
            verificadoOk = emisorGuardar.verificadoOk,
            ultimoError = emisorGuardar.ultimoError,
            actualizadoPor = emisorGuardar.actualizadoPor
        )

        return try {
            // Foto del "antes" para el acta de auditoría (qué cambió en esta sede).
            val antesSnap = try {
                docRef.get().await()
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo leer emisor anterior para acta de auditoría: ${e.message}", e)
                null
            }
            val emisorAntes = if (antesSnap != null && antesSnap.exists()) {
                obtenerEmisor(farmaciaId, sedeObjetivo)
            } else {
                null
            }
            val cambios = calcularCambiosEmisor(emisorAntes, emisorGuardar)

            val actaRef = refHistorialSede(farmaciaId, sedeObjetivo).document()
            val ahoraMs = HoraServidor.ahoraMs()
            val fechaLegibleInicial = FacturacionContrato.formatearFechaLegible(ahoraMs)

            // Si APISUNAT RECHAZÓ las credenciales:
            // Prohibido sobreescribir la configuración activa en Firestore con datos erróneos.
            // Se registra el intento fallido en Auditoría de esta sede.
            if (!verificado) {
                try {
                    estadoActualRef.set(
                        FacturacionContrato.estadoFiscal(
                            conectado = false,
                            estadoTexto = FacturacionContrato.ESTADO_FISCAL_ERROR,
                            modo = emisorGuardar.modo,
                            ultimoError = errorDetalle,
                            actualizadoAt = ahoraMs
                        ),
                        SetOptions.merge()
                    ).await()
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo actualizar estado_actual tras fallo de verificación: ${e.message}", e)
                }

                try {
                    actaRef.set(
                        FacturacionContrato.actaAuditoria(
                            id = actaRef.id,
                            usuarioEmail = usuarioEmail,
                            usuarioNombre = SessionManager.nombreUsuario,
                            sedeId = sedeObjetivo,
                            resultado = FacturacionContrato.AUDITORIA_FALLO_VERIFICACION,
                            verificadoOk = false,
                            ultimoError = errorDetalle,
                            cambios = cambios.map {
                                mapOf("campo" to it.campo, "antes" to it.antes, "despues" to it.despues)
                            },
                            fechaMs = ahoraMs,
                            fechaLegible = fechaLegibleInicial
                        )
                    ).await()
                } catch (e: Exception) {
                    Log.w(TAG, "No se pudo registrar acta de fallo de verificación: ${e.message}", e)
                }

                return Result.failure(
                    IllegalStateException("Conexión rechazada por APISUNAT: $errorDetalle. Los datos NO se guardaron para evitar romper la facturación de esta sede. Corrija los datos e intente nuevamente.")
                )
            }

            // APISUNAT ACEPTÓ: Guardado atómico (Emisor de la sede + Telemetría de la sede + Acta de Auditoría)
            val batch = db.batch()
            batch.set(docRef, data, SetOptions.merge())

            val snapEstado = try {
                estadoActualRef.get().await()
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo leer estado_actual para verificar último documento: ${e.message}", e)
                null
            }
            val ultimoDoc = snapEstado?.getString("ultimoDocumento")
            val estadoTextoFinal = if (!ultimoDoc.isNullOrBlank()) {
                FacturacionContrato.ESTADO_FISCAL_ESTABLE
            } else {
                FacturacionContrato.ESTADO_FISCAL_SIN_DOCUMENTOS
            }
            val mapEstado = FacturacionContrato.estadoFiscal(
                conectado = true,
                estadoTexto = estadoTextoFinal,
                modo = emisorGuardar.modo,
                ultimoError = null,
                ultimoDocumento = ultimoDoc,
                actualizadoAt = ahoraMs
            )
            batch.set(estadoActualRef, mapEstado, SetOptions.merge())

            // Estandarización canónica de clave apisNetPeToken en farmacia solo si la sede es principal
            if (esPrincipal(sedeObjetivo) && emisorGuardar.personaToken.isNotBlank()) {
                batch.set(
                    FarmadonPaths.farmacia(db, farmaciaId),
                    FacturacionContrato.espejoTokenFarmacia(emisorGuardar.personaToken),
                    SetOptions.merge()
                )
            }

            batch.set(
                actaRef,
                FacturacionContrato.actaAuditoria(
                    id = actaRef.id,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = SessionManager.nombreUsuario,
                    sedeId = sedeObjetivo,
                    resultado = FacturacionContrato.AUDITORIA_VERIFICADO,
                    verificadoOk = true,
                    ultimoError = "",
                    cambios = cambios.map {
                        mapOf("campo" to it.campo, "antes" to it.antes, "despues" to it.despues)
                    },
                    fechaMs = ahoraMs,
                    fechaLegible = fechaLegibleInicial
                )
            )
            batch.commit().await()

            // Sincronizar fecha y hora real del servidor
            try {
                val actaFresca = actaRef.get().await()
                val msServidor = actaFresca.getTimestamp("fecha")?.toDate()?.time ?: 0L
                if (msServidor > 0L) {
                    actaRef.set(
                        FacturacionContrato.actualizacionFechaServidorActa(
                            fechaMsServidor = msServidor,
                            fechaLegible = FacturacionContrato.formatearFechaLegible(msServidor)
                        ),
                        SetOptions.merge()
                    ).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudo sincronizar timestamp de servidor en acta ${actaRef.id}: ${e.message}", e)
            }

            Result.success(emisorGuardar)
        } catch (e: Exception) {
            Log.e(TAG, "Error persistiendo emisor fiscal en Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    private fun extraerMensajeErrorApisunat(responseBody: String, statusCode: Int, defaultMessage: String): String {
        if (responseBody.isBlank()) {
            return "APISUNAT respondió HTTP $statusCode: $defaultMessage"
        }
        return try {
            val json = JSONObject(responseBody)
            when {
                json.has("message") -> json.getString("message")
                json.has("error") -> json.getString("error")
                json.has("description") -> json.getString("description")
                json.has("detail") -> json.getString("detail")
                else -> "Error fiscal APISUNAT ($statusCode): $responseBody"
            }
        } catch (_: Exception) {
            "Error fiscal APISUNAT ($statusCode): $responseBody"
        }
    }
}
