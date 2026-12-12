package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.round

/**
 * Formato único de cantidades de inventario para toda la aplicación (R25/R23).
 *
 * El stock se guarda en envases: por ejemplo, `5.8` cajas de 100 tabletas.
 * Mostrar "5.80 cajas" obliga a la persona a hacer una cuenta mental y no
 * representa una existencia física real. Este formateador convierte esa
 * cantidad en piezas que se entienden de inmediato:
 *
 * - `5.8` cajas de 100 tabletas -> "5 cajas + 80 tabletas".
 * - `0.1` caja de 100 tabletas -> "10 tabletas".
 * - `2.0` cajas -> "2 cajas".
 * - `1.5` L -> "1.5 L" (las medidas sí conservan su decimal).
 *
 * Reglas:
 * - Nunca muestra una fracción de caja, blíster, frasco o botella cuando se
 *   conoce el contenido del envase.
 * - Para unidades de medida (ml, L, g, kg) conserva el decimal.
 * - Pluraliza el envase y el contenido: "1 caja", "2 cajas", "1 tableta",
 *   "80 tabletas".
 * - Siempre devuelve valores positivos; el signo lo pone la pantalla.
 */
object FormatoCantidadInventario {

    /**
     * Formatea la cantidad de un producto usando su envase y su contenido real.
     *
     * @param cantidad Existencia en envases (por ejemplo, cajas).
     * @param producto Ficha con empaque, contenido y unidad de contenido.
     * @return Texto humano listo para pantalla.
     */
    fun formatear(cantidad: Double, producto: MoldeProductos): String {
        val presentacionBase = producto.presentaciones.firstOrNull {
            it.presentacionId == producto.presentacionPrincipalId
        } ?: producto.presentaciones.firstOrNull {
            it.empaque.equals(producto.empaque, ignoreCase = true)
        } ?: producto.presentaciones.firstOrNull()

        val contenido = producto.contenido.trim().replace(',', '.').toDoubleOrNull()
            ?: presentacionBase?.cantidad
            ?: 0.0
        val unidadContenido = producto.contenidoUnidad.ifBlank {
            presentacionBase?.unidadMedida.orEmpty()
        }
        val empaque = producto.empaque.ifBlank { producto.unidadBase }

        // Solo el envase interno elegido para el conteo descompone la existencia:
        // así la lista principal y Ajustar conteo hablan exactamente la misma
        // cadena (R25), sin mezclar presentaciones comerciales extra (ej. Media caja).
        val extrasConteo = presentacionesDeConteo(producto)
        if (contenido > 0.0 && extrasConteo.isNotEmpty()) {
            return formatearConPresentaciones(
                cantidad = cantidad,
                empaque = empaque,
                contenido = contenido,
                unidadContenido = unidadContenido,
                presentacionesExtra = extrasConteo
            )
        }

        return formatear(
            cantidad = cantidad,
            empaque = empaque,
            contenido = contenido,
            unidadContenido = unidadContenido
        )
    }

    /**
     * Extrae únicamente el envase interno que participa en el conteo físico
     * según [JerarquiaEmpaques] (o las presentaciones legadas si la ficha aún
     * no tiene raíz declarada).
     */
    private fun presentacionesDeConteo(producto: MoldeProductos): List<Pair<String, Double>> {
        if (producto.presentaciones.none { it.cantidad > 0.0 }) return emptyList()
        val jerarquia = JerarquiaEmpaques.resolver(producto)
        val seleccionadas = when {
            jerarquia.presentacionConteoId.isNotBlank() ->
                producto.presentaciones.filter { it.presentacionId == jerarquia.presentacionConteoId }
            jerarquia.raizId == JerarquiaEmpaques.ID_RAIZ_PRODUCTO ->
                producto.presentaciones
            else -> emptyList()
        }
        return seleccionadas
            .filter { it.cantidad > 0.0 }
            .map { p -> p.empaque.ifBlank { p.nombre.substringBefore(" x").trim() } to p.cantidad }
    }

    /**
     * Una pieza física de una cantidad de inventario.
     *
     * @param formato Nombre del formato para agrupar y filtrar ("Caja", "Blíster", "Tableta", "ml").
     * @param unidades Cuántas piezas enteras de ese formato (0 cuando es una medida continua).
     * @param texto Texto legible ya compuesto ("1 tableta", "2 cajas", "250 ml").
     */
    data class ParteCantidad(
        val formato: String,
        val unidades: Int,
        val texto: String
    )

    /**
     * Descompone una cantidad en los formatos físicos que realmente salieron.
     *
     * Es la MISMA descomposición que usa [formatear]: el filtro del Kardex y la
     * cifra que ve la persona no pueden contar la mercadería de dos maneras
     * (R25). Una tableta devuelta devuelve "Tableta", no "0.01 caja".
     *
     * @param cantidad Existencia en envases maestros (por ejemplo, cajas).
     * @param producto Ficha del producto con sus presentaciones declaradas.
     * @return Piezas en orden de mayor a menor envase; vacío si no hay cantidad.
     */
    fun descomponer(cantidad: Double, producto: MoldeProductos): List<ParteCantidad> {
        val presentacionBase = producto.presentaciones.firstOrNull {
            it.presentacionId == producto.presentacionPrincipalId
        } ?: producto.presentaciones.firstOrNull {
            it.empaque.equals(producto.empaque, ignoreCase = true)
        } ?: producto.presentaciones.firstOrNull()

        val contenido = producto.contenido.trim().replace(',', '.').toDoubleOrNull()
            ?: presentacionBase?.cantidad
            ?: 0.0
        val unidadContenido = producto.contenidoUnidad.ifBlank {
            presentacionBase?.unidadMedida.orEmpty()
        }
        val empaque = producto.empaque.ifBlank { producto.unidadBase }

        val extrasConteo = presentacionesDeConteo(producto)
        if (!(contenido > 0.0 && extrasConteo.isNotEmpty())) {
            if (redondearCantidad(cantidad) <= 0.0) return emptyList()
            // Sin presentaciones intermedias de conteo se usa el envase maestro
            // y, si aplica, la pieza mínima contable del formateador estándar.
            return listOf(
                ParteCantidad(
                    formato = nombreFormatoVisible(empaque.ifBlank { "unidad" }),
                    unidades = 0,
                    texto = formatear(cantidad, empaque, contenido, unidadContenido)
                )
            )
        }

        return descomponerConPresentaciones(
            cantidad = cantidad,
            empaque = empaque,
            contenido = contenido,
            unidadContenido = unidadContenido,
            presentacionesExtra = extrasConteo
        ).map { parte ->
            parte.copy(formato = nombreFormatoVisible(parte.formato))
        }
    }

    /**
     * Indica si una cantidad representa exactamente una pieza física.
     *
     * Sirve para hablar en singular ("1 tableta retenida") sin comparar contra
     * el envase maestro: 0.01 caja es una tableta, no una caja.
     *
     * @param cantidad Existencia en envases maestros.
     * @param producto Ficha del producto.
     * @return Verdadero si es una sola pieza de un solo formato.
     */
    fun esUnaUnidad(cantidad: Double, producto: MoldeProductos): Boolean {
        val partes = descomponer(cantidad, producto)
        return partes.size == 1 && partes.first().unidades == 1
    }

    /**
     * Formatea una existencia para tarjetas de comparación lado a lado en dos líneas:
     * la cifra principal arriba (`"5"` o `"5 frascos"`) y la unidad o resto abajo
     * (`"frascos"` o `"+ 5 tabletas"`), evitando decimales crudos como `"5.05 frascos"`.
     *
     * @param cantidad Existencia en envases maestros.
     * @param producto Ficha real del producto.
     * @return Par `(lineaPrincipal, lineaSecundaria)`.
     */
    fun formatearResumenVisual(cantidad: Double, producto: MoldeProductos): Pair<String, String> {
        val textoCompleto = formatear(cantidad, producto)
        val segmentos = textoCompleto.split(" + ").map { it.trim() }.filter { it.isNotBlank() }
        if (segmentos.size <= 1) {
            val numero = textoCompleto.substringBefore(' ').ifBlank {
                formatearNumero(redondearCantidad(cantidad))
            }
            val unidad = textoCompleto.substringAfter(' ', "").ifBlank {
                val empaqueBase = producto.empaque.ifBlank { producto.unidadBase }
                empaqueTexto(empaqueBase, cantidad)
            }
            return numero to unidad
        }
        val principal = segmentos.first()
        val resto = "+ " + segmentos.drop(1).joinToString(" + ")
        return principal to resto
    }

    /**
     * Formatea una cantidad sin depender de la ficha completa del producto.
     *
     * @param cantidad Existencia en envases.
     * @param empaque Nombre del envase ("Caja", "Blíster", "Botella", "L"...).
     * @param contenido Unidades que trae un envase (100, 10, 500...).
     * @param unidadContenido Unidad de esas piezas ("Tab", "ml", "L"...).
     * @return Texto humano listo para pantalla.
     */
    fun formatear(
        cantidad: Double,
        empaque: String,
        contenido: Double,
        unidadContenido: String
    ): String {
        val total = redondearCantidad(cantidad)
        val empaqueBase = empaque.trim().ifBlank { "unidad" }
        val contenidoNum = contenido.takeIf { it.isFinite() && it > 1.0 } ?: 0.0
        val unidadBase = unidadContenido.trim()

        if (total <= 0.0) {
            return "0 ${empaqueTexto(empaqueBase, 0.0)}"
        }

        if (contenidoNum <= 0.0) {
            return "${formatearNumero(total)} ${empaqueTexto(empaqueBase, total)}"
        }

        val unidadContable = unidadBase.ifBlank { "unidad" }
        val enteros = floor(total + 0.0000001).toInt()
        var restoContenido = (total - enteros) * contenidoNum

        if (esUnidadDeMedida(unidadContable)) {
            if (restoContenido >= contenidoNum - 0.0001) {
                val nuevosEnteros = enteros + 1.0
                return "${formatearNumero(nuevosEnteros)} ${empaqueTexto(empaqueBase, nuevosEnteros)}"
            }
            val partes = mutableListOf<String>()
            if (enteros > 0) {
                partes += "${formatearNumero(enteros.toDouble())} ${empaqueTexto(empaqueBase, enteros.toDouble())}"
            }
            if (restoContenido > 0.0001) {
                partes += textoMedida(restoContenido, unidadContable)
            }
            return partes.joinToString(" + ")
        }

        restoContenido = round(restoContenido)
        if (restoContenido >= contenidoNum) {
            val nuevosEnteros = enteros + 1.0
            return "${formatearNumero(nuevosEnteros)} ${empaqueTexto(empaqueBase, nuevosEnteros)}"
        }
        if (restoContenido <= 0.0) {
            return if (enteros > 0) {
                "${formatearNumero(enteros.toDouble())} ${empaqueTexto(empaqueBase, enteros.toDouble())}"
            } else {
                "0 ${empaqueTexto(empaqueBase, 0.0)}"
            }
        }

        val partes = mutableListOf<String>()
        if (enteros > 0) {
            partes += "${formatearNumero(enteros.toDouble())} ${empaqueTexto(empaqueBase, enteros.toDouble())}"
        }
        partes += "${formatearNumero(restoContenido)} ${contenidoTexto(unidadContable, restoContenido)}"
        return partes.joinToString(" + ")
    }

    /**
     * Formatea una existencia con presentaciones declaradas, sin exigir la
     * ficha completa del producto.
     *
     * Se usa en la lista de inventario: así un Paracetamol con Caja ×100 y
     * Blíster ×10 se lee “6 blísters + 9 tabletas” y no “69 tabletas”.
     *
     * @param cantidad Existencia en envases maestros.
     * @param empaque Envase maestro ("Caja").
     * @param contenido Unidades del envase maestro (100).
     * @param unidadContenido Unidad base ("Tab").
     * @param presentacionesExtra Presentaciones intermedias: nombre y unidades
     *   que trae cada una (por ejemplo "Blíster" a 10).
     * @return Texto humano con las presentaciones reales.
     */
    fun formatear(
        cantidad: Double,
        empaque: String,
        contenido: Double,
        unidadContenido: String,
        presentacionesExtra: List<Pair<String, Double>>
    ): String {
        val contenidoNum = contenido.takeIf { it.isFinite() && it > 0.0 }
        if (contenidoNum == null || presentacionesExtra.isEmpty()) {
            return formatear(cantidad, empaque, contenido, unidadContenido)
        }
        return formatearConPresentaciones(
            cantidad = cantidad,
            empaque = empaque,
            contenido = contenidoNum,
            unidadContenido = unidadContenido,
            presentacionesExtra = presentacionesExtra
        )
    }

    /**
     * Formatea usando las presentaciones reales de la ficha.
     *
     * Ejemplo: 1.23 cajas de un Paracetamol con Caja x100 y Blíster x10 se
     * escribe "1 caja + 2 blísters + 3 tabletas". No se permite devolver
     * "1.23 cajas": la mercancía se expresa en piezas físicas.
     *
     * @param cantidad Existencia en envases maestros.
     * @param empaque Envase maestro ("Caja").
     * @param contenido Unidades que trae el envase maestro (100).
     * @param unidadContenido Unidad base ("Tab").
     * @param producto Ficha con sus presentaciones declaradas.
     * @return Texto humano con las presentaciones reales.
     */
    private fun formatearConPresentaciones(
        cantidad: Double,
        empaque: String,
        contenido: Double,
        unidadContenido: String,
        presentacionesExtra: List<Pair<String, Double>>
    ): String {
        val partes = descomponerConPresentaciones(
            cantidad = cantidad,
            empaque = empaque,
            contenido = contenido,
            unidadContenido = unidadContenido,
            presentacionesExtra = presentacionesExtra
        )
        return if (partes.isEmpty()) {
            "0 ${empaqueTexto(empaque, 0.0)}"
        } else {
            partes.joinToString(" + ") { it.texto }
        }
    }

    /**
     * Descompone una cantidad en las piezas físicas de sus presentaciones.
     *
     * @param cantidad Existencia en envases maestros.
     * @param empaque Envase maestro ("Caja").
     * @param contenido Unidades que trae el envase maestro (100).
     * @param unidadContenido Unidad base ("Tab").
     * @param presentacionesExtra Presentaciones declaradas y su contenido.
     * @return Piezas en orden de mayor a menor envase.
     */
    private fun descomponerConPresentaciones(
        cantidad: Double,
        empaque: String,
        contenido: Double,
        unidadContenido: String,
        presentacionesExtra: List<Pair<String, Double>>
    ): List<ParteCantidad> {
        val medida = esUnidadDeMedida(unidadContenido)
        val total = if (!medida) {
            round(redondearCantidad(cantidad) * contenido) / contenido
        } else {
            redondearCantidad(cantidad)
        }

        val empaqueMaestroNorm = UnidadVentaHelper.normalizarTokenEmpaque(empaque.ifBlank { "unidad" })
        val piezas = mutableListOf<PresentacionFormato>()
        piezas += PresentacionFormato(
            nombre = empaque.ifBlank { "unidad" },
            factor = 1.0
        )
        presentacionesExtra.forEach { (nombrePresentacion, unidades) ->
            val unidadesValidas = unidades.takeIf { it.isFinite() && it > 0.0 } ?: return@forEach
            val nombre = nombrePresentacion.trim()
            if (nombre.isBlank() || contenido <= 0.0) return@forEach
            val nombreNorm = UnidadVentaHelper.normalizarTokenEmpaque(nombre)
            // Evita degradar el envase maestro ("Botella", cantidad = 1) a factor 1/750 ml.
            if (nombreNorm == empaqueMaestroNorm && unidadesValidas <= 1.0) return@forEach
            if (esUnidadDeMedida(unidadContenido) && unidadesValidas <= 1.0 && contenido > 1.0 &&
                nombreNorm in UnidadVentaHelper.ENVASES_MAESTROS
            ) {
                return@forEach
            }
            piezas += PresentacionFormato(
                nombre = nombre,
                factor = unidadesValidas / contenido
            )
        }
        if (contenido > 1.0 && !medida) {
            piezas += PresentacionFormato(
                nombre = nombreUnidadVisible(unidadContenido).ifBlank { "unidad" },
                factor = 1.0 / contenido
            )
        }

        val ordenadas = piezas
            .filter { it.factor > 0.0 }
            .distinctBy { "${it.nombre.lowercase()}|${it.factor}" }
            .sortedByDescending { it.factor }

        var restante = total
        val partes = mutableListOf<ParteCantidad>()
        ordenadas.forEach { pieza ->
            val unidades = floor(restante / pieza.factor + 0.000001).toInt()
            if (unidades > 0) {
                partes += ParteCantidad(
                    formato = pieza.nombre,
                    unidades = unidades,
                    texto = "${formatearNumero(unidades.toDouble())} " +
                        textoPresentacion(pieza.nombre, unidades)
                )
                restante = redondearCantidad(restante - unidades * pieza.factor)
            }
        }

        if (restante > 0.0001) {
            if (medida) {
                partes += ParteCantidad(
                    formato = nombreUnidadContenido(unidadContenido),
                    unidades = 0,
                    texto = textoMedida(restante * contenido, unidadContenido)
                )
            } else {
                val unidades = round(restante * contenido)
                if (unidades > 0.0) {
                    partes += ParteCantidad(
                        formato = nombreUnidadVisible(unidadContenido).ifBlank { "unidad" },
                        unidades = unidades.toInt(),
                        texto = "${formatearNumero(unidades)} " +
                            contenidoTexto(
                                unidadContenido.ifBlank { "unidad" },
                                unidades
                            )
                    )
                }
            }
        }

        return partes
    }

    /**
     * Nombre visible de una presentación en singular o plural.
     */
    private fun textoPresentacion(nombre: String, unidades: Int): String {
        val base = nombre.trim().ifBlank { "unidad" }
        return if (unidades == 1) base.lowercase() else pluralizarUnidad(base).lowercase()
    }

    /**
     * Presentación usada para descomponer una existencia.
     */
    private data class PresentacionFormato(
        val nombre: String,
        val factor: Double
    )

    /**
     * Resuelve el plural gramatical de una unidad de inventario.
     *
     * Se conserva como función pública para que las pantallas que ya la usaban
     * no tengan dos reglas distintas de pluralización.
     *
     * @param singular Nombre en singular ("Caja", "Blíster", "Tab").
     * @return Nombre en plural ("Cajas", "Blísteres", "Tabs").
     */
    fun pluralizarUnidad(singular: String): String {
        val s = singular.trim()
        if (s.isEmpty()) return "unidades"
        val lower = s.lowercase()
        return when {
            lower.endsWith("s") -> s
            lower == "blíster" || lower == "blister" -> if (s.first().isUpperCase()) "Blísteres" else "blísteres"
            lower in listOf(
                "caja", "frasco", "botella", "tubo", "sobre", "gotero", "spray",
                "lata", "bolsa", "pote", "sachet", "tira", "paquete", "dosis",
                "ampolla", "cápsula", "capsula", "tableta", "pastilla"
            ) -> "${s}s"
            lower in listOf("unidad", "par", "inhalador") -> "${s}es"
            lower in listOf("und", "un", "ud", "uds", "unid") ->
                if (s.first().isUpperCase()) "Unidades" else "unidades"
            lower in listOf("tab", "cáp", "cap", "sob") -> "${s}s"
            lower in listOf("ml", "l", "lt", "g", "gr", "kg", "mg", "mcg", "ui") -> s
            s.endsWith("r", ignoreCase = true) ||
                s.endsWith("l", ignoreCase = true) ||
                s.endsWith("d", ignoreCase = true) -> "${s}es"
            s.endsWith("z", ignoreCase = true) -> "${s.dropLast(1)}ces"
            else -> "${s}s"
        }
    }

    /**
     * Indica si una unidad representa una medida continua y no una pieza contable.
     *
     * @param unidad Unidad escrita ("ml", "L", "g", "Tab"...).
     * @return true si el decimal tiene sentido físico.
     */
    fun esUnidadDeMedida(unidad: String): Boolean {
        val normalizada = nombreUnidadContenido(unidad).lowercase()
        return normalizada in setOf("ml", "l", "g", "kg", "mg", "mcg", "ui", "%", "cm", "mm")
    }

    /**
     * Nombre humano de la unidad de contenido, en singular.
     *
     * Sirve para que las pantallas de captura puedan decir "tabletas",
     * "cápsulas" o "sobres" en lugar de la abreviatura interna "Tab".
     *
     * @param unidad Unidad escrita en la ficha ("Tab", "Cáp", "ml"...).
     * @return Nombre legible en singular.
     */
    fun nombreUnidadVisible(unidad: String): String = nombreUnidadContenido(unidad)

    /**
     * Nombre de un formato listo para pantalla.
     *
     * "tableta" -> "Tableta"; "blíster" -> "Blíster". Las unidades de medida
     * (ml, L, g…) conservan su símbolo tal cual.
     *
     * @param formato Nombre del formato devuelto por [descomponer].
     * @return Nombre legible para una pastilla o etiqueta.
     */
    fun nombreFormatoVisible(formato: String): String {
        val base = formato.trim()
        if (base.isBlank()) return ""
        if (esUnidadDeMedida(base)) return base
        return base.lowercase().replaceFirstChar { it.titlecase(Locale.getDefault()) }
    }

    private fun redondearCantidad(valor: Double): Double =
        if (!valor.isFinite()) 0.0 else round(abs(valor) * 10000.0) / 10000.0

    private fun formatearNumero(valor: Double): String {
        if (valor % 1.0 == 0.0) return valor.toLong().toString()
        return String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
    }

    private fun empaqueTexto(empaque: String, cantidad: Double): String {
        val base = empaque.trim().ifBlank { "unidad" }
        if (esUnidadDeMedida(base)) return base
        val texto = if (cantidad == 1.0) base else pluralizarUnidad(base)
        return texto.lowercase()
    }

    private fun contenidoTexto(unidad: String, cantidad: Double): String {
        val base = nombreUnidadContenido(unidad)
        if (esUnidadDeMedida(base)) return base
        val texto = if (cantidad == 1.0) base else pluralizarUnidad(base)
        return texto.lowercase()
    }

    private fun textoMedida(valor: Double, unidad: String): String {
        val base = nombreUnidadContenido(unidad)
        return if (base == "L" && valor < 1.0) {
            "${formatearNumero(valor * 1000.0)} ml"
        } else {
            "${formatearNumero(valor)} $base"
        }
    }

    private fun nombreUnidadContenido(unidad: String): String = when (unidad.trim().lowercase()) {
        "tab", "tab.", "tableta", "tabletas" -> "tableta"
        "cáp", "cap", "cápsula", "capsula", "cápsulas", "capsulas" -> "cápsula"
        "sob", "sobre", "sobres" -> "sobre"
        "und", "un", "ud", "uds", "unid", "unidad", "unidades" -> "unidad"
        "got", "gota", "gotas" -> "gota"
        "par", "pares" -> "par"
        "dosis" -> "dosis"
        "ml" -> "ml"
        "l", "lt", "litro", "litros" -> "L"
        "g", "gr", "gramo", "gramos" -> "g"
        "mg" -> "mg"
        "mcg" -> "mcg"
        "kg" -> "kg"
        "ui" -> "UI"
        "%" -> "%"
        else -> unidad.trim()
    }
}
