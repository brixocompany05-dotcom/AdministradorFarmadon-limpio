package com.app.administradorfarmadon.compras.logica.coordinadores

import android.util.Log
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compartido.datos.ApiDocumentosPeru
import com.app.administradorfarmadon.compartido.datos.ResultadoConsultaDoc
import com.app.administradorfarmadon.compras.logica.*
import com.app.administradorfarmadon.inventario.compartido.datos.FalloLoteParcialException
import com.app.administradorfarmadon.inventario.compartido.datos.ProveedorRepository
import com.app.administradorfarmadon.inventario.compartido.datos.ResultadoBajaProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.ProveedorContrato
import com.app.administradorfarmadon.inventario.compartido.modelo.Proveedor
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConDocumentoFiscal
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConEmail
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConNombre
import com.app.administradorfarmadon.inventario.compartido.modelo.proveedorConTelefono
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.datos.InventarioFirestoreRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinador de administración de Proveedores y catálogo vinculado (R5, R8, R13).
 *
 * Responsabilidad única:
 * Centraliza la creación, edición, baja asistida con reasignación en lote,
 * reactivación, migración de legados, afiliación de productos y la escucha
 * quirúrgica viva del proveedor abierto.
 */
class GestionProveedoresCoordinador(
    private val uiState: MutableStateFlow<ComprasUiState>,
    private val scope: CoroutineScope,
    private val generacionContexto: AtomicInteger,
    private val proveedorRepository: ProveedorRepository,
    private val inventarioRepository: InventarioFirestoreRepository,
    private val carritoGestor: ReposicionCarritoGestor,
    private val onRecargarInventarioSilencioso: () -> Unit,
    private val onTraerCatalogoFresco: suspend () -> Result<List<PharmProduct>>,
    private val onMarcarErrorEscucha: (String) -> Unit
) {
    companion object {
        private const val TAG = "GestionProveedoresCoordinador"
    }

    private var jobEscuchaProveedorAbierto: Job? = null
    var proveedorAbiertoActual: String? = null
        private set

    val estaEscuchaProveedorAbiertoActiva: Boolean
        get() = jobEscuchaProveedorAbierto != null

    fun seleccionarProveedor(proveedorId: String) {
        uiState.update { it.copy(proveedorSeleccionadoId = proveedorId) }
        val prov = uiState.value.proveedores.find { it.id == proveedorId }
        establecerProveedorAbiertoReposicion(prov?.nombre ?: proveedorId)
    }

    fun deseleccionarProveedorPorRetiroRemoto() {
        establecerProveedorAbiertoReposicion(null)
        uiState.update {
            it.copy(
                proveedorSeleccionadoId = null,
                mensajeInfo = "El proveedor ya no existe en el sistema."
            )
        }
    }

    fun establecerProveedorAbiertoReposicion(proveedorNombre: String?) {
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null

        val nombreLimpio = proveedorNombre?.trim().orEmpty()
        if (nombreLimpio.isBlank()) {
            proveedorAbiertoActual = null
            return
        }
        proveedorAbiertoActual = nombreLimpio

        val farmaciaId = SessionManager.clienteIdGarantizado
        val sucursalId = SessionManager.sucursalIdEfectiva
        if (farmaciaId.isBlank() || sucursalId.isBlank()) return

        val estado = uiState.value
        val (provEntidad, avisoAmbiguedad) = resolverProveedorConAviso(
            id = nombreLimpio,
            ruc = nombreLimpio,
            nombre = nombreLimpio,
            proveedores = estado.proveedores
        )
        if (avisoAmbiguedad != null) {
            uiState.update { it.copy(mensajeInfo = avisoAmbiguedad) }
        }
        val provId = provEntidad?.id ?: (if (estado.proveedores.any { it.id == nombreLimpio }) nombreLimpio else "")

        val prodsDeEsteProveedor = estado.todosLosProductos.filter { p ->
            if (provEntidad != null) {
                perteneceAProveedor(p, provEntidad)
            } else {
                resolverProveedorProducto(p, estado.proveedores).equals(nombreLimpio, ignoreCase = true)
            }
        }
        val idsConocidos = prodsDeEsteProveedor.map { it.id }.filter { it.isNotBlank() }

        jobEscuchaProveedorAbierto = scope.launch {
            val flow = if (idsConocidos.isNotEmpty()) {
                inventarioRepository.observarProductosPharmPorIds(farmaciaId, sucursalId, idsConocidos)
            } else if (provId.isNotBlank()) {
                inventarioRepository.observarProductosDeProveedor(farmaciaId, sucursalId, provId, nombreLimpio)
            } else null

            flow?.catch { e ->
                Log.e(TAG, "Error en escucha viva de productos de $nombreLimpio: ${e.message}", e)
                onMarcarErrorEscucha("Error de sincronización con productos de $nombreLimpio: ${e.message}")
            }?.collect { prodsActualizados ->
                if (prodsActualizados.isNotEmpty()) {
                    uiState.update { current ->
                        val mapaNuevos = prodsActualizados.associateBy { it.id }
                        val listaActualizada = current.todosLosProductos.map { viejo ->
                            mapaNuevos[viejo.id] ?: viejo
                        }
                        current.copy(todosLosProductos = listaActualizada)
                    }
                }
            }
        }
    }

    fun abrirDialogoCrearProveedor() {
        uiState.update { it.copy(mostrarDialogoProveedor = true, proveedorEditandoId = null) }
    }

    fun abrirDialogoEditarProveedor(proveedor: Proveedor) {
        uiState.update {
            it.copy(
                mostrarDialogoProveedor = true,
                proveedorEditandoId = proveedor.id,
                // Congela la foto de la ficha que la persona está viendo: la base del
                // guardado parcial para no aplastar cambios de compañeros (R26).
                proveedorEditandoOriginal = proveedor
            )
        }
    }

    fun cerrarDialogoProveedor() {
        if (uiState.value.guardandoProveedor) return
        uiState.update {
            it.copy(
                mostrarDialogoProveedor = false,
                proveedorEditandoId = null,
                proveedorEditandoOriginal = null,
                errorGuardadoProveedor = null
            )
        }
    }

    fun guardarProveedor(
        nombre: String,
        idFiscal: String,
        contacto: String,
        telefono: String,
        email: String,
        direccion: String,
        montoMinimo: Double = 0.0
    ) {
        val nombreTrim = nombre.trim()
        if (nombreTrim.isBlank()) {
            uiState.update { it.copy(errorGuardadoProveedor = "El nombre o razón social del proveedor es obligatorio.") }
            return
        }

        if (uiState.value.guardandoProveedor) return

        val editando = uiState.value.proveedorEditando
        val proveedoresLista = uiState.value.proveedores
        val rucTrim = idFiscal.trim()
        val telTrim = telefono.trim()
        val emailTrim = email.trim()

        // Validación canónica SSOT (R25): ningún dato único puede quedar vinculado a dos proveedores.
        proveedorConDocumentoFiscal(rucTrim, editando?.id, proveedoresLista)?.let { dup ->
            uiState.update {
                it.copy(errorGuardadoProveedor = "El documento fiscal $rucTrim ya está vinculado al proveedor «${dup.nombre}».")
            }
            return
        }
        proveedorConNombre(nombreTrim, editando?.id, proveedoresLista)?.let { dup ->
            uiState.update {
                it.copy(errorGuardadoProveedor = "La razón social «$nombreTrim» ya está registrada como «${dup.nombre}».")
            }
            return
        }
        proveedorConTelefono(telTrim, editando?.id, proveedoresLista)?.let { dup ->
            uiState.update {
                it.copy(errorGuardadoProveedor = "El teléfono $telTrim ya está vinculado al proveedor «${dup.nombre}».")
            }
            return
        }
        proveedorConEmail(emailTrim, editando?.id, proveedoresLista)?.let { dup ->
            uiState.update {
                it.copy(errorGuardadoProveedor = "El correo $emailTrim ya está vinculado al proveedor «${dup.nombre}».")
            }
            return
        }

        val nombrePrevio = editando?.nombre?.trim().orEmpty()
        if (editando != null && nombrePrevio.isNotBlank() && !nombreTrim.equals(nombrePrevio, ignoreCase = true)) {
            val llavesPrevias = clavesCarritoGrupo(nombrePrevio, editando)
            val hayBorrador = llavesPrevias.any { k -> uiState.value.pedidosPorProveedor[k]?.values?.any { it > 0 } == true }
            if (hayBorrador) {
                uiState.update {
                    it.copy(errorGuardadoProveedor = "Envía o vacía el pedido en curso de '$nombrePrevio' antes de cambiarle el nombre: el borrador vive bajo ese nombre.")
                }
                return
            }
        }
        val montoLimpio = if (montoMinimo < 0.0) 0.0 else montoMinimo
        val proveedorAGuardar = Proveedor(
            id = editando?.id ?: "",
            nombre = nombreTrim,
            idFiscal = idFiscal.trim(),
            contacto = contacto.trim(),
            telefono = telefono.trim(),
            email = email.trim(),
            direccion = direccion.trim(),
            montoMinimoPedido = montoLimpio
        )

        uiState.update {
            it.copy(
                guardandoProveedor = true,
                errorGuardadoProveedor = null,
                mensajeError = null,
                mensajeExito = null
            )
        }

        scope.launch {
            val clienteId = SessionManager.clienteIdGarantizado
            val sucursalId = SessionManager.sucursalIdEfectiva
            val provId = editando?.id.orEmpty()
            if (editando != null && nombrePrevio.isNotBlank() && !nombreTrim.equals(nombrePrevio, ignoreCase = true)) {
                val checkServidor: Boolean = try {
                    proveedorRepository.tieneBorradorConItems(clienteId, sucursalId, provId, nombrePrevio)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    Log.w(TAG, "Error verificando borrador en servidor para renombramiento de '$nombrePrevio' (fail-closed): ${e.message}", e)
                    true
                }
                if (checkServidor) {
                    uiState.update {
                        it.copy(
                            guardandoProveedor = false,
                            errorGuardadoProveedor = "Envía o vacía el pedido en curso de '$nombrePrevio' antes de cambiarle el nombre: el borrador vive bajo ese nombre."
                        )
                    }
                    return@launch
                }
            }

            val res = proveedorRepository.registrarOActualizarProveedor(
                proveedorAGuardar,
                uiState.value.proveedorEditandoOriginal?.let { ProveedorContrato.fotoEditableFormulario(it) }
            )
            if (res.isSuccess) {
                uiState.update {
                    it.copy(
                        guardandoProveedor = false,
                        mostrarDialogoProveedor = false,
                        proveedorEditandoId = null,
                        proveedorEditandoOriginal = null,
                        mensajeExito = "Proveedor \"${proveedorAGuardar.nombre}\" guardado correctamente."
                    )
                }
            } else {
                val errorMsg = res.exceptionOrNull()?.message ?: "Error al guardar el proveedor."
                uiState.update {
                    it.copy(
                        guardandoProveedor = false,
                        errorGuardadoProveedor = errorMsg,
                        mensajeError = if (!it.mostrarDialogoProveedor) errorMsg else it.mensajeError
                    )
                }
            }
        }
    }

    /**
     * Consulta el padrón oficial (DNI o RUC) para autocompletar la ficha de un proveedor (R8).
     *
     * @param tipo Tipo de documento fiscal ("DNI" o "RUC").
     * @param numero Número de identificación oficial.
     * @param onResultado Callback con nombre/razón social y dirección fiscal encontrada o nulls.
     */
    fun consultarDocumentoProveedor(
        tipo: String,
        numero: String,
        onResultado: (String?, String?) -> Unit
    ) {
        scope.launch {
            when (val res = ApiDocumentosPeru.consultar(tipo, numero)) {
                is ResultadoConsultaDoc.Encontrado -> {
                    onResultado(res.nombreCompleto, res.direccion.takeIf { it.isNotBlank() })
                }
                else -> {
                    onResultado(null, null)
                }
            }
        }
    }

    /**
     * Busca un RUC en el padrón y devuelve el resultado COMPLETO (razón social,
     * dirección, estado y condición) para la tarjeta de solo lectura del alta.
     * No inventa nada: si no hay respuesta, devuelve el fallo real (R3, R19).
     */
    fun buscarRucProveedor(numero: String, onResultado: (ResultadoConsultaDoc) -> Unit) {
        scope.launch { onResultado(ApiDocumentosPeru.consultar("RUC", numero)) }
    }

    fun darDeBajaProveedor(
        proveedor: Proveedor,
        nuevoProveedor: Proveedor? = null,
        desvincularProductos: Boolean = false,
        onResult: (Boolean, String) -> Unit
    ) {
        if (uiState.value.eliminandoProveedor) return
        uiState.update { it.copy(eliminandoProveedor = true, mensajeError = null) }
        scope.launch {
            try {
                val clienteId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val usuarioEmail = SessionManager.email
                val usuarioNombre = SessionManager.nombreUsuario.ifBlank { "Administración" }

                // Si el catálogo fresco no se pudo traer, no se archiva "a ciegas": la lista
                // de productos a mover podría estar vieja y el resultado final mentiría (R3).
                val recarga = onTraerCatalogoFresco()
                if (recarga.isFailure) {
                    val avisoCatalogo = "No pude actualizar el catálogo de productos; verifica tu conexión y reintenta."
                    uiState.update { it.copy(eliminandoProveedor = false) }
                    onResult(false, avisoCatalogo)
                    return@launch
                }
                val catalogoFresco = recarga.getOrThrow()
                val productosIdsVinculados = catalogoFresco
                    .filter { perteneceAProveedor(it, proveedor) }
                    .map { it.id }
                    .filter { it.isNotBlank() }
                    .distinct()

                val result = proveedorRepository.darDeBajaProveedor(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = proveedor.id,
                    productosIds = if (nuevoProveedor != null || desvincularProductos) productosIdsVinculados else emptyList(),
                    destino = nuevoProveedor,
                    desvincularProductos = desvincularProductos,
                    usuarioEmail = usuarioEmail,
                    usuarioNombre = usuarioNombre
                )

                if (result.isFailure) {
                    val errBaja = result.exceptionOrNull()?.message ?: "Error al archivar el proveedor."
                    onRecargarInventarioSilencioso()
                    uiState.update { it.copy(eliminandoProveedor = false, mensajeError = errBaja) }
                    onResult(false, errBaja)
                    return@launch
                }

                val resultado = result.getOrNull() ?: ResultadoBajaProveedor(0, yaEstabaCompleto = false)
                // Si el resultado ya estaba completo, no se toca ni el borrador: no hay nada
                // que limpiar y la persona solo necesita saber que su intento sí terminó.
                if (!resultado.yaEstabaCompleto) {
                    carritoGestor.limpiarPedidoProveedor(proveedor.nombre, borrarServidor = true)
                }
                onRecargarInventarioSilencioso()
                val cantMovidos = resultado.productosMovidos
                // El mensaje describe lo realmente elegido y hecho, incluso con cero productos:
                // nunca dice "conservados" cuando se pidió transferir o desvincular (R3), y el
                // reintento de un archivado que ya se había completado no culpa a otra terminal.
                val msj = when {
                    resultado.yaEstabaCompleto ->
                        "Proveedor '${proveedor.nombre}' ya quedó archivado y sus productos ya están como " +
                            "los pediste: tu primer intento sí se completó (o alguien terminó lo mismo). " +
                            "No hay nada que reintentar."
                    nuevoProveedor != null && resultado.esContinuacion ->
                        "Proveedor '${proveedor.nombre}' archivado. Se completó la transferencia pendiente: " +
                            "los productos ya están en ${nuevoProveedor.nombre}."
                    desvincularProductos && resultado.esContinuacion ->
                        "Proveedor '${proveedor.nombre}' archivado. Se completó la desvinculación pendiente: " +
                            "los productos ya quedaron sin proveedor."
                    nuevoProveedor != null && cantMovidos > 0 ->
                        "Proveedor '${proveedor.nombre}' archivado. Se transfirieron $cantMovidos producto(s) a ${nuevoProveedor.nombre}."
                    nuevoProveedor != null ->
                        "Proveedor '${proveedor.nombre}' archivado. No había productos pendientes por transferir."
                    desvincularProductos && cantMovidos > 0 ->
                        "Proveedor '${proveedor.nombre}' archivado y $cantMovidos producto(s) desvinculado(s)."
                    desvincularProductos ->
                        "Proveedor '${proveedor.nombre}' archivado. No había productos pendientes por desvincular."
                    else ->
                        "Proveedor '${proveedor.nombre}' archivado correctamente (productos conservados)."
                }
                uiState.update {
                    it.copy(
                        eliminandoProveedor = false,
                        mensajeExito = msj,
                        mensajeError = null
                    )
                }
                onResult(true, msj)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = e.message ?: "Error inesperado al dar de baja al proveedor."
                uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                onResult(false, msg)
            }
        }
    }

    fun reactivarProveedor(
        proveedor: Proveedor,
        onResult: (Boolean, String) -> Unit
    ) {
        if (uiState.value.eliminandoProveedor) return
        uiState.update { it.copy(eliminandoProveedor = true, mensajeError = null) }
        scope.launch {
            try {
                val clienteId = SessionManager.clienteIdGarantizado
                val sucursalId = SessionManager.sucursalIdEfectiva
                val result = proveedorRepository.reactivarProveedor(
                    clienteId = clienteId,
                    sucursalId = sucursalId,
                    proveedorId = proveedor.id,
                    usuarioEmail = SessionManager.email
                )
                result.onSuccess {
                    val msj = "Proveedor '${proveedor.nombre}' reactivado correctamente."
                    uiState.update {
                        it.copy(
                            eliminandoProveedor = false,
                            mensajeExito = msj
                        )
                    }
                    onResult(true, msj)
                }.onFailure { e ->
                    val msg = e.message ?: "Error al reactivar el proveedor."
                    uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                    onResult(false, msg)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = e.message ?: "Error inesperado al reactivar el proveedor."
                uiState.update { it.copy(eliminandoProveedor = false, mensajeError = msg) }
                onResult(false, msg)
            }
        }
    }

    fun vincularProductoAProveedor(
        productoId: String,
        proveedor: Proveedor,
        cantidadAPedir: Int = 0,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) {
        scope.launch {
            val res = proveedorRepository.vincularProducto(productoId, proveedor.id, proveedor.nombre)
            res.fold(
                onSuccess = {
                    carritoGestor.limpiarProductoDeOtrosCarritos(productoId, proveedor.nombre)
                    onRecargarInventarioSilencioso()
                    if (cantidadAPedir > 0) {
                        carritoGestor.aplicarCambiosCarrito(proveedor.id, proveedor.nombre, mapOf(productoId to cantidadAPedir))
                        uiState.update { it.copy(mensajeExito = "Producto afiliado a ${proveedor.nombre} y $cantidadAPedir und. agregadas al borrador de pedido.") }
                    } else {
                        uiState.update { it.copy(mensajeExito = "Producto afiliado a ${proveedor.nombre}.") }
                    }
                },
                onFailure = { e ->
                    uiState.update { it.copy(mensajeError = "No se pudo afiliar el producto: ${e.message}") }
                }
            )
            onResultado?.invoke(res)
        }
    }

    /**
     * Afilia varios productos al mismo proveedor en una sola operación
     * (asignación masiva desde Reposición → "Sin proveedor habitual").
     *
     * @param productoIds Productos elegidos en la selección múltiple.
     * @param proveedor Proveedor destino ya elegido.
     * @param onResultado Resultado real para que la pantalla cierre el modo
     * selección solo cuando la escritura confirmó.
     */
    fun vincularProductosMasivo(
        productoIds: List<String>,
        proveedor: Proveedor,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) {
        scope.launch {
            val res = proveedorRepository.vincularProductosMasivo(productoIds, proveedor.id, proveedor.nombre)
            res.fold(
                onSuccess = {
                    productoIds.forEach { productoId ->
                        carritoGestor.limpiarProductoDeOtrosCarritos(productoId, proveedor.nombre)
                    }
                    onRecargarInventarioSilencioso()
                    val n = productoIds.distinct().size
                    uiState.update {
                        it.copy(
                            mensajeExito = if (n == 1) {
                                "1 producto afiliado a ${proveedor.nombre}."
                            } else {
                                "$n productos afiliados a ${proveedor.nombre}."
                            }
                        )
                    }
                },
                onFailure = { e ->
                    uiState.update { it.copy(mensajeError = "No se pudo afiliar en masa: ${e.message}") }
                }
            )
            onResultado?.invoke(res)
        }
    }

    /**
     * Pasa el pedido armado sin proveedor al proveedor elegido.
     *
     * El pedido se mueve en una transacción (no se pierde ni se duplica). Si la
     * persona marcó [guardarComoHabitual], después se afilian los productos; si
     * esa afiliación falla, el pedido ya está intacto y se informa sin borrar nada.
     *
     * @param proveedor Proveedor real elegido para este pedido.
     * @param guardarComoHabitual Si true, los productos quedan afiliados a la ficha.
     * @param onResultado Resultado real para que la pantalla navegue o muestre el error.
     */
    fun moverPedidoSinProveedorAProveedor(
        proveedor: Proveedor,
        guardarComoHabitual: Boolean,
        onResultado: ((Result<Unit>) -> Unit)? = null
    ) {
        scope.launch {
            if (proveedor.nombre.isBlank() || esPlaceholderProveedor(proveedor.nombre)) {
                val msg = "Elige un proveedor real para este pedido."
                uiState.update { it.copy(mensajeError = msg) }
                onResultado?.invoke(Result.failure(IllegalArgumentException(msg)))
                return@launch
            }
            val productosMovidos = agregarCarrosPlaceholder(uiState.value.pedidosPorProveedor)
                .filterValues { it > 0 }
                .keys
                .toList()
            if (productosMovidos.isEmpty()) {
                val msg = "El pedido sin proveedor está vacío."
                uiState.update { it.copy(mensajeError = msg) }
                onResultado?.invoke(Result.failure(IllegalStateException(msg)))
                return@launch
            }

            val resultado = try {
                carritoGestor.moverPedidoSinProveedorAProveedor(
                    proveedor = proveedor
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }

            var avisoFallo: String? = null
            resultado.fold(
                onSuccess = {
                    var fallosAfiliacion = 0
                    if (guardarComoHabitual) {
                        productosMovidos.forEach { productoId ->
                            try {
                                proveedorRepository.vincularProducto(
                                    productoId = productoId,
                                    proveedorId = proveedor.id,
                                    proveedorNombre = proveedor.nombre
                                ).onFailure { fallosAfiliacion++ }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                fallosAfiliacion++
                            }
                        }
                        onRecargarInventarioSilencioso()
                    }
                    val mensaje = when {
                        guardarComoHabitual && fallosAfiliacion == 0 ->
                            "Pedido pasado a ${proveedor.nombre} y guardado como proveedor habitual. Revisa y envía."
                        guardarComoHabitual ->
                            "Pedido pasado a ${proveedor.nombre}. No se pudo guardar como habitual en $fallosAfiliacion producto(s); el pedido está intacto."
                        else ->
                            "Pedido pasado a ${proveedor.nombre}. Los productos siguen sin proveedor habitual. Revisa y envía."
                    }
                    uiState.update { it.copy(mensajeExito = mensaje, mensajeError = null) }
                },
                onFailure = { e ->
                    // Si la red falla, la transacción pudo haber quedado aplicada.
                    // No se afirma que no se pasó: se manda a revisar el directorio.
                    val aviso = if (carritoGestor.esFallaDeRed(e)) {
                        "No sabemos si el pedido se pasó (se cortó la conexión). Revisa el directorio antes de reintentar: si el proveedor ya lo tiene, no lo repitas."
                    } else {
                        "No se pudo pasar el pedido: ${e.message ?: "sin detalle"}"
                    }
                    avisoFallo = aviso
                    uiState.update { it.copy(mensajeError = aviso) }
                }
            )
            // La pantalla recibe la causa en palabras simples, no el error crudo
            // de Firestore, para que el diálogo tenga la misma verdad que el aviso.
            onResultado?.invoke(
                avisoFallo?.let { Result.failure(IllegalStateException(it)) } ?: resultado
            )
        }
    }

    /**
     * Desvincula el proveedor habitual de un producto y avisa el resultado real al llamador
     * (la pantalla espera la confirmación del servidor antes de cerrar el diálogo, R26).
     *
     * @param productoId Identificador del producto a desvincular.
     * @param onResultado Callback opcional con el resultado real de la operación.
     */
    fun desvincularProductoDeProveedor(productoId: String, onResultado: ((Result<Unit>) -> Unit)? = null) {
        scope.launch {
            val res = proveedorRepository.desvincularProducto(productoId)
            res.fold(
                onSuccess = {
                    carritoGestor.limpiarProductoDeOtrosCarritos(productoId, null)
                    onRecargarInventarioSilencioso()
                    uiState.update { it.copy(mensajeExito = "Producto desvinculado del proveedor.") }
                },
                onFailure = { e ->
                    uiState.update { it.copy(mensajeError = "No se pudo desvincular el producto: ${e.message}") }
                }
            )
            onResultado?.invoke(res)
        }
    }

    fun limpiarPorCambioDeSucursal() {
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null
        proveedorAbiertoActual = null
    }

    fun limpiar() {
        jobEscuchaProveedorAbierto?.cancel()
        jobEscuchaProveedorAbierto = null
        proveedorAbiertoActual = null
    }
}
