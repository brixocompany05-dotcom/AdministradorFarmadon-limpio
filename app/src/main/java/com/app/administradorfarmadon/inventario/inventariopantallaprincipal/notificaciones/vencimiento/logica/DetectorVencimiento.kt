package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vencimiento.logica

import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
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
        val ventana = p.diasAlertaVencimiento.takeIf { it in 15..365 } ?: 90
        val umbralCritico = minOf(30, ventana)

        // Verdad física farmacéutica: El vencimiento pertenece única y exclusivamente al LOTE.
        // Si el producto no tiene lotes con existencia física (vendible o en cuarentena), no hay nada que pueda vencer.
        val lotesActivos = p.lotes.filter { it.cantidad > 0.0 || it.cantidadBloqueada > 0.0 }
        if (lotesActivos.isEmpty()) {
            return emptyList()
        }

        lotesActivos.forEach { lote ->
            val fechaVenc = lote.vencimiento.trim()
            if (fechaVenc.isNotBlank() && fechaVenc != "—") {
                val diasRestantes = FechaVencimientoHelper.diasHastaVencer(fechaVenc)
                val subclaveLote = lote.loteId.ifBlank { lote.numero.ifBlank { fechaVenc } }
                val esCuarentena = lote.cantidad <= 0.0 && lote.cantidadBloqueada > 0.0
                val prefijoEstado = if (esCuarentena) " (En cuarentena)" else ""
                val etiquetaLote = if (lote.numero.isNotBlank() && lote.numero != "LOTE-BASE") "Lote ${lote.numero}$prefijoEstado: " else if (esCuarentena) "En cuarentena: " else ""

                when {
                    diasRestantes == null -> hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.VENCIDO,
                            mensaje = "${etiquetaLote}Sin fecha válida — revisar",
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
                            mensaje = "${etiquetaLote}Vencido hace ${-diasRestantes} días ($fechaVenc)",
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
                            mensaje = "${etiquetaLote}Vence hoy ($fechaVenc)",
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
                            mensaje = "${etiquetaLote}Vence en $diasRestantes días ($fechaVenc)",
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
                            mensaje = "${etiquetaLote}Vence en $diasRestantes días ($fechaVenc)",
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
}
