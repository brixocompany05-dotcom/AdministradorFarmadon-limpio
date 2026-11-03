package com.app.administradorfarmadon.inventario.ajustesinventario.logica

/**
 * Las tres tareas físicas de stock, cada una con su identidad (R25).
 *
 * Antes "Ajustar" vivía escondido como un motivo más dentro de Entrada
 * ("Sobrante físico") y de Salida ("Error de conteo"): la persona tenía que
 * adivinar de qué lado caía el cuadre. Ahora cada tarea tiene su propia
 * pantalla y su propio botón en la ficha del producto.
 *
 * - [ENTRADA]: entra mercadería sin factura (anaquel, muestra, donación).
 * - [SALIDA]: sale mercadería por merma o pérdida, sin contar el estante.
 * - [AJUSTE]: se escribe lo que hay en la repisa y el sistema calcula la
 *   diferencia: si sobra entra, si falta sale.
 *
 * @param etiqueta Título de la tarea en la cabecera del registro.
 * @param etiquetaExito Texto del aviso de éxito al asentarse.
 */
enum class ModoRegistroStock(
    val etiqueta: String,
    val etiquetaExito: String
) {
    ENTRADA(
        etiqueta = "Registrar entrada",
        etiquetaExito = "Ingreso de stock asentado"
    ),
    SALIDA(
        etiqueta = "Registrar salida",
        etiquetaExito = "Salida de mercadería asentada"
    ),
    AJUSTE(
        etiqueta = "Ajustar conteo",
        etiquetaExito = "Conteo ajustado en el inventario"
    )
}
