package com.app.administradorfarmadon.ventas.nuevaventa.carrito.logica

import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.VendibilidadLote
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.ResolvedProductPresentation
import com.app.administradorfarmadon.inventario.compartido.modelo.fisicoPorUnidadDeResuelto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta

/**
 * Resultado de una operación de mutación del carrito.
 */
sealed interface ResultadoCarrito {
    data class Exito(
        val nuevoCarrito: List<ItemVenta>,
        val mensajeAlerta: String? = null,
        val esIncremento: Boolean = false,
        val nuevoItemAgregado: Boolean = false
    ) : ResultadoCarrito

    data class Error(
        val mensaje: String
    ) : ResultadoCarrito
}

/**
 * Módulo especializado en las operaciones del carrito de ventas:
 * Agregar productos, actualizar cantidades, cambiar presentaciones, lotes FEFO y recetas médicas.
 */
object GestorCarritoPos {

    /**
     * Agrega o incrementa un producto resuelto en el carrito de compras aplicando FEFO y trazabilidad.
     */
    fun agregarItem(
        carritoActual: List<ItemVenta>,
        producto: MoldeProductos,
        res: ResolvedProductPresentation,
        cantidadInicial: Int = 1,
        maxDisponible: Int
    ): ResultadoCarrito {
        val presentacionViva = producto.presentaciones.firstOrNull {
            it.presentacionId == res.presentacionId
        }
        if (presentacionViva?.esSoloConteo == true) {
            return ResultadoCarrito.Error(
                "La presentación '${res.nombrePresentacion}' solo sirve para contar el estante y no se vende."
            )
        }
        if (res.precioVenta <= 0.0) {
            return ResultadoCarrito.Error(
                "La presentación '${res.nombrePresentacion}' no tiene precio de venta. Avisa al administrador para poder cobrarla."
            )
        }
        if (!producto.activo) {
            return ResultadoCarrito.Error(
                "El producto '${producto.nombre}' fue desactivado en inventario y no se puede vender."
            )
        }
        if (maxDisponible <= 0) {
            return ResultadoCarrito.Error(
                "El producto '${producto.nombre}' no cuenta con stock disponible en lotes vigentes."
            )
        }

        val lista = carritoActual.toMutableList()
        val indexExistente = lista.indexOfFirst {
            it.productoId == producto.indice && it.presentacionId == res.presentacionId
        }

        return if (indexExistente >= 0) {
            val itemExistente = lista[indexExistente]
            val nuevaCant = itemExistente.cantidad + cantidadInicial
            if (nuevaCant > maxDisponible) {
                return ResultadoCarrito.Error(
                    "Solo quedan $maxDisponible ${res.nombrePresentacion} disponibles en stock."
                )
            }
            lista[indexExistente] = itemExistente.copy(
                cantidad = nuevaCant,
                subtotal = kotlin.math.round(itemExistente.precioUnitario * nuevaCant * 100.0) / 100.0
            )
            ResultadoCarrito.Exito(
                nuevoCarrito = lista,
                mensajeAlerta = "${itemExistente.nombreProducto}: cantidad subió a $nuevaCant ${res.nombrePresentacion}",
                esIncremento = true
            )
        } else {
            if (cantidadInicial > maxDisponible) {
                return ResultadoCarrito.Error(
                    "Solo quedan $maxDisponible ${res.nombrePresentacion} disponibles en stock."
                )
            }

            val presParaFefo = producto.presentaciones.firstOrNull { it.presentacionId == res.presentacionId }
                ?: PresentacionProducto(
                    presentacionId = res.presentacionId,
                    nombre = res.nombrePresentacion,
                    cantidad = res.cantidadUnidades.toDouble(),
                    precioventa = res.precioVenta
                )
            val fefoSim = UnidadVentaHelper.calcularDescuentoFEFO(producto, presParaFefo)
            val primerLote = fefoSim.getOrNull()?.firstOrNull()
            val loteSugerido = primerLote?.loteNumero ?: ""
            val loteObj = producto.lotes.values.firstOrNull { it.loteId == primerLote?.loteId || it.numero == primerLote?.loteNumero }
            val loteVencimientoSugerido = loteObj?.vencimiento ?: ""
            val ubicacionAnaquel = producto.ubicacion.ifBlank { "" }

            val nuevoItem = ItemVenta(
                productoId = producto.indice,
                nombreProducto = producto.nombre,
                empaque = producto.empaque,
                presentacionId = res.presentacionId,
                presentacionNombre = res.nombrePresentacion,
                precioUnitario = res.precioVenta,
                cantidad = cantidadInicial,
                subtotal = kotlin.math.round(res.precioVenta * cantidadInicial * 100.0) / 100.0,
                unidadesPorPresentacion = producto.fisicoPorUnidadDeResuelto(res.presentacionId, res.cantidadUnidades.toDouble()),
                requiereReceta = producto.requiereReceta,
                recetaVerificada = false,
                loteSugerido = loteSugerido,
                loteVencimientoSugerido = loteVencimientoSugerido,
                ubicacionAnaquel = ubicacionAnaquel
            )
            lista.add(nuevoItem)
            ResultadoCarrito.Exito(
                nuevoCarrito = lista,
                nuevoItemAgregado = true
            )
        }
    }

    /**
     * Modifica la cantidad de un ítem por delta (+1, -1, etc.). Si llega a 0, lo retira.
     */
    fun cambiarCantidad(
        carritoActual: List<ItemVenta>,
        productoId: String,
        presentacionId: String,
        delta: Int,
        maxDisponible: Int
    ): ResultadoCarrito {
        val lista = carritoActual.toMutableList()
        val index = lista.indexOfFirst { it.productoId == productoId && it.presentacionId == presentacionId }
        if (index < 0) return ResultadoCarrito.Exito(carritoActual)

        val item = lista[index]
        val nuevaCant = item.cantidad + delta

        if (nuevaCant <= 0) {
            lista.removeAt(index)
            return ResultadoCarrito.Exito(lista)
        }

        if (nuevaCant > maxDisponible) {
            return ResultadoCarrito.Error(
                "Solo quedan $maxDisponible ${item.presentacionNombre} disponibles en stock."
            )
        }

        lista[index] = item.copy(
            cantidad = nuevaCant,
            subtotal = kotlin.math.round(item.precioUnitario * nuevaCant * 100.0) / 100.0
        )
        return ResultadoCarrito.Exito(
            nuevoCarrito = lista,
            mensajeAlerta = if (delta > 0) "${item.nombreProducto}: cantidad subió a $nuevaCant ${item.presentacionNombre}" else null,
            esIncremento = delta > 0
        )
    }

    /**
     * Establece directamente la cantidad exacta de un ítem desde el diálogo numérico de edición.
     */
    fun setCantidad(
        carritoActual: List<ItemVenta>,
        productoId: String,
        presentacionId: String,
        cantidadDeseada: Int,
        maxDisponible: Int
    ): ResultadoCarrito {
        val lista = carritoActual.toMutableList()
        val index = lista.indexOfFirst { it.productoId == productoId && it.presentacionId == presentacionId }
        if (index < 0) return ResultadoCarrito.Exito(carritoActual)

        val item = lista[index]
        if (cantidadDeseada <= 0) {
            lista.removeAt(index)
            return ResultadoCarrito.Exito(lista)
        }

        if (cantidadDeseada > maxDisponible) {
            return ResultadoCarrito.Error(
                "Solo quedan $maxDisponible ${item.presentacionNombre} disponibles en inventario."
            )
        }

        lista[index] = item.copy(
            cantidad = cantidadDeseada,
            subtotal = kotlin.math.round(item.precioUnitario * cantidadDeseada * 100.0) / 100.0
        )
        return ResultadoCarrito.Exito(lista)
    }

    /**
     * Cambia la presentación de un producto en el carrito (ej. de Caja a Tableta) recalculando
     * el stock disponible según el consumo físico.
     */
    fun cambiarPresentacion(
        carritoActual: List<ItemVenta>,
        producto: MoldeProductos,
        presentacionIdActual: String,
        nuevaPresentacionId: String,
        maxDisponible: Int
    ): ResultadoCarrito {
        val nuevaPres = producto.presentaciones.firstOrNull { it.presentacionId == nuevaPresentacionId }
            ?: return ResultadoCarrito.Error("La presentación seleccionada no existe en inventario.")

        if (nuevaPres.esSoloConteo) {
            return ResultadoCarrito.Error("La presentación '${nuevaPres.nombre}' solo sirve para contar el estante y no se vende.")
        }
        if (nuevaPres.precioventa <= 0.0) {
            return ResultadoCarrito.Error("La presentación '${nuevaPres.nombre}' no tiene precio asignado.")
        }

        val lista = carritoActual.toMutableList()
        val indexActual = lista.indexOfFirst { it.productoId == producto.indice && it.presentacionId == presentacionIdActual }
        if (indexActual < 0) return ResultadoCarrito.Exito(carritoActual)

        val indexYaExiste = lista.indexOfFirst { it.productoId == producto.indice && it.presentacionId == nuevaPresentacionId }
        if (indexYaExiste >= 0 && indexYaExiste != indexActual) {
            return ResultadoCarrito.Error("La presentación '${nuevaPres.nombre}' ya se encuentra en el carrito. Ajusta su cantidad directamente.")
        }

        val itemViejo = lista[indexActual]
        val fisicoUnidadVieja = itemViejo.unidadesPorPresentacion
        val fisicoUnidadNueva = producto.fisicoPorUnidadDeResuelto(nuevaPres.presentacionId, nuevaPres.cantidad)

        val fisicoConsumidoActual = itemViejo.cantidad * fisicoUnidadVieja
        val cantidadEquivalente = if (fisicoUnidadNueva > 0.0) {
            kotlin.math.max(1, kotlin.math.round(fisicoConsumidoActual / fisicoUnidadNueva).toInt())
        } else 1

        val cantidadFinal = if (maxDisponible > 0) cantidadEquivalente.coerceAtMost(maxDisponible) else 1
        if (maxDisponible <= 0) {
            return ResultadoCarrito.Error("No hay stock disponible para cambiar a '${nuevaPres.nombre}'.")
        }

        val fefoSim = UnidadVentaHelper.calcularDescuentoFEFO(producto, nuevaPres)
        val primerLote = fefoSim.getOrNull()?.firstOrNull()
        val loteSugerido = primerLote?.loteNumero ?: itemViejo.loteSugerido
        val loteObj = producto.lotes.values.firstOrNull { it.loteId == primerLote?.loteId || it.numero == primerLote?.loteNumero }
        val loteVencimientoSugerido = loteObj?.vencimiento ?: itemViejo.loteVencimientoSugerido

        lista[indexActual] = itemViejo.copy(
            presentacionId = nuevaPres.presentacionId,
            presentacionNombre = nuevaPres.nombre,
            precioUnitario = nuevaPres.precioventa,
            cantidad = cantidadFinal,
            subtotal = kotlin.math.round(nuevaPres.precioventa * cantidadFinal * 100.0) / 100.0,
            unidadesPorPresentacion = fisicoUnidadNueva,
            loteSugerido = loteSugerido,
            loteVencimientoSugerido = loteVencimientoSugerido
        )

        val aviso = if (cantidadFinal < cantidadEquivalente) {
            "Presentación cambiada a ${nuevaPres.nombre}. Se ajustó a $cantidadFinal por disponibilidad de stock."
        } else {
            "Presentación cambiada a ${nuevaPres.nombre} ($cantidadFinal unidades)."
        }

        return ResultadoCarrito.Exito(
            nuevoCarrito = lista,
            mensajeAlerta = aviso
        )
    }

    /**
     * Cambia el lote de dispensación de una línea a otro lote vivo y vendible
     * del mismo producto. El consumo al cobrar empieza por este lote y sigue
     * FEFO (UnidadVentaHelper), así el Kardex cuenta la verdad dispensada.
     */
    fun cambiarLote(
        carritoActual: List<ItemVenta>,
        producto: MoldeProductos,
        presentacionId: String,
        loteNumero: String
    ): ResultadoCarrito {
        val lista = carritoActual.toMutableList()
        val indexActual = lista.indexOfFirst {
            it.productoId == producto.indice && it.presentacionId == presentacionId
        }
        if (indexActual < 0) return ResultadoCarrito.Exito(carritoActual)

        val buscado = loteNumero.trim()
        val lote = producto.lotes.values.firstOrNull {
            it.numero.equals(buscado, ignoreCase = true) || it.loteId.equals(buscado, ignoreCase = true)
        } ?: return ResultadoCarrito.Error("El lote '$buscado' ya no existe para ${producto.nombre}.")

        if (lote.cantidad <= 0.001) {
            return ResultadoCarrito.Error("El lote '${lote.numero}' ya no tiene stock disponible.")
        }
        if (!VendibilidadLote.esVendible(
                lote = lote,
                precioCompraReferencia = producto.precioCompra,
                diasAlerta = producto.diasAlertaVencimiento
            )
        ) {
            return ResultadoCarrito.Error(
                "El lote '${lote.numero}' no se puede vender (vencido, retirado, bloqueado o sin costo)."
            )
        }

        val itemViejo = lista[indexActual]
        if (itemViejo.loteSugerido.equals(lote.numero, ignoreCase = true)) {
            return ResultadoCarrito.Exito(carritoActual)
        }

        lista[indexActual] = itemViejo.copy(
            loteSugerido = lote.numero,
            loteVencimientoSugerido = lote.vencimiento
        )

        return ResultadoCarrito.Exito(
            nuevoCarrito = lista,
            mensajeAlerta = "Lote de dispensación: ${lote.numero} (vence ${lote.vencimiento})."
        )
    }
}
