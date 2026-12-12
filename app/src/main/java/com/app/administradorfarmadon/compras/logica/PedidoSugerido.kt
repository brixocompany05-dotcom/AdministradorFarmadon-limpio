package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import kotlin.math.ceil
import kotlin.math.roundToInt

/**
 * Días que cubre una revisión automática cuando el ciclo real aún no se midió.
 *
 * Es el mismo intervalo del barrido: un pedido preparado hoy debe cubrir la
 * demanda hasta la siguiente revisión.
 */
const val DIAS_REVISION_POR_DEFECTO = 7

/**
 * Producto que el sistema propone agregar al borrador de reposición.
 *
 * @param producto Ficha del catálogo.
 * @param cantidad Unidades sugeridas para cubrir la demanda de la entrega y
 *   la revisión, descontando lo que ya viene en camino.
 */
data class SugerenciaReposicion(
    val producto: PharmProduct,
    val cantidad: Int,
    /** true cuando la unidad es un piso de seguridad, no demanda medida. */
    val pisoDeSeguridad: Boolean = false
)

/**
 * Calcula los días de cobertura estimada de un producto según su demanda
 * diaria medida y su stock físico disponible.
 *
 * @param producto Ficha del catálogo.
 * @return Días enteros de cobertura, o null si aún no hay demanda medida.
 */
fun diasCoberturaEstimada(producto: PharmProduct): Int? {
    if (producto.reposicionActualizadaMs <= 0L || producto.demandaDiariaFisica <= 0.0001) return null
    val stockDisponible = if (producto.stockFisico > 0.0) producto.stockFisico else producto.stock.toDouble()
    return (stockDisponible.coerceAtLeast(0.0) / producto.demandaDiariaFisica).roundToInt()
}

/**
 * Calcula la sugerencia de reposición para un único producto (SSOT R25/F1).
 *
 * Se dispara **antes** de que se agote: cuando el stock disponible más lo que
 * ya viene en camino cae al punto de aviso (el mayor entre el mínimo manual y
 * la demanda esperada durante los días de cobertura de aviso).
 *
 * @param producto Ficha del catálogo.
 * @param yaEnCamino Unidades pendientes en órdenes abiertas para este producto.
 * @param carritoProducto Unidades ya agregadas al borrador actual.
 * @return Sugerencia lista para pedir, o null si aún tiene cobertura suficiente.
 */
fun calcularSugerenciaProducto(
    producto: PharmProduct,
    yaEnCamino: Int,
    carritoProducto: Int = 0
): SugerenciaReposicion? {
    if (!producto.activo) return null
    if (carritoProducto > 0) return null

    val stock = producto.stock
    val minimo = producto.minStock
    val medida = producto.reposicionActualizadaMs > 0L
    val demandaDiaria = producto.demandaDiariaFisica.coerceAtLeast(0.0)
    val diasAviso = producto.tiempoReposicionDias.takeIf { it > 0 } ?: DIAS_REVISION_POR_DEFECTO
    val puntoDeAvisoDemanda = if (medida && demandaDiaria > 0.0) {
        ceil(demandaDiaria * diasAviso).toInt()
    } else {
        0
    }
    val umbralAviso = maxOf(minimo, puntoDeAvisoDemanda)

    val requiereReponer = stock <= 0 || (umbralAviso > 0 && stock <= umbralAviso)
    if (!requiereReponer) return null
    if (yaEnCamino > 0 && stock + yaEnCamino >= umbralAviso) return null

    val diasRevision = producto.cicloCompraDias.takeIf { it > 0 } ?: DIAS_REVISION_POR_DEFECTO
    val colchonRevision = if (medida && demandaDiaria > 0.0) {
        ceil(demandaDiaria * diasRevision).toInt().coerceAtLeast(0)
    } else {
        0
    }

    val objetivo = maxOf(umbralAviso, minimo + colchonRevision).coerceAtLeast(1)
    val faltante = objetivo - stock - yaEnCamino
    val cantidad = if (faltante > 0) faltante else 1
    val pisoDeSeguridad = minimo <= 0 && (demandaDiaria <= 0.0 || !medida)

    return SugerenciaReposicion(
        producto = producto,
        cantidad = cantidad,
        pisoDeSeguridad = pisoDeSeguridad
    )
}

/**
 * Prepara la lista de faltantes reales para un borrador de pedido.
 *
 * Delega en [calcularSugerenciaProducto] para mantener una única regla de
 * cuándo y cuánto pedir tanto en el pedido general como en la fila individual.
 *
 * @param productos Catálogo completo de la farmacia.
 * @param enCamino Unidades pendientes por producto en órdenes abiertas.
 * @param carrito Cantidades ya agregadas al borrador, por producto.
 * @return Sugerencias ordenadas como el catálogo.
 */
fun calcularSugerenciasReposicion(
    productos: List<PharmProduct>,
    enCamino: Map<String, ProductoEnCamino>,
    carrito: Map<String, Int>
): List<SugerenciaReposicion> = productos.mapNotNull { producto ->
    calcularSugerenciaProducto(
        producto = producto,
        yaEnCamino = enCaminoDeProducto(enCamino, producto),
        carritoProducto = carrito[producto.id] ?: 0
    )
}

/**
 * Une los carritos de todos los proveedores por producto.
 *
 * Un producto puede aparecer en más de un grupo si la persona lo movió; para
 * no duplicar la sugerencia se suman las cantidades ya escritas.
 *
 * @param pedidosPorProveedor Carrito vivo agrupado por proveedor.
 * @return Cantidad ya pedida por producto.
 */
fun carritoPlano(pedidosPorProveedor: Map<String, Map<String, Int>>): Map<String, Int> {
    val acumulado = mutableMapOf<String, Int>()
    pedidosPorProveedor.values.forEach { carrito ->
        carrito.forEach { (productoId, cantidad) ->
            if (cantidad > 0) {
                acumulado[productoId] = (acumulado[productoId] ?: 0) + cantidad
            }
        }
    }
    return acumulado
}
