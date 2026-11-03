package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.LoteProducto
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * FUENTE ÚNICA de verdad para convertir entre:
 *   - UNIDAD FÍSICA de inventario (lo que el empleado cuenta al recibir: caja, blíster, frasco)
 *   - UNIDAD INTERNA de contenido (cápsula, pastilla, ml, g… la unidad más pequeña que se vende)
 *
 * REGLA DE ORO:
 *   lote.cantidad                   = unidades FÍSICAS (cajas, frascos, etc.)
 *   PresentacionProducto.cantidad   = unidades de CONTENIDO en esa presentación (tabletas, mL, etc.)
 *   factorContenido                 = cantidad de la presentación mayor
 *
 * EJEMPLO COMPLETO — Panadol 180 Tab, stock 3 Cajas:
 *   Vender "Caja"    (cantidad=180) → 180÷180 = 1.0 caja descontada → quedan 2 Cajas (360 Tab)
 *   Vender "Tableta" (cantidad=1)   → 1÷180   = 0.006 caja descontada → quedan 2.994 Cajas (539 Tab)
 *
 * Ninguna pantalla vuelve a implementar este cálculo por su cuenta (cero copias, cero drift).
 */
object UnidadVentaHelper {

    /**
     * Nº de unidades internas que contiene una unidad física de inventario,
     * expresado en la unidad en la que habla el producto.
     *
     * Prioridad de la unidad del producto:
     *  1) La que manda quien calcula ([unidadProducto], el `contenidoUnidad` real).
     *  2) Si no viene, la unidad escrita en el texto de contenido ("100 cápsulas").
     *  3) Si tampoco, la unidad de la primera presentación (comportamiento previo).
     *
     * Normalizar la presentación mayor a la MISMA unidad que el contenido evita
     * el error histórico de mezclar L con ml o mg con g: un jarabe de 1.5 L
     * descontaba 0.001 envases y una caja de 500 mg descontaba 500 cajas.
     *
     * @param contenidoTexto Texto del contenido del producto (puede traer unidad).
     * @param presentaciones Presentaciones vendibles del producto.
     * @param unidadProducto Unidad del contenido del producto (ej: "L", "mg", "Tab").
     * @return Factor de contenido en la unidad del producto (1.0 si no hay datos).
     */
    fun factorContenido(
        contenidoTexto: String?,
        presentaciones: List<PresentacionProducto>,
        unidadProducto: String = ""
    ): Double {
        val unidadDelProducto = unidadProducto.trim().ifBlank {
            (contenidoTexto?.let { extraerUnidadDeTexto(it) } ?: "").ifBlank {
                presentaciones.firstOrNull()?.unidadMedida ?: ""
            }
        }
        val perfilProd = PerfilUnidades.perfilDeUnidad(unidadDelProducto)

        // La presentación de mayor contenido, normalizada a la unidad del producto si son del mismo perfil,
        // para que el factor sea coherente aunque mezclen L/ml o kg/g entre presentaciones.
        val mayorPresentacion = presentaciones.maxByOrNull { p ->
            val perfilPres = PerfilUnidades.perfilDeUnidad(p.unidadMedida)
            if (perfilProd == perfilPres) {
                PerfilUnidades.normalizarA(p.cantidad.toDouble(), p.unidadMedida, unidadDelProducto)
            } else {
                p.cantidad.toDouble()
            }
        }?.let { p ->
            val perfilPres = PerfilUnidades.perfilDeUnidad(p.unidadMedida)
            if (perfilProd == perfilPres) {
                PerfilUnidades.normalizarA(p.cantidad.toDouble(), p.unidadMedida, unidadDelProducto)
            } else {
                p.cantidad.toDouble()
            }
        } ?: 0.0
        if (mayorPresentacion > 1) return mayorPresentacion

        // Si el producto habla en unidades de conteo (cápsulas, tabletas, etc.), extraer el número
        // del texto (ej: "100 cápsulas" → 100). Pero si es una unidad sellada líquida o peso
        // sin presentaciones mayores (ej: "1.5 Litros", "500 mg"), la unidad física es 1 envase.
        if (perfilProd == PerfilUnidades.PerfilFisico.CONTEO) {
            val numeroDelTexto = contenidoTexto
                ?.trim()
                ?.takeWhile { it.isDigit() || it == '.' || it == ',' }
                ?.replace(',', '.')
                ?.toDoubleOrNull()
            if (numeroDelTexto != null && numeroDelTexto > 1.0) return numeroDelTexto
        }

        return 1.0
    }

    /** Extrae la unidad si el texto de contenido la trae (ej: "1.5 Litros" → "Litros"). */
    private fun extraerUnidadDeTexto(texto: String): String {
        val partes = texto.trim().split(Regex("\\s+"))
        return if (partes.size > 1) partes.last() else ""
    }

    /**
     * Contenido de UN envase de inventario, expresado en la unidad BASE del producto.
     *
     * ¿Por qué existe? El stock se cuenta en envases (cajas, frascos) y las
     * presentaciones hablan en unidades de contenido (tabletas, ml, g). Comparar
     * "20" (cajas) contra "100" (tabletas de la caja) sin convertir inventa
     * alarmas falsas en caja; convertir con esta dueña única deja ambos lados
     * hablando el mismo idioma (F1/R3).
     *
     * Ej: "100" + "Tab" → 100; "1.5" + "L" → 1500 (base ml); "500" + "mg" → 0.5 (base g).
     *
     * @param contenidoTexto Contenido tal como lo escribió la persona ("100", "1.5", "100 cápsulas").
     * @param unidadContenido Unidad del contenido ("Tab", "L", "mg"); vacía = se lee del texto.
     * @param empaque Envase de la ficha, usado solo cuando no hay ninguna unidad.
     * @return Unidades base que trae un envase; 0.0 si con los datos disponibles no se puede saber.
     */
    fun contenidoBaseDeEnvase(
        contenidoTexto: String?,
        unidadContenido: String,
        empaque: String = ""
    ): Double {
        val numero = contenidoTexto
            ?.trim()
            ?.takeWhile { it.isDigit() || it == '.' || it == ',' }
            ?.replace(',', '.')
            ?.toDoubleOrNull()
            ?: return 0.0
        if (numero <= 0.0) return 0.0
        val unidad = unidadContenido.trim()
            .ifBlank { extraerUnidadDeTexto(contenidoTexto.orEmpty()) }
            .ifBlank { empaque.trim() }
        val base = PerfilUnidades.aUnidadBase(numero, unidad)
        return if (base > 0.0) base else 0.0
    }

    /**
     * Cuánto stock físico del lote consume una venta.
     * Ej: factor 100, vender 1 cápsula → 0.01 caja; vender 1 caja (100) → 1.0.
     */
    fun stockFisicoParaVender(cantidadUnidadesInternas: Double, factorContenido: Double): Double {
        if (cantidadUnidadesInternas <= 0.0) return 0.0
        val factor = factorContenido.coerceAtLeast(1.0)
        return (cantidadUnidadesInternas / factor).redondearA6()
    }

    /**
     * INVERSO de [stockFisicoParaVender]: cuántas unidades FÍSICAS entran al estante
     * al recibir [cantidad] unidades de una presentación de [contenidoPresentacion] unidades
     * internas cada una, cuando el lote se cuenta en la presentación de [factorContenidoInventario].
     *
     * REGLA DE ORO (la misma que la venta, solo que al revés):
     *   recibir 2 Cajas (contenido 100) con inventario en Cajas (factor 100) → 2.0 cajas al lote
     *   recibir 5 Blísteres (contenido 10) con inventario en Cajas (factor 100) → 0.5 cajas al lote
     *   factor 1 (producto suelto) → 12 unidades → 12.0 al lote
     *
     * NUNCA multiplicar por el factor para escribir el lote: eso mezclaría cápsulas con cajas.
     */
    fun unidadesFisicasParaEstante(
        cantidad: Double,
        contenidoPresentacion: Double,
        factorContenidoInventario: Double
    ): Double {
        if (cantidad <= 0.0) return 0.0
        val factorInv = factorContenidoInventario.coerceAtLeast(1.0)
        val contenido = contenidoPresentacion.coerceAtLeast(1.0)
        return ((cantidad * contenido) / factorInv).redondearA6()
    }

    /**
     * Costo real de una unidad interna a partir del costo de la unidad física.
     * Ej: caja $10 con 100 cápsulas → $0.10 cápsula. Siempre dividir, nunca multiplicar.
     */
    fun costoPorUnidadInterna(costoFisicoUnitario: Double, factorContenido: Double): Double {
        val factor = factorContenido.coerceAtLeast(1.0)
        return (costoFisicoUnitario / factor).redondearA6()
    }

    /**
     * Coherencia de fraccionamiento (R3):
     * Si se vende menos que una unidad física completa y el producto es sellado → inválido.
     */
    fun esFraccionCoherente(
        cantidadUnidadesInternas: Double,
        factorContenido: Double,
        permiteFraccionar: Boolean
    ): Boolean {
        if (cantidadUnidadesInternas <= 0.0) return false
        val factor = factorContenido.coerceAtLeast(1.0)
        val esFraccion = cantidadUnidadesInternas < factor
        return !esFraccion || permiteFraccionar
    }

    // ── DESCUENTO DE STOCK AL VENDER (cimiento para el módulo de ventas) ───

    /**
     * Qué lote y cuánto descontar de él.
     * El módulo de ventas aplica esta lista directamente a Firestore.
     */
    data class DescuentoLote(
        val loteId: String,
        val loteNumero: String,
        val cantidadADescontar: Double  // en unidades físicas (cajas)
    )

    /**
     * Calcula exactamente qué lotes descontar y cuánto, aplicando FEFO
     * (el que vence antes = sale primero), para una venta de [presentacion].
     *
     * @return Result.success(lista) si hay stock. Result.failure(mensaje claro) si no alcanza.
     *
     * EJEMPLO — Panadol 180 Tab. Lote A=1 caja (vence antes), Lote B=2 cajas:
     *   Vender "1 Tableta suelta" (cantidad=1):
     *     fisicoTotal = 1÷180 = 0.00556 → DescuentoLote(LoteA, 0.00556) ✅
     *   Vender "1 Caja" (cantidad=180):
     *     fisicoTotal = 1.0 → DescuentoLote(LoteA, 1.0) ✅
     *   Vender "2 Cajas" (cantidad=360):
     *     fisicoTotal = 2.0 → DescuentoLote(LoteA, 1.0) + DescuentoLote(LoteB, 1.0) ✅
     */
    fun calcularDescuentoFEFO(
        producto: MoldeProductos,
        presentacion: PresentacionProducto
    ): Result<List<DescuentoLote>> {
        // Unidad en la que "habla" el producto (L, ml, kg, g, Tab...). El usuario la ve así.
        val unidadProducto = producto.contenidoUnidad.ifBlank { producto.empaque }
        // El factor se expresa en ESA misma unidad: numerador y divisor hablan igual.
        val factor = factorContenido(producto.contenido, producto.presentaciones, unidadProducto)

        // Normalizar la presentación vendida a la unidad del producto (R3/cerebro 04):
        // si el producto está en "L" y venden "vaso 100 ml", convertir 100 ml → 0.1 L
        // antes de descontar. Así el consumo coincide física y matemáticamente sin importar
        // cómo escribió el usuario (L, ml, kg, g). El usuario nunca ve ml sueltos.
        val cantidadEnUnidadProducto = PerfilUnidades.normalizarA(
            presentacion.cantidad.toDouble(),
            presentacion.unidadMedida,
            unidadProducto
        )
        val fisicoTotal = stockFisicoParaVender(cantidadEnUnidadProducto, factor)

        // 2. Validar stock suficiente en lotes VIGENTES (R3/Sanitaria/Negocio: muestras y productos con costo 0 son vendibles)
        val vendibles = producto.lotes.values.filter { lote ->
            val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, producto.diasAlertaVencimiento)
            lote.cantidad > 0.0 && (estado == EstadoVencimientoLote.VIGENTE || estado == EstadoVencimientoLote.POR_VENCER)
        }
        val stockDisponible = vendibles.sumOf { it.cantidad.coerceAtLeast(0.0) }
        val stockVencido = producto.lotes.values.filter { lote ->
            val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, producto.diasAlertaVencimiento)
            estado == EstadoVencimientoLote.VENCIDO && lote.cantidad > 0.0
        }.sumOf { it.cantidad }
        val stockIlegible = producto.lotes.values.filter { lote ->
            val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, producto.diasAlertaVencimiento)
            (estado == EstadoVencimientoLote.FECHA_ILEGIBLE || estado == EstadoVencimientoLote.SIN_FECHA) && lote.cantidad > 0.0
        }.sumOf { it.cantidad }

        if (stockDisponible < fisicoTotal) {
            val disponibleContenido = (stockDisponible * factor).toLong()
            val unidad = producto.contenidoUnidad.ifBlank { producto.empaque.ifBlank { "unidades" } }
            val mensaje = when {
                stockDisponible <= 0.0 && stockIlegible > 0.0 -> {
                    "El producto '${producto.nombre}' no tiene una fecha de vencimiento legible. No se puede vender en mostrador. Corrige la fecha en Inventario."
                }
                stockDisponible <= 0.0 && stockVencido > 0.0 -> {
                    "El stock de '${producto.nombre}' está vencido. Retíralo del anaquel (Inventario → Merma)."
                }
                stockDisponible <= 0.0 -> "Producto agotado."
                else -> "Stock insuficiente: quedan $disponibleContenido $unidad disponibles."
            }
            return Result.failure(Exception(mensaje))
        }

        // 3. ORDEN DE CONSUMO — CONTRATO PARA EL POS:
        //    a) PRIORIDAD DEL DUEÑO: si marcó un lote prioritario (con existencia y vigente), sale primero.
        //    b) Resto y sin prioridad: FEFO (primero vence, primero sale).
        //    El dueño decide su estrategia; el sistema la ejecuta sin preguntar en caja.
        val lotesEnOrden = run {
            val ordenados = vendibles.sortedBy { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
            val prioId = producto.lotePrioritarioId.trim()
            val prioritario = ordenados.firstOrNull {
                it.loteId.equals(prioId, ignoreCase = true) || it.numero.equals(prioId, ignoreCase = true)
            }
            if (prioritario != null) listOf(prioritario) + ordenados.filter { it != prioritario } else ordenados
        }

        var restaPorDescontar = fisicoTotal
        val descuentos = mutableListOf<DescuentoLote>()

        for (lote in lotesEnOrden) {
            if (restaPorDescontar <= 0.0) break
            val descuentoEnEsteLote = minOf(lote.cantidad, restaPorDescontar).redondearA6()
            descuentos.add(
                DescuentoLote(
                    loteId = lote.loteId.ifBlank { FechaVencimientoHelper.llaveLote(lote.numero) },
                    loteNumero = lote.numero,
                    cantidadADescontar = descuentoEnEsteLote
                )
            )
            restaPorDescontar = (restaPorDescontar - descuentoEnEsteLote).redondearA6()
        }

        return Result.success(descuentos)
    }
    private fun Double.redondearA6(): Double =
        kotlin.math.round(this * 1_000_000.0) / 1_000_000.0

    /**
     * Orden de consumo: prioridad del dueño primero, resto FEFO (vence antes,
     * sale antes). Fuente única para no bifurcar el criterio.
     */
    private fun lotesEnOrdenPrioritario(
        lotes: List<LoteProducto>,
        prioId: String
    ): List<LoteProducto> {
        val ordenados = lotes.sortedBy { FechaVencimientoHelper.diasHastaVencer(it.vencimiento) ?: Int.MAX_VALUE }
        if (prioId.isBlank()) return ordenados
        val prioritario = ordenados.firstOrNull {
            it.loteId.equals(prioId, ignoreCase = true) || it.numero.equals(prioId, ignoreCase = true)
        }
        return if (prioritario != null) {
            listOf(prioritario) + ordenados.filter { it != prioritario }
        } else {
            ordenados
        }
    }
}
