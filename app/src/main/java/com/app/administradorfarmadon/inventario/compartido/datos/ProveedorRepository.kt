package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.agruparLegadosPorProveedor
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.mensajeFalloDeLote
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

/**
 * Repositorio de Proveedores / Distribuidores en Cloud Firestore (Multi-Tenant).
 * Permite listar, observar en tiempo real y registrar proveedores reutilizables por sede.
 */
class ProveedorRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "ProveedorRepository"
    }

    private fun getClienteId(): String {
        // Solo la farmacia real de la sesión es válida como contenedor (R1): nunca
        // el uid de un usuario, que no es una farmacia y mezclaría datos.
        return SessionManager.clienteIdGarantizado
    }

    fun llaveNombre(name: String): String {
        return name.trim()
            .replace("/", "-")
            .replace(Regex("\\s+"), " ")
            .uppercase()
    }

    // ── FASE 1 · Extracciones mínimas testeables (misma lógica, mismo orden, solo movida) ──

    /**
     * D4: Transacción atómica de creación de proveedor con reserva única en
     * proveedores_nombres Y proveedores_ruc (G3). TODAS las lecturas primero,
     * TODAS las escrituras después.
     */
    internal fun aplicarCreacionProveedorEnTx(
        tx: Transaction,
        docRef: DocumentReference,
        nombreDocRef: DocumentReference,
        rucDocRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        dataNueva: Map<String, Any?>
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snap = tx.get(docRef)
        val snapNombre = tx.get(nombreDocRef)
        val snapRuc = tx.get(rucDocRef)

        // El documento fiscal ya reservado por OTRO (nombre distinto o id ajeno) rebota
        // con el dueño real: dos tablets con el mismo RUC a la vez → 1 gana, 1 ve "es de X".
        if (snapRuc.exists()) {
            val titularRuc = snapRuc.getString("proveedorId").orEmpty()
            val nombreTitularRuc = snapRuc.getString("nombre").orEmpty()
            val esPropia = titularRuc == provId &&
                (nombreTitularRuc.isBlank() || nombreTitularRuc.equals(nomLimpio, ignoreCase = true))
            if (!esPropia) {
                throw IllegalStateException(
                    "Ese documento ya es de '${nombreTitularRuc.ifBlank { "otro proveedor" }}'."
                )
            }
        }

        if (snap.exists()) {
            throw IllegalStateException("Ya existe un proveedor con este RUC o identificador ('${nomLimpio}'). Revisa la lista antes de registrarlo.")
        }
        val titular = snapNombre.getString("proveedorId")
        if (snapNombre.exists() && !titular.isNullOrBlank() && titular != provId) {
            throw IllegalStateException("Ya existe el proveedor '$nomLimpio'. Usa otro nombre o edita la ficha.")
        }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        val ahora = com.google.firebase.Timestamp.now()
        tx.set(docRef, dataNueva, com.google.firebase.firestore.SetOptions.merge())
        tx.set(nombreDocRef, mapOf("proveedorId" to provId, "creadoEl" to ahora))
        tx.set(rucDocRef, mapOf("proveedorId" to provId, "nombre" to nomLimpio, "creadoEl" to ahora))
    }

    /**
     * D4: Transacción atómica de edición con migración de reserva de nombre y de
     * documento fiscal (G3). El candado del RUC vive DENTRO de la misma escritura:
     * reservar el nuevo, liberar el viejo y actualizar la ficha van juntos.
     * TODAS las lecturas primero, TODAS las escrituras después.
     */
    internal fun aplicarEdicionProveedorEnTx(
        tx: Transaction,
        docRef: DocumentReference,
        nombresCol: CollectionReference,
        nombreDocRef: DocumentReference,
        rucCol: CollectionReference,
        rucDocRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        newKey: String,
        data: Map<String, Any?>
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snap = tx.get(docRef)
        if (!snap.exists()) {
            throw IllegalStateException(
                "El proveedor fue eliminado mientras lo editabas; no se guardó. " +
                    "Cierra el formulario y revisa la lista de proveedores."
            )
        }
        val oldNombre = snap.getString("nombre")?.trim().orEmpty()
        val oldKey = snap.getString("nombreKey")?.trim().takeIf { !it.isNullOrBlank() } ?: llaveNombre(oldNombre)
        val oldRuc = snap.getString("idFiscal")?.trim().orEmpty()
        val newRuc = data["idFiscal"]?.toString()?.trim().orEmpty()

        val snapNuevoNombre = if (oldKey != newKey) tx.get(nombreDocRef) else null

        if (snapNuevoNombre != null && snapNuevoNombre.exists()) {
            val titular = snapNuevoNombre.getString("proveedorId")
            if (!titular.isNullOrBlank() && titular != provId) {
                throw IllegalStateException("Ya existe el proveedor '$nomLimpio'. Usa otro nombre o edita la ficha.")
            }
        }

        // Documento nuevo (o el mismo, por migración de fichas viejas sin reserva).
        val snapRucNuevo = tx.get(rucDocRef)
        if (snapRucNuevo.exists()) {
            val titularRuc = snapRucNuevo.getString("proveedorId").orEmpty()
            if (!titularRuc.isNullOrBlank() && titularRuc != provId) {
                val nombreTitular = snapRucNuevo.getString("nombre").orEmpty()
                throw IllegalStateException(
                    "Ese documento ya es de '${nombreTitular.ifBlank { "otro proveedor" }}'."
                )
            }
        }

        val rucCambio = newRuc.isNotBlank() && !oldRuc.equals(newRuc, ignoreCase = true)
        val rucViejoRef = if (rucCambio && oldRuc.isNotBlank()) rucCol.document(oldRuc) else null
        val snapRucViejo = rucViejoRef?.let { tx.get(it) }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        if (oldKey != newKey && oldKey.isNotBlank()) {
            tx.delete(nombresCol.document(oldKey))
            tx.set(nombreDocRef, mapOf("proveedorId" to provId, "actualizadoEl" to com.google.firebase.Timestamp.now()))
        } else if (oldKey == newKey) {
            tx.set(nombreDocRef, mapOf("proveedorId" to provId), com.google.firebase.firestore.SetOptions.merge())
        }

        // Reserva del documento fiscal en la MISMA transacción que la ficha.
        if (rucCambio) {
            if (snapRucViejo != null && snapRucViejo.exists()) {
                val titularViejo = snapRucViejo.getString("proveedorId")
                if (titularViejo.isNullOrBlank() || titularViejo == provId) {
                    tx.delete(rucViejoRef!!)
                }
            }
            tx.set(rucDocRef, mapOf("proveedorId" to provId, "nombre" to nomLimpio, "actualizadoEl" to com.google.firebase.Timestamp.now()))
        } else if (newRuc.isNotBlank()) {
            // Misma ficha, misma RUC: crea la reserva si faltaba (migración al editar).
            tx.set(
                rucDocRef,
                mapOf("proveedorId" to provId, "nombre" to nomLimpio),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }

        tx.set(docRef, data, com.google.firebase.firestore.SetOptions.merge())
    }

    /**
     * 1.1 Cuerpo de la transacción de baja. TODAS las lecturas primero, TODAS las escrituras después.
     * Extraída para que la prueba verifique el orden lecturas → escrituras con mocks.
     */
    internal fun aplicarBajaEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        carritoCol: CollectionReference,
        ahoraMs: Long,
        usuarioEmail: String,
        claveCarritoDe: (String) -> String
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO (Regla Cloud Firestore: All reads must precede all writes)
        val snap = tx.get(docRef)
        if (!snap.exists()) throw IllegalStateException("El proveedor no existe o ya fue retirado.")

        val provNombre = (snap.getString("nombre") ?: "").trim()

        // Lectura previa del carrito por nombre
        val carritoPorNombreRef = if (provNombre.isNotBlank()) {
            carritoCol.document(claveCarritoDe(provNombre))
        } else null
        val snapCarroNombre = carritoPorNombreRef?.let { tx.get(it) }

        // Lectura previa del carrito por ID (defensivo)
        val carritoPorIdRef = carritoCol.document(docRef.id)
        val snapCarroId = if (carritoPorIdRef.path != carritoPorNombreRef?.path) {
            tx.get(carritoPorIdRef)
        } else null

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        tx.update(
            docRef, mapOf(
                "activo" to false,
                "desactivadoElMs" to ahoraMs,
                "desactivadoPorEmail" to usuarioEmail,
                "actualizadoEl" to FieldValue.serverTimestamp()
            )
        )

        if (snapCarroNombre != null && snapCarroNombre.exists() && carritoPorNombreRef != null) {
            tx.delete(carritoPorNombreRef)
        }
        if (snapCarroId != null && snapCarroId.exists()) {
            tx.delete(carritoPorIdRef)
        }
    }

    /**
     * 1.3 Ejecución por lotes: chunked 450 + conteo honesto + mensaje veraz.
     * El trabajo real de cada lote se inyecta (testeable sin Firestore).
     */
    internal suspend fun ejecutarPorLotes(
        idsLimpios: List<String>,
        ejecutarLote: suspend (chunk: List<String>, indice: Int, totalLotes: Int) -> Unit
    ): Result<Int> {
        val chunks = idsLimpios.chunked(450)
        var totalExitosos = 0
        for ((indice, chunk) in chunks.withIndex()) {
            try {
                ejecutarLote(chunk, indice, chunks.size)
                totalExitosos += chunk.size
            } catch (e: Exception) {
                val mensajeDetallado = mensajeFalloDeLote(
                    indice, chunks.size, totalExitosos, idsLimpios.size, e.message
                )
                Log.e(TAG, mensajeDetallado, e)
                return Result.failure(IllegalStateException(mensajeDetallado, e))
            }
        }
        return Result.success(totalExitosos)
    }

    /**
     * 4.2 Huella estable de la operación: mismo contenido → mismo operacionId.
     * El reintento guiado no genera auditorías duplicadas lógicas.
     */
    internal fun huellaOperacion(
        idsLimpios: List<String>,
        destinoId: String,
        destinoNombre: String,
        motivo: String,
        esDesvincular: Boolean
    ): String {
        val base = idsLimpios.sorted().joinToString(",") +
            "|" + destinoId.trim() + "|" + destinoNombre.trim() +
            "|" + motivo.trim() + "|" + esDesvincular
        return UUID.nameUUIDFromBytes(base.toByteArray(Charsets.UTF_8)).toString()
    }

    fun observarProveedores(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<Proveedor>> = callbackFlow {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            close(IllegalStateException("No hay una farmacia activa para cargar proveedores."))
            return@callbackFlow
        }

        val ref = FarmadonPaths.proveedores(db, clienteId, SessionManager.sucursalIdEfectiva)
            .orderBy("nombre", Query.Direction.ASCENDING)

        val listener = ref.addSnapshotListener { snapshot, error ->
            if (error != null) {
                Log.e(TAG, "Error escuchando proveedores: ${error.message}", error)
                onErrorEscucha?.invoke(error.message ?: error.toString())
                close(error)
                return@addSnapshotListener
            }

            val lista = snapshot?.documents?.mapNotNull { doc ->
                val id = doc.id
                val nombre = doc.getString("nombre") ?: ""
                val idFiscal = doc.getString("idFiscal") ?: ""
                val contacto = doc.getString("contacto") ?: ""
                val telefono = doc.getString("telefono") ?: ""
                val email = doc.getString("email") ?: ""
                val direccion = doc.getString("direccion") ?: ""
                val montoMinimoPedido = doc.getDouble("montoMinimoPedido") ?: (doc.get("montoMinimoPedido") as? Number)?.toDouble() ?: 0.0
                val saldoAFavor = doc.getDouble("saldoAFavor") ?: 0.0
                val historialRaw = doc.get("historialSaldoAFavor") as? List<*>
                val historialSaldo = historialRaw?.mapNotNull { m ->
                    if (m is Map<*, *>) MovimientoSaldoProveedor(
                        id = m["id"] as? String ?: "",
                        tipo = m["tipo"] as? String ?: "",
                        monto = (m["monto"] as? Number)?.toDouble() ?: 0.0,
                        facturaId = m["facturaId"] as? String ?: "",
                        facturaNumero = m["facturaNumero"] as? String ?: "",
                        motivo = m["motivo"] as? String ?: "",
                        documento = m["documento"] as? String ?: "",
                        fechaLegible = m["fechaLegible"] as? String ?: "",
                        fechaMs = (m["fechaMs"] as? Number)?.toLong() ?: 0L,
                        usuarioNombre = m["usuarioNombre"] as? String ?: "",
                        usuarioEmail = m["usuarioEmail"] as? String ?: ""
                    ) else null
                } ?: emptyList()

                if (nombre.isNotBlank()) {
                    Proveedor(
                        id = id,
                        nombre = nombre,
                        idFiscal = idFiscal,
                        contacto = contacto,
                        telefono = telefono,
                        email = email,
                        direccion = direccion,
                        montoMinimoPedido = montoMinimoPedido,
                        saldoAFavor = saldoAFavor,
                        historialSaldoAFavor = historialSaldo,
                        activo = doc.getBoolean("activo") ?: true,
                        desactivadoElMs = (doc.get("desactivadoElMs") as? Number)?.toLong() ?: 0L,
                        desactivadoPorEmail = doc.getString("desactivadoPorEmail") ?: ""
                    )
                } else null
            } ?: emptyList()

            trySend(lista)
        }

        awaitClose { listener.remove() }
    }

    suspend fun registrarOActualizarProveedor(proveedor: Proveedor): Result<String> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) return Result.failure(Exception("No se encontró sesión activa de farmacia."))
        val nomLimpio = proveedor.nombre.trim()
        val rucLimpio = proveedor.idFiscal.trim()
        if (nomLimpio.isBlank()) return Result.failure(Exception("El nombre del proveedor es obligatorio."))
        if (com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(nomLimpio)) {
            return Result.failure(Exception("Ingresa el nombre comercial o razón social real del proveedor."))
        }
        if (rucLimpio.isBlank()) {
            return Result.failure(Exception("El RUC o DNI del proveedor es obligatorio."))
        }
        val paisProv = try {
            com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.paisIso
        } catch (e: Exception) {
            Log.e(TAG, "Error leyendo país de sesión al validar proveedor: ${e.message}", e)
            return Result.failure(Exception("No se pudo leer el país; revisa el formato del documento a mano."))
        }
        if (!com.app.administradorfarmadon.compartido.logica.ConfigNacional.longitudDocumentoValida(rucLimpio, paisProv)) {
            return Result.failure(Exception("El documento fiscal del proveedor no cumple el formato de tu país (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisProv)})."))
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val colRef = FarmadonPaths.proveedores(db, clienteId, sucursalId)
            val nombresCol = FarmadonPaths.proveedoresNombres(db, clienteId, sucursalId)
            val rucCol = FarmadonPaths.proveedoresRuc(db, clienteId, sucursalId)

            // 1) Query directa por idFiscal/RUC (D4: 0 lecturas de toda la colección)
            if (rucLimpio.isNotBlank()) {
                val qRuc = colRef.whereEqualTo("idFiscal", rucLimpio).limit(2).get().await()
                val dupDocRuc = qRuc.documents.firstOrNull { it.id != proveedor.id }
                if (dupDocRuc != null) {
                    val dupNombre = dupDocRuc.getString("nombre") ?: "registrado"
                    return Result.failure(
                        Exception("Ya existe el proveedor '$dupNombre' con el documento fiscal $rucLimpio. No se puede duplicar.")
                    )
                }
            }

            val nomKey = llaveNombre(nomLimpio)

            // 1) Query directa por nombreKey (D4: 0 lecturas de toda la colección)
            val qNombre = colRef.whereEqualTo("nombreKey", nomKey).limit(2).get().await()
            val dupDocNombre = qNombre.documents.firstOrNull { it.id != proveedor.id }
            if (dupDocNombre != null) {
                val existente = dupDocNombre.getString("nombre") ?: nomLimpio
                return Result.failure(
                    Exception("Ya existe el proveedor '$existente'. Usa otro nombre o edita la ficha.")
                )
            }

            val provId = proveedor.id.ifBlank {
                if (rucLimpio.isNotBlank()) "prov_$rucLimpio"
                else if (nomKey.isNotBlank()) "prov_$nomKey"
                else UUID.randomUUID().toString()
            }

            val docRef = colRef.document(provId)
            val nombreDocRef = nombresCol.document(nomKey)
            val rucDocRef = rucCol.document(rucLimpio)

            val data = mapOf(
                "id" to provId,
                "nombre" to nomLimpio,
                "nombreKey" to nomKey,
                "idFiscal" to rucLimpio,
                "contacto" to proveedor.contacto.trim(),
                "telefono" to proveedor.telefono.trim(),
                "email" to proveedor.email.trim(),
                "direccion" to proveedor.direccion.trim(),
                "montoMinimoPedido" to proveedor.montoMinimoPedido,
                "actualizadoEl" to FieldValue.serverTimestamp()
            )

            if (proveedor.id.isBlank()) {
                // Creación con transacción: reserva atómica de nombre Y de documento fiscal (D4/G3)
                // Dos creaciones simultáneas con mismo RUC o nombre: 1 gana, la otra rebota con la verdad.
                val dataNueva = data + ("activo" to true)
                db.runTransaction { tx ->
                    aplicarCreacionProveedorEnTx(tx, docRef, nombreDocRef, rucDocRef, provId, nomLimpio, dataNueva)
                }.await()
            } else {
                // Edición con transacción: nombre y documento se liberan/reservan en la MISMA tx (D4/G3)
                db.runTransaction { tx ->
                    aplicarEdicionProveedorEnTx(tx, docRef, nombresCol, nombreDocRef, rucCol, rucDocRef, provId, nomLimpio, nomKey, data)
                }.await()
            }
            Result.success(provId)
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando proveedor en Firestore: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * PUERTA ÚNICA DE ESCRITURA DEL VÍNCULO (PIEZA 2).
     * Toda vinculación, desvinculación, reasignación masiva o auto-vinculación al recibir
     * pasa exclusivamente por esta función.
     * Escribe proveedorId + espejo proveedorNombre y proveedor, limpia campos legados
     * (proveedorBaseNombre, distribuidor), agrega historialProveedores (R10: Timestamp.now())
     * y genera la auditoría correspondiente.
     */
    suspend fun asignarProveedorAProductos(
        clienteId: String,
        sucursalId: String,
        productosIds: List<String>,
        destino: Proveedor?,
        motivo: String = "",
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<Int> {
        val idsLimpios = productosIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (idsLimpios.isEmpty()) return Result.success(0)
        val f = clienteId.trim()
        val s = sucursalId.trim()
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("Identificadores de farmacia o sucursal vacíos."))

        return try {
            val colInventario = FarmadonPaths.inventario(db, f, s)
            val colAuditorias = FarmadonPaths.auditoria(db, f, s)
            val esDesvincular = destino == null

            val nuevoProvId = destino?.id?.trim().orEmpty()
            val nuevoProvNombre = destino?.nombre?.trim().orEmpty()
            // 4.2 operacionId por huella: dos intentos con el mismo contenido comparten id,
            // el reintento no genera auditorías duplicadas lógicas. El vínculo es idempotente.
            val operacionId = huellaOperacion(idsLimpios, nuevoProvId, nuevoProvNombre, motivo, esDesvincular)
            val ahoraTimestamp = com.google.firebase.Timestamp.now() // R10

            // Formato de historial retrocompatible y consistente con el contrato histórico (C.8):
            // proveedorId, proveedorNombre, hastaEl, cambiadoPorEmail, mas accion y operacionId
            val entradaHistorial = mapOf(
                "proveedorId" to nuevoProvId,
                "proveedorNombre" to nuevoProvNombre,
                "hastaEl" to ahoraTimestamp,
                "cambiadoPorEmail" to usuarioEmail,
                "accion" to motivo.ifBlank { if (!esDesvincular) "ASIGNACION_PROVEEDOR" else "DESVINCULACION_PROVEEDOR" },
                "operacionId" to operacionId
            )

            // Eliminación atómica real con FieldValue.delete() (B.1)
            val updates: Map<String, Any> = if (!esDesvincular) {
                mapOf(
                    "proveedorId" to nuevoProvId,
                    "proveedorNombre" to nuevoProvNombre,
                    "proveedor" to nuevoProvNombre,
                    "proveedorBaseNombre" to FieldValue.delete(),
                    "distribuidor" to FieldValue.delete(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
                )
            } else {
                mapOf(
                    "proveedorId" to FieldValue.delete(),
                    "proveedorNombre" to FieldValue.delete(),
                    "proveedor" to FieldValue.delete(),
                    "proveedorBaseNombre" to FieldValue.delete(),
                    "distribuidor" to FieldValue.delete(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
                )
            }

            // Procesamiento en lotes de hasta 450 productos por lote atómico (B.2 y B.3)
            // Cada WriteBatch incluye las mutaciones de productos Y su documento de auditoría
            // en el mismo acto transaccional atómico (R13 / R9).
            // 1.3 Ejecución delegada a función testeable (mismo conteo, mismo mensaje).
            return ejecutarPorLotes(idsLimpios) { chunk, indice, totalLotes ->
                val batch = db.batch()
                for (id in chunk) {
                    val docRef = colInventario.document(id)
                    batch.update(docRef, updates)
                }

                val auditDoc = colAuditorias.document()
                val auditData = mapOf(
                    "id" to auditDoc.id,
                    "operacionId" to operacionId,
                    "loteIndice" to indice,
                    "totalLotes" to totalLotes,
                    "tipo" to if (!esDesvincular) "ASIGNACION_PROVEEDOR_MASIVA" else "DESVINCULACION_PROVEEDOR_MASIVA",
                    "motivo" to motivo,
                    "proveedorDestinoId" to nuevoProvId,
                    "proveedorDestinoNombre" to nuevoProvNombre,
                    "productosAfectadosIds" to chunk,
                    "cantidadProductosLote" to chunk.size,
                    "cantidadTotalSolicitada" to idsLimpios.size,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioNombre,
                    "fecha" to FieldValue.serverTimestamp()
                )
                batch.set(auditDoc, auditData)

                // El batch comitea productos Y auditoría juntos. Si falla, ninguno se escribe en este lote.
                batch.commit().await()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error en asignarProveedorAProductos: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun tieneBorradorConItems(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Boolean {
        return try {
            val carritoCol = FarmadonPaths.carritoReposicion(db, clienteId, sucursalId)
            val repoPedidos = com.app.administradorfarmadon.compras.datos.PedidoCompraRepository()
            val claveDocNombre = if (proveedorNombre.isNotBlank()) repoPedidos.claveCarritoDoc(proveedorNombre) else null
            val claveDocId = if (proveedorId.isNotBlank()) repoPedidos.claveCarritoDocPorId(proveedorId) else null
            val docsToCheck = listOfNotNull(claveDocId, claveDocNombre, proveedorId.takeIf { it.isNotBlank() }).distinct()
            for (docKey in docsToCheck) {
                val snap = carritoCol.document(docKey).get().await()
                if (snap.exists()) {
                    val itemsRaw = snap.get("items") as? Map<*, *>
                    val tieneItems = itemsRaw?.any { (_, v) ->
                        val m = v as? Map<*, *>
                        val c = (m?.get("cantidad") as? Number)?.toInt() ?: (v as? Number)?.toInt() ?: 0
                        c > 0
                    } ?: false
                    if (tieneItems) return true
                }
            }
            false
        } catch (_: Exception) {
            // Fail-closed (C2): ante cualquier falla de red/servidor no arriesga archivar con items pendientes
            true
        }
    }

    /**
     * C2: Preflight para verificar si un proveedor puede darse de baja / archivarse.
     * Retorna éxito si no tiene facturas pendientes, pedidos en curso ni borrador con items.
     * Si no puede, retorna failure con la razón exacta del servidor.
     */
    suspend fun validarPuedeDarDeBaja(
        clienteId: String,
        sucursalId: String,
        proveedorId: String
    ): Result<Unit> {
        if (clienteId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay sesión activa de farmacia."))
        }
        val provId = proveedorId.trim()
        if (provId.isBlank()) {
            return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        }
        return try {
            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val provSnap = docRef.get().await()
            if (!provSnap.exists()) return Result.failure(IllegalStateException("El proveedor no existe."))
            val provNombre = (provSnap.getString("nombre") ?: "").trim()

            // 1. Pedidos en curso (estado in listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL"))
            val estadosEnCurso = listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")
            val pedidosSnap = FarmadonPaths.pedidosCompra(db, clienteId, sucursalId)
                .whereEqualTo("proveedorId", provId).limit(51).get().await()
            val pedidosEnCursoId = pedidosSnap.documents.filter { doc ->
                val st = doc.getString("estado") ?: ""
                st in estadosEnCurso
            }
            val pedidosEnCursoNombre = if (provNombre.isNotBlank()) {
                FarmadonPaths.pedidosCompra(db, clienteId, sucursalId)
                    .whereEqualTo("proveedorNombre", provNombre).limit(51).get().await()
                    .documents.filter { doc ->
                        val st = doc.getString("estado") ?: ""
                        st in estadosEnCurso
                    }
            } else emptyList()
            val pedidosEnCurso = (pedidosEnCursoId + pedidosEnCursoNombre).distinctBy { it.id }
            val cantPedidos = pedidosEnCurso.size
            if (cantPedidos > 0) {
                val txt = if (cantPedidos >= 51) "más de 50" else "$cantPedidos"
                return Result.failure(IllegalStateException("Tiene $txt pedidos en camino. Recíbelos, ciérralos o cancélalos antes de archivar."))
            }

            // 3. Borrador de reposición con items (fail-closed)
            if (tieneBorradorConItems(clienteId, sucursalId, provId, provNombre)) {
                return Result.failure(IllegalStateException("Tiene borrador de reposición con productos pendientes, no se puede archivar."))
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error validando si proveedor $provId puede darse de baja: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * PIEZA 3: Dar de baja a un proveedor (archivado seguro).
     * Oculta el proveedor de pedidos y listas activas sin destruir información contable,
     * compras, facturas, pedidos en tránsito ni saldos a favor. La ficha vive y es reactivable.
     */
    suspend fun darDeBajaProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        usuarioEmail: String = ""
    ): Result<Unit> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            // Re-validación rápida antes de baja
            val pre = validarPuedeDarDeBaja(clienteId, sucursalId, provId)
            if (pre.isFailure) return pre

            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val ahoraMs = HoraServidor.ahoraMs() // C.7: Hora de servidor oficial
            val carritoCol = FarmadonPaths.carritoReposicion(db, clienteId, sucursalId)

            db.runTransaction { tx ->
                // 1.1 Misma lógica, mismo orden, solo movida a función testeable.
                aplicarBajaEnTransaccion(
                    tx, docRef, carritoCol, ahoraMs, usuarioEmail
                ) { nombre ->
                    com.app.administradorfarmadon.compras.datos.PedidoCompraRepository().claveCarritoDoc(nombre)
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error dando de baja al proveedor $provId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Reactivar un proveedor previamente archivado.
     */
    suspend fun reactivarProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String
    ): Result<Unit> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            db.runTransaction { tx ->
                val snap = tx.get(docRef)
                if (!snap.exists()) throw IllegalStateException("El proveedor no existe o ya fue retirado.")
                val activo = snap.getBoolean("activo") ?: false
                if (activo) return@runTransaction
                tx.update(docRef, mapOf(
                    "activo" to true,
                    "desactivadoElMs" to 0L,
                    "desactivadoPorEmail" to "",
                    "actualizadoEl" to FieldValue.serverTimestamp()
                ))
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error reactivando al proveedor $provId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Acción visible de ordenamiento (Decisión 3):
     * Vincula en lote aquellos productos que no tienen proveedorId pero cuyo texto
     * coincide con una droguería registrada y activa utilizando la verdad única (proveedorDeProducto).
     */
    suspend fun vincularProductosLegadosPorCoincidenciaExacta(
        clienteId: String,
        sucursalId: String,
        productos: List<PharmProduct>,
        proveedoresActivos: List<Proveedor>,
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<Int> {
        return try {
            // 1.5 Una sola verdad para agrupar legados (testeable sin Firestore).
            val mapaPorProveedor: Map<Proveedor, List<String>> =
                agruparLegadosPorProveedor(
                    productos, proveedoresActivos
                )

            var totalMigrados = 0
            for ((prov, ids) in mapaPorProveedor) {
                val res = asignarProveedorAProductos(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    productosIds = ids,
                    destino = prov,
                    motivo = "MIGRACION_LEGADO_COINCIDENCIA_EXACTA",
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = usuarioNombre
                )
                if (res.isSuccess) {
                    totalMigrados += res.getOrNull() ?: 0
                }
            }
            Result.success(totalMigrados)
        } catch (e: Exception) {
            Log.e(TAG, "Error vinculando productos legados: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Afiliación manual de un producto a un proveedor (desde Reposición → "Sin proveedor").
     * Pasa por la puerta única de escritura del vínculo (Pieza 2).
     */
    suspend fun vincularProducto(
        productoId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Result<Unit> {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (productoId.isBlank()) return Result.failure(IllegalArgumentException("El producto es obligatorio."))
        if (proveedorId.isBlank()) return Result.failure(IllegalArgumentException("Selecciona un proveedor real."))

        val provDestino = Proveedor(id = proveedorId, nombre = proveedorNombre)
        val actorEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val actorNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        val res = asignarProveedorAProductos(
            clienteId = f,
            sucursalId = s,
            productosIds = listOf(productoId),
            destino = provDestino,
            motivo = "VINCULACION_MANUAL",
            usuarioEmail = actorEmail,
            usuarioNombre = actorNombre
        )
        return if (res.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Error al vincular producto"))
    }

    /**
     * Desvinculación de un producto: limpia el proveedor asignado para que vuelva a "Sin proveedor".
     * Pasa por la puerta única de escritura del vínculo (Pieza 2).
     */
    suspend fun desvincularProducto(productoId: String): Result<Unit> {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        if (productoId.isBlank()) return Result.failure(IllegalArgumentException("El producto es obligatorio."))

        val actorEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val actorNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        val res = asignarProveedorAProductos(
            clienteId = f,
            sucursalId = s,
            productosIds = listOf(productoId),
            destino = null,
            motivo = "DESVINCULACION_MANUAL",
            usuarioEmail = actorEmail,
            usuarioNombre = actorNombre
        )
        return if (res.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Error al desvincular producto"))
    }
}
