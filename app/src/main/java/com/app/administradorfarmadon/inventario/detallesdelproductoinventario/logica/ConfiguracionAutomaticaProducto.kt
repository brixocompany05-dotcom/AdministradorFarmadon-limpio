package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.logica.LenguajeProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.stockDisponibleFisico
import com.app.administradorfarmadon.inventario.compartido.modelo.stockVendible
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Sugerencia automática de dos ajustes operativos del producto.
 *
 * Solo propone `stockMinimoBase` y `diasAlertaVencimiento`. Nunca toca precio,
 * código, ubicación, estado, lotes ni FEFO: esas decisiones no se deducen de
 * las ventas.
 *
 * @param stockMinimoBase Mínimo sugerido en cajas del envase maestro; null si
 *   faltan datos para calcularlo.
 * @param diasAlertaVencimiento Días de aviso sugeridos; null si faltan datos.
 * @param motivo Explicación corta con los números reales que sostienen la
 *   sugerencia.
 */
data class SugerenciaConfiguracionProducto(
    val stockMinimoBase: Double?,
    val diasAlertaVencimiento: Int?,
    val motivo: String,
    val ventasNetas30Dias: Int = 0,
    val muestrasReposicion: Int = 0
) {
    /** true cuando al menos uno de los dos ajustes tiene un valor sugerido. */
    val tieneSugerencia: Boolean
        get() = stockMinimoBase != null || diasAlertaVencimiento != null
}

/**
 * Decisión de aplicar o no un ajuste automático en este momento.
 *
 * @param aplicar true solo cuando hay datos confiables y el cambio es seguro.
 * @param stockMinimoBase Mínimo final, ya limitado por el paso máximo.
 * @param diasAlertaVencimiento Aviso final, ya limitado por el paso máximo.
 * @param motivo Explicación corta de la decisión.
 */
data class DecisionAutoConfiguracion(
    val aplicar: Boolean,
    val stockMinimoBase: Double?,
    val diasAlertaVencimiento: Int?,
    val motivo: String
)

/**
 * Motor determinista de configuración automática.
 *
 * Reglas:
 * - Sin entrega medida se usa una cobertura operativa de 15 días; el
 *   proveedor solo afina el cálculo, nunca lo bloquea.
 * - Un producto agotado no baja el mínimo: las ventas perdidas no se ven en
 *   el histórico y bajar el punto de pedido lo dejaría más corto al reponer.
 * - Con ventas: mínimo = demanda durante la entrega + colchón estadístico,
 *   redondeado hacia arriba a la caja maestra y acotado a 90 días de demanda.
 * - Sin ventas: mínimo 1 caja y aviso de vencimiento largo (120 días) para
 *   revisar el lote antes de que caduque sin perder una venta si reaparece.
 * - El aviso de vencimiento se redondea a 30/60/90/120 días según la entrega.
 */
object ConfiguracionAutomaticaProducto {

    /** Nivel de servicio interno para el colchón (95%). */
    const val Z_SERVICIO_95 = 1.65

    /** Tope del mínimo sugerido: 90 días de demanda. */
    const val DIAS_MAXIMOS_MINIMO = 90.0

    /** Espera mínima entre dos ajustes automáticos del mismo producto. */
    const val INTERVALO_MINIMO_MS = 7L * 24L * 60L * 60L * 1000L

    /** Paso máximo del aviso de vencimiento en una sola aplicación. */
    const val PASO_MAXIMO_DIAS = 30

    /** Mínimo operativo para no dejar el producto sin señal de reposición. */
    const val MINIMO_OPERATIVO_CAJAS = 1.0

    /**
     * Cobertura operativa cuando el producto se compra sin proveedor fijo o
     * todavía no hay entregas medidas. No es una predicción: es la ventana
     * que se cubre con la rotación real mientras se aprende la entrega.
     */
    const val DIAS_COBERTURA_SIN_ENTREGA = 15

    /**
     * Dice si el producto ya toca revisarse en el barrido del catálogo.
     *
     * Solo se revisan productos activos, con el ajuste encendido y cuya
     * fecha de próxima revisión ya venció. Un producto sin fecha (fichas
     * anteriores al barrido) queda pendiente de inmediato.
     *
     * @param producto Ficha con estado, preferencia y fecha de revisión.
     * @param ahoraMs Hora corregida del servidor.
     * @return true si el barrido debe calcular y guardar una decisión.
     */
    fun debeRevisarse(producto: MoldeProductos, ahoraMs: Long): Boolean =
        producto.activo &&
            producto.configuracionAutomatica &&
            producto.proximaRevisionAutomaticaMs <= ahoraMs

    /**
     * Decide si corresponde aplicar el ajuste automático ahora.
     *
     * No aplica si el producto lo tiene apagado, si hay pocas ventas o pocos
     * pedidos, si el último ajuste fue reciente o si no hay entrega medida.
     * Cuando aplica, limita el cambio para no dar saltos bruscos.
     *
     * @param producto Ficha con la configuración vigente y su marca de tiempo.
     * @param resumen Cálculo real de los últimos 30 días.
     * @param ritmo Ritmo medido del proveedor.
     * @param ahoraMs Reloj actual.
     * @return Decisión con los valores finales y su motivo.
     */
    fun decidirAuto(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion?,
        ahoraMs: Long
    ): DecisionAutoConfiguracion {
        if (!producto.configuracionAutomatica) {
            return DecisionAutoConfiguracion(false, null, null, "El ajuste automático está apagado.")
        }
        val sinVentas = resumen.ventasNetas30Dias <= 0
        if (!sinVentas && resumen.ventasNetas30Dias < 3) {
            return DecisionAutoConfiguracion(
                false, null, null,
                "Aún hay pocas ventas netas para ajustar sin adivinar."
            )
        }
        if (producto.configuracionAutoAplicadaMs > 0L &&
            ahoraMs - producto.configuracionAutoAplicadaMs < INTERVALO_MINIMO_MS
        ) {
            return DecisionAutoConfiguracion(
                false, null, null,
                "El último ajuste automático fue reciente; se revisa de nuevo en unos días."
            )
        }

        val sugerencia = calcular(producto, resumen, ritmo)
        if (!sugerencia.tieneSugerencia) {
            return DecisionAutoConfiguracion(false, null, null, sugerencia.motivo)
        }

        val actualMinimo = producto.stockMinimoBase.coerceAtLeast(0.0)
        // Un agotado no prueba que la demanda bajó: las ventas perdidas no
        // aparecen en el histórico. No se baja el mínimo hasta reponer y
        // volver a medir con el producto disponible.
        val stockAgotado = producto.stockVendible <= 0.001
        val sugerenciaBaja = (sugerencia.stockMinimoBase ?: actualMinimo) < actualMinimo - 0.001
        if (stockAgotado && resumen.ventasNetas30Dias > 0 && sugerenciaBaja) {
            return DecisionAutoConfiguracion(
                false,
                null,
                null,
                "El producto está agotado: no bajo el mínimo mientras no se reponga; las ventas perdidas no se ven en el histórico."
            )
        }

        val objetivoMinimo = (sugerencia.stockMinimoBase ?: actualMinimo)
            .coerceAtLeast(MINIMO_OPERATIVO_CAJAS)
        val pasoMinimo = maxOf(1.0, actualMinimo * 0.5)
        val minimoFinal = ceil(
            objetivoMinimo.coerceIn(
                (actualMinimo - pasoMinimo).coerceAtLeast(MINIMO_OPERATIVO_CAJAS),
                actualMinimo + pasoMinimo
            )
        ).coerceAtLeast(MINIMO_OPERATIVO_CAJAS)

        val actualDias = producto.diasAlertaVencimiento.coerceIn(30, 120)
        val objetivoDias = (sugerencia.diasAlertaVencimiento ?: actualDias)
            .coerceIn(30, 120)
        val diasFinal = objetivoDias.coerceIn(
            (actualDias - PASO_MAXIMO_DIAS).coerceAtLeast(30),
            (actualDias + PASO_MAXIMO_DIAS).coerceAtMost(120)
        )

        val cambiaMinimo = kotlin.math.abs(minimoFinal - actualMinimo) > 0.001
        val cambiaDias = diasFinal != actualDias
        if (!cambiaMinimo && !cambiaDias) {
            return DecisionAutoConfiguracion(
                false, null, null,
                "La configuración ya coincide con la sugerencia."
            )
        }

        val lenguaje = LenguajeProducto(producto)
        val metaMinimo = sugerencia.stockMinimoBase ?: actualMinimo
        val metaDias = sugerencia.diasAlertaVencimiento ?: actualDias
        return DecisionAutoConfiguracion(
            aplicar = true,
            stockMinimoBase = minimoFinal,
            diasAlertaVencimiento = diasFinal,
            motivo = "Ajuste automático: quedó en ${lenguaje.formatear(minimoFinal)} y " +
                "$diasFinal días; meta ${lenguaje.formatear(metaMinimo)} y $metaDias días, " +
                "en pasos seguros."
        )
    }

    /**
     * Calcula la sugerencia para un producto.
     *
     * @param producto Ficha con stock y presentaciones.
     * @param resumen Cálculo real de los últimos 30 días.
     * @param ritmo Ritmo medido del proveedor; null si no hay historial.
     * @return Sugerencia con su motivo; sin datos devuelve valores null.
     */
    fun calcular(
        producto: MoldeProductos,
        resumen: ResumenAnaliticaProducto,
        ritmo: RitmoReposicion?
    ): SugerenciaConfiguracionProducto {
        val lenguaje = LenguajeProducto(producto)
        val ventasNetas = resumen.ventasNetas30Dias
        val muestras = ritmo?.muestrasReposicion ?: 0
        val leadMedido = ritmo?.tiempoReposicionDias
        val entregaMedida = leadMedido != null
        val lead = leadMedido ?: DIAS_COBERTURA_SIN_ENTREGA

        val perfil = MotorAdaptativoProducto.evaluar(producto, resumen, lead)
        val diasAvisoBase = diasAvisoParaEntrega(lead)
        val diasAviso = (diasAvisoBase + perfil.adelantarDiasVencimiento).coerceIn(30, 120)
        val venta = resumen.totalConsumoFisico30Dias

        if (venta <= 0.001) {
            val diasLargo = 120
            return SugerenciaConfiguracionProducto(
                stockMinimoBase = 1.0,
                diasAlertaVencimiento = diasLargo,
                motivo = "Sin ventas netas en 30 días: mantén 1 caja como piso de seguridad para no perder una venta si reaparece y avisa el vencimiento con $diasLargo días. ${perfil.resumenEjecutivo}",
                ventasNetas30Dias = ventasNetas,
                muestrasReposicion = muestras
            )
        }

        val velocidad = perfil.velocidadAdaptativaDiaria.coerceAtLeast(venta / 30.0)
        val sigmaDemanda = resumen.desviacionDiariaFisica
        val sigmaEntrega = ritmo?.variabilidadReposicionDias ?: 0.0
        val colchon = perfil.factorServicioZ * sqrt(
            lead * sigmaDemanda * sigmaDemanda +
                velocidad * velocidad * sigmaEntrega * sigmaEntrega
        )
        val minimoCalculado = ceil(velocidad * lead + colchon).coerceAtLeast(1.0)
        val tope = ceil(velocidad * DIAS_MAXIMOS_MINIMO).coerceAtLeast(1.0)
        val minimo = minimoCalculado.coerceAtMost(tope)

        val motivo = if (entregaMedida) {
            "Salud ${perfil.indiceSalud}/100 · Con ${lenguaje.formatear(venta)} en 30 días y entrega de ${textoDias(lead)}, " +
                "el mínimo sugerido es ${lenguaje.formatear(minimo)} y el aviso $diasAviso días. ${perfil.resumenEjecutivo}"
        } else {
            "Salud ${perfil.indiceSalud}/100 · Sin entrega medida: con ${lenguaje.formatear(venta)} en 30 días y cobertura de " +
                "$lead días, el mínimo sugerido es ${lenguaje.formatear(minimo)} y el aviso $diasAviso días. ${perfil.resumenEjecutivo}"
        }

        return SugerenciaConfiguracionProducto(
            stockMinimoBase = minimo,
            diasAlertaVencimiento = diasAviso,
            motivo = motivo,
            ventasNetas30Dias = ventasNetas,
            muestrasReposicion = muestras
        )
    }

    /**
     * Redondea el aviso de vencimiento a los valores que ofrece la pantalla.
     *
     * @param lead Días de entrega del proveedor.
     * @return 30, 60, 90 o 120 días.
     */
    private fun diasAvisoParaEntrega(lead: Int): Int = when {
        lead <= 15 -> 30
        lead <= 30 -> 60
        lead <= 60 -> 90
        else -> 120
    }

    /**
     * Texto de días con singular y plural correctos.
     *
     * @param dias Cantidad de días.
     * @return "1 día" o "10 días".
     */
    private fun textoDias(dias: Int): String =
        if (dias == 1) "1 día" else "$dias días"
}
