package com.app.administradorfarmadon.analitica_reportes.inventario.logica

import com.app.administradorfarmadon.analitica_reportes.logica.AnaliticaCalculadora
import com.app.administradorfarmadon.analitica_reportes.modelo.InventarioAnalytics
import com.app.administradorfarmadon.analitica_reportes.modelo.LoteVencimientoKpi
import com.app.administradorfarmadon.analitica_reportes.modelo.ProductoInmovilizadoKpi
import com.app.administradorfarmadon.analitica_reportes.modelo.ProductoQuiebreKpi
import com.app.administradorfarmadon.analitica_reportes.modelo.PrincipioInventarioItem
import com.app.administradorfarmadon.inventario.compartido.logica.FechaVencimientoHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PrincipioActivoProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockFisicoTotalUnidades
import com.app.administradorfarmadon.ventas.compartido.modelo.Venta
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Calculadora pura y determinista para el módulo de Inventario y Stock Crítico (R4, R8, R12).
 */
object CalculadoraInventarioAnalitica {

    data class CostoReferenciaLote(
        val costoUnitario: Double,
        val origen: String,
        val proveedor: String
    )

    private fun parseFechaMs(fechaStr: String): Long {
        if (fechaStr.isBlank()) return 0L
        val formatos = listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm", "dd/MM/yyyy", "yyyy-MM-dd")
        for (f in formatos) {
            try {
                val sdf = SimpleDateFormat(f, Locale.US)
                sdf.isLenient = false
                val d = sdf.parse(fechaStr)
                if (d != null) return d.time
            } catch (_: Exception) {}
        }
        return fechaStr.toLongOrNull() ?: 0L
    }

    fun obtenerCostoReferenciaLote(p: MoldeProductos): CostoReferenciaLote {
        val lotesConCosto = p.lotes.values.filter {
            (it.costoCompraUnitario > 0.0 || it.costoUltimoIngresoUnitario > 0.0) && !it.noValorizado
        }
        if (lotesConCosto.isNotEmpty()) {
            val loteMasReciente = lotesConCosto.maxByOrNull {
                val msCreated = parseFechaMs(it.createdAt)
                if (msCreated > 0L) msCreated else parseFechaMs(it.fecha)
            } ?: lotesConCosto.last()

            val costo = if (loteMasReciente.costoCompraUnitario > 0.0) {
                loteMasReciente.costoCompraUnitario
            } else {
                loteMasReciente.costoUltimoIngresoUnitario
            }

            val origen = when {
                loteMasReciente.nroFactura.isNotBlank() -> "Fact. ${loteMasReciente.nroFactura}"
                loteMasReciente.numero.isNotBlank() -> "Lote ${loteMasReciente.numero}"
                else -> "Lote reciente"
            }
            val prov = loteMasReciente.proveedorNombre.ifBlank { p.proveedorBaseNombre }
            return CostoReferenciaLote(AnaliticaCalculadora.redondear2(costo), origen, prov)
        }

        val costoBase = p.precioCompra.coerceAtLeast(0.0)
        val origen = if (costoBase > 0.0) "Ficha de catálogo" else "Sin costo registrado"
        return CostoReferenciaLote(AnaliticaCalculadora.redondear2(costoBase), origen, p.proveedorBaseNombre)
    }

    fun obtenerRepresentacionUnidad(p: MoldeProductos, plural: Boolean = false): String {
        val pres = p.presentaciones.firstOrNull()
        val singular = p.inventarioPerfilUnidadSingular.trim()
            .ifBlank { p.empaque.trim() }
            .ifBlank { p.unidadBase.trim() }
            .ifBlank { pres?.empaque?.trim().orEmpty() }
            .ifBlank { pres?.unidadMedida?.trim().orEmpty() }
            .ifBlank { "Unidad" }

        if (!plural) return singular

        val pl = p.inventarioPerfilUnidadPlural.trim()
        if (pl.isNotBlank()) return pl

        val lower = singular.lowercase()
        return when {
            lower.endsWith("a") || lower.endsWith("e") || lower.endsWith("i") || lower.endsWith("o") || lower.endsWith("u") -> "${singular}s"
            lower.endsWith("l") || lower.endsWith("r") || lower.endsWith("n") || lower.endsWith("d") || lower.endsWith("j") -> "${singular}es"
            lower.endsWith("z") -> "${singular.dropLast(1)}ces"
            else -> "${singular}s"
        }
    }

    fun calcularInventario(
        productos: List<MoldeProductos>,
        ventasPeriodo: Collection<Venta>,
        ventas30d: Collection<Venta> = ventasPeriodo,
        ahoraMs: Long = 0L,
        inicioPeriodoMs: Long = 0L,
        finPeriodoMs: Long = 0L
    ): InventarioAnalytics {
        var valorTotal = 0.0
        var totalUnidadesVendibles = 0.0
        val quiebresNombres = mutableListOf<String>()
        val detalleQuiebres = mutableListOf<ProductoQuiebreKpi>()
        var capitalRiesgoQuiebre = 0.0
        var capitalPedidoMinimoCompleto = 0.0
        var porVencerCount = 0
        var productosSinCostoCount = 0

        val duracionMs = if (finPeriodoMs > inicioPeriodoMs) finPeriodoMs - inicioPeriodoMs else 30 * 24 * 3600 * 1000L
        val diasPeriodo = (duracionMs / (24 * 3600 * 1000.0)).coerceAtLeast(1.0)
        val diasEvaluadosVelocidad = maxOf(diasPeriodo, 30.0)

        // Mapeo de unidades FÍSICAS vendidas por producto en los últimos 30 días
        val unidadesVendidasFisicas30dMap = mutableMapOf<String, Double>()
        for (v in ventas30d) {
            if (v.estado == Venta.ESTADO_ANULADA) continue
            for (item in v.items) {
                val idP = item.productoId.trim()
                if (idP.isNotBlank()) {
                    val factor = if (item.unidadesPorPresentacion > 0.0) item.unidadesPorPresentacion else 1.0
                    val cantEfectiva = (item.cantidad - item.cantidadDevuelta).coerceAtLeast(0)
                    val fisicas = cantEfectiva * factor
                    unidadesVendidasFisicas30dMap[idP] = (unidadesVendidasFisicas30dMap[idP] ?: 0.0) + fisicas
                }
            }
        }

        // Productos con ventas netas > 0 en el PERÍODO SELECCIONADO en pantalla (excluye anuladas y devueltas al 100%)
        val productosVendidosIds = mutableSetOf<String>()
        for (v in ventasPeriodo) {
            if (v.estado == Venta.ESTADO_ANULADA || v.estado == Venta.ESTADO_DEVOLUCION_TOTAL) continue
            for (item in v.items) {
                val cantNeta = (item.cantidad - item.cantidadDevuelta).coerceAtLeast(0)
                if (cantNeta <= 0) continue
                val idP = item.productoId.trim()
                if (idP.isNotBlank()) {
                    productosVendidosIds.add(idP)
                }
            }
        }

        val inmovilizadosNombres = mutableListOf<String>()
        val detalleInmovilizados = mutableListOf<ProductoInmovilizadoKpi>()
        var valorInmovilizado = 0.0

        val detalleVencidosYa = mutableListOf<LoteVencimientoKpi>()
        val detalleVencimientos30d = mutableListOf<LoteVencimientoKpi>()
        val detalleVencimientos90d = mutableListOf<LoteVencimientoKpi>()
        var dineroPerdidoVencidosTotal = 0.0
        var dineroRiesgoVencimiento30dTotal = 0.0
        var dineroRiesgoVencimiento31a90dTotal = 0.0
        // Reporte por principio: el capital de una ficha con varios componentes
        // se reparte entre ellos para no contarlo dos veces.
        val acumuladoPrincipios = mutableMapOf<String, AcumuladoPrincipio>()

        for (p in productos) {
            val esEliminado = p.categoriaPrincipal.contains("ELIMINADO", ignoreCase = true) ||
                p.nombre.startsWith("[ELIMINADO]", ignoreCase = true) ||
                p.codigo.startsWith("DEL_", ignoreCase = true) ||
                p.indice.isBlank()
            val esAptoParaVenta = p.activo && !esEliminado

            val stockFisico = p.stockFisicoTotalUnidades
            val stockVendible = p.stockDisponibleFisico
            if (esAptoParaVenta) {
                totalUnidadesVendibles += stockVendible
            }

            // Costo de compra de referencia: último costo de adquisición real (lote más reciente con factura/proveedor)
            val costoRefInfo = obtenerCostoReferenciaLote(p)
            val costoUnitarioRef = costoRefInfo.costoUnitario

            // Auditoría de verdad (R3/R12): detectar existencias físicas sin costo de compra asignado
            if (stockFisico > 0.0 && costoUnitarioRef <= 0.0) {
                productosSinCostoCount++
            }

            // 1. Valorización real del producto lote por lote:
            var valorProd = 0.0
            var stockFisicoReal = 0.0
            var lotesConStockCount = 0

            if (p.lotes.isNotEmpty()) {
                for (lote in p.lotes.values) {
                    val cantLote = (lote.cantidad + lote.cantidadBloqueada).coerceAtLeast(0.0)
                    if (cantLote > 0.0) {
                        stockFisicoReal += cantLote
                        lotesConStockCount++
                        if (!lote.noValorizado) {
                            val cLote = when {
                                lote.costoCompraUnitario > 0.0 -> lote.costoCompraUnitario
                                lote.costoUltimoIngresoUnitario > 0.0 -> lote.costoUltimoIngresoUnitario
                                else -> costoUnitarioRef
                            }
                            valorProd += cantLote * cLote
                        }
                    }
                }
            } else if (stockFisico > 0.0) {
                stockFisicoReal = stockFisico
                valorProd = stockFisico * costoUnitarioRef
                lotesConStockCount = 1
            }
            valorTotal += valorProd

            if (!esEliminado && stockFisicoReal > 0.0) {
                val componentes = p.principiosActivos
                    .ifEmpty { listOf(PrincipioActivoProducto(nombre = p.principioActivo)) }
                    .filter { it.nombre.isNotBlank() }
                val factor = if (componentes.isEmpty()) 0.0 else 1.0 / componentes.size
                for (componente in componentes) {
                    val clave = componente.principioId.ifBlank { componente.nombre.trim().lowercase() }
                    val acumulado = acumuladoPrincipios.getOrPut(clave) {
                        AcumuladoPrincipio(componente.nombre.trim())
                    }
                    acumulado.productos.add(p.indice.ifBlank { p.codigo }.trim())
                    acumulado.unidades += stockFisicoReal * factor
                    acumulado.valor += valorProd * factor
                }
            }

            val pId = p.indice.ifBlank { p.codigo }.trim()
            val pNombre = p.nombre.ifBlank { pId }
            val empaque = p.empaque.ifBlank { p.unidadBase.ifBlank { "Caja" } }
            val unidadSingular = obtenerRepresentacionUnidad(p, plural = false)
            val unidadPlural = obtenerRepresentacionUnidad(p, plural = true)

            val cantVendidaFisicaProd = unidadesVendidasFisicas30dMap[pId] ?: 0.0
            val velocidadDiaria = cantVendidaFisicaProd / diasEvaluadosVelocidad

            // 2. Quiebre contable real de stock:
            val tieneMinimoConfigurado = p.stockMinimoBase > 0.0
            val tieneOperacionReal = costoUnitarioRef > 0.0 || p.lotes.isNotEmpty()
            if (esAptoParaVenta && tieneMinimoConfigurado && tieneOperacionReal && stockVendible <= p.stockMinimoBase) {
                val unidadesFaltantes = (p.stockMinimoBase - stockVendible).coerceAtLeast(0.0)
                if (unidadesFaltantes > 0.0) {
                    val costoRepoFaltante = AnaliticaCalculadora.redondear2(unidadesFaltantes * costoUnitarioRef)
                    val costoPedidoMinimo = AnaliticaCalculadora.redondear2(p.stockMinimoBase * costoUnitarioRef)

                    capitalRiesgoQuiebre += costoRepoFaltante
                    capitalPedidoMinimoCompleto += costoPedidoMinimo
                    quiebresNombres.add(pNombre)

                    detalleQuiebres.add(
                        ProductoQuiebreKpi(
                            nombre = pNombre,
                            empaque = empaque,
                            unidadMedida = unidadSingular,
                            unidadMedidaPlural = unidadPlural,
                            stockActual = stockVendible,
                            stockMinimo = p.stockMinimoBase,
                            costoUnitarioCompra = costoUnitarioRef,
                            unidadesFaltantes = unidadesFaltantes,
                            costoReposicionFaltante = costoRepoFaltante,
                            costoPedidoMinimoCompleto = costoPedidoMinimo,
                            origenCosto = costoRefInfo.origen,
                            proveedorNombre = costoRefInfo.proveedor
                        )
                    )
                }
            }

            // Lotes por vencer y ya vencidos
            for (lote in p.lotes.values) {
                if (lote.cantidad > 0.0 && lote.vencimiento.isNotBlank()) {
                    val dias = FechaVencimientoHelper.diasHastaVencer(lote.vencimiento)
                    if (dias != null && dias <= 90) {
                        val cLote = when {
                            lote.costoCompraUnitario > 0.0 -> lote.costoCompraUnitario
                            lote.costoUltimoIngresoUnitario > 0.0 -> lote.costoUltimoIngresoUnitario
                            else -> costoUnitarioRef
                        }
                        val cantLote = lote.cantidad
                        val valorLoteTotal = AnaliticaCalculadora.redondear2(cantLote * cLote)

                        if (dias < 0) {
                            val kpiLoteVencido = LoteVencimientoKpi(
                                productoNombre = pNombre,
                                loteCodigo = lote.numero.ifBlank { "S/N" },
                                vencimientoStr = lote.vencimiento,
                                diasHastaVencer = dias,
                                stockLote = cantLote,
                                costoUnitarioCompra = cLote,
                                valorLoteTotal = valorLoteTotal,
                                empaque = empaque,
                                unidadMedidaPlural = unidadPlural,
                                velocidadVentaDiaria = AnaliticaCalculadora.redondear2(velocidadDiaria),
                                unidadesEstimadasAVender = 0.0,
                                unidadesEnRiesgo = cantLote,
                                dineroEnRiesgo = valorLoteTotal
                            )
                            detalleVencidosYa.add(kpiLoteVencido)
                            dineroPerdidoVencidosTotal += valorLoteTotal
                        } else {
                            if (dias <= 30) porVencerCount++

                            val unidadesEstimadasVenta = AnaliticaCalculadora.redondear2(velocidadDiaria * dias)
                            val unidadesEnRiesgo = (cantLote - unidadesEstimadasVenta).coerceAtLeast(0.0)
                            val dineroEnRiesgo = AnaliticaCalculadora.redondear2(unidadesEnRiesgo * cLote)

                            val kpiLote = LoteVencimientoKpi(
                                productoNombre = pNombre,
                                loteCodigo = lote.numero.ifBlank { "S/N" },
                                vencimientoStr = lote.vencimiento,
                                diasHastaVencer = dias,
                                stockLote = cantLote,
                                costoUnitarioCompra = cLote,
                                valorLoteTotal = valorLoteTotal,
                                empaque = empaque,
                                unidadMedidaPlural = unidadPlural,
                                velocidadVentaDiaria = AnaliticaCalculadora.redondear2(velocidadDiaria),
                                unidadesEstimadasAVender = unidadesEstimadasVenta,
                                unidadesEnRiesgo = unidadesEnRiesgo,
                                dineroEnRiesgo = dineroEnRiesgo
                            )

                            if (dias <= 30) {
                                detalleVencimientos30d.add(kpiLote)
                                dineroRiesgoVencimiento30dTotal += dineroEnRiesgo
                            } else {
                                detalleVencimientos90d.add(kpiLote)
                                dineroRiesgoVencimiento31a90dTotal += dineroEnRiesgo
                            }
                        }
                    }
                }
            }

            // 3. Mercadería inmóvil (Capital inmovilizado real):
            val fueCreadoDespuesDelPeriodo = finPeriodoMs > 0L && p.creadoEnMillis > 0L && p.creadoEnMillis > finPeriodoMs
            val esInmovilizado = stockFisicoReal > 0.0 && valorProd > 0.0 && !fueCreadoDespuesDelPeriodo &&
                pId !in productosVendidosIds && (p.codigo.isBlank() || p.codigo !in productosVendidosIds)

            if (esInmovilizado) {
                inmovilizadosNombres.add(pNombre)
                valorInmovilizado += valorProd

                val costoPromedioPonderado = if (stockFisicoReal > 0.0) valorProd / stockFisicoReal else costoUnitarioRef
                val esPromedio = lotesConStockCount > 1

                detalleInmovilizados.add(
                    ProductoInmovilizadoKpi(
                        nombre = pNombre,
                        empaque = empaque,
                        unidadMedida = unidadSingular,
                        unidadMedidaPlural = unidadPlural,
                        stockActual = stockFisicoReal,
                        costoUnitarioCompra = AnaliticaCalculadora.redondear2(costoPromedioPonderado),
                        valorEstancado = AnaliticaCalculadora.redondear2(valorProd),
                        cantidadLotes = lotesConStockCount,
                        esCostoPromedio = esPromedio
                    )
                )
            }
        }

        val valorTotalRedondeado = AnaliticaCalculadora.redondear2(valorTotal)
        val valorInmovilizadoRedondeado = AnaliticaCalculadora.redondear2(valorInmovilizado)
        val capitalEnRotacion = AnaliticaCalculadora.redondear2((valorTotalRedondeado - valorInmovilizadoRedondeado).coerceAtLeast(0.0))
        val tasaRotacion = if (valorTotalRedondeado > 0.0) {
            AnaliticaCalculadora.redondear2((capitalEnRotacion / valorTotalRedondeado) * 100.0)
        } else 0.0

        return InventarioAnalytics(
            valorInventarioTotal = valorTotalRedondeado,
            capitalEnRotacion = capitalEnRotacion,
            capitalInmovilizado = valorInmovilizadoRedondeado,
            tasaRotacionPorcentaje = tasaRotacion,
            capitalRiesgoQuiebre = AnaliticaCalculadora.redondear2(capitalRiesgoQuiebre),
            capitalPedidoMinimoCompleto = AnaliticaCalculadora.redondear2(capitalPedidoMinimoCompleto),
            cantidadQuiebresStock = detalleQuiebres.size,
            productosSinCostoDefinido = productosSinCostoCount,
            detalleQuiebres = detalleQuiebres.sortedByDescending { it.costoReposicionFaltante },
            detalleInmovilizados = detalleInmovilizados.sortedByDescending { it.valorEstancado },
            dineroPerdidoVencidos = AnaliticaCalculadora.redondear2(dineroPerdidoVencidosTotal),
            dineroEnRiesgoVencimiento30d = AnaliticaCalculadora.redondear2(dineroRiesgoVencimiento30dTotal),
            dineroEnRiesgoVencimiento31a90d = AnaliticaCalculadora.redondear2(dineroRiesgoVencimiento31a90dTotal),
            detalleVencidosYa = detalleVencidosYa.sortedByDescending { it.valorLoteTotal },
            detalleVencimientos30d = detalleVencimientos30d.sortedByDescending { it.dineroEnRiesgo },
            detalleVencimientos90d = detalleVencimientos90d.sortedByDescending { it.dineroEnRiesgo },
            porPrincipio = acumuladoPrincipios.map { (clave, acumulado) ->
                PrincipioInventarioItem(
                    principioId = clave,
                    nombre = acumulado.nombre,
                    productos = acumulado.productos.size,
                    unidades = AnaliticaCalculadora.redondear2(acumulado.unidades),
                    valor = AnaliticaCalculadora.redondear2(acumulado.valor)
                )
            }.sortedByDescending { it.valor },
            totalUnidadesDisponibles = AnaliticaCalculadora.redondear2(totalUnidadesVendibles),
            productosEnQuiebre = quiebresNombres,
            cantidadPorVencer30Dias = porVencerCount,
            valorInmovilizado90Dias = valorInmovilizadoRedondeado,
            productosInmovilizados = inmovilizadosNombres
        )
    }

    /** Acumulado interno del reporte por principio. */
    private class AcumuladoPrincipio(val nombre: String) {
        val productos = mutableSetOf<String>()
        var unidades = 0.0
        var valor = 0.0
    }
}
