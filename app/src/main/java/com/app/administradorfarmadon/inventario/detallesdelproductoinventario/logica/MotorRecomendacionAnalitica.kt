package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.compartido.logica.HoraServidor
import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Tono visual de una recomendación. */
enum class TonoRecomendacion {
    VERDE,
    AMBAR,
    ROJO,
    AZUL
}

/**
 * Una acción concreta para el negocio, con su motivo numérico.
 *
 * @param titulo Acción corta ("No comprar ahora", "Canjea el lote...").
 * @param detalle Qué hacer y con qué datos.
 * @param porque La cuenta real de ventas y stock que sostiene la acción.
 * @param datosProveedor Tiempo de reposición, ciclo y colchón medidos.
 * @param confianza Cantidad de ventas que respaldan el cálculo.
 * @param tono Prioridad visual.
 * @param coberturaDias Días de stock vendible, o null si no hay ventas.
 * @param fechaAgotamiento Fecha estimada de agotamiento, o "Sin fecha".
 * @param sugiereDefinirMinimo true cuando no hay forma de calcular una
 *   cantidad segura porque falta el mínimo y no hay ventas medidas.
 */
data class RecomendacionAnalitica(
    val titulo: String,
    val detalle: String,
    val porque: String,
    val confianza: String,
    val tono: TonoRecomendacion,
    val coberturaDias: Int?,
    val fechaAgotamiento: String,
    val datosProveedor: String = "",
    // Datos cortos para mostrar como cápsulas visuales, en unidades de compra.
    val chips: List<String> = emptyList(),
    val sugiereDefinirMinimo: Boolean = false
)

/**
 * Motor determinista de recomendaciones de inventario (R3/R4/R25).
 *
 * No inventa demanda ni tiempos de proveedor:
 * - Usa ventas NETAS de los últimos 30 días, en la unidad mínima real.
 * - Cruza stock vendible con velocidad y vencimiento de cada lote.
 * - Usa el ritmo real del proveedor medido desde sus pedidos y recepciones.
 * - Calcula el colchón con la variabilidad de ventas y de entregas.
 * - Si no hay historial suficiente, no inventa cantidad: solo informa cobertura.
 */
object MotorRecomendacionAnalitica {

    /** Debajo de esta cobertura se recomienda reponer ya. */
    const val DIAS_COBERTURA_CRITICA = 7

    /** Desde esta cobertura se sugiere programar la reposición. */
    const val DIAS_COBERTURA_PROGRAMAR = 30

    /** Nivel de servicio interno para el colchón estadístico (95%). */
    const val Z_SERVICIO_95 = 1.65

    /**
     * Cobertura operativa cuando no hay entrega medida (compra libre).
     *
     * No es una predicción: es la ventana que se cubre con la demanda real
     * mientras la app aprende el tiempo de entrega. Se puede ajustar cuando
     * el negocio defina otra política de compra.
     */
    const val DIAS_COBERTURA_SIN_ENTREGA = 15

    /**
     * Calcula la recomendación principal del producto.
     *
     * @param producto Ficha con stock, lotes y mínimo configurado.
     * @param resumen Cálculo real de los últimos 30 días.
     * @param ritmo Ritmo medido del proveedor; null si no hay historial.
     * @param falloRitmo Causa real si la lectura del ritmo falló; null si no
     *   hubo error. Evita disfrazar una caída de red como "proveedor nuevo".
     * @param cargandoRitmo true mientras se miden los pedidos del proveedor.
     * @param ahoraMs Reloj del servidor.
     * @return Acción prioritaria con su explicación.
     */
    fun calcular(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion? = null,
        falloRitmo: String? = null,
        cargandoRitmo: Boolean = false,
        ahoraMs: Long = HoraServidor.ahoraMs()
    ): RecomendacionAnalitica {
        val lenguaje = LenguajeProducto(producto)
        val unidad = lenguaje.presentaciones.firstOrNull { it.esUnidadBase }
            ?: lenguaje.presentacionMaster

        val ventaUnidad = lenguaje.aPresentacion(resumen.totalConsumoFisico30Dias, unidad).toInt()
        val stockUnidad = lenguaje.aPresentacion(producto.stockVendible, unidad).toInt()
        val minimoUnidad = lenguaje.aPresentacion(producto.stockMinimoBase, unidad).toInt()
        val velocidadAdaptativaUnidad = if (resumen.demandaDiariaAdaptativa > 0.0001) {
            lenguaje.aPresentacion(resumen.demandaDiariaAdaptativa, unidad)
        } else {
            0.0
        }
        val velocidad = if (velocidadAdaptativaUnidad > 0.0001) {
            velocidadAdaptativaUnidad
        } else {
            ventaUnidad / 30.0
        }
        val cobertura = if (velocidad > 0.0001) {
            (stockUnidad / velocidad).roundToInt()
        } else {
            null
        }
        val fechaAgotamiento = fechaAgotamiento(cobertura, ahoraMs)
        val stockTexto = lenguaje.formatear(producto.stockVendible)
        val minimoTexto = lenguaje.formatear(producto.stockMinimoBase)
        val ventaTexto = lenguaje.formatear(resumen.totalConsumoFisico30Dias)
        val confianza = if (resumen.ventasNetas30Dias < 2) {
            "Historial corto: ${resumen.ventasNetas30Dias} venta(s) neta(s). No alcanza para una estimación firme."
        } else {
            "Calculado con ${resumen.ventasNetas30Dias} ventas netas de los últimos 30 días."
        }
        val ventasDevueltas = resumen.ventasNetas30Dias <= 0 && resumen.ticketsVenta30Dias > 0
        val porque = buildString {
            append("Vendiste $ventaTexto en 30 días. Te quedan $stockTexto.")
            if (producto.stockMinimoBase > 0.0) append(" Tu mínimo es $minimoTexto.")
        }

        val tieneProveedor = ProveedorHabitualProducto.tieneProveedor(producto)
        val leadDays = ritmo?.tiempoReposicionDias
        val cycleDays = ritmo?.cicloCompraDias
        val sigmaDemandaUnidad = if (unidad.factorCaja > 0.0) {
            resumen.desviacionDiariaFisica / unidad.factorCaja
        } else {
            0.0
        }
        val sigmaLead = ritmo?.variabilidadReposicionDias ?: 0.0
        // El proveedor es OPCIONAL. Sin entrega medida se cubre una ventana
        // operativa de 15 días con la demanda real; nunca se deja de calcular
        // la cantidad por no tener proveedor (R4/R7).
        val leadEfectivo = leadDays ?: DIAS_COBERTURA_SIN_ENTREGA
        val entregaMedida = leadDays != null
        // Baja rotación (< 2 ventas netas en 30 días): no inflar colchón para no
        // inmovilizar capital ni arriesgar vencimiento (se repone 1 a 1 o por mínimo).
        val esAltaRotacion = resumen.ventasNetas30Dias >= 2
        val colchon = if (esAltaRotacion) {
            ceil(
                Z_SERVICIO_95 * sqrt(
                    leadEfectivo * sigmaDemandaUnidad * sigmaDemandaUnidad +
                        velocidad * velocidad * sigmaLead * sigmaLead
                )
            ).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val puntoPedido = maxOf(
            minimoUnidad,
            ceil(velocidad * leadEfectivo + colchon).toInt()
        )
        val objetivo = if (cycleDays != null) {
            maxOf(
                minimoUnidad,
                ceil(velocidad * (leadEfectivo + cycleDays) + colchon).toInt()
            )
        } else {
            puntoPedido
        }
        val paqueteCompra = lenguaje.presentacionMaster
        val unidadesPorPaquete = paqueteCompra.unidadesBase
        // El punto de pedido se muestra en cajas completas: es la unidad en la
        // que la farmacia compra y cuenta, nunca en tabletas sueltas. Un punto
        // de pedido en cero NO es una cantidad para comprar: pedir "0 cajas"
        // es una contradicción y deja a la persona sin saber qué hacer.
        val puntoPedidoCajas = puntoPedido
            .takeIf { it > 0 }
            ?.let { punto ->
                if (unidadesPorPaquete > 0.0) ceil(punto / unidadesPorPaquete).toInt() else null
            }
        val faltante = objetivo - stockUnidad
        val paquetes = if (faltante > 0 && unidadesPorPaquete > 0.0) {
            ceil(faltante / unidadesPorPaquete).toInt()
        } else {
            0
        }
        val cantidadPedidoTexto = if (paquetes > 0) {
            lenguaje.formatearEn(paquetes, paqueteCompra)
        } else {
            ""
        }
        // Si el objetivo completo no da paquetes pero el stock está por debajo
        // del mínimo, se propone al menos el faltante hacia el mínimo: es una
        // cantidad real, no una predicción.
        val faltanteMinimo = (minimoUnidad - stockUnidad).coerceAtLeast(0)
        val paquetesMinimo = if (faltanteMinimo > 0.0 && unidadesPorPaquete > 0.0) {
            ceil(faltanteMinimo / unidadesPorPaquete).toInt()
        } else {
            0
        }
        val cantidadReposicionTexto = cantidadPedidoTexto.ifBlank {
            if (paquetesMinimo > 0) lenguaje.formatearEn(paquetesMinimo, paqueteCompra) else ""
        }
        val datosProveedor = when {
            cargandoRitmo ->
                "Midiendo el tiempo real de reposición con los pedidos del proveedor…"
            falloRitmo != null ->
                "No se pudo medir la entrega: $falloRitmo. Se usa una cobertura de $leadEfectivo días."
            leadDays != null && cycleDays != null ->
                "Entrega ${textoDias(leadDays)} · compra cada ${textoDias(cycleDays)} · " +
                    "${ritmo?.muestrasReposicion ?: 0} pedidos."
            leadDays != null ->
                "Entrega ${textoDias(leadDays)} · ${ritmo?.muestrasReposicion ?: 0} pedidos · " +
                    "aún sin ritmo de compra."
            !tieneProveedor ->
                "Compra libre: cobertura operativa de $leadEfectivo días según tu ritmo real de ventas."
            else ->
                "Cobertura de $leadEfectivo días calculada con tu ritmo de ventas (sin entrega fija configurada)."
        }
        val chips = buildList {
            if (leadDays != null) add("Entrega ${textoDias(leadDays)}")
            else add("Cobertura $leadEfectivo días")
        }

        // 1. Riesgo de vencimiento: es dinero que se pierde si no se mueve.
        val loteEnRiesgo = resumen.lotesAnalizados
            .filter { it.unidadesSobrantesPorVencimiento > 0.001 }
            .maxByOrNull { it.dineroEnRiesgo }

        if (loteEnRiesgo != null) {
            val dinero = String.format(Locale.US, "%.2f", loteEnRiesgo.dineroEnRiesgo)
            val sobranteTexto = lenguaje.formatear(loteEnRiesgo.unidadesSobrantesPorVencimiento)
            return RecomendacionAnalitica(
                titulo = "Canjea el lote ${loteEnRiesgo.numeroLote}",
                detalle = "Van a sobrar $sobranteTexto del lote ${loteEnRiesgo.numeroLote} " +
                    "antes de ${loteEnRiesgo.vencimiento}. Riesgo: S/ $dinero. " +
                    "Canjea o devuelve antes del ${loteEnRiesgo.fechaLimiteCanje}.",
                porque = porque,
                confianza = confianza,
                tono = TonoRecomendacion.AMBAR,
                coberturaDias = cobertura,
                fechaAgotamiento = fechaAgotamiento,
                datosProveedor = datosProveedor,
                chips = chips
            )
        }

        // 2. Agotado o bajo mínimo: la reposición manda sobre "sin ventas".
        // Un producto sin stock no puede vender; las ventas perdidas no se
        // ven en el histórico y "no repongas" sería una mentira operativa.
        val stockAgotado = producto.stockVendible <= 0.001
        // "Bajo" es estrictamente menor. En el mínimo exacto también toca
        // reponer, pero el texto no puede decir que falta el umbral.
        val bajoMinimo = minimoUnidad > 0 &&
            stockUnidad < minimoUnidad - 0.001
        val enMinimo = minimoUnidad > 0 &&
            kotlin.math.abs(stockUnidad - minimoUnidad) <= 0.001
        if (stockAgotado || bajoMinimo || enMinimo) {
            val titulo = when {
                stockAgotado -> "Repón: no hay stock"
                bajoMinimo -> "Repón: estás bajo el mínimo"
                else -> "Repón: estás en el mínimo"
            }
            // Sin ventas ni mínimo no existe una cantidad segura que pedir.
            // La salida real es definir el mínimo, no adivinar cajas.
            val faltaDefinirMinimo = minimoUnidad <= 0 && ventaUnidad <= 0
            val detalle = buildString {
                append("Quedan $stockTexto.")
                if (!stockAgotado && minimoUnidad > stockUnidad + 0.001) {
                    val falta = (minimoUnidad - stockUnidad).coerceAtLeast(0)
                    append(" Te faltan ${lenguaje.formatearEn(falta, unidad)} para el mínimo.")
                } else if (enMinimo) {
                    append(" Estás justo en el mínimo: es buen momento para reponer.")
                }
                if (ventasDevueltas) {
                    append(" El cliente devolvió la última venta, por eso no hay consumo neto.")
                }
                when {
                    cantidadReposicionTexto.isNotBlank() -> {
                        append(" Pide $cantidadReposicionTexto.")
                        if (!entregaMedida) {
                            append(" Se cubren $leadEfectivo días porque todavía no hay entrega medida.")
                        }
                    }
                    faltaDefinirMinimo ->
                        append(" Sin ventas y sin mínimo la app no puede calcular la cantidad: define el mínimo.")
                    else -> append(" Aún no hay historial suficiente: con ventas la app calcula la cantidad.")
                }
            }
            val chipsStock = buildList {
                add(if (stockAgotado) "Agotado" else "Bajo el mínimo")
                when {
                    leadDays != null -> add("Entrega ${textoDias(leadDays)}")
                    !tieneProveedor -> add("Compra libre")
                    else -> add("Cobertura $leadEfectivo días")
                }
                if (ventasDevueltas) add("Venta devuelta")
            }
            return RecomendacionAnalitica(
                titulo = titulo,
                detalle = detalle,
                porque = porque,
                confianza = confianza,
                tono = TonoRecomendacion.ROJO,
                coberturaDias = if (stockAgotado) 0 else cobertura,
                fechaAgotamiento = if (stockAgotado) "Hoy" else fechaAgotamiento,
                datosProveedor = datosProveedor,
                chips = chipsStock,
                sugiereDefinirMinimo = faltaDefinirMinimo
            )
        }

        // 3. Sin ventas netas, pero con stock sano: no se repone a ciegas.
        if (resumen.totalConsumoFisico30Dias <= 0.001) {
            // Dinero quieto = valor del stock vendible al costo, no el "riesgo"
            // de pérdida (que sin ventas medidas no se puede afirmar) ni el
            // costo de una muestra que nunca se vende (R3/R11/R25).
            val dineroQuieto = String.format(
                Locale.US,
                "%.2f",
                com.app.administradorfarmadon.inventario.compartido.logica.ValorInventarioHelper
                    .valorDeLotesVendibles(producto.lotes.values)
            )
            val chipsSinVentas = buildList {
                add("0 ventas netas")
                add("Dinero quieto S/ $dineroQuieto")
                if (ventasDevueltas) add("Venta devuelta")
            }
            val detalleSinVentas = if (ventasDevueltas) {
                val ventasTexto = if (resumen.ticketsVenta30Dias == 1) {
                    "La única venta del período fue devuelta."
                } else {
                    "Las ${resumen.ticketsVenta30Dias} ventas del período fueron devueltas."
                }
                "$ventasTexto Dinero quieto: S/ $dineroQuieto."
            } else {
                "Sin ventas netas en 30 días. Dinero quieto: S/ $dineroQuieto."
            }
            return RecomendacionAnalitica(
                titulo = "No repongas todavía",
                detalle = detalleSinVentas,
                porque = porque,
                confianza = confianza,
                tono = TonoRecomendacion.AMBAR,
                coberturaDias = null,
                fechaAgotamiento = "Sin fecha",
                datosProveedor = datosProveedor,
                chips = chipsSinVentas
            )
        }

        // 4. Cobertura crítica (el agotado y el bajo mínimo ya se resolvieron).
        if (cobertura != null && cobertura < DIAS_COBERTURA_CRITICA) {
            val instruccion = if (cantidadReposicionTexto.isNotBlank()) {
                buildString {
                    append("Pide $cantidadReposicionTexto.")
                    if (!entregaMedida) append(" Se cubren $leadEfectivo días sin entrega medida.")
                }
            } else {
                "No hay ritmo de compra medido: no se calcula cantidad."
            }
            return RecomendacionAnalitica(
                titulo = "Repón ahora",
                detalle = instruccion,
                porque = porque,
                confianza = confianza,
                tono = TonoRecomendacion.ROJO,
                coberturaDias = cobertura,
                fechaAgotamiento = fechaAgotamiento,
                datosProveedor = datosProveedor,
                chips = chips
            )
        }

        // 5. Cobertura ajustada: se programa, no se compra de urgencia.
        if (cobertura != null && cobertura <= DIAS_COBERTURA_PROGRAMAR) {
            val instruccion = if (cantidadReposicionTexto.isNotBlank()) {
                buildString {
                    append("Pide $cantidadReposicionTexto.")
                    if (!entregaMedida) append(" Se cubren $leadEfectivo días sin entrega medida.")
                }
            } else {
                "Sin ritmo de compra no se calcula cantidad."
            }
            return RecomendacionAnalitica(
                titulo = "Compra pronto",
                detalle = instruccion,
                porque = porque,
                confianza = confianza,
                tono = TonoRecomendacion.AMBAR,
                coberturaDias = cobertura,
                fechaAgotamiento = fechaAgotamiento,
                datosProveedor = datosProveedor,
                chips = chips
            )
        }

        // 5. Cobertura suficiente y sin riesgo de lote.
        val detalle = puntoPedidoCajas?.let {
            "Revisa cuando queden ${lenguaje.formatearEn(it, paqueteCompra)}."
        } ?: "No necesitas comprar todavía."
        return RecomendacionAnalitica(
            titulo = "No compres todavía",
            detalle = detalle,
            porque = porque,
            confianza = confianza,
            tono = TonoRecomendacion.VERDE,
            coberturaDias = cobertura,
            fechaAgotamiento = fechaAgotamiento,
            datosProveedor = datosProveedor,
            chips = chips
        )
    }

    /**
     * Fecha estimada de agotamiento.
     *
     * @param coberturaDias Días de stock, o null si no hay ventas.
     * @param ahoraMs Reloj base.
     * @return Fecha corta "dd/MM/yyyy" o "Sin fecha".
     */
    private fun fechaAgotamiento(coberturaDias: Int?, ahoraMs: Long): String {
        if (coberturaDias == null) return "Sin fecha"
        val fecha = Date(ahoraMs + coberturaDias.toLong() * 86_400_000L)
        return SimpleDateFormat("dd/MM/yyyy", Locale.US).format(fecha)
    }

    /**
     * Formatea una cantidad de días con singular y plural correctos.
     *
     * @param dias Días medidos (al menos 1).
     * @return Texto como "1 día" o "10 días".
     */
    private fun textoDias(dias: Int): String =
        if (dias == 1) "1 día" else "$dias días"
}
