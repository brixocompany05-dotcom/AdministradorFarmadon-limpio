package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.datos.CatalogoEmpaques
import com.app.administradorfarmadon.inventario.compartido.modelo.CatalogoFarmaceutico
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * Un nivel físico ya resuelto del producto.
 *
 * @param presentacion Ficha real del envase.
 * @param padreId Envase que lo contiene; "MASTER" si cuelga del envase
 *   maestro virtual (ficha sin presentación raíz guardada).
 * @param nivel Profundidad en el árbol (0 = raíz, 1 = envase interno / hijo directo).
 * @param orden Posición estable para dibujar de mayor a menor.
 */
data class NivelEmpaque(
    val presentacion: PresentacionProducto,
    val padreId: String,
    val nivel: Int,
    val orden: Int
)

/**
 * Un problema de jerarquía localizado en una presentación.
 *
 * @param presentacionId Ficha que debe corregirse.
 * @param mensaje Causa en palabras de farmacia.
 * @param esBloqueante Verdadero si impide guardar.
 */
data class ErrorJerarquia(
    val presentacionId: String,
    val mensaje: String,
    val esBloqueante: Boolean = true
)

/**
 * Cadena física de envases de un producto (R25, máximo 3 niveles para conteo).
 *
 * Para contar el estante no existe un árbol arbitrario:
 * `Envase principal (nivel 0) → Envase interno único opcional (nivel 1) → Unidad base (hoja)`.
 * Las presentaciones comerciales extra (ej. "Media caja x 50") cuelgan directo
 * de la raíz como formatos de venta, sin crear un 4.º nivel ni duplicar conteos.
 *
 * @param niveles Niveles ordenados por profundidad.
 * @param raizId Identidad del envase raíz; "MASTER" cuando la ficha no tiene
 *   presentaciones guardadas.
 * @param presentacionConteoId Identidad del único envase interno elegido para
 *   contar el estante, o vacío cuando el conteo va directo de la raíz a la hoja.
 * @param padreUnidadBaseId Envase que contiene a la unidad suelta; coincide con
 *   [presentacionConteoId] si existe envase interno, o con [raizId] si no.
 * @param errores Problemas que impiden guardar o deben mostrarse.
 * @param advertencias Observaciones no bloqueantes.
 * @param puedeMostrarUnidadBase Verdadero si la unidad mínima debe aparecer
 *   como fila de conteo.
 * @param unidadBaseEsSoloConteo Verdadero si la unidad suelta solo se usa para
 *   contar (producto sellado o nivel de conteo), nunca para vender.
 */
data class JerarquiaResuelta(
    val niveles: List<NivelEmpaque>,
    val raizId: String,
    val presentacionConteoId: String = "",
    val padreUnidadBaseId: String,
    val errores: List<ErrorJerarquia>,
    val advertencias: List<String> = emptyList(),
    val puedeMostrarUnidadBase: Boolean = false,
    val unidadBaseEsSoloConteo: Boolean = false
) {

    /** Verdadero si no hay errores bloqueantes. */
    val esValida: Boolean
        get() = errores.none { it.esBloqueante }

    /** Busca un nivel por identidad. */
    fun nivelDe(presentacionId: String): NivelEmpaque? =
        niveles.firstOrNull { it.presentacion.presentacionId == presentacionId }
}

/**
 * Resuelve y valida la cadena física de envases (máximo 3 niveles).
 *
 * Es lógica pura: no conoce Compose ni Firebase. La usan la captura de
 * cantidades, el formateador de existencias, el validador de precios y la
 * pantalla de presentaciones para hablar exactamente del mismo modelo físico.
 */
object JerarquiaEmpaques {

    /** Identidad del envase raíz cuando la ficha no tiene presentaciones guardadas. */
    const val ID_RAIZ_PRODUCTO: String = "MASTER"

    /** Marca explícita de que el producto se cuenta suelto sin envase interno intermedio. */
    const val ID_CONTEO_SUELTA: String = "SUELTA"

    /** Margen para comparar cantidades físicas. */
    private const val EPS = 0.0001

    /**
     * Matriz canónica de contención física para la cadena de una sola unidad base.
     *
     * Solo los envases agrupadores (`Caja`, `Bolsa`, `Paquete`) pueden contener
     * un envase interno contable (`Blíster`, `Tira`, `Paquete`, `Bolsa`). Los
     * envases hoja (`Sobre`, `Sachet`, `Ampolla`, `Botella`, `Gotero`, `Spray`,
     * `Lata`, `Pote`, `Inhalador`, `Unidad`) nunca contienen otro envase interno.
     */
    private val FORMAS_SOLO_BLISTER_EN_CAJA = setOf("OVULO", "SUPOSITORIO")

    private val MATRIZ_INTERNOS: Map<String, Set<String>> = mapOf(
        "caja" to setOf("blister", "paquete", "bolsa"),
        "bolsa" to setOf("paquete")
    )

    private val NOMBRES_INTERNOS_ORDEN: List<String> = listOf(
        "Blíster",
        "Tira",
        "Paquete",
        "Bolsa"
    )

    private fun internosPermitidosSet(
        empaqueRaiz: String,
        unidadRaiz: String,
        formaFarmaceutica: String
    ): Set<String> {
        val raiz = claveEmpaque(empaqueRaiz)
        val uCanon = CatalogoEmpaques.normalizarUnidad(unidadRaiz)
        if (uCanon.isNotBlank() && !CatalogoEmpaques.esPiezaContableSuelta(uCanon)) {
            return emptySet()
        }
        val base = MATRIZ_INTERNOS[raiz] ?: return emptySet()
        if (raiz == "caja") {
            if (uCanon.equals("Tab", ignoreCase = true) || uCanon.equals("Cáp", ignoreCase = true)) {
                return setOf("blister")
            }
            if (uCanon.equals("Sob", ignoreCase = true) || uCanon.equals("Par", ignoreCase = true)) {
                return setOf("paquete", "bolsa")
            }
            if (uCanon.equals("Und", ignoreCase = true) && formaFarmaceutica.isNotBlank()) {
                val forma = CatalogoFarmaceutico.normalizarForma(formaFarmaceutica)
                if (forma in FORMAS_SOLO_BLISTER_EN_CAJA) return setOf("blister")
                return setOf("paquete", "bolsa")
            }
            if (uCanon.equals("Und", ignoreCase = true)) {
                return setOf("paquete", "bolsa")
            }
        }
        if (raiz == "bolsa") {
            if (uCanon.equals("Tab", ignoreCase = true) || uCanon.equals("Cáp", ignoreCase = true)) {
                return emptySet()
            }
        }
        return base
    }

    /**
     * Envases internos contables permitidos dentro de la raíz indicada.
     *
     * Respeta el envase padre, la unidad base y la forma clínica: una `Caja` de
     * `Tab`/`Cáp` solo admite `Blíster`, nunca `Tira`, `Paquete` ni `Bolsa`.
     */
    fun envasesInternosPermitidos(
        empaqueRaiz: String,
        unidadRaiz: String,
        formaFarmaceutica: String = ""
    ): List<String> {
        val permitidos = internosPermitidosSet(empaqueRaiz, unidadRaiz, formaFarmaceutica)
        if (permitidos.isEmpty()) return emptyList()
        return NOMBRES_INTERNOS_ORDEN.filter { interno ->
            claveEmpaque(interno) in permitidos &&
                (unidadRaiz.isBlank() || CatalogoEmpaques.combinaEnvaseYUnidad(interno, unidadRaiz))
        }
    }

    /**
     * Dice si la unidad de una presentación hija es coherente con la unidad raíz.
     *
     * Para líquidos y pesos exige la misma familia física (y `Got` solo si el
     * envase raíz o la forma clínica la admite); para piezas discretas (`Tab`,
     * `Cáp`, `Sob`, `Und`, `Par`, `Dosis`), exige la misma unidad canónica.
     */
    fun unidadCompatibleConRaiz(
        unidadRaiz: String,
        unidadHija: String,
        empaqueRaiz: String = "",
        formaFarmaceutica: String = ""
    ): Boolean {
        val uRaiz = CatalogoEmpaques.normalizarUnidad(unidadRaiz).ifBlank { unidadRaiz.trim() }
        val uHija = CatalogoEmpaques.normalizarUnidad(unidadHija).ifBlank { unidadHija.trim() }
        if (uRaiz.isBlank() || uHija.isBlank()) return true
        val perfilRaiz = PerfilUnidades.perfilDeUnidad(uRaiz)
        val perfilHija = PerfilUnidades.perfilDeUnidad(uHija)
        return when (perfilRaiz) {
            PerfilUnidades.PerfilFisico.LIQUIDO -> {
                if (perfilHija != PerfilUnidades.PerfilFisico.LIQUIDO) return false
                if (uHija.equals("Got", ignoreCase = true) && !uRaiz.equals("Got", ignoreCase = true)) {
                    CatalogoEmpaques.combinaEnvaseYUnidad(empaqueRaiz, "Got") ||
                        formaFarmaceutica.contains("got", ignoreCase = true) ||
                        formaFarmaceutica.equals("SOLUCION", ignoreCase = true)
                } else {
                    true
                }
            }
            PerfilUnidades.PerfilFisico.PESO -> {
                perfilHija == PerfilUnidades.PerfilFisico.PESO &&
                    (!uHija.equals("mcg", ignoreCase = true) || uRaiz.equals("mcg", ignoreCase = true))
            }
            else -> uHija.equals(uRaiz, ignoreCase = true)
        }
    }

    private val SUBENVASES_POR_RAIZ: Map<String, Set<String>> = mapOf(
        "caja" to setOf(
            "caja", "blister", "paquete", "bolsa",
            "frasco", "botella", "tubo", "sobre", "sachet",
            "ampolla", "gotero", "spray", "lata", "pote",
            "inhalador", "unidad"
        ),
        "bolsa" to setOf(
            "bolsa", "paquete",
            "sobre", "sachet", "frasco", "botella", "ampolla", "unidad"
        ),
        "paquete" to setOf(
            "paquete", "sobre", "sachet", "unidad"
        ),
        "blister" to setOf("blister", "unidad"),
        "tira" to setOf("tira", "unidad"),
        "botella" to setOf("botella", "frasco", "gotero", "spray", "unidad"),
        "frasco" to setOf("frasco", "gotero", "spray", "sobre", "sachet", "unidad"),
        "tubo" to setOf("tubo", "sobre", "sachet", "unidad"),
        "pote" to setOf("pote", "tubo", "sobre", "sachet", "unidad"),
        "lata" to setOf("lata", "sobre", "sachet", "unidad"),
        "gotero" to setOf("gotero", "unidad"),
        "spray" to setOf("spray", "gotero", "unidad"),
        "inhalador" to setOf("inhalador", "unidad"),
        "ampolla" to setOf("ampolla", "unidad"),
        "sobre" to setOf("sobre", "unidad"),
        "sachet" to setOf("sachet", "unidad"),
        "unidad" to setOf("unidad")
    )

    /**
     * Dice si [empaqueHijo] puede ofrecerse como subpresentación o fracción de
     * un producto cuyo envase principal es [empaqueRaiz] y cuya unidad raíz es [unidadRaiz].
     *
     * Respeta el vínculo padre → hijo según la unidad base y la forma clínica:
     * por ejemplo, una `Caja` de `Tab`/`Cáp` solo admite `Caja`, `Blíster` y
     * `Unidad`, jamás `Tira`, `Bolsa`, `Paquete` ni `Tubo`.
     */
    fun permiteSubenvase(
        empaqueRaiz: String,
        empaqueHijo: String,
        unidadRaiz: String = "",
        formaFarmaceutica: String = ""
    ): Boolean {
        val raiz = claveEmpaque(empaqueRaiz)
        val hijo = claveEmpaque(empaqueHijo)
        if (raiz.isBlank() || hijo.isBlank()) return true
        val uCanon = CatalogoEmpaques.normalizarUnidad(unidadRaiz)
        val forma = CatalogoFarmaceutico.normalizarForma(formaFarmaceutica)
        val permitidos: Set<String> = when {
            raiz == "caja" && (uCanon.equals("Tab", true) || uCanon.equals("Cáp", true)) ->
                setOf("caja", "blister", "unidad")
            raiz == "caja" && (uCanon.equals("Sob", true) || uCanon.equals("Par", true)) ->
                setOf("caja", "paquete", "bolsa", "unidad")
            raiz == "caja" && uCanon.equals("Und", true) && forma in FORMAS_SOLO_BLISTER_EN_CAJA ->
                setOf("caja", "blister", "unidad")
            raiz == "caja" && uCanon.equals("Und", true) ->
                (SUBENVASES_POR_RAIZ["caja"] ?: emptySet()) - setOf("blister", "tira")
            raiz == "bolsa" && (uCanon.equals("Sob", true) || uCanon.equals("Par", true) || uCanon.equals("Und", true)) ->
                setOf("bolsa", "paquete", "unidad")
            raiz == "frasco" && (uCanon.equals("Tab", true) || uCanon.equals("Cáp", true)) ->
                setOf("frasco", "unidad")
            raiz == "tubo" && (uCanon.equals("Tab", true) || uCanon.equals("Und", true)) ->
                setOf("tubo", "unidad")
            else -> SUBENVASES_POR_RAIZ[raiz] ?: return true
        }
        return hijo in permitidos
    }

    /**
     * Dice si [empaquePadre] puede contener físicamente a [empaqueHijo] como
     * envase interno contable dentro de la cadena de una sola unidad base.
     */
    fun puedeContener(
        empaquePadre: String,
        empaqueHijo: String,
        unidadPadre: String = "",
        formaFarmaceutica: String = ""
    ): Boolean {
        val padre = claveEmpaque(empaquePadre)
        val hijo = claveEmpaque(empaqueHijo)
        if (padre.isBlank() || hijo.isBlank()) return true
        if (unidadPadre.isBlank() && formaFarmaceutica.isBlank()) {
            return hijo in (MATRIZ_INTERNOS[padre] ?: emptySet())
        }
        return hijo in internosPermitidosSet(empaquePadre, unidadPadre, formaFarmaceutica)
    }

    /**
     * Divisores enteros exactos de [contenidoRaiz] aptos para envases internos
     * (`1 < d < contenidoRaiz` y `contenidoRaiz % d == 0`), en orden descendente.
     *
     * @param contenidoRaiz Unidades base de la raíz (ej. 24, 100, 10).
     * @param maximoOpciones Tope de píldoras rápidas a devolver.
     * @return Lista de divisores exactos (vacía si el contenido no es entero > 2).
     */
    fun divisoresExactos(contenidoRaiz: Double, maximoOpciones: Int = Int.MAX_VALUE): List<Int> {
        if (!contenidoRaiz.isFinite() || contenidoRaiz <= 2.0 + EPS) return emptyList()
        val entero = round(contenidoRaiz).toInt()
        if (abs(contenidoRaiz - entero.toDouble()) > EPS || entero <= 2) return emptyList()
        val divisores = (entero / 2 downTo 2).filter { entero % it == 0 }
        return divisores.take(maximoOpciones.coerceAtLeast(1))
    }

    /**
     * Nombre visible de la hoja mínima contable.
     *
     * Cuando la ficha se registró en `Und` sobre una forma farmacéutica
     * inequívoca (`Ampolla`, `Inyectable`, `Óvulo`, `Supositorio`, `Parche`),
     * muestra el nombre real de la pieza; para los demás casos usa la unidad
     * visible estándar (`tableta`, `cápsula`, `unidad`).
     */
    fun etiquetaUnidadBase(unidadMaestra: String, formaFarmaceutica: String = ""): String {
        val unidadCanon = CatalogoEmpaques.normalizarUnidad(unidadMaestra)
        if (unidadCanon.equals("Und", ignoreCase = true) && formaFarmaceutica.isNotBlank()) {
            when (CatalogoFarmaceutico.normalizarForma(formaFarmaceutica)) {
                "AMPOLLA", "INYECTABLE", "SOLUCION INYECTABLE" -> return "Ampolla"
                "OVULO" -> return "Óvulo"
                "SUPOSITORIO" -> return "Supositorio"
                "PARCHE" -> return "Parche"
            }
        }
        return FormatoCantidadInventario.nombreUnidadVisible(unidadMaestra)
            .ifBlank { "unidad" }
    }

    /**
     * Resuelve la cadena física desde una ficha completa de inventario.
     *
     * @param producto Ficha real del inventario.
     * @return Cadena resuelta y validada.
     */
    fun resolver(producto: MoldeProductos): JerarquiaResuelta {
        val principal = producto.presentaciones.firstOrNull {
            it.presentacionId == producto.presentacionPrincipalId
        } ?: producto.presentaciones.firstOrNull()

        val unidadMaestra = producto.contenidoUnidad
            .ifBlank { principal?.unidadMedida.orEmpty() }
            .ifBlank { producto.unidadBase }

        val rawContenido = producto.contenido
            .trim()
            .replace(',', '.')
            .toDoubleOrNull()
            ?.takeIf { it > 0.0 }

        // Misma unidad base que las presentaciones (`1.5 L` -> `1500 ml`), igual
        // que la pantalla y el repositorio de Precios.
        val contenidoMaster = if (rawContenido != null) {
            PerfilUnidades.aUnidadBase(rawContenido, unidadMaestra)
        } else {
            principal?.cantidad?.takeIf { it > 0.0 } ?: 1.0
        }

        return resolver(
            presentaciones = producto.presentaciones,
            contenidoMaestro = contenidoMaster,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = producto.empaque,
            raizId = producto.presentacionPrincipalId,
            formaFarmaceutica = producto.formaFarmaceutica,
            permiteFraccionar = producto.permiteFraccionar,
            presentacionConteoId = producto.presentacionConteoId
        )
    }

    /**
     * Resuelve y valida la cadena de envases desde los datos mínimos de pantalla.
     *
     * @param presentaciones Presentaciones tal como viven en la ficha.
     * @param contenidoMaestro Unidades base que trae el envase raíz.
     * @param unidadMaestra Unidad base del contenido (`Tab`, `ml`, `Und`...).
     * @param empaqueMaestro Envase raíz (`Caja`, `Blíster`, `Botella`...).
     * @param raizId Identidad de la presentación principal, si se conoce.
     * @param formaFarmaceutica Forma clínica para validar parejas.
     * @param permiteFraccionar Decisión comercial del producto.
     * @param presentacionConteoId Envase interno elegido explícitamente para contar
     *   el estante (`""` = inferencia histórica si hay uno único; [ID_CONTEO_SUELTA]
     *   = conteo directo raíz → hoja).
     * @param idsPresentacionesGuardadas Identidades ya persistidas en servidor;
     *   permite advertir sin bloquear fichas históricas al editar precios.
     * @return Cadena resuelta y validada.
     */
    @Suppress("LongParameterList")
    fun resolver(
        presentaciones: List<PresentacionProducto>,
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaqueMaestro: String,
        raizId: String = "",
        formaFarmaceutica: String = "",
        permiteFraccionar: Boolean = true,
        presentacionConteoId: String = "",
        idsPresentacionesGuardadas: Set<String> = presentaciones
            .mapNotNull { it.presentacionId.trim().takeIf { id -> id.isNotBlank() } }
            .toSet()
    ): JerarquiaResuelta {
        if (presentaciones.isEmpty()) {
            return JerarquiaResuelta(
                niveles = emptyList(),
                raizId = ID_RAIZ_PRODUCTO,
                presentacionConteoId = "",
                padreUnidadBaseId = ID_RAIZ_PRODUCTO,
                errores = emptyList(),
                puedeMostrarUnidadBase = puedeMostrarUnidadBase(
                    contenidoMaestro = contenidoMaestro,
                    unidadMaestra = unidadMaestra,
                    empaquePadre = empaqueMaestro,
                    formaFarmaceutica = formaFarmaceutica
                ),
                unidadBaseEsSoloConteo = !permiteFraccionar
            )
        }

        val entradas = presentaciones.mapIndexed { indice, presentacion ->
            Entrada(
                id = presentacion.presentacionId.trim().ifBlank { "__nueva_$indice" },
                presentacion = presentacion,
                indice = indice
            )
        }
        val porId = entradas.associateBy { it.id }

        val raiz = resolverRaiz(
            entradas = entradas,
            raizId = raizId,
            contenidoMaestro = contenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = empaqueMaestro
        )
        val padres = mutableMapOf<String, String>()
        val errores = mutableListOf<ErrorJerarquia>()
        val advertencias = mutableListOf<String>()

        entradas.forEach { entrada ->
            val id = entrada.id
            if (id == raiz) {
                padres[id] = ""
                return@forEach
            }
            val crudo = entrada.presentacion.presentacionPadreId.trim()
            when {
                crudo.isBlank() -> {
                    padres[id] = raiz
                }
                crudo == id -> {
                    errores += ErrorJerarquia(
                        presentacionId = id,
                        mensaje = "Una presentación no puede contenerse a sí misma. Elige el envase principal."
                    )
                    padres[id] = raiz
                }
                crudo != raiz && crudo != ID_RAIZ_PRODUCTO && !porId.containsKey(crudo) -> {
                    errores += ErrorJerarquia(
                        presentacionId = id,
                        mensaje = "El envase padre ya no existe. Enlaza la presentación al envase principal."
                    )
                    padres[id] = raiz
                }
                crudo != raiz && crudo != ID_RAIZ_PRODUCTO -> {
                    // Cadena máxima de 3 niveles: ningún envase interno contiene otro
                    // envase interno (si una presentación ya tiene un nivel interno,
                    // una cuarta presentación cuelga de la raíz o se bloquea el anidamiento).
                    val esNueva = id !in idsPresentacionesGuardadas
                    errores += ErrorJerarquia(
                        presentacionId = id,
                        mensaje = "Solo se permiten 3 niveles (envase principal → envase interno → unidad suelta). Enlaza esta presentación al envase principal.",
                        esBloqueante = esNueva
                    )
                    padres[id] = crudo
                }
                else -> padres[id] = crudo
            }
        }

        val profundidades = calcularProfundidades(raiz, padres, entradas, errores)

        validarNiveles(
            raiz = raiz,
            padres = padres,
            entradas = entradas,
            profundidades = profundidades,
            contenidoMaestro = contenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = empaqueMaestro,
            formaFarmaceutica = formaFarmaceutica,
            idsPresentacionesGuardadas = idsPresentacionesGuardadas,
            errores = errores
        )

        val niveles = entradas.map { entrada ->
            NivelEmpaque(
                presentacion = entrada.presentacion,
                padreId = padres[entrada.id].orEmpty(),
                nivel = profundidades[entrada.id] ?: 0,
                orden = entrada.indice
            )
        }.sortedWith(
            compareBy<NivelEmpaque> { it.nivel }
                .thenByDescending { it.presentacion.cantidad }
                .thenBy { it.orden }
        )

        val empaqueRaizEfectivo = porId[raiz]?.presentacion?.empaque?.ifBlank { empaqueMaestro }
            ?: empaqueMaestro
        val unidadRaizEfectiva = unidadMaestra.ifBlank {
            porId[raiz]?.presentacion?.unidadMedida.orEmpty()
        }

        val candidatosConteo = entradas.filter { entrada ->
            entrada.id != raiz &&
                (padres[entrada.id].isNullOrBlank() ||
                    padres[entrada.id] == raiz ||
                    padres[entrada.id] == ID_RAIZ_PRODUCTO) &&
                !UnidadVentaHelper.esCantidadMedidaEnEnvases(
                    presentacion = entrada.presentacion,
                    empaqueMaestro = empaqueRaizEfectivo,
                    unidadContenidoMaestro = unidadRaizEfectiva
                ) &&
                puedeContener(
                    empaquePadre = empaqueRaizEfectivo,
                    empaqueHijo = entrada.presentacion.empaque,
                    unidadPadre = unidadRaizEfectiva,
                    formaFarmaceutica = formaFarmaceutica
                ) &&
                unidadCompatibleConRaiz(
                    unidadRaiz = unidadRaizEfectiva,
                    unidadHija = entrada.presentacion.unidadMedida,
                    empaqueRaiz = empaqueRaizEfectivo,
                    formaFarmaceutica = formaFarmaceutica
                ) &&
                (entrada.presentacion.unidadMedida.isBlank() ||
                    CatalogoEmpaques.combinaEnvaseYUnidad(
                        entrada.presentacion.empaque,
                        entrada.presentacion.unidadMedida
                    )) &&
                entrada.presentacion.cantidad > 1.0 + EPS &&
                (contenidoMaestro <= 0.0 ||
                    (entrada.presentacion.cantidad < contenidoMaestro - EPS &&
                        divideExacto(contenidoMaestro, entrada.presentacion.cantidad)))
        }

        val conteoSolicitado = presentacionConteoId.trim()
        val conteoResueltoId = when {
            conteoSolicitado == ID_CONTEO_SUELTA -> ""
            conteoSolicitado.isNotBlank() -> {
                val candidato = candidatosConteo.firstOrNull { it.id == conteoSolicitado }
                if (candidato != null) {
                    candidato.id
                } else {
                    val existe = porId.containsKey(conteoSolicitado)
                    advertencias += if (existe) {
                        "La presentación elegida para contar no aplica como envase interno de $empaqueRaizEfectivo."
                    } else {
                        "El envase elegido para contar ya no existe. Elige otro o usa unidad suelta."
                    }
                    ""
                }
            }
            candidatosConteo.size == 1 -> candidatosConteo.first().id
            candidatosConteo.size > 1 -> {
                advertencias += "Hay varios envases internos posibles: elige cuál se usa para contar el estante."
                ""
            }
            else -> ""
        }

        val nivelConteo = niveles.firstOrNull { it.presentacion.presentacionId == conteoResueltoId }
            ?: if (conteoResueltoId.isNotBlank()) {
                niveles.firstOrNull { it.presentacion.presentacionId.isBlank() && porId[conteoResueltoId]?.presentacion == it.presentacion }
            } else {
                null
            }

        val padreBaseId = nivelConteo?.presentacion?.presentacionId ?: raiz
        val empaquePadreBase = nivelConteo?.presentacion?.empaque ?: empaqueRaizEfectivo
        val baseEsSoloConteo = !permiteFraccionar ||
            (nivelConteo?.presentacion?.esSoloConteo == true)

        val puedeBase = puedeMostrarUnidadBase(
            contenidoMaestro = contenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaquePadre = empaquePadreBase,
            formaFarmaceutica = formaFarmaceutica
        )

        advertencias += advertenciasDeRaiz(
            raiz = porId[raiz]?.presentacion,
            contenidoMaestro = contenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = empaqueMaestro
        )

        return JerarquiaResuelta(
            niveles = niveles,
            raizId = raiz,
            presentacionConteoId = conteoResueltoId,
            padreUnidadBaseId = padreBaseId,
            errores = errores.distinctBy { "${it.presentacionId}|${it.mensaje}" },
            advertencias = advertencias.distinct(),
            puedeMostrarUnidadBase = puedeBase,
            unidadBaseEsSoloConteo = baseEsSoloConteo
        )
    }

    /**
     * Devuelve una copia con los padres normalizados para la cadena de 3 niveles.
     *
     * Todas las presentaciones no raíz quedan enlazadas al envase raíz real.
     * El padre virtual "MASTER" se guarda como vacío: una ficha no apunta a un
     * documento que no existe.
     */
    fun normalizarPadres(
        presentaciones: List<PresentacionProducto>,
        producto: MoldeProductos
    ): List<PresentacionProducto> {
        val principal = producto.presentaciones.firstOrNull {
            it.presentacionId == producto.presentacionPrincipalId
        } ?: producto.presentaciones.firstOrNull()
        val unidadMaestra = producto.contenidoUnidad
            .ifBlank { principal?.unidadMedida.orEmpty() }
            .ifBlank { producto.unidadBase }
        val rawContenido = producto.contenido
            .trim()
            .replace(',', '.')
            .toDoubleOrNull()
            ?.takeIf { it > 0.0 }
        val contenidoMaster = if (rawContenido != null) {
            PerfilUnidades.aUnidadBase(rawContenido, unidadMaestra)
        } else {
            principal?.cantidad?.takeIf { it > 0.0 } ?: 1.0
        }

        return normalizarPadres(
            presentaciones = presentaciones,
            contenidoMaestro = contenidoMaster,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = producto.empaque,
            raizId = producto.presentacionPrincipalId,
            formaFarmaceutica = producto.formaFarmaceutica,
            permiteFraccionar = producto.permiteFraccionar,
            presentacionConteoId = producto.presentacionConteoId
        )
    }

    /**
     * Devuelve una copia con los padres normalizados usando los datos mínimos
     * que tiene la pantalla de precios.
     */
    @Suppress("LongParameterList")
    fun normalizarPadres(
        presentaciones: List<PresentacionProducto>,
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaqueMaestro: String,
        raizId: String,
        formaFarmaceutica: String = "",
        permiteFraccionar: Boolean = true,
        presentacionConteoId: String = ""
    ): List<PresentacionProducto> {
        val jerarquia = resolver(
            presentaciones = presentaciones,
            contenidoMaestro = contenidoMaestro,
            unidadMaestra = unidadMaestra,
            empaqueMaestro = empaqueMaestro,
            raizId = raizId,
            formaFarmaceutica = formaFarmaceutica,
            permiteFraccionar = permiteFraccionar,
            presentacionConteoId = presentacionConteoId
        )
        val raizPersistible = jerarquia.raizId.takeIf { it != ID_RAIZ_PRODUCTO }.orEmpty()
        return presentaciones.map { presentacion ->
            val padre = if (presentacion.presentacionId == jerarquia.raizId) {
                ""
            } else {
                jerarquia.nivelDe(presentacion.presentacionId)?.padreId
                    ?.takeIf { it != ID_RAIZ_PRODUCTO }
                    ?: raizPersistible
            }
            if (presentacion.presentacionPadreId == padre) presentacion
            else presentacion.copy(presentacionPadreId = padre)
        }
    }

    /**
     * En la cadena de máximo 3 niveles, toda presentación secundaria cuelga
     * directamente del envase principal (raíz).
     */
    @Suppress("UNUSED_PARAMETER")
    fun padreSugerido(
        todas: List<PresentacionProducto>,
        candidata: PresentacionProducto,
        raizId: String
    ): String {
        val raiz = raizId.trim().takeIf { it != ID_RAIZ_PRODUCTO }.orEmpty()
        if (candidata.presentacionId == raiz) return ""
        return raiz
    }

    /**
     * Dice si el envase puede sostener una fila de unidad suelta.
     *
     * Usa la regla por pareja `(Envase + Unidad)` de [CatalogoEmpaques.admiteConteoPorUnidad]:
     * aplica a piezas contables reales (`Tab`, `Cáp`, `Sob`, `Und`, `Par`), nunca
     * a medidas (`ml`, `g`) ni dosificaciones (`Got`, `Dosis`), e incluye `Tubo + Tab`.
     */
    private fun puedeMostrarUnidadBase(
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaquePadre: String,
        formaFarmaceutica: String
    ): Boolean {
        if (contenidoMaestro <= 1.0 + EPS) return false
        if (FormatoCantidadInventario.esUnidadDeMedida(unidadMaestra)) return false
        if (!CatalogoEmpaques.admiteConteoPorUnidad(empaquePadre, unidadMaestra)) return false
        if (!CatalogoEmpaques.combinaEnvaseYUnidad(empaquePadre, unidadMaestra)) return false
        if (formaFarmaceutica.isNotBlank() &&
            CatalogoFarmaceutico.errorFormaEmpaqueYUnidad(
                formaFarmaceutica,
                empaquePadre,
                unidadMaestra
            ) != null
        ) {
            return false
        }
        return true
    }

    private fun resolverRaiz(
        entradas: List<Entrada>,
        raizId: String,
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaqueMaestro: String
    ): String {
        val solicitada = raizId.trim()
        if (solicitada.isNotBlank() && entradas.any { it.id == solicitada }) return solicitada
        val coincide = entradas.firstOrNull { entrada ->
            (empaqueMaestro.isBlank() ||
                entrada.presentacion.empaque.equals(empaqueMaestro, ignoreCase = true)) &&
                abs(entrada.presentacion.cantidad - contenidoMaestro) <= EPS &&
                (unidadMaestra.isBlank() ||
                    entrada.presentacion.unidadMedida.equals(unidadMaestra, ignoreCase = true))
        }
        return coincide?.id ?: ID_RAIZ_PRODUCTO
    }

    private fun calcularProfundidades(
        raiz: String,
        padres: Map<String, String>,
        entradas: List<Entrada>,
        errores: MutableList<ErrorJerarquia>
    ): Map<String, Int> {
        val profundidades = mutableMapOf<String, Int>()
        entradas.forEach { entrada ->
            val visitados = mutableSetOf<String>()
            var actual = entrada.id
            var profundidad = 0
            while (actual != raiz) {
                if (!visitados.add(actual)) {
                    errores += ErrorJerarquia(
                        presentacionId = entrada.id,
                        mensaje = "La jerarquía tiene un ciclo: un envase termina conteniéndose a sí mismo."
                    )
                    profundidad = 0
                    break
                }
                val padre = padres[actual].orEmpty()
                if (padre.isBlank()) {
                    if (actual != raiz) {
                        errores += ErrorJerarquia(
                            presentacionId = entrada.id,
                            mensaje = "La presentación no está conectada al envase principal."
                        )
                    }
                    profundidad = 0
                    break
                }
                actual = padre
                profundidad++
                if (profundidad > entradas.size + 1) {
                    errores += ErrorJerarquia(
                        presentacionId = entrada.id,
                        mensaje = "La jerarquía tiene un ciclo: un envase termina conteniéndose a sí mismo."
                    )
                    profundidad = 0
                    break
                }
            }
            profundidades[entrada.id] = profundidad
        }
        return profundidades
    }

    @Suppress("LongParameterList")
    private fun validarNiveles(
        raiz: String,
        padres: Map<String, String>,
        entradas: List<Entrada>,
        profundidades: Map<String, Int>,
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaqueMaestro: String,
        formaFarmaceutica: String,
        idsPresentacionesGuardadas: Set<String>,
        errores: MutableList<ErrorJerarquia>
    ) {
        val porId = entradas.associateBy { it.id }
        val empaqueRaizEfectivo = porId[raiz]?.presentacion?.empaque?.ifBlank { empaqueMaestro }
            ?: empaqueMaestro
        val unidadRaizEfectiva = unidadMaestra.ifBlank {
            porId[raiz]?.presentacion?.unidadMedida.orEmpty()
        }

        entradas.forEach { entrada ->
            val presentacion = entrada.presentacion
            val id = entrada.id
            val padreId = padres[id].orEmpty()
            val esPackEnvases = id != raiz && UnidadVentaHelper.esCantidadMedidaEnEnvases(
                presentacion = presentacion,
                empaqueMaestro = empaqueRaizEfectivo,
                unidadContenidoMaestro = unidadRaizEfectiva
            )

            val esMedidaContinua = FormatoCantidadInventario.esUnidadDeMedida(unidadRaizEfectiva)

            if (padreId.isNotBlank() && !esPackEnvases) {
                val padre = porId[padreId]
                val cantidadPadre = padre?.presentacion?.cantidad
                    ?: if (padreId == raiz && contenidoMaestro > 0.0) contenidoMaestro else null
                if (cantidadPadre == null) {
                    errores += ErrorJerarquia(
                        presentacionId = id,
                        mensaje = "El envase padre no existe."
                    )
                } else {
                    if (cantidadPadre <= presentacion.cantidad + EPS) {
                        errores += ErrorJerarquia(
                            presentacionId = id,
                            mensaje = "La presentación debe tener menos contenido que el envase que la contiene."
                        )
                    } else if (!esMedidaContinua && !divideExacto(cantidadPadre, presentacion.cantidad)) {
                        errores += ErrorJerarquia(
                            presentacionId = id,
                            mensaje = "El contenido no divide exacto el envase padre: " +
                                "${formatear(cantidadPadre)} % " +
                                "${formatear(presentacion.cantidad)} ≠ 0."
                        )
                    }
                }

                val empaquePadre = padre?.presentacion?.empaque?.ifBlank { empaqueMaestro }
                    ?: empaqueMaestro
                val unidadPadre = padre?.presentacion?.unidadMedida?.ifBlank { unidadRaizEfectiva }
                    ?: unidadRaizEfectiva
                val esHojaUnitariaDeConteo = !esMedidaContinua && presentacion.cantidad <= 1.0 + EPS
                val envasePermitidoParaPadre = when {
                    empaquePadre.isBlank() || presentacion.empaque.isBlank() -> true
                    esMedidaContinua || esHojaUnitariaDeConteo ->
                        permiteSubenvase(
                            empaqueRaiz = empaquePadre,
                            empaqueHijo = presentacion.empaque,
                            unidadRaiz = unidadPadre,
                            formaFarmaceutica = formaFarmaceutica
                        )
                    else ->
                        puedeContener(
                            empaquePadre = empaquePadre,
                            empaqueHijo = presentacion.empaque,
                            unidadPadre = unidadPadre,
                            formaFarmaceutica = formaFarmaceutica
                        )
                }
                if (raiz != ID_RAIZ_PRODUCTO && !envasePermitidoParaPadre) {
                    val esNueva = id !in idsPresentacionesGuardadas
                    errores += ErrorJerarquia(
                        presentacionId = id,
                        mensaje = "Un envase '$empaquePadre' no puede contener '${presentacion.empaque}'.",
                        esBloqueante = esNueva
                    )
                }
            }

            if (id != raiz && !esPackEnvases &&
                unidadRaizEfectiva.isNotBlank() &&
                presentacion.unidadMedida.isNotBlank() &&
                !unidadCompatibleConRaiz(
                    unidadRaiz = unidadRaizEfectiva,
                    unidadHija = presentacion.unidadMedida,
                    empaqueRaiz = empaqueRaizEfectivo,
                    formaFarmaceutica = formaFarmaceutica
                )
            ) {
                val esNueva = id !in idsPresentacionesGuardadas
                val esperada = CatalogoEmpaques.normalizarUnidad(unidadRaizEfectiva)
                    .ifBlank { unidadRaizEfectiva }
                errores += ErrorJerarquia(
                    presentacionId = id,
                    mensaje = "La unidad '${presentacion.unidadMedida}' no corresponde al producto base ($esperada).",
                    esBloqueante = esNueva
                )
            }

            if (profundidades[id] == 0 && id != raiz) {
                errores += ErrorJerarquia(
                    presentacionId = id,
                    mensaje = "La presentación no está conectada al envase principal."
                )
            }

            if (id != raiz && !esPackEnvases && contenidoMaestro > 0.0 &&
                presentacion.cantidad > contenidoMaestro + EPS
            ) {
                errores += ErrorJerarquia(
                    presentacionId = id,
                    mensaje = "La presentación no puede tener más contenido que el envase principal."
                )
            }

            if (id == raiz && presentacion.esSoloConteo) {
                errores += ErrorJerarquia(
                    presentacionId = id,
                    mensaje = "El envase principal no puede ser solo de conteo: es el que se vende y manda el stock."
                )
            }
        }
    }

    private fun divideExacto(mayor: Double, menor: Double): Boolean {
        if (menor <= 0.0) return false
        val cociente = mayor / menor
        return abs(cociente - round(cociente)) <= 0.001
    }

    private fun advertenciasDeRaiz(
        raiz: PresentacionProducto?,
        contenidoMaestro: Double,
        unidadMaestra: String,
        empaqueMaestro: String
    ): List<String> {
        if (raiz == null) return emptyList()
        val avisos = mutableListOf<String>()
        if (contenidoMaestro > 0.0 && abs(raiz.cantidad - contenidoMaestro) > EPS) {
            avisos += "El envase principal de la ficha dice ${formatear(contenidoMaestro)} " +
                "$unidadMaestra y la presentación raíz dice ${formatear(raiz.cantidad)}. " +
                "Corrige la ficha para que el stock y el conteo hablen de lo mismo."
        }
        if (empaqueMaestro.isNotBlank() &&
            !raiz.empaque.equals(empaqueMaestro, ignoreCase = true)
        ) {
            avisos += "El envase principal de la ficha es $empaqueMaestro y la presentación raíz es ${raiz.empaque}."
        }
        return avisos
    }

    private fun claveEmpaque(empaque: String): String =
        UnidadVentaHelper.normalizarTokenEmpaque(empaque)

    private fun formatear(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toLong().toString()
        else String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')

    private data class Entrada(
        val id: String,
        val presentacion: PresentacionProducto,
        val indice: Int
    )
}
