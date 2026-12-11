package com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.vendibilidad.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.logica.CostoRealLote
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.logica.UnidadVentaHelper
import com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica.PreciosYFraccionamientoValidator
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.logica.PharmProduct
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.AlertaProducto
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.Severidad
import com.app.administradorfarmadon.inventario.inventariopantallaprincipal.notificaciones.logica.InventarioAlertasLogic.TipoAlerta

/**
 * Única responsabilidad: verdad de si SE PUEDE VENDER (R6/R15).
 * Sin precio o sin alcance para la presentación, la caja lo bloquea:
 * aquí se avisa con nombre y apellido para ir a arreglarlo. También alerta
 * cuando el precio no supera el costo proporcional del lote que se consume.
 * Si está agotado total, ya lo dice stock: nada duplicado.
 * Si está desactivado, solo su propia alerta: nada de ruido.
 */
object DetectorVendibilidad {

    /**
     * Detecta si el producto se puede vender en caja (R25/F3).
     *
     * La moneda sale de la dueña única ([MonedaHelper], dato del cliente):
     * no recibe símbolos por parámetro para que nadie le pase uno viejo.
     *
     * Stock y presentaciones se comparan SIEMPRE en la misma unidad: el stock
     * se cuenta en envases (cajas, frascos) y cada presentación declara cuántas
     * unidades de contenido consume una de sus unidades (tabletas, ml, g). Sin
     * esa conversión, "20 cajas" se leía como "20 tabletas" y la campana
     * gritaba que no alcanzaba ni para una caja (R3/R15).
     *
     * @param p Ficha del producto con sus presentaciones y stock.
     * @return Alertas de vendibilidad (vacío = se puede vender).
     */
    fun detectar(p: PharmProduct): List<AlertaProducto> {
        val hallazgos = mutableListOf<AlertaProducto>()
        // Existencia real: un producto con media caja (0.4) tiene mercadería
        // vendible aunque el conteo entero redondee a cero.
        val hayExistencia = p.stockFisico > 0.001 || p.stock > 0
        if (p.activo && hayExistencia) {
            val unidadBase = PerfilUnidades.unidadBaseDe(p.contentUnit, p.empaque)
            // Un envase trae N unidades base: "Caja x 100" → 100 tabletas, "1.5 L" → 1500 ml.
            val contenidoEnvaseBase = UnidadVentaHelper.contenidoBaseDeEnvase(p.content, p.contentUnit, p.empaque)
            val stockEnvases = if (p.stockFisico > 0.001) p.stockFisico else p.stock.toDouble()
            val loteEnUso = p.lotes.firstOrNull {
                (it.cantidad + it.cantidadBloqueada) > 0.001 && !it.noValorizado && it.numero.equals(p.nearestLoteNumero, ignoreCase = true) && CostoRealLote.costoUnitario(it) > 0.0
            } ?: p.lotes.firstOrNull {
                (it.cantidad + it.cantidadBloqueada) > 0.001 && !it.noValorizado && CostoRealLote.costoUnitario(it) > 0.0
            }
            val lotesConStock = p.lotes.filter { (it.cantidad + it.cantidadBloqueada) > 0.001 }
            val soloLotesNoValorizados = lotesConStock.isNotEmpty() && lotesConStock.all { it.noValorizado }
            val costoLoteEnUso = if (soloLotesNoValorizados) {
                0.0
            } else {
                (loteEnUso?.let { CostoRealLote.costoUnitario(it) }?.takeIf { it > 0.0 })
                    ?: CostoRealLote.calcularCostoReferenciaProducto(p.lotes).takeIf { it > 0.0 }
                    ?: p.purchasePrice.coerceAtLeast(0.0)
            }

            // Las presentaciones de solo conteo existen para contar el estante
            // y nunca tienen precio de venta ni se cobran en caja.
            p.presentaciones.filter { !it.esSoloConteo }.forEach { pres ->
                val nombrePres = pres.nombre.ifBlank { "presentación" }
                val unidadesEfectivas = if (pres.unidades > 0) pres.unidades else 1
                if (pres.precio <= 0.0) {
                    hallazgos.add(
                        AlertaProducto(
                            productId = p.id,
                            productName = p.name,
                            tipo = TipoAlerta.PRESENTACION_SIN_PRECIO,
                            mensaje = "Sin precio: $nombrePres — no se vende en caja",
                            severidad = Severidad.ALTA,
                            valorActual = MonedaHelper.formatearSimple(0.0),
                            valorReferencia = "Fijar precio",
                            subclave = pres.id.ifBlank { nombrePres }
                        )
                    )
                } else {
                    // Ambos lados en la unidad en la que habla la presentación.
                    val unidadPres = pres.unidadMedida.trim().ifBlank { unidadBase }
                    val contenidoEnvase = PerfilUnidades.normalizarA(contenidoEnvaseBase, unidadBase, unidadPres)
                    val stockEnPresentacion = if (contenidoEnvase > 0.0) stockEnvases * contenidoEnvase else stockEnvases
                    if (contenidoEnvase > 0.0 && stockEnPresentacion + 0.001 < unidadesEfectivas) {
                        val unidadTexto = unidadPres.ifBlank { "uds" }
                        hallazgos.add(
                            AlertaProducto(
                                productId = p.id,
                                productName = p.name,
                                tipo = TipoAlerta.PRESENTACION_AGOTADA,
                                mensaje = "No alcanza para $nombrePres: quedan ${formatearCantidad(stockEnPresentacion)} $unidadTexto",
                                severidad = Severidad.ALTA,
                                valorActual = "${formatearCantidad(stockEnPresentacion)} $unidadTexto",
                                valorReferencia = "Pide ${formatearCantidad(unidadesEfectivas.toDouble())} $unidadTexto c/u",
                                subclave = pres.id.ifBlank { nombrePres }
                            )
                        )
                    }

                    val contenidoParaMargen = if (contenidoEnvase > 0.0) contenidoEnvase else 1.0
                    val puedeEvaluarMargen = if (contenidoEnvase > 0.0) {
                        stockEnPresentacion + 0.001 >= unidadesEfectivas
                    } else {
                        // Sin contenido declarado en la ficha, solo es comparable una
                        // presentación de envase unitario (unidades == 1); si declara N > 1
                        // unidades sin contenido base conocido, no se inventa costo * N (R3).
                        unidadesEfectivas == 1 && stockEnvases + 0.001 >= 1.0
                    }

                    if (
                        puedeEvaluarMargen &&
                        costoLoteEnUso.isFinite() && costoLoteEnUso > 0.0 &&
                        pres.precio.isFinite() && pres.precio > 0.0
                    ) {
                        val rentabilidad = PreciosYFraccionamientoValidator.calcularRentabilidad(
                            costoBaseUnitario = costoLoteEnUso,
                            limiteContenidoMaestro = contenidoParaMargen,
                            cantidad = unidadesEfectivas.toDouble(),
                            precioVenta = pres.precio
                        )
                        if (rentabilidad.costoProporcional > 0.0 && rentabilidad.ganancia <= 0.0) {
                            val ventaSinGanancia = rentabilidad.ganancia == 0.0
                            hallazgos.add(
                                AlertaProducto(
                                    productId = p.id,
                                    productName = p.name,
                                    tipo = TipoAlerta.MARGEN_BAJO,
                                    mensaje = if (ventaSinGanancia) {
                                        "Sin margen: $nombrePres no supera el costo del lote en uso"
                                    } else {
                                        "Venta a pérdida: $nombrePres está por debajo del costo del lote en uso"
                                    },
                                    severidad = Severidad.ALTA,
                                    valorActual = MonedaHelper.formatearSimple(pres.precio),
                                    valorReferencia = "Costo lote: ${MonedaHelper.formatearSimple(rentabilidad.costoProporcional)}",
                                    subclave = pres.id.ifBlank { nombrePres }
                                )
                            )
                        }
                    }
                }
            }
        } else if (!p.activo && hayExistencia) {
            val existenciaTexto = p.stockHumanReadable.ifBlank { "${p.stock} uds" }
            hallazgos.add(
                AlertaProducto(
                    productId = p.id,
                    productName = p.name,
                    tipo = TipoAlerta.DESACTIVADO_CON_STOCK,
                    mensaje = "Desactivado con $existenciaTexto en estante",
                    severidad = Severidad.MEDIA,
                    valorActual = existenciaTexto,
                    valorReferencia = "Activar o dar salida"
                )
            )
        }
        return hallazgos
    }

    /**
     * Escribe una cantidad sin decimales basura ("2" en vez de "2.0").
     *
     * @param valor Cantidad de unidades de contenido.
     * @return Texto corto listo para el aviso.
     */
    private fun formatearCantidad(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toLong().toString()
        else String.format(java.util.Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
}
