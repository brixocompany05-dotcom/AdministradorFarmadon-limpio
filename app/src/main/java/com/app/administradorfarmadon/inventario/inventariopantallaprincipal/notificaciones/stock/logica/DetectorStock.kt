package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.stock.logica

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.Severidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta

/**
 * Única responsabilidad: verdad del STOCK físico (R6).
 * Distingue tres situaciones reales de negocio cuando stock <= 0:
 * 1. STOCK_AGOTADO (Severidad Crítica): Hubo lotes/existencias previas y el producto se agotó por venta o salida.
 * 2. PENDIENTE_DE_ABASTECIMIENTO (Severidad Alta): La gerencia fijó un stock mínimo (minStock > 0), pero no hay historial de lotes recibidos aún (fase inicial de compra).
 * 3. Catálogo inicial: Sin stock mínimo (minStock == 0) y sin lotes previos -> No genera alerta de stock.
 */
object DetectorStock {

    fun detectar(p: PharmProduct): List<AlertaProducto> {
        // Producto pausado/desactivado no debe disparar alertas de reposición ni stock agotado.
        if (!p.activo) return emptyList()

        val hallazgos = mutableListOf<AlertaProducto>()
        val stockDisp = p.stockFisico.coerceAtLeast(0.0)
        val sinStockFisico = stockDisp <= 0.001 && p.stock <= 0
        if (sinStockFisico) {
            val tuvoHistorialLotes = p.nearestLoteNumero.isNotBlank() || p.lotes.isNotEmpty()
            if (p.stockBloqueado > 0) {
                hallazgos.add(
                    AlertaProducto(
                        productId = p.id,
                        productName = p.name,
                        tipo = TipoAlerta.STOCK_AGOTADO,
                        mensaje = "Sin stock comercializable (${p.stockBloqueado} uds en cuarentena)",
                        severidad = Severidad.CRITICA,
                        valorActual = "0 uds disp",
                        valorReferencia = "${p.stockBloqueado} uds bloq"
                    )
                )
            } else if (tuvoHistorialLotes) {
                hallazgos.add(
                    AlertaProducto(
                        productId = p.id,
                        productName = p.name,
                        tipo = TipoAlerta.STOCK_AGOTADO,
                        mensaje = "Sin stock disponible (se agotó)",
                        severidad = Severidad.CRITICA,
                        valorActual = "0 uds",
                        valorReferencia = if (p.minStock > 0) "Mín: ${p.minStock} uds" else "Sin stock"
                    )
                )
            } else if (p.minStock > 0) {
                hallazgos.add(
                    AlertaProducto(
                        productId = p.id,
                        productName = p.name,
                        tipo = TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO,
                        mensaje = "Pendiente de primera compra (Mín: ${p.minStock} uds)",
                        severidad = Severidad.ALTA,
                        valorActual = "0 uds",
                        valorReferencia = "Mín: ${p.minStock} uds"
                    )
                )
            }
        } else if (p.minStock > 0 && stockDisp <= p.minStock.toDouble() + 0.001) {
            val stockTexto = p.stockHumanReadable.ifBlank { "${p.stock} uds" }
            val esExactoMinimo = kotlin.math.abs(stockDisp - p.minStock.toDouble()) <= 0.001
            hallazgos.add(
                AlertaProducto(
                    productId = p.id,
                    productName = p.name,
                    tipo = TipoAlerta.STOCK_BAJO,
                    mensaje = if (esExactoMinimo) "Stock en nivel mínimo (${p.minStock} uds)" else "Stock por debajo del mínimo",
                    severidad = Severidad.ALTA,
                    valorActual = stockTexto,
                    valorReferencia = "Mín: ${p.minStock} uds"
                )
            )
        }
        return hallazgos
    }
}
