package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import java.util.Locale
import kotlin.math.floor
import kotlin.math.round

/**
 * Una forma física en la que se puede contar un producto.
 *
 * Ejemplos para un Paracetamol "Caja x 100 tabletas":
 * - Caja: 1 caja = 100 tabletas.
 * - Blíster: 1 blíster = 10 tabletas.
 * - Tableta: 1 tableta = 1 tableta.
 *
 * La cantidad de captura siempre es un entero de ESTA presentación. Así la
 * persona escribe "1 caja", "8 blísteres" o "80 tabletas", nunca "0.8 cajas".
 *
 * @param id Identificador estable dentro del producto.
 * @param nombreCorto Nombre para el selector ("Caja", "Blíster", "Tableta").
 * @param nombreLargo Nombre con contenido ("Caja x 100 tabletas").
 * @param empaque Envase físico.
 * @param unidadesBase Cuántas unidades base trae una presentación.
 * @param unidadBase Unidad base visible ("tableta", "ml", "unidad").
 * @param factorCaja Cuántas cajas representa una presentación.
 * @param esUnidadBase Verdadero para la pieza mínima contable.
 */
data class PresentacionCaptura(
    val id: String,
    val nombreCorto: String,
    val nombreLargo: String,
    val empaque: String,
    val unidadesBase: Double,
    val unidadBase: String,
    val factorCaja: Double,
    val esUnidadBase: Boolean,
    /** Envase que la contiene; vacío para el envase raíz. */
    val padreId: String = "",
    /** Profundidad en el árbol físico (0 = raíz). */
    val nivel: Int = 0,
    /** Nombre visible del envase padre, para explicar "dentro de...". */
    val padreEtiqueta: String = "",
    /** Verdadero si la fila solo sirve para contar, no para vender. */
    val esSoloConteo: Boolean = false
)

/**
 * Padre único del lenguaje de cantidades de un producto (R25).
 *
 * Cualquier pantalla que capture o muestre existencias debe hablar por aquí:
 * - Sabe cuántas tabletas/ml trae una caja, un blíster o una unidad.
 * - Convierte una captura entera de la presentación elegida a la unidad
 *   canónica que guarda el inventario (cajas del envase maestro).
 * - Formatea la existencia como "4 cajas + 80 tabletas", nunca "4.80 cajas".
 * - Ofrece las presentaciones reales del producto, más la pieza mínima para
 *   conteos finos (por ejemplo, 1 tableta o 80 tabletas).
 *
 * @param producto Ficha real del inventario.
 */
class LenguajeProducto(private val producto: MoldeProductos) {

    /** Contenido del envase maestro (100 tabletas, 500 ml...). */
    val contenidoMaster: Double = resolverContenidoMaster()

    /** Unidad base visible en singular ("tableta", "ml", "unidad"). */
    val unidadBase: String = FormatoCantidadInventario.nombreUnidadVisible(
        producto.contenidoUnidad.ifBlank {
            producto.presentaciones.firstOrNull { it.presentacionId == producto.presentacionPrincipalId }
                ?.unidadMedida
                ?: producto.unidadBase
        }
    ).ifBlank { "unidad" }

    /** Envase maestro visible ("Caja", "Botella", "Unidad"). */
    val empaqueMaster: String = producto.empaque.ifBlank { "Unidad" }

    /**
     * Presentaciones que la persona puede elegir, ordenadas de mayor a menor.
     * La primera es el envase maestro.
     *
     * Solo agrega la pieza suelta cuando la unidad es CONTABLE (tableta,
     * cápsula, unidad). Un líquido o un peso no genera una fila "ml" o "g":
     * esa medida describe el contenido de la botella, no una presentación que
     * se pueda ingresar o sacar por separado.
     */
    val presentaciones: List<PresentacionCaptura> = construirPresentaciones()

    /** Presentación maestra (la primera de la lista). */
    val presentacionMaster: PresentacionCaptura = presentaciones.first()

    /**
     * Verdadero si el producto se mide (ml, L, g, kg) en vez de contarse.
     *
     * Un producto medido no ofrece piezas sueltas: se cuenta en su envase
     * real. En el ajuste de estante sí acepta decimales, porque una botella
     * abierta representa una fracción real de su contenido.
     */
    val esUnidadDeMedida: Boolean =
        FormatoCantidadInventario.esUnidadDeMedida(unidadBase)

    /** Verdadero si existe una pieza contable menor que el envase maestro. */
    val tienePiezaContable: Boolean =
        contenidoMaster > 1.0 && !esUnidadDeMedida

    /**
     * Verdadero si el envase puede quedar a medio usar y su conteo admite
     * decimales. Solo aplica a envases de contenido continuo (botella, frasco,
     * tubo, pote, gotero) con unidad de medida; una ampolla o un sobre se
     * cuentan enteros.
     */
    val admiteFraccionDeEnvase: Boolean =
        esUnidadDeMedida && CatalogoEmpaques.admiteFraccionDeContenido(empaqueMaster)

    /**
     * Convierte una cantidad entera de la presentación elegida a cajas del
     * envase maestro, que es la unidad que guarda el inventario.
     *
     * @param cantidad Unidades de la presentación (1 caja, 8 blísteres...).
     * @param presentacion Presentación elegida.
     * @return Cantidad en cajas del envase maestro.
     */
    fun aCajas(cantidad: Int, presentacion: PresentacionCaptura): Double =
        redondear(cantidad.coerceAtLeast(0) * presentacion.factorCaja)

    /**
     * Convierte una cantidad en cajas a unidades enteras de una presentación.
     *
     * @param cantidadCajas Existencia en cajas del envase maestro.
     * @param presentacion Presentación de destino.
     * @return Unidades de esa presentación (puede ser fraccionario si la
     * existencia no completa la presentación; para captura usar [maximoEntero]).
     */
    fun aPresentacion(cantidadCajas: Double, presentacion: PresentacionCaptura): Double {
        if (presentacion.factorCaja <= 0.0) return 0.0
        return redondear(cantidadCajas.coerceAtLeast(0.0) / presentacion.factorCaja)
    }

    /**
     * Máximo de unidades ENTERAS de una presentación que caben en el stock.
     *
     * Si el stock tiene un resto que no completa la presentación, ese resto se
     * cuenta con una presentación menor. La pantalla lo avisa con
     * [textoRestoEnUnidadBase].
     *
     * @param stockCajas Existencia real en cajas del envase maestro.
     * @param presentacion Presentación elegida.
     * @return Entero máximo capturable.
     */
    fun maximoEntero(stockCajas: Double, presentacion: PresentacionCaptura): Int {
        if (stockCajas <= 0.0 || presentacion.factorCaja <= 0.0) return 0
        return floor(stockCajas / presentacion.factorCaja + 0.000001).toInt().coerceAtLeast(0)
    }

    /**
     * Texto de la cantidad capturada en su presentación.
     *
     * @param cantidad Unidades de la presentación.
     * @param presentacion Presentación elegida.
     * @return "1 caja", "8 blísteres", "80 tabletas".
     */
    /**
     * Texto de una captura en su presentación.
     *
     * Ejemplos: "1 caja", "8 blísteres", "80 tabletas", "2 botellas".
     *
     * @param cantidad Unidades enteras de la presentación.
     * @param presentacion Presentación elegida.
     * @return Cantidad con su unidad visible.
     */
    fun formatearEn(cantidad: Int, presentacion: PresentacionCaptura): String {
        val nombre = if (cantidad == 1) {
            presentacion.nombreCorto.lowercase()
        } else {
            FormatoCantidadInventario.pluralizarUnidad(presentacion.nombreCorto).lowercase()
        }
        return "$cantidad $nombre"
    }

    /**
     * Texto de una captura cuando el envase maestro de un líquido se cuenta
     * con decimales (una botella abierta es una fracción real).
     *
     * @param cantidad Unidades de la presentación (2.5 botellas).
     * @param presentacion Presentación elegida.
     * @return Cantidad con su unidad visible ("2.5 botellas").
     */
    fun formatearEn(cantidad: Double, presentacion: PresentacionCaptura): String {
        val limpia = redondear(cantidad)
        val nombre = if (limpia == 1.0) {
            presentacion.nombreCorto.lowercase()
        } else {
            FormatoCantidadInventario.pluralizarUnidad(presentacion.nombreCorto).lowercase()
        }
        return "${formatearNumero(limpia)} $nombre"
    }

    /**
     * Texto humano de una existencia en cajas.
     *
     * @param cantidadCajas Existencia en cajas del envase maestro.
     * @return "4 cajas + 80 tabletas".
     */
    fun formatear(cantidadCajas: Double): String =
        FormatoCantidadInventario.formatear(cantidadCajas, producto)

    /**
     * Texto de una existencia expresada en la pieza mínima contable.
     *
     * @param cantidadCajas Existencia en cajas del envase maestro.
     * @return "310 tabletas" cuando la pieza mínima es tableta; si no existe,
     *   devuelve el formato normal.
     */
    fun formatearEnUnidadBase(cantidadCajas: Double): String {
        val base = presentaciones.firstOrNull { it.esUnidadBase } ?: return formatear(cantidadCajas)
        val cantidad = aPresentacion(cantidadCajas, base).toInt()
        return formatearEn(cantidad, base)
    }

    /**
     * Texto del resto que no completa la presentación elegida.
     *
     * Ejemplo: con 4.8 cajas y "Caja" seleccionada, quedan 80 tabletas.
     *
     * @param stockCajas Existencia real.
     * @param presentacion Presentación elegida.
     * @return Texto para la persona, o vacío si no hay resto.
     */
    fun textoRestoEnUnidadBase(stockCajas: Double, presentacion: PresentacionCaptura): String {
        val maximo = maximoEntero(stockCajas, presentacion)
        val consumido = maximo * presentacion.factorCaja
        val resto = redondear(stockCajas - consumido)
        if (resto <= 0.0001) return ""
        val base = presentaciones.firstOrNull { it.esUnidadBase }
            ?: return "Quedan ${formatear(resto)}."
        val cantidadBase = aPresentacion(resto, base).toInt()
        return "Quedan ${formatearEn(cantidadBase, base)}."
    }

    /**
     * Nombre plural de la unidad base ("tabletas", "ml", "unidades").
     */
    fun pluralUnidadBase(): String =
        FormatoCantidadInventario.pluralizarUnidad(unidadBase).lowercase()

    private fun construirPresentaciones(): List<PresentacionCaptura> {
        val lista = mutableListOf<PresentacionCaptura>()
        val ids = mutableSetOf<String>()
        val jerarquia = JerarquiaEmpaques.resolver(producto)

        fun agregar(presentacion: PresentacionCaptura) {
            val llave = "${presentacion.empaque.lowercase()}|${presentacion.unidadesBase}|${presentacion.unidadBase.lowercase()}"
            if (ids.add(llave)) lista += presentacion
        }

        fun etiquetaPadre(nivel: NivelEmpaque?): String = when {
            nivel == null -> empaqueMaster
            nivel.presentacion.empaque.isNotBlank() -> nivel.presentacion.empaque
            else -> nivel.presentacion.nombre.ifBlank { empaqueMaster }
        }

        agregar(
            PresentacionCaptura(
                id = "MASTER",
                nombreCorto = empaqueMaster,
                nombreLargo = nombreLargo(empaqueMaster, contenidoMaster),
                empaque = empaqueMaster,
                unidadesBase = contenidoMaster,
                unidadBase = unidadBase,
                factorCaja = 1.0,
                esUnidadBase = contenidoMaster <= 1.0,
                padreId = "",
                nivel = 0,
                padreEtiqueta = "",
                esSoloConteo = false
            )
        )

        jerarquia.niveles.forEach { nivel ->
            val presentacion = nivel.presentacion
            // La fila maestra ya representa al envase raíz. Sus hijos cuelgan
            // de "MASTER" y no se duplica una segunda caja.
            if (presentacion.presentacionId == jerarquia.raizId) return@forEach

            val esPackEnvases = UnidadVentaHelper.esCantidadMedidaEnEnvases(
                presentacion = presentacion,
                empaqueMaestro = empaqueMaster,
                unidadContenidoMaestro = producto.contenidoUnidad.ifBlank { unidadBase }
            )
            // En la cadena de 3 niveles solo participa en el conteo el envase
            // interno elegido (`presentacionConteoId`). Las presentaciones
            // comerciales extra (ej. "Media caja x 50") viven solo para vender.
            // Las fichas legadas sin raíz (`ID_RAIZ_PRODUCTO`) y los packs de
            // envases conservan su fila para no perder existencias ya creadas.
            val participaEnConteo = when {
                jerarquia.raizId == JerarquiaEmpaques.ID_RAIZ_PRODUCTO -> true
                jerarquia.presentacionConteoId.isNotBlank() ->
                    presentacion.presentacionId == jerarquia.presentacionConteoId
                esPackEnvases -> true
                else -> false
            }
            if (!participaEnConteo) return@forEach

            val envase = presentacion.empaque.ifBlank {
                presentacion.nombre.substringBefore(" x", presentacion.nombre).trim()
            }.ifBlank { empaqueMaster }

            // Una presentación que representa el envase maestro completo ("Botella" x 1) no debe
            // convertirse en una sub-unidad de "1 ml" con factor 1/contenidoMaster.
            if (UnidadVentaHelper.esPresentacionEnvaseMaestro(
                    presentacion = presentacion,
                    empaqueMaestro = empaqueMaster,
                    contenidoMaestroTexto = producto.contenido,
                    unidadContenidoMaestro = producto.contenidoUnidad.ifBlank { unidadBase }
                )
            ) {
                return@forEach
            }

            val padreId = when {
                nivel.padreId.isBlank() || nivel.padreId == jerarquia.raizId -> "MASTER"
                else -> nivel.padreId
            }
            val padre = jerarquia.nivelDe(nivel.padreId)
            val padreEtiqueta = if (padreId == "MASTER") empaqueMaster else etiquetaPadre(padre)

            if (esPackEnvases) {
                val envasesContenidos = presentacion.cantidad.coerceAtLeast(1.0)
                val unidadesTotales = envasesContenidos * contenidoMaster
                val nombreEnvaseMaestro = FormatoCantidadInventario.pluralizarUnidad(empaqueMaster).lowercase()
                agregar(
                    PresentacionCaptura(
                        id = presentacion.presentacionId.ifBlank { "PRES_${envase}_${envasesContenidos}" },
                        nombreCorto = envase,
                        nombreLargo = "$envase (${formatearNumero(envasesContenidos)} $nombreEnvaseMaestro)",
                        empaque = envase,
                        unidadesBase = unidadesTotales,
                        unidadBase = unidadBase,
                        factorCaja = envasesContenidos,
                        esUnidadBase = false,
                        padreId = padreId,
                        nivel = nivel.nivel,
                        padreEtiqueta = padreEtiqueta,
                        esSoloConteo = presentacion.esSoloConteo
                    )
                )
                return@forEach
            }

            val unidadesRaw = presentacion.cantidad.takeIf { it > 0.0 }
                ?: contenidoMaster.takeIf { it > 0.0 }
                ?: 1.0
            val unidades = if (presentacion.unidadMedida.isNotBlank() && unidadBase.isNotBlank()) {
                PerfilUnidades.normalizarA(unidadesRaw, presentacion.unidadMedida, unidadBase)
                    .takeIf { it > 0.0 } ?: unidadesRaw
            } else {
                unidadesRaw
            }
            agregar(
                PresentacionCaptura(
                    id = presentacion.presentacionId.ifBlank { "PRES_${envase}_${unidades}" },
                    nombreCorto = envase,
                    nombreLargo = nombreLargo(envase, unidades),
                    empaque = envase,
                    unidadesBase = unidades,
                    unidadBase = unidadBase,
                    factorCaja = if (contenidoMaster > 0.0) unidades / contenidoMaster else 1.0,
                    esUnidadBase = unidades <= 1.0,
                    padreId = padreId,
                    nivel = nivel.nivel,
                    padreEtiqueta = padreEtiqueta,
                    esSoloConteo = presentacion.esSoloConteo
                )
            )
        }

        // Pieza mínima para conteos finos. La jerarquía decide si el envase
        // real puede abrirse y la cuelga del último envase declarado.
        if (jerarquia.puedeMostrarUnidadBase && contenidoMaster > 1.0) {
            val padre = jerarquia.nivelDe(jerarquia.padreUnidadBaseId)
            val padreId = when {
                jerarquia.padreUnidadBaseId == jerarquia.raizId -> "MASTER"
                padre == null -> "MASTER"
                else -> padre.presentacion.presentacionId
            }
            val padreEtiqueta = if (padreId == "MASTER") empaqueMaster else etiquetaPadre(padre)
            val nombreHoja = JerarquiaEmpaques.etiquetaUnidadBase(
                unidadMaestra = producto.contenidoUnidad.ifBlank { unidadBase },
                formaFarmaceutica = producto.formaFarmaceutica
            )
            agregar(
                PresentacionCaptura(
                    id = "UNIDAD_BASE",
                    nombreCorto = nombreHoja.replaceFirstChar { it.uppercaseChar() },
                    nombreLargo = "Unidad suelta (x 1 ${nombreHoja.lowercase()})",
                    empaque = nombreHoja,
                    unidadesBase = 1.0,
                    unidadBase = nombreHoja.lowercase(),
                    factorCaja = 1.0 / contenidoMaster,
                    esUnidadBase = true,
                    padreId = padreId,
                    nivel = (padre?.nivel ?: 0) + 1,
                    padreEtiqueta = padreEtiqueta,
                    esSoloConteo = jerarquia.unidadBaseEsSoloConteo
                )
            )
        }

        return lista.sortedWith(
            compareBy<PresentacionCaptura> { it.nivel }
                .thenByDescending { it.unidadesBase }
        )
    }

    private fun resolverContenidoMaster(): Double {
        producto.contenido.trim().replace(',', '.').toDoubleOrNull()?.let { if (it > 0.0) return it }
        val principal = producto.presentaciones.firstOrNull { it.presentacionId == producto.presentacionPrincipalId }
            ?: producto.presentaciones.firstOrNull()
        return principal?.cantidad?.takeIf { it > 0.0 } ?: 1.0
    }

    private fun nombreLargo(envase: String, unidades: Double): String {
        if (unidades <= 1.0) return envase
        val unidad = if (unidades == 1.0) unidadBase else pluralUnidadBase()
        return "$envase x ${formatearNumero(unidades)} $unidad"
    }

    private fun formatearNumero(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toLong().toString()
        else String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')

    private fun redondear(valor: Double): Double = round(valor * 10000.0) / 10000.0
}
