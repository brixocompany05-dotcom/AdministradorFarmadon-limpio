package com.app.administradorfarmadon.inventario.conteofisico.logica

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarIngresoNoCompra
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.OrdenLotesFefo
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import kotlin.math.abs

enum class ModoConteoFisico {
    ESCANER_LIBRE,
    POR_CATEGORIA,
    POR_UBICACION,
    TODA_LA_SEDE
}

/**
 * Línea individual dentro de una sesión de conteo físico masivo.
 */
data class LineaConteoFisico(
    val producto: PharmProduct,
    val stockSistema: Double,
    val lotesDisponibles: List<LoteProducto> = emptyList(),
    val loteObjetivo: String,
    val vencimientoObjetivo: String,
    val loteConfirmado: Boolean = lotesDisponibles.size <= 1,
    val teniaVencimientoPrevio: Boolean = vencimientoObjetivo.isNotBlank(),
    val costoReferencia: Double,
    val contado: Double? = null,
    val operacionId: String = UUID.randomUUID().toString(),
    val aplicado: Boolean = false,
    val errorLinea: String? = null
) {
    val diferencia: Double
        get() = (contado ?: stockSistema) - stockSistema

    val tieneDiferencia: Boolean
        get() = contado != null && abs(contado - stockSistema) > 0.0001
}

data class ConteoFisicoUiState(
    val modo: ModoConteoFisico = ModoConteoFisico.ESCANER_LIBRE,
    val filtroSeleccionado: String = "",
    val busqueda: String = "",
    val motivo: String = "Conteo físico de inventario",
    val lineas: List<LineaConteoFisico> = emptyList(),
    val aplicando: Boolean = false,
    val progresoAplicacion: Pair<Int, Int>? = null,
    val avisoExito: String? = null,
    val errorGeneral: String? = null
) {
    val totalContadas: Int get() = lineas.count { it.contado != null }
    val totalCuadran: Int get() = lineas.count { it.contado != null && !it.tieneDiferencia }
    val totalSobrantes: Int get() = lineas.count { it.tieneDiferencia && it.diferencia > 0 }
    val totalFaltantes: Int get() = lineas.count { it.tieneDiferencia && it.diferencia < 0 }
    val pendientesDeAplicar: Int get() = lineas.count { it.tieneDiferencia && !it.aplicado }
}

/**
 * ViewModel para sesiones de toma de conteo físico masivo (R5.1, R9, R25).
 *
 * Reutiliza las puertas canónicas [AplicarIngresoNoCompra] (sobrantes) y
 * [AplicarSalidaAjuste] (faltantes) para garantizar atomicidad, Kardex y
 * trazabilidad por cada línea con diferencia.
 */
class ConteoFisicoViewModel(
    private val aplicarIngreso: AplicarIngresoNoCompra = AplicarIngresoNoCompra(),
    private val aplicarSalida: AplicarSalidaAjuste = AplicarSalidaAjuste()
) : ViewModel() {

    private val _uiState = MutableStateFlow(ConteoFisicoUiState())
    val uiState: StateFlow<ConteoFisicoUiState> = _uiState.asStateFlow()

    fun seleccionarModo(modo: ModoConteoFisico, productosSede: List<PharmProduct>) {
        when (modo) {
            ModoConteoFisico.ESCANER_LIBRE -> {
                _uiState.update {
                    it.copy(
                        modo = modo,
                        filtroSeleccionado = "",
                        avisoExito = null,
                        errorGeneral = null
                    )
                }
            }
            ModoConteoFisico.TODA_LA_SEDE -> {
                viewModelScope.launch {
                    val nuevasLineas = withContext(Dispatchers.Default) {
                        productosSede.filter { it.activo }.map { crearLinea(it) }
                    }
                    _uiState.update {
                        it.copy(
                            modo = modo,
                            filtroSeleccionado = "",
                            lineas = nuevasLineas,
                            avisoExito = null,
                            errorGeneral = null
                        )
                    }
                }
            }
            ModoConteoFisico.POR_CATEGORIA,
            ModoConteoFisico.POR_UBICACION -> {
                _uiState.update {
                    it.copy(
                        modo = modo,
                        filtroSeleccionado = "",
                        lineas = emptyList(),
                        avisoExito = null,
                        errorGeneral = null
                    )
                }
            }
        }
    }

    fun seleccionarFiltroGrupo(grupo: String, productosSede: List<PharmProduct>) {
        val modo = _uiState.value.modo
        viewModelScope.launch {
            val nuevasLineas = withContext(Dispatchers.Default) {
                productosSede.filter { p ->
                    p.activo && when (modo) {
                        ModoConteoFisico.POR_CATEGORIA -> p.category.equals(grupo, ignoreCase = true)
                        ModoConteoFisico.POR_UBICACION -> p.ubicacion.equals(grupo, ignoreCase = true)
                        else -> false
                    }
                }.map { prod -> crearLinea(prod) }
            }
            _uiState.update {
                it.copy(
                    filtroSeleccionado = grupo,
                    lineas = nuevasLineas,
                    avisoExito = null,
                    errorGeneral = null
                )
            }
        }
    }

    fun onBusquedaChange(texto: String) {
        _uiState.update { it.copy(busqueda = texto) }
    }

    fun onMotivoChange(texto: String) {
        _uiState.update { it.copy(motivo = texto.take(120)) }
    }

    /**
     * Agrega o suma +1 cuando se escanea un código de barras o se elige un producto.
     */
    fun escanearOAgregar(producto: PharmProduct, sumarUno: Boolean = true) {
        _uiState.update { estado ->
            val lista = estado.lineas.toMutableList()
            val idx = lista.indexOfFirst { it.producto.id == producto.id }
            if (idx >= 0) {
                val actual = lista[idx]
                val nuevoContado = if (sumarUno) (actual.contado ?: 0.0) + 1.0 else (actual.contado ?: actual.stockSistema)
                lista[idx] = actual.copy(contado = nuevoContado, aplicado = false, errorLinea = null)
            } else {
                lista.add(0, crearLinea(producto, contadoInicial = if (sumarUno) 1.0 else null))
            }
            estado.copy(lineas = lista, avisoExito = null, errorGeneral = null)
        }
    }

    fun actualizarContado(productoId: String, nuevoContado: Double?) {
        _uiState.update { estado ->
            val lista = estado.lineas.map { linea ->
                if (linea.producto.id == productoId) {
                    linea.copy(
                        contado = nuevoContado?.coerceAtLeast(0.0),
                        aplicado = false,
                        errorLinea = null
                    )
                } else linea
            }
            estado.copy(lineas = lista, avisoExito = null, errorGeneral = null)
        }
    }

    fun marcarCuadra(productoId: String) {
        _uiState.update { estado ->
            val lista = estado.lineas.map { linea ->
                if (linea.producto.id == productoId) {
                    linea.copy(contado = linea.stockSistema, aplicado = false, errorLinea = null)
                } else linea
            }
            estado.copy(lineas = lista, avisoExito = null, errorGeneral = null)
        }
    }

    fun actualizarVencimiento(productoId: String, vencimiento: String) {
        val limpio = vencimiento.filter { it.isDigit() || it == '/' }.take(7)
        _uiState.update { estado ->
            val lista = estado.lineas.map { linea ->
                if (linea.producto.id == productoId) {
                    linea.copy(vencimientoObjetivo = limpio, aplicado = false, errorLinea = null)
                } else linea
            }
            estado.copy(lineas = lista, avisoExito = null, errorGeneral = null)
        }
    }

    /** Selecciona explícitamente el lote real al que corresponde la diferencia (cero suposición). */
    fun seleccionarLote(productoId: String, loteNumero: String) {
        _uiState.update { estado ->
            val lista = estado.lineas.map { linea ->
                if (linea.producto.id == productoId) {
                    val lote = linea.lotesDisponibles.firstOrNull {
                        it.numero.equals(loteNumero, ignoreCase = true)
                    } ?: return@map linea
                    linea.copy(
                        loteObjetivo = lote.numero,
                        vencimientoObjetivo = lote.vencimiento,
                        teniaVencimientoPrevio = lote.vencimiento.isNotBlank(),
                        costoReferencia = CostoRealLote.costoUnitario(lote),
                        loteConfirmado = true,
                        aplicado = false,
                        errorLinea = null
                    )
                } else linea
            }
            estado.copy(lineas = lista, avisoExito = null, errorGeneral = null)
        }
    }

    fun quitarLinea(productoId: String) {
        _uiState.update { estado ->
            estado.copy(lineas = estado.lineas.filterNot { it.producto.id == productoId })
        }
    }

    fun limpiarSesion() {
        _uiState.value = ConteoFisicoUiState()
    }

    fun aplicarAjustes(farmaciaId: String, sucursalId: String) {
        val estadoActual = _uiState.value
        if (estadoActual.aplicando) return
        val porAplicar = estadoActual.lineas.filter { it.tieneDiferencia && !it.aplicado }
        if (porAplicar.isEmpty()) {
            _uiState.update {
                it.copy(avisoExito = "Todos los productos contados cuadran con el sistema.")
            }
            return
        }

        val email = try { SessionManager.email } catch (_: Exception) { "" }
        val nombre = try { SessionManager.nombreUsuario.ifBlank { email } } catch (_: Exception) { "Administrador" }
        val rol = try { SessionManager.rol } catch (_: Exception) { "" }
        val motivoFinal = estadoActual.motivo.trim().ifBlank { "Conteo físico de inventario" }

        _uiState.update {
            it.copy(
                aplicando = true,
                progresoAplicacion = 0 to porAplicar.size,
                errorGeneral = null,
                avisoExito = null
            )
        }

        viewModelScope.launch {
            var exitosos = 0
            var fallidos = 0

            for ((idxLinea, linea) in porAplicar.withIndex()) {
                _uiState.update { it.copy(progresoAplicacion = (idxLinea + 1) to porAplicar.size) }
                if (linea.lotesDisponibles.size > 1 && !linea.loteConfirmado) {
                    fallidos++
                    marcarErrorLinea(linea.producto.id, "Este producto tiene varios lotes: elige a cuál corresponde la diferencia.")
                    continue
                }
                val diff = linea.diferencia
                val res = if (diff > 0) {
                    aplicarIngreso.ejecutar(
                        ComandoOperacionCompras.IngresoNoCompra(
                            operacionId = linea.operacionId,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            usuarioEmail = email,
                            usuarioNombre = nombre,
                            productId = linea.producto.id,
                            productoNombre = linea.producto.name,
                            empaque = linea.producto.empaque.ifBlank { "Unidad" },
                            loteNumero = linea.loteObjetivo.ifBlank { "CONTEO_FISICO" },
                            vencimiento = linea.vencimientoObjetivo,
                            cantidad = diff,
                            tipo = "SOBRANTE",
                            motivo = motivoFinal,
                            costoUnitario = linea.costoReferencia
                        )
                    )
                } else {
                    val faltante = abs(diff)
                    val loteElegido = linea.lotesDisponibles.firstOrNull {
                        it.numero.equals(linea.loteObjetivo, ignoreCase = true)
                    }
                    val cubreUnSoloLote = linea.lotesDisponibles.size <= 1 ||
                        faltante <= (loteElegido?.cantidad ?: 0.0) + 0.0001
                    if (cubreUnSoloLote) {
                        aplicarSalida.ejecutar(
                            ComandoOperacionCompras.SalidaAjuste(
                                operacionId = linea.operacionId,
                                farmaciaId = farmaciaId,
                                sucursalId = sucursalId,
                                usuarioEmail = email,
                                usuarioNombre = nombre,
                                productId = linea.producto.id,
                                productoNombre = linea.producto.name,
                                loteNumero = linea.loteObjetivo,
                                cantidad = faltante,
                                tipo = "ERROR_INVENTARIO",
                                motivo = motivoFinal,
                                usuarioRol = rol
                            )
                        )
                    } else {
                        // El faltante supera el lote elegido: se reparte entre
                        // sus lotes reales en orden FEFO para no dejar el
                        // conteo bloqueado cuando el stock vive en varios lotes.
                        aplicarSalidaFaltanteFefo(
                            linea = linea,
                            faltanteTotal = faltante,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            email = email,
                            nombre = nombre,
                            rol = rol,
                            motivo = motivoFinal
                        )
                    }
                }

                when (res) {
                    is ResultadoOperacionFinanciera.Aplicada,
                    is ResultadoOperacionFinanciera.YaAplicada -> {
                        exitosos++
                        _uiState.update { est ->
                            est.copy(
                                lineas = est.lineas.map {
                                    if (it.producto.id == linea.producto.id) it.copy(aplicado = true, errorLinea = null)
                                    else it
                                }
                            )
                        }
                    }
                    is ResultadoOperacionFinanciera.ErrorReintentable -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.causa)
                    }
                    is ResultadoOperacionFinanciera.ErrorPermanente -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.causa)
                    }
                    is ResultadoOperacionFinanciera.Conflicto -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.motivo)
                    }
                    is ResultadoOperacionFinanciera.Pendiente -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.mensaje.ifBlank { "Pendiente de confirmación." })
                    }
                    is ResultadoOperacionFinanciera.Desconocido -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.motivo.ifBlank { "Estado sin confirmar; revisa el Kardex." })
                    }
                    is ResultadoOperacionFinanciera.Cancelada -> {
                        fallidos++
                        marcarErrorLinea(linea.producto.id, res.motivo.ifBlank { "Operación cancelada." })
                    }
                }
            }

            _uiState.update { est ->
                est.copy(
                    aplicando = false,
                    avisoExito = if (fallidos == 0) {
                        "Conteo aplicado: $exitosos ${if (exitosos == 1) "ajuste guardado" else "ajustes guardados"} en inventario y Kardex."
                    } else null,
                    errorGeneral = if (fallidos > 0) {
                        "Se aplicaron $exitosos ajustes y $fallidos tuvieron observación. Revisa los marcados en rojo."
                    } else null
                )
            }
        }
    }

    /**
     * Descuenta un faltante repartido en orden FEFO entre los lotes disponibles
     * del producto cuando un solo lote no alcanza para cubrir toda la diferencia.
     */
    private suspend fun aplicarSalidaFaltanteFefo(
        linea: LineaConteoFisico,
        faltanteTotal: Double,
        farmaciaId: String,
        sucursalId: String,
        email: String,
        nombre: String,
        rol: String,
        motivo: String
    ): ResultadoOperacionFinanciera {
        val lotesConStock = OrdenLotesFefo.ordenar(linea.producto.lotes)
            .filter { it.cantidad > 0.0001 }
            // El lote que la persona señaló se descuenta primero; el resto del
            // faltante continúa por FEFO para respetar su lectura del estante.
            .sortedByDescending { it.numero.equals(linea.loteObjetivo, ignoreCase = true) }
        if (lotesConStock.isEmpty()) {
            return aplicarSalida.ejecutar(
                ComandoOperacionCompras.SalidaAjuste(
                    operacionId = linea.operacionId,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    usuarioEmail = email,
                    usuarioNombre = nombre,
                    productId = linea.producto.id,
                    productoNombre = linea.producto.name,
                    loteNumero = linea.loteObjetivo,
                    cantidad = faltanteTotal,
                    tipo = "ERROR_INVENTARIO",
                    motivo = motivo,
                    usuarioRol = rol
                )
            )
        }

        var restante = faltanteTotal
        var ultimoResultado: ResultadoOperacionFinanciera = ResultadoOperacionFinanciera.Aplicada()

        lotesConStock.forEachIndexed { idx, lote ->
            if (restante <= 0.0001) return@forEachIndexed
            val aDescontar = minOf(restante, lote.cantidad)
            val opIdLote = if (idx == 0) linea.operacionId else "${linea.operacionId}_L$idx"
            val res = aplicarSalida.ejecutar(
                ComandoOperacionCompras.SalidaAjuste(
                    operacionId = opIdLote,
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    usuarioEmail = email,
                    usuarioNombre = nombre,
                    productId = linea.producto.id,
                    productoNombre = linea.producto.name,
                    loteNumero = lote.numero,
                    cantidad = aDescontar,
                    tipo = "ERROR_INVENTARIO",
                    motivo = motivo,
                    usuarioRol = rol
                )
            )
            if (!res.esExitosaOYaAplicada) return res
            ultimoResultado = res
            restante -= aDescontar
        }
        return ultimoResultado
    }

    private fun marcarErrorLinea(productoId: String, mensaje: String) {
        _uiState.update { est ->
            est.copy(
                lineas = est.lineas.map {
                    if (it.producto.id == productoId) it.copy(errorLinea = mensaje) else it
                }
            )
        }
    }

    private fun crearLinea(producto: PharmProduct, contadoInicial: Double? = null): LineaConteoFisico {
        val stockSis = if (producto.stockFisico > 0.0001) producto.stockFisico else producto.stock.toDouble()
        val lotesOrdenados = OrdenLotesFefo.ordenar(producto.lotes).filter { it.cantidad > 0.0001 }
        val unicoLote = lotesOrdenados.singleOrNull()
        return LineaConteoFisico(
            producto = producto,
            stockSistema = stockSis,
            lotesDisponibles = lotesOrdenados,
            loteObjetivo = unicoLote?.numero?.ifBlank { "CONTEO_FISICO" } ?: "CONTEO_FISICO",
            vencimientoObjetivo = unicoLote?.vencimiento ?: "",
            loteConfirmado = lotesOrdenados.size <= 1,
            teniaVencimientoPrevio = !unicoLote?.vencimiento.isNullOrBlank(),
            costoReferencia = unicoLote?.let { CostoRealLote.costoUnitario(it) } ?: producto.purchasePrice,
            contado = contadoInicial ?: stockSis
        )
    }
}
