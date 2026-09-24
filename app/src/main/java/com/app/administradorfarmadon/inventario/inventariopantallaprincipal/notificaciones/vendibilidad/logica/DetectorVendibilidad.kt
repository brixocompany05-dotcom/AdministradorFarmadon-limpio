package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vendibilidad.logica

import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.Severidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta

/**
 * Única responsabilidad: verdad de si SE PUEDE VENDER (R6/R15).
 * Sin precio o sin alcance para la presentación, la caja lo bloquea:
 * aquí se avisa con nombre y apellido para ir a arreglarlo.
 * Si está agotado total, ya lo dice stock: nada duplicado.
 * Si está desactivado, solo su propia alerta: nada de ruido.
 */
object DetectorVendibilidad {

    fun detectar(p: PharmProduct, simboloMoneda: String = "S/"): List<AlertaProducto> {
        val hallazgos = mutableListOf<AlertaProducto>()
        val sim = simboloMoneda.ifBlank { "S/" }
        if (p.activo && p.stock > 0) {
            p.presentaciones.forEach { pres ->
                val nombrePres = pres.nombre.ifBlank { "presentación" }
                if (pres.precio <= 0.0) {
                    hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.PRESENTACION_SIN_PRECIO,
                            mensaje = "Sin precio: $nombrePres — no se vende en caja",
                            severidad = Severidad.ALTA,
                            valorActual = "$sim 0.00",
                            valorReferencia = "Fijar precio",
                            subclave = pres.id.ifBlank { nombrePres }
                        )
                    )
                } else if (pres.unidades > 0 && p.stock < pres.unidades) {
                    hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.PRESENTACION_AGOTADA,
                            mensaje = "No alcanza para $nombrePres: quedan ${p.stock} uds",
                            severidad = Severidad.ALTA,
                            valorActual = "${p.stock} uds",
                            valorReferencia = "Pide ${pres.unidades} uds c/u",
                            subclave = pres.id.ifBlank { nombrePres }
                        )
                    )
                }
            }
        } else if (!p.activo && p.stock > 0) {
            hallazgos.add(
                AlertaProducto(
                    productId = p.id,
                    productName = p.name,
                    tipo = TipoAlerta.DESACTIVADO_CON_STOCK,
                    mensaje = "Desactivado con ${p.stock} uds en estante",
                    severidad = Severidad.MEDIA,
                    valorActual = "${p.stock} uds",
                    valorReferencia = "Activar o dar salida"
                )
            )
        }
        return hallazgos
    }
}
