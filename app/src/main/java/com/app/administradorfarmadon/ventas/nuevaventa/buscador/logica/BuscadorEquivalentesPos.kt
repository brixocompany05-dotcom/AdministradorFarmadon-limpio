package com.app.administradorfarmadon.ventas.nuevaventa.buscador.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import com.app.administradorfarmadon.ventas.compartido.modelo.ItemVenta
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * Nivel clínico de equivalencia respecto al medicamento consultado.
 *
 * - [EXACTO]: Misma fórmula completa de principios activos, misma concentración
 *   normalizada (ej. 500 mg == 0.5 g) y forma farmacéutica compatible.
 * - [RELACIONADO]: Misma fórmula completa de principios activos, pero con distinta
 *   concentración o distinta forma farmacéutica (se muestra separado y marcado).
 */
enum class NivelEquivalencia {
    EXACTO,
    RELACIONADO
}

/** Criterio de ordenación de equivalentes por precio o urgencia de vencimiento en el mostrador. */
enum class OrdenPrecioEquivalentes {
    MENOR_A_MAYOR,
    MAYOR_A_MENOR,
    PROXIMO_A_VENCER
}

/** Presentación vendible de un medicamento equivalente en la sede actual. */
data class PresentacionEquivalentePos(
    val presentacion: PresentacionProducto,
    val stockDisponible: Int,
    val precioPresentacion: Double,
    val precioPorUnidadContenido: Double? = null
)

/** Principio activo normalizado y legible de un medicamento del mostrador. */
data class IngredienteActivoPos(
    val clave: String,
    val nombreVisible: String
)

/**
 * Alternativa disponible para venta en la sede actual (R1/R7).
 *
 * @param producto Ficha del producto equivalente en esta sede.
 * @param presentacionRecomendada Presentación sugerida (menor precio vendible por defecto).
 * @param nivel Nivel clínico de coincidencia ([NivelEquivalencia.EXACTO] o [NivelEquivalencia.RELACIONADO]).
 * @param stockDisponible Stock máximo vendible de [presentacionRecomendada] (Int.MAX_VALUE si es ilimitado).
 * @param precioPresentacion Precio de venta de [presentacionRecomendada].
 * @param precioPorUnidadContenido Precio estimado por tableta/unidad cuando la presentación trae > 1 unidad.
 * @param etiquetaDiferencia Diferencia clínica corta cuando [nivel] es [NivelEquivalencia.RELACIONADO] (ej. "1 g" o "Jarabe").
 * @param formaVisible Dosis o forma clínica limpia.
 * @param presentacionesVendibles Todas las presentaciones activas con stock de este equivalente.
 * @param prontoAVencerTexto Señal corta cuando su próximo lote vendible (FEFO) vence pronto.
 * @param diasParaVencer Días hasta el vencimiento del primer lote vendible dentro de la ventana de alerta.
 */
data class EquivalenteProductoPos(
    val producto: MoldeProductos,
    val presentacionRecomendada: PresentacionProducto,
    val nivel: NivelEquivalencia,
    val stockDisponible: Int,
    val precioPresentacion: Double,
    val precioPorUnidadContenido: Double? = null,
    val etiquetaDiferencia: String? = null,
    val formaVisible: String = "",
    val presentacionesVendibles: List<PresentacionEquivalentePos> = emptyList(),
    val prontoAVencerTexto: String? = null,
    val diasParaVencer: Int? = null
) {
    /** Precio de referencia según el orden elegido (menor vs mayor presentación disponible). */
    fun presentacionParaOrden(orden: OrdenPrecioEquivalentes): PresentacionEquivalentePos {
        val lista = presentacionesVendibles
        if (lista.isEmpty()) {
            return PresentacionEquivalentePos(
                presentacion = presentacionRecomendada,
                stockDisponible = stockDisponible,
                precioPresentacion = precioPresentacion,
                precioPorUnidadContenido = precioPorUnidadContenido
            )
        }
        return when (orden) {
            OrdenPrecioEquivalentes.MENOR_A_MAYOR,
            OrdenPrecioEquivalentes.PROXIMO_A_VENCER -> lista.minByOrNull { it.precioPresentacion } ?: lista.first()
            OrdenPrecioEquivalentes.MAYOR_A_MENOR -> lista.maxByOrNull { it.precioPresentacion } ?: lista.last()
        }
    }
}

/**
 * Resultado completo de equivalentes para un producto origen en la sede actual.
 */
data class ResultadoEquivalentesPos(
    val origen: MoldeProductos,
    val formulaResumen: String,
    val exactos: List<EquivalenteProductoPos>,
    val relacionados: List<EquivalenteProductoPos>
) {
    val totalDisponibles: Int get() = exactos.size + relacionados.size
    val estaVacio: Boolean get() = exactos.isEmpty() && relacionados.isEmpty()
    val tieneProximoAVencer: Boolean
        get() = exactos.any { it.diasParaVencer != null } || relacionados.any { it.diasParaVencer != null }
}

/**
 * Motor puro JVM para detectar sustitutos y genéricos equivalentes en el mostrador POS.
 *
 * Reglas clínicas y operativas:
 * 1. Solo evalúa productos que tengan al menos un principio activo identificable.
 * 2. Nunca mezcla monodrogas con combinaciones (ej. Amoxicilina != Amoxicilina + Ácido Clavulánico).
 * 3. Normaliza concentraciones equivalentes (`500 mg` == `0.5 g`, `100 mg/5 ml` == `20 mg/ml`).
 * 4. Separa formas farmacéuticas distintas (sólido oral vs jarabe vs crema vs inyectable)
 *    para no sugerir un cambio peligroso como equivalente directo.
 * 5. Filtra candidatos estrictamente usando [calcularEstadoVentaPresentacionBuscador]
 *    (activos, con precio > 0 y stock vendible en la sede actual).
 * 6. Ordena por menor precio por unidad de contenido (para comparar genéricos con distinta caja)
 *    y luego menor precio de presentación.
 */
object BuscadorEquivalentesPos {

    private val SEPARADOR_COMBINADOS = Regex("""\s*(?:\+|/|(?i:\s+con\s+))\s*""")
    private val REGEX_CONC_RATIO = Regex(
        """(\d+(?:[.,]\d+)?)\s*(kg|gr|g|mg|mcg|ug|µg|ui|ml|l|cc)\s*/\s*(\d+(?:[.,]\d+)?)?\s*(ml|l|cc|g|kg)""",
        RegexOption.IGNORE_CASE
    )
    private val REGEX_CONC_SIMPLE = Regex(
        """(\d+(?:[.,]\d+)?)\s*(kg|gr|g|mg|mcg|ug|µg|ui|%|ml|l|cc)\b""",
        RegexOption.IGNORE_CASE
    )
    private val REGEX_CONC_EN_TEXTO = Regex(
        """(\d+(?:[.,]\d+)?\s*(?:kg|gr|g|mg|mcg|ug|µg|ui|%|ml|l|cc)(?:\s*/\s*\d*(?:[.,]\d+)?\s*(?:ml|l|cc|g|kg))?)""",
        RegexOption.IGNORE_CASE
    )

    private enum class GrupoForma {
        SOLIDO_ORAL,
        LIQUIDO_ORAL,
        TOPICO,
        INYECTABLE,
        OFTALMICO,
        OTICO,
        NASAL,
        RESPIRATORIO,
        OVULO_SUPOSITORIO,
        OTRO
    }

    private data class ConcentracionNormalizada(
        val valor: Double,
        val unidadCanonica: String
    ) {
        fun coincideCon(otra: ConcentracionNormalizada): Boolean {
            if (unidadCanonica != otra.unidadCanonica) return false
            val tolerancia = maxOf(0.0001, valor * 0.001)
            return abs(valor - otra.valor) <= tolerancia
        }
    }

    private data class ComponenteFormula(
        val nombreClave: String,
        val nombreVisible: String,
        val concentracionTexto: String,
        val concentracion: ConcentracionNormalizada?
    )

    private data class PerfilClinico(
        val ingredientes: List<ComponenteFormula>,
        val formaGrupo: GrupoForma?,
        val formaRaw: String
    )

    /**
     * Indica si el producto tiene fórmula clínica identificable sobre la cual buscar sustitutos.
     */
    fun puedeBuscarEquivalentes(producto: MoldeProductos): Boolean {
        return extraerComponentes(producto).isNotEmpty()
    }

    /**
     * Devuelve los principios activos normalizados y legibles de [producto]
     * reutilizando el mismo análisis clínico usado para equivalentes.
     */
    fun extraerIngredientesActivos(producto: MoldeProductos): List<IngredienteActivoPos> {
        return extraerComponentes(producto).map { comp ->
            IngredienteActivoPos(
                clave = comp.nombreClave,
                nombreVisible = comp.nombreVisible
            )
        }
    }

    /**
     * Genera la etiqueta legible de fórmula clínica (ej. "Paracetamol 500 mg · Tableta").
     */
    fun describirFormula(producto: MoldeProductos): String {
        val comps = extraerComponentes(producto)
        if (comps.isEmpty()) return ""
        val formula = comps.joinToString(" + ") { comp ->
            if (comp.concentracionTexto.isNotBlank()) "${comp.nombreVisible} ${comp.concentracionTexto}"
            else comp.nombreVisible
        }
        val forma = resolverFormaVisible(producto)
        return if (forma.isNotBlank()) "$formula · $forma" else formula
    }

    /**
     * Términos limpios del principio activo para consultar candidatos en Firestore (`busquedaTokens`).
     */
    fun terminosBusquedaFirestore(producto: MoldeProductos): List<String> {
        val comps = extraerComponentes(producto)
        if (comps.isEmpty()) return emptyList()
        return comps.asSequence()
            .flatMap { it.nombreClave.split(' ').asSequence() }
            .filter { it.length >= 3 }
            .distinct()
            .take(3)
            .toList()
    }

    /**
     * Calcula los sustitutos disponibles para [origen] dentro de [candidatos] (todos de la misma sede).
     */
    fun buscarEquivalentes(
        origen: MoldeProductos,
        candidatos: Collection<MoldeProductos>,
        carrito: List<ItemVenta> = emptyList(),
        simboloMoneda: String = "S/"
    ): ResultadoEquivalentesPos {
        val perfilOrigen = construirPerfilClinico(origen)
        val formulaResumen = describirFormula(origen)
        if (perfilOrigen.ingredientes.isEmpty()) {
            return ResultadoEquivalentesPos(origen, formulaResumen, emptyList(), emptyList())
        }

        val exactos = mutableListOf<EquivalenteProductoPos>()
        val relacionados = mutableListOf<EquivalenteProductoPos>()
        val vistos = HashSet<String>()

        for (candidato in candidatos) {
            if (candidato.indice.isBlank() || candidato.indice == origen.indice) continue
            if (!vistos.add(candidato.indice)) continue

            val perfilCand = construirPerfilClinico(candidato)
            if (perfilCand.ingredientes.isEmpty()) continue
            if (!tienenMismaFormulaBase(perfilOrigen.ingredientes, perfilCand.ingredientes)) continue

            val vendiblesOrdenadas = listarPresentacionesVendibles(candidato, carrito, simboloMoneda)
            if (vendiblesOrdenadas.isEmpty()) continue
            val mejorOpcion = vendiblesOrdenadas.first()

            val diferenciaConc = evaluarDiferenciaConcentracion(perfilOrigen.ingredientes, perfilCand.ingredientes)
            val diferenciaForma = evaluarDiferenciaForma(perfilOrigen, perfilCand)

            val nivel = if (diferenciaConc == null && diferenciaForma == null) {
                NivelEquivalencia.EXACTO
            } else {
                NivelEquivalencia.RELACIONADO
            }

            val etiquetaDif = listOfNotNull(diferenciaConc, diferenciaForma)
                .joinToString(" · ")
                .ifBlank { null }
            val infoVencimiento = ProximoVencimientoPos.resolver(candidato)

            val eq = EquivalenteProductoPos(
                producto = candidato,
                presentacionRecomendada = mejorOpcion.presentacion,
                nivel = nivel,
                stockDisponible = mejorOpcion.stockDisponible,
                precioPresentacion = mejorOpcion.precioPresentacion,
                precioPorUnidadContenido = mejorOpcion.precioPorUnidadContenido,
                etiquetaDiferencia = etiquetaDif,
                formaVisible = construirSubtituloClinico(perfilCand),
                presentacionesVendibles = vendiblesOrdenadas,
                prontoAVencerTexto = infoVencimiento?.etiquetaCorta(),
                diasParaVencer = infoVencimiento?.diasRestantes
            )

            if (nivel == NivelEquivalencia.EXACTO) {
                exactos.add(eq)
            } else {
                relacionados.add(eq)
            }
        }

        val orden = compareBy<EquivalenteProductoPos>(
            { it.precioPresentacion },
            { it.diasParaVencer ?: Int.MAX_VALUE },
            { it.producto.nombre.lowercase(Locale.ROOT) }
        )

        return ResultadoEquivalentesPos(
            origen = origen,
            formulaResumen = formulaResumen,
            exactos = exactos.sortedWith(orden),
            relacionados = relacionados.sortedWith(orden)
        )
    }

    /**
     * Ordena una lista de equivalentes según [orden].
     *
     * Cuando hay empate de precio, prioriza los lotes próximos a vencer (menor [EquivalenteProductoPos.diasParaVencer]).
     * En [OrdenPrecioEquivalentes.PROXIMO_A_VENCER], antepone directamente los próximos a vencer por urgencia de salida.
     */
    fun ordenarPorPrecio(
        lista: List<EquivalenteProductoPos>,
        orden: OrdenPrecioEquivalentes
    ): List<EquivalenteProductoPos> {
        return when (orden) {
            OrdenPrecioEquivalentes.MENOR_A_MAYOR -> lista.sortedWith(
                compareBy<EquivalenteProductoPos>(
                    { it.presentacionParaOrden(orden).precioPresentacion },
                    { it.diasParaVencer ?: Int.MAX_VALUE },
                    { it.producto.nombre.lowercase(Locale.ROOT) }
                )
            )
            OrdenPrecioEquivalentes.MAYOR_A_MENOR -> lista.sortedWith(
                compareByDescending<EquivalenteProductoPos> { it.presentacionParaOrden(orden).precioPresentacion }
                    .thenBy { it.diasParaVencer ?: Int.MAX_VALUE }
                    .thenBy { it.producto.nombre.lowercase(Locale.ROOT) }
            )
            OrdenPrecioEquivalentes.PROXIMO_A_VENCER -> lista.sortedWith(
                compareBy<EquivalenteProductoPos>(
                    { it.diasParaVencer ?: Int.MAX_VALUE },
                    { it.presentacionParaOrden(orden).precioPresentacion },
                    { it.producto.nombre.lowercase(Locale.ROOT) }
                )
            )
        }
    }

    private fun listarPresentacionesVendibles(
        candidato: MoldeProductos,
        carrito: List<ItemVenta>,
        simboloMoneda: String
    ): List<PresentacionEquivalentePos> {
        return presentacionesParaCajaDeProducto(candidato)
            .mapNotNull { pres ->
                val estado = calcularEstadoVentaPresentacionBuscador(
                    producto = candidato,
                    presentacion = pres,
                    carrito = carrito,
                    simboloMoneda = simboloMoneda
                )
                if (!estado.habilitadoParaAgregar) return@mapNotNull null
                val precioUnitario = if (pres.cantidad > 1.0 && pres.precioventa > 0.0) {
                    pres.precioventa / pres.cantidad
                } else {
                    null
                }
                PresentacionEquivalentePos(
                    presentacion = pres,
                    stockDisponible = estado.stockMaximo,
                    precioPresentacion = pres.precioventa,
                    precioPorUnidadContenido = precioUnitario
                )
            }
            .sortedBy { it.precioPresentacion }
    }

    private fun construirPerfilClinico(producto: MoldeProductos): PerfilClinico {
        val ingredientes = extraerComponentes(producto)
        val formaRaw = resolverFormaVisible(producto)
        val formaGrupo = detectarGrupoForma(formaRaw)
            ?: detectarGrupoForma(producto.empaque)
            ?: detectarGrupoForma(producto.nombre)
        return PerfilClinico(
            ingredientes = ingredientes,
            formaGrupo = formaGrupo,
            formaRaw = formaRaw
        )
    }

    private fun extraerComponentes(producto: MoldeProductos): List<ComponenteFormula> {
        val concentracionProducto = resolverConcentracionProducto(producto)

        val crudos: List<Pair<String, String>> = if (producto.principiosActivos.isNotEmpty()) {
            producto.principiosActivos.flatMap { item ->
                val nomRaw = item.nombre.trim()
                if (nomRaw.isBlank()) {
                    emptyList()
                } else {
                    val partes = nomRaw.split(SEPARADOR_COMBINADOS).map { it.trim() }.filter { it.isNotBlank() }
                    val concItem = item.concentracion.trim().takeIf { parsearConcentracion(it) != null }.orEmpty()
                    val unicaConc = if (partes.size == 1 && producto.principiosActivos.size == 1) {
                        concItem.ifBlank { concentracionProducto }
                    } else if (partes.size == 1) {
                        concItem
                    } else {
                        ""
                    }
                    extraerParesDesdePartes(partes, unicaConc)
                }
            }
        } else {
            val textoLegacy = producto.principioActivo.trim()
            if (textoLegacy.isBlank()) {
                emptyList()
            } else {
                val partes = textoLegacy.split(SEPARADOR_COMBINADOS).map { it.trim() }.filter { it.isNotBlank() }
                val unicaConc = if (partes.size == 1) concentracionProducto else ""
                extraerParesDesdePartes(partes, unicaConc)
            }
        }

        if (crudos.isEmpty()) return emptyList()

        return crudos.mapNotNull { (nombreCrudo, concCruda) ->
            val clave = normalizarTextoClave(nombreCrudo)
            if (clave.isBlank()) return@mapNotNull null
            val concLimpia = concCruda.trim()
            ComponenteFormula(
                nombreClave = clave,
                nombreVisible = nombreCrudo.trim(),
                concentracionTexto = concLimpia,
                concentracion = parsearConcentracion(concLimpia)
            )
        }.sortedBy { it.nombreClave }
    }

    private fun extraerParesDesdePartes(
        partes: List<String>,
        concPorDefectoSiUnica: String
    ): List<Pair<String, String>> {
        return partes.map { parte ->
            val concEnParte = REGEX_CONC_EN_TEXTO.find(parte)?.value.orEmpty().trim()
            val nomSinConc = if (concEnParte.isNotBlank()) {
                parte.replace(concEnParte, " ").replace(Regex("\\s+"), " ").trim()
            } else {
                parte
            }
            val concFinal = concEnParte.ifBlank { concPorDefectoSiUnica }
            nomSinConc to concFinal
        }
    }

    private fun resolverConcentracionProducto(producto: MoldeProductos): String {
        val valorYUnidad = buildString {
            val valStr = producto.concentracion.trim()
            val uniStr = producto.concentracionUnidad.trim()
            if (valStr.isNotBlank()) {
                append(valStr)
                if (uniStr.isNotBlank() && !valStr.lowercase().contains(uniStr.lowercase())) {
                    append(" ").append(uniStr)
                }
            }
        }.trim()
        if (parsearConcentracion(valorYUnidad) != null) return valorYUnidad

        val concFarm = producto.concentracionFarmaceutica.trim()
        if (parsearConcentracion(concFarm) != null) return concFarm

        val concEnNombre = REGEX_CONC_EN_TEXTO.find(producto.nombre)?.value.orEmpty().trim()
        if (concEnNombre.isNotBlank()) return concEnNombre

        return concFarm
    }

    private fun resolverFormaVisible(producto: MoldeProductos): String {
        val f = producto.formaFarmaceutica.trim()
        if (f.isNotBlank()) return f
        return ""
    }

    private fun tienenMismaFormulaBase(
        origen: List<ComponenteFormula>,
        candidato: List<ComponenteFormula>
    ): Boolean {
        if (origen.size != candidato.size) return false
        return origen.zip(candidato).all { (a, b) -> a.nombreClave == b.nombreClave }
    }

    private fun evaluarDiferenciaConcentracion(
        origen: List<ComponenteFormula>,
        candidato: List<ComponenteFormula>
    ): String? {
        for (i in origen.indices) {
            val a = origen[i]
            val b = candidato[i]
            val aTiene = a.concentracion != null || a.concentracionTexto.isNotBlank()
            val bTiene = b.concentracion != null || b.concentracionTexto.isNotBlank()
            if (!aTiene && !bTiene) continue
            if (aTiene && !bTiene) return "Dosis sin especificar"
            if (!aTiene && bTiene) return b.concentracionTexto

            val ca = a.concentracion
            val cb = b.concentracion
            val coincide = if (ca != null && cb != null) {
                ca.coincideCon(cb)
            } else {
                normalizarTextoClave(a.concentracionTexto) == normalizarTextoClave(b.concentracionTexto)
            }
            if (!coincide) {
                return b.concentracionTexto.ifBlank { "Otra dosis" }
            }
        }
        return null
    }

    private fun evaluarDiferenciaForma(
        origen: PerfilClinico,
        candidato: PerfilClinico
    ): String? {
        val gA = origen.formaGrupo
        val gB = candidato.formaGrupo
        if (gA == null || gB == null) return null
        if (gA == GrupoForma.OTRO && gB == GrupoForma.OTRO) {
            val rawA = normalizarTextoClave(origen.formaRaw)
            val rawB = normalizarTextoClave(candidato.formaRaw)
            if (rawA.isNotBlank() && rawB.isNotBlank() && rawA != rawB) {
                return candidato.formaRaw.ifBlank { "Otra presentación" }
            }
            return null
        }
        if (gA != gB) {
            return candidato.formaRaw.ifBlank { etiquetaGrupoForma(gB) }
        }
        return null
    }

    private fun detectarGrupoForma(texto: String): GrupoForma? {
        val norm = normalizarTextoClave(texto)
        if (norm.isBlank()) return null
        return when {
            norm.contains("oftal") || norm.contains("colirio") -> GrupoForma.OFTALMICO
            norm.contains("otic") -> GrupoForma.OTICO
            norm.contains("nasal") -> GrupoForma.NASAL
            norm.contains("inhal") || norm.contains("aerosol") || norm.contains("nebul") -> GrupoForma.RESPIRATORIO
            norm.contains("ovul") || norm.contains("supositorio") -> GrupoForma.OVULO_SUPOSITORIO
            norm.contains("ampolla") || norm.contains("inyect") || norm.contains("vial") || norm.contains("jeringa") -> GrupoForma.INYECTABLE
            norm.contains("crema") || norm.contains("unguent") || norm.contains("pomada") ||
                norm.contains("gel") || norm.contains("locion") || norm.contains("topico") -> GrupoForma.TOPICO
            norm.contains("jarabe") || norm.contains("suspension") || norm.contains("elixir") ||
                norm.contains("solucion oral") || norm.contains("gotas orales") -> GrupoForma.LIQUIDO_ORAL
            norm.contains("tableta") || norm.contains("comprimido") || norm.contains("capsula") ||
                norm.contains("capleta") || norm.contains("gragea") || norm.contains("pastilla") ||
                norm.contains("tab") || norm.contains("blister") -> GrupoForma.SOLIDO_ORAL
            else -> null
        }
    }

    private fun etiquetaGrupoForma(grupo: GrupoForma): String = when (grupo) {
        GrupoForma.SOLIDO_ORAL -> "Tableta/Cápsula"
        GrupoForma.LIQUIDO_ORAL -> "Jarabe/Suspensión"
        GrupoForma.TOPICO -> "Tópico/Crema"
        GrupoForma.INYECTABLE -> "Inyectable"
        GrupoForma.OFTALMICO -> "Oftálmico"
        GrupoForma.OTICO -> "Ótico"
        GrupoForma.NASAL -> "Nasal"
        GrupoForma.RESPIRATORIO -> "Inhalador"
        GrupoForma.OVULO_SUPOSITORIO -> "Óvulo/Supositorio"
        GrupoForma.OTRO -> "Otra forma"
    }

    private fun construirSubtituloClinico(perfil: PerfilClinico): String {
        val dosis = perfil.ingredientes.joinToString(" + ") { it.concentracionTexto }.trim()
        val forma = perfil.formaRaw.ifBlank { perfil.formaGrupo?.let { etiquetaGrupoForma(it) }.orEmpty() }
        return listOf(dosis, forma).filter { it.isNotBlank() }.joinToString(" · ")
    }

    private fun parsearConcentracion(texto: String): ConcentracionNormalizada? {
        if (texto.isBlank()) return null
        val limpio = normalizarTextoBase(texto).replace(',', '.')

        REGEX_CONC_RATIO.find(limpio)?.let { match ->
            val num = match.groupValues[1].toDoubleOrNull() ?: return@let
            val uNum = match.groupValues[2].lowercase(Locale.ROOT)
            val den = match.groupValues[3].toDoubleOrNull() ?: 1.0
            val uDen = match.groupValues[4].lowercase(Locale.ROOT)
            if (den <= 0.0) return@let

            val (numBase, uNumBase) = convertirUnidad(num, uNum)
            val (denBase, uDenBase) = convertirUnidad(den, uDen)
            return ConcentracionNormalizada(
                valor = numBase / denBase,
                unidadCanonica = "$uNumBase/$uDenBase"
            )
        }

        REGEX_CONC_SIMPLE.find(limpio)?.let { match ->
            val num = match.groupValues[1].toDoubleOrNull() ?: return@let
            val unidad = match.groupValues[2].lowercase(Locale.ROOT)
            val (valBase, uBase) = convertirUnidad(num, unidad)
            return ConcentracionNormalizada(valor = valBase, unidadCanonica = uBase)
        }

        return null
    }

    private fun convertirUnidad(valor: Double, unidadRaw: String): Pair<Double, String> {
        return when (unidadRaw.lowercase(Locale.ROOT)) {
            "kg" -> valor * 1_000_000.0 to "mg"
            "g", "gr" -> valor * 1_000.0 to "mg"
            "mg" -> valor to "mg"
            "mcg", "ug", "µg" -> valor / 1_000.0 to "mg"
            "l" -> valor * 1_000.0 to "ml"
            "ml", "cc" -> valor to "ml"
            "ui" -> valor to "ui"
            "%" -> valor to "%"
            else -> valor to unidadRaw.lowercase(Locale.ROOT)
        }
    }

    private fun normalizarTextoBase(texto: String): String {
        val sinAcentos = Normalizer.normalize(texto, Normalizer.Form.NFD)
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
        return sinAcentos.lowercase(Locale.ROOT).trim()
    }

    private fun normalizarTextoClave(texto: String): String {
        return normalizarTextoBase(texto)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
