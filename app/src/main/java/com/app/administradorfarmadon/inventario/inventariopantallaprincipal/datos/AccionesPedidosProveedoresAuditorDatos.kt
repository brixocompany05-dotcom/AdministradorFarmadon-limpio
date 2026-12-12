package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos

import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.FarmadonPaths
import com.app.administradorfarmadon.compras.casos.AplicarCanjeProducto
import com.app.administradorfarmadon.compras.casos.AplicarDevolucionProveedor
import com.app.administradorfarmadon.compras.datos.CarritoReposicionDatos
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.EstadoCatalogo
import com.app.administradorfarmadon.inventario.compartido.modelo.ExpedienteReclamoProveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesDevolucionCanjeRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Responsabilidad única: pedidos al carrito / directos, asignación de proveedor, devoluciones, canjes y reclamos.
 */
internal class AccionesPedidosProveedoresAuditorDatos(
    private val firestore: FirebaseFirestore
) {
    private val carritoDatos = CarritoReposicionDatos(firestore)
    private val pedidoRepo = PedidoCompraRepository(firestore)
    private val proveedorRepo = ProveedorRepository()
    private val devolucionCanjeRepo = LotesDevolucionCanjeRepository()
    private val aplicarDevolucion = AplicarDevolucionProveedor()
    private val aplicarCanje = AplicarCanjeProducto()

    suspend fun armarPedidoProductos(
        productos: List<PharmProduct>,
        cantidadesPorId: Map<String, Int>,
        enviarDirecto: Boolean = false,
        operacionIdEstable: String = ""
    ): Result<String> {
        val conProveedor = productos.filter { p ->
            p.proveedorId.isNotBlank() ||
                (p.proveedor.isNotBlank() && !p.proveedor.equals("Sin Proveedor", ignoreCase = true))
        }
        if (conProveedor.isEmpty()) {
            return Result.failure(
                IllegalStateException("Ninguno de estos productos tiene un proveedor asignado. Asígnales proveedor primero.")
            )
        }
        val proveedoresLista = runCatching {
            withTimeoutOrNull(3500L) {
                proveedorRepo.observarProveedoresEstado()
                    .first { it !is EstadoCatalogo.Cargando }
            }
        }.getOrNull().let { est ->
            (est as? EstadoCatalogo.Disponible)?.items.orEmpty()
        }
        val proveedoresMapa = proveedoresLista.associateBy { it.id }

        val grupos = conProveedor.groupBy { p ->
            val nom = p.proveedor.trim().ifBlank { "Proveedor" }
            val provReal = proveedoresMapa[p.proveedorId.trim()]
                ?: proveedoresLista.firstOrNull { it.nombre.equals(nom, ignoreCase = true) }
            val idFinal = provReal?.id ?: p.proveedorId.trim()
            val nomFinal = provReal?.nombre ?: nom
            idFinal to nomFinal
        }
        // Ticket estable por propuesta+proveedor: reintentar la misma
        // confirmación no vuelve a sumar el pedido a la orden (las puertas
        // de carrito/órdenes deduplican por intentId/ticketId).
        val baseTicket = operacionIdEstable.trim().replace(Regex("[^A-Za-z0-9_-]"), "_")
        for ((indiceGrupo, entrada) in grupos.entries.withIndex()) {
            val (provKey, lista) = entrada
            val (provId, provNom) = provKey
            val cambios = lista.associate { p ->
                val cant = (cantidadesPorId[p.id] ?: maxOf(1, p.minStock - p.stock)).coerceIn(1, 500)
                p.id to cant
            }
            val res = carritoDatos.guardarProductosCarrito(
                proveedorNombre = provNom,
                cambios = cambios,
                usuarioId = SessionManager.idCajera,
                usuarioNombre = SessionManager.nombreUsuario,
                intentId = if (baseTicket.isNotBlank()) "chatped_${baseTicket}_$indiceGrupo" else "chat_${UUID.randomUUID()}",
                proveedorId = provId.takeIf { it.isNotBlank() }
            )
            if (res.isFailure) {
                return Result.failure(res.exceptionOrNull() ?: IllegalStateException("No se pudo guardar el pedido."))
            }
            if (enviarDirecto) {
                val provObj = proveedoresMapa[provId]
                val resEnvio = pedidoRepo.enviarPedidoDesdeCarrito(
                    proveedorId = provId.ifBlank { provNom },
                    proveedorNombre = provNom,
                    proveedorRuc = provObj?.idFiscal.orEmpty(),
                    proveedorTelefono = provObj?.telefono.orEmpty(),
                    ticketId = if (baseTicket.isNotBlank()) "chatpedt_${baseTicket}_$indiceGrupo" else "chat_ped_${UUID.randomUUID()}",
                    usuarioNombre = SessionManager.nombreUsuario,
                    sumarAOrdenExistente = true
                )
                if (resEnvio.isFailure) {
                    return Result.failure(
                        resEnvio.exceptionOrNull()
                            ?: IllegalStateException("Se guardó en el carrito, pero no se pudo enviar el pedido directo.")
                    )
                }
            }
        }
        val sinProveedor = productos.filter { it !in conProveedor }
        val baseMsg = if (enviarDirecto) {
            "Pedido directo enviado con ${conProveedor.size} producto(s) (revisable en Compras)."
        } else {
            "Sumados ${conProveedor.size} producto(s) al carrito del proveedor (revisable en Compras)."
        }
        val msg = if (sinProveedor.isNotEmpty()) {
            val nombresOmitidos = sinProveedor.joinToString(", ") { it.name }
            "$baseMsg Omitido(s) por falta de proveedor: $nombresOmitidos."
        } else {
            baseMsg
        }
        return Result.success(msg)
    }

    suspend fun asignarProveedor(
        productId: String,
        proveedorId: String,
        proveedorNombre: String
    ): Result<Unit> {
        if (productId.isBlank() || (proveedorId.isBlank() && proveedorNombre.isBlank())) {
            return Result.failure(IllegalStateException("Falta el proveedor o el producto."))
        }
        val proveedoresActivos = runCatching {
            withTimeoutOrNull(6000L) {
                proveedorRepo.observarProveedoresEstado()
                    .first { it !is EstadoCatalogo.Cargando }
            }
        }.getOrNull().let { est ->
            (est as? EstadoCatalogo.Disponible)?.items.orEmpty()
        }
        val idBuscado = proveedorId.trim()
        val nombreBuscado = proveedorNombre.trim()
        val provReal = proveedoresActivos.firstOrNull { it.id == idBuscado }
            ?: proveedoresActivos.firstOrNull { it.nombre.equals(nombreBuscado, ignoreCase = true) }
            ?: proveedoresActivos.firstOrNull { it.nombre.equals(idBuscado, ignoreCase = true) }
            ?: proveedoresActivos.firstOrNull {
                nombreBuscado.isNotBlank() && it.nombre.contains(nombreBuscado, ignoreCase = true)
            }
            ?: return Result.failure(
                IllegalStateException("No encontré el proveedor \"$nombreBuscado\" en la agenda activa de esta sede.")
            )
        return proveedorRepo.vincularProducto(productId, provReal.id, provReal.nombre)
    }

    /**
     * Crea el proveedor por la puerta única de la agenda y, en el mismo
     * acto, lo asigna como habitual a los productos indicados. Si el RUC o
     * el nombre ya existen en la agenda, asigna el existente sin duplicar
     * (así un reintento tras corte de red termina asignando, no creando
     * proveedores repetidos).
     */
    suspend fun crearProveedorYAsignar(
        nombre: String,
        documentoFiscal: String,
        telefono: String,
        correo: String,
        productIds: List<String>,
        productos: List<PharmProduct>
    ): Result<String> {
        val nomLimpio = nombre.trim()
        val docLimpio = documentoFiscal.trim()
        if (nomLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Falta el nombre del proveedor."))
        }
        if (docLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Falta el RUC o DNI del proveedor para crearlo."))
        }
        val proveedoresActivos = runCatching {
            withTimeoutOrNull(6000L) {
                proveedorRepo.observarProveedoresEstado()
                    .first { it !is EstadoCatalogo.Cargando }
            }
        }.getOrNull().let { est ->
            (est as? EstadoCatalogo.Disponible)?.items.orEmpty()
        }
        val existente = proveedoresActivos.firstOrNull { it.idFiscal == docLimpio }
            ?: proveedoresActivos.firstOrNull { it.nombre.equals(nomLimpio, ignoreCase = true) }
        val provFinal = if (existente != null) {
            existente
        } else {
            val creado = proveedorRepo.registrarOActualizarProveedor(
                Proveedor(
                    nombre = nomLimpio,
                    idFiscal = docLimpio,
                    telefono = telefono.trim(),
                    email = correo.trim()
                )
            )
            val nuevoId = creado.getOrElse { return Result.failure(it) }
            Proveedor(id = nuevoId, nombre = nomLimpio)
        }
        for (pid in productIds) {
            val r = proveedorRepo.vincularProducto(pid, provFinal.id, provFinal.nombre)
            if (r.isFailure) {
                return Result.failure(
                    r.exceptionOrNull()
                        ?: IllegalStateException("El proveedor quedó guardado, pero no se pudo asignar.")
                )
            }
        }
        val nombresProd = productIds.mapNotNull { pid -> productos.firstOrNull { it.id == pid }?.name }
        val base = if (existente != null) {
            "Proveedor '${provFinal.nombre}' asignado"
        } else {
            "Proveedor '${provFinal.nombre}' creado y asignado"
        }
        return Result.success(
            if (nombresProd.isEmpty()) "$base." else "$base a: ${nombresProd.joinToString(", ")}."
        )
    }

    suspend fun devolverLoteProveedor(
        productId: String,
        loteNumero: String,
        cantidad: Double,
        motivo: String,
        modalidadCompensacion: String,
        guiaRetiro: String = "",
        operacionIdEstable: String = ""
    ): Result<Unit> {
        if (cantidad.isNaN() || cantidad <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad a devolver debe ser mayor a cero."))
        }
        val motivoLimpio = motivo.trim()
        if (motivoLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Indica el motivo de la devolución al proveedor."))
        }
        val (clienteId, molde, lote) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré ese lote en esta sede."))

        val lotesActivos = molde.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
        if (loteNumero.isBlank() && lotesActivos > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto para no confundirlo.")
            )
        }
        val totalFisico = lote.cantidad + lote.cantidadBloqueada
        if (cantidad > totalFisico + 0.001) {
            return Result.failure(
                IllegalStateException("El lote ${lote.numero} solo tiene ${FormatoCantidadInventario.formatear(totalFisico, molde)} en total.")
            )
        }

        val modalidad = CompensacionProveedor.desde(modalidadCompensacion.ifBlank { "NOTA_CREDITO" }).clave
        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.RegistrarDevolucionProveedor(
            operacionId = AccionesAuditorComun.idOperacion("chat_dev", productId, lote.numero, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = SessionManager.sucursalIdEfectiva,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            loteNumero = lote.numero.trim().uppercase(),
            cantidadDevuelta = kotlin.math.round(cantidad * 100.0) / 100.0,
            guiaRetiro = guiaRetiro.trim(),
            motivo = motivoLimpio,
            modalidadCompensacion = modalidad,
            condicionPagoFactura = lote.condicionPago,
            vencimientoPagoFactura = lote.fechaVencimientoPago,
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarDevolucion.ejecutar(cmd),
            fallbackError = "No se pudo registrar la devolución del lote ${lote.numero}."
        )
    }

    suspend fun canjearLoteProveedor(
        productId: String,
        loteOrigenNumero: String,
        cantidad: Double,
        nuevoLoteNumero: String,
        nuevoVencimiento: String,
        motivo: String,
        guiaCanje: String = "",
        operacionIdEstable: String = ""
    ): Result<Unit> {
        if (cantidad.isNaN() || cantidad <= 0.0) {
            return Result.failure(IllegalArgumentException("La cantidad a canjear debe ser mayor a cero."))
        }
        val nuevoLoteLimpio = nuevoLoteNumero.trim().uppercase()
        if (nuevoLoteLimpio.isBlank()) {
            return Result.failure(IllegalArgumentException("Indica el número del nuevo lote de reemplazo."))
        }
        val nuevaFechaNorm = FechaVencimientoHelper.normalizar(nuevoVencimiento.trim())
            ?: return Result.failure(IllegalArgumentException("La fecha de vencimiento del nuevo lote no es válida (usa MM/AAAA, ej. 12/2027)."))
        val dias = FechaVencimientoHelper.diasHastaVencer(nuevaFechaNorm)
        if (dias == null || dias <= 0) {
            return Result.failure(IllegalArgumentException("La fecha de vencimiento del nuevo lote debe estar vigente."))
        }
        val motivoLimpio = motivo.trim().ifBlank { "Canje de lote con proveedor" }

        val (clienteId, molde, loteOrigen) = AccionesAuditorComun.cargarProductoYLote(
            firestore = firestore,
            productId = productId,
            loteNumero = loteOrigenNumero,
            preferirDisponible = false
        ) ?: return Result.failure(IllegalStateException("No encontré el lote de origen en esta sede."))

        val lotesActivos = molde.lotes.values.count { it.cantidad > 0.001 || it.cantidadBloqueada > 0.001 }
        if (loteOrigenNumero.isBlank() && lotesActivos > 1) {
            return Result.failure(
                IllegalStateException("Este producto tiene varios lotes; indica el número de lote exacto a canjear.")
            )
        }
        val totalFisico = loteOrigen.cantidad + loteOrigen.cantidadBloqueada
        if (cantidad > totalFisico + 0.001) {
            return Result.failure(
                IllegalStateException("El lote ${loteOrigen.numero} solo tiene ${FormatoCantidadInventario.formatear(totalFisico, molde)} en total.")
            )
        }

        val userEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        val cmd = ComandoOperacionCompras.RegistrarCanjeProducto(
            operacionId = AccionesAuditorComun.idOperacion("chat_canje", productId, loteOrigen.numero, operacionIdEstable),
            farmaciaId = clienteId,
            sucursalId = SessionManager.sucursalIdEfectiva,
            usuarioEmail = userEmail,
            usuarioNombre = SessionManager.nombreUsuario,
            productId = productId,
            loteOrigenNumero = loteOrigen.numero.trim().uppercase(),
            cantidadCanjeada = kotlin.math.round(cantidad * 100.0) / 100.0,
            nuevoLoteNumero = nuevoLoteLimpio,
            nuevoVencimiento = nuevaFechaNorm,
            guiaCanje = guiaCanje.trim(),
            motivo = motivoLimpio,
            usuarioRol = SessionManager.rol
        )
        return AccionesAuditorComun.mapearResultadoFinanciero(
            res = aplicarCanje.ejecutar(cmd),
            fallbackError = "No se pudo registrar el canje del lote ${loteOrigen.numero}."
        )
    }

    suspend fun resolverReclamoProveedor(
        productId: String,
        reclamoId: String,
        loteNumero: String,
        resolucion: String,
        notaCreditoNumero: String,
        detalle: String
    ): Result<Unit> {
        val clienteId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (clienteId.isBlank() || sucursalId.isBlank() || productId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sede o producto activo."))
        }
        val resolucionNorm = when {
            resolucion.contains("NOTA", ignoreCase = true) -> EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO
            resolucion.contains("REPOSIC", ignoreCase = true) || resolucion.contains("CANJE", ignoreCase = true) ->
                EstadoReclamoProveedor.RESOLUCION_REPOSICION
            resolucion.contains("REEMB", ignoreCase = true) -> EstadoReclamoProveedor.RESOLUCION_REEMBOLSO
            resolucion.contains("RECHAZ", ignoreCase = true) || resolucion.contains("SIN", ignoreCase = true) ->
                EstadoReclamoProveedor.RESOLUCION_RECHAZADO
            else -> EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO
        }

        val snap = FarmadonPaths.reclamosProveedores(firestore, clienteId, sucursalId)
            .whereEqualTo("productoId", productId)
            .get()
            .await()

        val abiertos = snap.documents.mapNotNull { doc ->
            val est = doc.getString("estado").orEmpty()
            if (!EstadoReclamoProveedor.estaPendiente(est)) return@mapNotNull null
            ExpedienteReclamoProveedor(
                id = doc.id,
                productoId = doc.getString("productoId").orEmpty(),
                productoNombre = doc.getString("productoNombre").orEmpty(),
                empaque = doc.getString("empaque").orEmpty(),
                loteNumero = doc.getString("loteNumero").orEmpty(),
                cantidadDevuelta = doc.getDouble("cantidadDevuelta") ?: 0.0,
                costoUnitario = doc.getDouble("costoUnitario") ?: 0.0,
                montoTotal = doc.getDouble("montoTotal") ?: 0.0,
                proveedorId = doc.getString("proveedorId").orEmpty(),
                proveedorNombre = doc.getString("proveedorNombre").orEmpty(),
                facturaOrigen = doc.getString("facturaOrigen").orEmpty(),
                guiaRetiro = doc.getString("guiaRetiro").orEmpty(),
                notaCredito = doc.getString("notaCredito").orEmpty(),
                motivo = doc.getString("motivo").orEmpty(),
                modalidadCompensacion = doc.getString("modalidadCompensacion").orEmpty(),
                condicionPago = doc.getString("condicionPago").orEmpty(),
                vencimientoPago = doc.getString("vencimientoPago").orEmpty(),
                estado = est
            )
        }

        if (abiertos.isEmpty()) {
            return Result.failure(IllegalStateException("Este producto no tiene reclamos pendientes con proveedor."))
        }
        val elegido = when {
            reclamoId.isNotBlank() -> abiertos.firstOrNull { it.id == reclamoId.trim() }
            loteNumero.isNotBlank() -> abiertos.firstOrNull { it.loteNumero.equals(loteNumero.trim(), ignoreCase = true) }
            abiertos.size == 1 -> abiertos.first()
            else -> return Result.failure(
                IllegalStateException("Hay varios reclamos abiertos para este producto; indica el lote exacto.")
            )
        } ?: return Result.failure(IllegalStateException("No encontré ese reclamo pendiente."))

        val facturaId = if (
            resolucionNorm == EstadoReclamoProveedor.RESOLUCION_NOTA_CREDITO &&
            elegido.facturaOrigen.isNotBlank()
        ) {
            runCatching {
                FarmadonPaths.comprasFacturas(firestore, clienteId, sucursalId)
                    .whereEqualTo("numeroFactura", elegido.facturaOrigen.trim())
                    .limit(1)
                    .get()
                    .await()
                    .documents
                    .firstOrNull()
                    ?.id
                    .orEmpty()
            }.getOrDefault("")
        } else ""

        return devolucionCanjeRepo.resolverReclamo(
            productId = elegido.productoId,
            reclamo = elegido,
            resolucion = resolucionNorm,
            detalle = detalle.trim().ifBlank { "Cierre de reclamo registrado desde asistente" },
            clienteId = clienteId,
            sucursalId = sucursalId,
            facturaId = facturaId,
            notaCreditoNumero = notaCreditoNumero.trim(),
            montoNota = elegido.montoTotal,
            productoNombre = elegido.productoNombre,
            loteNumero = elegido.loteNumero,
            cantidad = elegido.cantidadDevuelta,
            usuarioNombre = SessionManager.nombreUsuario,
            usuarioEmail = FirebaseAuth.getInstance().currentUser?.email.orEmpty()
        )
    }
}
