package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

import androidx.compose.runtime.Immutable
import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.compartido.logica.TraductorErroresHumanos
import com.app.administradorfarmadon.inventario.compartido.modelo.CostoCompraPresentacion
import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos

@Immutable
data class PresentacionResumen(
    val id: String = "",
    val nombre: String = "",
    val precio: Double = 0.0,
    // Unidades base que consume UNA unidad de esta presentación en caja.
    val unidades: Int = 1,
    // Unidad en la que habla [unidades] (la base del perfil: ml, g, Tab…).
    // Vacía = sin dato: quien compare debe asumir la unidad base del producto.
    val unidadMedida: String = "",
    // Envase que la contiene; vacío para el envase principal.
    val presentacionPadreId: String = "",
    // Verdadero si la presentación solo sirve para contar, no para vender.
    val esSoloConteo: Boolean = false
)

@Immutable
data class PharmProduct(
    val id: String,
    val name: String,
    val presentation: String,
    val inventoryVisualSummary: String = "",
    val stockHumanReadable: String = "",
    val stockBaseReadable: String = "",
    val minStockHumanReadable: String = "",
    val code: String,
    val category: String,
    val categories: List<String> = emptyList(),
    /** Fabricante del producto; distingue dos marcas con el mismo genérico y presentación. */
    val laboratorio: String = "",
    /** Principios activos; el primero es el principal. */
    val principiosActivos: List<com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto> = emptyList(),
    val empaque: String = "",
    val stock: Int,
    val stockBloqueado: Int = 0, // unidades en cuarentena/bloqueo (NO vendibles)
    val stockFisico: Double = 0.0, // Cantidad física real disponible en decimal (ej: 0.4 cajas = 4 tabletas)
    val stockPorRetirar: Double = 0.0, // unidades vencidas físicas por retirar del anaquel
    val stockFechaIlegible: Double = 0.0, // unidades con fecha mal escrita / por revisar
    val minStock: Int,
    /** Foto derivada de ventas y pedidos; 0 si todavía no se midió. */
    val demandaDiariaFisica: Double = 0.0,
    val tiempoReposicionDias: Int = 0,
    val cicloCompraDias: Int = 0,
    val reposicionActualizadaMs: Long = 0L,
    val expiryDate: String,
    val status: String, // "Disponible", "Stock bajo", "Por vencer"
    val purchasePrice: Double = 0.0,
    val salePrice: Double = 0.0, // Precio de venta vigente de la presentación mayor (espejo "precioVenta")
    val nearestLoteNumero: String = "", // Lote vendible más próximo a vencer (el vencimiento es DEL lote)
    val totalValue: Double = 0.0,
    val useCases: List<String> = emptyList(),
    val lotes: List<LoteProducto> = emptyList(), // Lotes físicos individuales con existencia activa
    // Campos para filtrado avanzado
    val clasificacionControl: String = "VENTA_LIBRE",
    val requiereRefrigeracion: Boolean = false,
    val controlReceta: Boolean = false,
    val ubicacion: String = "",
    val expiryTimestamp: Long = 0L,
    val createdAtTimestamp: Long = 0L,
    // Campos de Especificacion
    val concentration: String = "",
    val content: String = "",
    val contentUnit: String = "",
    val imageUrl: String? = null,
    val secondaryCodes: List<String> = emptyList(),
    val activo: Boolean = true,
    val estado: String = "ACTIVO",
    val permiteFraccionar: Boolean = false,
    val proveedor: String = "", // Proveedor comercial a quien se le compra
    val proveedorId: String = "",
    // Días antes del vencimiento en que el DUEÑO pidió avisar (ficha → Configuración).
    // El motor de alertas lo honra: nadie impone 30/90 desde el código.
    val diasAlertaVencimiento: Int = AlertaVencimiento.DIAS_AVISO_DEFECTO,
    // Unidades físicas consumidas por ventas en los últimos 30 días (persistido en
    // la ficha por la caja). Es la verdad de demanda de la fila y de "Por reponer".
    val consumo30Dias: Double = 0.0,
    // Resumen de presentaciones para verdad por presentación (precio y alcance).
    // Vacío = sin dato: jamás se afirma nada por presentación.
    val presentaciones: List<PresentacionResumen> = emptyList(),
    val presentacionConteoId: String = "",
    /**
     * Último costo real por proveedor + presentación, capturado de la factura
     * en recepción. Clave `proveedor|presentacionId`. Vacío = nunca se compró
     * esa presentación con ese proveedor; el pedido solo puede mostrar la
     * referencia estimada y la recepción exigirá el costo real.
     */
    val costosCompraPresentacion: Map<String, CostoCompraPresentacion> = emptyMap()
)

/**
 * Velocidad real de salida del producto (envases por día).
 *
 * Sale del consumo de ventas de los últimos 30 días que la caja deja guardado en
 * la ficha: cero lecturas extra y la misma verdad para la fila y la pestaña.
 */
val PharmProduct.velocidadSalidaDiaria: Double
    get() = RotacionStockHelper.velocidadDiaria(consumo30Dias)

/**
 * Días que aguanta el stock al ritmo de venta actual.
 *
 * null = no hay demanda medida: con cero ventas nadie puede prometer una fecha
 * de agotamiento (no se inventa autonomía).
 */
val PharmProduct.diasAutonomia: Int?
    get() = RotacionStockHelper.diasAutonomia(stockFisico, consumo30Dias)

/**
 * Envases que conviene comprar para volver a una semana de cobertura.
 *
 * null = no hay demanda medida o el stock ya alcanza.
 */
val PharmProduct.cantidadSugeridaCompra: Int?
    get() = RotacionStockHelper.cantidadSugerida(stockFisico, consumo30Dias)

fun PharmProduct.tieneMercaderiaPorRetirar(): Boolean {
    if (stockPorRetirar > 0.001) return true
    return lotes.any { lote ->
        val cant = lote.cantidad + lote.cantidadBloqueada
        cant > 0.001 && FechaVencimientoHelper.clasificarLote(lote.vencimiento, diasAlertaVencimiento) == EstadoVencimientoLote.VENCIDO
    }
}

fun PharmProduct.cantidadPorRetirar(): Double {
    if (stockPorRetirar > 0.001) return stockPorRetirar
    val cantLotes = lotes.sumOf { lote ->
        val cant = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
        val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, diasAlertaVencimiento)
        if (estado == EstadoVencimientoLote.VENCIDO) cant else 0.0
    }
    return cantLotes
}

enum class InventarioSortColumn {
    NONE, PRODUCTO, STOCK, VENCE, ESTADO
}

enum class InventarioSortDirection {
    ASC, DESC
}

/**
 * Órdenes que ofrece el panel de filtros, con su etiqueta en lenguaje de persona.
 *
 * @param label Texto visible en el desplegable, con tildes correctas.
 * @param column Columna por la que ordena (NONE = por fecha de creación).
 * @param direction Sentido del orden.
 */
enum class SortOption(val label: String, val column: InventarioSortColumn, val direction: InventarioSortDirection) {
    FECHA_CREACION("Recién agregados", InventarioSortColumn.NONE, InventarioSortDirection.DESC),
    FECHA_ANTIGUOS("Más antiguos", InventarioSortColumn.NONE, InventarioSortDirection.ASC),
    ALFABETICO_AZ("Nombre (A-Z)", InventarioSortColumn.PRODUCTO, InventarioSortDirection.ASC)
}

// InventarioBusquedaEstado vive en InventarioUiState.kt — fuente única.

// Nota: el estado anterior duplicado (InventarioUIStateLegacy) se eliminó.
// Nadie lo leía: la fuente única es InventarioUiState (R25).

/**
 * Tanda de etiquetas pendientes de reimprimir de TODA la sede.
 *
 * Es la verdad que alimenta el botón "Imprimir todas las etiquetas pendientes"
 * del panel de alertas: [fichas] son los productos que cambiaron de precio y
 * todavía no se reimprimieron, y el número que se ve sale de sus pedidos
 * vigentes (ImpresionEtiquetas), nunca de una copia aparte.
 *
 * @param cargando true mientras la consulta de la sede va en viaje.
 * @param fichas Fichas con etiquetas pendientes (vacío = no hay nada que hacer).
 * @param error Causa real si la lectura falló; null si todo está al día.
 * @param impresasSinMarcar Tanda que ya salió por la impresora pero cuyos avisos
 *        no se pudieron cerrar: se reintenta marcarlos, nunca se reimprime el papel.
 */
@Immutable
data class EtiquetasPendientesSede(
    val cargando: Boolean = false,
    val fichas: List<MoldeProductos> = emptyList(),
    val error: TraductorErroresHumanos.AvisoHumano? = null,
    val impresasSinMarcar: List<MoldeProductos>? = null
)
