package com.app.administradorfarmadon.inventario.detallesdelproductoinventario.logica

import com.app.administradorfarmadon.inventario.compartido.modelo.PresentacionProducto

/**
 * Regla de alta de presentaciones: impide abrir una segunda ficha nueva
 * mientras la primera todavía no tiene sus datos mínimos.
 *
 * Una presentación nueva deja de estar «en creación» cuando ya tiene nombre,
 * envase, unidad, cantidad física y precio. Las presentaciones guardadas no
 * bloquean el alta: ya nacieron y solo se están consultando o corrigiendo.
 */
object ReglaAltaPresentacion {

    /**
     * Dice si hay una presentación nueva a medio completar.
     *
     * @param presentaciones Lista actual del borrador.
     * @param presentacionesGuardadas Presentaciones que ya están en el servidor.
     * @return true si el botón «Añadir presentación» debe quedar bloqueado.
     */
    fun hayPresentacionEnCreacion(
        presentaciones: List<PresentacionProducto>,
        presentacionesGuardadas: List<PresentacionProducto>
    ): Boolean = presentaciones.any { presentacion ->
        esNueva(presentacion, presentacionesGuardadas) && !estaCompleta(presentacion)
    }

    /**
     * Dice si la presentación todavía no existe en el servidor.
     *
     * @param presentacion Presentación del borrador.
     * @param presentacionesGuardadas Presentaciones confirmadas.
     * @return true si es un alta nueva.
     */
    fun esNueva(
        presentacion: PresentacionProducto,
        presentacionesGuardadas: List<PresentacionProducto>
    ): Boolean = presentacionesGuardadas.none {
        it.presentacionId == presentacion.presentacionId
    }

    /**
     * Exige los datos mínimos para que el alta sea usable y no una ficha a medias.
     *
     * @param presentacion Presentación a revisar.
     * @return true si ya tiene nombre, envase, unidad, cantidad y precio válidos.
     */
    fun estaCompleta(presentacion: PresentacionProducto): Boolean =
        presentacion.nombre.isNotBlank() &&
            presentacion.empaque.isNotBlank() &&
            presentacion.unidadMedida.isNotBlank() &&
            presentacion.cantidad.isFinite() &&
            presentacion.cantidad > 0.0 &&
            (presentacion.esSoloConteo ||
                (presentacion.precioventa.isFinite() && presentacion.precioventa > 0.0))
}
