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
        val hallazgos = mutableListOf<AlertaProducto>()
        val sinStockFisico = p.stockFisico <= 0.001 && p.stock <= 0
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
                        valorReferencia = "Mín: ${p.minStock} uds"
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
        } else if (p.minStock > 0 && (p.stockFisico <= p.minStock || p.stock <= p.minStock)) {
            val stockTexto = p.stockHumanReadable.ifBlank { "${p.stock} uds" }
            hallazgos.add(
                AlertaProducto(
                    productId = p.id,
                    productName = p.name,
                    tipo = TipoAlerta.STOCK_BAJO,
                    mensaje = if (p.stock == p.minStock || p.stockFisico == p.minStock.toDouble()) "Stock en nivel mínimo (${p.minStock} uds)" else "Stock por debajo del mínimo",
                    severidad = Severidad.ALTA,
                    valorActual = stockTexto,
                    valorReferencia = "Mín: ${p.minStock} uds"
                )
            )
        }
        return hallazgos
    }
}
