package com.app.administradorfarmadon.inventario.compartido.datos
import com.app.administradorfarmadon.compartido.datos.FarmadonFirestore

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.AgendaProveedores
import com.app.administradorfarmadon.inventario.compartido.logica.ConflictoAgendaProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.InformeAgendaProveedores
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.formatearCantidadPedidosEnCamino
import com.app.administradorfarmadon.compras.logica.mensajeFalloDeLote
import com.app.administradorfarmadon.inventario.compartido.modelo.EntradaHistorialEstadoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.MovimientoSaldoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.normalizarEmailProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.normalizarTelefonoProveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.tasks.await
import java.util.Date
import java.util.UUID

/**
 * Repositorio de Proveedores / Distribuidores en Cloud Firestore (Multi-Tenant).
 *
 * MODO PRUEBA DECLARADO: la base se corrige a la estructura definitiva. La
 * identidad vive SOLO en `farmacias/{f}/proveedores_maestros`; la ficha de cada
 * sucursal guarda SOLO operación y dinero. No se conserva compatibilidad con la
 * identidad duplicada ni con los candados por sede del esquema anterior.
 *
 * @see docs/migracion-proveedor-global.md
 */
class ProveedorRepository(
    private val db: FirebaseFirestore = FarmadonFirestore.db
) {
    companion object {
        private const val TAG = "ProveedorRepository"

        /**
         * Evita que la unión de la agenda maestra se repita en cada pantalla del
         * mismo proceso. Si falla de verdad, se libera para poder reintentar.
         */
        private val agendaSincronizada = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

        /**
         * Entrada canónica del historial de vínculo (una sola dueña, R25).
         *
         * La usan la puerta única y la auto-vinculación al recibir: mismo
         * historial nazca donde nazca el vínculo.
         *
         * @param proveedorId Id del proveedor vinculado.
         * @param proveedorNombre Nombre del proveedor vinculado.
         * @param hastaEl Fecha real del cambio con hora del servidor (nunca centinela en arreglos).
         * @param cambiadoPorEmail Quien hizo el cambio.
         * @param accion Qué pasó (asignación o desvinculación).
         * @param operacionId Huella idempotente de la operación.
         * @return Mapa listo para arrayUnion.
         */
        internal fun entradaHistorialVinculo(
            proveedorId: String,
            proveedorNombre: String,
            hastaEl: com.google.firebase.Timestamp,
            cambiadoPorEmail: String,
            accion: String,
            operacionId: String
        ): Map<String, Any> = mapOf(
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "hastaEl" to hastaEl,
            "cambiadoPorEmail" to cambiadoPorEmail,
            "accion" to accion,
            "operacionId" to operacionId
        )

        /**
         * Campos canónicos del vínculo en la ficha (una sola dueña, R25).
         *
         * Espejos + limpieza de legados + historial. La puerta única y la
         * auto-vinculación al recibir escriben exactamente esta forma.
         *
         * @param proveedorId Id del proveedor vinculado.
         * @param proveedorNombre Nombre del proveedor vinculado.
         * @param entradaHistorial Entrada de [entradaHistorialVinculo].
         * @return Mapa listo para update.
         */
        internal fun camposVinculo(
            proveedorId: String,
            proveedorNombre: String,
            entradaHistorial: Map<String, Any>
        ): Map<String, Any> = mapOf(
            "proveedorId" to proveedorId,
            "proveedorNombre" to proveedorNombre,
            "proveedor" to proveedorNombre,
            "proveedorBaseNombre" to FieldValue.delete(),
            "distribuidor" to FieldValue.delete(),
            "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
        )
    }

    private fun getClienteId(): String {
        // Solo la farmacia real de la sesión es válida como contenedor (R1): nunca
        // el uid de un usuario, que no es una farmacia y mezclaría datos.
        return SessionManager.clienteIdGarantizado
    }

    fun llaveNombre(name: String): String {
        // Una sola dueña de la llave (F1): la misma que usan la agenda global,
        // el formulario y la migración.
        return ProveedorContrato.llaveNombre(name)
    }

    // ── ESCRITURA DEL PROVEEDOR GLOBAL (R25) ────────────────────────────────
    //
    // Modo prueba declarado: la base se corrige a la estructura definitiva.
    // La identidad vive SOLO en `proveedores_maestros`; la ficha de la sede
    // guarda SOLO operación y dinero. No se conserva compatibilidad con la
    // identidad duplicada ni con los candados por sede del esquema anterior.

    /**
     * Crea la ficha maestra de la farmacia y la ficha operativa de la sede en
     * una sola transacción.
     *
     * La maestra guarda solo la identidad. La hija guarda solo operación y
     * dinero: mínimo de pedido, saldo, facturas e historial. Nunca se copia
     * nombre, RUC, teléfono ni dirección a la hija.
     */
    @Suppress("LongParameterList")
    internal fun aplicarCreacionProveedorEnTx(
        tx: Transaction,
        maestroRef: DocumentReference,
        maestroNombreRef: DocumentReference,
        maestroRucRef: DocumentReference,
        localRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double,
        sedeId: String,
        sedeNombre: String
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snapMaestro = tx.get(maestroRef)
        val snapMaestroNombre = tx.get(maestroNombreRef)
        val snapMaestroRuc = tx.get(maestroRucRef)
        val snapLocal = tx.get(localRef)

        // 2. VALIDACIONES DE LA AGENDA GLOBAL
        validarCandadosMaestros(
            snapNombre = snapMaestroNombre,
            snapRuc = snapMaestroRuc,
            provId = provId,
            nomLimpio = nomLimpio,
            rucLimpio = rucLimpio
        )
        if (snapMaestro.exists()) {
            if (snapMaestro.getBoolean("activo") == false) {
                throw IllegalStateException(
                    "El proveedor '$nomLimpio' está archivado en toda la farmacia. " +
                        "Reactívalo desde su ficha antes de usarlo en esta sede."
                )
            }
            val rucMaestro = snapMaestro.getString("idFiscal").orEmpty().trim()
            if (rucMaestro.isNotBlank() && !rucMaestro.equals(rucLimpio, ignoreCase = true)) {
                throw IllegalStateException(
                    "La agenda global ya tiene a '$nomLimpio' con el documento fiscal $rucMaestro. " +
                        "Revisa la ficha maestra antes de usarla en esta sede."
                )
            }
            val nombreMaestro = snapMaestro.getString("nombre").orEmpty().trim()
            if (nombreMaestro.isNotBlank() && !nombreMaestro.equals(nomLimpio, ignoreCase = true)) {
                throw IllegalStateException(
                    "El documento fiscal $rucLimpio ya pertenece a '$nombreMaestro' en la agenda de la farmacia. " +
                        "Ábrelo desde la agenda y úsalo en esta sede."
                )
            }
        }

        // 3. TODAS LAS ESCRITURAS DESPUÉS
        if (snapMaestro.exists()) {
            // La identidad ya existe: solo se suma esta sede. No se reescribe
            // la identidad ni se reactiva una ficha archivada.
            tx.set(
                maestroRef,
                mapOf(
                    "sedes" to mapOf(sedeId to ProveedorContrato.entradaSede(sedeNombre, true)),
                    "actualizadoEl" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
        } else {
            tx.set(
                maestroRef,
                ProveedorContrato.fichaMaestraCreacion(
                    provId = provId,
                    nomLimpio = nomLimpio,
                    nomKey = nomKey,
                    rucLimpio = rucLimpio,
                    contacto = contacto,
                    telefono = telefono,
                    email = email,
                    direccion = direccion,
                    sedeId = sedeId,
                    sedeNombre = sedeNombre
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }

        if (snapLocal.exists()) {
            // Reintento o ficha que ya existía: jamás se resetea su saldo.
            tx.set(
                localRef,
                mapOf(
                    "maestroId" to provId,
                    "actualizadoEl" to FieldValue.serverTimestamp()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
        } else {
            tx.set(
                localRef,
                ProveedorContrato.fichaLocalCreacion(provId, montoMinimo),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }

        tx.set(
            maestroNombreRef,
            ProveedorContrato.reservaNombre(
                proveedorId = provId,
                momento = FieldValue.serverTimestamp(),
                esCreacion = snapMaestroNombre.exists().not()
            ),
            com.google.firebase.firestore.SetOptions.merge()
        )
        if (rucLimpio.isNotBlank()) {
            tx.set(
                maestroRucRef,
                ProveedorContrato.reservaRuc(
                    proveedorId = provId,
                    nombre = nomLimpio,
                    momento = FieldValue.serverTimestamp(),
                    esCreacion = snapMaestroRuc.exists().not()
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }
    }

    /**
     * Valida los candados de la agenda global dentro de la transacción.
     *
     * El mismo RUC o nombre no puede pertenecer a dos proveedores de la
     * farmacia, aunque estén en sedes distintas. Dos terminales que guardan a
     * la vez: una gana, la otra recibe el nombre del dueño real (R26).
     */
    private fun validarCandadosMaestros(
        snapNombre: DocumentSnapshot?,
        snapRuc: DocumentSnapshot?,
        provId: String,
        nomLimpio: String,
        rucLimpio: String
    ) {
        if (snapRuc?.exists() == true) {
            val titular = snapRuc.getString("proveedorId").orEmpty()
            if (titular.isNotBlank() && titular != provId) {
                val nombreTitular = snapRuc.getString("nombre").orEmpty()
                throw IllegalStateException(
                    "El documento fiscal '$rucLimpio' ya está registrado como " +
                        "'${nombreTitular.ifBlank { "otro proveedor" }}' en la agenda de la farmacia. " +
                        "Ábrelo y úsalo en esta sede; no se puede duplicar."
                )
            }
        }
        if (snapNombre?.exists() == true) {
            val titular = snapNombre.getString("proveedorId").orEmpty()
            if (titular.isNotBlank() && titular != provId) {
                throw IllegalStateException(
                    "Ya existe el proveedor '$nomLimpio' en la agenda de la farmacia. " +
                        "Ábrelo y edítalo ahí."
                )
            }
        }
    }

    /**
     * Edita la identidad maestra y, si hace falta, la ficha operativa de la
     * sede. La identidad se escribe SOLO en la maestra; la hija solo recibe su
     * mínimo de pedido y el enlace `maestroId`.
     *
     * TODAS las lecturas primero, TODAS las escrituras después.
     */
    @Suppress("LongParameterList")
    internal fun aplicarEdicionProveedorEnTx(
        tx: Transaction,
        maestroRef: DocumentReference,
        maestroNombresCol: CollectionReference,
        maestroNombreRef: DocumentReference,
        maestroRucCol: CollectionReference,
        maestroRucRef: DocumentReference,
        localRef: DocumentReference,
        provId: String,
        nomLimpio: String,
        nomKey: String,
        rucLimpio: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double,
        fotoOriginal: Map<String, Any?>?,
        sedeId: String,
        sedeNombre: String
    ) {
        // 1. TODAS LAS LECTURAS PRIMERO
        val snapMaestro = tx.get(maestroRef)
        val snapMaestroNombre = tx.get(maestroNombreRef)
        val snapMaestroRuc = tx.get(maestroRucRef)
        val snapLocal = tx.get(localRef)

        val maestroExiste = snapMaestro.exists()
        val oldMaestroKey = snapMaestro.getString("nombreKey")?.trim()
            .takeIf { !it.isNullOrBlank() }
            .orEmpty()
        val oldMaestroRuc = snapMaestro.getString("idFiscal")?.trim().orEmpty()
        val oldMaestroNombreRef = if (maestroExiste && oldMaestroKey.isNotBlank() &&
            oldMaestroKey != nomKey
        ) {
            maestroNombresCol.document(oldMaestroKey)
        } else null
        val snapOldMaestroNombre = oldMaestroNombreRef?.let { tx.get(it) }
        val oldMaestroRucRef = if (maestroExiste && oldMaestroRuc.isNotBlank() &&
            !oldMaestroRuc.equals(rucLimpio, ignoreCase = true)
        ) {
            maestroRucCol.document(oldMaestroRuc)
        } else null
        val snapOldMaestroRuc = oldMaestroRucRef?.let { tx.get(it) }

        validarCandadosMaestros(
            snapNombre = snapMaestroNombre,
            snapRuc = snapMaestroRuc,
            provId = provId,
            nomLimpio = nomLimpio,
            rucLimpio = rucLimpio
        )

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        if (!maestroExiste) {
            // La identidad no existía: nace completa con esta sede.
            tx.set(
                maestroRef,
                ProveedorContrato.fichaMaestraCreacion(
                    provId = provId,
                    nomLimpio = nomLimpio,
                    nomKey = nomKey,
                    rucLimpio = rucLimpio,
                    contacto = contacto,
                    telefono = telefono,
                    email = email,
                    direccion = direccion,
                    sedeId = sedeId,
                    sedeNombre = sedeNombre
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
            tx.set(
                maestroNombreRef,
                ProveedorContrato.reservaNombre(provId, FieldValue.serverTimestamp(), true)
            )
            if (rucLimpio.isNotBlank()) {
                tx.set(
                    maestroRucRef,
                    ProveedorContrato.reservaRuc(provId, nomLimpio, FieldValue.serverTimestamp(), true)
                )
            }
        } else {
            val dataMaestro = ProveedorContrato.fichaMaestraEdicionParcial(
                provId = provId,
                nomLimpio = nomLimpio,
                nomKey = nomKey,
                rucLimpio = rucLimpio,
                contacto = contacto,
                telefono = telefono,
                email = email,
                direccion = direccion,
                fichaOriginal = fotoOriginal
            ).toMutableMap().apply {
                put("sedes", mapOf(sedeId to ProveedorContrato.entradaSede(sedeNombre, true)))
            }
            // Editar la identidad no la reactiva.
            dataMaestro.remove("activo")
            tx.set(maestroRef, dataMaestro, com.google.firebase.firestore.SetOptions.merge())

            // El nombre y el RUC se liberan/reservan en la MISMA transacción.
            if (oldMaestroKey != nomKey) {
                if (oldMaestroNombreRef != null && snapOldMaestroNombre?.exists() == true) {
                    val titularViejo = snapOldMaestroNombre.getString("proveedorId")
                    if (titularViejo.isNullOrBlank() || titularViejo == provId) {
                        tx.delete(oldMaestroNombreRef)
                    }
                }
                tx.set(
                    maestroNombreRef,
                    ProveedorContrato.reservaNombre(provId, FieldValue.serverTimestamp(), false)
                )
            } else {
                tx.set(
                    maestroNombreRef,
                    ProveedorContrato.reservaNombre(provId, FieldValue.serverTimestamp(), false),
                    com.google.firebase.firestore.SetOptions.merge()
                )
            }

            val rucCambio = rucLimpio.isNotBlank() &&
                !oldMaestroRuc.equals(rucLimpio, ignoreCase = true)
            if (rucCambio) {
                if (oldMaestroRucRef != null && snapOldMaestroRuc?.exists() == true) {
                    val titularViejo = snapOldMaestroRuc.getString("proveedorId")
                    if (titularViejo.isNullOrBlank() || titularViejo == provId) {
                        tx.delete(oldMaestroRucRef)
                    }
                }
                tx.set(
                    maestroRucRef,
                    ProveedorContrato.reservaRuc(provId, nomLimpio, FieldValue.serverTimestamp(), false)
                )
            } else if (rucLimpio.isNotBlank()) {
                tx.set(
                    maestroRucRef,
                    ProveedorContrato.reservaRuc(provId, nomLimpio, FieldValue.serverTimestamp(), false),
                    com.google.firebase.firestore.SetOptions.merge()
                )
            }
        }

        // La ficha de la sede solo guarda operación y dinero.
        if (snapLocal.exists()) {
            tx.set(
                localRef,
                ProveedorContrato.fichaLocalEdicionParcial(provId, montoMinimo, fotoOriginal),
                com.google.firebase.firestore.SetOptions.merge()
            )
        } else {
            tx.set(
                localRef,
                ProveedorContrato.fichaLocalCreacion(provId, montoMinimo),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }
    }

    /**
     * Cuerpo de la transacción de baja atómica Todo-o-Nada (R9, R25).
     * Ejecuta TODAS las lecturas primero y TODAS las escrituras después,
     * unificando la baja de la ficha, la limpieza de carritos, la reasignación/desvinculación
     * de productos y el asiento de auditoría en el mismo acto transaccional.
     *
     * La verdad se decide AQUÍ, no en la pantalla (F2, R26):
     * - Si otra terminal ya archivó al proveedor con OTRA decisión, la baja se rechaza sin
     *   escribir nada. Si la decisión es la misma, el resultado ya está alcanzado.
     * - Si quedan productos por mover, el reintento continúa la MISMA operación: reutiliza
     *   la huella y el total originales de la firma, conserva quién archivó primero y deja
     *   sus asientos marcados como continuación (F4).
     * - El proveedor destino solo se revalida cuando de verdad hay productos que mover.
     * - El borrador de reposición se vuelve a comprobar adentro con la clave canónica
     *   `prov_<id>` (la misma que usan el preflight y el escritor del carrito).
     * (Los pedidos en camino se comprueban en el preflight justo antes de abrir la transacción:
     * Firestore no permite leer una búsqueda dentro de una transacción, y fingir que sí
     * dejaría el hueco abierto sin decirlo.)
     *
     * @param modoBaja Decisión tomada sobre los productos.
     * @param operacionIdBaja Huella del intento que nace en esta llamada (se firma si la ficha aún está activa).
     * @param totalProductosBaja Total real de productos del intento que nace en esta llamada.
     * @param construirAuditoria Construye el asiento del bloque con la huella y el total efectivos.
     * @param destinoRef Ficha del proveedor destino cuando se transfieren productos; null si no hay destino.
     * @param claveCarritoDe Clave del borrador por nombre (dueña: CarritoReposicionDatos).
     * @param claveCarritoPorId Clave canónica del borrador por ID, `prov_<id>`.
     * @return Qué ocurrió: si el resultado ya estaba completo y la firma efectiva de la operación.
     */
    internal fun aplicarBajaEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        carritoCol: CollectionReference,
        ahoraMs: Long,
        usuarioEmail: String,
        modoBaja: ProveedorContrato.ModoBaja,
        operacionIdBaja: String,
        totalProductosBaja: Int,
        productosUpdates: List<Pair<DocumentReference, Map<String, Any>>> = emptyList(),
        construirAuditoria: ((operacionId: String, totalProductos: Int, esContinuacion: Boolean) -> Pair<DocumentReference, Map<String, Any>>)? = null,
        destinoRef: DocumentReference? = null,
        destinoMaestroRef: DocumentReference? = null,
        claveCarritoDe: (String) -> String,
        claveCarritoPorId: (String) -> String,
        sede: SedeMaestra? = null
    ): ResultadoTransaccionBaja {
        // 1. TODAS LAS LECTURAS PRIMERO (Regla Cloud Firestore: All reads must precede all writes)
        val snap = tx.get(docRef)
        if (!snap.exists()) throw IllegalStateException("El proveedor no existe o ya fue retirado.")
        // Identidad global: se lee antes de escribir para saber si quedan otras sedes.
        val snapMaestro = sede?.let { tx.get(it.ref) }
        if (snapMaestro?.exists() != true) {
            throw IllegalStateException(
                "La ficha maestra del proveedor no existe en la agenda de la farmacia. " +
                    "Actualiza la lista antes de archivarlo."
            )
        }

        val provNombre = (snapMaestro.getString("nombre") ?: "").trim()
        val destinoId = destinoRef?.id.orEmpty()

        // La firma de la baja es la decisión original completa: modo, destino, huella y total.
        val yaArchivado = snap.getBoolean("activo") == false
        val mismaFirma = yaArchivado &&
            snap.getString("bajaModo") == modoBaja.name &&
            snap.getString("bajaDestinoId").orEmpty() == destinoId

        if (yaArchivado && !mismaFirma) {
            throw IllegalStateException(
                "Este proveedor ya fue archivado. Si tu decisión sobre los productos es la misma, no hay " +
                    "nada que hacer: el resultado ya quedó guardado. Si querías moverlos a otro destino o " +
                    "desvincularlos, reactiva el proveedor y repite la baja."
            )
        }

        val esContinuacion = yaArchivado && productosUpdates.isNotEmpty()
        val yaEstabaCompleto = yaArchivado && productosUpdates.isEmpty()
        val operacionIdEfectivo = if (yaArchivado) snap.getString("bajaOperacionId").orEmpty() else operacionIdBaja
        val totalProductosEfectivo = if (yaArchivado) {
            (snap.get("bajaTotalProductos") as? Number)?.toInt() ?: 0
        } else {
            totalProductosBaja
        }

        if (esContinuacion && operacionIdEfectivo.isBlank()) {
            throw IllegalStateException(
                "Este proveedor ya fue archivado, pero no quedó registrada la operación de productos de esta baja. " +
                    "Reactívalo y repite la baja para mover los productos que faltan."
            )
        }

        // Lectura previa del carrito por nombre
        val carritoPorNombreRef = if (provNombre.isNotBlank()) {
            carritoCol.document(claveCarritoDe(provNombre))
        } else null
        val snapCarroNombre = carritoPorNombreRef?.let { tx.get(it) }

        // Lectura previa del carrito por ID con su clave canónica (`prov_<id>`): la misma que
        // escribe el carrito y que ya comprueba el preflight. El ID crudo no coincidía en
        // fichas legadas (por ejemplo "prov-1") y dejaba vivo un borrador que nadie ve.
        val carritoPorIdRef = carritoCol.document(claveCarritoPorId(docRef.id))
        val snapCarroId = if (carritoPorIdRef.path != carritoPorNombreRef?.path) {
            tx.get(carritoPorIdRef)
        } else null

        // El destino solo se lee y revalida cuando hay productos que mover de verdad.
        val snapDestino = if (destinoRef != null && productosUpdates.isNotEmpty()) tx.get(destinoRef) else null
        val snapDestinoMaestro = if (destinoMaestroRef != null && productosUpdates.isNotEmpty()) {
            tx.get(destinoMaestroRef)
        } else null

        // 1.b Comprobaciones del servidor antes de escribir una sola letra
        if (carritoTieneItems(snapCarroNombre) || carritoTieneItems(snapCarroId)) {
            throw IllegalStateException("Tiene borrador de reposición con productos pendientes, no se puede archivar.")
        }
        if (destinoRef != null && productosUpdates.isNotEmpty()) {
            if (destinoRef.id == docRef.id) {
                throw IllegalStateException("No puedes transferir los productos al mismo proveedor que se archiva.")
            }
            val destinoActivo = (snapDestinoMaestro?.getBoolean("activo") ?: false) &&
                (snapDestino?.getBoolean("activo") ?: true)
            val destinoNombre = (snapDestinoMaestro?.getString("nombre") ?: "").trim()
            if (!destinoActivo) {
                throw IllegalStateException(
                    "El proveedor destino '${destinoNombre.ifBlank { destinoRef.id }}' ya no está activo (alguien lo archivó en otra terminal). Elige otro destino."
                )
            }
        }

        // El resultado ya está alcanzado: no se escribe nada ni se toca la firma original.
        if (yaEstabaCompleto) {
            return ResultadoTransaccionBaja(
                yaEstabaCompleto = true,
                operacionId = operacionIdEfectivo,
                totalProductos = totalProductosEfectivo,
                esContinuacion = false
            )
        }

        // 2. TODAS LAS ESCRITURAS DESPUÉS
        // Solo una baja nueva firma la ficha. La continuación conserva quién archivó primero.
        if (!yaArchivado) {
            tx.update(
                docRef,
                ProveedorContrato.fichaBaja(
                    modo = modoBaja,
                    destinoId = destinoId,
                    operacionId = operacionIdEfectivo,
                    totalProductos = totalProductosEfectivo,
                    ahoraMs = ahoraMs,
                    usuarioEmail = usuarioEmail
                )
            )
        }

        if (snapCarroNombre != null && snapCarroNombre.exists()) {
            tx.delete(carritoPorNombreRef)
        }
        if (snapCarroId != null && snapCarroId.exists()) {
            tx.delete(carritoPorIdRef)
        }

        // La pausa en esta sede se refleja en la identidad global. Si era la
        // última sede activa, la identidad completa queda archivada; si otras
        // sedes siguen usándolo, ellas conservan su ficha y su dinero.
        if (sede != null && !yaArchivado && snapMaestro?.exists() == true) {
            val quedanOtrasSedes = AgendaProveedores.algunaOtraSedeActiva(
                sedes = snapMaestro.get("sedes"),
                sedeActualId = sede.sedeId
            )
            tx.set(
                sede.ref,
                ProveedorContrato.fichaMaestraBajaEnSede(
                    sedeId = sede.sedeId,
                    sedeNombre = sede.sedeNombre,
                    quedanOtrasSedes = quedanOtrasSedes,
                    ahoraMs = ahoraMs,
                    usuarioEmail = usuarioEmail
                ),
                com.google.firebase.firestore.SetOptions.merge()
            )
        }

        for ((prodRef, updates) in productosUpdates) {
            tx.update(prodRef, updates)
        }

        if (productosUpdates.isNotEmpty()) {
            construirAuditoria?.invoke(operacionIdEfectivo, totalProductosEfectivo, esContinuacion)
                ?.let { (auditoriaDocRef, auditoriaData) -> tx.set(auditoriaDocRef, auditoriaData) }
        }

        return ResultadoTransaccionBaja(
            yaEstabaCompleto = false,
            operacionId = operacionIdEfectivo,
            totalProductos = totalProductosEfectivo,
            esContinuacion = esContinuacion
        )
    }

    /**
     * ¿Este carrito guardado tiene productos pendientes? UNA sola regla (R25) con dos lecturas:
     * la del preflight y la de la transacción, para que nunca digan cosas distintas.
     *
     * @param snap Documento del carrito (null cuando no había carrito que leer).
     * @return true si hay al menos una cantidad mayor que cero.
     */
    internal fun carritoTieneItems(
        snap: com.google.firebase.firestore.DocumentSnapshot?
    ): Boolean {
        if (snap?.exists() != true) return false
        val itemsRaw = snap.get("items") as? Map<*, *> ?: return false
        return itemsRaw.any { (_, valor) ->
            val detalle = valor as? Map<*, *>
            val cantidad = (detalle?.get("cantidad") as? Number)?.toInt() ?: (valor as? Number)?.toInt() ?: 0
            cantidad > 0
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
                return Result.failure(
                    FalloLoteParcialException(
                        procesados = totalExitosos,
                        total = idsLimpios.size,
                        causaOriginal = e,
                        mensaje = mensajeDetallado
                    )
                )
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

    /**
     * Identificador estable del registro de auditoría de un bloque.
     *
     * El reintento del mismo intento escribe sobre el mismo documento en vez
     * de crear copias: mismo intento y mismo bloque, mismo identificador.
     *
     * @param operacionId Huella estable del intento completo.
     * @param indiceBloque Posición del bloque dentro del intento (empieza en 0).
     * @return Identificador único y repetible del documento de auditoría.
     */
    internal fun idAuditoriaBloque(operacionId: String, indiceBloque: Int): String =
        "${operacionId.trim()}-bloque-$indiceBloque"

    /**
     * Marca de tiempo del historial con el reloj del servidor (F2).
     *
     * El historial vive dentro de un arreglo y ahí el centinela del servidor
     * está prohibido: la marca es una fecha real con la hora corregida por el
     * servidor (HoraServidor, dueña única), igual que la auto-vinculación al
     * recibir. Nunca el reloj crudo de la tablet.
     *
     * @return Fecha lista para el campo hastaEl del historial.
     */
    internal fun marcaHistorialServidor(): com.google.firebase.Timestamp =
        com.google.firebase.Timestamp(Date(HoraServidor.ahoraMs()))

    /**
     * Estado vivo de los proveedores para la pantalla.
     *
     * Primero la caché local y después el servidor; si la red falla,
     * [ObservadorCatalogoFirestore] se reconecta solo, sin botón "Reintentar".
     *
     * @return Flujo de estados (Cargando / Disponible / SinAcceso).
     */
    fun observarProveedoresEstado(): Flow<EstadoCatalogo<Proveedor>> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            return flowOf(
                EstadoCatalogo.SinAcceso("No hay una farmacia activa para cargar los proveedores.")
            )
        }
        val sedeId = SessionManager.sucursalIdEfectiva
        val agendaGlobal = ObservadorCatalogoFirestore.observar(
            consulta = FarmadonPaths.proveedoresMaestros(db, clienteId)
                .orderBy("nombre", Query.Direction.ASCENDING),
            nombreCatalogo = "la agenda de proveedores",
            mapear = ::mapearMaestro
        )
        val fichasDeLaSede = ObservadorCatalogoFirestore.observar(
            // La ficha hija ya NO tiene `nombre`: su identidad vive solo en la
            // maestra. Ordenar por nombre aquí vaciaría la escucha. La pantalla
            // ordena después con la identidad combinada.
            consulta = FarmadonPaths.proveedores(db, clienteId, sedeId),
            nombreCatalogo = "los proveedores",
            mapear = ::mapearProveedor
        )
        return combine(agendaGlobal, fichasDeLaSede) { estadoAgenda, estadoSede ->
            val resultado: EstadoCatalogo<Proveedor> = when {
                estadoAgenda is EstadoCatalogo.SinAcceso -> estadoAgenda
                estadoSede is EstadoCatalogo.SinAcceso -> estadoSede
                estadoAgenda is EstadoCatalogo.Disponible &&
                    estadoSede is EstadoCatalogo.Disponible ->
                    EstadoCatalogo.Disponible(
                        items = AgendaProveedores.combinar(
                            maestros = estadoAgenda.items,
                            locales = estadoSede.items
                        ),
                        sincronizando = estadoAgenda.sincronizando || estadoSede.sincronizando
                    )
                estadoAgenda is EstadoCatalogo.Disponible ->
                    EstadoCatalogo.Disponible(
                        items = AgendaProveedores.combinar(estadoAgenda.items, emptyList()),
                        sincronizando = true
                    )
                estadoSede is EstadoCatalogo.Disponible ->
                    EstadoCatalogo.Disponible(
                        items = AgendaProveedores.combinar(emptyList(), estadoSede.items),
                        sincronizando = true
                    )
                else -> EstadoCatalogo.Cargando
            }
            resultado
        }
    }

    /**
     * Compatibilidad para las pantallas que ya consumen una lista plana.
     *
     * Emite la lista en cada lectura (incluida la de caché) y, ante un error
     * definitivo, avisa por [onErrorEscucha] y termina con la causa. Las
     * pantallas nuevas deben usar [observarProveedoresEstado].
     *
     * @param onErrorEscucha Aviso opcional con el mensaje humano del error.
     * @return Flujo de listas de proveedores.
     */
    fun observarProveedores(onErrorEscucha: ((String) -> Unit)? = null): Flow<List<Proveedor>> =
        observarProveedoresEstado().transform { estado ->
            when (estado) {
                is EstadoCatalogo.Disponible -> emit(estado.items)
                is EstadoCatalogo.SinAcceso -> {
                    onErrorEscucha?.invoke(estado.mensaje)
                    throw IllegalStateException(estado.mensaje)
                }

                EstadoCatalogo.Cargando -> Unit
            }
        }

    /**
     * Traduce la ficha operativa de una sede a su modelo.
     *
     * La identidad NO vive aquí: nombre, RUC, contacto, teléfono, email y
     * dirección se leen de la ficha maestra. Este documento solo aporta el
     * mínimo de pedido, el saldo, el historial y el estado local.
     *
     * @param doc Documento de `sucursales/{s}/proveedores`.
     * @return Ficha operativa lista para combinarse con la maestra.
     */
    private fun mapearProveedor(doc: DocumentSnapshot): Proveedor {
        val montoMinimoPedido = doc.getDouble("montoMinimoPedido")
            ?: (doc.get("montoMinimoPedido") as? Number)?.toDouble()
            ?: 0.0
        val saldoAFavor = doc.getDouble("saldoAFavor")
            ?: (doc.get("saldoAFavor") as? Number)?.toDouble()
            ?: 0.0
        val historialRaw = doc.get("historialSaldoAFavor") as? List<*>
        val historialSaldo = historialRaw?.mapNotNull { m ->
            (m as? Map<*, *>)?.let { mapearMovimientoHistorial(it) }
        } ?: emptyList()
        val historialEstadoRaw = doc.get(ProveedorContrato.CAMPO_HISTORIAL_ESTADO) as? List<*>
        val historialEstado = historialEstadoRaw?.mapNotNull { e ->
            (e as? Map<*, *>)?.let { mapearEntradaHistorialEstado(it) }
        } ?: emptyList()
        return Proveedor(
            id = doc.id,
            nombre = "",
            montoMinimoPedido = montoMinimoPedido,
            saldoAFavor = saldoAFavor,
            historialSaldoAFavor = historialSaldo,
            activo = doc.getBoolean("activo") ?: true,
            desactivadoElMs = (doc.get("desactivadoElMs") as? Number)?.toLong() ?: 0L,
            desactivadoPorEmail = doc.getString("desactivadoPorEmail") ?: "",
            historialEstado = historialEstado
        )
    }

    /**
     * Traduce una identidad de la agenda global a su modelo.
     *
     * El dinero y el mínimo de pedido no viven aquí: nacen en cero y la
     * combinación con la ficha local los completa. Así una sede nunca ve el
     * saldo de otra (R1).
     *
     * @param doc Documento de `proveedores_maestros`.
     * @return Identidad global o null si no tiene nombre.
     */
    private fun mapearMaestro(doc: DocumentSnapshot): Proveedor? {
        val nombre = doc.getString("nombre") ?: ""
        if (nombre.isBlank()) return null
        val sedesRaw = doc.get("sedes")
        val activo = doc.getBoolean("activo") ?: true
        return Proveedor(
            id = doc.id,
            nombre = nombre,
            idFiscal = doc.getString("idFiscal") ?: "",
            contacto = doc.getString("contacto") ?: "",
            telefono = doc.getString("telefono") ?: "",
            email = doc.getString("email") ?: "",
            direccion = doc.getString("direccion") ?: "",
            montoMinimoPedido = 0.0,
            saldoAFavor = 0.0,
            historialSaldoAFavor = emptyList(),
            activo = activo,
            desactivadoElMs = 0L,
            desactivadoPorEmail = "",
            historialEstado = emptyList(),
            sedesCompartidas = AgendaProveedores.contarSedesActivas(sedesRaw),
            soloEnAgenda = true,
            archivadoGlobal = !activo
        )
    }

    suspend fun registrarOActualizarProveedor(
        proveedor: Proveedor,
        fichaOriginal: Map<String, Any?>? = null
    ): Result<String> {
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
        val validacionDoc = com.app.administradorfarmadon.compras.logica.ProveedorDocumentoValidator.evaluar(
            documentoBruto = rucLimpio,
            paisIso = paisProv,
            permiteDni = true
        )
        if (!validacionDoc.esValido) {
            return Result.failure(
                Exception(
                    validacionDoc.mensajeAlGuardar
                        ?: "El documento fiscal del proveedor no cumple el formato de tu país (${com.app.administradorfarmadon.compartido.logica.ConfigNacional.descripcionDocs(paisProv)})."
                )
            )
        }

        return try {
            val sucursalId = SessionManager.sucursalIdEfectiva
            val sucursalNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
            val localCol = FarmadonPaths.proveedores(db, clienteId, sucursalId)

            val nomKey = llaveNombre(nomLimpio)
            // El id es determinista (nace del documento fiscal y, si faltara, del nombre).
            // Sirve para distinguir el REINTENTO de este mismo intento —cuando el internet
            // cortó la respuesta pero el proveedor sí quedó guardado— de un proveedor
            // realmente distinto, y no responder un "ya existe" falso (R9, F10).
            val provId = proveedor.id.ifBlank {
                if (rucLimpio.isNotBlank()) "prov_$rucLimpio"
                else if (nomKey.isNotBlank()) "prov_$nomKey"
                else UUID.randomUUID().toString()
            }

            // Agenda global: el mismo RUC o nombre no puede pertenecer a dos
            // proveedores de la farmacia, aunque estén en sedes distintas.
            // La consulta avisa temprano; la transacción lo vuelve a decidir con
            // los candados maestros (R26: dos tablets, una gana).
            val maestrosCol = FarmadonPaths.proveedoresMaestros(db, clienteId)
            val maestrosNombresCol = FarmadonPaths.proveedoresMaestrosNombres(db, clienteId)
            val maestrosRucCol = FarmadonPaths.proveedoresMaestrosRuc(db, clienteId)
            if (rucLimpio.isNotBlank()) {
                val qRucGlobal = maestrosCol.whereEqualTo("idFiscal", rucLimpio).limit(2).get().await()
                val dupGlobal = qRucGlobal.documents.firstOrNull { it.id != provId }
                if (dupGlobal != null) {
                    val dupNombre = dupGlobal.getString("nombre") ?: "registrado"
                    return Result.failure(
                        Exception(
                            "El documento fiscal $rucLimpio ya está registrado como '$dupNombre' " +
                                "en la agenda de la farmacia. Ábrelo y úsalo en esta sede; no se puede duplicar."
                        )
                    )
                }
            }
            val qNombreGlobal = maestrosCol.whereEqualTo("nombreKey", nomKey).limit(2).get().await()
            val dupNombreGlobal = qNombreGlobal.documents.firstOrNull { it.id != provId }
            if (dupNombreGlobal != null) {
                val existente = dupNombreGlobal.getString("nombre") ?: nomLimpio
                return Result.failure(
                    Exception(
                        "Ya existe el proveedor '$existente' en la agenda de la farmacia. " +
                            "Ábrelo y edítalo ahí."
                    )
                )
            }
            val telLimpio = proveedor.telefono.trim()
            val telNorm = normalizarTelefonoProveedor(telLimpio)
            if (telNorm.length >= 6) {
                val candidatosTel = listOf(telLimpio, telNorm).distinct().filter { it.isNotBlank() }
                for (valorTel in candidatosTel) {
                    val qTelGlobal = maestrosCol.whereEqualTo("telefono", valorTel).limit(2).get().await()
                    val dupTel = qTelGlobal.documents.firstOrNull { it.id != provId }
                    if (dupTel != null) {
                        val nombreDup = dupTel.getString("nombre") ?: "existente"
                        return Result.failure(
                            Exception(
                                "El teléfono $telLimpio ya está vinculado al proveedor '$nombreDup' en la agenda de la farmacia."
                            )
                        )
                    }
                }
            }
            val emailLimpio = proveedor.email.trim()
            val emailNorm = normalizarEmailProveedor(emailLimpio)
            if (emailNorm.isNotEmpty()) {
                val candidatosEmail = listOf(emailLimpio, emailNorm).distinct().filter { it.isNotBlank() }
                for (valorEmail in candidatosEmail) {
                    val qEmailGlobal = maestrosCol.whereEqualTo("email", valorEmail).limit(2).get().await()
                    val dupEmail = qEmailGlobal.documents.firstOrNull { it.id != provId }
                    if (dupEmail != null) {
                        val nombreDup = dupEmail.getString("nombre") ?: "existente"
                        return Result.failure(
                            Exception(
                                "El correo $emailLimpio ya está vinculado al proveedor '$nombreDup' en la agenda de la farmacia."
                            )
                        )
                    }
                }
            }

            val maestroRef = maestrosCol.document(provId)
            val maestroNombreRef = maestrosNombresCol.document(nomKey)
            val maestroRucRef = maestrosRucCol.document(rucLimpio)
            val localRef = localCol.document(provId)
            val esCreacion = proveedor.id.isBlank()

            if (esCreacion) {
                db.runTransaction { tx ->
                    aplicarCreacionProveedorEnTx(
                        tx = tx,
                        maestroRef = maestroRef,
                        maestroNombreRef = maestroNombreRef,
                        maestroRucRef = maestroRucRef,
                        localRef = localRef,
                        provId = provId,
                        nomLimpio = nomLimpio,
                        nomKey = nomKey,
                        rucLimpio = rucLimpio,
                        contacto = proveedor.contacto.trim(),
                        telefono = proveedor.telefono.trim(),
                        email = proveedor.email.trim(),
                        direccion = proveedor.direccion.trim(),
                        montoMinimo = proveedor.montoMinimoPedido,
                        sedeId = sucursalId,
                        sedeNombre = sucursalNombre
                    )
                }.await()
            } else {
                db.runTransaction { tx ->
                    aplicarEdicionProveedorEnTx(
                        tx = tx,
                        maestroRef = maestroRef,
                        maestroNombresCol = maestrosNombresCol,
                        maestroNombreRef = maestroNombreRef,
                        maestroRucCol = maestrosRucCol,
                        maestroRucRef = maestroRucRef,
                        localRef = localRef,
                        provId = provId,
                        nomLimpio = nomLimpio,
                        nomKey = nomKey,
                        rucLimpio = rucLimpio,
                        contacto = proveedor.contacto.trim(),
                        telefono = proveedor.telefono.trim(),
                        email = proveedor.email.trim(),
                        direccion = proveedor.direccion.trim(),
                        montoMinimo = proveedor.montoMinimoPedido,
                        fotoOriginal = fichaOriginal,
                        sedeId = sucursalId,
                        sedeNombre = sucursalNombre
                    )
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
     * Toda vinculación, desvinculación o reasignación masiva pasa exclusivamente
     * por esta función. La auto-vinculación al recibir vive dentro de la
     * transacción de ingreso (misma atomicidad que el stock) pero escribe con
     * estos mismos constructores: misma forma, mismo historial (R25).
     * Escribe proveedorId + espejo proveedorNombre y proveedor, limpia campos legados
     * (proveedorBaseNombre, distribuidor), agrega historialProveedores (F2: hora del servidor)
     * y genera la auditoría correspondiente con identificador estable por bloque:
     * reintentar el mismo intento no crea registros duplicados.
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
            // Un solo reloj (F2): fecha real con hora del servidor (ver marcaHistorialServidor).
            val ahoraTimestamp = marcaHistorialServidor()

            // Formato de historial retrocompatible y consistente con el contrato histórico (C.8):
            // proveedorId, proveedorNombre, hastaEl, cambiadoPorEmail, mas accion y operacionId
            val accionHistorial = motivo.ifBlank { if (!esDesvincular) "ASIGNACION_PROVEEDOR" else "DESVINCULACION_PROVEEDOR" }
            val entradaHistorial = entradaHistorialVinculo(
                proveedorId = nuevoProvId,
                proveedorNombre = nuevoProvNombre,
                hastaEl = ahoraTimestamp,
                cambiadoPorEmail = usuarioEmail,
                accion = accionHistorial,
                operacionId = operacionId
            )

            // Eliminación atómica real con FieldValue.delete() (B.1)
            val updates: Map<String, Any> = if (!esDesvincular) {
                camposVinculo(nuevoProvId, nuevoProvNombre, entradaHistorial) +
                    ("actualizadoEl" to FieldValue.serverTimestamp())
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

                val claveBloque = idAuditoriaBloque(operacionId, indice)
                val auditDoc = colAuditorias.document(claveBloque)
                val auditData = mapOf(
                    "id" to auditDoc.id,
                    "operacionId" to operacionId,
                    "claveBloque" to claveBloque,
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
                if (carritoTieneItems(snap)) return true
            }
            false
        } catch (_: Exception) {
            // Fail-closed (C2): ante cualquier falla de red/servidor no arriesga archivar con items pendientes
            true
        }
    }

    /**
     * C2: Preflight para verificar si un proveedor puede darse de baja / archivarse.
     *
     * Retorna éxito si no tiene pedidos en curso ni borrador de reposición con
     * productos. La deuda y las facturas pendientes NO bloquean el archivado:
     * siguen vivas y cobrables en "Cuentas por pagar".
     *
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
            // La identidad vive solo en la agenda global. La ficha local puede
            // no existir todavía; la baja se valida igual contra esta sede.
            val maestro = FarmadonPaths.proveedoresMaestros(db, clienteId)
                .document(provId).get().await()
            if (!maestro.exists()) {
                return Result.failure(IllegalStateException("El proveedor no existe en la agenda de la farmacia."))
            }
            val provNombre = (maestro.getString("nombre") ?: "").trim()

            // 1. Pedidos en curso (estado in listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")).
            // Solo existen en abiertos: el historial no se consulta.
            val estadosEnCurso = listOf("BORRADOR", "ENVIADO", "ENTREGA_PARCIAL")
            val pedidosSnap = FarmadonPaths.pedidosAbiertos(db, clienteId, sucursalId)
                .whereEqualTo("proveedorId", provId).limit(51).get().await()
            val pedidosEnCursoId = pedidosSnap.documents.filter { doc ->
                val st = doc.getString("estado") ?: ""
                st in estadosEnCurso
            }
            val pedidosEnCursoNombre = if (provNombre.isNotBlank()) {
                FarmadonPaths.pedidosAbiertos(db, clienteId, sucursalId)
                    .whereEqualTo("proveedorNombre", provNombre).limit(51).get().await()
                    .documents.filter { doc ->
                        val st = doc.getString("estado") ?: ""
                        st in estadosEnCurso
                    }
            } else emptyList()
            val pedidosEnCurso = (pedidosEnCursoId + pedidosEnCursoNombre).distinctBy { it.id }
            val cantPedidos = pedidosEnCurso.size
            if (cantPedidos > 0) {
                val txt = formatearCantidadPedidosEnCamino(cantPedidos)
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
     * PIEZA 3: Dar de baja a un proveedor en un solo acto atómico Todo-o-Nada (R9, R25).
     *
     * Oculta el proveedor de pedidos y listas activas sin destruir información contable,
     * compras, facturas, pedidos en tránsito ni saldos a favor.
     *
     * Si se proporcionan productos para reasignar o desvincular, se ejecutan junto con la baja de
     * la ficha y la limpieza de carritos: con 450 productos o menos todo viaja en una sola
     * transacción y, si algo falla, no se escribe nada (Cero Huérfanos). Por encima de ese tope el
     * primer bloque viaja en la transacción y el resto por lotes; si un lote cae, el resultado
     * dice exactamente cuántos productos quedaron movidos (F6: nunca un error que esconde un
     * avance parcial).
     *
     * Las decisiones se toman en el servidor, no en la pantalla (F2, R26): el proveedor destino,
     * el borrador de reposición y el estado real de la ficha se leen dentro de la transacción,
     * para que lo que haga otra terminal no se pierda en silencio. Si alguien ya archivó al
     * proveedor con la MISMA firma, el resultado se reconoce como alcanzado y no se reescribe
     * nada; si quedan productos, el reintento continúa la misma operación conservando la firma
     * original. Una firma distinta se rechaza con las dos salidas reales en el mensaje. Los
     * pedidos en camino se comprueban en el preflight inmediato previo, porque Firestore no
     * deja leer una búsqueda dentro de una transacción: ahí sí queda un hueco de milisegundos,
     * y está dicho en vez de fingirse imposible.
     *
     * @param clienteId Identificador de la farmacia.
     * @param sucursalId Identificador de la sucursal.
     * @param proveedorId Identificador del proveedor a archivar.
     * @param productosIds Lista de identificadores de productos a transferir o desvincular.
     * @param destino Proveedor activo receptor en caso de reasignación (null si se desvincula o conserva).
     * @param desvincularProductos true si se debe retirar el proveedor sin asignar uno nuevo.
     * @param usuarioEmail Correo de quien archiva.
     * @param usuarioNombre Nombre de quien archiva para la auditoría.
     * @return Result con el conteo real y si el resultado ya estaba completo.
     */
    suspend fun darDeBajaProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        productosIds: List<String> = emptyList(),
        destino: Proveedor? = null,
        desvincularProductos: Boolean = false,
        usuarioEmail: String = "",
        usuarioNombre: String = "Administración"
    ): Result<ResultadoBajaProveedor> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            // Re-validación rápida antes de baja
            val pre = validarPuedeDarDeBaja(clienteId, sucursalId, provId)
            if (pre.isFailure) return Result.failure(pre.exceptionOrNull() ?: IllegalStateException("No puede darse de baja."))

            val sedeNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
            val sedeMaestra = SedeMaestra(
                ref = FarmadonPaths.proveedoresMaestros(db, clienteId).document(provId),
                nombresCol = FarmadonPaths.proveedoresMaestrosNombres(db, clienteId),
                rucCol = FarmadonPaths.proveedoresMaestrosRuc(db, clienteId),
                sedeId = sucursalId,
                sedeNombre = sedeNombre
            )

            // Identidad usada aquí por primera vez: todavía no tiene ficha local.
            // Se pausa en esta sede sin tocar productos, pedidos ni dinero.
            val existeFichaLocal = FarmadonPaths.proveedores(db, clienteId, sucursalId)
                .document(provId).get().await().exists()
            if (!existeFichaLocal) {
                return pausarProveedorDeAgenda(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = provId,
                    usuarioEmail = usuarioEmail
                ).map { ResultadoBajaProveedor(productosMovidos = 0, yaEstabaCompleto = false) }
            }

            val idsLimpios = productosIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val esDesvincular = desvincularProductos && destino == null
            val esReasignar = destino != null
            val debeModificarProductos = idsLimpios.isNotEmpty() && (esDesvincular || esReasignar)
            // La firma nace de la DECISIÓN, no de si en este instante quedan productos: tras un
            // primer intento exitoso el catálogo puede venir vacío y la decisión sigue siendo la
            // misma. Así el reintento se reconoce en vez de acusar una terminal imaginaria.
            val modoBaja = when {
                esReasignar -> ProveedorContrato.ModoBaja.TRANSFERIR
                esDesvincular -> ProveedorContrato.ModoBaja.DESVINCULAR
                else -> ProveedorContrato.ModoBaja.CONSERVAR
            }

            val docRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val ahoraMs = HoraServidor.ahoraMs() // C.7: Hora de servidor oficial
            val carritoCol = FarmadonPaths.carritoReposicion(db, clienteId, sucursalId)
            val colInventario = FarmadonPaths.inventario(db, clienteId, sucursalId)
            val colAuditorias = FarmadonPaths.auditoria(db, clienteId, sucursalId)
            val repoPedidos = com.app.administradorfarmadon.compras.datos.PedidoCompraRepository()

            val nuevoProvId = destino?.id?.trim().orEmpty()
            val nuevoProvNombre = destino?.nombre?.trim().orEmpty()
            val motivo = if (esReasignar) "REASIGNACION_POR_BAJA" else "DESVINCULACION_POR_BAJA"
            val operacionId = if (debeModificarProductos) {
                huellaOperacion(idsLimpios, nuevoProvId, nuevoProvNombre, motivo, esDesvincular)
            } else ""
            val totalProductosBaja = if (debeModificarProductos) idsLimpios.size else 0
            val ahoraTimestamp = marcaHistorialServidor()

            val updatesProductos: Map<String, Any> = if (esReasignar) {
                val entradaHistorial = entradaHistorialVinculo(
                    proveedorId = nuevoProvId,
                    proveedorNombre = nuevoProvNombre,
                    hastaEl = ahoraTimestamp,
                    cambiadoPorEmail = usuarioEmail,
                    accion = motivo,
                    operacionId = operacionId
                )
                camposVinculo(nuevoProvId, nuevoProvNombre, entradaHistorial) + ("actualizadoEl" to FieldValue.serverTimestamp())
            } else if (esDesvincular) {
                val entradaHistorial = entradaHistorialVinculo(
                    proveedorId = "",
                    proveedorNombre = "",
                    hastaEl = ahoraTimestamp,
                    cambiadoPorEmail = usuarioEmail,
                    accion = motivo,
                    operacionId = operacionId
                )
                mapOf(
                    "proveedorId" to FieldValue.delete(),
                    "proveedorNombre" to FieldValue.delete(),
                    "proveedor" to FieldValue.delete(),
                    "proveedorBaseNombre" to FieldValue.delete(),
                    "distribuidor" to FieldValue.delete(),
                    "actualizadoEl" to FieldValue.serverTimestamp(),
                    "historialProveedores" to FieldValue.arrayUnion(entradaHistorial)
                )
            } else emptyMap()

            // Un solo dueño del asiento de auditoría (R25). La huella de la cadena es la de la
            // operación ORIGINAL; el documento se identifica por el intento actual para no
            // pisar bloques anteriores. Así tres reintentos siguen siendo una sola migración.
            fun auditoriaLote(
                indice: Int,
                totalLotes: Int,
                chunk: List<String>,
                operacionIdOriginal: String,
                totalProductosOriginal: Int,
                esContinuacion: Boolean
            ): Pair<DocumentReference, Map<String, Any>> {
                val claveBloque = idAuditoriaBloque(operacionId, indice)
                val auditDoc = colAuditorias.document(claveBloque)
                val data = mapOf(
                    "id" to auditDoc.id,
                    "operacionId" to operacionIdOriginal,
                    "intentoId" to operacionId,
                    "esContinuacion" to esContinuacion,
                    "claveBloque" to claveBloque,
                    "loteIndice" to indice,
                    "totalLotes" to totalLotes,
                    "tipo" to if (esReasignar) "ASIGNACION_PROVEEDOR_MASIVA" else "DESVINCULACION_PROVEEDOR_MASIVA",
                    "motivo" to motivo,
                    "proveedorDestinoId" to nuevoProvId,
                    "proveedorDestinoNombre" to nuevoProvNombre,
                    "productosAfectadosIds" to chunk,
                    "cantidadProductosLote" to chunk.size,
                    "cantidadTotalSolicitada" to totalProductosOriginal,
                    "usuarioEmail" to usuarioEmail,
                    "usuarioNombre" to usuarioNombre,
                    "fecha" to FieldValue.serverTimestamp()
                )
                return auditDoc to data
            }

            val destinoRef = destino?.let {
                FarmadonPaths.proveedores(db, clienteId, sucursalId).document(it.id)
            }
            val destinoMaestroRef = destino?.let {
                FarmadonPaths.proveedoresMaestros(db, clienteId).document(it.id)
            }

            if (!debeModificarProductos || idsLimpios.size <= 450) {
                val listaUpdatesProds = if (debeModificarProductos) {
                    idsLimpios.map { colInventario.document(it) to updatesProductos }
                } else emptyList()

                val resultadoTx = db.runTransaction { tx ->
                    aplicarBajaEnTransaccion(
                        tx = tx,
                        docRef = docRef,
                        carritoCol = carritoCol,
                        ahoraMs = ahoraMs,
                        usuarioEmail = usuarioEmail,
                        modoBaja = modoBaja,
                        operacionIdBaja = operacionId,
                        totalProductosBaja = totalProductosBaja,
                        productosUpdates = listaUpdatesProds,
                        construirAuditoria = if (debeModificarProductos) {
                            { idOriginal: String, totalOriginal: Int, esContinuacion: Boolean ->
                                auditoriaLote(0, 1, idsLimpios, idOriginal, totalOriginal, esContinuacion)
                            }
                        } else null,
                        destinoRef = destinoRef,
                        destinoMaestroRef = destinoMaestroRef,
                        claveCarritoDe = { nombre -> repoPedidos.claveCarritoDoc(nombre) },
                        claveCarritoPorId = { id -> repoPedidos.claveCarritoDocPorId(id) },
                        sede = sedeMaestra
                    )
                }.await()

                Result.success(
                    ResultadoBajaProveedor(
                        productosMovidos = if (resultadoTx.yaEstabaCompleto) {
                            0
                        } else if (debeModificarProductos) {
                            idsLimpios.size
                        } else {
                            0
                        },
                        yaEstabaCompleto = resultadoTx.yaEstabaCompleto,
                        esContinuacion = resultadoTx.esContinuacion
                    )
                )
            } else {
                // Caso extraordinario (> 450 productos): el primer bloque viaja en la transacción
                // junto con la baja de la ficha; los lotes siguientes siguen por separado.
                val chunks = idsLimpios.chunked(450)
                val primerChunk = chunks[0]
                val listaUpdatesPrimerChunk = primerChunk.map { colInventario.document(it) to updatesProductos }

                val resultadoTx = db.runTransaction { tx ->
                    aplicarBajaEnTransaccion(
                        tx = tx,
                        docRef = docRef,
                        carritoCol = carritoCol,
                        ahoraMs = ahoraMs,
                        usuarioEmail = usuarioEmail,
                        modoBaja = modoBaja,
                        operacionIdBaja = operacionId,
                        totalProductosBaja = totalProductosBaja,
                        productosUpdates = listaUpdatesPrimerChunk,
                        construirAuditoria = { idOriginal: String, totalOriginal: Int, esContinuacion: Boolean ->
                            auditoriaLote(0, chunks.size, primerChunk, idOriginal, totalOriginal, esContinuacion)
                        },
                        destinoRef = destinoRef,
                        destinoMaestroRef = destinoMaestroRef,
                        claveCarritoDe = { nombre -> repoPedidos.claveCarritoDoc(nombre) },
                        claveCarritoPorId = { id -> repoPedidos.claveCarritoDocPorId(id) },
                        sede = sedeMaestra
                    )
                }.await()

                if (resultadoTx.yaEstabaCompleto) {
                    return Result.success(ResultadoBajaProveedor(0, true))
                }

                // Total real de la operación completa, no solo de lo que quedó en este intento.
                val totalOperacion = resultadoTx.totalProductos
                val movidosAntes = (totalOperacion - idsLimpios.size).coerceAtLeast(0)

                // Lotes restantes: si uno cae, el mensaje dice cuánto quedó guardado de verdad
                // en lugar de un "error" que esconde el avance parcial (F6, R3).
                val resLotes = ejecutarPorLotes(idsLimpios.drop(450)) { chunk, indice, _ ->
                    val indiceReal = indice + 1 // el bloque 0 ya viajó dentro de la transacción
                    val batch = db.batch()
                    for (id in chunk) {
                        batch.update(colInventario.document(id), updatesProductos)
                    }
                    val (auditDoc, auditData) = auditoriaLote(
                        indiceReal,
                        chunks.size,
                        chunk,
                        resultadoTx.operacionId,
                        totalOperacion,
                        resultadoTx.esContinuacion
                    )
                    batch.set(auditDoc, auditData)
                    batch.commit().await()
                }
                if (resLotes.isFailure) {
                    val causa = resLotes.exceptionOrNull()
                    val movidosDeLotes = (causa as? FalloLoteParcialException)?.procesados ?: 0
                    val movidosTotal = movidosAntes + primerChunk.size + movidosDeLotes
                    val causaInterna = (causa as? FalloLoteParcialException)?.causaOriginal ?: causa
                    return Result.failure(
                        FalloLoteParcialException(
                            procesados = movidosTotal,
                            total = totalOperacion,
                            causaOriginal = causaInterna,
                            mensaje = "El proveedor quedó archivado y $movidosTotal de $totalOperacion productos " +
                                "fueron movidos. Faltan ${totalOperacion - movidosTotal} por mover " +
                                "(${causaInterna?.message ?: "error de conexión"}). Reintenta con la misma " +
                                "opción de productos y el mismo destino: lo ya movido no se duplica."
                        )
                    )
                }

                Result.success(
                    ResultadoBajaProveedor(
                        productosMovidos = idsLimpios.size,
                        yaEstabaCompleto = false,
                        esContinuacion = resultadoTx.esContinuacion
                    )
                )
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error dando de baja al proveedor $provId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Reactivar un proveedor previamente archivado.
     *
     * La reactivación y su entrada en el historial viajan en la misma transacción
     * (F4): quién la hizo y cuándo no se pierde, y la baja anterior tampoco. Si
     * otra terminal ya lo reactivó, el reintento no duplica la entrada ni pisa nada.
     *
     * @param usuarioEmail Correo de quien reactiva (queda en el historial).
     */
    /**
     * Pausa en esta sede una identidad de la agenda que aún no tenía ficha local.
     *
     * No hay productos, pedidos ni saldo local que tocar: la ficha nace ya
     * pausada con la identidad global y el historial de la baja. El dinero de
     * otras sedes no se lee ni se modifica (R1).
     */
    private suspend fun pausarProveedorDeAgenda(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        usuarioEmail: String
    ): Result<Unit> {
        return try {
            val maestroRef = FarmadonPaths.proveedoresMaestros(db, clienteId).document(proveedorId)
            val localRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(proveedorId)
            val sedeNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
            val ahoraMs = HoraServidor.ahoraMs()

            db.runTransaction { tx ->
                val snapMaestro = tx.get(maestroRef)
                if (!snapMaestro.exists()) {
                    throw IllegalStateException("El proveedor ya no existe en la agenda de la farmacia.")
                }

                // La ficha hija nace solo con operación y dinero. Cero identidad copiada.
                val fichaLocal = ProveedorContrato.fichaLocalCreacion(proveedorId, 0.0)
                    .toMutableMap()
                    .apply {
                        put("activo", false)
                        put("desactivadoElMs", ahoraMs)
                        put("desactivadoPorEmail", usuarioEmail.trim())
                        put(
                            ProveedorContrato.CAMPO_HISTORIAL_ESTADO,
                            listOf(
                                ProveedorContrato.entradaHistorialEstado(
                                    accion = ProveedorContrato.ACCION_ARCHIVADO,
                                    usuarioEmail = usuarioEmail,
                                    ahoraMs = ahoraMs
                                )
                            )
                        )
                    }
                tx.set(localRef, fichaLocal, com.google.firebase.firestore.SetOptions.merge())

                val quedanOtrasSedes = AgendaProveedores.algunaOtraSedeActiva(
                    sedes = snapMaestro.get("sedes"),
                    sedeActualId = sucursalId
                )
                tx.set(
                    maestroRef,
                    ProveedorContrato.fichaMaestraBajaEnSede(
                        sedeId = sucursalId,
                        sedeNombre = sedeNombre,
                        quedanOtrasSedes = quedanOtrasSedes,
                        ahoraMs = ahoraMs,
                        usuarioEmail = usuarioEmail
                    ),
                    com.google.firebase.firestore.SetOptions.merge()
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error pausando al proveedor $proveedorId en la sede: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Une las fichas de todas las sedes en la agenda maestra de la farmacia.
     *
     * Es una migración idempotente y honesta:
     * - Nunca borra ni reescribe la ficha local de una sede (compras, saldo y
     *   facturas quedan intactos).
     * - Agrupa por ID, que es el mismo que ya usan las compras.
     * - No fusiona sola dos fichas con el mismo RUC y distinto ID: lo reporta
     *   como conflicto para que una persona decida.
     * - Se ejecuta una vez por proceso y farmacia; un reintento manual puede
     *   forzarla de nuevo sin duplicar nada.
     *
     * @param forzar true para repetirla aunque ya se haya intentado en esta sesión.
     * @return Informe con lo creado, lo actualizado y los conflictos reales.
     */
    suspend fun sincronizarAgendaMaestra(
        forzar: Boolean = false
    ): Result<InformeAgendaProveedores> {
        val clienteId = getClienteId()
        if (clienteId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una farmacia activa para ordenar la agenda."))
        }
        if (!forzar && agendaSincronizada.putIfAbsent(clienteId, true) != null) {
            return Result.success(InformeAgendaProveedores())
        }
        return try {
            val sedesLeidas = FarmadonPaths.sucursales(db, clienteId).get().await()
                .documents
                .map { doc ->
                    val nombre = doc.getString("nombre")
                        ?: doc.getString("nombreSede")
                        ?: doc.id
                    doc.id to nombre
                }
                .toMutableList()
                .apply {
                    if (none { it.first == "principal" }) add("principal" to "Sede Principal")
                }

            // 1. Leer la agenda maestra actual y todas las fichas hijas.
            val maestrosPorId = FarmadonPaths.proveedoresMaestros(db, clienteId).get().await()
                .documents.associateBy { it.id }
            val fichasPorId = LinkedHashMap<String, MutableList<Pair<String, DocumentSnapshot>>>()
            for ((sedeId, _) in sedesLeidas) {
                val snap = FarmadonPaths.proveedores(db, clienteId, sedeId).get().await()
                for (doc in snap.documents) {
                    fichasPorId.getOrPut(doc.id) { mutableListOf() } += sedeId to doc
                }
            }

            // RUC único: se revisan las identidades maestras y las viejas que
            // todavía queden en una ficha hija. Dos IDs con el mismo RUC no se
            // fusionan solos: se reportan.
            val idsPorRuc = mutableMapOf<String, MutableSet<String>>()
            fun registrarRuc(id: String, ruc: String?) {
                val limpio = ruc?.trim().orEmpty()
                if (limpio.isNotBlank()) idsPorRuc.getOrPut(limpio) { mutableSetOf() } += id
            }
            maestrosPorId.forEach { (id, doc) -> registrarRuc(id, doc.getString("idFiscal")) }
            fichasPorId.forEach { (id, fichas) ->
                fichas.forEach { (_, doc) -> registrarRuc(id, doc.getString("idFiscal")) }
            }

            var creados = 0
            var actualizados = 0
            var sinCambios = 0
            var fichasLimpiadas = 0
            var revisados = 0
            val conflictos = mutableListOf<ConflictoAgendaProveedor>()

            for ((id, fichas) in fichasPorId) {
                revisados++
                val maestroActual = maestrosPorId[id]
                val canonica = fichas
                    .filter { (_, doc) -> doc.getString("nombre").orEmpty().isNotBlank() }
                    .maxByOrNull { (_, doc) -> fechaActualizacionMs(doc) }
                    ?.second

                val nombre = maestroActual?.getString("nombre")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: canonica?.getString("nombre")?.trim().orEmpty()
                val ruc = maestroActual?.getString("idFiscal")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: canonica?.getString("idFiscal")?.trim().orEmpty()
                if (nombre.isBlank()) {
                    conflictos += ConflictoAgendaProveedor(
                        proveedorId = id,
                        nombre = id,
                        motivo = "La ficha no tiene identidad en la agenda ni en su sede. " +
                            "No se puede mostrar hasta corregirla."
                    )
                    continue
                }
                if (ruc.isNotBlank() && (idsPorRuc[ruc]?.size ?: 0) > 1) {
                    conflictos += ConflictoAgendaProveedor(
                        proveedorId = id,
                        nombre = nombre,
                        motivo = "El documento fiscal $ruc aparece en más de una ficha. " +
                            "Una persona debe decidir cuál es la buena antes de unirlas."
                    )
                    continue
                }

                val nombreKey = maestroActual?.getString("nombreKey")?.trim()
                    ?.takeIf { it.isNotBlank() }
                    ?: ProveedorContrato.llaveNombre(nombre)
                val sedesDeLaFicha = fichas.associate { (sedeId, doc) ->
                    val sedeNombre = sedesLeidas.firstOrNull { it.first == sedeId }?.second ?: sedeId
                    sedeId to ProveedorContrato.entradaSede(
                        sedeNombre = sedeNombre,
                        activo = doc.getBoolean("activo") ?: true
                    )
                }
                val activaEnAlgunaSede = fichas.any { (_, doc) -> doc.getBoolean("activo") ?: true }

                val estado = try {
                    db.runTransaction { tx ->
                        val maestroRef = FarmadonPaths.proveedoresMaestros(db, clienteId).document(id)
                        val maestroNombreRef = FarmadonPaths.proveedoresMaestrosNombres(db, clienteId)
                            .document(nombreKey)
                        val maestroRucRef = if (ruc.isNotBlank()) {
                            FarmadonPaths.proveedoresMaestrosRuc(db, clienteId).document(ruc)
                        } else null
                        val snapMaestro = tx.get(maestroRef)
                        val snapNombre = tx.get(maestroNombreRef)
                        val snapRuc = maestroRucRef?.let { tx.get(it) }

                        if (snapNombre.exists() && snapNombre.getString("proveedorId") != id) {
                            throw ConflictoAgendaInterno(
                                "El nombre '$nombre' ya pertenece a otra ficha de la agenda."
                            )
                        }
                        if (snapRuc?.exists() == true && snapRuc.getString("proveedorId") != id) {
                            throw ConflictoAgendaInterno(
                                "El documento fiscal $ruc ya pertenece a otra ficha de la agenda."
                            )
                        }

                        val estadoMaestro = if (!snapMaestro.exists()) {
                            val data = ProveedorContrato.fichaMaestraCreacion(
                                provId = id,
                                nomLimpio = nombre,
                                nomKey = nombreKey,
                                rucLimpio = ruc,
                                contacto = canonica?.getString("contacto").orEmpty(),
                                telefono = canonica?.getString("telefono").orEmpty(),
                                email = canonica?.getString("email").orEmpty(),
                                direccion = canonica?.getString("direccion").orEmpty(),
                                sedeId = sedesDeLaFicha.keys.firstOrNull().orEmpty(),
                                sedeNombre = sedesDeLaFicha.values.firstOrNull()?.get("nombre")?.toString().orEmpty()
                            ).toMutableMap().apply {
                                put("sedes", sedesDeLaFicha)
                                put("activo", activaEnAlgunaSede)
                            }
                            tx.set(maestroRef, data)
                            tx.set(
                                maestroNombreRef,
                                ProveedorContrato.reservaNombre(id, FieldValue.serverTimestamp(), true),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                            if (maestroRucRef != null) {
                                tx.set(
                                    maestroRucRef,
                                    ProveedorContrato.reservaRuc(id, nombre, FieldValue.serverTimestamp(), true),
                                    com.google.firebase.firestore.SetOptions.merge()
                                )
                            }
                            1
                        } else {
                            val existentes: Map<*, *> = snapMaestro.get("sedes") as? Map<*, *>
                                ?: emptyMap<Any?, Any?>()
                            val nuevas = sedesDeLaFicha.filterKeys { !existentes.containsKey(it) }
                            if (nuevas.isNotEmpty()) {
                                tx.set(
                                    maestroRef,
                                    mapOf(
                                        "sedes" to nuevas,
                                        "actualizadoEl" to FieldValue.serverTimestamp()
                                    ),
                                    com.google.firebase.firestore.SetOptions.merge()
                                )
                                2
                            } else {
                                3
                            }
                        }

                        // Limpia cada ficha hija: deja SOLO operación y el enlace
                        // maestroId. La identidad vieja se elimina de la base.
                        for ((sedeId, _) in fichas) {
                            val hijaRef = FarmadonPaths.proveedores(db, clienteId, sedeId).document(id)
                            tx.set(
                                hijaRef,
                                mapOf(
                                    "maestroId" to id,
                                    "actualizadoEl" to FieldValue.serverTimestamp(),
                                    "id" to FieldValue.delete(),
                                    "nombre" to FieldValue.delete(),
                                    "nombreKey" to FieldValue.delete(),
                                    "idFiscal" to FieldValue.delete(),
                                    "contacto" to FieldValue.delete(),
                                    "telefono" to FieldValue.delete(),
                                    "email" to FieldValue.delete(),
                                    "direccion" to FieldValue.delete()
                                ),
                                com.google.firebase.firestore.SetOptions.merge()
                            )
                        }
                        estadoMaestro
                    }.await()
                } catch (e: ConflictoAgendaInterno) {
                    conflictos += ConflictoAgendaProveedor(id, nombre, e.message.orEmpty())
                    continue
                }
                when (estado) {
                    1 -> creados++
                    2 -> actualizados++
                    else -> sinCambios++
                }
                fichasLimpiadas += fichas.size
            }

            // 2. Eliminar los candados viejos por sede. La unicidad ahora vive
            // solo en la agenda global de la farmacia.
            var candadosViejosEliminados = 0
            for ((sedeId, _) in sedesLeidas) {
                for (nombreColeccion in listOf("proveedores_nombres", "proveedores_ruc")) {
                    val col = FarmadonPaths.sucursal(db, clienteId, sedeId)
                        .collection(nombreColeccion)
                    val docs = col.get().await().documents
                    if (docs.isEmpty()) continue
                    val batch = db.batch()
                    docs.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                    candadosViejosEliminados += docs.size
                }
            }

            Result.success(
                InformeAgendaProveedores(
                    sedesLeidas = sedesLeidas.size,
                    revisados = revisados,
                    creados = creados,
                    actualizados = actualizados,
                    sinCambios = sinCambios,
                    fichasLimpiadas = fichasLimpiadas,
                    candadosViejosEliminados = candadosViejosEliminados,
                    conflictos = conflictos
                )
            )
        } catch (e: Exception) {
            // Un fallo real (red, permiso) no queda marcado como hecho: se puede reintentar.
            agendaSincronizada.remove(clienteId)
            Log.e(TAG, "Error sincronizando la agenda maestra: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Momento real de la última edición de una ficha local.
     *
     * Se usa para elegir la identidad canónica cuando la misma ficha aparece en
     * varias sedes. Si no hay fecha, la ficha no gana el desempate.
     */
    private fun fechaActualizacionMs(doc: DocumentSnapshot): Long {
        val valor = doc.get("actualizadoEl")
        return when (valor) {
            is com.google.firebase.Timestamp -> valor.toDate().time
            is Number -> valor.toLong()
            else -> 0L
        }
    }

    suspend fun reactivarProveedor(
        clienteId: String,
        sucursalId: String,
        proveedorId: String,
        usuarioEmail: String = ""
    ): Result<Unit> {
        val provId = proveedorId.trim()
        if (provId.isBlank()) return Result.failure(IllegalArgumentException("Identificador de proveedor inválido."))
        return try {
            val localRef = FarmadonPaths.proveedores(db, clienteId, sucursalId).document(provId)
            val maestroRef = FarmadonPaths.proveedoresMaestros(db, clienteId).document(provId)
            val sedeNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
            val ahoraMs = HoraServidor.ahoraMs()

            db.runTransaction { tx ->
                val snapLocal = tx.get(localRef)
                val snapMaestro = tx.get(maestroRef)
                if (!snapMaestro.exists()) {
                    throw IllegalStateException("El proveedor no existe en la agenda de la farmacia.")
                }

                // La ficha hija solo cambia su estado local. No se copia identidad.
                if (snapLocal.exists()) {
                    val activo = snapLocal.getBoolean("activo") ?: false
                    if (!activo) {
                        tx.update(localRef, ProveedorContrato.fichaReactivar(ahoraMs, usuarioEmail))
                    }
                } else {
                    tx.set(
                        localRef,
                        ProveedorContrato.fichaLocalCreacion(provId, 0.0),
                        com.google.firebase.firestore.SetOptions.merge()
                    )
                }

                tx.set(
                    maestroRef,
                    ProveedorContrato.fichaMaestraReactivarEnSede(sucursalId, sedeNombre),
                    com.google.firebase.firestore.SetOptions.merge()
                )
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Error reactivando al proveedor $provId: ${e.message}", e)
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
     * Afiliación masiva manual: varios productos al mismo proveedor en una
     * sola operación de la puerta única (Pieza 2). Sin esto, asignar los
     * productos "Sin proveedor" desde Reposición era uno por uno.
     */
    suspend fun vincularProductosMasivo(
        productosIds: List<String>,
        proveedorId: String,
        proveedorNombre: String
    ): Result<Unit> {
        val f = SessionManager.clienteIdGarantizado
        val s = SessionManager.sucursalIdEfectiva
        if (f.isBlank() || s.isBlank()) return Result.failure(IllegalStateException("No hay sesión de farmacia activa."))
        val ids = productosIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        if (ids.isEmpty()) return Result.failure(IllegalArgumentException("Selecciona al menos un producto."))
        if (proveedorId.isBlank()) return Result.failure(IllegalArgumentException("Selecciona un proveedor real."))

        val provDestino = Proveedor(id = proveedorId, nombre = proveedorNombre)
        val actorEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val actorNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

        val res = asignarProveedorAProductos(
            clienteId = f,
            sucursalId = s,
            productosIds = ids,
            destino = provDestino,
            motivo = "VINCULACION_MASIVA",
            usuarioEmail = actorEmail,
            usuarioNombre = actorNombre
        )
        return if (res.isSuccess) Result.success(Unit) else Result.failure(res.exceptionOrNull() ?: Exception("Error al vincular productos"))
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

/**
 * Referencias de la agenda global que acompañan una baja o reactivación.
 *
 * No lleva la identidad porque esas operaciones la leen del documento real
 * dentro de la transacción: así nunca se escribe una foto vieja.
 *
 * @param ref Documento de la identidad maestra.
 * @param nombresCol Reserva única de nombres de la farmacia.
 * @param rucCol Reserva única de RUC de la farmacia.
 * @param sedeId Sede que pausa o reactiva.
 * @param sedeNombre Nombre visible de esa sede.
 */
internal data class SedeMaestra(
    val ref: DocumentReference,
    val nombresCol: CollectionReference,
    val rucCol: CollectionReference,
    val sedeId: String,
    val sedeNombre: String
)

/**
 * Conflicto interno al unir fichas de varias sedes: no se escribe nada y se
 * reporta para que una persona decida. Nunca se fusiona dinero ni historia sola.
 */
private class ConflictoAgendaInterno(mensaje: String) : IllegalStateException(mensaje)

/**
 * Resultado honesto de una baja de proveedor.
 *
 * @param productosMovidos Cuántos productos movió ESTE intento (0 si no había nada pendiente).
 * @param yaEstabaCompleto true cuando la ficha ya estaba archivada con la misma firma y no
 *   quedaba nada por mover: el resultado ya se alcanzó y no se escribió nada.
 * @param esContinuacion true cuando este intento terminó de mover lo que faltaba de una baja anterior.
 */
data class ResultadoBajaProveedor(
    val productosMovidos: Int,
    val yaEstabaCompleto: Boolean,
    val esContinuacion: Boolean = false
)

/**
 * Lo que la transacción de baja decidió y la firma efectiva que usó.
 *
 * @param yaEstabaCompleto true si no había nada que mover ni escribir.
 * @param operacionId Huella ORIGINAL de la operación (la del primer intento).
 * @param totalProductos Total real de productos de la operación original.
 * @param esContinuacion true si este intento retomó una baja ya firmada.
 */
internal data class ResultadoTransaccionBaja(
    val yaEstabaCompleto: Boolean,
    val operacionId: String,
    val totalProductos: Int,
    val esContinuacion: Boolean
)

/**
 * Excepción estructurada con avance real en fallos de lotes masivos (R3).
 */
class FalloLoteParcialException(
    val procesados: Int,
    val total: Int,
    val causaOriginal: Throwable?,
    mensaje: String
) : IllegalStateException(mensaje, causaOriginal)

/**
 * Mapeo canónico e íntegro de movimientos de saldo a favor desde Firestore (R1, R3, R14).
 * Incluye todos los campos de trazabilidad (creditoId, notaCreditoId, numeroDocumento, facturaOrigen, origenNota).
 */
internal fun mapearMovimientoHistorial(m: Map<*, *>): MovimientoSaldoProveedor? {
    return MovimientoSaldoProveedor(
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
        usuarioEmail = m["usuarioEmail"] as? String ?: "",
        creditoId = m["creditoId"] as? String ?: "",
        notaCreditoId = m["notaCreditoId"] as? String ?: "",
        numeroDocumento = m["numeroDocumento"] as? String ?: "",
        facturaOrigen = m["facturaOrigen"] as? String ?: "",
        origenNota = m["origenNota"] as? String ?: ""
    )
}

/**
 * Mapeo canónico de una entrada del historial de estados desde Firestore (F4, R3).
 *
 * La fecha vive como Timestamp del servidor dentro del arreglo (ahí el centinela
 * `FieldValue.serverTimestamp()` está prohibido) y se normaliza a milisegundos para
 * que el modelo puro no dependa de Firebase. Una entrada sin acción no dice nada
 * utilizable y se descarta; el resto de campos viajan con valor por defecto honesto.
 *
 * @param m Mapa crudo de la entrada.
 * @return Entrada del modelo, o null si la entrada no describe ninguna acción.
 */
internal fun mapearEntradaHistorialEstado(m: Map<*, *>): EntradaHistorialEstadoProveedor? {
    val accion = m["accion"] as? String ?: ""
    if (accion.isBlank()) return null
    val fechaMs = when (val fecha = m["fecha"]) {
        is com.google.firebase.Timestamp -> fecha.toDate().time
        is Number -> fecha.toLong()
        else -> 0L
    }
    return EntradaHistorialEstadoProveedor(
        accion = accion,
        usuarioEmail = m["usuarioEmail"] as? String ?: "",
        fechaMs = fechaMs,
        modo = m["modo"] as? String ?: "",
        destinoId = m["destinoId"] as? String ?: ""
    )
}


