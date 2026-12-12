package com.app.administradorfarmadon.inventario.etiquetasmasivas.logica

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionBluetoothGateway
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.ImpresionEtiquetas
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.ui.configuracion.ImpresionSistemaDialogo
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class FiltroEtiquetasMasivas(val etiqueta: String) {
    TODOS("Todos"),
    CON_STOCK("Con stock"),
    SELECCIONADOS("Seleccionados")
}

/**
 * Fila única de impresión: una por presentación del producto para garantizar
 * código de barras exclusivo y precio exacto (R3, CodigoEtiquetaRegla).
 */
data class ItemEtiquetaMasiva(
    val clave: String,
    val productId: String,
    val tituloImpresion: String,
    val presentacionNombre: String,
    val codigoFinal: String,
    val precioVenta: Double,
    val tieneStock: Boolean
)

data class EtiquetasMasivasUiState(
    val busqueda: String = "",
    val filtro: FiltroEtiquetasMasivas = FiltroEtiquetasMasivas.TODOS,
    val copiasPorClave: Map<String, Int> = emptyMap(),
    val incluirPrecio: Boolean = true,
    val imprimiendo: Boolean = false,
    val progresoImpresion: Pair<Int, Int>? = null,
    val error: String? = null,
    val mensajeExito: String? = null
) {
    val totalEtiquetas: Int get() = copiasPorClave.values.sum()
    val totalItemsSeleccionados: Int get() = copiasPorClave.count { it.value > 0 }
}

/**
 * ViewModel para selección e impresión masiva de etiquetas por presentación
 * en orden determinista y sin duplicar etiquetas ya impresas.
 */
class EtiquetasMasivasViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(EtiquetasMasivasUiState())
    val uiState: StateFlow<EtiquetasMasivasUiState> = _uiState.asStateFlow()

    fun construirCatalogo(productosSede: List<PharmProduct>): List<ItemEtiquetaMasiva> {
        return productosSede
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
            .flatMap { prod ->
                val tieneStock = prod.stockFisico > 0.0 || prod.stock > 0
                // Las presentaciones de solo conteo no se venden ni llevan etiqueta.
                val presentaciones = prod.presentaciones.filter { !it.esSoloConteo }
                if (presentaciones.size <= 1) {
                    val presNombre = presentaciones.firstOrNull()?.nombre?.takeIf { it.isNotBlank() }
                        ?: prod.empaque
                    listOf(
                        ItemEtiquetaMasiva(
                            clave = prod.id,
                            productId = prod.id,
                            tituloImpresion = prod.name,
                            presentacionNombre = presNombre,
                            codigoFinal = CodigoEtiquetaRegla.baseLimpia(prod.code),
                            precioVenta = presentaciones.firstOrNull()?.precio ?: prod.salePrice,
                            tieneStock = tieneStock
                        )
                    )
                } else {
                    val modelosPres = presentaciones.map {
                        PresentacionProducto(
                            presentacionId = it.id,
                            nombre = it.nombre,
                            cantidad = it.unidades.toDouble().coerceAtLeast(1.0),
                            precioventa = it.precio
                        )
                    }
                    presentaciones
                        .sortedByDescending { it.unidades }
                        .mapIndexed { idx, pres ->
                            val presModelo = modelosPres.first { it.presentacionId == pres.id && it.nombre == pres.nombre }
                            val codigoPres = CodigoEtiquetaRegla.codigoFinal(
                                baseCodigo = prod.code,
                                presentaciones = modelosPres,
                                presentacion = presModelo
                            )
                            val presLabel = pres.nombre.ifBlank { "Presentación ${idx + 1}" }
                            ItemEtiquetaMasiva(
                                clave = "${prod.id}::${pres.id.ifBlank { idx.toString() }}",
                                productId = prod.id,
                                tituloImpresion = "${prod.name} · $presLabel",
                                presentacionNombre = presLabel,
                                codigoFinal = codigoPres,
                                precioVenta = pres.precio,
                                tieneStock = tieneStock
                            )
                        }
                }
            }
    }

    fun onBusquedaChange(texto: String) {
        _uiState.update { it.copy(busqueda = texto, error = null) }
    }

    fun seleccionarFiltro(filtro: FiltroEtiquetasMasivas) {
        _uiState.update { it.copy(filtro = filtro, error = null) }
    }

    fun toggleIncluirPrecio(incluir: Boolean) {
        _uiState.update { it.copy(incluirPrecio = incluir) }
    }

    fun ajustarCopias(clave: String, nuevasCopias: Int) {
        val lim = nuevasCopias.coerceIn(0, 99)
        _uiState.update { actual ->
            val mapa = actual.copiasPorClave.toMutableMap()
            if (lim <= 0) mapa.remove(clave) else mapa[clave] = lim
            actual.copy(copiasPorClave = mapa, error = null, mensajeExito = null)
        }
    }

    fun seleccionarConStock(productosSede: List<PharmProduct>) {
        val catalogo = construirCatalogo(productosSede)
        val mapa = linkedMapOf<String, Int>()
        catalogo.forEach { item ->
            if (item.tieneStock && item.codigoFinal.isNotBlank()) {
                mapa[item.clave] = 1
            }
        }
        _uiState.update {
            it.copy(
                copiasPorClave = mapa,
                filtro = if (mapa.isNotEmpty()) FiltroEtiquetasMasivas.SELECCIONADOS else it.filtro,
                error = if (mapa.isEmpty()) "No hay productos con stock y código registrado." else null,
                mensajeExito = null
            )
        }
    }

    fun limpiarSeleccion() {
        _uiState.update { it.copy(copiasPorClave = emptyMap(), error = null, mensajeExito = null) }
    }

    fun imprimir(context: Context, productosSede: List<PharmProduct>) {
        val estado = _uiState.value
        val catalogo = construirCatalogo(productosSede)
        val seleccionados = catalogo.mapNotNull { item ->
            val copias = estado.copiasPorClave[item.clave] ?: 0
            if (copias > 0) item to copias else null
        }
        if (seleccionados.isEmpty()) {
            _uiState.update { it.copy(error = "Selecciona al menos un producto para imprimir etiquetas.") }
            return
        }
        val totalPedidas = seleccionados.sumOf { it.second }
        if (totalPedidas > 1000) {
            _uiState.update {
                it.copy(error = "Máximo 1,000 etiquetas por tanda ($totalPedidas seleccionadas) para proteger la memoria de la tablet.")
            }
            return
        }
        val sinCodigo = seleccionados.firstOrNull { it.first.codigoFinal.isBlank() }
        if (sinCodigo != null) {
            _uiState.update {
                it.copy(error = "'${sinCodigo.first.tituloImpresion}' no tiene código de barras registrado.")
            }
            return
        }

        // Lista ordenada por catálogo con trazabilidad de clave para descontar lo ya impreso
        val colaConClave = buildList {
            for ((item, copias) in seleccionados) {
                val precio = if (estado.incluirPrecio) item.precioVenta else 0.0
                val pedido = ImpresionEtiquetas.Pedido(
                    titulo = item.tituloImpresion,
                    codigo = item.codigoFinal,
                    precioVenta = precio
                )
                repeat(copias) {
                    add(item.clave to pedido)
                }
            }
        }
        val pedidos = colaConClave.map { it.second }

        viewModelScope.launch {
            _uiState.update { it.copy(imprimiendo = true, error = null, mensajeExito = null) }
            try {
                var enviadas = 0
                var usarSistema = false
                for (pedido in pedidos) {
                    when (val destino = ImpresionBluetoothGateway.imprimirEtiqueta(
                        context = context,
                        titulo = pedido.titulo,
                        codigo = pedido.codigo,
                        precioVenta = pedido.precioVenta,
                        lineaExtra = pedido.lineaExtra
                    )) {
                        is ImpresionBluetoothGateway.Destino.Bluetooth -> {
                            if (!destino.ok) {
                                // Descuenta exactamente las etiquetas ya aceptadas para no duplicarlas al reintentar
                                _uiState.update { actual ->
                                    val restantes = descontarImpresas(
                                        actual.copiasPorClave,
                                        colaConClave.take(enviadas).map { it.first }
                                    )
                                    actual.copy(
                                        imprimiendo = false,
                                        copiasPorClave = restantes,
                                        error = if (enviadas > 0) {
                                            "Se imprimieron $enviadas de ${pedidos.size} (ya descontadas). ${destino.mensaje}"
                                        } else {
                                            destino.mensaje
                                        }
                                    )
                                }
                                return@launch
                            }
                            enviadas++
                        }
                        is ImpresionBluetoothGateway.Destino.Sistema -> {
                            usarSistema = true
                            break
                        }
                    }
                }

                if (!usarSistema) {
                    _uiState.update {
                        it.copy(
                            imprimiendo = false,
                            copiasPorClave = emptyMap(),
                            mensajeExito = "Se enviaron ${pedidos.size} etiquetas en orden. Selección limpiada para evitar duplicados."
                        )
                    }
                    return@launch
                }

                val pdfRes = withContext(Dispatchers.IO) {
                    GeneradorPdfEtiquetasMasivas.generarPdf(
                        context = context,
                        pedidos = pedidos,
                        incluirPrecio = estado.incluirPrecio,
                        onProgreso = { gen, tot ->
                            _uiState.update { it.copy(progresoImpresion = gen to tot) }
                        }
                    )
                }
                pdfRes.fold(
                    onSuccess = { archivo ->
                        ImpresionSistemaDialogo.imprimirPdfDirecto(
                            context = context,
                            pdfFile = archivo,
                            nombreTrabajo = "Etiquetas_Viora",
                            onImpresionConfirmada = {
                                _uiState.update {
                                    it.copy(
                                        copiasPorClave = emptyMap(),
                                        mensajeExito = "Hoja con ${pedidos.size} etiquetas impresa. Selección limpiada para evitar duplicados."
                                    )
                                }
                            }
                        )
                        _uiState.update {
                            it.copy(
                                imprimiendo = false,
                                progresoImpresion = null,
                                mensajeExito = "Sin impresora térmica Bluetooth asignada: se abrió la hoja PDF (${pedidos.size} etiquetas de 50×30 mm)."
                            )
                        }
                    },
                    onFailure = { e ->
                        _uiState.update {
                            it.copy(
                                imprimiendo = false,
                                progresoImpresion = null,
                                error = TraductorErroresHumanos.traducir(e, "generar las etiquetas").causa
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        imprimiendo = false,
                        error = TraductorErroresHumanos.traducir(e, "imprimir etiquetas").causa
                    )
                }
            }
        }
    }

    private fun descontarImpresas(
        actual: Map<String, Int>,
        clavesImpresas: List<String>
    ): Map<String, Int> {
        if (clavesImpresas.isEmpty()) return actual
        val mutable = actual.toMutableMap()
        clavesImpresas.forEach { clave ->
            val prev = mutable[clave] ?: 0
            if (prev <= 1) mutable.remove(clave) else mutable[clave] = prev - 1
        }
        return mutable
    }

    fun limpiarMensajes() {
        _uiState.update { it.copy(error = null, mensajeExito = null) }
    }
}
