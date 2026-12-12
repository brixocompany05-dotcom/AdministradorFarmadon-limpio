package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.compras.datos.CarritoCambioException
import com.app.administradorfarmadon.compras.datos.PedidoCompraRepository
import com.app.administradorfarmadon.compras.datos.handlers.ClasificadorErrorFirestore
import com.app.administradorfarmadon.compras.logica.*
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update

/**
 * Gestor del carrito de reposición y su concurrencia (R5, R9, R14).
 *
 * Responsabilidad única:
 * Administra el borrador del carrito compartido, las colas locales ordenadas por proveedor,
 * el optimismo visual de cantidades, los escritores concurrentes con reintentos idempotentes
 * y la purga de huérfanos.
 */
class ReposicionCarritoGestor(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val pedidoCompraRepository: PedidoCompraRepository,
    private val onMarcarErrorEscucha: (String) -> Unit
) {
    companion object {
        private const val TAG = "ReposicionCarritoGestor"
    }

    private data class IntentoLoteCarrito(
        val huella: String,
        val intentId: String,
        val lote: Map<String, Int>
    )

    private val colasCarrito = ConcurrentHashMap<String, MutableList<OpCarrito>>()
    private val enVueloPorProveedor = ConcurrentHashMap<String, MutableList<OpCarrito>>()
    private val baseAntesEnVueloPorProveedor = ConcurrentHashMap<String, Map<String, Int>>()
    private val escritores = mutableMapOf<String, Job>()
    private var avisoSincroniaCarrito: String? = null
    private val intentoEnvioIds = ConcurrentHashMap<String, String>()
    private val intentoCarritoPorProveedor = ConcurrentHashMap<String, IntentoLoteCarrito>()
    // Foto del carrito que la persona vio al pedir "Vaciar": el servidor la
    // compara antes de borrar para no pisar lo que agregó otra tablet.
    private val vaciadoEsperado = ConcurrentHashMap<String, Map<String, Int>>()
    private var ultimoServidorCarrito: Map<String, Map<String, Int>> = emptyMap()
    private var ultimaPurgaMs: Long = 0L

    /**
     * Inicia la escucha en tiempo real de los borradores de carritos compartidos de compras en Firestore.
     *
     * Concatena la conciliación del snapshot del servidor con las colas locales en vuelo y optimistas.
     *
     * @return [Job] de la corrutina que mantiene la recolección activa.
     */
    fun iniciarCarritoCompartido(): Job {
        return scope.launch {
            pedidoCompraRepository.observarCarritosReposicion(onErrorEscucha = onMarcarErrorEscucha)
                .catch { e ->
                    Log.e(TAG, "Error escuchando carrito compartido: ${e.message}", e)
                    onMarcarErrorEscucha(e.message ?: e.toString())
                }
                .collect { mapa ->
                    val conciliado = conciliarSnapshotConLocalConfirmado(
                        snapshot = mapa.totales,
                        localConfirmado = ultimoServidorCarrito,
                        colas = colasCarrito,
                        enVuelo = enVueloPorProveedor
                    )
                    ultimoServidorCarrito = conciliado
                    uiState.update {
                        it.copy(
                            pedidosPorProveedor = pintarCarritoMostrado(
                                snapshot = mapa.totales,
                                localConfirmado = conciliado,
                                colas = colasCarrito,
                                enVuelo = enVueloPorProveedor,
                                baseAntesEnVuelo = baseAntesEnVueloPorProveedor
                            ),
                            contribuidoresCarrito = mapa.contribuidores,
                            presentacionesCarrito = mapa.presentaciones,
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                        )
                    }
                }
        }
    }

    /**
     * Proyecta el carrito visual compuesto aplicando sobre el snapshot base del servidor
     * las operaciones locales pendientes en cola y en vuelo.
     *
     * @param snapshotOBase Mapa de cantidades por proveedor leído de Firestore o caché.
     * @return Mapa final consolidado de cantidades por proveedor y producto para la UI.
     */
    fun construirCarritoMostrado(snapshotOBase: Map<String, Map<String, Int>>): Map<String, Map<String, Int>> =
        pintarCarritoMostrado(
            snapshot = snapshotOBase,
            localConfirmado = ultimoServidorCarrito,
            colas = colasCarrito,
            enVuelo = enVueloPorProveedor,
            baseAntesEnVuelo = baseAntesEnVueloPorProveedor
        )

    /**
     * Determina si existen mutaciones pendientes (en cola o en vuelo de red) para un proveedor dado.
     *
     * @param clave Clave o identificador del proveedor.
     * @return true si hay operaciones locales aún no confirmadas por el servidor.
     */
    fun hayTrabajoPendiente(clave: String): Boolean {
        if (clave.isBlank()) return false
        val cola = colasCarrito[clave]
        if (!cola.isNullOrEmpty()) return true
        val vuelo = enVueloPorProveedor[clave]
        if (!vuelo.isNullOrEmpty()) return true
        return false
    }

    /**
     * Retorna el conjunto de identificadores/nombres de proveedores que poseen operaciones
     * locales de carrito pendientes de persistencia (en cola o en vuelo).
     *
     * @return Conjunto inmutable con los identificadores de proveedores con trabajo activo.
     */
    fun proveedoresConTrabajoPendiente(): Set<String> {
        val pendientes = mutableSetOf<String>()
        colasCarrito.forEach { (prov, ops) -> if (ops.isNotEmpty()) pendientes.add(prov) }
        enVueloPorProveedor.forEach { (prov, ops) -> if (ops.isNotEmpty()) pendientes.add(prov) }
        return pendientes
    }

    /**
     * Cuenta el total de operaciones atómicas de carrito pendientes entre todos los proveedores.
     *
     * @return Número total de mutaciones en cola o en vuelo.
     */
    fun contarOpsPendientes(): Int {
        return colasCarrito.values.sumOf { it.size } + enVueloPorProveedor.values.sumOf { it.size }
    }

    /**
     * Solicita la eliminación de borradores de carrito obsoletos o huérfanos en Firestore.
     *
     * Aplica limitación de frecuencia (máximo una purga cada 24 horas a menos que [forzar] sea true).
     *
     * @param forzar Si es true, omite la comprobación de tiempo transcurrido desde la última purga.
     */
    fun intentarPurgarHuerfanos(forzar: Boolean = false) {
        val ahora = HoraServidor.ahoraMs()
        if (!forzar && ahora - ultimaPurgaMs < 86_400_000L) return
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return
        scope.launch {
            pedidoCompraRepository.purgarCarritosHuerfanos(farmaciaId, sucursalId)
                .onSuccess { purgados ->
                    ultimaPurgaMs = HoraServidor.ahoraMs()
                    purgados.forEach { clave ->
                        intentoEnvioIds.remove(clave)
                    }
                }
                .onFailure { e ->
                    Log.e(TAG, "Purga de huérfanos pendiente (reintenta sola): ${e.message}")
                }
        }
    }

    /**
     * Reactiva o reintenta los escritores de sincronización pendientes para un proveedor específico o para todos.
     *
     * @param proveedorNombre Nombre o clave opcional del proveedor a sincronizar; si es null, reintenta todos.
     */
    fun reintentarSincronizacionCarrito(proveedorNombre: String? = null) {
        if (proveedorNombre != null) {
            asegurarEscritor(proveedorNombre)
        } else {
            colasCarrito.keys.forEach { provNombre ->
                asegurarEscritor(provNombre)
            }
        }
    }

    /**
     * Asegura que todos los proveedores con operaciones en cola tengan un escritor activo en ejecución.
     */
    fun reasegurarTodosLosEscritores() {
        colasCarrito.keys.forEach { provNombre ->
            asegurarEscritor(provNombre)
        }
    }

    /**
     * Modifica la cantidad de un producto en el borrador de reposición de compras.
     *
     * Verifica previamente si el producto ya está en camino en órdenes abiertas activando el escudo
     * anti doble pedido cuando corresponda, antes de registrar la mutación en la cola del proveedor.
     *
     * @param producto Producto a reponer ([PharmProduct]).
     * @param delta Variación de cantidad (positivo para sumar, negativo para restar).
     */
    fun modificarCantidadProducto(producto: PharmProduct, delta: Int) {
        val estado = uiState.value
        val provEntidad = resolverProveedorUnico(
            id = producto.proveedorId,
            ruc = producto.proveedor,
            nombre = producto.proveedor,
            proveedores = estado.proveedores
        )
        // Un producto sin proveedor activo pertenece al grupo "Sin Proveedor":
        // así lo muestra el directorio y así se puede mover después al proveedor
        // que la persona elija para ese pedido.
        val provActivo = provEntidad?.takeIf { it.activo }
        val provNombre = provActivo?.nombre ?: "Sin Proveedor"

        // Una orden abierta con expediente (recepción o factura con monto) no
        // admite ningún producto nuevo: ni otros productos ni el mismo. La
        // pantalla muestra ese expediente y no ofrece el catálogo.
        if (delta > 0) {
            val bloqueo = pedidoQueBloqueaNuevoPedido(
                pedidosAbiertos = estado.pedidosAbiertos,
                proveedorId = provActivo?.id.orEmpty()
            )
            if (bloqueo != null) return
        }

        // La fila ya muestra cuántas unidades están por recibir. Sumar al
        // borrador es una acción reversible: no se interrumpe con un diálogo.
        val provId = provActivo?.id.orEmpty()
        modificarCantidadPedirProveedor(provId, provNombre, producto.id, delta)
    }

    /**
     * Elige el empaque de una línea del carrito sin cambiar la verdad del stock.
     *
     * Si la línea ya tenía unidades, se reinicia a 0: pasar de 10 cajas a 10
     * blísters sin que la persona lo note sería un error de dinero. La persona
     * vuelve a sumar sobre el empaque elegido.
     *
     * @param proveedorClave Clave del grupo en el carrito (id o nombre).
     * @param proveedorId Id real del proveedor (vacío si es "Sin Proveedor").
     * @param proveedorNombre Nombre visible del proveedor.
     * @param producto Producto de la línea.
     * @param presentacion Presentación viva elegida del catálogo.
     */
    fun seleccionarPresentacionCarrito(
        proveedorClave: String,
        proveedorId: String,
        proveedorNombre: String,
        producto: PharmProduct,
        presentacion: PresentacionResumen
    ) {
        val seleccion = PresentacionCompraHelper.seleccionDesdePresentacion(producto, presentacion)
        val cantidadActual = uiState.value.pedidosPorProveedor[proveedorClave]?.get(producto.id) ?: 0
        if (cantidadActual > 0) {
            modificarCantidadPedirProveedor(proveedorId, proveedorNombre, producto.id, -cantidadActual)
        }
        uiState.update { st ->
            val actual = st.presentacionesCarrito[proveedorClave].orEmpty().toMutableMap()
            actual[producto.id] = seleccion
            st.copy(presentacionesCarrito = st.presentacionesCarrito + (proveedorClave to actual))
        }
        scope.launch {
            pedidoCompraRepository.guardarSeleccionPresentacion(
                proveedorNombre = proveedorNombre,
                productoId = producto.id,
                seleccion = seleccion,
                farmaciaIdParam = SessionManager.clienteIdGarantizado,
                sucursalIdParam = SessionManager.sucursalIdEfectiva,
                proveedorId = proveedorId.takeIf { it.isNotBlank() }
            )
        }
    }

    /**
     * Prepara el borrador con todos los faltantes reales del catálogo.
     *
     * No envía nada: agrega al carrito de cada proveedor la cantidad que falta
     * para volver al mínimo, descontando lo que ya viene en camino y sin tocar
     * los productos que la persona ya había agregado. El borrador queda listo
     * para revisar y enviar.
     */
    fun prepararPedidoSugerido() {
        val estado = uiState.value
        val sugerencias = filtrarSugerenciasBloqueadas(
            sugerencias = calcularSugerenciasReposicion(
                productos = estado.todosLosProductos,
                enCamino = pedidosEnCaminoPorProducto(estado.pedidosAbiertos),
                carrito = carritoPlano(estado.pedidosPorProveedor)
            ),
            pedidosAbiertos = estado.pedidosAbiertos,
            proveedores = estado.proveedores
        )
        if (sugerencias.isEmpty()) {
            uiState.update {
                it.copy(
                    mensajeInfo = "No hay faltantes por preparar: el borrador ya cubre el mínimo de tus productos."
                )
            }
            return
        }

        val cambiosPorGrupo = linkedMapOf<Pair<String, String>, MutableMap<String, Int>>()
        sugerencias.forEach { sugerencia ->
            val proveedor = resolverProveedorUnico(
                id = sugerencia.producto.proveedorId,
                ruc = sugerencia.producto.proveedor,
                nombre = sugerencia.producto.proveedor,
                proveedores = estado.proveedores
            )
            val proveedorActivo = proveedor?.takeIf { it.activo }
            val proveedorNombre = proveedorActivo?.nombre ?: "Sin Proveedor"
            val proveedorId = proveedorActivo?.id.orEmpty()
            cambiosPorGrupo.getOrPut(proveedorId to proveedorNombre) { mutableMapOf() }
                .merge(sugerencia.producto.id, sugerencia.cantidad) { actual, nueva -> actual + nueva }
        }

        cambiosPorGrupo.forEach { (proveedor, cambios) ->
            aplicarCambiosCarrito(proveedor.first, proveedor.second, cambios)
        }

        val productosTexto = if (sugerencias.size == 1) "1 producto" else "${sugerencias.size} productos"
        val unidades = sugerencias.sumOf { it.cantidad }
        val unidadesTexto = if (unidades == 1) "1 unidad" else "$unidades unidades"
        val pisos = sugerencias.count { it.pisoDeSeguridad }
        val avisoPiso = if (pisos > 0) {
            val pisosTexto = if (pisos == 1) "1 unidad de piso de seguridad" else "$pisos unidades de piso de seguridad"
            " Incluye $pisosTexto en productos sin demanda medida: revísala antes de enviar."
        } else {
            ""
        }
        uiState.update {
            it.copy(
                mensajeExito = "Borrador preparado: $productosTexto y $unidadesTexto.$avisoPiso"
            )
        }
    }

    private fun modificarCantidadPedirProveedor(proveedorId: String, proveedorNombre: String, productoId: String, delta: Int) {
        if (delta == 0) return
        aplicarCambiosCarrito(proveedorId, proveedorNombre, mapOf(productoId to delta))
    }

    /**
     * Ajusta la cantidad de un producto en el carrito del proveedor abierto.
     *
     * Se usa cuando el producto está en el pedido pero no pertenece al catálogo
     * de ese proveedor (por ejemplo, un pedido pasado desde "Sin Proveedor").
     * Suma o resta sobre el carrito del proveedor visible, nunca sobre la ficha
     * del producto, para que la línea se pueda corregir antes de enviar.
     */    fun modificarCantidadEnCarritoProveedor(
        claveProveedor: String,
        productoId: String,
        delta: Int
    ) {
        if (productoId.isBlank() || delta == 0) return
        val ficha = uiState.value.proveedores.find {
            it.id == claveProveedor || it.nombre.trim().equals(claveProveedor.trim(), ignoreCase = true)
        }
        val nombre = ficha?.nombre ?: claveProveedor
        val provId = ficha?.id.orEmpty()
        aplicarCambiosCarrito(provId, nombre, mapOf(productoId to delta))
    }

    /**
     * Encola un conjunto de variaciones de cantidades para un proveedor y activa su escritor asíncrono.
     *
     * @param proveedorId Identificador único del proveedor.
     * @param proveedorNombre Nombre o razón social del proveedor.
     * @param cambios Mapa de productoId a delta de cantidad.
     */
    fun aplicarCambiosCarrito(proveedorId: String, proveedorNombre: String, cambios: Map<String, Int>) {
        val efectivos = cambios.filterValues { it != 0 }
        if (efectivos.isEmpty()) return
        // Defensa central: cualquier camino que intente SUMAR a un proveedor con
        // expediente abierto se detiene aquí en silencio; los descuentos sí se
        // permiten para que la persona pueda limpiar su borrador.
        if (efectivos.values.any { it > 0 }) {
            val bloqueo = pedidoQueBloqueaNuevoPedido(
                pedidosAbiertos = uiState.value.pedidosAbiertos,
                proveedorId = proveedorId
            )
            if (bloqueo != null) return
        }
        val claveProv = claveLocalProveedor(proveedorId, proveedorNombre)
        val cola = colasCarrito.getOrPut(claveProv) { mutableListOf() }
        efectivos.forEach { (productoId, delta) ->
            cola.add(OpCarrito.Sumar(productoId, delta))
        }
        uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        asegurarEscritor(claveProv)
    }

    /**
     * Inicia o supervisa la corrutina escritora serializada encargada de persistir
     * en Firestore las operaciones encoladas para el proveedor indicado por [claveProv].
     *
     * @param claveProv Identificador o clave de agrupación del proveedor.
     */
    fun asegurarEscritor(claveProv: String) {
        if (escritores[claveProv]?.isActive == true) return
        val proveedorNombre = uiState.value.proveedores.find { it.id == claveProv }?.nombre ?: claveProv
        escritores[claveProv] = scope.launch {
            try {
                while (true) {
                    val farmaciaId = SessionManager.clienteIdGarantizado
                    val sucursalId = SessionManager.sucursalIdEfectiva
                    if (farmaciaId.isBlank() || sucursalId.isBlank()) break
                    val cola = colasCarrito[claveProv]
                    if (cola.isNullOrEmpty()) {
                        colasCarrito.remove(claveProv)
                        break
                    }
                    val primero = cola.first()
                    var tomados = 0
                    val provId = resolverProveedorUnico(
                        id = claveProv,
                        ruc = proveedorNombre,
                        nombre = proveedorNombre,
                        proveedores = uiState.value.proveedores
                    )?.id ?: claveProv.takeIf { it != proveedorNombre }
                    var loteSumar: Map<String, Int> = emptyMap()
                    when (primero) {
                        is OpCarrito.Vaciar -> {
                            tomados = 1
                        }
                        is OpCarrito.Quitar -> {
                            tomados = 1
                        }
                        is OpCarrito.Sumar -> {
                            val lote = mutableMapOf<String, Int>()
                            for (op in cola.toList()) {
                                if (op !is OpCarrito.Sumar) break
                                lote[op.productoId] = (lote[op.productoId] ?: 0) + op.delta
                                tomados++
                            }
                            lote.entries.removeIf { it.value == 0 }
                            loteSumar = lote
                        }
                    }

                    val baseAntes = ultimoServidorCarrito[claveProv]?.toMap() ?: emptyMap()
                    baseAntesEnVueloPorProveedor[claveProv] = baseAntes
                    val opsTomadas = cola.take(tomados)
                    repeat(tomados) { if (cola.isNotEmpty()) cola.removeAt(0) }
                    enVueloPorProveedor[claveProv] = opsTomadas.toMutableList()

                    uiState.update { current ->
                        current.copy(
                            pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                        )
                    }

                    val resultado: Result<Unit> = when (primero) {
                        is OpCarrito.Vaciar -> {
                            pedidoCompraRepository.eliminarCarritoProveedor(
                                proveedorNombre, farmaciaId, sucursalId,
                                proveedorId = provId,
                                snapshotEsperado = vaciadoEsperado[claveProv]
                            )
                        }
                        is OpCarrito.Quitar -> {
                            pedidoCompraRepository.quitarProductoDeCarrito(
                                proveedorNombre, primero.productoId, farmaciaId, sucursalId,
                                proveedorId = provId
                            )
                        }
                        is OpCarrito.Sumar -> {
                            if (loteSumar.isEmpty()) {
                                Result.success(Unit)
                            } else {
                                val huellaActual = huellaLoteCarrito(loteSumar)
                                val previo = intentoCarritoPorProveedor[claveProv]
                                var res: Result<Unit>

                                when {
                                    previo == null -> {
                                        val id = UUID.randomUUID().toString()
                                        intentoCarritoPorProveedor[claveProv] = IntentoLoteCarrito(huellaActual, id, loteSumar)
                                        res = pedidoCompraRepository.guardarProductosCarrito(
                                            proveedorNombre = proveedorNombre,
                                            cambios = loteSumar,
                                            farmaciaIdParam = farmaciaId,
                                            sucursalIdParam = sucursalId,
                                            usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                            usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                            intentId = id,
                                            proveedorId = provId
                                        )
                                    }
                                    previo.huella == huellaActual -> {
                                        res = pedidoCompraRepository.guardarProductosCarrito(
                                            proveedorNombre = proveedorNombre,
                                            cambios = previo.lote,
                                            farmaciaIdParam = farmaciaId,
                                            sucursalIdParam = sucursalId,
                                            usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                            usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                            intentId = previo.intentId,
                                            proveedorId = provId
                                        )
                                    }
                                    else -> {
                                        if (previo.lote.isNotEmpty()) {
                                            res = pedidoCompraRepository.guardarProductosCarrito(
                                                proveedorNombre = proveedorNombre,
                                                cambios = previo.lote,
                                                farmaciaIdParam = farmaciaId,
                                                sucursalIdParam = sucursalId,
                                                usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                                usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                                intentId = previo.intentId,
                                                proveedorId = provId
                                            )
                                            if (res.isSuccess) intentoCarritoPorProveedor.remove(claveProv)
                                        } else {
                                            res = Result.success(Unit)
                                        }
                                        if (res.isSuccess) {
                                            val restantes = deltasPendientesTrasIntento(previo.lote, loteSumar)
                                            if (restantes.isEmpty()) {
                                                res = Result.success(Unit)
                                            } else {
                                                val id2 = UUID.randomUUID().toString()
                                                intentoCarritoPorProveedor[claveProv] =
                                                    IntentoLoteCarrito(huellaLoteCarrito(restantes), id2, restantes)
                                                res = pedidoCompraRepository.guardarProductosCarrito(
                                                    proveedorNombre = proveedorNombre,
                                                    cambios = restantes,
                                                    farmaciaIdParam = farmaciaId,
                                                    sucursalIdParam = sucursalId,
                                                    usuarioId = SessionManager.idCajera.ifBlank { "Sistema" },
                                                    usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Sistema" },
                                                    intentId = id2,
                                                    proveedorId = provId
                                                )
                                            }
                                        }
                                    }
                                }
                                res
                            }
                        }
                    }
                    if (resultado.isFailure) {
                        // Vaciar abortado porque otra tablet cambió el pedido:
                        // no se devuelve la orden a la cola (volvería a fallar)
                        // y se deja que la escucha viva muestre la verdad actual.
                        val conflictoVaciado = resultado.exceptionOrNull() as? CarritoCambioException
                        if (conflictoVaciado != null) {
                            enVueloPorProveedor.remove(claveProv)
                            baseAntesEnVueloPorProveedor.remove(claveProv)
                            vaciadoEsperado.remove(claveProv)
                            val aviso = conflictoVaciado.message
                                ?: "El pedido cambió mientras lo vaciabas. No se borró nada."
                            avisoSincroniaCarrito = null
                            uiState.update { current ->
                                current.copy(
                                    pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                                    proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente(),
                                    mensajeError = aviso
                                )
                            }
                            // El resto de la cola (toques posteriores) sigue su curso.
                            continue
                        }
                        val opsADevolver = enVueloPorProveedor.remove(claveProv) ?: opsTomadas
                        val colaRestaurada = colasCarrito.getOrPut(claveProv) { mutableListOf() }
                        colaRestaurada.addAll(0, opsADevolver)
                        baseAntesEnVueloPorProveedor.remove(claveProv)

                        val err = resultado.exceptionOrNull()
                        val causa = err?.message?.takeIf { it.isNotBlank() } ?: "falló la conexión"
                        val esRed = esFallaDeRed(err, causa)
                        if (!esRed) {
                            intentoCarritoPorProveedor.remove(claveProv)
                        }
                        val aviso = if (esRed) {
                            "Problema de conexión al sincronizar pedido de '$proveedorNombre' ($causa). Usa Reintentar."
                        } else {
                            "Error al sincronizar pedido de '$proveedorNombre': $causa. Usa Reintentar."
                        }
                        avisoSincroniaCarrito = aviso
                        uiState.update { current ->
                            current.copy(
                                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente(),
                                mensajeError = aviso
                            )
                        }
                        break
                    }

                    val actual = ultimoServidorCarrito.toMutableMap()
                    when (primero) {
                        is OpCarrito.Vaciar -> {
                            actual.remove(claveProv)
                        }
                        is OpCarrito.Quitar -> {
                            val copia = actual[claveProv]?.toMutableMap()
                            if (copia != null) {
                                copia.remove(primero.productoId)
                                if (copia.isEmpty()) actual.remove(claveProv)
                                else actual[claveProv] = copia
                            }
                        }
                        is OpCarrito.Sumar -> {
                            val copia = actual[claveProv]?.toMutableMap() ?: mutableMapOf()
                            val antes = baseAntesEnVueloPorProveedor[claveProv] ?: emptyMap()
                            actual[claveProv] = fusionarLoteIdempotente(antes, copia, loteSumar)
                            if (actual[claveProv]?.isEmpty() == true) actual.remove(claveProv)
                        }
                    }
                    ultimoServidorCarrito = actual

                    enVueloPorProveedor.remove(claveProv)
                    baseAntesEnVueloPorProveedor.remove(claveProv)
                    intentoCarritoPorProveedor.remove(claveProv)
                    if (primero is OpCarrito.Vaciar) vaciadoEsperado.remove(claveProv)

                    if (cola.isEmpty()) colasCarrito.remove(claveProv)

                    val (nuevoAviso, msgLimpio) = limpiarAvisoSincroniaExitoso(
                        avisoSincroniaCarrito,
                        uiState.value.mensajeError
                    )
                    avisoSincroniaCarrito = nuevoAviso
                    uiState.update { current ->
                        current.copy(
                            pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                            proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente(),
                            mensajeError = msgLimpio
                        )
                    }

                    try {
                        if (primero is OpCarrito.Sumar && loteSumar.isNotEmpty()) {
                            val resLectura = pedidoCompraRepository.leerCarritoProveedor(
                                proveedorNombre, farmaciaId, sucursalId, proveedorId = provId
                            )
                            if (resLectura.isSuccess) {
                                val frescos = resLectura.getOrDefault(emptyMap())
                                val servActual = ultimoServidorCarrito.toMutableMap()
                                if (frescos.isEmpty()) servActual.remove(claveProv)
                                else servActual[claveProv] = frescos
                                ultimoServidorCarrito = servActual
                                uiState.update { current ->
                                    current.copy(pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito))
                                }
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Verificación de lectura: el lote ya se escribió
                    }
                }
            } finally {
                escritores.remove(claveProv)
            }
        }
    }

    /**
     * Vacía o elimina los ítems del borrador de pedido de un proveedor dado.
     *
     * @param proveedorNombre Nombre o clave del proveedor.
     * @param borrarServidor Si es true, envía la orden de vaciado a Firestore; si es false, solo limpia la memoria local.
     */
    fun limpiarPedidoProveedor(proveedorNombre: String, borrarServidor: Boolean = true) {
        val provEntidad = uiState.value.proveedores.find {
            it.nombre.trim().equals(proveedorNombre.trim(), ignoreCase = true) || it.id == proveedorNombre
        }
        val claveProv = claveLocalProveedor(provEntidad?.id ?: "", proveedorNombre)
        intentoEnvioIds.remove(claveProv)
        vaciadoEsperado.remove(claveProv)
        if (!borrarServidor) {
            val nuevoServidor = ultimoServidorCarrito.toMutableMap()
            nuevoServidor.remove(claveProv)
            nuevoServidor.remove(proveedorNombre)
            ultimoServidorCarrito = nuevoServidor
            uiState.update { current ->
                val mapa = current.pedidosPorProveedor.toMutableMap()
                mapa.remove(claveProv)
                mapa.remove(proveedorNombre)
                current.copy(
                    pedidosPorProveedor = mapa,
                    proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                )
            }
            return
        }
        intentarPurgarHuerfanos(forzar = true)
        // Foto exacta que la persona vio al confirmar el vaciado. Se calcula con
        // la misma regla que pinta el carrito (solo por ID de proveedor).
        // nombre es único). El servidor la compara antes de borrar: si otra
        // tablet agregó algo, aborta sin pisar el trabajo ajeno.
        if (esProveedorPlaceholder(proveedorNombre)) {
            // "Sin Proveedor" agrupa varios borradores: se conserva el vaciado
            // directo de siempre para no bloquearlo con una foto agregada.
            vaciadoEsperado.remove(claveProv)
        } else {
            vaciadoEsperado[claveProv] = carritoMostradoDeFicha(
                claves = clavesCarritoGrupo(claveProv, provEntidad),
                pedidosPorProveedor = uiState.value.pedidosPorProveedor
            ).filterValues { it > 0 }
        }
        colasCarrito.getOrPut(claveProv) { mutableListOf() }.add(OpCarrito.Vaciar)
        uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        asegurarEscritor(claveProv)
    }

    /**
     * Quita una línea puntual del borrador de un proveedor.
     *
     * Se usa para limpiar productos que quedaron en el carrito pero ya no
     * existen en el inventario: sin esta salida el pedido quedaría bloqueado
     * para siempre porque el servidor rechaza enviar líneas sin producto.
     *
     * @param claveProveedor ID o nombre del proveedor dueño del borrador.
     * @param productoId Identificador del producto a quitar.
     */
    fun quitarProductoDelCarrito(claveProveedor: String, productoId: String) {
        if (claveProveedor.isBlank() || productoId.isBlank()) return
        val ficha = uiState.value.proveedores.find {
            it.id == claveProveedor || it.nombre.trim().equals(claveProveedor.trim(), ignoreCase = true)
        }
        val claveProv = claveLocalProveedor(ficha?.id ?: "", ficha?.nombre ?: claveProveedor)
        colasCarrito.getOrPut(claveProv) { mutableListOf() }.add(OpCarrito.Quitar(productoId))
        uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        asegurarEscritor(claveProv)
    }

    /**
     * Pasa todo el pedido armado bajo "Sin Proveedor" al carrito de un
     * proveedor real, en una sola transacción y sin duplicar.
     *
     * El producto puede seguir sin proveedor habitual: este movimiento es del
     * pedido, no de la ficha. Si la persona marcó "guardar como habitual", el
     * coordinador de proveedores se encarga después de afiliar cada producto.
     *
     * @param proveedor Proveedor real elegido para este pedido.
     */
    suspend fun moverPedidoSinProveedorAProveedor(
        proveedor: Proveedor
    ): Result<Unit> {
        if (proveedor.nombre.isBlank()) {
            return Result.failure(IllegalArgumentException("El proveedor elegido no tiene nombre."))
        }
        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) {
            return Result.failure(IllegalStateException("No hay una sucursal activa para mover el pedido."))
        }

        // La foto visible puede incluir el grupo especial "Sin Proveedor";
        // el documento principal manda para el movimiento y la comparación.
        val principal = uiState.value.pedidosPorProveedor["Sin Proveedor"]
            ?.filterValues { it > 0 }
            ?.toMap()
            .orEmpty()
        val visible = agregarCarrosPlaceholder(uiState.value.pedidosPorProveedor)
            .filterValues { it > 0 }
        val esperado = if (principal.isNotEmpty()) principal else visible
        if (esperado.isEmpty()) {
            return Result.failure(IllegalStateException("El pedido sin proveedor está vacío."))
        }

        val resultado = pedidoCompraRepository.moverCarritoProveedor(
            origenNombre = "Sin Proveedor",
            destinoId = proveedor.id,
            destinoNombre = proveedor.nombre,
            farmaciaIdParam = farmaciaId,
            sucursalIdParam = sucursalId,
            usuarioId = SessionManager.idCajera,
            usuarioNombre = SessionManager.nombreUsuario,
            esperado = esperado
        )
        if (resultado.isFailure) return resultado

        // Refrescar la verdad local: el origen desaparece y el destino queda con
        // lo movido de inmediato (aunque la lectura fresca tarde o falle), para
        // que el panel del proveedor no parpadee vacío al navegar.
        val actual = ultimoServidorCarrito.toMutableMap()
        val claveDestino = claveLocalProveedor(proveedor.id, proveedor.nombre)
        val destinoPrevio = actual[claveDestino].orEmpty()
        actual.keys.removeIf { esProveedorPlaceholder(it) }
        val destinoOptimista = destinoPrevio.toMutableMap()
        esperado.forEach { (productoId, cantidad) ->
            destinoOptimista[productoId] = (destinoOptimista[productoId] ?: 0) + cantidad
        }
        actual[claveDestino] = destinoOptimista
        val leido = pedidoCompraRepository.leerCarritoProveedor(
            proveedorNombre = proveedor.nombre,
            farmaciaIdParam = farmaciaId,
            sucursalIdParam = sucursalId,
            proveedorId = proveedor.id.takeIf { it.isNotBlank() }
        )
        if (leido.isSuccess) {
            val carro = leido.getOrDefault(emptyMap())
            if (carro.isEmpty()) actual.remove(claveDestino) else actual[claveDestino] = carro
        }
        ultimoServidorCarrito = actual
        uiState.update { current ->
            current.copy(
                pedidosPorProveedor = construirCarritoMostrado(actual),
                proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
            )
        }
        return resultado
    }

    /**
     * Remueve un producto de todos los carritos de otros proveedores cuando se reasigna a uno nuevo.
     *
     * @param productoId Identificador único del producto.
     * @param proveedorExcluido Identificador o nombre del proveedor actual que conservará el producto.
     */
    fun limpiarProductoDeOtrosCarritos(productoId: String, proveedorExcluido: String?) {
        val carritos = uiState.value.pedidosPorProveedor
        var toco = false
        carritos.forEach { (claveProv, items) ->
            val provEntidad = uiState.value.proveedores.find { it.id == claveProv }
            val nombreDeClave = provEntidad?.nombre ?: claveProv
            val esExcluido = proveedorExcluido != null &&
                (claveProv.equals(proveedorExcluido, ignoreCase = true) ||
                    nombreDeClave.equals(proveedorExcluido, ignoreCase = true))
            if (esExcluido) return@forEach
            if ((items[productoId] ?: 0) > 0) {
                colasCarrito.getOrPut(claveProv) { mutableListOf() }.add(OpCarrito.Quitar(productoId))
                toco = true
                asegurarEscritor(claveProv)
            }
        }
        if (toco) {
            uiState.update { current ->
                current.copy(
                    pedidosPorProveedor = construirCarritoMostrado(ultimoServidorCarrito),
                    proveedoresConTrabajoPendiente = proveedoresConTrabajoPendiente()
                )
            }
        }
    }

    /**
     * Obtiene o genera un identificador único idempotente para el envío de un pedido de compras.
     *
     * @param claveIntento Clave única de la orden/proveedor para vincular el intento.
     * @return UUID de idempotencia para la transacción de envío.
     */
    fun obtenerOCrearIdEnvio(claveIntento: String): String {
        return intentoEnvioIds.getOrPut(claveIntento) {
            UUID.randomUUID().toString()
        }
    }

    /**
     * Descarta el identificador de intento de envío para una orden o proveedor dado.
     *
     * @param claveIntento Clave única de la orden/proveedor.
     */
    fun removerIdEnvio(claveIntento: String) {
        intentoEnvioIds.remove(claveIntento)
    }

    /**
     * Actualiza el estado del UIState y la memoria local tras confirmarse el envío exitoso de una orden de pedido.
     *
     * @param proveedorNombre Nombre del proveedor al que se emitió la orden.
     * @param proveedorId Identificador del proveedor.
     * @param provId Identificador canónico alternativo si aplica.
     * @param claveIntento Clave del intento de envío para descarte idempotente.
     * @param totalUnidades Total de unidades consolidadas en el pedido.
     * @param numeroOrden Código o número correlativo asignado a la orden enviada.
     * @param estado Estado asignado a la orden (ej: "ENVIADO").
     */
    fun limpiarTrasEnvioExitoso(
        proveedorNombre: String,
        proveedorId: String,
        provId: String?,
        claveIntento: String,
        totalUnidades: Int,
        numeroOrden: String,
        estado: String
    ) {
        intentoEnvioIds.remove(claveIntento)
        intentoEnvioIds.remove(proveedorNombre)
        val actualServidor = ultimoServidorCarrito.toMutableMap()
        actualServidor.remove(proveedorNombre)
        if (proveedorId.isNotBlank()) actualServidor.remove(proveedorId)
        if (provId != null) actualServidor.remove(provId)
        ultimoServidorCarrito = actualServidor
        limpiarPedidoProveedor(proveedorNombre, borrarServidor = false)
        uiState.update {
            it.copy(
                envioExitosoProveedor = proveedorNombre,
                unidadesExitoEnvio = totalUnidades,
                envioExitosoNumeroOrden = numeroOrden,
                envioExitosoEstado = estado
            )
        }
    }

    /**
     * Evalúa si un error producido durante la persistencia corresponde a una falla de conectividad reintentable.
     *
     * @param error Excepción capturada.
     * @param detalle Mensaje explicativo adicional.
     * @return true si el error puede resolverse reintentando la operación de red.
     */
    fun esFallaDeRed(error: Throwable?, detalle: String = ""): Boolean {
        if (error != null && ClasificadorErrorFirestore.esErrorReintentable(error)) return true
        if (detalle.isNotBlank() && ClasificadorErrorFirestore.esErrorReintentable(Exception(detalle))) return true
        return false
    }

    /**
     * Cancela todas las corrutinas escritoras activas y purga colas y memorias intermedias
     * debido a un cambio de contexto de sucursal o sesión de usuario (R1).
     */
    fun limpiarPorCambioDeSucursal() {
        colasCarrito.clear()
        enVueloPorProveedor.clear()
        baseAntesEnVueloPorProveedor.clear()
        avisoSincroniaCarrito = null
        escritores.values.toList().forEach { it.cancel() }
        escritores.clear()
        intentoEnvioIds.clear()
        intentoCarritoPorProveedor.clear()
        vaciadoEsperado.clear()
        ultimoServidorCarrito = emptyMap()
        ultimaPurgaMs = 0L
    }

    /**
     * Libera recursos, cancela corrutinas de persistencia activas y vacía las colas en memoria.
     */
    fun limpiar() {
        escritores.values.toList().forEach { it.cancel() }
        escritores.clear()
        colasCarrito.clear()
        enVueloPorProveedor.clear()
        baseAntesEnVueloPorProveedor.clear()
        vaciadoEsperado.clear()
    }
}
