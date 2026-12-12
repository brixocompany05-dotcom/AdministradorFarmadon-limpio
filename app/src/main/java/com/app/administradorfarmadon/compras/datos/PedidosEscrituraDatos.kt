package com.app.administradorfarmadon.compras.datos

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.logica.MaquinaEstadosPedido
import com.app.administradorfarmadon.compras.logica.PresentacionCompraHelper
import com.app.administradorfarmadon.compras.logica.debeLiberarPuntero
import com.app.administradorfarmadon.compras.logica.elegirNumeroOrdenLibre
import com.app.administradorfarmadon.compras.logica.errorPedidoConExpediente
import com.app.administradorfarmadon.compras.logica.esPlaceholderProveedor
import com.app.administradorfarmadon.compras.logica.tieneExpediente
import com.app.administradorfarmadon.compras.modelo.*
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Transaction
import com.app.administradorfarmadon.compras.modelo.ErrorEnvioPedido
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Alias de compatibilidad hacia la jerarquía canónica de errores de envío [ErrorEnvioPedido.TicketYaProcesado]. */
typealias TicketYaProcesadoConPendientesException = ErrorEnvioPedido.TicketYaProcesado

/**
 * Dueño de la escritura de pedidos (R5.1/R9: todo junto o nada).
 * Crear, consolidar, cerrar, cancelar y presencia nacen aquí y en ningún
 * otro lugar. Cada operación es atómica e idempotente.
 */
internal class PedidosEscrituraDatos(
    private val firestore: FirebaseFirestore,
    private val carrito: CarritoReposicionDatos
) {
    companion object {
        private const val TAG = "PedidosEscritura"
    }

    /** Mapa de una línea de pedido para Firestore delegado a [PedidoContrato] (R25). */
    private fun mapaItemPedido(item: ItemPedidoCompra): Map<String, Any> =
        PedidoContrato.itemPedido(item)

    /** Entrada de bitácora delegada a [PedidoContrato] (R25). */
    private fun entradaBitacora(
        tipo: String,
        usuario: String,
        fechaLegible: String,
        ahoraMs: Long,
        detalle: String
    ): Map<String, Any> = PedidoContrato.entradaBitacora(
        tipo = tipo,
        usuario = usuario,
        fechaLegible = fechaLegible,
        ahoraMs = ahoraMs,
        detalle = detalle
    )

    /** Usuario que firma, con reserva honesta cuando no hay sesión. */
    private fun nombreUsuarioVigente(usuarioNombre: String): String =
        usuarioNombre.ifBlank { SessionManager.nombreUsuario.ifBlank { "Administración" } }

    /**
     * Helper único de consolidación de ítems en transacción (R4).
     * Lo usan enviarPedidoDesdeCarrito y los caminos que suman a la orden viva.
     * 1B: Idempotente por ticketId (si ya se procesó ese ticket, no vuelve a sumar).
     * 3.8: Usa el precio nuevo si vino > 0 y deja constancia del cambio de precio en la bitácora.
     */
    internal fun consolidarItemsEnTransaccion(
        tx: Transaction,
        docRef: DocumentReference,
        snap: DocumentSnapshot,
        nuevosItems: List<ItemPedidoCompra>,
        usuarioNombre: String,
        ticketId: String = ""
    ): PedidoCompra {
        if (!snap.exists()) {
            throw ErrorEnvioPedido.OrdenNoExiste
        }
        val ordenVigente = mapearPedido(snap)
            ?: throw ErrorEnvioPedido.OrdenNoLegible

        // 1B: Idempotencia por ticketId
        @Suppress("UNCHECKED_CAST")
        val ticketsPrevios = (snap.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (ticketId.isNotBlank() && ticketsPrevios.contains(ticketId)) {
            if (nuevosItems.isNotEmpty()) {
                throw ErrorEnvioPedido.TicketYaProcesado(
                    ticketId = ticketId,
                    numeroOrden = ordenVigente.numeroOrden,
                    itemsPendientes = nuevosItems.size
                )
            }
            Log.i(TAG, "Ticket de consolidación '$ticketId' ya fue procesado en la orden ${ordenVigente.numeroOrden}. No se duplican unidades.")
            return ordenVigente
        }

        // REGLA DE ORO: solo se suman productos a una orden ENVIADO intacta (sin entregas ni factura).
        // Si la orden ya está en ENTREGA_PARCIAL o tiene recepciones/factura establecida, está cerrada
        // a agregados para no descuadrar la factura ni los faltantes de la recepción actual.
        if (!MaquinaEstadosPedido.admiteSumarProductos(
                estado = ordenVigente.estado,
                recepcionesCount = ordenVigente.recepciones.size,
                unidadesRecibidas = ordenVigente.totalUnidadesRecibidas,
                montoFacturado = ordenVigente.montoFacturadoReal
            )
        ) {
            throw ErrorEnvioPedido.OrdenNoAdmiteAgregados(ordenVigente.numeroOrden, ordenVigente.estado)
        }

        // A1: una cantidad en 0 o negativa no es un agregado válido. Sin este rechazo,
        // un negativo borraría o reduciría una línea ya enviada sin bitácora honesta.
        val invalidos = nuevosItems.filter { it.cantidad <= 0 }
        if (invalidos.isNotEmpty()) {
            throw IllegalArgumentException(
                "Hay cantidades inválidas para sumar a la orden (${invalidos.joinToString { it.productoNombre.trim() }}). Cada línea debe ser mayor a 0."
            )
        }

        // Consolidación por productoId EXACTO (misma variante/presentación, jamás por
        // nombre parecido). Solo crece el solicitado; lo ya recibido queda intacto.
        val itemsMap = ordenVigente.items.associateBy { it.productoId }.toMutableMap()
        val lineasModificadas = mutableListOf<String>()
        nuevosItems.forEach { nuevo ->
            val previo = itemsMap[nuevo.productoId]
            if (previo != null) {
                if (!mismaPresentacion(previo, nuevo)) {
                    throw IllegalArgumentException(
                        "La orden ya tiene '${previo.productoNombre}' en ${previo.presentacion}. " +
                            "Para pedir ${nuevo.presentacion}, espera a recibir esa orden o cancélala."
                    )
                }
                val antes = previo.cantidad
                val precioPrevio = previo.precioCompra
                val precioNuevo = if (nuevo.precioCompra > 0.0) nuevo.precioCompra else precioPrevio
                val cambioPrecio = nuevo.precioCompra > 0.0 && Math.abs(nuevo.precioCompra - precioPrevio) >= 0.001
                // Precio por TRAMOS: lo ya recibido queda congelado en totalCostoRecibido
                // y jamás se reescribe. Solo lo pendiente usa el precio nuevo.
                val costoRecibidoCongelado = if (previo.totalCostoRecibido > 0.0) {
                    previo.totalCostoRecibido
                } else if (previo.cantidadRecibida > 0) {
                    // Documento legado sin acumulado: congelar lo recibido al precio viejo.
                    previo.cantidadRecibida * precioPrevio
                } else {
                    0.0
                }
                itemsMap[nuevo.productoId] = previo.copy(
                    cantidad = previo.cantidad + nuevo.cantidad,
                    precioCompra = precioNuevo,
                    totalCostoRecibido = costoRecibidoCongelado
                )
                val infoPrecio = if (cambioPrecio) " (precio de lo pendiente actualizado: ${SessionManager.monedaSimboloEfectivo} $precioPrevio → ${SessionManager.monedaSimboloEfectivo} $precioNuevo; lo ya recibido no se toca)" else ""
                lineasModificadas.add("${previo.productoNombre.trim()}: $antes → ${antes + nuevo.cantidad} (+${nuevo.cantidad})$infoPrecio")
            } else {
                itemsMap[nuevo.productoId] = nuevo
                lineasModificadas.add("${nuevo.productoNombre.trim()}: 0 → ${nuevo.cantidad} (+${nuevo.cantidad}, precio: ${SessionManager.monedaSimboloEfectivo} ${nuevo.precioCompra})")
            }
        }
        val itemsFinales = itemsMap.values.toList()

        val ahoraMs = HoraServidor.ahoraMs()
        val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))
        @Suppress("UNCHECKED_CAST")
        val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
        val totalUnidadesSumadas = nuevosItems.sumOf { it.cantidad }
        val nuevaEntrada = entradaBitacora(
            tipo = "EDICION",
            usuario = nombreUsuarioVigente(usuarioNombre),
            fechaLegible = fechaLegible,
            ahoraMs = ahoraMs,
            detalle = "Se sumaron $totalUnidadesSumadas unidades a la orden por recibir: ${lineasModificadas.joinToString("; ")}."
        )

        val itemsParaFirestore = itemsFinales.map { mapaItemPedido(it) }

        val totalInversion = Math.round(itemsFinales.sumOf { it.subtotal } * 100.0) / 100.0
        // A5: los tickets de consolidación se podan a 50 (mismo criterio que ultimosIntents
        // del carrito). Sin tope, el documento crece hasta el límite de 1 MiB de Firestore.
        val ticketsActualizados = if (ticketId.isNotBlank()) {
            val todos = ticketsPrevios + ticketId
            if (todos.size > 50) todos.takeLast(50) else todos
        } else ticketsPrevios

        val versionNueva = (snap.getLong("version") ?: 0L) + 1L
        tx.set(
            docRef,
            mapOf(
                "version" to versionNueva,
                "items" to itemsParaFirestore,
                "totalProductos" to itemsFinales.size,
                "totalUnidades" to itemsFinales.sumOf { it.cantidad },
                "totalInversion" to totalInversion,
                "bitacora" to bitacoraActual + nuevaEntrada,
                "ticketsConsolidacion" to ticketsActualizados,
                "actualizadoEl" to FieldValue.serverTimestamp()
            ),
            SetOptions.merge()
        )

        return ordenVigente.copy(
            version = versionNueva,
            items = itemsFinales,
            totalProductos = itemsFinales.size,
            totalUnidades = itemsFinales.sumOf { it.cantidad },
            totalInversion = totalInversion,
            ticketsConsolidacion = ticketsActualizados
        )
    }

    /**
     * ¿La línea existente y la nueva hablan del mismo empaque?
     *
     * Si ambas traen id, manda el id. Si la orden es antigua y no lo trae, se
     * compara el nombre visible. Nunca se mezclan cajas con blísters en la
     * misma línea: eso multiplicaría o dividiría el stock por el factor.
     */
    private fun mismaPresentacion(a: ItemPedidoCompra, b: ItemPedidoCompra): Boolean {
        if (a.presentacionId.isNotBlank() && b.presentacionId.isNotBlank()) {
            return a.presentacionId == b.presentacionId
        }
        return a.presentacion.trim().equals(b.presentacion.trim(), ignoreCase = true)
    }

    /**
     * Concilia el borrador actual contra una orden previa ya existente por el mismo ticket de envío (R9, R14, R22).
     *
     * Si la orden ya existía en el servidor debido a un corte de red previo:
     * 1. Si no hay productos nuevos en el borrador, confirma la orden existente y purga el borrador obsoleto.
     * 2. Si la persona agregó productos nuevos al borrador mientras ocurría la desconexión, los consolida
     *    automáticamente a la orden en camino en una sola transacción atómica, sin borrar nada a ciegas
     *    ni exigir que la persona realice vaciados manuales.
     *
     * Invariante del reintento: la orden existente ya absorbió el borrador del intento anterior y ese
     * borrador se borró en la misma transacción. Por eso, todo lo que quede hoy en el borrador es
     * trabajo nuevo y se suma completo. Nunca se resta contra las cantidades de la orden: hacerlo
     * descartaba las unidades nuevas cuando no superaban a las ya enviadas (6 nuevas contra 10
     * enviadas daba -4 y se perdían).
     *
     * @param tx Transacción activa de Firestore.
     * @param docRef Referencia al documento de la orden existente.
     * @param snap Snapshot del documento de la orden existente.
     * @param ordenExistente Modelo mapeado de la orden existente.
     * @param carro Mapa con los productos e ítems actualmente presentes en el borrador.
     * @param catalogoProductos Catálogo de inventario para validar y construir los ítems nuevos.
     * @param usuarioNombre Nombre del usuario que realiza la operación.
     * @param ticketId Identificador del intento de envío para trazabilidad.
     * @param cartDocRef Referencia al documento de borrador principal a purgar tras consolidar.
     * @return [PedidoCompra] actualizado con las unidades consolidadas o la orden confirmada, o null si la orden no admite agregados.
     */
    internal fun conciliarOpcionesOrdenExistenteEnTx(
        tx: Transaction,
        docRef: DocumentReference,
        snap: DocumentSnapshot,
        ordenExistente: PedidoCompra,
        carro: Map<String, Int>,
        catalogoProductos: Map<String, PharmProduct>,
        selecciones: Map<String, SeleccionPresentacionCarrito>,
        usuarioNombre: String,
        ticketId: String,
        cartDocRef: DocumentReference
    ): PedidoCompra? {
        // Tras un corte de red, la orden ya contiene lo que se envió en el intento
        // anterior y el borrador que lo alimentó se borró en esa misma transacción.
        // Todo lo que hoy quede en el borrador nació DESPUÉS del corte y debe
        // sumarse completo. Restarlo contra las cantidades de la orden haría
        // desaparecer las unidades nuevas cuando no superan a las ya enviadas
        // (ej. 6 nuevas contra 10 ya enviadas daba -4 y se descartaban).
        val itemsNuevos = carro.filterValues { it > 0 }

        if (itemsNuevos.isEmpty()) {
            // No hay ítems nuevos: todo lo del carrito ya fue guardado en el servidor.
            tx.delete(cartDocRef)
            return ordenExistente
        }

        // Solo se consolidan ítems si la orden está en ENVIADO intacta (sin recepciones ni factura)
        if (MaquinaEstadosPedido.admiteSumarProductos(
                estado = ordenExistente.estado,
                recepcionesCount = ordenExistente.recepciones.size,
                unidadesRecibidas = ordenExistente.totalUnidadesRecibidas,
                montoFacturado = ordenExistente.montoFacturadoReal
            )
        ) {
            val faltantesNuevos = itemsNuevos.filter { (pId, _) -> pId !in catalogoProductos }
            if (faltantesNuevos.isNotEmpty()) {
                throw ErrorEnvioPedido.ProductosFueraDeInventario
            }
            val itemsParaSumar = itemsNuevos.map { (prodId, cantidadNueva) ->
                val prod = catalogoProductos[prodId]!!
                PresentacionCompraHelper.construirItemPedido(
                    producto = prod,
                    cantidad = cantidadNueva,
                    seleccion = selecciones[prodId]
                )
            }
            // Cada borrador absorbido lleva su propia huella para que la bitácora
            // distinga este agregado del intento original y de cualquier reintento.
            val subTicketId = if (ticketId.isNotBlank()) {
                "${ticketId}_add_${UUID.randomUUID()}"
            } else {
                UUID.randomUUID().toString()
            }
            val ordenConsolidada = consolidarItemsEnTransaccion(
                tx = tx,
                docRef = docRef,
                snap = snap,
                nuevosItems = itemsParaSumar,
                usuarioNombre = usuarioNombre,
                ticketId = subTicketId
            )
            tx.delete(cartDocRef)
            return ordenConsolidada
        }

        // Si la orden está en estado terminal (RECIBIDO, CANCELADO, etc.), no se puede consolidar aquí
        return null
    }

    /**
     * LOTE 1 - 1A: Operación atómica indivisible para enviar pedido desde carrito.
     * En una sola transacción de Firestore:
     * 1. Lee el borrador vigente del carrito en Firestore.
     * 2. Si [sumarAOrdenExistente] es true y hay una orden viva intacta (sin entregas ni factura),
     *    suma a ella (con ticketId para no duplicar, 1B, y precio nuevo 3.8).
     *    Si no, crea una nueva orden independiente, candado de número de orden y puntero de orden viva.
     * 3. Borra el carrito del proveedor.
     * Todo ocurre en la misma transacción: éxito total o fallo total (cero borradores perdidos).
     */
    suspend fun enviarPedidoDesdeCarrito(
        proveedorId: String,
        proveedorNombre: String,
        proveedorRuc: String,
        proveedorTelefono: String,
        ticketId: String,
        usuarioNombre: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        sumarAOrdenExistente: Boolean = false,
        seleccionesUi: Map<String, SeleccionPresentacionCarrito> = emptyMap()
    ): Result<PedidoCompra> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(ErrorEnvioPedido.SinSesion)
        }
        val (farmaciaId, sucursalId) = ids
        val nombreProvRaw = proveedorNombre.trim()
        val provIdLimpio = proveedorId.trim()
        val esCompraSinProveedor = (provIdLimpio.isBlank() || esPlaceholderProveedor(provIdLimpio)) &&
            esPlaceholderProveedor(nombreProvRaw)
        if (!esCompraSinProveedor && esPlaceholderProveedor(nombreProvRaw)) {
            return Result.failure(ErrorEnvioPedido.ProveedorNoAsignado)
        }
        val proveedorIdEfectivo = if (esCompraSinProveedor) "" else provIdLimpio
        val nombreProv = if (esCompraSinProveedor) "Sin Proveedor" else nombreProvRaw

        val colCarrito = FarmadonPaths.carritoReposicion(firestore, farmaciaId, sucursalId)
        val cartDocRef = carrito.docCarrito(
            colCarrito,
            if (esCompraSinProveedor) null else proveedorIdEfectivo,
            nombreProv
        )
        val proveedoresCol = FarmadonPaths.proveedores(firestore, farmaciaId, sucursalId)

        val colPedidos = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId)
        val punteroRef = if (esCompraSinProveedor) {
            null
        } else {
            FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, proveedorIdEfectivo, nombreProv)
        }
        val idNuevoDoc = ticketId.trim().ifBlank { UUID.randomUUID().toString() }
        val nuevoPedidoRef = colPedidos.document(idNuevoDoc)

        return try {
            val resultadoPedido = firestore.runTransaction { tx ->
                // ── FASE 1: TODAS LAS LECTURAS PRIMERO (Regla de oro Firestore) ──
                val cartSnap = tx.get(cartDocRef)

                val altaProveedorLocal: AltaProveedorLocal?
                if (esCompraSinProveedor) {
                    altaProveedorLocal = null
                } else {
                    // R13: un proveedor archivado no admite pedidos nuevos. Se
                    // verifica en el servidor para que una pantalla abierta no
                    // pueda saltarse el archivado hecho desde otra terminal.
                    // El pedido exige un proveedor real de la agenda. No existe
                    // resolución por nombre: el ID es la identidad.
                    if (proveedorId.isBlank()) {
                        throw ErrorEnvioPedido.ProveedorNoAsignado
                    }
                    val proveedorSnap = tx.get(proveedoresCol.document(proveedorId))
                    // La identidad vive solo en la agenda global. Se lee antes de
                    // cualquier escritura para validar el estado real del proveedor.
                    val maestroRef = FarmadonPaths.proveedoresMaestros(firestore, farmaciaId)
                        .document(proveedorId)
                    val maestroSnap = tx.get(maestroRef)
                    if (!maestroSnap.exists()) {
                        throw IllegalStateException(
                            "El proveedor ya no existe en la agenda de la farmacia. Actualiza la lista."
                        )
                    }
                    if (maestroSnap.getBoolean("activo") == false) {
                        throw ErrorEnvioPedido.ProveedorArchivado
                    }
                    if (proveedorSnap.exists() && proveedorSnap.getBoolean("activo") == false) {
                        throw ErrorEnvioPedido.ProveedorArchivado
                    }
                    // Primer pedido en esta sede: la ficha local nace en la MISMA
                    // transacción, solo con operación y saldo en cero.
                    altaProveedorLocal = if (!proveedorSnap.exists()) {
                        AltaProveedorLocal(
                            ficha = ProveedorContrato.fichaLocalCreacion(proveedorId, 0.0),
                            maestroRef = maestroRef,
                            sedeId = sucursalId,
                            sedeNombre = SessionManager.sucursalNombre.ifBlank { sucursalId }
                        )
                    } else null
                }

                val punteroSnap = punteroRef?.let { tx.get(it) }
                val idOrdenViva = punteroSnap?.getString("pedidoId")?.trim().orEmpty()
                val docVivaRef = if (idOrdenViva.isNotBlank() && idOrdenViva != nuevoPedidoRef.id) {
                    colPedidos.document(idOrdenViva)
                } else null
                val snapViva = docVivaRef?.let { tx.get(it) }
                val ordenVivaValida = if (sumarAOrdenExistente && snapViva != null && snapViva.exists()) {
                    val ordenVivaMapeada = mapearPedido(snapViva)
                    val provVivaId = snapViva.getString("proveedorId")?.trim().orEmpty()
                    val provVivaNombre = snapViva.getString("proveedorNombre")?.trim().orEmpty()
                    val perteneceAlProveedor = when {
                        proveedorId.isNotBlank() && provVivaId.isNotBlank() -> provVivaId == proveedorId
                        proveedorId.isNotBlank() && provVivaId.isBlank() -> false
                        else -> provVivaNombre.isNotBlank() && provVivaNombre.equals(nombreProv, ignoreCase = true)
                    }
                    val admiteSumar = ordenVivaMapeada != null &&
                        MaquinaEstadosPedido.admiteSumarProductos(
                            estado = ordenVivaMapeada.estado,
                            recepcionesCount = ordenVivaMapeada.recepciones.size,
                            unidadesRecibidas = ordenVivaMapeada.totalUnidadesRecibidas,
                            montoFacturado = ordenVivaMapeada.montoFacturadoReal
                        )
                    if (perteneceAlProveedor && admiteSumar) snapViva else null
                } else null

                val snapNuevo = if (ordenVivaValida == null) tx.get(nuevoPedidoRef) else null

                // REGLA DE EXPEDIENTE (R13): la orden viva del proveedor se lee
                // dentro de la transacción. Si ya recibió mercadería o tiene monto
                // de factura fijado, no se suma ni se crea otro pedido: se bloquea
                // aquí, y un cambio concurrente en esa orden obliga a reintentar.
                val pedidoVivo = snapViva?.takeIf { it.exists() }?.let { mapearPedido(it) }
                if (pedidoVivo != null && tieneExpediente(pedidoVivo)) {
                    throw errorPedidoConExpediente(pedidoVivo)
                }

                // Extraer ítems del carrito por id.
                val carro = mutableMapOf<String, Int>()
                val itemsRaw = (cartSnap.get("items") as? Map<*, *>) ?: emptyMap<Any?, Any?>()
                itemsRaw.forEach { (clave, valor) ->
                    val cantidad = carrito.cantidadDeItemCarrito(valor)
                    if (cantidad > 0 && clave != null) carro[clave.toString()] = cantidad
                }

                // Presentación elegida por la persona en cada línea del carrito.
                // Viaja en el mismo documento y se lee en la misma transacción.
                val selecciones = mutableMapOf<String, SeleccionPresentacionCarrito>()
                selecciones.putAll(carrito.seleccionesDeDocumento(cartSnap))
                // La selección viva de la pantalla manda sobre la foto del carrito:
                // si la persona elige un empaque y envía de inmediato, el pedido
                // no puede nacer con la presentación vieja por una carrera de red.
                selecciones.putAll(seleccionesUi)

                // ── LECTURA QUIRÚRGICA DE PRODUCTOS DEL BORRADOR (Fase B, F2, R24) ──
                // Se leen del servidor únicamente las fichas de los productos presentes
                // en el borrador con su precio vigente al instante exacto del envío.
                val colInventario = FarmadonPaths.inventario(firestore, farmaciaId, sucursalId)
                val catalogoProductos = mutableMapOf<String, PharmProduct>()
                for (productoId in carro.keys) {
                    val prodDocRef = colInventario.document(productoId)
                    val prodSnap = tx.get(prodDocRef)
                    if (!prodSnap.exists()) {
                        throw ErrorEnvioPedido.ProductosFueraDeInventario
                    }
                    val prod = ProductoParser.parseToPharm(prodSnap)
                        ?: throw ErrorEnvioPedido.ProductosFueraDeInventario
                    catalogoProductos[productoId] = prod
                }

                // Idempotencia por ticketId (R5.1, R9, blindaje-concurrencia, R22):
                // Si la orden viva o nueva ya contiene este ticketId, la orden ya fue creada/consolidada.
                // Se concilian automáticamente los ítems del borrador: si no hay nada nuevo se confirma;
                // si hay productos nuevos se consolidan sin pérdida de datos ni trabajo manual para la persona.
                if (ordenVivaValida != null && docVivaRef != null) {
                    @Suppress("UNCHECKED_CAST")
                    val tickets = (ordenVivaValida.get("ticketsConsolidacion") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                    if (ticketId.isNotBlank() && tickets.contains(ticketId)) {
                        val ordenVivaObj = mapearPedido(ordenVivaValida)
                        if (ordenVivaObj != null) {
                            val resultado = conciliarOpcionesOrdenExistenteEnTx(
                                tx = tx,
                                docRef = docVivaRef,
                                snap = ordenVivaValida,
                                ordenExistente = ordenVivaObj,
                                carro = carro,
                                catalogoProductos = catalogoProductos,
                                selecciones = selecciones,
                                usuarioNombre = usuarioNombre,
                                ticketId = ticketId,
                                cartDocRef = cartDocRef
                            )
                            if (resultado != null) return@runTransaction resultado
                        }
                    }
                }
                if (snapNuevo != null && snapNuevo.exists()) {
                    val ordenExistente = mapearPedido(snapNuevo)
                    if (ordenExistente != null) {
                        val resultado = conciliarOpcionesOrdenExistenteEnTx(
                            tx = tx,
                            docRef = nuevoPedidoRef,
                            snap = snapNuevo,
                            ordenExistente = ordenExistente,
                            carro = carro,
                            catalogoProductos = catalogoProductos,
                            selecciones = selecciones,
                            usuarioNombre = usuarioNombre,
                            ticketId = ticketId,
                            cartDocRef = cartDocRef
                        )
                        if (resultado != null) return@runTransaction resultado
                    }
                }

                if (carro.isEmpty()) {
                    throw ErrorEnvioPedido.BorradorVacio
                }

                // Construir ítems de orden usando el catálogo actual
                val faltantes = carro.filter { (productoId, _) -> productoId !in catalogoProductos }
                if (faltantes.isNotEmpty()) {
                    throw ErrorEnvioPedido.ProductosFueraDeInventario
                }

                val itemsVigentes = carro.map { (productoId, cantidad) ->
                    val prod = catalogoProductos[productoId]!!
                    PresentacionCompraHelper.construirItemPedido(
                        producto = prod,
                        cantidad = cantidad,
                        seleccion = selecciones[productoId]
                    )
                }

                // Lectura de candado de número si va a nacer una nueva orden
                val ahoraMs = HoraServidor.ahoraMs()
                var lockRefElegido: DocumentReference? = null
                var numeroGenerado: String? = null
                if (ordenVivaValida == null) {
                    if (snapNuevo != null && snapNuevo.exists()) {
                        // Ya existía con este id (reintento)
                    } else {
                        val num = elegirNumeroOrdenLibre(
                            ahoraMs = ahoraMs,
                            ocupado = { candidato ->
                                val ref = FarmadonPaths.numeroOrdenUsado(firestore, farmaciaId, sucursalId, candidato)
                                val snap = tx.get(ref)
                                if (!snap.exists()) {
                                    lockRefElegido = ref
                                    false
                                } else {
                                    true
                                }
                            },
                            maxIntentos = 5
                        ) ?: throw ErrorEnvioPedido.NumeroOrdenNoDisponible
                        numeroGenerado = num
                    }
                }

                // ── FASE 2: ESCRITURAS ATÓMICAS (Regla de oro Firestore) ──
                val ordenResultante: PedidoCompra

                if (ordenVivaValida != null && docVivaRef != null) {
                    ordenResultante = consolidarItemsEnTransaccion(
                        tx = tx,
                        docRef = docVivaRef,
                        snap = ordenVivaValida,
                        nuevosItems = itemsVigentes,
                        usuarioNombre = usuarioNombre,
                        ticketId = ticketId
                    )
                } else {
                    if (snapNuevo != null && snapNuevo.exists()) {
                        val ordenExistente = mapearPedido(snapNuevo)
                            ?: throw ErrorEnvioPedido.OrdenNoLegible
                        if (ordenExistente.estado != "ENVIADO" && ordenExistente.estado != "ENTREGA_PARCIAL") {
                            throw ErrorEnvioPedido.OrdenNoAdmiteAgregados(ordenExistente.numeroOrden, ordenExistente.estado)
                        }
                        ordenResultante = ordenExistente
                    } else {
                        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                        val fechaLegible = sdf.format(Date(ahoraMs))
                        val numFinal = numeroGenerado ?: ""
                        val itemsMap = itemsVigentes.map { mapaItemPedido(it) }

                        val totalInv = Math.round(itemsVigentes.sumOf { it.subtotal } * 100.0) / 100.0
                        val ticketsList = if (ticketId.isNotBlank()) listOf(ticketId) else emptyList<String>()

                        val bitacoraInicial = listOf(
                            entradaBitacora(
                                tipo = "CREACION",
                                usuario = nombreUsuarioVigente(usuarioNombre),
                                fechaLegible = fechaLegible,
                                ahoraMs = ahoraMs,
                                detalle = "Pedido creado con ${itemsVigentes.size} productos y ${itemsVigentes.sumOf { it.cantidad }} unidades."
                            )
                        )

                        val data = PedidoContrato.pedidoCreacion(
                            id = nuevoPedidoRef.id,
                            numeroOrden = numFinal,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            proveedorId = proveedorIdEfectivo,
                            proveedorNombre = nombreProv,
                            proveedorRuc = proveedorRuc.trim(),
                            proveedorTelefono = proveedorTelefono.trim(),
                            items = itemsMap,
                            totalProductos = itemsVigentes.size,
                            totalUnidades = itemsVigentes.sumOf { it.cantidad },
                            totalInversion = totalInv,
                            fechaEmision = fechaLegible,
                            fechaEmisionMs = ahoraMs,
                            usuarioEmisor = nombreUsuarioVigente(usuarioNombre),
                            bitacora = bitacoraInicial,
                            ticketsConsolidacion = ticketsList
                        )

                        // Alta de la ficha local desde la agenda global (primer uso en esta sede).
                        // Nace solo con operación y saldo 0: no copia identidad ni dinero ajeno.
                        altaProveedorLocal?.let { alta ->
                            tx.set(proveedoresCol.document(proveedorId), alta.ficha, SetOptions.merge())
                            // La agenda global suma esta sede para que el conteo "X sedes"
                            // y la pausa por sede reflejen la verdad.
                            tx.set(
                                alta.maestroRef,
                                mapOf(
                                    "sedes" to mapOf(
                                        alta.sedeId to ProveedorContrato.entradaSede(
                                            alta.sedeNombre,
                                            true
                                        )
                                    ),
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                        }

                        tx.set(nuevoPedidoRef, data)

                        if (lockRefElegido != null) {
                            tx.set(
                                lockRefElegido!!,
                                mapOf(
                                    "pedidoId" to nuevoPedidoRef.id,
                                    "numeroOrden" to numFinal,
                                    "proveedorId" to proveedorId,
                                    "proveedorNombre" to nombreProv,
                                    "creadoEl" to FieldValue.serverTimestamp()
                                )
                            )
                        }

                        if (punteroRef != null) {
                            tx.set(
                                punteroRef,
                                mapOf(
                                    "pedidoId" to nuevoPedidoRef.id,
                                    "proveedorId" to proveedorId,
                                    "proveedorNombre" to nombreProv,
                                    "estado" to "ENVIADO",
                                    "actualizadoEl" to FieldValue.serverTimestamp()
                                ),
                                SetOptions.merge()
                            )
                        }

                        ordenResultante = PedidoCompra(
                            id = nuevoPedidoRef.id,
                            numeroOrden = numFinal,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            proveedorId = proveedorIdEfectivo,
                            proveedorNombre = nombreProv,
                            proveedorRuc = proveedorRuc.trim(),
                            proveedorTelefono = proveedorTelefono.trim(),
                            items = itemsVigentes,
                            recepciones = emptyList(),
                            totalProductos = itemsVigentes.size,
                            totalUnidades = itemsVigentes.sumOf { it.cantidad },
                            totalInversion = totalInv,
                            montoFacturadoReal = 0.0,
                            estado = "ENVIADO",
                            fechaEmision = fechaLegible,
                            fechaEmisionMs = ahoraMs,
                            fechaRecepcion = "",
                            notas = "",
                            usuarioEmisor = nombreUsuarioVigente(usuarioNombre),
                            ticketsConsolidacion = ticketsList
                        )
                    }
                }

                // ── FASE 3: BORRADO DEL CARRITO EN LA MISMA TRANSACCIÓN ──
                if (cartSnap.exists()) {
                    tx.delete(cartDocRef)
                }

                ordenResultante
            }.await()

            Result.success(resultadoPedido)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error en enviarPedidoDesdeCarrito ($nombreProv): ${e.message}", e)
            Result.failure(e)
        }
    }
    /**
     * Cierra una orden con ajuste (cuando el proveedor quebró stock y no traerá el saldo).
     * Transaccional: relee el estado real antes de escribir para no pisar cambios concurrentes.
     */
    suspend fun cerrarOrdenConAjuste(
        pedidoId: String,
        motivo: String = "Quiebre de stock en proveedor",
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("Sin sesión activa."))
        }
        val (farmaciaId, sucursalId) = ids

        return try {
            val refAbierto = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId).document(pedidoId)
            val refHistorial = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId).document(pedidoId)
            val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            val ahoraLegible = sdf.format(Date(HoraServidor.ahoraMs()))

            firestore.runTransaction { tx ->
                val snap = leerPedidoEnTx(tx, refAbierto, refHistorial)
                    ?: throw IllegalStateException("La orden no existe.")
                val pedido = mapearPedido(snap) ?: throw IllegalStateException("No se pudo leer el pedido.")
                if (pedido.presenciaActiva(HoraServidor.ahoraMs())) {
                    throw IllegalStateException("No se puede cerrar con ajuste: '${pedido.recepcionEditandoPor}' está recibiendo esta orden ahora. Debe finalizar o cerrar la recepción antes de realizar un ajuste.")
                }
                if (!MaquinaEstadosPedido.puedeCerrarConAjuste(pedido.estado, pedido.totalEntregasFisicas)) {
                    throw IllegalStateException("No se puede cerrar con ajuste una orden en estado ${pedido.estado}. Solo aplica a entregas parciales con faltantes.")
                }
                if (!MaquinaEstadosPedido.puedeTransicionar(pedido.estado, "COMPLETADA_AJUSTE")) {
                    throw IllegalStateException("Transición prohibida: de '${pedido.estado}' a 'COMPLETADA_AJUSTE'.")
                }
                val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, pedido.proveedorId, pedido.proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                val notasAnteriores = snap.getString("notas") ?: ""
                val notasNuevas = if (notasAnteriores.isNotBlank()) "$notasAnteriores | Ajuste: $motivo" else motivo
                aplicarEstadoYUbicar(
                    tx, refAbierto, refHistorial, snap,
                    mapOf(
                        "estado" to "COMPLETADA_AJUSTE",
                        "fechaRecepcion" to ahoraLegible,
                        "notas" to notasNuevas,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                if (debeLiberarPuntero(punteroPedidoId, pedidoId, "COMPLETADA_AJUSTE")) {
                    tx.delete(punteroRef)
                }
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cerrando orden con ajuste $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Cancela una orden que aún espera entrega. Transaccional: si otro usuario
     * ya recibió mercadería o cerró la orden, se rechaza con la verdad real.
     */
    suspend fun cancelarPedido(
        pedidoId: String,
        farmaciaIdParam: String? = null,
        sucursalIdParam: String? = null,
        usuarioNombre: String = ""
    ): Result<Unit> {
        val ids = if (farmaciaIdParam != null && sucursalIdParam != null) {
            Pair(farmaciaIdParam, sucursalIdParam)
        } else {
            farmaciaYSucursalActiva()
                ?: return Result.failure(IllegalStateException("Sin sesión activa."))
        }
        val (farmaciaId, sucursalId) = ids

        return try {
            val refAbierto = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId).document(pedidoId)
            val refHistorial = FarmadonPaths.pedidosHistorial(firestore, farmaciaId, sucursalId).document(pedidoId)

            firestore.runTransaction { tx ->
                val snap = leerPedidoEnTx(tx, refAbierto, refHistorial)
                    ?: throw IllegalStateException("La orden no existe.")
                val pedido = mapearPedido(snap) ?: throw IllegalStateException("No se pudo leer la orden.")
                if (pedido.presenciaActiva(HoraServidor.ahoraMs())) {
                    throw IllegalStateException("No se puede cancelar: '${pedido.recepcionEditandoPor}' está recibiendo esta orden ahora. Debe finalizar o cerrar la recepción antes de cancelar la orden.")
                }
                // Cualquier entrega física, factura viva o pago forma un expediente
                // que no se puede romper con una cancelación. Las actas de anulación
                // no bloquean: la mercadería ya fue devuelta.
                val tieneFacturaViva = pedido.recepciones.any {
                    it.numeroFactura.isNotBlank() &&
                        !it.esAnulacion &&
                        !it.esNotaCredito &&
                        !it.esDevolucion
                }
                if (!MaquinaEstadosPedido.puedeCancelar(
                        pedido.estado,
                        pedido.totalEntregasFisicas,
                        pedido.montoFacturadoReal,
                        tieneFacturaViva
                    )
                ) {
                    throw IllegalStateException(
                        "No se puede cancelar una orden con mercadería recibida, factura viva o pagos registrados. Usa un ajuste o una devolución."
                    )
                }
                if (!MaquinaEstadosPedido.puedeTransicionar(pedido.estado, "CANCELADO")) {
                    throw IllegalStateException("Transición prohibida: de '${pedido.estado}' a 'CANCELADO'.")
                }
                val punteroRef = FarmadonPaths.ordenViva(firestore, farmaciaId, sucursalId, pedido.proveedorId, pedido.proveedorNombre)
                val punteroSnap = tx.get(punteroRef)

                // Firma de cancelación con hora de servidor (mismo patrón que creación/edición):
                // HoraServidor lleva el offset medido contra Firestore, jamás reloj local puro.
                // R10: dentro de la lista no va serverTimestamp, solo fechaMs + texto legible.
                val ahoraMs = HoraServidor.ahoraMs()
                val fechaLegible = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()).format(Date(ahoraMs))
                @Suppress("UNCHECKED_CAST")
                val bitacoraActual = (snap.get("bitacora") as? List<Map<String, Any>>) ?: emptyList()
                val nuevaEntrada = entradaBitacora(
                    tipo = "CANCELACION",
                    usuario = nombreUsuarioVigente(usuarioNombre),
                    fechaLegible = fechaLegible,
                    ahoraMs = ahoraMs,
                    detalle = "Orden cancelada. No ingresó mercadería."
                )
                aplicarEstadoYUbicar(
                    tx, refAbierto, refHistorial, snap,
                    mapOf(
                        "estado" to "CANCELADO",
                        "bitacora" to bitacoraActual + nuevaEntrada,
                        "actualizadoEl" to FieldValue.serverTimestamp()
                    )
                )

                val punteroPedidoId = if (punteroSnap.exists()) punteroSnap.getString("pedidoId") ?: "" else ""
                if (debeLiberarPuntero(punteroPedidoId, pedidoId, "CANCELADO")) {
                    tx.delete(punteroRef)
                }
            }.await()

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.e(TAG, "Error cancelando pedido $pedidoId: ${e.message}", e)
            Result.failure(e)
        }
    }

    suspend fun actualizarPresenciaRecepcion(
        farmaciaId: String,
        sucursalId: String,
        pedidoId: String,
        identificador: String,
        tiempoMs: Long,
        ttlMs: Long = 120_000L
    ): Result<PresenciaResultado> {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || pedidoId.isBlank()) {
            return Result.failure(IllegalArgumentException("Contexto incompleto para actualizar presencia"))
        }
        return try {
            val ref = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId).document(pedidoId)
            val resultado = firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) {
                    throw FirebaseFirestoreException(
                        "La orden no existe o ya fue cerrada.",
                        FirebaseFirestoreException.Code.NOT_FOUND
                    )
                }
                val editandoPor = snap.getString("recepcionEditandoPor")?.trim().orEmpty()
                val editandoMs = snap.getLong("recepcionEditandoMs") ?: 0L
                val miId = identificador.trim()
                val esMio = com.app.administradorfarmadon.compras.modelo.esMismaPresencia(editandoPor, miId)
                val estaActivo = editandoPor.isNotBlank() &&
                    com.app.administradorfarmadon.compras.modelo.esMarcaPresenciaValida(editandoMs, tiempoMs, ttlMs)

                // Concurrencia (R1, blindaje-concurrencia):
                // Si otro usuario tiene el turno activo, NO podemos robarle el candado ni pisarlo.
                if (editandoPor.isNotBlank() && !esMio && estaActivo) {
                    PresenciaResultado(adquirida = false, ocupadaPor = editandoPor)
                } else {
                    // Turno libre, expirado por TTL o es mi propio turno: adquirir o renovar heartbeat
                    tx.update(
                        ref,
                        mapOf(
                            "recepcionEditandoPor" to identificador,
                            "recepcionEditandoMs" to tiempoMs
                        )
                    )
                    PresenciaResultado(adquirida = true, ocupadaPor = identificador)
                }
            }.await()
            Result.success(resultado)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Error actualizando presencia en orden $pedidoId: ${e.message}")
            Result.failure(e)
        }
    }

    suspend fun limpiarPresenciaRecepcionCondicional(
        farmaciaId: String,
        sucursalId: String,
        pedidoId: String,
        identificador: String
    ): Result<Unit> {
        if (farmaciaId.isBlank() || sucursalId.isBlank() || pedidoId.isBlank() || identificador.isBlank()) {
            return Result.success(Unit)
        }
        return try {
            val ref = FarmadonPaths.pedidosAbiertos(firestore, farmaciaId, sucursalId).document(pedidoId)
            firestore.runTransaction { tx ->
                val snap = tx.get(ref)
                if (snap.exists()) {
                    val editandoPor = snap.getString("recepcionEditandoPor") ?: ""
                    if (com.app.administradorfarmadon.compras.modelo.esMismaPresencia(editandoPor, identificador)) {
                        tx.update(
                            ref,
                            mapOf(
                                "recepcionEditandoPor" to "",
                                "recepcionEditandoMs" to 0L
                            )
                        )
                    }
                }
            }.await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Error limpiando presencia condicional en orden $pedidoId: ${e.message}")
            Result.failure(e)
        }
    }
}

/**
 * Ficha local que nace al usar por primera vez un proveedor global.
 *
 * @param ficha Documento operativo con saldo en cero y sin identidad copiada.
 * @param maestroRef Ficha maestra a la que se suma esta sede.
 * @param sedeId Sede que empieza a usar al proveedor.
 * @param sedeNombre Nombre visible de esa sede.
 */
private data class AltaProveedorLocal(
    val ficha: Map<String, Any>,
    val maestroRef: DocumentReference,
    val sedeId: String,
    val sedeNombre: String
)