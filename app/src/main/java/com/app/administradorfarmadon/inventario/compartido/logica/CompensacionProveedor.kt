package com.app.administradorfarmadon.inventario.compartido.logica

/**
 * Cómo compensa el proveedor una mercadería devuelta (R25).
 *
 * En la vida real, cuando la farmacia devuelve algo al proveedor, el cierre
 * comercial puede ser distinto en cada caso: repone con otro producto, emite
 * una nota de crédito, devuelve el dinero o simplemente no compensa. La app
 * guarda la intención desde el primer momento para que la deuda no se pierda
 * y para que la tarea pendiente hable el idioma correcto.
 */
enum class CompensacionProveedor {
    /** El proveedor entrega mercadería de reemplazo (canje o reposición). */
    CANJE,

    /** Emite nota de crédito: queda saldo a favor o descuenta de la deuda. */
    NOTA_CREDITO,

    /** Devuelve el dinero de la factura. */
    REEMBOLSO,

    /** No compensa: la farmacia asume la pérdida. */
    SIN_COMPENSACION;

    /**
     * Clave estable que se guarda en Firestore.
     *
     * Se escribe tal cual en `modalidadCompensacion`, así los documentos que ya
     * existen siguen siendo legibles sin migración.
     */
    val clave: String
        get() = name

    /**
     * Texto corto para la pantalla.
     */
    val titulo: String
        get() = when (this) {
            CANJE -> "Repone con otro producto"
            NOTA_CREDITO -> "Nota de crédito"
            REEMBOLSO -> "Devuelve el dinero"
            SIN_COMPENSACION -> "No compensa"
        }

    /**
     * Explicación de una línea: qué significa y qué queda pendiente.
     */
    val detalle: String
        get() = when (this) {
            CANJE -> "Llega mercadería de reemplazo: queda pendiente recibirla."
            NOTA_CREDITO -> "Queda a favor o descuenta de la deuda: falta registrar la nota."
            REEMBOLSO -> "El proveedor devuelve el dinero: falta confirmar el depósito."
            SIN_COMPENSACION -> "La farmacia asume la pérdida; el costo queda registrado."
        }

    /** Verdadero si el cierre exige un paso posterior de la farmacia. */
    val quedaPendiente: Boolean
        get() = this != SIN_COMPENSACION

    companion object {
        /**
         * Interpreta la clave guardada, con compatibilidad para documentos viejos.
         *
         * @param valor Texto guardado en `modalidadCompensacion`.
         * @return Compensación reconocida; nota de crédito cuando no se reconoce.
         */
        fun desde(valor: String): CompensacionProveedor {
            val limpio = valor.trim().uppercase()
            return entries.firstOrNull { it.name == limpio }
                ?: when {
                    limpio.contains("CANJE") || limpio.contains("REPOSIC") -> CANJE
                    limpio.contains("REEMBOLSO") -> REEMBOLSO
                    limpio.contains("SIN_COMP") || limpio.contains("RECHAZ") -> SIN_COMPENSACION
                    else -> NOTA_CREDITO
                }
        }
    }
}

/**
 * Estados y resoluciones del expediente de reclamo al proveedor.
 *
 * Vive en una sola pieza para que la ficha, el panel y el servidor hablen
 * exactamente del mismo estado (R25).
 */
object EstadoReclamoProveedor {

    /** La mercadería salió y todavía no hay cierre comercial. */
    const val PENDIENTE_NOTA_CREDITO: String = "PENDIENTE_NOTA_CREDITO"

    /** El proveedor todavía está revisando el reclamo. */
    const val EN_REVISION_DROGUERIA: String = "EN_REVISION_DROGUERIA"

    /** El expediente ya quedó cerrado con su resultado. */
    const val RESUELTO: String = "RESUELTO"

    /** Cierre: llegó la nota de crédito del proveedor. */
    const val RESOLUCION_NOTA_CREDITO: String = "NOTA_CREDITO"

    /** Cierre: llegó la mercadería de reemplazo. */
    const val RESOLUCION_REPOSICION: String = "REPOSICION"

    /** Cierre: el proveedor devolvió el dinero del producto. */
    const val RESOLUCION_REEMBOLSO: String = "REEMBOLSO"

    /** Cierre: el proveedor no compensa; se asume la pérdida. */
    const val RESOLUCION_RECHAZADO: String = "RECHAZADO"

    /**
     * Verdadero si el expediente todavía espera un cierre de la farmacia.
     *
     * @param estado Estado guardado del reclamo.
     * @return true cuando sigue pendiente de resolución.
     */
    fun estaPendiente(estado: String): Boolean {
        val limpio = estado.trim().uppercase()
        return limpio != RESUELTO && limpio.isNotEmpty()
    }

    /**
     * Nombre del paso que falta, en palabras de persona.
     *
     * @param compensacion Lo que acordó el proveedor.
     * @return Frase corta para la pantalla.
     */
    fun pasoSiguiente(compensacion: CompensacionProveedor): String = when (compensacion) {
        CompensacionProveedor.CANJE -> "Falta recibir la reposición"
        CompensacionProveedor.NOTA_CREDITO -> "Falta la nota de crédito"
        CompensacionProveedor.REEMBOLSO -> "Falta confirmar el reembolso"
        CompensacionProveedor.SIN_COMPENSACION -> "Cerrado como pérdida"
    }
}
