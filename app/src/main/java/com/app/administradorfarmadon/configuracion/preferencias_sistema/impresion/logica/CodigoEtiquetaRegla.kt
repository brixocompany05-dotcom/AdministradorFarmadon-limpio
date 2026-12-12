package com.app.administradorfarmadon.configuracion.preferencias_sistema.impresion.logica

import com.app.administradorfarmadon.inventario.compartido.logica.CodigoBarraHelper
import com.app.administradorfarmadon.inventario.compartido.modelo.MoldeProductos
import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * ÚNICA regla del código final por presentación (lógica, R6).
 *
 * Cada presentación imprime SU código exclusivo: así la pistola jamás cobra
 * una caja al precio de la unidad ni viceversa. La pistola solo lee lo que
 * esta regla decidió; ningún panel inventa otro.
 */
object CodigoEtiquetaRegla {

    fun baseLimpia(codigo: String): String =
        codigo.replace(Regex("[^a-zA-Z0-9_-]"), "").uppercase()

    fun codigoFinal(producto: MoldeProductos, presentacion: PresentacionProducto): String =
        codigoFinal(baseLimpia(producto.codigo), producto.presentaciones, presentacion)

    /** Variante para la vista previa: calcula sobre lo que se está escribiendo. */
    fun codigoFinal(
        baseCodigo: String,
        presentaciones: List<PresentacionProducto>,
        presentacion: PresentacionProducto
    ): String {
        val base = baseLimpia(baseCodigo)
        if (base.isBlank()) return ""
        if (presentacion.codigoBarras.isNotBlank()) {
            return baseLimpia(presentacion.codigoBarras)
        }
        val maxCant = presentaciones.maxByOrNull { it.cantidad }?.cantidad ?: 1.0
        val esFraccion = presentacion.cantidad < maxCant || presentaciones.size > 1
        return when {
            esFraccion && presentacion.cantidad > 1.0 -> "$base-B${formatearCantidadCodigo(presentacion.cantidad)}"
            esFraccion && presentacion.cantidad == 1.0 &&
                presentaciones.any { it.cantidad > 1.0 } -> "$base-U1"
            else -> base
        }
    }

    /**
     * Escribe la cantidad del código sin decimales vacíos.
     *
     * Una caja de 10 unidades debe imprimir `B10`, no `B10.0`; si la
     * presentación trae una fracción real (1.5 L), se conserva tal cual.
     *
     * @param cantidad Contenido de la presentación.
     * @return Cantidad legible para el código final.
     */
    private fun formatearCantidadCodigo(cantidad: Double): String =
        if (cantidad % 1.0 == 0.0) cantidad.toLong().toString() else cantidad.toString()

    /** Un código final con el nombre de la presentación que lo produce. */
    data class CodigoDePresentacion(val codigo: String, val nombre: String)

    fun codigosFinales(
        baseCodigo: String,
        presentaciones: List<PresentacionProducto>
    ): List<CodigoDePresentacion> = presentaciones.map {
        CodigoDePresentacion(
            codigo = codigoFinal(baseCodigo, presentaciones, it),
            nombre = it.nombre.trim().ifBlank { it.empaque.trim().ifBlank { "Presentación" } }
        )
    }

    /**
     * ÚNICA verificación de unicidad (R15: la misma regla en crear, editar e imprimir).
     *
     * Un código de barras repetido hace que la pistola cobre SIEMPRE el precio de la
     * primera presentación que lo tenga, aunque la etiqueta del estante diga otro.
     * Por eso se verifica sobre el código FINAL (el que se imprime), no sobre lo escrito.
     *
     * @param exigirCodigo true al imprimir (sin código no hay etiqueta posible);
     *                     false al guardar (el guardado puede asignar un código propio).
     * @return mensaje humano del primer conflicto, o null si todo está en orden.
     */
    fun conflictoDeUnicidad(
        baseCodigo: String,
        presentaciones: List<PresentacionProducto>,
        exigirCodigo: Boolean = true
    ): String? =
        if (presentaciones.isEmpty()) null
        else conflictoDeCodigos(
            codigos = codigosFinales(baseCodigo, presentaciones),
            exigirCodigo = exigirCodigo,
            // Cada elemento ES una presentación distinta: cualquier código repetido bloquea.
            sonPresentacionesDistintas = true
        )

    /**
     * Verificación sobre códigos YA resueltos (código final que va al papel).
     * La usa la puerta única de impresión de etiquetas: ningún lote sale con un
     * código repetido, sin importar desde qué pantalla se haya pedido.
     *
     * En un lote puede venir la MISMA etiqueta varias veces (copias pedidas a
     * propósito): eso no es colisión. Sí lo es cuando el mismo código va con
     * nombres distintos, es decir, dos presentaciones diferentes.
     */
    fun conflictoDeCodigos(
        codigos: List<CodigoDePresentacion>,
        exigirCodigo: Boolean = true,
        sonPresentacionesDistintas: Boolean = false
    ): String? {
        if (codigos.isEmpty()) return null
        if (exigirCodigo) {
            val sinCodigo = codigos.firstOrNull { it.codigo.isBlank() }
            if (sinCodigo != null) {
                return "«${sinCodigo.nombre}» no tiene código de barras. Asigna un código al " +
                    "producto o a esa presentación antes de imprimir."
            }
        }
        // Longitud apta para el lector: un código final muy corto o muy largo produce
        // una etiqueta que la pistola no lee o que sale cortada. Mismo mensaje humano
        // en la pantalla, el guardado y la impresora (una sola regla, R15).
        for (par in codigos) {
            if (par.codigo.isBlank()) continue
            CodigoBarraHelper.problemaDeLongitud(par.codigo)?.let {
                return "«${par.nombre}»: $it"
            }
        }
        return if (sonPresentacionesDistintas) repetido(codigos) else repetidoEntreDistintos(codigos)
    }

    /** Atajo para un producto ya armado (ficha leída del servidor). */
    fun conflictoDeUnicidad(
        producto: MoldeProductos,
        exigirCodigo: Boolean = true
    ): String? = conflictoDeUnicidad(producto.codigo, producto.presentaciones, exigirCodigo)

    private fun repetido(pares: List<CodigoDePresentacion>): String? =
        conflictoCon(pares) { grupo -> grupo.size > 1 }

    /**
     * Colisión solo entre trabajos DISTINTOS del lote (nombres diferentes).
     * Las copias de la misma etiqueta no son una colisión.
     */
    private fun repetidoEntreDistintos(pares: List<CodigoDePresentacion>): String? =
        conflictoCon(pares) { valores -> valores.map { it.nombre }.distinct().size > 1 }

    private fun conflictoCon(
        pares: List<CodigoDePresentacion>,
        esColision: (List<CodigoDePresentacion>) -> Boolean
    ): String? {
        val repetido = pares.filter { it.codigo.isNotBlank() }
            .groupBy { it.codigo }
            .entries.firstOrNull { esColision(it.value) }
            ?: return null
        val nombres = repetido.value.map { it.nombre }.distinct().joinToString(" y ") { "«$it»" }
        return "Dos presentaciones quedarían con el mismo código de barras " +
            "(${repetido.key}): $nombres. La pistola cobraría siempre la primera. " +
            "Cambia el contenido de una o dale su propio código."
    }
}
