package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vencimiento.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.AlertaVencimiento
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.RotacionStockHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.AnaliticaRotacionHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.ProyeccionLote
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.Severidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta

/**
 * Única responsabilidad: verdad del VENCIMIENTO SANITARIO POR LOTE (R6).
 * Evalúa cada lote con existencia física disponible en el estante (cantidad > 0).
 * Asigna una subclave única e inconfundible por lote (loteId / número).
 * Usa días de calendario de la sede vía FechaVencimientoHelper.
 */
object DetectorVencimiento {

    fun detectar(p: PharmProduct, hoyMs: Long): List<AlertaProducto> {
        val hallazgos = mutableListOf<AlertaProducto>()
        val ventana = p.diasAlertaVencimiento.takeIf { it in AlertaVencimiento.DIAS_AVISO_MINIMO..AlertaVencimiento.DIAS_AVISO_MAXIMO } ?: AlertaVencimiento.DIAS_AVISO_DEFECTO
        val umbralCritico = minOf(30, ventana)

        // Verdad física farmacéutica: El vencimiento pertenece única y exclusivamente al LOTE.
        // Si el producto no tiene lotes con existencia física (vendible o en cuarentena), no hay nada que pueda vencer.
        val lotesActivos = p.lotes.filter { it.cantidad > 0.0 || it.cantidadBloqueada > 0.0 }
        if (lotesActivos.isEmpty()) {
            return emptyList()
        }
        val proyeccionesPorLote = AnaliticaRotacionHelper.proyectarLotesSecuencialFefo(
            lotesActivos = lotesActivos,
            diasAlertaVencimiento = p.diasAlertaVencimiento,
            promedioDiario = RotacionStockHelper.velocidadDiaria(p.consumo30Dias),
            totalVendido30Dias = p.consumo30Dias,
            ahoraMs = hoyMs
        )

        lotesActivos.forEach { lote ->
            val fechaVenc = lote.vencimiento.trim()
            if (fechaVenc.isNotBlank() && fechaVenc != "—") {
                val diasRestantes = FechaVencimientoHelper.diasHastaVencer(fechaVenc)
                val subclaveLote = lote.loteId.ifBlank { lote.numero.ifBlank { fechaVenc } }
                val esCuarentena = lote.cantidad <= 0.0 && lote.cantidadBloqueada > 0.0
                val prefijoEstado = if (esCuarentena) " (En cuarentena)" else ""
                val etiquetaLote = if (lote.numero.isNotBlank() && lote.numero != "LOTE-BASE") "Lote ${lote.numero}$prefijoEstado: " else if (esCuarentena) "En cuarentena: " else ""
                val proyeccionLote = proyeccionesPorLote.firstOrNull {
                    if (lote.loteId.isNotBlank()) it.loteId == lote.loteId
                    else if (lote.numero.isNotBlank()) it.numeroLote.equals(lote.numero, ignoreCase = true)
                    else it.vencimiento == lote.vencimiento
                }
                val detalleRiesgo = proyeccionLote?.let {
                    detalleRiesgoVencimiento(it, p.consumo30Dias)
                }.orEmpty()

                when {
                    diasRestantes == null -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            // No es un vencimiento: es una fecha que hay que
                            // revisar. Con su propio tipo, el panel y la cinta
                            // "Vencidos" no cuentan un dato ausente como
                            // mercadería caducada (una sola regla, F1).
                            tipo = TipoAlerta.VENCIMIENTO_ILEGIBLE,
                            mensaje = "${etiquetaLote}Sin fecha válida («$fechaVenc») — revisar",
                            severidad = Severidad.CRITICA,
                            valorActual = fechaVenc,
                            valorReferencia = "Revisar",
                            subclave = subclaveLote
                        )
                    )
                    diasRestantes < 0 -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.VENCIDO,
                            mensaje = "${etiquetaLote}Vencido hace ${-diasRestantes} día${if (diasRestantes == -1) "" else "s"} ($fechaVenc)$detalleRiesgo · retíralo del anaquel",
                            severidad = Severidad.CRITICA,
                            valorActual = fechaVenc,
                            valorReferencia = "Vencido",
                            subclave = subclaveLote
                        )
                    )
                    diasRestantes == 0 -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.VENCIMIENTO_CRITICO,
                            mensaje = "${etiquetaLote}Vence hoy ($fechaVenc)$detalleRiesgo",
                            severidad = Severidad.CRITICA,
                            valorActual = fechaVenc,
                            valorReferencia = "Hoy",
                            subclave = subclaveLote
                        )
                    )
                    diasRestantes <= umbralCritico -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.VENCIMIENTO_CRITICO,
                            mensaje = "${etiquetaLote}Vence en $diasRestantes día${if (diasRestantes == 1) "" else "s"} ($fechaVenc)$detalleRiesgo",
                            severidad = Severidad.CRITICA,
                            valorActual = fechaVenc,
                            valorReferencia = "≤ $umbralCritico días",
                            subclave = subclaveLote
                        )
                    )
                    diasRestantes <= ventana -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.VENCIMIENTO_PROXIMO,
                            mensaje = "${etiquetaLote}Vence en $diasRestantes días ($fechaVenc)$detalleRiesgo",
                            severidad = Severidad.ALTA,
                            valorActual = fechaVenc,
                            valorReferencia = "< $ventana días",
                            subclave = subclaveLote
                        )
                    )
                }
            }
        }
        return hallazgos
    }

    /** Añade a la alerta el sobrante de vencimiento calculado por la analítica FEFO. */
    private fun detalleRiesgoVencimiento(
        proyeccion: ProyeccionLote,
        consumo30Dias: Double
    ): String {
        val sobrante = proyeccion.unidadesSobrantesPorVencimiento
        if (!sobrante.isFinite() || sobrante <= 0.001) return ""

        val ritmo = if (consumo30Dias > 0.001) {
            "a tu ritmo actual sobrarán"
        } else {
            "sin salidas registradas en 30 días, en riesgo"
        }
        // El sobrante proyectado es un promedio estadístico (puede dar
        // fracciones), pero el anaquel solo guarda unidades enteras: el
        // texto muestra las unidades físicas que pueden quedar y el monto
        // de esas mismas unidades, para que la cuenta cuadre a la vista.
        val sobranteEntero = kotlin.math.ceil(sobrante).toInt()
        val costoTotalRiesgo = sobranteEntero * proyeccion.costoUnitario
        val valorEnRiesgo = if (proyeccion.costoUnitario.isFinite() && proyeccion.costoUnitario > 0.0) {
            " (${MonedaHelper.formatearSimple(costoTotalRiesgo)} en riesgo)"
        } else {
            ""
        }
        return " · $ritmo ~$sobranteEntero unid.$valorEnRiesgo"
    }
}
