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
    internal val ENVASES_MAESTROS = setOf(
        "unidad", "und", "u", "botella", "frasco", "tubo", "caja", "pote",
        "galon", "sobre", "ampolla", "sachet", "lata", "tarro", "spray",
        "inhalador", "paquete", "bolsa", "bulto", "blister", "tira"
    )

    /**
     * Normaliza un nombre de envase o unidad eliminando tildes y plurales
     * simples (`botellas` -> `botella`) para comparar presentaciones equivalentes.
     */
    internal fun normalizarTokenEmpaque(texto: String): String {
        val base = texto.trim().lowercase()
            .replace("á", "a")
            .replace("é", "e")
            .replace("í", "i")
            .replace("ó", "o")
            .replace("ú", "u")
        if (base.length <= 3) return base
        if (base.endsWith("es") && base.dropLast(2) in ENVASES_MAESTROS) {
            return base.dropLast(2)
        }
        if (base.endsWith("s") && base.dropLast(1) in ENVASES_MAESTROS) {
            return base.dropLast(1)
        }
        return when {
            base.endsWith("es") && base.length > 5 -> base.dropLast(2)
            base.endsWith("s") -> base.dropLast(1)
            else -> base
        }
    }

    /**
     * Determina si [presentacion] representa al envase maestro completo del
     * producto (por ejemplo `Botella` guardada con `cantidad = 1.0` en un
     * producto de `750 ml`), evitando dividir `1` entre `750` como si fuese
     * `1 ml`.
     *
     * @param presentacion Presentación evaluada.
     * @param empaqueMaestro Nombre del envase maestro en la ficha (ej. "Botella").
     * @param contenidoMaestroTexto Contenido del envase maestro (ej. "750").
     * @param unidadContenidoMaestro Unidad del contenido maestro (ej. "ml").
     */
    fun esPresentacionEnvaseMaestro(
        presentacion: PresentacionProducto,
        empaqueMaestro: String,
        contenidoMaestroTexto: String?,
        unidadContenidoMaestro: String
    ): Boolean {
        val qty = presentacion.cantidad.toDouble()
        if (!qty.isFinite() || qty <= 0.0) return false
        val empMaestro = normalizarTokenEmpaque(empaqueMaestro)
        val empPres = normalizarTokenEmpaque(
            presentacion.empaque.ifBlank {
                presentacion.nombre.substringBefore(" x", presentacion.nombre).trim()
            }
        )
        val unidadPres = presentacion.unidadMedida.trim()
        val unidadProd = unidadContenidoMaestro.trim()
        val perfilProd = PerfilUnidades.perfilDeUnidad(unidadProd)
        val perfilPres = PerfilUnidades.perfilDeUnidad(unidadPres)
        val contenidoNum = contenidoMaestroTexto
            ?.trim()
            ?.takeWhile { it.isDigit() || it == '.' || it == ',' }
            ?.replace(',', '.')
            ?.toDoubleOrNull()
            ?: 1.0

        val mismoEmpaque = empMaestro.isNotBlank() && empPres == empMaestro
        val tokenUnidadPres = normalizarTokenEmpaque(unidadPres)
        val presEsConteoEnvase = unidadPres.isBlank() ||
            tokenUnidadPres == empMaestro ||
            tokenUnidadPres in ENVASES_MAESTROS

        // 1. Mismo empaque que el envase maestro y contado en envases (`<= 1.0` envase),
        // evitando confundir presentaciones pesadas en submultiplos reales (`0.5 g` = `500 mg`).
        if (mismoEmpaque && qty <= 1.0 && perfilPres != PerfilUnidades.PerfilFisico.LIQUIDO &&
            perfilPres != PerfilUnidades.PerfilFisico.PESO && presEsConteoEnvase
        ) {
            return true
        }

        val esContinuo = perfilProd == PerfilUnidades.PerfilFisico.LIQUIDO ||
            perfilProd == PerfilUnidades.PerfilFisico.PESO
        val cantEnUnidadProd = PerfilUnidades.normalizarA(qty, unidadPres, unidadProd)
        val nombreLower = presentacion.nombre.trim().lowercase()
        val unidadProdLower = unidadProd.lowercase()
        val declaraSubunidadUno = unidadProdLower.isNotBlank() && (
            nombreLower.contains("1 $unidadProdLower") ||
                nombreLower.contains("1$unidadProdLower")
            )

        // 2. Líquido/peso cuya presentación tiene el mismo empaque y quedó guardada con `cantidad == 1.0`
        // (aunque `unidadMedida` haya heredado `"ml"` o `"g"`), salvo que declare explícitamente `"1 ml"`.
        if (esContinuo && mismoEmpaque && cantEnUnidadProd <= 1.0 && contenidoNum > 1.0 && !declaraSubunidadUno) {
            return true
        }

        // 3. Líquido/peso con cantidad 1.0 expresada en unidad discreta de envase o vacía.
        if (esContinuo && qty == 1.0 && perfilPres != perfilProd && presEsConteoEnvase) {
            return true
        }

        return false
    }

    /**
     * Verdadero si [presentacion] expresa su cantidad directamente en envases
     * discretos (por ejemplo "Caja x 6 Botellas") sobre un producto de contenido
     * líquido o en peso (`ml`, `L`, `g`, `kg`), de modo que no debe dividirse
     * entre `factorContenido` (`750 ml`).
     */
    internal fun esCantidadMedidaEnEnvases(
        presentacion: PresentacionProducto,
        empaqueMaestro: String,
        unidadContenidoMaestro: String
    ): Boolean {
        val perfilProd = PerfilUnidades.perfilDeUnidad(unidadContenidoMaestro)
        if (perfilProd != PerfilUnidades.PerfilFisico.LIQUIDO &&
            perfilProd != PerfilUnidades.PerfilFisico.PESO
        ) {
            return false
        }
        val unidadPres = presentacion.unidadMedida.trim()
        val perfilPres = PerfilUnidades.perfilDeUnidad(unidadPres)
        if (perfilPres == perfilProd) return false
        val tokenUnidad = normalizarTokenEmpaque(unidadPres)
        val tokenMaestro = normalizarTokenEmpaque(empaqueMaestro)
        return unidadPres.isBlank() || tokenUnidad == tokenMaestro || tokenUnidad in ENVASES_MAESTROS
    }

    /**
     * Unidades físicas del lote maestro equivalentes a 1 unidad de [presentacion].
     * Garantiza que un envase maestro completo (`Botella` en `Alcohol 750 ml`)
     * equivalga siempre a `1.0` unidad física y nunca a `1/750`.
     */
    fun resolverFisicoPorUnidad(
        producto: MoldeProductos,
        presentacion: PresentacionProducto
    ): Double {
        if (esPresentacionEnvaseMaestro(
                presentacion = presentacion,
                empaqueMaestro = producto.empaque,
                contenidoMaestroTexto = producto.contenido,
                unidadContenidoMaestro = producto.contenidoUnidad
            )
        ) {
            return 1.0
        }
        if (esCantidadMedidaEnEnvases(presentacion, producto.empaque, producto.contenidoUnidad)) {
            return presentacion.cantidad.toDouble().coerceAtLeast(0.0)
        }
        val unidadProducto = producto.contenidoUnidad.ifBlank { producto.empaque }
        val factor = factorContenido(producto.contenido, producto.presentaciones, unidadProducto)
        val cantUnidadProd = PerfilUnidades.normalizarA(
            presentacion.cantidad.toDouble(),
            presentacion.unidadMedida,
            unidadProducto
        )
        return stockFisicoParaVender(cantUnidadProd, factor).coerceAtLeast(0.0)
    }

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
    @JvmOverloads
    fun calcularDescuentoFEFO(
        producto: MoldeProductos,
        presentacion: PresentacionProducto,
        cantidadUnidades: Int = 1,
        loteInicialNumero: String = ""
    ): Result<List<DescuentoLote>> {
        val fisicoUnitario = resolverFisicoPorUnidad(producto, presentacion)
        val fisicoTotal = kotlin.math.round(
            (fisicoUnitario * cantidadUnidades.coerceAtLeast(1)) * 1_000_000.0
        ) / 1_000_000.0

        // 2. Validar stock suficiente en lotes VIGENTES y VALORIZADOS.
        //    Las muestras o lotes sin costo no se venden por POS: no ensucian
        //    el margen ni el costo real. Si el producto tiene precio de compra
        //    de referencia, el lote sin costo explícito sí puede venderse con
        //    ese costo (contrato de ContratoOperativoVentaInventarioTest).
        //    La regla vive en VendibilidadLote: la caja, la ficha y la prioridad
        //    de lote responden exactamente lo mismo.
        val lotesConStock = producto.lotes.values.filter { it.cantidad > 0.0 }
        val lotesRetirados = lotesConStock.filter { it.retiroLoteActivo }
        val vendibles = lotesConStock.filter { lote ->
            VendibilidadLote.esVendible(
                lote = lote,
                precioCompraReferencia = producto.precioCompra,
                diasAlerta = producto.diasAlertaVencimiento
            )
        }
        if (vendibles.isEmpty() && lotesRetirados.isNotEmpty()) {
            val lote = lotesRetirados.first()
            return Result.failure(
                Exception(
                    "El lote '${lote.numero}' de '${producto.nombre}' está retirado. No se puede vender."
                )
            )
        }
        val noValorizadosVigentes = lotesConStock.filter { lote ->
            val estado = FechaVencimientoHelper.clasificarLote(lote.vencimiento, producto.diasAlertaVencimiento)
            val vigente = estado == EstadoVencimientoLote.VIGENTE || estado == EstadoVencimientoLote.POR_VENCER
            val sinCosto = lote.noValorizado ||
                (CostoRealLote.costoUnitario(lote) <= 0.0 && producto.precioCompra <= 0.0)
            vigente && sinCosto
        }
        if (vendibles.isEmpty() && noValorizadosVigentes.isNotEmpty()) {
            val lote = noValorizadosVigentes.first()
            val cero = com.app.administradorfarmadon.base_datos.MonedaHelper.formatearSimple(0.0)
            return Result.failure(
                Exception(
                    "El lote '${lote.numero}' de '${producto.nombre}' no tiene costo registrado ($cero). " +
                        "Registra la compra o valoriza el lote antes de venderlo."
                )
            )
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
            val esEnEnvases = esPresentacionEnvaseMaestro(
                presentacion = presentacion,
                empaqueMaestro = producto.empaque,
                contenidoMaestroTexto = producto.contenido,
                unidadContenidoMaestro = producto.contenidoUnidad
            ) || esCantidadMedidaEnEnvases(
                presentacion = presentacion,
                empaqueMaestro = producto.empaque,
                unidadContenidoMaestro = producto.contenidoUnidad
            )
            val unidadProd = producto.contenidoUnidad.ifBlank { producto.empaque }
            val factor = factorContenido(producto.contenido, producto.presentaciones, unidadProd)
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
                esEnEnvases -> {
                    "Stock insuficiente: quedan ${FormatoCantidadInventario.formatear(stockDisponible, producto)} disponibles."
                }
                else -> "Stock insuficiente: quedan $disponibleContenido $unidad disponibles."
            }
            return Result.failure(Exception(mensaje))
        }

        // 3. ORDEN DE CONSUMO — CONTRATO PARA EL POS:
        //    a) LOTE ELEGIDO EN EL CARRITO ([loteInicialNumero]): es el lote
        //       físico que la cajera va a dispensar en esta venta; sale
        //       primero y el resto sigue FEFO. Si ya no existe o no es
        //       vendible, se ignora sin romper la venta.
        //    b) PRIORIDAD DEL DUEÑO: si marcó un lote prioritario (con existencia y vigente), sale primero.
        //    c) Resto y sin prioridad: FEFO (primero vence, primero sale).
        //    El dueño decide su estrategia; el sistema la ejecuta sin preguntar en caja.
        val lotesEnOrden = run {
            val ordenados = OrdenLotesFefo.ordenar(vendibles)
            val buscado = loteInicialNumero.trim()
            val elegido = if (buscado.isNotBlank()) {
                ordenados.firstOrNull {
                    it.numero.equals(buscado, ignoreCase = true) || it.loteId.equals(buscado, ignoreCase = true)
                }
            } else null
            val prioId = producto.lotePrioritarioId.trim()
            val prioritario = ordenados.firstOrNull {
                it.loteId.equals(prioId, ignoreCase = true) || it.numero.equals(prioId, ignoreCase = true)
            }
            val cola = ordenados.filter { it != elegido && it != prioritario }
            (listOfNotNull(elegido, prioritario) + cola).distinct()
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
        val ordenados = OrdenLotesFefo.ordenar(lotes)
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
