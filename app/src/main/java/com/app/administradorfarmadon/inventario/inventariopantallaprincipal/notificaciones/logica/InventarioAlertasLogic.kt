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
     * Reúne las alertas de todos los detectores, ordenadas por gravedad.
     *
     * La moneda de cada alerta sale de la dueña única (R25/F3): esta puerta no
     * recibe ni reparte símbolos para que ninguno llegue viejo o inventado.
     *
     * @param productos Fichas a revisar.
     * @return Alertas ordenadas por gravedad.
     */
    fun calcularAlertas(productos: List<PharmProduct>): List<AlertaProducto> {
        val hoy = com.app.administradorfarmadon.compartido.logica.HoraServidor.ahoraMs()
        return productos.flatMap { p ->
            DetectorStock.detectar(p) +
                DetectorVendibilidad.detectar(p) +
                DetectorVencimiento.detectar(p, hoy)
        }.sortedBy { it.severidad.ordinal }
    }

    fun contarPorSeveridad(alertas: List<AlertaProducto>): Map<Severidad, Int> =
        alertas.groupBy { it.severidad }.mapValues { it.value.size }

    fun contarPorTipo(alertas: List<AlertaProducto>): Map<TipoAlerta, Int> =
        alertas.groupBy { it.tipo }.mapValues { it.value.size }
}
