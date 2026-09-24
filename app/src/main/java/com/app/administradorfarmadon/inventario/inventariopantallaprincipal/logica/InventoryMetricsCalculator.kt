package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica

class InventoryMetricsCalculator {

    fun calculateTotalValue(products: List<PharmProduct>): Double {
        return products.sumOf { it.totalValue }
    }

    fun calculateLowStockCount(products: List<PharmProduct>): Int {
        return products.count { it.status == "Stock bajo" || it.status == "Agotado" || (it.minStock > 0 && (it.stockFisico <= it.minStock || it.stock <= it.minStock)) }
    }

    fun calculateNearExpiryCount(products: List<PharmProduct>): Int {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return products.count { p ->
            (p.stockFisico > 0.001 || p.stock > 0 || p.stockBloqueado > 0) && p.expiryDate != "—" && (
                p.status == "Por vencer" ||
                (p.expiryTimestamp in hoy..(hoy + (p.diasAlertaVencimiento.toLong().coerceIn(15L, 365L) * 86_400_000L)))
            )
        }
    }

    fun calculateExpiredCount(products: List<PharmProduct>): Int {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return products.count { p ->
            (p.stockFisico > 0.001 || p.stock > 0 || p.stockBloqueado > 0) && p.expiryDate != "—" && (
                p.status == "Vencido" || (p.expiryTimestamp in 1L until hoy)
            )
        }
    }

    fun calculateActiveProductsCount(products: List<PharmProduct>): Int {
        return products.count { it.activo }
    }
}
