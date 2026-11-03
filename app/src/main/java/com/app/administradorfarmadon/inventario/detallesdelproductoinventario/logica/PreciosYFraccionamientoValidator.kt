package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.crearproductogeneral.datos.CatalogoEmpaques


/**
 * Validador puro de reglas de negocio para políticas de precios y fraccionamiento.
 * Cero dependencias de UI. Fuente única de verdad matemática.
 */
object PreciosYFraccionamientoValidator {

    /**
     * Detalle de un error o advertencia en una presentación específica.
     *
     * @property presentacionId Identificador de la presentación afectada.
     * @property mensaje Explicación en lenguaje simple para el usuario.
     * @property esBloqueante true si impide guardar en Firebase; false si es solo aviso.
     */
    data class ErrorFila(
        val presentacionId: String,
        val mensaje: String,
        val esBloqueante: Boolean // true = no permite guardar, false = advertencia informativa
    )

    /**
     * Resultado consolidado de la validación de políticas de precios.
     *
     * @property esValidoParaGuardar true si no existen errores bloqueantes.
     * @property erroresPorId Mapa indexado por ID de presentación con sus observaciones.
     * @property hayVentaAPerdida true si al menos una presentación se vende por debajo del costo real.
     * @property hayNombresDuplicados true si existen nombres repetidos entre presentaciones.
     */
    data class ResultadoValidacion(
        val esValidoParaGuardar: Boolean,
        val erroresPorId: Map<String, List<ErrorFila>> = emptyMap(),
        val hayVentaAPerdida: Boolean = false,
        val hayNombresDuplicados: Boolean = false
    )

    /**
     * Métrica matemática unificada de rentabilidad y margen (SSOT R25 / Freno F1).
     *
     * @property costoUnitarioFisico Costo de adquisición por cada unidad base física.
     * @property costoProporcional Costo asignable a esta presentación según su contenido.
     * @property ganancia Utilidad bruta estimada monetaria (precioVenta - costoProporcional).
     * @property margenPorcentual Margen comercial porcentual sobre el precio de venta.
     */
    data class MetricasRentabilidad(
        val costoUnitarioFisico: Double,
        val costoProporcional: Double,
        val ganancia: Double,
        val margenPorcentual: Double
    )

    /**
     * Calcula la rentabilidad y margen comercial de una presentación de forma matemática y pura.
     * Fuente única de verdad para la lista, el detalle y las validaciones de negocio.
     *
     * @param costoBaseUnitario Costo del envase o lote maestro de referencia.
     * @param limiteContenidoMaestro Cantidad de unidades físicas del envase maestro.
     * @param cantidad Cantidad de unidades que contiene esta presentación.
     * @param precioVenta Precio de venta al público fijado.
     * @return [MetricasRentabilidad] con costo físico, costo proporcional, ganancia y margen porcentual.
     */
    fun calcularRentabilidad(
        costoBaseUnitario: Double,
        limiteContenidoMaestro: Double,
        cantidad: Double,
        precioVenta: Double
    ): MetricasRentabilidad {
        val limite = if (limiteContenidoMaestro > 0.0) limiteContenidoMaestro else 1.0
        // El costo base corresponde al envase completo: se reparte entre todo su
        // contenido, también cuando el envase pesa menos de 1 (ej. 0.5 g). Si se
        // dejara el costo completo, la ganancia y el margen quedarían inflados.
        val costoUnitarioFisico = costoBaseUnitario / limite
        val cant = if (cantidad > 0.0) cantidad else 1.0
        val costoProporcional = MonedaHelper.redondearMoneda(costoUnitarioFisico * cant)
        val ganancia = MonedaHelper.redondearMoneda(precioVenta - costoProporcional)
        val margenPorcentual = if (precioVenta > 0.0 && costoProporcional > 0.0001) {
            (ganancia / precioVenta) * 100.0
        } else {
            0.0
        }
        return MetricasRentabilidad(
            costoUnitarioFisico = costoUnitarioFisico,
            costoProporcional = costoProporcional,
            ganancia = ganancia,
            margenPorcentual = margenPorcentual
        )
    }

    /**
     * Valida precios y fraccionamiento (R25/F3).
     *
     * La moneda de los mensajes sale de la dueña única ([MonedaHelper], dato del
     * cliente) salvo que quien llame pase un símbolo explícito.
     *
     * @param presentaciones Presentaciones a validar.
     * @param costoBaseUnitario Costo unitario de referencia.
     * @param limiteContenidoMaestro Contenido del envase completo (0 = sin candado).
     * @param permiteFraccionar false si el producto es sellado.
     * @param monedaSimbolo Símbolo para los mensajes (por defecto, el del cliente).
     * @return Errores por presentación y si se puede guardar.
     */
    fun validar(
        presentaciones: List<PresentacionProducto>,
        costoBaseUnitario: Double,
        limiteContenidoMaestro: Double = 0.0,
        permiteFraccionar: Boolean = true,
        monedaSimbolo: String = MonedaHelper.simboloMoneda()
    ): ResultadoValidacion {
        if (presentaciones.isEmpty()) {
            return ResultadoValidacion(esValidoParaGuardar = false)
        }

        val erroresMap = mutableMapOf<String, MutableList<ErrorFila>>()
        val nombresRegistrados = mutableSetOf<String>()
        var hayBloqueante = false
        var hayPerdida = false
        var hayDuplicados = false

        val paqueteMayor = presentaciones.maxByOrNull { it.cantidad }
        val precioUnitarioReferencia = if (paqueteMayor != null && paqueteMayor.cantidad > 0 && paqueteMayor.precioventa > 0) {
            paqueteMayor.precioventa / paqueteMayor.cantidad
        } else 0.0

        for (pres in presentaciones) {
            val listaErrores = mutableListOf<ErrorFila>()
            val nombreLimpio = pres.nombre.trim().lowercase()

            // A. Validación de Nombre
            if (pres.nombre.isBlank()) {
                listaErrores.add(ErrorFila(pres.presentacionId, "El nombre no puede estar vacío", esBloqueante = true))
                hayBloqueante = true
            } else if (nombresRegistrados.contains(nombreLimpio)) {
                listaErrores.add(ErrorFila(pres.presentacionId, "Nombre duplicado: ya existe otra presentación llamada '${pres.nombre.trim()}'", esBloqueante = true))
                hayBloqueante = true
                hayDuplicados = true
            } else {
                nombresRegistrados.add(nombreLimpio)
            }

            // B. Validación de Contenido / Factor
            if (pres.cantidad <= 0) {
                listaErrores.add(ErrorFila(pres.presentacionId, "El contenido debe ser mayor a cero", esBloqueante = true))
                hayBloqueante = true
            } else if (limiteContenidoMaestro > 1 && pres.cantidad > limiteContenidoMaestro) {
                // Candado de la matemática de stock (UnidadVentaHelper): el factor de
                // conversión ES la presentación mayor; si una presentación supera el
                // contenido del envase recibido, cada venta descontaría fracciones
                // fantasmas y el stock físico dejaría de cuadrar. Se bloquea en raíz.
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "'${pres.nombre.ifBlank { "Esta presentación" }}' tiene ${pres.cantidad} y el envase completo trae $limiteContenidoMaestro. Una presentación no puede superar al envase; si vendes packs, registra esa entrada como envases aparte.",
                    esBloqueante = true
                ))
                hayBloqueante = true
            } else if (limiteContenidoMaestro > 1.0 && pres.cantidad == 1.0 && (pres.empaque.equals("Caja", ignoreCase = true) || pres.empaque.equals("Frasco", ignoreCase = true))) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Aviso: Has puesto '${pres.empaque}' con 1 unidad. Si entregas el envase completo, pon $limiteContenidoMaestro. Si es venta suelta, cambia el envase a 'Unidad' o 'Pastilla'.",
                    esBloqueante = false
                ))
            }
            // B2. Coherencia envase/unidad
            // B2b. Fraccionamiento bloqueado si el producto es sellado
            if (!permiteFraccionar && limiteContenidoMaestro > 1 && pres.cantidad < limiteContenidoMaestro && pres.cantidad > 0) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Producto sellado: no se puede vender fraccionado (${pres.cantidad} < $limiteContenidoMaestro). Crea uno a granel si necesitas fraccionar.",
                    esBloqueante = true
                ))
                hayBloqueante = true
            }
            if (pres.empaque.isNotBlank() && pres.unidadMedida.isNotBlank()) {
                val famPres = CatalogoEmpaques.detectarFamiliaFisica(pres.empaque, pres.unidadMedida)
                val empOkP = famPres.empaquesCompatibles.any { it.equals(pres.empaque, ignoreCase = true) }
                val uniOkP = famPres.unidadesCompatibles.any { it.equals(pres.unidadMedida, ignoreCase = true) }
                if (!empOkP || !uniOkP) {
                    // Nace compatible: si la ficha nació bien, esta incoherencia es error de tipeo y debe bloquear
                    listaErrores.add(ErrorFila(
                        pres.presentacionId,
                        "Envase '${pres.empaque}' no combina con unidad '${pres.unidadMedida}'. Usa: ${famPres.empaquesCompatibles.take(3).joinToString(", ")}",
                        esBloqueante = true
                    ))
                    hayBloqueante = true
                }
            }

            // B.2 Unicidad de códigos escritos: dos presentaciones con el MISMO código
            // propio hacen que la pistola cobre siempre la primera (precio equivocado).
            // Aquí se bloquea lo que la persona escribió repetido; la verificación del
            // código FINAL (derivados incluidos) vive en CodigoEtiquetaRegla.
            val codigoPropio = CodigoEtiquetaRegla.baseLimpia(pres.codigoBarras)
            if (codigoPropio.isNotBlank()) {
                val gemela = presentaciones.firstOrNull {
                    it.presentacionId != pres.presentacionId &&
                        CodigoEtiquetaRegla.baseLimpia(it.codigoBarras) == codigoPropio
                }
                if (gemela != null) {
                    listaErrores.add(ErrorFila(
                        pres.presentacionId,
                        "Código repetido: '${gemela.nombre.ifBlank { "otra presentación" }}' ya usa $codigoPropio. Cada presentación debe tener su propio código.",
                        esBloqueante = true
                    ))
                    hayBloqueante = true
                }
            }

            // C. Validación de Precio al Público (Blindaje contra NaN, Infinity y valores <= 0)
            if (pres.precioventa.isNaN() || pres.precioventa.isInfinite() || pres.precioventa <= 0.0) {
                listaErrores.add(ErrorFila(pres.presentacionId, "Debes asignar un precio de venta mayor a $monedaSimbolo ${MonedaHelper.formatearNumero(0.0)}", esBloqueante = true))
                hayBloqueante = true
            } else {
                // D. Validación de Venta a Pérdida vía SSOT
                val rentabilidad = calcularRentabilidad(
                    costoBaseUnitario = costoBaseUnitario,
                    limiteContenidoMaestro = limiteContenidoMaestro,
                    cantidad = pres.cantidad,
                    precioVenta = pres.precioventa
                )
                if (rentabilidad.costoProporcional > 0 && rentabilidad.ganancia < -0.009) {
                    val perdida = kotlin.math.abs(rentabilidad.ganancia)
                    listaErrores.add(ErrorFila(
                        pres.presentacionId,
                        "Venta a pérdida: Margen negativo (-$monedaSimbolo ${MonedaHelper.formatearNumero(perdida)})",
                        esBloqueante = false
                    ))
                    hayPerdida = true
                }

                // E. Validación de Coherencia Comercial (Fracción rinde menos que paquete mayor)
                val precioUnitario = pres.precioventa / if (pres.cantidad > 0.0) pres.cantidad else 1.0
                if (pres.presentacionId != paqueteMayor?.presentacionId && precioUnitarioReferencia > 0 && precioUnitario < precioUnitarioReferencia) {
                    listaErrores.add(ErrorFila(
                        pres.presentacionId,
                        "Precio unitario ($monedaSimbolo ${MonedaHelper.formatearNumero(precioUnitario)}) menor al paquete mayor ($monedaSimbolo ${MonedaHelper.formatearNumero(precioUnitarioReferencia)})",
                        esBloqueante = false
                    ))
                }

                // F. Validación de Monotonía Jerárquica (Un paquete más grande no puede costar menos o igual que una fracción menor)
                for (otra in presentaciones) {
                    if (pres.presentacionId != otra.presentacionId && pres.cantidad > otra.cantidad && pres.precioventa <= otra.precioventa && pres.precioventa > 0 && otra.precioventa > 0) {
                        listaErrores.add(ErrorFila(
                            pres.presentacionId,
                            "Inconsistencia: Contiene más unidades (${pres.cantidad}) pero cuesta igual o menos que '${otra.nombre.ifBlank { "otra presentación" }}': revisa promoción",
                            esBloqueante = false
                        ))
                    }
                }
            }

            if (listaErrores.isNotEmpty()) {
                erroresMap[pres.presentacionId] = listaErrores
            }
        }

        return ResultadoValidacion(
            esValidoParaGuardar = !hayBloqueante,
            erroresPorId = erroresMap,
            hayVentaAPerdida = hayPerdida,
            hayNombresDuplicados = hayDuplicados
        )
    }
}
