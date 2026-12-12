package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.compras.modelo.ItemPedidoCompra
import com.app.administradorfarmadon.compras.modelo.SeleccionPresentacionCarrito
import com.app.administradorfarmadon.inventario.compartido.modelo.CostoCompraPresentacion
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PresentacionResumen
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Reglas únicas de presentación para una línea de compra (R13 / R25).
 *
 * La verdad del stock no cambia: el lote y el inventario siguen en la unidad
 * física del estante. Esta pieza solo traduce el empaque que la persona elige
 * a su contenido, su costo estimado y su texto visible, para que el pedido, la
 * recepción, la factura y el historial hablen del mismo empaque.
 */
object PresentacionCompraHelper {

    /**
     * Presentación viva del catálogo que corresponde a la selección.
     * Se busca por id y, si la ficha es antigua, por nombre.
     */
    fun presentacionSeleccionada(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): PresentacionResumen? {
        if (seleccion == null) {
            return producto.presentacionesCompra().maxByOrNull { it.unidades }
                ?: producto.presentacionesCompra().firstOrNull()
        }
        val nombreLimpio = CalculoFinancieroFactura.nombrePresentacionVisible(seleccion.nombre)
        return producto.presentacionesCompra().firstOrNull {
            it.id.isNotBlank() && it.id == seleccion.presentacionId
        } ?: producto.presentacionesCompra().firstOrNull {
            it.nombre.trim().equals(seleccion.nombre.trim(), ignoreCase = true) ||
                CalculoFinancieroFactura.nombrePresentacionVisible(it.nombre)
                    .equals(nombreLimpio, ignoreCase = true)
        } ?: producto.presentacionesCompra().maxByOrNull { it.unidades }
    }

    /** ¿Esta presentación es la que la línea está usando ahora? */
    fun esPresentacionActiva(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?,
        presentacion: PresentacionResumen
    ): Boolean {
        val activa = presentacionSeleccionada(producto, seleccion)
            ?: producto.presentacionesCompra().maxByOrNull { it.unidades }
            ?: return false
        if (activa.id.isNotBlank() && presentacion.id.isNotBlank()) {
            return activa.id == presentacion.id
        }
        return activa.nombre.trim().equals(presentacion.nombre.trim(), ignoreCase = true)
    }

    /** Clave única del costo recordado: proveedor + presentación. */
    fun claveCosto(
        proveedorRef: String,
        presentacionId: String,
        presentacionNombre: String
    ): String {
        val prov = proveedorRef.trim()
        val pres = presentacionId.trim().ifBlank {
            CalculoFinancieroFactura.nombrePresentacionVisible(presentacionNombre).trim()
        }
        return "$prov|$pres"
    }

    /**
     * Último costo real de esta presentación con este proveedor, si existe.
     * Es la verdad de la última factura, no una deducción.
     */
    fun costoRecordado(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): CostoCompraPresentacion? {
        val viva = presentacionSeleccionada(producto, seleccion)
        return costoRecordado(
            producto = producto,
            presentacionId = viva?.id ?: seleccion?.presentacionId.orEmpty(),
            presentacionNombre = viva?.nombre ?: seleccion?.nombre.orEmpty()
        )
    }

    /** Variante por id/nombre para la recepción, que ya tiene la presentación y el proveedor resueltos. */
    fun costoRecordado(
        producto: PharmProduct,
        presentacionId: String,
        presentacionNombre: String,
        proveedorPreferido: String = ""
    ): CostoCompraPresentacion? {
        val mapa = producto.costosCompraPresentacion
        if (mapa.isEmpty()) return null
        val candidatosProv = listOf(
            proveedorPreferido.trim(),
            producto.proveedorId.trim(),
            producto.proveedor.trim()
        ).filter { it.isNotBlank() }.distinct()
        for (prov in candidatosProv) {
            mapa[claveCosto(prov, presentacionId, presentacionNombre)]?.let { return it }
            if (presentacionId.isNotBlank()) {
                mapa[claveCosto(prov, "", presentacionNombre)]?.let { return it }
            }
        }
        return null
    }

    /** Fecha legible del último costo real, o vacío si esta presentación es nueva. */
    fun fechaCostoRecordado(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): String = costoRecordado(producto, seleccion)?.fechaLegible.orEmpty()

    /** true cuando el precio viene de una factura real; false cuando es una referencia. */
    fun esCostoRecordado(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): Boolean = (costoRecordado(producto, seleccion)?.costo ?: 0.0) > 0.0

    /** Contenido de la presentación mayor: la unidad física del estante. */
    fun factorInventario(producto: PharmProduct): Double =
        producto.presentacionesCompra()
            .maxOfOrNull { it.unidades.toDouble() }
            ?.coerceAtLeast(1.0)
            ?: 1.0

    /** Contenido de una unidad de la presentación elegida, en unidad base. */
    fun factorSeleccionado(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): Double {
        val viva = presentacionSeleccionada(producto, seleccion)
        val factor = viva?.unidades?.toDouble()
            ?: seleccion?.factorContenido?.takeIf { it > 0.0 }
            ?: factorInventario(producto)
        return factor.coerceAtLeast(1.0)
    }

    /**
     * Costo estimado de UNA unidad de la presentación elegida.
     *
     * El costo del producto está expresado en la presentación mayor (la unidad
     * física del estante). Si se pide una presentación menor, se prorratea por
     * contenido; el costo REAL se confirma en la recepción, que siempre manda.
     */
    fun costoUnitario(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): Double {
        val recordado = costoRecordado(producto, seleccion)
        if (recordado != null && recordado.costo > 0.0) {
            return redondear2(recordado.costo)
        }
        val factorInv = factorInventario(producto)
        val factorSel = factorSeleccionado(producto, seleccion)
        val costo = if (abs(factorSel - factorInv) < 0.0001) {
            producto.purchasePrice
        } else {
            producto.purchasePrice * (factorSel / factorInv)
        }
        return redondear2(costo.coerceAtLeast(0.0))
    }

    /** Variante por id/nombre para la recepción al cambiar de presentación. */
    fun costoUnitario(
        producto: PharmProduct,
        presentacionId: String,
        presentacionNombre: String
    ): Double {
        val recordado = costoRecordado(producto, presentacionId, presentacionNombre)
        if (recordado != null && recordado.costo > 0.0) {
            return redondear2(recordado.costo)
        }
        val viva = producto.presentacionesCompra().firstOrNull {
            it.id.isNotBlank() && it.id == presentacionId
        } ?: producto.presentacionesCompra().firstOrNull {
            it.nombre.trim().equals(presentacionNombre.trim(), ignoreCase = true)
        }
        val factorInv = factorInventario(producto)
        val factorSel = viva?.unidades?.toDouble()?.coerceAtLeast(1.0) ?: factorInv
        val costo = if (abs(factorSel - factorInv) < 0.0001) {
            producto.purchasePrice
        } else {
            producto.purchasePrice * (factorSel / factorInv)
        }
        return redondear2(costo.coerceAtLeast(0.0))
    }

    /** Nombre visible del empaque elegido; cae al empaque del producto si no hay selección. */
    fun nombreVisible(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): String {
        val viva = presentacionSeleccionada(producto, seleccion)
        val crudo = viva?.nombre?.trim()?.takeIf { it.isNotBlank() }
            ?: seleccion?.nombre?.trim()?.takeIf { it.isNotBlank() }
            ?: producto.empaque.trim().takeIf { it.isNotBlank() }
            ?: producto.presentation.trim().takeIf { it.isNotBlank() }
            ?: "Und"
        return CalculoFinancieroFactura.nombrePresentacionVisible(crudo)
    }

    /** Unidad del contenido de la presentación elegida. */
    fun unidadContenido(
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): String {
        val viva = presentacionSeleccionada(producto, seleccion)
        return viva?.unidadMedida?.trim()?.takeIf { it.isNotBlank() }
            ?: seleccion?.unidadContenido?.trim()?.takeIf { it.isNotBlank() }
            ?: producto.contentUnit.trim().takeIf { it.isNotBlank() }
            ?: "und"
    }

    /** Foto nombre visible → contenido de todas las presentaciones del producto. */
    fun mapaContenidos(producto: PharmProduct): Map<String, Double> =
        producto.presentacionesCompra()
            .filter { it.nombre.isNotBlank() && it.unidades > 0 }
            .associate {
                CalculoFinancieroFactura.nombrePresentacionVisible(it.nombre) to it.unidades.toDouble()
            }

    /** Convierte una presentación viva del catálogo en la selección persistible. */
    fun seleccionDesdePresentacion(
        producto: PharmProduct,
        presentacion: PresentacionResumen
    ): SeleccionPresentacionCarrito = SeleccionPresentacionCarrito(
        presentacionId = presentacion.id,
        nombre = presentacion.nombre,
        factorContenido = presentacion.unidades.toDouble().coerceAtLeast(1.0),
        unidadContenido = presentacion.unidadMedida.ifBlank { producto.contentUnit },
        contenidoPresentaciones = mapaContenidos(producto)
    )

    /** Selección por defecto: la presentación mayor, que es la unidad del estante. */
    fun seleccionPorDefecto(producto: PharmProduct): SeleccionPresentacionCarrito? =
        producto.presentacionesCompra().maxByOrNull { it.unidades }
            ?.let { seleccionDesdePresentacion(producto, it) }

    /**
     * Construye la línea de pedido con la presentación elegida y su contenido.
     * Nunca inventa una presentación: si no hay selección, usa el empaque vivo.
     */
    fun construirItemPedido(
        producto: PharmProduct,
        cantidad: Int,
        seleccion: SeleccionPresentacionCarrito?
    ): ItemPedidoCompra {
        val viva = presentacionSeleccionada(producto, seleccion)
        val factor = factorSeleccionado(producto, seleccion)
        return ItemPedidoCompra(
            productoId = producto.id,
            productoNombre = producto.name,
            presentacion = nombreVisible(producto, seleccion),
            presentacionId = viva?.id ?: seleccion?.presentacionId.orEmpty(),
            factorContenido = factor,
            unidadContenido = unidadContenido(producto, seleccion),
            contenidoPresentaciones = mapaContenidos(producto),
            categoria = producto.category,
            codigo = producto.code,
            precioCompra = costoUnitario(producto, seleccion),
            cantidad = cantidad
        )
    }

    /**
     * Texto corto de equivalencia para la persona: "2 Blísters = 20 tabletas".
     * Devuelve null cuando la presentación es la unidad base (no aporta nada).
     */
    fun textoEquivalencia(
        cantidad: Int,
        producto: PharmProduct,
        seleccion: SeleccionPresentacionCarrito?
    ): String? {
        val factor = factorSeleccionado(producto, seleccion)
        if (factor <= 1.0001 || cantidad <= 0) return null
        val nombre = nombreVisible(producto, seleccion)
        val unidad = unidadContenido(producto, seleccion)
        val total = formatearCantidad(cantidad.toDouble() * factor)
        val plural = if (cantidad == 1) nombre else pluralizarEmpaque(nombre)
        return "$cantidad $plural = $total $unidad"
    }

    /** Formato humano sin ceros de relleno: 20, 0.2, 1.5. */
    fun formatearCantidad(valor: Double): String {
        val redondeado = round(valor * 1_000_000.0) / 1_000_000.0
        return if (abs(redondeado - round(redondeado)) < 0.0001) {
            round(redondeado).toLong().toString()
        } else {
            String.format(Locale.US, "%.3f", redondeado).trimEnd('0').trimEnd('.')
        }
    }

    /** Plural castellano mínimo para empaques de compra. */
    fun pluralizarEmpaque(nombre: String): String {
        val limpio = nombre.trim()
        if (limpio.isEmpty()) return "unidades"
        return when {
            limpio.endsWith("s", ignoreCase = true) -> limpio
            limpio.endsWith("l", ignoreCase = true) ||
                limpio.endsWith("r", ignoreCase = true) ||
                limpio.endsWith("n", ignoreCase = true) ||
                limpio.endsWith("d", ignoreCase = true) ||
                limpio.endsWith("j", ignoreCase = true) -> "${limpio}es"
            else -> "${limpio}s"
        }
    }

    private fun redondear2(valor: Double): Double =
        round(valor * 100.0) / 100.0
}

/**
 * Presentaciones que se pueden comprar o vender.
 *
 * Un nivel de solo conteo describe el estante, no un formato comercial:
 * ofrecerlo en un pedido o una factura inventaría un empaque que no existe.
 */
private fun PharmProduct.presentacionesCompra(): List<PresentacionResumen> =
    presentaciones.filter { !it.esSoloConteo }
