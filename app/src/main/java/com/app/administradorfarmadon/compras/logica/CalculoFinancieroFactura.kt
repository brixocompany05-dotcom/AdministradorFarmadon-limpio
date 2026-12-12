package com.app.administradorfarmadon.compras.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.AbonoFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.AjusteFactura
import com.app.administradorfarmadon.inventario.compartido.modelo.ItemFacturaCompra
import com.app.administradorfarmadon.inventario.compartido.modelo.LineaAjusteFactura
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades

/**
 * Cálculos contables y financieros puros para Facturas de Compra (R1, R3, R14).
 * Una sola verdad contable para toda la aplicación (sin recálculos inconsistentes por pantalla).
 */
object CalculoFinancieroFactura {

    /** Tolerancia monetaria canónica para dar un monto por saldado, cuadrado o cubierto (1 céntimo) (F1). */
    const val TOLERANCIA_CENTIMOS = 0.01

    /** Umbral mínimo para considerar que un importe o saldo positivo existe y no es residuo de coma flotante (F1). */
    const val TOLERANCIA_RESIDUO = 0.001

    /** Determina si dos montos monetarios son equivalentes dentro de la tolerancia de céntimos (F1). */
    fun sonMontosEquivalentes(montoA: Double, montoB: Double): Boolean =
        kotlin.math.abs(montoA - montoB) <= TOLERANCIA_CENTIMOS

    /** Determina si un monto es prácticamente cero (menor o igual a la tolerancia de céntimos) (F1). */
    fun esCero(monto: Double): Boolean =
        kotlin.math.abs(monto) <= TOLERANCIA_CENTIMOS

    /** Determina si existe un monto positivo real mayor al umbral de residuo numérico (F1). */
    fun tieneImporte(monto: Double): Boolean =
        monto > TOLERANCIA_RESIDUO

    /**
     * Redondeo a 2 decimales con la dueña única, sin centavos ocultos ni deriva
     * de punto flotante (R25/F1).
     *
     * Delega a [MonedaHelper.redondearMoneda] (BigDecimal HALF_UP): la fórmula
     * rápida a mano miente en bordes como 2.675 (da 2.67 en vez de 2.68).
     * Todos los llamados existentes conservan la firma y ganan el valor exacto.
     *
     * @param valor Monto a redondear.
     * @return El monto a 2 decimales.
     */
    fun redondear2(valor: Double): Double = MonedaHelper.redondearMoneda(valor)

    /**
     * Total que figura en el documento físico/papel emitido por el proveedor.
     * Prioridad: montoTotal > montoAcumulado > suma de ítems.
     */
    fun calcularTotalPapel(
        montoTotal: Double,
        montoAcumulado: Double,
        itemsCostoTotal: Double
    ): Double {
        val total = when {
            montoTotal > 0.0 -> montoTotal
            montoAcumulado > 0.0 -> montoAcumulado
            else -> itemsCostoTotal
        }
        return redondear2(total.coerceAtLeast(0.0))
    }

    /**
     * Suma de notas de crédito y ajustes registrados formalmente contra la factura.
     */
    fun calcularTotalAjustes(ajustesMontos: List<Double>): Double =
        redondear2(ajustesMontos.sumOf { it.coerceAtLeast(0.0) })

    /**
     * Lo que realmente se debe pagar: total del papel menos notas de crédito.
     */
    fun calcularTotalEfectivo(totalPapel: Double, totalAjustes: Double): Double =
        redondear2((totalPapel - totalAjustes).coerceAtLeast(0.0))

    /**
     * Total abonado real por la farmacia mediante abonos vigentes (no anulados).
     * Si no hay lista de abonos, se recurre honestamente a montoPagado como legado.
     */
    fun calcularTotalAbonadoVigente(
        abonos: List<AbonoFactura>?,
        montoPagadoFallback: Double
    ): Double {
        if (!abonos.isNullOrEmpty()) {
            val vigentes = abonos.filterNot { it.anulado }.sumOf { it.monto.coerceAtLeast(0.0) }
            return redondear2(vigentes)
        }
        return redondear2(montoPagadoFallback.coerceAtLeast(0.0))
    }

    /**
     * Total abonado real extrayendo datos directos de Firestore (mapas crudos de documentos).
     */
    fun calcularTotalAbonadoVigenteRaw(
        abonosRaw: List<Map<String, Any>>?,
        montoPagadoFallback: Double
    ): Double {
        if (!abonosRaw.isNullOrEmpty()) {
            val vigentes = abonosRaw.filterNot { it["anulado"] == true }
                .sumOf { (it["monto"] as? Number)?.toDouble() ?: 0.0 }
            return redondear2(vigentes.coerceAtLeast(0.0))
        }
        return redondear2(montoPagadoFallback.coerceAtLeast(0.0))
    }

    /**
     * Saldo pendiente por pagar. Si la factura está anulada, la deuda es 0.0.
     */
    fun calcularSaldoPendiente(
        totalEfectivo: Double,
        totalAbonadoVigente: Double,
        esAnulada: Boolean
    ): Double {
        if (esAnulada) return 0.0
        return redondear2((totalEfectivo - totalAbonadoVigente).coerceAtLeast(0.0))
    }

    /**
     * Exceso pagado por la farmacia más allá del total efectivo de la factura.
     */
    fun calcularExcesoPagado(
        totalEfectivo: Double,
        totalAbonadoVigente: Double
    ): Double =
        redondear2((totalAbonadoVigente - totalEfectivo).coerceAtLeast(0.0))

    /**
     * Calcula estrictamente el NUEVO incremento de crédito generado por una Nota de Crédito.
     * Evita el bug crítico de acreditar acumulativamente el exceso total previo:
     * creditoNuevo = excesoPagadoDespues - excesoPagadoAntes
     */
    fun calcularCreditoNuevoPorNotaCredito(
        totalPapel: Double,
        totalAjustesPrevios: Double,
        montoNuevaNc: Double,
        totalAbonadoVigente: Double
    ): Double {
        val totalEfectivoAntes = calcularTotalEfectivo(totalPapel, totalAjustesPrevios)
        val excesoAntes = calcularExcesoPagado(totalEfectivoAntes, totalAbonadoVigente)

        val totalEfectivoDespues = calcularTotalEfectivo(totalPapel, totalAjustesPrevios + montoNuevaNc)
        val excesoDespues = calcularExcesoPagado(totalEfectivoDespues, totalAbonadoVigente)

        val delta = (excesoDespues - excesoAntes).coerceAtLeast(0.0)
        return redondear2(delta)
    }

    const val METODO_CREDITO_PROVEEDOR = "Crédito del proveedor"

    fun esMetodoCreditoProveedor(metodo: String): Boolean {
        val m = metodo.trim()
        return m.equals(METODO_CREDITO_PROVEEDOR, ignoreCase = true) ||
                m.equals("Credito del proveedor", ignoreCase = true)
    }

    data class DesglosePagosFactura(
        val dineroReal: Double,
        val creditoAplicado: Double,
        val totalAbonado: Double
    )

    fun desglosarPagos(
        abonos: List<AbonoFactura>?,
        montoPagadoFallback: Double = 0.0
    ): DesglosePagosFactura {
        if (abonos.isNullOrEmpty()) {
            val fallback = redondear2(montoPagadoFallback.coerceAtLeast(0.0))
            return DesglosePagosFactura(
                dineroReal = fallback,
                creditoAplicado = 0.0,
                totalAbonado = fallback
            )
        }
        var dinero = 0.0
        var credito = 0.0
        for (abono in abonos) {
            if (abono.anulado) continue
            if (abono.pagos.isNotEmpty()) {
                for (p in abono.pagos) {
                    if (esMetodoCreditoProveedor(p.metodoPago)) {
                        credito += p.monto.coerceAtLeast(0.0)
                    } else {
                        dinero += p.monto.coerceAtLeast(0.0)
                    }
                }
            } else {
                if (esMetodoCreditoProveedor(abono.metodoPago)) {
                    credito += abono.monto.coerceAtLeast(0.0)
                } else {
                    dinero += abono.monto.coerceAtLeast(0.0)
                }
            }
        }
        val dineroRedondeado = redondear2(dinero)
        val creditoRedondeado = redondear2(credito)
        return DesglosePagosFactura(
            dineroReal = dineroRedondeado,
            creditoAplicado = creditoRedondeado,
            totalAbonado = redondear2(dineroRedondeado + creditoRedondeado)
        )
    }

    /**
     * Desglosa dinero real vs crédito aplicado a partir de mapas crudos de Firestore.
     */
    fun desglosarPagosRaw(
        abonosRaw: List<Map<String, Any>>?,
        montoPagadoFallback: Double
    ): DesglosePagosFactura {
        if (abonosRaw.isNullOrEmpty()) {
            val fallback = redondear2(montoPagadoFallback.coerceAtLeast(0.0))
            return DesglosePagosFactura(
                dineroReal = fallback,
                creditoAplicado = 0.0,
                totalAbonado = fallback
            )
        }
        var dinero = 0.0
        var credito = 0.0
        for (abono in abonosRaw) {
            if (abono["anulado"] == true) continue
            @Suppress("UNCHECKED_CAST")
            val pagos = abono["pagos"] as? List<Map<String, Any>>
            if (!pagos.isNullOrEmpty()) {
                for (p in pagos) {
                    val met = (p["metodoPago"] as? String).orEmpty()
                    val monto = (p["monto"] as? Number)?.toDouble() ?: 0.0
                    if (esMetodoCreditoProveedor(met)) {
                        credito += monto.coerceAtLeast(0.0)
                    } else {
                        dinero += monto.coerceAtLeast(0.0)
                    }
                }
            } else {
                val met = (abono["metodoPago"] as? String).orEmpty()
                val monto = (abono["monto"] as? Number)?.toDouble() ?: 0.0
                if (esMetodoCreditoProveedor(met)) {
                    credito += monto.coerceAtLeast(0.0)
                } else {
                    dinero += monto.coerceAtLeast(0.0)
                }
            }
        }
        val dineroRedondeado = redondear2(dinero)
        val creditoRedondeado = redondear2(credito)
        return DesglosePagosFactura(
            dineroReal = dineroRedondeado,
            creditoAplicado = creditoRedondeado,
            totalAbonado = redondear2(dineroRedondeado + creditoRedondeado)
        )
    }

    /**
     * Determina el estado de pago contable de la factura tras una mutación (R1, R3, R14).
     * Distingue con honestidad:
     * - PAGADA: cubierta con dinero (o mixtura con dinero).
     * - CUBIERTA POR CRÉDITO: cubierta expresamente con saldo a favor/crédito aplicado.
     * - CUBIERTA POR NC: cubierta mediante nota de crédito.
     * - ABONO PARCIAL: existe pago, pero todavía queda saldo.
     * - AJUSTE PARCIAL: existe una nota de crédito, pero todavía queda saldo.
     * - PENDIENTE: no existe cobertura suficiente.
     * - ANULADA: factura cancelada/anulada.
     */
    fun clasificarEstadoPago(
        saldoPendiente: Double,
        totalAbonadoVigente: Double,
        esAnulada: Boolean,
        totalPapel: Double = 0.0,
        totalAjustes: Double = 0.0,
        dineroReal: Double = totalAbonadoVigente,
        creditoAplicado: Double = 0.0
    ): String {
        if (esAnulada) return "ANULADA"
        if (saldoPendiente <= TOLERANCIA_CENTIMOS) {
            return when {
                totalPapel > TOLERANCIA_CENTIMOS && totalAjustes >= (totalPapel - TOLERANCIA_CENTIMOS) && totalAbonadoVigente <= TOLERANCIA_CENTIMOS -> "CUBIERTA POR NC"
                creditoAplicado > TOLERANCIA_CENTIMOS && dineroReal <= TOLERANCIA_CENTIMOS -> "CUBIERTA POR CRÉDITO"
                else -> "PAGADA"
            }
        }
        return if (totalAbonadoVigente > TOLERANCIA_CENTIMOS || totalAjustes > TOLERANCIA_CENTIMOS) {
            if (totalAbonadoVigente <= TOLERANCIA_CENTIMOS && totalAjustes > TOLERANCIA_CENTIMOS) {
                "AJUSTE PARCIAL"
            } else {
                "ABONO PARCIAL"
            }
        } else {
            "PENDIENTE"
        }
    }

    /**
     * Genera una huella SHA-256 canónica del contenido del abono para idempotencia estricta (R1, R3, R14).
     */
    fun generarHuellaAbono(
        monto: Double,
        metodoPago: String,
        numeroOperacion: String,
        pagos: List<com.app.administradorfarmadon.compras.pagos.datos.PagoDetalle>?,
        usuarioEmail: String,
        notas: String
    ): String {
        val pagosCanonicos = pagos?.sortedBy { it.metodoPago + it.monto }
            ?.joinToString(";") { "${it.metodoPago.trim()}:${String.format(java.util.Locale.US, "%.2f", it.monto)}" } ?: ""
        val payload = "ABONO|${String.format(java.util.Locale.US, "%.2f", redondear2(monto))}|${metodoPago.trim().uppercase()}|${numeroOperacion.trim().uppercase()}|$pagosCanonicos|${usuarioEmail.trim().lowercase()}|${notas.trim()}"
        return sha256Hex(payload)
    }

    /**
     * Llave canónica para identificar una línea de ítem dentro de la factura
     * compuesta por su productoId y loteNumero (R13, R25, R26).
     */
    /**
     * Presentaciones que se cuentan por unidades completas. La decisión no se
     * toma con una lista de nombres de esta pantalla: la gobierna el perfil
     * físico central ([PerfilUnidades]), que cubre líquidos, peso y conteo de
     * cualquier producto (Caja, Blíster, Tableta, Botella, kg, ml...).
     */
    fun esPresentacionDiscreta(unidad: String): Boolean =
        PerfilUnidades.perfilDeUnidad(unidad) == PerfilUnidades.PerfilFisico.CONTEO

    /**
     * Cantidad que la persona puede seleccionar para una presentación.
     * En Caja/Blíster/Botella se redondea hacia abajo para no prometer
     * fracciones de unidad; en kg/ml se conserva el decimal real.
     */
    fun cantidadSeleccionable(cantidad: Double, empaque: String): Double {
        if (!esPresentacionDiscreta(empaque)) return cantidad.coerceAtLeast(0.0)
        return kotlin.math.floor(cantidad + 1e-9).coerceAtLeast(0.0)
    }

    fun claveLineaFactura(productoId: String, loteNumero: String, empaque: String = ""): String =
        "${productoId.trim()}_#_${loteNumero.trim().uppercase()}_#_${empaque.trim().uppercase()}"

    /**
     * Presentación que la persona puede elegir al acreditar una línea.
     *
     * @param nombre Nombre visible ("Caja", "Blíster", "Tableta").
     * @param contenido Cuántas unidades de contenido trae una pieza.
     * @param esEmpaqueFacturado true para la presentación que el proveedor facturó.
     */
    data class PresentacionSeleccionable(
        val nombre: String,
        val contenido: Double,
        val esEmpaqueFacturado: Boolean
    )

    /**
     * Presentaciones seleccionables de una línea de factura, de mayor a menor.
     *
     * La presentación facturada siempre existe. Las sub-presentaciones (blíster,
     * tableta, botella) solo aparecen si la línea guardó su contenido al recibir
     * la factura; si es una factura antigua, se mantiene el comportamiento
     * seguro de acreditar únicamente el empaque facturado.
     *
     * @param item Línea de factura con su contenido congelado.
     * @return Lista ordenada; nunca vacía.
     */
    fun presentacionesSeleccionables(item: ItemFacturaCompra): List<PresentacionSeleccionable> {
        val nombreEmpaque = nombrePresentacionVisible(item.empaque.ifBlank { "Unidad" })
        val contenidoEmpaque = if (item.factorContenido > 0.0) item.factorContenido else 1.0
        val base = PresentacionSeleccionable(
            nombre = nombreEmpaque,
            contenido = contenidoEmpaque,
            esEmpaqueFacturado = true
        )
        val extras = item.contenidoPresentaciones
            .mapNotNull { (nombre, contenido) ->
                val limpio = nombrePresentacionVisible(nombre)
                if (limpio.isBlank() || contenido <= 0.0) return@mapNotNull null
                if (limpio.equals(nombreEmpaque, ignoreCase = true)) return@mapNotNull null
                PresentacionSeleccionable(
                    nombre = limpio,
                    contenido = contenido,
                    esEmpaqueFacturado = false
                )
            }
            .distinctBy { it.nombre.trim().lowercase() }
            .sortedByDescending { it.contenido }

        return listOf(base) + extras
    }

    /**
     * Contenido de la presentación elegida, en la unidad de contenido.
     *
     * @param item Línea de factura.
     * @param presentacion Nombre elegido; vacío usa el empaque facturado.
     * @return Contenido de una pieza; 1.0 si la factura no guardó el dato.
     */
    fun contenidoDePresentacion(item: ItemFacturaCompra, presentacion: String): Double {
        val opciones = presentacionesSeleccionables(item)
        val elegida = opciones.firstOrNull {
            it.nombre.trim().equals(presentacion.trim(), ignoreCase = true)
        } ?: opciones.first()
        return elegida.contenido.takeIf { it > 0.0 } ?: 1.0
    }

    /**
     * Convierte una cantidad de la presentación elegida al empaque facturado.
     *
     * Ejemplo: 1 blíster de 10 tabletas dentro de una caja de 100 tabletas
     * devuelve 0.1 caja. Sin datos de contenido devuelve la misma cantidad.
     *
     * @param item Línea de factura.
     * @param cantidad Cantidad en la presentación elegida.
     * @param contenidoPresentacion Contenido de esa presentación.
     * @return Cantidad en la unidad del empaque facturado.
     */
    /**
     * Nombre visible de una presentación, sin el contenido pegado al nombre.
     *
     * El catálogo guarda "Caja x 100" o "Blisterx10"; la persona solo debe ver
     * "Caja" o "Blister". El contenido va aparte, en la píldora.
     *
     * @param nombre Nombre tal como viene del catálogo o de una factura vieja.
     * @return Nombre limpio; si no hay patrón, el mismo nombre.
     */
    fun nombrePresentacionVisible(nombre: String): String =
        nombre.trim()
            .replace(Regex("(?i)\\s*x\\s*\\d+(?:[.,]\\d+)?(?:\\s+[\\p{L}.%]+)?\\s*$"), "")
            .replace(Regex("(?i)x\\d+(?:[.,]\\d+)?(?:\\s*[\\p{L}.%]+)?\\s*$"), "")
            .replace(
                Regex(
                    "(?i)(?:\\s*\\(\\d+(?:[.,]\\d+)?\\s*[\\p{L}.%]+\\)|\\s*\\((?:ml|l|lt|litro|litros|g|gr|kg|mg|mcg|tab|tableta|tabletas|cap|cáp|capsula|cápsula|sob|und|unidad|unid|dosis|ui|iu)\\))\\s*$"
                ),
                ""
            )
            .trim()
            .ifBlank { nombre.trim() }

    fun cantidadEnEmpaqueFacturado(
        item: ItemFacturaCompra,
        cantidad: Double,
        contenidoPresentacion: Double
    ): Double {
        val factor = item.factorContenido
        if (factor <= 0.0 || contenidoPresentacion <= 0.0) return cantidad.coerceAtLeast(0.0)
        return (cantidad * contenidoPresentacion / factor).coerceAtLeast(0.0)
    }

    /**
     * Cantidad que realmente descuenta una línea de nota ya guardada.
     *
     * Las notas nuevas guardan [LineaAjusteFactura.cantidadEnEmpaque]; las
     * antiguas solo guardaban la cantidad en el empaque facturado.
     *
     * @param linea Línea de ajuste.
     * @return Cantidad en la unidad del empaque facturado.
     */
    fun cantidadEnEmpaqueFacturado(linea: LineaAjusteFactura): Double =
        if (linea.cantidadEnEmpaque > 0.0) linea.cantidadEnEmpaque else linea.cantidad

    /**
     * Costo de una pieza de la presentación elegida, siempre al costo del
     * proveedor. Ejemplo: caja de 100 tabletas a S/ 20.00 → blíster de 10 a
     * S/ 2.00. Nunca usa el precio de venta de la farmacia.
     *
     * @param item Línea de factura.
     * @param contenidoPresentacion Contenido de la presentación elegida.
     * @return Costo unitario de esa presentación.
     */
    fun costoUnitarioPresentacion(
        item: ItemFacturaCompra,
        contenidoPresentacion: Double
    ): Double {
        val factor = item.factorContenido
        if (factor <= 0.0 || contenidoPresentacion <= 0.0) return item.costoUnitario
        // El costo unitario de la línea está expresado en la unidad física del
        // estante (caja), no en el empaque facturado (blíster). La verdad del
        // costo por empaque es costoTotal / cantidadComprada.
        val costoBaseEmpaque = if (item.cantidadComprada > 0.0 && item.costoTotal > 0.0) {
            item.costoTotal / item.cantidadComprada
        } else {
            item.costoUnitario
        }
        return redondear2(costoBaseEmpaque * contenidoPresentacion / factor)
    }

    /**
     * Cuántas piezas de la presentación elegida caben en lo que queda del
     * empaque facturado. Ejemplo: quedan 7 cajas de 100 tabletas → 70 blísters.
     *
     * @param item Línea de factura.
     * @param disponibleEmpaque Unidades disponibles en el empaque facturado.
     * @param contenidoPresentacion Contenido de la presentación elegida.
     * @return Disponibilidad expresada en la presentación elegida.
     */
    fun cantidadDisponibleEnPresentacion(
        item: ItemFacturaCompra,
        disponibleEmpaque: Double,
        contenidoPresentacion: Double
    ): Double {
        val factor = item.factorContenido
        if (factor <= 0.0 || contenidoPresentacion <= 0.0) return disponibleEmpaque.coerceAtLeast(0.0)
        return (disponibleEmpaque * factor / contenidoPresentacion).coerceAtLeast(0.0)
    }

    /**
     * Presentaciones que todavía permiten acreditar al menos una pieza completa.
     *
     * Si la Caja tiene 0.9 disponibles, no se ofrece "Caja": una fracción de una
     * presentación discreta no es una opción real. Sí se ofrece Blíster si sus
     * 9 piezas alcanzan. Es la única fuente para las píldoras y el desplegable,
     * así la pantalla no muestra opciones que no dan (R13, R31).
     *
     * @param item Línea de factura con su contenido congelado.
     * @param disponibleEmpaque Unidades que quedan en el empaque facturado.
     * @return Presentaciones con al menos una unidad seleccionable.
     */
    fun presentacionesDisponibles(
        item: ItemFacturaCompra,
        disponibleEmpaque: Double
    ): List<PresentacionSeleccionable> =
        presentacionesSeleccionables(item).filter { opcion ->
            val cantidad = cantidadDisponibleEnPresentacion(
                item = item,
                disponibleEmpaque = disponibleEmpaque,
                contenidoPresentacion = opcion.contenido
            )
            cantidadSeleccionable(cantidad, opcion.nombre) > 0.0
        }

    /**
     * Devuelve las líneas físicas de un ajuste, conservando compatibilidad con
     * las notas antiguas de una sola línea.
     */
    fun lineasDeAjuste(ajuste: AjusteFactura): List<LineaAjusteFactura> =
        if (ajuste.lineas.isNotEmpty()) {
            ajuste.lineas
        } else {
            listOf(
                LineaAjusteFactura(
                    productoId = ajuste.productoId,
                    productoNombre = ajuste.productoNombre,
                    loteNumero = ajuste.loteNumero,
                    cantidad = ajuste.cantidad,
                    monto = ajuste.monto,
                    cantidadTexto = ajuste.cantidadTexto
                )
            )
        }

    /**
     * Calcula el tope de unidades que pueden acreditarse en dinero para una línea de factura (R13).
     * No permite acreditar en dinero unidades de bonificación gratuitas (costo S/ 0.00).
     * Si cantidadComprada > 0.0, usa cantidadComprada; si es 0 (facturas antiguas), recurre a cantidadTotal.
     */
    fun calcularMaximoAcreditableItem(cantidadComprada: Double, cantidadTotal: Double): Double =
        if (cantidadComprada > 0.0) cantidadComprada else cantidadTotal

    /**
     * Calcula las unidades ya ajustadas por notas de crédito para una línea de ítem específica
     * diferenciando por lote y preservando compatibilidad histórica (R13, R25, R26).
     */
    fun calcularUnidadesAjustadasDeLinea(
        item: ItemFacturaCompra,
        itemsFactura: List<ItemFacturaCompra>,
        ajustes: List<AjusteFactura>
    ): Double {
        val itemsMismoProducto = itemsFactura.filter { it.productoId == item.productoId }
        val esUnicoItemProducto = itemsMismoProducto.size <= 1
        return ajustes.flatMap { lineasDeAjuste(it) }.filter { linea ->
            if (linea.productoId != item.productoId) return@filter false
            val loteOk = if (linea.loteNumero.isNotBlank() && item.loteNumero.isNotBlank()) {
                linea.loteNumero.trim().equals(item.loteNumero.trim(), ignoreCase = true)
            } else if (linea.loteNumero.isBlank() && item.loteNumero.isBlank()) {
                true
            } else {
                // Si el ajuste previo no capturó lote, solo se asocia a esta línea
                // si es el único ítem de ese producto.
                esUnicoItemProducto
            }
            val empaqueOk = if (linea.empaque.isNotBlank() && item.empaque.isNotBlank()) {
                linea.empaque.trim().equals(item.empaque.trim(), ignoreCase = true)
            } else {
                true
            }
            loteOk && empaqueOk
        }.sumOf { cantidadEnEmpaqueFacturado(it) }
    }

    /**
     * Calcula las unidades disponibles para ajustar en una línea de factura
     * considerando el tope de unidades compradas y descontando las ya acreditadas (R13, R25).
     */
    fun calcularUnidadesDisponiblesItem(
        item: ItemFacturaCompra,
        itemsFactura: List<ItemFacturaCompra>,
        ajustes: List<AjusteFactura>
    ): Double {
        val maxAcreditable = calcularMaximoAcreditableItem(item.cantidadComprada, item.cantidadTotal)
        val yaAjustado = calcularUnidadesAjustadasDeLinea(item, itemsFactura, ajustes)
        return (maxAcreditable - yaAjustado).coerceAtLeast(0.0)
    }

    /**
     * Busca la línea exacta de un ítem en la factura usando la llave compuesta (productoId + loteNumero)
     * evitando colisiones cuando hay dos lotes del mismo producto (R13, R26).
     */
    fun buscarItemFactura(
        items: List<ItemFacturaCompra>,
        productoId: String,
        loteNumero: String,
        empaque: String = ""
    ): ItemFacturaCompra? {
        if (productoId.isBlank()) return null
        var candidatos = items.filter { it.productoId == productoId }
        if (candidatos.isEmpty()) return null
        if (empaque.isNotBlank()) {
            val conEmpaque = candidatos.filter {
                it.empaque.trim().equals(empaque.trim(), ignoreCase = true)
            }
            if (conEmpaque.isNotEmpty()) candidatos = conEmpaque
        }
        if (loteNumero.isNotBlank()) {
            val conLote = candidatos.find { it.loteNumero.trim().equals(loteNumero.trim(), ignoreCase = true) }
            if (conLote != null) return conLote
        }
        return if (candidatos.size == 1) candidatos.first() else null
    }

    fun sha256Hex(input: String): String {
        val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }
}

