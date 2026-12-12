package com.app.administradorfarmadon.inventario.compartido.ui.producto.modelo

/**
 * Datos de la presentación física en el lenguaje visual compartido.
 *
 * Crear Producto y Editar Producto dibujan exactamente la misma sección. El
 * candado por existencias de Editar no es una pantalla aparte: llega aquí como
 * [bloqueada] y [motivoBloqueo], y la sección solo deshabilita los controles.
 *
 * @property empaque Envase elegido.
 * @property cantidadContenido Cantidad escrita.
 * @property unidadMedida Unidad del contenido.
 * @property empaquesDisponibles Envases que el selector puede ofrecer.
 * @property unidadesDisponibles Unidades que el selector puede ofrecer.
 * @property codigoBarras Código de barras de la ficha.
 * @property permiteFraccionar Estado del interruptor de venta fraccionada.
 * @property puedeFraccionar Si la presentación actual admite fraccionamiento.
 * @property bloqueada true cuando existencias o kardex impiden cambiar la presentación.
 * @property motivoBloqueo Texto del candado; null si no hay bloqueo.
 * @property errorPresentacion Error visible de envase, cantidad o unidad.
 * @property errorCodigoBarras Error visible del código de barras.
 * @property mensajeErrorOtraSede Aviso honesto si la búsqueda en otras sedes falló.
 */
data class PresentacionProductoUi(
    val empaque: String,
    val cantidadContenido: String,
    val unidadMedida: String,
    val empaquesDisponibles: List<String>,
    val unidadesDisponibles: List<String>,
    val codigoBarras: String,
    val permiteFraccionar: Boolean,
    val puedeFraccionar: Boolean,
    val bloqueada: Boolean = false,
    val motivoBloqueo: String? = null,
    val errorPresentacion: String? = null,
    val errorCodigoBarras: String? = null,
    val mensajeErrorOtraSede: String? = null
) {
    /** Explicación del interruptor de fraccionamiento, igual en las dos pantallas. */
    val textoFraccionamiento: String
        get() = buildString {
            append(
                if (permiteFraccionar) {
                    "Habilita el expendio por unidad suelta o blíster individual al cobrar en mostrador."
                } else {
                    "Solo se expende en envase original completo sin dividir."
                }
            )
            if (bloqueada) {
                append(" Cambiar esto no altera el stock; solo cambia cómo se vende.")
            }
        }
}
