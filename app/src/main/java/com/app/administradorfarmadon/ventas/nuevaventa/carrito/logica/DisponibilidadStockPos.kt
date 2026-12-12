package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.configuracion.pos.modelo.PosConfig
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.calcularStockMaximoPresentacion
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import com.app.administradorfarmadon.ventas.nuevaventa.logica.DisponibilidadItemCarrito
import com.app.administradorfarmadon.ventas.nuevaventa.logica.SugerenciaPresentacion
import java.util.Locale

/**
 * Resultado de la revalidación de productos en una venta pausada o recuperada contra la base de datos viva.
 * (Regla R3/R8: Verdad Vigente, cero venta de humo o productos agotados).
 */
data class RevalidacionPausada(
    val items: List<ItemVenta> = emptyList(),
    val eliminados: List<String> = emptyList(),
    val ajustados: List<String> = emptyList(),
    val preciosActualizados: List<String> = emptyList()
)

/**
 * Módulo especializado en cálculos de inventario, stock disponible por presentación,
 * revalidación viva y topes de descuento para el Punto de Venta (POS).
 * Fuente única: el stock vivo del servidor. Sin red no se vende.
 */
object DisponibilidadStockPos {

    /**
     * Máximo vendible de una presentación según el stock vivo del servidor.
     */
    fun calcularStockMaximoPresentacion(
        producto: MoldeProductos,
        presentacionId: String
    ): Int {
        return producto.calcularStockMaximoPresentacion(presentacionId)
    }

    /**
     * Evalúa el estado de disponibilidad de cada producto en el carrito (Disponible, Presentación Agotada con sugerencias, o Producto Agotado).
     */
    fun calcularMapaDisponibilidad(
        carrito: List<ItemVenta>,
        mapaProductos: Map<String, MoldeProductos>,
        productosBuscador: List<MoldeProductos> = emptyList()
    ): Map<String, DisponibilidadItemCarrito> {
        return carrito.associate { item ->
            val clave = "${item.productoId}_${item.presentacionId}"
            val prod = mapaProductos[item.productoId]
                ?: productosBuscador.firstOrNull { it.indice == item.productoId }

            val disponibilidad = if (prod == null) {
                DisponibilidadItemCarrito.ProductoAgotado(
                    motivo = "Se está verificando la disponibilidad. Si persiste, retira el producto y vuelve a agregarlo."
                )
            } else if (!prod.activo) {
                DisponibilidadItemCarrito.ProductoAgotado(
                    motivo = "El producto '${prod.nombre}' fue desactivado en el inventario."
                )
            } else {
                val presActual = prod.presentaciones.firstOrNull { it.presentacionId == item.presentacionId }
                val maxDisponible = if (presActual == null) 0 else calcularStockMaximoPresentacion(
                    prod,
                    item.presentacionId
                )

                if (maxDisponible <= 0) {
                    val sugerencias = prod.presentaciones
                        .filter { it.presentacionId != item.presentacionId && !it.esSoloConteo }
                        .mapNotNull { otraPres ->
                            val stockOtra = calcularStockMaximoPresentacion(prod, otraPres.presentacionId)
                            if (stockOtra > 0 && otraPres.precioventa > 0.0) {
                                SugerenciaPresentacion(
                                    presentacionId = otraPres.presentacionId,
                                    nombre = otraPres.nombre,
                                    precioVenta = otraPres.precioventa,
                                    stockDisponible = stockOtra
                                )
                            } else null
                        }

                    if (sugerencias.isNotEmpty()) {
                        DisponibilidadItemCarrito.PresentacionAgotada(sugerencias = sugerencias)
                    } else {
                        DisponibilidadItemCarrito.ProductoAgotado(
                            motivo = "No queda stock disponible de '${prod.nombre}' en ninguna de sus presentaciones."
                        )
                    }
                } else {
                    DisponibilidadItemCarrito.Disponible(stockDisponible = maxDisponible)
                }
            }

            clave to disponibilidad
        }
    }

    /**
     * Revalida una lista de ítems pausados contra los moldes frescos de Firestore.
     */
    fun revalidarItemsPausados(
        items: List<ItemVenta>,
        moldesFrescos: Map<String, MoldeProductos>
    ): RevalidacionPausada {
        val limpios = mutableListOf<ItemVenta>()
        val eliminados = mutableListOf<String>()
        val ajustados = mutableListOf<String>()
        val precios = mutableListOf<String>()

        for (item in items) {
            val molde = moldesFrescos[item.productoId]
            if (molde == null) {
                eliminados.add("${item.nombreProducto} (${item.presentacionNombre}): ya no existe en inventario")
                continue
            }
            if (!molde.activo) {
                eliminados.add("${molde.nombre}: fue desactivado en inventario")
                continue
            }
            val presViva = molde.presentaciones.firstOrNull { it.presentacionId == item.presentacionId }
            if (presViva == null) {
                eliminados.add("${molde.nombre} (${item.presentacionNombre}): esa presentación ya no existe")
                continue
            }
            if (presViva.esSoloConteo) {
                eliminados.add("${molde.nombre} (${presViva.nombre}): ahora solo sirve para contar el estante y no se vende")
                continue
            }
            if (presViva.precioventa <= 0.0) {
                eliminados.add("${molde.nombre} (${presViva.nombre}): no tiene precio de venta; avisa al administrador")
                continue
            }
            val maxVivo = try {
                calcularStockMaximoPresentacion(molde, item.presentacionId)
            } catch (_: Exception) {
                0
            }
            if (maxVivo <= 0) {
                eliminados.add("${molde.nombre} (${presViva.nombre}): se agotó mientras estaba en pausa")
                continue
            }
            var cantFinal = item.cantidad.coerceAtLeast(1)
            if (cantFinal > maxVivo) {
                ajustados.add("${molde.nombre} (${presViva.nombre}): pedías ${item.cantidad}, quedan $maxVivo")
                cantFinal = maxVivo
            }
            var precioFinal = item.precioUnitario
            if (kotlin.math.abs(presViva.precioventa - item.precioUnitario) > 0.005) {
                val simPrecio = try {
                    com.app.administradorfarmadon.autenticacion.login.datos.SessionManager.monedaSimbolo.ifBlank { "S/" }
                } catch (_: Exception) { "S/" }
                precios.add(
                    "${molde.nombre}: ahora $simPrecio ${String.format(Locale.US, "%.2f", presViva.precioventa)}"
                )
                precioFinal = presViva.precioventa
            }
            val sub = kotlin.math.round(precioFinal * cantFinal * 100.0) / 100.0
            limpios.add(
                item.copy(
                    nombreProducto = molde.nombre,
                    presentacionNombre = presViva.nombre,
                    empaque = presViva.empaque,
                    precioUnitario = precioFinal,
                    cantidad = cantFinal,
                    subtotal = sub,
                    requiereReceta = molde.requiereReceta,
                    ubicacionAnaquel = molde.ubicacion.ifBlank { item.ubicacionAnaquel }
                )
            )
        }
        return RevalidacionPausada(limpios, eliminados, ajustados, precios)
    }

    /**
     * Calcula el monto máximo de descuento permitido según la configuración de la sede.
     */
    fun topeDescuentoPermitido(subtotal: Double, posConfig: PosConfig): Double {
        if (subtotal <= 0.0) return 0.0
        val porPct = if (posConfig.descuento.maxPct > 0.0) {
            subtotal * posConfig.descuento.maxPct / 100.0
        } else {
            Double.MAX_VALUE
        }
        val porMonto = if (posConfig.descuento.maxMonto > 0.0) {
            posConfig.descuento.maxMonto
        } else {
            Double.MAX_VALUE
        }
        return kotlin.math.round(
            minOf(porPct, porMonto, (subtotal - 0.01).coerceAtLeast(0.0)) * 100.0
        ) / 100.0
    }
}
