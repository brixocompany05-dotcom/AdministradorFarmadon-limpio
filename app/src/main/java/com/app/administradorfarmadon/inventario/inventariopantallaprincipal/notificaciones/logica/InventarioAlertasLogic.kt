package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.stock.logica.DetectorStock
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vencimiento.logica.DetectorVencimiento
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vendibilidad.logica.DetectorVendibilidad

/**
 * ÚNICA PUERTA de notificaciones de inventario (R6): un solo camino, una sola verdad.
 * No detecta nada por sí misma: reúne a los tres detectores, cada uno dueño de
 * su responsabilidad (stock, vencimiento, vendibilidad), y ordena por gravedad.
 * Quien necesite alertas llama aquí; jamás a un detector por separado.
 */
object InventarioAlertasLogic {

    data class AlertaProducto(
        val productId: String,
        val productName: String,
        val tipo: TipoAlerta,
        val mensaje: String,
        val severidad: Severidad,
        val valorActual: String,
        val valorReferencia: String,
        // Discriminador fino (ej: presentacionId). Vacío = alerta del producto.
        // Hace único el "visto" por presentación: marcar una no apaga la otra.
        val subclave: String = ""
    )

    enum class TipoAlerta {
        STOCK_AGOTADO,
        PENDIENTE_DE_ABASTECIMIENTO,
        STOCK_BAJO,
        VENCIMIENTO_CRITICO,   // menos de 30 días
        VENCIMIENTO_PROXIMO,   // 30-90 días
        VENCIDO,
        MARGEN_BAJO,           // reservado: aún sin generador, no se emite
        PRESENTACION_SIN_PRECIO,
        PRESENTACION_AGOTADA,
        DESACTIVADO_CON_STOCK
    }

    enum class Severidad {
        CRITICA, ALTA, MEDIA;
    }

    fun calcularAlertas(productos: List<PharmProduct>, simboloMoneda: String = "S/"): List<AlertaProducto> {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return productos.flatMap { p ->
            DetectorStock.detectar(p) +
                DetectorVendibilidad.detectar(p, simboloMoneda) +
                DetectorVencimiento.detectar(p, hoy)
        }.sortedBy { it.severidad.ordinal }
    }

    fun contarPorSeveridad(alertas: List<AlertaProducto>): Map<Severidad, Int> =
        alertas.groupBy { it.severidad }.mapValues { it.value.size }

    fun contarPorTipo(alertas: List<AlertaProducto>): Map<TipoAlerta, Int> =
        alertas.groupBy { it.tipo }.mapValues { it.value.size }
}
