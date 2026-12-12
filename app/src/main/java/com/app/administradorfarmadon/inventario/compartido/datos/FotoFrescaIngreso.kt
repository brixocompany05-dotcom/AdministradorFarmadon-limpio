package com.app.administradorfarmadon.inventario.compartido.datos

import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.datos.leerPedidoEnTx
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.modelo.esMarcaPresenciaValida
import com.app.administradorfarmadon.compras.modelo.esMismaPresencia
import com.app.administradorfarmadon.compras.logica.CalculoFinancieroFactura
import com.app.administradorfarmadon.compras.modelo.identificadorPresenciaActual
import com.app.administradorfarmadon.compras.modelo.ItemRecepcionEntrega
import com.app.administradorfarmadon.compras.recepcion.logica.OrdenActualizadaException
import com.app.administradorfarmadon.compras.saldoafavor.datos.SaldoAFavorFirestore
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Transaction

/** La lectura del pedido: fresco para asentar, o ya aplicado (idempotencia). */
internal sealed interface ResultadoLecturaPedido {
    data class Fresco(val pedido: PedidoFresco) : ResultadoLecturaPedido
    data class YaAplicado(val numeroComprobante: String) : ResultadoLecturaPedido
}

/** Pedido fresco con sus guardas ya pasadas (estado, versión, presencia, saldos). */
internal data class PedidoFresco(
    val snap: DocumentSnapshot,
    val itemsRaw: List<Map<String, Any>>,
    val recepcionesPrevias: List<Map<String, Any>>,
    val proveedorId: String,
    val proveedorNombre: String,
    val proveedorRuc: String,
    val numeroOrden: String = "",
    val estadoActual: String,
    val punteroRef: DocumentReference?,
    val punteroSnap: DocumentSnapshot?
)

/**
 * Lee la foto fresca completa antes de cualquier escritura.
 * Si una guarda no pasa (estado, versión, presencia, saldos, recepción previa),
 * aborta sin tocar nada: cero escrituras a medias.
 */
internal object FotoFrescaIngreso {

    fun leerPedido(
        tx: Transaction,
        db: FirebaseFirestore,
        farmaciaId: String,
        sucursalId: String,
        pedidoId: String,
        versionPedidoAlAbrir: Long?,
        terminalIdParam: String?,
        usuarioNombre: String,
        usuarioEmail: String,
        ahoraMs: Long,
        itemsConIngreso: List<ItemRecepcionEntrega>,
        numFacturaLimpio: String,
        idEntregaFinal: String
    ): ResultadoLecturaPedido {
        val refPedidoAbierto = FarmadonPaths.pedidosAbiertos(db, farmaciaId, sucursalId).document(pedidoId)
        val refPedidoHistorial = FarmadonPaths.pedidosHistorial(db, farmaciaId, sucursalId).document(pedidoId)
        val pedidoSnap = leerPedidoEnTx(tx, refPedidoAbierto, refPedidoHistorial)
        var proveedorIdTx = ""
        var proveedorNombreTx = ""
        var proveedorRucTx = ""
        var currentItemsRaw: List<Map<String, Any>> = emptyList()
        var pedidoEstadoActual = ""
        var recepcionesPrevias: List<Map<String, Any>> = emptyList()
        var punteroRef: DocumentReference? = null
        var punteroSnap: DocumentSnapshot? = null

        if (pedidoSnap == null || !pedidoSnap.exists()) throw IllegalStateException("La orden de compra no existe en la sucursal actual.")
        // Cierre seguro y bloqueo tardío: si otra terminal cerró la orden (RECIBIDO, COMPLETADA_AJUSTE, CANCELADO),
        // validarEstadoParaRecepcion aborta la transacción antes de tocar ítems, stock, kardex o finanzas (cero escrituras).
        val rawEstado = pedidoSnap.getString("estado")?.trim()
        val estadoValidado = MaquinaEstadosPedido.validarEstadoParaRecepcion(rawEstado)
        pedidoEstadoActual = estadoValidado.id

        // Versión protegida por tx: si la orden cambió de versión por cierre o edición concurrente,
        // la transacción se aborta con OrdenActualizadaException sin escribir nada.
        if (versionPedidoAlAbrir != null) {
            val versionActual = pedidoSnap.getLong("version") ?: 0L
            if (versionActual != versionPedidoAlAbrir) {
                throw OrdenActualizadaException("Esta orden ha cambiado de datos. Presiona para actualizar.")
            }
        }

        // Blindaje concurrencia (R1, blindaje-concurrencia): si otro usuario/terminal tiene presencia activa, rechazar
        val editandoPorSnap = pedidoSnap.getString("recepcionEditandoPor")?.trim().orEmpty()
        val editandoMsSnap = pedidoSnap.getLong("recepcionEditandoMs") ?: 0L
        val miTerminalEfectiva = terminalIdParam ?: SessionManager.posTerminalId
        val miIdTx = identificadorPresenciaActual(
            nombre = usuarioNombre,
            email = usuarioEmail,
            terminalId = miTerminalEfectiva
        )
        val ttlPresenciaMs = 120_000L
        val presenciaAjenaActiva = editandoPorSnap.isNotBlank() &&
            !esMismaPresencia(editandoPorSnap, miIdTx) &&
            esMarcaPresenciaValida(editandoMsSnap, ahoraMs, ttlPresenciaMs)
        if (presenciaAjenaActiva) {
            throw IllegalStateException("No se puede asentar: $editandoPorSnap está recibiendo esta orden ahora.")
        }

        @Suppress("UNCHECKED_CAST")
        currentItemsRaw = (pedidoSnap.get("items") as? List<Map<String, Any>>) ?: emptyList()
        val saldosFrescos = currentItemsRaw.associate { raw ->
            val pedida = (raw["cantidad"] as? Number)?.toInt() ?: 0
            val recibida = (raw["cantidadRecibida"] as? Number)?.toInt() ?: 0
            (raw["productoId"] as? String ?: "") to (pedida - recibida)
        }
        @Suppress("UNCHECKED_CAST")
        val itemsPedRaw = currentItemsRaw
        val algunaRecibida = itemsPedRaw.any {
            ((it["cantidadRecibida"] as? Number)?.toInt() ?: 0) > 0
        }
        if (itemsConIngreso.all { it.cantidadComprada == 0 } && !algunaRecibida) {
            throw IllegalArgumentException("Los regalos acompañan una compra: el pedido todavía no ha recibido nada. Incluye al menos una unidad comprada.")
        }
        for (item in itemsConIngreso) {
            val esAdicional = item.esAdicional || !saldosFrescos.containsKey(item.productoId)
            if (esAdicional) {
                // Ítem adicional facturado por el proveedor pero que no estaba en la orden original
                continue
            }
            val saldo = saldosFrescos[item.productoId] ?: 0
            if (item.cantidadTotal > 0 && saldo <= 0 && !(item.cantidadComprada == 0 && item.bonificacionGratis > 0)) throw IllegalArgumentException("'${item.productoNombre}' ya está COMPLETO en esta orden. No puede recibir más unidades compradas (evita duplicar stock). Si es regalo, ponlo solo en REG.")
            if (item.cantidadComprada > saldo) throw IllegalArgumentException("'${item.productoNombre}' solo quedan $saldo por recibir. Ingresaste ${item.cantidadComprada} compradas. Si ${item.cantidadComprada - saldo} son de regalo, ponlas en REG no en CANT.")
        }

        @Suppress("UNCHECKED_CAST")
        recepcionesPrevias = (pedidoSnap.get("recepciones") as? List<Map<String, Any>>) ?: emptyList()
        val recepcionPreviaMatch = recepcionesPrevias.firstOrNull { (it["id"] as? String) == idEntregaFinal }
        if (recepcionPreviaMatch != null) {
            val numDocYaExistente = (recepcionPreviaMatch["numeroFactura"] as? String).orEmpty().ifBlank { numFacturaLimpio }
            return ResultadoLecturaPedido.YaAplicado(numDocYaExistente)
        }
        proveedorIdTx = pedidoSnap.getString("proveedorId") ?: ""
        proveedorNombreTx = pedidoSnap.getString("proveedorNombre") ?: ""
        proveedorRucTx = pedidoSnap.getString("proveedorRuc") ?: ""
        val numeroOrdenTx = pedidoSnap.getString("numeroOrden") ?: ""
        val esCompraSinProveedor = proveedorIdTx.isBlank() &&
            com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(proveedorNombreTx)
        punteroRef = if (esCompraSinProveedor) {
            null
        } else {
            FarmadonPaths.ordenViva(db, farmaciaId, sucursalId, proveedorIdTx, proveedorNombreTx)
        }
        punteroSnap = punteroRef?.let { tx.get(it) }
        return ResultadoLecturaPedido.Fresco(
            PedidoFresco(
                snap = pedidoSnap,
                itemsRaw = currentItemsRaw,
                recepcionesPrevias = recepcionesPrevias,
                proveedorId = proveedorIdTx,
                proveedorNombre = proveedorNombreTx,
                proveedorRuc = proveedorRucTx,
                numeroOrden = numeroOrdenTx,
                estadoActual = pedidoEstadoActual,
                punteroRef = punteroRef,
                punteroSnap = punteroSnap
            )
        )
    }

    fun leerRestoFoto(
        tx: Transaction,
        db: FirebaseFirestore,
        tiendaRef: DocumentReference,
        farmaciaId: String,
        sucursalId: String,
        esFacturaFormal: Boolean,
        cleanFacturaNumero: String,
        pedidoId: String,
        proveedorIdTx: String,
        proveedorNombreTx: String,
        itemsConIngreso: List<ItemRecepcionEntrega>,
        saldoAFavorUsado: Double,
        debeGenerarSinFactura: Boolean
    ): FotoResto {
        var facturaRef: DocumentReference? = null
        var facturaSnap: DocumentSnapshot? = null
        var effectiveFacturaId: String? = null
        var provKey = ""
        var legacyRef: DocumentReference? = null
        var legSnap: DocumentSnapshot? = null
        if (esFacturaFormal) {
            val esCompraSinProveedor = proveedorIdTx.isBlank() &&
                com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor(proveedorNombreTx)
            provKey = when {
                proveedorIdTx.isNotBlank() -> proveedorIdTx.trim()
                esCompraSinProveedor && pedidoId.isNotBlank() -> "SIN_PROV_${pedidoId.trim()}"
                proveedorNombreTx.isNotBlank() -> proveedorNombreTx.trim().uppercase().replace("/", "-").replace(" ", "_").replace(".", "__DOT__")
                else -> ""
            }
            effectiveFacturaId = if (provKey.isNotBlank()) "${provKey}__${cleanFacturaNumero}" else (cleanFacturaNumero)
            facturaRef = tiendaRef.collection("compras_facturas").document(effectiveFacturaId)
            val snap = tx.get(facturaRef)
            facturaSnap = snap
            // Legacy fallback: si no existe con prefijo pero existe sin prefijo y mismo proveedor, también es duplicado
            if (!snap.exists() && provKey.isNotBlank()) {
                legacyRef = tiendaRef.collection("compras_facturas").document(cleanFacturaNumero)
                if (legacyRef != facturaRef) {
                    legSnap = tx.get(legacyRef)
                } else {
                    legacyRef = null
                }
            }
        }

        // Foto fresca de CADA producto de la recepción (con 2+ productos, leer dentro
        // del bucle de escrituras abortaría la transacción entera: "reads before writes").
        val productoSnaps = HashMap<String, DocumentSnapshot>(itemsConIngreso.size)
        for (item in itemsConIngreso) {
            if (productoSnaps.containsKey(item.productoId)) continue
            val snapProducto = tx.get(tiendaRef.collection("inventario").document(item.productoId))
            if (!snapProducto.exists()) throw IllegalStateException("El producto '${item.productoNombre}' (ID: ${item.productoId}) no existe en inventario.")
            productoSnaps[item.productoId] = snapProducto
        }

        // Foto fresca del saldo a favor SI se va a descontar en esta operación.
        val saldoSnap = if (saldoAFavorUsado > CalculoFinancieroFactura.TOLERANCIA_CENTIMOS) {
            if (proveedorIdTx.isBlank()) throw IllegalStateException("La factura no tiene proveedor vinculado; no se puede aplicar el saldo a favor.")
            tx.get(SaldoAFavorFirestore.refSaldo(db, farmaciaId, sucursalId, proveedorIdTx))
        } else null

        // Secuencia atómica de comprobante SIN-FACT (R1, R5.1, R9)
        // Se lee en la fase de lecturas de la transacción para garantizar orden estricto de Firestore.
        val contadorSinFacturaRef = if (debeGenerarSinFactura) {
            FarmadonPaths.contadores(db, farmaciaId, sucursalId).document("sin_factura")
        } else null
        val contadorSinFacturaSnap = contadorSinFacturaRef?.let { tx.get(it) }
        return FotoResto(
            facturaRef = facturaRef,
            facturaSnap = facturaSnap,
            legacyRef = legacyRef,
            legSnap = legSnap,
            provKey = provKey,
            effectiveFacturaId = effectiveFacturaId,
            productSnaps = productoSnaps,
            saldoSnap = saldoSnap,
            contadorSinFacturaRef = contadorSinFacturaRef,
            contadorSinFacturaSnap = contadorSinFacturaSnap
        )
    }
}

/** Foto de factura/productos/saldo/contador (lecturas puras, sin guardas). */
internal data class FotoResto(
    val facturaRef: DocumentReference?,
    val facturaSnap: DocumentSnapshot?,
    val legacyRef: DocumentReference?,
    val legSnap: DocumentSnapshot?,
    val provKey: String,
    val effectiveFacturaId: String?,
    val productSnaps: Map<String, DocumentSnapshot>,
    val saldoSnap: DocumentSnapshot?,
    val contadorSinFacturaRef: DocumentReference?,
    val contadorSinFacturaSnap: DocumentSnapshot?
)