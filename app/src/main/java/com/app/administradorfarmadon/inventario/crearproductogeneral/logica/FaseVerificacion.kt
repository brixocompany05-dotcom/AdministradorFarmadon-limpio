package com.app.administradorfarmadon.inventario.crearproductogeneral.logica

/**
 * Pasos reales del guardado de un producto nuevo. La pantalla solo enciende
 * el paso que el guardado avisa en el momento exacto en que ocurre: nunca
 * se inventa un paso, un tiempo ni un resultado (R3 · R11).
 */
enum class FaseVerificacion(val etiqueta: String) {
    FICHA("Revisando la ficha"),
    SIN_DUPLICADOS("Revisando que no exista ni esté duplicado"),
    CATEGORIA("Preparando la categoría"),
    GUARDANDO("Guardando en tu inventario")
}

/** Estado visual de cada fila del checklist. */
enum class EstadoFilaVerificacion { PENDIENTE, EN_CURSO, COMPLETADA, FALLIDA }

data class FilaVerificacion(
    val fase: FaseVerificacion,
    val estado: EstadoFilaVerificacion
)

/**
 * Checklist en curso: todas las fases conocidas con su estado real. Los pasos
 * que todavía no empezaron se ven pendientes para que la persona sepa qué falta;
 * jamás se marcan como logrados antes de tiempo.
 */
fun filasVerificacion(
    fasesCompletadas: List<FaseVerificacion>,
    faseActual: FaseVerificacion?
): List<FilaVerificacion> {
    if (faseActual == null && fasesCompletadas.isEmpty()) return emptyList()
    return FaseVerificacion.entries.map { fase ->
        val estado = when {
            faseActual == fase -> EstadoFilaVerificacion.EN_CURSO
            fasesCompletadas.contains(fase) -> EstadoFilaVerificacion.COMPLETADA
            else -> EstadoFilaVerificacion.PENDIENTE
        }
        FilaVerificacion(fase, estado)
    }
}

/**
 * Resultado del intento que falló: lo que sí se verificó, el paso exacto que
 * falló (en rojo) y lo que no llegó a intentarse. Explica el error sin huecos.
 */
fun filasResultado(
    fasesCompletadas: List<FaseVerificacion>,
    faseFallida: FaseVerificacion?
): List<FilaVerificacion> {
    if (faseFallida == null && fasesCompletadas.isEmpty()) return emptyList()
    return FaseVerificacion.entries.map { fase ->
        val estado = when {
            faseFallida == fase -> EstadoFilaVerificacion.FALLIDA
            fasesCompletadas.contains(fase) -> EstadoFilaVerificacion.COMPLETADA
            else -> EstadoFilaVerificacion.PENDIENTE
        }
        FilaVerificacion(fase, estado)
    }
}
