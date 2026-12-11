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

    /**
     * Clave única del «visto» de una alerta: producto + tipo + detalle (lote o
     * presentación). Es identidad pura compartida por UI, lógica y datos: sin el
     * detalle, marcar un lote apagaba los demás del mismo producto. Los «/» se
     * limpian porque Firestore los prohíbe en ids de documento.
     */
    fun claveVisto(productId: String, tipo: String, sub: String = ""): String {
        val base = "${productId}_${tipo}"
        val limpio = sub.replace("/", "_").trim().take(80)
        return if (limpio.isBlank()) base else "${base}_${limpio}"
    }

    enum class TipoAlerta {
        STOCK_AGOTADO,
        PENDIENTE_DE_ABASTECIMIENTO,
        STOCK_BAJO,
        VENCIMIENTO_CRITICO,   // menos de 30 días
        VENCIMIENTO_PROXIMO,   // más de 30 días, hasta el plazo de aviso de la ficha
        VENCIDO,
        // Fecha de vencimiento ilegible: NO es un vencimiento, es un dato que
        // falta. Tiene su propio tipo para que el panel no lo cuente como
        // vencido y la cinta "Vencidos" no prometa más de lo que hay.
        VENCIMIENTO_ILEGIBLE,
        MARGEN_BAJO,           // Precio igual o inferior al costo proporcional del lote en uso.
        PRESENTACION_SIN_PRECIO,
        PRESENTACION_AGOTADA,
        DESACTIVADO_CON_STOCK
    }

    enum class Severidad {
        CRITICA, ALTA, MEDIA;
    }

    /**
     * Tarea con la que una alerta se resuelve de verdad (R14/R18).
     *
     * Cada aviso del panel tiene UNA tarea concreta: la entrada que falta, el
     * lote que hay que retirar, el precio que hay que arreglar. Antes todos
     * abrían la misma ficha y la persona tenía que descubrir sola qué pestaña
     * tocaba; ahora la alerta dice y abre su tarea en un toque.
     *
     * [etiqueta] es el texto del botón y [tabFicha] la pestaña con la que se
     * abre la ficha cuando la tarea no es un formulario (precios/configuración).
     */
    enum class TareaAlerta(val etiqueta: String, val tabFicha: Int) {
        /** Falta mercadería: abrir el formulario de registro de entrada. */
        REGISTRAR_ENTRADA("Registrar entrada", 0),
        /** Lote vencido o por vencer: abrir la salida con ese lote ya elegido. */
        RETIRAR_LOTE("Retirar lote", 0),
        /** Fecha ilegible: abrir los lotes para corregir el dato. */
        CORREGIR_LOTE("Revisar lote", 0),
        /** Precio ausente o margen bajo: abrir precios y presentaciones. */
        AJUSTAR_PRECIO("Ajustar precio", 1),
        /** Ficha pausada con stock: abrir la configuración para activarla o dar salida. */
        REVISAR_FICHA("Revisar ficha", 4)
    }

    /**
     * Qué tarea resuelve cada tipo de alerta (única dueña del mapeo, F1).
     *
     * @param tipo Tipo de alerta emitido por un detector.
     * @return La tarea que la resuelve de raíz.
     */
    fun tareaDe(tipo: TipoAlerta): TareaAlerta = when (tipo) {
        TipoAlerta.STOCK_AGOTADO,
        TipoAlerta.STOCK_BAJO,
        TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO,
        TipoAlerta.PRESENTACION_AGOTADA -> TareaAlerta.REGISTRAR_ENTRADA

        TipoAlerta.VENCIDO,
        TipoAlerta.VENCIMIENTO_CRITICO,
        TipoAlerta.VENCIMIENTO_PROXIMO -> TareaAlerta.RETIRAR_LOTE

        TipoAlerta.VENCIMIENTO_ILEGIBLE -> TareaAlerta.CORREGIR_LOTE

        TipoAlerta.MARGEN_BAJO,
        TipoAlerta.PRESENTACION_SIN_PRECIO -> TareaAlerta.AJUSTAR_PRECIO

        TipoAlerta.DESACTIVADO_CON_STOCK -> TareaAlerta.REVISAR_FICHA
    }

    /**
     * Tipos de anomalía crítica y operativa que merecen aparecer en el centro de Alertas.
     *
     * Incluye stock agotado / bajo mínimo (de productos activos con historial), vencidos,
     * vencimientos críticos (< 30 días) y próximos a vencer (dentro del plazo de aviso
     * de cada ficha), precios faltantes/margen bajo y fichas pausadas con stock. El
     * plazo configurado por producto es el que notifica: si la ficha avisa a 90 días,
     * el aviso nace a 90 días. Se excluyen [TipoAlerta.PENDIENTE_DE_ABASTECIMIENTO]
     * (catálogo nuevo aún sin primera compra) y [TipoAlerta.PRESENTACION_AGOTADA]
     * para evitar ruido innecesario.
     */
    private val TIPOS_CRITICOS_PANEL = setOf(
        TipoAlerta.VENCIDO,
        TipoAlerta.STOCK_AGOTADO,
        TipoAlerta.VENCIMIENTO_CRITICO,
        TipoAlerta.VENCIMIENTO_PROXIMO,
        TipoAlerta.PRESENTACION_SIN_PRECIO,
        TipoAlerta.MARGEN_BAJO,
        TipoAlerta.STOCK_BAJO,
        TipoAlerta.VENCIMIENTO_ILEGIBLE,
        TipoAlerta.DESACTIVADO_CON_STOCK
    )

    /** Tipos cuya verdad vive en el lote: cada lote es su propia alerta y su propia tarea. */
    private val TIPOS_VENCIMIENTO_LOTE = setOf(
        TipoAlerta.VENCIDO,
        TipoAlerta.VENCIMIENTO_CRITICO,
        TipoAlerta.VENCIMIENTO_PROXIMO,
        TipoAlerta.VENCIMIENTO_ILEGIBLE
    )

    /**
     * Clave de deduplicación del panel: el vencimiento no se colapsa por producto
     * (dos lotes vencidos del mismo producto son dos retiros distintos); el resto
     * de alertas sigue siendo una por producto.
     */
    private fun claveDedup(alerta: AlertaProducto): String =
        if (alerta.tipo in TIPOS_VENCIMIENTO_LOTE) {
            "${alerta.productId}|${alerta.tipo.name}|${alerta.subclave}"
        } else {
            alerta.productId
        }

    private fun prioridadTipo(tipo: TipoAlerta): Int = when (tipo) {
        TipoAlerta.VENCIDO -> 0
        TipoAlerta.STOCK_AGOTADO -> 1
        TipoAlerta.VENCIMIENTO_CRITICO -> 2
        TipoAlerta.PRESENTACION_SIN_PRECIO -> 3
        TipoAlerta.MARGEN_BAJO -> 4
        TipoAlerta.STOCK_BAJO -> 5
        TipoAlerta.VENCIMIENTO_ILEGIBLE -> 6
        TipoAlerta.DESACTIVADO_CON_STOCK -> 7
        // Preventivo: último entre los ALTA, nunca por encima de lo que ya urge.
        TipoAlerta.VENCIMIENTO_PROXIMO -> 8
        else -> 99
    }

    /**
     * Reúne las alertas de todos los detectores, ordenadas por gravedad y
     * prioridad operativa: 1 por producto, salvo el vencimiento, que va por lote.
     *
     * @param productos Fichas a revisar.
     * @return Alertas accionables, incluida la preventiva de próximo a vencer.
     */
    fun calcularAlertas(productos: List<PharmProduct>): List<AlertaProducto> {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return productos
            .flatMap { p ->
                (DetectorStock.detectar(p) +
                    DetectorVendibilidad.detectar(p) +
                    DetectorVencimiento.detectar(p, hoy))
                    .filter { it.tipo in TIPOS_CRITICOS_PANEL }
            }
            .sortedWith(compareBy<AlertaProducto> { it.severidad.ordinal }.thenBy { prioridadTipo(it.tipo) })
            .distinctBy { claveDedup(it) }
    }

    fun contarPorSeveridad(alertas: List<AlertaProducto>): Map<Severidad, Int> =
        alertas.groupBy { it.severidad }.mapValues { it.value.size }

    fun contarPorTipo(alertas: List<AlertaProducto>): Map<TipoAlerta, Int> =
        alertas.groupBy { it.tipo }.mapValues { it.value.size }
}
