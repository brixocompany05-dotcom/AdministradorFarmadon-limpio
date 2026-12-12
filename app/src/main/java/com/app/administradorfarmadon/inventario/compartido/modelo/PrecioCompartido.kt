package com.app.administradorfarmadon.inventario.compartido.modelo

/**
 * Rastro compartido del precio de venta de una cédula maestra (R25).
 *
 * La cédula es la dueña del precio. Este modelo lleva a la pantalla lo que
 * necesitan las sedes para entender el impacto antes de cambiarlo:
 * cuántas sedes comparten el producto, cuál fue el último cambio, quién lo
 * hizo, desde qué sede y cuál era el precio anterior.
 *
 * No es una copia de la ficha: es una lectura directa de la cédula maestra.
 *
 * @param maestroId Cédula que gobierna el producto.
 * @param sedes Cantidad de sedes que tienen una ficha activa del producto.
 * @param precioActual Precio de venta vigente en la cédula.
 * @param precioAnterior Precio que tenía la cédula antes del último cambio.
 * @param actualizadoPor Nombre visible de quien hizo el último cambio.
 * @param actualizadoPorEmail Correo de quien hizo el último cambio.
 * @param actualizadoEnMs Momento real del último cambio (reloj del servidor).
 * @param actualizadoDesdeSede Id de la sede donde se hizo el cambio.
 * @param actualizadoDesdeSedeNombre Nombre visible de esa sede.
 */
data class PrecioCompartido(
    val maestroId: String = "",
    val sedes: Int = 0,
    val precioActual: Double = 0.0,
    val precioAnterior: Double = 0.0,
    val actualizadoPor: String = "",
    val actualizadoPorEmail: String = "",
    val actualizadoEnMs: Long = 0L,
    val actualizadoDesdeSede: String = "",
    val actualizadoDesdeSedeNombre: String = ""
) {
    /** Verdadero cuando la cédula ya tiene un cambio de precio registrado. */
    val tieneCambioRegistrado: Boolean get() = actualizadoEnMs > 0L

    /** Verdadero cuando más de una sede comparte el producto. */
    val estaCompartido: Boolean get() = sedes > 1

    /**
     * Nombre honesto del responsable del último cambio.
     *
     * Si la cédula vieja no trae nombre ni correo, dice "Sin registrar" en
     * lugar de inventar un autor.
     */
    val responsableVisible: String
        get() = actualizadoPor.ifBlank { actualizadoPorEmail }.ifBlank { "Sin registrar" }

    /**
     * Nombre honesto de la sede donde se hizo el cambio.
     *
     * @return Nombre visible, el id como respaldo o "esta sede".
     */
    val sedeVisible: String
        get() = actualizadoDesdeSedeNombre.ifBlank { actualizadoDesdeSede }.ifBlank { "esta sede" }
}
