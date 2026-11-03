package com.app.administradorfarmadon.compras.ui.componentes.reposicion

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.runtime.Composable
import com.app.administradorfarmadon.compras.modelo.ProductoEnCamino
import com.app.administradorfarmadon.inventario.compartido.ui.apple.AlertaApple
import com.app.administradorfarmadon.inventario.compartido.ui.apple.EstiloApple
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Diálogo "escudo anti doble pedido" en reposición de compras (R23).
 *
 * Avisa con calma que el producto ya tiene unidades en camino y muestra de
 * qué órdenes vienen antes de permitir sumar más al borrador. El padre es
 * dueño de la operación; aquí solo se confirma o se descarta.
 *
 * @param prod Producto que se intenta reponer.
 * @param info Órdenes y unidades ya en camino.
 * @param cantidadExtraPropuesta Unidades adicionales que se quieren sumar.
 * @param onConfirmar Confirma la suma de las unidades extra.
 * @param onDescartar Descarta la propuesta sin tocar el borrador.
 */
@Composable
fun DialogoAntiDoblePedido(
    prod: PharmProduct,
    info: ProductoEnCamino?,
    cantidadExtraPropuesta: Int,
    onConfirmar: () -> Unit,
    onDescartar: () -> Unit
) {
    // Desglose por orden: de dónde viene cada parte del total. Sin esto, el
    // número suena a "otro pedido" y se presta a confusión.
    val desglose = buildString {
        info?.detalle?.forEach { linea ->
            appendLine("${linea.unidadesPendientes} und. · ${linea.numeroOrden} · ${linea.proveedorNombre}")
        }
        if (info != null && info.detalle.isEmpty() && info.ordenes.isNotEmpty()) {
            val ordenesTxt = info.ordenes.filter { it.isNotBlank() }.joinToString()
            if (ordenesTxt.isNotBlank()) {
                appendLine("En orden $ordenesTxt")
            }
        }
    }.trim()

    AlertaApple(
        titulo = "Este producto ya está en camino",
        mensaje = "${prod.name} ya tiene ${info?.unidades ?: 0} unidades en camino. " +
            "¿Quieres sumar $cantidadExtraPropuesta unidades más a la reposición?",
        textoPrimario = "Sí, sumar $cantidadExtraPropuesta unidades",
        onPrimario = onConfirmar,
        icono = Icons.Default.LocalShipping,
        colorIcono = EstiloApple.ambar,
        textoSecundario = "Cancelar",
        onSecundario = onDescartar,
        detalle = desglose.ifBlank { null }
    )
}
