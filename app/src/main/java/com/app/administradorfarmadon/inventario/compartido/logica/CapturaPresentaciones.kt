package com.app.administradorfarmadon.inventario.compartido.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.round
import java.util.Locale

/**
 * Una fila de captura real del producto.
 *
 * La persona nunca convierte a mano: si el producto se cuenta en cajas,
 * blísters y tabletas, ve esas tres filas; si se mide en botellas, ve solo
 * botellas (su contenido en ml describe el envase, no una pieza suelta).
 *
 * @param presentacion Forma física real del producto.
 * @param cantidad Unidades capturadas de esa presentación.
 * @param permiteDecimales Verdadero solo para el envase maestro de un líquido:
 *   una botella abierta es una fracción real de su contenido. Nunca se ofrece
 *   una fila "ml" aparte.
 */
data class FilaCapturaPresentacion(
    val presentacion: PresentacionCaptura,
    val cantidad: Double,
    val permiteDecimales: Boolean
) {
    /** Cuántas cajas del envase maestro representan estas unidades. */
    val totalCajas: Double
        get() = if (presentacion.factorCaja.isFinite()) {
            presentacion.factorCaja * cantidad
        } else {
            0.0
        }

    /** Verdadero cuando la fila aporta una cantidad real. */
    val tieneCantidad: Boolean
        get() = cantidad > 0.0001

    /** Texto corto de la fila ("Caja", "Blíster", "Tableta", "Botella"). */
    val etiqueta: String
        get() = presentacion.nombreCorto

    /** Envase que contiene esta fila; vacío para la raíz. */
    val padreId: String
        get() = presentacion.padreId

    /** Profundidad física de la fila (0 = envase raíz). */
    val nivel: Int
        get() = presentacion.nivel

    /** Texto listo para explicar dentro de qué envase se cuenta. */
    val ubicacion: String?
        get() = presentacion.padreEtiqueta
            .takeIf { it.isNotBlank() }
            ?.let { "Dentro de $it" }

    /** Verdadero si la fila solo sirve para contar, no para vender. */
    val esSoloConteo: Boolean
        get() = presentacion.esSoloConteo

    /**
     * Aclaración de cuánto trae la presentación.
     *
     * La fila "Caja" de un producto de 100 tabletas dice "100 tabletas"; la
     * fila "Botella" de 500 ml dice "500 ml". Una presentación de una sola
     * pieza no repite nada.
     */
    val detalle: String?
        get() = when {
            presentacion.unidadesBase <= 1.0 -> null
            presentacion.unidadBase.isBlank() -> null
            else -> "${formatearNumero(presentacion.unidadesBase)} " +
                FormatoCantidadInventario.pluralizarUnidad(presentacion.unidadBase).lowercase()
        }

    private fun formatearNumero(valor: Double): String =
        if (valor % 1.0 == 0.0) valor.toLong().toString()
        else String.format(Locale.US, "%.2f", valor).trimEnd('0').trimEnd('.')
}

/**
 * Captura única de existencias con las presentaciones reales del producto (R25).
 *
 * Resuelve en un solo lugar:
 * - qué filas se muestran (caja, blíster, tableta; botella; unidad sola),
 * - cuánto suma cada fila en la unidad canónica del inventario,
 * - el texto humano de la captura ("1 caja + 2 blísters + 3 tabletas"),
 * - el tope real de stock para una salida, sin dejar restar de más,
 * - el reparto de "todo lo que cabe" entre las presentaciones disponibles.
 *
 * Regla de coherencia: una medida (ml, L, g, kg) describe el contenido del
 * envase y NUNCA se ofrece como fila suelta. La botella se cuenta como botella.
 * Si está abierta, se escribe la fracción sobre la botella (2.5), porque el
 * decimal es del envase, no de una presentación "ml" que el producto no tiene.
 *
 * Es lógica pura: no conoce Compose ni Firebase, y se puede probar en JVM.
 */
class CapturaPresentaciones private constructor(
    val lenguaje: LenguajeProducto,
    val filas: List<FilaCapturaPresentacion>,
    val maximoCajas: Double?
) {

    /** Suma de la captura en cajas del envase maestro. */
    val totalCajas: Double = redondear(
        filas.sumOf { it.totalCajas }
    )

    /** Verdadero cuando hay al menos una unidad capturada. */
    val hayCaptura: Boolean
        get() = totalCajas > 0.0001

    /** Verdadero cuando la captura supera el disponible real del lote. */
    val excedeMaximo: Boolean
        get() = maximoCajas != null && totalCajas > maximoCajas + 0.0001

    /**
     * Texto exacto de lo capturado, listo para el botón y el resumen.
     *
     * @return "1 caja + 9 tabletas"; vacío si no hay nada capturado.
     */
    fun textoCaptura(): String =
        filas.filter { it.tieneCantidad }
            .joinToString(" + ") { lenguaje.formatearEn(it.cantidad, it.presentacion) }

    /**
     * Texto del valor de una fila para su campo numérico.
     *
     * @param indice Posición de la fila.
     * @return Número limpio ("0", "1", "2.5").
     */
    fun textoValor(indice: Int): String {
        val fila = filas.getOrNull(indice) ?: return "0"
        if (!fila.permiteDecimales) return fila.cantidad.toLong().toString()
        val limpia = redondear(fila.cantidad)
        if (limpia % 1.0 == 0.0) return limpia.toLong().toString()
        return String.format(Locale.US, "%.3f", limpia).trimEnd('0').trimEnd('.')
    }

    /**
     * Cambia la cantidad de una fila respetando el máximo del lote.
     *
     * El tope se calcula con lo que ya ocupan las demás filas: si la persona
     * intenta sacar más de lo disponible, la fila se detiene en el límite real
     * en vez de aceptar un número imposible (R26).
     *
     * @param indice Fila que se edita.
     * @param cantidad Valor nuevo escrito o tocado.
     * @return Captura nueva; la misma si el índice no existe.
     */
    fun conCantidad(indice: Int, cantidad: Double): CapturaPresentaciones {
        val fila = filas.getOrNull(indice) ?: return this
        val otrasCajas = redondear(totalCajas - fila.totalCajas)
        val limiteCajas = maximoCajas?.let { (it - otrasCajas).coerceAtLeast(0.0) }
        val cantidadFinal = normalizar(fila, cantidad, limiteCajas)
        return copiarCon(indice, cantidadFinal)
    }

    /**
     * Suma o resta unidades de una fila con los botones del stepper.
     *
     * @param indice Fila que se ajusta.
     * @param delta Unidades a sumar (negativas para restar).
     * @return Captura nueva.
     */
    fun ajustar(indice: Int, delta: Double): CapturaPresentaciones {
        val fila = filas.getOrNull(indice) ?: return this
        return conCantidad(indice, fila.cantidad + delta)
    }

    /**
     * Reparte todo el disponible del lote entre las presentaciones.
     *
     * Llena primero los envases grandes y usa las piezas menores para el
     * resto: 1.9 cajas de 10 tabletas se convierte en "1 caja + 9 tabletas",
     * no en "1.9 cajas". En un líquido, la fracción se escribe sobre el envase
     * maestro (2.5 botellas), nunca como ml sueltos.
     *
     * @return Captura nueva con el lote completo.
     */
    fun capturarTodo(): CapturaPresentaciones {
        val tope = maximoCajas ?: return this
        var restante = tope
        val nuevas = filas.map { fila ->
            val caben = if (fila.presentacion.factorCaja > 0.0) {
                restante / fila.presentacion.factorCaja
            } else {
                0.0
            }
            val cantidad = if (fila.permiteDecimales) {
                redondear(caben)
            } else {
                floor(caben + 0.000001)
            }
            restante = (restante - cantidad * fila.presentacion.factorCaja).coerceAtLeast(0.0)
            fila.copy(cantidad = cantidad)
        }
        return CapturaPresentaciones(lenguaje, nuevas, maximoCajas)
    }

    /**
     * Ajusta la captura a un nuevo tope de stock (otra terminal movió el lote).
     *
     * Conserva lo escrito mientras quepa. Si ya no cabe, recorta solo lo
     * necesario, empezando por las presentaciones grandes, y deja el detalle
     * exacto en las pequeñas.
     *
     * @param nuevoMaximo Disponible real del lote, o nulo si no hay tope.
     * @return Captura nueva dentro del tope.
     */
    fun limitarA(nuevoMaximo: Double?): CapturaPresentaciones {
        if (nuevoMaximo == null) {
            return if (maximoCajas == null) this else CapturaPresentaciones(lenguaje, filas, null)
        }
        if (maximoCajas != null && totalCajas <= nuevoMaximo + 0.0001) {
            return CapturaPresentaciones(lenguaje, filas, nuevoMaximo)
        }
        var restante = nuevoMaximo.coerceAtLeast(0.0)
        val nuevas = filas.map { fila ->
            val caben = if (fila.presentacion.factorCaja > 0.0) {
                restante / fila.presentacion.factorCaja
            } else {
                0.0
            }
            val cantidad = if (fila.permiteDecimales) {
                redondear(min(fila.cantidad, caben))
            } else {
                floor(min(fila.cantidad, caben) + 0.000001)
            }
            restante = (restante - cantidad * fila.presentacion.factorCaja).coerceAtLeast(0.0)
            fila.copy(cantidad = cantidad)
        }
        return CapturaPresentaciones(lenguaje, nuevas, nuevoMaximo)
    }

    /**
     * Precarga las filas con una existencia conocida, sin dejar tope.
     *
     * Se usa en Ajustar: la persona ve el sistema repartido en sus
     * presentaciones reales (1 caja + 2 blísters + 3 tabletas) y desde ahí
     * corrige lo que contó. El resultado NO queda limitado al sistema, porque
     * un conteo puede encontrar más unidades de las registradas.
     *
     * @param cajas Existencia del sistema en cajas del envase maestro.
     * @return Captura repartida y sin límite para editar.
     */
    fun precargar(cajas: Double): CapturaPresentaciones {
        if (cajas <= 0.0001) {
            return CapturaPresentaciones(
                lenguaje,
                filas.map { it.copy(cantidad = 0.0) },
                null
            )
        }
        val conTope = CapturaPresentaciones(lenguaje, filas, cajas).capturarTodo()
        return CapturaPresentaciones(lenguaje, conTope.filas, null)
    }

    private fun copiarCon(indice: Int, cantidad: Double): CapturaPresentaciones {
        val nuevas = filas.toMutableList()
        nuevas[indice] = nuevas[indice].copy(cantidad = cantidad)
        return CapturaPresentaciones(lenguaje, nuevas, maximoCajas)
    }

    /**
     * Normaliza una cantidad: entera para piezas contables y decimal para el
     * envase maestro de un líquido, sin superar el tope indicado.
     */
    private fun normalizar(
        fila: FilaCapturaPresentacion,
        valor: Double,
        limiteCajas: Double?
    ): Double {
        if (!valor.isFinite()) return 0.0
        val techoPorFila = limiteCajas?.let {
            if (fila.presentacion.factorCaja > 0.0) it / fila.presentacion.factorCaja else 0.0
        } ?: Double.MAX_VALUE
        val techo = min(valor.coerceAtLeast(0.0), techoPorFila)
        return if (fila.permiteDecimales) redondear(techo) else floor(techo + 0.000001)
    }

    companion object {

        /**
         * Construye la captura desde la ficha real del producto.
         *
         * @param producto Ficha con envase, contenido y presentaciones.
         * @param maximoCajas Disponible del lote para una salida; nulo en una
         *   entrada, donde no hay tope.
         * @param incluirSoloConteo true para incluir piezas marcadas de solo conteo
         *   (como conteo físico de estante); false en ingresos y salidas comerciales
         *   para no ofrecer unidades sueltas en productos que no se fraccionan.
         * @return Captura vacía lista para editar.
         */
        fun de(
            producto: MoldeProductos,
            maximoCajas: Double? = null,
            incluirSoloConteo: Boolean = true
        ): CapturaPresentaciones =
            de(LenguajeProducto(producto), maximoCajas, incluirSoloConteo)

        /**
         * Construye la captura desde un lenguaje ya resuelto.
         *
         * @param lenguaje Lenguaje del producto (presentaciones y factores).
         * @param maximoCajas Disponible del lote para una salida.
         * @param incluirSoloConteo true para incluir piezas marcadas de solo conteo.
         * @return Captura vacía lista para editar.
         */
        fun de(
            lenguaje: LenguajeProducto,
            maximoCajas: Double? = null,
            incluirSoloConteo: Boolean = true
        ): CapturaPresentaciones {
            val base = if (incluirSoloConteo) {
                lenguaje.presentaciones
            } else {
                lenguaje.presentaciones.filter { !it.esSoloConteo }.ifEmpty {
                    listOf(lenguaje.presentacionMaster)
                }
            }
            val filas = base.map { presentacion ->
                FilaCapturaPresentacion(
                    presentacion = presentacion,
                    cantidad = 0.0,
                    permiteDecimales = presentacion.id == "MASTER" &&
                        lenguaje.admiteFraccionDeEnvase
                )
            }
            return CapturaPresentaciones(lenguaje, filas, maximoCajas)
        }

        private fun redondear(valor: Double): Double =
            if (!valor.isFinite()) 0.0 else round(valor * 10000.0) / 10000.0
    }
}
