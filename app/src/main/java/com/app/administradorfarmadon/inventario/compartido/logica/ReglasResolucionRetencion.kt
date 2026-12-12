package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Opciones para resolver unidades retenidas en cuarentena (R25).
 *
 * Una unidad retenida no se libera a la venta si su destino es el proveedor o
 * una baja. La regla vive en un solo lugar para que la pantalla, el comando y
 * el servidor decidan igual.
 */
enum class OpcionResolucionRetencion {
    /** Vuelve a estar disponible para la venta o para entregar (falsa alarma). */
    LIBERAR,

    /** Sale del almacén y vuelve al proveedor con guía y reclamo. */
    DEVOLVER_PROVEEDOR,

    /** Se destruye o descarta como pérdida (merma con costo). */
    DAR_DE_BAJA,

    /** La muestra vuelve al laboratorio que la dejó. */
    DEVOLVER_LABORATORIO,

    /** La muestra se descarta sin costo: no es una merma con dinero. */
    DESCARTAR_MUESTRA
}

/**
 * Reglas de presentación y validación de la resolución de una retención.
 *
 * @param esMuestra true cuando el lote es muestra, donación o sobrante.
 * @param admiteVenta true cuando el lote es mercadería comprada y valorizada.
 */
object ReglasResolucionRetencion {

    /** Motivos auditables de una baja de mercadería comprada. */
    val motivosBaja: List<String> = listOf(
        "Producto roto",
        "Producto dañado",
        "Producto vencido",
        "Pérdida"
    )

    /** Motivos auditables de una devolución al proveedor. */
    val motivosDevolucion: List<String> = listOf(
        "Producto equivocado",
        "Vencido con política",
        "Retiro de mercado",
        "Daño de origen"
    )

    /**
     * Opciones que se ofrecen según el tipo de lote.
     *
     * @param esMuestra Lote sin costo de compra.
     * @param puedeDevolverProveedor true si hay proveedor o factura para reclamar.
     * @return Lista en el orden en que se muestran.
     */
    fun opciones(
        esMuestra: Boolean,
        puedeDevolverProveedor: Boolean = true
    ): List<OpcionResolucionRetencion> =
        if (esMuestra) {
            listOf(
                OpcionResolucionRetencion.LIBERAR,
                OpcionResolucionRetencion.DEVOLVER_LABORATORIO,
                OpcionResolucionRetencion.DESCARTAR_MUESTRA
            )
        } else {
            buildList {
                add(OpcionResolucionRetencion.LIBERAR)
                if (puedeDevolverProveedor) add(OpcionResolucionRetencion.DEVOLVER_PROVEEDOR)
                add(OpcionResolucionRetencion.DAR_DE_BAJA)
            }
        }

    /**
     * Opciones válidas cuando el lote tiene un retiro sanitario activo:
     * la liberación a venta se hace únicamente desde el flujo global de retiro,
     * por lo que aquí solo se ofrece devolver al proveedor/laboratorio o dar de baja.
     */
    fun opcionesParaLoteRetirado(
        esMuestra: Boolean,
        puedeDevolverProveedor: Boolean = true
    ): List<OpcionResolucionRetencion> =
        opciones(esMuestra = esMuestra, puedeDevolverProveedor = puedeDevolverProveedor)
            .filter { it != OpcionResolucionRetencion.LIBERAR }

    /**
     * Título corto de la opción, adaptado al tipo de lote.
     *
     * @param opcion Opción elegida.
     * @param esMuestra Lote sin costo.
     * @return Texto en palabras de persona.
     */
    fun titulo(opcion: OpcionResolucionRetencion, esMuestra: Boolean): String = when (opcion) {
        OpcionResolucionRetencion.LIBERAR ->
            if (esMuestra) "Volver a disponible" else "Volver a la venta"
        OpcionResolucionRetencion.DEVOLVER_PROVEEDOR -> "Devolver al proveedor"
        OpcionResolucionRetencion.DAR_DE_BAJA -> "Dar de baja"
        OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> "Devolver al laboratorio"
        OpcionResolucionRetencion.DESCARTAR_MUESTRA -> "Descartar muestra"
    }

    /**
     * Explicación de una línea de lo que pasará.
     *
     * @param opcion Opción elegida.
     * @param esMuestra Lote sin costo.
     * @return Texto de apoyo.
     */
    fun detalle(opcion: OpcionResolucionRetencion, esMuestra: Boolean): String = when (opcion) {
        OpcionResolucionRetencion.LIBERAR ->
            if (esMuestra) "Vuelve a estar disponible para entregar" else "Se libera al mostrador y se puede vender"
        OpcionResolucionRetencion.DEVOLVER_PROVEEDOR ->
            "Sale con guía y queda el reclamo en la ficha hasta cerrarlo"
        OpcionResolucionRetencion.DAR_DE_BAJA -> "Se registra como pérdida con su costo real"
        OpcionResolucionRetencion.DEVOLVER_LABORATORIO -> "Muestra sin costo: sale y queda registrada"
        OpcionResolucionRetencion.DESCARTAR_MUESTRA -> "Sin costo y sin movimientos de dinero"
    }

    /**
     * Recomendación automática según el tipo de lote y el motivo de la retención.
     *
     * La persona no tiene que elegir de una lista: el sistema propone el camino
     * correcto y deja las otras opciones como alternativas.
     *
     * @param esMuestra Lote sin costo de compra.
     * @param motivoBloqueo Motivo con el que se retuvo.
     * @param puedeDevolverProveedor true si hay proveedor o factura.
     * @return Opción recomendada y su razón en una línea.
     */
    fun recomendar(
        esMuestra: Boolean,
        motivoBloqueo: String,
        puedeDevolverProveedor: Boolean
    ): Recomendacion {
        val motivo = motivoBloqueo.lowercase()
        return if (esMuestra) {
            if (motivo.contains("devol") || motivo.contains("distribuidor") ||
                motivo.contains("retiro") || motivo.contains("rotulado")
            ) {
                Recomendacion(
                    OpcionResolucionRetencion.DEVOLVER_LABORATORIO,
                    "El motivo indica que la muestra vuelve a su origen."
                )
            } else {
                Recomendacion(
                    OpcionResolucionRetencion.DESCARTAR_MUESTRA,
                    "Una muestra dañada o vencida no se vende: se descarta sin costo."
                )
            }
        } else {
            when {
                puedeDevolverProveedor && (
                    motivo.contains("alerta") || motivo.contains("devol") ||
                        motivo.contains("retiro") || motivo.contains("rotulado") ||
                        motivo.contains("calidad")
                    ) -> Recomendacion(
                    OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
                    "El motivo es un reclamo al proveedor."
                )
                motivo.contains("inspecc") || motivo.contains("sospecha") -> Recomendacion(
                    OpcionResolucionRetencion.LIBERAR,
                    "Si la revisión salió bien, vuelve a la venta."
                )
                // Sin motivo registrado no se destruye mercadería que todavía se
                // puede reclamar: primero vuelve al proveedor.
                motivo.isBlank() && puedeDevolverProveedor -> Recomendacion(
                    OpcionResolucionRetencion.DEVOLVER_PROVEEDOR,
                    "Hay proveedor y factura: se puede reclamar antes de perderla."
                )
                else -> Recomendacion(
                    OpcionResolucionRetencion.DAR_DE_BAJA,
                    "Daño o vencimiento sin reclamo: se registra como pérdida."
                )
            }
        }
    }

    /**
     * Compensación que suele corresponder al motivo elegido.
     *
     * El sistema propone el cierre más común para no obligar a elegir de una
     * lista; la persona puede cambiarlo si el proveedor acordó otra cosa.
     *
     * @param motivo Motivo de la devolución.
     * @return Compensación sugerida.
     */
    fun recomendarCompensacion(motivo: String): CompensacionProveedor {
        val limpio = motivo.lowercase()
        return when {
            limpio.contains("equivocado") || limpio.contains("daño de origen") ->
                CompensacionProveedor.CANJE
            limpio.contains("no compensa") -> CompensacionProveedor.SIN_COMPENSACION
            else -> CompensacionProveedor.NOTA_CREDITO
        }
    }

    /**
     * Opción recomendada con su explicación.
     *
     * @param opcion Camino sugerido.
     * @param razon Frase corta que explica por qué.
     */
    data class Recomendacion(
        val opcion: OpcionResolucionRetencion,
        val razon: String
    )

    /**
     * Indica si la opción exige una guía o comprobante físico.
     *
     * @param opcion Opción elegida.
     * @return true para devolución al proveedor o al laboratorio.
     */
    fun requiereGuia(opcion: OpcionResolucionRetencion): Boolean =
        opcion == OpcionResolucionRetencion.DEVOLVER_PROVEEDOR ||
            opcion == OpcionResolucionRetencion.DEVOLVER_LABORATORIO

    /**
     * Indica si la opción exige un motivo de baja.
     *
     * @param opcion Opción elegida.
     * @return true solo para [OpcionResolucionRetencion.DAR_DE_BAJA].
     */
    fun requiereMotivoBaja(opcion: OpcionResolucionRetencion): Boolean =
        opcion == OpcionResolucionRetencion.DAR_DE_BAJA
}
