package com.app.administradorfarmadon.compras.recepcion.logica

/**
 * Código de barras capturado con la pistola durante la recepción.
 *
 * Queda amarrado al ítem (producto) y a su lote: es la trazabilidad física de
 * lo que realmente llegó al estante.
 *
 * @param productoId Producto del pedido al que pertenece el código.
 * @param loteNumero Lote recibido al que se amarra el código.
 * @param codigo Código escaneado, ya normalizado.
 */
data class CodigoBarrasAsignado(
    val productoId: String,
    val loteNumero: String,
    val codigo: String
)

/**
 * Reglas puras de la asignación de códigos de barras en la Recepción de Pedidos.
 *
 * Aislamiento total: cada código se amarra a UN ítem y a UN lote. Actualizar
 * una fila jamás toca, reordena ni pisa las demás.
 */
object AsignacionCodigoBarrasRecepcion {

    /**
     * Normaliza un código escaneado: sin espacios, sin saltos de línea y en
     * mayúsculas, para que " 7751234 " de la pistola y "7751234" de la ficha
     * sean el mismo código.
     */
    fun normalizar(codigo: String): String =
        codigo.trim()
            .uppercase()
            .filter { it.isLetterOrDigit() || it in "-_.*#/" }

    /**
     * Busca el ÚNICO producto del pedido que tiene ese código.
     *
     * @param codigosPorProducto Códigos de cada producto del pedido (productoId → códigos).
     * @param codigo Código escaneado.
     * @return El productoId que lo tiene, o null si nadie lo tiene o si dos
     *   productos lo comparten (en la ambigüedad no se adivina: se pregunta).
     */
    fun productoUnicoPorCodigo(
        codigosPorProducto: Map<String, List<String>>,
        codigo: String
    ): String? {
        val codigoNorm = normalizar(codigo)
        if (codigoNorm.isEmpty()) return null
        return codigosPorProducto
            .asSequence()
            .filter { (_, codigos) -> codigos.any { normalizar(it) == codigoNorm } }
            .map { (productoId, _) -> productoId }
            .singleOrNull()
    }

    /**
     * Asigna el código a (productoId, lote) sin tocar ningún otro ítem.
     *
     * Devuelve una lista nueva: los demás ítems quedan intactos y en el mismo
     * orden. Un producto solo puede tener un código asignado; reasignarlo
     * reemplaza el suyo y jamás el de otro.
     */
    fun asignar(
        asignaciones: List<CodigoBarrasAsignado>,
        productoId: String,
        loteNumero: String,
        codigo: String
    ): List<CodigoBarrasAsignado> {
        val codigoNorm = normalizar(codigo)
        if (productoId.isBlank() || codigoNorm.isEmpty()) return asignaciones
        val nueva = CodigoBarrasAsignado(
            productoId = productoId,
            loteNumero = loteNumero.trim().uppercase(),
            codigo = codigoNorm
        )
        return asignaciones
            .filter { it.productoId != productoId }
            .plus(nueva)
    }

    /**
     * Quita el código asignado a un producto (si tenía). Los demás quedan intactos.
     */
    fun quitar(
        asignaciones: List<CodigoBarrasAsignado>,
        productoId: String
    ): List<CodigoBarrasAsignado> =
        asignaciones.filter { it.productoId != productoId }

    /** Código asignado a un producto, o null si ese ítem no tiene código. */
    fun codigoDe(
        asignaciones: List<CodigoBarrasAsignado>,
        productoId: String
    ): String? =
        asignaciones.firstOrNull { it.productoId == productoId }?.codigo.orEmpty().ifBlank { null }
}
