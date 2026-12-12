package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.base_datos.MonedaHelper
import com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica.CodigoEtiquetaRegla
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.JerarquiaEmpaques
import com.app.administradorfarmadon.inventario.compartido.logica.PerfilUnidades
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico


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
     * @param unidadCantidad Unidad de [cantidad] ("L", "mg"); vacía si ya viene en la unidad del envase maestro.
     * @param unidadMaestra Unidad con la que se declara el envase maestro; junto con la anterior
     *        reparte el costo aunque la presentación hable en otra unidad de la misma familia.
     * @return [MetricasRentabilidad] con costo físico, costo proporcional, ganancia y margen porcentual.
     */
    fun calcularRentabilidad(
        costoBaseUnitario: Double,
        limiteContenidoMaestro: Double,
        cantidad: Double,
        precioVenta: Double,
        unidadCantidad: String = "",
        unidadMaestra: String = ""
    ): MetricasRentabilidad {
        val limite = if (limiteContenidoMaestro > 0.0) limiteContenidoMaestro else 1.0
        // El costo base corresponde al envase completo: se reparte entre todo su
        // contenido, también cuando el envase pesa menos de 1 (ej. 0.5 g). Si se
        // dejara el costo completo, la ganancia y el margen quedarían inflados.
        val costoUnitarioFisico = costoBaseUnitario / limite
        val cantidadMaestra = cantidadEnUnidadMaestra(cantidad, unidadCantidad, unidadMaestra)
        val cant = if (cantidadMaestra > 0.0) cantidadMaestra else 1.0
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
     * Contenido de una presentación expresado en la unidad del envase maestro.
     *
     * El límite del envase maestro llega en la unidad base de su familia (ml, g),
     * pero una presentación puede declararse en otra unidad de la misma familia:
     * "1 L" sobre un envase de "600 ml". Comparar el número tal cual (1 contra 600)
     * deja pasar el litro como si cupiera en la botella, y el factor de stock deja
     * de cuadrar en cada venta.
     *
     * Si la presentación cuenta envases o piezas (otra familia física) o no hay
     * unidad maestra, se devuelve la cantidad tal cual: no se inventa una conversión.
     *
     * @param cantidad Contenido declarado por la presentación.
     * @param unidadCantidad Unidad de esa cantidad ("L", "mg", "Tab").
     * @param unidadMaestra Unidad con la que se declara el envase maestro.
     * @return Contenido en la unidad del envase maestro.
     */
    internal fun cantidadEnUnidadMaestra(
        cantidad: Double,
        unidadCantidad: String,
        unidadMaestra: String
    ): Double {
        if (unidadMaestra.isBlank() || unidadCantidad.isBlank()) return cantidad
        if (PerfilUnidades.perfilDeUnidad(unidadMaestra) != PerfilUnidades.perfilDeUnidad(unidadCantidad)) {
            return cantidad
        }
        return PerfilUnidades.aUnidadBase(cantidad, unidadCantidad)
    }

    /**
     * Verifica si una presentación nueva duplica otra ya existente en nombre,
     * envase+cantidad o consumo físico equivalente en unidad base.
     */
    fun validarDuplicadoNuevaPresentacion(
        nombre: String,
        empaque: String,
        cantidad: Double,
        unidad: String,
        unidadMaestra: String,
        presentacionesExistentes: List<PresentacionProducto>
    ): String? {
        val nombreNorm = nombre.trim().lowercase()
        val empaqueNorm = empaque.trim().lowercase()
        val unidadNorm = CatalogoEmpaques.normalizarUnidad(unidad).ifBlank { unidad }.trim().lowercase()
        val consumoNuevo = cantidadEnUnidadMaestra(cantidad, unidad, unidadMaestra)

        for (otra in presentacionesExistentes) {
            val otraNombre = otra.nombre.trim()
            if (nombreNorm.isNotBlank() && otraNombre.lowercase() == nombreNorm) {
                return "Ya existe \"$otraNombre\". Usa un nombre distinto."
            }
            val otroEmpaque = otra.empaque.trim().lowercase()
            val otraUnidad = CatalogoEmpaques.normalizarUnidad(otra.unidadMedida)
                .ifBlank { otra.unidadMedida }.trim().lowercase()
            if (empaqueNorm.isNotBlank() && otroEmpaque == empaqueNorm &&
                otraUnidad == unidadNorm && kotlin.math.abs(otra.cantidad - cantidad) < 0.0001
            ) {
                return "Ya existe \"${otraNombre.ifBlank { otroEmpaque }}\" con el mismo envase y cantidad."
            }
            if (cantidad > 0.0001 && otra.cantidad > 0.0001) {
                val consumoOtro = cantidadEnUnidadMaestra(otra.cantidad, otra.unidadMedida, unidadMaestra)
                if (kotlin.math.abs(consumoOtro - consumoNuevo) < 0.0001) {
                    val etiqueta = otraNombre.ifBlank { "${otra.empaque} ${otra.cantidad}" }
                    return "Ya existe \"$etiqueta\" que consume la misma cantidad. Elige otra cantidad."
                }
            }
        }
        return null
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
     * @param formaFarmaceutica Forma clínica de la ficha; si existe, el envase
     *        incoherente se muestra como aviso no bloqueante para una ficha
     *        histórica, pero bloquea una presentación nueva.
     * @param idsPresentacionesGuardadas Identificadores que ya existen en el
     *        servidor; permiten distinguir un alta nueva de una ficha histórica.
     * @return Errores por presentación y si se puede guardar.
     */
    fun validar(
        presentaciones: List<PresentacionProducto>,
        costoBaseUnitario: Double,
        limiteContenidoMaestro: Double = 0.0,
        permiteFraccionar: Boolean = true,
        monedaSimbolo: String = MonedaHelper.simboloMoneda(),
        formaFarmaceutica: String = "",
        idsPresentacionesGuardadas: Set<String> = emptySet(),
        empaqueMaestro: String = "",
        unidadMaestra: String = "",
        presentacionPrincipalId: String = "",
        presentacionConteoId: String = ""
    ): ResultadoValidacion {
        if (presentaciones.isEmpty()) {
            return ResultadoValidacion(esValidoParaGuardar = false)
        }

        val erroresMap = mutableMapOf<String, MutableList<ErrorFila>>()
        val nombresRegistrados = mutableSetOf<String>()
        var hayBloqueante = false
        var hayPerdida = false
        var hayDuplicados = false

        // La cadena física se valida antes de precios: un envase que no
        // cabe o no pertenece al envase padre no puede guardarse aunque el
        // precio esté bien.
        val jerarquia = JerarquiaEmpaques.resolver(
            presentaciones = presentaciones,
            contenidoMaestro = limiteContenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = empaqueMaestro,
            raizId = presentacionPrincipalId,
            formaFarmaceutica = formaFarmaceutica,
            permiteFraccionar = permiteFraccionar,
            presentacionConteoId = presentacionConteoId,
            idsPresentacionesGuardadas = idsPresentacionesGuardadas
        )

        // Todo el contenido se compara en la unidad del envase maestro: el límite llega
        // en la unidad base de su familia (ml, g) y una presentación puede declararse en
        // otra unidad de esa familia ("1 L" sobre "600 ml").
        val contenidoEnUnidadMaestra: (PresentacionProducto) -> Double = { pres ->
            cantidadEnUnidadMaestra(pres.cantidad, pres.unidadMedida, unidadMaestra)
        }
        // Unidad en la que se leen las cantidades de los mensajes ("ml"); sin unidad
        // maestra se muestra el número tal cual.
        val unidadBaseMaestra = if (unidadMaestra.isBlank()) "" else PerfilUnidades.unidadBaseDe(unidadMaestra)
        val leerCantidad: (Double) -> String = { cantidad ->
            val numero = if (cantidad == kotlin.math.floor(cantidad)) "${cantidad.toLong()}" else "$cantidad"
            if (unidadBaseMaestra.isBlank()) numero else "$numero $unidadBaseMaestra"
        }

        val paqueteMayor = presentaciones
            .filter { !it.esSoloConteo }
            .maxByOrNull { contenidoEnUnidadMaestra(it) }
        val precioUnitarioReferencia = if (paqueteMayor != null && paqueteMayor.cantidad > 0 && paqueteMayor.precioventa > 0) {
            paqueteMayor.precioventa / contenidoEnUnidadMaestra(paqueteMayor)
        } else 0.0

        for (pres in presentaciones) {
            val listaErrores = mutableListOf<ErrorFila>()
            val nombreLimpio = pres.nombre.trim().lowercase()
            val esNueva = pres.presentacionId !in idsPresentacionesGuardadas
            val cantidadMaestra = contenidoEnUnidadMaestra(pres)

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
            if (pres.cantidad.isNaN() || pres.cantidad.isInfinite() || pres.cantidad <= 0) {
                listaErrores.add(ErrorFila(pres.presentacionId, "El contenido debe ser mayor a cero", esBloqueante = true))
                hayBloqueante = true
            } else if (limiteContenidoMaestro > 1 && cantidadMaestra > limiteContenidoMaestro) {
                // Candado de la matemática de stock (UnidadVentaHelper): el factor de
                // conversión ES la presentación mayor; si una presentación supera el
                // contenido del envase recibido, cada venta descontaría fracciones
                // fantasmas y el stock físico dejaría de cuadrar. Se bloquea en raíz,
                // comparando en la misma unidad: "1 L" son 1000 ml y no cabe en 600 ml.
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "'${pres.nombre.ifBlank { "Esta presentación" }}' tiene ${leerCantidad(cantidadMaestra)} y el envase completo trae ${leerCantidad(limiteContenidoMaestro)}. Una presentación no puede superar al envase; si vendes envases más grandes o packs, registra esa entrada como producto aparte.",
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
            if (!permiteFraccionar &&
                limiteContenidoMaestro > 1 &&
                cantidadMaestra < limiteContenidoMaestro &&
                cantidadMaestra > 0
            ) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Producto sellado: no se puede vender fraccionado (${leerCantidad(cantidadMaestra)} < ${leerCantidad(limiteContenidoMaestro)}). Quita esta fila o activa venta fraccionada.",
                    esBloqueante = true
                ))
                hayBloqueante = true
            }
            if (pres.empaque.isBlank()) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Selecciona el envase de esta presentación.",
                    esBloqueante = esNueva
                ))
                if (esNueva) hayBloqueante = true
            }
            if (pres.unidadMedida.isBlank()) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Selecciona la unidad que se dispensa.",
                    esBloqueante = esNueva
                ))
                if (esNueva) hayBloqueante = true
            }
            val combinaFisicamente = CatalogoEmpaques.combinaEnvaseYUnidad(pres.empaque, pres.unidadMedida)
            if (pres.empaque.isNotBlank() && pres.unidadMedida.isNotBlank() && !combinaFisicamente) {
                // Bloquea cualquier alta nueva; fichas guardadas antes de endurecer el catálogo
                // reciben solo aviso para permitir corregir su precio o reemplazarlas sin trabas.
                val empaques = CatalogoEmpaques.obtenerEmpaquesPorUnidad(pres.unidadMedida).take(3).joinToString(", ")
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Envase '${pres.empaque}' no combina con unidad '${pres.unidadMedida}'. Usa: $empaques",
                    esBloqueante = esNueva
                ))
                if (esNueva) hayBloqueante = true
            }

            // B3. Coherencia clínica envase/forma y envase/unidad/forma.
            // Una ficha histórica solo recibe aviso para poder corregir su
            // precio; un alta nueva queda bloqueada hasta elegir un formato
            // que exista realmente para esa forma farmacéutica.
            if (pres.empaque.isNotBlank() && pres.unidadMedida.isNotBlank() &&
                formaFarmaceutica.isNotBlank()
            ) {
                val avisoForma = CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                    formaFarmaceutica,
                    pres.empaque,
                    pres.unidadMedida
                )
                if (avisoForma != null) {
                    listaErrores.add(ErrorFila(
                        presentacionId = pres.presentacionId,
                        mensaje = avisoForma,
                        esBloqueante = esNueva
                    ))
                    if (esNueva) hayBloqueante = true
                }
            }

            // B3b. Cuando no hay presentación raíz persistida (ID_RAIZ_PRODUCTO),
            // validar aquí envase y unidad respecto al producto maestro. Si hay
            // raíz persistida, JerarquiaEmpaques.validarNiveles ya emite la falla.
            val esHijaSinRaiz = jerarquia.raizId == JerarquiaEmpaques.ID_RAIZ_PRODUCTO &&
                pres.presentacionId != jerarquia.raizId
            if (esHijaSinRaiz && pres.empaque.isNotBlank() && empaqueMaestro.isNotBlank() &&
                !JerarquiaEmpaques.permiteSubenvase(
                    empaqueRaiz = empaqueMaestro,
                    empaqueHijo = pres.empaque,
                    unidadRaiz = unidadMaestra,
                    formaFarmaceutica = formaFarmaceutica
                )
            ) {
                listaErrores.add(ErrorFila(
                    presentacionId = pres.presentacionId,
                    mensaje = "Un envase '$empaqueMaestro' no puede contener '${pres.empaque}'.",
                    esBloqueante = esNueva
                ))
                if (esNueva) hayBloqueante = true
            }
            if (esHijaSinRaiz && pres.unidadMedida.isNotBlank() && unidadMaestra.isNotBlank() &&
                !JerarquiaEmpaques.unidadCompatibleConRaiz(
                    unidadRaiz = unidadMaestra,
                    unidadHija = pres.unidadMedida,
                    empaqueRaiz = empaqueMaestro,
                    formaFarmaceutica = formaFarmaceutica
                )
            ) {
                val esperada = CatalogoEmpaques.normalizarUnidad(unidadMaestra).ifBlank { unidadMaestra }
                listaErrores.add(ErrorFila(
                    presentacionId = pres.presentacionId,
                    mensaje = "La unidad '${pres.unidadMedida}' no corresponde al producto base ($esperada).",
                    esBloqueante = esNueva
                ))
                if (esNueva) hayBloqueante = true
            }

            // B4. Cero duplicados al editar o crear: nombre repetido, mismo envase+cantidad
            // o mismo consumo físico en unidad base bloquean el guardado.
            val nombreNorm = pres.nombre.trim().lowercase()
            if (nombreNorm.isNotBlank()) {
                val mismoNombre = presentaciones.firstOrNull { otra ->
                    otra.presentacionId != pres.presentacionId &&
                        otra.nombre.trim().lowercase() == nombreNorm
                }
                if (mismoNombre != null) {
                    listaErrores.add(ErrorFila(
                        presentacionId = pres.presentacionId,
                        mensaje = "Ya existe otra presentación llamada '${mismoNombre.nombre.trim()}'. Usa otro nombre.",
                        esBloqueante = true
                    ))
                    hayBloqueante = true
                }
            }
            if (pres.empaque.isNotBlank() && pres.unidadMedida.isNotBlank() && pres.cantidad > 0) {
                val claveEmpaque = pres.empaque.trim().lowercase()
                val claveUnidad = CatalogoEmpaques.normalizarUnidad(pres.unidadMedida)
                    .ifBlank { pres.unidadMedida }.trim().lowercase()
                val consumoPres = cantidadEnUnidadMaestra(pres.cantidad, pres.unidadMedida, unidadMaestra)
                val gemelaFisica = presentaciones.firstOrNull { otra ->
                    val otraUnidad = CatalogoEmpaques.normalizarUnidad(otra.unidadMedida)
                        .ifBlank { otra.unidadMedida }.trim().lowercase()
                    val consumoOtra = cantidadEnUnidadMaestra(otra.cantidad, otra.unidadMedida, unidadMaestra)
                    otra.presentacionId != pres.presentacionId && (
                        (otra.empaque.trim().lowercase() == claveEmpaque &&
                            otraUnidad == claveUnidad &&
                            kotlin.math.abs(otra.cantidad - pres.cantidad) < 0.0001) ||
                            (otra.cantidad > 0.0001 && kotlin.math.abs(consumoOtra - consumoPres) < 0.0001)
                        )
                }
                if (gemelaFisica != null) {
                    listaErrores.add(ErrorFila(
                        presentacionId = pres.presentacionId,
                        mensaje = "Ya existe '${gemelaFisica.nombre.ifBlank { gemelaFisica.empaque }}' que consume la misma cantidad. Cambia la cantidad para diferenciarla.",
                        esBloqueante = true
                    ))
                    hayBloqueante = true
                }
            }

            // B.2 Unicidad de códigos escritos: dos presentaciones con el MISMO código
            // propio hacen que la pistola cobre siempre la primera (precio equivocado).
            // Aquí se bloquea lo que la persona escribió repetido; la verificación del
            // código FINAL (derivados incluidos) vive en CodigoEtiquetaRegla.
            val codigoPropio = if (pres.esSoloConteo) "" else CodigoEtiquetaRegla.baseLimpia(pres.codigoBarras)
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

            // C. Validación de Precio al Público (Blindaje contra NaN, Infinity y valores <= 0).
            if (pres.esSoloConteo) {
                listaErrores.add(ErrorFila(
                    pres.presentacionId,
                    "Las presentaciones sin venta no van en Precios: asígnale un precio o quítala.",
                    esBloqueante = true
                ))
                hayBloqueante = true
            } else if (pres.precioventa.isNaN() || pres.precioventa.isInfinite() || pres.precioventa <= 0.0) {
                listaErrores.add(ErrorFila(pres.presentacionId, "Debes asignar un precio de venta mayor a $monedaSimbolo ${MonedaHelper.formatearNumero(0.0)}", esBloqueante = true))
                hayBloqueante = true
            } else {
                // D. Validación de Venta a Pérdida vía SSOT
                val rentabilidad = calcularRentabilidad(
                    costoBaseUnitario = costoBaseUnitario,
                    limiteContenidoMaestro = limiteContenidoMaestro,
                    cantidad = cantidadMaestra,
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
                val precioUnitario = pres.precioventa / if (cantidadMaestra > 0.0) cantidadMaestra else 1.0
                if (pres.presentacionId != paqueteMayor?.presentacionId && precioUnitarioReferencia > 0 && precioUnitario < precioUnitarioReferencia) {
                    listaErrores.add(ErrorFila(
                        pres.presentacionId,
                        "Precio unitario ($monedaSimbolo ${MonedaHelper.formatearNumero(precioUnitario)}) menor al paquete mayor ($monedaSimbolo ${MonedaHelper.formatearNumero(precioUnitarioReferencia)})",
                        esBloqueante = false
                    ))
                }

                // F. Validación de Monotonía Jerárquica (Un paquete más grande no puede costar menos o igual que una fracción menor)
                for (otra in presentaciones) {
                    val cantidadOtra = contenidoEnUnidadMaestra(otra)
                    if (pres.presentacionId != otra.presentacionId && cantidadMaestra > cantidadOtra && pres.precioventa <= otra.precioventa && pres.precioventa > 0 && otra.precioventa > 0) {
                        listaErrores.add(ErrorFila(
                            pres.presentacionId,
                            "Inconsistencia: Contiene más (${leerCantidad(cantidadMaestra)}) que '${otra.nombre.ifBlank { "otra presentación" }}' (${leerCantidad(cantidadOtra)}) pero cuesta igual o menos: revisa promoción",
                            esBloqueante = false
                        ))
                    }
                }
            }

            if (listaErrores.isNotEmpty()) {
                erroresMap[pres.presentacionId] = listaErrores
            }
        }

        jerarquia.errores.forEach { error ->
            val lista = erroresMap.getOrPut(error.presentacionId) { mutableListOf() }
            if (lista.none { it.mensaje == error.mensaje }) {
                lista.add(ErrorFila(error.presentacionId, error.mensaje, error.esBloqueante))
            }
            if (error.esBloqueante) hayBloqueante = true
        }
        jerarquia.advertencias.forEach { aviso ->
            val lista = erroresMap.getOrPut(jerarquia.raizId) { mutableListOf() }
            if (lista.none { it.mensaje == aviso }) {
                lista.add(ErrorFila(jerarquia.raizId, aviso, esBloqueante = false))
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
