package com.app.administradorfarmadon.inventario.barridovencidos.logica

import com.app.administradorfarmadon.inventario.barridovencidos.modelo.DestinoBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.GrupoBarrido
import com.app.administradorfarmadon.inventario.barridovencidos.modelo.LineaBarridoVencido
import com.app.administradorfarmadon.inventario.compartido.logica.CompensacionProveedor
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.EstadoVencimientoLote
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.logica.ProductoParser
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct

/**
 * Arma las líneas del barrido desde el catálogo vivo de la sede.
 *
 * Mismas reglas que ya mandan hoy: un lote entra solo si está **vencido**
 * (fecha válida en pasado), con existencia física total > 0. Las fechas
 * ilegibles o sin fecha no son vencidos: van por «Corregir lote», como hoy.
 */
object BarridoVencidosCalculadora {

    fun construirLineas(productos: List<PharmProduct>): List<LineaBarridoVencido> =
        productos
            .filter { it.activo }
            .flatMap { producto ->
                producto.lotes
                    .filter { lote ->
                        val total = lote.cantidad.coerceAtLeast(0.0) +
                            lote.cantidadBloqueada.coerceAtLeast(0.0)
                        total > 0.001 &&
                            FechaVencimientoHelper.clasificarLote(lote.vencimiento) ==
                            EstadoVencimientoLote.VENCIDO
                    }
                    .map { lote ->
                        LineaBarridoVencido(
                            idUnica = "${producto.id}|${lote.claveIdentidad}",
                            productoId = producto.id,
                            productoNombre = producto.name,
                            empaque = producto.empaque,
                            loteNumero = lote.numero,
                            vencimiento = lote.vencimiento,
                            cantidadDisponible = lote.cantidad.coerceAtLeast(0.0),
                            cantidadBloqueada = lote.cantidadBloqueada.coerceAtLeast(0.0),
                            costoUnitario = CostoRealLote.costoUnitario(lote),
                            proveedorNombre = lote.proveedorNombre.ifBlank { producto.proveedor },
                            proveedorId = lote.proveedorId.ifBlank { producto.proveedorId },
                            nroFactura = lote.nroFactura,
                            condicionPago = lote.condicionPago,
                            fechaVencimientoPago = lote.fechaVencimientoPago,
                            esMuestra = lote.noValorizado,
                            lote = lote
                        )
                    }
            }
            .sortedWith(
                compareBy<LineaBarridoVencido> { it.proveedorEtiqueta.lowercase() }
                    .thenByDescending { it.valorTotal }
            )

    /** Conteo liviano para el botón de entrada, sin construir líneas. */
    fun contarLotesVencidos(productos: List<PharmProduct>): Int =
        productos
            .filter { it.activo }
            .sumOf { producto ->
                producto.lotes.count { lote ->
                    val total = lote.cantidad.coerceAtLeast(0.0) +
                        lote.cantidadBloqueada.coerceAtLeast(0.0)
                    total > 0.001 &&
                        FechaVencimientoHelper.clasificarLote(lote.vencimiento) ==
                        EstadoVencimientoLote.VENCIDO
                }
            }

    fun grupos(lineas: List<LineaBarridoVencido>): List<GrupoBarrido> =
        lineas
            .groupBy { it.proveedorEtiqueta }
            .entries
            .map { (proveedor, grupo) ->
                GrupoBarrido(
                    proveedor = proveedor,
                    cantidadLotes = grupo.size,
                    valorTotal = grupo.sumOf { it.valorTotal }
                )
            }
            .sortedByDescending { it.valorTotal }

    /**
     * Misma elegibilidad que ya usa la ficha para ofrecer devolución:
     * proveedor real en el lote/producto o factura formal de compra.
     */
    fun puedeDevolverProveedor(linea: LineaBarridoVencido): Boolean {
        if (linea.esMuestra) return false
        val nombreReal = linea.proveedorNombre.isNotBlank() &&
            !linea.proveedorNombre.equals("Sin Proveedor", ignoreCase = true) &&
            !linea.proveedorNombre.equals("Sin proveedor identificado", ignoreCase = true) &&
            !linea.proveedorNombre.equals("Sin especificar", ignoreCase = true)
        return linea.proveedorId.isNotBlank() || nombreReal ||
            ProductoParser.esFacturaFormal(linea.nroFactura)
    }

    /**
     * Razón en lenguaje de persona por la que esta línea no puede ir al
     * destino en masa; `null` = sí puede. Lo que no calza en el barrido se
     * resuelve uno por uno desde la ficha, como hoy.
     */
    fun motivoNoElegible(linea: LineaBarridoVencido, destino: DestinoBarrido): String? =
        when (destino) {
            DestinoBarrido.DAR_DE_BAJA ->
                if (linea.esMuestra) {
                    "Es muestra: se descarta desde su ficha, no como baja con costo."
                } else {
                    null
                }

            DestinoBarrido.DEVOLVER_PROVEEDOR -> when {
                linea.esMuestra ->
                    "Es muestra: vuelve al laboratorio desde su ficha."
                !puedeDevolverProveedor(linea) ->
                    "Sin proveedor o factura para reclamar."
                else -> null
            }

            DestinoBarrido.CUARENTENA ->
                if (linea.cantidadDisponible <= 0.001) {
                    "Ya está todo en cuarentena."
                } else {
                    null
                }

            DestinoBarrido.UNO_POR_UNO -> null
        }

    /**
     * Etiqueta corta de cada cierre comercial, la misma palabra en pantalla,
     * resultado y Excel: cada compensación es una decisión distinta y no se
     * pueden mezclar sus nombres.
     */
    fun etiquetaCompensacion(compensacion: CompensacionProveedor): String = when (compensacion) {
        CompensacionProveedor.NOTA_CREDITO -> "Nota de crédito"
        CompensacionProveedor.CANJE -> "Reposición"
        CompensacionProveedor.REEMBOLSO -> "Reembolso"
        CompensacionProveedor.SIN_COMPENSACION -> "Sin compensación"
    }

    private fun tieneProveedorReal(linea: LineaBarridoVencido): Boolean {
        val nombre = linea.proveedorNombre.trim()
        return linea.proveedorId.isNotBlank() || (
            nombre.isNotBlank() &&
                !nombre.equals("Sin Proveedor", ignoreCase = true) &&
                !nombre.equals("Sin proveedor identificado", ignoreCase = true) &&
                !nombre.equals("Sin especificar", ignoreCase = true) &&
                !nombre.equals("N/A", ignoreCase = true)
            )
    }

    /**
     * Disponibilidad de UN cierre comercial para esta línea, con las mismas
     * reglas que la ficha del lote: la nota de crédito exige proveedor real,
     * factura formal y costo; el reembolso exige proveedor real y costo; la
     * reposición y asumir la pérdida exigen proveedor real. `null` = sí está
     * disponible; el texto explica en una línea por qué no.
     */
    fun motivoCompensacionNoDisponible(
        linea: LineaBarridoVencido,
        compensacion: CompensacionProveedor
    ): String? {
        if (!tieneProveedorReal(linea)) {
            return "Sin proveedor registrado para reclamar."
        }
        return when (compensacion) {
            CompensacionProveedor.NOTA_CREDITO -> when {
                !ProductoParser.esFacturaFormal(linea.nroFactura) ->
                    "Ingresó sin factura formal; la nota de crédito necesita la factura de compra."
                linea.costoUnitario <= 0.0 ->
                    "Sin costo de compra registrado para descontar."
                else -> null
            }

            CompensacionProveedor.REEMBOLSO ->
                if (linea.costoUnitario <= 0.0) {
                    "Sin costo registrado para reembolsar."
                } else {
                    null
                }

            CompensacionProveedor.CANJE,
            CompensacionProveedor.SIN_COMPENSACION -> null
        }
    }

    /** Primera razón por la que el cierre elegido no sirve para todo el lote seleccionado. */
    fun motivoCompensacionNoDisponiblePara(
        lineas: List<LineaBarridoVencido>,
        compensacion: CompensacionProveedor
    ): String? = lineas.firstNotNullOfOrNull { motivoCompensacionNoDisponible(it, compensacion) }
}
