package com.app.administradorfarmadon.inventario.barridovencidos.logica

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.analitica_reportes.datos.CeldaExcel
import com.app.administradorfarmadon.analitica_reportes.datos.GeneradorExcelXlsx
import com.app.administradorfarmadon.analitica_reportes.datos.HojaExcel
import com.app.administradorfarmadon.autenticacion.login.datos.SessionManager
import com.app.administradorfarmadon.compras.casos.AplicarDevolucionProveedor
import com.app.administradorfarmadon.compras.casos.AplicarSalidaAjuste
import com.app.administradorfarmadon.compras.datos.ComandoOperacionCompras
import com.app.administradorfarmadon.compras.logica.ResultadoOperacionFinanciera
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.DestinoBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.EstadoLineaBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.GrupoBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.LineaBarridoVencido
import com.app.administradorfarmadon.inventario.compartido.datos.FacturaCompraRepository
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.datos.LotesBloqueoRepository
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.kardexglobal.logica.ExportadorInventarioCsv
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BarridoVencidosUiState(
    val lineas: List<LineaBarridoVencido> = emptyList(),
    val grupos: List<GrupoBarrido> = emptyList(),
    val seleccionados: Set<String> = emptySet(),
    val grupoFiltro: String? = null,
    val destino: DestinoBarrido = DestinoBarrido.DEVOLVER_PROVEEDOR,
    val guia: String = "",
    val acta: String = "",
    // Sin pre-selección: nota de crédito, reposición, reembolso o asumir la
    // pérdida son decisiones distintas y la persona debe elegir una sabiendo
    // cuál está eligiendo; ninguna nace marcada por defecto.
    val compensacion: CompensacionProveedor? = null,
    val motivoCuarentena: String = "Control de calidad",
    val aplicando: Boolean = false,
    val progreso: Pair<Int, Int>? = null,
    val mostrarResultado: Boolean = false,
    val errorGeneral: String? = null
) {
    val lineasVisibles: List<LineaBarridoVencido>
        get() = if (grupoFiltro == null) lineas
        else lineas.filter { it.proveedorEtiqueta == grupoFiltro }

    val seleccionadas: List<LineaBarridoVencido>
        get() = lineas.filter {
            it.idUnica in seleccionados && it.estado != EstadoLineaBarrido.APLICADA
        }

    val valorSeleccionado: Double get() = seleccionadas.sumOf { it.valorTotal }
    val unidadesSeleccionadas: Double get() = seleccionadas.sumOf { it.cantidadTotal }
}

/**
 * Orquesta el barrido de vencidos **sin motor nuevo**: junta los lotes
 * vencidos de la sede y, al confirmar, ejecuta cada línea por la puerta
 * canónica que ya manda hoy (salida por ajuste, devolución al proveedor o
 * cambio de bloqueo), con ticket estable por línea y destino — el mismo
 * patrón de aplicación línea por línea del conteo físico.
 */
class BarridoVencidosViewModel(
    private val aplicarSalida: AplicarSalidaAjuste = AplicarSalidaAjuste(),
    private val aplicarDevolucion: AplicarDevolucionProveedor = AplicarDevolucionProveedor(),
    private val bloqueoRepo: LotesBloqueoRepository = LotesBloqueoRepository(),
    private val facturasRepo: FacturaCompraRepository = FacturaCompraRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "BarridoVencidosVM"
    }

    private val _uiState = MutableStateFlow(BarridoVencidosUiState())
    val uiState: StateFlow<BarridoVencidosUiState> = _uiState.asStateFlow()

    private var iniciado = false
    private var ultimoFarmaciaId: String = ""
    private var ultimoSucursalId: String = ""

    fun iniciar(productos: List<PharmProduct>) {
        if (iniciado) return
        iniciado = true
        val lineas = BarridoVencidosCalculadora.construirLineas(productos)
        _uiState.update {
            it.copy(
                lineas = lineas,
                grupos = BarridoVencidosCalculadora.grupos(lineas)
            )
        }
    }

    fun alternarLinea(idUnica: String) {
        _uiState.update { estado ->
            val linea = estado.lineas.firstOrNull { it.idUnica == idUnica }
            if (linea == null || linea.estado == EstadoLineaBarrido.APLICADA) return@update estado
            val nuevos = estado.seleccionados.toMutableSet()
            if (idUnica in nuevos) nuevos.remove(idUnica) else nuevos.add(idUnica)
            estado.copy(seleccionados = nuevos, errorGeneral = null)
        }
    }

    fun fijarGrupoFiltro(grupo: String?) {
        _uiState.update { it.copy(grupoFiltro = grupo) }
    }

    fun seleccionarVisibles() {
        _uiState.update { estado ->
            val ids = estado.lineasVisibles
                .filter { it.estado != EstadoLineaBarrido.APLICADA }
                .map { it.idUnica }
            estado.copy(seleccionados = estado.seleccionados + ids, errorGeneral = null)
        }
    }

    fun fijarDestino(destino: DestinoBarrido) {
        if (_uiState.value.aplicando) return
        _uiState.update { it.copy(destino = destino, errorGeneral = null) }
    }

    fun fijarGuia(texto: String) {
        if (_uiState.value.aplicando) return
        _uiState.update { it.copy(guia = texto.take(40)) }
    }

    fun fijarActa(texto: String) {
        if (_uiState.value.aplicando) return
        _uiState.update { it.copy(acta = texto.take(40)) }
    }

    fun fijarCompensacion(compensacion: CompensacionProveedor) {
        if (_uiState.value.aplicando) return
        _uiState.update { it.copy(compensacion = compensacion) }
    }

    fun fijarMotivoCuarentena(motivo: String) {
        if (_uiState.value.aplicando) return
        _uiState.update { it.copy(motivoCuarentena = motivo) }
    }

    fun cerrarResultado() {
        _uiState.update { it.copy(mostrarResultado = false) }
    }

    /**
     * Razón por la que hoy no se puede confirmar lo seleccionado para el
     * destino elegido; `null` = listo. Misma elegibilidad en UI y en motor.
     */
    fun motivoNoConfirmable(estado: BarridoVencidosUiState = _uiState.value): String? {
        val seleccionadas = estado.seleccionadas
        if (seleccionadas.isEmpty()) return "Selecciona al menos un lote."
        if (estado.aplicando) return null
        return when (estado.destino) {
            DestinoBarrido.UNO_POR_UNO -> null
            DestinoBarrido.DAR_DE_BAJA -> {
                if (estado.acta.isBlank()) {
                    "Escribe la referencia del acta de baja."
                } else {
                    seleccionadas.firstNotNullOfOrNull {
                        BarridoVencidosCalculadora.motivoNoElegible(it, estado.destino)
                    }
                }
            }

            DestinoBarrido.DEVOLVER_PROVEEDOR -> {
                val proveedores = seleccionadas.map { it.proveedorEtiqueta }.distinct()
                val compensacion = estado.compensacion
                when {
                    estado.guia.isBlank() -> "Escribe la guía de remisión."
                    compensacion == null -> "Elige cómo compensa el proveedor."
                    proveedores.size > 1 ->
                        "La devolución es por un solo proveedor: deja un solo grupo seleccionado."
                    else -> seleccionadas.firstNotNullOfOrNull {
                        BarridoVencidosCalculadora.motivoNoElegible(it, estado.destino)
                    } ?: BarridoVencidosCalculadora.motivoCompensacionNoDisponiblePara(
                        seleccionadas,
                        compensacion
                    )
                }
            }

            DestinoBarrido.CUARENTENA -> seleccionadas.firstNotNullOfOrNull {
                BarridoVencidosCalculadora.motivoNoElegible(it, estado.destino)
            }
        }
    }

    fun aplicar(farmaciaId: String, sucursalId: String) {
        val estadoActual = _uiState.value
        if (estadoActual.aplicando) return
        ultimoFarmaciaId = farmaciaId
        ultimoSucursalId = sucursalId
        val destino = estadoActual.destino
        if (destino == DestinoBarrido.UNO_POR_UNO) return
        val motivoBloqueo = motivoNoConfirmable(estadoActual)
        if (motivoBloqueo != null) {
            _uiState.update { it.copy(errorGeneral = motivoBloqueo) }
            return
        }
        val porAplicar = estadoActual.seleccionadas
        if (porAplicar.isEmpty()) return

        _uiState.update {
            it.copy(
                aplicando = true,
                mostrarResultado = false,
                errorGeneral = null,
                progreso = 0 to porAplicar.size
            )
        }

        viewModelScope.launch {
            for ((indice, linea) in porAplicar.withIndex()) {
                _uiState.update { it.copy(progreso = (indice + 1) to porAplicar.size) }
                val ok = ejecutarLinea(
                    farmaciaId = farmaciaId,
                    sucursalId = sucursalId,
                    linea = linea,
                    destino = destino,
                    estado = _uiState.value
                )
                _uiState.update { estado ->
                    estado.copy(
                        lineas = estado.lineas.map { actual ->
                            if (actual.idUnica == linea.idUnica) {
                                if (ok == null) {
                                    actual.copy(
                                        estado = EstadoLineaBarrido.APLICADA,
                                        destinoAplicado = destino,
                                        errorLinea = null,
                                        seleccionada = false
                                    )
                                } else {
                                    actual.copy(
                                        estado = EstadoLineaBarrido.ERROR,
                                        errorLinea = ok
                                    )
                                }
                            } else {
                                actual
                            }
                        },
                        seleccionados = if (ok == null) {
                            estado.seleccionados - linea.idUnica
                        } else {
                            estado.seleccionados
                        }
                    )
                }
            }
            _uiState.update {
                it.copy(aplicando = false, progreso = null, mostrarResultado = true)
            }
        }
    }

    fun reintentarPendientes() {
        if (ultimoFarmaciaId.isBlank() || ultimoSucursalId.isBlank()) return
        val pendientes = _uiState.value.lineas.filter {
            it.estado != EstadoLineaBarrido.APLICADA && it.idUnica in _uiState.value.seleccionados
        }
        if (pendientes.isEmpty()) return
        aplicar(ultimoFarmaciaId, ultimoSucursalId)
    }

    /** Ejecuta una línea por su puerta canónica. `null` = aplicada; texto = causa visible. */
    private suspend fun ejecutarLinea(
        farmaciaId: String,
        sucursalId: String,
        linea: LineaBarridoVencido,
        destino: DestinoBarrido,
        estado: BarridoVencidosUiState
    ): String? {
        val email = try {
            SessionManager.email
        } catch (_: Exception) {
            ""
        }
        val nombre = SessionManager.nombreUsuario.ifBlank { email }
        return try {
            when (destino) {
                DestinoBarrido.DAR_DE_BAJA -> {
                    val res = aplicarSalida.ejecutar(
                        ComandoOperacionCompras.SalidaAjuste(
                            operacionId = linea.operacionBaja,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            usuarioEmail = email,
                            usuarioNombre = nombre,
                            productId = linea.productoId,
                            productoNombre = linea.productoNombre,
                            loteNumero = linea.loteNumero,
                            cantidad = linea.cantidadTotal,
                            tipo = "MERMA",
                            motivo = "Vencido: ${estado.acta.trim()}",
                            usuarioRol = SessionManager.rol
                        )
                    )
                    mensajeDe(res)
                }

                DestinoBarrido.CUARENTENA -> {
                    val res = bloqueoRepo.cambiarBloqueoLote(
                        clienteId = farmaciaId,
                        productId = linea.productoId,
                        lote = linea.lote,
                        ponerEnCuarentena = true,
                        cantidadAfectada = linea.cantidadDisponible,
                        motivo = estado.motivoCuarentena.trim(),
                        usuarioEmail = email,
                        operacionId = linea.operacionCuarentena
                    )
                    res.exceptionOrNull()?.let { e ->
                        TraductorErroresHumanos.traducir(e, "dejar el lote en cuarentena").causa
                    }
                }

                DestinoBarrido.DEVOLVER_PROVEEDOR -> {
                    val compensacionElegida = estado.compensacion
                        ?: return "Elige cómo compensa el proveedor."
                    val facturaReal = try {
                        if (linea.nroFactura.isBlank()) {
                            null
                        } else {
                            facturasRepo.buscarPorNumeroExacto(linea.nroFactura.trim())
                                .getOrNull()?.firstOrNull()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        null
                    }
                    val res = aplicarDevolucion.ejecutar(
                        ComandoOperacionCompras.RegistrarDevolucionProveedor(
                            operacionId = linea.operacionDevolucion,
                            farmaciaId = farmaciaId,
                            sucursalId = sucursalId,
                            usuarioEmail = email,
                            usuarioNombre = nombre,
                            productId = linea.productoId,
                            loteNumero = linea.loteNumero,
                            cantidadDevuelta = linea.cantidadTotal,
                            guiaRetiro = estado.guia.trim(),
                            motivo = "Producto vencido",
                            modalidadCompensacion = compensacionElegida.clave,
                            condicionPagoFactura = facturaReal?.condicionPago
                                ?: linea.condicionPago,
                            vencimientoPagoFactura = facturaReal?.fechaVencimientoPago
                                ?: linea.fechaVencimientoPago,
                            usuarioRol = SessionManager.rol
                        )
                    )
                    mensajeDe(res)
                }

                DestinoBarrido.UNO_POR_UNO -> "Destino no ejecutable en masa."
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Falló una línea del barrido: ${e.message}", e)
            TraductorErroresHumanos.traducir(e, "aplicar el barrido de vencidos").causa
        }
    }

    private fun mensajeDe(res: ResultadoOperacionFinanciera): String? = when (res) {
        is ResultadoOperacionFinanciera.Aplicada,
        is ResultadoOperacionFinanciera.YaAplicada -> null

        is ResultadoOperacionFinanciera.ErrorReintentable -> res.causa
        is ResultadoOperacionFinanciera.ErrorPermanente -> res.causa
        is ResultadoOperacionFinanciera.Conflicto -> res.motivo
        is ResultadoOperacionFinanciera.Pendiente -> res.mensaje.ifBlank { "Pendiente de confirmación." }
        is ResultadoOperacionFinanciera.Desconocido -> res.motivo.ifBlank { "Estado sin confirmar; revisa el Kardex." }
        is ResultadoOperacionFinanciera.Cancelada -> res.motivo.ifBlank { "Operación cancelada." }
    }

    /** Exporta el estado actual del barrido (aplicadas, errores y pendientes) a Excel. */
    fun exportar(context: Context, sedeNombre: String) {
        val estadoActual = _uiState.value
        if (estadoActual.lineas.isEmpty()) return
        viewModelScope.launch {
            try {
                val archivo = withContext(Dispatchers.IO) {
                    val fmtFecha = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                    val sello = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                    val destinoDeLinea: (LineaBarridoVencido) -> String = { linea ->
                        when (linea.estado) {
                            EstadoLineaBarrido.APLICADA -> when (linea.destinoAplicado) {
                                DestinoBarrido.DEVOLVER_PROVEEDOR -> {
                                    val etiquetaCompensacion = estadoActual.compensacion?.let {
                                        BarridoVencidosCalculadora.etiquetaCompensacion(it)
                                    }
                                    if (etiquetaCompensacion == null) {
                                        "Devuelto al proveedor"
                                    } else {
                                        "Devuelto al proveedor · $etiquetaCompensacion"
                                    }
                                }
                                DestinoBarrido.DAR_DE_BAJA -> "Baja por vencido"
                                DestinoBarrido.CUARENTENA -> "En cuarentena"
                                else -> "Aplicado"
                            }

                            EstadoLineaBarrido.ERROR -> "Revisar: ${linea.errorLinea.orEmpty()}"
                            EstadoLineaBarrido.PENDIENTE -> "Pendiente"
                        }
                    }
                    val hoja = HojaExcel(
                        nombre = "Barrido vencidos",
                        titulo = "Barrido de vencidos",
                        subtitulo = "Sede: $sedeNombre · ${fmtFecha.format(Date())}",
                        encabezados = listOf(
                            "Producto", "Lote", "Venció", "Cantidad", "Costo unitario",
                            "Valor al costo", "Proveedor", "Destino / estado"
                        ),
                        filas = estadoActual.lineas.map { linea ->
                            listOf(
                                CeldaExcel.Texto(linea.productoNombre),
                                CeldaExcel.Texto(linea.loteNumero),
                                CeldaExcel.Texto(linea.vencimiento),
                                CeldaExcel.Texto(
                                    "${linea.cantidadTotal} ${linea.empaque}".trim()
                                ),
                                CeldaExcel.Moneda(linea.costoUnitario),
                                CeldaExcel.Moneda(linea.valorTotal),
                                CeldaExcel.Texto(linea.proveedorEtiqueta),
                                CeldaExcel.Texto(destinoDeLinea(linea))
                            )
                        }
                    )
                    val nombreArchivo = "Barrido_Vencidos_${sello}.xlsx"
                    val archivo = File(context.cacheDir, nombreArchivo)
                    GeneradorExcelXlsx.escribirLibro(archivo, listOf(hoja))
                    archivo
                }
                ExportadorInventarioCsv.compartirArchivo(
                    context,
                    archivo,
                    "Exportar barrido de vencidos"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "No se pudo exportar el barrido: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        errorGeneral = TraductorErroresHumanos
                            .traducir(e, "exportar el barrido de vencidos")
                            .causa
                    )
                }
            }
        }
    }
}
