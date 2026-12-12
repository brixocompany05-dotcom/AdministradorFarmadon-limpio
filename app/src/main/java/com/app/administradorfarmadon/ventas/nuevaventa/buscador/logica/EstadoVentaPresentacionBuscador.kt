package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.validarDisponibilidadVenta
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * Razón por la que una presentación del buscador no puede sumarse a la venta.
 *
 * La etiqueta visible se deriva del nombre del valor (guion bajo por espacio),
 * de modo que no existen dos verdades paralelas para el mismo bloqueo.
 */
enum class RazonBloqueoResultado {
    DESACTIVADO,
    SIN_PRECIO,
    SIN_STOCK,
    SIN_COSTO,
    VENCIDO,
    INSUFICIENTE
}

/** Nivel del indicador de stock de una fila del buscador (verde · ámbar · rojo). */
enum class NivelStockResultado {
    DISPONIBLE,
    NO_VENDIBLE,
    SIN_STOCK
}

/**
 * Estado de venta de una presentación del buscador (derivación pura, UDF).
 *
 * Única fuente de las reglas de habilitación, bloqueo y stock para las dos vistas
 * de resultado: la fila directa [com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.FilaProductoBusqueda]
 * y la fila hija de un grupo [com.app.administradorfarmadon.ventas.nuevaventa.buscador.ui.GrupoProductoBusqueda].
 * Así ninguna de las dos puede divergir en cuándo se puede vender ni por qué está bloqueada.
 *
 * @param razonBloqueo Null cuando la presentación está habilitada para vender.
 * @param mensajeBloqueo Mensaje exacto que la fila muestra al toque bloqueado; null si está habilitada.
 */
data class EstadoVentaPresentacionBuscador(
    val esMedicamento: Boolean,
    val habilitadoParaAgregar: Boolean,
    val puedeSumar: Boolean,
    val stockMaximo: Int,
    val cantEnCarrito: Int,
    val stockTexto: String,
    val nivelStock: NivelStockResultado,
    val razonBloqueo: RazonBloqueoResultado?,
    val mensajeBloqueo: String?,
    val metaLinea: String,
    val prontoAVencerTexto: String? = null,
    val diasParaVencer: Int? = null
)

/**
 * Indica si un producto se muestra con identidad de medicamento en el buscador
 * (avatar azul y acento), regla que aplica igual a fila directa y a grupo padre.
 */
fun esMedicamentoDeProducto(producto: MoldeProductos): Boolean {
    return producto.principioActivo.isNotBlank() ||
        producto.requiereReceta ||
        producto.productoBase.tipoProducto.equals("MEDICAMENTO", ignoreCase = true)
}

/**
 * Presentaciones que existen para la caja de un producto: excluye las de solo
 * conteo y, si el molde no trae presentaciones declaradas, sintetiza la
 * presentación principal con el empaque base.
 */
fun presentacionesParaCajaDeProducto(producto: MoldeProductos): List<PresentacionProducto> {
    return if (producto.presentaciones.isNotEmpty()) {
        producto.presentaciones.filter { !it.esSoloConteo }
    } else {
        listOf(
            PresentacionProducto(
                presentacionId = "PRES_PRINCIPAL",
                nombre = producto.empaque.ifBlank { "Unidad" },
                empaque = producto.empaque.ifBlank { "Unidad" },
                cantidad = 1.0,
                unidadMedida = producto.unidadBase.ifBlank { "unidad" },
                precioventa = producto.precioVenta,
                codigoBarras = producto.codigo
            )
        )
    }
}

/**
 * Deriva el estado completo de venta de una presentación para el buscador del POS.
 *
 * Mismas reglas y mismos textos que aplicaba la fila directa; ahora viven aquí
 * para que el grupo de presentaciones herede el comportamiento idéntico.
 *
 * @param carrito Carrito actual: solo se usa para contar unidades de esta presentación.
 */
fun calcularEstadoVentaPresentacionBuscador(
    producto: MoldeProductos,
    presentacion: PresentacionProducto,
    carrito: List<ItemVenta>,
    simboloMoneda: String
): EstadoVentaPresentacionBuscador {
    val stockMaximo = producto.calcularStockMaximoPresentacion(presentacion.presentacionId)
    val esMedicamento = esMedicamentoDeProducto(producto)
    val stockFisicoTotal = producto.stockFisicoTotalUnidades
    val estaActivo = producto.activo
    val tienePrecioValido = presentacion.precioventa > 0.0
    val validacion = producto.validarDisponibilidadVenta(presentacion)
    val tieneStockSuficiente = validacion.first && stockMaximo > 0
    val motivoFallo = validacion.second
    val habilitadoParaAgregar = estaActivo && tienePrecioValido && tieneStockSuficiente
    val cantEnCarrito = carrito.firstOrNull {
        it.productoId == producto.indice && it.presentacionId == presentacion.presentacionId
    }?.cantidad ?: 0
    val puedeSumar = habilitadoParaAgregar && (cantEnCarrito < stockMaximo)

    var razonBloqueo: RazonBloqueoResultado? = null
    var mensajeBloqueo: String? = null
    when {
        !estaActivo -> {
            razonBloqueo = RazonBloqueoResultado.DESACTIVADO
            mensajeBloqueo = "El producto '${producto.nombre}' fue desactivado en inventario y no se puede vender."
        }
        !tienePrecioValido -> {
            razonBloqueo = RazonBloqueoResultado.SIN_PRECIO
            mensajeBloqueo = "La presentación '${presentacion.nombre}' tiene precio $simboloMoneda 0.00. Configura su precio antes de vender."
        }
        !tieneStockSuficiente -> when {
            stockMaximo <= 0 && stockFisicoTotal <= 0 -> {
                razonBloqueo = RazonBloqueoResultado.SIN_STOCK
                mensajeBloqueo = "El producto '${producto.nombre}' no cuenta con existencias en farmacia."
            }
            motivoFallo?.contains("costo", ignoreCase = true) == true -> {
                razonBloqueo = RazonBloqueoResultado.SIN_COSTO
                mensajeBloqueo = motivoFallo
            }
            motivoFallo?.contains("vencido", ignoreCase = true) == true -> {
                razonBloqueo = RazonBloqueoResultado.VENCIDO
                mensajeBloqueo = motivoFallo
            }
            else -> {
                razonBloqueo = RazonBloqueoResultado.INSUFICIENTE
                mensajeBloqueo = motivoFallo ?: "Stock insuficiente para esta presentación."
            }
        }
        else -> {}
    }

    val (stockTexto, nivelStock) = when {
        stockMaximo > 0 -> {
            val unidadStock = FormatoCantidadInventario
                .pluralizarUnidad(presentacion.empaque.ifBlank { "unidad" })
                .lowercase()
            val etiqueta = if (stockMaximo == Int.MAX_VALUE) {
                "Disponible"
            } else if (cantEnCarrito >= stockMaximo) {
                "$stockMaximo $unidadStock (en canasta)"
            } else {
                "$stockMaximo $unidadStock en farmacia"
            }
            etiqueta to NivelStockResultado.DISPONIBLE
        }
        stockFisicoTotal > 0 -> "${stockFisicoTotal.toInt()} no vendibles" to NivelStockResultado.NO_VENDIBLE
        else -> "Sin stock" to NivelStockResultado.SIN_STOCK
    }

    val metaLinea = listOf(
        presentacion.nombre.trim(),
        producto.laboratorio.trim(),
        producto.categoriaNombre.trim()
    ).filter { it.isNotBlank() }.joinToString(" · ")

    val infoVencimiento = if (habilitadoParaAgregar) {
        ProximoVencimientoPos.resolver(producto)
    } else {
        null
    }

    return EstadoVentaPresentacionBuscador(
        esMedicamento = esMedicamento,
        habilitadoParaAgregar = habilitadoParaAgregar,
        puedeSumar = puedeSumar,
        stockMaximo = stockMaximo,
        cantEnCarrito = cantEnCarrito,
        stockTexto = stockTexto,
        nivelStock = nivelStock,
        razonBloqueo = razonBloqueo,
        mensajeBloqueo = mensajeBloqueo,
        metaLinea = metaLinea,
        prontoAVencerTexto = infoVencimiento?.etiquetaCorta(),
        diasParaVencer = infoVencimiento?.diasRestantes
    )
}
