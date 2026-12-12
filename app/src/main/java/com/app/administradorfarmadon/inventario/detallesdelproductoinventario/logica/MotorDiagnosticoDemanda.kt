package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.FormatoCantidadInventario
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.modelo.MovimientoInventario
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class VeredictoDemanda {
    CONVIENE_PEDIR,
    NO_HACE_FALTA_PEDIR,
    LENTO_O_RIESGO_VENCIMIENTO,
    MARGEN_BAJO
}

enum class OrigenProductoDemanda {
    PROVEEDOR_ASIGNADO,
    PROVEEDOR_EN_HISTORIAL,
    CARGA_MANUAL_SIN_PROVEEDOR,
    SIN_HISTORIAL
}

/**
 * Diagnóstico puro de demanda, rentabilidad y reposición basado únicamente en datos
 * reales medidos del producto (cero números inventados o maquillados).
 */
data class DiagnosticoDemandaReal(
    val veredicto: VeredictoDemanda,
    val cantidadSugerida: Int,
    val velocidadDiariaReal: Double,
    val diasCoberturaActual: Int?,
    val diasEntregaReales: Int?,
    val diasFrecuenciaCompras: Int?,
    val margenRealPorcentaje: Double?,
    val gananciaNeta30d: Double,
    val capitalInmovilizado: Double,
    val ultimoCostoReal: Double?,
    val tieneCostoReal: Boolean,
    val unidadesRiesgoVencimiento: Double,
    val proveedorId: String,
    val proveedorNombre: String,
    val proveedorDetectadoId: String,
    val proveedorDetectadoNombre: String,
    val origenProducto: OrigenProductoDemanda,
    val origenResumen: String,
    val titularLocal: String,
    val detalleLocal: String,
    val preguntaAccionLocal: String
)

object MotorDiagnosticoDemanda {

    fun evaluar(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion?,
        movimientos: List<MovimientoInventario>
    ): DiagnosticoDemandaReal {
        val stock = producto.stockVendible.coerceAtLeast(0.0)
        val velocidad = maxOf(
            resumen.demandaDiariaAdaptativa,
            resumen.totalConsumoFisico30Dias / 30.0
        ).coerceAtLeast(0.0)

        val diasCobertura = if (velocidad > 0.001) {
            (stock / velocidad).roundToInt().coerceAtLeast(0)
        } else null

        val comprasReales = movimientos
            .filter {
                val t = it.tipo.uppercase()
                (t.contains("COMPRA") || t == "ENTRADA" || t == "INGRESO_COMPRA") && it.fechaMs > 0L
            }
            .sortedBy { it.fechaMs }

        val diasFrecuenciaCompras = if (comprasReales.size >= 2) {
            comprasReales.zipWithNext { a, b ->
                ((b.fechaMs - a.fechaMs) / 86_400_000.0).coerceAtLeast(1.0)
            }.average().roundToInt().coerceAtLeast(1)
        } else null

        val diasEntregaReales = ritmo?.tiempoReposicionDias

        val metricas = resumen.metricasFinancieras
        val margenReal = if (!metricas.costoPorDefinir && metricas.precioCompra > 0.001) {
            metricas.margenPorcentaje
        } else null

        val ultimoCosto = (
            CostoRealLote.calcularCostoReferenciaProducto(producto.lotes.values.toList())
                .takeIf { it > 0.0 }
                ?: producto.precioCompra.takeIf { it > 0.0 }
            )
        val tieneCostoReal = ultimoCosto != null && ultimoCosto > 0.0

        val proveedorAsignadoId = ProveedorHabitualProducto.resolver(producto)
        val proveedorAsignadoNombre = producto.proveedorBaseNombre.trim()

        // Trazabilidad real de origen: revisa si algún lote trajo proveedor o si entró manual.
        val loteConProveedor = producto.lotes.values
            .filter { it.proveedorId.isNotBlank() || it.proveedorNombre.isNotBlank() }
            .maxByOrNull { it.createdAt.ifBlank { it.fecha } }
        val proveedorDetectadoId = proveedorAsignadoId.ifBlank { loteConProveedor?.proveedorId.orEmpty() }
        val proveedorDetectadoNombre = proveedorAsignadoNombre.ifBlank { loteConProveedor?.proveedorNombre?.trim().orEmpty() }

        val huboIngresoManual = producto.lotes.values.any {
            it.origen.equals("INGRESO_DIRECTO", ignoreCase = true)
        } || movimientos.any {
            val t = it.tipo.uppercase()
            t.contains("INICIAL") || t.contains("MANUAL") || t.contains("AJUSTE") || t == "ENTRADA"
        }

        val origenProducto = when {
            proveedorAsignadoId.isNotBlank() -> OrigenProductoDemanda.PROVEEDOR_ASIGNADO
            proveedorDetectadoNombre.isNotBlank() || proveedorDetectadoId.isNotBlank() ->
                OrigenProductoDemanda.PROVEEDOR_EN_HISTORIAL
            huboIngresoManual || producto.lotes.isNotEmpty() || movimientos.isNotEmpty() ->
                OrigenProductoDemanda.CARGA_MANUAL_SIN_PROVEEDOR
            else -> OrigenProductoDemanda.SIN_HISTORIAL
        }

        val origenResumen = when (origenProducto) {
            OrigenProductoDemanda.PROVEEDOR_ASIGNADO ->
                "Proveedor habitual: ${proveedorAsignadoNombre.ifBlank { "asignado" }}"
            OrigenProductoDemanda.PROVEEDOR_EN_HISTORIAL ->
                "Historial de lote con ${proveedorDetectadoNombre.ifBlank { "proveedor anterior" }} (sin asignar en ficha)"
            OrigenProductoDemanda.CARGA_MANUAL_SIN_PROVEEDOR ->
                if (tieneCostoReal) "Ingresó manualmente sin proveedor"
                else "Ingresó manualmente sin proveedor ni costo registrado"
            OrigenProductoDemanda.SIN_HISTORIAL ->
                "Producto sin proveedor ni compras previas registradas"
        }

        val riesgoVencimiento = resumen.totalUnidadesRiesgoVencimiento.coerceAtLeast(0.0)
        val minimo = producto.stockMinimoBase.coerceAtLeast(0.0)
        val enMinimoOBajo = minimo > 0.0 && stock <= minimo + 0.001
        val agotadoConVentas = stock <= 0.001 && resumen.ventasNetas30Dias > 0

        val ventanaRealObjetivoDias = diasEntregaReales ?: diasFrecuenciaCompras
        val coberturaCorta = diasCobertura != null && ventanaRealObjetivoDias != null &&
            diasCobertura <= ventanaRealObjetivoDias

        val veredicto = when {
            riesgoVencimiento > 0.001 -> VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO
            margenReal != null && margenReal < 10.0 && resumen.ventasNetas30Dias > 0 -> VeredictoDemanda.MARGEN_BAJO
            producto.activo && (agotadoConVentas || enMinimoOBajo || coberturaCorta) -> VeredictoDemanda.CONVIENE_PEDIR
            diasCobertura != null && diasCobertura > 90 && stock > 0.001 -> VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO
            stock > 0.001 && resumen.ventasNetas30Dias == 0 -> VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO
            else -> VeredictoDemanda.NO_HACE_FALTA_PEDIR
        }

        val cantidadSugerida = if (veredicto == VeredictoDemanda.CONVIENE_PEDIR) {
            val objetivoPorRitmo = if (ventanaRealObjetivoDias != null && velocidad > 0.001) {
                ceil(velocidad * ventanaRealObjetivoDias).toInt()
            } else {
                0
            }
            val faltanteMinimo = if (minimo > stock) ceil(minimo - stock).toInt() else 0
            maxOf(1, faltanteMinimo, objetivoPorRitmo)
        } else 0

        val unidadSing = producto.inventarioPerfilUnidadSingular
            .ifBlank { producto.empaque }
            .ifBlank { producto.unidadBase }
            .ifBlank { "unidad" }
            .trim()
            .lowercase()
        val unidadPlur = FormatoCantidadInventario.pluralizarUnidad(unidadSing).lowercase()
        fun fmt(n: Int) = "$n ${if (n == 1) unidadSing else unidadPlur}"

        val (titular, detalle) = when (veredicto) {
            VeredictoDemanda.CONVIENE_PEDIR -> {
                val base = if (agotadoConVentas) {
                    "No te queda stock y este producto se está vendiendo."
                } else {
                    "Conviene preparar pedido de ${fmt(cantidadSugerida)}."
                }
                val expl = buildList {
                    val vendidasMes = resumen.totalConsumoFisico30Dias.roundToInt()
                    if (vendidasMes > 0) add("Vendiste ${fmt(vendidasMes)} en el último mes")
                    if (diasCobertura != null) add("lo actual alcanza ~${diasCobertura} días")
                    if (margenReal != null) add("deja ${margenReal.roundToInt()}% de margen")
                }.joinToString(" · ").ifBlank { "Listo para cargar al carrito del proveedor." }
                base to expl
            }
            VeredictoDemanda.MARGEN_BAJO -> {
                val pct = margenReal?.roundToInt() ?: 0
                "Margen muy bajo ($pct%): revisa precio antes de recomprar." to
                    "Se vende, pero deja poca ganancia frente al costo real de compra."
            }
            VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO -> {
                if (riesgoVencimiento > 0.001) {
                    "No conviene pedir más: tienes stock próximo a vencer." to
                        "Prioriza vender o rotar las existencias actuales antes de volver a comprar."
                } else {
                    "Movimiento lento: no compres de más." to
                        "Con lo que ya tienes en tienda cubres bastante tiempo sin gastar dinero extra."
                }
            }
            VeredictoDemanda.NO_HACE_FALTA_PEDIR -> {
                "No hace falta pedir todavía." to
                    (diasCobertura?.let { "Tienes stock suficiente para unos $it días al ritmo actual." }
                        ?: "No hay urgencia de compra con los datos actuales.")
            }
        }

        val preguntaAccion = when (veredicto) {
            VeredictoDemanda.CONVIENE_PEDIR -> when {
                proveedorAsignadoId.isNotBlank() -> {
                    val nom = proveedorAsignadoNombre.ifBlank { "tu proveedor" }
                    "¿Quieres que arme el pedido de ${fmt(cantidadSugerida)} con $nom?"
                }
                proveedorDetectadoNombre.isNotBlank() ->
                    "Encontré compras previas con $proveedorDetectadoNombre. ¿Lo asigno y armo el pedido de ${fmt(cantidadSugerida)}?"
                else ->
                    "¿Quieres elegir un proveedor para que arme el pedido de ${fmt(cantidadSugerida)}?"
            }
            VeredictoDemanda.MARGEN_BAJO ->
                "Conviene revisar el precio de venta o el costo antes de volver a pedir."
            VeredictoDemanda.LENTO_O_RIESGO_VENCIMIENTO ->
                "Prioriza rotar el stock actual antes de hacer otro pedido."
            VeredictoDemanda.NO_HACE_FALTA_PEDIR ->
                "No hace falta pedir ahora; te avisaremos cuando baje."
        }

        return DiagnosticoDemandaReal(
            veredicto = veredicto,
            cantidadSugerida = cantidadSugerida,
            velocidadDiariaReal = velocidad,
            diasCoberturaActual = diasCobertura,
            diasEntregaReales = diasEntregaReales,
            diasFrecuenciaCompras = diasFrecuenciaCompras,
            margenRealPorcentaje = margenReal,
            gananciaNeta30d = metricas.gananciaGenerada30Dias,
            capitalInmovilizado = metricas.capitalInmovilizadoStock,
            ultimoCostoReal = ultimoCosto,
            tieneCostoReal = tieneCostoReal,
            unidadesRiesgoVencimiento = riesgoVencimiento,
            proveedorId = proveedorAsignadoId,
            proveedorNombre = proveedorAsignadoNombre,
            proveedorDetectadoId = proveedorDetectadoId,
            proveedorDetectadoNombre = proveedorDetectadoNombre,
            origenProducto = origenProducto,
            origenResumen = origenResumen,
            titularLocal = titular,
            detalleLocal = detalle,
            preguntaAccionLocal = preguntaAccion
        )
    }
}
